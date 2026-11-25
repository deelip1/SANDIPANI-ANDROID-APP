package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import com.example.data.model.StudentDocument
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min

data class ProcessedUploadFile(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val base64Content: String
)

object MediaStorageHelper {

    fun compressStudentAvatar(context: Context, uri: Uri): Result<String> = runCatching {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("फोटो पढ़ने में त्रुटि हुई।")
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: error("अमान्य इमेज फ़ाइल।")
        val scaled = scaleDownBitmap(decoded, 240)
        val out = ByteArrayOutputStream()
        var quality = 72
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        while (out.size() > 75_000 && quality > 30) {
            out.reset()
            quality -= 12
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun processDocumentForUpload(context: Context, uri: Uri): Result<ProcessedUploadFile> = runCatching {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        val fileName = resolveDisplayName(context, uri)
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("दस्तावेज़ पढ़ने में असमर्थ।")

        if (mimeType.startsWith("image/")) {
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: error("इमेज दस्तावेज़ पढ़ने में त्रुटि।")
            val scaled = scaleDownBitmap(decoded, 1080)
            val out = ByteArrayOutputStream()
            var quality = 75
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            while (out.size() > 400_000 && quality > 25) {
                out.reset()
                quality -= 10
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            val finalBytes = out.toByteArray()
            val b64 = Base64.encodeToString(finalBytes, Base64.NO_WRAP)
            ProcessedUploadFile(
                fileName = if (fileName.endsWith(".jpg", true)) fileName else "$fileName.jpg",
                mimeType = "image/jpeg",
                sizeBytes = finalBytes.size.toLong(),
                base64Content = b64
            )
        } else {
            if (rawBytes.size > 440_000) {
                error("PDF/फ़ाइल 440 KB से बड़ी है। कृपया छोटी फ़ाइल या स्कैन फोटो चुनें।")
            }
            val b64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
            ProcessedUploadFile(
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = rawBytes.size.toLong(),
                base64Content = b64
            )
        }
    }

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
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

    private fun scaleDownBitmap(source: Bitmap, maxDimension: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDimension && h <= maxDimension) return source
        val ratio = min(maxDimension.toFloat() / w, maxDimension.toFloat() / h)
        return Bitmap.createScaledBitmap(
            source,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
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
