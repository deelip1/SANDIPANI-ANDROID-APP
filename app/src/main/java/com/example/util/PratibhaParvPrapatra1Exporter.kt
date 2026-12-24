package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.formatPratibhaNumber
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Print (A3/A4 Landscape WebView CSS PrintManager), PDF (`PdfDocument`), and Excel (`.xlsx` with live formulas)
 * exporter for the official MP Pratibha Parv "शैक्षिक मूल्यांकन प्रपत्र-1" (Classes 6–8).
 */
object PratibhaParvPrapatra1Exporter {

    private const val A3_LANDSCAPE_W = 1191
    private const val A3_LANDSCAPE_H = 842
    private const val A4_LANDSCAPE_W = 842
    private const val A4_LANDSCAPE_H = 595

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    // =========================================================================
    // 1. PRINT-READY HTML WITH @page A3/A4 LANDSCAPE & DEVANAGARI FONT STACK
    // =========================================================================

    fun buildPrintableHtml(
        reports: List<Prapatra1SectionReport>,
        paperSize: Prapatra1PaperSize = Prapatra1PaperSize.A3_LANDSCAPE,
        auditContext: ExportAuditContext = ExportAuditContext()
    ): String {
        val pageRule = when (paperSize) {
            Prapatra1PaperSize.A3_LANDSCAPE -> "@page { size: A3 landscape; margin: 8mm; }"
            Prapatra1PaperSize.A4_LANDSCAPE_FIT -> "@page { size: A4 landscape; margin: 6mm; }"
        }
        val fontSizeCss = when (paperSize) {
            Prapatra1PaperSize.A3_LANDSCAPE -> "10.5px"
            Prapatra1PaperSize.A4_LANDSCAPE_FIT -> "8.8px"
        }
        val cellPadCss = when (paperSize) {
            Prapatra1PaperSize.A3_LANDSCAPE -> "3px 3px"
            Prapatra1PaperSize.A4_LANDSCAPE_FIT -> "2px 2px"
        }

        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE html>")
        sb.appendLine("<html lang=\"hi\">")
        sb.appendLine("<head>")
        sb.appendLine("<meta charset=\"UTF-8\">")
        sb.appendLine("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
        sb.appendLine("<title>शैक्षिक मूल्यांकन प्रपत्र-1</title>")
        sb.appendLine("<style>")
        sb.appendLine("@font-face { font-family: 'Noto Sans Devanagari'; src: url('file:///android_res/font/noto_sans_devanagari.ttf'); }")
        sb.appendLine(pageRule)
        sb.appendLine("* { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }")
        sb.appendLine("body { font-family: 'Noto Sans Devanagari', 'Mangal', sans-serif; color: #000000; background: #ffffff; margin: 0; padding: 6px; font-size: $fontSizeCss; line-height: 1.25; }")
        sb.appendLine(".sheet-section { page-break-after: always; break-after: page; }")
        sb.appendLine(".sheet-section:last-child { page-break-after: auto; break-after: auto; }")
        sb.appendLine(".hdr-top { display: flex; justify-content: space-between; align-items: flex-start; position: relative; margin-bottom: 2px; }")
        sb.appendLine(".hdr-left-spacer { width: 22%; }")
        sb.appendLine(".hdr-center { width: 56%; text-align: center; }")
        sb.appendLine(".hdr-right { width: 22%; text-align: right; font-weight: 700; font-size: 1.15em; }")
        sb.appendLine(".main-title { font-size: 1.45em; font-weight: 800; margin: 0; }")
        sb.appendLine(".subtitle { text-align: center; font-weight: 700; margin: 2px 0 6px; font-size: 1.02em; }")
        sb.appendLine(".meta-row { display: flex; justify-content: space-between; align-items: center; font-weight: 700; margin-bottom: 6px; padding: 3px 4px; border: 1px solid #000; background: #f8fafc; font-size: 1.03em; }")
        sb.appendLine("table { width: 100%; border-collapse: collapse; table-layout: fixed; }")
        sb.appendLine("thead { display: table-header-group; }")
        sb.appendLine("tr { break-inside: avoid; page-break-inside: avoid; }")
        sb.appendLine("th, td { border: 1px solid #000000; padding: $cellPadCss; text-align: center; vertical-align: middle; word-wrap: break-word; overflow-wrap: break-word; }")
        sb.appendLine("th { background: #f1f5f9; font-weight: 700; }")
        sb.appendLine("td.text-left { text-align: left; padding-left: 4px; }")
        sb.appendLine(".absent-text { color: #dc2626 !important; font-weight: 700; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }")
        sb.appendLine(".provisional-mark { font-style: italic; }")
        sb.appendLine(".footer-block { break-inside: avoid; page-break-inside: avoid; margin-top: 8px; }")
        sb.appendLine(".summary-table { width: 100%; border-collapse: collapse; margin-bottom: 8px; }")
        sb.appendLine(".summary-left-box { width: 28%; font-weight: 800; font-size: 1.05em; background: #f8fafc; }")
        sb.appendLine(".arrow-icon { font-size: 1.35em; font-weight: 900; margin-left: 6px; }")
        sb.appendLine(".notes-box { font-size: 0.96em; margin-top: 6px; line-height: 1.4; }")
        sb.appendLine(".notes-title { font-weight: 800; margin-bottom: 2px; }")
        sb.appendLine(".footnote-a3 { font-weight: 700; margin-top: 4px; }")
        sb.appendLine(".signatures { display: flex; justify-content: space-between; align-items: flex-end; margin-top: 28px; padding: 0 10px; font-weight: 700; font-size: 1.03em; }")
        sb.appendLine(".sig-col { text-align: center; min-width: 24%; padding-top: 18px; border-top: 1px solid #000; }")
        sb.appendLine("@media print { .print-hidden { display: none !important; } body { padding: 0; } }")
        sb.appendLine("</style>")
        sb.appendLine("</head>")
        sb.appendLine("<body>")

        reports.forEach { rep ->
            sb.appendLine("<section class=\"sheet-section\">")
            // Header
            sb.appendLine("<div class=\"hdr-top\">")
            sb.appendLine("<div class=\"hdr-left-spacer\"></div>")
            sb.appendLine("<div class=\"hdr-center\"><div class=\"main-title\">प्रतिभा पर्व सत्र ${escapeHtml(rep.academicSession)}</div></div>")
            sb.appendLine("<div class=\"hdr-right\">शैक्षिक मूल्यांकन प्रपत्र-1</div>")
            sb.appendLine("</div>")
            sb.appendLine("<div class=\"subtitle\">विद्यार्थीवार जानकारी (कक्षा-6 से 8 के लिए शाला स्तर पर भरकर रखा जाने वाला प्रपत्र)*</div>")
            sb.appendLine("<div class=\"meta-row\">")
            sb.appendLine("<span>कक्षा- ${escapeHtml(rep.className)} ${escapeHtml(rep.sectionName)}</span>")
            sb.appendLine("<span>शाला का नाम- ${escapeHtml(rep.schoolNameHi)}</span>")
            sb.appendLine("<span>डाइस कोड- ${escapeHtml(rep.udiseCode)}</span>")
            sb.appendLine("</div>")

            // Main Student Table
            sb.appendLine("<table>")
            // Explicit column widths so zero horizontal overflow occurs on A3/A4 landscape
            sb.appendLine("<colgroup>")
            if (rep.showScholarNo) sb.appendLine("<col style=\"width: 5.5%;\">")
            sb.appendLine("<col style=\"width: 3.5%;\">")
            sb.appendLine("<col style=\"width: ${if (rep.showScholarNo) "13%" else "15%"};\">")
            sb.appendLine("<col style=\"width: ${if (rep.showScholarNo) "12%" else "14%"};\">")
            repeat(6) {
                sb.appendLine("<col style=\"width: 4.9%;\">")
                sb.appendLine("<col style=\"width: 4.1%;\">")
            }
            sb.appendLine("<col style=\"width: ${if (rep.showScholarNo) "6.5%" else "7.5%"};\">")
            sb.appendLine("<col style=\"width: ${if (rep.showScholarNo) "5.5%" else "6.5%"};\">")
            sb.appendLine("</colgroup>")

            sb.appendLine("<thead>")
            sb.appendLine("<tr>")
            if (rep.showScholarNo) sb.appendLine("<th rowspan=\"2\">स्कॉलर नं.</th>")
            sb.appendLine("<th rowspan=\"2\">क्र.</th>")
            sb.appendLine("<th rowspan=\"2\">विद्यार्थी का नाम</th>")
            sb.appendLine("<th rowspan=\"2\">पिता का नाम</th>")
            rep.subjects.forEach { sub ->
                sb.appendLine("<th colspan=\"2\">${escapeHtml(sub.displayLabelHi)} (अ.अं.-${formatPratibhaNumber(sub.maxMarks)})</th>")
            }
            sb.appendLine("<th>महायोग (अ.अं.-${formatPratibhaNumber(rep.configuredGrandMaxMarks)})</th>")
            sb.appendLine("<th rowspan=\"2\">समेकित ग्रेड</th>")
            sb.appendLine("</tr>")
            sb.appendLine("<tr>")
            repeat(6) {
                sb.appendLine("<th>प्राप्तांक</th><th>ग्रेड</th>")
            }
            sb.appendLine("<th>कुल प्राप्तांक</th>")
            sb.appendLine("</tr>")
            sb.appendLine("</thead>")

            sb.appendLine("<tbody>")
            if (rep.rows.isEmpty()) {
                val totalCols = (if (rep.showScholarNo) 18 else 17)
                sb.appendLine("<tr><td colspan=\"$totalCols\" style=\"padding: 16px;\">इस कक्षा व सेक्शन में कोई विद्यार्थी दर्ज नहीं है।</td></tr>")
            } else {
                rep.rows.forEach { row ->
                    sb.appendLine("<tr>")
                    if (rep.showScholarNo) {
                        sb.appendLine("<td>${escapeHtml(row.scholarNo)}</td>")
                    }
                    sb.appendLine("<td>${row.serialNumber}</td>")
                    sb.appendLine("<td class=\"text-left\">${escapeHtml(row.studentName)}</td>")
                    sb.appendLine("<td class=\"text-left\">${escapeHtml(row.fatherName)}</td>")
                    row.subjectCells.forEach { cell ->
                        if (cell.state == Prapatra1SubjectCellState.ABSENT) {
                            sb.appendLine("<td class=\"absent-text\">Absent</td>")
                            sb.appendLine("<td>—</td>")
                        } else {
                            sb.appendLine("<td>${escapeHtml(cell.marksDisplay)}</td>")
                            sb.appendLine("<td>${escapeHtml(cell.gradeDisplay)}</td>")
                        }
                    }
                    if (row.isOverallAbsent) {
                        sb.appendLine("<td class=\"absent-text\">Absent</td>")
                        sb.appendLine("<td>—</td>")
                    } else {
                        val totCls = if (row.isProvisionalTotal) " class=\"provisional-mark\"" else ""
                        val totText = if (row.isProvisionalTotal) "${row.totalDisplay}*" else row.totalDisplay
                        sb.appendLine("<td$totCls><strong>${escapeHtml(totText)}</strong></td>")
                        sb.appendLine("<td><strong>${escapeHtml(row.overallGrade)}</strong></td>")
                    }
                    sb.appendLine("</tr>")
                }
            }
            sb.appendLine("</tbody>")
            sb.appendLine("</table>")

            // Bottom Summary Table + Official Notes + 3-Column Signatures (kept together)
            sb.appendLine("<div class=\"footer-block\">")
            sb.appendLine("<table class=\"summary-table\">")
            sb.appendLine("<colgroup>")
            sb.appendLine("<col style=\"width: 22%;\">")
            sb.appendLine("<col style=\"width: 14%;\">")
            repeat(8) { sb.appendLine("<col style=\"width: 8%;\">") }
            sb.appendLine("</colgroup>")
            sb.appendLine("<tr>")
            sb.appendLine("<td rowspan=\"3\" class=\"summary-left-box\">ग्रेडवार बच्चों की संख्या <span class=\"arrow-icon\">&#8594;</span></td>")
            sb.appendLine("<th>ग्रेड</th>")
            PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.forEach { b ->
                sb.appendLine("<th>${escapeHtml(b.grade)}</th>")
            }
            sb.appendLine("</tr>")
            sb.appendLine("<tr>")
            sb.appendLine("<th>प्राप्तांक (प्रतिशत)</th>")
            PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.forEach { b ->
                sb.appendLine("<td>${escapeHtml(b.rangeLabelHi)}</td>")
            }
            sb.appendLine("</tr>")
            sb.appendLine("<tr>")
            sb.appendLine("<th>ग्रेडवार छात्रों की संख्या</th>")
            PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.forEach { b ->
                val valStr = if (rep.blankRegisterFormat) "" else "${rep.gradeCounts[b.grade] ?: 0}"
                sb.appendLine("<td><strong>$valStr</strong></td>")
            }
            sb.appendLine("</tr>")
            sb.appendLine("</table>")

            sb.appendLine("<div class=\"notes-box\">")
            sb.appendLine("<div class=\"notes-title\">नोट:-</div>")
            PratibhaParvPrapatra1Engine.OFFICIAL_NOTES.forEach { note ->
                sb.appendLine("<div>${escapeHtml(note)}</div>")
            }
            sb.appendLine("<div class=\"footnote-a3\">${escapeHtml(PratibhaParvPrapatra1Engine.OFFICIAL_FOOTNOTE_A3)}</div>")
            sb.appendLine("</div>")

            sb.appendLine("<div class=\"signatures\">")
            sb.appendLine("<div class=\"sig-col\">सत्यापनकर्ता अधिकारी के हस्ताक्षर</div>")
            sb.appendLine("<div class=\"sig-col\">प्रधानाध्यापक के हस्ताक्षर</div>")
            sb.appendLine("<div class=\"sig-col\">कक्षा शिक्षक के हस्ताक्षर</div>")
            sb.appendLine("</div>")
            sb.appendLine(
                DocumentVerificationHelper.buildWatermarkHtmlFooter(
                    documentType = "प्रपत्र-1 (${rep.className}-${rep.sectionName})",
                    audit = auditContext.copy(
                        documentScope = "Prapatra1|${rep.className}|${rep.sectionName}",
                        academicSession = rep.academicSession
                    )
                )
            )
            sb.appendLine("</div>") // footer-block
            sb.appendLine("</section>")
        }

        sb.appendLine("</body>")
        sb.appendLine("</html>")
        return sb.toString()
    }

    fun printViaWebView(
        context: Context,
        reports: List<Prapatra1SectionReport>,
        paperSize: Prapatra1PaperSize,
        jobTitle: String,
        auditContext: ExportAuditContext = ExportAuditContext(),
        onError: (String) -> Unit = {}
    ) {
        val html = buildPrintableHtml(reports, paperSize, auditContext)
        Handler(Looper.getMainLooper()).post {
            try {
                val activity = context.findActivity()
                if (activity == null) {
                    onError("प्रिंट डायलॉग खोलने के लिए सक्रिय स्क्रीन आवश्यक है।")
                    return@post
                }
                val webView = WebView(activity)
                webView.settings.allowFileAccess = true
                webView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        val pm = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                        if (pm == null) {
                            onError("PrintManager सेवा उपलब्ध नहीं है।")
                            return
                        }
                        val adapter = webView.createPrintDocumentAdapter(jobTitle)
                        val media = when (paperSize) {
                            Prapatra1PaperSize.A3_LANDSCAPE -> PrintAttributes.MediaSize.ISO_A3.asLandscape()
                            Prapatra1PaperSize.A4_LANDSCAPE_FIT -> PrintAttributes.MediaSize.ISO_A4.asLandscape()
                        }
                        val attrs = PrintAttributes.Builder()
                            .setMediaSize(media)
                            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                            .setMinMargins(PrintAttributes.Margins(200, 200, 200, 200))
                            .build()
                        pm.print(jobTitle, adapter, attrs)
                    }
                }
                webView.loadDataWithBaseURL("file:///android_res/", html, "text/html", "UTF-8", null)
            } catch (t: Throwable) {
                // Graceful fallback to PdfDocument print if WebView fails on any device
                val pdfRes = generatePdf(context, reports, paperSize)
                pdfRes.onSuccess { art ->
                    LowAttendanceExportHelper.printPdfArtifact(context, art, jobTitle)
                }.onFailure {
                    onError("प्रिंट प्रारंभ करने में त्रुटि: ${t.localizedMessage}")
                }
            }
        }
    }

    // =========================================================================
    // 2. OFFLINE VECTOR PDF GENERATOR (A3 LANDSCAPE / A4 LANDSCAPE FIT)
    // =========================================================================

    fun generatePdf(
        context: Context,
        reports: List<Prapatra1SectionReport>,
        paperSize: Prapatra1PaperSize = Prapatra1PaperSize.A3_LANDSCAPE,
        auditContext: ExportAuditContext = ExportAuditContext()
    ): Result<ExportedArtifact> = runCatching {
        val pageW = if (paperSize == Prapatra1PaperSize.A3_LANDSCAPE) A3_LANDSCAPE_W else A4_LANDSCAPE_W
        val pageH = if (paperSize == Prapatra1PaperSize.A3_LANDSCAPE) A3_LANDSCAPE_H else A4_LANDSCAPE_H
        val scale = pageW.toFloat() / A3_LANDSCAPE_W.toFloat()

        val devanagariRegular = runCatching {
            ResourcesCompat.getFont(context, R.font.noto_sans_devanagari)
        }.getOrNull() ?: Typeface.DEFAULT
        val devanagariBold = Typeface.create(devanagariRegular, Typeface.BOLD)

        val doc = PdfDocument()
        var pageNum = 1

        for (report in reports) {
            val rowsPerPage = if (paperSize == Prapatra1PaperSize.A3_LANDSCAPE) 24 else 20
            val footerNeededHeight = 178f * scale
            val slices: List<List<Prapatra1StudentRow>> = if (report.rows.isEmpty()) {
                listOf(emptyList())
            } else {
                report.rows.chunked(rowsPerPage)
            }

            slices.forEachIndexed { sliceIdx, slice ->
                val isLastSlice = sliceIdx == slices.lastIndex
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                val canTryFooterInline = isLastSlice
                val endY = drawPrapatra1Page(
                    canvas = canvas,
                    pageW = pageW.toFloat(),
                    pageH = pageH.toFloat(),
                    scale = scale,
                    regularTf = devanagariRegular,
                    boldTf = devanagariBold,
                    report = report,
                    slice = slice,
                    drawFooterOnThisPage = canTryFooterInline,
                    continuationLabel = if (slices.size > 1) " (पृष्ठ ${sliceIdx + 1}/${slices.size})" else ""
                )
                doc.finishPage(page)

                val footerDidNotFitInline = isLastSlice && (endY + footerNeededHeight > pageH - 10f * scale)
                if (footerDidNotFitInline) {
                    val fPageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create()
                    val fPage = doc.startPage(fPageInfo)
                    val startY = drawHeaderOnly(
                        canvas = fPage.canvas,
                        pageW = pageW.toFloat(),
                        scale = scale,
                        regularTf = devanagariRegular,
                        boldTf = devanagariBold,
                        report = report,
                        continuationLabel = " (सारांश एवं हस्ताक्षर)"
                    )
                    drawFooterBlock(
                        canvas = fPage.canvas,
                        pageW = pageW.toFloat(),
                        startY = startY + 12f * scale,
                        scale = scale,
                        regularTf = devanagariRegular,
                        boldTf = devanagariBold,
                        report = report,
                        auditContext = auditContext
                    )
                    DocumentVerificationHelper.drawCanvasWatermarkFooter(
                        canvas = fPage.canvas,
                        pageWidth = pageW.toFloat(),
                        baselineY = pageH - 8f * scale,
                        scale = scale,
                        typeface = devanagariRegular,
                        documentType = "प्रपत्र-1 (${report.className}-${report.sectionName})",
                        audit = auditContext.copy(
                            documentScope = "Prapatra1|${report.className}|${report.sectionName}",
                            academicSession = report.academicSession
                        )
                    )
                    doc.finishPage(fPage)
                }
            }
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val labelTag = if (reports.size == 1) {
            val r = reports.first()
            "Class${r.className}_${r.sectionName}"
        } else {
            "Batch_Class6to8_${reports.size}Sections"
        }
        val sizeTag = if (paperSize == Prapatra1PaperSize.A3_LANDSCAPE) "A3" else "A4"
        val fileName = "PratibhaParv_Prapatra1_${labelTag}_${sizeTag}_$stamp.pdf"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(file = outFile, mimeType = "application/pdf", displayName = fileName)
    }

    private fun drawHeaderOnly(
        canvas: Canvas,
        pageW: Float,
        scale: Float,
        regularTf: Typeface,
        boldTf: Typeface,
        report: Prapatra1SectionReport,
        continuationLabel: String = ""
    ): Float {
        val marginX = 24f * scale
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 16.5f * scale
            typeface = boldTf
            textAlign = Paint.Align.CENTER
        }
        val rightTagP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11.5f * scale
            typeface = boldTf
            textAlign = Paint.Align.RIGHT
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.5f * scale
            typeface = boldTf
            textAlign = Paint.Align.CENTER
        }
        val metaP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.5f * scale
            typeface = boldTf
        }
        val boxBgP = Paint().apply { color = Color.rgb(248, 250, 252); style = Paint.Style.FILL }
        val borderP = Paint().apply { color = Color.BLACK; strokeWidth = 1f * scale; style = Paint.Style.STROKE }

        canvas.drawText("प्रतिभा पर्व सत्र ${report.academicSession}$continuationLabel", pageW / 2f, 28f * scale, titleP)
        canvas.drawText("शैक्षिक मूल्यांकन प्रपत्र-1", pageW - marginX, 26f * scale, rightTagP)
        canvas.drawText("विद्यार्थीवार जानकारी (कक्षा-6 से 8 के लिए शाला स्तर पर भरकर रखा जाने वाला प्रपत्र)*", pageW / 2f, 44f * scale, subP)

        val metaTop = 52f * scale
        val metaBot = 72f * scale
        canvas.drawRect(marginX, metaTop, pageW - marginX, metaBot, boxBgP)
        canvas.drawRect(marginX, metaTop, pageW - marginX, metaBot, borderP)

        val yMeta = metaTop + 14f * scale
        canvas.drawText("कक्षा- ${report.className} ${report.sectionName}", marginX + 8f * scale, yMeta, metaP)
        canvas.drawText("शाला का नाम- ${report.schoolNameHi}", pageW / 2f, yMeta, Paint(metaP).apply { textAlign = Paint.Align.CENTER })
        canvas.drawText("डाइस कोड- ${report.udiseCode}", pageW - marginX - 8f * scale, yMeta, Paint(metaP).apply { textAlign = Paint.Align.RIGHT })

        return metaBot + 8f * scale
    }

    private fun drawPrapatra1Page(
        canvas: Canvas,
        pageW: Float,
        pageH: Float,
        scale: Float,
        regularTf: Typeface,
        boldTf: Typeface,
        report: Prapatra1SectionReport,
        slice: List<Prapatra1StudentRow>,
        drawFooterOnThisPage: Boolean,
        continuationLabel: String
    ): Float {
        val marginX = 24f * scale
        val tableTop = drawHeaderOnly(canvas, pageW, scale, regularTf, boldTf, report, continuationLabel)
        val totalW = pageW - 2f * marginX

        // Compute dynamic column widths summing cleanly to totalW
        val rawWeights = buildList {
            if (report.showScholarNo) add(5.5f)
            add(3.5f) // क्र.
            add(if (report.showScholarNo) 13.0f else 15.0f) // विद्यार्थी का नाम
            add(if (report.showScholarNo) 12.0f else 14.0f) // पिता का नाम
            repeat(6) {
                add(4.9f) // प्राप्तांक
                add(4.1f) // ग्रेड
            }
            add(if (report.showScholarNo) 6.5f else 7.5f) // कुल प्राप्तांक
            add(if (report.showScholarNo) 5.5f else 6.5f) // वार्षिक ग्रेड
        }
        val weightSum = rawWeights.sum()
        val colW = rawWeights.map { (it / weightSum) * totalW }
        val colX = FloatArray(colW.size + 1)
        colX[0] = marginX
        for (i in colW.indices) colX[i + 1] = colX[i] + colW[i]

        val hdrBg = Paint().apply { color = Color.rgb(241, 245, 249); style = Paint.Style.FILL }
        val borderP = Paint().apply { color = Color.BLACK; strokeWidth = 0.85f * scale; style = Paint.Style.STROKE }
        val hdrCenterP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.4f * scale
            typeface = boldTf
            textAlign = Paint.Align.CENTER
        }
        val subHdrCenterP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.6f * scale
            typeface = boldTf
            textAlign = Paint.Align.CENTER
        }
        val cellCenterP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.6f * scale
            typeface = regularTf
            textAlign = Paint.Align.CENTER
        }
        val cellLeftP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.4f * scale
            typeface = regularTf
            textAlign = Paint.Align.LEFT
        }
        val absentP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 38, 38)
            textSize = 8.0f * scale
            typeface = boldTf
            textAlign = Paint.Align.CENTER
        }
        val boldCenterP = Paint(cellCenterP).apply { typeface = boldTf }

        val h1 = 22f * scale
        val h2 = 16f * scale
        val hTot = h1 + h2
        canvas.drawRect(colX[0], tableTop, colX.last(), tableTop + hTot, hdrBg)

        var ci = 0
        if (report.showScholarNo) {
            drawCenteredTwoLine(canvas, "स्कॉलर", "नं.", (colX[ci] + colX[ci + 1]) / 2f, tableTop + 16f * scale, 10f * scale, hdrCenterP)
            canvas.drawRect(colX[ci], tableTop, colX[ci + 1], tableTop + hTot, borderP)
            ci++
        }
        canvas.drawText("क्र.", (colX[ci] + colX[ci + 1]) / 2f, tableTop + 22f * scale, hdrCenterP)
        canvas.drawRect(colX[ci], tableTop, colX[ci + 1], tableTop + hTot, borderP)
        ci++

        canvas.drawText("विद्यार्थी का नाम", (colX[ci] + colX[ci + 1]) / 2f, tableTop + 22f * scale, hdrCenterP)
        canvas.drawRect(colX[ci], tableTop, colX[ci + 1], tableTop + hTot, borderP)
        ci++

        canvas.drawText("पिता का नाम", (colX[ci] + colX[ci + 1]) / 2f, tableTop + 22f * scale, hdrCenterP)
        canvas.drawRect(colX[ci], tableTop, colX[ci + 1], tableTop + hTot, borderP)
        ci++

        report.subjects.forEach { sub ->
            val leftX = colX[ci]
            val midX = colX[ci + 1]
            val rightX = colX[ci + 2]
            val cx = (leftX + rightX) / 2f
            val maxStr = "(अ.अं.-${formatPratibhaNumber(sub.maxMarks)})"
            drawCenteredTwoLine(canvas, sub.displayLabelHi, maxStr, cx, tableTop + 9.5f * scale, 9.5f * scale, subHdrCenterP)
            canvas.drawRect(leftX, tableTop, rightX, tableTop + h1, borderP)
            canvas.drawText("प्राप्तांक", (leftX + midX) / 2f, tableTop + h1 + 11f * scale, subHdrCenterP)
            canvas.drawText("ग्रेड", (midX + rightX) / 2f, tableTop + h1 + 11f * scale, subHdrCenterP)
            canvas.drawRect(leftX, tableTop + h1, midX, tableTop + hTot, borderP)
            canvas.drawRect(midX, tableTop + h1, rightX, tableTop + hTot, borderP)
            ci += 2
        }

        // महायोग + कुल प्राप्तांक
        val totL = colX[ci]
        val totR = colX[ci + 1]
        drawCenteredTwoLine(canvas, "महायोग", "(अ.अं.-${formatPratibhaNumber(report.configuredGrandMaxMarks)})", (totL + totR) / 2f, tableTop + 9.5f * scale, 9.5f * scale, subHdrCenterP)
        canvas.drawRect(totL, tableTop, totR, tableTop + h1, borderP)
        canvas.drawText("कुल प्राप्तांक", (totL + totR) / 2f, tableTop + h1 + 11f * scale, subHdrCenterP)
        canvas.drawRect(totL, tableTop + h1, totR, tableTop + hTot, borderP)
        ci++

        // समेकित ग्रेड
        val grL = colX[ci]
        val grR = colX[ci + 1]
        drawCenteredTwoLine(canvas, "समेकित", "ग्रेड", (grL + grR) / 2f, tableTop + 16f * scale, 10f * scale, hdrCenterP)
        canvas.drawRect(grL, tableTop, grR, tableTop + hTot, borderP)

        var y = tableTop + hTot
        val rowH = 19.5f * scale
        for (row in slice) {
            val ty = y + 13.5f * scale
            var rci = 0
            if (report.showScholarNo) {
                canvas.drawText(row.scholarNo.take(10), (colX[rci] + colX[rci + 1]) / 2f, ty, cellCenterP)
                canvas.drawRect(colX[rci], y, colX[rci + 1], y + rowH, borderP)
                rci++
            }
            canvas.drawText("${row.serialNumber}", (colX[rci] + colX[rci + 1]) / 2f, ty, cellCenterP)
            canvas.drawRect(colX[rci], y, colX[rci + 1], y + rowH, borderP)
            rci++

            val stuMaxW = colW[rci] - 6f * scale
            canvas.drawText(fitText(row.studentName, cellLeftP, stuMaxW), colX[rci] + 3f * scale, ty, cellLeftP)
            canvas.drawRect(colX[rci], y, colX[rci + 1], y + rowH, borderP)
            rci++

            val fatMaxW = colW[rci] - 6f * scale
            canvas.drawText(fitText(row.fatherName, cellLeftP, fatMaxW), colX[rci] + 3f * scale, ty, cellLeftP)
            canvas.drawRect(colX[rci], y, colX[rci + 1], y + rowH, borderP)
            rci++

            row.subjectCells.forEach { cell ->
                val mCx = (colX[rci] + colX[rci + 1]) / 2f
                if (cell.state == Prapatra1SubjectCellState.ABSENT) {
                    canvas.drawText("Absent", mCx, ty, absentP)
                } else if (cell.marksDisplay.isNotBlank()) {
                    canvas.drawText(cell.marksDisplay, mCx, ty, cellCenterP)
                }
                canvas.drawRect(colX[rci], y, colX[rci + 1], y + rowH, borderP)
                rci++

                val gCx = (colX[rci] + colX[rci + 1]) / 2f
                if (cell.gradeDisplay.isNotBlank()) {
                    canvas.drawText(cell.gradeDisplay, gCx, ty, cellCenterP)
                }
                canvas.drawRect(colX[rci], y, colX[rci + 1], y + rowH, borderP)
                rci++
            }

            // कुल प्राप्तांक
            val totCx = (colX[rci] + colX[rci + 1]) / 2f
            if (row.isOverallAbsent) {
                canvas.drawText("Absent", totCx, ty, absentP)
            } else if (row.totalDisplay.isNotBlank()) {
                val lbl = if (row.isProvisionalTotal) "${row.totalDisplay}*" else row.totalDisplay
                canvas.drawText(lbl, totCx, ty, boldCenterP)
            }
            canvas.drawRect(colX[rci], y, colX[rci + 1], y + rowH, borderP)
            rci++

            // वार्षिक ग्रेड
            val ovCx = (colX[rci] + colX[rci + 1]) / 2f
            if (row.overallGrade.isNotBlank()) {
                canvas.drawText(row.overallGrade, ovCx, ty, boldCenterP)
            }
            canvas.drawRect(colX[rci], y, colX[rci + 1], y + rowH, borderP)
            y += rowH
        }

        if (drawFooterOnThisPage && y + 178f * scale <= pageH - 10f * scale) {
            drawFooterBlock(canvas, pageW, y + 10f * scale, scale, regularTf, boldTf, report)
        }
        DocumentVerificationHelper.drawCanvasWatermarkFooter(
            canvas = canvas,
            pageWidth = pageW,
            baselineY = pageH - 8f * scale,
            scale = scale,
            typeface = regularTf,
            documentType = "प्रपत्र-1 (${report.className}-${report.sectionName})",
            audit = ExportAuditContext(
                documentScope = "Prapatra1|${report.className}|${report.sectionName}",
                academicSession = report.academicSession
            )
        )
        return y
    }

    private fun drawFooterBlock(
        canvas: Canvas,
        pageW: Float,
        startY: Float,
        scale: Float,
        regularTf: Typeface,
        boldTf: Typeface,
        report: Prapatra1SectionReport,
        auditContext: ExportAuditContext = ExportAuditContext()
    ) {
        val marginX = 24f * scale
        val totalW = pageW - 2f * marginX
        val weights = floatArrayOf(22f, 14f, 8f, 8f, 8f, 8f, 8f, 8f, 8f, 8f)
        val colX = FloatArray(11)
        colX[0] = marginX
        weights.forEachIndexed { idx, w -> colX[idx + 1] = colX[idx] + (w / 100f) * totalW }

        val borderP = Paint().apply { color = Color.BLACK; strokeWidth = 0.85f * scale; style = Paint.Style.STROKE }
        val hdrBg = Paint().apply { color = Color.rgb(248, 250, 252); style = Paint.Style.FILL }
        val boldCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.0f * scale
            typeface = boldTf
            textAlign = Paint.Align.CENTER
        }
        val normCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.4f * scale
            typeface = regularTf
            textAlign = Paint.Align.CENTER
        }
        val noteP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.4f * scale
            typeface = regularTf
        }
        val noteBoldP = Paint(noteP).apply { typeface = boldTf }

        val r1H = 18f * scale
        val r2H = 18f * scale
        val r3H = 20f * scale
        val totH = r1H + r2H + r3H

        canvas.drawRect(colX[0], startY, colX[1], startY + totH, hdrBg)
        canvas.drawRect(colX[0], startY, colX[1], startY + totH, borderP)
        canvas.drawText("ग्रेडवार बच्चों की संख्या →", (colX[0] + colX[1]) / 2f, startY + totH / 2f + 3f * scale, boldCenter)

        val rowLabels = listOf("ग्रेड", "प्राप्तांक (प्रतिशत)", "ग्रेडवार छात्रों की संख्या")
        val rowYStarts = floatArrayOf(startY, startY + r1H, startY + r1H + r2H)
        val rowHeights = floatArrayOf(r1H, r2H, r3H)

        for (ri in 0..2) {
            val ry = rowYStarts[ri]
            val rh = rowHeights[ri]
            canvas.drawRect(colX[1], ry, colX[2], ry + rh, hdrBg)
            canvas.drawRect(colX[1], ry, colX[2], ry + rh, borderP)
            canvas.drawText(rowLabels[ri], (colX[1] + colX[2]) / 2f, ry + rh * 0.68f, boldCenter)

            PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.forEachIndexed { bi, band ->
                val cx = (colX[2 + bi] + colX[3 + bi]) / 2f
                canvas.drawRect(colX[2 + bi], ry, colX[3 + bi], ry + rh, borderP)
                val text = when (ri) {
                    0 -> band.grade
                    1 -> band.rangeLabelHi
                    else -> if (report.blankRegisterFormat) "" else "${report.gradeCounts[band.grade] ?: 0}"
                }
                val p = if (ri == 0 || ri == 2) boldCenter else normCenter
                canvas.drawText(text, cx, ry + rh * 0.68f, p)
            }
        }

        var ny = startY + totH + 14f * scale
        canvas.drawText("नोट:-", marginX, ny, noteBoldP)
        ny += 12f * scale
        PratibhaParvPrapatra1Engine.OFFICIAL_NOTES.forEach { n ->
            canvas.drawText(n, marginX, ny, noteP)
            ny += 11.5f * scale
        }
        canvas.drawText(PratibhaParvPrapatra1Engine.OFFICIAL_FOOTNOTE_A3, marginX, ny + 2f * scale, noteBoldP)

        val sigY = ny + 38f * scale
        val sigLineP = Paint().apply { color = Color.BLACK; strokeWidth = 0.9f * scale }
        val sigLabels = listOf(
            "सत्यापनकर्ता अधिकारी के हस्ताक्षर",
            "प्रधानाध्यापक के हस्ताक्षर",
            "कक्षा शिक्षक के हस्ताक्षर"
        )
        val segW = totalW / 3f
        sigLabels.forEachIndexed { idx, lbl ->
            val cx = marginX + segW * idx + segW / 2f
            canvas.drawLine(cx - 105f * scale, sigY - 14f * scale, cx + 105f * scale, sigY - 14f * scale, sigLineP)
            canvas.drawText(lbl, cx, sigY, boldCenter)
        }
    }

    private fun drawCenteredTwoLine(
        canvas: Canvas,
        line1: String,
        line2: String,
        cx: Float,
        topBaseline: Float,
        lineGap: Float,
        paint: Paint
    ) {
        canvas.drawText(line1, cx, topBaseline, paint)
        canvas.drawText(line2, cx, topBaseline + lineGap, paint)
    }

    private fun fitText(text: String, paint: Paint, maxWidth: Float): String {
        if (text.isBlank()) return ""
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    // =========================================================================
    // 3. EXCEL (.XLSX) WORKBOOK WITH DYNAMIC FORMULAS (SUM, GRADE IF, COUNTIF)
    // =========================================================================

    private data class XlsxCell(
        val value: String = "",
        val isNumeric: Boolean = false,
        val formula: String? = null,
        val styleIndex: Int = 1 // 0=default, 1=bordered, 2=header, 3=absentRed, 4=titleBold
    )

    fun generateExcelWorkbook(
        context: Context,
        reports: List<Prapatra1SectionReport>,
        auditContext: ExportAuditContext = ExportAuditContext()
    ): Result<ExportedArtifact> = runCatching {
        val sheets = mutableListOf<Triple<String, List<List<XlsxCell>>, List<String>>>()

        reports.forEach { rep ->
            val wsRows = mutableListOf<List<XlsxCell>>()
            val merges = mutableListOf<String>()
            val hasScholar = rep.showScholarNo
            val totalColCount = if (hasScholar) 18 else 17
            val lastCol = excelColName(totalColCount - 1)

            // Row 1: Main Title
            wsRows += listOf(
                XlsxCell("प्रतिभा पर्व सत्र ${rep.academicSession} — शैक्षिक मूल्यांकन प्रपत्र-1 (कक्षा-6 से 8)", styleIndex = 4)
            )
            merges += "A1:${lastCol}1"

            // Row 2: Metadata
            wsRows += listOf(
                XlsxCell("कक्षा- ${rep.className} ${rep.sectionName}", styleIndex = 2),
                XlsxCell("शाला का नाम- ${rep.schoolNameHi}", styleIndex = 2),
                XlsxCell("डाइस कोड- ${rep.udiseCode}", styleIndex = 2)
            )
            merges += "A2:C2"
            merges += "D2:N2"
            merges += "O2:${lastCol}2"

            // Row 3: Group Headers
            val r3 = MutableList(totalColCount) { XlsxCell("", styleIndex = 2) }
            var c = 0
            if (hasScholar) {
                r3[c] = XlsxCell("स्कॉलर नं.", styleIndex = 2)
                merges += "${excelColName(c)}3:${excelColName(c)}4"
                c++
            }
            r3[c] = XlsxCell("क्र.", styleIndex = 2)
            merges += "${excelColName(c)}3:${excelColName(c)}4"
            c++
            r3[c] = XlsxCell("विद्यार्थी का नाम", styleIndex = 2)
            merges += "${excelColName(c)}3:${excelColName(c)}4"
            c++
            r3[c] = XlsxCell("पिता का नाम", styleIndex = 2)
            merges += "${excelColName(c)}3:${excelColName(c)}4"
            c++

            val subjectMarksColLetters = mutableListOf<String>()
            rep.subjects.forEach { sub ->
                val cMarks = excelColName(c)
                val cGrade = excelColName(c + 1)
                subjectMarksColLetters += cMarks
                r3[c] = XlsxCell("${sub.displayLabelHi} (अ.अं.-${formatPratibhaNumber(sub.maxMarks)})", styleIndex = 2)
                merges += "${cMarks}3:${cGrade}3"
                c += 2
            }
            val totalMarksColLetter = excelColName(c)
            val overallGradeColLetter = excelColName(c + 1)
            r3[c] = XlsxCell("महायोग (अ.अं.-${formatPratibhaNumber(rep.configuredGrandMaxMarks)})", styleIndex = 2)
            r3[c + 1] = XlsxCell("समेकित ग्रेड", styleIndex = 2)
            merges += "${overallGradeColLetter}3:${overallGradeColLetter}4"
            wsRows += r3

            // Row 4: Sub-headers
            val r4 = MutableList(totalColCount) { XlsxCell("", styleIndex = 2) }
            var c4 = if (hasScholar) 4 else 3
            repeat(6) {
                r4[c4] = XlsxCell("प्राप्तांक", styleIndex = 2)
                r4[c4 + 1] = XlsxCell("ग्रेड", styleIndex = 2)
                c4 += 2
            }
            r4[c4] = XlsxCell("कुल प्राप्तांक", styleIndex = 2)
            wsRows += r4

            // Student Data Rows start at Row 5
            val firstDataRow = 5
            rep.rows.forEachIndexed { rIdx, stu ->
                val excelR = firstDataRow + rIdx
                val rowCells = mutableListOf<XlsxCell>()
                if (hasScholar) rowCells += XlsxCell(stu.scholarNo, styleIndex = 1)
                rowCells += XlsxCell("${stu.serialNumber}", isNumeric = true, styleIndex = 1)
                rowCells += XlsxCell(stu.studentName, styleIndex = 1)
                rowCells += XlsxCell(stu.fatherName, styleIndex = 1)

                val marksRefs = mutableListOf<String>()
                stu.subjectCells.forEachIndexed { sIdx, cell ->
                    val colL = subjectMarksColLetters[sIdx]
                    val cellRef = "$colL$excelR"
                    marksRefs += cellRef
                    val maxM = formatPratibhaNumber(cell.maxMarks)

                    when (cell.state) {
                        Prapatra1SubjectCellState.ABSENT -> {
                            rowCells += XlsxCell("Absent", styleIndex = 3)
                            rowCells += XlsxCell("—", formula = excelGradeFormula(cellRef, maxM), styleIndex = 1)
                        }
                        Prapatra1SubjectCellState.ENTERED -> {
                            rowCells += XlsxCell(cell.marksDisplay, isNumeric = true, styleIndex = 1)
                            rowCells += XlsxCell(cell.gradeDisplay, formula = excelGradeFormula(cellRef, maxM), styleIndex = 1)
                        }
                        Prapatra1SubjectCellState.MASKED -> {
                            rowCells += XlsxCell("—", styleIndex = 1)
                            rowCells += XlsxCell("—", styleIndex = 1)
                        }
                        Prapatra1SubjectCellState.EMPTY -> {
                            rowCells += XlsxCell("", styleIndex = 1)
                            rowCells += XlsxCell(
                                value = "",
                                formula = if (rep.blankRegisterFormat) null else excelGradeFormula(cellRef, maxM),
                                styleIndex = 1
                            )
                        }
                    }
                }

                // Dynamic Total & Overall Grade formulas
                val firstSubCol = subjectMarksColLetters.first()
                val lastSubGradeCol = excelColName(c4 - 1)
                val refsCsv = marksRefs.joinToString(",")
                val grandMaxExpr = if (rep.provisionalMode) {
                    rep.subjects.mapIndexed { idx, spec ->
                        "IF(ISNUMBER(${marksRefs[idx]}),${formatPratibhaNumber(spec.maxMarks)},0)"
                    }.joinToString("+")
                } else {
                    formatPratibhaNumber(rep.configuredGrandMaxMarks)
                }

                val totalFormula = if (rep.blankRegisterFormat) {
                    null
                } else if (rep.provisionalMode) {
                    "IF(AND(COUNTIF($firstSubCol$excelR:$lastSubGradeCol$excelR,\"Absent\")>0,COUNT($refsCsv)=0),\"Absent\",IF(COUNT($refsCsv)>0,SUM($refsCsv),\"—\"))"
                } else {
                    "IF(COUNT($refsCsv)=6,SUM($refsCsv),IF(AND(COUNTIF($firstSubCol$excelR:$lastSubGradeCol$excelR,\"Absent\")>0,OR(COUNT($refsCsv)=0,COUNT($refsCsv)+COUNTIF($firstSubCol$excelR:$lastSubGradeCol$excelR,\"Absent\")=6)),\"Absent\",\"—\"))"
                }

                val totStyle = if (stu.isOverallAbsent) 3 else 1
                rowCells += XlsxCell(
                    value = stu.totalDisplay,
                    isNumeric = stu.totalObtained != null && !stu.isOverallAbsent,
                    formula = totalFormula,
                    styleIndex = totStyle
                )

                val totalCellRef = "$totalMarksColLetter$excelR"
                val overallGradeFormula = if (rep.blankRegisterFormat) {
                    null
                } else {
                    "IF(OR($totalCellRef=\"\",$totalCellRef=\"Absent\",$totalCellRef=\"—\"),\"—\",${excelPctGradeCore("ROUND(($totalCellRef/($grandMaxExpr))*100,0)")})"
                }
                rowCells += XlsxCell(
                    value = stu.overallGrade,
                    formula = overallGradeFormula,
                    styleIndex = 1
                )

                wsRows += rowCells
            }

            val lastDataRow = firstDataRow + rep.rows.size - 1
            // Blank separator row + Bottom Summary Table (ग्रेडवार बच्चों की संख्या)
            wsRows += listOf(XlsxCell("", styleIndex = 0))
            val summaryStartRow = wsRows.size + 1

            val gradeOrder = PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS
            // Row: ग्रेडवार बच्चों की संख्या | ग्रेड | A+..E
            val sumRow1 = MutableList(11) { XlsxCell("", styleIndex = 2) }
            sumRow1[0] = XlsxCell("ग्रेडवार बच्चों की संख्या →", styleIndex = 2)
            sumRow1[2] = XlsxCell("ग्रेड", styleIndex = 2)
            merges += "A$summaryStartRow:B${summaryStartRow + 2}"
            gradeOrder.forEachIndexed { idx, b -> sumRow1[3 + idx] = XlsxCell(b.grade, styleIndex = 2) }
            wsRows += sumRow1

            // Row: प्राप्तांक (प्रतिशत)
            val sumRow2 = MutableList(11) { XlsxCell("", styleIndex = 1) }
            sumRow2[2] = XlsxCell("प्राप्तांक (प्रतिशत)", styleIndex = 2)
            gradeOrder.forEachIndexed { idx, b -> sumRow2[3 + idx] = XlsxCell(b.rangeLabelHi, styleIndex = 1) }
            wsRows += sumRow2

            // Row: ग्रेडवार छात्रों की संख्या with dynamic COUNTIF
            val sumRow3 = MutableList(11) { XlsxCell("", styleIndex = 1) }
            sumRow3[2] = XlsxCell("ग्रेडवार छात्रों की संख्या", styleIndex = 2)
            gradeOrder.forEachIndexed { idx, b ->
                val countVal = if (rep.blankRegisterFormat) "" else "${rep.gradeCounts[b.grade] ?: 0}"
                val countFormula = if (rep.blankRegisterFormat || rep.rows.isEmpty()) null
                else "COUNTIF($overallGradeColLetter$firstDataRow:$overallGradeColLetter$lastDataRow,\"${b.grade}\")"
                sumRow3[3 + idx] = XlsxCell(countVal, isNumeric = !rep.blankRegisterFormat, formula = countFormula, styleIndex = 1)
            }
            wsRows += sumRow3
            wsRows += listOf(
                XlsxCell(
                    DocumentVerificationHelper.buildWatermarkLine(
                        documentType = "प्रपत्र-1 (${rep.className}-${rep.sectionName})",
                        audit = auditContext.copy(
                            documentScope = "Prapatra1|${rep.className}|${rep.sectionName}",
                            academicSession = rep.academicSession
                        )
                    ),
                    styleIndex = 0
                )
            )

            val tabName = "Class_${rep.className}_${rep.sectionName}".take(31)
            sheets += Triple(tabName, wsRows, merges)
        }

        // Also append a Prapatra2_Helper worksheet summarizing subject-wise counts for the first/selected reports
        val p2Rows = mutableListOf<List<XlsxCell>>()
        p2Rows.add(
            listOf(
                "कक्षा-सेक्शन", "विषय", "पूर्णांक", "A+", "A", "B+", "B", "C+", "C", "D", "E", "अनुपस्थित (Absent)", "अपूर्ण", "कुल विद्यार्थी"
            ).map { XlsxCell(it, styleIndex = 2) }
        )
        reports.forEach { rep ->
            rep.prapatra2SubjectCounts.forEach { subRow ->
                p2Rows.add(
                    buildList {
                        add(XlsxCell("${rep.className}-${rep.sectionName}", styleIndex = 1))
                        add(XlsxCell(subRow.subjectLabelHi, styleIndex = 1))
                        add(XlsxCell(formatPratibhaNumber(subRow.maxMarks), isNumeric = true, styleIndex = 1))
                        PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.forEach { b ->
                            add(XlsxCell("${subRow.gradeCounts[b.grade] ?: 0}", isNumeric = true, styleIndex = 1))
                        }
                        add(XlsxCell("${subRow.absentCount}", isNumeric = true, styleIndex = 3))
                        add(XlsxCell("${subRow.incompleteCount}", isNumeric = true, styleIndex = 1))
                        add(XlsxCell("${subRow.totalCount}", isNumeric = true, styleIndex = 1))
                    }
                )
            }
        }
        sheets += Triple("Prapatra2_Helper", p2Rows, emptyList())

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val tag = if (reports.size == 1) {
            "Class${reports.first().className}_${reports.first().sectionName}"
        } else {
            "Batch_Class6to8"
        }
        val fileName = "PratibhaParv_Prapatra1_${tag}_$stamp.xlsx"
        val outFile = File(exportsDir(context), fileName)
        writeStyledXlsx(outFile, sheets)

        ExportedArtifact(
            file = outFile,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            displayName = fileName
        )
    }

    private fun excelPctGradeCore(pctExpr: String): String =
        "IF($pctExpr>85,\"A+\",IF($pctExpr>=76,\"A\",IF($pctExpr>=66,\"B+\",IF($pctExpr>=56,\"B\",IF($pctExpr>=51,\"C+\",IF($pctExpr>=46,\"C\",IF($pctExpr>=33,\"D\",\"E\")))))))"

    private fun excelGradeFormula(marksCellRef: String, maxMarksExpr: String): String =
        "IF(OR($marksCellRef=\"\",$marksCellRef=\"Absent\"),IF($marksCellRef=\"Absent\",\"—\",\"\"),${excelPctGradeCore("ROUND(($marksCellRef/$maxMarksExpr)*100,0)")})"

    private fun writeStyledXlsx(
        outFile: File,
        sheets: List<Triple<String, List<List<XlsxCell>>, List<String>>>
    ) {
        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun addEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            val contentTypeOverrides = sheets.indices.joinToString("\n") { i ->
                """  <Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
            }
            addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
$contentTypeOverrides
</Types>"""
            )
            addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            // Styles: 0=default, 1=bordered, 2=header shaded bold bordered, 3=red bold Absent bordered, 4=title bold
            addEntry(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="4">
    <font><sz val="11"/><name val="Noto Sans Devanagari"/></font>
    <font><b/><sz val="11"/><name val="Noto Sans Devanagari"/></font>
    <font><b/><sz val="11"/><color rgb="FFDC2626"/><name val="Noto Sans Devanagari"/></font>
    <font><b/><sz val="14"/><name val="Noto Sans Devanagari"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border><left style="thin"><color auto="1"/></left><right style="thin"><color auto="1"/></right><top style="thin"><color auto="1"/></top><bottom style="thin"><color auto="1"/></bottom><diagonal/></border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="5">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
  </cellXfs>
</styleSheet>"""
            )

            val sheetTags = sheets.mapIndexed { idx, (name, _, _) ->
                """    <sheet name="${xmlEscape(name.take(31))}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
            }.joinToString("\n")
            addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
$sheetTags
  </sheets>
</workbook>"""
            )

            val wbRels = buildString {
                sheets.indices.forEach { idx ->
                    appendLine("""  <Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>""")
                }
                appendLine("""  <Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
            }
            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$wbRels
</Relationships>"""
            )

            sheets.forEachIndexed { idx, (_, rows, merges) ->
                val sb = StringBuilder()
                sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
                sb.append("""<pageSetup paperSize="8" orientation="landscape"/>""")
                sb.append("""<sheetData>""")
                rows.forEachIndexed { rIdx, cols ->
                    val rNum = rIdx + 1
                    sb.append("""<row r="$rNum">""")
                    cols.forEachIndexed { cIdx, cell ->
                        val ref = "${excelColName(cIdx)}$rNum"
                        val sAttr = """ s="${cell.styleIndex}""""
                        when {
                            !cell.formula.isNullOrBlank() && cell.isNumeric && cell.value.toDoubleOrNull() != null -> {
                                sb.append("""<c r="$ref"$sAttr><f>${xmlEscape(cell.formula)}</f><v>${xmlEscape(cell.value)}</v></c>""")
                            }
                            !cell.formula.isNullOrBlank() -> {
                                sb.append("""<c r="$ref"$sAttr t="str"><f>${xmlEscape(cell.formula)}</f><v>${xmlEscape(cell.value)}</v></c>""")
                            }
                            cell.isNumeric && cell.value.toDoubleOrNull() != null -> {
                                sb.append("""<c r="$ref"$sAttr><v>${xmlEscape(cell.value)}</v></c>""")
                            }
                            else -> {
                                sb.append("""<c r="$ref"$sAttr t="inlineStr"><is><t>${xmlEscape(cell.value)}</t></is></c>""")
                            }
                        }
                    }
                    sb.append("</row>")
                }
                sb.append("</sheetData>")
                if (merges.isNotEmpty()) {
                    sb.append("""<mergeCells count="${merges.size}">""")
                    merges.forEach { m -> sb.append("""<mergeCell ref="$m"/>""") }
                    sb.append("</mergeCells>")
                }
                sb.append("</worksheet>")
                addEntry("xl/worksheets/sheet${idx + 1}.xml", sb.toString())
            }
        }
    }

    private fun excelColName(zeroBasedIndex: Int): String {
        var n = zeroBasedIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
