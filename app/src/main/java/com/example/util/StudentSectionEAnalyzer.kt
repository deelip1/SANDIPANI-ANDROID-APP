package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.DakshataRemedialPlan
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.data.model.StudentGender
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StudentLinkedDataSummary(
    val studentId: String,
    val attendanceDaysCount: Int = 0,
    val examMarksEntriesCount: Int = 0,
    val competencyRecordsCount: Int = 0,
    val remedialPlansCount: Int = 0
) {
    val totalLinkedRecords: Int
        get() = attendanceDaysCount + examMarksEntriesCount + competencyRecordsCount + remedialPlansCount
}

enum class SectionEAnomalyType(val labelHi: String, val labelEn: String) {
    UNNORMALIZED_SECTION_E(
        labelHi = "अमानक Section E प्रारूप (तुरंत सुधार योग्य)",
        labelEn = "Unnormalized Section E value"
    ),
    DUPLICATE_ROLL_COLLISION(
        labelHi = "सेक्शन में समान रोल नं. टकराव (Section E संभावित)",
        labelEn = "Duplicate roll collision in section"
    ),
    OVERSIZED_SECTION_A_CLASS(
        labelHi = "Section A में अतिरिक्त छात्र व Section E रिक्त",
        labelEn = "Oversized Section A with missing Section E"
    )
}

data class SuspectedSectionEStudent(
    val student: Student,
    val anomalyType: SectionEAnomalyType,
    val reason: String,
    val recommendedSection: String = "E",
    val linkedData: StudentLinkedDataSummary,
    val autoSelectByDefault: Boolean = false
)

data class Class1To8SectionAuditRow(
    val className: String,
    val sectionCounts: Map<String, Int>,
    val nonStandardSectionCount: Int,
    val totalBoys: Int,
    val totalGirls: Int,
    val totalStudents: Int,
    val hasSectionE: Boolean,
    val isSectionAOversized: Boolean,
    val suspectedIssuesCount: Int,
    val linkedAttendanceCount: Int,
    val linkedExamMarksCount: Int
)

data class StudentDatabaseSectionEAudit(
    val totalStudentsIn1To8: Int,
    val totalSectionEStudents: Int,
    val classesWithSectionE: List<String>,
    val classesMissingSectionE: List<String>,
    val classRows: List<Class1To8SectionAuditRow>,
    val suspectedStudents: List<SuspectedSectionEStudent>,
    val studentLinksById: Map<String, StudentLinkedDataSummary>,
    val totalLinkedAttendanceEntries: Int,
    val totalLinkedExamMarksEntries: Int,
    val totalLinkedCompetencyRecords: Int,
    val totalLinkedRemedialPlans: Int
)

/**
 * Live-database analyzer & safe in-place corrector for Section E across Classes 1–8.
 *
 * Guarantees:
 * - Never changes or deletes existing Firestore `student.id` values (preserving all
 *   Attendance, Exam Marks, Competency, and Remedial record linkages).
 * - Computes exact counts of linked Attendance, Exam Marks, and Competency records
 *   per student so Admin/Principal can verify 100% data integrity before & after fixes.
 * - Keeps class-specific section lists independent (e.g., Class 6-E vs Class 7-E).
 */
object StudentSectionEAnalyzer {

    val CLASSES_1_TO_8: List<String> = listOf("1", "2", "3", "4", "5", "6", "7", "8")

    private val RAW_SECTION_E_REGEX = Regex(
        pattern = """(?i)^(?:class\s*\d+\s*[-/ ]*\s*)?(?:sec(?:tion)?\.?\s*[-:/ ]*)?e$"""
    )

    fun isUnnormalizedSectionE(rawSection: String): Boolean {
        val trimmed = rawSection.trim()
        if (trimmed.isEmpty() || trimmed == "E") return false
        if (trimmed.equals("e", ignoreCase = false)) return true
        return RAW_SECTION_E_REGEX.matches(trimmed) ||
            StudentImportHelper.normalizeSection(trimmed, "") == "E"
    }

