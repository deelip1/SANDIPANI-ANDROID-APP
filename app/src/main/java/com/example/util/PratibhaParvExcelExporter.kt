package com.example.util

import android.content.Context
import com.example.data.model.PratibhaParvRemedialPlan
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetAnalysis
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.formatPratibhaNumber
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates a real multi-worksheet Excel (.xlsx OOXML) workbook for Pratibha Parv 2026
 * containing all 7 required worksheets with live SUM formulas in Worksheet 1:
 *  1. Student_Question_Marks
 *  2. Question_Wise_Analysis
 *  3. LO_Wise_Analysis
 *  4. Grade_Wise_Summary
 *  5. Top_10_Low_Questions
 *  6. Improvement_Plan
 *  7. Class_Section_Summary
 */
object PratibhaParvExcelExporter {

    private data class XlsxCell(
        val value: String,
        val isNumeric: Boolean = false,
        val formula: String? = null
    )

    fun generate7SheetExcelWorkbook(
        context: Context,
        schoolNameHi: String,
        sheet: PratibhaParvSheet,
        analysis: PratibhaParvSheetAnalysis,
        remedialPlans: List<PratibhaParvRemedialPlan>
    ): Result<ExportedArtifact> = runCatching {
        val questions = sheet.effectiveQuestions

        // Worksheet 1: Student-wise question marks (with Excel SUM formulas matching total!)
        val ws1Rows = mutableListOf<List<XlsxCell>>()
        ws1Rows += listOf(
            XlsxCell("प्रतिभा पर्व ${sheet.examYear} : विद्यार्थीवार–प्रश्नवार विश्लेषण पत्रक"),
            XlsxCell(schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI }),
            XlsxCell("कक्षा ${sheet.className}-${sheet.section}"),
            XlsxCell(sheet.subjectName),
            XlsxCell("शिक्षक: ${sheet.teacherName.ifBlank { "—" }}")
        )
        ws1Rows.add(buildList {
            add(XlsxCell("क्र."))
            add(XlsxCell("रोल नं."))
            add(XlsxCell("विद्यार्थी का नाम"))
            add(XlsxCell("उपस्थिति"))
            questions.forEach { q -> add(XlsxCell("Q${q.questionNumber} (${formatPratibhaNumber(q.maxMarks)})")) }
            add(XlsxCell("कुल / ${formatPratibhaNumber(analysis.maxMarks)}"))
            add(XlsxCell("प्रतिशत %"))
            add(XlsxCell("ग्रेड"))
            add(XlsxCell("पूर्ण सही"))
            add(XlsxCell("आंशिक सही"))
            add(XlsxCell("गलत"))
            add(XlsxCell("प्रयास नहीं"))
        })
        val firstQColIdx = 4 // 0-based: E
        val lastQColIdx = firstQColIdx + questions.size - 1
        val firstQCol = excelColName(firstQColIdx)
        val lastQCol = excelColName(lastQColIdx)

        analysis.studentRows.forEachIndexed { idx, stu ->
            val excelRowNum = idx + 3 // 1-based: row 1 title, row 2 header, row 3+ students
            ws1Rows.add(buildList {
                add(XlsxCell("${stu.serialNumber}", isNumeric = true))
                add(XlsxCell(stu.rollNo))
                add(XlsxCell(stu.studentName))
                add(XlsxCell(if (stu.isAbsent) "AB" else if (stu.isComplete) "Present" else "Incomplete"))
                questions.forEach { q ->
                    if (stu.isAbsent) {
                        add(XlsxCell("AB"))
                    } else {
                        val tok = stu.questionMarks[q.questionNumber.toString()].orEmpty()
                        val num = tok.toDoubleOrNull()
                        if (num != null) add(XlsxCell(formatPratibhaNumber(num), isNumeric = true))
                        else add(XlsxCell(tok))
                    }
                }
                if (stu.isAbsent) {
                    add(XlsxCell("AB"))
                    add(XlsxCell("AB"))
                } else {
                    add(
                        XlsxCell(
                            value = formatPratibhaNumber(stu.totalObtained),
                            isNumeric = true,
                            formula = "SUM($firstQCol$excelRowNum:$lastQCol$excelRowNum)"
                        )
                    )
                    add(XlsxCell(String.format(Locale.US, "%.2f", stu.percentage), isNumeric = true))
                }
                add(XlsxCell(stu.grade))
                add(XlsxCell("${stu.fullyCorrectCount}", isNumeric = true))
                add(XlsxCell("${stu.partiallyCorrectCount}", isNumeric = true))
                add(XlsxCell("${stu.incorrectCount}", isNumeric = true))
                add(XlsxCell("${stu.notAttemptedCount}", isNumeric = true))
            })
        }

