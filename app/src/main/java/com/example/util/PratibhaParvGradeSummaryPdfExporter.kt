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
import com.example.R
import com.example.data.model.SCHOOL_FULL_NAME_HI
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PratibhaSummaryPdfMeta(
    val schoolName: String = SCHOOL_FULL_NAME_HI,
    val district: String = "शाजापुर",
    val block: String = "शाजापुर",
    val headmasterName: String = "",
    val dateLabel: String = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date()),
    val examYear: Int = 2026
)

enum class PratibhaSummaryPdfMode {
    BOTH_FORMATS,
    CLASS_SUBJECT_ONLY,
    CUMULATIVE_ONLY
}

/**
 * Generates official A4 Landscape (842 x 595 pt) Sandipani Vidyalaya PDFs faithfully reproducing
 * BOTH uploaded Pratibha Parv 2026 Principal Grade Summary templates:
 *  - Page 1: "प्रतिभा पर्व 2026 : विद्यालय का कक्षावार–विषयवार ग्रेड सारांश (प्रधानाध्यापक हेतु · कक्षा 4–8)"
 *  - Page 2: "प्रतिभा पर्व 2026 : विद्यालय का संचयी ग्रेड सारांश (प्रधानाध्यापक हेतु · कक्षा 4–8)"
 *    with Section क (कक्षावार संचयी ग्रेड सारांश + कुल) and Section ख (ग्रेडिंग संरचना — 240 & 360 marks).
 */
object PratibhaParvGradeSummaryPdfExporter {

    private const val PAGE_W = 842
    private const val PAGE_H = 595
    private const val MARGIN_X = 24f

    private val COLOR_NAVY = Color.rgb(30, 53, 94)         // #1E355E
    private val COLOR_TURQUOISE = Color.rgb(20, 150, 160)  // #1496A0
    private val COLOR_LIGHT_HDR = Color.rgb(218, 236, 245) // #DAECF5
    private val COLOR_SUB_BG = Color.rgb(245, 249, 252)    // #F5F9FC
    private val COLOR_BORDER = Color.rgb(148, 163, 184)
    private val COLOR_DARK_BORDER = Color.rgb(30, 53, 94)
    private val COLOR_TEXT_DARK = Color.rgb(22, 34, 56)
    private val COLOR_TEXT_MUTED = Color.rgb(71, 85, 105)

    private fun gradeHeaderColor(grade: String): Int = when (grade) {
        "A+" -> Color.rgb(33, 107, 58)   // #216B3A
        "A" -> Color.rgb(47, 133, 76)    // #2F854C
        "B+" -> Color.rgb(27, 125, 116)  // #1B7D74
        "B" -> Color.rgb(25, 135, 156)   // #19879C
        "C+" -> Color.rgb(43, 83, 143)   // #2B538F
        "C" -> Color.rgb(59, 113, 196)   // #3B71C4
        "D" -> Color.rgb(143, 91, 35)    // #8F5B23
        "E" -> Color.rgb(155, 44, 36)    // #9B2C24
        else -> COLOR_NAVY
    }

    fun generatePdf(
        context: Context,
        meta: PratibhaSummaryPdfMeta,
        report: PratibhaSchoolGradeSummaryReport,
        mode: PratibhaSummaryPdfMode = PratibhaSummaryPdfMode.BOTH_FORMATS
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val logoBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
        }.getOrNull()