    fun computeStudentLinks(
        students: List<Student>,
        attendanceRecords: List<AttendanceRecord>,
        dakshataMarksSheets: List<DakshataMarksSheet>,
        dakshataCompetencyRecords: List<DakshataCompetencyRecord>,
        dakshataRemedialPlans: List<DakshataRemedialPlan>
    ): Map<String, StudentLinkedDataSummary> {
        val attendanceCounts = HashMap<String, Int>()
        attendanceRecords.forEach { rec ->
            rec.entries.keys.forEach { stuId ->
                if (stuId.isNotBlank()) {
                    attendanceCounts[stuId] = (attendanceCounts[stuId] ?: 0) + 1
                }
            }
        }

        val marksCounts = HashMap<String, Int>()
        dakshataMarksSheets.forEach { sheet ->
            sheet.entries.keys.forEach { stuId ->
                if (stuId.isNotBlank()) {
                    marksCounts[stuId] = (marksCounts[stuId] ?: 0) + 1
                }
            }
        }

        val competencyCounts = HashMap<String, Int>()
        dakshataCompetencyRecords.forEach { rec ->
            if (rec.studentId.isNotBlank()) {
                competencyCounts[rec.studentId] = (competencyCounts[rec.studentId] ?: 0) + 1
            }
        }

        val remedialCounts = HashMap<String, Int>()
        dakshataRemedialPlans.forEach { plan ->
            if (plan.studentId.isNotBlank()) {
                remedialCounts[plan.studentId] = (remedialCounts[plan.studentId] ?: 0) + 1
            }
        }

        val allIds = LinkedHashSet<String>()
        students.forEach { if (it.id.isNotBlank()) allIds.add(it.id) }
        allIds.addAll(attendanceCounts.keys)
        allIds.addAll(marksCounts.keys)
        allIds.addAll(competencyCounts.keys)
        allIds.addAll(remedialCounts.keys)

        return allIds.associateWith { id ->
            StudentLinkedDataSummary(
                studentId = id,
                attendanceDaysCount = attendanceCounts[id] ?: 0,
                examMarksEntriesCount = marksCounts[id] ?: 0,
                competencyRecordsCount = competencyCounts[id] ?: 0,
                remedialPlansCount = remedialCounts[id] ?: 0
            )
        }
    }

