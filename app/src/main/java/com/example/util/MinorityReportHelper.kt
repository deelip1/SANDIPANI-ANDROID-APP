package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.MinorityCommunity
import com.example.data.model.Student
import com.example.data.model.StudentGender
import java.util.Locale

enum class MinorityWingGroup(
    val labelHi: String,
    val labelEn: String,
    val order: Int
) {
    PRE_PRIMARY("बालवाटिका / पूर्व-प्राथमिक", "Pre-Primary", 0),
    PRIMARY("प्राथमिक विंग (कक्षा 1–5)", "Primary (1–5)", 1),
    MIDDLE("माध्यमिक विंग (कक्षा 6–8)", "Middle (6–8)", 2),
    HIGH_SCHOOL("हाईस्कूल विंग (कक्षा 9–10)", "High School (9–10)", 3),
    HIGHER_SECONDARY("हायर सेकेण्डरी (कक्षा 11–12)", "Higher Secondary (11–12)", 4);

    val bilingualLabel: String
        get() = "$labelHi ($labelEn)"

    companion object {
        fun fromClassName(className: String): MinorityWingGroup {
            val rank = StudentDirectoryFilterHelper.gradeRank(className)
            return when {
                rank < 1 -> PRE_PRIMARY
                rank in 1..5 -> PRIMARY
                rank in 6..8 -> MIDDLE
                rank in 9..10 -> HIGH_SCHOOL
                else -> HIGHER_SECONDARY
            }
        }
    }
}

data class MinorityClassMatrixRow(
    val label: String,
    val className: String,
    val wing: MinorityWingGroup,
    val totalEnrolled: Int,
    val muslimBoys: Int,
    val muslimGirls: Int,
    val muslimOtherGender: Int = 0,
    val otherMinorityBoys: Int,
    val otherMinorityGirls: Int,
    val otherMinorityOtherGender: Int = 0,
    val isSubtotalRow: Boolean = false,
    val isGrandTotalRow: Boolean = false
) {
    val muslimTotal: Int get() = muslimBoys + muslimGirls + muslimOtherGender
    val otherMinorityTotal: Int get() = otherMinorityBoys + otherMinorityGirls + otherMinorityOtherGender
    val grandMinorityBoys: Int get() = muslimBoys + otherMinorityBoys
    val grandMinorityGirls: Int get() = muslimGirls + otherMinorityGirls
    val grandMinorityOtherGender: Int get() = muslimOtherGender + otherMinorityOtherGender
    val grandMinorityTotal: Int get() = muslimTotal + otherMinorityTotal
    val minorityPercent: Double
        get() = if (totalEnrolled <= 0) 0.0 else (grandMinorityTotal.toDouble() * 100.0) / totalEnrolled.toDouble()
}

data class MinorityWingSection(
    val wing: MinorityWingGroup,
    val classRows: List<MinorityClassMatrixRow>,
    val subtotal: MinorityClassMatrixRow
)

data class MinorityRegisterEntry(
    val serialNo: Int,
    val student: Student,
    val attendancePercent: Double?
)

data class MinorityReportKpis(
    val totalEnrolled: Int,
    val totalMinority: Int,
    val totalMinorityBoys: Int,
    val totalMinorityGirls: Int,
    val minorityPercent: Double,
    val muslimTotal: Int,
    val muslimBoys: Int,
    val muslimGirls: Int,
    val otherMinorityTotal: Int,
    val otherMinorityBoys: Int,
    val otherMinorityGirls: Int,
    val communityCounts: Map<MinorityCommunity, Int>
)

data class MinorityReportFilter(
    val academicYear: String = "2026-27",
    val wing: MinorityWingGroup? = null,
    val className: String? = null,
    val section: String? = null,
    val gender: StudentGender? = null,
    val community: MinorityCommunity? = null,
    val searchQuery: String = ""
)

data class MinorityReportData(
    val filter: MinorityReportFilter,
    val kpis: MinorityReportKpis,
    val wingSections: List<MinorityWingSection>,
    val grandTotalRow: MinorityClassMatrixRow,
    val registerEntries: List<MinorityRegisterEntry>
)

