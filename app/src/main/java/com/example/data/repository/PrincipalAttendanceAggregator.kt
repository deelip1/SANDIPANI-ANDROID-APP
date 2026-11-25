package com.example.data.repository

import com.example.data.model.AttendanceRecord
import com.example.data.model.CalendarDaySummary
import com.example.data.model.ClassAggregatedAttendance
import com.example.data.model.ClassSectionAttendanceSummary
import com.example.data.model.DailyAttendanceTrendPoint
import com.example.data.model.PrincipalDashboardAnalytics
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.Student
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class CalendarGridCell(
    val dayOfMonth: Int?,
    val dateIso: String?
)

/**
 * Pure aggregator that combines Firestore `students` and `attendance_records` documents into
 * class-wise attendance percentages (rolling up sections per class), a 7-day school trend,
 * and per-date calendar attendance summaries for the Principal visual dashboard.
 */
object PrincipalAttendanceAggregator {

    const val LOW_ATTENDANCE_THRESHOLD_PCT = 75.0

    fun aggregate(
        dateIso: String,
        students: List<Student>,
        allAttendanceRecords: List<AttendanceRecord>
    ): PrincipalDashboardAnalytics {
        val recordsForDate = allAttendanceRecords.filter { it.dateIso == dateIso }
        val groupedStudents = students.groupBy { it.className.trim() to it.section.trim() }
        val recordByClassSec = recordsForDate.associateBy { it.className.trim() to it.section.trim() }

        val allClassSecKeys = (groupedStudents.keys + recordByClassSec.keys)
            .filter { it.first.isNotBlank() }
            .sortedWith(compareBy({ classSortIndex(it.first) }, { it.first }, { it.second }))

        val sectionSummaries = allClassSecKeys.map { (cls, sec) ->
            val enrolled = groupedStudents[cls to sec]?.size ?: 0
            val rec = recordByClassSec[cls to sec]
            val total = if (rec != null) maxOf(enrolled, rec.totalStudents.toInt()) else enrolled
            ClassSectionAttendanceSummary(
                className = cls,
                section = sec,
                totalStudents = total,
                presentCount = rec?.presentCount?.toInt() ?: 0,
                absentCount = rec?.absentCount?.toInt() ?: 0,
                leaveCount = rec?.leaveCount?.toInt() ?: 0,
                attendanceMarked = rec != null,
                markedByName = rec?.markedByName ?: "",
                markedByRole = rec?.markedByRole ?: "",
                record = rec
            )
        }

        val classAggregates = sectionSummaries
            .groupBy { it.className }
            .entries
            .sortedWith(compareBy({ classSortIndex(it.key) }, { it.key }))
            .map { (className, sections) ->
                val markedSections = sections.filter { it.attendanceMarked }
                ClassAggregatedAttendance(
                    className = className,
                    sectionsCount = sections.size,
                    markedSectionsCount = markedSections.size,
                    totalStudents = sections.sumOf { it.totalStudents },
                    markedStudents = markedSections.sumOf { it.totalStudents },
                    presentCount = markedSections.sumOf { it.presentCount },
                    absentCount = markedSections.sumOf { it.absentCount },
                    leaveCount = markedSections.sumOf { it.leaveCount },
                    sections = sections
                )
            }

        val markedClasses = classAggregates.filter { it.hasAnyMarked }
        val highestClass = markedClasses.maxByOrNull { it.presentPercent }
        val lowestClass = markedClasses.minByOrNull { it.presentPercent }
        val lowCount = markedClasses.count { it.presentPercent < LOW_ATTENDANCE_THRESHOLD_PCT }
        val avgClassPct = if (markedClasses.isNotEmpty()) {
            markedClasses.map { it.presentPercent }.average()
        } else {
            0.0
        }

        val calendarDaySummaries = buildCalendarDaySummaries(allAttendanceRecords)
        val sevenDayTrend = buildSevenDayTrend(dateIso, calendarDaySummaries)

        return PrincipalDashboardAnalytics(
            dateIso = dateIso,
            classAggregates = classAggregates,
            sevenDayTrend = sevenDayTrend,
            calendarDaySummaries = calendarDaySummaries,
            highestClass = highestClass,
            lowestClass = lowestClass,
            lowAttendanceClassesCount = lowCount,
            averageClassPresentPercent = avgClassPct
        )
    }