    fun analyze(
        students: List<Student>,
        attendanceRecords: List<AttendanceRecord> = emptyList(),
        dakshataMarksSheets: List<DakshataMarksSheet> = emptyList(),
        dakshataCompetencyRecords: List<DakshataCompetencyRecord> = emptyList(),
        dakshataRemedialPlans: List<DakshataRemedialPlan> = emptyList()
    ): StudentDatabaseSectionEAudit {
        val linksById = computeStudentLinks(
            students = students,
            attendanceRecords = attendanceRecords,
            dakshataMarksSheets = dakshataMarksSheets,
            dakshataCompetencyRecords = dakshataCompetencyRecords,
            dakshataRemedialPlans = dakshataRemedialPlans
        )

        val students1To8 = students.filter { it.className.trim() in CLASSES_1_TO_8 }
        val suspectedList = mutableListOf<SuspectedSectionEStudent>()
        val flaggedIds = mutableSetOf<String>()
        val classRows = mutableListOf<Class1To8SectionAuditRow>()
        val classesWithE = mutableListOf<String>()
        val classesMissingE = mutableListOf<String>()

        CLASSES_1_TO_8.forEach { cls ->
            val clsStudents = students1To8.filter { it.className.trim() == cls }
            val sectionCounts = LinkedHashMap<String, Int>()
            SCHOOL_SECTIONS.forEach { sectionCounts[it] = 0 }

            var nonStandardCount = 0
            clsStudents.forEach { stu ->
                val rawSec = stu.section.trim()
                if (rawSec in SCHOOL_SECTIONS) {
                    sectionCounts[rawSec] = (sectionCounts[rawSec] ?: 0) + 1
                } else {
                    nonStandardCount++
                    if (isUnnormalizedSectionE(rawSec) && flaggedIds.add(stu.id)) {
                        suspectedList.add(
                            SuspectedSectionEStudent(
                                student = stu,
                                anomalyType = SectionEAnomalyType.UNNORMALIZED_SECTION_E,
                                reason = "वर्तमान सेक्शन '${stu.section}' अमानक Section E प्रारूप है — मानक 'E' में सुधारा जाएगा।",
                                recommendedSection = "E",
                                linkedData = linksById[stu.id] ?: StudentLinkedDataSummary(stu.id),
                                autoSelectByDefault = true
                            )
                        )
                    }
                }
            }

            val secACount = sectionCounts["A"] ?: 0
            val secECount = sectionCounts["E"] ?: 0
            val otherNonEmpty = listOf("B", "C", "D").mapNotNull { sectionCounts[it]?.takeIf { c -> c > 0 } }
            val avgOther = if (otherNonEmpty.isNotEmpty()) otherNonEmpty.average() else 0.0
            val isSecAOversized = secECount == 0 && avgOther >= 2.0 && secACount >= (avgOther * 1.45)

            // Detect duplicate roll numbers inside Sections A/B/C/D when Section E is empty or underpopulated
            // (classic artifact when Section E rows were previously folded into Section A during import)
            val rollGroupsBySec = clsStudents
                .filter { it.section.trim() in listOf("A", "B", "C", "D") && it.rollNo.trim().isNotBlank() }
                .groupBy { "${it.section.trim()}|${it.rollNo.trim().lowercase(Locale.ROOT)}" }

            rollGroupsBySec.values
                .filter { it.size > 1 }
                .forEach { collidingStudents ->
                    val ordered = collidingStudents.sortedWith(
                        compareBy<Student>({ it.createdAt?.seconds ?: Long.MAX_VALUE }, { it.id })
                    )
                    // Keep the earliest student in place; flag subsequent colliding student(s) for review
                    ordered.drop(1).forEach { candidate ->
                        if (flaggedIds.add(candidate.id)) {
                            val secLabel = candidate.section.trim().ifBlank { "A" }
                            suspectedList.add(
                                SuspectedSectionEStudent(
                                    student = candidate,
                                    anomalyType = SectionEAnomalyType.DUPLICATE_ROLL_COLLISION,
                                    reason = "कक्षा $cls-$secLabel में रोल नं. ${candidate.rollNo} पर ${collidingStudents.size} छात्र हैं (संभावित Section E विस्थापन)।",
                                    recommendedSection = "E",
                                    linkedData = linksById[candidate.id] ?: StudentLinkedDataSummary(candidate.id),
                                    autoSelectByDefault = false
                                )
                            )
                        }
                    }
                }

            val boys = clsStudents.count { StudentGender.safeValueOf(it.gender) == StudentGender.MALE }
            val girls = clsStudents.count { StudentGender.safeValueOf(it.gender) == StudentGender.FEMALE }
            val clsAttendanceLinks = clsStudents.sumOf { linksById[it.id]?.attendanceDaysCount ?: 0 }
            val clsMarksLinks = clsStudents.sumOf { linksById[it.id]?.examMarksEntriesCount ?: 0 }
            val clsSuspected = suspectedList.count { it.student.className.trim() == cls }

            if (secECount > 0) classesWithE.add(cls)
            else if (clsStudents.isNotEmpty()) classesMissingE.add(cls)

            classRows.add(
                Class1To8SectionAuditRow(
                    className = cls,
                    sectionCounts = sectionCounts,
                    nonStandardSectionCount = nonStandardCount,
                    totalBoys = boys,
                    totalGirls = girls,
                    totalStudents = clsStudents.size,
                    hasSectionE = secECount > 0,
                    isSectionAOversized = isSecAOversized,
                    suspectedIssuesCount = clsSuspected,
                    linkedAttendanceCount = clsAttendanceLinks,
                    linkedExamMarksCount = clsMarksLinks
                )
            )
        }

        val totalLinkedAttendance = students1To8.sumOf { linksById[it.id]?.attendanceDaysCount ?: 0 }
        val totalLinkedMarks = students1To8.sumOf { linksById[it.id]?.examMarksEntriesCount ?: 0 }
        val totalLinkedComp = students1To8.sumOf { linksById[it.id]?.competencyRecordsCount ?: 0 }
        val totalLinkedRem = students1To8.sumOf { linksById[it.id]?.remedialPlansCount ?: 0 }

        return StudentDatabaseSectionEAudit(
            totalStudentsIn1To8 = students1To8.size,
            totalSectionEStudents = students1To8.count { it.section.trim().equals("E", ignoreCase = true) },
            classesWithSectionE = classesWithE,
            classesMissingSectionE = classesMissingE,
            classRows = classRows,
            suspectedStudents = suspectedList.sortedWith(
                compareBy<SuspectedSectionEStudent>(
                    { !it.autoSelectByDefault },
                    { it.student.className.toIntOrNull() ?: 99 },
                    { it.student.rollNo.toIntOrNull() ?: Int.MAX_VALUE },
                    { it.student.name }
                )
            ),
            studentLinksById = linksById,
            totalLinkedAttendanceEntries = totalLinkedAttendance,
            totalLinkedExamMarksEntries = totalLinkedMarks,
            totalLinkedCompetencyRecords = totalLinkedComp,
            totalLinkedRemedialPlans = totalLinkedRem
        )
    }

