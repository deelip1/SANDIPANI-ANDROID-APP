package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.model.AdmitCardPrintLayout
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.SCHOOL_ADDRESS_HI
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.TermExamSchedule
import com.example.data.model.TimetablePageOrientation
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure-white, ink-friendly A4 PDF & CSV Exporter for:
 * 1. Official Notice-Board Examination Time Table (A4 Portrait & A4 Landscape)
 * 2. Room-wise Seating Chart & Invigilator Attendance Sheet (उपस्थिति पत्रक)
 * 3. Personalized Student Admit Cards (प्रवेश पत्र) in both 2-per-A4 (with dashed cut line)
 *    and 1-Full-Page-A4 modes, with student portrait photo and ZXing verification QR code.
 */
object ExamTimetableAndAdmitCardPdfGenerator {

    private const val A4_PORTRAIT_W = 595
    private const val A4_PORTRAIT_H = 842
    private const val A4_LANDSCAPE_W = 842
    private const val A4_LANDSCAPE_H = 595

    private const val NAVY = 0xFF1E3A8A.toInt()
    private const val GOLD = 0xFFB45309.toInt()
    private const val DARK_INK = 0xFF0F172A.toInt()
    private const val MUTED_INK = 0xFF475569.toInt()
    private const val LINE_GRAY = 0xFFCBD5E1.toInt()
    private const val HEADER_TINT = 0xFFEFF6FF.toInt()
    private const val SOFT_BG = 0xFFF8FAFC.toInt()
    private const val BADGE_BG = 0xFF1E3A8A.toInt()
    private const val WARN_RED = 0xFFB91C1C.toInt()

    // =========================================================================
    // 1. NOTICE-BOARD EXAMINATION TIME TABLE PDF (PORTRAIT & LANDSCAPE)
    // =========================================================================

    fun generateNoticeBoardTimetablePdf(
        context: Context,
        rows: List<ExamTimetableAndAdmitCardEngine.NoticeBoardRow>,
        termType: ExamTermType,
        mpbsePolicy: MpbseExamPolicyConfig,
        orientation: TimetablePageOrientation,
        filterSubtitle: String = "",
        fileNamePrefix: String = "Exam_TimeTable"
    ): Result<File> = runCatching {
        require(rows.isNotEmpty()) { "समय-सारिणी में कोई परीक्षा तिथि उपलब्ध नहीं है।" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val orientTag = if (orientation == TimetablePageOrientation.LANDSCAPE) "Landscape" else "Portrait"
        val safePrefix = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
        val outFile = File(exportDir, "${safePrefix}_${orientTag}_$stamp.pdf")

        val pageW = if (orientation == TimetablePageOrientation.LANDSCAPE) A4_LANDSCAPE_W else A4_PORTRAIT_W
        val pageH = if (orientation == TimetablePageOrientation.LANDSCAPE) A4_LANDSCAPE_H else A4_PORTRAIT_H

        val pdf = PdfDocument()
        try {
            val marginX = 24f
            val tableW = pageW - marginX * 2f
            val colDateW = tableW * 0.13f
            val colDayW = tableW * 0.15f
            val colShiftW = tableW * 0.19f
            val colSubW = tableW - colDateW - colDayW - colShiftW

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = DARK_INK
                textSize = if (orientation == TimetablePageOrientation.LANDSCAPE) 8.5f else 8f
            }
            val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = DARK_INK
                textSize = textPaint.textSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = LINE_GRAY
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

            var pageNum = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            var canvas = page.canvas
            var y = drawTimetableHeader(canvas, pageW, pageH, termType, mpbsePolicy, filterSubtitle)
            y = drawTimetableTableHeader(canvas, marginX, y, colDateW, colDayW, colShiftW, colSubW, fillPaint, borderPaint, boldPaint)

            val footerReserve = 66f
            rows.forEachIndexed { idx, row ->
                val wrappedSubjects = mutableListOf<String>()
                row.classSubjectSummaries.forEach { cell ->
                    wrappedSubjects += wrapText(cell.displayLabel, textPaint, colSubW - 10f)
                }
                val lineHeight = 11.5f
                val rowH = maxOf(26f, wrappedSubjects.size * lineHeight + 8f)

                if (y + rowH > pageH - footerReserve) {
                    drawTimetableFooter(canvas, pageW, pageH, pageNum)
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                    canvas = page.canvas
                    y = drawTimetableHeader(canvas, pageW, pageH, termType, mpbsePolicy, filterSubtitle)
                    y = drawTimetableTableHeader(canvas, marginX, y, colDateW, colDayW, colShiftW, colSubW, fillPaint, borderPaint, boldPaint)
                }

                if (idx % 2 == 1) {
                    fillPaint.color = SOFT_BG
                    canvas.drawRect(marginX, y, marginX + tableW, y + rowH, fillPaint)
                }

                // Draw row cell borders
                var x = marginX
                listOf(colDateW, colDayW, colShiftW, colSubW).forEach { w ->
                    canvas.drawRect(x, y, x + w, y + rowH, borderPaint)
                    x += w
                }

                // Date
                boldPaint.color = NAVY
                canvas.drawText(row.dateDisplay, marginX + 5f, y + 14f, boldPaint)
                boldPaint.color = DARK_INK

                // Day
                val dayLines = wrapText(row.dayBilingual, textPaint, colDayW - 8f)
                dayLines.take(2).forEachIndexed { i, ln ->
                    canvas.drawText(ln, marginX + colDateW + 5f, y + 13f + i * 10.5f, textPaint)
                }

                // Shift & Time
                val shiftStartX = marginX + colDateW + colDayW + 5f
                canvas.drawText(ellipsize(row.shiftLabel, boldPaint, colShiftW - 8f), shiftStartX, y + 12f, boldPaint)
                canvas.drawText(row.timeWindow, shiftStartX, y + 22.5f, textPaint)
                if (row.reportingTime.isNotBlank() && rowH >= 32f) {
                    val muted = Paint(textPaint).apply { color = MUTED_INK; textSize = 7f }
                    canvas.drawText("रिपोर्टिंग: ${row.reportingTime}", shiftStartX, y + 31.5f, muted)
                }

                // Subjects
                val subStartX = marginX + colDateW + colDayW + colShiftW + 5f
                wrappedSubjects.forEachIndexed { i, ln ->
                    canvas.drawText(ln, subStartX, y + 12f + i * lineHeight, textPaint)
                }
                y += rowH
            }

            drawTimetableFooter(canvas, pageW, pageH, pageNum)
            pdf.finishPage(page)

            FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        } finally {
            pdf.close()
        }
        outFile
    }

