package com.example.util

import android.content.Context
import com.example.data.model.EduPortalStatus
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.TransportMode
import com.example.data.model.UdiseStatus
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StudentReconciliationChange(
    val studentId: String,
    val studentName: String,
    val scholarNo: String,
    val matchedBy: String,
    val oldClass: String,
    val oldSection: String,
    val newClass: String,
    val newSection: String,
    val changedFields: List<String>
) {
    val isSectionOrClassChanged: Boolean
        get() = !oldClass.equals(newClass, ignoreCase = true) || !oldSection.equals(newSection, ignoreCase = true)
}

data class StudentManualReviewRecord(
    val rowNumber: Int,
    val importedStudent: Student,
    val candidateExistingStudents: List<Student>,
    val reason: String
)

data class StudentDuplicateFileRecord(
    val rowNumber: Int,
    val student: Student,
    val reason: String
)

data class ClassSectionSummaryRow(
    val className: String,
    val section: String,
    val boysCount: Int,
    val girlsCount: Int,
    val otherCount: Int,
    val totalCount: Int
)

data class SectionEClassBreakdown(
    val className: String,
    val expectedFromSourceCount: Int,
    val assignedToSectionECount: Int,
    val correctedIntoSectionECount: Int,
    val boysCount: Int,
    val girlsCount: Int
)

data class SectionEVerificationSummary(
    val totalSectionEStudentsInSource: Int,
    val totalAssignedToSectionE: Int,
    val totalCorrectedToSectionE: Int,
    val allSectionEVerified: Boolean,
    val perClassBreakdown: List<SectionEClassBreakdown>
)

data class StudentVerificationReport(
    val sourceFileName: String,
    val generatedAtMillis: Long,
    val backupSnapshotFileName: String = "",
    val totalDatabaseStudentsAfter: Int,
    val totalSourceRowsProcessed: Int,
    val studentsCorrectedCount: Int,
    val classOrSectionCorrectedCount: Int,
    val studentsUnchangedCount: Int,
    val studentsNewlyAddedCount: Int,
    val duplicateRecordsDetectedCount: Int,
    val manualReviewRequiredCount: Int,
    val autoCreatedClassSections: List<String>,
    val class1To8Summary: List<ClassSectionSummaryRow>,
    val otherClassesSummary: List<ClassSectionSummaryRow>,
    val sectionEVerification: SectionEVerificationSummary,
    val changes: List<StudentReconciliationChange>,
    val duplicateRecords: List<StudentDuplicateFileRecord>,
    val manualReviewRecords: List<StudentManualReviewRecord>,
    val preservedStudentIdsCount: Int = 0,
    val preservedAttendanceLinksCount: Int = 0,
    val preservedExamMarksLinksCount: Int = 0,
    val preservedCompetencyLinksCount: Int = 0
)

data class StudentReconciliationPlan(
    val updatesToApply: List<Pair<Student, Student>>,
    val newStudentsToAdd: List<Student>,
    val discoveredClassSections: Map<String, List<String>>,
    val newlyCreatedClassSections: List<String>,
    val report: StudentVerificationReport
)

data class StudentBackupSnapshotMeta(
    val fileName: String,
    val createdAtMillis: Long,
    val sourceLabel: String,
    val studentCount: Int
)

/**
 * Deterministic, safe student reconciliation engine:
 * - Treats the original uploaded student file as the authoritative source of truth for Class & Section
 *   (especially fixing misassigned Section E students across Classes 1–8 without mixing sections).
 * - Matches existing records strictly by unique identifiers first (doc ID, Scholar/Enrollment/Admission No,
 *   Samagra ID, PEN, Aadhaar) and falls back to unambiguous (Name + Father Name + DOB) or
 *   (Name + Father Name + Class) ONLY when a single unambiguous record matches.
 * - Flags ambiguous records for manual admin review instead of guessing.
 * - Preserves existing student Firestore IDs (protecting Attendance, Dakshata & Exam links),
 *   never auto-deletes students, and never overwrites non-blank valid values with blanks.
 */
object StudentReconciliationEngine {

    private val CLASSES_1_TO_8 = listOf("1", "2", "3", "4", "5", "6", "7", "8")

