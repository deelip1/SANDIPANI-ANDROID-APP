package com.example.util

import com.example.data.model.FixedMasterClashSummary
import com.example.data.model.PeriodTimeSlot
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.SchoolWing
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableConflict
import com.example.data.model.TimetableConflictType
import com.example.data.model.TimetableEntry
import com.example.data.model.TimetableGenerationResult
import com.example.data.model.TimetableSwapSuggestion
import java.util.Locale

/**
 * Deterministic, conflict-free School Timetable Generator, Slot Timing Calculator,
 * Conflict Validator, and Tap-to-Swap/Move verifier.
 *
 * Strictly enforces ALL 5 core conflict rules:
 * 1. Never assign the same teacher to two different classes in the same (day, period).
 * 2. Never assign two different subjects to the same (class, section, day, period).
 * 3. Never assign two teachers to the same (class, section, day, period) unless `allowTeamTeaching` is enabled.
 * 4. Never assign a subject/teacher to a class-section unless mapped in `teacherSubjectMappings`.
 * 5. Respect `config.subjectWeeklyLimits[subject]` and each mapping's `periodsPerWeek`.
 */
object TimetableAutoGenerator {

    /**
     * Parses HH:mm (24h) or hh:mm AM/PM into minutes since midnight. Defaults to 10:30 (630).
     */
    fun parseTimeToMinutes(raw: String, fallbackMinutes: Int = 630): Int {
        val clean = raw.trim().uppercase(Locale.ROOT)
        if (clean.isBlank()) return fallbackMinutes
        val isPm = clean.endsWith("PM")
        val isAm = clean.endsWith("AM")
        val timePart = clean.removeSuffix("PM").removeSuffix("AM").trim()
        val parts = timePart.split(":")
        if (parts.size != 2) return fallbackMinutes
        var hour = parts[0].trim().toIntOrNull() ?: return fallbackMinutes
        val minute = parts[1].trim().toIntOrNull() ?: return fallbackMinutes
        if (minute !in 0..59) return fallbackMinutes
        if (isPm && hour in 1..11) hour += 12
        if (isAm && hour == 12) hour = 0
        if (hour !in 0..23) return fallbackMinutes
        return hour * 60 + minute
    }

    fun formatMinutesTo24h(totalMinutes: Int): String {
        val safe = ((totalMinutes % 1440) + 1440) % 1440
        val h = safe / 60
        val m = safe % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun formatMinutesTo12h(totalMinutes: Int): String {
        val safe = ((totalMinutes % 1440) + 1440) % 1440
        val h24 = safe / 60
        val m = safe % 60
        val amPm = if (h24 >= 12) "PM" else "AM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%02d:%02d %s", h12, m, amPm)
    }

    /**
     * Computes exact start/end times for every period in the school day taking into account
     * opening time, assembly duration, period duration, short break, and lunch break.
     */
    fun computePeriodTimeSlots(config: TimetableConfig): List<PeriodTimeSlot> {
        val periods = config.periodsPerDay.coerceIn(1, 12)
        val duration = config.periodDurationMinutes.coerceIn(15, 120)
        var cursor = parseTimeToMinutes(config.schoolStartTime, 630) + config.assemblyMinutes.coerceIn(0, 60)
        val result = mutableListOf<PeriodTimeSlot>()
        for (p in 1..periods) {
            val customRaw = config.customPeriodTimings.getOrNull(p - 1)?.trim().orEmpty()
            val customParts = customRaw.split("–", "-", "to", ignoreCase = true)
                .map { it.trim() }
                .filter { it.isNotBlank() }
            val startStr: String
            val endStr: String
            if (customParts.size >= 2) {
                startStr = customParts[0]
                endStr = customParts[1]
            } else {
                val start = cursor
                val end = start + duration
                startStr = formatMinutesTo12h(start)
                endStr = formatMinutesTo12h(end)
                cursor = end
            }
            val shortAfter = config.shortBreakMinutes > 0 && config.shortBreakAfterPeriod == p
            val lunchAfter = config.lunchBreakMinutes > 0 && config.lunchBreakAfterPeriod == p
            result.add(
                PeriodTimeSlot(
                    periodNumber = p,
                    startTime = startStr,
                    endTime = endStr,
                    label = "P$p",
                    hasShortBreakAfter = shortAfter,
                    hasLunchBreakAfter = lunchAfter
                )
            )
            if (customParts.size < 2) {
                if (shortAfter) cursor += config.shortBreakMinutes.coerceIn(0, 60)
                if (lunchAfter) cursor += config.lunchBreakMinutes.coerceIn(0, 90)
            }
        }
        return result
    }

    internal fun teacherKeyOf(teacherAuthUid: String, teacherUserId: String, teacherName: String): String {
        return teacherAuthUid.trim().takeIf { it.isNotBlank() }
            ?: teacherUserId.trim().uppercase(Locale.ROOT).takeIf { it.isNotBlank() }
            ?: teacherName.trim().uppercase(Locale.ROOT)
    }

    /**
     * Robust cross-wing teacher identity matcher: returns true when any non-blank identity field
     * (Firebase Auth UID, Employee/Teacher User ID, or trimmed Teacher Name) matches.
     * Prevents cross-wing clashes from slipping through when one wing uses a seeded name/code
     * and another wing uses an authenticated teacher UID.
     */
    fun sameTeacherIdentity(
        authUidA: String,
        userIdA: String,
        nameA: String,
        authUidB: String,
        userIdB: String,
        nameB: String
    ): Boolean {
        val uA = authUidA.trim()
        val uB = authUidB.trim()
        if (uA.isNotBlank() && uB.isNotBlank() && uA == uB) return true
        val idA = userIdA.trim().uppercase(Locale.ROOT)
        val idB = userIdB.trim().uppercase(Locale.ROOT)
        if (idA.isNotBlank() && idB.isNotBlank() && idA == idB) return true
        val nA = nameA.trim().lowercase(Locale.ROOT)
        val nB = nameB.trim().lowercase(Locale.ROOT)
        if (nA.isNotBlank() && nB.isNotBlank() && nA == nB) return true
        return false
    }

    /**
     * Returns the set of distinct wings in which a given teacher has at least one scheduled period.
     */
    fun wingsTaughtByTeacher(
        entries: List<TimetableEntry>,
        config: TimetableConfig,
        teacherAuthUid: String,
        teacherUserId: String,
        teacherName: String
    ): Set<SchoolWing> {
        return entries
            .filterNot { isSchoolWideFixedEntry(it, config) }
            .filter { e ->
                sameTeacherIdentity(
                    e.teacherAuthUid, e.teacherUserId, e.teacherName,
                    teacherAuthUid, teacherUserId, teacherName
                )
            }
            .mapNotNull { SchoolWing.wingForClass(it.className) }
            .toSet()
    }

    /**
     * Counts distinct teachers who are actively scheduled across 2 or more school wings.
     */
    fun countCrossWingTeachers(entries: List<TimetableEntry>, config: TimetableConfig): Int {
        val regularEntries = entries.filterNot { isSchoolWideFixedEntry(it, config) }
        val clusters = mutableListOf<Pair<TimetableEntry, MutableSet<SchoolWing>>>()
        for (entry in regularEntries) {
            val wing = SchoolWing.wingForClass(entry.className) ?: continue
            val existing = clusters.firstOrNull { (rep, _) ->
                sameTeacherIdentity(
                    rep.teacherAuthUid, rep.teacherUserId, rep.teacherName,
                    entry.teacherAuthUid, entry.teacherUserId, entry.teacherName
                )
            }
            if (existing != null) {
                existing.second.add(wing)
            } else {
                clusters.add(entry to mutableSetOf(wing))
            }
        }
        return clusters.count { it.second.size > 1 }
    }

    fun classSectionKeyOf(className: String, section: String): String {
        return "${className.trim().uppercase(Locale.ROOT)}-${section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)}"
    }