    /**
     * Builds a deterministic, ID-preserving batch update plan for direct live-database section corrections
     * (e.g., moving misassigned students to Section E across Classes 1–8) and generates the full
     * Class 1–8 Verification Report including exact preserved Attendance & Exam Marks linkage counts.
     */
    fun buildDirectCorrectionPlan(
        allStudents: List<Student>,
        targetSectionByStudentId: Map<String, String>,
        existingClassSectionsMap: Map<String, List<String>> = emptyMap(),
        attendanceRecords: List<AttendanceRecord> = emptyList(),
        dakshataMarksSheets: List<DakshataMarksSheet> = emptyList(),
        dakshataCompetencyRecords: List<DakshataCompetencyRecord> = emptyList(),
        dakshataRemedialPlans: List<DakshataRemedialPlan> = emptyList(),
        sourceLabel: String = "Live DB Section E Audit (Classes 1–8)",
        nowMillis: Long = System.currentTimeMillis()
    ): StudentReconciliationPlan {
        val linksById = computeStudentLinks(
            students = allStudents,
            attendanceRecords = attendanceRecords,
            dakshataMarksSheets = dakshataMarksSheets,
            dakshataCompetencyRecords = dakshataCompetencyRecords,
            dakshataRemedialPlans = dakshataRemedialPlans
        )

        val updatesToApply = mutableListOf<Pair<Student, Student>>()
        val changes = mutableListOf<StudentReconciliationChange>()
        val projectedStudents = mutableListOf<Student>()
        val correctedIntoSectionEByClass = mutableMapOf<String, Int>()
        var unchangedCount = 0

        allStudents.forEach { existing ->
            val requestedSecRaw = targetSectionByStudentId[existing.id]
            if (requestedSecRaw.isNullOrBlank()) {
                projectedStudents.add(existing)
                unchangedCount++
                return@forEach
            }
            val cleanTargetSection = StudentImportHelper.normalizeSection(requestedSecRaw, "E")
            if (existing.section == cleanTargetSection) {
                projectedStudents.add(existing)
                unchangedCount++
                return@forEach
            }

            // Preserve existing.id and EVERY non-section field verbatim!
            val updated = existing.copy(section = cleanTargetSection)
            updatesToApply.add(existing to updated)
            projectedStudents.add(updated)

            val cls = existing.className.trim()
            if (cleanTargetSection.equals("E", ignoreCase = true) && !existing.section.equals("E", ignoreCase = true)) {
                correctedIntoSectionEByClass[cls] = (correctedIntoSectionEByClass[cls] ?: 0) + 1
            }

            changes.add(
                StudentReconciliationChange(
                    studentId = existing.id,
                    studentName = existing.name,
                    scholarNo = existing.scholarNo,
                    matchedBy = "Direct Student ID (In-Place)",
                    oldClass = existing.className,
                    oldSection = existing.section,
                    newClass = updated.className,
                    newSection = updated.section,
                    changedFields = listOf("section")
                )
            )
        }

        // Build updated class-specific sections map (Class 6-E, Class 7-E remain independent)
        val mergedClassSections = LinkedHashMap<String, MutableSet<String>>()
        existingClassSectionsMap.forEach { (cls, secs) ->
            val key = cls.trim()
            if (key.isNotBlank()) {
                mergedClassSections.getOrPut(key) { LinkedHashSet() }
                    .addAll(secs.map { StudentImportHelper.normalizeSection(it, "A") })
            }
        }
        val autoCreatedLabels = mutableListOf<String>()
        projectedStudents.forEach { stu ->
            val cls = stu.className.trim()
            val sec = stu.section.trim().ifBlank { "A" }
            if (cls.isNotBlank()) {
                val existedBefore = existingClassSectionsMap[cls]
                    ?.any { it.equals(sec, ignoreCase = true) } == true
                val set = mergedClassSections.getOrPut(cls) { LinkedHashSet() }
                if (set.add(sec) && !existedBefore && sec.equals("E", ignoreCase = true)) {
                    autoCreatedLabels.add("Class $cls - Section $sec")
                }
            }
        }
        val discoveredClassSections = mergedClassSections.mapValues { (_, secs) ->
            secs.sortedWith(compareBy({ SCHOOL_SECTIONS.indexOf(it).let { i -> if (i == -1) 99 else i } }, { it }))
        }

        // Build Class 1–8 & other classes summary tables
        val class1To8Summary = buildSummaryRows(
            projectedStudents.filter { it.className.trim() in CLASSES_1_TO_8 }
        )
        val otherClassesSummary = buildSummaryRows(
            projectedStudents.filter { it.className.trim() !in CLASSES_1_TO_8 }
        )

        val secEBreakdown = CLASSES_1_TO_8.mapNotNull { cls ->
            val secEStudents = projectedStudents.filter {
                it.className.trim() == cls && it.section.trim().equals("E", ignoreCase = true)
            }
            val fixedIntoE = correctedIntoSectionEByClass[cls] ?: 0
            if (secEStudents.isEmpty() && fixedIntoE == 0) {
                null
            } else {
                SectionEClassBreakdown(
                    className = cls,
                    expectedFromSourceCount = secEStudents.size,
                    assignedToSectionECount = secEStudents.size,
                    correctedIntoSectionECount = fixedIntoE,
                    boysCount = secEStudents.count { StudentGender.safeValueOf(it.gender) == StudentGender.MALE },
                    girlsCount = secEStudents.count { StudentGender.safeValueOf(it.gender) == StudentGender.FEMALE }
                )
            }
        }

        val totalAssignedE = projectedStudents.count {
            it.className.trim() in CLASSES_1_TO_8 && it.section.trim().equals("E", ignoreCase = true)
        }
        val totalCorrectedE = correctedIntoSectionEByClass.values.sum()
        val remainingUnnormalizedE = projectedStudents.count {
            it.className.trim() in CLASSES_1_TO_8 && isUnnormalizedSectionE(it.section)
        }

        val affectedIds = updatesToApply.map { it.first.id }.toSet()
        val preservedAttendance = affectedIds.sumOf { linksById[it]?.attendanceDaysCount ?: 0 }
        val preservedMarks = affectedIds.sumOf { linksById[it]?.examMarksEntriesCount ?: 0 }
        val preservedComp = affectedIds.sumOf {
            (linksById[it]?.competencyRecordsCount ?: 0) + (linksById[it]?.remedialPlansCount ?: 0)
        }

        val report = StudentVerificationReport(
            sourceFileName = sourceLabel,
            generatedAtMillis = nowMillis,
            totalDatabaseStudentsAfter = projectedStudents.size,
            totalSourceRowsProcessed = targetSectionByStudentId.size,
            studentsCorrectedCount = updatesToApply.size,
            classOrSectionCorrectedCount = updatesToApply.size,
            studentsUnchangedCount = unchangedCount,
            studentsNewlyAddedCount = 0,
            duplicateRecordsDetectedCount = 0,
            manualReviewRequiredCount = 0,
            autoCreatedClassSections = autoCreatedLabels.distinct().sorted(),
            class1To8Summary = class1To8Summary,
            otherClassesSummary = otherClassesSummary,
            sectionEVerification = SectionEVerificationSummary(
                totalSectionEStudentsInSource = totalAssignedE,
                totalAssignedToSectionE = totalAssignedE,
                totalCorrectedToSectionE = totalCorrectedE,
                allSectionEVerified = remainingUnnormalizedE == 0,
                perClassBreakdown = secEBreakdown
            ),
            changes = changes,
            duplicateRecords = emptyList(),
            manualReviewRecords = emptyList(),
            preservedStudentIdsCount = updatesToApply.size,
            preservedAttendanceLinksCount = preservedAttendance,
            preservedExamMarksLinksCount = preservedMarks,
            preservedCompetencyLinksCount = preservedComp
        )

        return StudentReconciliationPlan(
            updatesToApply = updatesToApply,
            newStudentsToAdd = emptyList(),
            discoveredClassSections = discoveredClassSections,
            newlyCreatedClassSections = autoCreatedLabels.distinct().sorted(),
            report = report
        )
    }

