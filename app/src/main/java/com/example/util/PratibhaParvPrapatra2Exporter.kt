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
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Print (A4/A3 Landscape WebView CSS PrintManager), Vector PDF (`PdfDocument`), and multi-sheet
 * dynamic-formula Excel (`.xlsx`) exporter for MP Pratibha Parv **"शैक्षिक मूल्यांकन प्रपत्र-2"**.
 */
object PratibhaParvPrapatra2Exporter {

    private const val A4_LANDSCAPE_W = 842
    private const val A4_LANDSCAPE_H = 595
    private const val A3_LANDSCAPE_W = 1191
    private const val A3_LANDSCAPE_H = 842

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    // =========================================================================
    // 1. PRINT-READY HTML WITH @page A4/A3 LANDSCAPE & DEVANAGARI FONT STACK
    // =========================================================================

    fun buildPrintableHtml(
        report: Prapatra2Report,
        paperSize: Prapatra2PaperSize = Prapatra2PaperSize.A4_LANDSCAPE,
        expandSections: Boolean = false,
        includeTableB: Boolean = true,
        includeTableC: Boolean = false,
        showPercentageRow: Boolean = true,
        showRemedialColumns: Boolean = true,
        hideIncompleteIfZero: Boolean = true
    ): String {
        val pageRule = when (paperSize) {
            Prapatra2PaperSize.A4_LANDSCAPE -> "@page { size: A4 landscape; margin: 8mm; }"
            Prapatra2PaperSize.A3_LANDSCAPE -> "@page { size: A3 landscape; margin: 8mm; }"
        }
        val fontSizeCss = when (paperSize) {
            Prapatra2PaperSize.A4_LANDSCAPE -> "9.5px"
            Prapatra2PaperSize.A3_LANDSCAPE -> "11px"
        }
        val showIncCol = !hideIncompleteIfZero || report.tableAGrandTotal.incompleteCount > 0 || report.blankRegisterMode
        val bands = PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS
        val stamp = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.US).format(Date())

        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE html><html lang=\"hi\"><head><meta charset=\"UTF-8\">")
        sb.appendLine("<title>शैक्षिक मूल्यांकन प्रपत्र-2</title>")
        sb.appendLine("<style>")
        sb.appendLine("@font-face { font-family: 'Noto Sans Devanagari'; src: url('file:///android_res/font/noto_sans_devanagari.ttf'); }")
        sb.appendLine(pageRule)
        sb.appendLine("* { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }")
        sb.appendLine("body { font-family: 'Noto Sans Devanagari', 'Mangal', sans-serif; color: #000000; background: #ffffff; margin: 0; padding: 6px; font-size: $fontSizeCss; line-height: 1.25; }")
        sb.appendLine(".hdr-top { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 2px; }")
        sb.appendLine(".hdr-spacer { width: 22%; }")
        sb.appendLine(".hdr-center { width: 56%; text-align: center; }")
        sb.appendLine(".hdr-right { width: 22%; text-align: right; font-weight: 800; font-size: 1.15em; }")
        sb.appendLine(".main-title { font-size: 1.4em; font-weight: 800; margin: 0; }")
        sb.appendLine(".subtitle { text-align: center; font-weight: 700; margin: 2px 0 6px; font-size: 1.02em; }")
        sb.appendLine(".meta-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 4px 12px; border: 1px solid #000; background: #f8fafc; padding: 4px 8px; margin-bottom: 8px; font-weight: 700; }")
        sb.appendLine(".sec-heading { font-weight: 800; font-size: 1.08em; margin: 10px 0 4px; background: #eef2ff; border: 1px solid #000; padding: 3px 6px; }")
        sb.appendLine("table { width: 100%; border-collapse: collapse; margin-bottom: 8px; }")
        sb.appendLine("thead { display: table-header-group; }")
        sb.appendLine("tr, .summary-block, .signature-footer { break-inside: avoid; page-break-inside: avoid; }")
        sb.appendLine("th, td { border: 1px solid #000000; padding: 3px 4px; text-align: center; vertical-align: middle; }")
        sb.appendLine("th { background: #f1f5f9; font-weight: 700; }")
        sb.appendLine("td.text-left { text-align: left; padding-left: 6px; }")
        sb.appendLine("tr.section-subrow td { background: #fafafa; font-size: 0.94em; }")
        sb.appendLine("tr.grand-total td { background: #e2e8f0; font-weight: 800; }")
        sb.appendLine("tr.pct-row td { background: #f8fafc; font-style: italic; font-weight: 700; }")
        sb.appendLine(".absent-text { color: #dc2626 !important; font-weight: 800; }")
        sb.appendLine(".ok-badge { color: #166534; font-weight: 700; }")
        sb.appendLine(".footnote { font-weight: 700; margin: 4px 0 10px; font-size: 0.96em; }")
        sb.appendLine(".signatures { display: flex; justify-content: space-between; align-items: flex-end; margin-top: 26px; padding: 0 8px; font-weight: 700; }")
        sb.appendLine(".sig-col { text-align: center; min-width: 28%; padding-top: 18px; border-top: 1px solid #000; }")
        sb.appendLine(".gen-footer { text-align: right; font-size: 0.85em; color: #475569; margin-top: 8px; }")
        sb.appendLine("@media print { .print-hidden { display: none !important; } body { padding: 0; } }")
        sb.appendLine("</style></head><body>")

        // Header
        sb.appendLine("<div class=\"hdr-top\">")
        sb.appendLine("<div class=\"hdr-spacer\"></div>")
        sb.appendLine("<div class=\"hdr-center\"><div class=\"main-title\">प्रतिभा पर्व सत्र ${escapeHtml(report.academicSession)}</div></div>")
        sb.appendLine("<div class=\"hdr-right\">शैक्षिक मूल्यांकन प्रपत्र-2</div>")
        sb.appendLine("</div>")
        sb.appendLine("<div class=\"subtitle\">शाला स्तर पर संकलित कक्षावार एवं विषयवार ग्रेडवार जानकारी (कक्षा-6 से 8 — प्रपत्र-1 से स्वतः संकलित)</div>")

        // Metadata Bar
        sb.appendLine("<div class=\"meta-grid\">")
        sb.appendLine("<div>शाला का नाम: ${escapeHtml(report.metadata.schoolNameHi)}</div>")
        sb.appendLine("<div>डाइस कोड (UDISE): ${escapeHtml(report.metadata.udiseCode)}</div>")
        sb.appendLine("<div>विकासखंड / जिला: ${escapeHtml(report.metadata.blockName)} / ${escapeHtml(report.metadata.districtName)}</div>")
        sb.appendLine("<div>जन शिक्षा केन्द्र (संकुल): ${escapeHtml(report.metadata.clusterName.ifBlank { "—" })}</div>")
        sb.appendLine("<div>रिपोर्ट स्तर: ${escapeHtml(report.metadata.scopeLabelHi)}</div>")
        sb.appendLine("<div>मोड: ${if (report.blankRegisterMode) "रिक्त रजिस्टर प्रारूप" else if (report.provisionalMode) "अस्थायी पूर्णांक सहित" else "पूर्ण 6 विषय सत्यापित"}</div>")
        sb.appendLine("</div>")

        // Table A — Class-wise Consolidated Overall Summary
        if (report.hasTableAAccess) {
            sb.appendLine("<div class=\"summary-block\">")
            sb.appendLine("<div class=\"sec-heading\">तालिका (अ) — कक्षावार समेकित ग्रेडवार सारांश (मुख्य प्रपत्र-2)</div>")
            sb.appendLine("<table><thead><tr>")
            sb.appendLine("<th>${if (expandSections) "कक्षा / सेक्शन" else "कक्षा"}</th>")
            sb.appendLine("<th>कुल नामांकित</th>")
            sb.appendLine("<th>मूल्यांकन में उपस्थित (पूर्ण)</th>")
            sb.appendLine("<th class=\"absent-text\">अनुपस्थित</th>")
            if (showIncCol) sb.appendLine("<th>अपूर्ण / लंबित</th>")
            bands.forEach { b -> sb.appendLine("<th>${b.grade}</th>") }
            sb.appendLine("<th>ग्रेड योग (जांच)</th>")
            if (showRemedialColumns) {
                sb.appendLine("<th>A+ व A (%)</th>")
                sb.appendLine("<th>D व E (निदानात्मक)</th>")
            }
            sb.appendLine("</tr></thead><tbody>")

            fun appendTableARow(row: Prapatra2TableARow, extraClass: String = "") {
                val blank = report.blankRegisterMode
                sb.appendLine("<tr class=\"$extraClass\">")
                sb.appendLine("<td class=\"text-left\"><b>${escapeHtml(row.labelHi)}</b></td>")
                sb.appendLine("<td>${if (blank && row.enrolledCount == 0) "" else row.enrolledCount}</td>")
                sb.appendLine("<td>${if (blank) "" else row.appearedCount}</td>")
                sb.appendLine("<td class=\"absent-text\">${if (blank) "" else row.absentCount}</td>")
                if (showIncCol) sb.appendLine("<td>${if (blank) "" else row.incompleteCount}</td>")
                bands.forEach { b ->
                    sb.appendLine("<td>${if (blank) "" else (row.gradeCounts[b.grade] ?: 0)}</td>")
                }
                val sumTxt = if (blank) "" else "${row.gradeSum}" + if (row.isRowReconciled) " ✓" else " !"
                sb.appendLine("<td><b>$sumTxt</b></td>")
                if (showRemedialColumns) {
                    sb.appendLine("<td>${if (blank) "" else "${row.aPlusAndACount} (${row.aPlusAndAPercent}%)"}</td>")
                    sb.appendLine("<td>${if (blank) "" else "${row.dAndECount} (${row.dAndEPercent}%)"}</td>")
                }
                sb.appendLine("</tr>")
            }

            report.tableAClassRows.forEach { clsRow ->
                appendTableARow(clsRow)
                if (expandSections) {
                    clsRow.sectionRows.forEach { secRow ->
                        appendTableARow(secRow, extraClass = "section-subrow")
                    }
                }
            }
            appendTableARow(report.tableAGrandTotal, extraClass = "grand-total")

            if (showPercentageRow && !report.blankRegisterMode) {
                val gt = report.tableAGrandTotal
                val appDen = gt.appearedCount.coerceAtLeast(1)
                val enrDen = gt.enrolledCount.coerceAtLeast(1)
                sb.appendLine("<tr class=\"pct-row\">")
                sb.appendLine("<td class=\"text-left\">प्रतिशत (%)</td>")
                sb.appendLine("<td>100%</td>")
                sb.appendLine("<td>${((gt.appearedCount * 100.0) / enrDen).toInt()}%</td>")
                sb.appendLine("<td class=\"absent-text\">${((gt.absentCount * 100.0) / enrDen).toInt()}%</td>")
                if (showIncCol) sb.appendLine("<td>${((gt.incompleteCount * 100.0) / enrDen).toInt()}%</td>")
                bands.forEach { b ->
                    val c = gt.gradeCounts[b.grade] ?: 0
                    sb.appendLine("<td>${((c * 100.0) / appDen).toInt()}%</td>")
                }
                sb.appendLine("<td>100%</td>")
                if (showRemedialColumns) {
                    sb.appendLine("<td>${gt.aPlusAndAPercent}%</td>")
                    sb.appendLine("<td>${gt.dAndEPercent}%</td>")
                }
                sb.appendLine("</tr>")
            }
            sb.appendLine("</tbody></table>")
            sb.appendLine("<div class=\"footnote\">नोट: अनुपस्थित विद्यार्थी किसी भी ग्रेड संख्या में शामिल नहीं किए गए हैं। सभी आंकड़े शैक्षिक मूल्यांकन प्रपत्र-1 से स्वतः संकलित हैं।</div>")
            sb.appendLine("</div>")
        }

        // Table B — Subject-wise Grade Distribution Matrix
        if (includeTableB && report.tableBSubjectRows.isNotEmpty()) {
            sb.appendLine("<div class=\"summary-block\">")
            sb.appendLine("<div class=\"sec-heading\">तालिका (ब) — कक्षा एवं विषयवार ग्रेड वितरण मैट्रिक्स (Class × Subject)</div>")
            sb.appendLine("<table><thead><tr>")
            sb.appendLine("<th>कक्षा</th><th>विषय</th><th>नामांकित</th><th>उपस्थित</th><th class=\"absent-text\">अनुपस्थित</th>")
            bands.forEach { b -> sb.appendLine("<th>${b.grade}</th>") }
            sb.appendLine("<th>ग्रेड योग</th><th>अपूर्ण</th>")
            sb.appendLine("</tr></thead><tbody>")

            val blank = report.blankRegisterMode
            report.tableBSubjectRows.forEach { row ->
                sb.appendLine("<tr>")
                sb.appendLine("<td><b>कक्षा ${escapeHtml(row.className)}${if (row.sectionName.isNotBlank()) "-${escapeHtml(row.sectionName)}" else ""}</b></td>")
                sb.appendLine("<td class=\"text-left\">${escapeHtml(row.subjectLabelHi)}</td>")
                sb.appendLine("<td>${row.enrolledCount}</td>")
                sb.appendLine("<td>${if (blank) "" else row.appearedCount}</td>")
                sb.appendLine("<td class=\"absent-text\">${if (blank) "" else row.absentCount}</td>")
                bands.forEach { b -> sb.appendLine("<td>${if (blank) "" else (row.gradeCounts[b.grade] ?: 0)}</td>") }
                sb.appendLine("<td><b>${if (blank) "" else row.gradeSum}</b></td>")
                sb.appendLine("<td>${if (blank) "" else row.incompleteCount}</td>")
                sb.appendLine("</tr>")
            }
            report.tableBSubjectTotals.forEach { row ->
                sb.appendLine("<tr class=\"grand-total\">")
                sb.appendLine("<td>कुल योग</td>")
                sb.appendLine("<td class=\"text-left\">${escapeHtml(row.subjectLabelHi)}</td>")
                sb.appendLine("<td>${row.enrolledCount}</td>")
                sb.appendLine("<td>${if (blank) "" else row.appearedCount}</td>")
                sb.appendLine("<td class=\"absent-text\">${if (blank) "" else row.absentCount}</td>")
                bands.forEach { b -> sb.appendLine("<td>${if (blank) "" else (row.gradeCounts[b.grade] ?: 0)}</td>") }
                sb.appendLine("<td>${if (blank) "" else row.gradeSum}</td>")
                sb.appendLine("<td>${if (blank) "" else row.incompleteCount}</td>")
                sb.appendLine("</tr>")
            }
            sb.appendLine("</tbody></table></div>")
        }

        // Table C — Optional Demographic Breakup
        if (includeTableC && report.tableCDemographicRows.isNotEmpty()) {
            sb.appendLine("<div class=\"summary-block\">")
            sb.appendLine("<div class=\"sec-heading\">तालिका (स) — लिंग एवं सामाजिक वर्गवार सारांश (बालक/बालिका एवं SC/ST/OBC/GEN/Minority)</div>")
            sb.appendLine("<table><thead><tr>")
            sb.appendLine("<th>वर्ग / श्रेणी</th><th>नामांकित</th><th>उपस्थित</th><th class=\"absent-text\">अनुपस्थित</th><th>अपूर्ण</th>")
            sb.appendLine("<th>A+ / A</th><th>B+ / B</th><th>C+ / C</th><th>D / E</th>")
            sb.appendLine("</tr></thead><tbody>")
            report.tableCDemographicRows.forEach { d ->
                sb.appendLine("<tr>")
                sb.appendLine("<td class=\"text-left\"><b>${escapeHtml(d.labelHi)}</b></td>")
                sb.appendLine("<td>${d.enrolledCount}</td><td>${d.appearedCount}</td>")
                sb.appendLine("<td class=\"absent-text\">${d.absentCount}</td><td>${d.incompleteCount}</td>")
                sb.appendLine("<td>${d.aPlusACount}</td><td>${d.bPlusBCount}</td><td>${d.cPlusCCount}</td><td>${d.dECount}</td>")
                sb.appendLine("</tr>")
            }
            sb.appendLine("</tbody></table></div>")
        }

        // Official 3-Column Signatures & Timestamp Footer
        sb.appendLine("<div class=\"signature-footer\">")
        sb.appendLine("<div class=\"signatures\">")
        sb.appendLine("<div class=\"sig-col\">सत्यापनकर्ता अधिकारी के हस्ताक्षर</div>")
        sb.appendLine("<div class=\"sig-col\">प्रधानाध्यापक के हस्ताक्षर एवं शाला सील</div>")
        sb.appendLine("<div class=\"sig-col\">प्रभारी / संकलक शिक्षक के हस्ताक्षर</div>")
        sb.appendLine("</div>")
        sb.appendLine("<div class=\"gen-footer\">Generated from Prapatra-1 • Session ${escapeHtml(report.academicSession)} • $stamp</div>")
        sb.appendLine(
            DocumentVerificationHelper.buildWatermarkHtmlFooter(
                documentType = "प्रपत्र-2 (${report.metadata.scopeLabelHi})",
                audit = ExportAuditContext(
                    documentScope = "Prapatra2|${report.metadata.scopeLabelHi}",
                    academicSession = report.academicSession
                )
            )
        )
        sb.appendLine("</div></body></html>")
        return sb.toString()
    }

    fun printViaWebView(
        context: Context,
        report: Prapatra2Report,
        paperSize: Prapatra2PaperSize,
        expandSections: Boolean,
        includeTableB: Boolean,
        includeTableC: Boolean,
        showPercentageRow: Boolean,
        showRemedialColumns: Boolean,
        onError: (String) -> Unit
    ) {
        val activity = context.findActivity()
        if (activity == null) {
            onError("प्रिंट शुरू करने के लिए सक्रिय स्क्रीन उपलब्ध नहीं है।")
            return
        }
        val html = buildPrintableHtml(
            report = report,
            paperSize = paperSize,
            expandSections = expandSections,
            includeTableB = includeTableB,
            includeTableC = includeTableC,
            showPercentageRow = showPercentageRow,
            showRemedialColumns = showRemedialColumns
        )
        Handler(Looper.getMainLooper()).post {
            runCatching {
                val webView = WebView(activity)
                webView.settings.javaScriptEnabled = false
                webView.settings.allowFileAccess = true
                webView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        val pm = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                        if (pm == null) {
                            onError("Android PrintManager उपलब्ध नहीं है।")
                            return
                        }
                        val jobName = "Prapatra2_${report.academicSession}"
                        val adapter = webView.createPrintDocumentAdapter(jobName)
                        val media = when (paperSize) {
                            Prapatra2PaperSize.A4_LANDSCAPE -> PrintAttributes.MediaSize.ISO_A4.asLandscape()
                            Prapatra2PaperSize.A3_LANDSCAPE -> PrintAttributes.MediaSize.ISO_A3.asLandscape()
                        }
                        val attrs = PrintAttributes.Builder()
                            .setMediaSize(media)
                            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                            .build()
                        pm.print(jobName, adapter, attrs)
                    }
                }
                webView.loadDataWithBaseURL("file:///android_res/", html, "text/html", "UTF-8", null)
            }.onFailure {
                onError("प्रिंट दस्तावेज़ तैयार करने में त्रुटि: ${it.localizedMessage}")
            }
        }
    }

    // =========================================================================
    // 2. OFFLINE VECTOR PDF GENERATOR (PdfDocument)
    // =========================================================================

    fun generatePdf(
        context: Context,
        report: Prapatra2Report,
        paperSize: Prapatra2PaperSize = Prapatra2PaperSize.A4_LANDSCAPE,
        expandSections: Boolean = false,
        includeTableB: Boolean = true,
        includeTableC: Boolean = false,
        showPercentageRow: Boolean = true,
        showRemedialColumns: Boolean = true
    ): Result<ExportedArtifact> = runCatching {
        val pageW = if (paperSize == Prapatra2PaperSize.A3_LANDSCAPE) A3_LANDSCAPE_W else A4_LANDSCAPE_W
        val pageH = if (paperSize == Prapatra2PaperSize.A3_LANDSCAPE) A3_LANDSCAPE_H else A4_LANDSCAPE_H
        val margin = 22f
        val contentW = pageW - margin * 2f

        val baseTypeface = ResourcesCompat.getFont(context, R.font.noto_sans_devanagari) ?: Typeface.DEFAULT
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
        val doc = PdfDocument()

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface; textSize = 13.5f; color = Color.BLACK; textAlign = Paint.Align.CENTER
        }
        val rightLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface; textSize = 10.5f; color = Color.BLACK; textAlign = Paint.Align.RIGHT
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface; textSize = 9.2f; color = Color.BLACK; textAlign = Paint.Align.CENTER
        }
        val sectionBannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface; textSize = 8.8f; color = Color.rgb(30, 53, 94)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface; textSize = 7.8f; color = Color.BLACK
        }
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = baseTypeface; textSize = 7.6f; color = Color.BLACK
        }
        val cellBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface; textSize = 7.6f; color = Color.BLACK
        }
        val absentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface; textSize = 7.6f; color = Color.rgb(220, 38, 38)
        }
        val borderPaint = Paint().apply {
            style = Paint.Style.STROKE; strokeWidth = 0.7f; color = Color.BLACK
        }
        val headerBgPaint = Paint().apply {
            style = Paint.Style.FILL; color = Color.rgb(241, 245, 249)
        }
        val totalBgPaint = Paint().apply {
            style = Paint.Style.FILL; color = Color.rgb(226, 232, 240)
        }

        var pageNum = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f

        fun startPage() {
            page?.let { doc.finishPage(it) }
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            canvas = page!!.canvas
            canvas!!.drawColor(Color.WHITE)

            canvas!!.drawText("प्रतिभा पर्व सत्र ${report.academicSession}", pageW / 2f, margin + 12f, titlePaint)
            canvas!!.drawText("शैक्षिक मूल्यांकन प्रपत्र-2", pageW - margin, margin + 12f, rightLabelPaint)
            canvas!!.drawText(
                "शाला स्तर पर संकलित कक्षावार एवं विषयवार ग्रेडवार जानकारी (कक्षा-6 से 8 — प्रपत्र-1 से स्वतः संकलित)",
                pageW / 2f, margin + 25f, subPaint
            )

            // Meta Box
            val metaTop = margin + 30f
            val metaH = 26f
            canvas!!.drawRect(margin, metaTop, pageW - margin, metaTop + metaH, headerBgPaint)
            canvas!!.drawRect(margin, metaTop, pageW - margin, metaTop + metaH, borderPaint)
            canvas!!.drawText("शाला: ${report.metadata.schoolNameHi.take(55)}", margin + 6f, metaTop + 10f, metaPaint)
            canvas!!.drawText("डाइस: ${report.metadata.udiseCode}", margin + contentW * 0.56f, metaTop + 10f, metaPaint)
            canvas!!.drawText("स्तर: ${report.metadata.scopeLabelHi}", margin + contentW * 0.77f, metaTop + 10f, metaPaint)
            canvas!!.drawText(
                "विकासखंड/जिला: ${report.metadata.blockName}/${report.metadata.districtName}  |  संकुल: ${report.metadata.clusterName.ifBlank { "—" }}",
                margin + 6f, metaTop + 21f, metaPaint
            )
            y = metaTop + metaH + 8f
        }

        fun ensureSpace(needed: Float) {
            if (canvas == null || y + needed > pageH - margin) {
                startPage()
            }
        }

        fun drawRowCells(
            widths: FloatArray,
            values: List<Pair<String, Paint>>,
            rowH: Float,
            bgPaint: Paint? = null,
            leftAlignIdx: Set<Int> = emptySet()
        ) {
            ensureSpace(rowH + 2f)
            val c = canvas!!
            var x = margin
            widths.forEachIndexed { idx, w ->
                bgPaint?.let { c.drawRect(x, y, x + w, y + rowH, it) }
                c.drawRect(x, y, x + w, y + rowH, borderPaint)
                val (rawTxt, p) = values.getOrElse(idx) { "" to cellPaint }
                val txt = rawTxt.take(((w / 4.2f).toInt()).coerceAtLeast(3))
                val ty = y + rowH / 2f + p.textSize * 0.35f
                if (idx in leftAlignIdx) {
                    p.textAlign = Paint.Align.LEFT
                    c.drawText(txt, x + 4f, ty, p)
                } else {
                    p.textAlign = Paint.Align.CENTER
                    c.drawText(txt, x + w / 2f, ty, p)
                }
                x += w
            }
            y += rowH
        }

        startPage()
        val bands = PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS

        // TABLE A
        if (report.hasTableAAccess) {
            ensureSpace(46f)
            canvas!!.drawText("तालिका (अ) — कक्षावार समेकित ग्रेडवार सारांश", margin, y + 9f, sectionBannerPaint)
            y += 13f

            val fixedCols = buildList {
                add(if (expandSections) 0.13f else 0.10f) // Class
                add(0.06f) // Enrolled
                add(0.07f) // Appeared
                add(0.06f) // Absent
                if (report.showIncompleteColumnInPrint || report.blankRegisterMode) add(0.06f)
                repeat(8) { add(0.052f) } // A+..E
                add(0.065f) // Sum
                if (showRemedialColumns) {
                    add(0.07f) // A+/A %
                    add(0.07f) // D/E
                }
            }
            val scaleA = contentW / fixedCols.sum()
            val wA = fixedCols.map { it * scaleA }.toFloatArray()
            val headersA = buildList {
                add((if (expandSections) "कक्षा / सेक्शन" else "कक्षा") to cellBoldPaint)
                add("नामांकित" to cellBoldPaint)
                add("उपस्थित" to cellBoldPaint)
                add("अनुपस्थित" to absentPaint)
                if (report.showIncompleteColumnInPrint || report.blankRegisterMode) add("अपूर्ण" to cellBoldPaint)
                bands.forEach { add(it.grade to cellBoldPaint) }
                add("योग" to cellBoldPaint)
                if (showRemedialColumns) {
                    add("A+/A %" to cellBoldPaint)
                    add("D/E" to cellBoldPaint)
                }
            }
            drawRowCells(wA, headersA, 18f, headerBgPaint)

            fun renderRowA(r: Prapatra2TableARow, bg: Paint? = null) {
                val blank = report.blankRegisterMode
                val vals = buildList {
                    add(r.labelHi to cellBoldPaint)
                    add((if (blank && r.enrolledCount == 0) "" else "${r.enrolledCount}") to cellPaint)
                    add((if (blank) "" else "${r.appearedCount}") to cellPaint)
                    add((if (blank) "" else "${r.absentCount}") to absentPaint)
                    if (report.showIncompleteColumnInPrint || report.blankRegisterMode) {
                        add((if (blank) "" else "${r.incompleteCount}") to cellPaint)
                    }
                    bands.forEach { add((if (blank) "" else "${r.gradeCounts[it.grade] ?: 0}") to cellPaint) }
                    add((if (blank) "" else "${r.gradeSum}") to cellBoldPaint)
                    if (showRemedialColumns) {
                        add((if (blank) "" else "${r.aPlusAndACount} (${r.aPlusAndAPercent}%)") to cellPaint)
                        add((if (blank) "" else "${r.dAndECount} (${r.dAndEPercent}%)") to cellPaint)
                    }
                }
                drawRowCells(wA, vals, 16f, bg, leftAlignIdx = setOf(0))
            }

            report.tableAClassRows.forEach { clsRow ->
                renderRowA(clsRow)
                if (expandSections) {
                    clsRow.sectionRows.forEach { renderRowA(it) }
                }
            }
            renderRowA(report.tableAGrandTotal, totalBgPaint)

            if (showPercentageRow && !report.blankRegisterMode) {
                val gt = report.tableAGrandTotal
                val enr = gt.enrolledCount.coerceAtLeast(1)
                val app = gt.appearedCount.coerceAtLeast(1)
                val pctVals = buildList {
                    add("प्रतिशत (%)" to cellBoldPaint)
                    add("100%" to cellPaint)
                    add("${((gt.appearedCount * 100.0) / enr).toInt()}%" to cellPaint)
                    add("${((gt.absentCount * 100.0) / enr).toInt()}%" to absentPaint)
                    if (report.showIncompleteColumnInPrint || report.blankRegisterMode) {
                        add("${((gt.incompleteCount * 100.0) / enr).toInt()}%" to cellPaint)
                    }
                    bands.forEach { add("${(((gt.gradeCounts[it.grade] ?: 0) * 100.0) / app).toInt()}%" to cellPaint) }
                    add("100%" to cellBoldPaint)
                    if (showRemedialColumns) {
                        add("${gt.aPlusAndAPercent}%" to cellPaint)
                        add("${gt.dAndEPercent}%" to cellPaint)
                    }
                }
                drawRowCells(wA, pctVals, 15f, headerBgPaint, leftAlignIdx = setOf(0))
            }
            ensureSpace(16f)
            canvas!!.drawText(
                "नोट: अनुपस्थित विद्यार्थी किसी भी ग्रेड संख्या में शामिल नहीं किए गए हैं। सभी आंकड़े प्रपत्र-1 से स्वतः संकलित हैं।",
                margin, y + 10f, metaPaint
            )
            y += 16f
        }

        // TABLE B
        if (includeTableB && report.tableBSubjectRows.isNotEmpty()) {
            ensureSpace(44f)
            canvas!!.drawText("तालिका (ब) — कक्षा एवं विषयवार ग्रेड वितरण मैट्रिक्स", margin, y + 9f, sectionBannerPaint)
            y += 13f
            val weightsB = floatArrayOf(0.08f, 0.16f, 0.06f, 0.06f, 0.06f, 0.05f, 0.05f, 0.05f, 0.05f, 0.05f, 0.05f, 0.05f, 0.05f, 0.065f, 0.055f)
            val scaleB = contentW / weightsB.sum()
            val wB = weightsB.map { it * scaleB }.toFloatArray()
            val headersB = listOf(
                "कक्षा" to cellBoldPaint, "विषय" to cellBoldPaint, "नामां." to cellBoldPaint,
                "उप." to cellBoldPaint, "अनु." to absentPaint
            ) + bands.map { it.grade to cellBoldPaint } + listOf("योग" to cellBoldPaint, "अपूर्ण" to cellBoldPaint)
            drawRowCells(wB, headersB, 17f, headerBgPaint)

            val blank = report.blankRegisterMode
            (report.tableBSubjectRows + report.tableBSubjectTotals).forEach { row ->
                val bg = if (row.isSubjectGrandTotal) totalBgPaint else null
                val clsTxt = if (row.isSubjectGrandTotal) "कुल" else "क.${row.className}${if (row.sectionName.isNotBlank()) "-${row.sectionName}" else ""}"
                val vals = listOf(
                    clsTxt to cellBoldPaint,
                    row.subjectLabelHi to cellBoldPaint,
                    "${row.enrolledCount}" to cellPaint,
                    (if (blank) "" else "${row.appearedCount}") to cellPaint,
                    (if (blank) "" else "${row.absentCount}") to absentPaint
                ) + bands.map { (if (blank) "" else "${row.gradeCounts[it.grade] ?: 0}") to cellPaint } +
                    listOf(
                        (if (blank) "" else "${row.gradeSum}") to cellBoldPaint,
                        (if (blank) "" else "${row.incompleteCount}") to cellPaint
                    )
                drawRowCells(wB, vals, 15f, bg, leftAlignIdx = setOf(1))
            }
            y += 6f
        }

        // TABLE C
        if (includeTableC && report.tableCDemographicRows.isNotEmpty()) {
            ensureSpace(44f)
            canvas!!.drawText("तालिका (स) — बालक/बालिका एवं वर्गवार विवरण", margin, y + 9f, sectionBannerPaint)
            y += 13f
            val weightsC = floatArrayOf(0.24f, 0.09f, 0.09f, 0.09f, 0.09f, 0.10f, 0.10f, 0.10f, 0.10f)
            val scaleC = contentW / weightsC.sum()
            val wC = weightsC.map { it * scaleC }.toFloatArray()
            val headersC = listOf(
                "वर्ग / श्रेणी" to cellBoldPaint, "नामांकित" to cellBoldPaint, "उपस्थित" to cellBoldPaint,
                "अनुपस्थित" to absentPaint, "अपूर्ण" to cellBoldPaint,
                "A+/A" to cellBoldPaint, "B+/B" to cellBoldPaint, "C+/C" to cellBoldPaint, "D/E" to cellBoldPaint
            )
            drawRowCells(wC, headersC, 17f, headerBgPaint)
            report.tableCDemographicRows.forEach { d ->
                val vals = listOf(
                    d.labelHi to cellBoldPaint, "${d.enrolledCount}" to cellPaint, "${d.appearedCount}" to cellPaint,
                    "${d.absentCount}" to absentPaint, "${d.incompleteCount}" to cellPaint,
                    "${d.aPlusACount}" to cellPaint, "${d.bPlusBCount}" to cellPaint,
                    "${d.cPlusCCount}" to cellPaint, "${d.dECount}" to cellPaint
                )
                drawRowCells(wC, vals, 15f, null, leftAlignIdx = setOf(0))
            }
            y += 8f
        }

        // 3-Column Signatures
        ensureSpace(44f)
        val sigY = maxOf(y + 24f, pageH - margin - 20f)
        val sigP = Paint(metaPaint).apply { textAlign = Paint.Align.CENTER }
        canvas!!.drawLine(margin, sigY - 12f, margin + contentW * 0.28f, sigY - 12f, borderPaint)
        canvas!!.drawText("सत्यापनकर्ता अधिकारी के हस्ताक्षर", margin + contentW * 0.14f, sigY, sigP)
        canvas!!.drawLine(margin + contentW * 0.36f, sigY - 12f, margin + contentW * 0.64f, sigY - 12f, borderPaint)
        canvas!!.drawText("प्रधानाध्यापक के हस्ताक्षर एवं शाला सील", margin + contentW * 0.50f, sigY, sigP)
        canvas!!.drawLine(margin + contentW * 0.72f, sigY - 12f, pageW - margin, sigY - 12f, borderPaint)
        canvas!!.drawText("प्रभारी / संकलक शिक्षक के हस्ताक्षर", margin + contentW * 0.86f, sigY, sigP)
        DocumentVerificationHelper.drawCanvasWatermarkFooter(
            canvas = canvas!!,
            pageWidth = pageW.toFloat(),
            baselineY = pageH - 8f,
            scale = 1f,
            typeface = metaPaint.typeface ?: Typeface.DEFAULT,
            documentType = "प्रपत्र-2 (${report.metadata.scopeLabelHi})",
            audit = ExportAuditContext(
                documentScope = "Prapatra2|${report.metadata.scopeLabelHi}",
                academicSession = report.academicSession
            )
        )

        page?.let { doc.finishPage(it) }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "PratibhaParv_Prapatra2_${report.academicSession}_$stamp.pdf"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()

        ExportedArtifact(file = outFile, mimeType = "application/pdf", displayName = fileName)
    }

    // =========================================================================
    // 3. MULTI-SHEET EXCEL WORKBOOK (.xlsx) WITH LIVE SUM & RECONCILIATION FORMULAS
    // =========================================================================

    private data class XlsxCell(
        val value: String = "",
        val isNumeric: Boolean = false,
        val formula: String? = null,
        val styleIndex: Int = 1 // 0=default, 1=bordered, 2=header, 3=absentRed, 4=titleBold
    )

    fun generateExcelWorkbook(
        context: Context,
        report: Prapatra2Report
    ): Result<ExportedArtifact> = runCatching {
        val bands = PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS
        val sheets = mutableListOf<Triple<String, List<List<XlsxCell>>, List<String>>>()

        // Sheet 1: Class_Summary (Table A with live SUM, %, and Reconciliation formulas)
        val wsA = mutableListOf<List<XlsxCell>>()
        val mergesA = mutableListOf<String>()
        wsA.add(listOf(XlsxCell("प्रतिभा पर्व सत्र ${report.academicSession} — शैक्षिक मूल्यांकन प्रपत्र-2 (कक्षावार सारांश)", styleIndex = 4)))
        mergesA += "A1:P1"
        wsA.add(listOf(XlsxCell("शाला: ${report.metadata.schoolNameHi} | डाइस कोड: ${report.metadata.udiseCode} | स्तर: ${report.metadata.scopeLabelHi}", styleIndex = 2)))
        mergesA += "A2:P2"
        wsA.add(
            listOf(
                "कक्षा", "कुल नामांकित", "उपस्थित (पूर्ण)", "अनुपस्थित", "अपूर्ण",
                "A+", "A", "B+", "B", "C+", "C", "D", "E",
                "ग्रेड योग (जांच)", "मिलान स्थिति (Reconciled)", "A+ व A %"
            ).map { XlsxCell(it, styleIndex = 2) }
        )

        val firstDataRowA = 4
        report.tableAClassRows.forEachIndexed { idx, row ->
            val r = firstDataRowA + idx
            val cells = mutableListOf<XlsxCell>()
            cells += XlsxCell(row.labelHi, styleIndex = 2)
            cells += XlsxCell("${row.enrolledCount}", isNumeric = true, styleIndex = 1)
            cells += XlsxCell("${row.appearedCount}", isNumeric = true, styleIndex = 1)
            cells += XlsxCell("${row.absentCount}", isNumeric = true, styleIndex = 3)
            cells += XlsxCell("${row.incompleteCount}", isNumeric = true, styleIndex = 1)
            bands.forEach { b ->
                cells += XlsxCell("${row.gradeCounts[b.grade] ?: 0}", isNumeric = true, styleIndex = 1)
            }
            cells += XlsxCell("${row.gradeSum}", isNumeric = true, formula = "SUM(F$r:M$r)", styleIndex = 2)
            cells += XlsxCell(
                if (row.isRowReconciled) "OK" else "MISMATCH",
                formula = "IF(AND(B$r=(C$r+D$r+E$r),N$r=C$r),\"OK\",\"MISMATCH\")",
                styleIndex = 1
            )
            cells += XlsxCell(
                "${row.aPlusAndAPercent}%",
                formula = "IF(C$r>0,ROUND(((F$r+G$r)/C$r)*100,0)&\"%\",\"0%\")",
                styleIndex = 1
            )
            wsA.add(cells)
        }
        val lastDataRowA = firstDataRowA + report.tableAClassRows.size - 1
        if (report.tableAClassRows.isNotEmpty()) {
            val totR = lastDataRowA + 1
            val gt = report.tableAGrandTotal
            val totCells = mutableListOf<XlsxCell>()
            totCells += XlsxCell("महायोग (कुल)", styleIndex = 2)
            val colLetters = listOf("B", "C", "D", "E", "F", "G", "H", "I", "J", "K", "L", "M")
            val gtNums = listOf(gt.enrolledCount, gt.appearedCount, gt.absentCount, gt.incompleteCount) +
                bands.map { gt.gradeCounts[it.grade] ?: 0 }
            colLetters.forEachIndexed { cIdx, col ->
                totCells += XlsxCell(
                    "${gtNums[cIdx]}",
                    isNumeric = true,
                    formula = "SUM(${col}$firstDataRowA:${col}$lastDataRowA)",
                    styleIndex = if (col == "D") 3 else 2
                )
            }
            totCells += XlsxCell("${gt.gradeSum}", isNumeric = true, formula = "SUM(F$totR:M$totR)", styleIndex = 2)
            totCells += XlsxCell(
                if (gt.isRowReconciled) "OK" else "MISMATCH",
                formula = "IF(AND(B$totR=(C$totR+D$totR+E$totR),N$totR=C$totR),\"OK\",\"MISMATCH\")",
                styleIndex = 2
            )
            totCells += XlsxCell(
                "${gt.aPlusAndAPercent}%",
                formula = "IF(C$totR>0,ROUND(((F$totR+G$totR)/C$totR)*100,0)&\"%\",\"0%\")",
                styleIndex = 2
            )
            wsA.add(totCells)
        }
        sheets += Triple("Class_Summary", wsA, mergesA)

        // Sheet 2: Subject_Matrix (Table B)
        val wsB = mutableListOf<List<XlsxCell>>()
        wsB.add(listOf(XlsxCell("तालिका (ब) — विषयवार ग्रेड वितरण मैट्रिक्स (सत्र ${report.academicSession})", styleIndex = 4)))
        wsB.add(
            listOf("कक्षा", "विषय", "नामांकित", "उपस्थित", "अनुपस्थित", "अपूर्ण", "A+", "A", "B+", "B", "C+", "C", "D", "E", "ग्रेड योग", "जांच")
                .map { XlsxCell(it, styleIndex = 2) }
        )
        val firstB = 3
        report.tableBSubjectRows.forEachIndexed { idx, row ->
            val r = firstB + idx
            val cList = mutableListOf<XlsxCell>()
            cList += XlsxCell("कक्षा ${row.className}${if (row.sectionName.isNotBlank()) "-${row.sectionName}" else ""}", styleIndex = 1)
            cList += XlsxCell(row.subjectLabelHi, styleIndex = 1)
            cList += XlsxCell("${row.enrolledCount}", isNumeric = true, styleIndex = 1)
            cList += XlsxCell("${row.appearedCount}", isNumeric = true, styleIndex = 1)
            cList += XlsxCell("${row.absentCount}", isNumeric = true, styleIndex = 3)
            cList += XlsxCell("${row.incompleteCount}", isNumeric = true, styleIndex = 1)
            bands.forEach { b -> cList += XlsxCell("${row.gradeCounts[b.grade] ?: 0}", isNumeric = true, styleIndex = 1) }
            cList += XlsxCell("${row.gradeSum}", isNumeric = true, formula = "SUM(G$r:N$r)", styleIndex = 2)
            cList += XlsxCell(
                if (row.isReconciled) "OK" else "MISMATCH",
                formula = "IF(AND(C$r=(D$r+E$r+F$r),O$r=D$r),\"OK\",\"MISMATCH\")",
                styleIndex = 1
            )
            wsB.add(cList)
        }
        sheets += Triple("Subject_Matrix", wsB, listOf("A1:P1"))

        // Sheet 3: Section_Breakdown
        val wsS = mutableListOf<List<XlsxCell>>()
        wsS.add(
            listOf("कक्षा", "सेक्शन", "नामांकित", "उपस्थित", "अनुपस्थित", "अपूर्ण", "A+", "A", "B+", "B", "C+", "C", "D", "E", "ग्रेड योग")
                .map { XlsxCell(it, styleIndex = 2) }
        )
        var sRowNum = 2
        report.tableAClassRows.flatMap { it.sectionRows }.forEach { sec ->
            val r = sRowNum++
            val list = mutableListOf<XlsxCell>()
            list += XlsxCell(sec.className, styleIndex = 1)
            list += XlsxCell(sec.sectionName, styleIndex = 1)
            list += XlsxCell("${sec.enrolledCount}", isNumeric = true, styleIndex = 1)
            list += XlsxCell("${sec.appearedCount}", isNumeric = true, styleIndex = 1)
            list += XlsxCell("${sec.absentCount}", isNumeric = true, styleIndex = 3)
            list += XlsxCell("${sec.incompleteCount}", isNumeric = true, styleIndex = 1)
            bands.forEach { b -> list += XlsxCell("${sec.gradeCounts[b.grade] ?: 0}", isNumeric = true, styleIndex = 1) }
            list += XlsxCell("${sec.gradeSum}", isNumeric = true, formula = "SUM(G$r:N$r)", styleIndex = 2)
            wsS.add(list)
        }
        sheets += Triple("Section_Breakdown", wsS, emptyList())

        // Sheet 4: Reconciliation_Check
        val wsR = mutableListOf<List<XlsxCell>>()
        wsR.add(listOf("कक्षा", "सेक्शन", "विषय", "लंबित विद्यार्थी", "कुल नामांकित", "स्थिति").map { XlsxCell(it, styleIndex = 2) })
        if (report.pendingItems.isEmpty()) {
            wsR.add(listOf(XlsxCell("ALL"), XlsxCell("ALL"), XlsxCell("समस्त विषय"), XlsxCell("0", isNumeric = true), XlsxCell("${report.totalEnrolled}", isNumeric = true), XlsxCell("प्रपत्र-1 से पूर्णतः मिलान (Synced)", styleIndex = 2)))
        } else {
            report.pendingItems.forEach { p ->
                wsR.add(
                    listOf(
                        XlsxCell(p.className),
                        XlsxCell(p.sectionName),
                        XlsxCell(p.subjectLabelHi),
                        XlsxCell("${p.incompleteCount}", isNumeric = true, styleIndex = 3),
                        XlsxCell("${p.enrolledCount}", isNumeric = true),
                        XlsxCell("अंक प्रविष्टि अपूर्ण")
                    )
                )
            }
        }
        sheets += Triple("Reconciliation_Check", wsR, emptyList())

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "PratibhaParv_Prapatra2_${report.academicSession}_$stamp.xlsx"
        val outFile = File(exportsDir(context), fileName)
        writeStyledXlsx(outFile, sheets)

        ExportedArtifact(
            file = outFile,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            displayName = fileName
        )
    }

    private fun writeStyledXlsx(
        outFile: File,
        sheets: List<Triple<String, List<List<XlsxCell>>, List<String>>>
    ) {
        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(
                buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                    append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
                    append("""<Default Extension="xml" ContentType="application/xml"/>""")
                    append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
                    append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
                    sheets.indices.forEach { i ->
                        append("""<Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
                    }
                    append("</Types>")
                }.toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                |<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                |<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                |</Relationships>""".trimMargin().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zip.write(
                buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                    sheets.indices.forEach { i ->
                        append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>""")
                    }
                    append("""<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
                    append("</Relationships>")
                }.toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            zip.write(
                buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
                    append("<sheets>")
                    sheets.forEachIndexed { i, (name, _, _) ->
                        val safe = escapeXml(name.replace(Regex("[\\\\/?*\\[\\]:]"), "_").take(31))
                        append("""<sheet name="$safe" sheetId="${i + 1}" r:id="rId${i + 1}"/>""")
                    }
                    append("</sheets></workbook>")
                }.toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/styles.xml"))
            zip.write(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                |<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                |<fonts count="4">
                |<font><sz val="10"/><name val="Noto Sans Devanagari"/></font>
                |<font><b/><sz val="10"/><name val="Noto Sans Devanagari"/></font>
                |<font><b/><sz val="10"/><color rgb="FFDC2626"/><name val="Noto Sans Devanagari"/></font>
                |<font><b/><sz val="13"/><name val="Noto Sans Devanagari"/></font>
                |</fonts>
                |<fills count="3">
                |<fill><patternFill patternType="none"/></fill>
                |<fill><patternFill patternType="gray125"/></fill>
                |<fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/></patternFill></fill>
                |</fills>
                |<borders count="2">
                |<border/>
                |<border><left style="thin"><color rgb="FF000000"/></left><right style="thin"><color rgb="FF000000"/></right><top style="thin"><color rgb="FF000000"/></top><bottom style="thin"><color rgb="FF000000"/></bottom></border>
                |</borders>
                |<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                |<cellXfs count="5">
                |<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
                |<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
                |<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
                |<xf numFmtId="0" fontId="2" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
                |<xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
                |</cellXfs>
                |</styleSheet>""".trimMargin().toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            sheets.forEachIndexed { idx, (_, rows, merges) ->
                zip.putNextEntry(ZipEntry("xl/worksheets/sheet${idx + 1}.xml"))
                zip.write(
                    buildString {
                        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
                        append("""<sheetViews><sheetView workbookViewId="0"/></sheetViews>""")
                        append("<sheetData>")
                        rows.forEachIndexed { rIdx, rowCells ->
                            val rNum = rIdx + 1
                            append("""<row r="$rNum">""")
                            rowCells.forEachIndexed { cIdx, cell ->
                                val ref = "${excelColName(cIdx)}$rNum"
                                append("""<c r="$ref" s="${cell.styleIndex}"""")
                                if (!cell.formula.isNullOrBlank()) {
                                    append(">")
                                    append("""<f>${escapeXml(cell.formula)}</f>""")
                                    if (cell.isNumeric && cell.value.toDoubleOrNull() != null) {
                                        append("""<v>${escapeXml(cell.value)}</v>""")
                                    }
                                    append("</c>")
                                } else if (cell.isNumeric && cell.value.toDoubleOrNull() != null) {
                                    append("""><v>${escapeXml(cell.value)}</v></c>""")
                                } else {
                                    append(""" t="inlineStr"><is><t>${escapeXml(cell.value)}</t></is></c>""")
                                }
                            }
                            append("</row>")
                        }
                        append("</sheetData>")
                        if (merges.isNotEmpty()) {
                            append("""<mergeCells count="${merges.size}">""")
                            merges.forEach { m -> append("""<mergeCell ref="$m"/>""") }
                            append("</mergeCells>")
                        }
                        append("""<pageSetup orientation="landscape" paperSize="9"/>""")
                        append("</worksheet>")
                    }.toByteArray(Charsets.UTF_8)
                )
                zip.closeEntry()
            }
        }
    }

    private fun excelColName(indexZeroBased: Int): String {
        var n = indexZeroBased
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
