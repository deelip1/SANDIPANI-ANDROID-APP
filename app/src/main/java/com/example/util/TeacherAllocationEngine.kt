package com.example.util

import com.example.data.model.ClassSectionSubjectBatchItem
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import java.util.Locale

enum class TeacherAllocationStatus(val hindiLabel: String, val englishLabel: String) {
    COMPLETE("कोई टकराव नहीं / OK", "No Clash / OK"),
    INCOMPLETE("अपूर्ण / शेष शेड्यूल", "Pending Slots"),
    UNASSIGNED("अनावंटित", "Unassigned"),
    OVERLOAD("अतिभार (Overload)", "Overload"),
    CONFLICT("टकराव / समीक्षा", "Conflict / Review")
}

data class TeacherAllocationSummary(
    val teacher: UnifiedTeacherRecord,
    val subjectMappings: List<TeacherSubjectMapping>,
    val classTeacherAssignments: List<ClassTeacherAssignment>,
    val distinctSubjects: List<String>,
    val distinctClassSections: List<String>,
    val allocatedPeriodsPerWeek: Int,
    val scheduledPeriodsPerWeek: Int,
    val maxPeriodsPerWeek: Int,
    val conflictCount: Int,
    val reviewRequiredCount: Int,
    val status: TeacherAllocationStatus
) {
    val isMultiSubject: Boolean get() = distinctSubjects.size > 1
    val isMultiClass: Boolean get() = distinctClassSections.size > 1
    val isClassTeacher: Boolean get() = classTeacherAssignments.isNotEmpty()
}

data class AllocationDashboardMetrics(
    val totalTeachers: Int,
    val assignedTeachers: Int,
    val unassignedTeachers: Int,
    val multiSubjectTeachers: Int,
    val multiClassTeachers: Int,
    val totalClassSectionsCovered: Int,
    val totalActiveMappings: Int,
    val totalAllocatedPeriodsPerWeek: Int,
    val totalScheduledPeriodsPerWeek: Int,
    val totalUnallocatedPeriods: Int,
    val timetableConflictsCount: Int,
    val reviewRequiredSlotsCount: Int,
    val teacherSummaries: List<TeacherAllocationSummary>
)

data class SubjectQuotaStatus(
    val mappingId: String,
    val className: String,
    val section: String,
    val subjectName: String,
    val teacherName: String,
    val teacherUserId: String,
    val teacherAuthUid: String,
    val requiredPerWeek: Int,
    val scheduledPerWeek: Int,
    val maxPerDay: Int
) {
    val remainingPerWeek: Int get() = (requiredPerWeek - scheduledPerWeek).coerceAtLeast(0)
    val extraPerWeek: Int get() = (scheduledPerWeek - requiredPerWeek).coerceAtLeast(0)
    val isMet: Boolean get() = scheduledPerWeek == requiredPerWeek
    val isOver: Boolean get() = scheduledPerWeek > requiredPerWeek
}

data class FreeSlotSuggestion(
    val dayOfWeek: SchoolDayOfWeek,
    val periodNumber: Int,
    val label: String
)

enum class SlotValidationErrorType {
    UNALLOCATED_TEACHER,
    TEACHER_PERIOD_CONFLICT,
    SECTION_PERIOD_CONFLICT,
    TEACHER_DAILY_OVERLOAD,
    TEACHER_WEEKLY_OVERLOAD,
    INVALID_INPUT
}

data class SlotValidationResult(
    val isValid: Boolean,
    val errorType: SlotValidationErrorType? = null,
    val errorMessage: String = "",
    val warningMessage: String = "",
    val matchedAssignmentId: String = "",
    val conflictingEntry: TimetableEntry? = null,
    val suggestedFreeSlots: List<FreeSlotSuggestion> = emptyList()
)

data class AllocationSyncImpact(
    val entry: TimetableEntry,
    val reason: String
)

data class AllocationReconcilePlan(
    val toCreate: List<ClassSectionSubjectBatchItem>,
    val toUpdate: List<Pair<TeacherSubjectMapping, ClassSectionSubjectBatchItem>>,
    val toRemove: List<TeacherSubjectMapping>,
    val unchanged: List<TeacherSubjectMapping>,
    val affectedTimetableEntries: List<AllocationSyncImpact>
) {
    val hasChanges: Boolean get() = toCreate.isNotEmpty() || toUpdate.isNotEmpty() || toRemove.isNotEmpty()
    val totalDesiredCount: Int get() = toCreate.size + toUpdate.size + unchanged.size
}

