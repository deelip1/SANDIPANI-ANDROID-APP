package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.MinorityCommunity
import com.example.data.model.Student
import com.example.data.model.StudentGender
import com.example.data.model.TransportMode
import java.util.Locale

enum class DirectorySortOrder(val labelHi: String, val labelEn: String) {
    GRADE_ROLL("कक्षा व रोल नं.", "Grade & Roll"),
    NAME_ASC("नाम (A–Z)", "Name (A–Z)"),
    NAME_DESC("नाम (Z–A)", "Name (Z–A)"),
    ATTENDANCE_DESC("उच्च उपस्थिति %", "Attendance High"),
    ATTENDANCE_ASC("कम उपस्थिति %", "Attendance Low")
}

enum class DirectoryQuickFilter(val labelHi: String, val labelEn: String) {
    ALL("सभी", "All"),
    MINORITY_ONLY("अल्पसंख्यक: हाँ", "Minority: Yes"),
    MUSLIM("मुस्लिम", "Muslim"),
    OTHER_MINORITY("अन्य अल्पसंख्यक", "Other Minority"),
    NON_MINORITY("अल्पसंख्यक: नहीं", "Minority: No"),
    BUS_RIDERS("स्कूल बस", "School Bus"),
    BOYS("बालक", "Boys"),
    GIRLS("बालिका", "Girls"),
    HAS_MOBILE("मोबाइल उपलब्ध", "With Mobile"),
    LOW_ATTENDANCE("कम उपस्थिति (<75%)", "Low Attendance")
}

data class GradeFilterOption(
    val grade: String,
    val count: Int,
    val sections: List<String>
)

data class SectionFilterOption(
    val section: String,
    val count: Int
)

data class StudentDirectorySummary(
    val totalStudents: Int,
    val filteredStudents: Int,
    val totalGrades: Int,
    val totalSections: Int,
    val busRiderCount: Int,
    val averageAttendancePercent: Double?,
    val minorityCount: Int = 0
)

/**
 * Pure Kotlin search, grade/section filtering, sorting, and summary engine for the
 * Student Directory screen. Respects natural grade ordering (Nursery/KG -> 1..12) and
 * numeric roll number ordering.
 */
object StudentDirectoryFilterHelper {

    const val ALL_FILTER = "ALL"

    fun gradeRank(grade: String): Int {
        val norm = grade.trim().uppercase(Locale.ROOT)
        return when (norm) {
            "NURSERY", "NUR", "PRE-NURSERY" -> -4
            "KG1", "KG-1", "LKG", "PP1", "BALVATIKA-1" -> -3
            "KG2", "KG-2", "UKG", "PP2", "BALVATIKA-2" -> -2
            "KG", "BALVATIKA", "BALVATIKA-3" -> -1
            else -> norm.filter { it.isDigit() }.toIntOrNull() ?: 999
        }
    }

    fun formatGradeLabel(grade: String): String {
        val clean = grade.trim()
        if (clean.equals(ALL_FILTER, ignoreCase = true) || clean.isBlank()) return "सभी कक्षाएं"
        return if (clean.all { it.isDigit() }) "कक्षा $clean" else clean
    }

    fun extractGradeOptions(students: List<Student>): List<GradeFilterOption> {
        return students
            .filter { it.className.isNotBlank() }
            .groupBy { it.className.trim() }
            .map { (grade, group) ->
                val sections = group
                    .map { it.section.trim().uppercase(Locale.ROOT) }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .sorted()
                GradeFilterOption(
                    grade = grade,
                    count = group.size,
                    sections = sections
                )
            }
            .sortedWith(compareBy<GradeFilterOption>({ gradeRank(it.grade) }, { it.grade }))
    }