    fun buildCalendarDaySummaries(
        allAttendanceRecords: List<AttendanceRecord>
    ): Map<String, CalendarDaySummary> {
        return allAttendanceRecords
            .filter { it.dateIso.isNotBlank() }
            .groupBy { it.dateIso }
            .mapValues { (iso, dayRecords) ->
                val totalMarked = dayRecords.sumOf { it.totalStudents.toInt() }
                val present = dayRecords.sumOf { it.presentCount.toInt() }
                val absent = dayRecords.sumOf { it.absentCount.toInt() }
                val leave = dayRecords.sumOf { it.leaveCount.toInt() }
                val hasData = dayRecords.isNotEmpty() && totalMarked > 0
                val pct = if (hasData) (present * 100.0) / totalMarked else 0.0
                CalendarDaySummary(
                    dateIso = iso,
                    presentPercent = pct,
                    totalMarkedStudents = totalMarked,
                    presentCount = present,
                    absentCount = absent,
                    leaveCount = leave,
                    markedSectionsCount = dayRecords.size,
                    hasData = hasData
                )
            }
    }

    /**
     * Generates a 7-column Sun..Sat grid of [CalendarGridCell]s for the given [year] and
     * 0-based [monthZeroBased] (`Calendar.JANUARY` = 0 .. `Calendar.DECEMBER` = 11).
     */
    fun buildMonthGrid(year: Int, monthZeroBased: Int): List<CalendarGridCell> {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDayOfWeekOffset = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = mutableListOf<CalendarGridCell>()

        repeat(firstDayOfWeekOffset) {
            cells += CalendarGridCell(dayOfMonth = null, dateIso = null)
        }
        for (day in 1..daysInMonth) {
            val iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, day)
            cells += CalendarGridCell(dayOfMonth = day, dateIso = iso)
        }
        while (cells.size % 7 != 0) {
            cells += CalendarGridCell(dayOfMonth = null, dateIso = null)
        }
        return cells
    }

    fun parseYearMonth(dateIso: String): Pair<Int, Int> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        runCatching { isoFmt.parse(dateIso) }.getOrNull()?.let { cal.time = it }
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun formatReadableDate(dateIso: String): String {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.US)
        val parsed = runCatching { isoFmt.parse(dateIso) }.getOrNull()
        return if (parsed != null) outFmt.format(parsed) else dateIso
    }

    fun formatMonthTitle(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.US).format(cal.time)
    }

    private fun buildSevenDayTrend(
        endDateIso: String,
        daySummaries: Map<String, CalendarDaySummary>
    ): List<DailyAttendanceTrendPoint> {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("dd/MM", Locale.US)
        val anchorCal = Calendar.getInstance()
        runCatching { isoFmt.parse(endDateIso) }.getOrNull()?.let { anchorCal.time = it }

        return (-6..0).map { offset ->
            val cal = (anchorCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, offset)
            }
            val iso = isoFmt.format(cal.time)
            val label = labelFmt.format(cal.time)
            val daySummary = daySummaries[iso]

            DailyAttendanceTrendPoint(
                dateIso = iso,
                shortLabel = label,
                presentPercent = daySummary?.presentPercent ?: 0.0,
                totalMarkedStudents = daySummary?.totalMarkedStudents ?: 0,
                hasData = daySummary?.hasData == true
            )
        }
    }

    private fun classSortIndex(className: String): Int {
        val idx = SCHOOL_CLASSES.indexOfFirst { it.equals(className.trim(), ignoreCase = true) }
        return if (idx >= 0) idx else (className.trim().toIntOrNull()?.plus(100) ?: 999)
    }
}
