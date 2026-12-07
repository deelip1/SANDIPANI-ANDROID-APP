package com.example.util

import android.content.Context
import com.example.data.model.CompetencyAssessmentSchedule
import com.example.data.model.CompetencyMasterItem
import com.example.data.model.CompetencyRemedialPlan
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.StudentCompetencyAssessment
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates a real multi-worksheet OOXML (.xlsx) Excel workbook exporting all Student Competency
 * Assessment records (Oral, Language, Activity, Written Tests, Competency Master, Remedial Plans, Schedules).
 */
object CompetencyReportExcelExporter {

    private data class Cell(val value: String, val isNumeric: Boolean = false)

    fun generateCompleteAssessmentWorkbook(
        context: Context,
        academicSession: String,
        assessments: List<StudentCompetencyAssessment>,
        writtenTests: List<CompetencyWrittenTest>,
        masterItems: List<CompetencyMasterItem>,
        remedialPlans: List<CompetencyRemedialPlan>,
        schedules: List<CompetencyAssessmentSchedule>
    ): Result<ExportedArtifact> = runCatching {
        // Sheet 1: Oral, Language & Activity Assessments
        val ws1 = mutableListOf<List<Cell>>()
        ws1.add(
            listOf(
                "दिनांक", "सत्र", "अवधि", "कक्षा", "सेक्शन", "विषय", "विद्यार्थी", "रोल नं.",
                "मूल्यांकन प्रकार", "उप-प्रकार", "समग्र स्तर", "अंक", "अधिकतम", "शिक्षक", "अवलोकन", "समीक्षा स्थिति"
            ).map { Cell(it) }
        )
        assessments.forEach { a ->
            ws1.add(
                listOf(
                    Cell(a.assessmentDateIso),
                    Cell(a.academicSession),
                    Cell(a.assessmentPeriod),
                    Cell(a.className),
                    Cell(a.section),
                    Cell(a.subjectName),
                    Cell(a.studentName),
                    Cell(a.rollNo),
                    Cell(a.modeEnum.labelHi),
                    Cell(a.subType),
                    Cell("${a.overallLevelEnum.labelHi} (${a.overallLevelEnum.shortCode})"),
                    Cell(String.format(Locale.US, "%.1f", a.obtainedMarks), isNumeric = true),
                    Cell(String.format(Locale.US, "%.1f", a.maxMarks), isNumeric = true),
                    Cell(a.teacherName),
                    Cell(a.teacherObservation),
                    Cell(a.reviewStatusEnum.labelHi)
                )
            )
        }

        // Sheet 2: Written Tests & Marks
        val ws2 = mutableListOf<List<Cell>>()
        ws2.add(
            listOf(
                "दिनांक", "परीक्षा नाम", "प्रकार", "कक्षा", "सेक्शन", "विषय", "शिक्षक",
                "विद्यार्थी", "रोल नं.", "अनुपस्थित", "प्राप्तांक", "पूर्णांक", "प्रतिशत %", "दक्षता स्तर", "टिप्पणी"
            ).map { Cell(it) }
        )
        writtenTests.forEach { wt ->
            wt.studentScores.values.forEach { sc ->
                ws2.add(
                    listOf(
                        Cell(wt.assessmentDateIso),
                        Cell(wt.testName),
                        Cell(wt.writtenType),
                        Cell(wt.className),
                        Cell(wt.section),
                        Cell(wt.subjectName),
                        Cell(wt.teacherName),
                        Cell(sc.studentName),
                        Cell(sc.rollNo),
                        Cell(if (sc.absent) "AB" else "Present"),
                        Cell(String.format(Locale.US, "%.2f", sc.totalObtained), isNumeric = !sc.absent),
                        Cell(String.format(Locale.US, "%.2f", wt.maxMarks), isNumeric = true),
                        Cell(String.format(Locale.US, "%.2f", sc.percentage), isNumeric = !sc.absent),
                        Cell(sc.levelEnum.labelHi),
                        Cell(sc.observation)
                    )
                )
            }
        }

        // Sheet 3: Competency-wise Granular Scores
        val ws3 = mutableListOf<List<Cell>>()
        ws3.add(
            listOf("दिनांक", "कक्षा-सेक्शन", "विषय", "विद्यार्थी", "दक्षता", "डोमेन", "स्तर", "स्कोर (1-4)", "अवलोकन")
                .map { Cell(it) }
        )
        assessments.forEach { a ->
            a.competencyScores.forEach { c ->
                ws3.add(
                    listOf(
                        Cell(a.assessmentDateIso),
                        Cell("${a.className}-${a.section}"),
                        Cell(a.subjectName),
                        Cell(a.studentName),
                        Cell(c.competencyTitle),
                        Cell(c.domainEnum.labelEn),
                        Cell(c.levelEnum.labelHi),
                        Cell("${c.score}", isNumeric = true),
                        Cell(c.observation)
                    )
                )
            }
        }

        // Sheet 4: Remedial Teaching & Reassessment Plans
        val ws4 = mutableListOf<List<Cell>>()
        ws4.add(
            listOf(
                "विद्यार्थी", "कक्षा-सेक्शन", "विषय", "दक्षता", "अधिगम अंतराल", "उपचारात्मक रणनीति",
                "जिम्मेदार शिक्षक", "प्रारंभ दिनांक", "लक्ष्य दिनांक", "पुनर्मूल्यांकन दिनांक",
                "पूर्व स्तर", "पुनर्मूल्यांकन स्तर", "स्थिति", "अंतिम अवलोकन"
            ).map { Cell(it) }
        )
        remedialPlans.forEach { r ->
            ws4.add(
                listOf(
                    Cell(r.studentName),
                    Cell("${r.className}-${r.section}"),
                    Cell(r.subjectName),
                    Cell(r.competencyTitle),
                    Cell(r.identifiedLearningGap),
                    Cell(r.remedialStrategy),
                    Cell(r.responsibleTeacherName),
                    Cell(r.startDateIso),
                    Cell(r.targetDateIso),
                    Cell(r.reassessmentDateIso),
                    Cell(r.baselineLevelEnum.labelHi),
                    Cell(r.reassessedLevelEnum.labelHi),
                    Cell(r.statusEnum.labelHi),
                    Cell(r.finalObservation)
                )
            )
        }

        // Sheet 5: Competency Master Catalog
        val ws5 = mutableListOf<List<Cell>>()
        ws5.add(listOf("विषय", "कक्षाएँ", "डोमेन", "उप-समूह", "दक्षता (हिंदी)", "Competency (English)", "सक्रिय").map { Cell(it) })
        masterItems.forEach { m ->
            ws5.add(
                listOf(
                    Cell(m.subjectName),
                    Cell(m.classRange.joinToString(",")),
                    Cell(m.domainEnum.labelEn),
                    Cell(m.subSkillGroup),
                    Cell(m.titleHi),
                    Cell(m.titleEn),
                    Cell(if (m.active) "Yes" else "No")
                )
            )
        }

        // Sheet 6: Assessment Calendar Schedules
        val ws6 = mutableListOf<List<Cell>>()
        ws6.add(listOf("शीर्षक", "आवृत्ति", "विषय", "कक्षाएँ", "प्रकार", "प्रारंभ", "अंतिम तिथि", "निर्देश").map { Cell(it) })
        schedules.forEach { s ->
            ws6.add(
                listOf(
                    Cell(s.title),
                    Cell(s.frequencyEnum.labelHi),
                    Cell(s.subjectName),
                    Cell(s.targetClasses.joinToString(",")),
                    Cell(s.modeEnum.labelHi),
                    Cell(s.startDateIso),
                    Cell(s.dueDateIso),
                    Cell(s.guidanceNote)
                )
            )
        }

        val worksheets = listOf(
            "Oral_Language_Activity" to ws1,
            "Written_Tests_Marks" to ws2,
            "Competency_Scores" to ws3,
            "Remedial_Plans" to ws4,
            "Competency_Master" to ws5,
            "Assessment_Calendar" to ws6
        )

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safeSession = academicSession.replace(Regex("[^A-Za-z0-9]+"), "_").ifBlank { "2026_27" }
        val fileName = "CompetencyAssessment_${safeSession}_$stamp.xlsx"
        val outFile = File(context.cacheDir, fileName)
        writeWorkbook(outFile, worksheets)

        ExportedArtifact(
            file = outFile,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            displayName = fileName
        )
    }

