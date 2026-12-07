package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.DailyAttendanceTrendPoint
import com.example.data.model.OverallAttendanceSummary
import com.example.data.model.Student
import com.example.data.model.StudentGender
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import java.util.Locale

data class StudentCountStats(
    val totalStudents: Int,
    val boysCount: Int,
    val girlsCount: Int,
    val otherGenderCount: Int,
    val distinctClassesCount: Int,
    val distinctSectionsCount: Int,
    val contactReadyCount: Int
)

data class RecentAttendanceSessionStat(
    val id: String,
    val dateIso: String,
    val className: String,
    val section: String,
    val totalStudents: Int,
    val presentCount: Int,
    val absentCount: Int,
    val leaveCount: Int,
    val presentPercent: Double,
    val markedByName: String,
    val sourceRole: String = "",
    val markedByUid: String = ""
)

data class RecentAttendanceOverview(
    val recordedDaysInWindow: Int,
    val sevenDayAveragePercent: Double,
    val bestDayLabel: String,
    val bestDayPercent: Double,
    val totalSessionsRecorded: Int,
    val recentSessions: List<RecentAttendanceSessionStat>
)

object DashboardStatsCalculator {

    fun computeStudentCounts(students: List<Student>): StudentCountStats {
        var boys = 0
        var girls = 0
        var other = 0
        var contactReady = 0
        val classes = HashSet<String>()
        val sections = HashSet<Pair<String, String>>()

        students.forEach { stu ->
            when (StudentGender.safeValueOf(stu.gender)) {
                StudentGender.MALE -> boys++
                StudentGender.FEMALE -> girls++
                StudentGender.OTHER -> other++
            }
            if (stu.mobileNumber.isNotBlank() || stu.alternateMobile.isNotBlank()) {
                contactReady++
            }
            if (stu.className.isNotBlank()) {
                classes.add(stu.className.trim())
                sections.add(stu.className.trim() to stu.section.trim().ifBlank { "A" })
            }
        }

        return StudentCountStats(
            totalStudents = students.size,
            boysCount = boys,
            girlsCount = girls,
            otherGenderCount = other,
            distinctClassesCount = classes.size,
            distinctSectionsCount = sections.size,
            contactReadyCount = contactReady
        )
    }

    fun computeRecentAttendance(
        records: List<AttendanceRecord>,
        sevenDayTrend: List<DailyAttendanceTrendPoint>,
        maxSessions: Int = 5
    ): RecentAttendanceOverview {
        val daysWithData = sevenDayTrend.filter { it.hasData }
        val avg7Day = if (daysWithData.isNotEmpty()) {
            daysWithData.map { it.presentPercent }.average()
        } else {
            0.0
        }
        val bestDay = daysWithData.maxByOrNull { it.presentPercent }

        val recentSessions = records
            .sortedWith(
                compareByDescending<AttendanceRecord> { it.dateIso }
                    .thenByDescending { it.updatedAt?.seconds ?: 0L }
                    .thenBy { it.className.toIntOrNull() ?: 99 }
                    .thenBy { it.section }
            )
            .take(maxSessions)
            .map { rec ->
                val total = rec.totalStudents.toInt().coerceAtLeast(0)
                val present = rec.presentCount.toInt().coerceAtLeast(0)
                val absent = rec.absentCount.toInt().coerceAtLeast(0)
                val leave = rec.leaveCount.toInt().coerceAtLeast(0)
                val pct = if (total > 0) (present * 100.0) / total else 0.0
                RecentAttendanceSessionStat(
                    id = rec.id.ifBlank { "${rec.dateIso}_${rec.className}_${rec.section}" },
                    dateIso = rec.dateIso,
                    className = rec.className,
                    section = rec.section,
                    totalStudents = total,
                    presentCount = present,
                    absentCount = absent,
                    leaveCount = leave,
                    presentPercent = pct,
                    markedByName = rec.markedByName,
                    sourceRole = rec.resolvedAttendanceSourceRole,
                    markedByUid = rec.resolvedMarkedByUid
                )
            }

        return RecentAttendanceOverview(
            recordedDaysInWindow = daysWithData.size,
            sevenDayAveragePercent = avg7Day,
            bestDayLabel = bestDay?.shortLabel ?: "--",
            bestDayPercent = bestDay?.presentPercent ?: 0.0,
            totalSessionsRecorded = records.size,
            recentSessions = recentSessions
        )
    }
}

