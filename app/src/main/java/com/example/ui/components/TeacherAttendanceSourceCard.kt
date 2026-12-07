package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.School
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.StaffRole
import com.example.data.repository.AttendanceSourceBreakdownItem
import com.example.data.repository.TeacherDashboardAttendanceSourceSummary

/**
 * Class Teacher Dashboard card displaying the exact source of attendance for today
 * (`Teacher` vs `Bus Staff`), along with each marker's name, granular role, and `markedBy` UID.
 */
@Composable
fun TeacherAttendanceSourceCard(
    summary: TeacherDashboardAttendanceSourceSummary,
    dateIso: String,
    onOpenDailyAttendance: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("teacher_dashboard_attendance_source_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.FactCheck,
                        contentDescription = "उपस्थिति स्रोत (Attendance Source)",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "उपस्थिति स्रोत (Attendance Source)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (dateIso.isNotBlank()) {
                                "Teacher बनाम Bus Staff • दिनांक: $dateIso"
                            } else {
                                "Teacher बनाम Bus Staff (markedBy एवं भूमिका)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Side-by-side Teacher vs Bus Staff counters
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AttendanceSourceCountPill(
                    icon = Icons.Default.School,
                    roleTitle = StaffRole.ATTENDANCE_SOURCE_TEACHER,
                    hindiSubtitle = "शिक्षक द्वारा दर्ज",
                    countValue = "${summary.teacherMarkedStudentCount}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("attendance_source_teacher_count")
                )
                AttendanceSourceCountPill(
                    icon = Icons.Default.DirectionsBus,
                    roleTitle = StaffRole.ATTENDANCE_SOURCE_BUS_STAFF,
                    hindiSubtitle = if (summary.busStaffPickedUpStudentCount > 0) {
                        "बस पिकअप: ${summary.busStaffPickedUpStudentCount}"
                    } else {
                        "बस स्टाफ द्वारा दर्ज"
                    },
                    countValue = "${summary.busStaffMarkedStudentCount}",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("attendance_source_bus_staff_count")
                )
            }

            if (!summary.hasAnySourceData) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "आज के लिए अभी तक Teacher या Bus Staff द्वारा उपस्थिति दर्ज नहीं की गई है। जैसे ही कक्षा शिक्षक या बस स्टाफ उपस्थिति दर्ज करेंगे, स्रोत यहाँ दिखेगा।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onOpenDailyAttendance,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("attendance_source_open_register_empty_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("उपस्थिति रजिस्टर खोलें (Open Attendance)")
                        }
                    }
                }
            } else {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.sourceEntries.take(6).forEachIndexed { idx, item ->
                        AttendanceSourceEntryRow(
                            item = item,
                            index = idx
                        )
                    }
                }
                TextButton(
                    onClick = onOpenDailyAttendance,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("attendance_source_verify_details_btn")
                ) {
                    Text("विद्यार्थी-वार उपस्थिति स्रोत व मिलान देखें (Verify Student-Wise Source)")
                }
            }
        }
    }
}

@Composable
private fun AttendanceSourceCountPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    roleTitle: String,
    hindiSubtitle: String,
    countValue: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = roleTitle,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = roleTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "$countValue छात्र",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor
            )
            Text(
                text = hindiSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AttendanceSourceEntryRow(
    item: AttendanceSourceBreakdownItem,
    index: Int
) {
    val badgeBg = if (item.isBusStaffSource) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = if (item.isBusStaffSource) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val badgeIcon = if (item.isBusStaffSource) Icons.Default.DirectionsBus else Icons.Default.School

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("attendance_source_row_$index")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = item.sourceRole,
                            tint = badgeFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = item.sourceRole,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg
                        )
                    }
                }
                Text(
                    text = if (item.isBusStaffSource) {
                        "${item.presentOrPickedUpCount}/${item.totalMarkedCount} पिकअप"
                    } else {
                        "${item.presentOrPickedUpCount}/${item.totalMarkedCount} उपस्थित"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = item.scopeLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            val uidSuffix = if (item.shortUidLabel.isNotBlank()) " • UID: ${item.shortUidLabel}" else ""
            Text(
                text = "दर्जकर्ता: ${item.markedByName} (${item.detailedRoleLabel})$uidSuffix",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
