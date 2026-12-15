package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.CounselingLanguageMode
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.data.model.StudentPsychometricResult
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Crisp A4 Portrait (595 x 842 pt) PDF Generator & WhatsApp Share Helper for:
 * 1. 1-Page Psychometric & Career Summary Report Card (मनोवैज्ञानिक एवं करियर रिपोर्ट कार्ड)
 * 2. Multi-Page Detailed Counseling Report (विस्तृत मनोवैज्ञानिक एवं व्यक्तित्व विकास रिपोर्ट)
 *
 * Uses bundled Noto Sans Devanagari font (`R.font.noto_sans_devanagari`) on clean white ink-friendly pages.
 */
object PsychometricPdfAndShareHelper {

    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842
    private const val NAVY = 0xFF1E3A8A.toInt()
    private const val SAFFRON = 0xFFB45309.toInt()
    private const val TEAL = 0xFF0F766E.toInt()
    private const val GREEN = 0xFF15803D.toInt()
    private const val CRIMSON = 0xFFB91C1C.toInt()
    private const val DARK_INK = 0xFF0F172A.toInt()
    private const val MUTED_INK = 0xFF475569.toInt()
    private const val CARD_BG = 0xFFF8FAFC.toInt()
    private const val SOFT_BLUE = 0xFFEFF6FF.toInt()
    private const val SOFT_AMBER = 0xFFFFFBEB.toInt()
    private const val BORDER = 0xFFCBD5E1.toInt()

    private fun devanagariTypeface(context: Context, bold: Boolean = false): Typeface {
        val base = runCatching {
            ResourcesCompat.getFont(context, R.font.noto_sans_devanagari)
        }.getOrNull() ?: Typeface.DEFAULT
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }

    private fun decodeStudentPhoto(student: Student?): Bitmap? {
        val b64 = student?.photoBase64?.ifBlank { student.photoThumbnailBase64 }.orEmpty()
        if (b64.isBlank()) return null
        return runCatching {
            val clean = b64.substringAfter("base64,", b64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun drawWrapped(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        if (text.isBlank()) return y
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(40))
            .setAlignment(align)
            .setLineSpacing(2f, 1.08f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }

    private fun drawHeader(
        context: Context,
        canvas: Canvas,
        reportTitleHi: String,
        reportTitleEn: String,
        lang: CounselingLanguageMode,
        schoolName: String,
        pageLabel: String = ""
    ): Float {
        canvas.drawColor(Color.WHITE)

        // Formal double border
        val navyBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY; style = Paint.Style.STROKE; strokeWidth = 1.8f
        }
        val goldBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SAFFRON; style = Paint.Style.STROKE; strokeWidth = 0.8f
        }
        canvas.drawRect(18f, 18f, A4_WIDTH - 18f, A4_HEIGHT - 18f, navyBorder)
        canvas.drawRect(22f, 22f, A4_WIDTH - 22f, A4_HEIGHT - 22f, goldBorder)

        val headerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY }
        val accentFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SAFFRON }
        canvas.drawRoundRect(RectF(28f, 28f, A4_WIDTH - 28f, 108f), 6f, 6f, headerFill)
        canvas.drawRect(28f, 104f, A4_WIDTH - 28f, 108f, accentFill)

