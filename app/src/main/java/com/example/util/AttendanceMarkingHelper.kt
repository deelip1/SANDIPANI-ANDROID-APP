package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student

enum class AttendanceFilterMode(val hindiLabel: String, val englishLabel: String) {
    ALL("सभी", "All"),
    PRESENT("उपस्थित", "Present"),
    ABSENT("अनुपस्थित", "Absent"),
    LEAVE("अवकाश", "Leave")
}

data class ClassMarkingChipInfo(
    val className: String,
    val studentCount: Int,
    val totalSections: Int,
    val markedSectionsCount: Int
) {
    val isFullyMarked: Boolean
        get() = totalSections > 0 && markedSectionsCount >= totalSections

    val isPartiallyMarked: Boolean
        get() = markedSectionsCount in 1 until totalSections
}

data class SectionMarkingChipInfo(
    val section: String,
    val studentCount: Int,
    val isMarked: Boolean
)

data class DailyMarkingProgress(
    val totalActiveClassSections: Int,
    val markedClassSections: Int
) {
    val pendingClassSections: Int
        get() = (totalActiveClassSections - markedClassSections).coerceAtLeast(0)

    val completionPercent: Int
        get() = if (totalActiveClassSections <= 0) 0
        else ((markedClassSections * 100.0) / totalActiveClassSections).toInt().coerceIn(0, 100)
}

/**
 * Pure Kotlin helper for the daily Attendance Marking system:
 * computes class/section rosters, marked-vs-pending badges for the selected date,
 * smart section auto-selection when switching classes, and student filtering.
 */
object AttendanceMarkingHelper {

    fun availableClasses(students: List<Student>): List<String> {
        val fromStudents = students
            .map { it.className.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedWith(compareBy({ classSortOrder(it) }, { it }))
        return if (fromStudents.isNotEmpty()) fromStudents else SCHOOL_CLASSES
    }

    fun buildClassChipInfos(
        students: List<Student>,
        recordsForDate: List<AttendanceRecord>
    ): List<ClassMarkingChipInfo> {
        val classes = availableClasses(students)
        val markedKeys = recordsForDate.map {
            "${it.className.trim().lowercase()}|${it.section.trim().lowercase()}"
        }.toSet()

        return classes.map { cls ->
            val inClass = students.filter { it.className.trim().equals(cls, ignoreCase = true) }
            val sections = inClass.map { it.section.trim().ifBlank { "A" } }.distinct()
            val markedCount = sections.count { sec ->
                "${cls.lowercase()}|${sec.lowercase()}" in markedKeys
            }
            ClassMarkingChipInfo(
                className = cls,
                studentCount = inClass.size,
                totalSections = sections.size,
                markedSectionsCount = markedCount
            )
        }
    }

    fun buildSectionChipInfos(
        className: String,
        students: List<Student>,
        recordsForDate: List<AttendanceRecord>
    ): List<SectionMarkingChipInfo> {
        val inClass = students.filter { it.className.trim().equals(className.trim(), ignoreCase = true) }
        val dynamicSections = inClass.map { it.section.trim() }.filter { it.isNotEmpty() }.distinct()
        val allSections = (SCHOOL_SECTIONS + dynamicSections).distinct()
        val markedSections = recordsForDate
            .filter { it.className.trim().equals(className.trim(), ignoreCase = true) }
            .map { it.section.trim().lowercase() }
            .toSet()

        return allSections.map { sec ->
            SectionMarkingChipInfo(
                section = sec,
                studentCount = inClass.count { it.section.trim().equals(sec, ignoreCase = true) },
                isMarked = sec.lowercase() in markedSections
            )
        }
    }

    /**
     * When a teacher selects a new class, keeps [currentSection] if students exist there;
     * otherwise auto-selects the first section in that class that has enrolled students.
     */
    fun resolveBestSectionForClass(
        className: String,
        currentSection: String,
        students: List<Student>
    ): String {
        val inClass = students.filter { it.className.trim().equals(className.trim(), ignoreCase = true) }
        if (inClass.isEmpty()) return currentSection.ifBlank { "A" }
        val hasInCurrent = inClass.any { it.section.trim().equals(currentSection.trim(), ignoreCase = true) }
        if (hasInCurrent) return currentSection.trim()
        return inClass
            .map { it.section.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
            .firstOrNull() ?: "A"
    }

    fun computeDailyProgress(
        students: List<Student>,
        recordsForDate: List<AttendanceRecord>
    ): DailyMarkingProgress {
        val activePairs = students
            .filter { it.className.isNotBlank() }
            .map {
                "${it.className.trim().lowercase()}|${it.section.trim().ifBlank { "A" }.lowercase()}"
            }
            .toSet()
        if (activePairs.isEmpty()) return DailyMarkingProgress(0, 0)
        val markedPairs = recordsForDate.map {
            "${it.className.trim().lowercase()}|${it.section.trim().ifBlank { "A" }.lowercase()}"
        }.toSet()
        val markedActiveCount = activePairs.count { it in markedPairs }
        return DailyMarkingProgress(
            totalActiveClassSections = activePairs.size,
            markedClassSections = markedActiveCount
        )
    }

    fun filterStudents(
        classStudents: List<Student>,
        statusMap: Map<String, AttendanceStatus>,
        query: String,
        filterMode: AttendanceFilterMode
    ): List<Student> {
        val q = query.trim().lowercase()
        return classStudents.filter { student ->
            val status = statusMap[student.id] ?: AttendanceStatus.PRESENT
            val statusMatches = when (filterMode) {
                AttendanceFilterMode.ALL -> true
                AttendanceFilterMode.PRESENT -> status == AttendanceStatus.PRESENT
                AttendanceFilterMode.ABSENT -> status == AttendanceStatus.ABSENT
                AttendanceFilterMode.LEAVE ->
                    status == AttendanceStatus.LEAVE || status == AttendanceStatus.APPROVED_LEAVE
            }
            val textMatches = q.isEmpty() ||
                student.name.lowercase().contains(q) ||
                student.rollNo.lowercase().contains(q) ||
                student.fatherName.lowercase().contains(q) ||
                student.mobileNumber.lowercase().contains(q)
            statusMatches && textMatches
        }
    }

    private fun classSortOrder(className: String): Int {
        val idx = SCHOOL_CLASSES.indexOfFirst { it.equals(className.trim(), ignoreCase = true) }
        return if (idx >= 0) idx else (className.trim().toIntOrNull()?.plus(100) ?: 999)
    }
}
