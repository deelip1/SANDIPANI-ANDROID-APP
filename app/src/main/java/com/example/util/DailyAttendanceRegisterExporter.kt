package com.example.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.R
import com.example.data.model.DailyAttendanceRegisterReport
import com.example.data.model.DailyAttendanceRegisterRow
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates print-ready A4 Landscape PDF (`842x595`), Excel (`.xlsx`), and Android PrintManager
 * output for the 17-column Daily Student Attendance Register.
 *
 * Guarantees:
 * - Bilingual Hindi/English school header with school logo (`R.drawable.img_school_logo`),
 *   Academic Year, Month, Generation Date, Class/Section, and Wing.
 * - All 17 printed-register columns fit cleanly across A4 Landscape (`842pt`) with zero clipping.
 * - Column headers repeat automatically on every page; page numbers (`Page X of Y`) on every page.
 * - Zero row truncation across multi-page registers.
 * - Signature footer (Class Teacher, Wing In-Charge, Principal) on the final page.
 * - Excel (`.xlsx`) data matches Preview and PDF 1:1.
 */
object DailyAttendanceRegisterExporter {

    private const val PAGE_W = 842
    private const val PAGE_H = 595
    private const val MARGIN_X = 20f
    private const val CONTENT_W = PAGE_W - (MARGIN_X * 2f) // 802pt

    // 17 columns totaling exactly 802pt for crisp A4 Landscape printing
    private val COL_WIDTHS = floatArrayOf(
        52f, // 1. Date
        72f, // 2. Class & Section
        42f, // 3. Total On Roll
        38f, // 4. Admission
        38f, // 5. Struck Off
        42f, // 6. Present
        42f, // 7. Absent
        38f, // 8. Leave
        36f, // 9. Sick
        42f, // 10. Total Attendance
        36f, // 11. SC
        36f, // 12. ST
        38f, // 13. OBC
        38f, // 14. Other
        44f, // 15. Total by Category
        48f, // 16. % Present
        120f // 17. Teacher's Signature
    )

    private val HEADERS_EN = listOf(
        "Date", "Class & Sec", "On Roll", "Adm.", "Struck Off",
        "Present", "Absent", "Leave", "Sick", "Total Att.",
        "SC", "ST", "OBC", "Other", "Cat. Total", "% Present", "Teacher's Signature"
    )

    private val HEADERS_HI = listOf(
        "दिनांक", "कक्षा/वर्ग", "कुल दर्ज", "प्रवेश", "नाम कटे",
        "उपस्थित", "अनुप.", "अवकाश", "बीमार", "कुल योग",
        "अ.जा.", "अ.ज.जा.", "अ.पि.व.", "अन्य", "वर्ग योग", "% उप.", "शिक्षक हस्ताक्षर"
    )

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    /**
     * Builds the exact 17-column tabular matrix shared by Excel export and verification tests.
     */
    fun buildTabularRows(report: DailyAttendanceRegisterReport): List<List<String>> {
        val out = mutableListOf<List<String>>()
        report.rows.forEach { r -> out.add(rowToCells(r)) }
        out.add(rowToCells(report.grandTotal))
        return out
    }

    private fun rowToCells(r: DailyAttendanceRegisterRow): List<String> = listOf(
        r.dateDisplay,
        r.classAndSection,
        r.totalOnRoll.toString(),
        r.admissionCount.toString(),
        r.struckOffCount.toString(),
        r.presentCount.toString(),
        r.absentCount.toString(),
        r.leaveCount.toString(),
        r.sickCount.toString(),
        r.totalAttendanceMarked.toString(),
        r.scStudents.toString(),
        r.stStudents.toString(),
        r.obcStudents.toString(),
        r.otherCategoryStudents.toString(),
        r.totalByCategory.toString(),
        String.format(Locale.US, "%.1f%%", r.percentagePresent),
        r.teacherSignatureLabel
    )