    fun reconcile(
        existingStudents: List<Student>,
        importedStudents: List<Student>,
        existingClassSectionsMap: Map<String, List<String>> = emptyMap(),
        sourceFileName: String = "student_import.xlsx",
        nowMillis: Long = System.currentTimeMillis(),
        authoritativeMaster: Boolean = false
    ): StudentReconciliationPlan {
        // Index existing students cleanly without losing any record
        val existingById = existingStudents
            .filter { it.id.isNotBlank() }
            .associateBy { it.id.trim() }

        val existingByScholar = existingStudents
            .filter { !StudentImportHelper.isPlaceholderScholarNo(it.scholarNo) && normalizeKey(it.scholarNo).isNotBlank() }
            .groupBy { normalizeKey(it.scholarNo) }

        val existingBySamagra = existingStudents
            .filter { isReliableSamagraKey(it.samagraId) }
            .groupBy { normalizeDigits(it.samagraId) }

        val existingByPen = existingStudents
            .filter { normalizeKey(it.penNumber).length >= 6 }
            .groupBy { normalizeKey(it.penNumber) }

        val existingByAadhaar = existingStudents
            .filter { !StudentImportHelper.isMaskedValue(it.aadhaarNumber) && normalizeDigits(it.aadhaarNumber).length == 12 }
            .groupBy { normalizeDigits(it.aadhaarNumber) }

        val existingByNameFatherDob = existingStudents
            .filter { normalizeText(it.name).isNotBlank() && normalizeText(it.fatherName).isNotBlank() && normalizeDate(it.dateOfBirth).isNotBlank() }
            .groupBy { "${normalizeText(it.name)}|${normalizeText(it.fatherName)}|${normalizeDate(it.dateOfBirth)}" }

        val existingByNameFatherClass = existingStudents
            .filter { normalizeText(it.name).isNotBlank() && normalizeText(it.fatherName).isNotBlank() && it.className.isNotBlank() }
            .groupBy { "${normalizeText(it.name)}|${normalizeText(it.fatherName)}|${it.className.trim().lowercase(Locale.ROOT)}" }

        val existingByNameClassRoll = existingStudents
            .filter { normalizeText(it.name).isNotBlank() && it.className.isNotBlank() && normalizeKey(it.rollNo).isNotBlank() }
            .groupBy { "${normalizeText(it.name)}|${it.className.trim().lowercase(Locale.ROOT)}|${normalizeKey(it.rollNo)}" }

        val existingByNameClass = existingStudents
            .filter { normalizeText(it.name).isNotBlank() && it.className.isNotBlank() }
            .groupBy { "${normalizeText(it.name)}|${it.className.trim().lowercase(Locale.ROOT)}" }

        val matchedExistingIds = mutableSetOf<String>()
        val seenImportKeys = mutableSetOf<String>()
        val updatesToApply = mutableListOf<Pair<Student, Student>>()
        val newStudentsToAdd = mutableListOf<Student>()
        val changes = mutableListOf<StudentReconciliationChange>()
        val duplicates = mutableListOf<StudentDuplicateFileRecord>()
        val manualReviews = mutableListOf<StudentManualReviewRecord>()
        var unchangedCount = 0

        // Track resulting database state to compute accurate post-reconciliation verification report
        val projectedStudentsByKey = LinkedHashMap<String, Student>()
        existingStudents.forEachIndexed { idx, stu ->
            val mapKey = stu.id.ifBlank { "existing_idx_$idx" }
            projectedStudentsByKey[mapKey] = stu
        }

        val sourceSectionEByClass = mutableMapOf<String, Int>()
        val correctedIntoSectionEByClass = mutableMapOf<String, Int>()

        importedStudents.forEachIndexed { idx, rawImported ->
            val rowNum = idx + 2
            val cleanClass = rawImported.className.trim().ifBlank { "1" }
            val cleanSection = StudentImportHelper.normalizeSection(rawImported.section, "A")
            val imported = rawImported.copy(className = cleanClass, section = cleanSection)

            // Detect duplicate rows within the uploaded file itself
            val importUniqueKey = buildImportRowDedupKey(imported)
            if (importUniqueKey.isNotBlank() && !seenImportKeys.add(importUniqueKey)) {
                duplicates.add(
                    StudentDuplicateFileRecord(
                        rowNumber = rowNum,
                        student = imported,
                        reason = "Duplicate row inside import file (matching ID/Name+Father+Class)"
                    )
                )
                return@forEachIndexed
            }

            if (cleanSection.equals("E", ignoreCase = true)) {
                sourceSectionEByClass[cleanClass] = (sourceSectionEByClass[cleanClass] ?: 0) + 1
            }

            val matchOutcome = findBestMatch(
                imported = imported,
                existingById = existingById,
                existingByScholar = existingByScholar,
                existingBySamagra = existingBySamagra,
                existingByPen = existingByPen,
                existingByAadhaar = existingByAadhaar,
                existingByNameFatherDob = existingByNameFatherDob,
                existingByNameFatherClass = existingByNameFatherClass,
                existingByNameClassRoll = existingByNameClassRoll,
                existingByNameClass = existingByNameClass
            )

            when (matchOutcome) {
                is MatchOutcome.Ambiguous -> {
                    manualReviews.add(
                        StudentManualReviewRecord(
                            rowNumber = rowNum,
                            importedStudent = imported,
                            candidateExistingStudents = matchOutcome.candidates,
                            reason = matchOutcome.reason
                        )
                    )
                }

                is MatchOutcome.Matched -> {
                    val existing = matchOutcome.existing
                    val existingKey = existing.id.ifBlank { "existing_idx_${existingStudents.indexOf(existing)}" }
                    if (!matchedExistingIds.add(existingKey)) {
                        duplicates.add(
                            StudentDuplicateFileRecord(
                                rowNumber = rowNum,
                                student = imported,
                                reason = "Matches already-reconciled student '${existing.name}' (ID: ${existing.scholarNo.ifBlank { existing.id }})"
                            )
                        )
                        return@forEachIndexed
                    }

                    val (merged, changedFields) = mergePreservingValidFields(
                        existing = existing,
                        imported = imported,
                        authoritativeMaster = authoritativeMaster
                    )
                    projectedStudentsByKey[existingKey] = merged

                    if (changedFields.isNotEmpty()) {
                        updatesToApply.add(existing to merged)
                        val change = StudentReconciliationChange(
                            studentId = existing.id,
                            studentName = merged.name,
                            scholarNo = merged.scholarNo,
                            matchedBy = matchOutcome.matchedBy,
                            oldClass = existing.className,
                            oldSection = existing.section,
                            newClass = merged.className,
                            newSection = merged.section,
                            changedFields = changedFields
                        )
                        changes.add(change)
                        if (merged.section.equals("E", ignoreCase = true) &&
                            (!existing.section.equals("E", ignoreCase = true) || !existing.className.equals(merged.className, ignoreCase = true))
                        ) {
                            correctedIntoSectionEByClass[merged.className] =
                                (correctedIntoSectionEByClass[merged.className] ?: 0) + 1
                        }
                    } else {
                        unchangedCount++
                    }
                }

                MatchOutcome.NotFound -> {
                    newStudentsToAdd.add(imported)
                    projectedStudentsByKey["new_row_$rowNum"] = imported
                }
            }
        }

        val projectedList = projectedStudentsByKey.values.toList()

        // Compute merged per-class section map and record which class-sections were newly auto-created
        val mergedClassSections = mutableMapOf<String, MutableSet<String>>()
        existingClassSectionsMap.forEach { (cls, secs) ->
            val set = mergedClassSections.getOrPut(cls.trim()) { mutableSetOf() }
            secs.map { StudentImportHelper.normalizeSection(it, "A") }.forEach { set.add(it) }
        }
        val existingSectionPairs = existingStudents
            .map { it.className.trim() to StudentImportHelper.normalizeSection(it.section, "A") }
            .toSet() + existingClassSectionsMap.flatMap { (cls, secs) ->
            secs.map { cls.trim() to StudentImportHelper.normalizeSection(it, "A") }
        }.toSet()

        val newlyCreatedClassSections = mutableListOf<String>()
        val importedSectionsByClass = StudentImportHelper.extractClassSectionsMap(importedStudents)
        importedSectionsByClass.forEach { (cls, secs) ->
            val set = mergedClassSections.getOrPut(cls) { mutableSetOf() }
            secs.forEach { sec ->
                set.add(sec)
                if ((cls to sec) !in existingSectionPairs) {
                    newlyCreatedClassSections.add("Class $cls - Section $sec")
                }
            }
        }
        projectedList.forEach { stu ->
            val cls = stu.className.trim().ifBlank { "1" }
            val sec = StudentImportHelper.normalizeSection(stu.section, "A")
            mergedClassSections.getOrPut(cls) { mutableSetOf() }.add(sec)
        }
        val finalClassSectionsMap = mergedClassSections
            .mapValues { (_, set) -> set.toList().sorted() }
            .toSortedMap(compareBy({ classOrderIndex(it) }, { it }))

        // Build Class 1–8 and Other Classes summaries
        val groupedByClassSection = projectedList.groupBy {
            it.className.trim().ifBlank { "1" } to StudentImportHelper.normalizeSection(it.section, "A")
        }

        val allRows = groupedByClassSection.entries
            .sortedWith(compareBy({ classOrderIndex(it.key.first) }, { it.key.first }, { it.key.second }))
            .map { (key, list) ->
                val boys = list.count { StudentGender.safeValueOf(it.gender) == StudentGender.MALE }
                val girls = list.count { StudentGender.safeValueOf(it.gender) == StudentGender.FEMALE }
                val other = (list.size - boys - girls).coerceAtLeast(0)
                ClassSectionSummaryRow(
                    className = key.first,
                    section = key.second,
                    boysCount = boys,
                    girlsCount = girls,
                    otherCount = other,
                    totalCount = list.size
                )
            }

        val class1To8Rows = allRows.filter { it.className in CLASSES_1_TO_8 }
        val otherRows = allRows.filter { it.className !in CLASSES_1_TO_8 }

        // Section E explicit verification across Classes 1–8 and any other classes having Section E
        val sectionEClasses = (sourceSectionEByClass.keys + allRows.filter { it.section.equals("E", ignoreCase = true) }.map { it.className })
            .distinct()
            .sortedWith(compareBy({ classOrderIndex(it) }, { it }))

        val sectionEBreakdown = sectionEClasses.map { cls ->
            val sectionERow = allRows.firstOrNull {
                it.className.equals(cls, ignoreCase = true) && it.section.equals("E", ignoreCase = true)
            }
            SectionEClassBreakdown(
                className = cls,
                expectedFromSourceCount = sourceSectionEByClass[cls] ?: 0,
                assignedToSectionECount = sectionERow?.totalCount ?: 0,
                correctedIntoSectionECount = correctedIntoSectionEByClass[cls] ?: 0,
                boysCount = sectionERow?.boysCount ?: 0,
                girlsCount = sectionERow?.girlsCount ?: 0
            )
        }
        val totalSectionEInSource = sourceSectionEByClass.values.sum()
        val totalAssignedToSectionE = sectionEBreakdown.sumOf { it.assignedToSectionECount }
        val totalCorrectedToSectionE = correctedIntoSectionEByClass.values.sum()
        val manualSectionEReviews = manualReviews.count { it.importedStudent.section.equals("E", ignoreCase = true) }
        val allSectionEVerified = manualSectionEReviews == 0 &&
            sectionEBreakdown.all { it.assignedToSectionECount >= it.expectedFromSourceCount }

        val report = StudentVerificationReport(
            sourceFileName = sourceFileName,
            generatedAtMillis = nowMillis,
            totalDatabaseStudentsAfter = projectedList.size,
            totalSourceRowsProcessed = importedStudents.size,
            studentsCorrectedCount = updatesToApply.size,
            classOrSectionCorrectedCount = changes.count { it.isSectionOrClassChanged },
            studentsUnchangedCount = unchangedCount,
            studentsNewlyAddedCount = newStudentsToAdd.size,
            duplicateRecordsDetectedCount = duplicates.size,
            manualReviewRequiredCount = manualReviews.size,
            autoCreatedClassSections = newlyCreatedClassSections.sorted(),
            class1To8Summary = class1To8Rows,
            otherClassesSummary = otherRows,
            sectionEVerification = SectionEVerificationSummary(
                totalSectionEStudentsInSource = totalSectionEInSource,
                totalAssignedToSectionE = totalAssignedToSectionE,
                totalCorrectedToSectionE = totalCorrectedToSectionE,
                allSectionEVerified = allSectionEVerified,
                perClassBreakdown = sectionEBreakdown
            ),
            changes = changes,
            duplicateRecords = duplicates,
            manualReviewRecords = manualReviews
        )

        return StudentReconciliationPlan(
            updatesToApply = updatesToApply,
            newStudentsToAdd = newStudentsToAdd,
            discoveredClassSections = finalClassSectionsMap,
            newlyCreatedClassSections = newlyCreatedClassSections.sorted(),
            report = report
        )
    }