    fun extractSectionOptions(
        students: List<Student>,
        selectedGrade: String
    ): List<SectionFilterOption> {
        val scoped = if (selectedGrade.equals(ALL_FILTER, ignoreCase = true) || selectedGrade.isBlank()) {
            students
        } else {
            students.filter { it.className.trim().equals(selectedGrade.trim(), ignoreCase = true) }
        }
        return scoped
            .map { it.section.trim().uppercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedBy { it.key }
            .map { SectionFilterOption(section = it.key, count = it.value) }
    }

    fun buildAttendancePercentMap(
        students: List<Student>,
        attendanceRecords: List<AttendanceRecord>
    ): Map<String, Double> {
        if (students.isEmpty() || attendanceRecords.isEmpty()) return emptyMap()
        val result = HashMap<String, Double>(students.size)
        students.forEach { stu ->
            val summary = StudentAttendanceAnalyticsHelper.computeProfileSummary(stu.id, attendanceRecords)
            if (summary.totalRecordedDays > 0) {
                result[stu.id] = summary.overallAttendancePercent
            }
        }
        return result
    }

    fun matchesQuery(student: Student, query: String): Boolean {
        val clean = query.trim().lowercase(Locale.ROOT)
        if (clean.isEmpty()) return true

        val gradeSectionHyphen = "${student.className.trim()}-${student.section.trim()}".lowercase(Locale.ROOT)
        val gradeSectionCompact = "${student.className.trim()}${student.section.trim()}".lowercase(Locale.ROOT)
        val gradeSectionSpace = "${student.className.trim()} ${student.section.trim()}".lowercase(Locale.ROOT)
        val searchableFields = buildList {
            add(student.name)
            add(student.fatherName)
            add(student.motherName)
            add(student.rollNo)
            add(student.scholarNo)
            add(student.className)
            add(student.section)
            add(gradeSectionHyphen)
            add(gradeSectionCompact)
            add(gradeSectionSpace)
            add("class ${student.className.trim()}")
            add("कक्षा ${student.className.trim()}")
            add(student.mobileNumber)
            add(student.alternateMobile)
            add(student.email)
            add(student.villageName)
            add(student.address)
            add(student.busRouteNo)
            add(student.samagraId)
            add(student.penNumber)
            add(student.apaarId)
            add(student.category)
            if (student.isMinorityEffective) {
                add("minority")
                add("अल्पसंख्यक")
                add(student.minorityCommunity)
                add(student.minorityFullDisplay)
                add(student.effectiveMinorityCommunity.hindiLabel)
                add(student.effectiveMinorityCommunity.englishLabel)
            }
        }

        val tokens = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        return tokens.all { token ->
            searchableFields.any { field -> field.lowercase(Locale.ROOT).contains(token) }
        }
    }

    fun filterAndSort(
        students: List<Student>,
        query: String = "",
        selectedGrade: String = ALL_FILTER,
        selectedSection: String = ALL_FILTER,
        quickFilter: DirectoryQuickFilter = DirectoryQuickFilter.ALL,
        sortOrder: DirectorySortOrder = DirectorySortOrder.GRADE_ROLL,
        attendancePercentById: Map<String, Double> = emptyMap(),
        lowAttendanceThresholdPct: Double = 75.0
    ): List<Student> {
        val filtered = students.filter { stu ->
            val gradeMatch = selectedGrade.equals(ALL_FILTER, ignoreCase = true) ||
                selectedGrade.isBlank() ||
                stu.className.trim().equals(selectedGrade.trim(), ignoreCase = true)

            val sectionMatch = selectedSection.equals(ALL_FILTER, ignoreCase = true) ||
                selectedSection.isBlank() ||
                stu.section.trim().equals(selectedSection.trim(), ignoreCase = true)

            val quickMatch = when (quickFilter) {
                DirectoryQuickFilter.ALL -> true
                DirectoryQuickFilter.MINORITY_ONLY -> stu.isMinorityEffective
                DirectoryQuickFilter.MUSLIM ->
                    stu.isMinorityEffective && stu.effectiveMinorityCommunity == MinorityCommunity.MUSLIM
                DirectoryQuickFilter.OTHER_MINORITY ->
                    stu.isMinorityEffective && stu.effectiveMinorityCommunity != MinorityCommunity.MUSLIM
                DirectoryQuickFilter.NON_MINORITY -> !stu.isMinorityEffective
                DirectoryQuickFilter.BUS_RIDERS ->
                    stu.transportModeEnum == TransportMode.SCHOOL_BUS || stu.busRouteNo.isNotBlank()
                DirectoryQuickFilter.BOYS ->
                    stu.gender.equals(StudentGender.MALE.name, ignoreCase = true)
                DirectoryQuickFilter.GIRLS ->
                    stu.gender.equals(StudentGender.FEMALE.name, ignoreCase = true)
                DirectoryQuickFilter.HAS_MOBILE ->
                    stu.mobileNumber.filter { it.isDigit() }.length >= 10 ||
                        stu.alternateMobile.filter { it.isDigit() }.length >= 10
                DirectoryQuickFilter.LOW_ATTENDANCE -> {
                    val pct = attendancePercentById[stu.id]
                    pct != null && pct < lowAttendanceThresholdPct
                }
            }

            gradeMatch && sectionMatch && quickMatch && matchesQuery(stu, query)
        }

        return when (sortOrder) {
            DirectorySortOrder.GRADE_ROLL -> filtered.sortedWith(
                compareBy<Student>(
                    { gradeRank(it.className) },
                    { it.className.trim() },
                    { it.section.trim().uppercase(Locale.ROOT) },
                    { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE },
                    { it.rollNo.trim() },
                    { it.name.trim().lowercase(Locale.ROOT) }
                )
            )
            DirectorySortOrder.NAME_ASC -> filtered.sortedWith(
                compareBy<Student>(
                    { it.name.trim().lowercase(Locale.ROOT) },
                    { gradeRank(it.className) },
                    { it.section.trim().uppercase(Locale.ROOT) }
                )
            )
            DirectorySortOrder.NAME_DESC -> filtered.sortedWith(
                compareByDescending<Student> { it.name.trim().lowercase(Locale.ROOT) }
                    .thenBy { gradeRank(it.className) }
            )
            DirectorySortOrder.ATTENDANCE_DESC -> filtered.sortedWith(
                compareByDescending<Student> { attendancePercentById[it.id] ?: -1.0 }
                    .thenBy { it.name.trim().lowercase(Locale.ROOT) }
            )
            DirectorySortOrder.ATTENDANCE_ASC -> filtered.sortedWith(
                compareBy<Student> { attendancePercentById[it.id] ?: 101.0 }
                    .thenBy { it.name.trim().lowercase(Locale.ROOT) }
            )
        }
    }

    fun computeSummary(
        allStudents: List<Student>,
        filteredStudents: List<Student>,
        attendancePercentById: Map<String, Double>
    ): StudentDirectorySummary {
        val grades = allStudents.map { it.className.trim() }.filter { it.isNotBlank() }.distinct().size
        val sections = allStudents
            .map { "${it.className.trim()}-${it.section.trim().uppercase(Locale.ROOT)}" }
            .filter { it != "-" }
            .distinct()
            .size
        val busRiders = filteredStudents.count {
            it.transportModeEnum == TransportMode.SCHOOL_BUS || it.busRouteNo.isNotBlank()
        }
        val minorityCount = filteredStudents.count { it.isMinorityEffective }
        val pctValues = filteredStudents.mapNotNull { attendancePercentById[it.id] }
        val avgPct = if (pctValues.isEmpty()) null else pctValues.average()
        return StudentDirectorySummary(
            totalStudents = allStudents.size,
            filteredStudents = filteredStudents.size,
            totalGrades = grades,
            totalSections = sections,
            busRiderCount = busRiders,
            averageAttendancePercent = avgPct,
            minorityCount = minorityCount
        )
    }
}
