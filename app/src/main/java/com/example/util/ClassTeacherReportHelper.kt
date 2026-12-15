package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusRoute
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PtmCounselingRecord
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.StudentPsychometricResult
import com.example.data.model.TermExamMarkRecord
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ClassTeacherReportTab(
    val hindiLabel: String,
    val englishLabel: String,
    val testTag: String
) {
    ATTENDANCE("उपस्थिति व <75%", "Attendance & Defaulters", "ct_tab_attendance"),
    ACADEMIC("अकादमिक व LO", "Academic & LO Mastery", "ct_tab_academic"),
    PSYCHOMETRIC_PTM("मनोवैज्ञानिक व PTM", "Psychometric & PTM", "ct_tab_psychometric"),
    ROSTER_MINORITY_BUS("वर्ग, अल्पसंख्यक व बस", "Category, Minority & Bus", "ct_tab_roster")
}

data class ClassTeacherAttendanceRow(
    val studentId: String,
    val scholarNo: String,
    val rollNo: String,
    val studentName: String,
    val workingDays: Int,
    val presentDays: Int,
    val absentDays: Int,
    val leaveDays: Int,
    val attendancePercent: Double,
    val isDefaulter: Boolean,
    val guardianMobile: String
)

data class ClassTeacherAcademicRow(
    val studentId: String,
    val scholarNo: String,
    val rollNo: String,
    val studentName: String,
    val termExamsCount: Int,
    val totalObtained: Double,
    val totalMax: Double,
    val percentage: Double,
    val mpBoardGrade: String,
    val divisionLabel: String,
    val pratibhaParvDisplay: String,
    val topLoSummary: String,
    val weakLoSummary: String
)

data class ClassTeacherPsychometricPtmRow(
    val studentId: String,
    val scholarNo: String,
    val rollNo: String,
    val studentName: String,
    val assessmentStatus: String,
    val top3Riasec: String,
    val recommendedStream: String,
    val dominantVark: String,
    val warningFlagsCount: Int,
    val ptmCompleted: Boolean,
    val ptmDateIso: String,
    val parentConsentLabel: String,
    val followUpCompleted: Boolean
)

data class ClassTeacherRosterRow(
    val studentId: String,
    val scholarNo: String,
    val rollNo: String,
    val studentName: String,
    val fatherName: String,
    val genderLabel: String,
    val socialCategory: String,
    val isMinority: Boolean,
    val minorityCommunityLabel: String,
    val transportModeLabel: String,
    val busRouteNo: String,
    val busStopName: String,
    val guardianMobile: String
)

data class ClassTeacherReportSummary(
    val className: String,
    val section: String,
    val classTeacherName: String,
    val totalStudents: Int,
    val averageAttendancePct: Double,
    val defaulterCount: Int,
    val averageAcademicPct: Double,
    val gradeCounts: Map<String, Int>,
    val topClassLos: List<String>,
    val weakClassLos: List<String>,
    val psychometricCompletedCount: Int,
    val ptmCompletedCount: Int,
    val minorityCount: Int,
    val busStudentsCount: Int,
    val categoryCounts: Map<String, Int>,
    val attendanceRows: List<ClassTeacherAttendanceRow>,
    val academicRows: List<ClassTeacherAcademicRow>,
    val psychometricRows: List<ClassTeacherPsychometricPtmRow>,
    val rosterRows: List<ClassTeacherRosterRow>
) {
    val classSectionLabel: String
        get() = "कक्षा $className-$section"
}

object ClassTeacherReportHelper {

    fun computeMpBoardGrade(percent: Double, hasData: Boolean = true): String {
        if (!hasData) return "—"
        return when {
            percent >= 85.0 -> "A+"
            percent >= 76.0 -> "A"
            percent >= 66.0 -> "B+"
            percent >= 56.0 -> "B"
            percent >= 51.0 -> "C+"
            percent >= 46.0 -> "C"
            percent >= 33.0 -> "D"
            else -> "E"
        }
    }

