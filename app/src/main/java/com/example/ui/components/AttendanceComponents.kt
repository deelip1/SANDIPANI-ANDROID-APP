package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusTripType
import com.example.data.model.Student
import com.example.data.repository.ClassBusCrossCheckSummary
import com.example.data.repository.StudentBusAttendanceBadge
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import java.util.Locale

@Composable
fun AttendanceClassSummaryCard(
    className: String,
    section: String,
    existingRecord: AttendanceRecord?,
    actingAsPrincipal: Boolean,
    canExportReports: Boolean,
    canMark: Boolean,
    totalCount: Int,
    presentCount: Int,
    absentCount: Int,
    leaveCount: Int,
    onMarkAllPresent: () -> Unit,
    onMarkAllAbsent: () -> Unit,
    onExportPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val presentPct = if (totalCount > 0) (presentCount * 100.0) / totalCount else 0.0
    val absentPct = if (totalCount > 0) (absentCount * 100.0) / totalCount else 0.0
    val allPresent = totalCount > 0 && presentCount == totalCount
    val progress by animateFloatAsState(
        targetValue = if (totalCount > 0) presentCount.toFloat() / totalCount.toFloat() else 0f,
        label = "attendance_progress"
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "कक्षा $className - सेक्शन $section",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (existingRecord != null) {
                            val roleLabel = if (existingRecord.markedByRole == "PRINCIPAL") "प्रिंसिपल" else "शिक्षक"
                            "Firestore में दर्ज • ${existingRecord.markedByName} ($roleLabel)"
                        } else {
                            if (actingAsPrincipal) "अपूर्ण • प्रिंसिपल मैनुअल एंट्री तैयार"
                            else "अपूर्ण • टॉगल स्विच से उपस्थिति दर्ज करें"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (existingRecord != null) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canExportReports) {
                    OutlinedButton(
                        onClick = onExportPdf,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("attendance_pdf_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("प्रिंट / PDF")
                    }
                }
            }

            if (totalCount > 0) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = EmeraldPresent,
                    trackColor = CrimsonAbsentContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AttendanceCounterTile(
                    label = "उपस्थित (Present)",
                    value = "$presentCount (${String.format(Locale.US, "%.0f%%", presentPct)})",
                    bg = EmeraldPresentContainer,
                    fg = EmeraldPresent,
                    modifier = Modifier.weight(1f)
                )
                AttendanceCounterTile(
                    label = "अनुपस्थित (Absent)",
                    value = "$absentCount (${String.format(Locale.US, "%.0f%%", absentPct)})",
                    bg = CrimsonAbsentContainer,
                    fg = CrimsonAbsent,
                    modifier = Modifier.weight(1f)
                )
                AttendanceCounterTile(
                    label = "अवकाश (L)",
                    value = "$leaveCount",
                    bg = AmberLeaveContainer,
                    fg = AmberLeave,
                    modifier = Modifier.weight(0.75f)
                )
            }

            if (canMark && totalCount > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "सभी विद्यार्थी उपस्थित (All Present Switch)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (allPresent) "सभी $totalCount छात्र उपस्थित हैं" else "चालू करने पर सभी उपस्थित, बंद करने पर अनुपस्थित",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = allPresent,
                            onCheckedChange = { checked ->
                                if (checked) onMarkAllPresent() else onMarkAllAbsent()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = EmeraldPresent,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = CrimsonAbsent.copy(alpha = 0.72f),
                                uncheckedBorderColor = CrimsonAbsent
                            ),
                            modifier = Modifier
                                .semantics { contentDescription = "सभी विद्यार्थी उपस्थित या अनुपस्थित टॉगल स्विच" }
                                .testTag("mark_all_present_switch")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onMarkAllPresent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("mark_all_present_button")
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("सभी उपस्थित", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onMarkAllAbsent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("mark_all_absent_button")
                    ) {
                        Icon(
                            Icons.Default.RemoveDone,
                            contentDescription = null,
                            tint = CrimsonAbsent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("सभी अनुपस्थित", style = MaterialTheme.typography.labelMedium, color = CrimsonAbsent)
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceCounterTile(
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
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = fg)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Cross-check summary card shown in Teacher login whenever bus attendance has already been marked
 * by a Bus In-Charge Teacher, Driver, or Conductor for students in the selected class.
 */
@Composable
fun BusCrossCheckBannerCard(
    summary: ClassBusCrossCheckSummary,
    canMark: Boolean,
    onSyncWithBus: () -> Unit,
    modifier: Modifier = Modifier,
    remainingUnmarkedCount: Int = 0
) {
    val hasMismatch = summary.mismatchCount > 0
    val containerColor = if (hasMismatch) {
        AmberLeaveContainer.copy(alpha = 0.55f)
    } else {
        EmeraldPresentContainer.copy(alpha = 0.55f)
    }
    val borderColor = if (hasMismatch) AmberLeave else EmeraldPresent.copy(alpha = 0.55f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bus_cross_check_banner_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (hasMismatch) Icons.Default.WarningAmber else Icons.Default.Verified,
                    contentDescription = "कंडक्टर / स्टाफ द्वारा पहले से दर्ज उपस्थिति",
                    tint = if (hasMismatch) AmberLeave else EmeraldPresent,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "कंडक्टर / स्टाफ द्वारा पहले से दर्ज (दोबारा मार्क आवश्यक नहीं)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (hasMismatch) AmberLeave else OnEmeraldPresentContainer
                    )
                    Text(
                        text = "ऑटो-दर्ज: ${summary.totalBusMarkedInClass} छात्र (उपस्थित: ${summary.busPresentCount} • अनुपस्थित: ${summary.busAbsentCount})" +
                            if (remainingUnmarkedCount > 0) " • शेष: $remainingUnmarkedCount" else " • सभी कवर",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (summary.markedByLabels.isNotEmpty()) {
                Text(
                    text = "दर्जकर्ता स्टाफ: ${summary.markedByLabels.joinToString(" • ")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (hasMismatch) CrimsonAbsentContainer.copy(alpha = 0.65f) else EmeraldPresentContainer.copy(alpha = 0.9f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (hasMismatch) Icons.Default.WarningAmber else Icons.Default.DirectionsBus,
                        contentDescription = null,
                        tint = if (hasMismatch) CrimsonAbsent else EmeraldPresent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (hasMismatch) {
                            "${summary.mismatchCount} विद्यार्थियों में बस/स्टाफ व कक्षा उपस्थिति में अंतर है — चाहें तो मिलान करें।"
                        } else if (remainingUnmarkedCount == 0) {
                            "इन छात्रों की उपस्थिति पहले से दर्ज है — कक्षा शिक्षक या प्राचार्य को दोबारा मार्क करने की आवश्यकता नहीं है।"
                        } else {
                            "कंडक्टर/स्टाफ द्वारा दर्ज ${summary.totalBusMarkedInClass} छात्र स्वतः लागू हैं — केवल शेष $remainingUnmarkedCount छात्रों की उपस्थिति दर्ज करें।"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (hasMismatch) CrimsonAbsent else OnEmeraldPresentContainer
                    )
                }
            }

            if (canMark && hasMismatch) {
                OutlinedButton(
                    onClick = onSyncWithBus,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("sync_attendance_with_bus_button")
                ) {
                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("कंडक्टर / स्टाफ डेटा के अनुसार मिलान करें", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/**
 * Interactive student attendance card with a prominent Material 3 Present/Absent toggle switch,
 * status badge, optional bus-attendance cross-check badge, and an optional Leave ("L") button.
 */
@Composable
fun StudentAttendanceRow(
    student: Student,
    status: AttendanceStatus,
    enabled: Boolean,
    onStatusSelected: (AttendanceStatus) -> Unit,
    busBadge: StudentBusAttendanceBadge? = null,
    onOpenProfile: (() -> Unit)? = null
) {
    val isPresent = status == AttendanceStatus.PRESENT
    val isLeave = status == AttendanceStatus.LEAVE

    val accentColor by animateColorAsState(
        targetValue = when (status) {
            AttendanceStatus.PRESENT -> EmeraldPresent
            AttendanceStatus.ABSENT -> CrimsonAbsent
            AttendanceStatus.LEAVE -> AmberLeave
        },
        label = "row_accent_color"
    )

    val rowTint by animateColorAsState(
        targetValue = when (status) {
            AttendanceStatus.PRESENT -> MaterialTheme.colorScheme.surface
            AttendanceStatus.ABSENT -> CrimsonAbsentContainer.copy(alpha = 0.24f)
            AttendanceStatus.LEAVE -> AmberLeaveContainer.copy(alpha = 0.28f)
        },
        label = "row_tint_color"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                onClickLabel = "${student.name} उपस्थित या अनुपस्थित बदलें"
            ) {
                onStatusSelected(
                    if (isPresent) AttendanceStatus.ABSENT else AttendanceStatus.PRESENT
                )
            }
            .testTag("att_row_${student.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = rowTint),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 0.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left semantic status bar
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(52.dp)
                    .background(accentColor, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
            )

            Spacer(Modifier.width(10.dp))

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudentAvatar(
                    name = student.name,
                    photoBase64 = student.photoBase64,
                    thumbnailBase64 = student.photoThumbnailBase64,
                    size = 44.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = buildString {
                            if (student.rollNo.isNotBlank()) append("#${student.rollNo} • ")
                            append(student.name)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (student.fatherName.isNotBlank()) {
                        Text(
                            text = "पिता: ${student.fatherName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = when (status) {
                            AttendanceStatus.PRESENT -> EmeraldPresentContainer
                            AttendanceStatus.ABSENT -> CrimsonAbsentContainer
                            AttendanceStatus.LEAVE -> AmberLeaveContainer
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = when (status) {
                                AttendanceStatus.PRESENT -> "Present • उपस्थित"
                                AttendanceStatus.ABSENT -> "Absent • अनुपस्थित"
                                AttendanceStatus.LEAVE -> "Leave • अवकाश"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when (status) {
                                AttendanceStatus.PRESENT -> OnEmeraldPresentContainer
                                AttendanceStatus.ABSENT -> CrimsonAbsent
                                AttendanceStatus.LEAVE -> AmberLeave
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (busBadge != null) {
                        val isMismatch = busBadge.hasMismatchWith(status)
                        val timePart = if (busBadge.timestampLabel.isNotBlank()) " (${busBadge.timestampLabel})" else ""
                        val afternoonSuffix = if (busBadge.tripType == BusTripType.MORNING_PICKUP && busBadge.afternoonStatus != null) {
                            " | वापसी: ${busBadge.afternoonStatus.shortLabel(BusTripType.AFTERNOON_DROP)}"
                        } else ""
                        val badgeText = if (isMismatch) {
                            "⚠ बस से अंतर (${busBadge.routeNo}): ${busBadge.boardingStatusHindiLabel()}$timePart • ${busBadge.markedByName} (${busBadge.markerRoleHindiLabel()})"
                        } else {
                            "🚌 पहले से दर्ज (${busBadge.routeNo}): ${busBadge.boardingStatusHindiLabel()}$timePart • ${busBadge.markedByName} (${busBadge.markerRoleHindiLabel()})$afternoonSuffix ✓"
                        }
                        Surface(
                            color = if (isMismatch) {
                                AmberLeaveContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f)
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = if (isMismatch) BorderStroke(1.dp, AmberLeave) else null,
                            modifier = Modifier
                                .padding(top = 3.dp)
                                .testTag("bus_crosscheck_badge_${student.id}")
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isMismatch) AmberLeave else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (onOpenProfile != null) {
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier.testTag("att_profile_${student.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "${student.name} प्रोफ़ाइल देखें",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Optional Leave quick button (48dp accessible touch target)
                LeaveToggleChip(
                    selected = isLeave,
                    enabled = enabled,
                    studentName = student.name,
                    testTag = "att_l_${student.id}",
                    onClick = {
                        onStatusSelected(
                            if (isLeave) AttendanceStatus.PRESENT else AttendanceStatus.LEAVE
                        )
                    }
                )

                // Primary Present / Absent Material 3 Switch
                Switch(
                    checked = isPresent,
                    onCheckedChange = { checked ->
                        onStatusSelected(
                            if (checked) AttendanceStatus.PRESENT else AttendanceStatus.ABSENT
                        )
                    },
                    enabled = enabled,
                    thumbContent = {
                        Icon(
                            imageVector = if (isPresent) Icons.Default.Check else Icons.Default.Close,
                            contentDescription = null,
                            tint = if (isPresent) EmeraldPresent else CrimsonAbsent,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = EmeraldPresent,
                        checkedBorderColor = EmeraldPresent,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = if (isLeave) AmberLeave.copy(alpha = 0.65f) else CrimsonAbsent.copy(alpha = 0.8f),
                        uncheckedBorderColor = if (isLeave) AmberLeave else CrimsonAbsent
                    ),
                    modifier = Modifier
                        .semantics {
                            contentDescription = "${student.name}: ${status.englishLabel} (${status.hindiLabel})"
                        }
                        .testTag("att_switch_${student.id}")
                )
            }
        }
    }
}

@Composable
private fun LeaveToggleChip(
    selected: Boolean,
    enabled: Boolean,
    studentName: String,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) AmberLeave else MaterialTheme.colorScheme.surfaceVariant,
        label = "leave_btn_bg"
    )

    Surface(
        modifier = Modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .semantics { contentDescription = "$studentName अवकाश (Leave)" }
            .clickable(enabled = enabled, role = Role.Checkbox, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = if (!selected) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "L",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
