package com.example.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.R
import com.example.data.model.FlnAiAssessmentMaterial
import com.example.data.model.FlnAssessmentRecord
import com.example.data.model.FlnDateClock
import com.example.data.model.FlnFormTemplate
import com.example.data.model.FlnOriginalFormsCatalog
import com.example.data.model.FlnRemedialPlanDetail
import com.example.data.model.FlnSubject
import com.example.data.model.Student
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class FlnOriginalHeaderMetadata(
    val schoolName: String,
    val janShikshaKendra: String = "",
    val janShikshakName: String = "",
    val weekLabel: String = "",
    val dayLabel: String = "",
    val monthLabel: String = FlnDateClock.currentHindiMonth(),
    val dateDdMmYyyy: String = FlnDateClock.todayDdMmYyyy(),
    val sectionLabel: String = "",
    val academicSession: String = "2026-27"
)

/**
 * Generates:
 * 1. EXACT ORIGINAL A4 LANDSCAPE BLACK-AND-WHITE FLN REGISTER PDF (Module 12):
 *    Faithfully reproduces all 6 pages of `150 print - tracker.pdf` (H1, M1, H2, M2, H3, M3)
 *    with 15 student rows per printed page, automatic multi-page continuation, exact headers,
 *    column totals, enrollment count, and signature/remark footers. Also supports clearly
 *    labelled application-configured Class 4 & Class 5 templates.
 * 2. Individual Student FLN Report Card PDF (Module 13).
 * 3. AI Assessment Material Worksheet PDF & Remedial Teaching Plan PDF.
 * 4. Consolidated & Comparative School FLN Report PDF.
 * 5. Valid OOXML Excel (.xlsx) FLN Register Export (opens in Excel / Google Sheets / LibreOffice).
 */
object FlnPdfAndExcelExporter {

    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val A4_LANDSCAPE_WIDTH = 842
    const val A4_LANDSCAPE_HEIGHT = 595

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeSlug(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]+"), "_").trim('_').take(36).ifBlank { "FLN" }

    fun buildRegisterFileName(
        template: FlnFormTemplate,
        section: String,
        period: String,
        extension: String
    ): String {
        val secTag = section.ifBlank { "All" }
        return "FLN_${template.formCode}_Class${template.className}_${safeSlug(secTag)}_${safeSlug(period)}.$extension"
    }