        // Worksheet 2: Question-wise analysis
        val ws2Rows = mutableListOf<List<XlsxCell>>()
        ws2Rows += listOf(
            "प्रश्न क्रमांक", "पूर्णांक", "अधिगम प्रतिफल (LO)", "मूल्यांकित विद्यार्थी",
            "पूर्ण सही", "आंशिक सही", "गलत उत्तर", "प्रयास नहीं", "% पूर्ण सही", "% प्रयास", "स्तर"
        ).map { XlsxCell(it) }
        analysis.questionRows.forEach { q ->
            ws2Rows += listOf(
                XlsxCell("${q.questionNumber}", isNumeric = true),
                XlsxCell(formatPratibhaNumber(q.maxMarks), isNumeric = true),
                XlsxCell(q.loDescription),
                XlsxCell("${q.assessedCount}", isNumeric = true),
                XlsxCell("${q.fullCorrectCount}", isNumeric = true),
                XlsxCell("${q.partialCorrectCount}", isNumeric = true),
                XlsxCell("${q.wrongCount}", isNumeric = true),
                XlsxCell("${q.notAttemptedCount}", isNumeric = true),
                XlsxCell(String.format(Locale.US, "%.2f", q.fullCorrectPercent), isNumeric = true),
                XlsxCell(String.format(Locale.US, "%.2f", q.attemptedPercent), isNumeric = true),
                XlsxCell(q.achievementLevel.labelHi)
            )
        }

        // Worksheet 3: LO-wise analysis
        val ws3Rows = mutableListOf<List<XlsxCell>>()
        ws3Rows += listOf(
            "LO कोड", "अधिगम प्रतिफल विवरण", "संबद्ध प्रश्न", "प्रश्नों की संख्या",
            "कुल मूल्यांकित प्रतिक्रियाएँ", "पूर्ण उपलब्धि", "% पूर्ण उपलब्धि", "सहयोग आवश्यक"
        ).map { XlsxCell(it) }
        analysis.loRows.forEach { lo ->
            ws3Rows += listOf(
                XlsxCell(lo.loCode),
                XlsxCell(lo.loDescription),
                XlsxCell(lo.mappedQuestionNumbers.joinToString(", ") { "Q$it" }),
                XlsxCell("${lo.mappedQuestionNumbers.size}", isNumeric = true),
                XlsxCell("${lo.totalAssessedResponses}", isNumeric = true),
                XlsxCell("${lo.fullAchievementResponses}", isNumeric = true),
                XlsxCell(String.format(Locale.US, "%.2f", lo.fullAchievementPercent), isNumeric = true),
                XlsxCell(if (lo.requiresSupport) "हाँ (Yes)" else "नहीं (No)")
            )
        }

