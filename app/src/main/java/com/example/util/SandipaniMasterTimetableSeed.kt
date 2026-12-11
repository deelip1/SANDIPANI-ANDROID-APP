package com.example.util

import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import java.util.Locale

data class MasterTimetableSeedTeacher(
    val serialNo: Int,
    val teacherCode: String,
    val displayName: String,
    val subjects: List<String>,
    val assignedClasses: List<String>,
    val totalAssignments: Int
)

data class MasterTimetableSeedCell(
    val className: String,
    val section: String,
    val periodNumber: Int,
    val teacherCode: String,
    val teacherName: String,
    val subjectName: String,
    val activityTags: String = ""
) {
    val classSectionLabel: String get() = "${className.trim()}${section.trim().uppercase(Locale.ROOT)}"
}

/**
 * Official editable default seed dataset transcribed directly from the SVBP SANDIPANI HSS SHAJAPUR
 * Master Time Table (Classes 6A–8D, 25 Unique Teachers, P1–P6 + P7 दक्षता, PRAYER 10:30–11:00,
 * LUNCH TIME 01:20–01:50, and weekly activity overlays DM / LIB / C).
 *
 * Mathematically verified: 0 Teacher Clashes | 0 Class Clashes | 0 Activity Clashes.
 */
object SandipaniMasterTimetableSeed {

    const val DEFAULT_HEADER_TITLE = "SVBP SANDIPANI HSS SHAJAPUR TIME TABLE"
    const val DEFAULT_EFFECTIVE_DATE = "17/10/2026"
    const val SCHOOL_WIDE_DAKSHATA_CODE = "SVBP-ALL"
    const val SCHOOL_WIDE_DAKSHATA_TEACHER = "सभी कक्षा शिक्षक"
    const val SCHOOL_WIDE_DAKSHATA_SUBJECT = "दक्षता"

    val DEFAULT_BELL_TIMINGS: List<String> = listOf(
        "11:00 - 11:50",
        "11:50 - 12:35",
        "12:35 - 01:20",
        "01:50 - 02:35",
        "02:35 - 03:20",
        "03:20 - 04:00",
        "04:00 - 04:35"
    )

    val DEFAULT_CLASSES_6_TO_8: List<Pair<String, String>> = listOf(
        "6" to "A", "6" to "B", "6" to "C", "6" to "D", "6" to "E",
        "7" to "A", "7" to "B", "7" to "C", "7" to "D", "7" to "E",
        "8" to "A", "8" to "B", "8" to "C", "8" to "D"
    )

    val DEFAULT_CONFIG: TimetableConfig = TimetableConfig(
        academicSession = "2026-27",
        workingDays = SchoolDayOfWeek.entries.map { it.name },
        schoolStartTime = "10:30",
        schoolEndTime = "16:35",
        periodsPerDay = 7,
        periodDurationMinutes = 45,
        assemblyMinutes = 30,
        shortBreakAfterPeriod = 0,
        shortBreakMinutes = 0,
        lunchBreakAfterPeriod = 3,
        lunchBreakMinutes = 30,
        maxTeacherPeriodsPerWeek = 36,
        maxTeacherPeriodsPerDay = 6,
        allowTeamTeaching = false,
        published = true,
        fixedSixDayMode = true,
        headerTitle = DEFAULT_HEADER_TITLE,
        effectiveDate = DEFAULT_EFFECTIVE_DATE,
        prayerLabel = "PRAYER",
        prayerStartTime = "10:30",
        prayerEndTime = "11:00",
        lunchLabel = "LUNCH TIME",
        lunchStartTime = "01:20",
        lunchEndTime = "01:50",
        customPeriodTimings = DEFAULT_BELL_TIMINGS,
        fixedSchoolWidePeriod = 7,
        fixedSchoolWideLabel = SCHOOL_WIDE_DAKSHATA_SUBJECT,
        preventActivityTagClash = true
    )

