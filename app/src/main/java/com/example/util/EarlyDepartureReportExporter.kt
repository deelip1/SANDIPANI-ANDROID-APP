package com.example.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.R
import com.example.data.model.EarlyDepartureReportType
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.StudentEarlyDepartureRecord
import java.io.File
import java.io.FileOutputStream

/**
 * Generates print-ready A4 Landscape PDF (`842x595`), Excel (`.xlsx`), and Android PrintManager
 * output for all 7 Student Early Departure & Return reports (Part 3).
 *
 * Includes all mandatory columns:
 * 1. Student Name & Admission No
 * 2. Class & Section
 * 3. Date (DD-MM-YYYY)
 * 4. Original Attendance Status
 * 5. Departure Time (IST)
 * 6. Reason for Early Departure
 * 7. Parent / Guardian Name
 * 8. Collecting Person's Relationship & Mobile
 * 9. Return Time (if returned) / Current Status
 * 10. Recorded By Staff
 * 11. Verification / Approval Info
 */
object EarlyDepartureReportExporter {

    private const val PAGE_W = 842
    private const val PAGE_H = 595
    private const val MARGIN_X = 20f
    private const val CONTENT_W = PAGE_W - (MARGIN_X * 2f) // 802pt

    private val COL_WIDTHS = floatArrayOf(
        108f, // Student & Adm No
        52f,  // Class & Sec
        56f,  // Date
        52f,  // Orig. Att.
        54f,  // Dep. Time
        94f,  // Reason
        84f,  // Parent/Guardian
        84f,  // Collector & Mobile
        78f,  // Return Time / Status
        70f,  // Recorded By
        70f   // Approval / Verification
    )

    private val HEADERS = listOf(
        "Student & Adm No",
        "Class",
        "Date",
        "Att. Status",
        "Dep. Time",
        "Reason",
        "Parent / Guardian",
        "Collector & Rel.",
        "Return Time / Status",
        "Recorded By",
        "Verification / Approval"
    )

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun buildTabularRows(records: List<StudentEarlyDepartureRecord>): List<List<String>> =
        records.map { rowToCells(it) }

    private fun rowToCells(r: StudentEarlyDepartureRecord): List<String> {
        val studentCol = if (r.admissionNo.isNotBlank()) "${r.studentName} (${r.admissionNo})" else r.studentName
        val classCol = "${r.className}-${r.section}"
        val dateCol = DailyAttendanceRegisterEngine.formatDateDdMmYyyy(r.dateIso)
        val returnCol = when {
            r.isReturnedToday -> "Returned ${r.returnTimeLabel} (${r.returnedByPersonName.ifBlank { "Guardian" }})"
            r.isPendingApproval -> "Pending Approval"
            r.statusEnum == com.example.data.model.EarlyDepartureStatus.REJECTED -> "Rejected"
            else -> "Not Returned"
        }
        val approvalCol = when {
            r.approvedByName.isNotBlank() -> "${r.verificationEnum.englishLabel} (${r.approvedByName})"
            else -> r.verificationEnum.englishLabel
        }
        val collectorCol = "${r.collectorName} (${r.relationEnum.englishLabel}) ${r.collectorMobile}".trim()
        return listOf(
            studentCol,
            classCol,
            dateCol,
            r.originalAttendanceStatus,
            r.departureTimeLabel.ifBlank { "—" },
            r.displayReason,
            r.parentGuardianName.ifBlank { r.collectorName },
            collectorCol,
            returnCol,
            r.recordedByName.ifBlank { r.recordedByRole },
            approvalCol
        )
    }

