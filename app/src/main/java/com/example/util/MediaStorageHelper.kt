package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import com.example.data.model.StudentDocument
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlin.math.min

data class ProcessedUploadFile(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val base64Content: String,
    val originalSizeBytes: Long = sizeBytes,
    val wasCompressed: Boolean = false
)

/**
 * Output of automatic profile photo optimization (Student & Teacher photos).
 * Produces a sharp <= 800x800 WebP/JPEG profile photo (target 150-250 KB) AND a <= 200x200
 * thumbnail for fast list scrolling without decoding full images.
 */
data class OptimizedPhotoResult(
    val profileBase64: String,
    val thumbnailBase64: String,
    val widthPx: Int,
    val heightPx: Int,
    val thumbWidthPx: Int,
    val thumbHeightPx: Int,
    val mimeType: String,
    val originalSizeBytes: Int,
    val optimizedSizeBytes: Int,
    val thumbnailSizeBytes: Int,
    val qualityUsed: Int,
    val usedWebP: Boolean
) {
    val savingsPercent: Int
        get() = if (originalSizeBytes <= 0) 0
        else (((originalSizeBytes - optimizedSizeBytes).coerceAtLeast(0) * 100.0) / originalSizeBytes).toInt()
}

object MediaStorageHelper {

    const val DEFAULT_PROFILE_MAX_PX = 800
    const val DEFAULT_THUMB_MAX_PX = 200
    const val DEFAULT_MAX_PROFILE_BYTES = 220_000 // ~215 KB (strictly within 150-250 KB target & Firestore cap)
    const val DEFAULT_MAX_THUMB_BYTES = 35_000    // ~34 KB crisp thumbnail for list rendering
    const val DEFAULT_MAX_DOCUMENT_BYTES = 440_000 // Firestore 1 MiB safe base64 limit (~586 KB base64)

    private val SUPPORTED_DOCUMENT_MIME_PREFIXES = listOf(
        "application/pdf",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "text/csv",
        "text/comma-separated-values",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "text/plain"
    )

    private val SUPPORTED_DOCUMENT_EXTENSIONS = setOf(
        "pdf", "xls", "xlsx", "csv", "doc", "docx", "txt"
    )

    // In-memory LRU bitmap cache (up to 96 decoded thumbnails/avatars) to eliminate jank during fast scrolling
    private val decodedBitmapCache = object : LruCache<String, ImageBitmap>(96) {}

    /**
     * Backward-compatible entry point returning optimized profile Base64 string.
     */
    fun compressStudentAvatar(context: Context, uri: Uri): Result<String> =
        optimizeProfilePhoto(context, uri).map { it.profileBase64 }

    /**
     * Automatically resizes and compresses a Student or Teacher profile photo from [uri]:
     * - Max dimensions: 800x800 px (preserves aspect ratio, NEVER upscales smaller images).
     * - Preferred format: WebP (lossy) with automatic JPEG fallback.
     * - Quality: starts at 82% and steps down smoothly (82 -> 78 -> 75 -> ...) until <= [maxProfileBytes].
     * - Also generates a <= 200x200 px thumbnail for fast list scrolling.
     */
    fun optimizeProfilePhoto(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = DEFAULT_PROFILE_MAX_PX,
        thumbDimensionPx: Int = DEFAULT_THUMB_MAX_PX,
        maxProfileBytes: Int = DEFAULT_MAX_PROFILE_BYTES,
        preferWebP: Boolean = true
    ): Result<OptimizedPhotoResult> = runCatching {
        val resolver = context.contentResolver
        val declaredMime = resolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
        if (declaredMime.isNotBlank() && !declaredMime.startsWith("image/")) {
            error("असमर्थित फ़ाइल प्रारूप ($declaredMime)। कृपया JPG, PNG या WebP फोटो चुनें।")
        }
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("फोटो पढ़ने में त्रुटि हुई। कृपया पुनः प्रयास करें।")
        if (rawBytes.isEmpty()) {
            error("चयनित फोटो फ़ाइल खाली है।")
        }
        // Safe inSampleSize decode to avoid OOM on large 12MP+ camera photos
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            error("अमान्य या क्षतिग्रस्त इमेज फ़ाइल। कृपया JPG, PNG या WebP फोटो चुनें।")
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx * 2)
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: error("इमेज डिकोड नहीं हो सकी। कृपया मान्य फोटो चुनें।")