    val UNIQUE_TEACHERS: List<MasterTimetableSeedTeacher> = listOf(
        MasterTimetableSeedTeacher(1, "SVBP-T01", "श्रीमती अनिता असते", listOf("अंग्रेजी"), listOf("7C"), 1),
        MasterTimetableSeedTeacher(2, "SVBP-T02", "अनुराधा सक्सेना", listOf("सामाजिक विज्ञान"), listOf("6C"), 1),
        MasterTimetableSeedTeacher(3, "SVBP-T03", "आनंद मण्डलोई", listOf("सामाजिक विज्ञान"), listOf("6A", "7D", "8C", "8D"), 4),
        MasterTimetableSeedTeacher(4, "SVBP-T04", "उषा सोनी", listOf("अंग्रेजी"), listOf("8A", "8B", "8C", "8D"), 4),
        MasterTimetableSeedTeacher(5, "SVBP-T05", "किश्वर खान", listOf("सामाजिक विज्ञान"), listOf("7A", "7B", "7C", "7E"), 4),
        MasterTimetableSeedTeacher(6, "SVBP-T06", "श्रीमती चिंतामणि राठौर", listOf("हिन्दी"), listOf("6A", "6B", "6D", "6E"), 4),
        MasterTimetableSeedTeacher(7, "SVBP-T07", "तबसूम शाह", listOf("अंग्रेजी"), listOf("6A", "6C", "6D"), 3),
        MasterTimetableSeedTeacher(8, "SVBP-T08", "तस्नीम आरा शेख", listOf("विज्ञान"), listOf("8A", "8C", "8D"), 3),
        MasterTimetableSeedTeacher(9, "SVBP-T09", "दिलीप जायसवाल", listOf("अंग्रेजी"), listOf("7A", "7B", "7E"), 3),
        MasterTimetableSeedTeacher(10, "SVBP-T10", "दिलीप शर्मा", listOf("गणित"), listOf("8A", "8B", "8C", "8D"), 4),
        MasterTimetableSeedTeacher(11, "SVBP-T11", "दीपक पाटीदार", listOf("हिन्दी"), listOf("7A", "7C", "8A", "8D"), 4),
        MasterTimetableSeedTeacher(12, "SVBP-T12", "पूजा पंवार", listOf("विज्ञान"), listOf("6A", "6B", "6C", "6D"), 4),
        MasterTimetableSeedTeacher(13, "SVBP-T13", "पूजा प्रजापत", listOf("गणित", "विज्ञान"), listOf("6E", "7A", "7C", "7D"), 4),
        MasterTimetableSeedTeacher(14, "SVBP-T14", "मिस मेहरुनिशा", listOf("अंग्रेजी", "विज्ञान"), listOf("6E", "7D"), 4),
        MasterTimetableSeedTeacher(15, "SVBP-T15", "मुकेश बामनिया", listOf("विज्ञान"), listOf("7A", "7B", "7E", "8B"), 4),
        MasterTimetableSeedTeacher(16, "SVBP-T16", "श्रीमती रागिनी व्यास", listOf("संस्कृत"), listOf("7A", "7B", "7C", "7E"), 4),
        MasterTimetableSeedTeacher(17, "SVBP-T17", "श्रीमती रेखा गोड", listOf("संस्कृत"), listOf("6D", "6E", "8A", "8B"), 4),
        MasterTimetableSeedTeacher(18, "SVBP-T18", "विनोद कुमार", listOf("हिन्दी"), listOf("7D", "7E", "8B", "8C"), 4),
        MasterTimetableSeedTeacher(19, "SVBP-T19", "शेफाली जोशी", listOf("सामाजिक विज्ञान"), listOf("8A", "8B"), 2),
        MasterTimetableSeedTeacher(20, "SVBP-T20", "श्रीमती शोभा अंसल", listOf("अंग्रेजी"), listOf("6B"), 1),
        MasterTimetableSeedTeacher(21, "SVBP-T21", "संजय कुमार मेहता", listOf("संस्कृत", "सामाजिक विज्ञान"), listOf("6B", "6D", "8C", "8D"), 4),
        MasterTimetableSeedTeacher(22, "SVBP-T22", "श्रीमती संजूबाला राजपूत", listOf("संस्कृत"), listOf("6A", "6B", "6C", "7D"), 4),
        MasterTimetableSeedTeacher(23, "SVBP-T23", "संदीप कुमार पाल", listOf("सामाजिक विज्ञान", "हिन्दी"), listOf("6C", "6E", "7B"), 3),
        MasterTimetableSeedTeacher(24, "SVBP-T24", "श्रीमती सुनीता भिलाला", listOf("गणित"), listOf("7B", "7C", "7E"), 3),
        MasterTimetableSeedTeacher(25, "SVBP-T25", "श्रीमती हर्षा आर्या", listOf("गणित"), listOf("6A", "6B", "6C", "6D"), 4)
    )