@Composable
fun StudentCountSummaryGrid(
    students: List<Student>,
    summary: OverallAttendanceSummary,
    onOpenStudentsTab: () -> Unit,
    onOpenAttendanceTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stats = remember(students) { DashboardStatsCalculator.computeStudentCounts(students) }
    val todayPresentPct = if (summary.totalMarkedStudents > 0) {
        String.format(Locale.US, "%.1f%%", summary.presentPercent)
    } else {
        "--"
    }
    val contactPercent = if (stats.totalStudents > 0) {
        (stats.contactReadyCount * 100) / stats.totalStudents
    } else {
        0
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_student_summary_grid"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader(
            title = "विद्यार्थी संख्या एवं त्वरित सारांश",
            subtitle = "Student Counts & Live School Snapshot"
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryMetricCard(
                        title = "कुल विद्यार्थी",
                        englishLabel = "Total Students",
                        value = "${stats.totalStudents}",
                        caption = "${stats.distinctClassesCount} कक्षाएं • ${stats.distinctSectionsCount} सेक्शन",
                        icon = Icons.Default.Groups,
                        containerColor = RoyalIndigoContainer,
                        accentColor = RoyalIndigo,
                        testTag = "summary_card_total_students",
                        onClick = onOpenStudentsTab,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCard(
                        title = "बालक / बालिका",
                        englishLabel = "Gender Split",
                        value = "${stats.boysCount} / ${stats.girlsCount}",
                        caption = "बालक ${stats.boysCount} • बालिका ${stats.girlsCount}",
                        icon = Icons.Default.School,
                        containerColor = SaffronContainer,
                        accentColor = SaffronGold,
                        testTag = "summary_card_gender_split",
                        onClick = onOpenStudentsTab,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCard(
                        title = "आज की उपस्थिति",
                        englishLabel = "Today's Rate",
                        value = todayPresentPct,
                        caption = "${summary.totalPresent} उपस्थित • ${summary.markedSectionsCount}/${summary.totalSectionsCount} सेक्शन",
                        icon = Icons.Default.FactCheck,
                        containerColor = EmeraldPresentContainer,
                        accentColor = EmeraldPresent,
                        testTag = "summary_card_today_attendance",
                        onClick = onOpenAttendanceTab,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCard(
                        title = "संपर्क उपलब्ध",
                        englishLabel = "Contacts Ready",
                        value = "$contactPercent%",
                        caption = "${stats.contactReadyCount} / ${stats.totalStudents} मोबाइल दर्ज",
                        icon = Icons.Default.VerifiedUser,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        testTag = "summary_card_contacts_ready",
                        onClick = onOpenStudentsTab,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryMetricCard(
                            title = "कुल विद्यार्थी",
                            englishLabel = "Total Students",
                            value = "${stats.totalStudents}",
                            caption = "${stats.distinctClassesCount} कक्षाएं • ${stats.distinctSectionsCount} सेक्शन",
                            icon = Icons.Default.Groups,
                            containerColor = RoyalIndigoContainer,
                            accentColor = RoyalIndigo,
                            testTag = "summary_card_total_students",
                            onClick = onOpenStudentsTab,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricCard(
                            title = "बालक / बालिका",
                            englishLabel = "Gender Split",
                            value = "${stats.boysCount} / ${stats.girlsCount}",
                            caption = "बालक ${stats.boysCount} • बालिका ${stats.girlsCount}",
                            icon = Icons.Default.School,
                            containerColor = SaffronContainer,
                            accentColor = SaffronGold,
                            testTag = "summary_card_gender_split",
                            onClick = onOpenStudentsTab,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryMetricCard(
                            title = "आज की उपस्थिति",
                            englishLabel = "Today's Rate",
                            value = todayPresentPct,
                            caption = "${summary.totalPresent} उपस्थित • ${summary.markedSectionsCount}/${summary.totalSectionsCount} सेक्शन",
                            icon = Icons.Default.FactCheck,
                            containerColor = EmeraldPresentContainer,
                            accentColor = EmeraldPresent,
                            testTag = "summary_card_today_attendance",
                            onClick = onOpenAttendanceTab,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryMetricCard(
                            title = "संपर्क उपलब्ध",
                            englishLabel = "Contacts Ready",
                            value = "$contactPercent%",
                            caption = "${stats.contactReadyCount} / ${stats.totalStudents} मोबाइल दर्ज",
                            icon = Icons.Default.VerifiedUser,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            testTag = "summary_card_contacts_ready",
                            onClick = onOpenStudentsTab,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    englishLabel: String,
    value: String,
    caption: String,
    icon: ImageVector,
    containerColor: Color,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(containerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = englishLabel,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = containerColor.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = englishLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RecentAttendanceStatsCard(
    attendanceRecords: List<AttendanceRecord>,
    sevenDayTrend: List<DailyAttendanceTrendPoint>,
    canMarkAttendance: Boolean,
    onOpenClassAttendance: (className: String, section: String) -> Unit,
    onOpenAttendanceTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val overview = remember(attendanceRecords, sevenDayTrend) {
        DashboardStatsCalculator.computeRecentAttendance(attendanceRecords, sevenDayTrend)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_recent_attendance_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(EmeraldPresentContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "हालिया उपस्थिति",
                            tint = EmeraldPresent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "हालिया उपस्थिति आंकड़े (Recent Attendance)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "7-दिवसीय औसत व नवीनतम दर्ज सत्र (${overview.totalSessionsRecorded} कुल रिकॉर्ड)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onOpenAttendanceTab,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("recent_attendance_view_all_btn")
                ) {
                    Text("सभी देखें")
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // 3 Compact 7-Day Recent Stats Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecentStatMiniPill(
                    icon = Icons.Default.TrendingUp,
                    label = "7-दिन औसत",
                    value = if (overview.recordedDaysInWindow > 0) {
                        String.format(Locale.US, "%.1f%%", overview.sevenDayAveragePercent)
                    } else "--",
                    containerColor = RoyalIndigoContainer,
                    accentColor = RoyalIndigo,
                    modifier = Modifier.weight(1f)
                )
                RecentStatMiniPill(
                    icon = Icons.Default.CheckCircle,
                    label = "सर्वश्रेष्ठ दिन",
                    value = if (overview.recordedDaysInWindow > 0) {
                        "${overview.bestDayLabel} (${String.format(Locale.US, "%.0f%%", overview.bestDayPercent)})"
                    } else "--",
                    containerColor = EmeraldPresentContainer,
                    accentColor = EmeraldPresent,
                    modifier = Modifier.weight(1f)
                )
                RecentStatMiniPill(
                    icon = Icons.Default.FactCheck,
                    label = "सक्रिय दिन",
                    value = "${overview.recordedDaysInWindow}/7 दिन",
                    containerColor = SaffronContainer,
                    accentColor = SaffronGold,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            if (overview.recentSessions.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "अभी कोई हालिया उपस्थिति सत्र दर्ज नहीं हुआ है।",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (canMarkAttendance) {
                            Button(
                                onClick = onOpenAttendanceTab,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("recent_attendance_mark_now_btn")
                            ) {
                                Text("अभी उपस्थिति दर्ज करें")
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    overview.recentSessions.forEach { session ->
                        RecentSessionRow(
                            session = session,
                            onClick = { onOpenClassAttendance(session.className, session.section) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentStatMiniPill(
    icon: ImageVector,
    label: String,
    value: String,
    containerColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor.copy(alpha = 0.72f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentSessionRow(
    session: RecentAttendanceSessionStat,
    onClick: () -> Unit
) {
    val pctColor = when {
        session.presentPercent >= 85.0 -> EmeraldPresent
        session.presentPercent >= 75.0 -> SaffronGold
        else -> CrimsonAbsent
    }
    val pctBg = when {
        session.presentPercent >= 85.0 -> EmeraldPresentContainer
        session.presentPercent >= 75.0 -> SaffronContainer
        else -> CrimsonAbsentContainer
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("recent_session_${session.className}_${session.section}_${session.dateIso}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "कक्षा ${session.className}-${session.section}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = session.dateIso,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = pctBg
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f%%", session.presentPercent),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = pctColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (session.presentPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                color = pctColor,
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusCountTag("P: ${session.presentCount}", EmeraldPresentContainer, EmeraldPresent)
                    StatusCountTag("A: ${session.absentCount}", CrimsonAbsentContainer, CrimsonAbsent)
                    if (session.leaveCount > 0) {
                        StatusCountTag("L: ${session.leaveCount}", AmberLeaveContainer, AmberLeave)
                    }
                }
                if (session.markedByName.isNotBlank() || session.sourceRole.isNotBlank()) {
                    val roleTag = if (session.sourceRole.isNotBlank()) " (${session.sourceRole})" else ""
                    Text(
                        text = "द्वारा: ${session.markedByName.ifBlank { "स्टाफ" }}$roleTag",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusCountTag(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
