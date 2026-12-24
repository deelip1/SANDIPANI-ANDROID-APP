package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.model.CcleUmangSessionRecord
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.SCHOOL_ADDRESS_HI
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Official MP Board Pattern A4 Portrait (595 x 842 pt) Marksheet PDF Generator for Classes 9–12
 * (single student & bulk class-wise multi-page) plus UMANG / CCLE Sankul & DEO Activity Report exporter.
 * Always renders pure white ink-friendly pages regardless of the active app UI theme.
 */
object MpbseMarksheetPdfGenerator {

    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842
    private const val NAVY = 0xFF1E3A8A.toInt()
    private const val GOLD = 0xFFB45309.toInt()
    private const val DARK_INK = 0xFF0F172A.toInt()
    private const val MUTED_INK = 0xFF475569.toInt()
    private const val SOFT_BG = 0xFFF1F5F9.toInt()
    private const val HEADER_TINT = 0xFFEFF6FF.toInt()
    private const val GREEN_INK = 0xFF15803D.toInt()
    private const val RED_INK = 0xFFB91C1C.toInt()

    fun generateMarksheetPdf(
        context: Context,
        reportCards: List<MpbseResultCalculationEngine.StudentMpbseReportCard>,
        policy: MpbseExamPolicyConfig,
        fileNamePrefix: String = "MPBSE_Marksheet"
    ): Result<File> = runCatching {
        require(reportCards.isNotEmpty()) { "कोई अंकसूची रिकॉर्ड उपलब्ध नहीं है।" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safePrefix = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(48)
        val outFile = File(exportDir, "${safePrefix}_$stamp.pdf")

        val pdf = PdfDocument()
        try {
            reportCards.forEachIndexed { pageIdx, card ->
                val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageIdx + 1).create()
                val page = pdf.startPage(pageInfo)
                drawSingleMarksheetPage(page.canvas, card, policy)
                pdf.finishPage(page)
            }
            FileOutputStream(outFile).use { fos ->
                pdf.writeTo(fos)
            }
        } finally {
            pdf.close()
        }
        outFile
    }

    private fun drawSingleMarksheetPage(
        canvas: Canvas,
        card: MpbseResultCalculationEngine.StudentMpbseReportCard,
        policy: MpbseExamPolicyConfig
    ) {
        // Pure white ink-friendly page background
        canvas.drawColor(Color.WHITE)

        val borderNavy = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            style = Paint.Style.STROKE
            strokeWidth = 2.0f
        }
        val borderGold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GOLD
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        // Outer double formal frame
        canvas.drawRect(18f, 18f, A4_WIDTH - 18f, A4_HEIGHT - 18f, borderNavy)
        canvas.drawRect(22f, 22f, A4_WIDTH - 22f, A4_HEIGHT - 22f, borderGold)