    private val teacherByCode: Map<String, MasterTimetableSeedTeacher> =
        UNIQUE_TEACHERS.associateBy { it.teacherCode }

    private fun cell(
        cls: String,
        sec: String,
        period: Int,
        code: String,
        subject: String,
        tags: String = ""
    ): MasterTimetableSeedCell {
        val teacher = teacherByCode[code]
        return MasterTimetableSeedCell(
            className = cls,
            section = sec,
            periodNumber = period,
            teacherCode = code,
            teacherName = teacher?.displayName ?: SCHOOL_WIDE_DAKSHATA_TEACHER,
            subjectName = subject,
            activityTags = tags
        )
    }

    /**
     * Complete 14 Classes (6A–8D) × 7 Periods Fixed Master Grid matching the uploaded official timetable.
     */
    val MASTER_GRID_CELLS: List<MasterTimetableSeedCell> = buildList {
        // 6A
        add(cell("6", "A", 1, "SVBP-T22", "संस्कृत"))
        add(cell("6", "A", 2, "SVBP-T25", "गणित", "SAT-C, DM-MON, LIB-TUE"))
        add(cell("6", "A", 3, "SVBP-T12", "विज्ञान"))
        add(cell("6", "A", 4, "SVBP-T07", "अंग्रेजी"))
        add(cell("6", "A", 5, "SVBP-T03", "सामाजिक विज्ञान"))
        add(cell("6", "A", 6, "SVBP-T06", "हिन्दी"))
        // 6B
        add(cell("6", "B", 1, "SVBP-T06", "हिन्दी"))
        add(cell("6", "B", 2, "SVBP-T21", "सामाजिक विज्ञान", "DM-WED, LIB-THUS"))
        add(cell("6", "B", 3, "SVBP-T22", "संस्कृत", "SAT-C"))
        add(cell("6", "B", 4, "SVBP-T12", "विज्ञान"))
        add(cell("6", "B", 5, "SVBP-T25", "गणित"))
        add(cell("6", "B", 6, "SVBP-T20", "अंग्रेजी"))
        // 6C
        add(cell("6", "C", 1, "SVBP-T12", "विज्ञान"))
        add(cell("6", "C", 2, "SVBP-T23", "हिन्दी", "DM-FRI, LIB-SAT"))
        add(cell("6", "C", 3, "SVBP-T07", "अंग्रेजी"))
        add(cell("6", "C", 4, "SVBP-T25", "गणित", "SAT-C"))
        add(cell("6", "C", 5, "SVBP-T22", "संस्कृत"))
        add(cell("6", "C", 6, "SVBP-T02", "सामाजिक विज्ञान"))
        // 6D
        add(cell("6", "D", 1, "SVBP-T17", "संस्कृत"))
        add(cell("6", "D", 2, "SVBP-T06", "हिन्दी", "DM-TUES, LIB-WED"))
        add(cell("6", "D", 3, "SVBP-T25", "गणित"))
        add(cell("6", "D", 4, "SVBP-T21", "सामाजिक विज्ञान"))
        add(cell("6", "D", 5, "SVBP-T07", "अंग्रेजी", "SAT-C"))
        add(cell("6", "D", 6, "SVBP-T12", "विज्ञान"))
        // 6E
        add(cell("6", "E", 1, "SVBP-T14", "अंग्रेजी"))
        add(cell("6", "E", 2, "SVBP-T17", "संस्कृत", "DM-THUS, LIB-FRI"))
        add(cell("6", "E", 3, "SVBP-T06", "हिन्दी"))
        add(cell("6", "E", 4, "SVBP-T13", "गणित"))
        add(cell("6", "E", 5, "SVBP-T23", "सामाजिक विज्ञान"))
        add(cell("6", "E", 6, "SVBP-T14", "विज्ञान", "SAT-C"))
        // 7A
        add(cell("7", "A", 1, "SVBP-T11", "हिन्दी"))
        add(cell("7", "A", 2, "SVBP-T09", "अंग्रेजी", "DM-SAT, LIB-MON"))
        add(cell("7", "A", 3, "SVBP-T13", "गणित", "THUS-C"))
        add(cell("7", "A", 4, "SVBP-T15", "विज्ञान"))
        add(cell("7", "A", 5, "SVBP-T16", "संस्कृत"))
        add(cell("7", "A", 6, "SVBP-T05", "सामाजिक विज्ञान"))
        // 7B
        add(cell("7", "B", 1, "SVBP-T16", "संस्कृत"))
        add(cell("7", "B", 2, "SVBP-T05", "सामाजिक विज्ञान"))
        add(cell("7", "B", 3, "SVBP-T24", "गणित", "DM-MON, LIB-TUES"))
        add(cell("7", "B", 4, "SVBP-T23", "हिन्दी"))
        add(cell("7", "B", 5, "SVBP-T09", "अंग्रेजी", "THUS-C"))
        add(cell("7", "B", 6, "SVBP-T15", "विज्ञान"))
        // 7C
        add(cell("7", "C", 1, "SVBP-T24", "गणित"))
        add(cell("7", "C", 2, "SVBP-T13", "विज्ञान"))
        add(cell("7", "C", 3, "SVBP-T11", "हिन्दी", "DM-FRI, LIB-SAT"))
        add(cell("7", "C", 4, "SVBP-T16", "संस्कृत"))
        add(cell("7", "C", 5, "SVBP-T05", "सामाजिक विज्ञान", "FRI-C"))
        add(cell("7", "C", 6, "SVBP-T01", "अंग्रेजी"))
        // 7D
        add(cell("7", "D", 1, "SVBP-T18", "हिन्दी"))
        add(cell("7", "D", 2, "SVBP-T14", "अंग्रेजी"))
        add(cell("7", "D", 3, "SVBP-T03", "सामाजिक विज्ञान", "DM-WED, LIB-THUS"))
        add(cell("7", "D", 4, "SVBP-T14", "विज्ञान"))
        add(cell("7", "D", 5, "SVBP-T13", "गणित"))
        add(cell("7", "D", 6, "SVBP-T22", "संस्कृत", "FRI-C"))
        // 7E
        add(cell("7", "E", 1, "SVBP-T15", "विज्ञान"))
        add(cell("7", "E", 2, "SVBP-T24", "गणित"))
        add(cell("7", "E", 3, "SVBP-T09", "अंग्रेजी", "DM-TUES, LIB-WED"))
        add(cell("7", "E", 4, "SVBP-T05", "सामाजिक विज्ञान", "WED-C"))
        add(cell("7", "E", 5, "SVBP-T18", "हिन्दी"))
        add(cell("7", "E", 6, "SVBP-T16", "संस्कृत"))
        // 8A
        add(cell("8", "A", 1, "SVBP-T04", "अंग्रेजी"))
        add(cell("8", "A", 2, "SVBP-T10", "गणित"))
        add(cell("8", "A", 3, "SVBP-T19", "सामाजिक विज्ञान", "DM-THUS, LIB-FRI"))
        add(cell("8", "A", 4, "SVBP-T11", "हिन्दी", "MON-C"))
        add(cell("8", "A", 5, "SVBP-T17", "संस्कृत"))
        add(cell("8", "A", 6, "SVBP-T08", "विज्ञान"))
        // 8B
        add(cell("8", "B", 1, "SVBP-T10", "गणित"))
        add(cell("8", "B", 2, "SVBP-T04", "अंग्रेजी"))
        add(cell("8", "B", 3, "SVBP-T18", "हिन्दी", "DM-SAT, LIB-MON"))
        add(cell("8", "B", 4, "SVBP-T19", "सामाजिक विज्ञान"))
        add(cell("8", "B", 5, "SVBP-T15", "विज्ञान"))
        add(cell("8", "B", 6, "SVBP-T17", "संस्कृत", "MON-C"))
        // 8C
        add(cell("8", "C", 1, "SVBP-T03", "सामाजिक विज्ञान"))
        add(cell("8", "C", 2, "SVBP-T18", "हिन्दी"))
        add(cell("8", "C", 3, "SVBP-T04", "अंग्रेजी", "TUE-C"))
        add(cell("8", "C", 4, "SVBP-T08", "विज्ञान"))
        add(cell("8", "C", 5, "SVBP-T10", "गणित", "DM-MON, LIB-TUE"))
        add(cell("8", "C", 6, "SVBP-T21", "संस्कृत"))
        // 8D
        add(cell("8", "D", 1, "SVBP-T08", "विज्ञान"))
        add(cell("8", "D", 2, "SVBP-T03", "सामाजिक विज्ञान"))
        add(cell("8", "D", 3, "SVBP-T21", "संस्कृत"))
        add(cell("8", "D", 4, "SVBP-T04", "अंग्रेजी"))
        add(cell("8", "D", 5, "SVBP-T11", "हिन्दी", "DM-TUES, LIB-WED"))
        add(cell("8", "D", 6, "SVBP-T10", "गणित", "WED-C"))

        // P7: School-wide fixed "दक्षता" across all 14 classes (6A–8D)
        DEFAULT_CLASSES_6_TO_8.forEach { (cls, sec) ->
            add(
                MasterTimetableSeedCell(
                    className = cls,
                    section = sec,
                    periodNumber = 7,
                    teacherCode = SCHOOL_WIDE_DAKSHATA_CODE,
                    teacherName = SCHOOL_WIDE_DAKSHATA_TEACHER,
                    subjectName = SCHOOL_WIDE_DAKSHATA_SUBJECT,
                    activityTags = ""
                )
            )
        }
    }