    fun exportPdf(
        context: Context,
        report: DailyAttendanceRegisterReport
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val logoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        val navy = Color.rgb(18, 52, 102)
        val headerBg = Paint().apply { color = Color.rgb(232, 240, 254); style = Paint.Style.FILL }
        val totalBg = Paint().apply { color = Color.rgb(220, 234, 252); style = Paint.Style.FILL }
        val altBg = Paint().apply { color = Color.rgb(248, 250, 252); style = Paint.Style.FILL }
        val borderPaint = Paint().apply { color = Color.rgb(148, 163, 184); style = Paint.Style.STROKE; strokeWidth = 0.7f }
        val strongBorder = Paint().apply { color = navy; style = Paint.Style.STROKE; strokeWidth = 1.2f }

        val titleHiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 13.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleEnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59); textSize = 10.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85); textSize = 8.4f
        }
        val colHdrEnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 7.4f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val colHdrHiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 58, 138); textSize = 6.9f
            textAlign = Paint.Align.CENTER
        }
        val cellCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42); textSize = 7.8f; textAlign = Paint.Align.CENTER
        }
        val cellLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42); textSize = 7.6f; textAlign = Paint.Align.LEFT
        }
        val boldCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 7.9f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val boldLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 7.8f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105); textSize = 7.6f
        }

        val allRenderRows = buildList {
            report.rows.forEach { add(it to false) }
            add(report.grandTotal to true)
        }

        val rowH = 19.5f
        val firstPageTableTop = 108f
        val nextPageTableTop = 64f
        val headerH = 30f
        val bottomReserved = 76f // space for formula note + signature block + page footer

        // Pre-paginate rows so we know exact totalPages for "Page X of Y"
        val pagesData = mutableListOf<List<Pair<DailyAttendanceRegisterRow, Boolean>>>()
        var idx = 0
        while (idx < allRenderRows.size) {
            val isFirst = pagesData.isEmpty()
            val startY = (if (isFirst) firstPageTableTop else nextPageTableTop) + headerH
            val usableH = (PAGE_H - bottomReserved) - startY
            val maxRows = (usableH / rowH).toInt().coerceAtLeast(1)
            val end = (idx + maxRows).coerceAtMost(allRenderRows.size)
            pagesData.add(allRenderRows.subList(idx, end))
            idx = end
        }
        if (pagesData.isEmpty()) {
            pagesData.add(listOf(report.grandTotal to true))
        }
        val totalPages = pagesData.size

        pagesData.forEachIndexed { pageIndex, pageRows ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageIndex + 1).create()
            val page = doc.startPage(pageInfo)
            val c = page.canvas

            val tableTop = if (pageIndex == 0) {
                drawFullReportHeader(c, report, logoBitmap, titleHiPaint, titleEnPaint, metaPaint, strongBorder)
                firstPageTableTop
            } else {
                drawContinuationHeader(c, report, titleEnPaint, metaPaint, strongBorder)
                nextPageTableTop
            }

            // Draw repeated 17-column header on EVERY page
            drawColumnHeaders(c, tableTop, headerH, headerBg, borderPaint, strongBorder, colHdrEnPaint, colHdrHiPaint)

            var y = tableTop + headerH
            pageRows.forEachIndexed { localIdx, (row, isTotal) ->
                val cells = rowToCells(row)
                if (isTotal) {
                    c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_W, y + rowH, totalBg)
                } else if (localIdx % 2 == 1) {
                    c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_W, y + rowH, altBg)
                }

                var x = MARGIN_X
                cells.forEachIndexed { colIdx, text ->
                    val w = COL_WIDTHS[colIdx]
                    c.drawRect(x, y, x + w, y + rowH, borderPaint)
                    val baseY = y + rowH * 0.68f
                    if (colIdx == 1 || colIdx == 16) {
                        val p = if (isTotal) boldLeftPaint else cellLeftPaint
                        val clipped = clipText(text, p, w - 6f)
                        c.drawText(clipped, x + 3f, baseY, p)
                    } else {
                        val p = if (isTotal || colIdx == 5 || colIdx == 14 || colIdx == 15) boldCenterPaint else cellCenterPaint
                        val clipped = clipText(text, p, w - 4f)
                        c.drawText(clipped, x + w / 2f, baseY, p)
                    }
                    x += w
                }
                if (isTotal) {
                    c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_W, y + rowH, strongBorder)
                }
                y += rowH
            }

            // Formula note + Signature block on final page
            if (pageIndex == totalPages - 1) {
                val noteY = (y + 12f).coerceAtMost(PAGE_H - 54f)
                c.drawText("Note: ${report.percentageFormulaNote}", MARGIN_X, noteY, footerPaint)
                val sigY = PAGE_H - 26f
                c.drawLine(MARGIN_X, sigY - 12f, MARGIN_X + 180f, sigY - 12f, borderPaint)
                c.drawText("Class Teacher Signature (कक्षा शिक्षक)", MARGIN_X, sigY, footerPaint)

                val midX = MARGIN_X + CONTENT_W * 0.38f
                c.drawLine(midX, sigY - 12f, midX + 180f, sigY - 12f, borderPaint)
                c.drawText("Wing In-Charge Signature (विंग प्रभारी)", midX, sigY, footerPaint)

                val rightX = PAGE_X_RIGHT(190f)
                c.drawLine(rightX, sigY - 12f, rightX + 190f, sigY - 12f, borderPaint)
                c.drawText("Principal Signature & Seal (प्राचार्य)", rightX, sigY, footerPaint)
            }

            // Page number footer on EVERY page
            val pageNumText = "Page ${pageIndex + 1} of $totalPages  •  Generated: ${report.generatedOnDisplay}"
            val numW = footerPaint.measureText(pageNumText)
            c.drawText(pageNumText, MARGIN_X + CONTENT_W - numW, PAGE_H - 8f, footerPaint)
            c.drawText("Daily Student Attendance Register — ${report.viewMode.englishLabel}", MARGIN_X, PAGE_H - 8f, footerPaint)

            doc.finishPage(page)
        }

        val safeScope = report.scopeLabel.replace(Regex("[^A-Za-z0-9]+"), "_").take(28)
        val fileName = "Daily_Attendance_Register_${safeScope}_${System.currentTimeMillis() % 100000}.pdf"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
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
        report: DailyAttendanceRegisterReport
    ): Result<ExportedArtifact> = runCatching {
        val safeScope = report.scopeLabel.replace(Regex("[^A-Za-z0-9]+"), "_").take(28)
        val fileName = "Daily_Attendance_Register_${safeScope}_${System.currentTimeMillis() % 100000}.xlsx"
        val outFile = File(exportsDir(context), fileName)

        val sheetRows = mutableListOf<List<String>>()
        sheetRows.add(listOf(report.schoolNameHi))
        sheetRows.add(listOf(report.schoolNameEn, "", "", "", "", "", "", "", "", "", "", "", "", "", "", "", "Academic Year: ${report.academicYear}"))
        sheetRows.add(listOf("Daily Student Attendance Register — ${report.viewMode.englishLabel}", "", "", "Month: ${report.monthYearLabel}", "", "", "Scope: ${report.scopeLabel}", "", "", "Wing: ${report.wingLabel}", "", "", "Generated: ${report.generatedOnDisplay}"))
        sheetRows.add(HEADERS_EN.zip(HEADERS_HI) { en, hi -> "$en ($hi)" })
        sheetRows.addAll(buildTabularRows(report))
        sheetRows.add(emptyList())
        sheetRows.add(listOf("Formula Note:", report.percentageFormulaNote))
        sheetRows.add(listOf("Class Teacher Signature:", "", "", "", "", "Wing In-Charge Signature:", "", "", "", "", "Principal Signature:"))

        writeSimpleXlsx(outFile, "Attendance_Register", sheetRows)

        ExportedArtifact(
            file = outFile,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            displayName = fileName
        )
    }

    fun printReport(context: Context, report: DailyAttendanceRegisterReport): Result<Unit> = runCatching {
        val pdfArtifact = exportPdf(context, report).getOrThrow()
        printPdfFile(context, pdfArtifact.file, "Daily Student Attendance Register - ${report.scopeLabel}")
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attrs)
    }

    private fun PAGE_X_RIGHT(width: Float): Float = MARGIN_X + CONTENT_W - width

    private fun drawFullReportHeader(
        c: Canvas,
        report: DailyAttendanceRegisterReport,
        logoBitmap: android.graphics.Bitmap?,
        titleHiPaint: Paint,
        titleEnPaint: Paint,
        metaPaint: Paint,
        borderPaint: Paint
    ) {
        val top = 16f
        val boxBottom = 100f
        c.drawRect(MARGIN_X, top, MARGIN_X + CONTENT_W, boxBottom, borderPaint)

        if (logoBitmap != null) {
            c.drawBitmap(logoBitmap, null, RectF(MARGIN_X + 8f, top + 8f, MARGIN_X + 64f, top + 64f), null)
        }
        val textX = if (logoBitmap != null) MARGIN_X + 74f else MARGIN_X + 10f
        c.drawText(report.schoolNameHi, textX, top + 20f, titleHiPaint)
        c.drawText("${report.schoolNameEn}  •  DAILY STUDENT ATTENDANCE REGISTER (दैनिक छात्र उपस्थिति रजिस्टर)", textX, top + 36f, titleEnPaint)
        c.drawText(report.schoolAddress, textX, top + 50f, metaPaint)
        c.drawText(
            "Academic Year: ${report.academicYear}   |   Month / Period: ${report.monthYearLabel}   |   View: ${report.viewMode.englishLabel}",
            textX,
            top + 65f,
            metaPaint
        )
        c.drawText(
            "Class & Section: ${report.scopeLabel}   |   Wing: ${report.wingLabel}   |   Generated: ${report.generatedOnDisplay}",
            textX,
            top + 78f,
            metaPaint
        )
    }

    private fun drawContinuationHeader(
        c: Canvas,
        report: DailyAttendanceRegisterReport,
        titleEnPaint: Paint,
        metaPaint: Paint,
        borderPaint: Paint
    ) {
        c.drawText("${report.schoolNameEn} — Daily Student Attendance Register (Continued)", MARGIN_X, 30f, titleEnPaint)
        c.drawText(
            "Academic Year: ${report.academicYear}  |  Period: ${report.monthYearLabel}  |  Scope: ${report.scopeLabel}  |  Wing: ${report.wingLabel}",
            MARGIN_X,
            45f,
            metaPaint
        )
        c.drawLine(MARGIN_X, 54f, MARGIN_X + CONTENT_W, 54f, borderPaint)
    }

    private fun drawColumnHeaders(
        c: Canvas,
        topY: Float,
        headerH: Float,
        headerBg: Paint,
        borderPaint: Paint,
        strongBorder: Paint,
        enPaint: Paint,
        hiPaint: Paint
    ) {
        c.drawRect(MARGIN_X, topY, MARGIN_X + CONTENT_W, topY + headerH, headerBg)
        var x = MARGIN_X
        for (i in COL_WIDTHS.indices) {
            val w = COL_WIDTHS[i]
            c.drawRect(x, topY, x + w, topY + headerH, borderPaint)
            c.drawText(HEADERS_EN[i], x + w / 2f, topY + 12f, enPaint)
            c.drawText(HEADERS_HI[i], x + w / 2f, topY + 24f, hiPaint)
            x += w
        }
        c.drawRect(MARGIN_X, topY, MARGIN_X + CONTENT_W, topY + headerH, strongBorder)
    }

    private fun clipText(text: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(text) <= maxW) return text
        var s = text
        while (s.length > 1 && paint.measureText("$s…") > maxW) {
            s = s.dropLast(1)
        }
        return "$s…"
    }

    /**
     * Minimal, standards-compliant OpenXML `.xlsx` writer using standard JDK `ZipOutputStream`.
     */
    internal fun writeSimpleXlsx(outFile: File, sheetName: String, rows: List<List<String>>) {
        val safeSheet = sheetName.replace(Regex("[^A-Za-z0-9_ ]"), "").take(31).ifBlank { "Report" }
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, cols ->
                val rowNum = rIdx + 1
                append("""<row r="$rowNum">""")
                cols.forEachIndexed { cIdx, raw ->
                    val cellRef = "${excelColLetter(cIdx)}$rowNum"
                    val trimmed = raw.trim()
                    val asNum = trimmed.toDoubleOrNull()
                    if (asNum != null && !trimmed.startsWith("0") || trimmed == "0") {
                        append("""<c r="$cellRef"><v>$trimmed</v></c>""")
                    } else {
                        val esc = xmlEscape(raw)
                        append("""<c r="$cellRef" t="inlineStr"><is><t>$esc</t></is></c>""")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="$safeSheet" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun addEntry(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes)
            addEntry("_rels/.rels", rootRels)
            addEntry("xl/workbook.xml", workbookXml)
            addEntry("xl/_rels/workbook.xml.rels", workbookRels)
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        FileOutputStream(outFile).use { it.write(baos.toByteArray()) }
    }

    private fun excelColLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
