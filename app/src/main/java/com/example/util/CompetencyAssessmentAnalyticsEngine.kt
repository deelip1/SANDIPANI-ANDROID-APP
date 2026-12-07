package com.example.util

import com.example.data.model.COMPETENCY_CLASSES
import com.example.data.model.CompetencyAchievementLevel
import com.example.data.model.CompetencyAssessmentMode
import com.example.data.model.CompetencyDomainColumn
import com.example.data.model.CompetencyMasterItem
import com.example.data.model.CompetencyRemedialPlan
import com.example.data.model.CompetencyRemedialStatus
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.ProgressTrend
import com.example.data.model.Student
import com.example.data.model.StudentCompetencyAssessment
import com.example.data.model.WrittenTestQuestionDef
import com.example.data.model.WrittenTestStudentScore
import com.example.data.model.applicableDomainsForSubject
import com.example.data.model.normalizeSubjectCanonical
import java.util.Locale
import kotlin.math.roundToInt

data class CompetencyDashboardFilter(
    val academicSession: String = "ALL",
    val className: String = "ALL",
    val section: String = "ALL",
    val subjectName: String = "ALL",
    val teacherName: String = "ALL",
    val studentId: String = "ALL",
    val assessmentMode: String = "ALL",
    val assessmentDateIso: String = "",
    val competencyStatus: String = "ALL"
)

data class ChartBarPoint(
    val label: String,
    val valuePercent: Double,
    val count: Int,
    val secondaryCount: Int = 0
)

data class TeacherAssessmentStatusSummary(
    val teacherUid: String,
    val teacherName: String,
    val oralCount: Int,
    val writtenTestCount: Int,
    val activityCount: Int,
    val uniqueStudentsAssessed: Int,
    val pendingRemedials: Int,
    val completionNote: String
)

data class CompetencyDashboardSummary(
    val totalStudents: Int,
    val studentsAssessed: Int,
    val studentsNotYetAssessed: Int,
    val competenciesAchievedCount: Int,
    val competenciesPartiallyAchievedCount: Int,
    val competenciesRequiringImprovementCount: Int,
    val oralTestsCompleted: Int,
    val writtenTestsCompleted: Int,
    val pendingAssessmentsCount: Int,
    val studentsRequiringSpecialSupportCount: Int,
    val classWiseAchievement: List<ChartBarPoint>,
    val subjectWiseAchievement: List<ChartBarPoint>,
    val oralAverageScorePercent: Double,
    val writtenAverageScorePercent: Double,
    val competencyWiseAchievement: List<ChartBarPoint>,
    val studentsRequiringSupportList: List<StudentSupportHighlight>,
    val teacherCompletionSummaries: List<TeacherAssessmentStatusSummary>
)

data class StudentSupportHighlight(
    val studentId: String,
    val studentName: String,
    val className: String,
    val section: String,
    val rollNo: String,
    val weakSubjects: List<String>,
    val level1Count: Int,
    val activeRemedials: Int
)

data class SubjectReportCardRow(
    val subjectName: String,
    val domainLevels: Map<CompetencyDomainColumn, CompetencyAchievementLevel?>, // null means N/A for subject
    val overallLevel: CompetencyAchievementLevel,
    val oralLevel: CompetencyAchievementLevel,
    val writtenLevel: CompetencyAchievementLevel,
    val latestDateIso: String,
    val assessmentCount: Int
)

data class ProgressComparisonEntry(
    val subjectName: String,
    val previousPeriod: String,
    val previousLevel: CompetencyAchievementLevel,
    val currentPeriod: String,
    val currentLevel: CompetencyAchievementLevel,
    val trend: ProgressTrend
)

data class StudentHolisticProfile(
    val student: Student,
    val academicSession: String,
    val subjectRows: List<SubjectReportCardRow>,
    val totalAssessments: Int,
    val oralAssessmentsCount: Int,
    val writtenTestsCount: Int,
    val activityAssessmentsCount: Int,
    val strengths: List<String>,
    val areasRequiringImprovement: List<String>,
    val teacherRecommendations: List<String>,
    val progressComparisons: List<ProgressComparisonEntry>,
    val historyRecords: List<StudentCompetencyAssessment>,
    val writtenTestEntries: List<Pair<CompetencyWrittenTest, WrittenTestStudentScore>>,
    val remedialPlans: List<CompetencyRemedialPlan>,
    val overallAchievementLevel: CompetencyAchievementLevel
)

