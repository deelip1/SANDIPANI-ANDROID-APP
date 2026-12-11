package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Selectable clean backdrop options after automatic portrait background removal.
 */
enum class PortraitBackdrop(
    val labelHi: String,
    val labelEn: String,
    val fillColorInt: Int?
) {
    TRANSPARENT("पारदर्शी (Transparent)", "Transparent", null),
    CLEAN_WHITE("स्वच्छ सफेद (White)", "Clean White", Color.WHITE),
    SOFT_SKY("सॉफ्ट स्काई (Soft Sky)", "Soft Sky", Color.rgb(239, 246, 255))
}

data class ProcessedProfilePhoto(
    val photoBase64: String,
    val thumbnailBase64: String,
    val widthPx: Int,
    val heightPx: Int,
    val byteSize: Int,
    val hasTransparency: Boolean
)

/**
 * On-device client-side portrait crop, automatic background removal, and Firestore-safe
 * compression utility (max 400x400 px, strictly under 250 KB).
 *
 * Uses border color clustering + edge-aware flood-fill from all 4 image edges +
 * 2-pass silhouette alpha feathering so head/face/shoulders remain crisp while cluttered
 * room or studio backgrounds are removed cleanly offline.
 */
object PortraitBackgroundRemovalHelper {

    const val MAX_PROFILE_DIMENSION = 400
    const val THUMBNAIL_DIMENSION = 96
    const val MAX_PROFILE_BYTES = 240 * 1024 // < 250 KB safe for Firestore