    /**
     * Merges [imported] into [existing], treating [imported]'s Class and Section as authoritative
     * while NEVER overwriting non-blank valid fields on [existing] with blank values from [imported].
     * Always preserves `existing.id`, `ownerId`, `authorizedUids`, `createdAt`, photos, and document refs.
     */
    fun mergePreservingValidFields(
        existing: Student,
        imported: Student,
        authoritativeMaster: Boolean = false
    ): Pair<Student, List<String>> {
        val changed = mutableListOf<String>()

        fun pickStr(fieldLabel: String, oldVal: String, newVal: String, allowOverwriteWithAuthoritative: Boolean = false): String {
            val cleanOld = oldVal.trim()
            val cleanNew = newVal.trim()
            val result = when {
                cleanNew.isBlank() -> cleanOld // Never overwrite valid data with blank!
                allowOverwriteWithAuthoritative -> cleanNew
                cleanOld.isBlank() -> cleanNew
                cleanOld != cleanNew -> cleanNew
                else -> cleanOld
            }
            if (result != cleanOld) changed.add(fieldLabel)
            return result
        }

        fun pickProtectedFromMask(fieldLabel: String, oldVal: String, newVal: String): String {
            val cleanOld = oldVal.trim()
            val cleanNew = newVal.trim()
            val result = when {
                cleanNew.isBlank() -> cleanOld
                StudentImportHelper.isMaskedValue(cleanNew) && cleanOld.isNotBlank() && !StudentImportHelper.isMaskedValue(cleanOld) -> {
                    // Never downgrade a real unmasked Mobile/Aadhaar/APAAR to a masked string!
                    cleanOld
                }
                cleanOld.isBlank() -> cleanNew
                cleanOld != cleanNew -> cleanNew
                else -> cleanOld
            }
            if (result != cleanOld) changed.add(fieldLabel)
            return result
        }

        val mergedClass = pickStr("className", existing.className, imported.className, allowOverwriteWithAuthoritative = true)
        val mergedSection = pickStr(
            "section",
            StudentImportHelper.normalizeSection(existing.section, "A"),
            StudentImportHelper.normalizeSection(imported.section, "A"),
            allowOverwriteWithAuthoritative = true
        )
        val mergedName = pickStr("name", existing.name, imported.name)
        val incomingScholar = StudentImportHelper.cleanScholarNo(imported.scholarNo)
        val mergedScholar = pickStr("scholarNo", existing.scholarNo, incomingScholar)
        val mergedRoll = pickStr("rollNo", existing.rollNo, imported.rollNo)
        val mergedFather = pickStr("fatherName", existing.fatherName, imported.fatherName)
        val mergedMother = pickStr("motherName", existing.motherName, imported.motherName)
        val mergedDob = pickStr("dateOfBirth", existing.dateOfBirth, imported.dateOfBirth)
        val mergedBlood = pickStr("bloodGroup", existing.bloodGroup, imported.bloodGroup)
        val mergedBus = pickStr("busRouteNo", existing.busRouteNo, imported.busRouteNo)
        val mergedPrevSchool = pickStr("previousSchool", existing.previousSchool, imported.previousSchool)
        val mergedMobile = pickProtectedFromMask("mobileNumber", existing.mobileNumber, imported.mobileNumber)
        val mergedAltMobile = pickProtectedFromMask("alternateMobile", existing.alternateMobile, imported.alternateMobile)
        val mergedEmail = pickStr("email", existing.email, imported.email)
        val mergedVillage = pickStr("villageName", existing.villageName, imported.villageName)
        val mergedAddress = pickStr("address", existing.address, imported.address)
        val mergedAadhaar = pickProtectedFromMask("aadhaarNumber", existing.aadhaarNumber, imported.aadhaarNumber)
        val mergedPen = pickStr("penNumber", existing.penNumber, imported.penNumber.uppercase(Locale.ROOT))
        val incomingSamagra = StudentImportHelper.cleanSamagraId(imported.samagraId)
        val mergedSamagra = pickStr("samagraId", existing.samagraId, incomingSamagra)
        val mergedApaar = pickProtectedFromMask("apaarId", existing.apaarId, imported.apaarId)
        val mergedStudentPhotoUrl = pickStr("studentPhotoUrl", existing.studentPhotoUrl, imported.studentPhotoUrl)
        val mergedParentsPhotoUrl = pickStr("parentsPhotoUrl", existing.parentsPhotoUrl, imported.parentsPhotoUrl)

        val mergedGender = if (imported.gender.isNotBlank()) {
            val g = StudentGender.safeValueOf(imported.gender).name
            if (g != existing.gender) changed.add("gender")
            g
        } else existing.gender

        val mergedCategory = if (
            imported.category.isNotBlank() &&
            (authoritativeMaster || imported.category != StudentCategory.GEN.name)
        ) {
            val c = StudentCategory.safeValueOf(imported.category).name
            if (c != existing.category) changed.add("category")
            c
        } else existing.category.ifBlank { imported.category }

        val mergedTransport = if (
            imported.transportMode.isNotBlank() &&
            (existing.transportMode.isBlank() || imported.transportMode != TransportMode.SCHOOL_BUS.name)
        ) {
            val t = TransportMode.safeValueOf(imported.transportMode).name
            if (t != existing.transportMode) changed.add("transportMode")
            t
        } else existing.transportMode.ifBlank { imported.transportMode }

        val mergedUdise = if (authoritativeMaster && imported.udiseStatus.isNotBlank()) {
            val u = UdiseStatus.safeValueOf(imported.udiseStatus).name
            if (u != existing.udiseStatus) changed.add("udiseStatus")
            u
        } else if (existing.udiseStatus == UdiseStatus.COMPLETED.name) {
            existing.udiseStatus
        } else if (imported.udiseStatus == UdiseStatus.COMPLETED.name && existing.udiseStatus != UdiseStatus.COMPLETED.name) {
            changed.add("udiseStatus")
            UdiseStatus.COMPLETED.name
        } else existing.udiseStatus

        val mergedEduPortal = if (existing.eduPortalStatus == EduPortalStatus.MAPPED.name) {
            existing.eduPortalStatus
        } else if (imported.eduPortalStatus == EduPortalStatus.MAPPED.name && existing.eduPortalStatus != EduPortalStatus.MAPPED.name) {
            changed.add("eduPortalStatus")
            EduPortalStatus.MAPPED.name
        } else existing.eduPortalStatus

        val merged = existing.copy(
            scholarNo = mergedScholar,
            rollNo = mergedRoll,
            name = mergedName,
            fatherName = mergedFather,
            motherName = mergedMother,
            dateOfBirth = mergedDob,
            gender = mergedGender,
            category = mergedCategory,
            bloodGroup = mergedBlood,
            className = mergedClass,
            section = mergedSection,
            busRouteNo = mergedBus,
            transportMode = mergedTransport,
            previousSchool = mergedPrevSchool,
            mobileNumber = mergedMobile,
            alternateMobile = mergedAltMobile,
            email = mergedEmail,
            villageName = mergedVillage,
            address = mergedAddress,
            aadhaarNumber = mergedAadhaar,
            penNumber = mergedPen,
            samagraId = mergedSamagra,
            apaarId = mergedApaar,
            udiseStatus = mergedUdise,
            eduPortalStatus = mergedEduPortal,
            studentPhotoUrl = mergedStudentPhotoUrl,
            parentsPhotoUrl = mergedParentsPhotoUrl
        )
        return merged to changed
    }