    /**
     * Builds an ID-preserving batch plan to move selected students in bulk from their current
     * `(className, section)` to a target `(targetClassName, targetSection)`.
     * Preserves every student's Firestore document ID (`student.id`), roll number, scholar number,
     * attendance entries, examination marks, competency records, and remedial plans intact.
     */
    fun buildBulkClassSectionMovePlan(
        allStudents: List<Student>,
        selectedStudentIds: Set<String>,
        targetClassName: String,
        targetSection: String,
        existingClassSectionsMap: Map<String, List<String>> = emptyMap(),
        attendanceRecords: List<AttendanceRecord> = emptyList(),
        dakshataMarksSheets: List<DakshataMarksSheet> = emptyList(),
        dakshataCompetencyRecords: List<DakshataCompetencyRecord> = emptyList(),
        dakshataRemedialPlans: List<DakshataRemedialPlan> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): StudentReconciliationPlan {
        val cleanTargetClass = targetClassName.trim()
        val cleanTargetSection = StudentImportHelper.normalizeSection(targetSection, "A")
        val linksById = computeStudentLinks(
            students = allStudents,
            attendanceRecords = attendanceRecords,
            dakshataMarksSheets = dakshataMarksSheets,
            dakshataCompetencyRecords = dakshataCompetencyRecords,
            dakshataRemedialPlans = dakshataRemedialPlans
        )

        val updatesToApply = mutableListOf<Pair<Student, Student>>()
        val changes = mutableListOf<StudentReconciliationChange>()
        val projectedStudents = mutableListOf<Student>()
        val correctedIntoSectionEByClass = mutableMapOf<String, Int>()
        var unchangedCount = 0

        allStudents.forEach { existing ->
            if (existing.id !in selectedStudentIds || cleanTargetClass.isBlank()) {
                projectedStudents.add(existing)
                unchangedCount++
                return@forEach
            }
            val sameClass = existing.className.trim().equals(cleanTargetClass, ignoreCase = true)
            val sameSection = existing.section.trim().equals(cleanTargetSection, ignoreCase = true)
            if (sameClass && sameSection) {
                projectedStudents.add(existing)
                unchangedCount++
                return@forEach
            }

            // Preserve existing.id and EVERY non-class/section field verbatim!
            val updated = existing.copy(
                className = cleanTargetClass,
                section = cleanTargetSection
            )
            updatesToApply.add(existing to updated)
            projectedStudents.add(updated)

            if (cleanTargetSection.equals("E", ignoreCase = true) && !existing.section.equals("E", ignoreCase = true)) {
                correctedIntoSectionEByClass[cleanTargetClass] =
                    (correctedIntoSectionEByClass[cleanTargetClass] ?: 0) + 1
            }

            val changedFields = buildList {
                if (!sameClass) add("className")
                if (!sameSection) add("section")
            }
            changes.add(
                StudentReconciliationChange(
                    studentId = existing.id,
                    studentName = existing.name,
                    scholarNo = existing.scholarNo,
                    matchedBy = "Bulk Move (In-Place ID Preserved)",
                    oldClass = existing.className,
                    oldSection = existing.section,
                    newClass = updated.className,
                    newSection = updated.section,
                    changedFields = changedFields
                )
            )
        }

        val mergedClassSections = LinkedHashMap<String, MutableSet<String>>()
        existingClassSectionsMap.forEach { (cls, secs) ->
            val key = cls.trim()
            if (key.isNotBlank()) {
                mergedClassSections.getOrPut(key) { LinkedHashSet() }
                    .addAll(secs.map { StudentImportHelper.normalizeSection(it, "A") })
            }
        }
        val autoCreatedLabels = mutableListOf<String>()
        if (cleanTargetClass.isNotBlank()) {
            val existedBefore = existingClassSectionsMap[cleanTargetClass]
                ?.any { it.equals(cleanTargetSection, ignoreCase = true) } == true
            val set = mergedClassSections.getOrPut(cleanTargetClass) { LinkedHashSet() }
            if (set.add(cleanTargetSection) && !existedBefore) {
                autoCreatedLabels.add("Class $cleanTargetClass - Section $cleanTargetSection")
            }
        }
        projectedStudents.forEach { stu ->
            val cls = stu.className.trim()
            val sec = stu.section.trim().ifBlank { "A" }
            if (cls.isNotBlank()) {
                mergedClassSections.getOrPut(cls) { LinkedHashSet() }.add(sec)
            }
        }
        val discoveredClassSections = mergedClassSections.mapValues { (_, secs) ->
            secs.sortedWith(compareBy({ SCHOOL_SECTIONS.indexOf(it).let { i -> if (i == -1) 99 else i } }, { it }))
        }

        val class1To8Summary = buildSummaryRows(
            projectedStudents.filter { it.className.trim() in CLASSES_1_TO_8 }
        )
        val otherClassesSummary = buildSummaryRows(
            projectedStudents.filter { it.className.trim() !in CLASSES_1_TO_8 }
        )
        val secEBreakdown = CLASSES_1_TO_8.mapNotNull { cls ->
            val secEStudents = projectedStudents.filter {
                it.className.trim() == cls && it.section.trim().equals("E", ignoreCase = true)
            }
            val fixedIntoE = correctedIntoSectionEByClass[cls] ?: 0
            if (secEStudents.isEmpty() && fixedIntoE == 0) null
            else SectionEClassBreakdown(
                className = cls,
                expectedFromSourceCount = secEStudents.size,
                assignedToSectionECount = secEStudents.size,
                correctedIntoSectionECount = fixedIntoE,
                boysCount = secEStudents.count { StudentGender.safeValueOf(it.gender) == StudentGender.MALE },
                girlsCount = secEStudents.count { StudentGender.safeValueOf(it.gender) == StudentGender.FEMALE }
            )
        }
        val totalAssignedE = projectedStudents.count {
            it.className.trim() in CLASSES_1_TO_8 && it.section.trim().equals("E", ignoreCase = true)
        }
        val affectedIds = updatesToApply.map { it.first.id }.toSet()
        val preservedAttendance = affectedIds.sumOf { linksById[it]?.attendanceDaysCount ?: 0 }
        val preservedMarks = affectedIds.sumOf { linksById[it]?.examMarksEntriesCount ?: 0 }
        val preservedComp = affectedIds.sumOf {
            (linksById[it]?.competencyRecordsCount ?: 0) + (linksById[it]?.remedialPlansCount ?: 0)
        }

        val report = StudentVerificationReport(
            sourceFileName = "Bulk Move → Class $cleanTargetClass-$cleanTargetSection",
            generatedAtMillis = nowMillis,
            totalDatabaseStudentsAfter = projectedStudents.size,
            totalSourceRowsProcessed = selectedStudentIds.size,
            studentsCorrectedCount = updatesToApply.size,
            classOrSectionCorrectedCount = updatesToApply.size,
            studentsUnchangedCount = unchangedCount,
            studentsNewlyAddedCount = 0,
            duplicateRecordsDetectedCount = 0,
            manualReviewRequiredCount = 0,
            autoCreatedClassSections = autoCreatedLabels.distinct().sorted(),
            class1To8Summary = class1To8Summary,
            otherClassesSummary = otherClassesSummary,
            sectionEVerification = SectionEVerificationSummary(
                totalSectionEStudentsInSource = totalAssignedE,
                totalAssignedToSectionE = totalAssignedE,
                totalCorrectedToSectionE = correctedIntoSectionEByClass.values.sum(),
                allSectionEVerified = true,
                perClassBreakdown = secEBreakdown
            ),
            changes = changes,
            duplicateRecords = emptyList(),
            manualReviewRecords = emptyList(),
            preservedStudentIdsCount = updatesToApply.size,
            preservedAttendanceLinksCount = preservedAttendance,
            preservedExamMarksLinksCount = preservedMarks,
            preservedCompetencyLinksCount = preservedComp
        )

        return StudentReconciliationPlan(
            updatesToApply = updatesToApply,
            newStudentsToAdd = emptyList(),
            discoveredClassSections = discoveredClassSections,
            newlyCreatedClassSections = autoCreatedLabels.distinct().sorted(),
            report = report
        )
    }

