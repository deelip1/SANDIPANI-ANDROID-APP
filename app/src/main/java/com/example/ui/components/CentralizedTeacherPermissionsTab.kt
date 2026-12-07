package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassPermissionFlags
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.NotificationExpiryPreset
import com.example.data.model.TeacherPermissionGrant
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.util.UnifiedTeacherRecord

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationExpirySelectorCard(
    selectedPreset: NotificationExpiryPreset,
    onSelectPreset: (NotificationExpiryPreset) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "सूचना अवधि (Notification Expiry / Infinite)"
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "बदलाव सेव होने पर प्रभावित शिक्षक को ऐप नोटिफिकेशन जाएगा",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                NotificationExpiryPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = selectedPreset == preset,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.hindiLabel, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("notif_expiry_${preset.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
fun AutoPrepareTimetableFromMappingsCard(
    mappingsCount: Int,
    timetableEntriesCount: Int,
    isBusy: Boolean,
    selectedExpiry: NotificationExpiryPreset,
    onPrepareTimetableFromMappings: (preserveExisting: Boolean) -> Unit,
    onOpenTimetableAndArrangements: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = modifier
            .fillMaxWidth()
            .testTag("auto_prepare_timetable_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "आवंटन सूची से समय सारिणी व अरेंजमेंट",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "$mappingsCount विषय आवंटन • $timetableEntriesCount शेड्यूल पीरियड • बिना टकराव टाइम-टेबल तैयार करें",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onPrepareTimetableFromMappings(true) },
                    enabled = !isBusy && mappingsCount > 0,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("prepare_timetable_from_mappings_button")
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("टाइम-टेबल बनाएं", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onOpenTimetableAndArrangements,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_daily_arrangements_from_hub_button")
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("दैनिक अरेंजमेंट", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(
                text = "नोटिफिकेशन अवधि: ${selectedExpiry.hindiLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CentralizedTeacherPermissionsTab(
    ownerId: String,
    selectedTeacher: UnifiedTeacherRecord?,
    allTeacherGrants: List<TeacherPermissionGrant>,
    classTeacherAssignments: List<ClassTeacherAssignment>,
    availableClasses: List<String>,
    availableSections: List<String>,
    isBusy: Boolean,
    notificationExpiry: NotificationExpiryPreset,
    onSelectExpiry: (NotificationExpiryPreset) -> Unit,
    onSavePermissionGrant: (TeacherPermissionGrant, NotificationExpiryPreset) -> Unit,
    onOpenFullPermissionMatrix: () -> Unit,
    modifier: Modifier = Modifier
) {
    val existingGrant = remember(selectedTeacher, allTeacherGrants) {
        val t = selectedTeacher ?: return@remember null
        allTeacherGrants.firstOrNull { g ->
            (t.authUid.isNotBlank() && g.teacherUid == t.authUid) ||
                (t.normalizedEmail.isNotBlank() && g.teacherEmail.equals(t.normalizedEmail, ignoreCase = true)) ||
                (t.displayTeacherId.isNotBlank() && g.teacherUserId.equals(t.displayTeacherId, ignoreCase = true))
        }
    }

    val teacherActiveCt = remember(selectedTeacher, classTeacherAssignments) {
        val t = selectedTeacher ?: return@remember emptyList()
        classTeacherAssignments.filter { ct ->
            ct.active && t.matchesTeacherReference(ct.teacherUserId, ct.teacherAuthUid, ct.teacherEmail)
        }
    }

    var globalViewStudents by remember(selectedTeacher?.canonicalKey, existingGrant) {
        mutableStateOf(existingGrant?.globalViewStudents ?: true)
    }
    var globalViewAttendance by remember(selectedTeacher?.canonicalKey, existingGrant) {
        mutableStateOf(existingGrant?.globalViewAttendance ?: true)
    }
    var globalMarkAttendance by remember(selectedTeacher?.canonicalKey, existingGrant) {
        mutableStateOf(existingGrant?.globalMarkAttendance ?: false)
    }
    var globalEditAttendance by remember(selectedTeacher?.canonicalKey, existingGrant) {
        mutableStateOf(existingGrant?.globalEditAttendanceBeforeLock ?: true)
    }
    var globalEditStudent by remember(selectedTeacher?.canonicalKey, existingGrant) {
        mutableStateOf(existingGrant?.globalEditStudentProfile ?: false)
    }
    var globalUpdateMobile by remember(selectedTeacher?.canonicalKey, existingGrant) {
        mutableStateOf(existingGrant?.globalUpdateStudentMobile ?: false)
    }
    var globalViewReports by remember(selectedTeacher?.canonicalKey, existingGrant) {
        mutableStateOf(existingGrant?.globalViewReports ?: true)
    }
    var globalExportReports by remember(selectedTeacher?.canonicalKey, existingGrant) {
        mutableStateOf(existingGrant?.globalExportReports ?: false)
    }

    var targetCls by remember(availableClasses) { mutableStateOf(availableClasses.firstOrNull() ?: "1") }
    var targetSec by remember(availableSections) { mutableStateOf(availableSections.firstOrNull() ?: "A") }
    var classGrantsMap by remember(selectedTeacher?.canonicalKey, existingGrant) {
        mutableStateOf(existingGrant?.classSpecificGrants.orEmpty())
    }
    val currentKey = "${targetCls.trim().uppercase()}_${targetSec.trim().ifBlank { "A" }.uppercase()}"
    val currentClassPerm = classGrantsMap[currentKey] ?: ClassPermissionFlags()

    LaunchedEffect(teacherActiveCt) {
        teacherActiveCt.firstOrNull()?.let { ct ->
            targetCls = ct.className
            targetSec = ct.section
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("centralized_permissions_tab"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            if (selectedTeacher == null) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "पहले 'आवंटन' टैब से किसी शिक्षक को चुनें, फिर उनकी सभी अनुमतियाँ यहाँ से सेट करें।",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${selectedTeacher.fullName} (${selectedTeacher.displayTeacherId})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (teacherActiveCt.isNotEmpty()) {
                                        "कक्षा शिक्षक: ${teacherActiveCt.joinToString(", ") { "कक्षा ${it.classSectionKey}" }}"
                                    } else {
                                        "विषय शिक्षक / सामान्य स्टाफ अनुमतियाँ"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPresent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (selectedTeacher.authUid.isBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        text = "लॉगिन लंबित",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = EmeraldPresentContainer
                                ) {
                                    Text(
                                        text = "सक्रिय खाता",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnEmeraldPresentContainer,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider()

                        Text(
                            text = "सामान्य अनुमतियाँ (Global Permissions)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        PermissionToggleRow("छात्र सूची देखें (View Students)", globalViewStudents) { globalViewStudents = it }
                        PermissionToggleRow("उपस्थिति देखें (View Attendance)", globalViewAttendance) { globalViewAttendance = it }
                        PermissionToggleRow("सभी कक्षाओं की उपस्थिति दर्ज करें", globalMarkAttendance) { globalMarkAttendance = it }
                        PermissionToggleRow("लॉक से पहले उपस्थिति संपादित करें", globalEditAttendance) { globalEditAttendance = it }
                        PermissionToggleRow("छात्र प्रोफ़ाइल संपादित करें", globalEditStudent) { globalEditStudent = it }
                        PermissionToggleRow("छात्र मोबाइल नं. अपडेट करें", globalUpdateMobile) { globalUpdateMobile = it }
                        PermissionToggleRow("रिपोर्ट देखें (View Reports)", globalViewReports) { globalViewReports = it }
                        PermissionToggleRow("PDF / Excel रिपोर्ट एक्सपोर्ट करें", globalExportReports) { globalExportReports = it }

                        HorizontalDivider()

                        Text(
                            text = "विशेष कक्षा अनुमति (Per-Class Override: कक्षा $targetCls-$targetSec)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            availableClasses.take(12).forEach { cls ->
                                FilterChip(
                                    selected = targetCls == cls,
                                    onClick = { targetCls = cls },
                                    label = { Text("कक्षा $cls", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            availableSections.forEach { sec ->
                                FilterChip(
                                    selected = targetSec == sec,
                                    onClick = { targetSec = sec },
                                    label = { Text("Sec $sec", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        PermissionToggleRow("कक्षा $targetCls-$targetSec में उपस्थिति दर्ज करें", currentClassPerm.canMarkAttendance) { checked ->
                            classGrantsMap = classGrantsMap + (currentKey to currentClassPerm.copy(
                                canViewStudents = true,
                                canViewAttendance = true,
                                canMarkAttendance = checked,
                                canEditAttendanceBeforeLock = checked || currentClassPerm.canEditAttendanceBeforeLock
                            ))
                        }
                        PermissionToggleRow("कक्षा $targetCls-$targetSec छात्र प्रोफ़ाइल/मोबाइल एडिट", currentClassPerm.canEditStudentProfile) { checked ->
                            classGrantsMap = classGrantsMap + (currentKey to currentClassPerm.copy(
                                canViewStudents = true,
                                canEditStudentProfile = checked,
                                canUpdateStudentMobile = checked,
                                canUpdateStudentInfo = checked
                            ))
                        }

                        NotificationExpirySelectorCard(
                            selectedPreset = notificationExpiry,
                            onSelectPreset = onSelectExpiry
                        )

                        val resolvedTeacherUid = selectedTeacher.authUid.ifBlank { selectedTeacher.displayTeacherId }
                        Button(
                            onClick = {
                                val primaryCt = teacherActiveCt.firstOrNull()
                                val grant = (existingGrant ?: TeacherPermissionGrant(
                                    ownerId = ownerId,
                                    teacherUid = resolvedTeacherUid,
                                    teacherUserId = selectedTeacher.displayTeacherId,
                                    teacherName = selectedTeacher.fullName,
                                    teacherEmail = selectedTeacher.normalizedEmail
                                )).copy(
                                    ownerId = ownerId,
                                    teacherUid = resolvedTeacherUid,
                                    teacherUserId = selectedTeacher.displayTeacherId,
                                    teacherName = selectedTeacher.fullName,
                                    teacherEmail = selectedTeacher.normalizedEmail,
                                    isClassTeacher = primaryCt != null || (existingGrant?.isClassTeacher == true),
                                    classTeacherClass = primaryCt?.className ?: existingGrant?.classTeacherClass.orEmpty(),
                                    classTeacherSection = primaryCt?.section ?: existingGrant?.classTeacherSection.orEmpty(),
                                    globalViewStudents = globalViewStudents,
                                    globalViewAttendance = globalViewAttendance,
                                    globalMarkAttendance = globalMarkAttendance,
                                    globalEditAttendanceBeforeLock = globalEditAttendance,
                                    globalEditStudentProfile = globalEditStudent,
                                    globalUpdateStudentMobile = globalUpdateMobile,
                                    globalViewReports = globalViewReports,
                                    globalExportReports = globalExportReports,
                                    classSpecificGrants = classGrantsMap
                                )
                                onSavePermissionGrant(grant, notificationExpiry)
                            },
                            enabled = !isBusy && resolvedTeacherUid.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("centralized_save_permissions_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("अनुमतियाँ सेव करें व सूचना भेजें", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onOpenFullPermissionMatrix,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("विस्तृत अनुमति मैट्रिक्स (Full RBAC Matrix) देखें")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun PermissionToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
