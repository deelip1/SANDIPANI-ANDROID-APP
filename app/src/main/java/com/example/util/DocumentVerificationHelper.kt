package com.example.util

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportAuditContext(
    val downloadedByName: String = "अधिकृत विद्यालय स्टाफ",
    val downloadedByRole: String = "SCHOOL_STAFF",
    val downloadedByUid: String = "",
    val documentScope: String = "",
    val academicSession: String = "2026-27",
    val timestampMillis: Long = System.currentTimeMillis()
)

/**
 * Generates deterministic SHA-256 document verification IDs and bilingual internal-use
 * accountability watermarks across all exported PDFs, HTML printouts, Excel registers, and JSONs.
 */
object DocumentVerificationHelper {

    fun computeVerificationRef(payloadSeed: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(payloadSeed.toByteArray(Charsets.UTF_8))
        val hex = digest.take(6).joinToString("") { "%02X".format(it) }
        return "DOC-$hex"
    }

    fun formatTimestamp(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.ENGLISH)
        return sdf.format(Date(timestampMillis))
    }

    fun buildWatermarkLine(
        documentType: String,
        audit: ExportAuditContext = ExportAuditContext(),
        payloadFingerprintSeed: String = "${documentType}|${audit.documentScope}|${audit.academicSession}|${audit.timestampMillis}"
    ): String {
        val refId = computeVerificationRef(payloadFingerprintSeed)
        val actor = audit.downloadedByName.trim().ifBlank { "अधिकृत स्टाफ" }
        val role = audit.downloadedByRole.trim().ifBlank { "STAFF" }
        val timeStr = formatTimestamp(audit.timestampMillis)
        return "Internal School Record • $documentType • Downloaded by $actor ($role) • $timeStr • Ref: $refId • Do Not Share Publicly"
    }

    fun buildWatermarkHtmlFooter(
        documentType: String,
        audit: ExportAuditContext = ExportAuditContext(),
        payloadFingerprintSeed: String = "${documentType}|${audit.documentScope}|${audit.academicSession}|${audit.timestampMillis}"
    ): String {
        val line = buildWatermarkLine(documentType, audit, payloadFingerprintSeed)
        val escaped = line
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        return "<div style=\"margin-top:8px;padding-top:4px;border-top:1px dashed #94a3b8;font-size:8.5pt;color:#475569;text-align:center;\">$escaped</div>"
    }

    fun drawCanvasWatermarkFooter(
        canvas: Canvas,
        pageWidth: Float,
        baselineY: Float,
        scale: Float = 1f,
        typeface: Typeface = Typeface.DEFAULT,
        documentType: String,
        audit: ExportAuditContext = ExportAuditContext(),
        payloadFingerprintSeed: String = "${documentType}|${audit.documentScope}|${audit.academicSession}|${audit.timestampMillis}"
    ) {
        val text = buildWatermarkLine(documentType, audit, payloadFingerprintSeed)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(90, 102, 118)
            textSize = 7.4f * scale
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
        }
        val maxW = pageWidth - 32f * scale
        var clipped = text
        while (clipped.length > 24 && paint.measureText(clipped) > maxW) {
            clipped = clipped.dropLast(4) + "..."
        }
        canvas.drawText(clipped, pageWidth / 2f, baselineY, paint)
    }
}