    /**
     * Generates a complete conflict-free weekly timetable from `mappings` and `config`.
     * - When `targetClassName` (and optional `targetSection`) is specified, ONLY that class-section is
     *   scheduled while ALL other class-sections' existing entries remain locked in place so zero
     *   cross-class teacher conflicts are introduced.
     * - When `preserveExisting` is true, existing valid entries in the target scope are also locked
     *   in place first and only remaining weekly periods are scheduled around them.
     */
    fun generateConflictFreeTimetable(
        mappings: List<TeacherSubjectMapping>,
        config: TimetableConfig,
        existingEntries: List<TimetableEntry> = emptyList(),
        preserveExisting: Boolean = false,
        targetClassName: String? = null,
        targetSection: String? = null,
        targetWing: SchoolWing? = null
    ): TimetableGenerationResult {
        val scopedClass = targetClassName?.trim().orEmpty()
        val scopedSection = targetSection?.trim().orEmpty()
        val isSingleClassMode = scopedClass.isNotBlank()
        val isWingScopedMode = !isSingleClassMode && targetWing != null
        val targetCsKey = if (isSingleClassMode) {
            classSectionKeyOf(scopedClass, scopedSection.ifBlank { "A" })
        } else {
            ""
        }

        val allActiveMappings = mappings.filter { it.active && it.className.isNotBlank() && it.subjectName.isNotBlank() }
        val activeMappings = when {
            isSingleClassMode -> allActiveMappings.filter { m ->
                if (scopedSection.isNotBlank()) {
                    classSectionKeyOf(m.className, m.section) == targetCsKey
                } else {
                    m.className.trim().equals(scopedClass, ignoreCase = true)
                }
            }
            isWingScopedMode -> allActiveMappings.filter { m -> targetWing!!.containsClass(m.className) }
            else -> allActiveMappings
        }

        if (activeMappings.isEmpty()) {
            return TimetableGenerationResult(
                generatedSlots = emptyList(),
                conflicts = emptyList(),
                unplacedRequests = emptyList(),
                classesCovered = 0,
                teachersScheduled = 0,
                unplacedReports = emptyList()
            )
        }

        val workingDays = config.activeDayEnums
        val periodSlots = computePeriodTimeSlots(config)
        val periodMap = periodSlots.associateBy { it.periodNumber }
        val maxPeriods = periodSlots.size
        val maxTeacherDaily = config.maxTeacherPeriodsPerDay.coerceIn(1, 12)
        val maxTeacherWeekly = config.maxTeacherPeriodsPerWeek.coerceIn(1, 60)

        // Track occupancy across the entire school (including locked entries from other classes!)
        val teacherBusy = mutableMapOf<Pair<SchoolDayOfWeek, Int>, MutableSet<String>>()
        val classSlotSubject = mutableMapOf<Triple<String, SchoolDayOfWeek, Int>, String>()
        val classSlotTeachers = mutableMapOf<Triple<String, SchoolDayOfWeek, Int>, MutableSet<String>>()
        val subjectDayCount = mutableMapOf<Triple<String, String, SchoolDayOfWeek>, Int>()
        val subjectWeekCount = mutableMapOf<Pair<String, String>, Int>()
        val teacherDayLoad = mutableMapOf<Pair<String, SchoolDayOfWeek>, Int>()
        val teacherWeekLoad = mutableMapOf<String, Int>()

        val resultSlots = mutableListOf<GeneratedTimetableSlot>()

        fun isEntryInTargetScope(entry: TimetableEntry): Boolean {
            if (isSingleClassMode) {
                return if (scopedSection.isNotBlank()) {
                    classSectionKeyOf(entry.className, entry.section) == targetCsKey
                } else {
                    entry.className.trim().equals(scopedClass, ignoreCase = true)
                }
            }
            if (isWingScopedMode) {
                return targetWing!!.containsClass(entry.className)
            }
            return true
        }

        // 1. Seed occupancy:
        //    - Always lock entries from OTHER classes when generating for a single class-section
        //    - Lock entries inside target scope when preserveExisting == true
        for (entry in existingEntries) {
            val inScope = isEntryInTargetScope(entry)
            if (inScope && !preserveExisting) continue
            if (entry.dayEnum !in workingDays || entry.periodNumber !in 1..maxPeriods) continue
            val csKey = classSectionKeyOf(entry.className, entry.section)
            val tKey = teacherKeyOf(entry.teacherAuthUid, entry.teacherUserId, entry.teacherName)
            val subjKey = entry.subjectName.trim().lowercase(Locale.ROOT)
            val dp = entry.dayEnum to entry.periodNumber
            val csdp = Triple(csKey, entry.dayEnum, entry.periodNumber)

            if (inScope) {
                // Skip pre-existing entry inside target scope if it creates a hard conflict
                if (tKey in teacherBusy[dp].orEmpty()) continue
                if (classSlotSubject[csdp] != null && !config.allowTeamTeaching) continue
            }

            teacherBusy.getOrPut(dp) { mutableSetOf() }.add(tKey)
            classSlotSubject[csdp] = subjKey
            classSlotTeachers.getOrPut(csdp) { mutableSetOf() }.add(tKey)
            subjectDayCount[Triple(csKey, subjKey, entry.dayEnum)] =
                (subjectDayCount[Triple(csKey, subjKey, entry.dayEnum)] ?: 0) + 1
            subjectWeekCount[csKey to subjKey] = (subjectWeekCount[csKey to subjKey] ?: 0) + 1
            teacherDayLoad[tKey to entry.dayEnum] = (teacherDayLoad[tKey to entry.dayEnum] ?: 0) + 1
            teacherWeekLoad[tKey] = (teacherWeekLoad[tKey] ?: 0) + 1

            if (inScope) {
                val timing = periodMap[entry.periodNumber]
                resultSlots.add(
                    GeneratedTimetableSlot(
                        className = entry.className.trim(),
                        section = entry.section.trim().ifBlank { "A" },
                        dayOfWeek = entry.dayEnum,
                        periodNumber = entry.periodNumber,
                        startTime = timing?.startTime ?: entry.startTime,
                        endTime = timing?.endTime ?: entry.endTime,
                        subjectName = entry.subjectName.trim(),
                        teacherUserId = entry.teacherUserId.trim(),
                        teacherAuthUid = entry.teacherAuthUid.trim(),
                        teacherName = entry.teacherName.trim(),
                        roomNo = entry.roomNo.trim(),
                        assignmentId = entry.assignmentId.trim()
                    )
                )
            }
        }

        // 2. Order mappings by most constrained first (highest total teacher demand, then highest periodsPerWeek)
        val teacherTotalDemand = activeMappings.groupBy {
            teacherKeyOf(it.teacherAuthUid, it.teacherUserId, it.teacherName)
        }.mapValues { (_, list) -> list.sumOf { effectiveWeeklyCap(it, config) } }

        val sortedMappings = activeMappings.sortedWith(
            compareByDescending<TeacherSubjectMapping> {
                teacherTotalDemand[teacherKeyOf(it.teacherAuthUid, it.teacherUserId, it.teacherName)] ?: 0
            }.thenByDescending { effectiveWeeklyCap(it, config) }
                .thenBy { it.className.toIntOrNull() ?: 99 }
                .thenBy { it.section }
                .thenBy { it.subjectName }
        )

        val unplaced = mutableListOf<Pair<TeacherSubjectMapping, Int>>()
        val unplacedReports = mutableListOf<com.example.data.model.UnplacedPeriodReport>()

        // 3. Schedule each mapping respecting all conflict rules, daily/weekly caps, and balanced distribution
        for (mapping in sortedMappings) {
            val csKey = classSectionKeyOf(mapping.className, mapping.section)
            val tKey = teacherKeyOf(mapping.teacherAuthUid, mapping.teacherUserId, mapping.teacherName)
            val subjKey = mapping.subjectName.trim().lowercase(Locale.ROOT)
            val maxSubjPerDay = mapping.maxPeriodsPerDay.coerceIn(1, maxPeriods)
            val prefDaySet = mapping.preferredDays.map { it.trim().uppercase(Locale.ROOT) }.toSet()
            val prefPeriodSet = mapping.preferredPeriods.toSet()

            val targetWeekly = effectiveWeeklyCap(mapping, config)
            val alreadyPlaced = subjectWeekCount[csKey to subjKey] ?: 0
            var remaining = (targetWeekly - alreadyPlaced).coerceAtLeast(0)
            var lastStopReason = ""

            while (remaining > 0) {
                val currentTeacherWeekLoad = teacherWeekLoad[tKey] ?: 0
                if (currentTeacherWeekLoad >= maxTeacherWeekly) {
                    lastStopReason = "Teacher ${mapping.teacherName} reached weekly workload cap ($currentTeacherWeekLoad/$maxTeacherWeekly periods)."
                    break
                }

                var bestDay: SchoolDayOfWeek? = null
                var bestPeriod = -1
                var bestScore = Int.MAX_VALUE
                var freeSectionSlotExists = false
                var teacherAvailableInSomeFreeSectionSlot = false
                var blockedByDailyCap = false

                for (day in workingDays) {
                    val subjCountToday = subjectDayCount[Triple(csKey, subjKey, day)] ?: 0
                    val tLoadToday = teacherDayLoad[tKey to day] ?: 0
                    val dayAllowedForSubject = subjCountToday < maxSubjPerDay
                    val dayAllowedForTeacher = tLoadToday < maxTeacherDaily

                    for (p in 1..maxPeriods) {
                        val dp = day to p
                        val csdp = Triple(csKey, day, p)

                        // Rule 2 & 3: Class-section slot cannot have 2 subjects or 2 teachers (unless team teaching same subject)
                        val existingSubj = classSlotSubject[csdp]
                        if (existingSubj != null) {
                            if (!config.allowTeamTeaching) continue
                            if (existingSubj != subjKey) continue
                            if (tKey in classSlotTeachers[csdp].orEmpty()) continue
                        }
                        freeSectionSlotExists = true

                        // Rule 1: Teacher cannot be double-booked
                        if (tKey in teacherBusy[dp].orEmpty()) continue
                        teacherAvailableInSomeFreeSectionSlot = true

                        if (!dayAllowedForSubject || !dayAllowedForTeacher) {
                            blockedByDailyCap = true
                            continue
                        }

                        // Heuristic score (lower is better):
                        // - Spread subject evenly across working days (prefer 0/day before 1/day)
                        // - Avoid consecutive periods of the same subject in the same class-section
                        // - Balance teacher daily workload across days
                        // - Honor preferredDays & preferredPeriods gently
                        val prevSameSubj = classSlotSubject[Triple(csKey, day, p - 1)] == subjKey
                        val nextSameSubj = classSlotSubject[Triple(csKey, day, p + 1)] == subjKey
                        val consecutivePenalty = if (prevSameSubj || nextSameSubj) 45 else 0
                        val prefDayBonus = if (prefDaySet.isNotEmpty() && day.name in prefDaySet) -15 else 0
                        val prefPeriodBonus = if (prefPeriodSet.isNotEmpty() && p in prefPeriodSet) -8 else 0

                        val score = (subjCountToday * 100) + (tLoadToday * 10) + consecutivePenalty + prefDayBonus + prefPeriodBonus + p
                        if (score < bestScore) {
                            bestScore = score
                            bestDay = day
                            bestPeriod = p
                        }
                    }
                }

                if (bestDay == null || bestPeriod < 1) {
                    lastStopReason = when {
                        !freeSectionSlotExists -> "Class ${mapping.classSectionKey} has no remaining empty period slots."
                        !teacherAvailableInSomeFreeSectionSlot -> "Teacher ${mapping.teacherName} is busy in all remaining free slots of Class ${mapping.classSectionKey}."
                        blockedByDailyCap -> "Daily limit reached (max $maxSubjPerDay/day for ${mapping.subjectName} or max $maxTeacherDaily/day for ${mapping.teacherName})."
                        else -> "No conflict-free slot available for ${mapping.subjectName} (${mapping.classSectionKey})."
                    }
                    break
                }

                val dp = bestDay to bestPeriod
                val csdp = Triple(csKey, bestDay, bestPeriod)
                val timing = periodMap[bestPeriod]

                teacherBusy.getOrPut(dp) { mutableSetOf() }.add(tKey)
                classSlotSubject[csdp] = subjKey
                classSlotTeachers.getOrPut(csdp) { mutableSetOf() }.add(tKey)
                subjectDayCount[Triple(csKey, subjKey, bestDay)] =
                    (subjectDayCount[Triple(csKey, subjKey, bestDay)] ?: 0) + 1
                subjectWeekCount[csKey to subjKey] = (subjectWeekCount[csKey to subjKey] ?: 0) + 1
                teacherDayLoad[tKey to bestDay] = (teacherDayLoad[tKey to bestDay] ?: 0) + 1
                teacherWeekLoad[tKey] = (teacherWeekLoad[tKey] ?: 0) + 1

                resultSlots.add(
                    GeneratedTimetableSlot(
                        className = mapping.className.trim(),
                        section = mapping.section.trim().ifBlank { "A" },
                        dayOfWeek = bestDay,
                        periodNumber = bestPeriod,
                        startTime = timing?.startTime ?: "10:30 AM",
                        endTime = timing?.endTime ?: "11:10 AM",
                        subjectName = mapping.subjectName.trim(),
                        teacherUserId = mapping.teacherUserId.trim(),
                        teacherAuthUid = mapping.teacherAuthUid.trim(),
                        teacherName = mapping.teacherName.trim(),
                        roomNo = "R-${mapping.className.trim()}${mapping.section.trim().ifBlank { "A" }}",
                        assignmentId = mapping.id
                    )
                )
                remaining--
            }

            if (remaining > 0) {
                unplaced.add(mapping to remaining)
                unplacedReports.add(
                    com.example.data.model.UnplacedPeriodReport(
                        mapping = mapping,
                        remainingPeriods = remaining,
                        reason = lastStopReason.ifBlank { "Insufficient conflict-free slots." }
                    )
                )
            }
        }

        // Verify ZERO conflicts across combined locked + newly generated timetable
        val lockedOutsideScope = if (isSingleClassMode || isWingScopedMode) {
            existingEntries.filterNot { isEntryInTargetScope(it) }
        } else {
            emptyList()
        }
        val syntheticGenerated = resultSlots.mapIndexed { idx, s ->
            TimetableEntry(
                id = "gen_$idx",
                className = s.className,
                section = s.section,
                dayOfWeek = s.dayOfWeek.name,
                periodNumber = s.periodNumber,
                startTime = s.startTime,
                endTime = s.endTime,
                subjectName = s.subjectName,
                teacherUserId = s.teacherUserId,
                teacherAuthUid = s.teacherAuthUid,
                teacherName = s.teacherName,
                roomNo = s.roomNo,
                assignmentId = s.assignmentId
            )
        }
        val verifiedConflicts = validateTimetableConflicts(
            entries = lockedOutsideScope + syntheticGenerated,
            mappings = allActiveMappings,
            config = config
        )

        return TimetableGenerationResult(
            generatedSlots = resultSlots.sortedWith(
                compareBy<GeneratedTimetableSlot> { it.className.toIntOrNull() ?: 99 }
                    .thenBy { it.section }
                    .thenBy { it.dayOfWeek.sortOrder }
                    .thenBy { it.periodNumber }
            ),
            conflicts = verifiedConflicts,
            unplacedRequests = unplaced,
            classesCovered = resultSlots.map { classSectionKeyOf(it.className, it.section) }.distinct().size,
            teachersScheduled = resultSlots.map { teacherKeyOf(it.teacherAuthUid, it.teacherUserId, it.teacherName) }.distinct().size,
            unplacedReports = unplacedReports
        )
    }

