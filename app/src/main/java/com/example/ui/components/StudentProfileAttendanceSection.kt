package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceStatus
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnCrimsonAbsentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.AttendanceStandingTier
import com.example.util.StudentAttendanceProfileSummary
import java.util.Locale

/**
 * Rich Material 3 attendance summary card for the Student Detail Profile screen.
 * Displays an animated overall attendance percentage ring, standing badge, Present/Absent/Leave
 * counters, monthly breakdown chips, collapsible date-by-date timeline, and quick Print/WhatsApp actions.
 */
@Composable
fun StudentAttendanceOverviewCard(
    summary: StudentAttendanceProfileSummary,
    canExportReports: Boolean,
    canSendWhatsApp: Boolean,
    onPrintAttendanceReport: (() -> Unit)?,
    onShareParentWhatsApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showFullHistory by remember { mutableStateOf(false) }

    val (ringColor, badgeBg, badgeFg) = when (summary.standingTier) {
        AttendanceStandingTier.EXCELLENT,
        AttendanceStandingTier.GOOD -> Triple(EmeraldPresent, EmeraldPresentContainer, OnEmeraldPresentContainer)
        AttendanceStandingTier.ATTENTION -> Triple(AmberLeave, AmberLeaveContainer, AmberLeave)
        AttendanceStandingTier.LOW_ALERT -> Triple(CrimsonAbsent, CrimsonAbsentContainer, OnCrimsonAbsentContainer)
        AttendanceStandingTier.NO_DATA -> Triple(
            MaterialTheme.colorScheme.outline,
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    val animatedProgress by animateFloatAsState(
        targetValue = (summary.overallAttendancePercent.toFloat() / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "student_attendance_ring"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("student_profile_attendance_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row: Animated Percentage Ring + Standing Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .testTag("student_attendance_percentage_gauge"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(92.dp)) {
                        val strokeWidth = 10.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (summary.totalRecordedDays > 0) {
                                String.format(Locale.US, "%.1f%%", summary.overallAttendancePercent)
                            } else {
                                "—"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ringColor
                        )
                        Text(
                            text = "उपस्थिति",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "समग्र उपस्थिति प्रतिशत (Overall Attendance)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = summary.standingTier.hindiLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    if (summary.currentPresentStreak >= 2) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = SaffronGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${summary.currentPresentStreak} दिन लगातार उपस्थित",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = SaffronGold
                            )
                        }
                    } else if (summary.lastRecordedDateIso != null && summary.lastRecordedStatus != null) {
                        Text(
                            text = "अंतिम दर्ज: ${summary.lastRecordedDateIso} (${summary.lastRecordedStatus.hindiLabel})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "अभी तक कोई दैनिक उपस्थिति दर्ज नहीं हुई है।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4 Counter Tiles: Total, Present, Absent, Leave
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProfileAttendanceStatTile(
                    label = "कुल दिन",
                    value = "${summary.totalRecordedDays}",
                    bg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    fg = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                ProfileAttendanceStatTile(
                    label = "उपस्थित",
                    value = "${summary.presentDays}",
                    bg = EmeraldPresentContainer,
                    fg = OnEmeraldPresentContainer,
                    modifier = Modifier.weight(1f)
                )
                ProfileAttendanceStatTile(
                    label = "अनुपस्थित",
                    value = "${summary.absentDays}",
                    bg = CrimsonAbsentContainer,
                    fg = OnCrimsonAbsentContainer,
                    modifier = Modifier.weight(1f)
                )
                ProfileAttendanceStatTile(
                    label = "अवकाश",
                    value = "${summary.leaveDays}",
                    bg = SaffronContainer,
                    fg = SaffronGold,
                    modifier = Modifier.weight(1f)
                )
            }

            // Monthly Breakdown Chips
            if (summary.monthlyStats.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "मासिक सारांश (Monthly Breakdown)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(summary.monthlyStats, key = { it.yearMonth }) { stat ->
                            val chipBg = when {
                                stat.attendancePercent >= 75.0 -> EmeraldPresentContainer.copy(alpha = 0.7f)
                                stat.attendancePercent >= 60.0 -> SaffronContainer
                                else -> CrimsonAbsentContainer.copy(alpha = 0.7f)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = chipBg
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = stat.yearMonth,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.0f%%", stat.attendancePercent)} (${stat.presentDays}/${stat.totalDays})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Attendance Timeline
            if (summary.recentHistory.isNotEmpty()) {
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "हालिया उपस्थिति लॉग (${summary.recentHistory.size} दिन)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (summary.recentHistory.size > 7) {
                            TextButton(
                                onClick = { showFullHistory = !showFullHistory },
                                modifier = Modifier.testTag("toggle_student_attendance_history")
                            ) {
                                Text(if (showFullHistory) "कम दिखाएं" else "सभी देखें")
                                Icon(
                                    imageVector = if (showFullHistory) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    val displayed = if (showFullHistory) summary.recentHistory else summary.recentHistory.take(7)
                    displayed.forEach { entry ->
                        val (pillBg, pillFg) = when (entry.status) {
                            AttendanceStatus.PRESENT -> EmeraldPresentContainer to OnEmeraldPresentContainer
                            AttendanceStatus.ABSENT -> CrimsonAbsentContainer to OnCrimsonAbsentContainer
                            AttendanceStatus.LEAVE -> AmberLeaveContainer to AmberLeave
                            AttendanceStatus.APPROVED_LEAVE -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            AttendanceStatus.SICK -> Color(0xFFF3E8FF) to Color(0xFF7E22CE)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.dateIso,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (entry.markedByName.isNotBlank()) {
                                    Text(
                                        text = "दर्जकर्ता: ${entry.markedByName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                color = pillBg,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "${entry.status.hindiLabel} (${entry.status.shortCode})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = pillFg,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Quick Actions: Print Student Attendance Sheet & Send Parent WhatsApp Summary
            if ((canExportReports && onPrintAttendanceReport != null && summary.totalRecordedDays > 0) || canSendWhatsApp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canExportReports && onPrintAttendanceReport != null && summary.totalRecordedDays > 0) {
                        OutlinedButton(
                            onClick = onPrintAttendanceReport,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("student_profile_print_attendance_button")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("प्रिंट / PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (canSendWhatsApp) {
                        OutlinedButton(
                            onClick = onShareParentWhatsApp,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("student_profile_whatsapp_attendance_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("उपस्थिति रिपोर्ट भेजें", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileAttendanceStatTile(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