    /**
     * MODULE 12: EXACT ORIGINAL PDF REGISTER (A4 LANDSCAPE, BLACK & WHITE, 15 ROWS PER PAGE)
     */
    fun generateOriginalRegisterPdf(
        context: Context,
        template: FlnFormTemplate,
        rows: List<FlnRegisterRow>,
        meta: FlnOriginalHeaderMetadata,
        periodLabel: String
    ): Result<ExportedArtifact> = runCatching {
        val pages = FlnAnalyticsEngine.paginateRegisterForOriginalPrint(
            rows = rows,
            template = template,
            rowsPerPage = FlnOriginalFormsCatalog.ORIGINAL_ROWS_PER_PAGE
        )
        val pdf = PdfDocument()
        val pageW = A4_LANDSCAPE_WIDTH
        val pageH = A4_LANDSCAPE_HEIGHT
        val marginX = 24f
        val marginTop = 20f
        val tableW = pageW - marginX * 2

        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
            isAntiAlias = true
        }
        val boldTitlePaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val rightBoxHeadingPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val rightBoxSubPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val headerMetaPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 9.0f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val colNumPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val colDescPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = if (template.columns.size > 9) 6.6f else 8.0f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val rowTextPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 8.8f
            isAntiAlias = true
        }
        val tickPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 12.0f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val footerBoldPaint = TextPaint().apply {
            color = Color.BLACK
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val smallNotePaint = TextPaint().apply {
            color = Color.DKGRAY
            textSize = 7.2f
            isAntiAlias = true
        }

        // Column widths matching the original six-page PDF proportion:
        // Col 0: क्र. (34pt), Col 1: विद्यार्थियों का नाम (236pt for <=8 cols, 175pt for Class 4-5), Rest: equal competency cols
        val srW = 34f
        val nameW = if (template.columns.size <= 8) 236f else 172f
        val leftBlockW = srW + nameW
        val compCount = template.columns.size.coerceAtLeast(1)
        val compColW = (tableW - leftBlockW) / compCount

        for (pageData in pages) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageData.pageNumber).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var y = marginTop

            // Top centered exact title (e.g. "प्रपत्र H1 - कक्षा 1 हिंदी (शिक्षक द्वारा भरने हेतु)")
            val topTitle = if (meta.sectionLabel.isNotBlank() && !meta.sectionLabel.equals("ALL", true)) {
                "${template.exactTopTitleHi}  [अनुभाग: ${meta.sectionLabel}]"
            } else {
                template.exactTopTitleHi
            }
            drawCenteredText(canvas, topTitle, boldTitlePaint, marginX, y, tableW)
            y += 18f

            if (!template.officialOriginal && template.disclaimerBannerHi.isNotBlank()) {
                drawCenteredText(canvas, template.disclaimerBannerHi, smallNotePaint, marginX, y, tableW)
                y += 11f
            }

            // HEADER BOX (exact 3-row left metadata grid + right merged सीखने का स्तर box)
            val metaRowH = 18.5f
            val headerBoxH = metaRowH * 3
            val metaSplitX = marginX + (leftBlockW * 0.48f)
            val rightBoxX = marginX + leftBlockW
            val rightBoxW = tableW - leftBlockW

            // Outer header border
            canvas.drawRect(marginX, y, marginX + tableW, y + headerBoxH, borderPaint)
            // Vertical divider between left metadata and right सीखने का स्तर box
            canvas.drawLine(rightBoxX, y, rightBoxX, y + headerBoxH, borderPaint)
            // Vertical divider inside left metadata block
            canvas.drawLine(metaSplitX, y, metaSplitX, y + headerBoxH, borderPaint)
            // Horizontal dividers for the 3 metadata rows on the left
            canvas.drawLine(marginX, y + metaRowH, rightBoxX, y + metaRowH, borderPaint)
            canvas.drawLine(marginX, y + metaRowH * 2, rightBoxX, y + metaRowH * 2, borderPaint)

            // Row 1 metadata
            drawSingleLineClipped(canvas, "विद्यालय: ${meta.schoolName}", headerMetaPaint, marginX + 4f, y + 13f, metaSplitX - marginX - 6f)
            drawSingleLineClipped(canvas, "जनशिक्षा केन्द्र: ${meta.janShikshaKendra}", headerMetaPaint, metaSplitX + 4f, y + 13f, rightBoxX - metaSplitX - 6f)
            // Row 2 metadata
            drawSingleLineClipped(canvas, "जनशिक्षक: ${meta.janShikshakName}", headerMetaPaint, marginX + 4f, y + metaRowH + 13f, metaSplitX - marginX - 6f)
            val weekVal = meta.weekLabel.ifBlank { "_____" }
            val dayVal = meta.dayLabel.ifBlank { "______" }
            drawSingleLineClipped(canvas, "सप्ताह: $weekVal   दिवस: $dayVal", headerMetaPaint, metaSplitX + 4f, y + metaRowH + 13f, rightBoxX - metaSplitX - 6f)
            // Row 3 metadata
            drawSingleLineClipped(canvas, "माह: ${meta.monthLabel}", headerMetaPaint, marginX + 4f, y + metaRowH * 2 + 13f, metaSplitX - marginX - 6f)
            val dateText = if (meta.dateDdMmYyyy.isNotBlank()) "दिनांक: ${meta.dateDdMmYyyy}" else "${FlnOriginalFormsCatalog.EXACT_DATE_PROMPT_HI} _____ / _____"
            drawSingleLineClipped(canvas, dateText, headerMetaPaint, metaSplitX + 4f, y + metaRowH * 2 + 13f, rightBoxX - metaSplitX - 6f)

            // Right merged box: exact heading + tick instruction
            drawCenteredText(canvas, template.exactRightHeadingHi, rightBoxHeadingPaint, rightBoxX + 4f, y + 12f, rightBoxW - 8f)
            drawCenteredText(canvas, template.exactRightInstructionHi, rightBoxSubPaint, rightBoxX + 4f, y + 32f, rightBoxW - 8f)

            y += headerBoxH

            // LEVEL NUMBER ROW (0, 1, 2, ... N)
            val numRowH = 17f
            val descRowH = if (template.columns.size > 9) 56f else 54f
            canvas.drawRect(marginX, y, marginX + tableW, y + numRowH + descRowH, borderPaint)
            canvas.drawLine(marginX, y + numRowH, marginX + tableW, y + numRowH, borderPaint)
            // Vertical borders for क्र. & विद्यार्थियों का नाम
            canvas.drawLine(marginX + srW, y, marginX + srW, y + numRowH + descRowH, borderPaint)
            canvas.drawLine(rightBoxX, y, rightBoxX, y + numRowH + descRowH, borderPaint)

            drawCenteredText(canvas, "क्र.", colNumPaint, marginX, y + numRowH + (descRowH / 2f) - 6f, srW)
            drawCenteredText(canvas, "विद्यार्थियों का नाम", colNumPaint, marginX + srW, y + numRowH + (descRowH / 2f) - 6f, nameW)

            template.columns.forEachIndexed { idx, col ->
                val cx = rightBoxX + idx * compColW
                if (idx > 0) {
                    canvas.drawLine(cx, y, cx, y + numRowH + descRowH, borderPaint)
                }
                drawCenteredText(canvas, col.level.toString(), colNumPaint, cx, y + 3f, compColW)
                drawWrappedCentered(canvas, col.displayColumnHeader, colDescPaint, cx + 2f, y + numRowH + 3f, (compColW - 4f).toInt(), descRowH - 5f)
            }

            y += numRowH + descRowH

            // 15 STUDENT ROWS PER PRINTED PAGE (exact original layout)
            val studentRowH = 21.5f
            val baseSerial = (pageData.pageNumber - 1) * FlnOriginalFormsCatalog.ORIGINAL_ROWS_PER_PAGE
            for (slot in 0 until FlnOriginalFormsCatalog.ORIGINAL_ROWS_PER_PAGE) {
                val rowY = y + slot * studentRowH
                val rowEntry = pageData.rows.getOrNull(slot)
                val serialDisplay = rowEntry?.serialNo ?: (baseSerial + slot + 1)

                canvas.drawRect(marginX, rowY, marginX + tableW, rowY + studentRowH, borderPaint)
                canvas.drawLine(marginX + srW, rowY, marginX + srW, rowY + studentRowH, borderPaint)
                canvas.drawLine(rightBoxX, rowY, rightBoxX, rowY + studentRowH, borderPaint)

                drawCenteredText(canvas, serialDisplay.toString(), rowTextPaint, marginX, rowY + 5f, srW)
                if (rowEntry != null) {
                    val studentDisplay = if (rowEntry.student.rollNo.isNotBlank()) {
                        "${rowEntry.student.name} (Roll ${rowEntry.student.rollNo})"
                    } else {
                        rowEntry.student.name
                    }
                    drawSingleLineClipped(canvas, studentDisplay, rowTextPaint, marginX + srW + 5f, rowY + 14.5f, nameW - 8f)
                }

                template.columns.forEachIndexed { idx, col ->
                    val cx = rightBoxX + idx * compColW
                    if (idx > 0) {
                        canvas.drawLine(cx, rowY, cx, rowY + studentRowH, borderPaint)
                    }
                    if (rowEntry != null && rowEntry.assessed && rowEntry.highestLevel == col.level) {
                        drawCenteredText(canvas, "√", tickPaint, cx, rowY + 3.5f, compColW)
                    }
                }
            }
            y += studentRowH * FlnOriginalFormsCatalog.ORIGINAL_ROWS_PER_PAGE

            // SUMMARY ROW: "कक्षा X नामांकन _____ कॉलम वार कुल संख्या ->" + column totals
            val totalRowH = 22f
            canvas.drawRect(marginX, y, marginX + tableW, y + totalRowH, borderPaint)
            canvas.drawLine(marginX + srW, y, marginX + srW, y + totalRowH, borderPaint)
            canvas.drawLine(rightBoxX, y, rightBoxX, y + totalRowH, borderPaint)

            val totalsToShow = if (pageData.totalPages == 1 || pageData.pageNumber == pageData.totalPages) {
                pageData.grandColumnTotals
            } else {
                pageData.pageColumnTotals
            }
            val enrollmentDisplay = "${template.exactEnrollmentRowPrefixHi}  ${pageData.totalEnrolledCount}   ${FlnOriginalFormsCatalog.EXACT_COLUMN_TOTAL_LABEL_HI}"
            drawSingleLineClipped(canvas, enrollmentDisplay, colNumPaint, marginX + srW + 5f, y + 14.5f, nameW - 8f)

            template.columns.forEachIndexed { idx, col ->
                val cx = rightBoxX + idx * compColW
                if (idx > 0) canvas.drawLine(cx, y, cx, y + totalRowH, borderPaint)
                val countVal = totalsToShow[col.level] ?: 0
                drawCenteredText(canvas, countVal.toString(), colNumPaint, cx, y + 5f, compColW)
            }
            y += totalRowH + 14f

            // EXACT TWO-ROW ORIGINAL FOOTER (संस्था प्रधान टीप / जनशिक्षक टीप / एफ.एल.एन शिक्षक हस्ताक्षर / संस्था प्रधान हस्ताक्षर / जनशिक्षक हस्ताक्षर)
            canvas.drawText(FlnOriginalFormsCatalog.EXACT_FOOTER_HEAD_NOTE_HI, marginX + 148f, y, footerBoldPaint)
            canvas.drawText(FlnOriginalFormsCatalog.EXACT_FOOTER_HEAD_SIGN_HI, pageW - marginX - 120f, y, footerBoldPaint)

            canvas.drawText(FlnOriginalFormsCatalog.EXACT_FOOTER_TEACHER_SIGN_HI, marginX + 8f, y + 18f, footerBoldPaint)
            canvas.drawText(FlnOriginalFormsCatalog.EXACT_FOOTER_JANSHIKSHAK_NOTE_HI, marginX + 148f, y + 22f, footerBoldPaint)
            canvas.drawText(FlnOriginalFormsCatalog.EXACT_FOOTER_JANSHIKSHAK_SIGN_HI, pageW - marginX - 120f, y + 22f, footerBoldPaint)

            // Subtle page number & session footer line at bottom-right
            val pageMetaFooter = "पृष्ठ ${pageData.pageNumber}/${pageData.totalPages}  •  सत्र ${meta.academicSession}  •  अवधि: $periodLabel"
            canvas.drawText(pageMetaFooter, marginX + 8f, pageH - 8f, smallNotePaint)

            pdf.finishPage(page)
        }

        val fileName = buildRegisterFileName(template, meta.sectionLabel, periodLabel, "pdf")
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(file = outFile, displayName = fileName, mimeType = "application/pdf")
    }

    /**
     * MODULE 13: INDIVIDUAL STUDENT FLN REPORT CARD PDF (A4 Portrait with official school logo)
     */
    fun generateStudentReportCardPdf(
        context: Context,
        schoolName: String,
        academicSession: String,
        student: Student,
        hindiFiveQ: FlnFiveQuestionsSummary,
        mathFiveQ: FlnFiveQuestionsSummary,
        hindiProgress: FlnProgressComparisonRow,
        mathProgress: FlnProgressComparisonRow,
        latestHindi: FlnAssessmentRecord?,
        latestMath: FlnAssessmentRecord?,
        hindiMaxLevel: Int,
        mathMaxLevel: Int
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 28f
        val contentW = pageW - margin * 2

        val navyPaint = Paint().apply { color = Color.rgb(24, 52, 122); isAntiAlias = true }
        val saffronPaint = Paint().apply { color = Color.rgb(217, 119, 6); isAntiAlias = true }
        val barTrackPaint = Paint().apply { color = Color.rgb(226, 232, 240); isAntiAlias = true }
        val barFillHiPaint = Paint().apply { color = Color.rgb(21, 128, 61); isAntiAlias = true }
        val barFillMaPaint = Paint().apply { color = Color.rgb(37, 99, 235); isAntiAlias = true }
        val cardTintPaint = Paint().apply { color = Color.rgb(248, 250, 252); isAntiAlias = true }
        val borderPaint = Paint().apply { color = Color.rgb(148, 163, 184); style = Paint.Style.STROKE; strokeWidth = 0.85f }

        val whiteTitle = TextPaint().apply { color = Color.WHITE; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val subHeader = TextPaint().apply { color = Color.rgb(254, 243, 199); textSize = 9f; isAntiAlias = true }
        val secPaint = TextPaint().apply { color = Color.rgb(24, 52, 122); textSize = 10.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val labelPaint = TextPaint().apply { color = Color.rgb(30, 41, 59); textSize = 9f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val bodyPaint = TextPaint().apply { color = Color.rgb(15, 23, 42); textSize = 9f; isAntiAlias = true }

        val logoBitmap = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo) }.getOrNull()

        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        // Banner
        val headerH = 66f
        canvas.drawRoundRect(RectF(margin, margin, pageW - margin, margin + headerH), 8f, 8f, navyPaint)
        canvas.drawRect(margin, margin + headerH - 4f, pageW - margin, margin + headerH, saffronPaint)
        var textLeft = margin + 12f
        if (logoBitmap != null) {
            canvas.drawBitmap(logoBitmap, null, RectF(margin + 10f, margin + 10f, margin + 52f, margin + 52f), null)
            textLeft = margin + 62f
        }
        drawWrappedLeft(canvas, schoolName, whiteTitle, textLeft, margin + 10f, (pageW - margin - textLeft - 8f).toInt())
        drawWrappedLeft(canvas, "विद्यार्थी FLN समग्र दक्षता रिपोर्ट कार्ड (Student FLN Report Card)  •  सत्र $academicSession", subHeader, textLeft, margin + 36f, (pageW - margin - textLeft - 8f).toInt())

        var y = margin + headerH + 14f

        // Student Info Box
        canvas.drawRoundRect(RectF(margin, y, pageW - margin, y + 54f), 6f, 6f, cardTintPaint)
        canvas.drawRoundRect(RectF(margin, y, pageW - margin, y + 54f), 6f, 6f, borderPaint)
        drawWrappedLeft(canvas, "विद्यार्थी का नाम: ${student.name}   |   कक्षा: ${student.className}-${student.section}", labelPaint, margin + 10f, y + 10f, contentW.toInt() - 20)
        drawWrappedLeft(canvas, "रोल नं.: ${student.rollNo.ifBlank { "—" }}   |   प्रवेश / स्कॉलर क्र.: ${student.scholarNo.ifBlank { student.id }}   |   दिनांक: ${FlnDateClock.todayDdMmYyyy()}", bodyPaint, margin + 10f, y + 30f, contentW.toInt() - 20)
        y += 66f

        fun drawSubjectSection(
            title: String,
            fiveQ: FlnFiveQuestionsSummary,
            progress: FlnProgressComparisonRow,
            latest: FlnAssessmentRecord?,
            maxLevel: Int,
            fillPaint: Paint
        ) {
            drawWrappedLeft(canvas, title, secPaint, margin, y, contentW.toInt())
            y += 18f

            // Visual Progress Bar
            val pct = if (progress.currentLevel >= 0 && maxLevel > 0) (progress.currentLevel.toFloat() / maxLevel.toFloat()).coerceIn(0f, 1f) else 0f
            val barW = contentW - 110f
            canvas.drawRoundRect(RectF(margin, y, margin + barW, y + 12f), 6f, 6f, barTrackPaint)
            if (progress.currentLevel >= 0) {
                canvas.drawRoundRect(RectF(margin, y, margin + (barW * pct).coerceAtLeast(10f), y + 12f), 6f, 6f, fillPaint)
            }
            val badge = if (progress.currentLevel >= 0) "स्तर ${progress.currentLevel} / $maxLevel" else "आकलन लंबित"
            canvas.drawText(badge, margin + barW + 10f, y + 10f, labelPaint)
            y += 20f

            val lines = listOf(
                "1. वर्तमान दक्षता स्तर: ${fiveQ.q1CurrentLevelHi}",
                "2. पूर्व बनाम वर्तमान प्रगति: ${progress.previousLevelTitleHi} → ${progress.currentLevelTitleHi} (${progress.progressStatus.labelHi})",
                "3. सीखने में कठिनाई क्षेत्र: ${fiveQ.q3DifficultyAreaHi}",
                "4. अनुशंसित शिक्षण गतिविधि: ${fiveQ.q4NextTeachingActivityHi}",
                "5. शिक्षक टिप्पणी: ${latest?.teacherRemarks?.ifBlank { "निरंतर अभ्यास एवं प्रोत्साहन आवश्यक।" } ?: "आकलन उपरांत दर्ज की जाएगी।"}",
                "6. अभिभावक मार्गदर्शन: ${latest?.parentGuidance?.ifBlank { "घर पर प्रतिदिन 15 मिनट पठन व मौखिक गणित अभ्यास कराएँ।" } ?: "घर पर रोचक कहानी व गिनती अभ्यास कराएँ।"}",
                "7. आगामी पुनर्मूल्यांकन दिनांक: ${latest?.nextAssessmentDate?.ifBlank { "माह की 25–26 तारीख" } ?: "निर्धारित नहीं"}"
            )
            val combined = lines.joinToString("\n")
            val layout = staticLayout(combined, bodyPaint, contentW.toInt() - 16)
            val boxH = layout.height + 16f
            canvas.drawRoundRect(RectF(margin, y, pageW - margin, y + boxH), 6f, 6f, cardTintPaint)
            canvas.drawRoundRect(RectF(margin, y, pageW - margin, y + boxH), 6f, 6f, borderPaint)
            canvas.save()
            canvas.translate(margin + 8f, y + 8f)
            layout.draw(canvas)
            canvas.restore()
            y += boxH + 14f
        }

        drawSubjectSection("हिंदी दक्षता प्रगति (Hindi FLN)", hindiFiveQ, hindiProgress, latestHindi, hindiMaxLevel, barFillHiPaint)
        drawSubjectSection("गणित दक्षता प्रगति (Mathematics FLN)", mathFiveQ, mathProgress, latestMath, mathMaxLevel, barFillMaPaint)

        // Footer Signatures
        val sigY = pageH - 40f
        canvas.drawLine(margin, sigY - 10f, pageW - margin, sigY - 10f, borderPaint)
        canvas.drawText("FLN शिक्षक हस्ताक्षर: _______________     संस्था प्रधान हस्ताक्षर: _______________     अभिभावक हस्ताक्षर: _______________", margin, sigY + 6f, labelPaint)

        pdf.finishPage(page)
        val fileName = "FLN_ReportCard_${safeSlug(student.name)}_Class${student.className}.pdf"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(file = outFile, displayName = fileName, mimeType = "application/pdf")
    }

    /**
     * AI FLN Assessment Worksheet / Remedial Plan Printable A4 Portrait PDF.
     */
    fun generateHindiDocumentPdf(
        context: Context,
        schoolName: String,
        headingHi: String,
        subHeadingHi: String,
        sections: List<Pair<String, String>>,
        filePrefix: String
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 28f
        val contentW = (pageW - margin * 2).toInt()

        val navyPaint = Paint().apply { color = Color.rgb(24, 52, 122); isAntiAlias = true }
        val borderPaint = Paint().apply { color = Color.rgb(180, 192, 210); style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val titlePaint = TextPaint().apply { color = Color.WHITE; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val subPaint = TextPaint().apply { color = Color.rgb(254, 243, 199); textSize = 8.8f; isAntiAlias = true }
        val labelPaint = TextPaint().apply { color = Color.rgb(24, 52, 122); textSize = 9.8f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val bodyPaint = TextPaint().apply { color = Color.rgb(15, 23, 42); textSize = 9.2f; isAntiAlias = true }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var canvas = page.canvas
        var y = margin

        fun drawBanner() {
            canvas.drawRoundRect(RectF(margin, margin, pageW - margin, margin + 54f), 8f, 8f, navyPaint)
            drawWrappedLeft(canvas, schoolName, titlePaint, margin + 12f, margin + 8f, contentW - 24)
            drawWrappedLeft(canvas, "$headingHi  •  $subHeadingHi", subPaint, margin + 12f, margin + 30f, contentW - 24)
            y = margin + 66f
        }
        drawBanner()

        for ((label, body) in sections) {
            if (body.isBlank()) continue
            val lblLayout = staticLayout(label, labelPaint, contentW - 16)
            val bdyLayout = staticLayout(body, bodyPaint, contentW - 16)
            val blockH = lblLayout.height + bdyLayout.height + 18f
            if (y + blockH > pageH - 36f) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                canvas = page.canvas
                drawBanner()
            }
            canvas.drawRoundRect(RectF(margin, y, pageW - margin, y + blockH), 6f, 6f, borderPaint)
            canvas.save()
            canvas.translate(margin + 8f, y + 6f)
            lblLayout.draw(canvas)
            canvas.translate(0f, lblLayout.height + 4f)
            bdyLayout.draw(canvas)
            canvas.restore()
            y += blockH + 8f
        }

        pdf.finishPage(page)
        val fileName = "${safeSlug(filePrefix)}_${FlnDateClock.todayDdMmYyyy()}.pdf"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()

        ExportedArtifact(file = outFile, displayName = fileName, mimeType = "application/pdf")
    }

    fun generateAssessmentMaterialPdf(
        context: Context,
        schoolName: String,
        material: FlnAiAssessmentMaterial
    ): Result<ExportedArtifact> {
        val sections = buildList {
            add("कक्षा एवं दक्षता" to "कक्षा ${material.className} • ${material.subject.labelHi} • ${material.competencyTitleHi} (${material.materialCategoryHi})")
            add("शिक्षक निर्देश (Teacher Instructions)" to material.teacherInstructionsHi)
            add("मूल्यांकन मानदंड (Assessment Criteria)" to material.scoringCriteriaHi)
            if (material.readingPassageHi.isNotBlank()) {
                add("पठन अनुच्छेद (Reading Passage)" to material.readingPassageHi)
            }
            if (material.items.isNotEmpty()) {
                add(
                    "आकलन प्रश्न / अभ्यास मदें" to material.items.mapIndexed { idx, item -> "${idx + 1}. $item" }.joinToString("\n")
                )
            }
            if (material.comprehensionQuestionsHi.isNotEmpty()) {
                add(
                    "पठन बोध / मौखिक प्रश्न" to material.comprehensionQuestionsHi.mapIndexed { idx, q -> "${idx + 1}. $q" }.joinToString("\n")
                )
            }
        }
        return generateHindiDocumentPdf(
            context = context,
            schoolName = schoolName,
            headingHi = material.titleHi,
            subHeadingHi = "FLN AI आकलन सामग्री (शिक्षक उपयोग हेतु)",
            sections = sections,
            filePrefix = "FLN_Material_C${material.className}_${material.subject.codePrefix}"
        )
    }

    fun generateRemedialPlanPdf(
        context: Context,
        schoolName: String,
        plan: FlnRemedialPlanDetail
    ): Result<ExportedArtifact> {
        val sections = listOf(
            "विद्यार्थी / समूह विवरण" to "नाम: ${plan.studentName}  |  ${plan.classAndSection}  |  विषय: ${plan.subjectLabelHi}",
            "दक्षता लक्ष्य" to "वर्तमान स्तर: ${plan.currentLevelLabel}\nलक्ष्य स्तर: ${plan.targetLevelLabel}",
            "सीखने में कठिनाई" to plan.learningDifficultyHi,
            "दैनिक शिक्षण गतिविधि" to plan.dailyTeachingActivityHi,
            "शिक्षण-अधिगम सामग्री (TLM)" to plan.tlmMaterialsHi,
            "अभ्यास प्रश्न" to plan.practiceQuestionsHi.mapIndexed { idx, q -> "${idx + 1}. $q" }.joinToString("\n"),
            "साप्ताहिक कार्ययोजना" to plan.weeklyScheduleHi.mapIndexed { idx, s -> "दिवस ${idx + 1}: $s" }.joinToString("\n"),
            "अवधि एवं पुनर्मूल्यांकन" to "सुझाई गई अवधि: ${plan.suggestedDurationHi}\nपुनर्मूल्यांकन दिनांक: ${plan.reassessmentDateDdMmYyyy}\nशिक्षक की टिप्पणी: ${plan.teacherRemarkHi}"
        )
        return generateHindiDocumentPdf(
            context = context,
            schoolName = schoolName,
            headingHi = "FLN उपचारात्मक शिक्षण योजना (${plan.studentName})",
            subHeadingHi = "${plan.classAndSection} • ${plan.subjectLabelHi}",
            sections = sections,
            filePrefix = "FLN_Remedial_${plan.studentName}"
        )
    }

    /**
     * MODULE 12(G) & 19: PURE VALID OOXML EXCEL (.xlsx) EXPORT OF FLN REGISTER
     * Opens natively in Microsoft Excel, Google Sheets, and LibreOffice Calc with UTF-8 Hindi.
     */
    fun buildRegisterXlsxBytes(
        template: FlnFormTemplate,
        rows: List<FlnRegisterRow>,
        meta: FlnOriginalHeaderMetadata,
        periodLabel: String
    ): ByteArray {
        val totals = FlnAnalyticsEngine.calculateColumnTotals(rows, template)
        val sheetRows = mutableListOf<List<String>>()

        // Header metadata rows
        sheetRows.add(listOf(template.exactTopTitleHi))
        if (!template.officialOriginal && template.disclaimerBannerHi.isNotBlank()) {
            sheetRows.add(listOf(template.disclaimerBannerHi))
        }
        sheetRows.add(listOf("विद्यालय", meta.schoolName, "जनशिक्षा केन्द्र", meta.janShikshaKendra, "जनशिक्षक", meta.janShikshakName))
        sheetRows.add(listOf("माह", meta.monthLabel, "सप्ताह", meta.weekLabel, "दिवस", meta.dayLabel, "दिनांक", meta.dateDdMmYyyy, "अवधि", periodLabel))

        // Table Header Row
        val headerCols = mutableListOf("क्र.", "विद्यार्थियों का नाम", "रोल नं.", "स्थिति")
        template.columns.forEach { col ->
            headerCols.add("स्तर ${col.level}: ${col.titleHi} ${col.criteriaHi}".trim())
        }
        headerCols.add("शिक्षक टिप्पणी")
        sheetRows.add(headerCols)

        // Student Data Rows
        rows.forEach { r ->
            val line = mutableListOf(
                r.serialNo.toString(),
                r.student.name,
                r.student.rollNo,
                if (r.assessed) "आकलित (स्तर ${r.highestLevel})" else "आकलन लंबित (Not Assessed)"
            )
            template.columns.forEach { col ->
                line.add(if (r.assessed && r.highestLevel == col.level) "✓" else "")
            }
            line.add(r.assessment?.teacherRemarks.orEmpty())
            sheetRows.add(line)
        }

        // Totals Row
        val totalRow = mutableListOf(
            "",
            "${template.exactEnrollmentRowPrefixHi}: ${rows.size}",
            "",
            FlnOriginalFormsCatalog.EXACT_COLUMN_TOTAL_LABEL_HI
        )
        template.columns.forEach { col ->
            totalRow.add((totals[col.level] ?: 0).toString())
        }
        totalRow.add("")
        sheetRows.add(totalRow)

        return buildSimpleXlsxZip(sheetName = template.formCode.take(28), rows = sheetRows)
    }

    fun generateRegisterExcelXlsx(
        context: Context,
        template: FlnFormTemplate,
        rows: List<FlnRegisterRow>,
        meta: FlnOriginalHeaderMetadata,
        periodLabel: String
    ): Result<ExportedArtifact> = runCatching {
        val bytes = buildRegisterXlsxBytes(template, rows, meta, periodLabel)
        val fileName = buildRegisterFileName(template, meta.sectionLabel, periodLabel, "xlsx")
        val outFile = File(exportsDir(context), fileName)
        outFile.writeBytes(bytes)
        ExportedArtifact(file = outFile, displayName = fileName, mimeType = MIME_XLSX)
    }

    private fun buildSimpleXlsxZip(sheetName: String, rows: List<List<String>>): ByteArray {
        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { rIdx, cols ->
                val rowNum = rIdx + 1
                append("""<row r="$rowNum">""")
                cols.forEachIndexed { cIdx, cellVal ->
                    val colRef = excelColumnRef(cIdx) + rowNum
                    append("""<c r="$colRef" t="inlineStr"><is><t>${xmlEscape(cellVal)}</t></is></c>""")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun addEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            )
            addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            )
            addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${xmlEscape(sheetName)}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        return baos.toByteArray()
    }

    private fun excelColumnRef(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun staticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(24))
            .setAlignment(alignment)
            .setLineSpacing(1.2f, 1.04f)
            .setIncludePad(false)
            .build()

    private fun drawCenteredText(canvas: Canvas, text: String, paint: TextPaint, x: Float, yTop: Float, width: Float) {
        val layout = staticLayout(text, paint, width.toInt(), Layout.Alignment.ALIGN_CENTER)
        canvas.save()
        canvas.translate(x, yTop)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawWrappedCentered(canvas: Canvas, text: String, paint: TextPaint, x: Float, yTop: Float, width: Int, maxHeight: Float) {
        val layout = staticLayout(text, paint, width, Layout.Alignment.ALIGN_CENTER)
        canvas.save()
        canvas.clipRect(x, yTop, x + width, yTop + maxHeight)
        val verticalOffset = ((maxHeight - layout.height) / 2f).coerceAtLeast(0f)
        canvas.translate(x, yTop + verticalOffset)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawWrappedLeft(canvas: Canvas, text: String, paint: TextPaint, x: Float, yTop: Float, width: Int) {
        val layout = staticLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL)
        canvas.save()
        canvas.translate(x, yTop)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawSingleLineClipped(canvas: Canvas, text: String, paint: TextPaint, x: Float, baselineY: Float, maxWidth: Float) {
        canvas.save()
        canvas.clipRect(x, baselineY - paint.textSize - 4f, x + maxWidth.coerceAtLeast(20f), baselineY + 6f)
        canvas.drawText(text, x, baselineY, paint)
        canvas.restore()
    }
}