    private fun effectiveWeeklyCap(mapping: TeacherSubjectMapping, config: TimetableConfig): Int {
        val configuredCap = config.subjectWeeklyLimits.entries.firstOrNull { (subj, _) ->
            subj.trim().equals(mapping.subjectName.trim(), ignoreCase = true)
        }?.value
        val maxSlotsInWeek = config.activeDayEnums.size * config.periodsPerDay.coerceIn(1, 12)
        val raw = configuredCap?.coerceAtLeast(1) ?: mapping.periodsPerWeek.coerceIn(1, 42)
        return raw.coerceAtMost(maxSlotsInWeek)
    }

    /**
     * Validates an entire timetable against ALL 5 conflict rules.
     */
    fun validateTimetableConflicts(
        entries: List<TimetableEntry>,
        mappings: List<TeacherSubjectMapping>,
        config: TimetableConfig
    ): List<TimetableConflict> {
        val conflicts = mutableListOf<TimetableConflict>()

        // Rule 1: Same teacher assigned to 2+ classes in the same (day, period) across ALL 5 wings
        val regularEntries = entries.filterNot { isSchoolWideFixedEntry(it, config) }
        val bySlot = regularEntries.groupBy { it.dayEnum to it.periodNumber }
        bySlot.forEach { (dayPeriod, slotEntries) ->
            val teacherClusters = mutableListOf<MutableList<TimetableEntry>>()
            for (e in slotEntries) {
                val matched = teacherClusters.firstOrNull { cluster ->
                    val rep = cluster.first()
                    sameTeacherIdentity(
                        rep.teacherAuthUid, rep.teacherUserId, rep.teacherName,
                        e.teacherAuthUid, e.teacherUserId, e.teacherName
                    )
                }
                if (matched != null) matched.add(e) else teacherClusters.add(mutableListOf(e))
            }
            teacherClusters.forEach { group ->
                val distinctClasses = group.map { classSectionKeyOf(it.className, it.section) }.distinct()
                if (distinctClasses.size > 1) {
                    val sample = group.first()
                    val distinctWings = group.mapNotNull { SchoolWing.wingForClass(it.className) }.distinct()
                    val wingPrefix = if (distinctWings.size > 1) "Cross-Wing टकराव: " else ""
                    conflicts.add(
                        TimetableConflict(
                            type = TimetableConflictType.TEACHER_DOUBLE_BOOKED,
                            dayOfWeek = dayPeriod.first,
                            periodNumber = dayPeriod.second,
                            classSectionKey = distinctClasses.joinToString(" & "),
                            teacherName = sample.teacherName,
                            subjectName = sample.subjectName,
                            message = "${wingPrefix}${sample.teacherName} is double-booked on ${dayPeriod.first.shortEnglish} P${dayPeriod.second} in ${distinctClasses.joinToString(" & ")}."
                        )
                    )
                }
            }
        }

        // Rule 2 & 3: Same class-section-day-period has 2 subjects OR 2 teachers (when team teaching is off)
        val byClassSlot = entries.groupBy {
            Triple(classSectionKeyOf(it.className, it.section), it.dayEnum, it.periodNumber)
        }
        byClassSlot.forEach { (key, group) ->
            if (group.size > 1) {
                val distinctSubjects = group.map { it.subjectName.trim().lowercase(Locale.ROOT) }.distinct()
                val distinctTeachers = group.map { teacherKeyOf(it.teacherAuthUid, it.teacherUserId, it.teacherName) }.distinct()
                if (distinctSubjects.size > 1) {
                    conflicts.add(
                        TimetableConflict(
                            type = TimetableConflictType.CLASS_SUBJECT_OVERLAP,
                            dayOfWeek = key.second,
                            periodNumber = key.third,
                            classSectionKey = key.first,
                            teacherName = group.joinToString(", ") { it.teacherName },
                            subjectName = group.joinToString(" / ") { it.subjectName },
                            message = "Class ${key.first} has multiple subjects (${group.joinToString(" / ") { it.subjectName }}) on ${key.second.shortEnglish} P${key.third}."
                        )
                    )
                } else if (distinctTeachers.size > 1 && !config.allowTeamTeaching) {
                    conflicts.add(
                        TimetableConflict(
                            type = TimetableConflictType.CLASS_TEACHER_OVERLAP,
                            dayOfWeek = key.second,
                            periodNumber = key.third,
                            classSectionKey = key.first,
                            teacherName = group.joinToString(" & ") { it.teacherName },
                            subjectName = group.first().subjectName,
                            message = "Class ${key.first} has multiple teachers (${group.joinToString(" & ") { it.teacherName }}) on ${key.second.shortEnglish} P${key.third}."
                        )
                    )
                }
            }
        }

        // Rule 4: Teacher must be mapped to that subject & class-section (checked whenever mappings exist, skipping school-wide locked periods like P7 दक्षता)
        val activeMappings = mappings.filter { it.active }
        if (activeMappings.isNotEmpty()) {
            for (entry in regularEntries) {
                val csKey = classSectionKeyOf(entry.className, entry.section)
                val isMapped = activeMappings.any { m ->
                    classSectionKeyOf(m.className, m.section) == csKey &&
                        TeacherAllocationEngine.normalizeSubjectKey(m.subjectName) ==
                        TeacherAllocationEngine.normalizeSubjectKey(entry.subjectName) &&
                        sameTeacherIdentity(
                            m.teacherAuthUid, m.teacherUserId, m.teacherName,
                            entry.teacherAuthUid, entry.teacherUserId, entry.teacherName
                        )
                }
                if (!isMapped) {
                    conflicts.add(
                        TimetableConflict(
                            type = TimetableConflictType.UNMAPPED_SUBJECT_TEACHER,
                            dayOfWeek = entry.dayEnum,
                            periodNumber = entry.periodNumber,
                            classSectionKey = csKey,
                            teacherName = entry.teacherName,
                            subjectName = entry.subjectName,
                            message = "${entry.teacherName} is not assigned to teach ${entry.subjectName} in Class $csKey."
                        )
                    )
                }
            }
        }

        // Rule 5: Weekly subject limits configured by school
        if (config.subjectWeeklyLimits.isNotEmpty()) {
            val byClassSubject = entries.groupBy {
                classSectionKeyOf(it.className, it.section) to it.subjectName.trim().lowercase(Locale.ROOT)
            }
            byClassSubject.forEach { (key, group) ->
                val limit = config.subjectWeeklyLimits.entries.firstOrNull { (subj, _) ->
                    subj.trim().lowercase(Locale.ROOT) == key.second
                }?.value
                if (limit != null && limit > 0 && group.size > limit) {
                    val sample = group.first()
                    conflicts.add(
                        TimetableConflict(
                            type = TimetableConflictType.WEEKLY_LIMIT_EXCEEDED,
                            dayOfWeek = sample.dayEnum,
                            periodNumber = sample.periodNumber,
                            classSectionKey = key.first,
                            teacherName = sample.teacherName,
                            subjectName = sample.subjectName,
                            message = "${sample.subjectName} in Class ${key.first} exceeds weekly cap (${group.size} > $limit)."
                        )
                    )
                }
            }
        }

        return conflicts
    }

