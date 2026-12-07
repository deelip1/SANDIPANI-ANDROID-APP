package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.R
import com.example.data.model.PratibhaParvConsolidatedDashboard
import com.example.data.model.PratibhaParvRemedialPlan
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetAnalysis
import com.example.data.model.PratibhaParvStudentAnalysis
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.formatPratibhaNumber
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates official A4 Landscape PDFs faithfully reproducing the 3-page Madhya Pradesh
 * Sandipani Vidyalaya "प्रतिभा पर्व 2026 : विद्यार्थीवार–प्रश्नवार विश्लेषण पत्रक" template,
 * plus automatic 51+ student pagination, individual student report PDF, remedial plan PDF,
 * school consolidated report PDF, and native PdfRenderer preview bitmaps.
 */
object PratibhaParvPdfExporter {

    const val LOGOS_DRAWN_PER_PAGE = 1
    private const val PAGE_W = 842
    private const val PAGE_H = 595
    private const val MARGIN_X = 24f
    private const val STUDENTS_PER_SHEET = 25

    private val HINDI_SHEET_LETTERS = listOf("क", "ख", "ग", "घ", "ङ", "च")

    private fun gradeBadgeColor(grade: String): Int = when (grade.uppercase(Locale.ROOT)) {
        "A+" -> Color.rgb(22, 101, 52)
        "A" -> Color.rgb(34, 125, 74)
        "B+" -> Color.rgb(15, 118, 110)
        "B" -> Color.rgb(14, 116, 144)
        "C+" -> Color.rgb(29, 78, 216)
        "C" -> Color.rgb(59, 91, 219)
        "D" -> Color.rgb(161, 98, 7)
        "E" -> Color.rgb(185, 28, 28)
        else -> Color.rgb(71, 85, 105)
    }

    /**
     * Generates the official multi-page A4 Landscape PDF:
     * - Sheet 1 (क): Students 1–25
     * - Sheet 1 (ख): Students 26–50 (+ automatic Sheet 1 (ग) 51–75, etc. if >50 students)
     *   with the 5 official summary rows (पूर्ण सही, आंशिक सही, गलत उत्तर, प्रयास नहीं, % पूर्ण सही)
     *   on the final student sheet
     * - Sheet 2 (सारांश : ग्रेडवार परिणाम एवं सुधार की योजना): Section A (Top 10 weak Qs) + Section B (Grades) + Signatures
     */
    fun generateOfficialPratibhaParvPdf(
        context: Context,
        schoolNameHi: String,
        sheet: PratibhaParvSheet,
        analysis: PratibhaParvSheetAnalysis
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        val questions = sheet.effectiveQuestions
        val totalStudents = analysis.studentRows.size
        // Always produce at least 2 student sheets (1–25 and 26–50) to match the official 3-page format,
        // or more when enrolled > 50 (e.g. 51–75, 76–100)
        val studentPageCount = maxOf(2, (totalStudents + STUDENTS_PER_SHEET - 1) / STUDENTS_PER_SHEET)
        val totalPages = studentPageCount + 1

        for (pageIdx in 0 until studentPageCount) {
            val startSerial = pageIdx * STUDENTS_PER_SHEET + 1
            val endSerial = (pageIdx + 1) * STUDENTS_PER_SHEET
            val slice = analysis.studentRows.drop(pageIdx * STUDENTS_PER_SHEET).take(STUDENTS_PER_SHEET)
            val isLastStudentSheet = pageIdx == studentPageCount - 1
            val sheetLetter = HINDI_SHEET_LETTERS.getOrElse(pageIdx) { "${pageIdx + 1}" }
            val subtitle = if (isLastStudentSheet) {
                "शीट 1 ($sheetLetter) · विद्यार्थी $startSerial–$endSerial · गणना सभी पृष्ठों के लिए"
            } else {
                "शीट 1 ($sheetLetter) · विद्यार्थी $startSerial–$endSerial"
            }

            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageIdx + 1).create()
            val page = doc.startPage(pageInfo)
            drawStudentAnalysisSheetPage(
                canvas = page.canvas,
                logoBmp = logoBmp,
                schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                sheet = sheet,
                analysis = analysis,
                questions = questions,
                slice = slice,
                startSerial = startSerial,
                subtitle = subtitle,
                includeSummaryRows = isLastStudentSheet,
                pageNumber = pageIdx + 1,
                totalPages = totalPages
            )
            doc.finishPage(page)
        }

