package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import java.util.Locale

enum class AttendanceStandingTier(val hindiLabel: String, val englishLabel: String) {
    NO_DATA("उपस्थिति रिकॉर्ड शेष", "No Records Yet"),
    EXCELLENT("उत्कृष्ट उपस्थिति (≥ 90%)", "Excellent"),
    GOOD("नियमित उपस्थिति (75–89%)", "Regular"),
    ATTENTION("ध्यान आवश्यक (60–74%)", "Needs Attention"),
    LOW_ALERT("कम उपस्थिति (< 60%)", "Low Attendance Alert")
}

data class StudentAttendanceHistoryEntry(
    val dateIso: String,
    val status: AttendanceStatus,
    val className: String,
    val section: String,
    val markedByName: String,
    val markedByRole: String
)

data class StudentMonthlyAttendanceStat(
    val yearMonth: String,
    val totalDays: Int,
    val presentDays: Int,
    val absentDays: Int,
    val leaveDays: Int,
    val attendancePercent: Double
)

data class StudentAttendanceProfileSummary(
    val totalRecordedDays: Int,
    val presentDays: Int,
    val absentDays: Int,
    val leaveDays: Int,
    val overallAttendancePercent: Double,
    val standingTier: AttendanceStandingTier,
    val currentPresentStreak: Int,
    val lastRecordedDateIso: String?,
    val lastRecordedStatus: AttendanceStatus?,
    val recentHistory: List<StudentAttendanceHistoryEntry>,
    val monthlyStats: List<StudentMonthlyAttendanceStat>
)

/**
 * Pure Kotlin analytics helper that computes an individual student's overall attendance
 * percentage, Present/Absent/Leave breakdown, standing tier, consecutive present streak,
 * monthly statistics, date-by-date timeline, and printable single-student report data.
 */
object StudentAttendanceAnalyticsHelper {

    fun computeProfileSummary(
        studentId: String,
        attendanceRecords: List<AttendanceRecord>
    ): StudentAttendanceProfileSummary {
        if (studentId.isBlank()) {
            return emptySummary()
        }

        // Deduplicate by dateIso (latest record wins if multiple entries exist for same day)
        val byDate = linkedMapOf<String, StudentAttendanceHistoryEntry>()
        attendanceRecords
            .sortedByDescending { it.dateIso }
            .forEach { record ->
                val rawStatus = record.entries[studentId] ?: return@forEach
                val dateKey = record.dateIso.trim()
                if (dateKey.isEmpty() || dateKey in byDate) return@forEach
                byDate[dateKey] = StudentAttendanceHistoryEntry(
                    dateIso = dateKey,
                    status = AttendanceStatus.safeValueOf(rawStatus),
                    className = record.className,
                    section = record.section,
                    markedByName = record.markedByName,
                    markedByRole = record.markedByRole
                )
            }

        val sortedHistory = byDate.values.sortedByDescending { it.dateIso }
        if (sortedHistory.isEmpty()) {
            return emptySummary()
        }

        val total = sortedHistory.size
        val present = sortedHistory.count { it.status == AttendanceStatus.PRESENT }
        val absent = sortedHistory.count { it.status == AttendanceStatus.ABSENT }
        val leave = sortedHistory.count { it.status == AttendanceStatus.LEAVE }
        val percent = (present * 100.0) / total

        val tier = when {
            percent >= 90.0 -> AttendanceStandingTier.EXCELLENT
            percent >= 75.0 -> AttendanceStandingTier.GOOD
            percent >= 60.0 -> AttendanceStandingTier.ATTENTION
            else -> AttendanceStandingTier.LOW_ALERT
        }

        var streak = 0
        for (entry in sortedHistory) {
            if (entry.status == AttendanceStatus.PRESENT) {
                streak++
            } else {
                break
            }
        }

        val monthlyStats = sortedHistory
            .groupBy { it.dateIso.take(7) }
            .entries
            .sortedByDescending { it.key }
            .map { (ym, entries) ->
                val mTotal = entries.size
                val mPresent = entries.count { it.status == AttendanceStatus.PRESENT }
                val mAbsent = entries.count { it.status == AttendanceStatus.ABSENT }
                val mLeave = entries.count { it.status == AttendanceStatus.LEAVE }
                StudentMonthlyAttendanceStat(
                    yearMonth = ym,
                    totalDays = mTotal,
                    presentDays = mPresent,
                    absentDays = mAbsent,
                    leaveDays = mLeave,
                    attendancePercent = if (mTotal > 0) (mPresent * 100.0) / mTotal else 0.0
                )
            }

        return StudentAttendanceProfileSummary(
            totalRecordedDays = total,
            presentDays = present,
            absentDays = absent,
            leaveDays = leave,
            overallAttendancePercent = percent,
            standingTier = tier,
            currentPresentStreak = streak,
            lastRecordedDateIso = sortedHistory.first().dateIso,
            lastRecordedStatus = sortedHistory.first().status,
            recentHistory = sortedHistory,
            monthlyStats = monthlyStats
        )
    }