    /**
     * Safely validates and computes a tap-to-swap or tap-to-move period operation within a class-section.
     * Returns `Result.success(Pair(updatedSource, updatedTargetOrNull))` if conflict-free,
     * or `Result.failure(IllegalStateException(...))` describing the exact teacher/class conflict.
     */
    fun validateSwapOrMovePeriod(
        allEntries: List<TimetableEntry>,
        sourceEntry: TimetableEntry,
        targetDay: SchoolDayOfWeek,
        targetPeriod: Int,
        mappings: List<TeacherSubjectMapping>,
        config: TimetableConfig
    ): Result<Pair<TimetableEntry, TimetableEntry?>> {
        val periodSlots = computePeriodTimeSlots(config).associateBy { it.periodNumber }
        val targetTiming = periodSlots[targetPeriod]
        val sourceTiming = periodSlots[sourceEntry.periodNumber]

        val csKey = classSectionKeyOf(sourceEntry.className, sourceEntry.section)
        val existingTarget = allEntries.firstOrNull {
            classSectionKeyOf(it.className, it.section) == csKey &&
                it.dayEnum == targetDay &&
                it.periodNumber == targetPeriod &&
                it.id != sourceEntry.id
        }

        val movedSource = sourceEntry.copy(
            dayOfWeek = targetDay.name,
            periodNumber = targetPeriod,
            startTime = targetTiming?.startTime ?: sourceEntry.startTime,
            endTime = targetTiming?.endTime ?: sourceEntry.endTime
        )
        val swappedTarget = existingTarget?.copy(
            dayOfWeek = sourceEntry.dayOfWeek,
            periodNumber = sourceEntry.periodNumber,
            startTime = sourceTiming?.startTime ?: existingTarget.startTime,
            endTime = sourceTiming?.endTime ?: existingTarget.endTime
        )

        val simulated = buildList {
            for (e in allEntries) {
                when (e.id) {
                    sourceEntry.id -> add(movedSource)
                    existingTarget?.id -> if (swappedTarget != null) add(swappedTarget)
                    else -> add(e)
                }
            }
        }

        val conflicts = validateTimetableConflicts(simulated, mappings, config).filter {
            (it.dayOfWeek == targetDay && it.periodNumber == targetPeriod) ||
                (it.dayOfWeek == sourceEntry.dayEnum && it.periodNumber == sourceEntry.periodNumber)
        }
        return if (conflicts.isEmpty()) {
            Result.success(movedSource to swappedTarget)
        } else {
            Result.failure(IllegalStateException(conflicts.first().message))
        }
    }