    private fun drawTimetableHeader(
        canvas: Canvas,
        pageW: Int,
        pageH: Int,
        termType: ExamTermType,
        policy: MpbseExamPolicyConfig,
        filterSubtitle: String
    ): Float {
        canvas.drawColor(Color.WHITE)
        val outerNavy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY; style = Paint.Style.STROKE; strokeWidth = 1.6f }
        val innerGold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; style = Paint.Style.STROKE; strokeWidth = 0.7f }
        canvas.drawRect(14f, 14f, pageW - 14f, pageH - 14f, outerNavy)
        canvas.drawRect(17f, 17f, pageW - 17f, pageH - 17f, innerGold)

        val cx = pageW / 2f
        val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val centerNormal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = MUTED_INK
            textSize = 8f
        }

        var y = 34f
        centerBold.textSize = 9.5f
        centerBold.color = GOLD
        canvas.drawText("स्कूल शिक्षा विभाग, मध्यप्रदेश शासन  |  SCHOOL EDUCATION DEPARTMENT, GOVT. OF M.P.", cx, y, centerBold)

        y += 15f
        centerBold.textSize = 13f
        centerBold.color = NAVY
        canvas.drawText("SVBP SANDIPANI HSS SHAJAPUR – परीक्षा समय-सारिणी (EXAMINATION TIME TABLE)", cx, y, centerBold)

        y += 12f
        canvas.drawText("$SCHOOL_FULL_NAME_HI  •  UDISE: ${policy.udiseCode}  •  School Code: ${policy.schoolCode}", cx, y, centerNormal)

        y += 14f
        val badgeW = minOf(pageW - 90f, 440f)
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = HEADER_TINT; style = Paint.Style.FILL }
        val badgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY; style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val badgeRect = RectF(cx - badgeW / 2f, y - 10f, cx + badgeW / 2f, y + 6f)
        canvas.drawRoundRect(badgeRect, 4f, 4f, badgeFill)
        canvas.drawRoundRect(badgeRect, 4f, 4f, badgeStroke)

        centerBold.textSize = 9f
        centerBold.color = NAVY
        val badgeText = buildString {
            append(termType.bilingualLabel)
            append("  |  सत्र (Session): ").append(policy.academicSession)
            if (filterSubtitle.isNotBlank()) append("  |  ").append(filterSubtitle)
        }
        canvas.drawText(ellipsize(badgeText, centerBold, badgeW - 16f), cx, y + 1f, centerBold)

        return y + 14f
    }

    private fun drawTimetableTableHeader(
        canvas: Canvas,
        marginX: Float,
        y: Float,
        colDateW: Float,
        colDayW: Float,
        colShiftW: Float,
        colSubW: Float,
        fillPaint: Paint,
        borderPaint: Paint,
        boldPaint: Paint
    ): Float {
        val headerH = 22f
        fillPaint.color = NAVY
        canvas.drawRect(marginX, y, marginX + colDateW + colDayW + colShiftW + colSubW, y + headerH, fillPaint)

        val whiteBold = Paint(boldPaint).apply { color = Color.WHITE; textSize = 8.5f }
        var x = marginX
        val headers = listOf(
            "दिनांक (Date)" to colDateW,
            "दिन (Day)" to colDayW,
            "पाली एवं समय (Shift & Time)" to colShiftW,
            "कक्षा / संकाय एवं विषय (Class / Stream • Subject Code & Name)" to colSubW
        )
        headers.forEach { (label, w) ->
            canvas.drawRect(x, y, x + w, y + headerH, borderPaint)
            canvas.drawText(ellipsize(label, whiteBold, w - 8f), x + 5f, y + 14f, whiteBold)
            x += w
        }
        return y + headerH
    }

    private fun drawTimetableFooter(canvas: Canvas, pageW: Int, pageH: Int, pageNum: Int) {
        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; strokeWidth = 0.7f }
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_INK
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MUTED_INK; textSize = 7f; textAlign = Paint.Align.CENTER }
        val sigY = pageH - 36f
        canvas.drawLine(40f, sigY, 175f, sigY, lineP)
        canvas.drawText("परीक्षा प्रभारी (Exam In-charge)", 107.5f, sigY + 11f, txt)

        canvas.drawLine(pageW - 195f, sigY, pageW - 40f, sigY, lineP)
        canvas.drawText("प्राचार्य हस्ताक्षर एवं मुहर (Principal)", pageW - 117.5f, sigY + 11f, txt)

        canvas.drawText("पृष्ठ $pageNum  •  SVBP SANDIPANI HSS SHAJAPUR • सूचना पटल प्रति (Notice Board Copy)", pageW / 2f, pageH - 18f, muted)
        DocumentVerificationHelper.drawCanvasWatermarkFooter(
            canvas = canvas,
            pageWidth = pageW.toFloat(),
            baselineY = pageH - 7f,
            scale = 0.85f,
            documentType = "Exam Timetable / Duty Plan (P$pageNum)",
            audit = ExportAuditContext(documentScope = "ExamTimetable|Page_$pageNum")
        )
    }

    // =========================================================================
    // 2. ROOM-WISE SEATING CHART & INVIGILATOR ATTENDANCE SHEET PDF
    // =========================================================================

    fun generateRoomSeatingAttendancePdf(
        context: Context,
        roomSheets: List<ExamTimetableAndAdmitCardEngine.RoomSeatingSheet>,
        mpbsePolicy: MpbseExamPolicyConfig,
        fileNamePrefix: String = "Exam_Seating_Chart"
    ): Result<File> = runCatching {
        require(roomSheets.isNotEmpty()) { "कोई कक्ष बैठक व्यवस्था (Room Seating) उपलब्ध नहीं है।" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safePrefix = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
        val outFile = File(exportDir, "${safePrefix}_$stamp.pdf")

        val pdf = PdfDocument()
        try {
            var pageNum = 1
            val rowsPerPage = 28
            roomSheets.forEach { sheet ->
                val chunks = sheet.rows.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }
                chunks.forEachIndexed { chunkIdx, chunkRows ->
                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_PORTRAIT_W, A4_PORTRAIT_H, pageNum++).create())
                    drawRoomSeatingPage(page.canvas, sheet, chunkRows, chunkIdx + 1, chunks.size, mpbsePolicy)
                    pdf.finishPage(page)
                }
            }
            FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        } finally {
            pdf.close()
        }
        outFile
    }

    private fun drawRoomSeatingPage(
        canvas: Canvas,
        sheet: ExamTimetableAndAdmitCardEngine.RoomSeatingSheet,
        rows: List<ExamTimetableAndAdmitCardEngine.RoomSeatingRow>,
        partIndex: Int,
        partCount: Int,
        policy: MpbseExamPolicyConfig
    ) {
        canvas.drawColor(Color.WHITE)
        val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY; style = Paint.Style.STROKE; strokeWidth = 1.5f }
        canvas.drawRect(16f, 16f, A4_PORTRAIT_W - 16f, A4_PORTRAIT_H - 16f, outer)

        val cx = A4_PORTRAIT_W / 2f
        val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val leftNormal = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; textSize = 8f }
        val leftBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; textSize = 8f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LINE_GRAY; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        var y = 36f
        centerBold.textSize = 9f; centerBold.color = GOLD
        canvas.drawText("स्कूल शिक्षा विभाग, मध्यप्रदेश शासन  |  SVBP SANDIPANI HSS SHAJAPUR", cx, y, centerBold)
        y += 15f
        centerBold.textSize = 12f; centerBold.color = NAVY
        canvas.drawText("कक्ष-वार बैठक व्यवस्था एवं उपस्थिति पत्रक (SEATING CHART & ATTENDANCE SHEET)", cx, y, centerBold)
        y += 14f
        centerBold.textSize = 9.5f; centerBold.color = DARK_INK
        val partTag = if (partCount > 1) " (भाग $partIndex/$partCount)" else ""
        canvas.drawText(
            "कक्ष क्रमांक: ${sheet.roomNo}$partTag  |  ${sheet.termType.hindiLabel}  |  सत्र: ${policy.academicSession}  |  कुल परीक्षार्थी: ${sheet.rows.size}",
            cx, y, centerBold
        )

        y += 14f
        val marginX = 24f
        val cols = listOf(
            "सीट" to 32f,
            "रोल नंबर" to 78f,
            "विद्यार्थी का नाम" to 132f,
            "पिता का नाम" to 105f,
            "कक्षा-संकाय" to 64f,
            "उत्तर-पुस्तिका क्र." to 68f,
            "हस्ताक्षर" to 68f
        )
        val totalW = cols.sumOf { it.second.toDouble() }.toFloat()

        // Header Row
        fill.color = NAVY
        canvas.drawRect(marginX, y, marginX + totalW, y + 20f, fill)
        val whiteBold = Paint(leftBold).apply { color = Color.WHITE; textSize = 7.5f }
        var x = marginX
        cols.forEach { (title, w) ->
            canvas.drawRect(x, y, x + w, y + 20f, border)
            canvas.drawText(ellipsize(title, whiteBold, w - 6f), x + 3f, y + 13f, whiteBold)
            x += w
        }
        y += 20f

        val rowH = 22f
        rows.forEachIndexed { idx, r ->
            if (idx % 2 == 1) {
                fill.color = SOFT_BG
                canvas.drawRect(marginX, y, marginX + totalW, y + rowH, fill)
            }
            val clsStream = if (r.streamTag.isNotBlank()) "${r.classSection} (${r.streamTag})" else r.classSection
            val vals = listOf(
                r.seatNo.toString(),
                r.examRollNo,
                r.studentName,
                r.fatherName.ifBlank { "-" },
                clsStream,
                "",
                if (!r.eligibilityStatus.isIssuable) "HOLD" else ""
            )
            x = marginX
            cols.forEachIndexed { cIdx, (_, w) ->
                canvas.drawRect(x, y, x + w, y + rowH, border)
                val p = if (cIdx == 1) leftBold else leftNormal
                if (cIdx == 6 && !r.eligibilityStatus.isIssuable) {
                    val holdP = Paint(leftBold).apply { color = WARN_RED; textSize = 7.5f }
                    canvas.drawText("HOLD (<75%)", x + 4f, y + 14f, holdP)
                } else {
                    canvas.drawText(ellipsize(vals[cIdx], p, w - 6f), x + 3f, y + 14f, p)
                }
                x += w
            }
            y += rowH
        }

        // Bottom Invigilator summary & signatures
        val footY = A4_PORTRAIT_H - 64f
        canvas.drawText("दिनांक: ____________   विषय: ______________________   कुल उपस्थित: _____   कुल अनुपस्थित: _____", marginX, footY, leftBold)
        val sigLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; strokeWidth = 0.7f }
        canvas.drawLine(36f, A4_PORTRAIT_H - 36f, 200f, A4_PORTRAIT_H - 36f, sigLine)
        canvas.drawText("पर्यवेक्षक के हस्ताक्षर (Invigilator Sign)", 52f, A4_PORTRAIT_H - 25f, leftBold)
        canvas.drawLine(A4_PORTRAIT_W - 210f, A4_PORTRAIT_H - 36f, A4_PORTRAIT_W - 36f, A4_PORTRAIT_H - 36f, sigLine)
        canvas.drawText("केन्द्राध्यक्ष / प्राचार्य (Principal Sign)", A4_PORTRAIT_W - 196f, A4_PORTRAIT_H - 25f, leftBold)
        DocumentVerificationHelper.drawCanvasWatermarkFooter(
            canvas = canvas,
            pageWidth = A4_PORTRAIT_W.toFloat(),
            baselineY = A4_PORTRAIT_H - 8f,
            scale = 0.85f,
            documentType = "Room Seating (${sheet.roomNo})",
            audit = ExportAuditContext(
                documentScope = "RoomSeating|${sheet.roomNo}|${sheet.termType.name}|P$partIndex",
                academicSession = policy.academicSession
            )
        )
    }

    // =========================================================================
    // 3. PERSONALIZED STUDENT ADMIT CARDS PDF (2-PER-A4 & 1-PER-A4)
    // =========================================================================

    fun generateAdmitCardsPdf(
        context: Context,
        cards: List<ExamTimetableAndAdmitCardEngine.PersonalizedAdmitCardData>,
        layout: AdmitCardPrintLayout,
        mpbsePolicy: MpbseExamPolicyConfig,
        admitPolicy: ExamAdmitCardPolicy,
        fileNamePrefix: String = "SVBP_AdmitCards"
    ): Result<File> = runCatching {
        require(cards.isNotEmpty()) { "प्रिंट करने हेतु कोई प्रवेश पत्र उपलब्ध नहीं है।" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val layoutTag = if (layout == AdmitCardPrintLayout.TWO_PER_A4) "2PerA4" else "FullA4"
        val safePrefix = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(38)
        val outFile = File(exportDir, "${safePrefix}_${layoutTag}_$stamp.pdf")

        val pdf = PdfDocument()
        try {
            if (layout == AdmitCardPrintLayout.TWO_PER_A4) {
                val pairs = cards.chunked(2)
                pairs.forEachIndexed { pageIdx, pair ->
                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_PORTRAIT_W, A4_PORTRAIT_H, pageIdx + 1).create())
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    // Top card slot: y = 14 .. 408
                    drawCompactHalfPageAdmitCard(
                        canvas = canvas,
                        topY = 14f,
                        cardHeight = 394f,
                        card = pair[0],
                        mpbsePolicy = mpbsePolicy,
                        admitPolicy = admitPolicy
                    )

                    // Dotted cutting line across middle of A4 page (y = 421)
                    val cutLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = MUTED_INK
                        style = Paint.Style.STROKE
                        strokeWidth = 0.8f
                        pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
                    }
                    canvas.drawLine(16f, 421f, A4_PORTRAIT_W - 16f, 421f, cutLinePaint)
                    val cutTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = MUTED_INK
                        textSize = 6.8f
                        textAlign = Paint.Align.CENTER
                    }
                    val whitePill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
                    canvas.drawRect(A4_PORTRAIT_W / 2f - 62f, 415f, A4_PORTRAIT_W / 2f + 62f, 427f, whitePill)
                    canvas.drawText("✂ काटने की रेखा / CUT HERE ✂", A4_PORTRAIT_W / 2f, 423.5f, cutTxt)

                    // Bottom card slot: y = 434 .. 828
                    if (pair.size > 1) {
                        drawCompactHalfPageAdmitCard(
                            canvas = canvas,
                            topY = 434f,
                            cardHeight = 394f,
                            card = pair[1],
                            mpbsePolicy = mpbsePolicy,
                            admitPolicy = admitPolicy
                        )
                    }
                    pdf.finishPage(page)
                }
            } else {
                cards.forEachIndexed { pageIdx, card ->
                    val page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_PORTRAIT_W, A4_PORTRAIT_H, pageIdx + 1).create())
                    drawFullPageAdmitCard(page.canvas, card, mpbsePolicy, admitPolicy)
                    pdf.finishPage(page)
                }
            }

            FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        } finally {
            pdf.close()
        }
        outFile
    }

    private fun drawCompactHalfPageAdmitCard(
        canvas: Canvas,
        topY: Float,
        cardHeight: Float,
        card: ExamTimetableAndAdmitCardEngine.PersonalizedAdmitCardData,
        mpbsePolicy: MpbseExamPolicyConfig,
        admitPolicy: ExamAdmitCardPolicy
    ) {
        val leftX = 16f
        val rightX = A4_PORTRAIT_W - 16f
        val bottomY = topY + cardHeight
        val cx = A4_PORTRAIT_W / 2f

        val outerNavy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY; style = Paint.Style.STROKE; strokeWidth = 1.4f }
        val innerGold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LINE_GRAY; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        canvas.drawRect(leftX, topY, rightX, bottomY, outerNavy)
        canvas.drawRect(leftX + 3f, topY + 3f, rightX - 3f, bottomY - 3f, innerGold)

        val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val leftBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_INK
            textSize = 7.4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val leftNorm = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; textSize = 7.3f }
        val mutedP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MUTED_INK; textSize = 6.5f }

        // Header
        var y = topY + 15f
        centerBold.textSize = 7.5f; centerBold.color = GOLD
        canvas.drawText("स्कूल शिक्षा विभाग, मध्यप्रदेश शासन  |  SCHOOL EDUCATION DEPARTMENT, GOVT. OF M.P.", cx, y, centerBold)
        y += 11f
        centerBold.textSize = 10.5f; centerBold.color = NAVY
        canvas.drawText("SVBP SANDIPANI HSS SHAJAPUR ($SCHOOL_FULL_NAME_HI)", cx, y, centerBold)
        y += 9.5f
        val subHdr = Paint(mutedP).apply { textAlign = Paint.Align.CENTER; textSize = 6.6f }
        canvas.drawText(
            "UDISE: ${mpbsePolicy.udiseCode}  |  School Code: ${mpbsePolicy.schoolCode}  |  सत्र: ${mpbsePolicy.academicSession}  |  ${card.termType.bilingualLabel}",
            cx, y, subHdr
        )

        // Title Badge
        y += 11f
        val badgeRect = RectF(cx - 105f, y - 8f, cx + 105f, y + 4.5f)
        fillPaint.color = BADGE_BG
        canvas.drawRoundRect(badgeRect, 3f, 3f, fillPaint)
        centerBold.textSize = 8f; centerBold.color = Color.WHITE
        canvas.drawText("प्रवेश पत्र  /  ADMIT CARD", cx, y + 1f, centerBold)

        // Student Profile Block (left) + Portrait Photo Box (top-right)
        val profileTop = y + 9f
        val photoW = 54f
        val photoH = 66f
        val photoLeft = rightX - 10f - photoW
        val photoRect = RectF(photoLeft, profileTop, photoLeft + photoW, profileTop + photoH)
        drawStudentPortraitPhoto(canvas, photoRect, card.student.photoBase64, card.student.photoThumbnailBase64, card.student.name)

        val infoLeft = leftX + 10f
        val infoW = photoLeft - infoLeft - 8f
        val halfInfoW = infoW / 2f
        val infoRows = listOf(
            ("रोल नंबर (Exam Roll No.):" to card.record.examRollNo.ifBlank { "-" }) to ("कक्षा / वर्ग:" to "${card.student.className}-${card.student.section}"),
            ("विद्यार्थी का नाम (Name):" to card.student.name) to ("संकाय (Stream):" to card.streamDisplay),
            ("पिता का नाम (Father):" to card.student.fatherName.ifBlank { "-" }) to ("माध्यम (Medium):" to card.mediumDisplay),
            ("माता का नाम (Mother):" to card.student.motherName.ifBlank { "-" }) to ("जन्म तिथि (DOB):" to card.student.dateOfBirth.ifBlank { "-" }),
            ("समग्र ID / PEN:" to listOf(card.student.samagraId, card.student.penNumber).filter { it.isNotBlank() }.joinToString(" / ").ifBlank { "-" }) to ("स्कॉलर क्र.:" to card.student.scholarNo.ifBlank { "-" }),
            ("परीक्षा कक्ष / सीट:" to if (card.record.roomNo.isNotBlank()) "${card.record.roomNo} • सीट ${card.record.seatNo}" else "विद्यालय अनुसार") to ("उपस्थिति (Att.%):" to "${card.attendance.percentage}%")
        )
        var py = profileTop + 9f
        infoRows.forEach { (leftPair, rightPair) ->
            canvas.drawText(ellipsize("${leftPair.first} ${leftPair.second}", leftBold, halfInfoW - 4f), infoLeft, py, leftBold)
            canvas.drawText(ellipsize("${rightPair.first} ${rightPair.second}", leftNorm, halfInfoW - 4f), infoLeft + halfInfoW + 2f, py, leftNorm)
            py += 10.5f
        }

        // Personalized Exam Date Sheet Table
        val tableTop = maxOf(py + 3f, photoRect.bottom + 5f)
        val tableX = leftX + 10f
        val cols = listOf(
            "क्र." to 20f,
            "दिनांक व दिन (Date & Day)" to 112f,
            "समय (Time)" to 88f,
            "कोड" to 34f,
            "विषय (Enrolled Subject)" to 202f,
            "पर्यवेक्षक हस्ताक्षर" to 87f
        )
        val totalW = cols.sumOf { it.second.toDouble() }.toFloat()

        fillPaint.color = HEADER_TINT
        canvas.drawRect(tableX, tableTop, tableX + totalW, tableTop + 14f, fillPaint)
        var x = tableX
        cols.forEach { (h, w) ->
            canvas.drawRect(x, tableTop, x + w, tableTop + 14f, linePaint)
            val hp = Paint(leftBold).apply { color = NAVY; textSize = 6.7f }
            canvas.drawText(ellipsize(h, hp, w - 4f), x + 2.5f, tableTop + 10f, hp)
            x += w
        }

        var ty = tableTop + 14f
        val maxEntries = 7
        val displayEntries = card.entries.take(maxEntries)
        val rowH = if (displayEntries.size <= 6) 14.5f else 12.5f
        if (displayEntries.isEmpty()) {
            canvas.drawRect(tableX, ty, tableX + totalW, ty + 18f, linePaint)
            canvas.drawText("इस परीक्षा हेतु अभी विषय समय-सारिणी निर्धारित नहीं है।", tableX + 8f, ty + 12f, mutedP)
            ty += 18f
        } else {
            displayEntries.forEachIndexed { idx, entry ->
                if (idx % 2 == 1) {
                    fillPaint.color = SOFT_BG
                    canvas.drawRect(tableX, ty, tableX + totalW, ty + rowH, fillPaint)
                }
                val vals = listOf(
                    entry.serialNo.toString(),
                    "${entry.dateDisplay} (${entry.dayBilingual.substringBefore(" /")})",
                    entry.examTimeWindow,
                    entry.subjectCode,
                    entry.subjectName + if (entry.isAdditional) " [अति.]" else "",
                    ""
                )
                x = tableX
                cols.forEachIndexed { cIdx, (_, w) ->
                    canvas.drawRect(x, ty, x + w, ty + rowH, linePaint)
                    val p = if (cIdx == 4) leftBold else leftNorm
                    p.textSize = 6.7f
                    canvas.drawText(ellipsize(vals[cIdx], p, w - 4f), x + 2.5f, ty + rowH - 4f, p)
                    x += w
                }
                ty += rowH
            }
        }

        // Instructions Box (compact)
        val instTop = ty + 4f
        val qrSize = 46f
        val instRight = rightX - 10f - qrSize - 8f
        val instBottom = bottomY - 34f
        if (instBottom - instTop >= 26f) {
            fillPaint.color = SOFT_BG
            canvas.drawRect(tableX, instTop, instRight, instBottom, fillPaint)
            canvas.drawRect(tableX, instTop, instRight, instBottom, linePaint)
            val ih = Paint(leftBold).apply { color = NAVY; textSize = 6.6f }
            val instHeaderText = if (card.termType == ExamTermType.PRE_BOARD) {
                "DPI म.प्र. प्रीबोर्ड आवश्यक निर्देश (रिपोर्टिंग: 10:30 AM • उत्तरपुस्तिका: 10:50 • प्रश्नपत्र: 10:55):"
            } else {
                "परीक्षार्थियों हेतु आवश्यक निर्देश (Important Instructions):"
            }
            canvas.drawText(ellipsize(instHeaderText, ih, instRight - tableX - 8f), tableX + 4f, instTop + 8.5f, ih)
            var iy = instTop + 16.0f
            val ip = Paint(leftNorm).apply { textSize = 5.7f }
            val hiLines = if (card.termType == ExamTermType.PRE_BOARD) {
                DpiPreBoard2026Preset.OFFICIAL_DPI_INSTRUCTIONS_HI
            } else {
                admitPolicy.effectiveInstructionsHi
            }
            hiLines.take(6).forEachIndexed { idx, line ->
                if (iy <= instBottom - 2.5f) {
                    canvas.drawText(ellipsize("${idx + 1}. $line", ip, instRight - tableX - 8f), tableX + 4f, iy, ip)
                    iy += 7.4f
                }
            }
        }

        // Verification QR Code bottom-right above Principal signature
        val qrLeft = rightX - 10f - qrSize
        val qrTop = maxOf(instTop, bottomY - 36f - qrSize)
        drawQrCode(canvas, card.qrPayload, RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize))

        // 3 Signature Lines along bottom
        val sigLineY = bottomY - 17f
        val sigLineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; strokeWidth = 0.6f }
        val sigTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_INK
            textSize = 6.6f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val sigZones = listOf(
            Triple(leftX + 16f, leftX + 145f, "विद्यार्थी हस्ताक्षर (Student)"),
            Triple(cx - 75f, cx + 75f, "कक्षा शिक्षक (Class Teacher)"),
            Triple(rightX - 155f, rightX - 16f, "प्राचार्य हस्ताक्षर व मुहर (Principal)")
        )
        sigZones.forEach { (sx1, sx2, label) ->
            canvas.drawLine(sx1, sigLineY, sx2, sigLineY, sigLineP)
            canvas.drawText(label, (sx1 + sx2) / 2f, sigLineY + 9f, sigTxt)
        }
        DocumentVerificationHelper.drawCanvasWatermarkFooter(
            canvas = canvas,
            pageWidth = A4_PORTRAIT_W.toFloat(),
            baselineY = bottomY - 2.5f,
            scale = 0.7f,
            documentType = "Admit Card (${card.record.examRollNo})",
            audit = ExportAuditContext(
                documentScope = "AdmitCard|${card.student.id}|${card.record.examRollNo}",
                academicSession = mpbsePolicy.academicSession
            )
        )
    }

    private fun drawFullPageAdmitCard(
        canvas: Canvas,
        card: ExamTimetableAndAdmitCardEngine.PersonalizedAdmitCardData,
        mpbsePolicy: MpbseExamPolicyConfig,
        admitPolicy: ExamAdmitCardPolicy
    ) {
        canvas.drawColor(Color.WHITE)
        val leftX = 20f
        val rightX = A4_PORTRAIT_W - 20f
        val topY = 20f
        val bottomY = A4_PORTRAIT_H - 20f
        val cx = A4_PORTRAIT_W / 2f

        val outerNavy = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY; style = Paint.Style.STROKE; strokeWidth = 2.0f }
        val innerGold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; style = Paint.Style.STROKE; strokeWidth = 0.9f }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LINE_GRAY; style = Paint.Style.STROKE; strokeWidth = 0.7f }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        canvas.drawRect(leftX, topY, rightX, bottomY, outerNavy)
        canvas.drawRect(leftX + 4f, topY + 4f, rightX - 4f, bottomY - 4f, innerGold)

        val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val leftBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_INK
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val leftNorm = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; textSize = 9.0f }
        val mutedCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MUTED_INK; textSize = 8f; textAlign = Paint.Align.CENTER }

        // Official Header
        var y = 44f
        centerBold.textSize = 9.5f; centerBold.color = GOLD
        canvas.drawText("स्कूल शिक्षा विभाग, मध्यप्रदेश शासन  |  SCHOOL EDUCATION DEPARTMENT, GOVT. OF M.P.", cx, y, centerBold)
        y += 17f
        centerBold.textSize = 14f; centerBold.color = NAVY
        canvas.drawText(SCHOOL_FULL_NAME_HI, cx, y, centerBold)
        y += 14f
        centerBold.textSize = 11f; centerBold.color = NAVY
        canvas.drawText("SVBP SANDIPANI HSS SHAJAPUR", cx, y, centerBold)
        y += 12f
        canvas.drawText("$SCHOOL_ADDRESS_HI  •  UDISE: ${mpbsePolicy.udiseCode}  •  School Code: ${mpbsePolicy.schoolCode}", cx, y, mutedCenter)
        y += 13f
        centerBold.textSize = 9.5f; centerBold.color = DARK_INK
        canvas.drawText("${card.termType.bilingualLabel}  |  शैक्षणिक सत्र (Academic Session): ${mpbsePolicy.academicSession}", cx, y, centerBold)

        // Admit Card Badge
        y += 18f
        val badgeRect = RectF(cx - 140f, y - 12f, cx + 140f, y + 8f)
        fillPaint.color = BADGE_BG
        canvas.drawRoundRect(badgeRect, 5f, 5f, fillPaint)
        centerBold.textSize = 11f; centerBold.color = Color.WHITE
        canvas.drawText("प्रवेश पत्र   /   ADMIT CARD", cx, y + 2f, centerBold)

        // Student Profile Block + Large Portrait Photo Box
        val profileTop = y + 18f
        val photoW = 86f
        val photoH = 104f
        val photoLeft = rightX - 14f - photoW
        val photoRect = RectF(photoLeft, profileTop, photoLeft + photoW, profileTop + photoH)
        drawStudentPortraitPhoto(canvas, photoRect, card.student.photoBase64, card.student.photoThumbnailBase64, card.student.name)

        val infoLeft = leftX + 14f
        val infoW = photoLeft - infoLeft - 12f
        val halfW = infoW / 2f
        fillPaint.color = SOFT_BG
        canvas.drawRect(infoLeft - 4f, profileTop, photoLeft - 8f, profileTop + photoH + 14f, fillPaint)
        canvas.drawRect(infoLeft - 4f, profileTop, photoLeft - 8f, profileTop + photoH + 14f, linePaint)

        val profilePairs = listOf(
            ("परीक्षा रोल नं. (Roll No.):" to card.record.examRollNo.ifBlank { "-" }) to ("कक्षा व वर्ग (Class-Sec):" to "${card.student.className}-${card.student.section}"),
            ("विद्यार्थी का नाम (Name):" to card.student.name) to ("संकाय (Stream/Group):" to card.streamDisplay),
            ("पिता का नाम (Father):" to card.student.fatherName.ifBlank { "-" }) to ("माध्यम (Medium):" to card.mediumDisplay),
            ("माता का नाम (Mother):" to card.student.motherName.ifBlank { "-" }) to ("जन्म तिथि (DOB):" to card.student.dateOfBirth.ifBlank { "-" }),
            ("समग्र ID (Samagra):" to card.student.samagraId.ifBlank { "-" }) to ("PEN / स्कॉलर क्र.:" to listOf(card.student.penNumber, card.student.scholarNo).filter { it.isNotBlank() }.joinToString(" / ").ifBlank { "-" }),
            ("परीक्षा कक्ष (Exam Room):" to card.record.roomNo.ifBlank { "विद्यालय अनुसार" }) to ("सीट / बेंच (Seat No.):" to if (card.record.seatNo > 0) "सीट #${card.record.seatNo}" else "-"),
            ("उपस्थिति (Attendance):" to card.attendance.displayRatio) to ("स्थिति (Status):" to card.record.eligibilityEnum.hindiLabel)
        )
        var py = profileTop + 14f
        profilePairs.forEach { (l, r) ->
            leftBold.textSize = 8.4f
            leftNorm.textSize = 8.4f
            canvas.drawText(ellipsize("${l.first} ${l.second}", leftBold, halfW - 4f), infoLeft, py, leftBold)
            canvas.drawText(ellipsize("${r.first} ${r.second}", leftNorm, halfW - 4f), infoLeft + halfW + 4f, py, leftNorm)
            py += 15.5f
        }

        // Personalized Exam Date Sheet Table
        val tableTop = profileTop + photoH + 26f
        val tableX = leftX + 14f
        val secHeading = Paint(leftBold).apply { color = NAVY; textSize = 9.5f }
        canvas.drawText("व्यक्तिगत परीक्षा समय-सारिणी (Personalized Enrolled Subject Date Sheet)", tableX, tableTop - 6f, secHeading)

        val cols = listOf(
            "क्र." to 24f,
            "दिनांक एवं दिन (Date & Day)" to 118f,
            "समय (Exam Time)" to 92f,
            "कोड" to 38f,
            "विषय का नाम (Subject Name)" to 170f,
            "पर्यवेक्षक हस्ताक्षर" to 85f
        )
        val totalW = cols.sumOf { it.second.toDouble() }.toFloat()

        fillPaint.color = NAVY
        canvas.drawRect(tableX, tableTop, tableX + totalW, tableTop + 20f, fillPaint)
        val whiteBold = Paint(leftBold).apply { color = Color.WHITE; textSize = 7.8f }
        var x = tableX
        cols.forEach { (h, w) ->
            canvas.drawRect(x, tableTop, x + w, tableTop + 20f, linePaint)
            canvas.drawText(ellipsize(h, whiteBold, w - 6f), x + 3f, tableTop + 13f, whiteBold)
            x += w
        }

        var ty = tableTop + 20f
        val rowH = 22f
        if (card.entries.isEmpty()) {
            canvas.drawRect(tableX, ty, tableX + totalW, ty + 28f, linePaint)
            canvas.drawText("इस परीक्षा हेतु समय-सारिणी अभी निर्धारित नहीं है।", tableX + 10f, ty + 17f, leftNorm)
            ty += 28f
        } else {
            card.entries.take(10).forEachIndexed { idx, entry ->
                if (idx % 2 == 1) {
                    fillPaint.color = SOFT_BG
                    canvas.drawRect(tableX, ty, tableX + totalW, ty + rowH, fillPaint)
                }
                val vals = listOf(
                    entry.serialNo.toString(),
                    "${entry.dateDisplay} • ${entry.dayBilingual.substringBefore(" /")}",
                    entry.examTimeWindow,
                    entry.subjectCode,
                    entry.subjectName + if (entry.isAdditional) " (अतिरिक्त)" else "",
                    ""
                )
                x = tableX
                cols.forEachIndexed { cIdx, (_, w) ->
                    canvas.drawRect(x, ty, x + w, ty + rowH, linePaint)
                    val p = if (cIdx == 4) leftBold else leftNorm
                    p.textSize = 8f
                    canvas.drawText(ellipsize(vals[cIdx], p, w - 6f), x + 3f, ty + 14.5f, p)
                    x += w
                }
                ty += rowH
            }
        }

        // Bilingual Instructions Box
        val instTop = maxOf(ty + 14f, 520f)
        val qrSize = 78f
        val instRight = rightX - 14f - qrSize - 12f
        val instBottom = bottomY - 76f
        fillPaint.color = SOFT_BG
        canvas.drawRect(tableX, instTop, instRight, instBottom, fillPaint)
        canvas.drawRect(tableX, instTop, instRight, instBottom, linePaint)

        val instHdr = Paint(leftBold).apply { color = NAVY; textSize = 8.4f }
        val fullInstHdr = if (card.termType == ExamTermType.PRE_BOARD) {
            "लोक शिक्षण संचालनालय म.प्र. प्रीबोर्ड निर्देश (DPI MP PRE-BOARD INSTRUCTIONS):"
        } else {
            "परीक्षार्थियों हेतु आवश्यक निर्देश (IMPORTANT INSTRUCTIONS FOR CANDIDATES):"
        }
        canvas.drawText(ellipsize(fullInstHdr, instHdr, instRight - tableX - 12f), tableX + 8f, instTop + 14f, instHdr)
        var iy = instTop + 25f
        val ip = Paint(leftNorm).apply { textSize = 7.4f }
        val fullHiList = if (card.termType == ExamTermType.PRE_BOARD) {
            DpiPreBoard2026Preset.OFFICIAL_DPI_INSTRUCTIONS_HI
        } else {
            admitPolicy.effectiveInstructionsHi
        }
        val fullEnList = if (card.termType == ExamTermType.PRE_BOARD) {
            DpiPreBoard2026Preset.OFFICIAL_DPI_INSTRUCTIONS_EN
        } else {
            admitPolicy.effectiveInstructionsEn
        }
        fullHiList.forEachIndexed { idx, hi ->
            val wrapped = wrapText("${idx + 1}. $hi", ip, instRight - tableX - 16f)
            wrapped.forEach { ln ->
                if (iy <= instBottom - 10f) {
                    canvas.drawText(ln, tableX + 8f, iy, ip)
                    iy += 9.8f
                }
            }
        }
        iy += 3f
        val ipEn = Paint(leftNorm).apply { color = MUTED_INK; textSize = 6.8f }
        fullEnList.forEachIndexed { idx, en ->
            val wrapped = wrapText("${idx + 1}. $en", ipEn, instRight - tableX - 16f)
            wrapped.forEach { ln ->
                if (iy <= instBottom - 6f) {
                    canvas.drawText(ln, tableX + 8f, iy, ipEn)
                    iy += 8.8f
                }
            }
        }

        // Verification QR Code
        val qrLeft = rightX - 14f - qrSize
        drawQrCode(canvas, card.qrPayload, RectF(qrLeft, instTop, qrLeft + qrSize, instTop + qrSize))
        val qrCaption = Paint(mutedCenter).apply { textSize = 6.8f }
        canvas.drawText("सत्यापन QR कोड", qrLeft + qrSize / 2f, instTop + qrSize + 10f, qrCaption)
        canvas.drawText("Verify Admit Card", qrLeft + qrSize / 2f, instTop + qrSize + 18f, qrCaption)

        // 3 Formal Signature Boxes
        val sigLineY = bottomY - 34f
        val sigLineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; strokeWidth = 0.8f }
        val sigTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = DARK_INK
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val sigZones = listOf(
            Triple(leftX + 18f, leftX + 160f, "परीक्षार्थी के हस्ताक्षर (Student Sign)"),
            Triple(cx - 82f, cx + 82f, "कक्षा शिक्षक हस्ताक्षर (Class Teacher)"),
            Triple(rightX - 170f, rightX - 18f, "प्राचार्य हस्ताक्षर एवं मुहर (Principal)")
        )
        sigZones.forEach { (sx1, sx2, label) ->
            canvas.drawLine(sx1, sigLineY, sx2, sigLineY, sigLineP)
            canvas.drawText(label, (sx1 + sx2) / 2f, sigLineY + 12f, sigTxt)
        }
        DocumentVerificationHelper.drawCanvasWatermarkFooter(
            canvas = canvas,
            pageWidth = A4_PORTRAIT_W.toFloat(),
            baselineY = bottomY - 6f,
            scale = 0.85f,
            documentType = "Admit Card (${card.record.examRollNo})",
            audit = ExportAuditContext(
                documentScope = "AdmitCard|${card.student.id}|${card.record.examRollNo}",
                academicSession = mpbsePolicy.academicSession
            )
        )
    }

    // =========================================================================
    // 4. OFFICIAL DPI MP PRE-BOARD 2026–27 NOTICE-BOARD CIRCULAR PDF (A4 PORTRAIT)
    // =========================================================================

    /**
     * Generates a clean pure-white A4 Portrait Official Notice-Board PDF with BOTH:
     * - School Header (`SVBP SANDIPANI HSS SHAJAPUR`)
     * - DPI MP Circular Header (`लोक शिक्षण संचालनालय, मध्यप्रदेश — प्रीबोर्ड परीक्षा समय सारणी 2026–27`)
     * Renders exact 7-row Class 10th and/or 10-row Class 12th (परिशिष्ट-2) tables
     * (reflecting any Principal local-holiday reschedules in [customSchedules]) plus all 6 DPI Hindi instructions.
     */
    fun generateOfficialDpiPreBoardNoticePdf(
        context: Context,
        mpbsePolicy: MpbseExamPolicyConfig,
        classMode: String = "BOTH", // "10" | "12" | "BOTH"
        customSchedules: List<TermExamSchedule> = emptyList(),
        fileNamePrefix: String = "DPI_MP_PreBoard_2026_27"
    ): Result<File> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safePrefix = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
        val outFile = File(exportDir, "${safePrefix}_${classMode}_$stamp.pdf")

        val pdf = PdfDocument()
        try {
            var pageNo = 1
            if (classMode == "10" || classMode == "BOTH") {
                val rows10 = mergeDpiRowsWithPrincipalEdits(
                    officialRows = DpiPreBoard2026Preset.CLASS_10_OFFICIAL_ROWS,
                    className = "10",
                    customSchedules = customSchedules
                )
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_PORTRAIT_W, A4_PORTRAIT_H, pageNo++).create())
                drawOfficialDpiPreBoardPage(
                    canvas = page.canvas,
                    isClass12 = false,
                    rows = rows10,
                    mpbsePolicy = mpbsePolicy
                )
                pdf.finishPage(page)
            }
            if (classMode == "12" || classMode == "BOTH") {
                val rows12 = mergeDpiRowsWithPrincipalEdits(
                    officialRows = DpiPreBoard2026Preset.CLASS_12_OFFICIAL_ROWS,
                    className = "12",
                    customSchedules = customSchedules
                )
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_PORTRAIT_W, A4_PORTRAIT_H, pageNo++).create())
                drawOfficialDpiPreBoardPage(
                    canvas = page.canvas,
                    isClass12 = true,
                    rows = rows12,
                    mpbsePolicy = mpbsePolicy
                )
                pdf.finishPage(page)
            }
            FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        } finally {
            pdf.close()
        }
        outFile
    }

    private fun mergeDpiRowsWithPrincipalEdits(
        officialRows: List<DpiPreBoard2026Preset.OfficialCircularRow>,
        className: String,
        customSchedules: List<TermExamSchedule>
    ): List<DpiPreBoard2026Preset.OfficialCircularRow> {
        val preBoardClass = customSchedules.filter {
            it.termEnum == ExamTermType.PRE_BOARD && it.className.trim() == className
        }
        if (preBoardClass.isEmpty()) return officialRows

        val updated = officialRows.map { row ->
            val matching = preBoardClass.firstOrNull { s ->
                s.subjectCode in row.subjectCodes && s.examDateIso.isNotBlank()
            }
            if (matching != null && matching.examDateIso != row.dateIso) {
                val newDateDots = IstDateTimeHelper.formatDateDdMmYyyyIst(matching.examDateIso).replace("/", ".")
                val newDayHi = ExamTimetableAndAdmitCardEngine.dayOfWeekBilingual(matching.examDateIso).substringBefore(" /").ifBlank { row.dayHindi }
                row.copy(
                    dateIso = matching.examDateIso,
                    dateDisplayDots = newDateDots,
                    dayHindi = newDayHi,
                    subjectHindi = "${row.subjectHindi} [पुनर्निर्धारित]"
                )
            } else {
                row
            }
        }.toMutableList()

        // Append any extra remaining subjects added by Principal per DPI Instruction #1
        val officialCodes = officialRows.flatMap { it.subjectCodes }.toSet()
        val extra = preBoardClass
            .filter { it.subjectCode !in officialCodes }
            .distinctBy { it.subjectCode.ifBlank { it.subjectName } }
        extra.forEach { s ->
            val dDots = IstDateTimeHelper.formatDateDdMmYyyyIst(s.examDateIso).replace("/", ".")
            val dayHi = ExamTimetableAndAdmitCardEngine.dayOfWeekBilingual(s.examDateIso).substringBefore(" /")
            updated += DpiPreBoard2026Preset.OfficialCircularRow(
                serialNo = updated.size + 1,
                dateIso = s.examDateIso,
                dateDisplayDots = dDots,
                dayHindi = dayHi,
                timeHindi = "${s.startTime} – ${s.endTime}",
                subjectHindi = "${s.subjectName} (प्राचार्य स्तर)",
                subjectEnglish = s.subjectName,
                subjectCodes = listOf(s.subjectCode)
            )
        }
        return updated.sortedBy { it.dateIso }.mapIndexed { idx, r -> r.copy(serialNo = idx + 1) }
    }

    private fun drawOfficialDpiPreBoardPage(
        canvas: Canvas,
        isClass12: Boolean,
        rows: List<DpiPreBoard2026Preset.OfficialCircularRow>,
        mpbsePolicy: MpbseExamPolicyConfig
    ) {
        canvas.drawColor(Color.WHITE)
        val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY; style = Paint.Style.STROKE; strokeWidth = 1.6f }
        val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; style = Paint.Style.STROKE; strokeWidth = 0.7f }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; style = Paint.Style.STROKE; strokeWidth = 0.7f }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        canvas.drawRect(14f, 14f, A4_PORTRAIT_W - 14f, A4_PORTRAIT_H - 14f, outer)
        canvas.drawRect(17f, 17f, A4_PORTRAIT_W - 17f, A4_PORTRAIT_H - 17f, inner)

        val cx = A4_PORTRAIT_W / 2f
        val marginX = 26f
        val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val centerNorm = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = DARK_INK; textSize = 8.4f }
        val leftNorm = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; textSize = 8.2f }
        val leftBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; textSize = 8.2f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val rightBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; textSize = 8.2f; textAlign = Paint.Align.RIGHT; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

        // 1. School Official Banner
        var y = 32f
        fill.color = HEADER_TINT
        canvas.drawRect(marginX, 21f, A4_PORTRAIT_W - marginX, 50f, fill)
        canvas.drawRect(marginX, 21f, A4_PORTRAIT_W - marginX, 50f, Paint(border).apply { color = NAVY; strokeWidth = 0.8f })
        centerBold.textSize = 10.5f; centerBold.color = NAVY
        canvas.drawText("SVBP SANDIPANI HSS SHAJAPUR  •  $SCHOOL_FULL_NAME_HI", cx, y + 2f, centerBold)
        centerNorm.textSize = 7.4f; centerNorm.color = MUTED_INK
        canvas.drawText("UDISE: ${mpbsePolicy.udiseCode}  |  School Code: ${mpbsePolicy.schoolCode}  |  सत्र: ${mpbsePolicy.academicSession}  |  सूचना पटल प्रति (Official Notice Board)", cx, y + 13f, centerNorm)

        // 2. Official DPI MP Circular Header
        y = 65f
        leftBold.textSize = 8.2f
        canvas.drawText(DpiPreBoard2026Preset.CIRCULAR_REF_NO, marginX, y, leftBold)
        canvas.drawText(DpiPreBoard2026Preset.FILE_REF_NO, A4_PORTRAIT_W - marginX, y, rightBold)

        if (isClass12) {
            // परिशिष्ट-2 boxed badge on top right
            val boxRect = RectF(A4_PORTRAIT_W - marginX - 78f, y + 6f, A4_PORTRAIT_W - marginX, y + 26f)
            canvas.drawRect(boxRect, border)
            centerBold.textSize = 9.5f; centerBold.color = DARK_INK
            canvas.drawText("परिशिष्ट–2", boxRect.centerX(), boxRect.centerY() + 3.5f, centerBold)
        }

        y += 14f
        centerBold.textSize = 12f; centerBold.color = DARK_INK
        canvas.drawText(DpiPreBoard2026Preset.ISSUING_AUTHORITY_HI, cx, y, centerBold)
        y += 12f
        centerNorm.textSize = 8.4f; centerNorm.color = DARK_INK
        canvas.drawText(DpiPreBoard2026Preset.ISSUING_ADDRESS_HI, cx, y, centerNorm)
        y += 11f
        canvas.drawText(DpiPreBoard2026Preset.ISSUING_CONTACT_HI, cx, y, centerNorm)
        canvas.drawLine(cx - 125f, y + 2.5f, cx + 125f, y + 2.5f, Paint(border).apply { strokeWidth = 0.6f })

        // 3. Title Box
        y += 18f
        centerBold.textSize = 10.5f; centerBold.color = NAVY
        val tableTitle = if (isClass12) {
            "हायर सेकेण्डरी प्रीबोर्ड परीक्षा समय सारणी 2026–27"
        } else {
            "हाईस्कूल प्रीबोर्ड परीक्षा समय सारणी 2026–27"
        }
        canvas.drawText(tableTitle, cx, y, centerBold)
        y += 6f

        val tableW = A4_PORTRAIT_W - marginX * 2f
        val cols = listOf(
            "क्र." to 26f,
            "दिनांक" to 64f,
            "दिन" to 58f,
            "समय" to 108f,
            "विषय" to (tableW - 26f - 64f - 58f - 108f)
        )

        // Class Subheader Bar ("कक्षा 10वीं" / "कक्षा 12वीं")
        fill.color = HEADER_TINT
        canvas.drawRect(marginX, y, marginX + tableW, y + 18f, fill)
        canvas.drawRect(marginX, y, marginX + tableW, y + 18f, border)
        centerBold.textSize = 9.5f; centerBold.color = DARK_INK
        canvas.drawText(if (isClass12) "कक्षा 12वीं (Class 12th — सभी संकाय)" else "कक्षा 10वीं (Class 10th — हाईस्कूल)", cx, y + 12.5f, centerBold)
        y += 18f

        // Table Column Headers
        fill.color = NAVY
        canvas.drawRect(marginX, y, marginX + tableW, y + 20f, fill)
        val whiteCenter = Paint(centerBold).apply { color = Color.WHITE; textSize = 8.5f }
        var x = marginX
        cols.forEach { (h, w) ->
            canvas.drawRect(x, y, x + w, y + 20f, border)
            canvas.drawText(h, x + w / 2f, y + 13.5f, whiteCenter)
            x += w
        }
        y += 20f

        // Data Rows
        val subPaint = Paint(leftNorm).apply { textSize = if (isClass12) 8.0f else 8.6f }
        val subBold = Paint(leftBold).apply { textSize = subPaint.textSize }
        val lineH = if (isClass12) 10.8f else 11.8f

        rows.forEachIndexed { idx, row ->
            val subColW = cols.last().second
            val isMathHighlight = !isClass12 && row.subjectCodes.contains("100")
            val activeSubPaint = if (isMathHighlight) subBold else subPaint
            val wrappedSub = wrapText(row.subjectHindi, activeSubPaint, subColW - 10f)
            val rowH = maxOf(if (isClass12) 24f else 30f, wrappedSub.size * lineH + 10f)

            if (idx % 2 == 1) {
                fill.color = SOFT_BG
                canvas.drawRect(marginX, y, marginX + tableW, y + rowH, fill)
            }
            x = marginX
            cols.forEach { (_, w) ->
                canvas.drawRect(x, y, x + w, y + rowH, border)
                x += w
            }

            val midY = y + 14f
            centerNorm.textSize = 8.2f; centerNorm.color = DARK_INK
            canvas.drawText(row.serialNo.toString(), marginX + cols[0].second / 2f, midY, centerNorm)
            canvas.drawText(row.dateDisplayDots, marginX + cols[0].second + cols[1].second / 2f, midY, Paint(centerBold).apply { textSize = 8.1f; color = NAVY })
            canvas.drawText(row.dayHindi, marginX + cols[0].second + cols[1].second + cols[2].second / 2f, midY, centerNorm)

            val timeX = marginX + cols[0].second + cols[1].second + cols[2].second
            val wrappedTime = wrapText(row.timeHindi, leftNorm, cols[3].second - 8f)
            wrappedTime.take(2).forEachIndexed { tIdx, tLine ->
                canvas.drawText(tLine, timeX + 5f, y + 13f + tIdx * 10.5f, leftNorm)
            }

            val subX = timeX + cols[3].second + 6f
            wrappedSub.forEachIndexed { sIdx, sLine ->
                canvas.drawText(sLine, subX, y + 13f + sIdx * lineH, activeSubPaint)
            }
            y += rowH
        }

        // 4. Official 6 DPI Hindi Instructions
        y += 14f
        leftBold.textSize = 8.6f; leftBold.color = NAVY
        canvas.drawText("निर्देश :-  (रिपोर्टिंग समय: प्रातः 10:30 बजे • उत्तरपुस्तिका: 10:50 बजे • प्रश्नपत्र: 10:55 बजे)", marginX, y, leftBold)
        y += 12f
        val instNorm = Paint(leftNorm).apply { textSize = 7.8f; color = DARK_INK }
        val instBold = Paint(leftBold).apply { textSize = 7.8f; color = DARK_INK }
        val windowDates = if (isClass12) "09.01.2027 से दिनांक 23.01.2027" else "11.01.2027 से दिनांक 21.01.2027"

        DpiPreBoard2026Preset.OFFICIAL_DPI_INSTRUCTIONS_HI.forEachIndexed { idx, rawInst ->
            val instText = if (idx == 0) {
                rawInst.replace("निर्धारित तिथियों के मध्य", "दिनांक $windowDates के मध्य")
            } else rawInst
            val p = if (idx == 5) instBold else instNorm
            val wrapped = wrapText("${idx + 1}. $instText", p, tableW - 6f)
            wrapped.forEach { ln ->
                if (y < A4_PORTRAIT_H - 74f) {
                    canvas.drawText(ln, marginX + 4f, y, p)
                    y += 10.5f
                }
            }
            y += 2f
        }

        // 5. Official Dual Signature Footer
        val sigBaseY = A4_PORTRAIT_H - 54f
        val sigCenter = Paint(centerBold).apply { textSize = 8.2f; color = DARK_INK }
        canvas.drawText("प्राचार्य / केन्द्राध्यक्ष", marginX + 90f, sigBaseY, sigCenter)
        canvas.drawText("SVBP SANDIPANI HSS SHAJAPUR", marginX + 90f, sigBaseY + 11f, Paint(centerNorm).apply { textSize = 7.4f })

        canvas.drawText(DpiPreBoard2026Preset.SIGNATORY_NAME_HI, A4_PORTRAIT_W - marginX - 95f, sigBaseY, sigCenter)
        canvas.drawText("अपर संचालक", A4_PORTRAIT_W - marginX - 95f, sigBaseY + 11f, Paint(centerNorm).apply { textSize = 8.0f })
        canvas.drawText("लोक शिक्षण म.प्र.", A4_PORTRAIT_W - marginX - 95f, sigBaseY + 21f, Paint(centerNorm).apply { textSize = 8.0f })
        DocumentVerificationHelper.drawCanvasWatermarkFooter(
            canvas = canvas,
            pageWidth = A4_PORTRAIT_W.toFloat(),
            baselineY = A4_PORTRAIT_H - 12f,
            scale = 0.85f,
            documentType = "DPI MP Pre-Board Schedule",
            audit = ExportAuditContext(
                documentScope = "DPI_PreBoard|${mpbsePolicy.academicSession}",
                academicSession = mpbsePolicy.academicSession
            )
        )
    }

    // =========================================================================
    // 5. DATE-WISE ROOM SEATING & INVIGILATOR DUTY CHART PDF
    // =========================================================================

    fun generateDateWiseDutyChartPdf(
        context: Context,
        demandRows: List<ExamTimetableAndAdmitCardEngine.DateWiseExamDemandRow>,
        termType: ExamTermType,
        mpbsePolicy: MpbseExamPolicyConfig,
        fileNamePrefix: String = "DateWise_Room_Invigilator_Plan"
    ): Result<File> = runCatching {
        require(demandRows.isNotEmpty()) { "तिथि-वार कक्ष एवं ड्यूटी योजना हेतु कोई परीक्षा तिथि उपलब्ध नहीं है।" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safePrefix = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
        val outFile = File(exportDir, "${safePrefix}_$stamp.pdf")

        val pdf = PdfDocument()
        try {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_PORTRAIT_W, A4_PORTRAIT_H, 1).create())
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY; style = Paint.Style.STROKE; strokeWidth = 1.5f }
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LINE_GRAY; style = Paint.Style.STROKE; strokeWidth = 0.65f }
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            canvas.drawRect(14f, 14f, A4_PORTRAIT_W - 14f, A4_PORTRAIT_H - 14f, outer)

            val cx = A4_PORTRAIT_W / 2f
            val marginX = 22f
            val tableW = A4_PORTRAIT_W - marginX * 2f
            val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            val leftBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; textSize = 7.8f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            val leftNorm = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DARK_INK; textSize = 7.6f }

            var y = 34f
            centerBold.textSize = 9f; centerBold.color = GOLD
            canvas.drawText("स्कूल शिक्षा विभाग, मध्यप्रदेश शासन  |  SVBP SANDIPANI HSS SHAJAPUR", cx, y, centerBold)
            y += 15f
            centerBold.textSize = 11.5f; centerBold.color = NAVY
            canvas.drawText("तिथि-वार परीक्षा कक्ष एवं पर्यवेक्षक ड्यूटी योजना (DATE-WISE ROOM & INVIGILATOR PLAN)", cx, y, centerBold)
            y += 13f
            centerBold.textSize = 8.5f; centerBold.color = DARK_INK
            val peakRow = demandRows.maxByOrNull { it.totalAppearingStudents }
            canvas.drawText(
                "${termType.bilingualLabel}  |  सत्र: ${mpbsePolicy.academicSession}  |  कक्ष क्षमता: ${demandRows.first().roomCapacity}/कक्ष  |  अधिकतम कक्ष: ${peakRow?.roomsRequired ?: 0}",
                cx, y, centerBold
            )

            y += 14f
            val cols = listOf(
                "दिनांक व दिन" to 74f,
                "समय व रिपोर्टिंग" to 82f,
                "कुल छात्र" to 44f,
                "कक्ष" to 38f,
                "पर्यवेक्षक (+रिलीवर)" to 68f,
                "कक्षा एवं विषयवार परीक्षार्थी विवरण (Class & Subject Breakdown)" to (tableW - 74f - 82f - 44f - 38f - 68f)
            )

            fill.color = NAVY
            canvas.drawRect(marginX, y, marginX + tableW, y + 22f, fill)
            val whiteBold = Paint(leftBold).apply { color = Color.WHITE; textSize = 7.4f }
            var x = marginX
            cols.forEach { (h, w) ->
                canvas.drawRect(x, y, x + w, y + 22f, border)
                canvas.drawText(ellipsize(h, whiteBold, w - 5f), x + 3f, y + 14f, whiteBold)
                x += w
            }
            y += 22f

            demandRows.forEachIndexed { idx, row ->
                val detailW = cols.last().second
                val detailLines = wrapText(row.breakdownSummary, leftNorm, detailW - 8f)
                val rowH = maxOf(26f, detailLines.size * 10.5f + 8f)
                if (y + rowH > A4_PORTRAIT_H - 64f) return@forEachIndexed

                if (idx % 2 == 1) {
                    fill.color = SOFT_BG
                    canvas.drawRect(marginX, y, marginX + tableW, y + rowH, fill)
                }
                x = marginX
                cols.forEach { (_, w) ->
                    canvas.drawRect(x, y, x + w, y + rowH, border)
                    x += w
                }

                canvas.drawText(row.dateDisplay, marginX + 4f, y + 11f, Paint(leftBold).apply { color = NAVY })
                canvas.drawText(row.dayBilingual.substringBefore(" /"), marginX + 4f, y + 21f, leftNorm)

                val tx = marginX + cols[0].second + 4f
                canvas.drawText(ellipsize(row.timeWindow, leftNorm, cols[1].second - 6f), tx, y + 11f, leftNorm)
                canvas.drawText("रिपोर्टिंग: ${row.reportingTime}", tx, y + 21f, Paint(leftNorm).apply { color = MUTED_INK; textSize = 6.8f })

                val cxCount = marginX + cols[0].second + cols[1].second
                canvas.drawText("${row.totalAppearingStudents}", cxCount + cols[2].second / 2f, y + 15f, Paint(centerBold).apply { textSize = 9f; color = DARK_INK })
                canvas.drawText("${row.roomsRequired}", cxCount + cols[2].second + cols[3].second / 2f, y + 15f, Paint(centerBold).apply { textSize = 9f; color = NAVY })
                canvas.drawText(
                    "${row.invigilatorsRequired} (+${row.relieversRequired})",
                    cxCount + cols[2].second + cols[3].second + cols[4].second / 2f,
                    y + 15f,
                    Paint(centerBold).apply { textSize = 8.2f; color = DARK_INK }
                )

                val dx = cxCount + cols[2].second + cols[3].second + cols[4].second + 4f
                detailLines.forEachIndexed { lIdx, ln ->
                    canvas.drawText(ln, dx, y + 11f + lIdx * 10.5f, leftNorm)
                }
                y += rowH
            }

            drawTimetableFooter(canvas, A4_PORTRAIT_W, A4_PORTRAIT_H, 1)
            pdf.finishPage(page)
            FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        } finally {
            pdf.close()
        }
        outFile
    }

    // =========================================================================
    // CSV EXPORT & SHARE HELPERS
    // =========================================================================

    fun saveCsvFile(context: Context, csvContent: String, fileNamePrefix: String): Result<File> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safe = fileNamePrefix.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(45)
        val outFile = File(exportDir, "${safe}_$stamp.csv")
        outFile.writeText(csvContent, Charsets.UTF_8)
        outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    // =========================================================================
    // GRAPHICS HELPERS (PHOTO, ZXING QR, TEXT WRAP & ELLIPSIZE)
    // =========================================================================

    private fun drawStudentPortraitPhoto(
        canvas: Canvas,
        rect: RectF,
        photoBase64: String,
        thumbnailBase64: String,
        studentName: String
    ) {
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY; style = Paint.Style.STROKE; strokeWidth = 1.0f }
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG; style = Paint.Style.FILL }
        canvas.drawRect(rect, bg)

        val b64 = photoBase64.ifBlank { thumbnailBase64 }.trim()
        val bmp = decodeBase64Bitmap(b64)
        if (bmp != null) {
            val src = centerCropRect(bmp.width, bmp.height, rect.width() / rect.height())
            val dst = RectF(rect.left + 1.5f, rect.top + 1.5f, rect.right - 1.5f, rect.bottom - 1.5f)
            canvas.drawBitmap(bmp, src, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            bmp.recycle()
        } else {
            val initials = studentName.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
            val initP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY
                textSize = rect.width() * 0.28f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val capP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = MUTED_INK
                textSize = 6.2f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(initials.ifBlank { "PHOTO" }, rect.centerX(), rect.centerY() - 2f, initP)
            canvas.drawText("छात्र फोटो", rect.centerX(), rect.bottom - 12f, capP)
            canvas.drawText("Student Photo", rect.centerX(), rect.bottom - 4f, capP)
        }
        canvas.drawRect(rect, border)
    }

    private fun drawQrCode(canvas: Canvas, content: String, rect: RectF) {
        val sizePx = 180
        val bmp = runCatching {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        }.getOrNull()
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = LINE_GRAY; style = Paint.Style.STROKE; strokeWidth = 0.7f }
        if (bmp != null) {
            canvas.drawBitmap(bmp, null, rect, null)
            bmp.recycle()
        } else {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MUTED_INK; textSize = 7f; textAlign = Paint.Align.CENTER }
            canvas.drawText("QR", rect.centerX(), rect.centerY(), p)
        }
        canvas.drawRect(rect, border)
    }

    private fun decodeBase64Bitmap(raw: String): Bitmap? {
        if (raw.isBlank()) return null
        return runCatching {
            val cleaned = raw.substringAfter("base64,", raw).trim()
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    private fun centerCropRect(srcW: Int, srcH: Int, targetAspect: Float): Rect {
        val srcAspect = srcW.toFloat() / srcH.coerceAtLeast(1).toFloat()
        return if (srcAspect > targetAspect) {
            val newW = (srcH * targetAspect).toInt().coerceAtLeast(1)
            val xOff = ((srcW - newW) / 2).coerceAtLeast(0)
            Rect(xOff, 0, xOff + newW, srcH)
        } else {
            val newH = (srcW / targetAspect).toInt().coerceAtLeast(1)
            val yOff = ((srcH - newH) / 2).coerceAtLeast(0)
            Rect(0, yOff, srcW, yOff + newH)
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return emptyList()
        if (paint.measureText(text) <= maxWidth) return listOf(text)
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = ""
        words.forEach { w ->
            val candidate = if (current.isEmpty()) w else "$current $w"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (current.isNotEmpty()) lines += current
                current = w
            }
        }
        if (current.isNotEmpty()) lines += current
        return lines
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end.coerceAtLeast(1)) + "…"
    }
}