    /**
     * Expands the unified Fixed 6-Day Master Grid into Firestore-ready slots across all 6 working days
     * (Monday to Saturday) so Class-wise, Teacher-wise, and Daily views stay 100% synchronized.
     */
    fun buildSixDayGeneratedSlots(
        config: TimetableConfig = DEFAULT_CONFIG,
        cells: List<MasterTimetableSeedCell> = MASTER_GRID_CELLS,
        approvedTeachers: List<UnifiedTeacherRecord> = emptyList()
    ): List<GeneratedTimetableSlot> {
        val periodSlots = TimetableAutoGenerator.computePeriodTimeSlots(config).associateBy { it.periodNumber }
        val activeDays = config.activeDayEnums.ifEmpty { SchoolDayOfWeek.entries.toList() }
        val result = mutableListOf<GeneratedTimetableSlot>()

        for (day in activeDays) {
            for (c in cells) {
                val matchedTeacher = if (c.teacherCode == SCHOOL_WIDE_DAKSHATA_CODE) {
                    null
                } else {
                    approvedTeachers.firstOrNull { t ->
                        t.fullName.trim().equals(c.teacherName.trim(), ignoreCase = true) ||
                            t.displayTeacherId.trim().equals(c.teacherCode, ignoreCase = true)
                    }
                }
                val timing = periodSlots[c.periodNumber]
                result += GeneratedTimetableSlot(
                    className = c.className,
                    section = c.section,
                    dayOfWeek = day,
                    periodNumber = c.periodNumber,
                    startTime = timing?.startTime ?: "11:00 AM",
                    endTime = timing?.endTime ?: "11:50 AM",
                    subjectName = c.subjectName,
                    teacherUserId = matchedTeacher?.displayTeacherId?.ifBlank { c.teacherCode } ?: c.teacherCode,
                    teacherAuthUid = matchedTeacher?.authUid.orEmpty(),
                    teacherName = matchedTeacher?.fullName?.ifBlank { c.teacherName } ?: c.teacherName,
                    roomNo = "R-${c.className}${c.section}",
                    assignmentId = "seed_${c.className}_${c.section}_P${c.periodNumber}",
                    activityTags = c.activityTags
                )
            }
        }
        return result
    }