/**
 * Pure domain engine powering the interconnected Teacher-Subject-Class Allocation and
 * Conflict-Free Timetable modules.
 *
 * Guarantees:
 * - Multiple subjects per teacher inside the SAME class & section (e.g., English + Science in 6-A)
 * - Multiple classes & sections per teacher (e.g., 6-A + 7-B)
 * - Strict separation between Class Teacher role and Subject Teacher mappings
 * - Strict allocation-backed timetable validation (blocks unallocated teachers)
 * - Exact teacher & section conflict messages with alternative free slot suggestions
 * - Transactional reconciliation without duplicating existing records or silently deleting timetable slots
 */
object TeacherAllocationEngine {

    const val NO_ALLOCATED_TEACHER_MESSAGE =
        "No teacher has been assigned to this subject for the selected class and section. Please complete teacher allocation first."

    fun norm(raw: String?): String = raw.orEmpty().trim().uppercase(Locale.ROOT)

    fun normSection(raw: String?): String = raw.orEmpty().trim().ifBlank { "A" }.uppercase(Locale.ROOT)

    fun classSectionKey(className: String, section: String): String =
        "${norm(className)}-${normSection(section)}"

    fun mappingIdentityKey(className: String, section: String, subjectName: String): String =
        "${norm(className)}|${normSection(section)}|${subjectName.trim().lowercase(Locale.ROOT)}"

    fun teacherTokens(userId: String, authUid: String, name: String, email: String = ""): Set<String> = buildSet {
        if (authUid.isNotBlank()) add("UID:${norm(authUid)}")
        if (userId.isNotBlank()) add("ID:${norm(userId)}")
        if (email.isNotBlank()) add("EMAIL:${norm(email)}")
        if (name.isNotBlank()) add("NAME:${norm(name)}")
    }

    fun teacherTokens(teacher: UnifiedTeacherRecord): Set<String> = buildSet {
        if (teacher.authUid.isNotBlank()) add("UID:${norm(teacher.authUid)}")
        if (teacher.displayTeacherId.isNotBlank()) add("ID:${norm(teacher.displayTeacherId)}")
        if (teacher.staffId.isNotBlank()) add("ID:${norm(teacher.staffId)}")
        if (teacher.normalizedEmail.isNotBlank()) add("EMAIL:${norm(teacher.normalizedEmail)}")
        if (teacher.fullName.isNotBlank()) add("NAME:${norm(teacher.fullName)}")
    }

