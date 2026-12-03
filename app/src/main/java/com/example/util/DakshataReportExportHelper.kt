package com.example.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.R
import com.example.data.model.CompetencyLevel
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataRemedialPlan
import com.example.data.model.MarkEntryStatus
import com.example.data.model.MarksheetLanguage
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.todayDdMmYyyyIst
import java.io.File
import java.io.FileOutputStream

/**
 * Generates official A4 Print-Ready PDF Marksheets (Hindi / English / Bilingual),
 * Class-Wise Result Compilation PDFs, School Consolidated Reports, and UTF-8 BOM Excel CSV files.
 */
object DakshataReportExportHelper {

    fun generateStudentMarksheetPdf(
        context: Context,
        schoolNameHi: String,
        schoolNameEn: String = SCHOOL_FULL_NAME_EN,
        academicSession: String,
        examName: String,
        summary: StudentExamResultSummary,
        competencyRecords: List<DakshataCompetencyRecord>,
        config: DakshataExamConfig,
        language: MarksheetLanguage = MarksheetLanguage.BILINGUAL,
        teacherRemark: String = ""
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 Portrait
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E3A8A") }
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F59E0B") }
        val lightBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E3A8A")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0E7FF")
            textSize = 10f
        }
        val boldDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val regularDark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
        }
        val tealBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F766E")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Outer certificate frame
        c.drawRect(18f, 18f, pageWidth - 18f, pageHeight - 18f, borderPaint)

        // Header Banner
        c.drawRect(24f, 24f, pageWidth - 24f, 112f, navyPaint)
        c.drawRect(24f, 112f, pageWidth - 24f, 116f, goldPaint)

        // Draw school emblem if available
        runCatching {
            val logoBmp = BitmapFactory.decodeResource(context.resources, R.drawable.img_school_logo)
            if (logoBmp != null) {
                c.drawBitmap(logoBmp, null, RectF(34f, 34f, 96f, 96f), null)
            }
        }

        val headerTitle = when (language) {
            MarksheetLanguage.HINDI -> schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI }
            MarksheetLanguage.ENGLISH -> schoolNameEn.ifBlank { SCHOOL_FULL_NAME_EN }
            MarksheetLanguage.BILINGUAL -> schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI }
        }
        c.drawText(headerTitle.take(56), 108f, 54f, whiteTitle)
        if (language == MarksheetLanguage.BILINGUAL) {
            c.drawText(schoolNameEn.take(66), 108f, 70f, whiteSub)
        }
        val docHeading = when (language) {
            MarksheetLanguage.HINDI -> "अंकसूची एवं दक्षता प्रगति पत्रक • सत्र $academicSession"
            MarksheetLanguage.ENGLISH -> "PROGRESS REPORT & MARKSHEET • SESSION $academicSession"
            MarksheetLanguage.BILINGUAL -> "अंकसूची / PROGRESS MARKSHEET • Session $academicSession"
        }
        c.drawText(docHeading, 108f, 88f, whiteSub)
        c.drawText("Examination: $examName", 108f, 103f, whiteTitle.apply { textSize = 11.5f })

        // Student Profile Grid
        val stu = summary.student
        var y = 132f
        c.drawRect(28f, y, pageWidth - 28f, y + 86f, lightBgPaint)
        c.drawRect(28f, y, pageWidth - 28f, y + 86f, gridPaint)

        fun lbl(hi: String, en: String): String = when (language) {
            MarksheetLanguage.HINDI -> hi
            MarksheetLanguage.ENGLISH -> en
            MarksheetLanguage.BILINGUAL -> "$hi / $en"
        }

        y += 18f
        c.drawText("${lbl("विद्यार्थी", "Student")}: ${stu.name}", 38f, y, boldDark)
        c.drawText("${lbl("रोल नं.", "Roll No")}: ${stu.rollNo.ifBlank { "-" }}", 350f, y, boldDark)
        y += 18f
        c.drawText("${lbl("पिता", "Father")}: ${stu.fatherName.ifBlank { "-" }}", 38f, y, regularDark)
        c.drawText("${lbl("कक्षा", "Class")}: ${stu.className} - ${stu.section}", 350f, y, regularDark)
        y += 18f
        c.drawText("${lbl("माता", "Mother")}: ${stu.motherName.ifBlank { "-" }}", 38f, y, regularDark)
        c.drawText("${lbl("स्कॉलर/ID", "ID")}: ${stu.scholarNo.ifBlank { stu.id.take(10) }}", 350f, y, regularDark)
        y += 18f
        c.drawText("${lbl("जन्म तिथि", "DOB")}: ${stu.dateOfBirth.ifBlank { "-" }}", 38f, y, regularDark)
        c.drawText("${lbl("जारी दिनांक", "Issue Date")}: ${todayDdMmYyyyIst()}", 350f, y, regularDark)

        // Subject Marks Table
        y = 234f
        c.drawRect(28f, y, pageWidth - 28f, y + 24f, navyPaint)
        val colX = floatArrayOf(34f, 196f, 254f, 322f, 384f, 440f)
        val whiteHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText(lbl("विषय", "Subject"), colX[0], y + 16f, whiteHeader)
        c.drawText(lbl("पूर्णांक", "Max"), colX[1], y + 16f, whiteHeader)
        c.drawText(lbl("प्राप्तांक", "Obtained"), colX[2], y + 16f, whiteHeader)
        c.drawText("%", colX[3], y + 16f, whiteHeader)
        c.drawText(lbl("ग्रेड", "Grade"), colX[4], y + 16f, whiteHeader)
        c.drawText(lbl("टिप्पणी", "Remark"), colX[5], y + 16f, whiteHeader)
        y += 24f

        for (row in summary.subjectRows.take(12)) {
            c.drawRect(28f, y, pageWidth - 28f, y + 22f, gridPaint)
            c.drawText(row.subjectName.take(26), colX[0], y + 15f, regularDark)
            c.drawText(DakshataCalculationEngine.formatNumber(row.maxMarks), colX[1], y + 15f, regularDark)
            val obtText = when (row.status) {
                MarkEntryStatus.PRESENT -> row.obtainedMarks?.let { DakshataCalculationEngine.formatNumber(it) } ?: "--"
                MarkEntryStatus.AB -> "AB"
                MarkEntryStatus.EX -> "EX"
                MarkEntryStatus.PENDING -> "--"
            }
            c.drawText(obtText, colX[2], y + 15f, boldDark)
            c.drawText(row.percentage?.let { "${DakshataCalculationEngine.formatNumber(it)}%" } ?: "--", colX[3], y + 15f, regularDark)
            c.drawText(row.grade, colX[4], y + 15f, boldDark)
            c.drawText(row.remark.take(22), colX[5], y + 15f, regularDark)
            y += 22f
        }

        // Total & Result Summary Box
        y += 12f
        c.drawRect(28f, y, pageWidth - 28f, y + 58f, lightBgPaint)
        c.drawRect(28f, y, pageWidth - 28f, y + 58f, gridPaint)
        c.drawText(
            "${lbl("कुल प्राप्तांक", "Total Marks")}: ${DakshataCalculationEngine.formatNumber(summary.totalObtained)} / ${DakshataCalculationEngine.formatNumber(summary.totalMax)}",
            38f, y + 20f, boldDark
        )
        c.drawText(
            "${lbl("प्रतिशत", "Percentage")}: ${DakshataCalculationEngine.formatNumber(summary.overallPercent)}%   •   ${lbl("ग्रेड", "Grade")}: ${summary.overallGrade}",
            310f, y + 20f, tealBold
        )
        val rankPart = summary.classRank?.let { "   •   Rank: #$it" }.orEmpty()
        c.drawText(
            "${lbl("परिणाम", "Result")}: ${summary.resultStatus}$rankPart",
            38f, y + 42f, boldDark
        )

        // Dakshata Competency Summary Section
        y += 74f
        c.drawText(lbl("दक्षता मूल्यांकन सारांश (Dakshata Competency Summary)", "Dakshata Competency Summary"), 28f, y, tealBold)
        y += 14f
        c.drawText(summary.competencySummaryText, 28f, y, regularDark)
        y += 12f

        val latestStuComps = competencyRecords
            .filter { it.studentId == stu.id }
            .sortedByDescending { it.assessedAtMillis }
            .distinctBy { it.competencyId }
            .take(6)
        for (rec in latestStuComps) {
            if (y > 700f) break
            val lvl = CompetencyLevel.fromLevel(rec.level).shortLabelFor(config.scaleModeEnum)
            c.drawText("• ${rec.subjectName}: ${rec.competencyTitle} — $lvl (${rec.assessmentMethod})", 34f, y + 10f, regularDark)
            y += 16f
        }

        // Teacher Remark
        y = maxOf(y + 18f, 705f)
        val finalRemark = teacherRemark.ifBlank { summary.overallRemark }
        c.drawText("${lbl("शिक्षक टिप्पणी", "Teacher's Remarks")}: ${finalRemark.take(78)}", 28f, y, boldDark)

        // Signature Footer
        val sigY = 795f
        c.drawLine(36f, sigY - 14f, 185f, sigY - 14f, gridPaint)
        c.drawLine(220f, sigY - 14f, 370f, sigY - 14f, gridPaint)
        c.drawLine(405f, sigY - 14f, 558f, sigY - 14f, gridPaint)
        c.drawText(lbl("कक्षा शिक्षक हस्ताक्षर", "Class Teacher Signature"), 46f, sigY, regularDark)
        c.drawText(lbl("परीक्षा प्रभारी", "Exam In-Charge"), 254f, sigY, regularDark)
        c.drawText(lbl("प्राचार्य हस्ताक्षर", "Principal Signature"), 432f, sigY, regularDark)

        doc.finishPage(page)

        val safeName = stu.name.replace(Regex("[^A-Za-z0-9]+"), "_").take(24).ifBlank { "Student" }
        val fileName = "Marksheet_${safeName}_Cls${stu.className}_${stu.section}_${todayDdMmYyyyIst()}.pdf"
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, fileName)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(file = file, mimeType = "application/pdf", displayName = fileName)
    }

    fun generateClassResultPdf(
        context: Context,
        schoolNameHi: String,
        academicSession: String,
        compilation: ClassResultCompilation
    ): Result<ExportedArtifact> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 842 // A4 Landscape
        val pageHeight = 595
        val rowsPerPage = 16
        val chunks = compilation.studentResults.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E3A8A") }
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val displaySubjects = compilation.subjects.take(7)

        chunks.forEachIndexed { pageIdx, rows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIdx + 1).create())
            val c = page.canvas

            c.drawRect(24f, 20f, pageWidth - 24f, 68f, navyPaint)
            c.drawText("$schoolNameHi — Class ${compilation.className}-${compilation.section} Result Sheet", 34f, 40f, whiteBold)
            c.drawText(
                "Exam: ${compilation.examName}  |  Session: $academicSession  |  Avg: ${DakshataCalculationEngine.formatNumber(compilation.classAveragePercent)}%  |  Enrolled: ${compilation.totalEnrolled}  |  Appeared: ${compilation.appearedCount}  |  Page ${pageIdx + 1}/${chunks.size}",
                34f, 57f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E0E7FF"); textSize = 9f }
            )

            var y = 80f
            c.drawRect(24f, y, pageWidth - 24f, y + 22f, navyPaint)
            val hdr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 8.5f; typeface = Typeface.DEFAULT_BOLD }
            c.drawText("Roll", 30f, y + 14f, hdr)
            c.drawText("Student Name", 64f, y + 14f, hdr)
            val subStartX = 200f
            val subWidth = if (displaySubjects.isEmpty()) 60f else (390f / displaySubjects.size)
            displaySubjects.forEachIndexed { idx, sub ->
                c.drawText(sub.take(10), subStartX + idx * subWidth, y + 14f, hdr)
            }
            c.drawText("Total", 600f, y + 14f, hdr)
            c.drawText("%", 662f, y + 14f, hdr)
            c.drawText("Grade", 704f, y + 14f, hdr)
            c.drawText("Result", 748f, y + 14f, hdr)
            y += 22f

            for (stuSummary in rows) {
                c.drawRect(24f, y, pageWidth - 24f, y + 24f, gridPaint)
                c.drawText(stuSummary.student.rollNo.ifBlank { "-" }.take(6), 30f, y + 15f, textPaint)
                c.drawText(stuSummary.student.name.take(22), 64f, y + 15f, boldPaint)
                displaySubjects.forEachIndexed { idx, sub ->
                    val r = stuSummary.subjectRows.firstOrNull { it.subjectName == sub }
                    val txt = when (r?.status) {
                        MarkEntryStatus.PRESENT -> r.obtainedMarks?.let { DakshataCalculationEngine.formatNumber(it) } ?: "--"
                        MarkEntryStatus.AB -> "AB"
                        MarkEntryStatus.EX -> "EX"
                        else -> "--"
                    }
                    c.drawText(txt, subStartX + idx * subWidth, y + 15f, textPaint)
                }
                c.drawText("${DakshataCalculationEngine.formatNumber(stuSummary.totalObtained)}/${DakshataCalculationEngine.formatNumber(stuSummary.totalMax)}", 600f, y + 15f, boldPaint)
                c.drawText("${DakshataCalculationEngine.formatNumber(stuSummary.overallPercent)}%", 662f, y + 15f, boldPaint)
                c.drawText(stuSummary.overallGrade, 704f, y + 15f, boldPaint)
                c.drawText(stuSummary.resultStatus.substringBefore(" /").take(14), 748f, y + 15f, textPaint)
                y += 24f
            }

            c.drawText(
                "Generated on ${todayDdMmYyyyIst()} • Competency Achievement: ${DakshataCalculationEngine.formatNumber(compilation.competencyAchievementPercent)}%",
                24f, pageHeight - 22f, textPaint
            )
            doc.finishPage(page)
        }

        val fileName = "Class_${compilation.className}_${compilation.section}_Result_${todayDdMmYyyyIst()}.pdf"
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, fileName)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()

        ExportedArtifact(file = file, mimeType = "application/pdf", displayName = fileName)
    }

    fun exportClassCompilationCsv(
        context: Context,
        compilation: ClassResultCompilation
    ): Result<ExportedArtifact> = runCatching {
        val sb = StringBuilder("\uFEFF") // UTF-8 BOM for clean Excel Hindi & English rendering
        val headers = buildList {
            add("Roll No")
            add("Student Name")
            add("Father Name")
            add("Class")
            add("Section")
            addAll(compilation.subjects)
            add("Total Obtained")
            add("Total Max")
            add("Percentage")
            add("Grade")
            add("Rank")
            add("Result Status")
            add("Competency Summary")
        }
        sb.appendLine(headers.joinToString(",") { csvEscape(it) })

        for (s in compilation.studentResults) {
            val row = buildList {
                add(s.student.rollNo)
                add(s.student.name)
                add(s.student.fatherName)
                add(s.student.className)
                add(s.student.section)
                for (sub in compilation.subjects) {
                    val cell = s.subjectRows.firstOrNull { it.subjectName == sub }
                    val v = when (cell?.status) {
                        MarkEntryStatus.PRESENT -> cell.obtainedMarks?.let { DakshataCalculationEngine.formatNumber(it) } ?: ""
                        MarkEntryStatus.AB -> "AB"
                        MarkEntryStatus.EX -> "EX"
                        else -> ""
                    }
                    add(v)
                }
                add(DakshataCalculationEngine.formatNumber(s.totalObtained))
                add(DakshataCalculationEngine.formatNumber(s.totalMax))
                add("${DakshataCalculationEngine.formatNumber(s.overallPercent)}%")
                add(s.overallGrade)
                add(s.classRank?.toString() ?: "")
                add(s.resultStatus)
                add(s.competencySummaryText)
            }
            sb.appendLine(row.joinToString(",") { csvEscape(it) })
        }

        val fileName = "Class_${compilation.className}_${compilation.section}_Results_${todayDdMmYyyyIst()}.csv"
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, fileName)
        file.writeText(sb.toString(), Charsets.UTF_8)
        ExportedArtifact(file = file, mimeType = "text/csv", displayName = fileName)
    }

    fun exportCompetencyAndRemedialCsv(
        context: Context,
        records: List<DakshataCompetencyRecord>,
        remedialPlans: List<DakshataRemedialPlan>,
        config: DakshataExamConfig
    ): Result<ExportedArtifact> = runCatching {
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("Section,Date,Class,SectionName,Student Name,Subject,Competency / Activity,Level / Status,Method / Trigger,Remarks / Improvement")
        for (r in records) {
            val lvl = CompetencyLevel.fromLevel(r.level).labelFor(config.scaleModeEnum)
            sb.appendLine(
                listOf(
                    "COMPETENCY", r.assessmentDateDdMmYyyy, r.className, r.section,
                    r.studentName, r.subjectName, r.competencyTitle, lvl, r.assessmentMethod, r.remarks
                ).joinToString(",") { csvEscape(it) }
            )
        }
        for (p in remedialPlans) {
            sb.appendLine(
                listOf(
                    "REMEDIAL", p.assignedDateDdMmYyyy, p.className, p.section,
                    p.studentName, p.subjectName, "${p.activityTypeEnum.englishLabel}: ${p.activityDescription}",
                    "${p.statusEnum.englishLabel} (L${p.initialCompetencyLevel}->L${p.reassessmentCompetencyLevel})",
                    p.triggerReason, p.improvementNote
                ).joinToString(",") { csvEscape(it) }
            )
        }

        val fileName = "Dakshata_Competency_Remedial_Report_${todayDdMmYyyyIst()}.csv"
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(outDir, fileName)
        file.writeText(sb.toString(), Charsets.UTF_8)
        ExportedArtifact(file = file, mimeType = "text/csv", displayName = fileName)
    }

    private fun csvEscape(raw: String): String {
        val cleaned = raw.replace("\r", " ").replace("\n", " ")
        return if (cleaned.contains(',') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else cleaned
    }
}
