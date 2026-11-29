package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.Student
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class MonthlyAttendanceDayPoint(
    val dayOfMonth: Int,
    val dateIso: String,
    val presentCount: Int,
    val absentCount: Int,
    val leaveCount: Int,
    val totalMarked: Int,
    val attendancePercent: Double,
    val hasData: Boolean
)

data class MonthlyClassSummary(
    val className: String,
    val averagePercent: Double,
    val totalPresent: Int,
    val totalAbsent: Int,
    val recordedSessions: Int
)

data class MonthlyAttendanceReport(
    val year: Int,
    val monthZeroBased: Int, // Calendar.JANUARY .. Calendar.DECEMBER
    val monthYearIsoPrefix: String, // "YYYY-MM"
    val monthDisplayLabel: String, // e.g. "November 2026"
    val daysInMonth: Int,
    val dailyPoints: List<MonthlyAttendanceDayPoint>,
    val recordedDaysCount: Int,
    val averageAttendancePercent: Double,
    val totalPresentSum: Int,
    val totalAbsentSum: Int,
    val totalLeaveSum: Int,
    val bestDay: MonthlyAttendanceDayPoint?,
    val lowestDay: MonthlyAttendanceDayPoint?,
    val classSummaries: List<MonthlyClassSummary>
) {
    val hasAnyData: Boolean
        get() = recordedDaysCount > 0
}

/**
 * Pure-Kotlin aggregator for the Dashboard's Vico Monthly Attendance Charts section.
 * Computes daily attendance percentages and Present/Absent counts across all days of the
 * selected/current calendar month from real Firestore `AttendanceRecord` data.
 */
object MonthlyAttendanceChartHelper {

    fun parseYearMonthFromIso(dateIso: String): Pair<Int, Int> {
        val parts = dateIso.trim().split("-")
        if (parts.size >= 2) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            if (y != null && m != null && m in 1..12) {
                return y to (m - 1)
            }
        }
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun shiftYearMonth(year: Int, monthZeroBased: Int, deltaMonths: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            add(Calendar.MONTH, deltaMonths)
        }
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun computeMonthlyReport(
        year: Int,
        monthZeroBased: Int,
        attendanceRecords: List<AttendanceRecord>,
        students: List<Student> = emptyList()
    ): MonthlyAttendanceReport {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased.coerceIn(0, 11))
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val prefix = String.format(Locale.US, "%04d-%02d", year, monthZeroBased + 1)
        val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)

        val monthRecords = attendanceRecords.filter { it.dateIso.startsWith(prefix) }
        val recordsByDate = monthRecords.groupBy { it.dateIso }

        val dailyPoints = (1..daysInMonth).map { day ->
            val dateIso = String.format(Locale.US, "%s-%02d", prefix, day)
            val recs = recordsByDate[dateIso].orEmpty()
            if (recs.isEmpty()) {
                MonthlyAttendanceDayPoint(
                    dayOfMonth = day,
                    dateIso = dateIso,
                    presentCount = 0,
                    absentCount = 0,
                    leaveCount = 0,
                    totalMarked = 0,
                    attendancePercent = 0.0,
                    hasData = false
                )
            } else {
                val present = recs.sumOf { it.presentCount.toInt() }
                val absent = recs.sumOf { it.absentCount.toInt() }
                val leave = recs.sumOf { it.leaveCount.toInt() }
                val total = recs.sumOf {
                    val sumEntries = (it.presentCount + it.absentCount + it.leaveCount).toInt()
                    maxOf(it.totalStudents.toInt(), sumEntries)
                }
                val pct = if (total > 0) (present * 100.0) / total else 0.0
                MonthlyAttendanceDayPoint(
                    dayOfMonth = day,
                    dateIso = dateIso,
                    presentCount = present,
                    absentCount = absent,
                    leaveCount = leave,
                    totalMarked = total,
                    attendancePercent = pct.coerceIn(0.0, 100.0),
                    hasData = total > 0
                )
            }
        }

        val markedDays = dailyPoints.filter { it.hasData }
        val totalPresent = markedDays.sumOf { it.presentCount }
        val totalAbsent = markedDays.sumOf { it.absentCount }
        val totalLeave = markedDays.sumOf { it.leaveCount }
        val totalMarkedAll = markedDays.sumOf { it.totalMarked }
        val avgPct = if (totalMarkedAll > 0) {
            (totalPresent * 100.0) / totalMarkedAll
        } else {
            0.0
        }

        val bestDay = markedDays.maxByOrNull { it.attendancePercent }
        val lowestDay = markedDays.minByOrNull { it.attendancePercent }

        val enrolledClasses = students.map { it.className }.filter { it.isNotBlank() }.toSet()
        val recordsByClass = monthRecords.groupBy { it.className }
        val allClasses = (enrolledClasses + recordsByClass.keys)
            .filter { it.isNotBlank() }
            .sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it }))

        val classSummaries = allClasses.mapNotNull { cls ->
            val clsRecs = recordsByClass[cls].orEmpty()
            if (clsRecs.isEmpty()) return@mapNotNull null
            val p = clsRecs.sumOf { it.presentCount.toInt() }
            val a = clsRecs.sumOf { it.absentCount.toInt() }
            val t = clsRecs.sumOf {
                maxOf(it.totalStudents.toInt(), (it.presentCount + it.absentCount + it.leaveCount).toInt())
            }
            val pct = if (t > 0) (p * 100.0) / t else 0.0
            MonthlyClassSummary(
                className = cls,
                averagePercent = pct.coerceIn(0.0, 100.0),
                totalPresent = p,
                totalAbsent = a,
                recordedSessions = clsRecs.size
            )
        }

        return MonthlyAttendanceReport(
            year = year,
            monthZeroBased = monthZeroBased,
            monthYearIsoPrefix = prefix,
            monthDisplayLabel = monthLabel,
            daysInMonth = daysInMonth,
            dailyPoints = dailyPoints,
            recordedDaysCount = markedDays.size,
            averageAttendancePercent = avgPct.coerceIn(0.0, 100.0),
            totalPresentSum = totalPresent,
            totalAbsentSum = totalAbsent,
            totalLeaveSum = totalLeave,
            bestDay = bestDay,
            lowestDay = lowestDay,
            classSummaries = classSummaries
        )
    }
}