data class ClassSubjectAnalysisReport(
    val className: String,
    val section: String,
    val subjectName: String,
    val totalStudents: Int,
    val studentsAssessed: Int,
    val studentsNotAssessed: Int,
    val oralCompletionCount: Int,
    val writtenCompletionCount: Int,
    val subjectAveragePercent: Double,
    val lowestCompetencies: List<ChartBarPoint>,
    val studentsRequiringSupport: List<StudentSupportHighlight>,
    val studentsShowingImprovement: List<String>
)

object CompetencyAssessmentAnalyticsEngine {

    /**
     * Evaluates a single student's Written Test score strictly from question-wise marks.
     * Absent students never receive 0 marks or a failing achievement level — marked NOT_ASSESSED.
     */
    fun computeWrittenStudentScore(
        student: Student,
        questions: List<WrittenTestQuestionDef>,
        questionMarks: Map<String, Double>,
        absent: Boolean,
        observation: String
    ): WrittenTestStudentScore {
        if (absent) {
            return WrittenTestStudentScore(
                studentId = student.id,
                studentName = student.name,
                rollNo = student.rollNo.ifBlank { student.scholarNo },
                absent = true,
                questionMarks = emptyMap(),
                totalObtained = 0.0,
                percentage = 0.0,
                achievementLevel = CompetencyAchievementLevel.NOT_ASSESSED.name,
                observation = observation.trim(),
                updatedAtMillis = System.currentTimeMillis()
            )
        }
        val maxMarks = questions.sumOf { it.maxMarks }.coerceAtLeast(1.0)
        val sanitized = mutableMapOf<String, Double>()
        var obtained = 0.0
        questions.forEach { q ->
            val raw = questionMarks[q.questionNumber.toString()]
            if (raw != null) {
                val clamped = raw.coerceIn(0.0, q.maxMarks)
                sanitized[q.questionNumber.toString()] = clamped
                obtained += clamped
            }
        }
        val pct = if (sanitized.isEmpty()) 0.0 else (obtained / maxMarks) * 100.0
        val level = if (sanitized.isEmpty()) {
            CompetencyAchievementLevel.NOT_ASSESSED
        } else {
            CompetencyAchievementLevel.fromPercentage(pct)
        }
        return WrittenTestStudentScore(
            studentId = student.id,
            studentName = student.name,
            rollNo = student.rollNo.ifBlank { student.scholarNo },
            absent = false,
            questionMarks = sanitized,
            totalObtained = (obtained * 100.0).roundToInt() / 100.0,
            percentage = (pct * 100.0).roundToInt() / 100.0,
            achievementLevel = level.name,
            observation = observation.trim(),
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    /**
     * Derives an overall rubric level from multiple evaluated competencies in a single session,
     * ignoring NOT_ASSESSED entries (never treating NOT_ASSESSED as zero).
     */
    fun deriveOverallLevelFromRubrics(levels: List<CompetencyAchievementLevel>): CompetencyAchievementLevel {
        val assessed = levels.filter { it.isAssessed }
        if (assessed.isEmpty()) return CompetencyAchievementLevel.NOT_ASSESSED
        val avg = assessed.map { it.score.toDouble() }.average()
        return CompetencyAchievementLevel.fromAverageScore(avg)
    }

    fun computeDashboardSummary(
        allStudents: List<Student>,
        assessments: List<StudentCompetencyAssessment>,
        writtenTests: List<CompetencyWrittenTest>,
        remedialPlans: List<CompetencyRemedialPlan>,
        filter: CompetencyDashboardFilter
    ): CompetencyDashboardSummary {
        val eligibleStudents = allStudents.filter { s ->
            val cls = s.className.trim()
            cls in COMPETENCY_CLASSES &&
                (filter.className == "ALL" || cls.equals(filter.className, ignoreCase = true)) &&
                (filter.section == "ALL" || s.section.trim().equals(filter.section, ignoreCase = true)) &&
                (filter.studentId == "ALL" || s.id == filter.studentId)
        }
        val studentIdsSet = eligibleStudents.map { it.id }.toSet()

        val filteredAssessments = assessments.filter { a ->
            (filter.academicSession == "ALL" || a.academicSession == filter.academicSession) &&
                (filter.className == "ALL" || a.className.equals(filter.className, ignoreCase = true)) &&
                (filter.section == "ALL" || a.section.equals(filter.section, ignoreCase = true)) &&
                (filter.subjectName == "ALL" || normalizeSubjectCanonical(a.subjectName) == normalizeSubjectCanonical(filter.subjectName)) &&
                (filter.teacherName == "ALL" || a.teacherName.equals(filter.teacherName, ignoreCase = true)) &&
                (filter.studentId == "ALL" || a.studentId == filter.studentId) &&
                (filter.assessmentMode == "ALL" || a.assessmentMode == filter.assessmentMode) &&
                (filter.assessmentDateIso.isBlank() || a.assessmentDateIso == filter.assessmentDateIso) &&
                (filter.competencyStatus == "ALL" || a.overallLevel == filter.competencyStatus) &&
                (studentIdsSet.isEmpty() || a.studentId in studentIdsSet)
        }

        val filteredWritten = writtenTests.filter { w ->
            (filter.academicSession == "ALL" || w.academicSession == filter.academicSession) &&
                (filter.className == "ALL" || w.className.equals(filter.className, ignoreCase = true)) &&
                (filter.section == "ALL" || w.section.equals(filter.section, ignoreCase = true)) &&
                (filter.subjectName == "ALL" || normalizeSubjectCanonical(w.subjectName) == normalizeSubjectCanonical(filter.subjectName)) &&
                (filter.teacherName == "ALL" || w.teacherName.equals(filter.teacherName, ignoreCase = true)) &&
                (filter.assessmentDateIso.isBlank() || w.assessmentDateIso == filter.assessmentDateIso) &&
                (filter.assessmentMode == "ALL" || filter.assessmentMode == CompetencyAssessmentMode.WRITTEN.name)
        }

        val assessedStudentIds = mutableSetOf<String>()
        var achievedCount = 0
        var partialCount = 0
        var needsImprovementCount = 0
        val oralScoresPct = mutableListOf<Double>()
        val writtenScoresPct = mutableListOf<Double>()
        val classScores = mutableMapOf<String, MutableList<Double>>()
        val subjectScores = mutableMapOf<String, MutableList<Double>>()
        val competencyScoresMap = mutableMapOf<String, MutableList<Double>>()
        val studentWeakMap = mutableMapOf<String, MutableList<String>>()

        filteredAssessments.forEach { a ->
            val assessedEntries = a.competencyScores.filter { it.levelEnum.isAssessed }
            val hasRecord = assessedEntries.isNotEmpty() || a.overallLevelEnum.isAssessed
            if (hasRecord) assessedStudentIds += a.studentId

            if (assessedEntries.isNotEmpty()) {
                assessedEntries.forEach { entry ->
                    when {
                        entry.levelEnum.isAchieved -> achievedCount++
                        entry.levelEnum.isPartiallyAchieved -> partialCount++
                        entry.levelEnum.needsImprovement -> {
                            needsImprovementCount++
                            studentWeakMap.getOrPut(a.studentId) { mutableListOf() }.add(a.subjectName)
                        }
                    }
                    val pct = (entry.levelEnum.score / 4.0) * 100.0
                    competencyScoresMap.getOrPut(entry.competencyTitle.ifBlank { entry.competencyId }) { mutableListOf() }.add(pct)
                    classScores.getOrPut("कक्षा ${a.className}") { mutableListOf() }.add(pct)
                    subjectScores.getOrPut(normalizeSubjectCanonical(a.subjectName)) { mutableListOf() }.add(pct)
                    if (a.modeEnum.isOralFamily) oralScoresPct += pct
                }
            } else if (a.overallLevelEnum.isAssessed) {
                when {
                    a.overallLevelEnum.isAchieved -> achievedCount++
                    a.overallLevelEnum.isPartiallyAchieved -> partialCount++
                    a.overallLevelEnum.needsImprovement -> {
                        needsImprovementCount++
                        studentWeakMap.getOrPut(a.studentId) { mutableListOf() }.add(a.subjectName)
                    }
                }
                val pct = (a.overallLevelEnum.score / 4.0) * 100.0
                classScores.getOrPut("कक्षा ${a.className}") { mutableListOf() }.add(pct)
                subjectScores.getOrPut(normalizeSubjectCanonical(a.subjectName)) { mutableListOf() }.add(pct)
                if (a.modeEnum.isOralFamily) oralScoresPct += pct
            }
        }

        var writtenCompletedEntries = 0
        filteredWritten.forEach { w ->
            w.studentScores.values.forEach { sc ->
                if (sc.studentId in studentIdsSet && !sc.absent && sc.levelEnum.isAssessed) {
                    assessedStudentIds += sc.studentId
                    writtenCompletedEntries++
                    writtenScoresPct += sc.percentage
                    classScores.getOrPut("कक्षा ${w.className}") { mutableListOf() }.add(sc.percentage)
                    subjectScores.getOrPut(normalizeSubjectCanonical(w.subjectName)) { mutableListOf() }.add(sc.percentage)
                    when {
                        sc.levelEnum.isAchieved -> achievedCount++
                        sc.levelEnum.isPartiallyAchieved -> partialCount++
                        sc.levelEnum.needsImprovement -> {
                            needsImprovementCount++
                            studentWeakMap.getOrPut(sc.studentId) { mutableListOf() }.add(w.subjectName)
                        }
                    }
                }
            }
        }

        val studentById = eligibleStudents.associateBy { it.id }
        val activeRemedialByStudent = remedialPlans
            .filter { it.statusEnum != CompetencyRemedialStatus.COMPLETED && it.statusEnum != CompetencyRemedialStatus.IMPROVED }
            .groupBy { it.studentId }

        val supportHighlights = studentWeakMap.entries.mapNotNull { (sid, subjects) ->
            val stu = studentById[sid] ?: return@mapNotNull null
            StudentSupportHighlight(
                studentId = sid,
                studentName = stu.name,
                className = stu.className,
                section = stu.section,
                rollNo = stu.rollNo.ifBlank { stu.scholarNo },
                weakSubjects = subjects.distinct(),
                level1Count = subjects.size,
                activeRemedials = activeRemedialByStudent[sid]?.size ?: 0
            )
        }.sortedByDescending { it.level1Count }

        val classChart = classScores.entries
            .sortedBy { it.key.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 99 }
            .map { (cls, vals) -> ChartBarPoint(cls, vals.average(), vals.size) }

        val subjectChart = subjectScores.entries
            .sortedByDescending { it.value.average() }
            .map { (sub, vals) -> ChartBarPoint(sub, vals.average(), vals.size) }

        val competencyChart = competencyScoresMap.entries
            .sortedBy { it.value.average() }
            .take(10)
            .map { (comp, vals) -> ChartBarPoint(comp, vals.average(), vals.size) }

        // Teacher supportive completion summary (non-punitive)
        val teacherKeys = (filteredAssessments.map { it.teacherUid to it.teacherName } +
            filteredWritten.map { it.teacherUid to it.teacherName })
            .filter { it.second.isNotBlank() }
            .distinctBy { it.first.ifBlank { it.second.lowercase(Locale.ROOT) } }

        val teacherSummaries = teacherKeys.map { (tUid, tName) ->
            val tAssess = filteredAssessments.filter {
                (tUid.isNotBlank() && it.teacherUid == tUid) || it.teacherName.equals(tName, ignoreCase = true)
            }
            val tWritten = filteredWritten.filter {
                (tUid.isNotBlank() && it.teacherUid == tUid) || it.teacherName.equals(tName, ignoreCase = true)
            }
            val oralCnt = tAssess.count { it.modeEnum.isOralFamily }
            val actCnt = tAssess.count { it.modeEnum == CompetencyAssessmentMode.ACTIVITY_PRACTICAL }
            val uniqueStu = (tAssess.map { it.studentId } + tWritten.flatMap { it.studentScores.keys }).toSet().size
            val pendingRem = remedialPlans.count {
                ((tUid.isNotBlank() && it.responsibleTeacherUid == tUid) || it.responsibleTeacherName.equals(tName, ignoreCase = true)) &&
                    it.statusEnum in setOf(CompetencyRemedialStatus.PENDING, CompetencyRemedialStatus.REASSESSMENT_REQUIRED)
            }
            TeacherAssessmentStatusSummary(
                teacherUid = tUid,
                teacherName = tName,
                oralCount = oralCnt,
                writtenTestCount = tWritten.size,
                activityCount = actCnt,
                uniqueStudentsAssessed = uniqueStu,
                pendingRemedials = pendingRem,
                completionNote = if (uniqueStu > 0) "सक्रिय मूल्यांकन प्रगति पर" else "मूल्यांकन प्रारंभ होना शेष"
            )
        }.sortedByDescending { it.uniqueStudentsAssessed }

        val totalStu = eligibleStudents.size
        val assessedStu = assessedStudentIds.size.coerceAtMost(totalStu)
        val notAssessedStu = (totalStu - assessedStu).coerceAtLeast(0)

        return CompetencyDashboardSummary(
            totalStudents = totalStu,
            studentsAssessed = assessedStu,
            studentsNotYetAssessed = notAssessedStu,
            competenciesAchievedCount = achievedCount,
            competenciesPartiallyAchievedCount = partialCount,
            competenciesRequiringImprovementCount = needsImprovementCount,
            oralTestsCompleted = filteredAssessments.count { it.modeEnum.isOralFamily },
            writtenTestsCompleted = writtenCompletedEntries,
            pendingAssessmentsCount = notAssessedStu,
            studentsRequiringSpecialSupportCount = supportHighlights.size,
            classWiseAchievement = classChart,
            subjectWiseAchievement = subjectChart,
            oralAverageScorePercent = if (oralScoresPct.isEmpty()) 0.0 else oralScoresPct.average(),
            writtenAverageScorePercent = if (writtenScoresPct.isEmpty()) 0.0 else writtenScoresPct.average(),
            competencyWiseAchievement = competencyChart,
            studentsRequiringSupportList = supportHighlights,
            teacherCompletionSummaries = teacherSummaries
        )
    }

    /**
     * Builds a student's complete permanent Holistic Competency Profile & Report Card strictly from real
     * teacher-entered assessments (never fabricates strengths, weaknesses, or scores).
     */
    fun buildStudentHolisticProfile(
        student: Student,
        academicSession: String,
        assessments: List<StudentCompetencyAssessment>,
        writtenTests: List<CompetencyWrittenTest>,
        remedialPlans: List<CompetencyRemedialPlan>
    ): StudentHolisticProfile {
        val stuAssessments = assessments
            .filter { it.studentId == student.id && (academicSession == "ALL" || it.academicSession == academicSession) }
            .sortedByDescending { it.assessmentDateIso }

        val stuWrittenPairs = writtenTests
            .filter { academicSession == "ALL" || it.academicSession == academicSession }
            .mapNotNull { wt ->
                val sc = wt.studentScores[student.id] ?: return@mapNotNull null
                if (sc.absent && !sc.levelEnum.isAssessed) null else (wt to sc)
            }
            .sortedByDescending { it.first.assessmentDateIso }

        val stuRemedials = remedialPlans
            .filter { it.studentId == student.id && (academicSession == "ALL" || it.academicSession == academicSession) }
            .sortedByDescending { it.startDateIso }

        // Determine subjects relevant to this student's class (plus any assessed subjects)
        val defaultSubjectsForClass = if (student.className.trim() in listOf("1", "2", "3", "4", "5")) {
            listOf("English", "Hindi", "Mathematics", "EVS")
        } else {
            listOf("English", "Hindi", "Mathematics", "Science", "Social Science")
        }
        val observedSubjects = (stuAssessments.map { normalizeSubjectCanonical(it.subjectName) } +
            stuWrittenPairs.map { normalizeSubjectCanonical(it.first.subjectName) }).distinct()
        val allSubjects = (defaultSubjectsForClass + observedSubjects).distinct()

        val strengths = linkedSetOf<String>()
        val gaps = linkedSetOf<String>()
        val recommendations = linkedSetOf<String>()
        val comparisons = mutableListOf<ProgressComparisonEntry>()

        val subjectRows = allSubjects.map { subject ->
            val applicable = applicableDomainsForSubject(subject)
            val subAssess = stuAssessments.filter { normalizeSubjectCanonical(it.subjectName) == subject }
            val subWritten = stuWrittenPairs.filter { normalizeSubjectCanonical(it.first.subjectName) == subject }

            val domainBuckets = mutableMapOf<CompetencyDomainColumn, MutableList<CompetencyAchievementLevel>>()
            val oralLevels = mutableListOf<CompetencyAchievementLevel>()
            val writtenLevels = mutableListOf<CompetencyAchievementLevel>()

            subAssess.forEach { a ->
                if (a.modeEnum.isOralFamily && a.overallLevelEnum.isAssessed) {
                    oralLevels += a.overallLevelEnum
                }
                a.competencyScores.filter { it.levelEnum.isAssessed }.forEach { entry ->
                    domainBuckets.getOrPut(entry.domainEnum) { mutableListOf() }.add(entry.levelEnum)
                    if (entry.levelEnum.isAchieved && entry.competencyTitle.isNotBlank()) {
                        strengths += "$subject: ${entry.competencyTitle} (${entry.levelEnum.labelHi})"
                    } else if (entry.levelEnum.needsImprovement && entry.competencyTitle.isNotBlank()) {
                        gaps += "$subject: ${entry.competencyTitle} (${entry.levelEnum.labelHi})"
                    }
                }
                if (a.competencyScores.isEmpty() && a.overallLevelEnum.isAssessed) {
                    val fallbackDomain = when (a.modeEnum) {
                        CompetencyAssessmentMode.LISTENING -> CompetencyDomainColumn.LISTENING
                        CompetencyAssessmentMode.SPEAKING, CompetencyAssessmentMode.ORAL -> CompetencyDomainColumn.SPEAKING
                        CompetencyAssessmentMode.READING -> CompetencyDomainColumn.READING
                        CompetencyAssessmentMode.COMPREHENSION -> CompetencyDomainColumn.COMPREHENSION
                        CompetencyAssessmentMode.WRITING -> CompetencyDomainColumn.WRITING
                        else -> CompetencyDomainColumn.CONCEPTUAL
                    }
                    domainBuckets.getOrPut(fallbackDomain) { mutableListOf() }.add(a.overallLevelEnum)
                }
                if (a.teacherObservation.isNotBlank() && a.overallLevelEnum.isAchieved) {
                    strengths += "$subject — ${a.teacherObservation.trim()}"
                } else if (a.teacherObservation.isNotBlank() && (a.overallLevelEnum.needsImprovement || a.overallLevelEnum.isPartiallyAchieved)) {
                    gaps += "$subject — ${a.teacherObservation.trim()}"
                }
                a.recommendations.filter { it.isNotBlank() }.forEach { recommendations += it.trim() }
            }

            subWritten.forEach { (wt, sc) ->
                if (sc.levelEnum.isAssessed) {
                    writtenLevels += sc.levelEnum
                    // Attribute question-wise performance to linked competency domain if mapped
                    val mappedDomains = wt.questions.map { CompetencyDomainColumn.fromNameOrDefault(it.domainColumn) }.distinct()
                    if (mappedDomains.isEmpty()) {
                        domainBuckets.getOrPut(CompetencyDomainColumn.WRITING) { mutableListOf() }.add(sc.levelEnum)
                    } else {
                        mappedDomains.forEach { d ->
                            domainBuckets.getOrPut(d) { mutableListOf() }.add(sc.levelEnum)
                        }
                    }
                    if (sc.levelEnum.needsImprovement) {
                        gaps += "$subject (${wt.testName}): ${String.format(Locale.US, "%.1f", sc.percentage)}% — ${sc.levelEnum.labelHi}"
                    } else if (sc.levelEnum.isAchieved) {
                        strengths += "$subject (${wt.testName}): ${String.format(Locale.US, "%.1f", sc.percentage)}% — ${sc.levelEnum.labelHi}"
                    }
                }
            }

            // Progress Comparison across chronological assessments for this subject
            val chronologicalPoints = (subAssess.map { Triple(it.assessmentDateIso, it.assessmentPeriod.ifBlank { it.assessmentDateIso }, it.overallLevelEnum) } +
                subWritten.map { Triple(it.first.assessmentDateIso, it.first.testName.ifBlank { it.first.assessmentDateIso }, it.second.levelEnum) })
                .filter { it.third.isAssessed }
                .sortedBy { it.first }
            if (chronologicalPoints.size >= 2) {
                val prev = chronologicalPoints[chronologicalPoints.size - 2]
                val curr = chronologicalPoints.last()
                val trend = when {
                    curr.third.score > prev.third.score -> ProgressTrend.IMPROVED
                    curr.third.score < prev.third.score -> ProgressTrend.DECLINE
                    else -> ProgressTrend.NO_CHANGE
                }
                comparisons += ProgressComparisonEntry(
                    subjectName = subject,
                    previousPeriod = prev.second,
                    previousLevel = prev.third,
                    currentPeriod = curr.second,
                    currentLevel = curr.third,
                    trend = trend
                )
            }

            val domainLevels = CompetencyDomainColumn.entries.associateWith { col ->
                if (col !in applicable) {
                    null // Rendered strictly as N/A
                } else {
                    deriveOverallLevelFromRubrics(domainBuckets[col].orEmpty())
                }
            }

            val allMeasuredLevels = domainLevels.values.filterNotNull().filter { it.isAssessed } +
                oralLevels + writtenLevels
            val overall = deriveOverallLevelFromRubrics(allMeasuredLevels)
            val latestDate = (subAssess.map { it.assessmentDateIso } + subWritten.map { it.first.assessmentDateIso })
                .filter { it.isNotBlank() }
                .maxOrNull()
                .orEmpty()

            SubjectReportCardRow(
                subjectName = subject,
                domainLevels = domainLevels,
                overallLevel = overall,
                oralLevel = deriveOverallLevelFromRubrics(oralLevels),
                writtenLevel = deriveOverallLevelFromRubrics(writtenLevels),
                latestDateIso = latestDate,
                assessmentCount = subAssess.size + subWritten.size
            )
        }

        stuRemedials.forEach { rem ->
            if (rem.remedialStrategy.isNotBlank()) {
                recommendations += "${rem.subjectName}: ${rem.remedialStrategy}"
            }
            if (rem.identifiedLearningGap.isNotBlank() && rem.statusEnum != CompetencyRemedialStatus.IMPROVED) {
                gaps += "${rem.subjectName}: ${rem.identifiedLearningGap}"
            }
        }

        val overallStudentLevel = deriveOverallLevelFromRubrics(subjectRows.map { it.overallLevel })

        return StudentHolisticProfile(
            student = student,
            academicSession = academicSession,
            subjectRows = subjectRows,
            totalAssessments = stuAssessments.size + stuWrittenPairs.size,
            oralAssessmentsCount = stuAssessments.count { it.modeEnum.isOralFamily },
            writtenTestsCount = stuWrittenPairs.size,
            activityAssessmentsCount = stuAssessments.count { it.modeEnum == CompetencyAssessmentMode.ACTIVITY_PRACTICAL },
            strengths = strengths.take(8),
            areasRequiringImprovement = gaps.take(8),
            teacherRecommendations = recommendations.take(8),
            progressComparisons = comparisons,
            historyRecords = stuAssessments,
            writtenTestEntries = stuWrittenPairs,
            remedialPlans = stuRemedials,
            overallAchievementLevel = overallStudentLevel
        )
    }

    fun buildClassSubjectAnalysis(
        students: List<Student>,
        assessments: List<StudentCompetencyAssessment>,
        writtenTests: List<CompetencyWrittenTest>,
        className: String,
        section: String,
        subjectName: String,
        academicSession: String
    ): ClassSubjectAnalysisReport {
        val canonicalSub = normalizeSubjectCanonical(subjectName)
        val scopedStudents = students.filter {
            it.className.trim().equals(className.trim(), ignoreCase = true) &&
                (section == "ALL" || it.section.trim().equals(section.trim(), ignoreCase = true))
        }
        val scopedIds = scopedStudents.map { it.id }.toSet()

        val subAssess = assessments.filter {
            it.studentId in scopedIds &&
                normalizeSubjectCanonical(it.subjectName) == canonicalSub &&
                (academicSession == "ALL" || it.academicSession == academicSession)
        }
        val subWritten = writtenTests.filter {
            it.className.trim().equals(className.trim(), ignoreCase = true) &&
                (section == "ALL" || it.section.trim().equals(section.trim(), ignoreCase = true)) &&
                normalizeSubjectCanonical(it.subjectName) == canonicalSub &&
                (academicSession == "ALL" || it.academicSession == academicSession)
        }

        val assessedIds = mutableSetOf<String>()
        val pctValues = mutableListOf<Double>()
        val compMap = mutableMapOf<String, MutableList<Double>>()
        val supportMap = mutableMapOf<String, Int>()
        val byStudentChrono = mutableMapOf<String, MutableList<Pair<String, Int>>>()

        subAssess.forEach { a ->
            if (a.overallLevelEnum.isAssessed) {
                assessedIds += a.studentId
                val pct = (a.overallLevelEnum.score / 4.0) * 100.0
                pctValues += pct
                byStudentChrono.getOrPut(a.studentId) { mutableListOf() }.add(a.assessmentDateIso to a.overallLevelEnum.score)
                if (a.overallLevelEnum.needsImprovement) {
                    supportMap[a.studentId] = (supportMap[a.studentId] ?: 0) + 1
                }
            }
            a.competencyScores.filter { it.levelEnum.isAssessed }.forEach { c ->
                val pct = (c.levelEnum.score / 4.0) * 100.0
                compMap.getOrPut(c.competencyTitle.ifBlank { c.competencyId }) { mutableListOf() }.add(pct)
            }
        }

        var writtenCompleted = 0
        subWritten.forEach { wt ->
            wt.studentScores.values.forEach { sc ->
                if (sc.studentId in scopedIds && !sc.absent && sc.levelEnum.isAssessed) {
                    assessedIds += sc.studentId
                    writtenCompleted++
                    pctValues += sc.percentage
                    byStudentChrono.getOrPut(sc.studentId) { mutableListOf() }.add(wt.assessmentDateIso to sc.levelEnum.score)
                    if (sc.levelEnum.needsImprovement) {
                        supportMap[sc.studentId] = (supportMap[sc.studentId] ?: 0) + 1
                    }
                }
            }
        }

        val stuById = scopedStudents.associateBy { it.id }
        val improvingStudents = byStudentChrono.entries.mapNotNull { (sid, pts) ->
            val sorted = pts.sortedBy { it.first }
            if (sorted.size >= 2 && sorted.last().second > sorted[sorted.size - 2].second) {
                stuById[sid]?.name
            } else null
        }

        val supportList = supportMap.entries.mapNotNull { (sid, cnt) ->
            val stu = stuById[sid] ?: return@mapNotNull null
            StudentSupportHighlight(
                studentId = sid,
                studentName = stu.name,
                className = stu.className,
                section = stu.section,
                rollNo = stu.rollNo.ifBlank { stu.scholarNo },
                weakSubjects = listOf(canonicalSub),
                level1Count = cnt,
                activeRemedials = 0
            )
        }.sortedByDescending { it.level1Count }

        val lowestComps = compMap.entries
            .map { (name, list) -> ChartBarPoint(name, list.average(), list.size) }
            .sortedBy { it.valuePercent }
            .take(8)

        return ClassSubjectAnalysisReport(
            className = className,
            section = section,
            subjectName = canonicalSub,
            totalStudents = scopedStudents.size,
            studentsAssessed = assessedIds.size,
            studentsNotAssessed = (scopedStudents.size - assessedIds.size).coerceAtLeast(0),
            oralCompletionCount = subAssess.count { it.modeEnum.isOralFamily },
            writtenCompletionCount = writtenCompleted,
            subjectAveragePercent = if (pctValues.isEmpty()) 0.0 else pctValues.average(),
            lowestCompetencies = lowestComps,
            studentsRequiringSupport = supportList,
            studentsShowingImprovement = improvingStudents
        )
    }

    fun filterMasterForClassAndSubject(
        masterItems: List<CompetencyMasterItem>,
        className: String,
        subjectName: String
    ): List<CompetencyMasterItem> {
        val canonicalSub = normalizeSubjectCanonical(subjectName)
        return masterItems
            .filter { item ->
                item.active &&
                    normalizeSubjectCanonical(item.subjectName) == canonicalSub &&
                    (className == "ALL" || item.classRange.isEmpty() || className.trim() in item.classRange)
            }
            .sortedBy { it.sortOrder }
    }
}
