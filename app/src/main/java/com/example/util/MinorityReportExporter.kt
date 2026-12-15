package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.StudentGender
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates official MP Govt School / Scholarship format Minority Student Reports:
 * - Landscape A4 PDF (842x595) with Devanagari Unicode rendering via StaticLayout,
 *   Summary Matrix + Student-Wise Register, and Principal/Admin verification footer.
 * - Multi-sheet Microsoft Excel (.xlsx OOXML) with Summary_Matrix and Minority_Register.
 * - UTF-8 BOM CSV (.csv).
 * - Direct Android PrintManager integration via [DailyAttendanceRegisterExporter.printPdfFile].
 */
object MinorityReportExporter {

    private const val PAGE_W = 842 // A4 Landscape
    private const val PAGE_H = 595
    private const val MARGIN = 26f
    private const val CONTENT_W = PAGE_W - (MARGIN * 2)

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun timestampSlug(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    private fun displayTimestamp(): String =
        SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.US).format(Date())

    fun generateLandscapePdf(
        context: Context,
        report: MinorityReportData,
        schoolName: String = SCHOOL_FULL_NAME_EN,
        scopeSubtitle: String = "सभी कक्षाएं व सेक्शन (All Classes & Sections)"
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
        var canvas = page.canvas

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2A5F")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F2A5F")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val cellBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val headerBgPaint = Paint().apply { color = Color.parseColor("#1D3983") }
        val subtotalBgPaint = Paint().apply { color = Color.parseColor("#E8EEF8") }
        val grandTotalBgPaint = Paint().apply { color = Color.parseColor("#FEF3C7") }
        val zebraBgPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }
        val kpiBgPaint = Paint().apply { color = Color.parseColor("#EFF6FF") }

        fun drawOfficialHeader(c: Canvas, pageNo: Int): Float {
            var y = MARGIN
            drawTextBox(
                c,
                "स्कूल शिक्षा विभाग, मध्यप्रदेश शासन | $schoolName – अल्पसंख्यक वर्ग छात्र विवरण",
                titlePaint,
                MARGIN,
                y,
                CONTENT_W.toInt(),
                Layout.Alignment.ALIGN_CENTER
            )
            y += 18f
            drawTextBox(
                c,
                "Official Minority Category Student Report • सत्र (Academic Year): ${report.filter.academicYear} • क्षेत्र: $scopeSubtitle • दिनांक: ${displayTimestamp()} • पृष्ठ $pageNo",
                subtitlePaint,
                MARGIN,
                y,
                CONTENT_W.toInt(),
                Layout.Alignment.ALIGN_CENTER
            )
            y += 16f
            c.drawLine(MARGIN, y, PAGE_W - MARGIN, y, borderPaint)
            return y + 8f
        }

        fun nextPage(): Float {
            doc.finishPage(page)
            pageNumber++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
            canvas = page.canvas
            return drawOfficialHeader(canvas, pageNumber)
        }

        var y = drawOfficialHeader(canvas, pageNumber)

        // KPI Summary Strip
        val kpis = report.kpis
        val kpiBoxes = listOf(
            "कुल नामांकित (Enrolled)" to "${kpis.totalEnrolled}",
            "कुल अल्पसंख्यक (Minority)" to "${kpis.totalMinority} (B:${kpis.totalMinorityBoys} / G:${kpis.totalMinorityGirls})",
            "अल्पसंख्यक % (Share)" to String.format(Locale.US, "%.1f%%", kpis.minorityPercent),
            "मुस्लिम (Muslim)" to "${kpis.muslimTotal} (B:${kpis.muslimBoys} / G:${kpis.muslimGirls})",
            "अन्य अल्पसंख्यक (Other)" to "${kpis.otherMinorityTotal} (B:${kpis.otherMinorityBoys} / G:${kpis.otherMinorityGirls})"
        )
        val boxW = CONTENT_W / kpiBoxes.size
        kpiBoxes.forEachIndexed { idx, (label, value) ->
            val bx = MARGIN + idx * boxW
            canvas.drawRect(bx + 2f, y, bx + boxW - 2f, y + 32f, kpiBgPaint)
            canvas.drawRect(bx + 2f, y, bx + boxW - 2f, y + 32f, borderPaint)
            drawTextBox(canvas, label, subtitlePaint, bx + 5f, y + 4f, (boxW - 10f).toInt(), Layout.Alignment.ALIGN_CENTER)
            drawTextBox(canvas, value, cellBoldPaint, bx + 5f, y + 17f, (boxW - 10f).toInt(), Layout.Alignment.ALIGN_CENTER)
        }
        y += 42f

        // SECTION 1: Class-Wise & Gender-Wise Summary Matrix
        drawTextBox(
            canvas,
            "भाग 1: कक्षा-वार एवं लिंग-वार अल्पसंख्यक सारांश तालिका (Class-Wise & Gender-Wise Minority Summary Matrix)",
            sectionTitlePaint,
            MARGIN,
            y,
            CONTENT_W.toInt()
        )
        y += 16f

        val matrixCols = listOf(
            "कक्षा / विंग (Class)" to 160f,
            "कुल नामांकित" to 62f,
            "मुस्लिम बालक" to 58f,
            "मुस्लिम बालिका" to 60f,
            "मुस्लिम कुल" to 56f,
            "अन्य बालक" to 56f,
            "अन्य बालिका" to 58f,
            "अन्य कुल" to 52f,
            "कुल अल्प. बालक" to 62f,
            "कुल अल्प. बालिका" to 62f,
            "महायोग अल्प." to 54f,
            "अल्प. %" to 50f
        )

        fun drawMatrixHeader() {
            var x = MARGIN
            val rowH = 24f
            canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, headerBgPaint)
            matrixCols.forEach { (title, w) ->
                canvas.drawRect(x, y, x + w, y + rowH, borderPaint)
                drawTextBox(canvas, title, headerTextPaint, x + 3f, y + 4f, (w - 6f).toInt(), Layout.Alignment.ALIGN_CENTER)
                x += w
            }
            y += rowH
        }

        drawMatrixHeader()

        val allMatrixRows = buildList {
            report.wingSections.forEach { sec ->
                addAll(sec.classRows)
                add(sec.subtotal)
            }
            add(report.grandTotalRow)
        }

        allMatrixRows.forEachIndexed { idx, row ->
            val rowH = if (row.isGrandTotalRow || row.isSubtotalRow) 20f else 18f
            if (y + rowH > PAGE_H - 42f) {
                y = nextPage()
                drawMatrixHeader()
            }
            val bg = when {
                row.isGrandTotalRow -> grandTotalBgPaint
                row.isSubtotalRow -> subtotalBgPaint
                idx % 2 == 1 -> zebraBgPaint
                else -> null
            }
            if (bg != null) {
                canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, bg)
            }
            val p = if (row.isGrandTotalRow || row.isSubtotalRow) cellBoldPaint else cellPaint
            val values = listOf(
                row.label,
                row.totalEnrolled.toString(),
                row.muslimBoys.toString(),
                row.muslimGirls.toString(),
                row.muslimTotal.toString(),
                row.otherMinorityBoys.toString(),
                row.otherMinorityGirls.toString(),
                row.otherMinorityTotal.toString(),
                row.grandMinorityBoys.toString(),
                row.grandMinorityGirls.toString(),
                row.grandMinorityTotal.toString(),
                String.format(Locale.US, "%.1f%%", row.minorityPercent)
            )
            var x = MARGIN
            matrixCols.forEachIndexed { colIdx, (_, w) ->
                canvas.drawRect(x, y, x + w, y + rowH, borderPaint)
                val align = if (colIdx == 0) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
                drawTextBox(canvas, values[colIdx], p, x + 3f, y + 4f, (w - 6f).toInt(), align)
                x += w
            }
            y += rowH
        }

        // SECTION 2: Student-Wise Minority Register
        y += 16f
        if (y > PAGE_H - 110f) {
            y = nextPage()
        }
        drawTextBox(
            canvas,
            "भाग 2: छात्र-वार अल्पसंख्यक पंजिका (Student-Wise Minority Register — कुल ${report.registerEntries.size} विद्यार्थी)",
            sectionTitlePaint,
            MARGIN,
            y,
            CONTENT_W.toInt()
        )
        y += 16f

        val regCols = listOf(
            "क्र." to 26f,
            "स्कॉलर क्र." to 58f,
            "समग्र आईडी" to 66f,
            "कक्षा-सेक्शन" to 54f,
            "विद्यार्थी का नाम" to 114f,
            "पिता का नाम" to 102f,
            "माता का नाम" to 92f,
            "लिंग" to 38f,
            "सामाजिक वर्ग" to 48f,
            "अल्पसंख्यक समुदाय" to 72f,
            "मोबाइल नंबर" to 74f,
            "उप. %" to 46f
        )

        fun drawRegisterHeader() {
            var x = MARGIN
            val rowH = 24f
            canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, headerBgPaint)
            regCols.forEach { (title, w) ->
                canvas.drawRect(x, y, x + w, y + rowH, borderPaint)
                drawTextBox(canvas, title, headerTextPaint, x + 2f, y + 4f, (w - 4f).toInt(), Layout.Alignment.ALIGN_CENTER)
                x += w
            }
            y += rowH
        }

        drawRegisterHeader()

        if (report.registerEntries.isEmpty()) {
            val rowH = 22f
            canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, borderPaint)
            drawTextBox(
                canvas,
                "वर्तमान फ़िल्टर में कोई अल्पसंख्यक विद्यार्थी दर्ज नहीं है।",
                cellPaint,
                MARGIN + 6f,
                y + 5f,
                CONTENT_W.toInt(),
                Layout.Alignment.ALIGN_CENTER
            )
            y += rowH
        } else {
            report.registerEntries.forEachIndexed { idx, entry ->
                val rowH = 20f
                if (y + rowH > PAGE_H - 46f) {
                    y = nextPage()
                    drawRegisterHeader()
                }
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + rowH, zebraBgPaint)
                }
                val s = entry.student
                val genderShort = when (StudentGender.safeValueOf(s.gender)) {
                    StudentGender.MALE -> "बालक"
                    StudentGender.FEMALE -> "बालिका"
                    StudentGender.OTHER -> "अन्य"
                }
                val values = listOf(
                    entry.serialNo.toString(),
                    s.scholarNo.ifBlank { "—" },
                    s.samagraId.ifBlank { "—" },
                    "${s.className}-${s.section}",
                    s.name.ifBlank { "—" },
                    s.fatherName.ifBlank { "—" },
                    s.motherName.ifBlank { "—" },
                    genderShort,
                    s.category.ifBlank { "—" },
                    s.effectiveMinorityCommunity.bilingualLabel,
                    s.mobileNumber.ifBlank { s.alternateMobile.ifBlank { "—" } },
                    entry.attendancePercent?.let { String.format(Locale.US, "%.0f%%", it) } ?: "—"
                )
                var x = MARGIN
                regCols.forEachIndexed { colIdx, (_, w) ->
                    canvas.drawRect(x, y, x + w, y + rowH, borderPaint)
                    val align = if (colIdx in listOf(4, 5, 6, 9)) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER
                    drawTextBox(canvas, values[colIdx], cellPaint, x + 2f, y + 4f, (w - 4f).toInt(), align)
                    x += w
                }
                y += rowH
            }
        }

        // Official Verification & Signature Footer
        if (y + 56f > PAGE_H - MARGIN) {
            y = nextPage()
        } else {
            y += 22f
        }
        drawTextBox(
            canvas,
            "प्रभारी शिक्षक / डेटा ऑपरेटर हस्ताक्षर\n(Verified By Clerk / Nodal Officer)",
            subtitlePaint,
            MARGIN,
            y,
            240,
            Layout.Alignment.ALIGN_CENTER
        )
        drawTextBox(
            canvas,
            "प्राचार्य हस्ताक्षर एवं पदमुद्रा\n(Principal Signature & Seal — $schoolName)",
            cellBoldPaint,
            PAGE_W - MARGIN - 280f,
            y,
            280,
            Layout.Alignment.ALIGN_CENTER
        )

        doc.finishPage(page)

        val fileName = "Minority_Student_Report_${report.filter.academicYear}_${timestampSlug()}.pdf"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        ExportedArtifact(outFile, "application/pdf", fileName)
    }

    fun generateCsv(
        context: Context,
        report: MinorityReportData,
        schoolName: String = SCHOOL_FULL_NAME_EN
    ): Result<ExportedArtifact> = runCatching {
        fun esc(v: String): String {
            val cleaned = v.replace("\r", " ").replace("\n", " ")
            return if (cleaned.contains(',') || cleaned.contains('"')) "\"${cleaned.replace("\"", "\"\"")}\"" else cleaned
        }

        val sb = StringBuilder("\uFEFF")
        sb.appendLine(esc("स्कूल शिक्षा विभाग, मध्यप्रदेश शासन | $schoolName - अल्पसंख्यक वर्ग छात्र विवरण (${report.filter.academicYear})"))
        sb.appendLine()
        sb.appendLine("CLASS-WISE & GENDER-WISE SUMMARY MATRIX")
        sb.appendLine(
            listOf(
                "Class / Wing",
                "Total Enrolled",
                "Muslim Boys",
                "Muslim Girls",
                "Muslim Total",
                "Other Minority Boys",
                "Other Minority Girls",
                "Other Minority Total",
                "Grand Total Minority Boys",
                "Grand Total Minority Girls",
                "Grand Total Minority",
                "Minority %"
            ).joinToString(",") { esc(it) }
        )

        val matrixRows = buildList {
            report.wingSections.forEach { sec ->
                addAll(sec.classRows)
                add(sec.subtotal)
            }
            add(report.grandTotalRow)
        }
        matrixRows.forEach { r ->
            sb.appendLine(
                listOf(
                    r.label,
                    r.totalEnrolled.toString(),
                    r.muslimBoys.toString(),
                    r.muslimGirls.toString(),
                    r.muslimTotal.toString(),
                    r.otherMinorityBoys.toString(),
                    r.otherMinorityGirls.toString(),
                    r.otherMinorityTotal.toString(),
                    r.grandMinorityBoys.toString(),
                    r.grandMinorityGirls.toString(),
                    r.grandMinorityTotal.toString(),
                    String.format(Locale.US, "%.1f%%", r.minorityPercent)
                ).joinToString(",") { esc(it) }
            )
        }

        sb.appendLine()
        sb.appendLine("STUDENT-WISE MINORITY REGISTER")
        sb.appendLine(
            listOf(
                "S.No.",
                "Scholar No.",
                "Samagra ID",
                "Class & Sec",
                "Student Name",
                "Father's Name",
                "Mother's Name",
                "Gender",
                "Social Category",
                "Minority Community",
                "Mobile No.",
                "Attendance %"
            ).joinToString(",") { esc(it) }
        )
        report.registerEntries.forEach { entry ->
            val s = entry.student
            sb.appendLine(
                listOf(
                    entry.serialNo.toString(),
                    s.scholarNo,
                    s.samagraId,
                    "${s.className}-${s.section}",
                    s.name,
                    s.fatherName,
                    s.motherName,
                    s.gender,
                    s.category,
                    s.effectiveMinorityCommunity.englishLabel,
                    s.mobileNumber.ifBlank { s.alternateMobile },
                    entry.attendancePercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: ""
                ).joinToString(",") { esc(it) }
            )
        }

        val fileName = "Minority_Student_Report_${report.filter.academicYear}_${timestampSlug()}.csv"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        ExportedArtifact(outFile, "text/csv", fileName)
    }

    fun generateXlsx(
        context: Context,
        report: MinorityReportData
    ): Result<ExportedArtifact> = runCatching {
        fun xmlEscape(raw: String): String = raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

        fun excelColName(index: Int): String {
            var n = index + 1
            val sb = StringBuilder()
            while (n > 0) {
                val rem = (n - 1) % 26
                sb.insert(0, ('A'.code + rem).toChar())
                n = (n - 1) / 26
            }
            return sb.toString()
        }

        fun buildSheetXml(headers: List<String>, rows: List<List<String>>): String {
            val sb = StringBuilder()
            sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            sb.append("""<row r="1">""")
            headers.forEachIndexed { colIdx, text ->
                val ref = "${excelColName(colIdx)}1"
                sb.append("""<c r="$ref" t="inlineStr" s="1"><is><t>${xmlEscape(text)}</t></is></c>""")
            }
            sb.append("</row>")
            rows.forEachIndexed { rowIdx, cols ->
                val rNum = rowIdx + 2
                sb.append("""<row r="$rNum">""")
                cols.forEachIndexed { colIdx, value ->
                    val ref = "${excelColName(colIdx)}$rNum"
                    sb.append("""<c r="$ref" t="inlineStr" s="0"><is><t>${xmlEscape(value)}</t></is></c>""")
                }
                sb.append("</row>")
            }
            sb.append("</sheetData></worksheet>")
            return sb.toString()
        }

        fun writeEntry(zos: ZipOutputStream, name: String, content: String) {
            zos.putNextEntry(ZipEntry(name))
            zos.write(content.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        val matrixHeaders = listOf(
            "Class / Wing",
            "Total Enrolled",
            "Muslim Boys",
            "Muslim Girls",
            "Muslim Total",
            "Other Minority Boys",
            "Other Minority Girls",
            "Other Minority Total",
            "Grand Total Minority Boys",
            "Grand Total Minority Girls",
            "Grand Total Minority",
            "Minority %"
        )
        val matrixRows = buildList {
            report.wingSections.forEach { sec ->
                addAll(sec.classRows)
                add(sec.subtotal)
            }
            add(report.grandTotalRow)
        }.map { r ->
            listOf(
                r.label,
                r.totalEnrolled.toString(),
                r.muslimBoys.toString(),
                r.muslimGirls.toString(),
                r.muslimTotal.toString(),
                r.otherMinorityBoys.toString(),
                r.otherMinorityGirls.toString(),
                r.otherMinorityTotal.toString(),
                r.grandMinorityBoys.toString(),
                r.grandMinorityGirls.toString(),
                r.grandMinorityTotal.toString(),
                String.format(Locale.US, "%.1f%%", r.minorityPercent)
            )
        }

        val registerHeaders = listOf(
            "S.No.",
            "Scholar No.",
            "Samagra ID",
            "Class & Sec",
            "Student Name",
            "Father's Name",
            "Mother's Name",
            "Gender",
            "Social Category",
            "Minority Community",
            "Mobile No.",
            "Attendance %"
        )
        val registerRows = report.registerEntries.map { entry ->
            val s = entry.student
            listOf(
                entry.serialNo.toString(),
                s.scholarNo,
                s.samagraId,
                "${s.className}-${s.section}",
                s.name,
                s.fatherName,
                s.motherName,
                s.gender,
                s.category,
                s.effectiveMinorityCommunity.englishLabel,
                s.mobileNumber.ifBlank { s.alternateMobile },
                entry.attendancePercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: ""
            )
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            writeEntry(
                zos,
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )
            writeEntry(
                zos,
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            writeEntry(
                zos,
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Summary_Matrix" sheetId="1" r:id="rId1"/>
    <sheet name="Minority_Register" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>"""
            )
            writeEntry(
                zos,
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            writeEntry(
                zos,
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1D3983"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
            )
            writeEntry(zos, "xl/worksheets/sheet1.xml", buildSheetXml(matrixHeaders, matrixRows))
            writeEntry(zos, "xl/worksheets/sheet2.xml", buildSheetXml(registerHeaders, registerRows))
        }

        val fileName = "Minority_Student_Report_${report.filter.academicYear}_${timestampSlug()}.xlsx"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { it.write(baos.toByteArray()) }
        ExportedArtifact(
            outFile,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            fileName
        )
    }

    private fun drawTextBox(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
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
}
