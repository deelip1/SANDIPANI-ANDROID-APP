package com.example.util

import com.example.data.model.DEFAULT_PERIOD_TIMINGS
import com.example.data.model.PeriodTiming
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherArrangement
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class GeneratedTimetableSlot(
    val className: String,
    val section: String,
    val dayOfWeek: SchoolDayOfWeek,
    val periodNumber: Int,
    val startTime: String,
    val endTime: String,
    val subjectName: String,
    val teacherUserId: String,
    val teacherAuthUid: String,
    val teacherName: String,
    val roomNo: String = "",
    val assignmentId: String = "",
    val activityTags: String = ""
)

data class GeneratedTimetablePlan(
    val generatedSlots: List<GeneratedTimetableSlot>,
    val unplacedMappings: List<Pair<TeacherSubjectMapping, Int>>,
    val classesCovered: Int,
    val teachersScheduled: Int
)

data class FreeTeacherCandidate(
    val teacher: UnifiedTeacherRecord,
    val regularPeriodsToday: Int,
    val arrangementPeriodsToday: Int
) {
    val totalPeriodsToday: Int get() = regularPeriodsToday + arrangementPeriodsToday
    val freePeriodsToday: Int get() = (DEFAULT_PERIOD_TIMINGS.size - totalPeriodsToday).coerceAtLeast(0)
}

data class AbsentTeacherPeriodItem(
    val regularEntry: TimetableEntry,
    val activeArrangement: TeacherArrangement?
) {
    val isArranged: Boolean get() = activeArrangement != null && activeArrangement.active
}

data class EffectivePeriodSlot(
    val periodNumber: Int,
    val startTime: String,
    val endTime: String,
    val className: String,
    val section: String,
    val subjectName: String,
    val teacherName: String,
    val teacherUserId: String,
    val roomNo: String,
    val isArrangement: Boolean = false,
    val arrangedForTeacherName: String = "",
    val arrangementReason: String = "",
    val arrangementId: String = ""
) {
    val classSectionKey: String get() = "${className.trim()}-${section.trim()}"
}

/**
 * Pure scheduling & daily arrangement engine:
 * 1) Prepares conflict-free weekly class timetables directly from `शिक्षक-कक्षा-विषय आवंटन सूची`
 *    (`teacher_subject_mappings`), guaranteeing zero teacher or class double-booking.
 * 2) Finds ONLY genuinely FREE teachers for any `(dateIso, dayOfWeek, periodNumber)` when a
 *    teacher is absent — strictly excluding teachers busy in `timetable_entries`, already
 *    assigned another arrangement in that period on that date, or marked absent for that day.
 * 3) Overlays daily arrangements cleanly onto both Teacher and Class timetable views.
 */
object TimetableArrangementEngine {

    private fun norm(raw: String?): String = raw.orEmpty().trim().uppercase(Locale.ROOT)

    private fun teacherTokens(userId: String, authUid: String, name: String): Set<String> = buildSet {
        if (userId.isNotBlank()) add("ID:${norm(userId)}")
        if (authUid.isNotBlank()) add("UID:${norm(authUid)}")
        if (name.isNotBlank()) add("NAME:${norm(name)}")
    }

    private fun unifiedTokens(t: UnifiedTeacherRecord): Set<String> = buildSet {
        if (t.displayTeacherId.isNotBlank()) add("ID:${norm(t.displayTeacherId)}")
        if (t.staffId.isNotBlank()) add("ID:${norm(t.staffId)}")
        if (t.authUid.isNotBlank()) add("UID:${norm(t.authUid)}")
        if (t.fullName.isNotBlank()) add("NAME:${norm(t.fullName)}")
        if (t.normalizedEmail.isNotBlank()) add("EMAIL:${norm(t.normalizedEmail)}")
    }

    private fun tokensOverlap(a: Set<String>, b: Set<String>): Boolean =
        a.isNotEmpty() && b.isNotEmpty() && a.any { it in b }