    fun exportPdf(
        context: Context,
        reportType: EarlyDepartureReportType,
        records: List<StudentEarlyDepartureRecord>,
        settings: SchoolSettings,
        scopeSubtitle: String
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val logoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        val navy = Color.rgb(18, 52, 102)
        val headerBg = Paint().apply { color = Color.rgb(232, 240, 254); style = Paint.Style.FILL }
        val altBg = Paint().apply { color = Color.rgb(248, 250, 252); style = Paint.Style.FILL }
        val borderPaint = Paint().apply { color = Color.rgb(148, 163, 184); style = Paint.Style.STROKE; strokeWidth = 0.7f }
        val strongBorder = Paint().apply { color = navy; style = Paint.Style.STROKE; strokeWidth = 1.2f }
        val titleHiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleEnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(51, 65, 85); textSize = 8.4f }
        val colHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 7.4f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42); textSize = 7.3f }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(71, 85, 105); textSize = 7.6f }

        val generatedAt = DailyAttendanceRegisterEngine.formatTimestampDdMmYyyyTime()
        val rowH = 22f
        val headerH = 24f
        val firstTop = 98f
        val nextTop = 58f
        val bottomReserved = 64f

        val pages = mutableListOf<List<StudentEarlyDepartureRecord>>()
        var idx = 0
        while (idx < records.size) {
            val startY = (if (pages.isEmpty()) firstTop else nextTop) + headerH
            val maxRows = (((PAGE_H - bottomReserved) - startY) / rowH).toInt().coerceAtLeast(1)
            val end = (idx + maxRows).coerceAtMost(records.size)
            pages.add(records.subList(idx, end))
            idx = end
        }
        if (pages.isEmpty()) pages.add(emptyList())
        val totalPages = pages.size

        pages.forEachIndexed { pageIndex, pageRows ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageIndex + 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas

            val tableTop = if (pageIndex == 0) {
                c.drawRect(MARGIN_X, 16f, MARGIN_X + CONTENT_W, 90f, strongBorder)
                if (logoBitmap != null) {
                    c.drawBitmap(logoBitmap, null, RectF(MARGIN_X + 8f, 22f, MARGIN_X + 60f, 74f), null)
                }
                val tx = if (logoBitmap != null) MARGIN_X + 70f else MARGIN_X + 10f
                c.drawText(settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI }, tx, 34f, titleHiPaint)
                c.drawText("$SCHOOL_FULL_NAME_EN — ${reportType.englishLabel.uppercase()}", tx, 49f, titleEnPaint)
                c.drawText("${reportType.hindiLabel}  |  Scope: $scopeSubtitle  |  Total Records: ${records.size}", tx, 64f, metaPaint)
                c.drawText("Academic Year: ${settings.academicSession}  |  Generated: $generatedAt", tx, 78f, metaPaint)
                firstTop
            } else {
                c.drawText("${reportType.englishLabel} (Continued) — $scopeSubtitle", MARGIN_X, 32f, titleEnPaint)
                c.drawLine(MARGIN_X, 44f, MARGIN_X + CONTENT_W, 44f, strongBorder)
                nextTop
            }

            // Repeated column headers
            c.drawRect(MARGIN_X, tableTop, MARGIN_X + CONTENT_W, tableTop + headerH, headerBg)
            var hx = MARGIN_X
            HEADERS.forEachIndexed { colIdx, label ->
                val w = COL_WIDTHS[colIdx]
                c.drawRect(hx, tableTop, hx + w, tableTop + headerH, borderPaint)
                c.drawText(clipText(label, colHdrPaint, w - 4f), hx + w / 2f, tableTop + 15f, colHdrPaint)
                hx += w
            }
            c.drawRect(MARGIN_X, tableTop, MARGIN_X + CONTENT_W, tableTop + headerH, strongBorder)

            var y = tableTop + headerH
            if (pageRows.isEmpty()) {
                c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_W, y + 26f, borderPaint)
                c.drawText("No early departure records found for the selected filters.", MARGIN_X + 12f, y + 16f, metaPaint)
            } else {
                pageRows.forEachIndexed { localIdx, rec ->
                    if (localIdx % 2 == 1) {
                        c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_W, y + rowH, altBg)
                    }
                    val cells = rowToCells(rec)
                    var cx = MARGIN_X
                    cells.forEachIndexed { colIdx, value ->
                        val w = COL_WIDTHS[colIdx]
                        c.drawRect(cx, y, cx + w, y + rowH, borderPaint)
                        c.drawText(clipText(value, cellPaint, w - 6f), cx + 3f, y + 14f, cellPaint)
                        cx += w
                    }
                    y += rowH
                }
            }

            if (pageIndex == totalPages - 1) {
                val sigY = PAGE_H - 24f
                c.drawLine(MARGIN_X, sigY - 12f, MARGIN_X + 180f, sigY - 12f, borderPaint)
                c.drawText("Class Teacher Signature", MARGIN_X, sigY, footerPaint)
                val rightX = MARGIN_X + CONTENT_W - 190f
                c.drawLine(rightX, sigY - 12f, rightX + 190f, sigY - 12f, borderPaint)
                c.drawText("Principal Signature & Seal", rightX, sigY, footerPaint)
            }

            val pageText = "Page ${pageIndex + 1} of $totalPages  •  $generatedAt"
            c.drawText(pageText, MARGIN_X + CONTENT_W - footerPaint.measureText(pageText), PAGE_H - 8f, footerPaint)
            c.drawText("Note: Early departure preserves original PRESENT attendance status.", MARGIN_X, PAGE_H - 8f, footerPaint)

            doc.finishPage(page)
        }

        val fileName = "Early_Departure_${reportType.name}_${System.currentTimeMillis() % 100000}.pdf"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        logoBitmap?.recycle()

        ExportedArtifact(
            file = outFile,
            mimeType = "application/pdf",
            displayName = fileName
        )
    }

    fun exportExcel(
        context: Context,
        reportType: EarlyDepartureReportType,
        records: List<StudentEarlyDepartureRecord>,
        settings: SchoolSettings,
        scopeSubtitle: String
    ): Result<ExportedArtifact> = runCatching {
        val fileName = "Early_Departure_${reportType.name}_${System.currentTimeMillis() % 100000}.xlsx"
        val outFile = File(exportsDir(context), fileName)

        val rows = mutableListOf<List<String>>()
        rows.add(listOf(settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI }))
        rows.add(listOf("$SCHOOL_FULL_NAME_EN — ${reportType.englishLabel}", "", "", "Scope: $scopeSubtitle", "", "", "Academic Year: ${settings.academicSession}"))
        rows.add(HEADERS)
        rows.addAll(buildTabularRows(records))

        DailyAttendanceRegisterExporter.writeSimpleXlsx(outFile, "Early_Departures", rows)

        ExportedArtifact(
            file = outFile,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            displayName = fileName
        )
    }

    fun printReport(
        context: Context,
        reportType: EarlyDepartureReportType,
        records: List<StudentEarlyDepartureRecord>,
        settings: SchoolSettings,
        scopeSubtitle: String
    ): Result<Unit> = runCatching {
        val pdf = exportPdf(context, reportType, records, settings, scopeSubtitle).getOrThrow()
        DailyAttendanceRegisterExporter.printPdfFile(context, pdf.file, "Early Departure Report - ${reportType.englishLabel}")
    }

    private fun clipText(text: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(text) <= maxW) return text
        var s = text
        while (s.length > 1 && paint.measureText("$s…") > maxW) {
            s = s.dropLast(1)
        }
        return "$s…"
    }
}