        val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val leftBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_INK
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val leftNormal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_INK
            textAlign = Paint.Align.LEFT
            typeface = Typeface.DEFAULT
        }
        val centerNormal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_INK
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT
        }

        // --- 1. OFFICIAL HEADER ---
        val cx = A4_WIDTH / 2f
        var y = 40f
        centerBold.textSize = 9.5f
        centerBold.color = GOLD
        canvas.drawText("स्कूल शिक्षा विभाग, मध्यप्रदेश शासन  |  SCHOOL EDUCATION DEPARTMENT, GOVT. OF M.P.", cx, y, centerBold)

        y += 16f
        centerBold.textSize = 13.5f
        centerBold.color = NAVY
        canvas.drawText(SCHOOL_FULL_NAME_HI, cx, y, centerBold)

        y += 13f
        centerBold.textSize = 10.5f
        canvas.drawText("SVBP SANDIPANI HSS SHAJAPUR ($SCHOOL_FULL_NAME_EN)", cx, y, centerBold)

        y += 11f
        centerNormal.textSize = 8f
        centerNormal.color = MUTED_INK
        canvas.drawText(
            "$SCHOOL_ADDRESS_HI  •  ${policy.sankulName.take(65)}",
            cx, y, centerNormal
        )

        y += 11f
        centerNormal.textSize = 8f
        centerNormal.color = DARK_INK
        canvas.drawText(
            "UDISE: ${policy.udiseCode}  |  School Code: ${policy.schoolCode}  |  Board Code: ${policy.boardCode}  |  सत्र (Session): ${policy.academicSession}",
            cx, y, centerNormal
        )

        // Official Marksheet Banner
        y += 8f
        fillPaint.color = NAVY
        canvas.drawRoundRect(RectF(32f, y, A4_WIDTH - 32f, y + 22f), 4f, 4f, fillPaint)
        centerBold.textSize = 10.5f
        centerBold.color = Color.WHITE
        val reportTitle = when (card.examTerm) {
            ExamTermType.LOCAL_ANNUAL -> "स्थानीय वार्षिक परीक्षा अंकसूची / LOCAL ANNUAL PROGRESS REPORT (MP BOARD PATTERN)"
            ExamTermType.ANNUAL -> "वार्षिक परीक्षा अंकसूची / ANNUAL PROGRESS REPORT (MP BOARD PATTERN)"
            ExamTermType.HALF_YEARLY -> "अर्धवार्षिक परीक्षा अंकसूची / HALF-YEARLY PROGRESS REPORT (MP BOARD PATTERN)"
            ExamTermType.QUARTERLY -> "त्रैमासिक परीक्षा अंकसूची / QUARTERLY PROGRESS REPORT (MP BOARD PATTERN)"
            ExamTermType.PRE_BOARD -> "प्री-बोर्ड परीक्षा अंकसूची / PRE-BOARD PROGRESS REPORT (MP BOARD PATTERN)"
            ExamTermType.SUPPLEMENTARY -> "पूरक परीक्षा अंकसूची / SUPPLEMENTARY EXAMINATION MARKSHEET (MPBSE)"
            ExamTermType.UNIT_TEST -> "मासिक मूल्यांकन अंकसूची / UNIT TEST PROGRESS REPORT"
        }
        canvas.drawText(reportTitle, cx, y + 14.5f, centerBold)
        y += 30f

        // --- 2. STUDENT DETAILS + PASSPORT PHOTO BOX ---
        val infoTop = y
        val infoBottom = y + 98f
        fillPaint.color = HEADER_TINT
        canvas.drawRoundRect(RectF(32f, infoTop, A4_WIDTH - 32f, infoBottom), 4f, 4f, fillPaint)
        canvas.drawRoundRect(RectF(32f, infoTop, A4_WIDTH - 32f, infoBottom), 4f, 4f, linePaint)

        // Photo Box on top-right
        val photoLeft = A4_WIDTH - 108f
        val photoTop = infoTop + 8f
        val photoRight = A4_WIDTH - 40f
        val photoBottom = infoTop + 88f
        drawStudentPhotoBox(canvas, card.student.photoBase64.ifBlank { card.student.photoThumbnailBase64 }, card.student.name, photoLeft, photoTop, photoRight, photoBottom)

        val col1X = 40f
        val col2X = 270f
        var iy = infoTop + 15f
        leftBold.textSize = 8.5f
        leftNormal.textSize = 8.5f
        leftNormal.color = DARK_INK
        val stu = card.student

        drawLabelValue(canvas, "विद्यार्थी का नाम / Name:", stu.name.ifBlank { "-" }, col1X, iy, 108f, leftBold, leftNormal)
        drawLabelValue(canvas, "कक्षा व वर्ग / Class:", "कक्षा ${stu.className}-${stu.section}", col2X, iy, 88f, leftBold, leftNormal)
        iy += 14f
        drawLabelValue(canvas, "पिता का नाम / Father:", stu.fatherName.ifBlank { "-" }, col1X, iy, 108f, leftBold, leftNormal)
        drawLabelValue(canvas, "रोल नं. / Roll No.:", stu.rollNo.ifBlank { "-" }, col2X, iy, 88f, leftBold, leftNormal)
        iy += 14f
        drawLabelValue(canvas, "माता का नाम / Mother:", stu.motherName.ifBlank { "-" }, col1X, iy, 108f, leftBold, leftNormal)
        drawLabelValue(canvas, "स्कॉलर नं. / Scholar:", stu.scholarNo.ifBlank { "-" }, col2X, iy, 88f, leftBold, leftNormal)
        iy += 14f
        val dobWords = MpbseResultCalculationEngine.dateOfBirthToWords(stu.dateOfBirth)
        drawLabelValue(canvas, "जन्मतिथि / DOB:", stu.dateOfBirth.ifBlank { "-" }, col1X, iy, 108f, leftBold, leftNormal)
        drawLabelValue(canvas, "समग्र ID / PEN:", stu.samagraId.ifBlank { stu.penNumber.ifBlank { "-" } }, col2X, iy, 88f, leftBold, leftNormal)
        iy += 14f
        drawLabelValue(canvas, "जन्मतिथि (शब्दों में):", dobWords.take(34).ifBlank { "-" }, col1X, iy, 108f, leftBold, leftNormal)
        val mediumText = card.streamAssignment?.medium?.ifBlank { policy.defaultMedium } ?: policy.defaultMedium
        drawLabelValue(canvas, "माध्यम / Medium:", mediumText.take(22), col2X, iy, 88f, leftBold, leftNormal)
        iy += 14f
        drawLabelValue(
            canvas,
            "संकाय / Stream:",
            card.stream.bilingualLabel.take(56),
            col1X,
            iy,
            108f,
            leftBold,
            leftNormal
        )

        y = infoBottom + 10f

        // --- 3. SCHOLASTIC PERFORMANCE TABLE (MP BOARD PATTERN) ---
        leftBold.textSize = 9.2f
        leftBold.color = NAVY
        canvas.drawText("भाग–अ : शैक्षिक मूल्यांकन विवरण (PART–A : SCHOLASTIC PERFORMANCE)", 32f, y + 9f, leftBold)
        y += 14f

        // Table columns within [32..563] = width 531pt
        val xCols = floatArrayOf(32f, 66f, 200f, 240f, 276f, 312f, 348f, 384f, 422f, 502f, 563f)
        val headerH = 26f
        fillPaint.color = NAVY
        canvas.drawRect(xCols.first(), y, xCols.last(), y + headerH, fillPaint)

        centerBold.color = Color.WHITE
        centerBold.textSize = 7.0f
        val headersTop = listOf("कोड", "विषय", "अधिकतम", "अधिकतम", "न्यूनतम", "प्राप्तांक", "प्राप्तांक", "कुल योग", "प्राप्तांक (शब्दों में)", "ग्रेड / टिप्पणी")
        val headersBot = listOf("Code", "Subject", "Th/Pr", "Max", "Min 33%", "Theory", "Prac/Prj", "Total", "In Words", "Grade/Rem")
        for (i in headersTop.indices) {
            val midX = (xCols[i] + xCols[i + 1]) / 2f
            canvas.drawText(headersTop[i], midX, y + 10.5f, centerBold)
            canvas.drawText(headersBot[i], midX, y + 20.5f, centerBold)
        }
        y += headerH

        val rowH = 21f
        val displaySubjects = card.subjects.take(8)
        displaySubjects.forEachIndexed { idx, sub ->
            if (idx % 2 == 1) {
                fillPaint.color = SOFT_BG
                canvas.drawRect(xCols.first(), y, xCols.last(), y + rowH, fillPaint)
            }
            canvas.drawRect(xCols.first(), y, xCols.last(), y + rowH, linePaint)
            for (c in 1 until xCols.size - 1) {
                canvas.drawLine(xCols[c], y, xCols[c], y + rowH, linePaint)
            }

            centerNormal.color = DARK_INK
            centerNormal.textSize = 7.5f
            leftNormal.color = DARK_INK
            leftNormal.textSize = 7.5f

            val cyText = y + 13.5f
            canvas.drawText(sub.subjectCode.take(6), (xCols[0] + xCols[1]) / 2f, cyText, centerNormal)
            val subLabel = buildString {
                append(sub.subjectName.take(26))
                if (sub.isAdditional) append(" (Addl)")
            }
            canvas.drawText(subLabel, xCols[1] + 4f, cyText, leftNormal)
            val splitMaxText = if (sub.practicalMax > 0.0) "${sub.theoryMax.toInt()}/${sub.practicalMax.toInt()}" else "${sub.totalMax.toInt()}/-"
            canvas.drawText(splitMaxText, (xCols[2] + xCols[3]) / 2f, cyText, centerNormal)
            canvas.drawText(MpbseResultCalculationEngine.formatMarkNumber(sub.totalMax), (xCols[3] + xCols[4]) / 2f, cyText, centerNormal)
            canvas.drawText(MpbseResultCalculationEngine.formatMarkNumber(sub.minPassing), (xCols[4] + xCols[5]) / 2f, cyText, centerNormal)

            if (sub.absent) {
                centerBold.color = RED_INK
                centerBold.textSize = 7.5f
                canvas.drawText("AB", (xCols[5] + xCols[6]) / 2f, cyText, centerBold)
                canvas.drawText("AB", (xCols[6] + xCols[7]) / 2f, cyText, centerBold)
                canvas.drawText("AB", (xCols[7] + xCols[8]) / 2f, cyText, centerBold)
            } else {
                canvas.drawText(MpbseResultCalculationEngine.formatMarkNumber(sub.theoryObtained), (xCols[5] + xCols[6]) / 2f, cyText, centerNormal)
                val prText = if (sub.practicalMax > 0.0) MpbseResultCalculationEngine.formatMarkNumber(sub.practicalObtained) else "-"
                canvas.drawText(prText, (xCols[6] + xCols[7]) / 2f, cyText, centerNormal)
                centerBold.color = if (sub.passed) DARK_INK else RED_INK
                centerBold.textSize = 8.0f
                val totDisp = MpbseResultCalculationEngine.formatMarkNumber(sub.finalTotalObtained) +
                    if (sub.graceApplied > 0.0) "*" else ""
                canvas.drawText(totDisp, (xCols[7] + xCols[8]) / 2f, cyText, centerBold)
            }

            leftNormal.textSize = 6.8f
            canvas.drawText(sub.totalInWordsEn.take(20), xCols[8] + 3f, cyText, leftNormal)

            centerBold.textSize = 7.2f
            centerBold.color = when {
                sub.remarkBadge == "DIST" -> GREEN_INK
                sub.remarkBadge == "SUPP" || sub.remarkBadge == "AB" -> RED_INK
                sub.remarkBadge == "*" -> GOLD
                else -> NAVY
            }
            val gradeRem = "${sub.grade} (${sub.remarkBadge})"
            canvas.drawText(gradeRem, (xCols[9] + xCols[10]) / 2f, cyText, centerBold)
            y += rowH
        }

        // Grand Total Row
        fillPaint.color = HEADER_TINT
        canvas.drawRect(xCols.first(), y, xCols.last(), y + 22f, fillPaint)
        canvas.drawRect(xCols.first(), y, xCols.last(), y + 22f, borderNavy)
        leftBold.color = NAVY
        leftBold.textSize = 8.2f
        val grandLabel = if (card.bestOfFiveApplied) {
            "महायोग (GRAND TOTAL – Best of 5 Subjects)"
        } else {
            "महायोग (GRAND TOTAL – ${card.countedSubjectsCount} Subjects)"
        }
        canvas.drawText(grandLabel, xCols[0] + 6f, y + 14f, leftBold)
        centerBold.color = NAVY
        centerBold.textSize = 8.5f
        canvas.drawText(MpbseResultCalculationEngine.formatMarkNumber(card.grandMax), (xCols[3] + xCols[4]) / 2f, y + 14f, centerBold)
        canvas.drawText(MpbseResultCalculationEngine.formatMarkNumber(card.grandObtained), (xCols[7] + xCols[8]) / 2f, y + 14f, centerBold)
        leftBold.textSize = 7.2f
        canvas.drawText(
            MpbseResultCalculationEngine.numberToEnglishWords(card.grandObtained.toInt()).take(22),
            xCols[8] + 3f,
            y + 14f,
            leftBold
        )
        canvas.drawText("${String.format(Locale.US, "%.1f", card.percentage)}% (${card.overallGrade})", (xCols[9] + xCols[10]) / 2f, y + 14f, centerBold)
        y += 28f

        // --- 4. EXAM-WISE SUMMARY & RESULT STATUS BOX ---
        val hasMultiTerm = card.subjects.any { it.quarterlyObtained != null || it.halfYearlyObtained != null || it.preBoardObtained != null }
        if (hasMultiTerm) {
            fillPaint.color = SOFT_BG
            canvas.drawRoundRect(RectF(32f, y, A4_WIDTH - 32f, y + 22f), 3f, 3f, fillPaint)
            canvas.drawRoundRect(RectF(32f, y, A4_WIDTH - 32f, y + 22f), 3f, 3f, linePaint)
            val qTot = card.subjects.sumOf { it.quarterlyObtained ?: 0.0 }
            val hyTot = card.subjects.sumOf { it.halfYearlyObtained ?: 0.0 }
            val pbTot = card.subjects.sumOf { it.preBoardObtained ?: 0.0 }
            val anTot = card.subjects.sumOf { it.annualObtained ?: 0.0 }
            leftBold.color = DARK_INK
            leftBold.textSize = 7.5f
            canvas.drawText(
                "परीक्षावार सारांश (Term Summary):  त्रैमासिक (Q): ${MpbseResultCalculationEngine.formatMarkNumber(qTot)}   |   अर्धवार्षिक (HY): ${MpbseResultCalculationEngine.formatMarkNumber(hyTot)}   |   प्री-बोर्ड (PB): ${MpbseResultCalculationEngine.formatMarkNumber(pbTot)}   |   वार्षिक (Annual): ${MpbseResultCalculationEngine.formatMarkNumber(anTot)}",
                38f,
                y + 14f,
                leftBold
            )
            y += 27f
        }

        // Result Banner Box (Percentage, Division, Rank, Final Result)
        val resBoxH = 44f
        fillPaint.color = Color.WHITE
        canvas.drawRoundRect(RectF(32f, y, A4_WIDTH - 32f, y + resBoxH), 4f, 4f, fillPaint)
        canvas.drawRoundRect(RectF(32f, y, A4_WIDTH - 32f, y + resBoxH), 4f, 4f, borderGold)
        leftBold.textSize = 8.5f
        leftBold.color = DARK_INK
        canvas.drawText("प्रतिशत (Percentage): ${String.format(Locale.US, "%.1f", card.percentage)}%", 42f, y + 16f, leftBold)
        canvas.drawText("श्रेणी (Division): ${card.divisionHi} (${card.divisionEn})", 200f, y + 16f, leftBold)
        val rankStr = if (card.classRank > 0) "#${card.classRank}" else "-"
        canvas.drawText("कक्षा स्थान (Rank): $rankStr", 445f, y + 16f, leftBold)

        leftBold.color = when (card.resultStatus) {
            "PASS", "PROMOTED" -> GREEN_INK
            "SUPPLEMENTARY" -> GOLD
            else -> RED_INK
        }
        leftBold.textSize = 9.5f
        canvas.drawText("अंतिम परिणाम (FINAL RESULT): ${card.resultStatusHi}", 42f, y + 34f, leftBold)

        if (card.totalGraceUsed > 0.0 || card.bestOfFiveApplied) {
            leftNormal.color = MUTED_INK
            leftNormal.textSize = 7.2f
            val footNote = buildString {
                if (card.totalGraceUsed > 0.0) append("* कृपांक (Grace Marks Applied): ${MpbseResultCalculationEngine.formatMarkNumber(card.totalGraceUsed)}  ")
                if (card.bestOfFiveApplied) append("• Best-of-5 MPBSE नियम लागू")
            }
            canvas.drawText(footNote, 280f, y + 34f, leftNormal)
        }
        y += resBoxH + 10f

        // --- 5. CO-SCHOLASTIC, CCLE, UMANG & AUTO-FETCHED ATTENDANCE SECTION ---
        leftBold.textSize = 9.2f
        leftBold.color = NAVY
        canvas.drawText("भाग–ब : सह-शैक्षिक, CCLE, उमंग व उपस्थिति विवरण (CO-SCHOLASTIC, CCLE, UMANG & ATTENDANCE)", 32f, y + 9f, leftBold)
        y += 14f

        val coBoxH = 82f
        fillPaint.color = SOFT_BG
        canvas.drawRoundRect(RectF(32f, y, A4_WIDTH - 32f, y + coBoxH), 4f, 4f, fillPaint)
        canvas.drawRoundRect(RectF(32f, y, A4_WIDTH - 32f, y + coBoxH), 4f, 4f, linePaint)

        val co = card.coScholastic
        leftBold.textSize = 8.0f
        leftBold.color = DARK_INK
        leftNormal.textSize = 8.0f
        leftNormal.color = DARK_INK

        var cy = y + 16f
        drawLabelValue(canvas, "CCLE ग्रेड (बालसभा):", co?.ccleGrade?.ifBlank { "A" } ?: "A", 42f, cy, 118f, leftBold, leftNormal)
        drawLabelValue(canvas, "उमंग जीवन कौशल ग्रेड:", co?.umangGrade?.ifBlank { "A" } ?: "A", 296f, cy, 128f, leftBold, leftNormal)
        cy += 15f
        drawLabelValue(canvas, "खेलकूद एवं योग (Sports):", co?.sportsYogaGrade?.ifBlank { "A" } ?: "A", 42f, cy, 118f, leftBold, leftNormal)
        drawLabelValue(canvas, "अनुशासन एवं स्वच्छता:", co?.disciplineCleanlinessGrade?.ifBlank { "A" } ?: "A", 296f, cy, 128f, leftBold, leftNormal)
        cy += 15f
        val houseLabel = co?.houseName?.ifBlank { card.streamAssignment?.houseName.orEmpty() }.orEmpty().ifBlank { "शिवाजी सदन" }
        drawLabelValue(canvas, "सदन / House:", "$houseLabel (${co?.housePoints ?: 0} pts)", 42f, cy, 118f, leftBold, leftNormal)
        drawLabelValue(canvas, "NCC/NSS/स्काउट/इको:", co?.nccNssScoutClub?.ifBlank { "Eco Club" } ?: "Eco Club", 296f, cy, 128f, leftBold, leftNormal)
        cy += 15f
        drawLabelValue(canvas, "करियर मार्गदर्शन (पंख):", co?.careerGuidanceStatus?.ifBlank { "Participated" }?.take(22) ?: "Participated", 42f, cy, 118f, leftBold, leftNormal)
        drawLabelValue(canvas, "उपस्थिति (Attendance):", card.attendance.displayRatio, 296f, cy, 128f, leftBold, leftNormal)
        cy += 14f
        leftNormal.textSize = 7.4f
        leftNormal.color = MUTED_INK
        val ptmNote = co?.ptmRemarks?.ifBlank { "अभिभावक-शिक्षक बैठक (PTM) सहभागिता: ${co.ptmAttendanceCount} बैठकें" }
            ?: "अभिभावक-शिक्षक बैठक (PTM) सहभागिता नियमित"
        canvas.drawText("विशेष टिप्पणी / PTM Remarks: ${ptmNote.take(88)}", 42f, cy, leftNormal)

        // --- 6. OFFICIAL FOOTER, SIGNATURES & VERIFICATION QR CODE ---
        val footerTop = A4_HEIGHT - 120f
        canvas.drawLine(32f, footerTop, A4_WIDTH - 32f, footerTop, linePaint)

        // Verification QR Code on far right
        val qrSize = 72
        val qrPayload = "SVBP-SHAJAPUR|${policy.academicSession}|CLS:${stu.className}-${stu.section}|ROLL:${stu.rollNo}|NAME:${stu.name}|ID:${stu.samagraId.ifBlank { stu.scholarNo }}|PCT:${String.format(Locale.US, "%.1f", card.percentage)}%|RES:${card.resultStatus}|UDISE:${policy.udiseCode}"
        val qrBitmap = createQrBitmap(qrPayload, qrSize)
        if (qrBitmap != null) {
            val qrLeft = A4_WIDTH - 108f
            val qrTop = footerTop + 8f
            canvas.drawBitmap(qrBitmap, qrLeft, qrTop, null)
            centerNormal.textSize = 6.4f
            centerNormal.color = MUTED_INK
            canvas.drawText("Scan to Verify", qrLeft + qrSize / 2f, qrTop + qrSize + 8f, centerNormal)
        }

        val todayStr = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
        leftNormal.textSize = 7.8f
        leftNormal.color = DARK_INK
        val approvalTag = if (card.approvalStatus == "APPROVED" || card.approvalStatus == "PUBLISHED") {
            "  |  अनुमोदित (Approved by ${card.approvedByName.ifBlank { "Principal" }})"
        } else ""
        canvas.drawText("जारी दिनांक (Date of Issue): $todayStr$approvalTag", 36f, footerTop + 16f, leftNormal)

        // 3 Signature Blocks
        val sigLineY = footerTop + 68f
        val sigX1 = 92f
        val sigX2 = 242f
        val sigX3 = 396f
        canvas.drawLine(40f, sigLineY, 146f, sigLineY, linePaint)
        canvas.drawLine(188f, sigLineY, 298f, sigLineY, linePaint)
        canvas.drawLine(340f, sigLineY, 452f, sigLineY, linePaint)

        centerBold.textSize = 7.8f
        centerBold.color = DARK_INK
        canvas.drawText("कक्षा शिक्षक", sigX1, sigLineY + 11f, centerBold)
        canvas.drawText("परीक्षा प्रभारी", sigX2, sigLineY + 11f, centerBold)
        canvas.drawText("प्राचार्य हस्ताक्षर व सील", sigX3, sigLineY + 11f, centerBold)

        centerNormal.textSize = 6.8f
        centerNormal.color = MUTED_INK
        canvas.drawText("Class Teacher", sigX1, sigLineY + 21f, centerNormal)
        canvas.drawText("Exam In-charge", sigX2, sigLineY + 21f, centerNormal)
        canvas.drawText("Principal Signature & Seal", sigX3, sigLineY + 21f, centerNormal)

        DocumentVerificationHelper.drawCanvasWatermarkFooter(
            canvas = canvas,
            pageWidth = A4_WIDTH.toFloat(),
            baselineY = A4_HEIGHT - 12f,
            documentType = "MPBSE Marksheet (${stu.className}-${stu.section} • ${stu.rollNo})",
            audit = ExportAuditContext(
                documentScope = "Marksheet|${stu.id}|${policy.academicSession}",
                academicSession = policy.academicSession
            )
        )
    }

    private fun drawLabelValue(
        canvas: Canvas,
        label: String,
        value: String,
        x: Float,
        y: Float,
        labelWidth: Float,
        labelPaint: Paint,
        valuePaint: Paint
    ) {
        canvas.drawText(label, x, y, labelPaint)
        canvas.drawText(value, x + labelWidth, y, valuePaint)
    }

    private fun drawStudentPhotoBox(
        canvas: Canvas,
        photoBase64: String,
        studentName: String,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ) {
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val dst = RectF(left, top, right, bottom)
        canvas.drawRect(dst, bgPaint)

        val decoded = decodeStudentPhoto(photoBase64)
        if (decoded != null) {
            val srcSize = minOf(decoded.width, decoded.height)
            val srcLeft = (decoded.width - srcSize) / 2
            val srcTop = (decoded.height - srcSize) / 2
            val srcRect = Rect(srcLeft, srcTop, srcLeft + srcSize, srcTop + srcSize)
            canvas.drawBitmap(decoded, srcRect, RectF(left + 2f, top + 2f, right - 2f, bottom - 2f), null)
        } else {
            val initials = studentName.trim().split(" ").filter { it.isNotBlank() }.take(2)
                .joinToString("") { it.first().uppercase() }.ifBlank { "SV" }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY
                textSize = 18f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(initials, (left + right) / 2f, (top + bottom) / 2f + 6f, textPaint)
        }
        canvas.drawRect(dst, framePaint)
    }

    private fun decodeStudentPhoto(rawBase64: String): Bitmap? {
        if (rawBase64.isBlank()) return null
        return runCatching {
            val clean = rawBase64.substringAfter("base64,", rawBase64).trim()
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun createQrBitmap(content: String, sizePx: Int): Bitmap? = runCatching {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
            }
        }
        bmp
    }.getOrNull()

    /**
     * Generates Official Monthly/Annual UMANG & CCLE Activity Report CSV for Sankul / DEO submission.
     */
    fun exportUmangCcleReportCsv(
        context: Context,
        sessions: List<CcleUmangSessionRecord>,
        policy: MpbseExamPolicyConfig,
        programFilter: String = "ALL"
    ): Result<File> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val outFile = File(exportDir, "SVBP_${programFilter}_Sankul_DEO_Report_$stamp.csv")
        val filtered = if (programFilter == "ALL") sessions else sessions.filter { it.programType.equals(programFilter, ignoreCase = true) }

        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for clean Devanagari display in Excel
        sb.appendLine("School,\"$SCHOOL_FULL_NAME_HI (SVBP SANDIPANI HSS SHAJAPUR)\"")
        sb.appendLine("UDISE,${policy.udiseCode},Session,${policy.academicSession},Sankul,\"${policy.sankulName}\"")
        sb.appendLine("Date,Program,Class-Section,Category / UMANG Module Topic,Activity Title,House,House Points,Nodal Teacher / Ambassador,Participants,Remarks")
        filtered.forEach { s ->
            fun esc(v: String) = "\"${v.replace("\"", "\"\"")}\""
            sb.appendLine(
                listOf(
                    esc(s.sessionDateIso),
                    esc(s.programType),
                    esc("${s.className}-${s.section}"),
                    esc(s.categoryOrTopic),
                    esc(s.activityTitle),
                    esc(s.houseName),
                    s.housePointsAwarded.toString(),
                    esc(s.nodalTeacherName),
                    s.participantCount.toString(),
                    esc(s.remarks)
                ).joinToString(",")
            )
        }
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        outFile
    }

    /**
     * Generates printable A4 Portrait PDF Report for UMANG & CCLE Sessions (Sankul / DEO format).
     */
    fun generateUmangCcleSankulReportPdf(
        context: Context,
        sessions: List<CcleUmangSessionRecord>,
        policy: MpbseExamPolicyConfig,
        titleHi: String = "उमंग एवं CCLE गतिविधि संकुल / DEO प्रतिवेदन"
    ): Result<File> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val outFile = File(exportDir, "SVBP_UMANG_CCLE_Sankul_Report_$stamp.pdf")

        val pdf = PdfDocument()
        try {
            val chunks = sessions.ifEmpty { emptyList() }.chunked(24).ifEmpty { listOf(emptyList()) }
            chunks.forEachIndexed { pageIdx, rows ->
                val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageIdx + 1).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = NAVY
                    textAlign = Paint.Align.CENTER
                    textSize = 12f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = DARK_INK
                    textAlign = Paint.Align.CENTER
                    textSize = 8.5f
                }
                val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = DARK_INK
                    textSize = 7.5f
                }
                val boldCell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 7.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val fill = Paint().apply { style = Paint.Style.FILL }
                val stroke = Paint().apply {
                    color = 0xFFCBD5E1.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 0.7f
                }

                canvas.drawText(SCHOOL_FULL_NAME_HI, A4_WIDTH / 2f, 36f, titlePaint)
                canvas.drawText("$titleHi  •  सत्र ${policy.academicSession}  •  UDISE: ${policy.udiseCode}", A4_WIDTH / 2f, 52f, subPaint)

                var y = 68f
                val cols = floatArrayOf(28f, 84f, 134f, 192f, 326f, 434f, 514f, 567f)
                fill.color = NAVY
                canvas.drawRect(cols.first(), y, cols.last(), y + 20f, fill)
                val hdrs = listOf("दिनांक", "कार्यक्रम", "कक्षा", "विषय / मॉड्यूल", "गतिविधि शीर्षक", "नोडल शिक्षक", "प्रतिभागी")
                hdrs.forEachIndexed { i, h ->
                    canvas.drawText(h, cols[i] + 4f, y + 13f, boldCell)
                }
                y += 20f

                rows.forEachIndexed { idx, s ->
                    if (idx % 2 == 1) {
                        fill.color = SOFT_BG
                        canvas.drawRect(cols.first(), y, cols.last(), y + 24f, fill)
                    }
                    canvas.drawRect(cols.first(), y, cols.last(), y + 24f, stroke)
                    canvas.drawText(s.sessionDateIso.take(10), cols[0] + 3f, y + 14f, cellPaint)
                    canvas.drawText(s.programType.take(8), cols[1] + 3f, y + 14f, cellPaint)
                    canvas.drawText("${s.className}-${s.section}".take(10), cols[2] + 3f, y + 14f, cellPaint)
                    canvas.drawText(s.categoryOrTopic.take(26), cols[3] + 3f, y + 14f, cellPaint)
                    canvas.drawText(s.activityTitle.take(22), cols[4] + 3f, y + 14f, cellPaint)
                    canvas.drawText(s.nodalTeacherName.take(16), cols[5] + 3f, y + 14f, cellPaint)
                    canvas.drawText(s.participantCount.toString(), cols[6] + 10f, y + 14f, cellPaint)
                    y += 24f
                }

                canvas.drawText(
                    "कुल सत्र (Total Sessions): ${sessions.size}  |  पृष्ठ ${pageIdx + 1}/${chunks.size}",
                    32f,
                    A4_HEIGHT - 28f,
                    cellPaint
                )
                DocumentVerificationHelper.drawCanvasWatermarkFooter(
                    canvas = canvas,
                    pageWidth = A4_WIDTH.toFloat(),
                    baselineY = A4_HEIGHT - 12f,
                    documentType = "UMANG/CCLE Sankul Report",
                    audit = ExportAuditContext(
                        documentScope = "UMANG_CCLE|${policy.academicSession}",
                        academicSession = policy.academicSession
                    )
                )
                pdf.finishPage(page)
            }
            FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        } finally {
            pdf.close()
        }
        outFile
    }

    fun shareGeneratedFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