    private sealed interface MatchOutcome {
        data class Matched(val existing: Student, val matchedBy: String) : MatchOutcome
        data class Ambiguous(val candidates: List<Student>, val reason: String) : MatchOutcome
        data object NotFound : MatchOutcome
    }

    private fun findBestMatch(
        imported: Student,
        existingById: Map<String, Student>,
        existingByScholar: Map<String, List<Student>>,
        existingBySamagra: Map<String, List<Student>>,
        existingByPen: Map<String, List<Student>>,
        existingByAadhaar: Map<String, List<Student>>,
        existingByNameFatherDob: Map<String, List<Student>>,
        existingByNameFatherClass: Map<String, List<Student>>,
        existingByNameClassRoll: Map<String, List<Student>>,
        existingByNameClass: Map<String, List<Student>>
    ): MatchOutcome {
        // 1. Exact Firestore Student ID
        if (imported.id.isNotBlank()) {
            existingById[imported.id.trim()]?.let { return MatchOutcome.Matched(it, "STUDENT_ID") }
        }

        val normName = normalizeText(imported.name)
        val normFather = normalizeText(imported.fatherName)
        val normDob = normalizeDate(imported.dateOfBirth)
        val normClass = imported.className.trim().lowercase(Locale.ROOT)

        fun isCompatibleIdentity(existing: Student): Boolean {
            val exName = normalizeText(existing.name)
            if (exName.isBlank() || normName.isBlank()) return true
            val exFather = normalizeText(existing.fatherName)
            val exDob = normalizeDate(existing.dateOfBirth)
            // If both records have distinct father names AND distinct DOBs, they are different students
            if (normFather.isNotBlank() && exFather.isNotBlank() && exFather != normFather &&
                normDob.isNotBlank() && exDob.isNotBlank() && exDob != normDob
            ) {
                return false
            }
            if (exName == normName) {
                if (normFather.isNotBlank() && exFather.isNotBlank() && exFather != normFather) {
                    return false
                }
                return true
            }
            // Allow minor spelling variations if father name or DOB matches
            val firstTokenMatch = exName.substringBefore(' ') == normName.substringBefore(' ')
            if (firstTokenMatch && normFather.isNotBlank() && exFather == normFather) return true
            if (firstTokenMatch && normDob.isNotBlank() && exDob == normDob) return true
            return false
        }

        fun disambiguateHits(hits: List<Student>, matchTag: String, multiReason: String): MatchOutcome? {
            if (hits.isEmpty()) return null
            val compatible = hits.filter { isCompatibleIdentity(it) }
            if (compatible.size == 1) return MatchOutcome.Matched(compatible.first(), matchTag)
            if (compatible.size > 1) {
                val byClass = compatible.filter { it.className.trim().lowercase(Locale.ROOT) == normClass }
                if (byClass.size == 1) return MatchOutcome.Matched(byClass.first(), "${matchTag}_CLASS")
                val byDob = if (normDob.isNotBlank()) compatible.filter { normalizeDate(it.dateOfBirth) == normDob } else emptyList()
                if (byDob.size == 1) return MatchOutcome.Matched(byDob.first(), "${matchTag}_DOB")
                return MatchOutcome.Ambiguous(compatible, multiReason)
            }
            // If no hit has a compatible name (e.g. cross-wing reused Scholar No like LKG vs Class 11),
            // do NOT merge unrelated students; fall through to Name+Father+DOB / Name+Father+Class!
            return null
        }

        // 2. Scholar / Enrollment / Admission Number (primary school unique ID; ignores placeholder 0000)
        val scholarKey = if (StudentImportHelper.isPlaceholderScholarNo(imported.scholarNo)) {
            ""
        } else {
            normalizeKey(imported.scholarNo)
        }
        if (scholarKey.isNotBlank()) {
            val hits = existingByScholar[scholarKey].orEmpty()
            if (hits.size == 1 && isCompatibleIdentity(hits.first())) {
                return MatchOutcome.Matched(hits.first(), "SCHOLAR_NO")
            }
            if (hits.size > 1) {
                disambiguateHits(
                    hits = hits,
                    matchTag = "SCHOLAR_NO",
                    multiReason = "Multiple existing records share Enrollment/Scholar No '${imported.scholarNo}'"
                )?.let { return it }
            }
        }

        // 3. Samagra ID (requires >= 8 real digits to avoid PIN-code collisions like 465001)
        val samagraKey = if (isReliableSamagraKey(imported.samagraId)) normalizeDigits(imported.samagraId) else ""
        if (samagraKey.isNotBlank()) {
            val hits = existingBySamagra[samagraKey].orEmpty()
            disambiguateHits(
                hits = hits,
                matchTag = "SAMAGRA_ID",
                multiReason = "Multiple existing records share Samagra ID '${imported.samagraId}'"
            )?.let { return it }
        }

        // 4. PEN Number
        val penKey = normalizeKey(imported.penNumber)
        if (penKey.length >= 6) {
            val hits = existingByPen[penKey].orEmpty()
            if (hits.size == 1) return MatchOutcome.Matched(hits.first(), "PEN_NUMBER")
            if (hits.size > 1) {
                return MatchOutcome.Ambiguous(hits, "Multiple existing records share PEN '${imported.penNumber}'")
            }
        }

        // 5. Aadhaar Number (unmasked 12-digit only)
        val aadhaarKey = if (!StudentImportHelper.isMaskedValue(imported.aadhaarNumber)) {
            normalizeDigits(imported.aadhaarNumber)
        } else ""
        if (aadhaarKey.length == 12) {
            val hits = existingByAadhaar[aadhaarKey].orEmpty()
            if (hits.size == 1) return MatchOutcome.Matched(hits.first(), "AADHAAR")
            if (hits.size > 1) {
                return MatchOutcome.Ambiguous(hits, "Multiple existing records share the same Aadhaar")
            }
        }

        // 6. Unambiguous Name + Father Name + DOB
        if (normName.isNotBlank() && normFather.isNotBlank() && normDob.isNotBlank()) {
            val hits = existingByNameFatherDob["$normName|$normFather|$normDob"].orEmpty()
            if (hits.size == 1) return MatchOutcome.Matched(hits.first(), "NAME_FATHER_DOB")
            if (hits.size > 1) {
                return MatchOutcome.Ambiguous(hits, "Multiple records match Name + Father Name + DOB")
            }
        }

        // 7. Unambiguous Name + Father Name + Class (handles section-only misassignment when unique ID is missing)
        if (normName.isNotBlank() && normFather.isNotBlank() && normClass.isNotBlank()) {
            val hits = existingByNameFatherClass["$normName|$normFather|$normClass"].orEmpty()
            if (hits.size == 1) return MatchOutcome.Matched(hits.first(), "NAME_FATHER_CLASS")
            if (hits.size > 1) {
                return MatchOutcome.Ambiguous(
                    hits,
                    "Ambiguous match in Class ${imported.className}: ${hits.size} students share '${imported.name}' / '${imported.fatherName}'"
                )
            }
        }

        // 8. Unambiguous Name + Class + Roll Number
        val normRoll = normalizeKey(imported.rollNo)
        if (normName.isNotBlank() && normClass.isNotBlank() && normRoll.isNotBlank()) {
            val hits = existingByNameClassRoll["$normName|$normClass|$normRoll"].orEmpty()
            if (hits.size == 1) return MatchOutcome.Matched(hits.first(), "NAME_CLASS_ROLL")
            if (hits.size > 1) {
                return MatchOutcome.Ambiguous(
                    hits,
                    "Multiple students match '${imported.name}' with Roll ${imported.rollNo} in Class ${imported.className}"
                )
            }
        }

        // 9. Safety check: never guess on name-only match or create duplicate when an existing
        //    student in the same class already has the same name without a unique ID distinguishing them.
        val hasUniqueImportId = scholarKey.isNotBlank() || samagraKey.isNotBlank() || penKey.length >= 6 || aadhaarKey.length == 12
        if (!hasUniqueImportId && normName.isNotBlank() && normClass.isNotBlank()) {
            val sameNameHits = existingByNameClass["$normName|$normClass"].orEmpty()
            if (sameNameHits.isNotEmpty()) {
                return MatchOutcome.Ambiguous(
                    sameNameHits,
                    "Name '${imported.name}' matches ${sameNameHits.size} existing student(s) in Class ${imported.className} without a unique ID/Father match — requires manual admin verification"
                )
            }
        }

        return MatchOutcome.NotFound
    }