    private fun writeWorkbook(outFile: File, sheets: List<Pair<String, List<List<Cell>>>>) {
        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun entry(name: String, xml: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            val overrides = sheets.indices.joinToString("\n") { i ->
                """  <Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
            }
            entry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
$overrides
</Types>"""
            )
            entry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            val sheetNodes = sheets.mapIndexed { i, (name, _) ->
                """    <sheet name="${escapeXml(name.take(31))}" sheetId="${i + 1}" r:id="rId${i + 1}"/>"""
            }.joinToString("\n")
            entry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
$sheetNodes
  </sheets>
</workbook>"""
            )
            val wbRels = sheets.indices.joinToString("\n") { i ->
                """  <Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>"""
            }
            entry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$wbRels
</Relationships>"""
            )
            sheets.forEachIndexed { idx, (_, rows) ->
                val sb = StringBuilder()
                sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                rows.forEachIndexed { rIdx, row ->
                    val rNum = rIdx + 1
                    sb.append("""<row r="$rNum">""")
                    row.forEachIndexed { cIdx, cell ->
                        val ref = "${colName(cIdx)}$rNum"
                        if (cell.isNumeric && cell.value.toDoubleOrNull() != null) {
                            sb.append("""<c r="$ref"><v>${cell.value}</v></c>""")
                        } else {
                            sb.append("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(cell.value)}</t></is></c>""")
                        }
                    }
                    sb.append("</row>")
                }
                sb.append("</sheetData></worksheet>")
                entry("xl/worksheets/sheet${idx + 1}.xml", sb.toString())
            }
        }
    }

    private fun colName(indexZeroBased: Int): String {
        var n = indexZeroBased
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
}
