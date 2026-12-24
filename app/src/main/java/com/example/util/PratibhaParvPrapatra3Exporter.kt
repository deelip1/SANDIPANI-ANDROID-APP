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
 * Print (A4/A3 Landscape + Remedial Group Sheet WebView PrintManager), Vector PDF (`PdfDocument`),
 * and 5-Sheet Dynamic-Formula Excel (`.xlsx`) exporter for MP Pratibha Parv **"शैक्षिक मूल्यांकन प्रपत्र-3"**
 * (Question-wise & Learning Outcome [LO] Analysis).
 */
object PratibhaParvPrapatra3Exporter {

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
    // 1. PRINT-READY HTML (@page A4/A3 LANDSCAPE, CHARTS, TABLES A/B/C)
    // =========================================================================

    fun buildPrintableHtml(
        report: Prapatra3Report,
        viewMode: Prapatra3ViewMode = Prapatra3ViewMode.COMBINED_FULL,
        paperSize: Prapatra3PaperSize = Prapatra3PaperSize.A4_LANDSCAPE,
        showQuestionText: Boolean = false,
        showPartialAndBlank: Boolean = true,
        hardSpotsOnly: Boolean = false,
        showCopiedBadge: Boolean = true,
        showChartsOnPrint: Boolean = false
    ): String {
        val pageRule = when (paperSize) {
            Prapatra3PaperSize.A4_LANDSCAPE -> "@page { size: A4 landscape; margin: 7mm; }"
            Prapatra3PaperSize.A3_LANDSCAPE -> "@page { size: A3 landscape; margin: 7mm; }"
        }
        val fontSizeCss = when (paperSize) {
            Prapatra3PaperSize.A4_LANDSCAPE -> if (report.questionCount > 20) "8.5px" else "9.2px"
            Prapatra3PaperSize.A3_LANDSCAPE -> "10.5px"
        }
        val stamp = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.US).format(Date())
        val blank = report.blankRegisterMode
        val showPartCol = showPartialAndBlank && report.hasAnyMultiMarkQuestions
        val filteredQuestions = if (hardSpotsOnly) {
            report.questionRows.filter { it.isHardSpot }
        } else {
            report.questionRows
        }
        val filteredLos = if (hardSpotsOnly) {
            report.loRows.filter { it.difficultyLevel == Prapatra3DifficultyLevel.HARD }
        } else {
            report.loRows
        }

        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE html><html lang=\"hi\"><head><meta charset=\"UTF-8\">")
        sb.appendLine("<title>शैक्षिक मूल्यांकन प्रपत्र-3</title>")
        sb.appendLine("<style>")
        sb.appendLine("@font-face { font-family: 'Noto Sans Devanagari'; src: url('file:///android_res/font/noto_sans_devanagari.ttf'); }")
        sb.appendLine(pageRule)
        sb.appendLine("* { box-sizing: border-box; -webkit-print-color-adjust: exact !important; print-color-adjust: exact !important; }")
        sb.appendLine("body { font-family: 'Noto Sans Devanagari', 'Mangal', sans-serif; color: #000; background: #fff; margin: 0; padding: 5px; font-size: $fontSizeCss; line-height: 1.24; }")
        sb.appendLine(".hdr-top { display: flex; justify-content: space-between; align-items: flex-start; }")
        sb.appendLine(".hdr-left { width: 22%; font-size: 0.9em; color: #334155; font-weight: 700; }")
        sb.appendLine(".hdr-center { width: 56%; text-align: center; }")
        sb.appendLine(".hdr-right { width: 22%; text-align: right; font-weight: 800; font-size: 1.15em; }")
        sb.appendLine(".main-title { font-size: 1.38em; font-weight: 800; }")
        sb.appendLine(".subtitle { text-align: center; font-weight: 700; margin: 2px 0 6px; font-size: 1.02em; }")
        sb.appendLine(".meta-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 3px 10px; border: 1px solid #000; background: #f8fafc; padding: 4px 8px; margin-bottom: 8px; font-weight: 700; }")
        sb.appendLine(".sec-heading { font-weight: 800; font-size: 1.05em; margin: 8px 0 4px; background: #eef2ff; border: 1px solid #000; padding: 3px 6px; }")
        sb.appendLine("table { width: 100%; border-collapse: collapse; margin-bottom: 8px; }")
        sb.appendLine("thead { display: table-header-group; }")
        sb.appendLine("tr, .summary-block, .signature-footer { break-inside: avoid; page-break-inside: avoid; }")
        sb.appendLine("th, td { border: 1px solid #000; padding: 2.5px 3.5px; text-align: center; vertical-align: middle; }")
        sb.appendLine("th { background: #f1f5f9; font-weight: 700; }")
        sb.appendLine("td.text-left { text-align: left; padding-left: 5px; }")
        sb.appendLine("tr.grand-total td { background: #e2e8f0; font-weight: 800; }")
        sb.appendLine(".absent-text { color: #dc2626 !important; font-weight: 800; }")
        sb.appendLine(".lvl-hard { background: #fee2e2; color: #991b1b; font-weight: 800; }")
        sb.appendLine(".lvl-mod { background: #fef3c7; color: #92400e; font-weight: 700; }")
        sb.appendLine(".lvl-easy { background: #dcfce7; color: #166534; font-weight: 700; }")
        sb.appendLine(".cell-full { background: #f0fdf4; }")
        sb.appendLine(".cell-part { background: #fffbeb; }")
        sb.appendLine(".cell-zero { background: #fef2f2; color: #991b1b; }")
        sb.appendLine(".chart-box { border: 1px solid #000; padding: 6px; margin-bottom: 8px; background: #fff; break-inside: avoid; }")
        sb.appendLine(".bar-row { display: flex; align-items: center; gap: 6px; margin: 2px 0; }")
        sb.appendLine(".bar-lbl { width: 120px; text-align: left; font-weight: 700; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }")
        sb.appendLine(".bar-track { flex: 1; height: 10px; background: #e2e8f0; border: 0.5px solid #94a3b8; }")
        sb.appendLine(".bar-fill { height: 100%; }")
        sb.appendLine(".footnote { font-weight: 700; margin: 4px 0 8px; font-size: 0.94em; }")
        sb.appendLine(".signatures { display: flex; justify-content: space-between; align-items: flex-end; margin-top: 22px; padding: 0 8px; font-weight: 700; }")
        sb.appendLine(".sig-col { text-align: center; min-width: 28%; padding-top: 16px; border-top: 1px solid #000; }")
        sb.appendLine(".gen-footer { text-align: right; font-size: 0.85em; color: #475569; margin-top: 6px; }")
        sb.appendLine("</style></head><body>")

        // Header
        sb.appendLine("<div class=\"hdr-top\">")
        sb.appendLine("<div class=\"hdr-left\">${if (showCopiedBadge && report.copiedFromSourceLabel.isNotBlank()) "ब्लूप्रिंट स्रोत: ${escapeHtml(report.copiedFromSourceLabel)}" else ""}</div>")
        sb.appendLine("<div class=\"hdr-center\"><div class=\"main-title\">प्रतिभा पर्व सत्र ${escapeHtml(report.academicSession)}</div></div>")
        sb.appendLine("<div class=\"hdr-right\">शैक्षिक मूल्यांकन प्रपत्र-3</div>")
        sb.appendLine("</div>")
        sb.appendLine("<div class=\"subtitle\">प्रश्नवार एवं अधिगम प्रतिफल (Learning Outcome) आधारित विश्लेषण पत्रक</div>")

        // Metadata
        sb.appendLine("<div class=\"meta-grid\">")
        sb.appendLine("<div>शाला का नाम: ${escapeHtml(report.schoolNameHi)}</div>")
        sb.appendLine("<div>डाइस कोड: ${escapeHtml(report.udiseCode)}</div>")
        sb.appendLine("<div>कक्षा / सेक्शन: कक्षा ${escapeHtml(report.className)} (${escapeHtml(report.sectionLabel)})</div>")
        sb.appendLine("<div>विषय: ${escapeHtml(report.subjectName)}</div>")
        sb.appendLine("<div>नामांकित: ${report.enrolledCount} | उपस्थित: ${report.presentCount} | <span class=\"absent-text\">अनुपस्थित: ${report.absentCount}</span></div>")
        sb.appendLine("<div>प्रश्न संख्या: ${report.questionCount} | पूर्णांक: ${formatPratibhaNumber(report.totalMaxMarks)} | दक्षता: ${if (blank) "—" else "${report.overallMasteryPct}%"}</div>")
        sb.appendLine("</div>")

        if (report.hasBlueprintMismatch) {
            sb.appendLine("<div class=\"chart-box\" style=\"background:#fffbeb;\"><b>नोट:</b> ${escapeHtml(report.blueprintMismatchDetails)}</div>")
        }

        // Optional Visual Charts for Print
        if (showChartsOnPrint && !blank && report.loRows.isNotEmpty()) {
            sb.appendLine("<div class=\"chart-box\">")
            sb.appendLine("<b>LO दक्षता प्रतिशत चार्ट (कमजोर क्षेत्र सबसे ऊपर — कठिन सीमा &lt;${report.hardThresholdPct}%, दक्ष &gt;${report.masteredThresholdPct}%)</b>")
            report.loRows.sortedBy { it.loMasteryPct }.take(15).forEach { lo ->
                val fillCol = when (lo.difficultyLevel) {
                    Prapatra3DifficultyLevel.HARD -> "#dc2626"
                    Prapatra3DifficultyLevel.MODERATE -> "#d97706"
                    Prapatra3DifficultyLevel.EASY -> "#16a34a"
                    Prapatra3DifficultyLevel.NO_DATA -> "#94a3b8"
                }
                sb.appendLine("<div class=\"bar-row\">")
                sb.appendLine("<div class=\"bar-lbl\">${escapeHtml(lo.loCode)} (${lo.questionNumbersLabel})</div>")
                sb.appendLine("<div class=\"bar-track\"><div class=\"bar-fill\" style=\"width:${lo.loMasteryPct}%; background:$fillCol;\"></div></div>")
                sb.appendLine("<div style=\"width:36px;text-align:right;font-weight:700;\">${lo.loMasteryPct}%</div>")
                sb.appendLine("</div>")
            }
            sb.appendLine("</div>")
        }

        // Table A — Question-wise Item Analysis
        if (viewMode == Prapatra3ViewMode.COMBINED_FULL || viewMode == Prapatra3ViewMode.TABLE_A_QUESTIONS) {
            sb.appendLine("<div class=\"summary-block\">")
            sb.appendLine("<div class=\"sec-heading\">तालिका (अ) — प्रश्नवार विश्लेषण (कठिन क्षेत्र &lt;${report.hardThresholdPct}% • दक्ष &gt;${report.masteredThresholdPct}%)</div>")
            sb.appendLine("<table><thead><tr>")
            sb.appendLine("<th>प्र.क्र.</th>")
            if (showQuestionText) sb.appendLine("<th>प्रश्न / प्रकार</th>")
            sb.appendLine("<th>LO कोड व विवरण</th>")
            sb.appendLine("<th>पू.अ.</th><th>उपस्थित (प्रविष्ट)</th><th>पूर्ण सही</th>")
            if (showPartCol) sb.appendLine("<th>आंशिक सही</th>")
            sb.appendLine("<th>शून्य (0)</th>")
            if (showPartialAndBlank) sb.appendLine("<th>अप्रयासित (—)</th>")
            sb.appendLine("<th>औसत अंक</th><th>दक्षता %</th><th>स्तर</th>")
            sb.appendLine("</tr></thead><tbody>")

            filteredQuestions.forEach { q ->
                val lvlCls = when (q.difficultyLevel) {
                    Prapatra3DifficultyLevel.HARD -> "lvl-hard"
                    Prapatra3DifficultyLevel.MODERATE -> "lvl-mod"
                    Prapatra3DifficultyLevel.EASY -> "lvl-easy"
                    Prapatra3DifficultyLevel.NO_DATA -> ""
                }
                sb.appendLine("<tr>")
                sb.appendLine("<td><b>Q${q.questionNo}</b></td>")
                if (showQuestionText) {
                    val txt = q.questionText.ifBlank { q.questionType }.ifBlank { "प्रश्न ${q.questionNo}" }
                    sb.appendLine("<td class=\"text-left\">${escapeHtml(txt)}</td>")
                }
                sb.appendLine("<td class=\"text-left\"><b>${escapeHtml(q.loCode)}</b> — ${escapeHtml(q.loDescription)}</td>")
                sb.appendLine("<td>${formatPratibhaNumber(q.maxMarks)}</td>")
                sb.appendLine("<td>${if (blank) "" else q.presentWithEntryCount}</td>")
                sb.appendLine("<td>${if (blank) "" else "${q.fullCount} (${q.fullPct}%)"}</td>")
                if (showPartCol) sb.appendLine("<td>${if (blank) "" else "${q.partialCount} (${q.partialPct}%)"}</td>")
                sb.appendLine("<td>${if (blank) "" else "${q.zeroCount} (${q.zeroPct}%)"}</td>")
                if (showPartialAndBlank) sb.appendLine("<td>${if (blank) "" else q.unattemptedCount}</td>")
                sb.appendLine("<td>${if (blank) "" else formatPratibhaNumber(q.avgMarks)}</td>")
                sb.appendLine("<td><b>${if (blank) "" else "${q.masteryPct}%"}</b></td>")
                sb.appendLine("<td class=\"$lvlCls\">${if (blank) "" else q.difficultyLevel.labelHi}</td>")
                sb.appendLine("</tr>")
            }

            if (!blank) {
                sb.appendLine("<tr class=\"grand-total\">")
                sb.appendLine("<td>योग</td>")
                if (showQuestionText) sb.appendLine("<td class=\"text-left\">कुल प्रश्न: ${filteredQuestions.size}</td>")
                sb.appendLine("<td class=\"text-left\">कठिन: ${report.hardQuestionCount} | मध्यम: ${report.moderateQuestionCount} | दक्ष: ${report.easyQuestionCount}</td>")
                sb.appendLine("<td>${formatPratibhaNumber(report.totalMaxMarks)}</td>")
                sb.appendLine("<td>${report.presentCount}</td>")
                sb.appendLine("<td>${filteredQuestions.sumOf { it.fullCount }}</td>")
                if (showPartCol) sb.appendLine("<td>${filteredQuestions.sumOf { it.partialCount }}</td>")
                sb.appendLine("<td>${filteredQuestions.sumOf { it.zeroCount }}</td>")
                if (showPartialAndBlank) sb.appendLine("<td>${filteredQuestions.sumOf { it.unattemptedCount }}</td>")
                sb.appendLine("<td>—</td>")
                sb.appendLine("<td>${report.overallMasteryPct}%</td>")
                sb.appendLine("<td>—</td>")
                sb.appendLine("</tr>")
            }
            sb.appendLine("</tbody></table></div>")
        }

        // Table B — Learning Outcome (LO) Consolidated Analysis
        if (viewMode == Prapatra3ViewMode.COMBINED_FULL || viewMode == Prapatra3ViewMode.TABLE_B_LOS) {
            sb.appendLine("<div class=\"summary-block\">")
            sb.appendLine("<div class=\"sec-heading\">तालिका (ब) — अधिगम प्रतिफल (LO) आधारित दक्षता विश्लेषण</div>")
            sb.appendLine("<table><thead><tr>")
            sb.appendLine("<th>LO कोड</th><th>अधिगम प्रतिफल (LO विवरण)</th><th>संबद्ध प्रश्न</th><th>कुल अंक</th><th>उपस्थित प्रतिक्रियाएँ</th><th>प्राप्त / संभाव्य</th><th>LO दक्षता %</th><th>कमजोर विद्यार्थी</th><th>प्राथमिकता</th>")
            sb.appendLine("</tr></thead><tbody>")

            filteredLos.forEach { lo ->
                val lvlCls = when (lo.difficultyLevel) {
                    Prapatra3DifficultyLevel.HARD -> "lvl-hard"
                    Prapatra3DifficultyLevel.MODERATE -> "lvl-mod"
                    Prapatra3DifficultyLevel.EASY -> "lvl-easy"
                    Prapatra3DifficultyLevel.NO_DATA -> ""
                }
                sb.appendLine("<tr>")
                sb.appendLine("<td><b>${escapeHtml(lo.loCode)}</b></td>")
                sb.appendLine("<td class=\"text-left\">${escapeHtml(lo.loDescription)}</td>")
                sb.appendLine("<td>${escapeHtml(lo.questionNumbersLabel)}</td>")
                sb.appendLine("<td>${formatPratibhaNumber(lo.totalMaxMarks)}</td>")
                sb.appendLine("<td>${if (blank) "" else lo.presentDenominatorResponses}</td>")
                sb.appendLine("<td>${if (blank) "" else "${formatPratibhaNumber(lo.totalObtainedMarks)} / ${formatPratibhaNumber(lo.totalPossibleMarks)}"}</td>")
                sb.appendLine("<td><b>${if (blank) "" else "${lo.loMasteryPct}%"}</b></td>")
                sb.appendLine("<td>${if (blank) "" else lo.weakStudentCount}</td>")
                sb.appendLine("<td class=\"$lvlCls\">${if (blank) "" else lo.difficultyLevel.priorityHi}</td>")
                sb.appendLine("</tr>")
            }
            sb.appendLine("</tbody></table></div>")
        }

        // Table C — Student × Question Item-wise Matrix
        if (viewMode == Prapatra3ViewMode.COMBINED_FULL || viewMode == Prapatra3ViewMode.TABLE_C_MATRIX) {
            sb.appendLine("<div class=\"summary-block\">")
            sb.appendLine("<div class=\"sec-heading\">तालिका (स) — विद्यार्थीवार × प्रश्नवार अंक ग्रिड (Student × Question Matrix)</div>")
            sb.appendLine("<table><thead><tr>")
            sb.appendLine("<th>क्र.</th><th>स्कॉलर</th><th>विद्यार्थी का नाम</th>")
            if (report.sectionIds.size > 1) sb.appendLine("<th>से.</th>")
            val qCols = report.questionRows.sortedBy { it.questionNo }
            qCols.forEach { q ->
                sb.appendLine("<th>Q${q.questionNo}<br>(${formatPratibhaNumber(q.maxMarks)})</th>")
            }
            sb.appendLine("<th>योग</th><th>ग्रेड</th><th>प्रपत्र-1</th>")
            sb.appendLine("</tr></thead><tbody>")

            report.studentMatrixRows.forEach { stu ->
                sb.appendLine("<tr>")
                sb.appendLine("<td>${stu.serialNo}</td>")
                sb.appendLine("<td>${escapeHtml(stu.scholarNo.ifBlank { stu.rollNo })}</td>")
                sb.appendLine("<td class=\"text-left\"><b>${escapeHtml(stu.studentName)}</b></td>")
                if (report.sectionIds.size > 1) sb.appendLine("<td>${escapeHtml(stu.sectionName)}</td>")
                if (stu.isAbsent) {
                    sb.appendLine("<td colspan=\"${qCols.size}\" class=\"absent-text\">अनुपस्थित (Absent)</td>")
                    sb.appendLine("<td class=\"absent-text\">Absent</td>")
                    sb.appendLine("<td>—</td>")
                    sb.appendLine("<td>✓</td>")
                } else {
                    qCols.forEach { q ->
                        val disp = stu.cellDisplays[q.questionNo].orEmpty()
                        val lvl = stu.cellLevels[q.questionNo] ?: -1
                        val cls = when (lvl) {
                            2 -> "cell-full"
                            1 -> "cell-part"
                            0 -> "cell-zero"
                            else -> ""
                        }
                        sb.appendLine("<td class=\"$cls\">${escapeHtml(disp)}</td>")
                    }
                    sb.appendLine("<td><b>${escapeHtml(stu.totalDisplay)}</b></td>")
                    sb.appendLine("<td><b>${escapeHtml(stu.overallGrade)}</b></td>")
                    sb.appendLine("<td>${if (stu.prapatra1Reconciled) "✓" else "!"}</td>")
                }
                sb.appendLine("</tr>")
            }
            sb.appendLine("</tbody></table></div>")
        }

        // Footnote & Signatures
        sb.appendLine("<div class=\"footnote\">नोट: अनुपस्थित विद्यार्थियों को किसी भी प्रश्न या LO प्रतिशत गणना में शामिल नहीं किया गया है। रिक्त (—) प्रविष्टि को शून्य (0) नहीं माना गया है।</div>")
        sb.appendLine("<div class=\"signature-footer\"><div class=\"signatures\">")
        sb.appendLine("<div class=\"sig-col\">विषय शिक्षक के हस्ताक्षर</div>")
        sb.appendLine("<div class=\"sig-col\">प्रधानाध्यापक के हस्ताक्षर एवं शाला सील</div>")
        sb.appendLine("<div class=\"sig-col\">जन शिक्षक / सत्यापनकर्ता के हस्ताक्षर</div>")
        sb.appendLine("</div><div class=\"gen-footer\">Prapatra-3 • Session ${escapeHtml(report.academicSession)} • $stamp</div>")
        sb.appendLine(
            DocumentVerificationHelper.buildWatermarkHtmlFooter(
                documentType = "प्रपत्र-3 (${report.className}-${report.sectionLabel} • ${report.subjectName})",
                audit = ExportAuditContext(
                    documentScope = "Prapatra3|${report.className}|${report.subjectKey}",
                    academicSession = report.academicSession
                )
            )
        )
        sb.appendLine("</div></body></html>")
        return sb.toString()
    }

    fun buildRemedialGroupHtml(
        report: Prapatra3Report,
        focusTitleHi: String,
        weakStudents: List<Prapatra3WeakStudentItem>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE html><html lang=\"hi\"><head><meta charset=\"UTF-8\">")
        sb.appendLine("<style>")
        sb.appendLine("@font-face { font-family: 'Noto Sans Devanagari'; src: url('file:///android_res/font/noto_sans_devanagari.ttf'); }")
        sb.appendLine("@page { size: A4 portrait; margin: 10mm; }")
        sb.appendLine("body { font-family: 'Noto Sans Devanagari', sans-serif; color: #000; font-size: 11px; }")
        sb.appendLine("h2 { margin: 0 0 4px; text-align: center; }")
        sb.appendLine("table { width: 100%; border-collapse: collapse; margin-top: 8px; }")
        sb.appendLine("th, td { border: 1px solid #000; padding: 5px; text-align: center; }")
        sb.appendLine("th { background: #f1f5f9; }")
        sb.appendLine("td.left { text-align: left; }")
        sb.appendLine("</style></head><body>")
        sb.appendLine("<h2>निदानात्मक शिक्षण समूह सूची (प्रपत्र-3 • ${escapeHtml(report.subjectName)})</h2>")
        sb.appendLine("<div style=\"text-align:center;font-weight:bold;\">कक्षा ${escapeHtml(report.className)} (${escapeHtml(report.sectionLabel)}) • सत्र ${escapeHtml(report.academicSession)} • ${escapeHtml(focusTitleHi)}</div>")
        sb.appendLine("<table><thead><tr><th>क्र.</th><th>स्कॉलर/रोल</th><th>विद्यार्थी का नाम</th><th>पिता का नाम</th><th>सेक्शन</th><th>प्रश्न</th><th>प्राप्तांक</th><th>पुनर्मूल्यांकन प्रगति</th></tr></thead><tbody>")
        weakStudents.forEachIndexed { idx, s ->
            val mStr = if (s.isUnattempted) "अप्रयासित" else "${formatPratibhaNumber(s.obtainedMarks ?: 0.0)} / ${formatPratibhaNumber(s.maxMarks)}"
            sb.appendLine("<tr><td>${idx + 1}</td><td>${escapeHtml(s.scholarNo.ifBlank { s.rollNo })}</td><td class=\"left\"><b>${escapeHtml(s.studentName)}</b></td><td class=\"left\">${escapeHtml(s.fatherName)}</td><td>${escapeHtml(s.sectionName)}</td><td>Q${s.questionNo} (${escapeHtml(s.loCode)})</td><td>$mStr</td><td></td></tr>")
        }
        sb.appendLine("</tbody></table>")
        sb.appendLine("<div style=\"margin-top:32px;display:flex;justify-content:space-between;font-weight:bold;\"><span>विषय शिक्षक के हस्ताक्षर</span><span>प्रधानाध्यापक के हस्ताक्षर</span></div>")
        sb.appendLine("</body></html>")
        return sb.toString()
    }

    fun printViaWebView(
        context: Context,
        report: Prapatra3Report,
        viewMode: Prapatra3ViewMode,
        paperSize: Prapatra3PaperSize,
        showQuestionText: Boolean,
        showPartialAndBlank: Boolean,
        hardSpotsOnly: Boolean,
        showCopiedBadge: Boolean,
        showChartsOnPrint: Boolean,
        onError: (String) -> Unit
    ) {
        val html = buildPrintableHtml(
            report = report,
            viewMode = viewMode,
            paperSize = paperSize,
            showQuestionText = showQuestionText,
            showPartialAndBlank = showPartialAndBlank,
            hardSpotsOnly = hardSpotsOnly,
            showCopiedBadge = showCopiedBadge,
            showChartsOnPrint = showChartsOnPrint
        )
        launchHtmlPrint(
            context = context,
            html = html,
            jobName = "Prapatra3_${report.className}_${report.subjectKey}",
            mediaSize = if (paperSize == Prapatra3PaperSize.A3_LANDSCAPE) PrintAttributes.MediaSize.ISO_A3.asLandscape() else PrintAttributes.MediaSize.ISO_A4.asLandscape(),
            onError = onError
        )
    }

    fun printRemedialGroupSheet(
        context: Context,
        report: Prapatra3Report,
        focusTitleHi: String,
        weakStudents: List<Prapatra3WeakStudentItem>,
        onError: (String) -> Unit
    ) {
        val html = buildRemedialGroupHtml(report, focusTitleHi, weakStudents)
        launchHtmlPrint(
            context = context,
            html = html,
            jobName = "RemedialGroup_${report.className}_${report.subjectKey}",
            mediaSize = PrintAttributes.MediaSize.ISO_A4,
            onError = onError
        )
    }

    private fun launchHtmlPrint(
        context: Context,
        html: String,
        jobName: String,
        mediaSize: PrintAttributes.MediaSize,
        onError: (String) -> Unit
    ) {
        val activity = context.findActivity()
        if (activity == null) {
            onError("प्रिंट शुरू करने के लिए सक्रिय स्क्रीन उपलब्ध नहीं है।")
            return
        }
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
                        val adapter = webView.createPrintDocumentAdapter(jobName)
                        val attrs = PrintAttributes.Builder()
                            .setMediaSize(mediaSize)
                            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                            .build()
                        pm.print(jobName, adapter, attrs)
                    }
                }
                webView.loadDataWithBaseURL("file:///android_res/", html, "text/html", "UTF-8", null)
            }.onFailure {
                onError("प्रिंट त्रुटि: ${it.localizedMessage}")
            }
        }
    }

    // =========================================================================
    // 2. OFFLINE VECTOR PDF GENERATOR (PdfDocument)
    // =========================================================================

    fun generatePdf(
        context: Context,
        report: Prapatra3Report,
        viewMode: Prapatra3ViewMode = Prapatra3ViewMode.COMBINED_FULL,
        paperSize: Prapatra3PaperSize = Prapatra3PaperSize.A4_LANDSCAPE,
        hardSpotsOnly: Boolean = false
    ): Result<ExportedArtifact> = runCatching {
        val pageW = if (paperSize == Prapatra3PaperSize.A3_LANDSCAPE) A3_LANDSCAPE_W else A4_LANDSCAPE_W
        val pageH = if (paperSize == Prapatra3PaperSize.A3_LANDSCAPE) A3_LANDSCAPE_H else A4_LANDSCAPE_H
        val margin = 20f
        val contentW = pageW - margin * 2f

        val baseTf = ResourcesCompat.getFont(context, R.font.noto_sans_devanagari) ?: Typeface.DEFAULT
        val boldTf = Typeface.create(baseTf, Typeface.BOLD)
        val doc = PdfDocument()

        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = boldTf; textSize = 13f; color = Color.BLACK; textAlign = Paint.Align.CENTER }
        val rightP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = boldTf; textSize = 10f; color = Color.BLACK; textAlign = Paint.Align.RIGHT }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = boldTf; textSize = 8.8f; color = Color.BLACK; textAlign = Paint.Align.CENTER }
        val metaP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = boldTf; textSize = 7.5f; color = Color.BLACK }
        val secP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = boldTf; textSize = 8.6f; color = Color.rgb(30, 53, 94) }
        val cellP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = baseTf; textSize = 7.2f; color = Color.BLACK }
        val cellBoldP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = boldTf; textSize = 7.2f; color = Color.BLACK }
        val absentP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = boldTf; textSize = 7.2f; color = Color.rgb(220, 38, 38) }
        val hardP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = boldTf; textSize = 7.2f; color = Color.rgb(153, 27, 27) }
        val easyP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = boldTf; textSize = 7.2f; color = Color.rgb(22, 101, 52) }
        val borderP = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 0.6f; color = Color.BLACK }
        val hdrBg = Paint().apply { style = Paint.Style.FILL; color = Color.rgb(241, 245, 249) }
        val hardBg = Paint().apply { style = Paint.Style.FILL; color = Color.rgb(254, 226, 226) }
        val easyBg = Paint().apply { style = Paint.Style.FILL; color = Color.rgb(220, 252, 231) }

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

            canvas!!.drawText("प्रतिभा पर्व सत्र ${report.academicSession}", pageW / 2f, margin + 12f, titleP)
            canvas!!.drawText("शैक्षिक मूल्यांकन प्रपत्र-3", pageW - margin, margin + 12f, rightP)
            canvas!!.drawText("प्रश्नवार एवं अधिगम प्रतिफल (LO) आधारित विश्लेषण — कक्षा ${report.className} (${report.sectionLabel}) • ${report.subjectName}", pageW / 2f, margin + 24f, subP)

            val metaTop = margin + 28f
            val metaH = 22f
            canvas!!.drawRect(margin, metaTop, pageW - margin, metaTop + metaH, hdrBg)
            canvas!!.drawRect(margin, metaTop, pageW - margin, metaTop + metaH, borderP)
            canvas!!.drawText(
                "शाला: ${report.schoolNameHi.take(48)}  |  डाइस: ${report.udiseCode}  |  उपस्थित: ${report.presentCount}/${report.enrolledCount}  |  अनुपस्थित: ${report.absentCount}  |  दक्षता: ${report.overallMasteryPct}%",
                margin + 6f, metaTop + 14f, metaP
            )
            y = metaTop + metaH + 8f
        }

        fun ensureSpace(needed: Float) {
            if (canvas == null || y + needed > pageH - margin) startPage()
        }

        fun drawRow(widths: FloatArray, vals: List<Pair<String, Paint>>, h: Float, bg: Paint? = null, leftIdx: Set<Int> = emptySet()) {
            ensureSpace(h + 1f)
            val c = canvas!!
            var x = margin
            widths.forEachIndexed { i, w ->
                bg?.let { c.drawRect(x, y, x + w, y + h, it) }
                c.drawRect(x, y, x + w, y + h, borderP)
                val (raw, p) = vals.getOrElse(i) { "" to cellP }
                val txt = raw.take(((w / 4.0f).toInt()).coerceAtLeast(3))
                val ty = y + h / 2f + p.textSize * 0.35f
                if (i in leftIdx) {
                    p.textAlign = Paint.Align.LEFT; c.drawText(txt, x + 3f, ty, p)
                } else {
                    p.textAlign = Paint.Align.CENTER; c.drawText(txt, x + w / 2f, ty, p)
                }
                x += w
            }
            y += h
        }

        startPage()
        val qs = if (hardSpotsOnly) report.questionRows.filter { it.isHardSpot } else report.questionRows
        val los = if (hardSpotsOnly) report.loRows.filter { it.difficultyLevel == Prapatra3DifficultyLevel.HARD } else report.loRows

        // Table A
        if (viewMode == Prapatra3ViewMode.COMBINED_FULL || viewMode == Prapatra3ViewMode.TABLE_A_QUESTIONS) {
            ensureSpace(34f)
            canvas!!.drawText("तालिका (अ) — प्रश्नवार विश्लेषण", margin, y + 8f, secP); y += 12f
            val wA = floatArrayOf(0.05f, 0.08f, 0.31f, 0.05f, 0.07f, 0.08f, 0.07f, 0.07f, 0.07f, 0.15f).map { it * contentW }.toFloatArray()
            drawRow(
                wA,
                listOf("प्र." to cellBoldP, "LO कोड" to cellBoldP, "LO विवरण" to cellBoldP, "अंक" to cellBoldP, "उप." to cellBoldP, "पूर्ण" to cellBoldP, "आंशिक" to cellBoldP, "शून्य" to cellBoldP, "दक्ष %" to cellBoldP, "स्तर" to cellBoldP),
                16f, hdrBg
            )
            qs.forEach { q ->
                val bg = when (q.difficultyLevel) {
                    Prapatra3DifficultyLevel.HARD -> hardBg
                    Prapatra3DifficultyLevel.EASY -> easyBg
                    else -> null
                }
                val lp = when (q.difficultyLevel) {
                    Prapatra3DifficultyLevel.HARD -> hardP
                    Prapatra3DifficultyLevel.EASY -> easyP
                    else -> cellBoldP
                }
                drawRow(
                    wA,
                    listOf(
                        "Q${q.questionNo}" to cellBoldP, q.loCode to cellBoldP, q.loDescription to cellP,
                        formatPratibhaNumber(q.maxMarks) to cellP, "${q.presentWithEntryCount}" to cellP,
                        "${q.fullCount}(${q.fullPct}%)" to cellP, "${q.partialCount}" to cellP,
                        "${q.zeroCount}(${q.zeroPct}%)" to cellP, "${q.masteryPct}%" to lp, q.difficultyLevel.labelHi to lp
                    ),
                    14f, bg, leftIdx = setOf(2)
                )
            }
            y += 6f
        }

        // Table B
        if (viewMode == Prapatra3ViewMode.COMBINED_FULL || viewMode == Prapatra3ViewMode.TABLE_B_LOS) {
            ensureSpace(34f)
            canvas!!.drawText("तालिका (ब) — अधिगम प्रतिफल (LO) विश्लेषण", margin, y + 8f, secP); y += 12f
            val wB = floatArrayOf(0.11f, 0.34f, 0.14f, 0.06f, 0.08f, 0.08f, 0.07f, 0.12f).map { it * contentW }.toFloatArray()
            drawRow(
                wB,
                listOf("LO कोड" to cellBoldP, "अधिगम प्रतिफल विवरण" to cellBoldP, "प्रश्न" to cellBoldP, "अंक" to cellBoldP, "प्रतिक्रिया" to cellBoldP, "दक्ष %" to cellBoldP, "कमजोर" to cellBoldP, "प्राथमिकता" to cellBoldP),
                16f, hdrBg
            )
            los.forEach { lo ->
                val bg = if (lo.difficultyLevel == Prapatra3DifficultyLevel.HARD) hardBg else if (lo.difficultyLevel == Prapatra3DifficultyLevel.EASY) easyBg else null
                drawRow(
                    wB,
                    listOf(
                        lo.loCode to cellBoldP, lo.loDescription to cellP, lo.questionNumbersLabel to cellP,
                        formatPratibhaNumber(lo.totalMaxMarks) to cellP, "${lo.presentDenominatorResponses}" to cellP,
                        "${lo.loMasteryPct}%" to cellBoldP, "${lo.weakStudentCount}" to cellP, lo.difficultyLevel.priorityHi to cellBoldP
                    ),
                    14f, bg, leftIdx = setOf(1)
                )
            }
            y += 6f
        }

        // Table C
        if (viewMode == Prapatra3ViewMode.COMBINED_FULL || viewMode == Prapatra3ViewMode.TABLE_C_MATRIX) {
            ensureSpace(34f)
            canvas!!.drawText("तालिका (स) — विद्यार्थीवार × प्रश्नवार अंक ग्रिड", margin, y + 8f, secP); y += 12f
            val qCols = report.questionRows.sortedBy { it.questionNo }
            val fixedPre = 0.04f + 0.15f + 0.04f
            val fixedPost = 0.05f + 0.045f
            val qW = ((1.0f - fixedPre - fixedPost) / qCols.size.coerceAtLeast(1)).coerceAtLeast(0.015f)
            val weightsC = (listOf(0.04f, 0.15f, 0.04f) + List(qCols.size) { qW } + listOf(0.05f, 0.045f))
            val scaleC = contentW / weightsC.sum()
            val wC = weightsC.map { it * scaleC }.toFloatArray()
            val hdrsC = listOf("क्र." to cellBoldP, "नाम" to cellBoldP, "से." to cellBoldP) +
                qCols.map { "Q${it.questionNo}" to cellBoldP } + listOf("योग" to cellBoldP, "ग्रेड" to cellBoldP)
            drawRow(wC, hdrsC, 15f, hdrBg)
            report.studentMatrixRows.forEach { stu ->
                val vals = if (stu.isAbsent) {
                    listOf("${stu.serialNo}" to cellP, stu.studentName to cellBoldP, stu.sectionName to cellP) +
                        qCols.map { "AB" to absentP } + listOf("Absent" to absentP, "—" to absentP)
                } else {
                    listOf("${stu.serialNo}" to cellP, stu.studentName to cellBoldP, stu.sectionName to cellP) +
                        qCols.map { q -> (stu.cellDisplays[q.questionNo] ?: "") to cellP } +
                        listOf(stu.totalDisplay to cellBoldP, stu.overallGrade to cellBoldP)
                }
                drawRow(wC, vals, 13.5f, null, leftIdx = setOf(1))
            }
        }

        // Signatures
        ensureSpace(36f)
        val sigY = maxOf(y + 20f, pageH - margin - 16f)
        val sigP = Paint(metaP).apply { textAlign = Paint.Align.CENTER }
        canvas!!.drawLine(margin, sigY - 10f, margin + contentW * 0.28f, sigY - 10f, borderP)
        canvas!!.drawText("विषय शिक्षक के हस्ताक्षर", margin + contentW * 0.14f, sigY, sigP)
        canvas!!.drawLine(margin + contentW * 0.36f, sigY - 10f, margin + contentW * 0.64f, sigY - 10f, borderP)
        canvas!!.drawText("प्रधानाध्यापक के हस्ताक्षर एवं शाला सील", margin + contentW * 0.50f, sigY, sigP)
        canvas!!.drawLine(margin + contentW * 0.72f, sigY - 10f, pageW - margin, sigY - 10f, borderP)
        canvas!!.drawText("जन शिक्षक / सत्यापनकर्ता के हस्ताक्षर", margin + contentW * 0.86f, sigY, sigP)
        DocumentVerificationHelper.drawCanvasWatermarkFooter(
            canvas = canvas!!,
            pageWidth = pageW.toFloat(),
            baselineY = pageH - 8f,
            scale = 1f,
            typeface = metaP.typeface ?: Typeface.DEFAULT,
            documentType = "प्रपत्र-3 (${report.className}-${report.sectionLabel} • ${report.subjectName})",
            audit = ExportAuditContext(
                documentScope = "Prapatra3|${report.className}|${report.subjectKey}",
                academicSession = report.academicSession
            )
        )

        page?.let { doc.finishPage(it) }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "PratibhaParv_Prapatra3_${report.className}_${report.subjectKey}_$stamp.pdf"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(file = outFile, mimeType = "application/pdf", displayName = fileName)
    }

    // =========================================================================
    // 3. 5-SHEET EXCEL WORKBOOK (.xlsx) WITH DYNAMIC FORMULAS
    // =========================================================================

    private data class XlsxCell(
        val value: String = "",
        val isNumeric: Boolean = false,
        val formula: String? = null,
        val styleIndex: Int = 1 // 0=default, 1=bordered, 2=header, 3=absentRed, 4=titleBold
    )

    fun generateExcelWorkbook(
        context: Context,
        report: Prapatra3Report
    ): Result<ExportedArtifact> = runCatching {
        val sheets = mutableListOf<Triple<String, List<List<XlsxCell>>, List<String>>>()

        // Sheet 1: Question_Analysis (Table A with live %, SUM, AVERAGE)
        val wsQ = mutableListOf<List<XlsxCell>>()
        wsQ.add(listOf(XlsxCell("प्रतिभा पर्व सत्र ${report.academicSession} — प्रपत्र-3 तालिका (अ) प्रश्नवार विश्लेषण (${report.className}-${report.sectionLabel} • ${report.subjectName})", styleIndex = 4)))
        wsQ.add(
            listOf("प्र.क्र.", "प्रकार / प्रश्न", "LO कोड", "LO विवरण", "पूर्णांक", "उपस्थित (प्रविष्ट)", "पूर्ण सही", "आंशिक सही", "शून्य (0)", "अप्रयासित", "औसत अंक", "कुल प्राप्त अंक", "दक्षता %", "कठिनाई स्तर")
                .map { XlsxCell(it, styleIndex = 2) }
        )
        val firstQ = 3
        report.questionRows.sortedBy { it.questionNo }.forEachIndexed { idx, q ->
            val r = firstQ + idx
            wsQ.add(
                listOf(
                    XlsxCell("Q${q.questionNo}", styleIndex = 2),
                    XlsxCell(q.questionText.ifBlank { q.questionType }),
                    XlsxCell(q.loCode, styleIndex = 2),
                    XlsxCell(q.loDescription),
                    XlsxCell(formatPratibhaNumber(q.maxMarks), isNumeric = true),
                    XlsxCell("${q.presentWithEntryCount}", isNumeric = true),
                    XlsxCell("${q.fullCount}", isNumeric = true),
                    XlsxCell("${q.partialCount}", isNumeric = true),
                    XlsxCell("${q.zeroCount}", isNumeric = true, styleIndex = if (q.zeroCount > 0) 3 else 1),
                    XlsxCell("${q.unattemptedCount}", isNumeric = true),
                    XlsxCell(formatPratibhaNumber(q.avgMarks), isNumeric = true, formula = "IF(F$r>0,ROUND(L$r/F$r,2),0)"),
                    XlsxCell(formatPratibhaNumber(q.totalMarksObtained), isNumeric = true),
                    XlsxCell("${q.masteryPct}", isNumeric = true, formula = "IF(AND(E$r>0,F$r>0),ROUND((L$r/(E$r*F$r))*100,0),0)", styleIndex = if (q.isHardSpot) 3 else 2),
                    XlsxCell(q.difficultyLevel.labelHi, formula = "IF(F$r=0,\"No Data\",IF(M$r<${report.hardThresholdPct},\"Hard Spot\",IF(M$r>${report.masteredThresholdPct},\"Mastered\",\"Moderate\")))")
                )
            )
        }
        val lastQ = firstQ + report.questionRows.size - 1
        if (report.questionRows.isNotEmpty()) {
            wsQ.add(
                listOf(
                    XlsxCell("कुल", styleIndex = 2),
                    XlsxCell("समग्र योग / औसत", styleIndex = 2),
                    XlsxCell("", styleIndex = 2),
                    XlsxCell("", styleIndex = 2),
                    XlsxCell(formatPratibhaNumber(report.totalMaxMarks), isNumeric = true, formula = "SUM(E$firstQ:E$lastQ)", styleIndex = 2),
                    XlsxCell("${report.presentCount}", isNumeric = true, styleIndex = 2),
                    XlsxCell("${report.questionRows.sumOf { it.fullCount }}", isNumeric = true, formula = "SUM(G$firstQ:G$lastQ)", styleIndex = 2),
                    XlsxCell("${report.questionRows.sumOf { it.partialCount }}", isNumeric = true, formula = "SUM(H$firstQ:H$lastQ)", styleIndex = 2),
                    XlsxCell("${report.questionRows.sumOf { it.zeroCount }}", isNumeric = true, formula = "SUM(I$firstQ:I$lastQ)", styleIndex = 2),
                    XlsxCell("${report.questionRows.sumOf { it.unattemptedCount }}", isNumeric = true, formula = "SUM(J$firstQ:J$lastQ)", styleIndex = 2),
                    XlsxCell("0", isNumeric = true, formula = "AVERAGE(K$firstQ:K$lastQ)", styleIndex = 2),
                    XlsxCell(formatPratibhaNumber(report.questionRows.sumOf { it.totalMarksObtained }), isNumeric = true, formula = "SUM(L$firstQ:L$lastQ)", styleIndex = 2),
                    XlsxCell("${report.overallMasteryPct}", isNumeric = true, formula = "AVERAGE(M$firstQ:M$lastQ)", styleIndex = 2),
                    XlsxCell("Hard: ${report.hardQuestionCount}", styleIndex = 2)
                )
            )
        }
        sheets += Triple("Question_Analysis", wsQ, listOf("A1:N1"))

        // Sheet 2: LO_Analysis (Table B)
        val wsLo = mutableListOf<List<XlsxCell>>()
        wsLo.add(listOf(XlsxCell("प्रपत्र-3 तालिका (ब) — अधिगम प्रतिफल (LO) विश्लेषण", styleIndex = 4)))
        wsLo.add(listOf("LO कोड", "अधिगम प्रतिफल विवरण", "संबद्ध प्रश्न", "कुल अंक", "उपस्थित प्रतिक्रियाएँ", "प्राप्त अंक", "संभाव्य अंक", "LO दक्षता %", "कमजोर विद्यार्थी", "प्राथमिकता").map { XlsxCell(it, styleIndex = 2) })
        val firstLo = 3
        report.loRows.forEachIndexed { idx, lo ->
            val r = firstLo + idx
            wsLo.add(
                listOf(
                    XlsxCell(lo.loCode, styleIndex = 2),
                    XlsxCell(lo.loDescription),
                    XlsxCell(lo.questionNumbersLabel),
                    XlsxCell(formatPratibhaNumber(lo.totalMaxMarks), isNumeric = true),
                    XlsxCell("${lo.presentDenominatorResponses}", isNumeric = true),
                    XlsxCell(formatPratibhaNumber(lo.totalObtainedMarks), isNumeric = true),
                    XlsxCell(formatPratibhaNumber(lo.totalPossibleMarks), isNumeric = true),
                    XlsxCell("${lo.loMasteryPct}", isNumeric = true, formula = "IF(G$r>0,ROUND((F$r/G$r)*100,0),0)", styleIndex = if (lo.difficultyLevel == Prapatra3DifficultyLevel.HARD) 3 else 2),
                    XlsxCell("${lo.weakStudentCount}", isNumeric = true),
                    XlsxCell(lo.difficultyLevel.priorityHi)
                )
            )
        }
        sheets += Triple("LO_Analysis", wsLo, listOf("A1:J1"))

        // Sheet 3: Student_Matrix (Table C with dynamic SUM across Q columns)
        val wsM = mutableListOf<List<XlsxCell>>()
        val qCols = report.questionRows.sortedBy { it.questionNo }
        val hdrM = listOf("क्र.", "स्कॉलर नं.", "विद्यार्थी का नाम", "पिता का नाम", "सेक्शन", "स्थिति") +
            qCols.map { "Q${it.questionNo}" } + listOf("योग (Formula)", "ग्रेड", "प्रपत्र-1 मिलान")
        wsM.add(hdrM.map { XlsxCell(it, styleIndex = 2) })
        val firstQColIdx = 6
        val lastQColIdx = firstQColIdx + qCols.size - 1
        val startColLet = excelColName(firstQColIdx)
        val endColLet = excelColName(lastQColIdx.coerceAtLeast(firstQColIdx))
        report.studentMatrixRows.forEachIndexed { idx, stu ->
            val r = idx + 2
            val rowCells = mutableListOf<XlsxCell>()
            rowCells += XlsxCell("${stu.serialNo}", isNumeric = true)
            rowCells += XlsxCell(stu.scholarNo.ifBlank { stu.rollNo })
            rowCells += XlsxCell(stu.studentName)
            rowCells += XlsxCell(stu.fatherName)
            rowCells += XlsxCell(stu.sectionName)
            rowCells += XlsxCell(if (stu.isAbsent) "Absent" else "Present", styleIndex = if (stu.isAbsent) 3 else 1)
            qCols.forEach { q ->
                val raw = stu.cellDisplays[q.questionNo].orEmpty()
                val num = raw.toDoubleOrNull()
                if (stu.isAbsent) {
                    rowCells += XlsxCell("AB", styleIndex = 3)
                } else if (num != null) {
                    rowCells += XlsxCell(formatPratibhaNumber(num), isNumeric = true)
                } else {
                    rowCells += XlsxCell(raw)
                }
            }
            if (stu.isAbsent) {
                rowCells += XlsxCell("Absent", styleIndex = 3)
                rowCells += XlsxCell("—")
            } else {
                rowCells += XlsxCell(
                    stu.itemwiseTotal?.let { formatPratibhaNumber(it) } ?: "0",
                    isNumeric = true,
                    formula = if (qCols.isNotEmpty()) "SUM($startColLet$r:$endColLet$r)" else null,
                    styleIndex = 2
                )
                rowCells += XlsxCell(stu.overallGrade, styleIndex = 2)
            }
            rowCells += XlsxCell(if (stu.prapatra1Reconciled) "OK" else "MISMATCH", styleIndex = if (stu.prapatra1Reconciled) 1 else 3)
            wsM.add(rowCells)
        }
        sheets += Triple("Student_Matrix", wsM, emptyList())

        // Sheet 4: Hard_Spots_Remedial
        val wsH = mutableListOf<List<XlsxCell>>()
        wsH.add(listOf("प्रश्न", "LO कोड", "कठिनाई %", "स्कॉलर/रोल", "विद्यार्थी का नाम", "पिता का नाम", "सेक्शन", "प्राप्तांक", "पूर्णांक").map { XlsxCell(it, styleIndex = 2) })
        report.questionRows.filter { it.isHardSpot }.forEach { q ->
            q.weakStudentsList.forEach { w ->
                wsH.add(
                    listOf(
                        XlsxCell("Q${q.questionNo}", styleIndex = 2),
                        XlsxCell(q.loCode),
                        XlsxCell("${q.masteryPct}%", styleIndex = 3),
                        XlsxCell(w.scholarNo.ifBlank { w.rollNo }),
                        XlsxCell(w.studentName),
                        XlsxCell(w.fatherName),
                        XlsxCell(w.sectionName),
                        XlsxCell(w.obtainedMarks?.let { formatPratibhaNumber(it) } ?: "—", isNumeric = w.obtainedMarks != null),
                        XlsxCell(formatPratibhaNumber(w.maxMarks), isNumeric = true)
                    )
                )
            }
        }
        sheets += Triple("Hard_Spots_Remedial", wsH, emptyList())

        // Sheet 5: Reconciliation
        val wsR = mutableListOf<List<XlsxCell>>()
        wsR.add(listOf("जांच बिंदु", "विवरण", "स्थिति").map { XlsxCell(it, styleIndex = 2) })
        wsR.add(listOf(XlsxCell("प्रपत्र-1 विषय योग मिलान"), XlsxCell("sum(Q1..Qn) == Prapatra-1 subject marks"), XlsxCell(if (report.reconciledWithPrapatra1) "Synced ✓" else "Mismatch Found !", styleIndex = if (report.reconciledWithPrapatra1) 2 else 3)))
        report.syncIssues.forEach { issue ->
            wsR.add(listOf(XlsxCell("${issue.className}-${issue.sectionName}"), XlsxCell(issue.messageHi), XlsxCell("Pending Review", styleIndex = 3)))
        }
        sheets += Triple("Reconciliation", wsR, emptyList())

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val fileName = "PratibhaParv_Prapatra3_${report.className}_${report.subjectKey}_$stamp.xlsx"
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