/**
 * Pure Kotlin computation engine for the official MP Govt School / Scholarship
 * Minority Student Report (Class-Wise & Gender-Wise Matrix + Student-Wise Register).
 * Dynamically recalculates from live student records whenever records are added or updated.
 */
object MinorityReportHelper {

    fun buildReport(
        allStudents: List<Student>,
        attendanceRecords: List<AttendanceRecord> = emptyList(),
        filter: MinorityReportFilter = MinorityReportFilter()
    ): MinorityReportData {
        // Scope students by Wing, Class, Section first (enrolled denominator reflects chosen scope)
        val scopedEnrolled = allStudents.filter { stu ->
            val wingMatch = filter.wing == null || MinorityWingGroup.fromClassName(stu.className) == filter.wing
            val classMatch = filter.className.isNullOrBlank() ||
                stu.className.trim().equals(filter.className.trim(), ignoreCase = true)
            val sectionMatch = filter.section.isNullOrBlank() ||
                stu.section.trim().equals(filter.section.trim(), ignoreCase = true)
            wingMatch && classMatch && sectionMatch
        }

        // Group scoped enrolled students by class for the matrix
        val groupedByClass = scopedEnrolled.groupBy { it.className.trim().ifBlank { "—" } }
        val sortedClasses = groupedByClass.keys.sortedWith(
            compareBy<String>({ StudentDirectoryFilterHelper.gradeRank(it) }, { it })
        )

        val classRowsByWing = linkedMapOf<MinorityWingGroup, MutableList<MinorityClassMatrixRow>>()
        sortedClasses.forEach { cls ->
            val group = groupedByClass[cls].orEmpty()
            val wing = MinorityWingGroup.fromClassName(cls)
            val row = buildMatrixRow(
                label = StudentDirectoryFilterHelper.formatGradeLabel(cls),
                className = cls,
                wing = wing,
                students = group
            )
            classRowsByWing.getOrPut(wing) { mutableListOf() }.add(row)
        }

        val wingSections = classRowsByWing.entries
            .sortedBy { it.key.order }
            .map { (wing, rows) ->
                MinorityWingSection(
                    wing = wing,
                    classRows = rows,
                    subtotal = aggregateRows(
                        label = "${wing.labelHi} — उप-योग",
                        className = wing.name,
                        wing = wing,
                        rows = rows,
                        isSubtotal = true
                    )
                )
            }

        val grandTotalRow = aggregateRows(
            label = "महायोग (Grand Total)",
            className = "GRAND_TOTAL",
            wing = MinorityWingGroup.HIGHER_SECONDARY,
            rows = wingSections.map { it.subtotal },
            isGrandTotal = true
        )

        // Community breakdown across scoped enrolled minority students
        val scopedMinorityAll = scopedEnrolled.filter { it.isMinorityEffective }
        val communityCounts = linkedMapOf<MinorityCommunity, Int>()
        MinorityCommunity.SELECTABLE_COMMUNITIES.forEach { c ->
            communityCounts[c] = scopedMinorityAll.count { it.effectiveMinorityCommunity == c }
        }

        val kpis = MinorityReportKpis(
            totalEnrolled = grandTotalRow.totalEnrolled,
            totalMinority = grandTotalRow.grandMinorityTotal,
            totalMinorityBoys = grandTotalRow.grandMinorityBoys,
            totalMinorityGirls = grandTotalRow.grandMinorityGirls,
            minorityPercent = grandTotalRow.minorityPercent,
            muslimTotal = grandTotalRow.muslimTotal,
            muslimBoys = grandTotalRow.muslimBoys,
            muslimGirls = grandTotalRow.muslimGirls,
            otherMinorityTotal = grandTotalRow.otherMinorityTotal,
            otherMinorityBoys = grandTotalRow.otherMinorityBoys,
            otherMinorityGirls = grandTotalRow.otherMinorityGirls,
            communityCounts = communityCounts
        )

        // Build Student-Wise Minority Register with gender, community & search filters
        val filteredRegisterStudents = scopedMinorityAll
            .filter { stu ->
                val genderMatch = filter.gender == null ||
                    stu.gender.equals(filter.gender.name, ignoreCase = true)
                val communityMatch = filter.community == null ||
                    filter.community == MinorityCommunity.NOT_APPLICABLE ||
                    stu.effectiveMinorityCommunity == filter.community
                val queryMatch = StudentDirectoryFilterHelper.matchesQuery(stu, filter.searchQuery)
                genderMatch && communityMatch && queryMatch
            }
            .sortedWith(
                compareBy<Student>(
                    { StudentDirectoryFilterHelper.gradeRank(it.className) },
                    { it.className.trim() },
                    { it.section.trim().uppercase(Locale.ROOT) },
                    { it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE },
                    { it.name.trim().lowercase(Locale.ROOT) }
                )
            )

        val attendanceMap = if (attendanceRecords.isEmpty() || filteredRegisterStudents.isEmpty()) {
            emptyMap()
        } else {
            StudentDirectoryFilterHelper.buildAttendancePercentMap(filteredRegisterStudents, attendanceRecords)
        }

        val registerEntries = filteredRegisterStudents.mapIndexed { idx, stu ->
            MinorityRegisterEntry(
                serialNo = idx + 1,
                student = stu,
                attendancePercent = attendanceMap[stu.id]
            )
        }

        return MinorityReportData(
            filter = filter,
            kpis = kpis,
            wingSections = wingSections,
            grandTotalRow = grandTotalRow,
            registerEntries = registerEntries
        )
    }

