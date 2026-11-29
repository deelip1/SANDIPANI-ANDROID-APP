package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.AttendanceStatus
import com.example.data.model.Student
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

enum class QrScanOutcome {
    SAVING,
    MARKED,
    ALREADY_MARKED,
    LOCKED,
    PERMISSION_DENIED,
    NOT_FOUND,
    ERROR
}

data class QrScanLogItem(
    val id: String,
    val rawCode: String,
    val student: Student?,
    val targetStatus: AttendanceStatus,
    val outcome: QrScanOutcome,
    val message: String,
    val timestampLabel: String
)

/**
 * Pure-Kotlin QR Code payload builder, ISO/IEC 18004 QR matrix encoder,
 * and multi-format ID card resolver supporting:
 * 1. Official Sandipani Student ID QR payload: `SVPSV|ID=<docId>|SCH=<scholarNo>|CLS=<class>|SEC=<sec>`
 * 2. Legacy/printed Code-128B Student ID barcode: `SVPSV-<scholarNo|pen|samagra|clsSec-roll>`
 * 3. JSON QR payloads: `{"studentId":"..."}` / `{"id":"..."}` / `{"scholarNo":"..."}`
 * 4. Raw Student document ID, Scholar No., PEN Number, Samagra ID, or Aadhaar Number.
 */
object QrAttendanceHelper {

    private const val QR_PREFIX = "SVPSV|"

    fun buildStudentQrPayload(student: Student): String {
        val cleanId = sanitizeToken(student.id)
        val cleanScholar = sanitizeToken(student.scholarNo)
        val cleanCls = sanitizeToken(student.className)
        val cleanSec = sanitizeToken(student.section)
        return buildString {
            append(QR_PREFIX)
            append("ID=").append(cleanId)
            if (cleanScholar.isNotBlank()) append("|SCH=").append(cleanScholar)
            if (cleanCls.isNotBlank()) append("|CLS=").append(cleanCls)
            if (cleanSec.isNotBlank()) append("|SEC=").append(cleanSec)
        }
    }

    /**
     * Encodes [content] into a square boolean QR matrix (`true` = dark module, `false` = light).
     * Runs on pure JVM with zero Android runtime dependencies so it works in Compose Canvas,
     * PDF/PNG generation, and JVM unit tests.
     */
    fun encodeQrMatrix(content: String, minSize: Int = 25): Array<BooleanArray> {
        val safeContent = content.trim().ifBlank { "SVPSV|ID=UNKNOWN" }
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1
        )
        val bitMatrix = QRCodeWriter().encode(
            safeContent,
            BarcodeFormat.QR_CODE,
            minSize,
            minSize,
            hints
        )
        val width = bitMatrix.width
        val height = bitMatrix.height
        return Array(height) { y ->
            BooleanArray(width) { x -> bitMatrix.get(x, y) }
        }
    }

    /**
     * Renders a crisp, scanner-friendly black-on-white QR Code [Bitmap] for printed/exported ID cards.
     */
    fun renderQrBitmap(content: String, sizePx: Int = 240): Bitmap {
        val safeSize = sizePx.coerceAtLeast(96)
        val matrix = encodeQrMatrix(content, minSize = safeSize)
        val h = matrix.size
        val w = if (h > 0) matrix[0].size else 1
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val row = matrix[y]
            val rowOffset = y * w
            for (x in 0 until w) {
                pixels[rowOffset + x] = if (row[x]) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    /**
     * Resolves a scanned QR code or Code-128B barcode string to the matching [Student]
     * from the active school roster.
     */
    fun resolveStudentFromQrCode(rawValue: String, students: List<Student>): Student? {
        val trimmed = rawValue.trim()
        if (trimmed.isBlank() || students.isEmpty()) return null

        // 1. Official structured SVPSV|... QR format
        if (trimmed.startsWith(QR_PREFIX, ignoreCase = true)) {
            val fields = parsePipeFields(trimmed.substring(QR_PREFIX.length))
            val idVal = fields["ID"].orEmpty()
            val schVal = fields["SCH"].orEmpty()
            val clsVal = fields["CLS"].orEmpty()
            val secVal = fields["SEC"].orEmpty()

            if (idVal.isNotBlank()) {
                students.firstOrNull { it.id.equals(idVal, ignoreCase = true) }?.let { return it }
            }
            if (schVal.isNotBlank()) {
                val scholarMatches = students.filter {
                    it.scholarNo.trim().equals(schVal, ignoreCase = true)
                }
                if (scholarMatches.size == 1) return scholarMatches.first()
                if (scholarMatches.size > 1 && clsVal.isNotBlank()) {
                    scholarMatches.firstOrNull {
                        it.className.equals(clsVal, ignoreCase = true) &&
                            (secVal.isBlank() || it.section.equals(secVal, ignoreCase = true))
                    }?.let { return it }
                }
                scholarMatches.firstOrNull()?.let { return it }
            }
        }

        // 2. JSON QR payload fallback: {"studentId":"..."} / {"id":"..."} / {"scholarNo":"..."}
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            extractJsonField(trimmed, "studentId")?.let { id ->
                students.firstOrNull { it.id.equals(id, ignoreCase = true) }?.let { return it }
            }
            extractJsonField(trimmed, "id")?.let { id ->
                students.firstOrNull { it.id.equals(id, ignoreCase = true) }?.let { return it }
            }
            extractJsonField(trimmed, "scholarNo")?.let { sch ->
                students.firstOrNull { it.scholarNo.trim().equals(sch, ignoreCase = true) }?.let { return it }
            }
        }

        // 3. Match exact generated Student ID Card Code-128B barcode (e.g., SVPSV-2026-412)
        students.firstOrNull {
            BarcodeGenerator.buildStudentBarcodeValue(it).equals(trimmed, ignoreCase = true)
        }?.let { return it }

        // 4. Strip optional SVPSV- prefix and match direct IDs (doc ID, Scholar No, PEN, Samagra, Aadhaar)
        val normalizedToken = if (trimmed.startsWith("SVPSV-", ignoreCase = true)) {
            trimmed.substring(6).trim()
        } else {
            trimmed
        }
        if (normalizedToken.isBlank()) return null

        return students.firstOrNull { it.id.equals(normalizedToken, ignoreCase = true) }
            ?: students.firstOrNull { it.scholarNo.isNotBlank() && it.scholarNo.trim().equals(normalizedToken, ignoreCase = true) }
            ?: students.firstOrNull { it.penNumber.isNotBlank() && it.penNumber.trim().equals(normalizedToken, ignoreCase = true) }
            ?: students.firstOrNull { it.samagraId.isNotBlank() && it.samagraId.trim().equals(normalizedToken, ignoreCase = true) }
            ?: students.firstOrNull { it.aadhaarNumber.isNotBlank() && it.aadhaarNumber.trim().equals(normalizedToken, ignoreCase = true) }
    }

    private fun parsePipeFields(body: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        body.split("|").forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0 && idx < part.length - 1) {
                val key = part.substring(0, idx).trim().uppercase()
                val value = part.substring(idx + 1).trim()
                if (key.isNotBlank() && value.isNotBlank()) {
                    map[key] = value
                }
            }
        }
        return map
    }

    private fun extractJsonField(json: String, key: String): String? {
        val regex = Regex("\"$key\"\\s*:\\s*\"([^\"]+)\"")
        return regex.find(json)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun sanitizeToken(raw: String): String =
        raw.trim().replace("|", "").replace("=", "").take(48)
}
