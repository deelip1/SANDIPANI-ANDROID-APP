package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates official PDF, Excel (.xlsx), and CSV exports for the
 * Class-Wise, Section-Wise & Gender-Wise (plus Category-Wise) Enrolled Students Report.
 */
object StudentEnrollmentExportHelper {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun generateEnrollmentReportPdf(
        context: Context,
        schoolName: String,
        summary: SchoolEnrollmentSummary,
        filterSubtitle: String = "सभी कक्षाएं एवं सेक्शन (All Classes & Sections)"
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 Portrait
        val pageHeight = 842
        val margin = 28f
        val contentWidth = pageWidth - margin * 2

        val primaryPaint = Paint().apply { color = Color.rgb(24, 52, 122); isAntiAlias = true }
        val subtotalBgPaint = Paint().apply { color = Color.rgb(227, 236, 255); isAntiAlias = true }
        val grandTotalBgPaint = Paint().apply { color = Color.rgb(24, 52, 122); isAntiAlias = true }
        val lightCardPaint = Paint().apply { color = Color.rgb(244, 247, 254); isAntiAlias = true }
        val altRowPaint = Paint().apply { color = Color.rgb(249, 250, 252); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }

        val headerTitlePaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headerSubPaint = TextPaint().apply {
            color = Color.rgb(226, 232, 240)
            textSize = 8.5f
            isAntiAlias = true
        }
        val tableHeaderPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val cellPaint = TextPaint().apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.2f
            isAntiAlias = true
        }
        val boldCellPaint = TextPaint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val grandCellPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 8.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val kpiValuePaint = TextPaint().apply {
            color = Color.rgb(24, 52, 122)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val kpiLabelPaint = TextPaint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 7.5f
            isAntiAlias = true
        }

        // Columns: Class | Section | Boys | Girls | Other | Total | GEN | OBC | SC | ST | EWS
        val colRatios = floatArrayOf(0.11f, 0.11f, 0.09f, 0.09f, 0.07f, 0.10f, 0.09f, 0.09f, 0.09f, 0.08f, 0.08f)
        val colWidths = colRatios.map { it * contentWidth }
        val headers = listOf("कक्षा\nClass", "सेक्शन\nSec", "बालक\nBoys", "बालिका\nGirls", "अन्य\nOther", "कुल\nTotal", "GEN", "OBC", "SC", "ST", "EWS")