        // Worksheet 4: Grade-wise summary
        val ws4Rows = mutableListOf<List<XlsxCell>>()
        ws4Rows += listOf("ग्रेड", "प्रतिशत सीमा", "प्राप्तांक (${formatPratibhaNumber(analysis.maxMarks)} में से)", "विद्यार्थी संख्या")
            .map { XlsxCell(it) }
        analysis.gradeDistribution.forEach { g ->
            ws4Rows += listOf(
                XlsxCell(g.grade),
                XlsxCell(g.percentLabelHi),
                XlsxCell(g.marksRangeLabel),
                XlsxCell("${g.studentCount}", isNumeric = true)
            )
        }
        ws4Rows += listOf(XlsxCell("अनुपस्थित"), XlsxCell("AB"), XlsxCell("—"), XlsxCell("${analysis.totalAbsent}", isNumeric = true))
        ws4Rows += listOf(XlsxCell("अपूर्ण प्रविष्टि"), XlsxCell("ग्रेड रहित"), XlsxCell("—"), XlsxCell("${analysis.totalIncomplete}", isNumeric = true))
        ws4Rows += listOf(XlsxCell("कुल (= दर्ज संख्या)"), XlsxCell(""), XlsxCell(""), XlsxCell("${analysis.totalEnrolled}", isNumeric = true))

        // Worksheet 5: Top 10 low-performing questions
        val ws5Rows = mutableListOf<List<XlsxCell>>()
        ws5Rows += listOf("क्रमांक", "प्रश्न क्रमांक", "अधिगम प्रतिफल (LO)", "% पूर्ण सही", "संभावित कारण", "सुधार की योजना")
            .map { XlsxCell(it) }
        analysis.top10WeakQuestions.forEach { row ->
            ws5Rows += listOf(
                XlsxCell("${row.rank}", isNumeric = true),
                XlsxCell(row.questionNumber?.let { "Q$it" } ?: "—"),
                XlsxCell(row.loLabel),
                XlsxCell(row.fullCorrectPercent?.let { String.format(Locale.US, "%.2f", it) } ?: "—", isNumeric = row.fullCorrectPercent != null),
                XlsxCell(listOf(row.possibleCauseCategory, row.customCauseDetail).filter { it.isNotBlank() }.joinToString(" — ")),
                XlsxCell(row.improvementPlan)
            )
        }

        // Worksheet 6: Improvement / Remedial Plan
        val ws6Rows = mutableListOf<List<XlsxCell>>()
        ws6Rows += listOf(
            "प्रश्न क्रमांक", "LO कोड", "अधिगम कठिनाई", "संभावित कारण", "उपचारात्मक रणनीति",
            "वर्कशीट / गतिविधि", "शिक्षण विधि", "जिम्मेदार शिक्षक", "लक्ष्य तिथि", "पुनर्मूल्यांकन तिथि", "स्थिति", "पुनर्मूल्यांकन %"
        ).map { XlsxCell(it) }
        remedialPlans.forEach { plan ->
            ws6Rows += listOf(
                XlsxCell(if (plan.questionNumber > 0) "Q${plan.questionNumber}" else "—"),
                XlsxCell(plan.loCode),
                XlsxCell(plan.identifiedDifficulty),
                XlsxCell(listOf(plan.possibleCauseCategory, plan.possibleReason).filter { it.isNotBlank() }.joinToString(" — ")),
                XlsxCell(plan.remedialStrategy),
                XlsxCell(plan.worksheetActivity),
                XlsxCell(plan.teachingMethod),
                XlsxCell(plan.responsibleTeacherName),
                XlsxCell(plan.targetDateIso),
                XlsxCell(plan.reassessmentDateIso),
                XlsxCell(plan.statusEnum.labelHi),
                XlsxCell(String.format(Locale.US, "%.1f", plan.reassessmentPct), isNumeric = true)
            )
        }