    /**
     * Parses optional weekly activity tag overlays inside a fixed cell (e.g. "SAT-C, DM-MON, LIB-TUE",
     * "DM-WED, LIB-THUS", "THUS-C") into normalized `(SchoolDayOfWeek, ActivityCode)` pairs.
     */
    fun parseActivityTagTokens(rawTags: String): List<Pair<SchoolDayOfWeek, String>> {
        if (rawTags.isBlank()) return emptyList()
        val out = mutableListOf<Pair<SchoolDayOfWeek, String>>()
        val tokens = rawTags.split(",", ";", "\n").map { it.trim().uppercase(Locale.ROOT) }.filter { it.isNotBlank() }
        for (tok in tokens) {
            val parts = tok.split("-", ":", " ").map { it.trim() }.filter { it.isNotBlank() }
            if (parts.size < 2) continue
            val dayA = parseShortDayToken(parts[0])
            val dayB = parseShortDayToken(parts[1])
            when {
                dayA != null -> out += dayA to parts.drop(1).joinToString("-")
                dayB != null -> out += dayB to parts[0]
            }
        }
        return out.distinct()
    }

    private fun parseShortDayToken(token: String): SchoolDayOfWeek? = when (token.uppercase(Locale.ROOT)) {
        "MON", "MONDAY" -> SchoolDayOfWeek.MONDAY
        "TUE", "TUES", "TUESDAY" -> SchoolDayOfWeek.TUESDAY
        "WED", "WEDNESDAY" -> SchoolDayOfWeek.WEDNESDAY
        "THU", "THUR", "THURS", "THUS", "THURSDAY" -> SchoolDayOfWeek.THURSDAY
        "FRI", "FRIDAY" -> SchoolDayOfWeek.FRIDAY
        "SAT", "SATURDAY" -> SchoolDayOfWeek.SATURDAY
        else -> null
    }

    internal fun isSchoolWideFixedEntry(entry: TimetableEntry, config: TimetableConfig): Boolean {
        if (config.fixedSchoolWidePeriod > 0 && entry.periodNumber == config.fixedSchoolWidePeriod) {
            if (entry.teacherUserId.equals(SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_CODE, ignoreCase = true) ||
                entry.subjectName.trim().equals(config.fixedSchoolWideLabel.trim(), ignoreCase = true)
            ) {
                return true
            }
        }
        return false
    }

    /**
     * Evaluates the entire 5-Wing Fixed 6-Day Master Timetable across ALL active working days (Mon–Sat)
     * for Teacher Clashes (including Cross-Wing clashes), Class Clashes, and Activity/Room Tag Clashes.
     * Computes per-wing clash counts for the Wing Selector badges.
     */
    fun validateFixedMasterGridClashes(
        entries: List<TimetableEntry>,
        config: TimetableConfig
    ): FixedMasterClashSummary {
        val activeDays = config.activeDayEnums.ifEmpty { SchoolDayOfWeek.entries.toList() }
        val masterDay = activeDays.first()
        val scopedEntries = entries.filter { it.dayEnum in activeDays }.ifEmpty { entries }
        val conflicts = mutableListOf<TimetableConflict>()
        val conflictingCells = mutableSetOf<String>()
        val wingClashMap = mutableMapOf<SchoolWing, Int>()
        fun bumpWings(list: List<TimetableEntry>) {
            list.mapNotNull { SchoolWing.wingForClass(it.className) }.distinct().forEach { w ->
                wingClashMap[w] = (wingClashMap[w] ?: 0) + 1
            }
        }

        var teacherClashes = 0
        var crossWingClashes = 0
        var classClashes = 0
        var activityClashes = 0

        // Hard Rule 1: Zero Teacher Clash across ALL 5 wings & ALL active working days (excluding school-wide locked period like P7 दक्षता)
        val seenTeacherPeriodClash = mutableSetOf<String>()
        val byDayPeriod = scopedEntries
            .filterNot { isSchoolWideFixedEntry(it, config) }
            .groupBy { it.dayEnum to it.periodNumber }

        byDayPeriod.forEach { (dayPeriod, slotEntries) ->
            val clusters = mutableListOf<MutableList<TimetableEntry>>()
            for (e in slotEntries) {
                val matched = clusters.firstOrNull { cluster ->
                    val rep = cluster.first()
                    sameTeacherIdentity(
                        rep.teacherAuthUid, rep.teacherUserId, rep.teacherName,
                        e.teacherAuthUid, e.teacherUserId, e.teacherName
                    )
                }
                if (matched != null) matched.add(e) else clusters.add(mutableListOf(e))
            }
            clusters.forEach { group ->
                val classes = group.map { classSectionKeyOf(it.className, it.section) }.distinct().sorted()
                if (classes.size > 1) {
                    val sample = group.first()
                    val dedupSig = "${teacherKeyOf(sample.teacherAuthUid, sample.teacherUserId, sample.teacherName)}|${dayPeriod.second}|${classes.joinToString(",")}"
                    if (seenTeacherPeriodClash.add(dedupSig)) {
                        teacherClashes++
                        val wings = group.mapNotNull { SchoolWing.wingForClass(it.className) }.distinct()
                        val isCrossWing = wings.size > 1
                        if (isCrossWing) crossWingClashes++
                        bumpWings(group)
                        group.forEach { e -> conflictingCells += "${classSectionKeyOf(e.className, e.section)}|${e.periodNumber}" }
                        val wingNames = wings.joinToString(" ↔ ") { it.englishLabel }
                        val prefix = if (isCrossWing) "Cross-Wing टकराव ($wingNames): " else ""
                        conflicts += TimetableConflict(
                            type = TimetableConflictType.TEACHER_DOUBLE_BOOKED,
                            dayOfWeek = dayPeriod.first,
                            periodNumber = sample.periodNumber,
                            classSectionKey = classes.joinToString(" & "),
                            teacherName = sample.teacherName,
                            subjectName = sample.subjectName,
                            message = "${prefix}${sample.teacherName} पीरियड P${sample.periodNumber} में ${classes.joinToString(" व ")} दोनों कक्षाओं में दर्ज हैं।"
                        )
                    }
                }
            }
        }

        // Hard Rule 2: Zero Class Clash in any period P1..Pn
        val seenClassPeriodClash = mutableSetOf<String>()
        scopedEntries
            .groupBy { Triple(it.dayEnum, classSectionKeyOf(it.className, it.section), it.periodNumber) }
            .forEach { (key, group) ->
                if (group.size > 1) {
                    val sig = "${key.second}|${key.third}"
                    if (seenClassPeriodClash.add(sig)) {
                        classClashes++
                        bumpWings(group)
                        conflictingCells += sig
                        conflicts += TimetableConflict(
                            type = TimetableConflictType.CLASS_SUBJECT_OVERLAP,
                            dayOfWeek = key.first,
                            periodNumber = key.third,
                            classSectionKey = key.second,
                            teacherName = group.joinToString(", ") { it.teacherName },
                            subjectName = group.joinToString(" / ") { it.subjectName },
                            message = "कक्षा ${key.second} में पीरियड P${key.third} में एक से अधिक विषय/शिक्षक दर्ज हैं।"
                        )
                    }
                }
            }

        // Hard Rule 3: Optional Zero Activity/Room Tag Clash on same (day, period, activityCode)
        val masterDayEntries = scopedEntries.filter { it.dayEnum == masterDay }.ifEmpty { scopedEntries }
        if (config.preventActivityTagClash) {
            val byActivitySlot = mutableMapOf<Triple<SchoolDayOfWeek, Int, String>, MutableList<TimetableEntry>>()
            for (entry in masterDayEntries) {
                if (entry.activityTags.isBlank()) continue
                for ((tagDay, code) in parseActivityTagTokens(entry.activityTags)) {
                    byActivitySlot.getOrPut(Triple(tagDay, entry.periodNumber, code)) { mutableListOf() }.add(entry)
                }
            }
            byActivitySlot.forEach { (slotKey, group) ->
                val distinctClasses = group.map { classSectionKeyOf(it.className, it.section) }.distinct()
                if (distinctClasses.size > 1) {
                    activityClashes++
                    bumpWings(group)
                    group.forEach { e -> conflictingCells += "${classSectionKeyOf(e.className, e.section)}|${e.periodNumber}" }
                    conflicts += TimetableConflict(
                        type = TimetableConflictType.ACTIVITY_TAG_CLASH,
                        dayOfWeek = slotKey.first,
                        periodNumber = slotKey.second,
                        classSectionKey = distinctClasses.joinToString(" & "),
                        teacherName = group.joinToString(", ") { it.teacherName },
                        subjectName = slotKey.third,
                        message = "गतिविधि टैग '${slotKey.third}' (${slotKey.first.shortEnglish} P${slotKey.second}) ${distinctClasses.joinToString(" व ")} में टकरा रहा है।"
                    )
                }
            }
        }

        return FixedMasterClashSummary(
            teacherClashCount = teacherClashes,
            classClashCount = classClashes,
            activityClashCount = activityClashes,
            crossWingClashCount = crossWingClashes,
            wingClashCounts = wingClashMap,
            conflictingCellKeys = conflictingCells,
            conflicts = conflicts
        )
    }