        val dateLabel = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US).format(Date())
        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin

        fun startNextPage() {
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin
        }

        fun drawTableHeader() {
            val h = 28f
            canvas.drawRect(margin, y, pageWidth - margin, y + h, primaryPaint)
            var x = margin
            headers.forEachIndexed { idx, title ->
                val align = if (idx <= 1) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
                drawWrappedText(canvas, title, tableHeaderPaint, x + 3f, y + 4f, (colWidths[idx] - 6f).toInt(), align)
                x += colWidths[idx]
            }
            y += h
        }

        fun drawRow(
            values: List<String>,
            bgPaint: Paint?,
            textPaint: TextPaint,
            rowHeight: Float = 20f
        ) {
            if (y + rowHeight > pageHeight - 48f) {
                startNextPage()
                drawTableHeader()
            }
            if (bgPaint != null) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, bgPaint)
            }
            canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, borderPaint)
            var x = margin
            values.forEachIndexed { idx, v ->
                val align = if (idx <= 1) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
                drawWrappedText(canvas, v, textPaint, x + 3f, y + 4f, (colWidths[idx] - 6f).toInt(), align)
                x += colWidths[idx]
            }
            y += rowHeight
        }

        // Top Official Banner with Official School Crest Logo
        val bannerRect = RectF(margin, y, pageWidth - margin, y + 78f)
        canvas.drawRoundRect(bannerRect, 8f, 8f, primaryPaint)
        val crestBmp = runCatching {
            android.graphics.BitmapFactory.decodeResource(
                context.resources,
                com.example.R.drawable.img_school_logo
            )
        }.getOrNull()
        val textLeftOffset = if (crestBmp != null) 66f else 12f
        val textBoxWidth = (contentWidth - textLeftOffset - 16f).toInt().coerceAtLeast(120)
        if (crestBmp != null) {
            val circleBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawCircle(margin + 34f, y + 39f, 26f, circleBg)
            val logoRect = RectF(margin + 10f, y + 15f, margin + 58f, y + 63f)
            canvas.drawBitmap(crestBmp, null, logoRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            crestBmp.recycle()
        }
        drawWrappedText(
            canvas,
            schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            headerTitlePaint,
            margin + textLeftOffset,
            y + 9f,
            textBoxWidth,
            Layout.Alignment.ALIGN_CENTER
        )
        drawWrappedText(
            canvas,
            "$SCHOOL_FULL_NAME_EN  •  DISE: 23220617504",
            headerSubPaint,
            margin + textLeftOffset,
            y + 27f,
            textBoxWidth,
            Layout.Alignment.ALIGN_CENTER
        )
        drawWrappedText(
            canvas,
            "कक्षा-वार, सेक्शन-वार एवं लिंग-वार नामांकन रिपोर्ट (Class, Section & Gender-Wise Enrollment Report)",
            headerSubPaint,
            margin + textLeftOffset,
            y + 43f,
            textBoxWidth,
            Layout.Alignment.ALIGN_CENTER
        )
        drawWrappedText(
            canvas,
            "$filterSubtitle  |  दिनांक: $dateLabel",
            headerSubPaint,
            margin + textLeftOffset,
            y + 59f,
            textBoxWidth,
            Layout.Alignment.ALIGN_CENTER
        )
        y += 88f

        // KPI Summary Strip
        val kpis = listOf(
            "कुल नामांकित (Total)" to "${summary.grandTotal}",
            "बालक (Boys)" to "${summary.grandBoys} (${formatPct(summary.boysPercent)})",
            "बालिका (Girls)" to "${summary.grandGirls} (${formatPct(summary.girlsPercent)})",
            "कक्षाएं / सेक्शन" to "${summary.totalClasses} / ${summary.totalSections}"
        )
        val kpiWidth = (contentWidth - 18f) / kpis.size
        kpis.forEachIndexed { idx, (label, value) ->
            val left = margin + idx * (kpiWidth + 6f)
            val rect = RectF(left, y, left + kpiWidth, y + 42f)
            canvas.drawRoundRect(rect, 6f, 6f, lightCardPaint)
            canvas.drawRoundRect(rect, 6f, 6f, borderPaint)
            drawWrappedText(canvas, value, kpiValuePaint, left + 4f, y + 6f, (kpiWidth - 8f).toInt(), Layout.Alignment.ALIGN_CENTER)
            drawWrappedText(canvas, label, kpiLabelPaint, left + 4f, y + 25f, (kpiWidth - 8f).toInt(), Layout.Alignment.ALIGN_CENTER)
        }
        y += 52f

        drawTableHeader()

        var rowIndex = 0
        summary.classGroups.forEach { group ->
            group.sections.forEach { sec ->
                drawRow(
                    values = listOf(
                        group.className,
                        "Sec ${sec.section}",
                        sec.boysCount.toString(),
                        sec.girlsCount.toString(),
                        sec.otherCount.toString(),
                        sec.totalCount.toString(),
                        sec.genCount.toString(),
                        sec.obcCount.toString(),
                        sec.scCount.toString(),
                        sec.stCount.toString(),
                        sec.ewsCount.toString()
                    ),
                    bgPaint = if (rowIndex % 2 == 1) altRowPaint else null,
                    textPaint = cellPaint
                )
                rowIndex++
            }
            // Class Subtotal Row
            drawRow(
                values = listOf(
                    "कक्षा ${group.className}",
                    "योग (Total)",
                    group.totalBoys.toString(),
                    group.totalGirls.toString(),
                    group.totalOther.toString(),
                    group.totalStudents.toString(),
                    group.totalGen.toString(),
                    group.totalObc.toString(),
                    group.totalSc.toString(),
                    group.totalSt.toString(),
                    group.totalEws.toString()
                ),
                bgPaint = subtotalBgPaint,
                textPaint = boldCellPaint,
                rowHeight = 21f
            )
        }

        // Grand Total Row
        drawRow(
            values = listOf(
                "महायोग",
                "ALL (${summary.totalSections})",
                summary.grandBoys.toString(),
                summary.grandGirls.toString(),
                summary.grandOther.toString(),
                summary.grandTotal.toString(),
                summary.grandGen.toString(),
                summary.grandObc.toString(),
                summary.grandSc.toString(),
                summary.grandSt.toString(),
                summary.grandEws.toString()
            ),
            bgPaint = grandTotalBgPaint,
            textPaint = grandCellPaint,
            rowHeight = 24f
        )

        y += 26f
        if (y > pageHeight - 40f) {
            startNextPage()
        }
        drawWrappedText(
            canvas,
            "प्राचार्य हस्ताक्षर एवं मुहर (Principal Signature): ________________________",
            boldCellPaint,
            margin,
            y,
            contentWidth.toInt(),
            Layout.Alignment.ALIGN_OPPOSITE
        )

        pdf.finishPage(page)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "Class_Section_Gender_Enrollment_$stamp.pdf"
        val outFile = File(exportsDir(context), fileName)
        outFile.outputStream().use { pdf.writeTo(it) }
        pdf.close()
        ExportedArtifact(outFile, "application/pdf", fileName)
    }

    fun generateEnrollmentReportCsv(
        context: Context,
        summary: SchoolEnrollmentSummary
    ): Result<ExportedArtifact> = runCatching {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for Hindi compatibility in Excel
        val rows = buildTabularRows(summary)
        rows.forEach { row ->
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "Class_Section_Gender_Enrollment_$stamp.csv"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        ExportedArtifact(outFile, "text/csv", fileName)
    }

    fun generateEnrollmentReportXlsx(
        context: Context,
        summary: SchoolEnrollmentSummary
    ): Result<ExportedArtifact> = runCatching {
        val rows = buildTabularRows(summary)
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, row ->
                val rowNum = rIdx + 1
                append("""<row r="$rowNum">""")
                row.forEachIndexed { cIdx, value ->
                    val ref = "${excelColName(cIdx)}$rowNum"
                    val isNum = rIdx > 0 && cIdx >= 2 && value.toIntOrNull() != null
                    if (isNum) {
                        append("""<c r="$ref"><v>$value</v></c>""")
                    } else {
                        append("""<c r="$ref" t="inlineStr"><is><t>${xmlEscape(value)}</t></is></c>""")
                    }
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            writeZipEntry(
                zos,
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                    <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                    <Default Extension="xml" ContentType="application/xml"/>
                    <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                    <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                </Types>""".trimIndent()
            )
            writeZipEntry(
                zos,
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>""".trimIndent()
            )
            writeZipEntry(
                zos,
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                    <sheets><sheet name="Enrollment_Report" sheetId="1" r:id="rId1"/></sheets>
                </workbook>""".trimIndent()
            )
            writeZipEntry(
                zos,
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                    <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                </Relationships>""".trimIndent()
            )
            writeZipEntry(zos, "xl/worksheets/sheet1.xml", sheetXml)
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "Class_Section_Gender_Enrollment_$stamp.xlsx"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeBytes(baos.toByteArray())
        ExportedArtifact(
            file = outFile,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            displayName = fileName
        )
    }

    internal fun buildTabularRows(summary: SchoolEnrollmentSummary): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        rows.add(
            listOf(
                "Class (कक्षा)",
                "Section (सेक्शन)",
                "Boys (बालक)",
                "Girls (बालिका)",
                "Other (अन्य)",
                "Total (कुल)",
                "GEN",
                "OBC",
                "SC",
                "ST",
                "EWS"
            )
        )
        summary.classGroups.forEach { group ->
            group.sections.forEach { sec ->
                rows.add(
                    listOf(
                        group.className,
                        sec.section,
                        sec.boysCount.toString(),
                        sec.girlsCount.toString(),
                        sec.otherCount.toString(),
                        sec.totalCount.toString(),
                        sec.genCount.toString(),
                        sec.obcCount.toString(),
                        sec.scCount.toString(),
                        sec.stCount.toString(),
                        sec.ewsCount.toString()
                    )
                )
            }
            rows.add(
                listOf(
                    "Class ${group.className} Subtotal",
                    "ALL",
                    group.totalBoys.toString(),
                    group.totalGirls.toString(),
                    group.totalOther.toString(),
                    group.totalStudents.toString(),
                    group.totalGen.toString(),
                    group.totalObc.toString(),
                    group.totalSc.toString(),
                    group.totalSt.toString(),
                    group.totalEws.toString()
                )
            )
        }
        rows.add(
            listOf(
                "GRAND TOTAL (महायोग)",
                "${summary.totalSections} Sections",
                summary.grandBoys.toString(),
                summary.grandGirls.toString(),
                summary.grandOther.toString(),
                summary.grandTotal.toString(),
                summary.grandGen.toString(),
                summary.grandObc.toString(),
                summary.grandSc.toString(),
                summary.grandSt.toString(),
                summary.grandEws.toString()
            )
        )
        return rows
    }

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        alignment: Layout.Alignment
    ) {
        val safeW = width.coerceAtLeast(10)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeW)
            .setAlignment(alignment)
            .setIncludePad(false)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun formatPct(value: Double): String = String.format(Locale.US, "%.1f%%", value)

    private fun escapeCsv(raw: String): String {
        val cleaned = raw.replace("\r", " ").replace("\n", " ")
        return if (cleaned.contains(",") || cleaned.contains("\"")) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else cleaned
    }

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun excelColName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }
}
