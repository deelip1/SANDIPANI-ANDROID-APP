package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AssignmentInd
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.OverallAttendanceSummary
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnAmberLeaveContainer
import com.example.ui.theme.OnCrimsonAbsentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import java.util.Locale

data class DashboardQuickActionItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
    val badgeText: String? = null,
    val onClick: () -> Unit
)

/**
 * Hero Student Attendance Summary Card with circular attendance percentage ring,
 * Enrolled / Present / Absent / Leave-Unmarked KPI chips, section completion progress,
 * and 1-tap Mark Attendance & Daily PDF Report actions.
 */
@Composable
fun MainAttendanceSummarySpotlightCard(
    selectedDateIso: String,
    summary: OverallAttendanceSummary,
    totalStudents: Int,
    markedSectionsCount: Int,
    totalSectionsCount: Int,
    canMarkAttendance: Boolean,
    onMarkAttendanceClick: () -> Unit,
    onExportPdfClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enrolled = totalStudents.coerceAtLeast(summary.totalEnrolled)
    val present = summary.totalPresent
    val absent = summary.totalAbsent
    val leave = summary.totalLeave
    val unmarked = (enrolled - (present + absent + leave)).coerceAtLeast(0)
    val ratePct = if (enrolled > 0) (present * 100f / enrolled) else 0f
    val sectionProgress = if (totalSectionsCount > 0) {
        (markedSectionsCount.toFloat() / totalSectionsCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("main_attendance_summary_spotlight_card")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "दैनिक छात्र उपस्थिति सारांश",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Student Attendance Summary • $selectedDateIso",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldPresentContainer
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f%%", ratePct),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = OnEmeraldPresentContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular attendance donut
                Box(
                    modifier = Modifier.size(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    Canvas(modifier = Modifier.size(92.dp)) {
                        val stroke = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke
                        )
                        if (enrolled > 0) {
                            val presentSweep = 360f * (present.toFloat() / enrolled.toFloat())
                            val absentSweep = 360f * (absent.toFloat() / enrolled.toFloat())
                            val leaveSweep = 360f * (leave.toFloat() / enrolled.toFloat())
                            drawArc(
                                color = EmeraldPresent,
                                startAngle = -90f,
                                sweepAngle = presentSweep,
                                useCenter = false,
                                style = stroke
                            )
                            if (absent > 0) {
                                drawArc(
                                    color = CrimsonAbsent,
                                    startAngle = -90f + presentSweep,
                                    sweepAngle = absentSweep,
                                    useCenter = false,
                                    style = stroke
                                )
                            }
                            if (leave > 0) {
                                drawArc(
                                    color = AmberLeave,
                                    startAngle = -90f + presentSweep + absentSweep,
                                    sweepAngle = leaveSweep,
                                    useCenter = false,
                                    style = stroke
                                )
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$present",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmeraldPresent
                        )
                        Text(
                            text = "/ $enrolled",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 2x2 KPI Mini-Tiles
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AttendanceStatMiniTile(
                            label = "उपस्थित",
                            value = "$present",
                            container = EmeraldPresentContainer,
                            content = OnEmeraldPresentContainer,
                            modifier = Modifier.weight(1f)
                        )
                        AttendanceStatMiniTile(
                            label = "अनुपस्थित",
                            value = "$absent",
                            container = CrimsonAbsentContainer,
                            content = OnCrimsonAbsentContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AttendanceStatMiniTile(
                            label = "अवकाश",
                            value = "$leave",
                            container = AmberLeaveContainer,
                            content = OnAmberLeaveContainer,
                            modifier = Modifier.weight(1f)
                        )
                        AttendanceStatMiniTile(
                            label = "शेष",
                            value = "$unmarked",
                            container = MaterialTheme.colorScheme.surfaceContainerHigh,
                            content = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (totalSectionsCount > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "दैनिक सेक्शन प्रगति (Sections Marked)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$markedSectionsCount / $totalSectionsCount सेक्शन",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { sectionProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = EmeraldPresent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (canMarkAttendance) {
                    Button(
                        onClick = onMarkAttendanceClick,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .heightIn(min = 48.dp)
                            .testTag("spotlight_mark_attendance_btn")
                    ) {
                        Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("उपस्थिति दर्ज करें", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                    }
                }
                FilledTonalButton(
                    onClick = onExportPdfClick,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("spotlight_export_pdf_btn")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("दैनिक PDF", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun AttendanceStatMiniTile(
    label: String,
    value: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = container,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = content
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = content.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Responsive Quick-Access Grid (2 columns on phone, 3 on tablet) for core school management tasks.
 */
@Composable
fun SchoolManagementQuickActionsGrid(
    isAdminOrPrincipal: Boolean,
    unifiedTeacherCount: Int,
    pendingApprovalsCount: Int,
    unreadNotificationsCount: Int,
    todayArrangementsCount: Int,
    onOpenAttendance: () -> Unit,
    onOpenStudents: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenCentralizedTeacherHub: () -> Unit,
    onOpenDailyArrangements: () -> Unit,
    onOpenDakshata: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenTransport: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = buildList {
        add(
            DashboardQuickActionItem(
                id = "quick_attendance",
                title = "उपस्थिति दर्ज",
                subtitle = "कक्षा-वार हाज़िरी",
                icon = Icons.Default.CheckCircle,
                containerColor = EmeraldPresentContainer,
                contentColor = OnEmeraldPresentContainer,
                onClick = onOpenAttendance
            )
        )
        add(
            DashboardQuickActionItem(
                id = "quick_students",
                title = "छात्र डायरेक्टरी",
                subtitle = "प्रोफ़ाइल व प्रवेश",
                icon = Icons.Default.School,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = onOpenStudents
            )
        )
        add(
            DashboardQuickActionItem(
                id = "quick_timetable",
                title = "समय सारिणी",
                subtitle = "मेरी व कक्षा सारिणी",
                icon = Icons.Default.CalendarMonth,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = onOpenTimetable
            )
        )
        if (isAdminOrPrincipal) {
            add(
                DashboardQuickActionItem(
                    id = "quick_teacher_hub",
                    title = "केंद्रीय शिक्षक हब",
                    subtitle = "$unifiedTeacherCount शिक्षक • आवंटन व अनुमतियाँ",
                    icon = Icons.Default.AssignmentInd,
                    containerColor = SaffronContainer,
                    contentColor = Color(0xFF7C2D12),
                    badgeText = if (pendingApprovalsCount > 0) "$pendingApprovalsCount लंबित" else null,
                    onClick = onOpenCentralizedTeacherHub
                )
            )
            add(
                DashboardQuickActionItem(
                    id = "quick_arrangements",
                    title = "दैनिक अरेंजमेंट",
                    subtitle = "खाली शिक्षक व्यवस्था",
                    icon = Icons.Default.SwapHoriz,
                    containerColor = AmberLeaveContainer,
                    contentColor = OnAmberLeaveContainer,
                    badgeText = if (todayArrangementsCount > 0) "$todayArrangementsCount आज" else null,
                    onClick = onOpenDailyArrangements
                )
            )
        }
        add(
            DashboardQuickActionItem(
                id = "quick_dakshata",
                title = "दक्षता एवं परीक्षा",
                subtitle = "अंक, विश्लेषण व योजना",
                icon = Icons.Default.Assessment,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                onClick = onOpenDakshata
            )
        )
        add(
            DashboardQuickActionItem(
                id = "quick_notifications",
                title = "सूचना केंद्र",
                subtitle = "अरेंजमेंट व बदलाव अलर्ट",
                icon = Icons.Default.NotificationsActive,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = RoyalIndigo,
                badgeText = if (unreadNotificationsCount > 0) "$unreadNotificationsCount नए" else null,
                onClick = onOpenNotifications
            )
        )
        add(
            DashboardQuickActionItem(
                id = "quick_transport",
                title = "परिवहन व बस",
                subtitle = "रूट व बस हाज़िरी",
                icon = Icons.Default.DirectionsBus,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.primary,
                onClick = onOpenTransport
            )
        )
        add(
            DashboardQuickActionItem(
                id = "quick_announcements",
                title = "स्कूल सूचनाएं",
                subtitle = "प्रशासनिक प्रसारण",
                icon = Icons.Default.Campaign,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = SaffronGold,
                onClick = onOpenAnnouncements
            )
        )
        add(
            DashboardQuickActionItem(
                id = "quick_reports",
                title = "रिपोर्ट व PDF",
                subtitle = "मासिक व साप्ताहिक",
                icon = Icons.Default.Groups,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.secondary,
                onClick = onOpenReports
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("school_management_quick_actions_grid"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "त्वरित विद्यालय प्रबंधन (Quick Access)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cols = if (maxWidth >= 560.dp) 3 else 2
            val rows = actions.chunked(cols)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            QuickActionTileCard(
                                item = item,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(cols - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTileCard(
    item: DashboardQuickActionItem,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = item.onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .heightIn(min = 96.dp)
            .testTag(item.id)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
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
                        .background(item.containerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = item.contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (!item.badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CrimsonAbsentContainer
                    ) {
                        Text(
                            text = item.badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = OnCrimsonAbsentContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