    private fun buildImportRowDedupKey(student: Student): String {
        val name = normalizeText(student.name)
        val father = normalizeText(student.fatherName)
        val dob = normalizeDate(student.dateOfBirth)
        val cls = student.className.trim().lowercase(Locale.ROOT)
        val sec = StudentImportHelper.normalizeSection(student.section, "A")
        val roll = normalizeKey(student.rollNo)

        val scholar = if (StudentImportHelper.isPlaceholderScholarNo(student.scholarNo)) "" else normalizeKey(student.scholarNo)
        // Combine Scholar No with student name & father name so cross-wing or mistyped shared
        // scholar numbers are NEVER falsely collapsed as in-file duplicates!
        if (scholar.isNotBlank() && name.isNotBlank()) return "SCH:$scholar|$name|$father|$cls"
        val samagra = if (isReliableSamagraKey(student.samagraId)) normalizeDigits(student.samagraId) else ""
        if (samagra.isNotBlank() && name.isNotBlank()) return "SAM:$samagra|$name|$father"
        val pen = normalizeKey(student.penNumber)
        if (pen.length >= 6) return "PEN:$pen"
        val aadhaar = if (!StudentImportHelper.isMaskedValue(student.aadhaarNumber)) normalizeDigits(student.aadhaarNumber) else ""
        if (aadhaar.length == 12) return "AAD:$aadhaar"
        if (name.isNotBlank() && father.isNotBlank()) {
            return if (dob.isNotBlank()) "NFD:$name|$father|$dob|$cls|$sec" else "NFC:$name|$father|$cls|$sec"
        }
        if (name.isNotBlank() && roll.isNotBlank()) return "NCR:$name|$cls|$sec|$roll"
        return ""
    }