        var pageNumber = 1
        if (mode == PratibhaSummaryPdfMode.BOTH_FORMATS || mode == PratibhaSummaryPdfMode.CLASS_SUBJECT_ONLY) {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber++).create()
            val page = doc.startPage(pageInfo)
            drawClassSubjectPage(page.canvas, logoBmp, meta, report)
            doc.finishPage(page)
        }

        if (mode == PratibhaSummaryPdfMode.BOTH_FORMATS || mode == PratibhaSummaryPdfMode.CUMULATIVE_ONLY) {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber++).create()
            val page = doc.startPage(pageInfo)
            drawCumulativeSummaryPage(page.canvas, logoBmp, meta, report)
            doc.finishPage(page)
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val tag = when (mode) {
            PratibhaSummaryPdfMode.BOTH_FORMATS -> "SchoolGradeSummary_4to8"
            PratibhaSummaryPdfMode.CLASS_SUBJECT_ONLY -> "ClassSubjectGradeSummary_4to8"
            PratibhaSummaryPdfMode.CUMULATIVE_ONLY -> "CumulativeGradeSummary_4to8"
        }
        val fileName = "PratibhaParv_${meta.examYear}_${tag}_$stamp.pdf"
        val outFile = File(context.cacheDir, fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        logoBmp?.recycle()

        ExportedArtifact(file = outFile, mimeType = "application/pdf", displayName = fileName)
    }

    private fun drawCommonHeader(
        canvas: Canvas,
        logoBmp: Bitmap?,
        titleHi: String,
        meta: PratibhaSummaryPdfMeta
    ): Float {
        if (logoBmp != null) {
            canvas.drawBitmap(
                logoBmp,
                null,
                RectF(MARGIN_X, 14f, MARGIN_X + 64f, 64f),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 16.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(titleHi, PAGE_W / 2f, 39f, titlePaint)
        canvas.drawText("प्रधानाध्यापक हेतु · कक्षा 4–8", PAGE_W / 2f, 54f, subPaint)

        // Turquoise rule
        val rulePaint = Paint().apply {
            color = COLOR_TURQUOISE
            strokeWidth = 2.0f
        }
        canvas.drawLine(MARGIN_X, 72f, PAGE_W - MARGIN_X, 72f, rulePaint)

        // Metadata strip
        val metaLabelP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaValP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 9f
        }
        val metaLineP = Paint().apply {
            color = COLOR_BORDER
            strokeWidth = 0.7f
        }

        val yMeta = 89f
        val fields = listOf(
            Triple(MARGIN_X, 260f, "विद्यालय का नाम :" to meta.schoolName.take(36)),
            Triple(268f, 384f, "जिला :" to meta.district.take(16)),
            Triple(392f, 524f, "विकासखंड :" to meta.block.take(16)),
            Triple(532f, 718f, "प्रधानाध्यापक :" to meta.headmasterName.take(24)),
            Triple(726f, PAGE_W - MARGIN_X, "दिनांक :" to meta.dateLabel.take(14))
        )
        for ((xStart, xEnd, pair) in fields) {
            val (label, value) = pair
            canvas.drawText(label, xStart, yMeta, metaLabelP)
            val lw = metaLabelP.measureText(label) + 4f
            if (value.isNotBlank()) {
                canvas.drawText(value, xStart + lw, yMeta, metaValP)
            }
            canvas.drawLine(xStart + lw, yMeta + 3f, xEnd, yMeta + 3f, metaLineP)
        }

        return 102f
    }

    private fun drawFourSignatures(canvas: Canvas, yTop: Float) {
        val lineP = Paint().apply {
            color = COLOR_TEXT_DARK
            strokeWidth = 0.9f
        }
        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        val labels = listOf(
            "प्राथमिक प्रधानाध्यापक" to "(हस्ताक्षर)",
            "माध्यमिक प्रधानाध्यापक" to "(हस्ताक्षर)",
            "परीक्षा प्रभारी" to "(हस्ताक्षर)",
            "प्राचार्य" to "(हस्ताक्षर एवं सील)"
        )
        val totalW = PAGE_W - 2f * MARGIN_X
        val segW = totalW / 4f
        labels.forEachIndexed { idx, (l1, l2) ->
            val cx = MARGIN_X + segW * idx + segW / 2f
            val lx1 = cx - 72f
            val lx2 = cx + 72f
            canvas.drawLine(lx1, yTop, lx2, yTop, lineP)
            canvas.drawText(l1, cx, yTop + 13f, txtP)
            canvas.drawText(l2, cx, yTop + 25f, txtP)
        }
    }

    private fun drawClassSubjectPage(
        canvas: Canvas,
        logoBmp: Bitmap?,
        meta: PratibhaSummaryPdfMeta,
        report: PratibhaSchoolGradeSummaryReport
    ) {
        val tableTop = drawCommonHeader(
            canvas = canvas,
            logoBmp = logoBmp,
            titleHi = "प्रतिभा पर्व ${meta.examYear} : विद्यालय का कक्षावार–विषयवार ग्रेड सारांश",
            meta = meta
        )

        // 14 columns: कक्षा, विषय, दर्ज संख्या, A+, A, B+, B, C+, C, D, E, अनुपस्थित, योग, विषय शिक्षक के हस्ताक्षर
        val totalW = PAGE_W - 2f * MARGIN_X // 794f
        val colWidths = floatArrayOf(
            36f,  // कक्षा
            102f, // विषय
            50f,  // दर्ज संख्या
            49f, 49f, 49f, 49f, 49f, 49f, 49f, 49f, // 8 grades = 392f
            56f,  // अनुपस्थित
            58f,  // योग = दर्ज संख्या
            100f  // विषय शिक्षक के हस्ताक्षर
        )
        // Normalize last column cleanly to exact totalW
        val sumExceptLast = colWidths.dropLast(1).sum()
        colWidths[colWidths.lastIndex] = totalW - sumExceptLast

        val colX = FloatArray(colWidths.size + 1)
        colX[0] = MARGIN_X
        for (i in colWidths.indices) colX[i + 1] = colX[i] + colWidths[i]

        val hdrH1 = 17f
        val hdrH2 = 19f
        val hdrTotalH = hdrH1 + hdrH2

        val fillLight = Paint().apply { color = COLOR_LIGHT_HDR; style = Paint.Style.FILL }
        val fillNavy = Paint().apply { color = COLOR_NAVY; style = Paint.Style.FILL }
        val fillAlt = Paint().apply { color = COLOR_SUB_BG; style = Paint.Style.FILL }
        val borderP = Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f; style = Paint.Style.STROKE }
        val boldBorderP = Paint().apply { color = COLOR_DARK_BORDER; strokeWidth = 1.3f; style = Paint.Style.STROKE }

        val hdrTextDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val hdrTextWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val smallSubP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 6.8f
            textAlign = Paint.Align.CENTER
        }

        // Draw Table Header
        canvas.drawRect(colX[0], tableTop, colX[3], tableTop + hdrTotalH, fillLight)
        canvas.drawRect(colX[3], tableTop, colX[11], tableTop + hdrH1, fillNavy)
        canvas.drawRect(colX[11], tableTop, colX[14], tableTop + hdrTotalH, fillLight)

        // Merged header labels
        canvas.drawText("कक्षा", (colX[0] + colX[1]) / 2f, tableTop + 21f, hdrTextDark)
        canvas.drawText("विषय", (colX[1] + colX[2]) / 2f, tableTop + 21f, hdrTextDark)
        canvas.drawText("दर्ज संख्या", (colX[2] + colX[3]) / 2f, tableTop + 21f, hdrTextDark)
        canvas.drawText("ग्रेडवार विद्यार्थी संख्या", (colX[3] + colX[11]) / 2f, tableTop + 12f, hdrTextWhite)
        canvas.drawText("अनुपस्थित", (colX[11] + colX[12]) / 2f, tableTop + 21f, hdrTextDark)
        canvas.drawText("योग", (colX[12] + colX[13]) / 2f, tableTop + 16f, hdrTextDark)
        canvas.drawText("= दर्ज संख्या", (colX[12] + colX[13]) / 2f, tableTop + 27f, smallSubP)
        canvas.drawText("विषय शिक्षक", (colX[13] + colX[14]) / 2f, tableTop + 16f, hdrTextDark)
        canvas.drawText("के हस्ताक्षर", (colX[13] + colX[14]) / 2f, tableTop + 27f, hdrTextDark)

        // Colored A+..E sub-headers
        PRATIBHA_GRADE_ORDER.forEachIndexed { idx, grade ->
            val ci = 3 + idx
            val gp = Paint().apply { color = gradeHeaderColor(grade); style = Paint.Style.FILL }
            canvas.drawRect(colX[ci], tableTop + hdrH1, colX[ci + 1], tableTop + hdrTotalH, gp)
            canvas.drawText(grade, (colX[ci] + colX[ci + 1]) / 2f, tableTop + hdrH1 + 13f, hdrTextWhite)
            canvas.drawRect(colX[ci], tableTop + hdrH1, colX[ci + 1], tableTop + hdrTotalH, borderP)
        }

        // Header vertical dividers & outer box
        for (ci in listOf(1, 2, 3, 11, 12, 13)) {
            canvas.drawLine(colX[ci], tableTop, colX[ci], tableTop + hdrTotalH, borderP)
        }
        canvas.drawRect(colX[0], tableTop, colX[14], tableTop + hdrTotalH, boldBorderP)

        // 26 data rows (4+4+6+6+6) fit comfortably in ~370pt => ~14.0pt each
        val rowH = 14.0f
        var y = tableTop + hdrTotalH

        val cellCenterP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 8.2f
            textAlign = Paint.Align.CENTER
        }
        val cellLeftP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 8.2f
            textAlign = Paint.Align.LEFT
        }
        val classMergedP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val grouped = report.classSubjectRows.groupBy { it.className }
        for (cls in PRATIBHA_SCHOOL_SUMMARY_CLASSES) {
            val rows = grouped[cls].orEmpty()
            if (rows.isEmpty()) continue
            val blockTop = y
            val blockBottom = blockTop + rows.size * rowH

            // Light tint on merged Class cell
            canvas.drawRect(colX[0], blockTop, colX[1], blockBottom, fillAlt)

            rows.forEachIndexed { idx, row ->
                val ry = blockTop + idx * rowH
                if (idx % 2 == 1) {
                    canvas.drawRect(colX[1], ry, colX[14], ry + rowH, fillAlt)
                }
                // Subtle ice-blue highlight on योग = दर्ज संख्या column matching uploaded Format 1 PDF
                canvas.drawRect(colX[12], ry, colX[13], ry + rowH, Paint().apply {
                    color = Color.rgb(237, 245, 250)
                    style = Paint.Style.FILL
                })
                val textY = ry + 10.2f
                canvas.drawText(row.subjectHi, colX[1] + 5f, textY, cellLeftP)
                if (row.enrolledCount > 0) {
                    canvas.drawText("${row.enrolledCount}", (colX[2] + colX[3]) / 2f, textY, cellCenterP)
                }
                if (row.hasSheetData) {
                    PRATIBHA_GRADE_ORDER.forEachIndexed { gi, g ->
                        val v = row.counts.countFor(g)
                        canvas.drawText("$v", (colX[3 + gi] + colX[4 + gi]) / 2f, textY, cellCenterP)
                    }
                    canvas.drawText("${row.counts.absentCount}", (colX[11] + colX[12]) / 2f, textY, cellCenterP)
                    canvas.drawText("${row.rowTotalSum}", (colX[12] + colX[13]) / 2f, textY, cellCenterP)
                }
                // Row horizontal border (columns 1..14)
                canvas.drawLine(colX[1], ry + rowH, colX[14], ry + rowH, borderP)
            }

            // Draw merged class label vertically centered
            canvas.drawText(cls, (colX[0] + colX[1]) / 2f, (blockTop + blockBottom) / 2f + 4f, classMergedP)

            // Vertical cell borders across block
            for (ci in 1 until colX.size - 1) {
                canvas.drawLine(colX[ci], blockTop, colX[ci], blockBottom, borderP)
            }
            // Strong navy divider after each class group
            canvas.drawLine(colX[0], blockBottom, colX[14], blockBottom, boldBorderP)
            y = blockBottom
        }

        // Outer table border
        canvas.drawRect(colX[0], tableTop + hdrTotalH, colX[14], y, borderP)

        // Signature block at bottom
        drawFourSignatures(canvas, PAGE_H - 54f)
    }

    private fun drawCumulativeSummaryPage(
        canvas: Canvas,
        logoBmp: Bitmap?,
        meta: PratibhaSummaryPdfMeta,
        report: PratibhaSchoolGradeSummaryReport
    ) {
        var y = drawCommonHeader(
            canvas = canvas,
            logoBmp = logoBmp,
            titleHi = "प्रतिभा पर्व ${meta.examYear} : विद्यालय का संचयी ग्रेड सारांश",
            meta = meta
        )

        val sectionHdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sectionSubP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 9.5f
        }

        // Section क
        canvas.drawText("क. कक्षावार संचयी ग्रेड सारांश", MARGIN_X, y + 11f, sectionHdrP)
        y += 18f

        val totalW = PAGE_W - 2f * MARGIN_X // 794f
        // 11 columns: कक्षा, दर्ज विद्यार्थी, A+..E (8), अनुपस्थित
        val colW = floatArrayOf(66f, 88f, 70f, 70f, 70f, 70f, 70f, 70f, 70f, 70f, 80f)
        val diff = totalW - colW.sum()
        colW[colW.lastIndex] += diff
        val colX = FloatArray(colW.size + 1)
        colX[0] = MARGIN_X
        for (i in colW.indices) colX[i + 1] = colX[i] + colW[i]

        val fillLight = Paint().apply { color = COLOR_LIGHT_HDR; style = Paint.Style.FILL }
        val fillNavy = Paint().apply { color = COLOR_NAVY; style = Paint.Style.FILL }
        val fillAlt = Paint().apply { color = COLOR_SUB_BG; style = Paint.Style.FILL }
        val borderP = Paint().apply { color = COLOR_BORDER; strokeWidth = 0.7f; style = Paint.Style.STROKE }
        val boldBorderP = Paint().apply { color = COLOR_DARK_BORDER; strokeWidth = 1.4f; style = Paint.Style.STROKE }

        val hdrDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val hdrWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val h1 = 18f
        val h2 = 20f
        val hTot = h1 + h2

        canvas.drawRect(colX[0], y, colX[2], y + hTot, fillLight)
        canvas.drawRect(colX[2], y, colX[10], y + h1, fillNavy)
        canvas.drawRect(colX[10], y, colX[11], y + hTot, fillLight)

        canvas.drawText("कक्षा", (colX[0] + colX[1]) / 2f, y + 23f, hdrDark)
        canvas.drawText("दर्ज विद्यार्थी", (colX[1] + colX[2]) / 2f, y + 23f, hdrDark)
        canvas.drawText("ग्रेडवार विद्यार्थी संख्या", (colX[2] + colX[10]) / 2f, y + 12.5f, hdrWhite)
        canvas.drawText("अनुपस्थित", (colX[10] + colX[11]) / 2f, y + 23f, hdrDark)

        PRATIBHA_GRADE_ORDER.forEachIndexed { idx, grade ->
            val ci = 2 + idx
            val gp = Paint().apply { color = gradeHeaderColor(grade); style = Paint.Style.FILL }
            canvas.drawRect(colX[ci], y + h1, colX[ci + 1], y + hTot, gp)
            canvas.drawText(grade, (colX[ci] + colX[ci + 1]) / 2f, y + h1 + 13.5f, hdrWhite)
            canvas.drawRect(colX[ci], y + h1, colX[ci + 1], y + hTot, borderP)
        }
        canvas.drawLine(colX[1], y, colX[1], y + hTot, borderP)
        canvas.drawLine(colX[2], y, colX[2], y + hTot, borderP)
        canvas.drawLine(colX[10], y, colX[10], y + hTot, borderP)
        canvas.drawRect(colX[0], y, colX[11], y + hTot, boldBorderP)
        y += hTot

        val rowH = 26f
        val classP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val numP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }
        val numBoldP = Paint(numP).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = COLOR_NAVY
        }

        val rowsWithTotal = report.cumulativeRows + report.cumulativeTotalRow
        rowsWithTotal.forEachIndexed { idx, row ->
            val isTotal = idx == rowsWithTotal.lastIndex
            if (isTotal) {
                canvas.drawRect(colX[0], y, colX[11], y + rowH, fillLight)
            } else if (idx % 2 == 1) {
                canvas.drawRect(colX[0], y, colX[11], y + rowH, fillAlt)
            }
            val ty = y + 17f
            canvas.drawText(row.className, (colX[0] + colX[1]) / 2f, ty, classP)
            val p = if (isTotal) numBoldP else numP
            if (row.enrolledCount > 0 || isTotal && row.hasData) {
                canvas.drawText("${row.enrolledCount}", (colX[1] + colX[2]) / 2f, ty, p)
            }
            if (row.hasData) {
                PRATIBHA_GRADE_ORDER.forEachIndexed { gi, g ->
                    canvas.drawText("${row.counts.countFor(g)}", (colX[2 + gi] + colX[3 + gi]) / 2f, ty, p)
                }
                canvas.drawText("${row.counts.absentCount}", (colX[10] + colX[11]) / 2f, ty, p)
            }
            for (ci in 1 until colX.size - 1) {
                canvas.drawLine(colX[ci], y, colX[ci], y + rowH, borderP)
            }
            if (isTotal) {
                canvas.drawLine(colX[0], y, colX[11], y, boldBorderP)
                canvas.drawRect(colX[0], y, colX[11], y + rowH, borderP)
            } else {
                canvas.drawRect(colX[0], y, colX[11], y + rowH, borderP)
            }
            y += rowH
        }

        // Section ख: ग्रेडिंग संरचना (कक्षा 4–8)
        y += 22f
        val titleKh = "ख. ग्रेडिंग संरचना "
        canvas.drawText(titleKh, MARGIN_X, y, sectionHdrP)
        canvas.drawText("(कक्षा 4–8)", MARGIN_X + sectionHdrP.measureText(titleKh), y, sectionSubP)
        y += 9f

        val gColW = FloatArray(9)
        gColW[0] = 122f
        val remW = (totalW - gColW[0]) / 8f
        for (i in 1..8) gColW[i] = remW
        val gColX = FloatArray(10)
        gColX[0] = MARGIN_X
        for (i in gColW.indices) gColX[i + 1] = gColX[i] + gColW[i]

        // Header row of Section ख
        val gh = 22f
        canvas.drawRect(gColX[0], y, gColX[1], y + gh, fillLight)
        canvas.drawText("ग्रेड", (gColX[0] + gColX[1]) / 2f, y + 14.5f, hdrDark)
        report.gradingStructure.forEachIndexed { idx, band ->
            val gp = Paint().apply { color = gradeHeaderColor(band.grade); style = Paint.Style.FILL }
            canvas.drawRect(gColX[idx + 1], y, gColX[idx + 2], y + gh, gp)
            canvas.drawText(band.grade, (gColX[idx + 1] + gColX[idx + 2]) / 2f, y + 14.5f, hdrWhite)
            canvas.drawRect(gColX[idx + 1], y, gColX[idx + 2], y + gh, borderP)
        }
        canvas.drawRect(gColX[0], y, gColX[1], y + gh, borderP)
        y += gh

        // Row 1: प्रतिशत अंक
        val r1H = 26f
        canvas.drawRect(gColX[0], y, gColX[1], y + r1H, fillLight)
        canvas.drawText("प्रतिशत अंक", (gColX[0] + gColX[1]) / 2f, y + 16.5f, hdrDark)
        val bandValP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_DARK
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        report.gradingStructure.forEachIndexed { idx, band ->
            canvas.drawText(band.percentLabelHi, (gColX[idx + 1] + gColX[idx + 2]) / 2f, y + 16.5f, bandValP)
            canvas.drawRect(gColX[idx + 1], y, gColX[idx + 2], y + r1H, borderP)
        }
        canvas.drawRect(gColX[0], y, gColX[1], y + r1H, borderP)
        y += r1H

        // Row 2: प्राप्तांक : कक्षा 4–5 (4 विषय · 240 में से)
        val r2H = 30f
        canvas.drawRect(gColX[0], y, gColX[1], y + r2H, fillLight)
        canvas.drawText("प्राप्तांक : कक्षा 4–5", gColX[0] + 6f, y + 13f, Paint(hdrDark).apply { textAlign = Paint.Align.LEFT; textSize = 8.4f })
        canvas.drawText("(4 विषय · 240 में से)", gColX[0] + 6f, y + 24f, Paint(sectionSubP).apply { textSize = 7.4f })
        report.gradingStructure.forEachIndexed { idx, band ->
            canvas.drawText(band.class45RangeLabel, (gColX[idx + 1] + gColX[idx + 2]) / 2f, y + 18.5f, bandValP)
            canvas.drawRect(gColX[idx + 1], y, gColX[idx + 2], y + r2H, borderP)
        }
        canvas.drawRect(gColX[0], y, gColX[1], y + r2H, borderP)
        y += r2H

        // Row 3: प्राप्तांक : कक्षा 6–8 (6 विषय · 360 में से)
        val r3H = 30f
        canvas.drawRect(gColX[0], y, gColX[1], y + r3H, fillLight)
        canvas.drawText("प्राप्तांक : कक्षा 6–8", gColX[0] + 6f, y + 13f, Paint(hdrDark).apply { textAlign = Paint.Align.LEFT; textSize = 8.4f })
        canvas.drawText("(6 विषय · 360 में से)", gColX[0] + 6f, y + 24f, Paint(sectionSubP).apply { textSize = 7.4f })
        report.gradingStructure.forEachIndexed { idx, band ->
            canvas.drawText(band.class68RangeLabel, (gColX[idx + 1] + gColX[idx + 2]) / 2f, y + 18.5f, bandValP)
            canvas.drawRect(gColX[idx + 1], y, gColX[idx + 2], y + r3H, borderP)
        }
        canvas.drawRect(gColX[0], y, gColX[1], y + r3H, borderP)

        // Signature block at bottom
        drawFourSignatures(canvas, PAGE_H - 58f)
    }
}