    fun computeDivisionLabel(percent: Double, hasData: Boolean = true): String {
        if (!hasData) return "प्रविष्टि शेष"
        return when {
            percent >= 60.0 -> "प्रथम श्रेणी (1st)"
            percent >= 45.0 -> "द्वितीय श्रेणी (2nd)"
            percent >= 33.0 -> "तृतीय श्रेणी (3rd)"
            else -> "सुधार आवश्यक (E)"
        }
    }

    fun buildReport(
        className: String,
        section: String,
        classTeacherName: String,
        students: List<Student>,
        attendanceRecords: List<AttendanceRecord>,
        termExamMarks: List<TermExamMarkRecord>,
        pratibhaParvSheets: List<PratibhaParvSheet>,
        psychometricResults: List<StudentPsychometricResult>,
        ptmRecords: List<PtmCounselingRecord>,
        busRoutes: List<BusRoute> = emptyList(),
        lowAttendanceThresholdPct: Double = 75.0
    ): ClassTeacherReportSummary {
        val normCls = className.trim()
        val normSec = section.trim().ifBlank { "A" }

        val classStudents = students.filter { st ->
            st.className.trim().equals(normCls, ignoreCase = true) &&
                st.section.trim().ifBlank { "A" }.equals(normSec, ignoreCase = true)
        }.sortedWith(
            compareBy<Student>(
                { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE },
                { it.rollNo.trim() },
                { it.name.trim().lowercase(Locale.ROOT) }
            )
        )

        val classAttendanceRecords = attendanceRecords.filter { rec ->
            rec.className.trim().equals(normCls, ignoreCase = true) &&
                rec.section.trim().ifBlank { "A" }.equals(normSec, ignoreCase = true)
        }

        // 1. Attendance Register & <75% Defaulters
        val attendanceRows = classStudents.map { st ->
            var working = 0
            var present = 0
            var absent = 0
            var leave = 0
            classAttendanceRecords.forEach { rec ->
                val rawStatus = rec.entries[st.id] ?: return@forEach
                working++
                when (AttendanceStatus.safeValueOf(rawStatus)) {
                    AttendanceStatus.PRESENT -> present++
                    AttendanceStatus.ABSENT -> absent++
                    AttendanceStatus.LEAVE,
                    AttendanceStatus.APPROVED_LEAVE,
                    AttendanceStatus.SICK -> leave++
                }
            }
            val pct = if (working > 0) (present * 100.0) / working else 0.0
            val defaulter = working > 0 && pct < lowAttendanceThresholdPct
            ClassTeacherAttendanceRow(
                studentId = st.id,
                scholarNo = st.scholarNo.ifBlank { "-" },
                rollNo = st.rollNo.ifBlank { "-" },
                studentName = st.name,
                workingDays = working,
                presentDays = present,
                absentDays = absent,
                leaveDays = leave,
                attendancePercent = pct,
                isDefaulter = defaulter,
                guardianMobile = st.mobileNumber.ifBlank { st.alternateMobile }
            )
        }
        val rowsWithAtt = attendanceRows.filter { it.workingDays > 0 }
        val avgAtt = if (rowsWithAtt.isNotEmpty()) {
            rowsWithAtt.sumOf { it.attendancePercent } / rowsWithAtt.size
        } else 0.0
        val defaulterCount = attendanceRows.count { it.isDefaulter }

        // 2. Academic, MP Board Grades & Pratibha Parv LO Mastery
        val matchingSheets = pratibhaParvSheets.filter { sheet ->
            sheet.className.trim().equals(normCls, ignoreCase = true) &&
                sheet.section.trim().ifBlank { "A" }.equals(normSec, ignoreCase = true)
        }
        val sheetAnalyses = matchingSheets.map { sheet ->
            sheet to PratibhaParvAnalyticsEngine.analyzeSheet(sheet, classStudents)
        }

        val allLoRows = sheetAnalyses.flatMap { (sheet, analysis) ->
            analysis.loRows.map { lo -> sheet.subjectName to lo }
        }
        val topClassLos = allLoRows
            .filter { (_, lo) -> lo.totalAssessedResponses > 0 && !lo.requiresSupport }
            .sortedByDescending { (_, lo) -> lo.fullAchievementPercent }
            .take(5)
            .map { (subj, lo) ->
                val codeLabel = lo.loCode.ifBlank { lo.loKey }
                "$subj • $codeLabel (${String.format(Locale.US, "%.0f%%", lo.fullAchievementPercent)})"
            }
        val weakClassLos = allLoRows
            .filter { (_, lo) -> lo.totalAssessedResponses > 0 && lo.requiresSupport }
            .sortedBy { (_, lo) -> lo.fullAchievementPercent }
            .take(5)
            .map { (subj, lo) ->
                val codeLabel = lo.loCode.ifBlank { lo.loKey }
                "$subj • $codeLabel (${String.format(Locale.US, "%.0f%%", lo.fullAchievementPercent)})"
            }

        val marksByStudent = termExamMarks
            .filter { mark ->
                mark.className.trim().equals(normCls, ignoreCase = true) &&
                    mark.section.trim().ifBlank { "A" }.equals(normSec, ignoreCase = true)
            }
            .groupBy { it.studentId }

        val topLoBrief = topClassLos.firstOrNull().orEmpty().ifBlank { "—" }
        val weakLoBrief = weakClassLos.firstOrNull().orEmpty().ifBlank { "—" }
        val gradeCounts = linkedMapOf(
            "A+" to 0, "A" to 0, "B+" to 0, "B" to 0,
            "C+" to 0, "C" to 0, "D" to 0, "E" to 0
        )

        val academicRows = classStudents.map { st ->
            val stuMarks = marksByStudent[st.id].orEmpty().filter { it.maxMarks > 0.0 }
            val termObtained = stuMarks.sumOf { if (it.absent) 0.0 else it.obtainedMarks }
            val termMax = stuMarks.sumOf { it.maxMarks }

            val ppStudentRows = sheetAnalyses.mapNotNull { (_, analysis) ->
                analysis.studentRows.firstOrNull { it.studentId == st.id }
            }
            val ppEnteredRows = ppStudentRows.filter { !it.isAbsent && it.maxMarks > 0.0 && it.enteredQuestionsCount > 0 }
            val ppDisplay = if (ppEnteredRows.isEmpty()) {
                "—"
            } else {
                val ppObt = ppEnteredRows.sumOf { it.totalObtained }
                val ppMax = ppEnteredRows.sumOf { it.maxMarks }
                val ppPct = if (ppMax > 0.0) (ppObt * 100.0) / ppMax else 0.0
                "${formatPratibhaNumber(ppObt)}/${formatPratibhaNumber(ppMax)} (${computeMpBoardGrade(ppPct)})"
            }

            val finalObtained: Double
            val finalMax: Double
            val hasData: Boolean
            if (termMax > 0.0) {
                finalObtained = termObtained
                finalMax = termMax
                hasData = true
            } else if (ppEnteredRows.isNotEmpty()) {
                finalObtained = ppEnteredRows.sumOf { it.totalObtained }
                finalMax = ppEnteredRows.sumOf { it.maxMarks }
                hasData = finalMax > 0.0
            } else {
                finalObtained = 0.0
                finalMax = 0.0
                hasData = false
            }

            val pct = if (hasData && finalMax > 0.0) (finalObtained * 100.0) / finalMax else 0.0
            val grade = computeMpBoardGrade(pct, hasData)
            if (grade in gradeCounts) {
                gradeCounts[grade] = (gradeCounts[grade] ?: 0) + 1
            }

            ClassTeacherAcademicRow(
                studentId = st.id,
                scholarNo = st.scholarNo.ifBlank { "-" },
                rollNo = st.rollNo.ifBlank { "-" },
                studentName = st.name,
                termExamsCount = stuMarks.size,
                totalObtained = finalObtained,
                totalMax = finalMax,
                percentage = pct,
                mpBoardGrade = grade,
                divisionLabel = computeDivisionLabel(pct, hasData),
                pratibhaParvDisplay = ppDisplay,
                topLoSummary = topLoBrief,
                weakLoSummary = weakLoBrief
            )
        }
        val assessedAcademicRows = academicRows.filter { it.totalMax > 0.0 }
        val avgAcademicPct = if (assessedAcademicRows.isNotEmpty()) {
            assessedAcademicRows.sumOf { it.percentage } / assessedAcademicRows.size
        } else 0.0

        // 3. Psychometric & PTM Completion
        val resultsByStudent = psychometricResults.groupBy { it.studentId }
        val ptmByStudent = ptmRecords.groupBy { it.studentId }

        val psychometricRows = classStudents.map { st ->
            val stuResults = resultsByStudent[st.id].orEmpty()
            val latestResult = stuResults
                .filter { it.attemptStatus == "COMPLETED" }
                .maxByOrNull { it.attemptDateIso }
                ?: stuResults.maxByOrNull { it.attemptDateIso }

            val stuPtms = ptmByStudent[st.id].orEmpty()
            val latestPtm = stuPtms.maxByOrNull { it.ptmDateIso }

            val statusLabel = when (latestResult?.attemptStatus) {
                "COMPLETED" -> "पूर्ण (Completed)"
                "IN_PROGRESS" -> "ड्राफ्ट (Draft)"
                else -> "लंबित (Pending)"
            }
            ClassTeacherPsychometricPtmRow(
                studentId = st.id,
                scholarNo = st.scholarNo.ifBlank { "-" },
                rollNo = st.rollNo.ifBlank { "-" },
                studentName = st.name,
                assessmentStatus = statusLabel,
                top3Riasec = latestResult?.top3RiasecCode?.ifBlank { "-" } ?: "-",
                recommendedStream = latestResult?.recommendedStreams?.firstOrNull().orEmpty().ifBlank { "—" },
                dominantVark = latestResult?.dominantVark?.ifBlank { "-" } ?: "-",
                warningFlagsCount = latestResult?.earlyWarningFlags?.size ?: 0,
                ptmCompleted = latestPtm != null,
                ptmDateIso = latestPtm?.ptmDateIso?.ifBlank { "-" } ?: "-",
                parentConsentLabel = latestPtm?.streamConsentEnum?.labelHi ?: "लंबित",
                followUpCompleted = latestPtm?.followUpCompleted == true
            )
        }
        val psyDoneCount = psychometricRows.count { it.assessmentStatus.startsWith("पूर्ण") }
        val ptmDoneCount = psychometricRows.count { it.ptmCompleted }

        // 4. Social Category, Minority & Bus Route Roster
        val busRouteLookup = busRoutes.associateBy { it.routeNo.trim().lowercase(Locale.ROOT) }
        val categoryCounts = linkedMapOf(
            "GEN" to 0, "OBC" to 0, "SC" to 0, "ST" to 0, "EWS" to 0
        )
        val rosterRows = classStudents.map { st ->
            val cat = StudentCategory.safeValueOf(st.category).name
            categoryCounts[cat] = (categoryCounts[cat] ?: 0) + 1
            val genderHi = when (StudentGender.safeValueOf(st.gender)) {
                StudentGender.MALE -> "बालक"
                StudentGender.FEMALE -> "बालिका"
                StudentGender.OTHER -> "अन्य"
            }
            val cleanRoute = st.busRouteNo.trim()
            val routeLabel = if (cleanRoute.isNotBlank()) {
                val matchedRoute = busRouteLookup[cleanRoute.lowercase(Locale.ROOT)]
                if (matchedRoute != null && matchedRoute.busNumber.isNotBlank()) {
                    "$cleanRoute (${matchedRoute.busNumber})"
                } else cleanRoute
            } else "—"

            ClassTeacherRosterRow(
                studentId = st.id,
                scholarNo = st.scholarNo.ifBlank { "-" },
                rollNo = st.rollNo.ifBlank { "-" },
                studentName = st.name,
                fatherName = st.fatherName.ifBlank { "-" },
                genderLabel = genderHi,
                socialCategory = cat,
                isMinority = st.isMinorityEffective,
                minorityCommunityLabel = if (st.isMinorityEffective) {
                    st.effectiveMinorityCommunity.bilingualLabel
                } else {
                    "नहीं (No)"
                },
                transportModeLabel = st.transportModeEnum.hindiLabel,
                busRouteNo = routeLabel,
                busStopName = st.busStopName.ifBlank { "—" },
                guardianMobile = st.mobileNumber.ifBlank { st.alternateMobile }
            )
        }
        val minorityCount = rosterRows.count { it.isMinority }
        val busUsersCount = rosterRows.count { it.busRouteNo != "—" && it.busRouteNo.isNotBlank() }

        return ClassTeacherReportSummary(
            className = normCls,
            section = normSec,
            classTeacherName = classTeacherName.ifBlank { "कक्षा शिक्षक (Class Teacher)" },
            totalStudents = classStudents.size,
            averageAttendancePct = avgAtt,
            defaulterCount = defaulterCount,
            averageAcademicPct = avgAcademicPct,
            gradeCounts = gradeCounts,
            topClassLos = topClassLos,
            weakClassLos = weakClassLos,
            psychometricCompletedCount = psyDoneCount,
            ptmCompletedCount = ptmDoneCount,
            minorityCount = minorityCount,
            busStudentsCount = busUsersCount,
            categoryCounts = categoryCounts,
            attendanceRows = attendanceRows,
            academicRows = academicRows,
            psychometricRows = psychometricRows,
            rosterRows = rosterRows
        )
    }