    private fun isReliableSamagraKey(raw: String): Boolean {
        if (StudentImportHelper.isPlaceholderSamagraId(raw)) return false
        val digits = normalizeDigits(raw)
        return digits.length >= 8
    }

    private fun normalizeKey(raw: String): String =
        raw.trim().uppercase(Locale.ROOT).replace(Regex("\\s+"), "")

    private fun normalizeDigits(raw: String): String =
        raw.filter { it.isDigit() }

    private fun normalizeText(raw: String): String =
        raw.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    private fun normalizeDate(raw: String): String =
        raw.trim().replace('/', '-').replace('.', '-').replace(Regex("\\s+"), "")

    private fun classOrderIndex(className: String): Int {
        val idx = SCHOOL_CLASSES.indexOfFirst { it.equals(className.trim(), ignoreCase = true) }
        return if (idx >= 0) idx else (className.trim().toIntOrNull()?.plus(100) ?: 999)
    }
}

/**
 * Local recoverable JSON snapshot store for student backups taken right before bulk reconciliation.
 * Confines all snapshot files strictly inside `context.filesDir/student_backups/`.
 */
object StudentBackupSnapshotStore {
    private const val BACKUP_DIR_NAME = "student_backups"

    private fun backupDir(context: Context): File =
        File(context.applicationContext.filesDir, BACKUP_DIR_NAME).apply { mkdirs() }