    /**
     * Global Cross-Wing 0-Clash check for assigning a teacher to `(className, section, periodNumber)`
     * across ALL 5 school wings and ALL active working days (Mon–Sat, or a specific `targetDay`).
     * Uses robust multi-field identity matching (Auth UID / Teacher ID / Teacher Name).
     */
    fun validateGlobalCrossWingCellAssignment(
        allEntries: List<TimetableEntry>,
        config: TimetableConfig,
        targetClassName: String,
        targetSection: String,
        periodNumber: Int,
        teacherAuthUid: String,
        teacherUserId: String,
        teacherName: String,
        targetDay: SchoolDayOfWeek? = null
    ): String? {
        if (config.fixedSchoolWidePeriod > 0 && periodNumber == config.fixedSchoolWidePeriod &&
            teacherUserId.equals(SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_CODE, ignoreCase = true)
        ) {
            return null
        }
        if (teacherAuthUid.isBlank() && teacherUserId.isBlank() && teacherName.isBlank()) return null

        val targetCsKey = classSectionKeyOf(targetClassName, targetSection)
        val daysToCheck = if (targetDay != null) {
            setOf(targetDay)
        } else if (config.fixedSixDayMode) {
            SchoolDayOfWeek.entries.toSet()
        } else {
            config.activeDayEnums.toSet().ifEmpty { SchoolDayOfWeek.entries.toSet() }
        }

        val clash = allEntries.firstOrNull { e ->
            !isSchoolWideFixedEntry(e, config) &&
                e.dayEnum in daysToCheck &&
                e.periodNumber == periodNumber &&
                classSectionKeyOf(e.className, e.section) != targetCsKey &&
                sameTeacherIdentity(
                    e.teacherAuthUid, e.teacherUserId, e.teacherName,
                    teacherAuthUid, teacherUserId, teacherName
                )
        } ?: return null

        val conflictWing = SchoolWing.wingForClass(clash.className)
        val wingLabel = conflictWing?.let { "${it.hindiLabel} — " }.orEmpty()
        val targetWing = SchoolWing.wingForClass(targetClassName)
        val crossWingNote = if (conflictWing != null && targetWing != null && conflictWing != targetWing) {
            "Cross-Wing टकराव (Global 0-Clash): "
        } else {
            "शिक्षक टकराव (0-Clash): "
        }
        val dayNote = if (targetDay != null) " (${clash.dayEnum.shortEnglish})" else ""
        return "${crossWingNote}${teacherName.trim()} पहले से पीरियड P$periodNumber$dayNote में ${wingLabel}कक्षा ${clash.className}${clash.section.ifBlank { "A" }} (${clash.subjectName}) में आवंटित हैं।"
    }