        // Worksheet 7: Class / Section Summary
        val ws7Rows = listOf(
            listOf(XlsxCell("विवरण"), XlsxCell("मान")),
            listOf(XlsxCell("विद्यालय"), XlsxCell(schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI })),
            listOf(XlsxCell("शैक्षणिक सत्र"), XlsxCell(sheet.academicSession)),
            listOf(XlsxCell("परीक्षा"), XlsxCell("${sheet.examName} ${sheet.examYear}")),
            listOf(XlsxCell("कक्षा एवं सेक्शन"), XlsxCell("${sheet.className}-${sheet.section}")),
            listOf(XlsxCell("विषय"), XlsxCell(sheet.subjectName)),
            listOf(XlsxCell("विषय शिक्षक"), XlsxCell(sheet.teacherName.ifBlank { "—" })),
            listOf(XlsxCell("कुल दर्ज विद्यार्थी"), XlsxCell("${analysis.totalEnrolled}", isNumeric = true)),
            listOf(XlsxCell("उपस्थित (पूर्ण मूल्यांकित)"), XlsxCell("${analysis.totalPresentAssessed}", isNumeric = true)),
            listOf(XlsxCell("अनुपस्थित (AB)"), XlsxCell("${analysis.totalAbsent}", isNumeric = true)),
            listOf(XlsxCell("अपूर्ण प्रविष्टि"), XlsxCell("${analysis.totalIncomplete}", isNumeric = true)),
            listOf(XlsxCell("प्रविष्टि पूर्णता %"), XlsxCell(String.format(Locale.US, "%.2f", analysis.entryCompletionPercent), isNumeric = true)),
            listOf(XlsxCell("अधिकतम पूर्णांक"), XlsxCell(formatPratibhaNumber(analysis.maxMarks), isNumeric = true)),
            listOf(XlsxCell("औसत प्राप्तांक"), XlsxCell(formatPratibhaNumber(analysis.averageMarks), isNumeric = true)),
            listOf(XlsxCell("औसत प्रतिशत %"), XlsxCell(String.format(Locale.US, "%.2f", analysis.averagePercentage), isNumeric = true)),
            listOf(XlsxCell("पत्रक अनुमोदन स्थिति"), XlsxCell(sheet.statusEnum.labelHi))
        )

        val worksheets = listOf(
            "Student_Question_Marks" to ws1Rows,
            "Question_Wise_Analysis" to ws2Rows,
            "LO_Wise_Analysis" to ws3Rows,
            "Grade_Wise_Summary" to ws4Rows,
            "Top_10_Low_Questions" to ws5Rows,
            "Improvement_Plan" to ws6Rows,
            "Class_Section_Summary" to ws7Rows
        )

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safeSub = sheet.subjectName.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(20).ifBlank { "subject" }
        val fileName = "PratibhaParv_${sheet.examYear}_Class${sheet.className}_${sheet.section}_${safeSub}_$stamp.xlsx"
        val outFile = File(context.cacheDir, fileName)
        writeMultiSheetXlsx(outFile, worksheets)

        ExportedArtifact(
            file = outFile,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            displayName = fileName
        )
    }

    private fun writeMultiSheetXlsx(outFile: File, sheets: List<Pair<String, List<List<XlsxCell>>>>) {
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

            val sheetTags = sheets.mapIndexed { idx, (name, _) ->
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

            val wbRels = sheets.indices.joinToString("\n") { idx ->
                """  <Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>"""
            }
            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$wbRels
</Relationships>"""
            )

            sheets.forEachIndexed { idx, (_, rows) ->
                val sb = StringBuilder()
                sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                rows.forEachIndexed { rIdx, cols ->
                    val rNum = rIdx + 1
                    sb.append("""<row r="$rNum">""")
                    cols.forEachIndexed { cIdx, cell ->
                        val ref = "${excelColName(cIdx)}$rNum"
                        when {
                            !cell.formula.isNullOrBlank() -> {
                                sb.append("""<c r="$ref"><f>${xmlEscape(cell.formula)}</f><v>${xmlEscape(cell.value)}</v></c>""")
                            }
                            cell.isNumeric && cell.value.toDoubleOrNull() != null -> {
                                sb.append("""<c r="$ref"><v>${xmlEscape(cell.value)}</v></c>""")
                            }
                            else -> {
                                sb.append("""<c r="$ref" t="inlineStr"><is><t>${xmlEscape(cell.value)}</t></is></c>""")
                            }
                        }
                    }
                    sb.append("</row>")
                }
                sb.append("</sheetData></worksheet>")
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

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