    fun createSnapshot(
        context: Context,
        students: List<Student>,
        sourceLabel: String
    ): Result<StudentBackupSnapshotMeta> = runCatching {
        val dir = backupDir(context)
        val now = System.currentTimeMillis()
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now))
        val fileName = "students_backup_$stamp.json"
        val target = resolveConfinedFile(dir, fileName)

        val root = JSONObject().apply {
            put("createdAtMillis", now)
            put("sourceLabel", sourceLabel.take(160))
            put("studentCount", students.size)
            val arr = JSONArray()
            students.forEach { stu ->
                arr.put(studentToJson(stu))
            }
            put("students", arr)
        }
        target.writeText(root.toString(), Charsets.UTF_8)
        StudentBackupSnapshotMeta(
            fileName = fileName,
            createdAtMillis = now,
            sourceLabel = sourceLabel,
            studentCount = students.size
        )
    }

    fun listSnapshots(context: Context): List<StudentBackupSnapshotMeta> {
        val dir = backupDir(context)
        return dir.listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.endsWith(".json") }
            .sortedByDescending { it.lastModified() }
            .take(15)
            .mapNotNull { file ->
                runCatching {
                    val obj = JSONObject(file.readText(Charsets.UTF_8))
                    StudentBackupSnapshotMeta(
                        fileName = file.name,
                        createdAtMillis = obj.optLong("createdAtMillis", file.lastModified()),
                        sourceLabel = obj.optString("sourceLabel", "Backup"),
                        studentCount = obj.optInt("studentCount", 0)
                    )
                }.getOrNull()
            }
    }

    fun readSnapshotStudents(context: Context, fileName: String): Result<List<Student>> = runCatching {
        val dir = backupDir(context)
        val safeFile = resolveConfinedFile(dir, fileName)
        require(safeFile.exists()) { "बैकअप स्नैपशॉट उपलब्ध नहीं है।" }
        val obj = JSONObject(safeFile.readText(Charsets.UTF_8))
        val arr = obj.optJSONArray("students") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                add(jsonToStudent(item))
            }
        }
    }

    private fun resolveConfinedFile(baseDir: File, fileName: String): File {
        val cleanName = fileName.trim().replace(Regex("[^a-zA-Z0-9._\\-]"), "")
        require(cleanName.isNotBlank() && !cleanName.contains("..")) { "Invalid backup filename" }
        val canonicalBase = baseDir.canonicalFile
        val resolved = File(canonicalBase, cleanName).canonicalFile
        require(resolved.path.startsWith(canonicalBase.path + File.separator)) {
            "Backup path escapes allowed directory"
        }
        return resolved
    }

    internal fun studentToJson(stu: Student): JSONObject = JSONObject().apply {
        put("id", stu.id)
        put("ownerId", stu.ownerId)
        put("scholarNo", stu.scholarNo)
        put("rollNo", stu.rollNo)
        put("name", stu.name)
        put("fatherName", stu.fatherName)
        put("motherName", stu.motherName)
        put("dateOfBirth", stu.dateOfBirth)
        put("gender", stu.gender)
        put("category", stu.category)
        put("bloodGroup", stu.bloodGroup)
        put("className", stu.className)
        put("section", stu.section)
        put("busRouteNo", stu.busRouteNo)
        put("transportMode", stu.transportMode)
        put("previousSchool", stu.previousSchool)
        put("mobileNumber", stu.mobileNumber)
        put("alternateMobile", stu.alternateMobile)
        put("email", stu.email)
        put("villageName", stu.villageName)
        put("address", stu.address)
        put("aadhaarNumber", stu.aadhaarNumber)
        put("penNumber", stu.penNumber)
        put("samagraId", stu.samagraId)
        put("apaarId", stu.apaarId)
        put("udiseStatus", stu.udiseStatus)
        put("eduPortalStatus", stu.eduPortalStatus)
        put("studentPhotoUrl", stu.studentPhotoUrl)
        put("parentsPhotoUrl", stu.parentsPhotoUrl)
    }

    internal fun jsonToStudent(obj: JSONObject): Student = Student(
        id = obj.optString("id"),
        ownerId = obj.optString("ownerId"),
        scholarNo = obj.optString("scholarNo"),
        rollNo = obj.optString("rollNo"),
        name = obj.optString("name"),
        fatherName = obj.optString("fatherName"),
        motherName = obj.optString("motherName"),
        dateOfBirth = obj.optString("dateOfBirth"),
        gender = obj.optString("gender", StudentGender.MALE.name),
        category = obj.optString("category", StudentCategory.GEN.name),
        bloodGroup = obj.optString("bloodGroup"),
        className = obj.optString("className", "1"),
        section = obj.optString("section", "A"),
        busRouteNo = obj.optString("busRouteNo"),
        transportMode = obj.optString("transportMode", TransportMode.SCHOOL_BUS.name),
        previousSchool = obj.optString("previousSchool"),
        mobileNumber = obj.optString("mobileNumber"),
        alternateMobile = obj.optString("alternateMobile"),
        email = obj.optString("email"),
        villageName = obj.optString("villageName"),
        address = obj.optString("address"),
        aadhaarNumber = obj.optString("aadhaarNumber"),
        penNumber = obj.optString("penNumber"),
        samagraId = obj.optString("samagraId"),
        apaarId = obj.optString("apaarId"),
        udiseStatus = obj.optString("udiseStatus", UdiseStatus.PROFILE_INCOMPLETE.name),
        eduPortalStatus = obj.optString("eduPortalStatus", EduPortalStatus.UNMAPPED.name),
        studentPhotoUrl = obj.optString("studentPhotoUrl"),
        parentsPhotoUrl = obj.optString("parentsPhotoUrl")
    )
}