    /**
     * Builds TeacherSubjectMapping list matching all 84 P1–P6 class-subject assignments from the uploaded images.
     */
    fun buildSeedMappings(
        approvedTeachers: List<UnifiedTeacherRecord> = emptyList()
    ): List<TeacherSubjectMapping> {
        return MASTER_GRID_CELLS
            .filter { it.periodNumber in 1..6 && it.teacherCode != SCHOOL_WIDE_DAKSHATA_CODE }
            .mapIndexed { idx, c ->
                val matched = approvedTeachers.firstOrNull {
                    it.fullName.trim().equals(c.teacherName.trim(), ignoreCase = true) ||
                        it.displayTeacherId.trim().equals(c.teacherCode, ignoreCase = true)
                }
                TeacherSubjectMapping(
                    id = "svbp_seed_map_${idx + 1}",
                    teacherUserId = matched?.displayTeacherId?.ifBlank { c.teacherCode } ?: c.teacherCode,
                    teacherAuthUid = matched?.authUid.orEmpty(),
                    teacherName = matched?.fullName?.ifBlank { c.teacherName } ?: c.teacherName,
                    teacherEmail = matched?.normalizedEmail.orEmpty(),
                    subjectName = c.subjectName,
                    className = c.className,
                    section = c.section,
                    periodsPerWeek = 6,
                    maxPeriodsPerDay = 1,
                    active = true
                )
            }
    }