    fun buildSingleStudentReportData(
        schoolName: String,
        student: Student,
        summary: StudentAttendanceProfileSummary
    ): PrintableAttendanceReportData {
        val resolvedSchool = schoolName.ifBlank { SCHOOL_FULL_NAME_HI }
        val rows = summary.recentHistory.mapIndexed { idx, entry ->
            PrintableStudentAttendanceRow(
                serialNo = idx + 1,
                dateIso = entry.dateIso,
                className = entry.className.ifBlank { student.className },
                section = entry.section.ifBlank { student.section },
                rollNo = student.rollNo.ifBlank { "-" },
                studentName = student.name,
                fatherName = student.fatherName,
                mobileNumber = student.mobileNumber,
                status = entry.status.name,
                markedByName = entry.markedByName,
                markedByRole = entry.markedByRole
            )
        }
        val cleanName = student.name.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "Student" }
        val pctLabel = String.format(Locale.US, "%.1f%%", summary.overallAttendancePercent)

        return PrintableAttendanceReportData(
            schoolName = resolvedSchool,
            scope = AttendancePrintScope.CLASS_HISTORY_ALL_DATES,
            reportTitleHi = "विद्यार्थी उपस्थिति प्रोफ़ाइल — ${student.name} (कक्षा ${student.className}-${student.section})",
            reportTitleEn = "Student Attendance Profile — ${student.name} (Class ${student.className}-${student.section})",
            subtitle = "रोल नं.: ${student.rollNo.ifBlank { "-" }} • कुल उपस्थिति: $pctLabel (${summary.presentDays}/${summary.totalRecordedDays} दिन)",
            dateIso = summary.lastRecordedDateIso.orEmpty(),
            className = student.className,
            section = student.section,
            rows = rows,
            totalCount = rows.size,
            presentCount = summary.presentDays,
            absentCount = summary.absentDays,
            leaveCount = summary.leaveDays,
            notMarkedCount = 0,
            presentPercent = summary.overallAttendancePercent,
            distinctDatesCount = rows.size,
            fileSlug = "Student_Attendance_${cleanName}_${student.className}_${student.section}"
        )
    }

    fun buildParentWhatsAppSummary(
        schoolName: String,
        student: Student,
        summary: StudentAttendanceProfileSummary
    ): String {
        val pct = String.format(Locale.US, "%.1f%%", summary.overallAttendancePercent)
        val greetingName = student.fatherName.ifBlank { student.name }
        return buildString {
            appendLine("📋 विद्यार्थी उपस्थिति रिपोर्ट — ${schoolName.ifBlank { SCHOOL_FULL_NAME_HI }}")
            appendLine("नमस्ते $greetingName जी,")
            appendLine("विद्यार्थी: ${student.name} (कक्षा ${student.className}-${student.section}, रोल नं.: ${student.rollNo.ifBlank { "-" }})")
            if (summary.totalRecordedDays > 0) {
                appendLine("📊 कुल उपस्थिति प्रतिशत: $pct (${summary.standingTier.hindiLabel})")
                appendLine("✅ उपस्थित: ${summary.presentDays} दिन | ❌ अनुपस्थित: ${summary.absentDays} दिन | 🟡 अवकाश: ${summary.leaveDays} दिन (कुल ${summary.totalRecordedDays} कार्यदिवस)")
                if (summary.lastRecordedDateIso != null && summary.lastRecordedStatus != null) {
                    appendLine("अंतिम दर्ज दिनांक: ${summary.lastRecordedDateIso} (${summary.lastRecordedStatus.hindiLabel})")
                }
            } else {
                appendLine("अभी तक कोई उपस्थिति रिकॉर्ड दर्ज नहीं हुआ है।")
            }
        }.trim()
    }

    private fun emptySummary() = StudentAttendanceProfileSummary(
        totalRecordedDays = 0,
        presentDays = 0,
        absentDays = 0,
        leaveDays = 0,
        overallAttendancePercent = 0.0,
        standingTier = AttendanceStandingTier.NO_DATA,
        currentPresentStreak = 0,
        lastRecordedDateIso = null,
        lastRecordedStatus = null,
        recentHistory = emptyList(),
        monthlyStats = emptyList()
    )
}