    private fun buildMatrixRow(
        label: String,
        className: String,
        wing: MinorityWingGroup,
        students: List<Student>
    ): MinorityClassMatrixRow {
        var muslimBoys = 0
        var muslimGirls = 0
        var muslimOther = 0
        var otherMinBoys = 0
        var otherMinGirls = 0
        var otherMinOther = 0

        students.forEach { stu ->
            if (!stu.isMinorityEffective) return@forEach
            val isMuslim = stu.effectiveMinorityCommunity == MinorityCommunity.MUSLIM
            when (StudentGender.safeValueOf(stu.gender)) {
                StudentGender.MALE -> if (isMuslim) muslimBoys++ else otherMinBoys++
                StudentGender.FEMALE -> if (isMuslim) muslimGirls++ else otherMinGirls++
                StudentGender.OTHER -> if (isMuslim) muslimOther++ else otherMinOther++
            }
        }

        return MinorityClassMatrixRow(
            label = label,
            className = className,
            wing = wing,
            totalEnrolled = students.size,
            muslimBoys = muslimBoys,
            muslimGirls = muslimGirls,
            muslimOtherGender = muslimOther,
            otherMinorityBoys = otherMinBoys,
            otherMinorityGirls = otherMinGirls,
            otherMinorityOtherGender = otherMinOther
        )
    }

    private fun aggregateRows(
        label: String,
        className: String,
        wing: MinorityWingGroup,
        rows: List<MinorityClassMatrixRow>,
        isSubtotal: Boolean = false,
        isGrandTotal: Boolean = false
    ): MinorityClassMatrixRow {
        return MinorityClassMatrixRow(
            label = label,
            className = className,
            wing = wing,
            totalEnrolled = rows.sumOf { it.totalEnrolled },
            muslimBoys = rows.sumOf { it.muslimBoys },
            muslimGirls = rows.sumOf { it.muslimGirls },
            muslimOtherGender = rows.sumOf { it.muslimOtherGender },
            otherMinorityBoys = rows.sumOf { it.otherMinorityBoys },
            otherMinorityGirls = rows.sumOf { it.otherMinorityGirls },
            otherMinorityOtherGender = rows.sumOf { it.otherMinorityOtherGender },
            isSubtotalRow = isSubtotal,
            isGrandTotalRow = isGrandTotal
        )
    }
}