    /**
     * Decodes [rawBytes], applies center/pan + [zoom] square crop, and scales cleanly
     * to [outputSize]x[outputSize] (capped at [MAX_PROFILE_DIMENSION]).
     */
    fun decodeAndCropSquare(
        rawBytes: ByteArray,
        zoom: Float = 1.0f,
        offsetXFraction: Float = 0f,
        offsetYFraction: Float = 0f,
        outputSize: Int = MAX_PROFILE_DIMENSION
    ): Bitmap? {
        if (rawBytes.isEmpty()) return null
        val targetSize = outputSize.coerceIn(64, MAX_PROFILE_DIMENSION)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        val minDim = min(bounds.outWidth, bounds.outHeight)
        while (minDim / (sampleSize * 2) >= targetSize * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
        val cropped = cropSquareBitmap(decoded, zoom, offsetXFraction, offsetYFraction, targetSize)
        if (cropped !== decoded) {
            decoded.recycle()
        }
        return cropped
    }

    fun cropSquareBitmap(
        source: Bitmap,
        zoom: Float = 1.0f,
        offsetXFraction: Float = 0f,
        offsetYFraction: Float = 0f,
        outputSize: Int = MAX_PROFILE_DIMENSION
    ): Bitmap {
        val w = source.width
        val h = source.height
        val targetSize = outputSize.coerceIn(64, MAX_PROFILE_DIMENSION)
        val clampedZoom = zoom.coerceIn(1.0f, 2.5f)
        val baseSide = min(w, h).toFloat()
        val cropSide = (baseSide / clampedZoom).coerceAtLeast(16f)

        val maxShiftX = ((w - cropSide) / 2f).coerceAtLeast(0f)
        val maxShiftY = ((h - cropSide) / 2f).coerceAtLeast(0f)
        val cx = (w / 2f) + (offsetXFraction.coerceIn(-1f, 1f) * maxShiftX)
        val cy = (h / 2f) + (offsetYFraction.coerceIn(-1f, 1f) * maxShiftY)

        val left = (cx - cropSide / 2f).roundToInt().coerceIn(0, max(0, w - 1))
        val top = (cy - cropSide / 2f).roundToInt().coerceIn(0, max(0, h - 1))
        val sideInt = cropSide.roundToInt().coerceIn(1, min(w - left, h - top))

        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(
            source,
            Rect(left, top, left + sideInt, top + sideInt),
            Rect(0, 0, targetSize, targetSize),
            paint
        )
        return out
    }

    /**
     * Removes the background of a portrait bitmap using border-seeded edge-aware color
     * segmentation and soft alpha feathering, then composites onto [backdrop].
     *
     * @param sensitivity 0.1f (conservative) .. 1.0f (aggressive), default 0.55f.
     */
    fun removeBackground(
        source: Bitmap,
        backdrop: PortraitBackdrop = PortraitBackdrop.TRANSPARENT,
        sensitivity: Float = 0.55f
    ): Bitmap {
        val w = source.width
        val h = source.height
        if (w < 8 || h < 8) return source.copy(Bitmap.Config.ARGB_8888, false)

        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val alphaMask = computeForegroundAlphaMask(pixels, w, h, sensitivity)
        val resultPixels = IntArray(w * h)
        val fillColor = backdrop.fillColorInt

        for (i in pixels.indices) {
            val src = pixels[i]
            val srcAlpha = Color.alpha(src)
            val fgAlpha = ((alphaMask[i] * srcAlpha) / 255).coerceIn(0, 255)
            val r = Color.red(src)
            val g = Color.green(src)
            val b = Color.blue(src)

            resultPixels[i] = if (fillColor == null) {
                if (fgAlpha == 0) Color.TRANSPARENT else Color.argb(fgAlpha, r, g, b)
            } else {
                val br = Color.red(fillColor)
                val bg = Color.green(fillColor)
                val bb = Color.blue(fillColor)
                val inv = 255 - fgAlpha
                val outR = (r * fgAlpha + br * inv) / 255
                val outG = (g * fgAlpha + bg * inv) / 255
                val outB = (b * fgAlpha + bb * inv) / 255
                Color.argb(255, outR, outG, outB)
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(resultPixels, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Pure pixel-array foreground alpha mask computation (0 = background, 255 = foreground).
     * Exposed internally so JVM unit tests can validate segmentation without Robolectric.
     */
    internal fun computeForegroundAlphaMask(
        pixels: IntArray,
        width: Int,
        height: Int,
        sensitivity: Float = 0.55f
    ): IntArray {
        val total = width * height
        val clampedSens = sensitivity.coerceIn(0.15f, 0.95f)

        // 1. Sample representative background seeds from top, left, and right borders
        // (bottom border often intersects shoulders/collar, so we sample only bottom corners).
        val borderSeeds = ArrayList<Int>(width * 2 + height * 2)
        for (x in 0 until width) {
            borderSeeds.add(x) // top edge
        }
        val sideLimit = (height * 0.85f).roundToInt().coerceIn(1, height)
        for (y in 0 until sideLimit) {
            borderSeeds.add(y * width) // left edge
            borderSeeds.add(y * width + (width - 1)) // right edge
        }
        val cornerSpan = max(2, width / 10)
        val bottomRow = (height - 1) * width
        for (x in 0 until cornerSpan) {
            borderSeeds.add(bottomRow + x)
            borderSeeds.add(bottomRow + (width - 1 - x))
        }

        // Compute median-like average border color + up to 4 corner reference colors
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        for (idx in borderSeeds) {
            val c = pixels[idx]
            sumR += (c ushr 16) and 0xFF
            sumG += (c ushr 8) and 0xFF
            sumB += c and 0xFF
        }
        val meanR = (sumR / max(1, borderSeeds.size)).toInt()
        val meanG = (sumG / max(1, borderSeeds.size)).toInt()
        val meanB = (sumB / max(1, borderSeeds.size)).toInt()

        val refColors = intArrayOf(
            (0xFF shl 24) or (meanR shl 16) or (meanG shl 8) or meanB,
            pixels[0],
            pixels[width - 1],
            pixels[(height / 3) * width],
            pixels[(height / 3) * width + (width - 1)]
        )

        // Adaptive color thresholds
        val baseColorDistThreshold = 26f + clampedSens * 68f // ~36..90 in weighted RGB distance
        val neighborStepThreshold = 14f + clampedSens * 30f  // stops crossing sharp foreground edges

        // Protect an inner portrait core (face center) from accidental aggressive flood if color is close
        val coreCx = width * 0.5f
        val coreCy = height * 0.44f
        val coreRx = width * 0.19f
        val coreRy = height * 0.24f

        val isBackground = BooleanArray(total)
        val queue = IntArray(total)
        var head = 0
        var tail = 0

        for (seedIdx in borderSeeds) {
            if (!isBackground[seedIdx]) {
                val c = pixels[seedIdx]
                if (minColorDistanceToRefs(c, refColors) <= baseColorDistThreshold * 1.25f) {
                    isBackground[seedIdx] = true
                    queue[tail++] = seedIdx
                }
            }
        }

        val dx = intArrayOf(1, -1, 0, 0)
        val dy = intArrayOf(0, 0, 1, -1)

        while (head < tail) {
            val cur = queue[head++]
            val cx = cur % width
            val cy = cur / width
            val curColor = pixels[cur]

            for (dir in 0 until 4) {
                val nx = cx + dx[dir]
                val ny = cy + dy[dir]
                if (nx < 0 || nx >= width || ny < 0 || ny >= height) continue
                val nIdx = ny * width + nx
                if (isBackground[nIdx]) continue

                // Preserve inner face oval unless pixel is virtually identical to border backdrop
                val normX = (nx - coreCx) / coreRx
                val normY = (ny - coreCy) / coreRy
                val inFaceCore = (normX * normX + normY * normY) <= 1.0f

                val nextColor = pixels[nIdx]
                val refDist = minColorDistanceToRefs(nextColor, refColors)
                val stepDist = perceptualColorDistance(curColor, nextColor)

                val effectiveRefThreshold = if (inFaceCore) baseColorDistThreshold * 0.45f else baseColorDistThreshold
                val effectiveStepThreshold = if (inFaceCore) neighborStepThreshold * 0.55f else neighborStepThreshold

                if (refDist <= effectiveRefThreshold && stepDist <= effectiveStepThreshold) {
                    isBackground[nIdx] = true
                    queue[tail++] = nIdx
                }
            }
        }

        // Convert boolean mask to alpha (0..255) and apply 2-pass 3x3 edge feathering for crisp silhouette
        var alpha = IntArray(total) { i -> if (isBackground[i]) 0 else 255 }
        repeat(2) {
            val smoothed = IntArray(total)
            for (y in 0 until height) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val idx = rowOff + x
                    val curA = alpha[idx]
                    // Only feather pixels near the foreground/background boundary
                    var hasDiff = false
                    var sum = 0
                    var count = 0
                    for (ky in max(0, y - 1)..min(height - 1, y + 1)) {
                        val kRow = ky * width
                        for (kx in max(0, x - 1)..min(width - 1, x + 1)) {
                            val a = alpha[kRow + kx]
                            if (abs(a - curA) > 40) hasDiff = true
                            sum += a
                            count++
                        }
                    }
                    smoothed[idx] = if (hasDiff && count > 0) sum / count else curA
                }
            }
            alpha = smoothed
        }
        return alpha
    }

    /**
     * Compresses processed portrait bitmap strictly under [MAX_PROFILE_BYTES] (< 250 KB)
     * plus a lightweight 96x96 thumbnail for instant list scrolling.
     */
    fun compressForFirestore(
        bitmap: Bitmap,
        preferTransparency: Boolean
    ): ProcessedProfilePhoto {
        val scaledMain = if (bitmap.width > MAX_PROFILE_DIMENSION || bitmap.height > MAX_PROFILE_DIMENSION) {
            Bitmap.createScaledBitmap(bitmap, MAX_PROFILE_DIMENSION, MAX_PROFILE_DIMENSION, true)
        } else {
            bitmap
        }

        var working = scaledMain
        var outBytes: ByteArray
        var usedTransparency = preferTransparency

        if (preferTransparency) {
            outBytes = encodeBitmap(working, Bitmap.CompressFormat.PNG, 100)
            var dim = working.width
            while (outBytes.size > MAX_PROFILE_BYTES && dim > 180) {
                dim = (dim * 0.8f).roundToInt().coerceAtLeast(180)
                val resized = Bitmap.createScaledBitmap(scaledMain, dim, dim, true)
                if (working !== scaledMain && working !== bitmap) working.recycle()
                working = resized
                outBytes = encodeBitmap(working, Bitmap.CompressFormat.PNG, 100)
            }
            if (outBytes.size > MAX_PROFILE_BYTES) {
                // Fallback to crisp white JPEG if PNG still exceeds Firestore cap
                val whiteFlattened = flattenOnColor(working, Color.WHITE)
                outBytes = compressJpegUnderLimit(whiteFlattened, MAX_PROFILE_BYTES)
                whiteFlattened.recycle()
                usedTransparency = false
            }
        } else {
            outBytes = compressJpegUnderLimit(working, MAX_PROFILE_BYTES)
            usedTransparency = false
        }

        val thumbBmp = Bitmap.createScaledBitmap(working, THUMBNAIL_DIMENSION, THUMBNAIL_DIMENSION, true)
        val thumbBytes = if (usedTransparency) {
            encodeBitmap(thumbBmp, Bitmap.CompressFormat.PNG, 100)
        } else {
            compressJpegUnderLimit(thumbBmp, 28 * 1024)
        }
        thumbBmp.recycle()

        val finalW = working.width
        val finalH = working.height
        if (working !== scaledMain && working !== bitmap) working.recycle()
        if (scaledMain !== bitmap) scaledMain.recycle()

        return ProcessedProfilePhoto(
            photoBase64 = Base64.encodeToString(outBytes, Base64.NO_WRAP),
            thumbnailBase64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP),
            widthPx = finalW,
            heightPx = finalH,
            byteSize = outBytes.size,
            hasTransparency = usedTransparency
        )
    }

    private fun compressJpegUnderLimit(bmp: Bitmap, maxBytes: Int): ByteArray {
        var quality = 86
        var bytes = encodeBitmap(bmp, Bitmap.CompressFormat.JPEG, quality)
        while (bytes.size > maxBytes && quality > 42) {
            quality -= 8
            bytes = encodeBitmap(bmp, Bitmap.CompressFormat.JPEG, quality)
        }
        return bytes
    }

    private fun encodeBitmap(bmp: Bitmap, format: Bitmap.CompressFormat, quality: Int): ByteArray {
        val baos = ByteArrayOutputStream()
        bmp.compress(format, quality, baos)
        return baos.toByteArray()
    }

    private fun flattenOnColor(src: Bitmap, bgColor: Int): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(bgColor)
        c.drawBitmap(src, 0f, 0f, null)
        return out
    }

    private fun minColorDistanceToRefs(pixel: Int, refs: IntArray): Float {
        var best = Float.MAX_VALUE
        for (ref in refs) {
            val d = perceptualColorDistance(pixel, ref)
            if (d < best) best = d
        }
        return best
    }

    private fun perceptualColorDistance(c1: Int, c2: Int): Float {
        val r1 = (c1 ushr 16) and 0xFF
        val g1 = (c1 ushr 8) and 0xFF
        val b1 = c1 and 0xFF
        val r2 = (c2 ushr 16) and 0xFF
        val g2 = (c2 ushr 8) and 0xFF
        val b2 = c2 and 0xFF
        val rMean = (r1 + r2) * 0.5f
        val dr = (r1 - r2).toFloat()
        val dg = (g1 - g2).toFloat()
        val db = (b1 - b2).toFloat()
        val wr = 2f + rMean / 256f
        val wg = 4f
        val wb = 2f + (255f - rMean) / 256f
        return sqrt((wr * dr * dr + wg * dg * dg + wb * db * db) / 8f)
    }
}