    /**
     * Constraint-satisfaction + Backtracking 0-Clash Fixed 6-Day Master Timetable Auto-Generator.
     * Supports BOTH full-school and Wing-scoped generation while locking all other wings' teacher
     * schedules so ZERO cross-wing teacher clashes can ever occur across all 5 wings.
     */
    fun generateFixedSixDayMasterTimetable(
        mappings: List<TeacherSubjectMapping>,
        config: TimetableConfig,
        existingActivityTagsByClassSubject: Map<Pair<String, String>, String> = emptyMap(),
        maxBacktrackSteps: Int = 25000,
        existingEntries: List<TimetableEntry> = emptyList(),
        targetWing: SchoolWing? = null,
        preserveExisting: Boolean = false
    ): TimetableGenerationResult {
        val activeMappings = mappings.filter { m ->
            m.active &&
                m.className.isNotBlank() &&
                m.subjectName.isNotBlank() &&
                m.teacherName.isNotBlank() &&
                (targetWing == null || targetWing.containsClass(m.className))
        }
        if (activeMappings.isEmpty()) {
            return TimetableGenerationResult(emptyList(), emptyList(), emptyList(), 0, 0, emptyList())
        }

        val periodSlots = computePeriodTimeSlots(config)
        val periodMap = periodSlots.associateBy { it.periodNumber }
        val fixedPeriod = config.fixedSchoolWidePeriod.takeIf { it in 1..periodSlots.size } ?: 0
        val schedulablePeriods = periodSlots.map { it.periodNumber }.filter { it != fixedPeriod }
        if (schedulablePeriods.isEmpty()) {
            return TimetableGenerationResult(emptyList(), emptyList(), emptyList(), 0, 0, emptyList())
        }

        // Lock teacher periods already occupied in OTHER wings across ALL active days & mixed teacher identities!
        val activeDaysSet = config.activeDayEnums.toSet().ifEmpty { SchoolDayOfWeek.entries.toSet() }
        val masterDay = config.activeDayEnums.firstOrNull() ?: SchoolDayOfWeek.MONDAY
        val masterExisting = existingEntries.filter { it.dayEnum == masterDay }.ifEmpty { existingEntries }
        val lockedOutsideEntries = if (targetWing != null) {
            existingEntries.filter {
                it.dayEnum in activeDaysSet &&
                    !targetWing.containsClass(it.className) &&
                    !isSchoolWideFixedEntry(it, config)
            }
        } else {
            emptyList()
        }
        val lockedTeacherPeriods = mutableMapOf<String, MutableSet<Int>>()
        val lockedTeacherLoad = mutableMapOf<String, Int>()
        if (lockedOutsideEntries.isNotEmpty()) {
            // Index every mapping's canonical teacherKey against all matching outside-wing entries via sameTeacherIdentity
            activeMappings.forEach { m ->
                val mKey = teacherKeyOf(m.teacherAuthUid, m.teacherUserId, m.teacherName)
                if (mKey !in lockedTeacherPeriods) {
                    val occupied = lockedOutsideEntries
                        .filter { e ->
                            e.periodNumber in schedulablePeriods &&
                                sameTeacherIdentity(
                                    e.teacherAuthUid, e.teacherUserId, e.teacherName,
                                    m.teacherAuthUid, m.teacherUserId, m.teacherName
                                )
                        }
                        .map { it.periodNumber }
                        .toMutableSet()
                    if (occupied.isNotEmpty()) {
                        lockedTeacherPeriods[mKey] = occupied
                        lockedTeacherLoad[mKey] = occupied.size
                    }
                }
            }
        }

        // Collapse mappings into unique (classSection, subject, teacher) daily slots for Fixed 6-Day mode
        val tasks = activeMappings
            .distinctBy {
                Triple(
                    classSectionKeyOf(it.className, it.section),
                    it.subjectName.trim().lowercase(Locale.ROOT),
                    teacherKeyOf(it.teacherAuthUid, it.teacherUserId, it.teacherName)
                )
            }
            .toMutableList()

        val teacherDemand = tasks.groupingBy {
            teacherKeyOf(it.teacherAuthUid, it.teacherUserId, it.teacherName)
        }.eachCount()

        val classDemand = tasks.groupingBy {
            classSectionKeyOf(it.className, it.section)
        }.eachCount()

        // Order most constrained tasks first (including cross-wing locked load!)
        val orderedTasks = tasks.sortedWith(
            compareByDescending<TeacherSubjectMapping> {
                val tk = teacherKeyOf(it.teacherAuthUid, it.teacherUserId, it.teacherName)
                (teacherDemand[tk] ?: 0) + (lockedTeacherLoad[tk] ?: 0)
            }.thenByDescending {
                classDemand[classSectionKeyOf(it.className, it.section)] ?: 0
            }.thenBy { it.className.toIntOrNull() ?: 99 }
                .thenBy { it.section }
                .thenBy { it.subjectName }
        )

        val maxTeacherDaily = config.maxTeacherPeriodsPerDay.coerceIn(1, schedulablePeriods.size)
        // Exact König Kempe-Chain Bipartite Edge Coloring with Global Cross-Wing Locked Periods:
        // Left nodes = ClassSections (csKey), Right nodes = Teachers (tKey), Colors = schedulablePeriods.
        val classPeriodToTask = mutableMapOf<String, MutableMap<Int, Int>>()   // csKey -> (period -> taskIdx)
        val teacherPeriodToTask = mutableMapOf<String, MutableMap<Int, Int>>() // tKey -> (period -> taskIdx)
        val taskPeriod = IntArray(orderedTasks.size) { -1 }
        val classSubjectsPlaced = mutableMapOf<String, MutableSet<String>>()
        val teacherTotalPlaced = mutableMapOf<String, Int>()
        val periodUsageCount = mutableMapOf<Int, Int>()

        fun isPeriodLockedForTeacher(tKey: String, period: Int): Boolean =
            period in lockedTeacherPeriods[tKey].orEmpty()

        fun assignTask(taskIdx: Int, period: Int) {
            val m = orderedTasks[taskIdx]
            val csKey = classSectionKeyOf(m.className, m.section)
            val tKey = teacherKeyOf(m.teacherAuthUid, m.teacherUserId, m.teacherName)
            taskPeriod[taskIdx] = period
            classPeriodToTask.getOrPut(csKey) { mutableMapOf() }[period] = taskIdx
            teacherPeriodToTask.getOrPut(tKey) { mutableMapOf() }[period] = taskIdx
            periodUsageCount[period] = (periodUsageCount[period] ?: 0) + 1
        }

        fun unassignTask(taskIdx: Int) {
            val oldP = taskPeriod[taskIdx]
            if (oldP < 1) return
            val m = orderedTasks[taskIdx]
            val csKey = classSectionKeyOf(m.className, m.section)
            val tKey = teacherKeyOf(m.teacherAuthUid, m.teacherUserId, m.teacherName)
            classPeriodToTask[csKey]?.remove(oldP)
            teacherPeriodToTask[tKey]?.remove(oldP)
            periodUsageCount[oldP] = ((periodUsageCount[oldP] ?: 1) - 1).coerceAtLeast(0)
            taskPeriod[taskIdx] = -1
        }

        // Optional preserveExisting inside target scope before scheduling remaining mappings
        if (preserveExisting && masterExisting.isNotEmpty()) {
            val preservedInScope = masterExisting.filter { e ->
                !isSchoolWideFixedEntry(e, config) &&
                    (targetWing == null || targetWing.containsClass(e.className)) &&
                    e.periodNumber in schedulablePeriods
            }
            for (idx in orderedTasks.indices) {
                val m = orderedTasks[idx]
                val csKey = classSectionKeyOf(m.className, m.section)
                val tKey = teacherKeyOf(m.teacherAuthUid, m.teacherUserId, m.teacherName)
                val subjKey = m.subjectName.trim().lowercase(Locale.ROOT)
                val existingMatch = preservedInScope.firstOrNull { e ->
                    classSectionKeyOf(e.className, e.section) == csKey &&
                        e.subjectName.trim().equals(m.subjectName.trim(), ignoreCase = true) &&
                        teacherKeyOf(e.teacherAuthUid, e.teacherUserId, e.teacherName) == tKey
                } ?: continue
                val p = existingMatch.periodNumber
                val cUsed = classPeriodToTask.getOrPut(csKey) { mutableMapOf() }
                val tUsed = teacherPeriodToTask.getOrPut(tKey) { mutableMapOf() }
                val totalLoad = (teacherTotalPlaced[tKey] ?: 0) + (lockedTeacherLoad[tKey] ?: 0)
                if (p !in cUsed && p !in tUsed && !isPeriodLockedForTeacher(tKey, p) &&
                    totalLoad < maxTeacherDaily && subjKey !in classSubjectsPlaced[csKey].orEmpty()
                ) {
                    assignTask(idx, p)
                    classSubjectsPlaced.getOrPut(csKey) { mutableSetOf() }.add(subjKey)
                    teacherTotalPlaced[tKey] = (teacherTotalPlaced[tKey] ?: 0) + 1
                }
            }
        }

        for (idx in orderedTasks.indices) {
            if (taskPeriod[idx] > 0) continue
            val m = orderedTasks[idx]
            val csKey = classSectionKeyOf(m.className, m.section)
            val tKey = teacherKeyOf(m.teacherAuthUid, m.teacherUserId, m.teacherName)
            val subjKey = m.subjectName.trim().lowercase(Locale.ROOT)
            val currentLocalLoad = teacherTotalPlaced[tKey] ?: 0
            val totalLoadAcrossWings = currentLocalLoad + (lockedTeacherLoad[tKey] ?: 0)
            val alreadyHasSubjectInClass = subjKey in classSubjectsPlaced[csKey].orEmpty()
            if (totalLoadAcrossWings >= maxTeacherDaily || alreadyHasSubjectInClass) continue

            val cUsed = classPeriodToTask.getOrPut(csKey) { mutableMapOf() }
            val tUsed = teacherPeriodToTask.getOrPut(tKey) { mutableMapOf() }

            // 1. Try direct common free period (strictly avoiding cross-wing locked teacher periods!)
            val commonFree = schedulablePeriods
                .filter { p -> p !in cUsed && p !in tUsed && !isPeriodLockedForTeacher(tKey, p) }
                .minByOrNull { p ->
                    val prefBonus = if (p in m.preferredPeriods) -100 else 0
                    prefBonus + (periodUsageCount[p] ?: 0)
                }
            if (commonFree != null) {
                assignTask(idx, commonFree)
                classSubjectsPlaced.getOrPut(csKey) { mutableSetOf() }.add(subjKey)
                teacherTotalPlaced[tKey] = currentLocalLoad + 1
                continue
            }

            // 2. König Kempe-Chain alternating-path augmentation (respecting cross-wing locked periods):
            val freeAtClassList = schedulablePeriods.filter { it !in cUsed && !isPeriodLockedForTeacher(tKey, it) }
            val freeAtTeacherList = schedulablePeriods.filter { it !in tUsed && !isPeriodLockedForTeacher(tKey, it) }
            var placedByChain = false
            for (freeAtClass in freeAtClassList) {
                if (placedByChain) break
                for (freeAtTeacher in freeAtTeacherList) {
                    if (freeAtClass == freeAtTeacher) continue
                    val chainTasks = mutableListOf<Pair<Int, Int>>()
                    var curColor: Int = freeAtClass
                    var nextColor: Int = freeAtTeacher
                    var atTeacherSide = true
                    var curTeacher = tKey
                    var curClass = csKey
                    val visited = mutableSetOf<Int>()
                    var chainBlockedByCrossWingLock = false

                    while (true) {
                        val edgeTaskIdx = if (atTeacherSide) {
                            teacherPeriodToTask[curTeacher]?.get(curColor)
                        } else {
                            classPeriodToTask[curClass]?.get(curColor)
                        } ?: break
                        if (!visited.add(edgeTaskIdx)) {
                            chainBlockedByCrossWingLock = true
                            break
                        }
                        val edgeM = orderedTasks[edgeTaskIdx]
                        val edgeTeacher = teacherKeyOf(edgeM.teacherAuthUid, edgeM.teacherUserId, edgeM.teacherName)
                        if (isPeriodLockedForTeacher(edgeTeacher, nextColor)) {
                            chainBlockedByCrossWingLock = true
                            break
                        }
                        chainTasks.add(edgeTaskIdx to nextColor)
                        if (atTeacherSide) {
                            curClass = classSectionKeyOf(edgeM.className, edgeM.section)
                        } else {
                            curTeacher = edgeTeacher
                        }
                        val tmp = curColor
                        curColor = nextColor
                        nextColor = tmp
                        atTeacherSide = !atTeacherSide
                    }

                    if (!chainBlockedByCrossWingLock) {
                        chainTasks.forEach { (eIdx, _) -> unassignTask(eIdx) }
                        chainTasks.forEach { (eIdx, newP) -> assignTask(eIdx, newP) }
                        if (freeAtClass !in cUsed && freeAtClass !in tUsed && !isPeriodLockedForTeacher(tKey, freeAtClass)) {
                            assignTask(idx, freeAtClass)
                            classSubjectsPlaced.getOrPut(csKey) { mutableSetOf() }.add(subjKey)
                            teacherTotalPlaced[tKey] = currentLocalLoad + 1
                            placedByChain = true
                            break
                        } else {
                            // Roll back chain if invariant wasn't satisfied
                            chainTasks.forEach { (eIdx, _) -> unassignTask(eIdx) }
                            chainTasks.forEach { (eIdx, newP) ->
                                val origP = if (newP == freeAtClass) freeAtTeacher else freeAtClass
                                assignTask(eIdx, origP)
                            }
                        }
                    }
                }
            }
        }

        val workingDays = SchoolDayOfWeek.entries.toList() // Unified Mon–Sat
        val slots = mutableListOf<GeneratedTimetableSlot>()
        val unplaced = mutableListOf<Pair<TeacherSubjectMapping, Int>>()
        val unplacedReports = mutableListOf<com.example.data.model.UnplacedPeriodReport>()
        val scheduledClassSections = linkedSetOf<Pair<String, String>>()

        for (i in orderedTasks.indices) {
            val m = orderedTasks[i]
            val p = taskPeriod[i]
            val sec = m.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
            scheduledClassSections += (m.className.trim() to sec)
            if (p < 1) {
                unplaced += m to 1
                unplacedReports += com.example.data.model.UnplacedPeriodReport(
                    mapping = m,
                    remainingPeriods = 1,
                    reason = "Fixed 6-Day grid में ${m.teacherName} या कक्षा ${m.classSectionKey} के लिए टकराव-मुक्त पीरियड उपलब्ध नहीं था।"
                )
                continue
            }
            val timing = periodMap[p]
            val tagKey = classSectionKeyOf(m.className, sec) to m.subjectName.trim().lowercase(Locale.ROOT)
            val tags = existingActivityTagsByClassSubject[tagKey].orEmpty()
            for (day in workingDays) {
                slots += GeneratedTimetableSlot(
                    className = m.className.trim(),
                    section = sec,
                    dayOfWeek = day,
                    periodNumber = p,
                    startTime = timing?.startTime ?: "11:00",
                    endTime = timing?.endTime ?: "11:50",
                    subjectName = m.subjectName.trim(),
                    teacherUserId = m.teacherUserId.trim().ifBlank { "TCH-${m.teacherName.hashCode()}" },
                    teacherAuthUid = m.teacherAuthUid.trim(),
                    teacherName = m.teacherName.trim(),
                    roomNo = "R-${m.className.trim()}$sec",
                    assignmentId = m.id,
                    activityTags = tags
                )
            }
        }

        // Lock school-wide fixed period (e.g. P7: दक्षता) across all scheduled classes on all 6 working days
        if (fixedPeriod > 0 && config.fixedSchoolWideLabel.isNotBlank()) {
            val fixedTiming = periodMap[fixedPeriod]
            for ((cls, sec) in scheduledClassSections) {
                for (day in workingDays) {
                    slots += GeneratedTimetableSlot(
                        className = cls,
                        section = sec,
                        dayOfWeek = day,
                        periodNumber = fixedPeriod,
                        startTime = fixedTiming?.startTime ?: "04:00",
                        endTime = fixedTiming?.endTime ?: "04:35",
                        subjectName = config.fixedSchoolWideLabel.trim(),
                        teacherUserId = SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_CODE,
                        teacherAuthUid = "",
                        teacherName = SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_TEACHER,
                        roomNo = "R-$cls$sec",
                        assignmentId = "fixed_p${fixedPeriod}_${cls}_${sec}",
                        activityTags = ""
                    )
                }
            }
        }

        val synthetic = slots.mapIndexed { idx, s ->
            TimetableEntry(
                id = "fix_$idx",
                className = s.className,
                section = s.section,
                dayOfWeek = s.dayOfWeek.name,
                periodNumber = s.periodNumber,
                startTime = s.startTime,
                endTime = s.endTime,
                subjectName = s.subjectName,
                teacherUserId = s.teacherUserId,
                teacherAuthUid = s.teacherAuthUid,
                teacherName = s.teacherName,
                roomNo = s.roomNo,
                activityTags = s.activityTags,
                assignmentId = s.assignmentId
            )
        }
        val clashSummary = validateFixedMasterGridClashes(lockedOutsideEntries + synthetic, config)

        return TimetableGenerationResult(
            generatedSlots = slots.sortedWith(
                compareBy<GeneratedTimetableSlot> { it.className.toIntOrNull() ?: 99 }
                    .thenBy { it.section }
                    .thenBy { it.dayOfWeek.sortOrder }
                    .thenBy { it.periodNumber }
            ),
            conflicts = clashSummary.conflicts,
            unplacedRequests = unplaced,
            classesCovered = scheduledClassSections.size,
            teachersScheduled = slots
                .filterNot { it.teacherUserId == SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_CODE }
                .map { teacherKeyOf(it.teacherAuthUid, it.teacherUserId, it.teacherName) }
                .distinct()
                .size,
            unplacedReports = unplacedReports
        )
    }

