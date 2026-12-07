package com.example.util

import com.example.data.model.PeriodTimeSlot
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableConflict
import com.example.data.model.TimetableConflictType
import com.example.data.model.TimetableEntry
import com.example.data.model.TimetableGenerationResult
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
            val start = cursor
            val end = start + duration
            val shortAfter = config.shortBreakMinutes > 0 && config.shortBreakAfterPeriod == p
            val lunchAfter = config.lunchBreakMinutes > 0 && config.lunchBreakAfterPeriod == p
            result.add(
                PeriodTimeSlot(
                    periodNumber = p,
                    startTime = formatMinutesTo12h(start),
                    endTime = formatMinutesTo12h(end),
                    label = "P$p",
                    hasShortBreakAfter = shortAfter,
                    hasLunchBreakAfter = lunchAfter
                )
            )
            cursor = end
            if (shortAfter) cursor += config.shortBreakMinutes.coerceIn(0, 60)
            if (lunchAfter) cursor += config.lunchBreakMinutes.coerceIn(0, 90)
        }
        return result
    }

    private fun teacherKeyOf(teacherAuthUid: String, teacherUserId: String, teacherName: String): String {
        return teacherAuthUid.trim().takeIf { it.isNotBlank() }
            ?: teacherUserId.trim().uppercase(Locale.ROOT).takeIf { it.isNotBlank() }
            ?: teacherName.trim().uppercase(Locale.ROOT)
    }

    private fun classSectionKeyOf(className: String, section: String): String {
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
        targetSection: String? = null
    ): TimetableGenerationResult {
        val scopedClass = targetClassName?.trim().orEmpty()
        val scopedSection = targetSection?.trim().orEmpty()
        val isSingleClassMode = scopedClass.isNotBlank()
        val targetCsKey = if (isSingleClassMode) {
            classSectionKeyOf(scopedClass, scopedSection.ifBlank { "A" })
        } else {
            ""
        }

        val allActiveMappings = mappings.filter { it.active && it.className.isNotBlank() && it.subjectName.isNotBlank() }
        val activeMappings = if (isSingleClassMode) {
            allActiveMappings.filter { m ->
                if (scopedSection.isNotBlank()) {
                    classSectionKeyOf(m.className, m.section) == targetCsKey
                } else {
                    m.className.trim().equals(scopedClass, ignoreCase = true)
                }
            }
        } else {
            allActiveMappings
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
            if (!isSingleClassMode) return true
            return if (scopedSection.isNotBlank()) {
                classSectionKeyOf(entry.className, entry.section) == targetCsKey
            } else {
                entry.className.trim().equals(scopedClass, ignoreCase = true)
            }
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
        val lockedOutsideScope = if (isSingleClassMode) {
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

        // Rule 1: Same teacher assigned to 2+ classes in the same (day, period)
        val byTeacherSlot = entries.groupBy {
            Triple(teacherKeyOf(it.teacherAuthUid, it.teacherUserId, it.teacherName), it.dayEnum, it.periodNumber)
        }
        byTeacherSlot.forEach { (key, group) ->
            if (group.size > 1) {
                val distinctClasses = group.map { classSectionKeyOf(it.className, it.section) }.distinct()
                if (distinctClasses.size > 1) {
                    val sample = group.first()
                    conflicts.add(
                        TimetableConflict(
                            type = TimetableConflictType.TEACHER_DOUBLE_BOOKED,
                            dayOfWeek = key.second,
                            periodNumber = key.third,
                            classSectionKey = distinctClasses.joinToString(" & "),
                            teacherName = sample.teacherName,
                            subjectName = sample.subjectName,
                            message = "${sample.teacherName} is double-booked on ${key.second.shortEnglish} P${key.third} in ${distinctClasses.joinToString(" & ")}."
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

        // Rule 4: Teacher must be mapped to that subject & class-section (checked whenever mappings exist)
        val activeMappings = mappings.filter { it.active }
        if (activeMappings.isNotEmpty()) {
            for (entry in entries) {
                val csKey = classSectionKeyOf(entry.className, entry.section)
                val tKey = teacherKeyOf(entry.teacherAuthUid, entry.teacherUserId, entry.teacherName)
                val isMapped = activeMappings.any { m ->
                    classSectionKeyOf(m.className, m.section) == csKey &&
                        m.subjectName.trim().equals(entry.subjectName.trim(), ignoreCase = true) &&
                        teacherKeyOf(m.teacherAuthUid, m.teacherUserId, m.teacherName) == tKey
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
}