    fun sameTeacher(a: Set<String>, b: Set<String>): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        val strongA = a.filter { it.startsWith("UID:") || it.startsWith("ID:") || it.startsWith("EMAIL:") }.toSet()
        val strongB = b.filter { it.startsWith("UID:") || it.startsWith("ID:") || it.startsWith("EMAIL:") }.toSet()
        if (strongA.isNotEmpty() && strongB.isNotEmpty()) {
            if (strongA.any { it in strongB }) return true
            // Only fall back to name if neither side shares a token type (e.g. one has UID only, other has ID only)
            val typesA = strongA.map { it.substringBefore(":") }.toSet()
            val typesB = strongB.map { it.substringBefore(":") }.toSet()
            if (typesA.any { it in typesB }) return false
        }
        return a.any { it in b }
    }

    fun matchesMappingTeacher(mapping: TeacherSubjectMapping, teacher: UnifiedTeacherRecord): Boolean =
        sameTeacher(
            teacherTokens(mapping.teacherUserId, mapping.teacherAuthUid, mapping.teacherName, mapping.teacherEmail),
            teacherTokens(teacher)
        )

    fun matchesEntryTeacher(entry: TimetableEntry, teacher: UnifiedTeacherRecord): Boolean =
        sameTeacher(
            teacherTokens(entry.teacherUserId, entry.teacherAuthUid, entry.teacherName),
            teacherTokens(teacher)
        )

    fun matchesEntryTeacher(entry: TimetableEntry, userId: String, authUid: String, name: String): Boolean =
        sameTeacher(
            teacherTokens(entry.teacherUserId, entry.teacherAuthUid, entry.teacherName),
            teacherTokens(userId, authUid, name)
        )

    fun matchesClassTeacher(ct: ClassTeacherAssignment, teacher: UnifiedTeacherRecord): Boolean =
        sameTeacher(
            teacherTokens(ct.teacherUserId, ct.teacherAuthUid, ct.teacherName, ct.teacherEmail),
            teacherTokens(teacher)
        )

    /**
     * Returns ONLY the active TeacherSubjectMappings authorized to teach `subjectName` in `(className, section)`.
     * Used to drive strict allocation-backed Timetable subject/teacher dropdowns.
     */
    fun eligibleMappingsFor(
        className: String,
        section: String,
        subjectName: String,
        mappings: List<TeacherSubjectMapping>
    ): List<TeacherSubjectMapping> {
        val targetCs = classSectionKey(className, section)
        val targetSubj = subjectName.trim().lowercase(Locale.ROOT)
        if (className.isBlank() || targetSubj.isBlank()) return emptyList()
        return mappings.filter { m ->
            m.active &&
                classSectionKey(m.className, m.section) == targetCs &&
                m.subjectName.trim().lowercase(Locale.ROOT) == targetSubj
        }.sortedBy { it.teacherName.lowercase(Locale.ROOT) }
    }

    /**
     * Returns all distinct subjects allocated to a specific `(className, section)`.
     */
    fun allocatedSubjectsForSection(
        className: String,
        section: String,
        mappings: List<TeacherSubjectMapping>
    ): List<String> {
        val targetCs = classSectionKey(className, section)
        return mappings
            .filter { it.active && classSectionKey(it.className, it.section) == targetCs }
            .map { it.subjectName.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sortedBy { it.lowercase(Locale.ROOT) }
    }

    /**
     * Strict slot validation executed before saving ANY manual timetable slot.
     *
     * Checks in order:
     * 1. Valid class, section, subject, teacher, period inputs.
     * 2. Allocation authorization: teacher MUST have an active mapping for `(className, section, subjectName)`.
     * 3. Teacher Period Conflict: teacher cannot teach another class/section on `(dayOfWeek, periodNumber)`.
     *    Produces exact message:
     *    "Teacher <Name> is already assigned to Class <Class> <Section>, <Subject>, Period <N>."
     * 4. Section Period Conflict: when `allowReplaceSameSectionSlot == false`, prevents silently overwriting
     *    another subject/teacher already occupying `(className, section, dayOfWeek, periodNumber)`.
     * 5. Teacher Daily & Weekly Workload caps from `TimetableConfig`.
     * 6. Non-blocking warning if this placement exceeds the subject's weekly quota.
     */
    fun validateSlotPlacement(
        targetClassName: String,
        targetSection: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        subjectName: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        existingEntries: List<TimetableEntry>,
        mappings: List<TeacherSubjectMapping>,
        config: TimetableConfig = TimetableConfig(),
        allowReplaceSameSectionSlot: Boolean = false,
        editingEntryId: String? = null
    ): SlotValidationResult {
        val cleanClass = targetClassName.trim()
        val cleanSec = normSection(targetSection)
        val cleanSubj = subjectName.trim()
        val cleanName = teacherName.trim()
        val maxPeriods = config.periodsPerDay.coerceIn(1, 12)

        if (cleanClass.isBlank() || cleanSubj.isBlank() || cleanName.isBlank() || periodNumber !in 1..maxPeriods) {
            return SlotValidationResult(
                isValid = false,
                errorType = SlotValidationErrorType.INVALID_INPUT,
                errorMessage = "Please select a valid Class, Section, Period (1-$maxPeriods), Subject, and Teacher."
            )
        }

        val targetCs = classSectionKey(cleanClass, cleanSec)
        val candidateTokens = teacherTokens(teacherUserId, teacherAuthUid, cleanName)

        // 1. Strict Allocation Authorization Check
        val eligible = eligibleMappingsFor(cleanClass, cleanSec, cleanSubj, mappings)
        if (eligible.isEmpty()) {
            return SlotValidationResult(
                isValid = false,
                errorType = SlotValidationErrorType.UNALLOCATED_TEACHER,
                errorMessage = NO_ALLOCATED_TEACHER_MESSAGE
            )
        }
        val matchedMapping = eligible.firstOrNull { m ->
            sameTeacher(
                teacherTokens(m.teacherUserId, m.teacherAuthUid, m.teacherName, m.teacherEmail),
                candidateTokens
            )
        }
        if (matchedMapping == null) {
            val assignedNames = eligible.joinToString(", ") { it.teacherName }
            return SlotValidationResult(
                isValid = false,
                errorType = SlotValidationErrorType.UNALLOCATED_TEACHER,
                errorMessage = "Teacher $cleanName is not allocated to teach $cleanSubj in Class $cleanClass $cleanSec. Allocated teacher(s): $assignedNames."
            )
        }

        val entriesExcludingEditing = existingEntries.filter { entry ->
            val isSameEditedDoc = !editingEntryId.isNullOrBlank() && entry.id == editingEntryId
            val isSameSectionSlotReplaced = allowReplaceSameSectionSlot &&
                classSectionKey(entry.className, entry.section) == targetCs &&
                entry.dayEnum == dayOfWeek &&
                entry.periodNumber == periodNumber
            !isSameEditedDoc && !isSameSectionSlotReplaced
        }

        // 2. Teacher Period Conflict Check (cannot teach two classes at the same day & period)
        val teacherConflict = entriesExcludingEditing.firstOrNull { entry ->
            entry.dayEnum == dayOfWeek &&
                entry.periodNumber == periodNumber &&
                matchesEntryTeacher(entry, teacherUserId, teacherAuthUid, cleanName) &&
                classSectionKey(entry.className, entry.section) != targetCs
        }
        if (teacherConflict != null) {
            val suggestions = suggestFreeSlots(
                targetClassName = cleanClass,
                targetSection = cleanSec,
                teacherUserId = teacherUserId,
                teacherAuthUid = teacherAuthUid,
                teacherName = cleanName,
                existingEntries = existingEntries,
                config = config
            )
            return SlotValidationResult(
                isValid = false,
                errorType = SlotValidationErrorType.TEACHER_PERIOD_CONFLICT,
                errorMessage = "Teacher $cleanName is already assigned to Class ${teacherConflict.className.trim()} ${normSection(teacherConflict.section)}, ${teacherConflict.subjectName.trim()}, Period ${teacherConflict.periodNumber}.",
                conflictingEntry = teacherConflict,
                suggestedFreeSlots = suggestions
            )
        }

        // 3. Section Period Conflict Check (cannot put two subjects/teachers in the same section slot unless replacing)
        val sectionConflict = entriesExcludingEditing.firstOrNull { entry ->
            classSectionKey(entry.className, entry.section) == targetCs &&
                entry.dayEnum == dayOfWeek &&
                entry.periodNumber == periodNumber
        }
        if (sectionConflict != null && !config.allowTeamTeaching) {
            val suggestions = suggestFreeSlots(
                targetClassName = cleanClass,
                targetSection = cleanSec,
                teacherUserId = teacherUserId,
                teacherAuthUid = teacherAuthUid,
                teacherName = cleanName,
                existingEntries = existingEntries,
                config = config
            )
            return SlotValidationResult(
                isValid = false,
                errorType = SlotValidationErrorType.SECTION_PERIOD_CONFLICT,
                errorMessage = "Class $cleanClass $cleanSec already has ${sectionConflict.subjectName.trim()} (${sectionConflict.teacherName.trim()}) scheduled on ${dayOfWeek.shortEnglish}, Period $periodNumber.",
                conflictingEntry = sectionConflict,
                suggestedFreeSlots = suggestions
            )
        }

        // 4. Teacher Daily & Weekly Workload Limit Enforcement
        val teacherEntriesAfterExclusion = entriesExcludingEditing.filter {
            matchesEntryTeacher(it, teacherUserId, teacherAuthUid, cleanName)
        }
        val dailyCount = teacherEntriesAfterExclusion.count { it.dayEnum == dayOfWeek }
        val maxDaily = config.maxTeacherPeriodsPerDay.coerceIn(1, 12)
        if (dailyCount + 1 > maxDaily) {
            return SlotValidationResult(
                isValid = false,
                errorType = SlotValidationErrorType.TEACHER_DAILY_OVERLOAD,
                errorMessage = "Teacher $cleanName has reached the daily workload limit ($dailyCount/$maxDaily periods on ${dayOfWeek.shortEnglish})."
            )
        }

        val weeklyCount = teacherEntriesAfterExclusion.size
        val maxWeekly = config.maxTeacherPeriodsPerWeek.coerceIn(1, 60)
        if (weeklyCount + 1 > maxWeekly) {
            return SlotValidationResult(
                isValid = false,
                errorType = SlotValidationErrorType.TEACHER_WEEKLY_OVERLOAD,
                errorMessage = "Teacher $cleanName has reached the weekly workload limit ($weeklyCount/$maxWeekly periods/week)."
            )
        }

        // 5. Advisory warning if exceeding weekly quota for this subject in this class-section
        val existingSubjectPeriodsThisWeek = entriesExcludingEditing.count { entry ->
            classSectionKey(entry.className, entry.section) == targetCs &&
                entry.subjectName.trim().equals(cleanSubj, ignoreCase = true)
        }
        val warning = if (existingSubjectPeriodsThisWeek + 1 > matchedMapping.periodsPerWeek) {
            "Note: $cleanSubj in Class $cleanClass-$cleanSec will have ${existingSubjectPeriodsThisWeek + 1} periods/week (target: ${matchedMapping.periodsPerWeek})."
        } else {
            ""
        }

        return SlotValidationResult(
            isValid = true,
            warningMessage = warning,
            matchedAssignmentId = matchedMapping.id
        )
    }

    /**
     * Suggests up to `limit` mutually free `(day, period)` slots where BOTH the teacher and the
     * target class-section are completely free.
     */
    fun suggestFreeSlots(
        targetClassName: String,
        targetSection: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        existingEntries: List<TimetableEntry>,
        config: TimetableConfig = TimetableConfig(),
        limit: Int = 5
    ): List<FreeSlotSuggestion> {
        val targetCs = classSectionKey(targetClassName, targetSection)
        val workingDays = config.activeDayEnums
        val maxPeriods = config.periodsPerDay.coerceIn(1, 12)
        val suggestions = mutableListOf<FreeSlotSuggestion>()

        for (day in workingDays) {
            for (p in 1..maxPeriods) {
                val sectionBusy = existingEntries.any {
                    classSectionKey(it.className, it.section) == targetCs &&
                        it.dayEnum == day &&
                        it.periodNumber == p
                }
                if (sectionBusy) continue
                val teacherBusy = existingEntries.any {
                    it.dayEnum == day &&
                        it.periodNumber == p &&
                        matchesEntryTeacher(it, teacherUserId, teacherAuthUid, teacherName)
                }
                if (teacherBusy) continue
                suggestions.add(
                    FreeSlotSuggestion(
                        dayOfWeek = day,
                        periodNumber = p,
                        label = "${day.shortEnglish} P$p"
                    )
                )
                if (suggestions.size >= limit) return suggestions
            }
        }
        return suggestions
    }

    /**
     * Plans a transactional reconciliation for one teacher's subject allocations.
     *
     * Rules enforced:
     * - Existing mappings matching `(className, section, subjectName)` are updated IN-PLACE (zero duplicates!).
     * - New combinations are queued for creation.
     * - Unselected mappings are queued for removal.
     * - Any existing timetable slots tied to removed mappings or whose subject weekly count now exceeds
     *   the reduced quota are NEVER silently deleted; they are returned in `affectedTimetableEntries`
     *   so the repository flags them with `syncStatus = "REVIEW_REQUIRED"` and an explanatory `syncNote`.
     * - `class_teacher_assignments` are NEVER touched by this reconciliation.
     */
    fun planReconciliation(
        teacher: UnifiedTeacherRecord,
        existingMappingsForTeacher: List<TeacherSubjectMapping>,
        desiredItems: List<ClassSectionSubjectBatchItem>,
        allTimetableEntries: List<TimetableEntry>
    ): AllocationReconcilePlan {
        val deduplicatedDesired = desiredItems
            .filter { it.className.isNotBlank() && it.subjectName.isNotBlank() }
            .associateBy { mappingIdentityKey(it.className, it.section, it.subjectName) }

        val existingByKey = existingMappingsForTeacher
            .filter { it.active }
            .associateBy { mappingIdentityKey(it.className, it.section, it.subjectName) }

        val toCreate = mutableListOf<ClassSectionSubjectBatchItem>()
        val toUpdate = mutableListOf<Pair<TeacherSubjectMapping, ClassSectionSubjectBatchItem>>()
        val unchanged = mutableListOf<TeacherSubjectMapping>()
        val toRemove = mutableListOf<TeacherSubjectMapping>()

        for ((key, desired) in deduplicatedDesired) {
            val existing = existingByKey[key]
            if (existing == null) {
                toCreate.add(desired)
            } else {
                val safePeriods = desired.periodsPerWeek.coerceIn(1, 42)
                val safeMaxDay = desired.maxPeriodsPerDay.coerceIn(1, 8)
                val changed = existing.periodsPerWeek != safePeriods ||
                    existing.maxPeriodsPerDay != safeMaxDay ||
                    existing.preferredDays != desired.preferredDays ||
                    existing.preferredPeriods != desired.preferredPeriods ||
                    existing.constraintsNote.trim() != desired.constraintsNote.trim() ||
                    existing.teacherName.trim() != teacher.fullName.trim() ||
                    (teacher.authUid.isNotBlank() && existing.teacherAuthUid != teacher.authUid)
                if (changed) {
                    toUpdate.add(existing to desired.copy(existingMappingId = existing.id))
                } else {
                    unchanged.add(existing)
                }
            }
        }

        for ((key, existing) in existingByKey) {
            if (key !in deduplicatedDesired) {
                toRemove.add(existing)
            }
        }

        val teacherEntries = allTimetableEntries.filter { matchesEntryTeacher(it, teacher) }
        val affected = mutableListOf<AllocationSyncImpact>()
        val flaggedIds = mutableSetOf<String>()

        // 1. Flag timetable slots whose underlying teacher-subject-class mapping was removed
        for (removed in toRemove) {
            val removedCs = classSectionKey(removed.className, removed.section)
            val removedSubj = removed.subjectName.trim().lowercase(Locale.ROOT)
            val matchingSlots = teacherEntries.filter { entry ->
                (entry.assignmentId.isNotBlank() && entry.assignmentId == removed.id) ||
                    (classSectionKey(entry.className, entry.section) == removedCs &&
                        entry.subjectName.trim().lowercase(Locale.ROOT) == removedSubj)
            }
            for (slot in matchingSlots) {
                if (slot.id.isNotBlank() && flaggedIds.add(slot.id)) {
                    affected.add(
                        AllocationSyncImpact(
                            entry = slot,
                            reason = "Allocation removed for ${teacher.fullName} (${removed.subjectName}, Class ${removed.classSectionKey}). Reassign or clear this slot."
                        )
                    )
                }
            }
        }

        // 2. Flag excess timetable slots if periodsPerWeek was reduced below currently scheduled count
        for ((existing, desired) in toUpdate) {
            val newQuota = desired.periodsPerWeek.coerceIn(1, 42)
            if (newQuota < existing.periodsPerWeek) {
                val targetCs = classSectionKey(existing.className, existing.section)
                val targetSubj = existing.subjectName.trim().lowercase(Locale.ROOT)
                val scheduled = teacherEntries
                    .filter { entry ->
                        classSectionKey(entry.className, entry.section) == targetCs &&
                            entry.subjectName.trim().lowercase(Locale.ROOT) == targetSubj
                    }
                    .sortedWith(compareByDescending<TimetableEntry> { it.dayEnum.sortOrder }.thenByDescending { it.periodNumber })
                if (scheduled.size > newQuota) {
                    val excessCount = scheduled.size - newQuota
                    scheduled.take(excessCount).forEach { slot ->
                        if (slot.id.isNotBlank() && flaggedIds.add(slot.id)) {
                            affected.add(
                                AllocationSyncImpact(
                                    entry = slot,
                                    reason = "Weekly quota reduced from ${existing.periodsPerWeek} to $newQuota for ${existing.subjectName} (${existing.classSectionKey})."
                                )
                            )
                        }
                    }
                }
            }
        }

        return AllocationReconcilePlan(
            toCreate = toCreate,
            toUpdate = toUpdate,
            toRemove = toRemove,
            unchanged = unchanged,
            affectedTimetableEntries = affected
        )
    }

    /**
     * Computes subject-wise weekly quota status (Required / Scheduled / Remaining / Extra) for a class-section.
     */
    fun computeSubjectQuotasForSection(
        className: String,
        section: String,
        mappings: List<TeacherSubjectMapping>,
        entries: List<TimetableEntry>
    ): List<SubjectQuotaStatus> {
        val targetCs = classSectionKey(className, section)
        val sectionMappings = mappings.filter { it.active && classSectionKey(it.className, it.section) == targetCs }
        val sectionEntries = entries.filter { classSectionKey(it.className, it.section) == targetCs }

        return sectionMappings.map { m ->
            val mTokens = teacherTokens(m.teacherUserId, m.teacherAuthUid, m.teacherName, m.teacherEmail)
            val mSubjKey = normalizeSubjectKey(m.subjectName)
            val scheduled = sectionEntries.count { e ->
                normalizeSubjectKey(e.subjectName) == mSubjKey &&
                    sameTeacher(teacherTokens(e.teacherUserId, e.teacherAuthUid, e.teacherName), mTokens)
            }
            SubjectQuotaStatus(
                mappingId = m.id,
                className = m.className.trim(),
                section = normSection(m.section),
                subjectName = m.subjectName.trim(),
                teacherName = m.teacherName.trim(),
                teacherUserId = m.teacherUserId.trim(),
                teacherAuthUid = m.teacherAuthUid.trim(),
                requiredPerWeek = m.periodsPerWeek.coerceAtLeast(1),
                scheduledPerWeek = scheduled,
                maxPerDay = m.maxPeriodsPerDay.coerceIn(1, 8)
            )
        }.sortedWith(compareBy<SubjectQuotaStatus> { it.subjectName.lowercase(Locale.ROOT) }.thenBy { it.teacherName.lowercase(Locale.ROOT) })
    }

    /**
     * Normalizes bilingual or punctuated subject names (e.g. "अंग्रेज़ी (English)", "English",
     * "अंग्रेजी") into a canonical subject key so the same subject taught across multiple
     * classes/sections is counted once instead of once per class-section row.
     */
    fun normalizeSubjectKey(raw: String): String {
        val cleaned = raw.trim().lowercase(Locale.ROOT)
            .replace(Regex("[()\\[\\]{}/,.:;\\-_]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return ""
        return when {
            cleaned.contains("english") || cleaned.contains("अंग्रेज") || cleaned.contains("अंग्रेज़") -> "english"
            cleaned.contains("hindi") || cleaned.contains("हिन्दी") || cleaned.contains("हिंदी") -> "hindi"
            cleaned.contains("sanskrit") || cleaned.contains("संस्कृत") -> "sanskrit"
            cleaned.contains("social science") || cleaned.contains("social studies") ||
                cleaned == "sst" || cleaned.contains("सामाजिक विज्ञान") -> "social_science"
            cleaned.contains("mathematics") || cleaned.contains("maths") ||
                cleaned == "math" || cleaned.contains("गणित") -> "mathematics"
            cleaned.contains("science") || cleaned.contains("विज्ञान") -> "science"
            cleaned.contains("physics") || cleaned.contains("भौतिक") -> "physics"
            cleaned.contains("chemistry") || cleaned.contains("रसायन") -> "chemistry"
            cleaned.contains("biology") || cleaned.contains("जीव विज्ञान") -> "biology"
            cleaned.contains("computer") || cleaned.contains("कंप्यूटर") || cleaned.contains("ict") -> "computer"
            cleaned.contains("evs") || cleaned.contains("environmental") || cleaned.contains("पर्यावरण") -> "evs"
            cleaned.contains("accountancy") || cleaned.contains("लेखांकन") -> "accountancy"
            cleaned.contains("economics") || cleaned.contains("अर्थशास्त्र") -> "economics"
            cleaned.contains("business") || cleaned.contains("व्यवसाय") -> "business_studies"
            cleaned.contains("history") || cleaned.contains("इतिहास") -> "history"
            cleaned.contains("geography") || cleaned.contains("भूगोल") -> "geography"
            cleaned.contains("political") || cleaned.contains("राजनीति") -> "political_science"
            cleaned.contains("agriculture") || cleaned.contains("कृषि") -> "agriculture"
            cleaned.contains("home science") || cleaned.contains("गृह विज्ञान") -> "home_science"
            cleaned.contains("sports") || cleaned.contains("physical education") || cleaned.contains("खेल") -> "sports"
            else -> cleaned
        }
    }

    /**
     * Aggregates real-time Allocation Dashboard metrics and per-teacher status cards.
     * Deduplicates unique subjects per teacher using [normalizeSubjectKey] and flags
     * `Conflict / Review` strictly for real slot clashes (teacher double-booking or
     * class-slot overlap) and `Overload` strictly when periods exceed weekly maximum.
     */
    fun computeDashboardMetrics(
        teachers: List<UnifiedTeacherRecord>,
        mappings: List<TeacherSubjectMapping>,
        classTeacherAssignments: List<ClassTeacherAssignment>,
        timetableEntries: List<TimetableEntry>,
        config: TimetableConfig = TimetableConfig()
    ): AllocationDashboardMetrics {
        val activeMappings = mappings.filter { it.active }
        val activeClassTeachers = classTeacherAssignments.filter { it.active }
        val realClashTypes = setOf(
            com.example.data.model.TimetableConflictType.TEACHER_DOUBLE_BOOKED,
            com.example.data.model.TimetableConflictType.CLASS_TEACHER_OVERLAP,
            com.example.data.model.TimetableConflictType.CLASS_SUBJECT_OVERLAP
        )
        val allRealConflicts = TimetableAutoGenerator.validateTimetableConflicts(
            entries = timetableEntries,
            mappings = activeMappings,
            config = config
        ).filter { it.type in realClashTypes }

        val regularEntries = timetableEntries.filterNot {
            TimetableAutoGenerator.isSchoolWideFixedEntry(it, config)
        }
        val entriesByClassSlot = regularEntries.groupBy {
            Triple(classSectionKey(it.className, it.section), it.dayEnum, it.periodNumber)
        }
        val maxWeekly = config.maxTeacherPeriodsPerWeek.coerceIn(1, 60)

        val summaries = teachers.map { teacher ->
            val myMappings = activeMappings.filter { matchesMappingTeacher(it, teacher) }
            val myCt = activeClassTeachers.filter { matchesClassTeacher(it, teacher) }
            val myEntries = timetableEntries.filter { matchesEntryTeacher(it, teacher) }
            val myRegularEntries = regularEntries.filter { matchesEntryTeacher(it, teacher) }

            val distinctSubj = myMappings
                .map { it.subjectName.trim() }
                .filter { it.isNotBlank() }
                .distinctBy { normalizeSubjectKey(it) }
                .sorted()
            val distinctCs = (myMappings.map { classSectionKey(it.className, it.section) } +
                myCt.map { classSectionKey(it.className, it.section) })
                .distinct()
                .sorted()
            val allocatedWeekly = myMappings.sumOf { it.periodsPerWeek.coerceAtLeast(0) }
            val scheduledWeekly = myEntries.size
            val reviewCount = myEntries.count { it.needsSyncReview }

            // Real Conflict 1: Same teacher double-booked in 2+ different classes in exact same (Day, Period)
            val doubleBookedSlots = myRegularEntries
                .groupBy { it.dayEnum to it.periodNumber }
                .count { (_, slotEntries) ->
                    slotEntries.map { classSectionKey(it.className, it.section) }.distinct().size > 1
                }

            // Real Conflict 2: Class-section slot overlap (2+ different teachers or subjects in exact same Day+Period)
            val classOverlapSlots = myRegularEntries
                .map { Triple(classSectionKey(it.className, it.section), it.dayEnum, it.periodNumber) }
                .distinct()
                .count { slotKey ->
                    val slotGroup = entriesByClassSlot[slotKey].orEmpty()
                    if (slotGroup.size <= 1) false
                    else {
                        val distinctSlotSubjects = slotGroup.map { normalizeSubjectKey(it.subjectName) }.distinct()
                        val distinctSlotTeachers = slotGroup.map {
                            TimetableAutoGenerator.teacherKeyOf(it.teacherAuthUid, it.teacherUserId, it.teacherName)
                        }.distinct()
                        distinctSlotSubjects.size > 1 || (distinctSlotTeachers.size > 1 && !config.allowTeamTeaching)
                    }
                }

            val myConflicts = doubleBookedSlots + classOverlapSlots

            val status = when {
                myConflicts > 0 -> TeacherAllocationStatus.CONFLICT
                allocatedWeekly > maxWeekly || scheduledWeekly > maxWeekly -> TeacherAllocationStatus.OVERLOAD
                myMappings.isEmpty() && myCt.isEmpty() -> TeacherAllocationStatus.UNASSIGNED
                else -> TeacherAllocationStatus.COMPLETE
            }

            TeacherAllocationSummary(
                teacher = teacher,
                subjectMappings = myMappings,
                classTeacherAssignments = myCt,
                distinctSubjects = distinctSubj,
                distinctClassSections = distinctCs,
                allocatedPeriodsPerWeek = allocatedWeekly,
                scheduledPeriodsPerWeek = scheduledWeekly,
                maxPeriodsPerWeek = maxWeekly,
                conflictCount = myConflicts,
                reviewRequiredCount = reviewCount,
                status = status
            )
        }.sortedWith(
            compareBy<TeacherAllocationSummary> {
                when (it.status) {
                    TeacherAllocationStatus.CONFLICT -> 0
                    TeacherAllocationStatus.OVERLOAD -> 1
                    TeacherAllocationStatus.UNASSIGNED -> 2
                    TeacherAllocationStatus.INCOMPLETE -> 3
                    TeacherAllocationStatus.COMPLETE -> 4
                }
            }.thenBy { it.teacher.fullName.lowercase(Locale.ROOT) }
        )

        val totalAllocated = activeMappings.sumOf { it.periodsPerWeek.coerceAtLeast(0) }
        val totalUnallocated = activeMappings.sumOf { m ->
            val mTokens = teacherTokens(m.teacherUserId, m.teacherAuthUid, m.teacherName, m.teacherEmail)
            val mCs = classSectionKey(m.className, m.section)
            val mSubjKey = normalizeSubjectKey(m.subjectName)
            val scheduled = timetableEntries.count { e ->
                classSectionKey(e.className, e.section) == mCs &&
                    normalizeSubjectKey(e.subjectName) == mSubjKey &&
                    sameTeacher(teacherTokens(e.teacherUserId, e.teacherAuthUid, e.teacherName), mTokens)
            }
            (m.periodsPerWeek - scheduled).coerceAtLeast(0)
        }

        return AllocationDashboardMetrics(
            totalTeachers = summaries.size,
            assignedTeachers = summaries.count { it.subjectMappings.isNotEmpty() || it.classTeacherAssignments.isNotEmpty() },
            unassignedTeachers = summaries.count { it.subjectMappings.isEmpty() && it.classTeacherAssignments.isEmpty() },
            multiSubjectTeachers = summaries.count { it.isMultiSubject },
            multiClassTeachers = summaries.count { it.isMultiClass },
            totalClassSectionsCovered = activeMappings.map { classSectionKey(it.className, it.section) }.distinct().size,
            totalActiveMappings = activeMappings.size,
            totalAllocatedPeriodsPerWeek = totalAllocated,
            totalScheduledPeriodsPerWeek = timetableEntries.size,
            totalUnallocatedPeriods = totalUnallocated,
            timetableConflictsCount = allRealConflicts.size,
            reviewRequiredSlotsCount = timetableEntries.count { it.needsSyncReview },
            teacherSummaries = summaries
        )
    }
}