        try {
            optimizeProfilePhotoFromBitmap(
                source = decoded,
                originalSizeBytes = rawBytes.size,
                maxDimensionPx = maxDimensionPx,
                thumbDimensionPx = thumbDimensionPx,
                maxProfileBytes = maxProfileBytes,
                preferWebP = preferWebP
            )
        } finally {
            if (!decoded.isRecycled) {
                decoded.recycle()
            }
        }
    }

    /**
     * Pure, unit-testable bitmap optimization pipeline:
     * - Preserves aspect ratio
     * - Never upscales images smaller than [maxDimensionPx]
     * - Compresses to WebP (preferred) or JPEG fallback within [maxProfileBytes]
     * - Produces a 200x200 thumbnail alongside the 800x800 profile photo
     */
    fun optimizeProfilePhotoFromBitmap(
        source: Bitmap,
        originalSizeBytes: Int = 0,
        maxDimensionPx: Int = DEFAULT_PROFILE_MAX_PX,
        thumbDimensionPx: Int = DEFAULT_THUMB_MAX_PX,
        maxProfileBytes: Int = DEFAULT_MAX_PROFILE_BYTES,
        preferWebP: Boolean = true
    ): OptimizedPhotoResult {
        val profileBitmap = scaleDownBitmap(source, maxDimensionPx)
        val thumbBitmap = scaleDownBitmap(profileBitmap, thumbDimensionPx)

        val (profileBytes, profileMime, usedQuality, usedWebP) = encodeWithinSizeBudget(
            bitmap = profileBitmap,
            maxBytes = maxProfileBytes,
            initialQuality = 82,
            minQuality = 52,
            preferWebP = preferWebP
        )

        val (thumbBytes, _, _, _) = encodeWithinSizeBudget(
            bitmap = thumbBitmap,
            maxBytes = DEFAULT_MAX_THUMB_BYTES,
            initialQuality = 78,
            minQuality = 48,
            preferWebP = preferWebP
        )

        val result = OptimizedPhotoResult(
            profileBase64 = Base64.encodeToString(profileBytes, Base64.NO_WRAP),
            thumbnailBase64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP),
            widthPx = profileBitmap.width,
            heightPx = profileBitmap.height,
            thumbWidthPx = thumbBitmap.width,
            thumbHeightPx = thumbBitmap.height,
            mimeType = profileMime,
            originalSizeBytes = if (originalSizeBytes > 0) originalSizeBytes else profileBytes.size,
            optimizedSizeBytes = profileBytes.size,
            thumbnailSizeBytes = thumbBytes.size,
            qualityUsed = usedQuality,
            usedWebP = usedWebP
        )

        if (thumbBitmap !== profileBitmap && thumbBitmap !== source && !thumbBitmap.isRecycled) {
            thumbBitmap.recycle()
        }
        if (profileBitmap !== source && !profileBitmap.isRecycled) {
            profileBitmap.recycle()
        }
        return result
    }

    /**
     * Document upload handler:
     * - Images (scanned certificates/Aadhaar/marksheets) -> automatically resized (<= 1080px) & compressed.
     * - Non-image documents (PDF, Excel XLS/XLSX, CSV, DOC/DOCX, TXT) -> original format & bytes
     *   preserved untouched without corruption, validated against supported MIME types & size limits.
     */
    fun processDocumentForUpload(
        context: Context,
        uri: Uri,
        maxDocumentBytes: Int = DEFAULT_MAX_DOCUMENT_BYTES
    ): Result<ProcessedUploadFile> = runCatching {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri).orEmpty().trim().lowercase(Locale.ROOT)
        val fileName = resolveDisplayName(context, uri)
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("दस्तावेज़ पढ़ने में असमर्थ।")
        if (rawBytes.isEmpty()) {
            error("चयनित दस्तावेज़ फ़ाइल खाली है।")
        }

        if (rawMime.startsWith("image/")) {
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: error("इमेज दस्तावेज़ पढ़ने में त्रुटि। कृपया मान्य JPG/PNG/WebP चुनें।")
            try {
                val scaled = scaleDownBitmap(decoded, 1080)
                val (finalBytes, finalMime, _, usedWebP) = encodeWithinSizeBudget(
                    bitmap = scaled,
                    maxBytes = 380_000,
                    initialQuality = 80,
                    minQuality = 35,
                    preferWebP = true
                )
                if (scaled !== decoded && !scaled.isRecycled) scaled.recycle()
                val ext = if (usedWebP) ".webp" else ".jpg"
                val finalName = if (fileName.endsWith(".jpg", true) || fileName.endsWith(".jpeg", true) || fileName.endsWith(".webp", true)) {
                    fileName
                } else {
                    "$fileName$ext"
                }
                ProcessedUploadFile(
                    fileName = finalName,
                    mimeType = finalMime,
                    sizeBytes = finalBytes.size.toLong(),
                    base64Content = Base64.encodeToString(finalBytes, Base64.NO_WRAP),
                    originalSizeBytes = rawBytes.size.toLong(),
                    wasCompressed = true
                )
            } finally {
                if (!decoded.isRecycled) decoded.recycle()
            }
        } else {
            val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val mimeSupported = rawMime.isNotBlank() &&
                SUPPORTED_DOCUMENT_MIME_PREFIXES.any { rawMime.startsWith(it) }
            val extSupported = extension in SUPPORTED_DOCUMENT_EXTENSIONS
            if (!mimeSupported && !extSupported) {
                error("असमर्थित दस्तावेज़ प्रारूप ($fileName)। केवल PDF, Excel (XLS/XLSX), CSV, DOC/DOCX या इमेज अपलोड करें।")
            }
            if (rawBytes.size > maxDocumentBytes) {
                val maxKb = maxDocumentBytes / 1024
                val actualKb = rawBytes.size / 1024
                error("दस्तावेज़ का आकार (${actualKb} KB) अनुमत सीमा (${maxKb} KB) से अधिक है। कृपया छोटी फ़ाइल अपलोड करें।")
            }
            val resolvedMime = when {
                rawMime.isNotBlank() && rawMime != "application/octet-stream" -> rawMime
                extension == "pdf" -> "application/pdf"
                extension == "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                extension == "xls" -> "application/vnd.ms-excel"
                extension == "csv" -> "text/csv"
                extension == "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                extension == "doc" -> "application/msword"
                else -> "application/octet-stream"
            }
            // Preserve original document bytes untouched (ZERO re-encoding or compression)
            ProcessedUploadFile(
                fileName = fileName,
                mimeType = resolvedMime,
                sizeBytes = rawBytes.size.toLong(),
                base64Content = Base64.encodeToString(rawBytes, Base64.NO_WRAP),
                originalSizeBytes = rawBytes.size.toLong(),
                wasCompressed = false
            )
        }
    }

    /**
     * Decodes a Base64 photo/thumbnail with an in-memory LRU cache so scrolling through student or
     * teacher lists never re-decodes bitmaps on every recomposition.
     */
    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        val cacheKey = "${base64.length}_${base64.hashCode()}_${base64.take(24)}"
        decodedBitmapCache.get(cacheKey)?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val img = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            if (img != null) {
                decodedBitmapCache.put(cacheKey, img)
            }
            img
        } catch (_: Exception) {
            null
        }
    }

    fun clearImageCache() {
        decodedBitmapCache.evictAll()
    }

    fun openStoredDocument(context: Context, doc: StudentDocument): Result<Unit> = runCatching {
        val bytes = Base64.decode(doc.contentBase64, Base64.DEFAULT)
        val docsDir = File(context.filesDir, "student_docs").apply { mkdirs() }
        val safeName = doc.fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
        val file = File(docsDir, "${doc.id}_$safeName")
        file.writeBytes(bytes)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, doc.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "दस्तावेज़ खोलें"))
    }

    /**
     * Pure dimension calculation for automatic profile photo & thumbnail resizing:
     * preserves aspect ratio, keeps longest edge <= [maxDimension], and NEVER upscales.
     */
    fun computeScaledDimensions(srcWidth: Int, srcHeight: Int, maxDimension: Int): Pair<Int, Int> {
        if (srcWidth <= 0 || srcHeight <= 0 || maxDimension <= 0) return 1 to 1
        if (srcWidth <= maxDimension && srcHeight <= maxDimension) return srcWidth to srcHeight
        val ratio = min(maxDimension.toFloat() / srcWidth, maxDimension.toFloat() / srcHeight)
        val outW = (srcWidth * ratio).toInt().coerceAtLeast(1)
        val outH = (srcHeight * ratio).toInt().coerceAtLeast(1)
        return outW to outH
    }

    /**
     * Validates supported non-image document formats (PDF, Excel, CSV, DOC/DOCX, TXT)
     * that must be uploaded in their original format without image compression.
     */
    fun isSupportedNonImageDocument(fileName: String, mimeType: String): Boolean {
        val normMime = mimeType.trim().lowercase(Locale.ROOT)
        if (normMime.startsWith("image/")) return false
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val mimeOk = normMime.isNotBlank() && SUPPORTED_DOCUMENT_MIME_PREFIXES.any { normMime.startsWith(it) }
        val extOk = ext in SUPPORTED_DOCUMENT_EXTENSIONS
        return mimeOk || extOk
    }

    /**
     * Scales down a bitmap so its longest side is <= [maxDimension], preserving aspect ratio
     * and NEVER upscaling images that are already within bounds.
     */
    internal fun scaleDownBitmap(source: Bitmap, maxDimension: Int): Bitmap {
        val (targetW, targetH) = computeScaledDimensions(source.width, source.height, maxDimension)
        if (targetW == source.width && targetH == source.height) return source
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private data class EncodedBytes(
        val bytes: ByteArray,
        val mimeType: String,
        val quality: Int,
        val usedWebP: Boolean
    )

    @Suppress("DEPRECATION")
    private fun encodeWithinSizeBudget(
        bitmap: Bitmap,
        maxBytes: Int,
        initialQuality: Int,
        minQuality: Int,
        preferWebP: Boolean
    ): EncodedBytes {
        val webpFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }

        fun tryFormat(format: Bitmap.CompressFormat, mime: String, isWebP: Boolean): EncodedBytes? {
            val out = ByteArrayOutputStream()
            var quality = initialQuality
            val ok = runCatching { bitmap.compress(format, quality, out) }.getOrDefault(false)
            if (!ok || out.size() == 0) return null
            while (out.size() > maxBytes && quality > minQuality) {
                out.reset()
                quality = (quality - 6).coerceAtLeast(minQuality)
                bitmap.compress(format, quality, out)
            }
            return EncodedBytes(out.toByteArray(), mime, quality, isWebP)
        }

        if (preferWebP) {
            val webpResult = tryFormat(webpFormat, "image/webp", true)
            if (webpResult != null) return webpResult
        }
        return tryFormat(Bitmap.CompressFormat.JPEG, "image/jpeg", false)
            ?: EncodedBytes(ByteArray(0), "image/jpeg", minQuality, false)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqSize: Int): Int {
        var inSampleSize = 1
        val maxSide = maxOf(width, height)
        while (maxSide / inSampleSize > reqSize * 2) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        var name = "document_${System.currentTimeMillis()}"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
            }
        }
        return name
    }
}