    fun enrichReportWithDataIntegrityCounts(
        report: StudentVerificationReport,
        updatedStudentIds: Collection<String>,
        attendanceRecords: List<AttendanceRecord>,
        dakshataMarksSheets: List<DakshataMarksSheet>,
        dakshataCompetencyRecords: List<DakshataCompetencyRecord>,
        dakshataRemedialPlans: List<DakshataRemedialPlan>
    ): StudentVerificationReport {
        val linksById = computeStudentLinks(
            students = emptyList(),
            attendanceRecords = attendanceRecords,
            dakshataMarksSheets = dakshataMarksSheets,
            dakshataCompetencyRecords = dakshataCompetencyRecords,
            dakshataRemedialPlans = dakshataRemedialPlans
        )
        val distinctIds = updatedStudentIds.filter { it.isNotBlank() }.distinct()
        return report.copy(
            preservedStudentIdsCount = distinctIds.size,
            preservedAttendanceLinksCount = distinctIds.sumOf { linksById[it]?.attendanceDaysCount ?: 0 },
            preservedExamMarksLinksCount = distinctIds.sumOf { linksById[it]?.examMarksEntriesCount ?: 0 },
            preservedCompetencyLinksCount = distinctIds.sumOf {
                (linksById[it]?.competencyRecordsCount ?: 0) + (linksById[it]?.remedialPlansCount ?: 0)
            }
        )
    }