        // Official school crest
        val logoBmp = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo) }.getOrNull()
        if (logoBmp != null) {
            val whiteCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawCircle(64f, 66f, 26f, whiteCircle)
            canvas.drawBitmap(logoBmp, null, RectF(41f, 43f, 87f, 89f), null)
            logoBmp.recycle()
        }

        val whiteBold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 11.5f; typeface = devanagariTypeface(context, true)
        }
        val creamText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFEF3C7.toInt(); textSize = 8.5f; typeface = devanagariTypeface(context, false)
        }
        val titleText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 10.5f; typeface = devanagariTypeface(context, true)
        }

        drawWrapped(
            canvas,
            "स्कूल शिक्षा विभाग, मध्यप्रदेश शासन  |  ${schoolName.ifBlank { SCHOOL_FULL_NAME_HI }}",
            whiteBold, 98f, 36f, A4_WIDTH - 134, Layout.Alignment.ALIGN_CENTER
        )
        drawWrapped(
            canvas,
            "$SCHOOL_FULL_NAME_EN ${if (pageLabel.isNotBlank()) " • $pageLabel" else ""}",
            creamText, 98f, 56f, A4_WIDTH - 134, Layout.Alignment.ALIGN_CENTER
        )
        drawWrapped(
            canvas,
            lang.pickInline(reportTitleHi, reportTitleEn),
            titleText, 98f, 74f, A4_WIDTH - 134, Layout.Alignment.ALIGN_CENTER
        )
        return 118f
    }

    private fun drawHorizontalBarRow(
        canvas: Canvas,
        label: String,
        percent: Int,
        x: Float,
        y: Float,
        labelWidth: Float,
        barMaxWidth: Float,
        barColor: Int,
        labelPaint: TextPaint,
        valPaint: TextPaint
    ): Float {
        val clamped = percent.coerceIn(0, 100)
        canvas.drawText(label.take(26), x, y + 10f, labelPaint)
        val trackX = x + labelWidth
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE2E8F0.toInt() }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColor }
        canvas.drawRoundRect(RectF(trackX, y + 2f, trackX + barMaxWidth, y + 12f), 4f, 4f, trackPaint)
        val fillW = (barMaxWidth * (clamped / 100f)).coerceAtLeast(4f)
        canvas.drawRoundRect(RectF(trackX, y + 2f, trackX + fillW, y + 12f), 4f, 4f, fillPaint)
        canvas.drawText("$clamped%", trackX + barMaxWidth + 6f, y + 10.5f, valPaint)
        return y + 18f
    }

    private fun drawSignatureFooter(
        context: Context,
        canvas: Canvas,
        counselorName: String,
        dateIso: String
    ) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER; strokeWidth = 0.9f
        }
        val boldInk = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_INK; textSize = 8.5f; typeface = devanagariTypeface(context, true)
        }
        val mutedInk = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED_INK; textSize = 7.5f; typeface = devanagariTypeface(context, false)
        }
        val sigY = A4_HEIGHT - 56f
        canvas.drawLine(36f, sigY, 190f, sigY, linePaint)
        canvas.drawLine(220f, sigY, 375f, sigY, linePaint)
        canvas.drawLine(405f, sigY, 558f, sigY, linePaint)

        canvas.drawText("परामर्शदाता / Counselor", 42f, sigY + 12f, boldInk)
        canvas.drawText(counselorName.ifBlank { "School Counselor" }.take(24), 42f, sigY + 23f, mutedInk)

        canvas.drawText("कक्षा शिक्षक / Class Teacher", 228f, sigY + 12f, boldInk)
        canvas.drawText("दिनांक / Date: $dateIso", 228f, sigY + 23f, mutedInk)

        canvas.drawText("प्राचार्य / Principal", 435f, sigY + 12f, boldInk)
        canvas.drawText("SVBP Sandipani HSS Shajapur", 412f, sigY + 23f, mutedInk)
    }

    /**
     * FORMAT 1: 1-Page Psychometric & Career Summary Report Card (मनोवैज्ञानिक एवं करियर रिपोर्ट कार्ड).
     */
    fun generateSummaryReportCardPdf(
        context: Context,
        result: StudentPsychometricResult,
        student: Student?,
        languageMode: CounselingLanguageMode = CounselingLanguageMode.BILINGUAL,
        schoolName: String = SCHOOL_FULL_NAME_HI
    ): Result<ExportedArtifact> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safeName = result.studentName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(26).ifBlank { "Student" }
        val outFile = File(exportDir, "Psychometric_Summary_${safeName}_$stamp.pdf")

        val pdf = PdfDocument()
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create())
            val canvas = page.canvas

            val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = DARK_INK; textSize = 9.5f; typeface = devanagariTypeface(context, true)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = DARK_INK; textSize = 8.5f; typeface = devanagariTypeface(context, false)
            }
            val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = MUTED_INK; textSize = 8f; typeface = devanagariTypeface(context, false)
            }
            val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY; textSize = 10f; typeface = devanagariTypeface(context, true)
            }
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CARD_BG }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.8f
            }

            var y = drawHeader(
                context = context,
                canvas = canvas,
                reportTitleHi = "मनोवैज्ञानिक एवं करियर रिपोर्ट कार्ड (1-पृष्ठ सारांश)",
                reportTitleEn = "1-Page Psychometric & Career Summary Report Card",
                lang = languageMode,
                schoolName = schoolName
            )

            // Student Identity Card + Portrait Photo
            val idCardRect = RectF(32f, y, A4_WIDTH - 32f, y + 78f)
            canvas.drawRoundRect(idCardRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BLUE })
            canvas.drawRoundRect(idCardRect, 8f, 8f, strokePaint)

            val photoRect = RectF(42f, y + 9f, 102f, y + 69f)
            val studentBmp = decodeStudentPhoto(student)
            if (studentBmp != null) {
                canvas.drawBitmap(studentBmp, null, photoRect, null)
                studentBmp.recycle()
            } else {
                canvas.drawRoundRect(photoRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY })
                val initPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 22f; typeface = devanagariTypeface(context, true); textAlign = Paint.Align.CENTER
                }
                canvas.drawText(result.studentName.take(1).uppercase(Locale.ROOT), photoRect.centerX(), photoRect.centerY() + 8f, initPaint)
            }
            canvas.drawRect(photoRect, strokePaint)

            canvas.drawText(
                "${languageMode.pickInline("विद्यार्थी", "Student")}: ${result.studentName}",
                114f, y + 22f, boldPaint
            )
            canvas.drawText(
                "${languageMode.pickInline("कक्षा / वर्ग", "Class / Sec")}: ${result.className}-${result.section}  |  Scholar No.: ${result.scholarNo.ifBlank { "—" }}",
                114f, y + 38f, bodyPaint
            )
            canvas.drawText(
                "${languageMode.pickInline("पिता/माता", "Parent")}: ${student?.fatherName?.ifBlank { "—" } ?: "—"}  |  Mobile: ${student?.mobileNumber?.ifBlank { "—" } ?: "—"}",
                114f, y + 54f, mutedPaint
            )
            canvas.drawText(
                "${languageMode.pickInline("परीक्षण दिनांक", "Date")}: ${result.attemptDateIso}  |  Holland Code: ${result.top3RiasecCode}",
                114f, y + 69f, TextPaint(boldPaint).apply { color = TEAL }
            )
            y += 88f

            // Two-Column Row: Top 3 RIASEC Bars (Left) & Recommended MP Board Stream/Subjects (Right)
            val leftCol = RectF(32f, y, 294f, y + 148f)
            val rightCol = RectF(302f, y, A4_WIDTH - 32f, y + 148f)
            canvas.drawRoundRect(leftCol, 8f, 8f, cardPaint); canvas.drawRoundRect(leftCol, 8f, 8f, strokePaint)
            canvas.drawRoundRect(rightCol, 8f, 8f, cardPaint); canvas.drawRoundRect(rightCol, 8f, 8f, strokePaint)

            canvas.drawText(
                languageMode.pickInline("करियर रुचि (RIASEC: ${result.top3RiasecCode})", "Holland Career (RIASEC: ${result.top3RiasecCode})"),
                42f, y + 18f, sectionTitlePaint
            )
            var barY = y + 28f
            val riasecColors = mapOf("R" to NAVY, "I" to TEAL, "A" to 0xFF7C3AED.toInt(), "S" to GREEN, "E" to SAFFRON, "C" to 0xFF0284C7.toInt())
            listOf("R" to "Realistic", "I" to "Investigative", "A" to "Artistic", "S" to "Social", "E" to "Enterprising", "C" to "Conventional").forEach { (k, lbl) ->
                barY = drawHorizontalBarRow(
                    canvas, "$k • $lbl", result.riasecScores[k] ?: 50,
                    42f, barY, 92f, 118f, riasecColors[k] ?: NAVY, mutedPaint, boldPaint
                )
            }

            canvas.drawText(
                languageMode.pickInline("अनुशंसित MP बोर्ड संकाय व विषय", "Recommended MP Board Stream"),
                312f, y + 18f, sectionTitlePaint
            )
            var ry = y + 26f
            ry = drawWrapped(
                canvas,
                "• ${result.recommendedStreams.joinToString("\n• ")}",
                TextPaint(boldPaint).apply { color = GREEN; textSize = 8.5f },
                312f, ry, 240
            ) + 6f
            drawWrapped(
                canvas,
                "${languageMode.pickInline("प्रमुख विषय", "Suggested Subjects")}: ${result.recommendedSubjects.joinToString(", ")}",
                bodyPaint, 312f, ry, 240
            )
            y += 158f

            // Row 2: VARK Learning Style (Left) + Multiple Intelligences & Co-Curricular (Right)
            val varkRect = RectF(32f, y, 294f, y + 122f)
            val miRect = RectF(302f, y, A4_WIDTH - 32f, y + 122f)
            canvas.drawRoundRect(varkRect, 8f, 8f, cardPaint); canvas.drawRoundRect(varkRect, 8f, 8f, strokePaint)
            canvas.drawRoundRect(miRect, 8f, 8f, cardPaint); canvas.drawRoundRect(miRect, 8f, 8f, strokePaint)

            canvas.drawText(
                languageMode.pickInline("सीखने की शैली (VARK: ${result.dominantVark})", "VARK Style (${result.dominantVark})"),
                42f, y + 18f, sectionTitlePaint
            )
            var vy = y + 28f
            listOf("Visual", "Auditory", "Reading/Writing", "Kinesthetic").forEach { key ->
                vy = drawHorizontalBarRow(
                    canvas, key, result.varkScores[key] ?: 50,
                    42f, vy, 92f, 118f, TEAL, mutedPaint, boldPaint
                )
            }

            canvas.drawText(
                languageMode.pickInline("बहु-बुद्धिमत्ता एवं सह-शैक्षणिक क्लब", "Top Intelligences & Activities"),
                312f, y + 18f, sectionTitlePaint
            )
            var my = drawWrapped(
                canvas,
                "MI Top 3: ${result.topIntelligences.joinToString(", ")}",
                boldPaint, 312f, y + 26f, 240
            ) + 6f
            drawWrapped(
                canvas,
                "Clubs: ${result.recommendedActivities.joinToString(" • ")}",
                bodyPaint, 312f, my, 240
            )
            y += 132f

            // Row 3: Personality / EQ / Peer Harmony Highlights Strip
            val eqRect = RectF(32f, y, A4_WIDTH - 32f, y + 72f)
            canvas.drawRoundRect(eqRect, 8f, 8f, cardPaint); canvas.drawRoundRect(eqRect, 8f, 8f, strokePaint)
            canvas.drawText(
                languageMode.pickInline("व्यक्तित्व (EQ), आत्मविश्वास एवं सहपाठी समायोजन सारांश", "Personality (EQ), Self-Esteem & Peer Adjustment"),
                42f, y + 18f, sectionTitlePaint
            )
            val metrics = listOf(
                "EQ Score" to result.eqScore,
                "Self-Esteem" to result.selfEsteemScore,
                "Peer Harmony" to result.peerHarmonyScore,
                "Motivation" to result.academicMotivationScore,
                "Home Adj." to result.homeAdjustmentScore
            )
            metrics.forEachIndexed { idx, (lbl, score) ->
                val bx = 42f + idx * 103f
                canvas.drawRoundRect(RectF(bx, y + 26f, bx + 95f, y + 63f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BLUE })
                canvas.drawText("$score%", bx + 10f, y + 44f, TextPaint(boldPaint).apply { color = if (score >= 60) GREEN else CRIMSON; textSize = 11f })
                canvas.drawText(lbl, bx + 10f, y + 57f, mutedPaint)
            }
            y += 82f

            // Row 4: Actionable Study & Career Guidance Summary
            val guideRect = RectF(32f, y, A4_WIDTH - 32f, y + 124f)
            canvas.drawRoundRect(guideRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_AMBER })
            canvas.drawRoundRect(guideRect, 8f, 8f, strokePaint)
            canvas.drawText(
                languageMode.pickInline("अध्ययन एवं करियर मार्गदर्शन सारांश", "Study Strategy & Career Guidance"),
                42f, y + 17f, TextPaint(sectionTitlePaint).apply { color = SAFFRON }
            )
            var gy = drawWrapped(
                canvas,
                languageMode.pick(result.studyActionPlanHi, result.studyActionPlanEn),
                bodyPaint, 42f, y + 24f, A4_WIDTH - 84
            ) + 6f
            drawWrapped(
                canvas,
                languageMode.pick(result.careerRoadmapHi, result.careerRoadmapEn),
                bodyPaint, 42f, gy, A4_WIDTH - 84
            )
            y += 132f

            // Official Disclaimer Note
            drawWrapped(
                canvas,
                "नोट / Disclaimer: ${PsychometricAssessmentEngine.OFFICIAL_DISCLAIMER_HI}",
                TextPaint(mutedPaint).apply { textSize = 7.5f },
                36f, y, A4_WIDTH - 72
            )

            drawSignatureFooter(context, canvas, result.conductedByName, result.attemptDateIso)
            pdf.finishPage(page)

            FileOutputStream(outFile).use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }

        ExportedArtifact(
            file = outFile,
            mimeType = "application/pdf",
            displayName = outFile.name
        )
    }

    /**
     * FORMAT 2: Multi-Page Detailed Counseling Report (विस्तृत मनोवैज्ञानिक एवं व्यक्तित्व विकास रिपोर्ट).
     */
    fun generateDetailedCounselingReportPdf(
        context: Context,
        result: StudentPsychometricResult,
        student: Student?,
        languageMode: CounselingLanguageMode = CounselingLanguageMode.BILINGUAL,
        schoolName: String = SCHOOL_FULL_NAME_HI
    ): Result<ExportedArtifact> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safeName = result.studentName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(26).ifBlank { "Student" }
        val outFile = File(exportDir, "Detailed_Counseling_Report_${safeName}_$stamp.pdf")

        val pdf = PdfDocument()
        try {
            val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = DARK_INK; textSize = 9.5f; typeface = devanagariTypeface(context, true)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = DARK_INK; textSize = 8.5f; typeface = devanagariTypeface(context, false)
            }
            val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = MUTED_INK; textSize = 8f; typeface = devanagariTypeface(context, false)
            }
            val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY; textSize = 10.5f; typeface = devanagariTypeface(context, true)
            }
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CARD_BG }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.8f
            }

            // === PAGE 1: Executive Summary + Career RIASEC + Multiple Intelligences ===
            val page1 = pdf.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create())
            val c1 = page1.canvas
            var y1 = drawHeader(
                context, c1,
                "विस्तृत मनोवैज्ञानिक एवं व्यक्तित्व विकास रिपोर्ट",
                "Detailed Psychological & Career Development Report",
                languageMode, schoolName, "Page 1 / 2"
            )

            // Student & Executive Summary
            val execRect = RectF(32f, y1, A4_WIDTH - 32f, y1 + 115f)
            c1.drawRoundRect(execRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BLUE })
            c1.drawRoundRect(execRect, 8f, 8f, strokePaint)
            c1.drawText(
                "${result.studentName}  |  Class ${result.className}-${result.section}  |  Scholar: ${result.scholarNo.ifBlank { "—" }}  |  Date: ${result.attemptDateIso}",
                42f, y1 + 18f, boldPaint
            )
            drawWrapped(
                c1,
                languageMode.pick(result.executiveSummaryHi, result.executiveSummaryEn),
                bodyPaint, 42f, y1 + 26f, A4_WIDTH - 84
            )
            y1 += 126f

            // Section 1: Holland Code RIASEC Visual Bar Chart & Career Roadmap
            c1.drawText(
                languageMode.pickInline("1. करियर अभिरुचि प्रोफ़ाइल (Holland RIASEC: ${result.top3RiasecCode})", "1. Career Interest Profile (Holland RIASEC: ${result.top3RiasecCode})"),
                36f, y1 + 12f, sectionTitlePaint
            )
            y1 += 20f
            val rBox = RectF(32f, y1, A4_WIDTH - 32f, y1 + 132f)
            c1.drawRoundRect(rBox, 8f, 8f, cardPaint); c1.drawRoundRect(rBox, 8f, 8f, strokePaint)
            var ry1 = y1 + 10f
            listOf(
                "R" to "Realistic (व्यावहारिक)",
                "I" to "Investigative (वैज्ञानिक)",
                "A" to "Artistic (कलात्मक)",
                "S" to "Social (सामाजिक)",
                "E" to "Enterprising (नेतृत्व)",
                "C" to "Conventional (व्यवस्थित)"
            ).forEach { (code, lbl) ->
                ry1 = drawHorizontalBarRow(c1, lbl, result.riasecScores[code] ?: 50, 44f, ry1, 155f, 310f, NAVY, bodyPaint, boldPaint)
            }
            y1 += 144f

            // Career & Stream Roadmap Box
            val roadBox = RectF(32f, y1, A4_WIDTH - 32f, y1 + 138f)
            c1.drawRoundRect(roadBox, 8f, 8f, cardPaint); c1.drawRoundRect(roadBox, 8f, 8f, strokePaint)
            c1.drawText(languageMode.pickInline("MP बोर्ड संकाय व करियर रोडमैप", "MP Board Stream & Career Roadmap"), 42f, y1 + 18f, TextPaint(sectionTitlePaint).apply { color = GREEN })
            var rmY = drawWrapped(
                c1,
                "Recommended Streams: ${result.recommendedStreams.joinToString("  |  ")}\nSuggested Subjects: ${result.recommendedSubjects.joinToString(", ")}\nCo-Curricular Clubs: ${result.recommendedActivities.joinToString(", ")}",
                boldPaint, 42f, y1 + 26f, A4_WIDTH - 84
            ) + 6f
            drawWrapped(c1, languageMode.pick(result.careerRoadmapHi, result.careerRoadmapEn), bodyPaint, 42f, rmY, A4_WIDTH - 84)
            y1 += 150f

            // Section 2: Gardner's 8 Multiple Intelligences Bar Chart
            c1.drawText(
                languageMode.pickInline("2. बहु-बुद्धिमत्ता विश्लेषण (Howard Gardner's 8 Intelligences)", "2. Multiple Intelligences Profile (Gardner's 8 MI)"),
                36f, y1 + 12f, sectionTitlePaint
            )
            y1 += 20f
            val miBox = RectF(32f, y1, A4_WIDTH - 32f, y1 + 160f)
            c1.drawRoundRect(miBox, 8f, 8f, cardPaint); c1.drawRoundRect(miBox, 8f, 8f, strokePaint)
            var miY = y1 + 10f
            result.multipleIntelligences.entries.take(8).forEach { (name, score) ->
                miY = drawHorizontalBarRow(c1, name, score, 44f, miY, 155f, 310f, TEAL, bodyPaint, boldPaint)
            }
            pdf.finishPage(page1)

            // === PAGE 2: OCEAN Personality, Peer Harmony, VARK Study Plan & Early Warnings ===
            val page2 = pdf.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 2).create())
            val c2 = page2.canvas
            var y2 = drawHeader(
                context, c2,
                "विस्तृत मनोवैज्ञानिक एवं व्यक्तित्व विकास रिपोर्ट",
                "Detailed Psychological & Career Development Report",
                languageMode, schoolName, "Page 2 / 2"
            )

            // Section 3: Big Five OCEAN & Peer Adjustment Charts
            c2.drawText(
                languageMode.pickInline("3. व्यक्तित्व (Big Five OCEAN), EQ एवं सहपाठी समायोजन", "3. Personality (OCEAN), EQ & Peer Harmony"),
                36f, y2 + 12f, sectionTitlePaint
            )
            y2 += 20f
            val oceanBox = RectF(32f, y2, A4_WIDTH - 32f, y2 + 185f)
            c2.drawRoundRect(oceanBox, 8f, 8f, cardPaint); c2.drawRoundRect(oceanBox, 8f, 8f, strokePaint)
            var oy = y2 + 10f
            result.oceanScores.forEach { (trait, score) ->
                oy = drawHorizontalBarRow(c2, trait, score, 44f, oy, 155f, 310f, 0xFF7C3AED.toInt(), bodyPaint, boldPaint)
            }
            oy += 4f
            oy = drawHorizontalBarRow(c2, "Peer Harmony (सहपाठी तालमेल)", result.peerHarmonyScore, 44f, oy, 155f, 310f, GREEN, bodyPaint, boldPaint)
            oy = drawHorizontalBarRow(c2, "Home Adjustment (गृह समायोजन)", result.homeAdjustmentScore, 44f, oy, 155f, 310f, GREEN, bodyPaint, boldPaint)
            oy = drawHorizontalBarRow(c2, "School Adjustment (विद्यालय समायोजन)", result.schoolAdjustmentScore, 44f, oy, 155f, 310f, GREEN, bodyPaint, boldPaint)
            drawHorizontalBarRow(c2, "Emotional Regulation (भावनात्मक नियंत्रण)", result.emotionalAdjustmentScore, 44f, oy, 155f, 310f, TEAL, bodyPaint, boldPaint)
            y2 += 198f

            // Section 4: VARK Study Plan & Learning Barrier Intervention
            c2.drawText(
                languageMode.pickInline("4. VARK सीखने की शैली एवं अध्ययन बाधा निवारण योजना", "4. VARK Study Plan & Learning Barrier Action Plan"),
                36f, y2 + 12f, sectionTitlePaint
            )
            y2 += 20f
            val varkBox = RectF(32f, y2, A4_WIDTH - 32f, y2 + 185f)
            c2.drawRoundRect(varkBox, 8f, 8f, cardPaint); c2.drawRoundRect(varkBox, 8f, 8f, strokePaint)
            var vy2 = y2 + 10f
            listOf("Visual", "Auditory", "Reading/Writing", "Kinesthetic").forEach { key ->
                vy2 = drawHorizontalBarRow(c2, key, result.varkScores[key] ?: 50, 44f, vy2, 155f, 310f, SAFFRON, bodyPaint, boldPaint)
            }
            vy2 += 8f
            vy2 = drawWrapped(
                c2,
                languageMode.pick(result.studyActionPlanHi, result.studyActionPlanEn),
                bodyPaint, 44f, vy2, A4_WIDTH - 88
            ) + 6f
            val flagsText = if (result.earlyWarningFlags.isEmpty()) {
                languageMode.pickInline("कोई गंभीर शैक्षणिक या भावनात्मक जोखिम संकेत नहीं।", "No acute academic or emotional early-warning risk flags detected.")
            } else {
                "${languageMode.pickInline("प्रारंभिक सहायता संकेत (Early Warning)", "Early-Warning Support Flags")}: " +
                    result.earlyWarningFlags.joinToString(", ") {
                        languageMode.pickInline(
                            PsychometricAssessmentEngine.flagLabelHi(it),
                            PsychometricAssessmentEngine.flagLabelEn(it)
                        )
                    }
            }
            drawWrapped(
                c2, flagsText,
                TextPaint(boldPaint).apply { color = if (result.earlyWarningFlags.isEmpty()) GREEN else CRIMSON; textSize = 8.5f },
                44f, vy2, A4_WIDTH - 88
            )
            y2 += 198f

            // Mandatory Educational Guidance Disclaimer Box
            val discBox = RectF(32f, y2, A4_WIDTH - 32f, y2 + 78f)
            c2.drawRoundRect(discBox, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_AMBER })
            c2.drawRoundRect(discBox, 8f, 8f, strokePaint)
            c2.drawText("शैक्षणिक मार्गदर्शन सूचना / Educational Guidance Disclaimer:", 42f, y2 + 16f, TextPaint(boldPaint).apply { color = SAFFRON })
            drawWrapped(
                c2,
                "${PsychometricAssessmentEngine.OFFICIAL_DISCLAIMER_HI}\n${PsychometricAssessmentEngine.OFFICIAL_DISCLAIMER_EN}",
                mutedPaint, 42f, y2 + 24f, A4_WIDTH - 84
            )

            drawSignatureFooter(context, c2, result.conductedByName, result.attemptDateIso)
            pdf.finishPage(page2)

            FileOutputStream(outFile).use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }

        ExportedArtifact(
            file = outFile,
            mimeType = "application/pdf",
            displayName = outFile.name
        )
    }

    /**
     * Shares the generated A4 PDF directly to WhatsApp (targeting WhatsApp / WhatsApp Business first,
     * with clean Android native Share Sheet fallback) along with a bilingual summary caption.
     */
    fun sharePdfToWhatsAppOrSheet(
        context: Context,
        artifact: ExportedArtifact,
        summaryCaption: String
    ): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            artifact.file
        )
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val waIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                setPackage(pkg)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, artifact.displayName)
                putExtra(Intent.EXTRA_TEXT, summaryCaption)
                clipData = ClipData.newUri(context.contentResolver, artifact.displayName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(waIntent) }.isSuccess) {
                return@runCatching
            }
        }
        ExportManager.shareExportedFile(context, artifact, summaryCaption)
    }

    /**
     * Opens official WhatsApp Click-to-Chat (`https://wa.me/<parentNumber>?text=...`) pre-filled with
     * the student's parent mobile number from Student Directory and formatted bilingual summary.
     */
    fun shareFormattedSummaryToParentWhatsApp(
        context: Context,
        parentPhone: String?,
        result: StudentPsychometricResult,
        languageMode: CounselingLanguageMode
    ): WhatsAppShareOutcome {
        val message = PsychometricAssessmentEngine.buildWhatsAppSummaryMessage(
            result = result,
            languageMode = languageMode
        )
        return CommunicationAndLocationHelper.shareToWhatsAppWithOutcome(
            context = context,
            rawPhone = parentPhone?.takeIf { it.isNotBlank() },
            message = message,
            preferDirectApp = true
        )
    }
}
