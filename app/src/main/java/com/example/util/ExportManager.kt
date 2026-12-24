package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusRoute
import com.example.data.model.OverallAttendanceSummary
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportedArtifact(
    val file: File,
    val mimeType: String,
    val displayName: String
)

object ExportManager {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun shareExportedFile(
        context: Context,
        artifact: ExportedArtifact,
        shareText: String = "$SCHOOL_FULL_NAME_HI — आधिकारिक रिपोर्ट: ${artifact.displayName}"
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            artifact.file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = artifact.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, artifact.displayName)
            putExtra(Intent.EXTRA_TEXT, shareText)
            clipData = ClipData.newUri(context.contentResolver, artifact.displayName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "PDF / रिपोर्ट शेयर करें (Share Externally)").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openPdfPreview(context: Context, artifact: ExportedArtifact) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            artifact.file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "PDF रिपोर्ट खोलें"))
        }.onFailure {
            shareExportedFile(context, artifact)
        }
    }

    fun copyArtifactToUri(context: Context, artifact: ExportedArtifact, targetUri: Uri): Result<Unit> =
        runCatching {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                artifact.file.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: error("फ़ाइल सेव करने में असमर्थ।")
        }

    // --- 1. CLASS-WISE & SECTION-WISE ATTENDANCE REPORT PDF ---

    fun generateAttendanceReportPdf(
        context: Context,
        schoolName: String,
        summary: OverallAttendanceSummary
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 Portrait
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2

        val primaryPaint = Paint().apply { color = Color.rgb(29, 57, 131); isAntiAlias = true }
        val accentPaint = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val lightBgPaint = Paint().apply { color = Color.rgb(241, 245, 255); isAntiAlias = true }
        val altRowPaint = Paint().apply { color = Color.rgb(249, 250, 251); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.rgb(209, 213, 219)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val greenPaint = Paint().apply { color = Color.rgb(5, 150, 105); isAntiAlias = true }
        val redPaint = Paint().apply { color = Color.rgb(220, 38, 38); isAntiAlias = true }

        val titleTextPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subHeaderPaint = TextPaint().apply {
            color = Color.rgb(254, 243, 199)
            textSize = 10f
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 9.5f
            isAntiAlias = true
        }
        val boldBodyPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val tableHeaderTextPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin

        fun drawHeader() {
            // Royal Indigo header banner with official school crest logo
            val headerRect = RectF(margin, y, pageWidth - margin, y + 76f)
            canvas.drawRoundRect(headerRect, 8f, 8f, primaryPaint)
            canvas.drawRect(margin, y + 72f, pageWidth - margin, y + 76f, accentPaint)

            val logoBmp = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
            }.getOrNull()
            if (logoBmp != null) {
                val whiteCirclePaint = Paint().apply { color = Color.WHITE; isAntiAlias = true }
                canvas.drawCircle(margin + 36f, y + 36f, 27f, whiteCirclePaint)
                canvas.drawBitmap(logoBmp, null, RectF(margin + 12f, y + 12f, margin + 60f, y + 60f), null)
                logoBmp.recycle()
            }

            val textLeft = margin + 70f
            val textWidth = (contentWidth - 82f).toInt()
            drawWrappedText(
                canvas,
                schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                titleTextPaint,
                textLeft,
                y + 10f,
                textWidth,
                Layout.Alignment.ALIGN_CENTER
            )
            drawWrappedText(
                canvas,
                SCHOOL_FULL_NAME_EN,
                subHeaderPaint,
                textLeft,
                y + 34f,
                textWidth,
                Layout.Alignment.ALIGN_CENTER
            )
            drawWrappedText(
                canvas,
                "दैनिक उपस्थिति रिपोर्ट (Class & Section-wise Attendance Report)  |  दिनांक: ${summary.dateIso}",
                subHeaderPaint,
                textLeft,
                y + 50f,
                textWidth,
                Layout.Alignment.ALIGN_CENTER
            )
            y += 90f
        }

        fun drawKpiCards() {
            val boxW = (contentWidth - 18f) / 4f
            val cards = listOf(
                Triple("कुल विद्यार्थी (Total)", "${summary.totalEnrolled}", Color.rgb(29, 57, 131)),
                Triple(
                    "उपस्थित (Present)",
                    "${summary.totalPresent} (${formatPct(summary.presentPercent)})",
                    Color.rgb(5, 150, 105)
                ),
                Triple(
                    "अनुपस्थित (Absent/Leave)",
                    "${summary.totalAbsent + summary.totalLeave} (${formatPct(summary.absentPercent)})",
                    Color.rgb(220, 38, 38)
                ),
                Triple(
                    "दर्ज कक्षाएं (Marked)",
                    "${summary.markedSectionsCount} / ${summary.totalSectionsCount}",
                    Color.rgb(217, 119, 6)
                )
            )
            cards.forEachIndexed { idx, (label, value, accent) ->
                val left = margin + idx * (boxW + 6f)
                val rect = RectF(left, y, left + boxW, y + 48f)
                canvas.drawRoundRect(rect, 6f, 6f, lightBgPaint)
                canvas.drawRoundRect(rect, 6f, 6f, borderPaint)
                val labelPaint = TextPaint(bodyPaint).apply { textSize = 8f; color = Color.rgb(75, 85, 99) }
                val valuePaint = TextPaint(boldBodyPaint).apply { textSize = 11f; color = accent }
                drawWrappedText(canvas, label, labelPaint, left + 6f, y + 6f, (boxW - 12f).toInt())
                drawWrappedText(canvas, value, valuePaint, left + 6f, y + 24f, (boxW - 12f).toInt())
            }
            y += 62f
        }

        val colWidths = floatArrayOf(72f, 44f, 44f, 52f, 52f, 66f, 66f, contentWidth - 396f)
        val headers = listOf("कक्षा\nClass", "सेक्शन\nSec", "कुल\nTotal", "उपस्थित\nPresent", "अनुपस्थित\nAbsent", "उपस्थित %\nPresent %", "अनुपस्थित %\nAbsent %", "स्थिति / दर्जकर्ता\nStatus / Marked By")

        fun drawTableHeader() {
            canvas.drawRect(margin, y, pageWidth - margin, y + 30f, primaryPaint)
            var x = margin
            headers.forEachIndexed { i, h ->
                drawWrappedText(canvas, h, tableHeaderTextPaint, x + 4f, y + 4f, (colWidths[i] - 6f).toInt())
                x += colWidths[i]
            }
            y += 30f
        }

        drawHeader()
        drawKpiCards()
        drawTableHeader()

        summary.classSummaries.forEachIndexed { index, row ->
            if (y > pageHeight - 95f) {
                DocumentVerificationHelper.drawCanvasWatermarkFooter(
                    canvas = canvas,
                    pageWidth = pageWidth.toFloat(),
                    baselineY = pageHeight - 12f,
                    documentType = "Attendance Summary (P$pageNumber)",
                    audit = ExportAuditContext(documentScope = "Attendance|Classes_${summary.classSummaries.size}|P$pageNumber")
                )
        pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = margin
                drawTableHeader()
            }

            val rowH = 26f
            if (index % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, altRowPaint)
            }
            canvas.drawRect(margin, y, pageWidth - margin, y + rowH, borderPaint)

            val absentTotal = row.absentCount + row.leaveCount
            val statusStr = if (row.attendanceMarked) {
                val roleTag = if (row.markedByRole == "PRINCIPAL") "Principal" else "Teacher"
                "${row.markedByName.take(14)} ($roleTag)"
            } else {
                "अपूर्ण (Not Marked)"
            }

            val cells = listOf(
                "कक्षा ${row.className}",
                row.section,
                "${row.totalStudents}",
                if (row.attendanceMarked) "${row.presentCount}" else "-",
                if (row.attendanceMarked) "$absentTotal" else "-",
                if (row.attendanceMarked) formatPct(row.presentPercent) else "-",
                if (row.attendanceMarked) formatPct(row.absentPercent) else "-",
                statusStr
            )

            var x = margin
            cells.forEachIndexed { colIdx, text ->
                val p = when {
                    !row.attendanceMarked && colIdx == 7 -> TextPaint(boldBodyPaint).apply { color = redPaint.color; textSize = 8.5f }
                    colIdx == 5 && row.attendanceMarked -> TextPaint(boldBodyPaint).apply { color = greenPaint.color; textSize = 9f }
                    colIdx == 6 && row.attendanceMarked -> TextPaint(boldBodyPaint).apply { color = redPaint.color; textSize = 9f }
                    else -> TextPaint(bodyPaint).apply { textSize = 8.8f }
                }
                drawWrappedText(canvas, text, p, x + 4f, y + 6f, (colWidths[colIdx] - 6f).toInt())
                x += colWidths[colIdx]
            }
            y += rowH
        }

        // Overall Total Summary Row
        if (y > pageHeight - 95f) {
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin
        }
        val totalRowH = 28f
        canvas.drawRect(margin, y, pageWidth - margin, y + totalRowH, lightBgPaint)
        canvas.drawRect(margin, y, pageWidth - margin, y + totalRowH, borderPaint)
        val totalCells = listOf(
            "कुल योग (OVERALL)",
            "${summary.totalSectionsCount} Sec",
            "${summary.totalEnrolled}",
            "${summary.totalPresent}",
            "${summary.totalAbsent + summary.totalLeave}",
            formatPct(summary.presentPercent),
            formatPct(summary.absentPercent),
            "अवकाश (Leave): ${summary.totalLeave}"
        )
        var tx = margin
        totalCells.forEachIndexed { i, text ->
            drawWrappedText(canvas, text, boldBodyPaint, tx + 4f, y + 7f, (colWidths[i] - 6f).toInt())
            tx += colWidths[i]
        }
        y += totalRowH + 26f

        // Signature Footer
        drawWrappedText(
            canvas,
            "प्राचार्य हस्ताक्षर (Principal Signature) ______________________",
            boldBodyPaint,
            margin,
            y,
            contentWidth.toInt(),
            Layout.Alignment.ALIGN_OPPOSITE
        )
        DocumentVerificationHelper.drawCanvasWatermarkFooter(
            canvas = canvas,
            pageWidth = pageWidth.toFloat(),
            baselineY = pageHeight - 14f,
            documentType = "Attendance Report (${summary.dateIso})",
            audit = ExportAuditContext(documentScope = "Attendance|${summary.dateIso}")
        )

        pdf.finishPage(page)
        val fileName = "Attendance_Report_${summary.dateIso}.pdf"
        val outFile = File(exportsDir(context), fileName)
        outFile.outputStream().use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(outFile, "application/pdf", fileName)
    }

    // --- 2. STUDENT DATABASE / MISSING-DATA AUDIT PDF ---

    fun generateStudentsPdf(
        context: Context,
        schoolName: String,
        reportTitle: String,
        students: List<Student>
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 842 // A4 Landscape
        val pageHeight = 595
        val margin = 24f
        val contentWidth = pageWidth - margin * 2

        val primaryPaint = Paint().apply { color = Color.rgb(29, 57, 131); isAntiAlias = true }
        val altRowPaint = Paint().apply { color = Color.rgb(248, 250, 252); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.rgb(209, 213, 219)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val titlePaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headerTextPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val cellPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 7.8f
            isAntiAlias = true
        }

        val cols = floatArrayOf(44f, 96f, 88f, 44f, 68f, 78f, 68f, 78f, 76f, 60f, contentWidth - 700f)
        val headers = listOf(
            "स्कॉलर\nScholar",
            "विद्यार्थी का नाम\nStudent Name",
            "पिता / माता\nParents",
            "कक्षा-से.\nClass",
            "मोबाइल\nMobile",
            "आधार नंबर\nAadhaar",
            "समग्र / PEN\nSamagra / PEN",
            "अपार आईडी\nAPAAR ID",
            "पोर्टल स्थिति\nUDISE / P3.0",
            "बस रूट / गांव\nBus / Village",
            "ब्लड / दस्तावेज़\nBlood / Docs"
        )

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun drawBanner() {
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 50f), 6f, 6f, primaryPaint)
            val logoBmp = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
            }.getOrNull()
            if (logoBmp != null) {
                val whiteCirclePaint = Paint().apply { color = Color.WHITE; isAntiAlias = true }
                canvas.drawCircle(margin + 27f, y + 25f, 20f, whiteCirclePaint)
                canvas.drawBitmap(logoBmp, null, RectF(margin + 10f, y + 8f, margin + 44f, y + 42f), null)
                logoBmp.recycle()
            }
            drawWrappedText(
                canvas,
                "$schoolName — $reportTitle (कुल: ${students.size})",
                titlePaint,
                margin + 56f,
                y + 15f,
                (contentWidth - 68f).toInt(),
                Layout.Alignment.ALIGN_CENTER
            )
            y += 58f
        }

        fun drawHeaderRow() {
            canvas.drawRect(margin, y, pageWidth - margin, y + 26f, primaryPaint)
            var x = margin
            headers.forEachIndexed { idx, h ->
                drawWrappedText(canvas, h, headerTextPaint, x + 3f, y + 3f, (cols[idx] - 5f).toInt())
                x += cols[idx]
            }
            y += 26f
        }

        drawBanner()
        drawHeaderRow()

        students.forEachIndexed { idx, s ->
            if (y > pageHeight - 44f) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin
                drawHeaderRow()
            }
            val rowH = 26f
            if (idx % 2 == 1) canvas.drawRect(margin, y, pageWidth - margin, y + rowH, altRowPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + rowH, borderPaint)

            val values = listOf(
                s.scholarNo.ifBlank { "-" },
                s.name,
                "${s.fatherName}\n${s.motherName}".trim(),
                "${s.className}-${s.section}",
                s.mobileNumber.ifBlank { "MISSING" },
                s.aadhaarNumber.ifBlank { "MISSING" },
                "${s.samagraId.ifBlank { "-" }}\nPEN:${s.penNumber.ifBlank { "-" }}",
                s.apaarId.ifBlank { "MISSING" },
                "${com.example.data.model.UdiseStatus.safeValueOf(s.udiseStatus).englishLabel}\nP3:${com.example.data.model.EduPortalStatus.safeValueOf(s.eduPortalStatus).englishLabel}",
                "${s.busRouteNo.ifBlank { "-" }} / ${s.villageName.ifBlank { "-" }}",
                "${s.bloodGroup.ifBlank { "-" }} | Docs:${s.documentCount}"
            )
            var x = margin
            values.forEachIndexed { cIdx, v ->
                val p = if (v == "MISSING") {
                    TextPaint(cellPaint).apply { color = Color.rgb(220, 38, 38); typeface = Typeface.DEFAULT_BOLD }
                } else cellPaint
                drawWrappedText(canvas, v, p, x + 3f, y + 3f, (cols[cIdx] - 5f).toInt())
                x += cols[cIdx]
            }
            y += rowH
        }

        pdf.finishPage(page)
        val safeTitle = reportTitle.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(30).ifBlank { "Students" }
        val fileName = "SVP_${safeTitle}_${System.currentTimeMillis() / 1000}.pdf"
        val outFile = File(exportsDir(context), fileName)
        outFile.outputStream().use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(outFile, "application/pdf", fileName)
    }

    // --- 3. UTF-8 BOM CSV EXPORT ---

    fun generateStudentsCsv(
        context: Context,
        reportSlug: String,
        students: List<Student>
    ): Result<ExportedArtifact> = runCatching {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM so Microsoft Excel renders Hindi Devanagari properly
        sb.appendLine(studentColumnHeaders().joinToString(",") { escapeCsv(it) })
        students.forEach { s ->
            sb.appendLine(studentRowValues(s).joinToString(",") { escapeCsv(it) })
        }
        val fileName = "SVP_${reportSlug}_${System.currentTimeMillis() / 1000}.csv"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        ExportedArtifact(outFile, "text/csv", fileName)
    }

    // --- 4. REAL EXCEL (.xlsx OOXML) EXPORT ---

    fun generateStudentsExcelXlsx(
        context: Context,
        reportSlug: String,
        sheetTitle: String,
        students: List<Student>
    ): Result<ExportedArtifact> = runCatching {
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
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )
            writeZipEntry(
                zos,
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            val safeSheet = xmlEscape(sheetTitle.take(28).ifBlank { "Students" })
            writeZipEntry(
                zos,
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="$safeSheet" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
            )
            writeZipEntry(
                zos,
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            writeZipEntry(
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

            val sheetXml = StringBuilder()
            sheetXml.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            sheetXml.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")

            val headers = studentColumnHeaders()
            sheetXml.append("""<row r="1">""")
            headers.forEachIndexed { colIdx, text ->
                val ref = "${excelColName(colIdx)}1"
                sheetXml.append("""<c r="$ref" t="inlineStr" s="1"><is><t>${xmlEscape(text)}</t></is></c>""")
            }
            sheetXml.append("</row>")

            students.forEachIndexed { rowIdx, student ->
                val rNum = rowIdx + 2
                sheetXml.append("""<row r="$rNum">""")
                studentRowValues(student).forEachIndexed { colIdx, value ->
                    val ref = "${excelColName(colIdx)}$rNum"
                    sheetXml.append("""<c r="$ref" t="inlineStr" s="0"><is><t>${xmlEscape(value)}</t></is></c>""")
                }
                sheetXml.append("</row>")
            }
            sheetXml.append("</sheetData></worksheet>")
            writeZipEntry(zos, "xl/worksheets/sheet1.xml", sheetXml.toString())
        }

        val fileName = "SVP_${reportSlug}_${System.currentTimeMillis() / 1000}.xlsx"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeBytes(baos.toByteArray())
        ExportedArtifact(
            outFile,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            fileName
        )
    }

    fun generateImportTemplateCsv(context: Context): Result<ExportedArtifact> = runCatching {
        val csv = StudentImportHelper.generateSampleTemplateCsv()
        val fileName = "SVP_Student_Import_Template.csv"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeText(csv, Charsets.UTF_8)
        ExportedArtifact(outFile, "text/csv", fileName)
    }

    // --- 5. ROUTE-WISE BUS DETAIL & STUDENT BOARDING REPORT (PDF & CSV) ---

    fun generateBusRouteReportPdf(
        context: Context,
        schoolName: String,
        route: BusRoute,
        students: List<Student>,
        dateIso: String,
        morningRecord: TransportAttendanceRecord?,
        afternoonRecord: TransportAttendanceRecord?
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 Portrait
        val pageHeight = 842
        val margin = 28f
        val contentWidth = pageWidth - margin * 2

        val primaryPaint = Paint().apply { color = Color.rgb(29, 57, 131); isAntiAlias = true }
        val accentPaint = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val lightBgPaint = Paint().apply { color = Color.rgb(241, 245, 255); isAntiAlias = true }
        val altRowPaint = Paint().apply { color = Color.rgb(249, 250, 251); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.rgb(209, 213, 219)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val titleTextPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subHeaderPaint = TextPaint().apply {
            color = Color.rgb(254, 243, 199)
            textSize = 9.5f
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 8.8f
            isAntiAlias = true
        }
        val boldBodyPaint = TextPaint().apply {
            color = Color.rgb(17, 24, 39)
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val tableHeaderPaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val cols = floatArrayOf(28f, 112f, 52f, 76f, 76f, 97f, contentWidth - 441f)
        val headers = listOf(
            "क्र.\nNo",
            "विद्यार्थी का नाम\nStudent Name",
            "कक्षा\nClass",
            "मोबाइल\nMobile",
            "गांव / स्टॉप\nVillage",
            "प्रातः आगमन\nMorning Pickup",
            "अपराह्न प्रस्थान\nAfternoon Drop"
        )

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin

        fun drawBannerAndBusDetails() {
            canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 66f), 8f, 8f, primaryPaint)
            canvas.drawRect(margin, y + 62f, pageWidth - margin, y + 66f, accentPaint)
            drawWrappedText(
                canvas,
                schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                titleTextPaint,
                margin + 10f,
                y + 10f,
                (contentWidth - 20f).toInt(),
                Layout.Alignment.ALIGN_CENTER
            )
            drawWrappedText(
                canvas,
                "रूटवार बस एवं विद्यार्थी उपस्थिति रिपोर्ट (Route-Wise Bus Report) | दिनांक: $dateIso",
                subHeaderPaint,
                margin + 10f,
                y + 38f,
                (contentWidth - 20f).toInt(),
                Layout.Alignment.ALIGN_CENTER
            )
            y += 76f

            // Bus & Crew Metadata Box
            val metaRect = RectF(margin, y, pageWidth - margin, y + 104f)
            canvas.drawRoundRect(metaRect, 6f, 6f, lightBgPaint)
            canvas.drawRoundRect(metaRect, 6f, 6f, borderPaint)

            val halfW = (contentWidth / 2f - 14f).toInt()
            drawWrappedText(canvas, "रूट: ${route.routeNo} — ${route.routeName}", boldBodyPaint, margin + 8f, y + 8f, halfW)
            drawWrappedText(canvas, "बस क्रमांक (Bus No): ${route.busNumber}", boldBodyPaint, margin + contentWidth / 2f + 4f, y + 8f, halfW)

            drawWrappedText(
                canvas,
                "चालक (Driver): ${route.driverName.ifBlank { "-" }} (${route.driverMobile.ifBlank { "-" }})",
                bodyPaint,
                margin + 8f,
                y + 28f,
                halfW
            )
            drawWrappedText(
                canvas,
                "कंडक्टर (Conductor): ${route.conductorName.ifBlank { "-" }} (${route.conductorMobile.ifBlank { "-" }})",
                bodyPaint,
                margin + contentWidth / 2f + 4f,
                y + 28f,
                halfW
            )
            drawWrappedText(
                canvas,
                "बस प्रभारी शिक्षक 1 (आगमन): ${route.inchargeTeacherName.ifBlank { "-" }} (${route.inchargeTeacherMobile.ifBlank { "-" }})",
                boldBodyPaint,
                margin + 8f,
                y + 48f,
                halfW
            )
            drawWrappedText(
                canvas,
                "बस प्रभारी शिक्षक 2 (प्रस्थान): ${route.inchargeTeacher2Name.ifBlank { "-" }} (${route.inchargeTeacher2Mobile.ifBlank { "-" }})",
                boldBodyPaint,
                margin + contentWidth / 2f + 4f,
                y + 48f,
                halfW
            )
            drawWrappedText(
                canvas,
                "स्टॉपेज (Stops): ${route.stops.ifBlank { "-" }}  |  कुल आवंटित विद्यार्थी: ${students.size}",
                bodyPaint,
                margin + 8f,
                y + 82f,
                (contentWidth - 16f).toInt()
            )
            y += 114f
        }

        fun drawTableHeader() {
            canvas.drawRect(margin, y, pageWidth - margin, y + 28f, primaryPaint)
            var x = margin
            headers.forEachIndexed { i, h ->
                drawWrappedText(canvas, h, tableHeaderPaint, x + 3f, y + 3f, (cols[i] - 5f).toInt())
                x += cols[i]
            }
            y += 28f
        }

        drawBannerAndBusDetails()
        drawTableHeader()

        students.forEachIndexed { idx, s ->
            if (y > pageHeight - 70f) {
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = margin
                drawTableHeader()
            }
            val rowH = 26f
            if (idx % 2 == 1) canvas.drawRect(margin, y, pageWidth - margin, y + rowH, altRowPaint)
            canvas.drawRect(margin, y, pageWidth - margin, y + rowH, borderPaint)

            val mStatusRaw = morningRecord?.entries?.get(s.id)
            val mTime = morningRecord?.entryTimestamps?.get(s.id).orEmpty()
            val mLabel = if (mStatusRaw != null) {
                "${BusBoardingStatus.safeValueOf(mStatusRaw).morningEnglish}${if (mTime.isNotBlank()) "\n$mTime" else ""}"
            } else "Not Marked"

            val aStatusRaw = afternoonRecord?.entries?.get(s.id)
            val aTime = afternoonRecord?.entryTimestamps?.get(s.id).orEmpty()
            val aLabel = if (aStatusRaw != null) {
                "${BusBoardingStatus.safeValueOf(aStatusRaw).afternoonEnglish}${if (aTime.isNotBlank()) "\n$aTime" else ""}"
            } else "Not Marked"

            val cells = listOf(
                "${idx + 1}",
                "${s.name}\n(${s.fatherName.ifBlank { "-" }})",
                "${s.className}-${s.section}",
                s.mobileNumber.ifBlank { "-" },
                s.villageName.ifBlank { "-" },
                mLabel,
                aLabel
            )
            var x = margin
            cells.forEachIndexed { cIdx, v ->
                drawWrappedText(canvas, v, bodyPaint, x + 3f, y + 3f, (cols[cIdx] - 5f).toInt())
                x += cols[cIdx]
            }
            y += rowH
        }

        y += 22f
        if (y > pageHeight - 50f) {
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = margin + 10f
        }
        drawWrappedText(
            canvas,
            "बस प्रभारी हस्ताक्षर: ________________    प्राचार्य हस्ताक्षर: ________________",
            boldBodyPaint,
            margin,
            y,
            contentWidth.toInt(),
            Layout.Alignment.ALIGN_OPPOSITE
        )
        DocumentVerificationHelper.drawCanvasWatermarkFooter(
            canvas = canvas,
            pageWidth = pageWidth.toFloat(),
            baselineY = pageHeight - 12f,
            documentType = "Bus Route ${route.routeNo} ($dateIso)",
            audit = ExportAuditContext(documentScope = "Bus|${route.routeNo}|$dateIso")
        )

        pdf.finishPage(page)
        val safeRoute = route.routeNo.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(24).ifBlank { "Route" }
        val fileName = "Bus_Route_${safeRoute}_${dateIso}.pdf"
        val outFile = File(exportsDir(context), fileName)
        outFile.outputStream().use { pdf.writeTo(it) }
        pdf.close()
        ExportedArtifact(outFile, "application/pdf", fileName)
    }

    fun generateBusRouteReportCsv(
        context: Context,
        schoolName: String,
        route: BusRoute,
        students: List<Student>,
        dateIso: String,
        morningRecord: TransportAttendanceRecord?,
        afternoonRecord: TransportAttendanceRecord?
    ): Result<ExportedArtifact> = runCatching {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine(listOf("School", schoolName.ifBlank { SCHOOL_FULL_NAME_HI }, "Date", dateIso).joinToString(",") { escapeCsv(it) })
        sb.appendLine(listOf("Route No", route.routeNo, "Route Name", route.routeName, "Bus Number", route.busNumber, "Stops", route.stops).joinToString(",") { escapeCsv(it) })
        sb.appendLine(listOf("Driver", route.driverName, "Driver Mobile", route.driverMobile, "Conductor", route.conductorName, "Conductor Mobile", route.conductorMobile).joinToString(",") { escapeCsv(it) })
        sb.appendLine(
            listOf(
                "Bus In-Charge Teacher 1", route.inchargeTeacherName,
                "In-Charge 1 Mobile", route.inchargeTeacherMobile,
                "Bus In-Charge Teacher 2", route.inchargeTeacher2Name,
                "In-Charge 2 Mobile", route.inchargeTeacher2Mobile,
                "Assigned Students", students.size.toString()
            ).joinToString(",") { escapeCsv(it) }
        )
        sb.appendLine("")
        sb.appendLine(
            listOf(
                "S.No", "Scholar No", "Roll No", "Student Name", "Father Name",
                "Class", "Section", "Parent Mobile", "Village",
                "Morning Status", "Morning Time", "Afternoon Status", "Afternoon Time"
            ).joinToString(",") { escapeCsv(it) }
        )
        students.forEachIndexed { idx, s ->
            val mStatus = morningRecord?.entries?.get(s.id)?.let { BusBoardingStatus.safeValueOf(it).morningEnglish } ?: "Not Marked"
            val mTime = morningRecord?.entryTimestamps?.get(s.id).orEmpty()
            val aStatus = afternoonRecord?.entries?.get(s.id)?.let { BusBoardingStatus.safeValueOf(it).afternoonEnglish } ?: "Not Marked"
            val aTime = afternoonRecord?.entryTimestamps?.get(s.id).orEmpty()
            sb.appendLine(
                listOf(
                    (idx + 1).toString(), s.scholarNo, s.rollNo, s.name, s.fatherName,
                    s.className, s.section, s.mobileNumber, s.villageName,
                    mStatus, mTime, aStatus, aTime
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        val safeRoute = route.routeNo.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(24).ifBlank { "Route" }
        val fileName = "Bus_Route_${safeRoute}_${dateIso}.csv"
        val outFile = File(exportsDir(context), fileName)
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        ExportedArtifact(outFile, "text/csv", fileName)
    }

    private fun studentColumnHeaders(): List<String> = listOf(
        "स्कॉलर क्र. (Scholar No)",
        "रोल नंबर (Roll No)",
        "विद्यार्थी का नाम (Name)",
        "पिता का नाम (Father Name)",
        "माता का नाम (Mother Name)",
        "कक्षा (Class)",
        "सेक्शन (Section)",
        "जन्म तिथि (DOB)",
        "लिंग (Gender)",
        "सामाजिक वर्ग (Category)",
        "अल्पसंख्यक (Minority)",
        "अल्पसंख्यक समुदाय (Minority Community)",
        "ब्लड ग्रुप (Blood Group)",
        "मोबाइल नंबर (Mobile)",
        "वैकल्पिक मोबाइल (Alt Mobile)",
        "ईमेल आईडी (Email)",
        "गांव का नाम (Village)",
        "पता (Address)",
        "बस रूट क्रमांक (Bus Route)",
        "परिवहन माध्यम (Transport)",
        "आधार नंबर (Aadhaar)",
        "पेन नंबर (PEN Number)",
        "समग्र आईडी (Samagra ID)",
        "अपार आईडी (APAAR ID)",
        "UDISE Status",
        "Education Portal 3.0 Status",
        "प्रीवियस स्कूल (Previous School)",
        "विद्यार्थी फोटो (Student Photo)",
        "माता-पिता फोटो (Parents Photo)",
        "दस्तावेज़ संख्या (Docs Count)"
    )

    private fun studentRowValues(s: Student): List<String> = listOf(
        s.scholarNo,
        s.rollNo,
        s.name,
        s.fatherName,
        s.motherName,
        s.className,
        s.section,
        s.dateOfBirth,
        s.gender,
        s.category,
        if (s.isMinorityEffective) "Yes" else "No",
        if (s.isMinorityEffective) s.effectiveMinorityCommunity.englishLabel else "Not Applicable",
        s.bloodGroup,
        s.mobileNumber,
        s.alternateMobile,
        s.email,
        s.villageName,
        s.address,
        s.busRouteNo,
        s.transportMode,
        s.aadhaarNumber,
        s.penNumber,
        s.samagraId,
        s.apaarId,
        com.example.data.model.UdiseStatus.safeValueOf(s.udiseStatus).englishLabel,
        com.example.data.model.EduPortalStatus.safeValueOf(s.eduPortalStatus).englishLabel,
        s.previousSchool,
        if (s.photoBase64.isNotBlank()) "Uploaded" else "Missing",
        if (s.parentsPhotoBase64.isNotBlank()) "Uploaded" else "Missing",
        s.documentCount.toString()
    )

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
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