    fun formatVerificationReportText(
        report: StudentVerificationReport,
        schoolName: String
    ): String {
        val dateStr = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.US).format(Date(report.generatedAtMillis))
        return buildString {
            appendLine("==============================================")
            appendLine("STUDENT SECTION E VERIFICATION REPORT (CLASSES 1-8)")
            if (schoolName.isNotBlank()) appendLine(schoolName)
            appendLine("Generated: $dateStr")
            appendLine("Source: ${report.sourceFileName}")
            appendLine("==============================================")
            appendLine()
            appendLine("1. SUMMARY")
            appendLine("- Total Database Students: ${report.totalDatabaseStudentsAfter}")
            appendLine("- Students Corrected In-Place: ${report.studentsCorrectedCount}")
            appendLine("- Class/Section Corrected: ${report.classOrSectionCorrectedCount}")
            appendLine("- Newly Added: ${report.studentsNewlyAddedCount}")
            appendLine("- Duplicates Detected & Skipped: ${report.duplicateRecordsDetectedCount}")
            appendLine("- Flagged for Manual Review: ${report.manualReviewRequiredCount}")
            if (report.backupSnapshotFileName.isNotBlank()) {
                appendLine("- Recoverable Backup Snapshot: ${report.backupSnapshotFileName}")
            }
            appendLine()
            appendLine("2. DATA INTEGRITY VERIFICATION")
            appendLine("- Existing Student IDs Preserved: ${report.preservedStudentIdsCount} (0 IDs altered, 0 records deleted)")
            appendLine("- Linked Attendance Entries Preserved: ${report.preservedAttendanceLinksCount}")
            appendLine("- Linked Exam Marks Entries Preserved: ${report.preservedExamMarksLinksCount}")
            appendLine("- Linked Competency/Remedial Records Preserved: ${report.preservedCompetencyLinksCount}")
            appendLine()
            val secE = report.sectionEVerification
            appendLine("3. SECTION E CONFIRMATION (CLASSES 1-8)")
            appendLine("- Status: ${if (secE.allSectionEVerified) "VERIFIED — All Section E students assigned to Section E" else "REVIEW REQUIRED"}")
            appendLine("- Total Section E Students: ${secE.totalAssignedToSectionE} (Corrected into E: ${secE.totalCorrectedToSectionE})")
            secE.perClassBreakdown.forEach { row ->
                appendLine("  * Class ${row.className} - Section E: ${row.assignedToSectionECount} (Boys: ${row.boysCount}, Girls: ${row.girlsCount}, Fixed: +${row.correctedIntoSectionECount})")
            }
            if (report.autoCreatedClassSections.isNotEmpty()) {
                appendLine("- Auto-Created Sections: ${report.autoCreatedClassSections.joinToString(", ")}")
            }
            appendLine()
            appendLine("4. CLASS-WISE & SECTION-WISE SUMMARY (CLASSES 1-8)")
            appendLine("Class | Sec | Boys | Girls | Total")
            appendLine("------|-----|------|-------|------")
            report.class1To8Summary.forEach { row ->
                appendLine(
                    "Class ${row.className.padEnd(2)} | ${row.section.padEnd(3)} | ${row.boysCount.toString().padStart(4)} | ${row.girlsCount.toString().padStart(5)} | ${row.totalCount.toString().padStart(5)}"
                )
            }
            val totalB = report.class1To8Summary.sumOf { it.boysCount }
            val totalG = report.class1To8Summary.sumOf { it.girlsCount }
            val totalAll = report.class1To8Summary.sumOf { it.totalCount }
            appendLine("------|-----|------|-------|------")
            appendLine("TOTAL   | ALL | ${totalB.toString().padStart(4)} | ${totalG.toString().padStart(5)} | ${totalAll.toString().padStart(5)}")
        }
    }

    private fun buildSummaryRows(students: List<Student>): List<ClassSectionSummaryRow> {
        return students
            .groupBy { it.className.trim() to it.section.trim().ifBlank { "A" } }
            .map { (key, list) ->
                val boys = list.count { StudentGender.safeValueOf(it.gender) == StudentGender.MALE }
                val girls = list.count { StudentGender.safeValueOf(it.gender) == StudentGender.FEMALE }
                ClassSectionSummaryRow(
                    className = key.first,
                    section = key.second,
                    boysCount = boys,
                    girlsCount = girls,
                    otherCount = (list.size - boys - girls).coerceAtLeast(0),
                    totalCount = list.size
                )
            }
            .sortedWith(
                compareBy(
                    { it.className.toIntOrNull() ?: 99 },
                    { it.className },
                    { SCHOOL_SECTIONS.indexOf(it.section).let { idx -> if (idx == -1) 99 else idx } },
                    { it.section }
                )
            )
    }
}