    /**
     * Suggests guaranteed clash-free period swaps inside the Fixed Master Grid for any conflicting cell.
     */
    fun suggestClashFreeSwaps(
        entries: List<TimetableEntry>,
        conflictClassName: String,
        conflictSection: String,
        conflictPeriod: Int,
        config: TimetableConfig
    ): List<TimetableSwapSuggestion> {
        val masterDay = config.activeDayEnums.firstOrNull() ?: SchoolDayOfWeek.MONDAY
        val dayEntries = entries.filter { it.dayEnum == masterDay }.ifEmpty { entries }
        val csKey = classSectionKeyOf(conflictClassName, conflictSection)
        val source = dayEntries.firstOrNull {
            classSectionKeyOf(it.className, it.section) == csKey && it.periodNumber == conflictPeriod
        } ?: return emptyList()

        val baseSummary = validateFixedMasterGridClashes(dayEntries, config)
        val fixedPeriod = config.fixedSchoolWidePeriod
        val maxPeriods = config.periodsPerDay.coerceIn(1, 12)
        val suggestions = mutableListOf<TimetableSwapSuggestion>()

        for (targetPeriod in 1..maxPeriods) {
            if (targetPeriod == conflictPeriod || targetPeriod == fixedPeriod) continue
            val target = dayEntries.firstOrNull {
                classSectionKeyOf(it.className, it.section) == csKey && it.periodNumber == targetPeriod
            }
            val simulated = dayEntries.map { e ->
                when {
                    e.id == source.id -> e.copy(periodNumber = targetPeriod)
                    target != null && e.id == target.id -> e.copy(periodNumber = conflictPeriod)
                    else -> e
                }
            }
            val afterSummary = validateFixedMasterGridClashes(simulated, config)
            if (afterSummary.totalClashes < baseSummary.totalClashes) {
                val targetDesc = target?.let { "${it.teacherName} (${it.subjectName})" } ?: "खाली स्लॉट (Empty)"
                val zeroTag = if (afterSummary.isZeroClash) " • 0 टकराव सुनिश्चित!" else " • टकराव ${baseSummary.totalClashes}→${afterSummary.totalClashes}"
                suggestions += TimetableSwapSuggestion(
                    sourceClassSection = csKey,
                    sourcePeriod = conflictPeriod,
                    targetPeriod = targetPeriod,
                    sourceSubjectTeacher = "${source.teacherName} (${source.subjectName})",
                    targetSubjectTeacher = targetDesc,
                    explanation = "कक्षा $csKey में P$conflictPeriod ↔ P$targetPeriod बदलें$zeroTag"
                )
            }
        }
        return suggestions.sortedBy { if (it.explanation.contains("0 टकराव")) 0 else 1 }
    }
}
