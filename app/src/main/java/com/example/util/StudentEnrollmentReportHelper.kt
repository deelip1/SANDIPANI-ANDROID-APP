package com.example.util

import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender

data class SectionEnrollmentRow(
    val className: String,
    val section: String,
    val boysCount: Int,
    val girlsCount: Int,
    val otherCount: Int,
    val totalCount: Int,
    val genCount: Int,
    val obcCount: Int,
    val scCount: Int,
    val stCount: Int,
    val ewsCount: Int
)

data class ClassEnrollmentGroup(
    val className: String,
    val sections: List<SectionEnrollmentRow>,
    val totalBoys: Int,
    val totalGirls: Int,
    val totalOther: Int,
    val totalStudents: Int,
    val totalGen: Int,
    val totalObc: Int,
    val totalSc: Int,
    val totalSt: Int,
    val totalEws: Int
)

data class SchoolEnrollmentSummary(
    val classGroups: List<ClassEnrollmentGroup>,
    val totalClasses: Int,
    val totalSections: Int,
    val grandBoys: Int,
    val grandGirls: Int,
    val grandOther: Int,
    val grandTotal: Int,
    val grandGen: Int,
    val grandObc: Int,
    val grandSc: Int,
    val grandSt: Int,
    val grandEws: Int
) {
    val boysPercent: Double
        get() = if (grandTotal > 0) (grandBoys * 100.0) / grandTotal else 0.0

    val girlsPercent: Double
        get() = if (grandTotal > 0) (grandGirls * 100.0) / grandTotal else 0.0
}

/**
 * Pure aggregation utility for Class-Wise, Section-Wise, and Gender-Wise (plus Category-Wise)
 * enrolled student counts across the school.
 */
object StudentEnrollmentReportHelper {

    fun classOrderIndex(className: String): Int {
        val clean = className.trim()
        val idx = SCHOOL_CLASSES.indexOfFirst { it.equals(clean, ignoreCase = true) }
        return if (idx >= 0) idx else (clean.toIntOrNull()?.plus(100) ?: 999)
    }

    fun sectionOrderIndex(section: String): Int {
        val clean = StudentImportHelper.normalizeSection(section, "A")
        val idx = SCHOOL_SECTIONS.indexOfFirst { it.equals(clean, ignoreCase = true) }
        return if (idx >= 0) idx else 100
    }

    fun availableClasses(students: List<Student>): List<String> =
        students
            .map { it.className.trim().ifBlank { "1" } }
            .distinct()
            .sortedWith(compareBy({ classOrderIndex(it) }, { it }))

    fun availableSections(students: List<Student>, filterClass: String? = null): List<String> =
        students
            .asSequence()
            .filter { filterClass.isNullOrBlank() || it.className.trim().equals(filterClass.trim(), ignoreCase = true) }
            .map { StudentImportHelper.normalizeSection(it.section, "A") }
            .distinct()
            .sortedWith(compareBy({ sectionOrderIndex(it) }, { it }))
            .toList()

    fun buildSummary(
        students: List<Student>,
        filterClass: String? = null,
        filterSection: String? = null
    ): SchoolEnrollmentSummary {
        val filtered = students.filter { stu ->
            val cls = stu.className.trim().ifBlank { "1" }
            val sec = StudentImportHelper.normalizeSection(stu.section, "A")
            val matchClass = filterClass.isNullOrBlank() || cls.equals(filterClass.trim(), ignoreCase = true)
            val matchSection = filterSection.isNullOrBlank() || sec.equals(filterSection.trim(), ignoreCase = true)
            matchClass && matchSection
        }

        val byClass = filtered.groupBy { it.className.trim().ifBlank { "1" } }
        val sortedClassEntries = byClass.entries.sortedWith(
            compareBy({ classOrderIndex(it.key) }, { it.key })
        )

        val classGroups = sortedClassEntries.map { (cls, classStudents) ->
            val bySection = classStudents.groupBy { StudentImportHelper.normalizeSection(it.section, "A") }
            val sectionRows = bySection.entries
                .sortedWith(compareBy({ sectionOrderIndex(it.key) }, { it.key }))
                .map { (sec, secStudents) ->
                    var boys = 0
                    var girls = 0
                    var other = 0
                    var gen = 0
                    var obc = 0
                    var sc = 0
                    var st = 0
                    var ews = 0
                    secStudents.forEach { stu ->
                        when (StudentGender.safeValueOf(stu.gender)) {
                            StudentGender.MALE -> boys++
                            StudentGender.FEMALE -> girls++
                            StudentGender.OTHER -> other++
                        }
                        when (StudentCategory.safeValueOf(stu.category)) {
                            StudentCategory.GEN -> gen++
                            StudentCategory.OBC -> obc++
                            StudentCategory.SC -> sc++
                            StudentCategory.ST -> st++
                            StudentCategory.EWS -> ews++
                        }
                    }
                    SectionEnrollmentRow(
                        className = cls,
                        section = sec,
                        boysCount = boys,
                        girlsCount = girls,
                        otherCount = other,
                        totalCount = secStudents.size,
                        genCount = gen,
                        obcCount = obc,
                        scCount = sc,
                        stCount = st,
                        ewsCount = ews
                    )
                }

            ClassEnrollmentGroup(
                className = cls,
                sections = sectionRows,
                totalBoys = sectionRows.sumOf { it.boysCount },
                totalGirls = sectionRows.sumOf { it.girlsCount },
                totalOther = sectionRows.sumOf { it.otherCount },
                totalStudents = sectionRows.sumOf { it.totalCount },
                totalGen = sectionRows.sumOf { it.genCount },
                totalObc = sectionRows.sumOf { it.obcCount },
                totalSc = sectionRows.sumOf { it.scCount },
                totalSt = sectionRows.sumOf { it.stCount },
                totalEws = sectionRows.sumOf { it.ewsCount }
            )
        }

        return SchoolEnrollmentSummary(
            classGroups = classGroups,
            totalClasses = classGroups.size,
            totalSections = classGroups.sumOf { it.sections.size },
            grandBoys = classGroups.sumOf { it.totalBoys },
            grandGirls = classGroups.sumOf { it.totalGirls },
            grandOther = classGroups.sumOf { it.totalOther },
            grandTotal = classGroups.sumOf { it.totalStudents },
            grandGen = classGroups.sumOf { it.totalGen },
            grandObc = classGroups.sumOf { it.totalObc },
            grandSc = classGroups.sumOf { it.totalSc },
            grandSt = classGroups.sumOf { it.totalSt },
            grandEws = classGroups.sumOf { it.totalEws }
        )
    }
}
