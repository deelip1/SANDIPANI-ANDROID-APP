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
import com.example.R
import com.example.data.model.CompetencyAchievementLevel
import com.example.data.model.CompetencyDomainColumn
import com.example.data.model.CompetencyRemedialPlan
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StudentCompetencyAssessment
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CompetencyPdfReportKind(val labelHi: String, val labelEn: String) {
    STUDENT_REPORT_CARD("विद्यार्थी समग्र दक्षता एवं प्रगति रिपोर्ट कार्ड", "Individual Student Competency Report Card"),
    STUDENT_HISTORY("विद्यार्थी मूल्यांकन इतिहास रिपोर्ट", "Individual Student Assessment History"),
    SUBJECT_CLASS("विषयवार कक्षा दक्षता रिपोर्ट", "Subject-wise Class Report"),
    CLASS_CONSOLIDATED("कक्षावार समेकित दक्षता रिपोर्ट", "Class-wise Consolidated Competency Report"),
    TEACHER_COMPLETION("शिक्षकवार मूल्यांकन पूर्णता समीक्षा", "Teacher-wise Assessment Completion Report"),
    REMEDIAL_TEACHING("उपचारात्मक शिक्षण एवं पुनर्मूल्यांकन रिपोर्ट", "Remedial Teaching Report"),
    ORAL_RECORD("मौखिक दक्षता परीक्षा अभिलेख", "Oral Assessment Record"),
    WRITTEN_RECORD("लिखित दक्षता परीक्षा अभिलेख", "Written Assessment Record")
}

object CompetencyReportPdfExporter {
    private const val A4_W = 595
    private const val A4_H = 842
    private const val MARGIN = 26f
    const val LOGOS_DRAWN_PER_PAGE = 1