        // Final Summary Page (शीट 2 — सारांश : ग्रेडवार परिणाम एवं सुधार की योजना)
        val summaryPageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, totalPages).create()
        val summaryPage = doc.startPage(summaryPageInfo)
        drawSummarySheet2Page(
            canvas = summaryPage.canvas,
            logoBmp = logoBmp,
            schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
            sheet = sheet,
            analysis = analysis,
            pageNumber = totalPages,
            totalPages = totalPages
        )
        doc.finishPage(summaryPage)

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safeSub = sheet.subjectName.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(20).ifBlank { "subject" }
        val fileName = "PratibhaParv_${sheet.examYear}_Class${sheet.className}_${sheet.section}_${safeSub}_$stamp.pdf"
        val outFile = File(context.cacheDir, fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        logoBmp?.recycle()

        ExportedArtifact(
            file = outFile,
            mimeType = "application/pdf",
            displayName = fileName
        )
    }

    private fun drawCommonHeader(
        canvas: Canvas,
        logoBmp: Bitmap?,
        schoolNameHi: String,
        title: String,
        subtitle: String,
        sheet: PratibhaParvSheet,
        analysis: PratibhaParvSheetAnalysis
    ): Float {
        // Strictly ONE official school logo per page header (top-left, matching PDF template)
        if (logoBmp != null) {
            canvas.drawBitmap(logoBmp, null, RectF(MARGIN_X, 12f, MARGIN_X + 46f, 56f), Paint(Paint.FILTER_BITMAP_FLAG))
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 42, 92)
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(title, PAGE_W / 2f, 30f, titlePaint)
        canvas.drawText(subtitle, PAGE_W / 2f, 44f, subPaint)

        // Teal-blue divider line matching template
        val accentLine = Paint().apply {
            color = Color.rgb(13, 148, 136)
            strokeWidth = 1.6f
        }
        canvas.drawLine(MARGIN_X, 60f, PAGE_W - MARGIN_X, 60f, accentLine)

        // Metadata strip
        val metaLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.4f
        }
        val yMeta = 74f
        val presentDisplay = analysis.totalPresentAssessed + analysis.totalIncomplete
        val metaItems = listOf(
            "विद्यालय का नाम : " to schoolNameHi.take(40),
            "कक्षा : " to "${sheet.className}-${sheet.section}",
            "विषय : " to sheet.subjectName.take(22),
            "दर्ज संख्या : " to "${analysis.totalEnrolled}",
            "उपस्थित : " to "$presentDisplay",
            "विषय शिक्षक : " to sheet.teacherName.ifBlank { "—" }.take(22)
        )
        var xCursor = MARGIN_X
        val slots = floatArrayOf(225f, 75f, 138f, 84f, 72f, 200f)
        metaItems.forEachIndexed { idx, (lbl, value) ->
            canvas.drawText(lbl, xCursor, yMeta, metaLabel)
            val lw = metaLabel.measureText(lbl)
            canvas.drawText(value, xCursor + lw, yMeta, metaVal)
            val under = Paint().apply { color = Color.rgb(148, 163, 184); strokeWidth = 0.6f }
            canvas.drawLine(xCursor + lw, yMeta + 2.5f, xCursor + slots[idx] - 8f, yMeta + 2.5f, under)
            xCursor += slots[idx]
        }
        return 82f
    }

    private fun drawStudentAnalysisSheetPage(
        canvas: Canvas,
        logoBmp: Bitmap?,
        schoolNameHi: String,
        sheet: PratibhaParvSheet,
        analysis: PratibhaParvSheetAnalysis,
        questions: List<com.example.data.model.PratibhaParvQuestionItem>,
        slice: List<PratibhaParvStudentAnalysis>,
        startSerial: Int,
        subtitle: String,
        includeSummaryRows: Boolean,
        pageNumber: Int,
        totalPages: Int
    ) {
        val topY = drawCommonHeader(
            canvas = canvas,
            logoBmp = logoBmp,
            schoolNameHi = schoolNameHi,
            title = "प्रतिभा पर्व ${sheet.examYear} : विद्यार्थीवार–प्रश्नवार विश्लेषण पत्रक",
            subtitle = subtitle,
            sheet = sheet,
            analysis = analysis
        )

        val tableW = PAGE_W - 2 * MARGIN_X // 794pt
        val srW = 24f
        val nameW = 114f
        val totalW = 36f
        val gradeW = 34f
        val qCount = questions.size.coerceAtLeast(1)
        val qW = (tableW - srW - nameW - totalW - gradeW) / qCount

        val xSr = MARGIN_X
        val xName = xSr + srW
        val xQStart = xName + nameW
        val xTotal = xQStart + qCount * qW
        val xGrade = xTotal + totalW
        val xEnd = MARGIN_X + tableW

        val navyBg = Paint().apply { color = Color.rgb(30, 43, 88) }
        val lightBlueBg = Paint().apply { color = Color.rgb(226, 238, 250) }
        val stripeBg = Paint().apply { color = Color.rgb(248, 250, 252) }
        val borderPaint = Paint().apply { color = Color.rgb(148, 163, 184); strokeWidth = 0.6f; style = Paint.Style.STROKE }
        val boldBorder = Paint().apply { color = Color.rgb(30, 43, 88); strokeWidth = 1.2f }

        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val navyBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 42, 92)
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val labelRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 42, 92)
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val cellText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 7.2f
            textAlign = Paint.Align.CENTER
        }
        val nameText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 7.2f
            textAlign = Paint.Align.LEFT
        }
        val absentText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(185, 28, 28)
            textSize = 7.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val hRow1 = 15f
        val hRow2 = 14f
        val hRow3 = 13f
        val bottomReserved = if (includeSummaryRows) 88f else 22f
        val availFor25 = (PAGE_H - bottomReserved - (topY + hRow1 + hRow2 + hRow3)).coerceAtLeast(320f)
        val studentRowH = (availFor25 / STUDENTS_PER_SHEET).coerceIn(13.2f, 17.5f)

        // Header Row 1: क्र. | प्रश्न क्रमांक → | 1..26 | कुल | ग्रेड
        canvas.drawRect(xSr, topY, xQStart, topY + hRow1 + hRow2, lightBlueBg)
        canvas.drawRect(xQStart, topY, xTotal, topY + hRow1, navyBg)
        canvas.drawRect(xTotal, topY, xEnd, topY + hRow1 + hRow2, lightBlueBg)

        canvas.drawText("क्र.", xSr + srW / 2f, topY + 18f, navyBold)
        canvas.drawText("प्रश्न क्रमांक →", xQStart - 4f, topY + 10.5f, labelRight)
        questions.forEachIndexed { idx, q ->
            val cx = xQStart + idx * qW + qW / 2f
            canvas.drawText("${q.questionNumber}", cx, topY + 10.5f, whiteBold)
        }
        canvas.drawText("कुल", xTotal + totalW / 2f, topY + 10.5f, navyBold)
        canvas.drawText("ग्रेड", xGrade + gradeW / 2f, topY + 18f, navyBold)

        // Header Row 2: पूर्णांक → | 1..5 | 60
        val yRow2 = topY + hRow1
        canvas.drawText("पूर्णांक →", xQStart - 4f, yRow2 + 10f, labelRight)
        questions.forEachIndexed { idx, q ->
            val cx = xQStart + idx * qW + qW / 2f
            canvas.drawText(formatPratibhaNumber(q.maxMarks), cx, yRow2 + 10f, navyBold)
        }
        canvas.drawText(formatPratibhaNumber(analysis.maxMarks), xTotal + totalW / 2f, yRow2 + 10f, navyBold)

        // Header Row 3: विद्यार्थी का नाम ↓ | instruction bar | प्राप्तांक
        val yRow3 = yRow2 + hRow2
        val instrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 6.9f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("विद्यार्थी का नाम ↓", xName + nameW - 4f, yRow3 + 9.5f, labelRight)
        canvas.drawText(
            "प्रत्येक बॉक्स में उस प्रश्न के प्राप्तांक लिखें · गलत उत्तर = 0 · प्रयास नहीं किया = — (डैश)",
            (xQStart + xTotal) / 2f,
            yRow3 + 9.5f,
            instrPaint
        )
        canvas.drawText("प्राप्तांक", xTotal + totalW / 2f, yRow3 + 9.5f, instrPaint)

        // Draw 25 student rows (actual data + blank template lines up to 25 if fewer)
        var y = yRow3 + hRow3
        for (i in 0 until STUDENTS_PER_SHEET) {
            val serial = startSerial + i
            val row = slice.getOrNull(i)
            if (i % 2 == 1) {
                canvas.drawRect(xSr, y, xEnd, y + studentRowH, stripeBg)
            }
            val textY = y + studentRowH * 0.72f
            canvas.drawText("$serial", xSr + srW / 2f, textY, cellText)

            if (row != null) {
                val clippedName = ellipsizeForWidth(row.studentName, nameText, nameW - 6f)
                canvas.drawText(clippedName, xName + 3f, textY, nameText)
                if (row.isAbsent) {
                    questions.forEachIndexed { qIdx, _ ->
                        val cx = xQStart + qIdx * qW + qW / 2f
                        canvas.drawText("AB", cx, textY, absentText)
                    }
                    canvas.drawText("AB", xTotal + totalW / 2f, textY, absentText)
                    canvas.drawText("AB", xGrade + gradeW / 2f, textY, absentText)
                } else {
                    questions.forEachIndexed { qIdx, q ->
                        val tok = row.questionMarks[q.questionNumber.toString()].orEmpty()
                        if (tok.isNotBlank()) {
                            val cx = xQStart + qIdx * qW + qW / 2f
                            canvas.drawText(tok, cx, textY, cellText)
                        }
                    }
                    if (row.isComplete) {
                        canvas.drawText(formatPratibhaNumber(row.totalObtained), xTotal + totalW / 2f, textY, navyBold)
                        canvas.drawText(row.grade, xGrade + gradeW / 2f, textY, navyBold)
                    } else if (row.enteredQuestionsCount > 0) {
                        canvas.drawText(formatPratibhaNumber(row.totalObtained), xTotal + totalW / 2f, textY, cellText)
                        canvas.drawText("अपूर्ण", xGrade + gradeW / 2f, textY, absentText)
                    }
                }
            }
            canvas.drawLine(xSr, y + studentRowH, xEnd, y + studentRowH, borderPaint)
            y += studentRowH
        }

        // Draw vertical gridlines across header + 25 student rows
        val gridBottom = y
        canvas.drawRect(xSr, topY, xEnd, gridBottom, borderPaint)
        canvas.drawLine(xName, topY, xName, gridBottom, borderPaint)
        canvas.drawLine(xQStart, topY, xQStart, gridBottom, borderPaint)
        for (qIdx in 1 until qCount) {
            val gx = xQStart + qIdx * qW
            canvas.drawLine(gx, topY, gx, yRow3, borderPaint)
            canvas.drawLine(gx, yRow3 + hRow3, gx, gridBottom, borderPaint)
        }
        canvas.drawLine(xTotal, topY, xTotal, gridBottom, borderPaint)
        canvas.drawLine(xGrade, topY, xGrade, gridBottom, borderPaint)
        canvas.drawLine(xSr, yRow2, xTotal, yRow2, borderPaint)
        canvas.drawLine(xSr, yRow3, xEnd, yRow3, borderPaint)
        canvas.drawLine(xSr, yRow3 + hRow3, xEnd, yRow3 + hRow3, boldBorder)

        // Official 5 bottom summary rows on the last student sheet (matching Page 2 of template)
        if (includeSummaryRows) {
            val sumRowH = 13.5f
            val sumTop = gridBottom
            canvas.drawLine(xSr, sumTop, xEnd, sumTop, boldBorder)

            val summaryDefs = listOf(
                Triple("पूर्ण सही", Color.rgb(16, 185, 129)) { qa: com.example.data.model.PratibhaParvQuestionAnalysis ->
                    if (qa.assessedCount > 0) "${qa.fullCorrectCount}" else "—"
                },
                Triple("आंशिक सही", Color.rgb(20, 184, 166)) { qa ->
                    if (qa.assessedCount > 0) "${qa.partialCorrectCount}" else "—"
                },
                Triple("गलत उत्तर", Color.rgb(180, 83, 9)) { qa ->
                    if (qa.assessedCount > 0) "${qa.wrongCount}" else "—"
                },
                Triple("प्रयास नहीं", Color.rgb(100, 116, 139)) { qa ->
                    if (qa.assessedCount > 0) "${qa.notAttemptedCount}" else "—"
                },
                Triple("% पूर्ण सही", Color.rgb(30, 43, 88)) { qa ->
                    if (qa.assessedCount > 0) "${qa.fullCorrectPercent.toInt()}%" else "—"
                }
            )

            var sy = sumTop
            summaryDefs.forEachIndexed { idx, (label, barColor, valueFn) ->
                if (idx == 4) {
                    canvas.drawRect(xSr, sy, xEnd, sy + sumRowH, lightBlueBg)
                } else if (idx % 2 == 1) {
                    canvas.drawRect(xSr, sy, xEnd, sy + sumRowH, stripeBg)
                }
                // Left colored accent bar matching Page 2
                val accentBar = Paint().apply { color = barColor }
                canvas.drawRect(xName, sy, xName + 2.5f, sy + sumRowH, accentBar)
                val ty = sy + sumRowH * 0.72f
                canvas.drawText(label, xQStart - 4f, ty, labelRight)
                val valPaint = if (idx == 4) navyBold else cellText
                analysis.questionRows.forEachIndexed { qIdx, qa ->
                    val cx = xQStart + qIdx * qW + qW / 2f
                    canvas.drawText(valueFn(qa), cx, ty, valPaint)
                }
                canvas.drawLine(xSr, sy + sumRowH, xEnd, sy + sumRowH, borderPaint)
                sy += sumRowH
            }
            val sumBottom = sy
            canvas.drawRect(xSr, sumTop, xEnd, sumBottom, borderPaint)
            canvas.drawLine(xQStart, sumTop, xQStart, sumBottom, borderPaint)
            for (qIdx in 1 until qCount) {
                val gx = xQStart + qIdx * qW
                canvas.drawLine(gx, sumTop, gx, sumBottom, borderPaint)
            }
            canvas.drawLine(xTotal, sumTop, xTotal, sumBottom, borderPaint)
            canvas.drawLine(xGrade, sumTop, xGrade, sumBottom, borderPaint)
        }

        drawPageFooter(canvas, sheet, pageNumber, totalPages)
    }

    private fun drawSummarySheet2Page(
        canvas: Canvas,
        logoBmp: Bitmap?,
        schoolNameHi: String,
        sheet: PratibhaParvSheet,
        analysis: PratibhaParvSheetAnalysis,
        pageNumber: Int,
        totalPages: Int
    ) {
        val topY = drawCommonHeader(
            canvas = canvas,
            logoBmp = logoBmp,
            schoolNameHi = schoolNameHi,
            title = "सारांश : ग्रेडवार परिणाम एवं सुधार की योजना",
            subtitle = "शीट 2 · प्रतिभा पर्व ${sheet.examYear}",
            sheet = sheet,
            analysis = analysis
        )

        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 42, 92)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerBg = Paint().apply { color = Color.rgb(219, 234, 254) }
        val totalRowBg = Paint().apply { color = Color.rgb(241, 245, 249) }
        val borderPaint = Paint().apply { color = Color.rgb(100, 116, 139); strokeWidth = 0.7f; style = Paint.Style.STROKE }
        val headerTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 42, 92)
            textSize = 7.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cellCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 7.5f
            textAlign = Paint.Align.CENTER
        }
        val textPaintLeft = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 7.1f
        }
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val ySecHeading = topY + 13f
        val leftX = MARGIN_X
        val leftW = 544f
        val rightX = leftX + leftW + 14f
        val rightW = (PAGE_W - MARGIN_X) - rightX // 236f

        // --- SECTION A (Left): Top 10 Questions Requiring Support ---
        canvas.drawText(
            "क. वे 10 प्रश्न जिनमें विद्यार्थियों का प्रदर्शन कम रहा और सहयोग की आवश्यकता है",
            leftX,
            ySecHeading,
            sectionPaint
        )
        val tableTop = ySecHeading + 6f
        val headerH = 26f
        val colWidths = floatArrayOf(24f, 40f, 134f, 46f, 128f, 172f)
        val colHeaders = listOf(
            "क्र.",
            "प्रश्न\nक्रमांक",
            "अधिगम प्रतिफल (LO)",
            "% पूर्ण सही",
            "संभावित कारण\n(अवधारणा/गणना/समझ/समय/अन्य)",
            "सुधार की योजना"
        )
        canvas.drawRect(leftX, tableTop, leftX + leftW, tableTop + headerH, headerBg)
        var cx = leftX
        colWidths.forEachIndexed { idx, w ->
            val lines = colHeaders[idx].split("\n")
            if (lines.size == 1) {
                canvas.drawText(lines[0], cx + w / 2f, tableTop + 16f, headerTxt)
            } else {
                canvas.drawText(lines[0], cx + w / 2f, tableTop + 11f, headerTxt)
                val subH = Paint(headerTxt).apply { textSize = 6.2f; typeface = Typeface.DEFAULT }
                canvas.drawText(lines[1], cx + w / 2f, tableTop + 21f, subH)
            }
            cx += w
        }

        val rowH = 38.5f
        var ly = tableTop + headerH
        analysis.top10WeakQuestions.take(10).forEach { row ->
            var rx = leftX
            canvas.drawText("${row.rank}", rx + colWidths[0] / 2f, ly + rowH * 0.55f, cellCenter)
            rx += colWidths[0]
            val qStr = row.questionNumber?.let { "प्र. $it" } ?: "—"
            canvas.drawText(qStr, rx + colWidths[1] / 2f, ly + rowH * 0.55f, cellCenter)
            rx += colWidths[1]
            drawWrappedCell(canvas, row.loLabel, textPaintLeft, rx + 3f, ly + 3f, (colWidths[2] - 6f).toInt(), rowH - 5f)
            rx += colWidths[2]
            val pctStr = row.fullCorrectPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—"
            canvas.drawText(pctStr, rx + colWidths[3] / 2f, ly + rowH * 0.55f, cellCenter)
            rx += colWidths[3]
            val causeText = listOf(row.possibleCauseCategory, row.customCauseDetail)
                .filter { it.isNotBlank() }
                .joinToString(" — ")
                .ifBlank { if (row.isAvailable) "" else "—" }
            drawWrappedCell(canvas, causeText, textPaintLeft, rx + 3f, ly + 3f, (colWidths[4] - 6f).toInt(), rowH - 5f)
            rx += colWidths[4]
            val planText = row.improvementPlan.ifBlank { if (row.isAvailable) "" else "—" }
            drawWrappedCell(canvas, planText, textPaintLeft, rx + 3f, ly + 3f, (colWidths[5] - 6f).toInt(), rowH - 5f)

            canvas.drawLine(leftX, ly + rowH, leftX + leftW, ly + rowH, borderPaint)
            ly += rowH
        }
        // Left table outer + vertical borders
        canvas.drawRect(leftX, tableTop, leftX + leftW, ly, borderPaint)
        canvas.drawLine(leftX, tableTop + headerH, leftX + leftW, tableTop + headerH, borderPaint)
        var vx = leftX
        for (i in 0 until colWidths.size - 1) {
            vx += colWidths[i]
            canvas.drawLine(vx, tableTop, vx, ly, borderPaint)
        }

        // --- SECTION B (Right): Grade-Wise Student Distribution ---
        canvas.drawText("ख. ग्रेडवार विद्यार्थी संख्या", rightX, ySecHeading, sectionPaint)
        val gCols = floatArrayOf(44f, 70f, 64f, rightW - 178f)
        val gHeaderH = 26f
        canvas.drawRect(rightX, tableTop, rightX + rightW, tableTop + gHeaderH, headerBg)
        val gHeaders = listOf("ग्रेड", "प्रतिशत", "प्राप्तांक\n${formatPratibhaNumber(analysis.maxMarks)} में से", "विद्यार्थी\nसंख्या")
        var gx = rightX
        gCols.forEachIndexed { idx, w ->
            val lines = gHeaders[idx].split("\n")
            if (lines.size == 1) {
                canvas.drawText(lines[0], gx + w / 2f, tableTop + 16f, headerTxt)
            } else {
                canvas.drawText(lines[0], gx + w / 2f, tableTop + 11f, headerTxt)
                canvas.drawText(lines[1], gx + w / 2f, tableTop + 21f, headerTxt)
            }
            gx += w
        }

        val gRowH = 28.5f
        var gy = tableTop + gHeaderH
        analysis.gradeDistribution.forEach { gRow ->
            val badgeBg = Paint().apply { color = gradeBadgeColor(gRow.grade) }
            canvas.drawRect(rightX, gy, rightX + gCols[0], gy + gRowH, badgeBg)
            canvas.drawText(gRow.grade, rightX + gCols[0] / 2f, gy + gRowH * 0.62f, badgeText)

            canvas.drawText(gRow.percentLabelHi, rightX + gCols[0] + gCols[1] / 2f, gy + gRowH * 0.62f, cellCenter)
            canvas.drawText(gRow.marksRangeLabel, rightX + gCols[0] + gCols[1] + gCols[2] / 2f, gy + gRowH * 0.62f, cellCenter)
            val boldCount = Paint(cellCenter).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 8.5f }
            canvas.drawText("${gRow.studentCount}", rightX + gCols[0] + gCols[1] + gCols[2] + gCols[3] / 2f, gy + gRowH * 0.62f, boldCount)
            canvas.drawLine(rightX, gy + gRowH, rightX + rightW, gy + gRowH, borderPaint)
            gy += gRowH
        }

        // अनुपस्थित (Absent) row
        val abRowH = 26f
        canvas.drawText("अनुपस्थित (AB)", rightX + (gCols[0] + gCols[1] + gCols[2]) / 2f, gy + abRowH * 0.62f, cellCenter)
        canvas.drawText("${analysis.totalAbsent}", rightX + gCols[0] + gCols[1] + gCols[2] + gCols[3] / 2f, gy + abRowH * 0.62f, cellCenter)
        canvas.drawLine(rightX, gy + abRowH, rightX + rightW, gy + abRowH, borderPaint)
        gy += abRowH

        // Separate Incomplete row if any incomplete entries exist (never assigned a grade!)
        if (analysis.totalIncomplete > 0) {
            canvas.drawText("अपूर्ण प्रविष्टि (ग्रेड रहित)", rightX + (gCols[0] + gCols[1] + gCols[2]) / 2f, gy + abRowH * 0.62f, cellCenter)
            canvas.drawText("${analysis.totalIncomplete}", rightX + gCols[0] + gCols[1] + gCols[2] + gCols[3] / 2f, gy + abRowH * 0.62f, cellCenter)
            canvas.drawLine(rightX, gy + abRowH, rightX + rightW, gy + abRowH, borderPaint)
            gy += abRowH
        }

        // कुल (= दर्ज संख्या) row
        canvas.drawRect(rightX, gy, rightX + rightW, gy + abRowH, totalRowBg)
        val totalLbl = Paint(headerTxt).apply { textSize = 8.2f }
        canvas.drawText("कुल (= दर्ज संख्या)", rightX + (gCols[0] + gCols[1] + gCols[2]) / 2f, gy + abRowH * 0.62f, totalLbl)
        canvas.drawText("${analysis.totalEnrolled}", rightX + gCols[0] + gCols[1] + gCols[2] + gCols[3] / 2f, gy + abRowH * 0.62f, totalLbl)
        gy += abRowH

        // Right table borders
        canvas.drawRect(rightX, tableTop, rightX + rightW, gy, borderPaint)
        canvas.drawLine(rightX, tableTop + gHeaderH, rightX + rightW, tableTop + gHeaderH, borderPaint)
        val gradeRowsEnd = tableTop + gHeaderH + analysis.gradeDistribution.size * gRowH
        var rvx = rightX
        for (i in 0 until gCols.size - 1) {
            rvx += gCols[i]
            val bottomV = if (i == gCols.size - 2) gy else gradeRowsEnd
            canvas.drawLine(rvx, tableTop, rvx, bottomV, borderPaint)
        }

        // Signature Strip at bottom matching Page 3
        val sigY = PAGE_H - 42f
        val sigLine = Paint().apply { color = Color.rgb(30, 41, 59); strokeWidth = 0.9f }
        val sigText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val sigLabels = listOf(
            "विषय शिक्षक (हस्ताक्षर एवं दिनांक)",
            "परीक्षा प्रभारी (हस्ताक्षर)",
            "प्रधानाध्यापक (हस्ताक्षर)"
        )
        val segW = (PAGE_W - 2 * MARGIN_X) / 3f
        sigLabels.forEachIndexed { idx, lbl ->
            val sx1 = MARGIN_X + idx * segW + 18f
            val sx2 = MARGIN_X + (idx + 1) * segW - 18f
            canvas.drawLine(sx1, sigY, sx2, sigY, sigLine)
            canvas.drawText(lbl, (sx1 + sx2) / 2f, sigY + 13f, sigText)
        }

        drawPageFooter(canvas, sheet, pageNumber, totalPages)
    }

    private fun drawPageFooter(canvas: Canvas, sheet: PratibhaParvSheet, pageNumber: Int, totalPages: Int) {
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 7.2f
        }
        val dateStr = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
        canvas.drawText(
            "सत्र: ${sheet.academicSession} • स्थिति: ${sheet.statusEnum.labelHi} • दिनांक: $dateStr",
            MARGIN_X,
            PAGE_H - 10f,
            footerPaint
        )
        val rightFooter = Paint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("पृष्ठ $pageNumber / $totalPages", PAGE_W - MARGIN_X, PAGE_H - 10f, rightFooter)
    }

    private fun drawWrappedCell(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        widthPx: Int,
        maxHeightPx: Float
    ) {
        if (text.isBlank() || widthPx <= 4) return
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setMaxLines(4)
            .build()
        canvas.save()
        canvas.clipRect(x, y, x + widthPx, y + maxHeightPx)
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun ellipsizeForWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    /**
     * Generates a Consolidated School-Level Pratibha Parv PDF (Class & Subject separate breakdown).
     */
    fun generateConsolidatedSchoolPdf(
        context: Context,
        schoolNameHi: String,
        academicSession: String,
        dashboard: PratibhaParvConsolidatedDashboard,
        remedialPlans: List<PratibhaParvRemedialPlan>
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        if (logoBmp != null) {
            canvas.drawBitmap(logoBmp, null, RectF(MARGIN_X, 14f, MARGIN_X + 46f, 58f), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 42, 92)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("$schoolNameHi — समेकित प्रतिभा पर्व रिपोर्ट", PAGE_W / 2f, 30f, titleP)
        canvas.drawText(
            "सत्र: $academicSession • कुल पत्रक: ${dashboard.totalSheets} (अनुमोदित: ${dashboard.approvedOrPublishedSheets}) • औसत प्राप्तांक: ${formatPratibhaNumber(dashboard.averageMarks)} (${String.format(Locale.US, "%.1f%%", dashboard.averagePercentage)})",
            PAGE_W / 2f,
            46f,
            subP
        )

        val headerBg = Paint().apply { color = Color.rgb(30, 43, 88) }
        val headerTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 8f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val cellP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42); textSize = 8f }
        val borderP = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 0.6f; style = Paint.Style.STROKE }

        var y = 74f
        val cols = floatArrayOf(MARGIN_X, 82f, 224f, 352f, 412f, 472f, 530f, 594f, 660f, 730f, PAGE_W - MARGIN_X)
        val hdrs = listOf("कक्षा-से.", "विषय", "विषय शिक्षक", "दर्ज", "उपस्थित", "अनुप.", "औसत अंक", "औसत %", "A+/A", "स्थिति")
        canvas.drawRect(cols.first(), y, cols.last(), y + 20f, headerBg)
        hdrs.forEachIndexed { i, h -> canvas.drawText(h, cols[i] + 4f, y + 13f, headerTxt) }
        y += 20f

        dashboard.subjectStats.take(20).forEach { st ->
            val vals = listOf(
                "${st.className}-${st.section}",
                st.subjectName.take(22),
                st.teacherName.ifBlank { "—" }.take(18),
                "${st.enrolledCount}",
                "${st.appearedCount}",
                "${st.absentCount}",
                "${formatPratibhaNumber(st.averageMarks)}/${formatPratibhaNumber(st.maxMarks)}",
                String.format(Locale.US, "%.1f%%", st.averagePercentage),
                "${st.aPlusAndACount}",
                st.status.labelHi.take(12)
            )
            vals.forEachIndexed { i, v -> canvas.drawText(v, cols[i] + 4f, y + 13f, cellP) }
            canvas.drawLine(cols.first(), y + 18f, cols.last(), y + 18f, borderP)
            y += 18f
        }

        y += 14f
        val remHdr = Paint(cellP).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); color = Color.rgb(24, 42, 92) }
        canvas.drawText(
            "उपचारात्मक शिक्षण स्थिति — कुल योजनाएँ: ${remedialPlans.size} | लंबित: ${dashboard.remedialPendingCount} | प्रगति पर: ${dashboard.remedialInProgressCount} | पूर्ण: ${dashboard.remedialCompletedCount} | पुनर्मूल्यांकन: ${dashboard.remedialReassessedCount}",
            MARGIN_X,
            y.coerceAtMost(PAGE_H - 28f),
            remHdr
        )

        doc.finishPage(page)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "PratibhaParv_SchoolConsolidated_$stamp.pdf"
        val outFile = File(context.cacheDir, fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        logoBmp?.recycle()

        ExportedArtifact(
            file = outFile,
            mimeType = "application/pdf",
            displayName = fileName
        )
    }

    /**
     * Renders PDF pages to Bitmaps for in-app PDF Preview before printing/downloading.
     */
    fun renderPdfPreviewPages(pdfFile: File): Result<List<Bitmap>> = runCatching {
        val bitmaps = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val scale = 1.5f
                        val w = (page.width * scale).toInt().coerceIn(320, 1400)
                        val h = (page.height * scale).toInt().coerceIn(220, 1000)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmaps += bmp
                    }
                }
            }
        }
        bitmaps
    }
}