    fun exportCsv(
        context: Context,
        schoolName: String,
        report: ClassTeacherReportSummary,
        tab: ClassTeacherReportTab
    ): Result<ExportedArtifact> = runCatching {
        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val slug = "${report.className}_${report.section}_${tab.name.lowercase(Locale.ROOT)}_$stamp"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val outFile = File(outDir, "ClassTeacherReport_$slug.csv")

        fun esc(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""

        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for clean Devanagari display in Excel
        sb.appendLine(esc(schoolName.ifBlank { SCHOOL_FULL_NAME_HI }))
        sb.appendLine("${esc("कक्षा शिक्षक रिपोर्ट (${report.classSectionLabel})")},${esc(tab.hindiLabel)},${esc("शिक्षक: ${report.classTeacherName}")}")

        when (tab) {
            ClassTeacherReportTab.ATTENDANCE -> {
                sb.appendLine("रोल नं.,स्कॉलर नं.,विद्यार्थी नाम,कार्य दिवस,उपस्थित,अनुपस्थित,अवकाश,उपस्थिति %,चेतावनी (<75%),अभिभावक मोबाइल")
                report.attendanceRows.forEach { r ->
                    val pctStr = if (r.workingDays > 0) String.format(Locale.US, "%.1f%%", r.attendancePercent) else "—"
                    val warn = if (r.isDefaulter) "कम उपस्थिति (<75%)" else if (r.workingDays == 0) "रिकॉर्ड नहीं" else "नियमित"
                    sb.appendLine(
                        listOf(
                            r.rollNo, r.scholarNo, r.studentName, r.workingDays.toString(),
                            r.presentDays.toString(), r.absentDays.toString(), r.leaveDays.toString(),
                            pctStr, warn, r.guardianMobile
                        ).joinToString(",") { esc(it) }
                    )
                }
            }
            ClassTeacherReportTab.ACADEMIC -> {
                sb.appendLine("रोल नं.,स्कॉलर नं.,विद्यार्थी नाम,प्राप्तांक,पूर्णांक,प्रतिशत,MP बोर्ड ग्रेड,श्रेणी (Division),प्रतिभा पर्व,शीर्ष LO,कमज़ोर LO")
                report.academicRows.forEach { r ->
                    val pctStr = if (r.totalMax > 0.0) String.format(Locale.US, "%.1f%%", r.percentage) else "—"
                    sb.appendLine(
                        listOf(
                            r.rollNo, r.scholarNo, r.studentName,
                            formatPratibhaNumber(r.totalObtained), formatPratibhaNumber(r.totalMax),
                            pctStr, r.mpBoardGrade, r.divisionLabel, r.pratibhaParvDisplay,
                            r.topLoSummary, r.weakLoSummary
                        ).joinToString(",") { esc(it) }
                    )
                }
            }
            ClassTeacherReportTab.PSYCHOMETRIC_PTM -> {
                sb.appendLine("रोल नं.,स्कॉलर नं.,विद्यार्थी नाम,मनोवैज्ञानिक स्थिति,RIASEC कोड,सुझावित संकाय,VARK शैली,चेतावनी बिंदु,PTM पूर्ण,PTM दिनांक,अभिभावक सहमति,फॉलो-अप")
                report.psychometricRows.forEach { r ->
                    sb.appendLine(
                        listOf(
                            r.rollNo, r.scholarNo, r.studentName, r.assessmentStatus,
                            r.top3Riasec, r.recommendedStream, r.dominantVark,
                            r.warningFlagsCount.toString(),
                            if (r.ptmCompleted) "हाँ" else "लंबित",
                            r.ptmDateIso, r.parentConsentLabel,
                            if (r.followUpCompleted) "पूर्ण" else "शेष"
                        ).joinToString(",") { esc(it) }
                    )
                }
            }
            ClassTeacherReportTab.ROSTER_MINORITY_BUS -> {
                sb.appendLine("रोल नं.,स्कॉलर नं.,विद्यार्थी नाम,पिता का नाम,लिंग,सामाजिक वर्ग,अल्पसंख्यक,समुदाय,परिवहन माध्यम,बस रूट,बस स्टॉप,मोबाइल")
                report.rosterRows.forEach { r ->
                    sb.appendLine(
                        listOf(
                            r.rollNo, r.scholarNo, r.studentName, r.fatherName,
                            r.genderLabel, r.socialCategory,
                            if (r.isMinority) "हाँ" else "नहीं",
                            r.minorityCommunityLabel, r.transportModeLabel,
                            r.busRouteNo, r.busStopName, r.guardianMobile
                        ).joinToString(",") { esc(it) }
                    )
                }
            }
        }
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        ExportedArtifact(
            file = outFile,
            mimeType = "text/csv",
            displayName = outFile.name
        )
    }

    fun exportPdf(
        context: Context,
        schoolName: String,
        academicSession: String,
        report: ClassTeacherReportSummary,
        tab: ClassTeacherReportTab
    ): Result<ExportedArtifact> = runCatching {
        val pdf = PdfDocument()
        val pageWidth = 842 // A4 Landscape
        val pageHeight = 595
        val margin = 28f
        val contentWidth = pageWidth - margin * 2

        val headerBgPaint = Paint().apply { color = Color.rgb(24, 52, 118); isAntiAlias = true }
        val tableHeaderBgPaint = Paint().apply { color = Color.rgb(227, 234, 248); isAntiAlias = true }
        val altRowPaint = Paint().apply { color = Color.rgb(248, 250, 252); isAntiAlias = true }
        val alertRowPaint = Paint().apply { color = Color.rgb(254, 242, 242); isAntiAlias = true }
        val borderPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val titlePaint = TextPaint().apply { color = Color.WHITE; textSize = 14f; isFakeBoldText = true; isAntiAlias = true }
        val subTitlePaint = TextPaint().apply { color = Color.rgb(224, 232, 255); textSize = 9.5f; isAntiAlias = true }
        val headerTextPaint = TextPaint().apply { color = Color.rgb(15, 23, 42); textSize = 8.5f; isFakeBoldText = true; isAntiAlias = true }
        val cellPaint = TextPaint().apply { color = Color.rgb(30, 41, 59); textSize = 8.2f; isAntiAlias = true }
        val alertCellPaint = TextPaint().apply { color = Color.rgb(185, 28, 28); textSize = 8.2f; isFakeBoldText = true; isAntiAlias = true }
        val footerPaint = TextPaint().apply { color = Color.rgb(100, 116, 139); textSize = 8f; isAntiAlias = true }

        val columns: List<Pair<String, Float>> = when (tab) {
            ClassTeacherReportTab.ATTENDANCE -> listOf(
                "रोल" to 0.06f, "स्कॉलर" to 0.10f, "विद्यार्थी का नाम" to 0.28f,
                "कार्य दिन" to 0.08f, "उप." to 0.07f, "अनु." to 0.07f,
                "अवकाश" to 0.08f, "उपस्थिति %" to 0.10f, "स्थिति (<75%)" to 0.16f
            )
            ClassTeacherReportTab.ACADEMIC -> listOf(
                "रोल" to 0.06f, "विद्यार्थी नाम" to 0.24f, "अंक" to 0.12f,
                "%" to 0.08f, "ग्रेड" to 0.07f, "श्रेणी (Division)" to 0.18f,
                "प्रतिभा पर्व" to 0.25f
            )
            ClassTeacherReportTab.PSYCHOMETRIC_PTM -> listOf(
                "रोल" to 0.06f, "विद्यार्थी नाम" to 0.22f, "परीक्षण" to 0.14f,
                "RIASEC" to 0.09f, "सुझावित संकाय" to 0.20f, "VARK" to 0.10f,
                "PTM स्थिति" to 0.19f
            )
            ClassTeacherReportTab.ROSTER_MINORITY_BUS -> listOf(
                "रोल" to 0.06f, "स्कॉलर" to 0.10f, "विद्यार्थी नाम" to 0.21f,
                "पिता का नाम" to 0.19f, "वर्ग" to 0.07f, "अल्पसंख्यक" to 0.15f,
                "बस रूट व स्टॉप" to 0.22f
            )
        }

        val dataRows: List<Pair<Boolean, List<String>>> = when (tab) {
            ClassTeacherReportTab.ATTENDANCE -> report.attendanceRows.map { r ->
                val pctStr = if (r.workingDays > 0) String.format(Locale.US, "%.1f%%", r.attendancePercent) else "—"
                val status = if (r.isDefaulter) "चेतावनी (<75%)" else if (r.workingDays == 0) "डेटा नहीं" else "नियमित"
                r.isDefaulter to listOf(
                    r.rollNo, r.scholarNo, r.studentName, r.workingDays.toString(),
                    r.presentDays.toString(), r.absentDays.toString(), r.leaveDays.toString(),
                    pctStr, status
                )
            }
            ClassTeacherReportTab.ACADEMIC -> report.academicRows.map { r ->
                val pctStr = if (r.totalMax > 0.0) String.format(Locale.US, "%.1f%%", r.percentage) else "—"
                val marksStr = if (r.totalMax > 0.0) "${formatPratibhaNumber(r.totalObtained)}/${formatPratibhaNumber(r.totalMax)}" else "—"
                (r.mpBoardGrade == "E") to listOf(
                    r.rollNo, r.studentName, marksStr, pctStr, r.mpBoardGrade,
                    r.divisionLabel, r.pratibhaParvDisplay
                )
            }
            ClassTeacherReportTab.PSYCHOMETRIC_PTM -> report.psychometricRows.map { r ->
                val ptmStr = if (r.ptmCompleted) "पूर्ण (${r.ptmDateIso})" else "लंबित"
                (r.warningFlagsCount > 0) to listOf(
                    r.rollNo, r.studentName, r.assessmentStatus, r.top3Riasec,
                    r.recommendedStream, r.dominantVark, ptmStr
                )
            }
            ClassTeacherReportTab.ROSTER_MINORITY_BUS -> report.rosterRows.map { r ->
                val busCombined = if (r.busRouteNo == "—") r.transportModeLabel else "${r.busRouteNo} • ${r.busStopName}"
                false to listOf(
                    r.rollNo, r.scholarNo, r.studentName, r.fatherName,
                    r.socialCategory, r.minorityCommunityLabel, busCombined
                )
            }
        }

        val rowHeight = 21f
        val headerHeight = 24f
        var rowIndex = 0
        var pageNumber = 1

        fun drawPageHeader(canvas: android.graphics.Canvas, pageNum: Int): Float {
            canvas.drawRect(margin, margin, pageWidth - margin, margin + 52f, headerBgPaint)
            canvas.drawText(
                "${schoolName.ifBlank { SCHOOL_FULL_NAME_HI }} — कक्षा शिक्षक रिपोर्ट (${report.classSectionLabel})",
                margin + 12f,
                margin + 21f,
                titlePaint
            )
            canvas.drawText(
                "${tab.hindiLabel} (${tab.englishLabel}) • सत्र: $academicSession • शिक्षक: ${report.classTeacherName} • कुल विद्यार्थी: ${report.totalStudents}",
                margin + 12f,
                margin + 39f,
                subTitlePaint
            )
            var curY = margin + 62f
            canvas.drawRect(margin, curY, pageWidth - margin, curY + headerHeight, tableHeaderBgPaint)
            canvas.drawRect(margin, curY, pageWidth - margin, curY + headerHeight, borderPaint)
            var curX = margin
            columns.forEach { (colTitle, weight) ->
                val colW = contentWidth * weight
                canvas.drawLine(curX, curY, curX, curY + headerHeight, borderPaint)
                canvas.drawText(colTitle.take(26), curX + 4f, curY + 15f, headerTextPaint)
                curX += colW
            }
            canvas.drawLine(pageWidth - margin, curY, pageWidth - margin, curY + headerHeight, borderPaint)
            curY += headerHeight
            return curY
        }

        do {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            var y = drawPageHeader(canvas, pageNumber)

            while (rowIndex < dataRows.size && y + rowHeight <= pageHeight - 38f) {
                val (isAlert, cells) = dataRows[rowIndex]
                val rowBg = when {
                    isAlert -> alertRowPaint
                    rowIndex % 2 == 1 -> altRowPaint
                    else -> null
                }
                if (rowBg != null) {
                    canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, rowBg)
                }
                canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, borderPaint)
                var x = margin
                columns.forEachIndexed { idx, (_, weight) ->
                    val colW = contentWidth * weight
                    canvas.drawLine(x, y, x, y + rowHeight, borderPaint)
                    val txt = cells.getOrElse(idx) { "" }
                    val maxChars = ((colW - 8f) / 4.4f).toInt().coerceAtLeast(6)
                    val trimmed = if (txt.length > maxChars) txt.take(maxChars - 1) + "…" else txt
                    canvas.drawText(trimmed, x + 4f, y + 14f, if (isAlert && idx == columns.lastIndex) alertCellPaint else cellPaint)
                    x += colW
                }
                y += rowHeight
                rowIndex++
            }

            if (dataRows.isEmpty()) {
                canvas.drawText("इस कक्षा में अभी कोई विद्यार्थी रिकॉर्ड उपलब्ध नहीं है।", margin + 12f, y + 20f, cellPaint)
            }

            val dateStamp = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US).format(Date())
            canvas.drawText("निर्मित: $dateStamp • पृष्ठ $pageNumber", margin, pageHeight - 16f, footerPaint)
            pdf.finishPage(page)
            pageNumber++
        } while (rowIndex < dataRows.size)

        val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val slug = "${report.className}_${report.section}_${tab.name.lowercase(Locale.ROOT)}_$stamp"
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val outFile = File(outDir, "ClassTeacherReport_$slug.pdf")
        FileOutputStream(outFile).use { fos ->
            pdf.writeTo(fos)
        }
        pdf.close()

        ExportedArtifact(
            file = outFile,
            mimeType = "application/pdf",
            displayName = outFile.name
        )
    }

    fun printReport(
        context: Context,
        schoolName: String,
        academicSession: String,
        report: ClassTeacherReportSummary,
        tab: ClassTeacherReportTab
    ): Result<Unit> = runCatching {
        val pdfArtifact = exportPdf(context, schoolName, academicSession, report, tab).getOrThrow()
        DailyAttendanceRegisterExporter.printPdfFile(
            context = context,
            pdfFile = pdfArtifact.file,
            jobName = "Class Teacher Report - ${report.classSectionLabel} (${tab.englishLabel})"
        )
    }

    private fun formatPratibhaNumber(value: Double): String {
        val rounded = kotlin.math.round(value * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString()
        else String.format(Locale.US, "%.1f", rounded)
    }
}
