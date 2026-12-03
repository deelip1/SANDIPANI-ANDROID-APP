package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.Student
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Aggregated single-day attendance summary inside a 7-day rolling school week window.
 */
data class WeeklyAttendanceDayPoint(
    val dateIso: String,
    val shortDayLabel: String,
    val dayNumberLabel: String,
    val presentCount: Int,
    val absentCount: Int,
    val leaveCount: Int,
    val totalStudents: Int,
    val attendancePercent: Float,
    val isMarked: Boolean
)

/**
 * Aggregated 7-day weekly attendance summary rendered by the Vico bar chart on the Dashboard.
 */
data class WeeklyAttendanceSummary(
    val startDateIso: String,
    val endDateIso: String,
    val rangeDisplayLabel: String,
    val days: List<WeeklyAttendanceDayPoint>,
    val markedDaysCount: Int,
    val totalPresent: Int,
    val totalAbsent: Int,
    val totalLeave: Int,
    val averageAttendancePercent: Float,
    val peakDay: WeeklyAttendanceDayPoint?
) {
    val hasAnyData: Boolean get() = markedDaysCount > 0
}

/**
 * Pure JVM helper that aggregates school-wide daily attendance records into a rolling 7-day
 * weekly summary anchored at [anchorDateIso] (`yyyy-MM-dd`).
 */
object WeeklyAttendanceSummaryHelper {

    private val DAY_LABELS_HI_EN = arrayOf(
        "रवि", // Sun
        "सोम", // Mon
        "मंगल", // Tue
        "बुध", // Wed
        "गुरु", // Thu
        "शुक्र", // Fri
        "शनि"  // Sat
    )

    private val MONTH_SHORT = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    fun buildLast7DaysSummary(
        attendanceRecords: List<AttendanceRecord>,
        students: List<Student>,
        anchorDateIso: String
    ): WeeklyAttendanceSummary {
        val anchorCal = parseIsoToCalendar(anchorDateIso)
        val byDate = attendanceRecords.groupBy { it.dateIso.trim() }
        val fallbackTotal = students.size.coerceAtLeast(0)

        val dayPoints = mutableListOf<WeeklyAttendanceDayPoint>()
        for (offset in -6..0) {
            val dayCal = (anchorCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, offset)
            }
            val iso = formatIso(dayCal)
            val dow = dayCal.get(Calendar.DAY_OF_WEEK).coerceIn(1, 7)
            val shortLabel = DAY_LABELS_HI_EN[dow - 1]
            val dayNum = dayCal.get(Calendar.DAY_OF_MONTH).toString()

            val dayRecords = byDate[iso].orEmpty()
            val present = dayRecords.sumOf { it.presentCount.toInt().coerceAtLeast(0) }
            val absent = dayRecords.sumOf { it.absentCount.toInt().coerceAtLeast(0) }
            val leave = dayRecords.sumOf { it.leaveCount.toInt().coerceAtLeast(0) }
            val recordedTotal = dayRecords.sumOf { it.totalStudents.toInt().coerceAtLeast(0) }
            val effectiveTotal = if (recordedTotal > 0) recordedTotal else (present + absent + leave)
            val isMarked = dayRecords.isNotEmpty() && effectiveTotal > 0
            val denom = if (effectiveTotal > 0) effectiveTotal else fallbackTotal
            val pct = if (isMarked && denom > 0) {
                ((present.toFloat() / denom.toFloat()) * 100f).coerceIn(0f, 100f)
            } else {
                0f
            }

            dayPoints.add(
                WeeklyAttendanceDayPoint(
                    dateIso = iso,
                    shortDayLabel = shortLabel,
                    dayNumberLabel = dayNum,
                    presentCount = present,
                    absentCount = absent,
                    leaveCount = leave,
                    totalStudents = effectiveTotal,
                    attendancePercent = pct,
                    isMarked = isMarked
                )
            )
        }

        val markedDays = dayPoints.filter { it.isMarked }
        val totalPresent = markedDays.sumOf { it.presentCount }
        val totalAbsent = markedDays.sumOf { it.absentCount }
        val totalLeave = markedDays.sumOf { it.leaveCount }
        val avgPct = if (markedDays.isNotEmpty()) {
            markedDays.map { it.attendancePercent }.average().toFloat()
        } else {
            0f
        }
        val peak = markedDays.maxByOrNull { it.presentCount }

        val startCal = (anchorCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, -6) }
        val startIso = formatIso(startCal)
        val endIso = formatIso(anchorCal)
        val rangeLabel = "${startCal.get(Calendar.DAY_OF_MONTH)} ${MONTH_SHORT[startCal.get(Calendar.MONTH)]} – " +
            "${anchorCal.get(Calendar.DAY_OF_MONTH)} ${MONTH_SHORT[anchorCal.get(Calendar.MONTH)]}"

        return WeeklyAttendanceSummary(
            startDateIso = startIso,
            endDateIso = endIso,
            rangeDisplayLabel = rangeLabel,
            days = dayPoints,
            markedDaysCount = markedDays.size,
            totalPresent = totalPresent,
            totalAbsent = totalAbsent,
            totalLeave = totalLeave,
            averageAttendancePercent = avgPct,
            peakDay = peak
        )
    }

    private fun parseIsoToCalendar(dateIso: String): Calendar {
        val cal = Calendar.getInstance()
        val parts = dateIso.trim().split("-")
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].toIntOrNull()
            if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, m - 1)
                cal.set(Calendar.DAY_OF_MONTH, d)
                return cal
            }
        }
        return cal
    }

    private fun formatIso(cal: Calendar): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(cal.time)
    }
}