    private fun loadLogo(context: Context): Bitmap? =
        runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo) }.getOrNull()

    private fun levelBgColor(level: CompetencyAchievementLevel?): Int = when (level) {
        CompetencyAchievementLevel.LEVEL_4 -> Color.rgb(219, 245, 230)
        CompetencyAchievementLevel.LEVEL_3 -> Color.rgb(225, 238, 255)
        CompetencyAchievementLevel.LEVEL_2 -> Color.rgb(255, 244, 214)
        CompetencyAchievementLevel.LEVEL_1 -> Color.rgb(255, 224, 224)
        CompetencyAchievementLevel.NOT_ASSESSED -> Color.rgb(242, 244, 248)
        null -> Color.rgb(248, 249, 250)
    }

    private fun levelTextColor(level: CompetencyAchievementLevel?): Int = when (level) {
        CompetencyAchievementLevel.LEVEL_4 -> Color.rgb(16, 114, 62)
        CompetencyAchievementLevel.LEVEL_3 -> Color.rgb(22, 74, 155)
        CompetencyAchievementLevel.LEVEL_2 -> Color.rgb(166, 98, 0)
        CompetencyAchievementLevel.LEVEL_1 -> Color.rgb(176, 28, 28)
        CompetencyAchievementLevel.NOT_ASSESSED -> Color.rgb(100, 110, 125)
        null -> Color.rgb(130, 138, 150)
    }

    private fun drawOfficialHeader(
        canvas: Canvas,
        logo: Bitmap?,
        schoolNameHi: String,
        titleHi: String,
        subtitle: String
    ): Float {
        // Strictly ONE official school logo per page (top-left)
        if (logo != null) {
            canvas.drawBitmap(logo, null, RectF(MARGIN, 18f, MARGIN + 46f, 64f), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 42, 92)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(75, 85, 105)
            textSize = 8.5f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 92, 62)
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textX = MARGIN + 56f
        canvas.drawText(schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI }, textX, 32f, titlePaint)
        canvas.drawText(SCHOOL_FULL_NAME_EN, textX, 44f, subPaint)
        canvas.drawText(titleHi, textX, 58f, headingPaint)
        if (subtitle.isNotBlank()) {
            canvas.drawText(subtitle, textX, 70f, subPaint)
        }
        val lineP = Paint().apply { color = Color.rgb(24, 42, 92); strokeWidth = 1.4f }
        canvas.drawLine(MARGIN, 76f, A4_W - MARGIN, 76f, lineP)
        return 86f
    }

    private fun drawFooter(canvas: Canvas, pageNum: Int, totalPages: Int, generatedOn: String) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 118, 130)
            textSize = 7.5f
        }
        canvas.drawText("दक्षता मूल्यांकन एवं विद्यार्थी समग्र प्रगति रिपोर्ट • दिनांक: $generatedOn", MARGIN, A4_H - 16f, p)
        val rightTxt = "पृष्ठ $pageNum / $totalPages"
        canvas.drawText(rightTxt, A4_W - MARGIN - p.measureText(rightTxt), A4_H - 16f, p)
    }

    private fun drawTruncated(canvas: Canvas, text: String, x: Float, y: Float, maxWidth: Float, paint: Paint) {
        var s = text
        while (s.length > 1 && paint.measureText(s) > maxWidth) {
            s = s.dropLast(1)
        }
        if (s != text && s.length > 2) s = s.dropLast(1) + "…"
        canvas.drawText(s, x, y, paint)
    }

    private fun savePdfDoc(context: Context, doc: PdfDocument, prefix: String): ExportedArtifact {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "${prefix}_$stamp.pdf"
        val outFile = File(context.cacheDir, fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return ExportedArtifact(file = outFile, mimeType = "application/pdf", displayName = fileName)
    }

    /**
     * 1. Individual Student Competency Report Card PDF (विद्यार्थी समग्र दक्षता एवं प्रगति रिपोर्ट कार्ड)
     */
    fun generateStudentReportCardPdf(
        context: Context,
        schoolNameHi: String,
        profile: StudentHolisticProfile,
        assessmentPeriod: String,
        principalRemarks: String = "",
        teacherRemarks: String = ""
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val logo = loadLogo(context)
        val generatedOn = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date())

        val page = doc.startPage(PdfDocument.PageInfo.Builder(A4_W, A4_H, 1).create())
        val c = page.canvas
        var y = drawOfficialHeader(
            canvas = c,
            logo = logo,
            schoolNameHi = schoolNameHi,
            titleHi = "विद्यार्थी समग्र दक्षता एवं प्रगति रिपोर्ट कार्ड",
            subtitle = "Student Holistic Competency & Progress Report Card • सत्र ${profile.academicSession}"
        )

        val borderP = Paint().apply { style = Paint.Style.STROKE; color = Color.rgb(190, 200, 215); strokeWidth = 0.8f }
        val fillHeaderP = Paint().apply { style = Paint.Style.FILL; color = Color.rgb(236, 241, 250) }
        val boldP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(24, 34, 52); textSize = 8.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val cellP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(42, 50, 65); textSize = 8f }

        // Section A: Student Information Card
        val infoRect = RectF(MARGIN, y, A4_W - MARGIN, y + 66f)
        c.drawRoundRect(infoRect, 6f, 6f, fillHeaderP)
        c.drawRoundRect(infoRect, 6f, 6f, borderP)
        val col2X = MARGIN + 265f
        c.drawText("विद्यार्थी का नाम: ${profile.student.name}", MARGIN + 10f, y + 16f, boldP)
        c.drawText("कक्षा एवं सेक्शन: कक्षा ${profile.student.className}-${profile.student.section}", col2X, y + 16f, boldP)
        c.drawText("रोल नं.: ${profile.student.rollNo.ifBlank { "—" }}   |   प्रवेश क्र.: ${profile.student.scholarNo.ifBlank { "—" }}", MARGIN + 10f, y + 32f, cellP)
        c.drawText("मूल्यांकन अवधि: ${assessmentPeriod.ifBlank { "सत्रीय समग्र" }}", col2X, y + 32f, cellP)
        c.drawText("अभिभावक: ${profile.student.fatherName.ifBlank { profile.student.motherName.ifBlank { "—" } }}", MARGIN + 10f, y + 48f, cellP)
        c.drawText("समग्र दक्षता स्तर: ${profile.overallAchievementLevel.labelHi} (${profile.overallAchievementLevel.labelEn})", col2X, y + 48f, boldP)
        c.drawText("कुल मूल्यांकन: ${profile.totalAssessments} (मौखिक: ${profile.oralAssessmentsCount} | लिखित: ${profile.writtenTestsCount} | गतिविधि: ${profile.activityAssessmentsCount})", MARGIN + 10f, y + 61f, cellP)
        y += 78f

        // Section B: Subject-wise Competency Matrix with N/A handling
        c.drawText("ख. विषयवार दक्षता विवरण (Subject-wise Competency Matrix)", MARGIN, y, boldP)
        y += 8f

        val colWidths = floatArrayOf(82f, 56f, 56f, 56f, 64f, 56f, 84f, 89f)
        val headers = listOf("विषय", "सुनना", "बोलना", "पढ़ना", "समझ", "लिखना", "अवधारणा", "समग्र स्तर")
        val rowH = 22f
        val hdrRect = RectF(MARGIN, y, A4_W - MARGIN, y + rowH)
        c.drawRect(hdrRect, Paint().apply { color = Color.rgb(24, 42, 92) })
        var cx = MARGIN
        val hdrTxtP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 7.6f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        headers.forEachIndexed { idx, h ->
            drawTruncated(c, h, cx + 3f, y + 14f, colWidths[idx] - 6f, hdrTxtP)
            cx += colWidths[idx]
        }
        y += rowH

        val domainOrder = listOf(
            CompetencyDomainColumn.LISTENING,
            CompetencyDomainColumn.SPEAKING,
            CompetencyDomainColumn.READING,
            CompetencyDomainColumn.COMPREHENSION,
            CompetencyDomainColumn.WRITING,
            CompetencyDomainColumn.CONCEPTUAL
        )

        profile.subjectRows.take(8).forEach { row ->
            cx = MARGIN
            val rRect = RectF(MARGIN, y, A4_W - MARGIN, y + rowH)
            c.drawRect(rRect, borderP)
            drawTruncated(c, row.subjectName, cx + 4f, y + 14f, colWidths[0] - 8f, boldP)
            cx += colWidths[0]

            domainOrder.forEachIndexed { dIdx, domain ->
                val lvl = row.domainLevels[domain]
                val cellRect = RectF(cx, y, cx + colWidths[dIdx + 1], y + rowH)
                c.drawRect(cellRect, Paint().apply { color = levelBgColor(lvl) })
                c.drawRect(cellRect, borderP)
                val label = lvl?.labelHi ?: "N/A"
                val tp = Paint(cellP).apply { color = levelTextColor(lvl); textSize = 7.2f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                drawTruncated(c, label, cx + 3f, y + 14f, colWidths[dIdx + 1] - 6f, tp)
                cx += colWidths[dIdx + 1]
            }

            val overallRect = RectF(cx, y, cx + colWidths[7], y + rowH)
            c.drawRect(overallRect, Paint().apply { color = levelBgColor(row.overallLevel) })
            c.drawRect(overallRect, borderP)
            val otp = Paint(cellP).apply { color = levelTextColor(row.overallLevel); textSize = 7.4f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            drawTruncated(c, row.overallLevel.labelHi, cx + 3f, y + 14f, colWidths[7] - 6f, otp)
            y += rowH
        }

        // Legend Strip
        y += 10f
        val legendP = Paint(cellP).apply { textSize = 7.2f; color = Color.rgb(80, 90, 105) }
        c.drawText("स्तर संकेत: उत्कृष्ट (L4) | दक्ष (L3) | प्रगति पर (L2) | विशेष सहयोग आवश्यक (L1) | मूल्यांकन शेष (Not Assessed) | N/A = विषय में लागू नहीं", MARGIN, y, legendP)
        y += 14f

        // Subject-wise Visual Bar Chart
        c.drawText("विषयवार दक्षता ग्राफ़ (Subject Competency Chart)", MARGIN, y, boldP)
        y += 8f
        profile.subjectRows.take(6).forEach { row ->
            val scorePct = if (row.overallLevel.isAssessed) (row.overallLevel.score / 4.0f) else 0f
            drawTruncated(c, row.subjectName, MARGIN, y + 9f, 92f, cellP)
            val barLeft = MARGIN + 98f
            val barMaxW = 300f
            c.drawRoundRect(RectF(barLeft, y, barLeft + barMaxW, y + 10f), 4f, 4f, Paint().apply { color = Color.rgb(235, 239, 245) })
            if (scorePct > 0f) {
                c.drawRoundRect(
                    RectF(barLeft, y, barLeft + (barMaxW * scorePct), y + 10f),
                    4f,
                    4f,
                    Paint().apply { color = levelTextColor(row.overallLevel) }
                )
            }
            c.drawText(
                if (row.overallLevel.isAssessed) "${row.overallLevel.labelHi} (${(scorePct * 100).toInt()}%)" else "मूल्यांकन शेष",
                barLeft + barMaxW + 8f,
                y + 9f,
                cellP
            )
            y += 15f
        }

        // Progress Comparison Strip (if historical data exists)
        if (profile.progressComparisons.isNotEmpty()) {
            y += 6f
            c.drawText("प्रगति तुलना (Progress Comparison)", MARGIN, y, boldP)
            y += 11f
            profile.progressComparisons.take(4).forEach { comp ->
                drawTruncated(
                    c,
                    "• ${comp.subjectName}: ${comp.previousLevel.labelHi} (${comp.previousPeriod}) → ${comp.currentLevel.labelHi} (${comp.currentPeriod})  [${comp.trend.symbol} ${comp.trend.labelHi}]",
                    MARGIN + 6f,
                    y,
                    A4_W - MARGIN * 2 - 10f,
                    cellP
                )
                y += 12f
            }
        }

        // Strengths, Improvement Areas, and Teacher Recommendations (Strict Data-Backed)
        y += 6f
        val boxW = (A4_W - MARGIN * 2 - 10f) / 2f
        val boxH = 104f
        val leftBox = RectF(MARGIN, y, MARGIN + boxW, y + boxH)
        val rightBox = RectF(MARGIN + boxW + 10f, y, A4_W - MARGIN, y + boxH)
        c.drawRoundRect(leftBox, 6f, 6f, Paint().apply { color = Color.rgb(238, 250, 243) })
        c.drawRoundRect(leftBox, 6f, 6f, borderP)
        c.drawRoundRect(rightBox, 6f, 6f, Paint().apply { color = Color.rgb(255, 245, 238) })
        c.drawRoundRect(rightBox, 6f, 6f, borderP)

        c.drawText("घ. विद्यार्थी की प्रमुख विशेषताएँ (Strengths)", leftBox.left + 8f, leftBox.top + 14f, boldP)
        var sy = leftBox.top + 27f
        val strengthsList = profile.strengths.ifEmpty { listOf("वास्तविक शिक्षक अवलोकन दर्ज होने पर प्रदर्शित होगा।") }
        strengthsList.take(5).forEach { s ->
            drawTruncated(c, "• $s", leftBox.left + 8f, sy, boxW - 14f, cellP)
            sy += 13f
        }

        c.drawText("ङ. सुधार के क्षेत्र (Areas Requiring Improvement)", rightBox.left + 8f, rightBox.top + 14f, boldP)
        var gy = rightBox.top + 27f
        val gapsList = profile.areasRequiringImprovement.ifEmpty { listOf("वर्तमान में कोई गंभीर दक्षता अंतराल चिह्नित नहीं।") }
        gapsList.take(5).forEach { g ->
            drawTruncated(c, "• $g", rightBox.left + 8f, gy, boxW - 14f, cellP)
            gy += 13f
        }
        y += boxH + 10f

        // Recommendations & Remarks Box
        val recBox = RectF(MARGIN, y, A4_W - MARGIN, y + 72f)
        c.drawRoundRect(recBox, 6f, 6f, fillHeaderP)
        c.drawRoundRect(recBox, 6f, 6f, borderP)
        c.drawText("च. शिक्षक अनुशंसाएँ एवं टिप्पणियाँ (Teacher & Principal Remarks)", recBox.left + 8f, recBox.top + 14f, boldP)
        val recLine = profile.teacherRecommendations.take(4).joinToString(" | ").ifBlank { "नियमित अभ्यास एवं सतत प्रोत्साहन।" }
        drawTruncated(c, "अनुशंसा: $recLine", recBox.left + 8f, recBox.top + 28f, A4_W - MARGIN * 2 - 16f, cellP)
        drawTruncated(c, "शिक्षक टिप्पणी: ${teacherRemarks.ifBlank { "सक्रिय सहभागिता एवं निरंतर प्रगति।" }}", recBox.left + 8f, recBox.top + 44f, A4_W - MARGIN * 2 - 16f, cellP)
        drawTruncated(c, "प्रधानाध्यापक टिप्पणी: ${principalRemarks.ifBlank { "समीक्षित एवं अनुमोदित।" }}", recBox.left + 8f, recBox.top + 60f, A4_W - MARGIN * 2 - 16f, cellP)

        // 4 Official Signature Lines at Bottom
        val sigY = A4_H - 44f
        val sigLabels = listOf("विषय शिक्षक हस्ताक्षर", "कक्षा शिक्षक हस्ताक्षर", "प्रधानाध्यापक हस्ताक्षर", "अभिभावक हस्ताक्षर")
        val sigStep = (A4_W - MARGIN * 2) / 4f
        sigLabels.forEachIndexed { idx, lbl ->
            val sx = MARGIN + idx * sigStep
            c.drawLine(sx + 6f, sigY - 12f, sx + sigStep - 12f, sigY - 12f, borderP)
            c.drawText(lbl, sx + 10f, sigY, cellP)
        }

        drawFooter(c, 1, 1, generatedOn)
        doc.finishPage(page)
        logo?.recycle()
        val safeName = profile.student.name.replace(Regex("[^A-Za-z0-9]+"), "_").take(20).ifBlank { "student" }
        savePdfDoc(context, doc, "CompetencyReportCard_${profile.student.className}_${profile.student.section}_$safeName")
    }

    /**
     * 2-8. Tabular Official Reports (History, Subject-Class, Class Consolidated, Teacher Completion,
     * Remedial, Oral Records, Written Records) with clean multi-page A4 pagination.
     */
    fun generateTabularReportPdf(
        context: Context,
        schoolNameHi: String,
        kind: CompetencyPdfReportKind,
        subtitle: String,
        summaryLines: List<String>,
        headers: List<String>,
        columnWeights: List<Float>,
        rows: List<List<String>>,
        filePrefix: String
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val logo = loadLogo(context)
        val generatedOn = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date())
        val totalW = A4_W - MARGIN * 2
        val sumW = columnWeights.sum().coerceAtLeast(1f)
        val widths = columnWeights.map { (it / sumW) * totalW }

        val rowsPerPage = 26
        val safeRows = if (rows.isEmpty()) listOf(List(headers.size) { if (it == 0) "कोई वास्तविक अभिलेख उपलब्ध नहीं" else "—" }) else rows
        val chunks = safeRows.chunked(rowsPerPage)

        val borderP = Paint().apply { style = Paint.Style.STROKE; color = Color.rgb(195, 205, 218); strokeWidth = 0.7f }
        val boldP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(24, 34, 52); textSize = 8.2f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val cellP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(42, 50, 65); textSize = 7.6f }
        val hdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 7.8f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

        chunks.forEachIndexed { pageIdx, pageRows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(A4_W, A4_H, pageIdx + 1).create())
            val c = page.canvas
            var y = drawOfficialHeader(c, logo, schoolNameHi, kind.labelHi, "${kind.labelEn} • $subtitle")

            if (pageIdx == 0 && summaryLines.isNotEmpty()) {
                val sumBox = RectF(MARGIN, y, A4_W - MARGIN, y + 14f + summaryLines.size * 13f)
                c.drawRoundRect(sumBox, 5f, 5f, Paint().apply { color = Color.rgb(238, 243, 252) })
                c.drawRoundRect(sumBox, 5f, 5f, borderP)
                var sy = y + 15f
                summaryLines.forEach { line ->
                    drawTruncated(c, line, MARGIN + 8f, sy, totalW - 16f, boldP)
                    sy += 13f
                }
                y = sumBox.bottom + 10f
            }

            // Table Header
            val rowH = 22f
            c.drawRect(RectF(MARGIN, y, A4_W - MARGIN, y + rowH), Paint().apply { color = Color.rgb(24, 42, 92) })
            var cx = MARGIN
            headers.forEachIndexed { idx, h ->
                drawTruncated(c, h, cx + 3f, y + 14f, widths[idx] - 6f, hdrP)
                cx += widths[idx]
            }
            y += rowH

            pageRows.forEachIndexed { rIdx, row ->
                val bg = if (rIdx % 2 == 0) Color.WHITE else Color.rgb(248, 250, 253)
                c.drawRect(RectF(MARGIN, y, A4_W - MARGIN, y + rowH), Paint().apply { color = bg })
                cx = MARGIN
                widths.forEachIndexed { colIdx, w ->
                    val rect = RectF(cx, y, cx + w, y + rowH)
                    c.drawRect(rect, borderP)
                    drawTruncated(c, row.getOrElse(colIdx) { "" }, cx + 3f, y + 14f, w - 6f, cellP)
                    cx += w
                }
                y += rowH
            }

            if (pageIdx == chunks.lastIndex) {
                val sigY = A4_H - 42f
                val sigs = listOf("विषय शिक्षक", "कक्षा शिक्षक", "प्रधानाध्यापक")
                val step = totalW / 3f
                sigs.forEachIndexed { idx, s ->
                    val sx = MARGIN + idx * step
                    c.drawLine(sx + 10f, sigY - 12f, sx + step - 14f, sigY - 12f, borderP)
                    c.drawText(s, sx + 14f, sigY, cellP)
                }
            }

            drawFooter(c, pageIdx + 1, chunks.size, generatedOn)
            doc.finishPage(page)
        }

        logo?.recycle()
        savePdfDoc(context, doc, filePrefix)
    }

    fun generateOralRecordsPdf(
        context: Context,
        schoolNameHi: String,
        subtitle: String,
        records: List<StudentCompetencyAssessment>
    ): Result<ExportedArtifact> {
        val oralOnly = records.filter { it.modeEnum.isOralFamily }
        val rows = oralOnly.mapIndexed { i, r ->
            listOf(
                "${i + 1}",
                r.assessmentDateIso,
                "${r.studentName} (${r.className}-${r.section})",
                r.subjectName,
                r.subType.ifBlank { r.modeEnum.labelHi },
                r.overallLevelEnum.labelHi,
                r.teacherObservation.ifBlank { r.remarks.ifBlank { "—" } }
            )
        }
        return generateTabularReportPdf(
            context = context,
            schoolNameHi = schoolNameHi,
            kind = CompetencyPdfReportKind.ORAL_RECORD,
            subtitle = subtitle,
            summaryLines = listOf("कुल मौखिक मूल्यांकन अभिलेख: ${oralOnly.size} | विशिष्ट विद्यार्थी: ${oralOnly.map { it.studentId }.distinct().size}"),
            headers = listOf("क्र.", "दिनांक", "विद्यार्थी", "विषय", "प्रकार", "स्तर", "अवलोकन"),
            columnWeights = listOf(0.5f, 1.1f, 1.9f, 1.1f, 1.3f, 1.1f, 2.2f),
            rows = rows,
            filePrefix = "CompetencyOralRecords"
        )
    }

    fun generateWrittenTestRecordPdf(
        context: Context,
        schoolNameHi: String,
        test: CompetencyWrittenTest
    ): Result<ExportedArtifact> {
        val scores = test.studentScores.values.sortedBy { it.rollNo.toIntOrNull() ?: 9999 }
        val rows = scores.mapIndexed { i, sc ->
            listOf(
                "${i + 1}",
                sc.rollNo.ifBlank { "—" },
                sc.studentName,
                if (sc.absent) "अनुपस्थित (AB)" else String.format(Locale.US, "%.1f / %.1f", sc.totalObtained, test.maxMarks),
                if (sc.absent) "—" else String.format(Locale.US, "%.1f%%", sc.percentage),
                sc.levelEnum.labelHi,
                sc.observation.ifBlank { "—" }
            )
        }
        return generateTabularReportPdf(
            context = context,
            schoolNameHi = schoolNameHi,
            kind = CompetencyPdfReportKind.WRITTEN_RECORD,
            subtitle = "${test.testName} • कक्षा ${test.className}-${test.section} • ${test.subjectName}",
            summaryLines = listOf(
                "परीक्षा दिनांक: ${test.assessmentDateIso} | पूर्णांक: ${test.maxMarks} | समय: ${test.timeAllowedMinutes} मिनट | शिक्षक: ${test.teacherName}",
                "मूल्यांकित विद्यार्थी: ${scores.count { !it.absent }} | अनुपस्थित: ${scores.count { it.absent }}"
            ),
            headers = listOf("क्र.", "रोल", "विद्यार्थी का नाम", "प्राप्तांक", "प्रतिशत", "दक्षता स्तर", "टिप्पणी"),
            columnWeights = listOf(0.5f, 0.8f, 2.1f, 1.2f, 0.9f, 1.3f, 2.0f),
            rows = rows,
            filePrefix = "CompetencyWrittenTest_${test.className}_${test.section}"
        )
    }

    fun generateRemedialReportPdf(
        context: Context,
        schoolNameHi: String,
        subtitle: String,
        plans: List<CompetencyRemedialPlan>
    ): Result<ExportedArtifact> {
        val rows = plans.mapIndexed { i, p ->
            listOf(
                "${i + 1}",
                "${p.studentName} (${p.className}-${p.section})",
                p.subjectName,
                p.competencyTitle,
                p.remedialStrategy,
                "${p.baselineLevelEnum.shortCode} → ${p.reassessedLevelEnum.shortCode}",
                p.statusEnum.labelHi
            )
        }
        return generateTabularReportPdf(
            context = context,
            schoolNameHi = schoolNameHi,
            kind = CompetencyPdfReportKind.REMEDIAL_TEACHING,
            subtitle = subtitle,
            summaryLines = listOf("कुल उपचारात्मक योजनाएँ: ${plans.size} | सुधार हुआ: ${plans.count { it.status == "IMPROVED" }} | प्रगति पर: ${plans.count { it.status == "IN_PROGRESS" }}"),
            headers = listOf("क्र.", "विद्यार्थी", "विषय", "दक्षता", "उपचारात्मक रणनीति", "तुलना", "स्थिति"),
            columnWeights = listOf(0.5f, 1.7f, 1.0f, 1.6f, 2.0f, 0.9f, 1.3f),
            rows = rows,
            filePrefix = "CompetencyRemedialReport"
        )
    }

    fun renderPdfPreviewPages(pdfFile: File): Result<List<Bitmap>> = runCatching {
        val out = mutableListOf<Bitmap>()
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val scale = 1.4f
                        val w = (page.width * scale).toInt().coerceIn(320, 1100)
                        val h = (page.height * scale).toInt().coerceIn(420, 1500)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        out += bmp
                    }
                }
            }
        }
        out
    }
}