    fun dayOfWeekFromIsoDate(dateIso: String): SchoolDayOfWeek {
        val parsed = runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            fmt.parse(dateIso.trim())
        }.getOrNull() ?: return SchoolDayOfWeek.MONDAY
        val cal = Calendar.getInstance().apply { time = parsed }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> SchoolDayOfWeek.MONDAY
            Calendar.TUESDAY -> SchoolDayOfWeek.TUESDAY
            Calendar.WEDNESDAY -> SchoolDayOfWeek.WEDNESDAY
            Calendar.THURSDAY -> SchoolDayOfWeek.THURSDAY
            Calendar.FRIDAY -> SchoolDayOfWeek.FRIDAY
            Calendar.SATURDAY -> SchoolDayOfWeek.SATURDAY
            else -> SchoolDayOfWeek.MONDAY
        }
    }

    fun generateTimetableFromSubjectMappings(
        mappings: List<TeacherSubjectMapping>,
        existingEntries: List<TimetableEntry> = emptyList(),
        preserveExisting: Boolean = true,
        days: List<SchoolDayOfWeek> = SchoolDayOfWeek.entries,
        periodTimings: List<PeriodTiming> = DEFAULT_PERIOD_TIMINGS
    ): GeneratedTimetablePlan {
        val activeMappings = mappings.filter {
            it.active && it.className.isNotBlank() && it.subjectName.isNotBlank() && it.teacherName.isNotBlank()
        }
        if (activeMappings.isEmpty() || days.isEmpty() || periodTimings.isEmpty()) {
            return GeneratedTimetablePlan(emptyList(), emptyList(), 0, 0)
        }

        val classBusy = mutableSetOf<Triple<String, SchoolDayOfWeek, Int>>()
        val teacherBusyBySlot = mutableMapOf<Pair<SchoolDayOfWeek, Int>, MutableSet<String>>()
        val subjectDayCount = mutableMapOf<Triple<String, String, SchoolDayOfWeek>, Int>()
        val teacherDailyLoad = mutableMapOf<Pair<String, SchoolDayOfWeek>, Int>()
        val alreadyScheduledByMapping = mutableMapOf<String, Int>()

        if (preserveExisting) {
            for (entry in existingEntries) {
                val clsKey = "${norm(entry.className)}-${norm(entry.section.ifBlank { "A" })}"
                val day = entry.dayEnum
                val p = entry.periodNumber
                classBusy += Triple(clsKey, day, p)
                val tokens = teacherTokens(entry.teacherUserId, entry.teacherAuthUid, entry.teacherName)
                teacherBusyBySlot.getOrPut(day to p) { mutableSetOf() }.addAll(tokens)
                val subKey = Triple(clsKey, norm(entry.subjectName), day)
                subjectDayCount[subKey] = (subjectDayCount[subKey] ?: 0) + 1
                val tKey = norm(entry.teacherUserId.ifBlank { entry.teacherName })
                teacherDailyLoad[tKey to day] = (teacherDailyLoad[tKey to day] ?: 0) + 1
            }
            for (m in activeMappings) {
                val count = ClassAccessAndTimetableHelper.countScheduledPeriodsForMapping(existingEntries, m)
                alreadyScheduledByMapping[m.id] = count
            }
        }

        val sortedMappings = activeMappings.sortedWith(
            compareByDescending<TeacherSubjectMapping> { it.periodsPerWeek }
                .thenBy { it.className.toIntOrNull() ?: 99 }
                .thenBy { it.section }
                .thenBy { it.subjectName.lowercase(Locale.ROOT) }
        )

        val generated = mutableListOf<GeneratedTimetableSlot>()
        val unplaced = mutableListOf<Pair<TeacherSubjectMapping, Int>>()

        for (mapping in sortedMappings) {
            val sec = mapping.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
            val clsKey = "${norm(mapping.className)}-$sec"
            val subNorm = norm(mapping.subjectName)
            val tTokens = teacherTokens(mapping.teacherUserId, mapping.teacherAuthUid, mapping.teacherName)
            val tLoadKey = norm(mapping.teacherUserId.ifBlank { mapping.teacherName })

            val targetCount = mapping.periodsPerWeek.coerceIn(1, days.size * periodTimings.size)
            val alreadyPlaced = if (preserveExisting) (alreadyScheduledByMapping[mapping.id] ?: 0) else 0
            var remaining = (targetCount - alreadyPlaced).coerceAtLeast(0)

            while (remaining > 0) {
                var bestDay: SchoolDayOfWeek? = null
                var bestTiming: PeriodTiming? = null
                var bestScore = Int.MAX_VALUE

                for (day in days) {
                    val sameDayCount = subjectDayCount[Triple(clsKey, subNorm, day)] ?: 0
                    val loadOnDay = teacherDailyLoad[tLoadKey to day] ?: 0

                    for (timing in periodTimings) {
                        val p = timing.periodNumber
                        if (Triple(clsKey, day, p) in classBusy) continue
                        val busyTeachersHere = teacherBusyBySlot[day to p].orEmpty()
                        if (tokensOverlap(tTokens, busyTeachersHere)) continue

                        val score = sameDayCount * 1000 + loadOnDay * 20 + p
                        if (score < bestScore) {
                            bestScore = score
                            bestDay = day
                            bestTiming = timing
                        }
                    }
                }

                if (bestDay == null || bestTiming == null) {
                    unplaced += mapping to remaining
                    break
                }

                val chosenDay = bestDay
                val chosenTiming = bestTiming
                classBusy += Triple(clsKey, chosenDay, chosenTiming.periodNumber)
                teacherBusyBySlot.getOrPut(chosenDay to chosenTiming.periodNumber) { mutableSetOf() }.addAll(tTokens)
                val subKey = Triple(clsKey, subNorm, chosenDay)
                subjectDayCount[subKey] = (subjectDayCount[subKey] ?: 0) + 1
                teacherDailyLoad[tLoadKey to chosenDay] = (teacherDailyLoad[tLoadKey to chosenDay] ?: 0) + 1

                generated += GeneratedTimetableSlot(
                    className = mapping.className.trim(),
                    section = sec,
                    dayOfWeek = chosenDay,
                    periodNumber = chosenTiming.periodNumber,
                    startTime = chosenTiming.startTime,
                    endTime = chosenTiming.endTime,
                    subjectName = mapping.subjectName.trim(),
                    teacherUserId = mapping.teacherUserId.trim(),
                    teacherAuthUid = mapping.teacherAuthUid.trim(),
                    teacherName = mapping.teacherName.trim()
                )
                remaining--
            }
        }

        val sortedGenerated = generated.sortedWith(
            compareBy(
                { it.className.toIntOrNull() ?: 99 },
                { it.section },
                { it.dayOfWeek.sortOrder },
                { it.periodNumber }
            )
        )
        val classesCovered = sortedGenerated.map { "${it.className}-${it.section}" }.distinct().size
        val teachersScheduled = sortedGenerated.map { norm(it.teacherUserId.ifBlank { it.teacherName }) }.distinct().size

        return GeneratedTimetablePlan(
            generatedSlots = sortedGenerated,
            unplacedMappings = unplaced,
            classesCovered = classesCovered,
            teachersScheduled = teachersScheduled
        )
    }

    fun getAbsentTeacherPeriodsForDay(
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        absentTeacher: UnifiedTeacherRecord,
        timetableEntries: List<TimetableEntry>,
        arrangementsForDate: List<TeacherArrangement>
    ): List<AbsentTeacherPeriodItem> {
        val absentTokens = unifiedTokens(absentTeacher)
        val regularSlots = timetableEntries
            .filter { entry ->
                entry.dayEnum == dayOfWeek &&
                    tokensOverlap(absentTokens, teacherTokens(entry.teacherUserId, entry.teacherAuthUid, entry.teacherName))
            }
            .sortedBy { it.periodNumber }

        val activeArrangements = arrangementsForDate.filter {
            it.active && it.dateIso.equals(dateIso.trim(), ignoreCase = true)
        }

        return regularSlots.map { slot ->
            val matchedArr = activeArrangements.firstOrNull { arr ->
                arr.periodNumber == slot.periodNumber &&
                    arr.className.equals(slot.className, ignoreCase = true) &&
                    arr.section.equals(slot.section, ignoreCase = true)
            }
            AbsentTeacherPeriodItem(
                regularEntry = slot,
                activeArrangement = matchedArr
            )
        }
    }

    fun findFreeTeachersForSlot(
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        allApprovedTeachers: List<UnifiedTeacherRecord>,
        timetableEntries: List<TimetableEntry>,
        arrangementsForDate: List<TeacherArrangement>,
        absentTeachersForDate: List<UnifiedTeacherRecord>,
        ignoreArrangementId: String = ""
    ): List<FreeTeacherCandidate> {
        val absentTokenSet = absentTeachersForDate.flatMap { unifiedTokens(it) }.toSet()
        val dayRegularEntries = timetableEntries.filter { it.dayEnum == dayOfWeek }
        val activeDateArrangements = arrangementsForDate.filter {
            it.active &&
                it.dateIso.equals(dateIso.trim(), ignoreCase = true) &&
                (ignoreArrangementId.isBlank() || it.id != ignoreArrangementId)
        }

        val busyInThisPeriodTokens = mutableSetOf<String>()
        for (entry in dayRegularEntries) {
            if (entry.periodNumber == periodNumber) {
                busyInThisPeriodTokens.addAll(
                    teacherTokens(entry.teacherUserId, entry.teacherAuthUid, entry.teacherName)
                )
            }
        }
        for (arr in activeDateArrangements) {
            if (arr.periodNumber == periodNumber) {
                busyInThisPeriodTokens.addAll(
                    teacherTokens(arr.substituteTeacherUserId, arr.substituteTeacherAuthUid, arr.substituteTeacherName)
                )
            }
        }

        return allApprovedTeachers
            .filter { it.isApprovedAndActive }
            .mapNotNull { candidate ->
                val cTokens = unifiedTokens(candidate)
                if (tokensOverlap(cTokens, absentTokenSet)) return@mapNotNull null
                if (tokensOverlap(cTokens, busyInThisPeriodTokens)) return@mapNotNull null

                val regularLoad = dayRegularEntries.count { entry ->
                    tokensOverlap(cTokens, teacherTokens(entry.teacherUserId, entry.teacherAuthUid, entry.teacherName))
                }
                val arrLoad = activeDateArrangements.count { arr ->
                    tokensOverlap(cTokens, teacherTokens(arr.substituteTeacherUserId, arr.substituteTeacherAuthUid, arr.substituteTeacherName))
                }
                FreeTeacherCandidate(
                    teacher = candidate,
                    regularPeriodsToday = regularLoad,
                    arrangementPeriodsToday = arrLoad
                )
            }
            .sortedWith(
                compareBy<FreeTeacherCandidate> { it.totalPeriodsToday }
                    .thenBy { it.arrangementPeriodsToday }
                    .thenBy { it.teacher.fullName.lowercase(Locale.ROOT) }
            )
    }

    fun buildEffectiveTeacherDaySchedule(
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        timetableEntries: List<TimetableEntry>,
        arrangements: List<TeacherArrangement>
    ): List<EffectivePeriodSlot> {
        val tTokens = teacherTokens(teacherUserId, teacherAuthUid, teacherName)
        if (tTokens.isEmpty()) return emptyList()

        val regular = timetableEntries
            .filter {
                it.dayEnum == dayOfWeek &&
                    tokensOverlap(tTokens, teacherTokens(it.teacherUserId, it.teacherAuthUid, it.teacherName))
            }
            .map { e ->
                EffectivePeriodSlot(
                    periodNumber = e.periodNumber,
                    startTime = e.startTime,
                    endTime = e.endTime,
                    className = e.className,
                    section = e.section,
                    subjectName = e.subjectName,
                    teacherName = e.teacherName,
                    teacherUserId = e.teacherUserId,
                    roomNo = e.roomNo,
                    isArrangement = false
                )
            }

        val assignedArrangements = arrangements
            .filter {
                it.active &&
                    it.dateIso.equals(dateIso.trim(), ignoreCase = true) &&
                    tokensOverlap(tTokens, teacherTokens(it.substituteTeacherUserId, it.substituteTeacherAuthUid, it.substituteTeacherName))
            }
            .map { a ->
                EffectivePeriodSlot(
                    periodNumber = a.periodNumber,
                    startTime = a.startTime,
                    endTime = a.endTime,
                    className = a.className,
                    section = a.section,
                    subjectName = a.subjectName,
                    teacherName = a.substituteTeacherName,
                    teacherUserId = a.substituteTeacherUserId,
                    roomNo = "",
                    isArrangement = true,
                    arrangedForTeacherName = a.absentTeacherName,
                    arrangementReason = a.reason,
                    arrangementId = a.id
                )
            }

        return (regular + assignedArrangements).sortedWith(
            compareBy<EffectivePeriodSlot> { it.periodNumber }.thenBy { it.isArrangement }
        )
    }

    fun buildEffectiveClassDaySchedule(
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        className: String,
        section: String,
        timetableEntries: List<TimetableEntry>,
        arrangements: List<TeacherArrangement>
    ): Map<Int, EffectivePeriodSlot> {
        val regularByPeriod = timetableEntries
            .filter {
                it.dayEnum == dayOfWeek &&
                    it.className.equals(className.trim(), ignoreCase = true) &&
                    it.section.equals(section.trim().ifBlank { "A" }, ignoreCase = true)
            }
            .associateBy { it.periodNumber }

        val arrByPeriod = arrangements
            .filter {
                it.active &&
                    it.dateIso.equals(dateIso.trim(), ignoreCase = true) &&
                    it.className.equals(className.trim(), ignoreCase = true) &&
                    it.section.equals(section.trim().ifBlank { "A" }, ignoreCase = true)
            }
            .associateBy { it.periodNumber }

        val result = linkedMapOf<Int, EffectivePeriodSlot>()
        val allPeriods = (regularByPeriod.keys + arrByPeriod.keys).sorted()
        for (p in allPeriods) {
            val reg = regularByPeriod[p]
            val arr = arrByPeriod[p]
            if (arr != null) {
                result[p] = EffectivePeriodSlot(
                    periodNumber = p,
                    startTime = arr.startTime.ifBlank { reg?.startTime.orEmpty() },
                    endTime = arr.endTime.ifBlank { reg?.endTime.orEmpty() },
                    className = arr.className,
                    section = arr.section,
                    subjectName = arr.subjectName.ifBlank { reg?.subjectName.orEmpty() },
                    teacherName = arr.substituteTeacherName,
                    teacherUserId = arr.substituteTeacherUserId,
                    roomNo = reg?.roomNo.orEmpty(),
                    isArrangement = true,
                    arrangedForTeacherName = arr.absentTeacherName,
                    arrangementReason = arr.reason,
                    arrangementId = arr.id
                )
            } else if (reg != null) {
                result[p] = EffectivePeriodSlot(
                    periodNumber = p,
                    startTime = reg.startTime,
                    endTime = reg.endTime,
                    className = reg.className,
                    section = reg.section,
                    subjectName = reg.subjectName,
                    teacherName = reg.teacherName,
                    teacherUserId = reg.teacherUserId,
                    roomNo = reg.roomNo,
                    isArrangement = false
                )
            }
        }
        return result
    }
}