    /**
     * Builds a CSV snapshot of the Fixed Master Timetable (rows = Class-Section, columns = P1..Pn)
     * with "Teacher Name (Subject) | Tags" cell format for Excel/CSV export & re-import.
     */
    fun exportMasterGridToCsv(
        config: TimetableConfig,
        entries: List<TimetableEntry>
    ): String {
        val periodSlots = TimetableAutoGenerator.computePeriodTimeSlots(config)
        val masterDay = config.activeDayEnums.firstOrNull() ?: SchoolDayOfWeek.MONDAY
        val dayEntries = entries.filter { it.dayEnum == masterDay }.ifEmpty { entries }
        val classKeys = dayEntries
            .map { it.className.trim() to it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
            .distinct()
            .sortedWith(compareBy<Pair<String, String>> { it.first.toIntOrNull() ?: 99 }.thenBy { it.first }.thenBy { it.second })

        fun esc(s: String): String = "\"${s.replace("\"", "\"\"")}\""

        return buildString {
            append("\uFEFF") // UTF-8 BOM so Hindi Devanagari opens cleanly in Excel
            append(esc("Class"))
            periodSlots.forEach { slot ->
                append(",")
                append(esc("P${slot.periodNumber} (${slot.startTime}-${slot.endTime})"))
            }
            appendLine()
            for ((cls, sec) in classKeys) {
                append(esc("$cls$sec"))
                for (slot in periodSlots) {
                    val e = dayEntries.firstOrNull {
                        it.className.trim().equals(cls, true) &&
                            it.section.trim().ifBlank { "A" }.equals(sec, true) &&
                            it.periodNumber == slot.periodNumber
                    }
                    val cellText = when {
                        e == null -> ""
                        e.subjectName.trim() == config.fixedSchoolWideLabel.trim() && slot.periodNumber == config.fixedSchoolWidePeriod ->
                            e.subjectName.trim()
                        e.activityTags.isNotBlank() ->
                            "${e.teacherName} (${e.subjectName}) | ${e.activityTags}"
                        else ->
                            "${e.teacherName} (${e.subjectName})"
                    }
                    append(",")
                    append(esc(cellText))
                }
                appendLine()
            }
        }
    }

    /**
     * Parses a Master Timetable CSV ("Class,P1,P2,...,P7") into Fixed 6-Day Master cells.
     * Supports cells like "श्रीमती हर्षा आर्या (गणित) | SAT-C, DM-MON, LIB-TUE" or "दक्षता".
     */
    fun parseMasterGridCsv(
        csvText: String,
        config: TimetableConfig = DEFAULT_CONFIG
    ): Result<List<MasterTimetableSeedCell>> = runCatching {
        val cleaned = csvText.removePrefix("\uFEFF").trim()
        require(cleaned.isNotBlank()) { "CSV फ़ाइल खाली है।" }
        val lines = cleaned.lines().filter { it.isNotBlank() }
        require(lines.size >= 2) { "CSV में हेडर और कम से कम एक कक्षा पंक्ति होनी चाहिए।" }

        val cells = mutableListOf<MasterTimetableSeedCell>()
        val teacherCodeMap = UNIQUE_TEACHERS.associate { it.displayName.trim().lowercase(Locale.ROOT) to it.teacherCode }
        var customTeacherCounter = 100

        for (lineIdx in 1 until lines.size) {
            val cols = parseCsvLine(lines[lineIdx])
            if (cols.isEmpty()) continue
            val rawClassToken = cols[0].trim().uppercase(Locale.ROOT)
            if (rawClassToken.isBlank()) continue
            val (cls, sec) = splitClassSectionToken(rawClassToken)
            for (pIdx in 1 until cols.size) {
                val periodNum = pIdx
                if (periodNum > 12) break
                val rawCell = cols[pIdx].trim()
                if (rawCell.isBlank()) continue
                if (rawCell.equals(config.fixedSchoolWideLabel, ignoreCase = true) ||
                    (periodNum == config.fixedSchoolWidePeriod && !rawCell.contains("("))
                ) {
                    cells += MasterTimetableSeedCell(
                        className = cls,
                        section = sec,
                        periodNumber = periodNum,
                        teacherCode = SCHOOL_WIDE_DAKSHATA_CODE,
                        teacherName = SCHOOL_WIDE_DAKSHATA_TEACHER,
                        subjectName = rawCell,
                        activityTags = ""
                    )
                    continue
                }
                val parts = rawCell.split("|", limit = 2)
                val mainPart = parts[0].trim()
                val tagsPart = parts.getOrNull(1)?.trim().orEmpty()
                val openParen = mainPart.lastIndexOf('(')
                val closeParen = mainPart.lastIndexOf(')')
                val teacherName = if (openParen > 0 && closeParen > openParen) {
                    mainPart.substring(0, openParen).trim()
                } else {
                    mainPart
                }
                val subjectName = if (openParen > 0 && closeParen > openParen) {
                    mainPart.substring(openParen + 1, closeParen).trim()
                } else {
                    "सामान्य"
                }
                val code = teacherCodeMap[teacherName.lowercase(Locale.ROOT)]
                    ?: "IMP-T${customTeacherCounter++}"
                cells += MasterTimetableSeedCell(
                    className = cls,
                    section = sec,
                    periodNumber = periodNum,
                    teacherCode = code,
                    teacherName = teacherName.ifBlank { SCHOOL_WIDE_DAKSHATA_TEACHER },
                    subjectName = subjectName.ifBlank { "सामान्य" },
                    activityTags = tagsPart
                )
            }
        }
        require(cells.isNotEmpty()) { "CSV से कोई वैध पीरियड डेटा नहीं पढ़ा जा सका।" }
        cells
    }

    private fun splitClassSectionToken(raw: String): Pair<String, String> {
        val clean = raw.replace("CLASS", "", ignoreCase = true)
            .replace("कक्षा", "")
            .replace(" ", "")
            .replace("-", "")
            .trim()
        val match = Regex("^([0-9]+)([A-Z]+)$").find(clean)
        return if (match != null) {
            match.groupValues[1] to match.groupValues[2]
        } else {
            val parts = raw.split("-", " ").filter { it.isNotBlank() }
            val c = parts.getOrNull(0)?.trim().orEmpty().ifBlank { "6" }
            val s = parts.getOrNull(1)?.trim().orEmpty().ifBlank { "A" }
            c to s
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    cur.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }
}
