package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceStatus
import com.example.data.model.FamilyNotificationType
import com.example.data.model.LeaveApplicationStatus
import com.example.data.model.PublishedStudentResult
import com.example.data.model.Student
import com.example.data.model.StudentBusAttendanceRecord
import com.example.data.model.StudentDailyAttendanceRecord
import com.example.data.model.StudentFamilyNotification
import com.example.data.model.StudentLeaveApplication
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.util.IstDateTimeHelper
import java.util.Locale

private enum class FamilySectionTab(val hindiLabel: String, val englishLabel: String) {
    ATTENDANCE("दैनिक उपस्थिति", "Attendance"),
    LEAVES("अवकाश", "Leaves"),
    RESULTS("परिणाम", "Results"),
    BUS("बस यात्रा", "Bus"),
    ALERTS("सूचनाएं", "Alerts")
}

/**
 * Dedicated Parent Dashboard:
 * - Multi-child switcher strictly restricted to officially linked verified children
 * - Read-only attendance summary, daily attendance history, approved leave history
 * - Leave application shortcut & status tracking
 * - Unread absence/leave/result notification badge & full alert history
 * - Strictly published examination results (`published == true`) & authorized bus attendance
 * - ZERO attendance marking/editing affordances & ZERO exposure of other students
 */
@Composable
fun ParentDashboardScreen(
    parentName: String,
    currentUid: String,
    linkedChildren: List<Student>,
    dailyAttendance: List<StudentDailyAttendanceRecord>,
    busAttendance: List<StudentBusAttendanceRecord>,
    publishedResults: List<PublishedStudentResult>,
    leaveApplications: List<StudentLeaveApplication>,
    notifications: List<StudentFamilyNotification>,
    unreadNotificationCount: Int,
    onOpenLeaveModule: () -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    earlyDepartures: List<com.example.data.model.StudentEarlyDepartureRecord> = emptyList(),
    userPhotoBase64: String = "",
    onOpenProfilePhotoEditor: (() -> Unit)? = null,
    onOpenAdmitCard: (() -> Unit)? = null,
    onOpenPsychometricAssessment: (() -> Unit)? = null,
    fontSizeOption: com.example.util.AppFontSizeOption = com.example.util.AppFontSizeOption.DEFAULT,
    onSelectFontSize: (com.example.util.AppFontSizeOption) -> Unit = {},
    themeOption: com.example.util.AppThemeOption = com.example.util.AppThemeOption.CLASSIC_LIGHT,
    onOpenThemeDialog: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    FamilyPortalContent(
        isParentPortal = true,
        portalTitle = "अभिभावक डैशबोर्ड • Parent Dashboard",
        welcomeName = parentName.ifBlank { "अभिभावक (Parent)" },
        currentUid = currentUid,
        linkedStudents = linkedChildren,
        dailyAttendance = dailyAttendance,
        busAttendance = busAttendance,
        publishedResults = publishedResults,
        leaveApplications = leaveApplications,
        notifications = notifications,
        unreadNotificationCount = unreadNotificationCount,
        earlyDepartures = earlyDepartures,
        onOpenLeaveModule = onOpenLeaveModule,
        onMarkNotificationRead = onMarkNotificationRead,
        userPhotoBase64 = userPhotoBase64,
        onOpenProfilePhotoEditor = onOpenProfilePhotoEditor,
        onOpenAdmitCard = onOpenAdmitCard,
        onOpenPsychometricAssessment = onOpenPsychometricAssessment,
        fontSizeOption = fontSizeOption,
        onSelectFontSize = onSelectFontSize,
        themeOption = themeOption,
        onOpenThemeDialog = onOpenThemeDialog,
        modifier = modifier.testTag("parent_dashboard_screen")
    )
}

/**
 * Dedicated Student Dashboard:
 * - Strictly scoped to the authenticated student's own verified linked profile
 * - Own attendance summary, daily attendance, own leave apply & track
 * - Unread absence notifications & history, published exam results & academic progress, own bus attendance
 * - ZERO visibility into any other student's data & ZERO attendance marking/editing permissions
 */
@Composable
fun StudentDashboardScreen(
    studentAccountName: String,
    currentUid: String,
    ownStudentProfile: Student?,
    dailyAttendance: List<StudentDailyAttendanceRecord>,
    busAttendance: List<StudentBusAttendanceRecord>,
    publishedResults: List<PublishedStudentResult>,
    leaveApplications: List<StudentLeaveApplication>,
    notifications: List<StudentFamilyNotification>,
    unreadNotificationCount: Int,
    onOpenLeaveModule: () -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    earlyDepartures: List<com.example.data.model.StudentEarlyDepartureRecord> = emptyList(),
    userPhotoBase64: String = "",
    onOpenProfilePhotoEditor: (() -> Unit)? = null,
    onOpenAdmitCard: (() -> Unit)? = null,
    onOpenPsychometricAssessment: (() -> Unit)? = null,
    fontSizeOption: com.example.util.AppFontSizeOption = com.example.util.AppFontSizeOption.DEFAULT,
    onSelectFontSize: (com.example.util.AppFontSizeOption) -> Unit = {},
    themeOption: com.example.util.AppThemeOption = com.example.util.AppThemeOption.CLASSIC_LIGHT,
    onOpenThemeDialog: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    FamilyPortalContent(
        isParentPortal = false,
        portalTitle = "विद्यार्थी डैशबोर्ड • Student Dashboard",
        welcomeName = ownStudentProfile?.name?.ifBlank { studentAccountName } ?: studentAccountName.ifBlank { "विद्यार्थी (Student)" },
        currentUid = currentUid,
        linkedStudents = listOfNotNull(ownStudentProfile),
        dailyAttendance = dailyAttendance,
        busAttendance = busAttendance,
        publishedResults = publishedResults,
        leaveApplications = leaveApplications,
        notifications = notifications,
        unreadNotificationCount = unreadNotificationCount,
        earlyDepartures = earlyDepartures,
        onOpenLeaveModule = onOpenLeaveModule,
        onMarkNotificationRead = onMarkNotificationRead,
        userPhotoBase64 = userPhotoBase64.ifBlank { ownStudentProfile?.photoBase64.orEmpty() },
        onOpenProfilePhotoEditor = onOpenProfilePhotoEditor,
        onOpenAdmitCard = onOpenAdmitCard,
        onOpenPsychometricAssessment = onOpenPsychometricAssessment,
        fontSizeOption = fontSizeOption,
        onSelectFontSize = onSelectFontSize,
        themeOption = themeOption,
        onOpenThemeDialog = onOpenThemeDialog,
        modifier = modifier.testTag("student_dashboard_screen")
    )
}

@Composable
private fun FamilyPortalContent(
    isParentPortal: Boolean,
    portalTitle: String,
    welcomeName: String,
    currentUid: String,
    linkedStudents: List<Student>,
    dailyAttendance: List<StudentDailyAttendanceRecord>,
    busAttendance: List<StudentBusAttendanceRecord>,
    publishedResults: List<PublishedStudentResult>,
    leaveApplications: List<StudentLeaveApplication>,
    notifications: List<StudentFamilyNotification>,
    unreadNotificationCount: Int,
    earlyDepartures: List<com.example.data.model.StudentEarlyDepartureRecord>,
    onOpenLeaveModule: () -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    userPhotoBase64: String = "",
    onOpenProfilePhotoEditor: (() -> Unit)? = null,
    onOpenAdmitCard: (() -> Unit)? = null,
    onOpenPsychometricAssessment: (() -> Unit)? = null,
    fontSizeOption: com.example.util.AppFontSizeOption = com.example.util.AppFontSizeOption.DEFAULT,
    onSelectFontSize: (com.example.util.AppFontSizeOption) -> Unit = {},
    themeOption: com.example.util.AppThemeOption = com.example.util.AppThemeOption.CLASSIC_LIGHT,
    onOpenThemeDialog: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedStudentIndex by remember { mutableIntStateOf(0) }
    var activeTab by remember { mutableStateOf(FamilySectionTab.ATTENDANCE) }

    LaunchedEffect(linkedStudents.size) {
        if (selectedStudentIndex >= linkedStudents.size) {
            selectedStudentIndex = 0
        }
    }

    val activeStudent = linkedStudents.getOrNull(selectedStudentIndex)
    val activeStudentId = activeStudent?.id.orEmpty()

    val studentDaily = remember(dailyAttendance, activeStudentId) {
        if (activeStudentId.isBlank()) emptyList()
        else dailyAttendance.filter { it.studentId == activeStudentId }
    }
    val studentBus = remember(busAttendance, activeStudentId) {
        if (activeStudentId.isBlank()) emptyList()
        else busAttendance.filter { it.studentId == activeStudentId }
    }
    val studentResults = remember(publishedResults, activeStudentId) {
        if (activeStudentId.isBlank()) emptyList()
        else publishedResults.filter { it.studentId == activeStudentId && it.published }
    }
    val studentLeaves = remember(leaveApplications, activeStudentId) {
        if (activeStudentId.isBlank()) emptyList()
        else leaveApplications.filter { it.studentId == activeStudentId }
    }
    val studentNotifs = remember(notifications, activeStudentId) {
        if (activeStudentId.isBlank()) notifications
        else notifications.filter { it.studentId == activeStudentId || it.studentId.isBlank() }
    }
    val studentEarlyDepartures = remember(earlyDepartures, activeStudentId) {
        if (activeStudentId.isBlank()) emptyList()
        else earlyDepartures.filter { it.studentId == activeStudentId }
    }

    val presentCount = studentDaily.count { it.statusEnum == AttendanceStatus.PRESENT }
    val absentCount = studentDaily.count { it.statusEnum == AttendanceStatus.ABSENT }
    val approvedLeaveCount = studentDaily.count { it.statusEnum == AttendanceStatus.APPROVED_LEAVE }
    val otherLeaveCount = studentDaily.count { it.statusEnum == AttendanceStatus.LEAVE }
    val totalDays = studentDaily.size
    val attendancePct = if (totalDays > 0) (presentCount * 100.0) / totalDays else 0.0

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Privacy-Verified Header Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                com.example.ui.components.UserProfileAvatar(
                                    name = welcomeName,
                                    photoBase64 = userPhotoBase64,
                                    size = 50.dp,
                                    onClick = onOpenProfilePhotoEditor,
                                    showEditBadge = onOpenProfilePhotoEditor != null,
                                    contentDescription = "प्रोफ़ाइल फ़ोटो बदलें",
                                    modifier = Modifier.testTag("family_portal_avatar")
                                )
                                Column {
                                    Text(
                                        text = portalTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = welcomeName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                onClick = { activeTab = FamilySectionTab.ALERTS },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("family_notifications_bell_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadNotificationCount > 0) {
                                                Badge { Text(unreadNotificationCount.coerceAtMost(99).toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (unreadNotificationCount > 0) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                            contentDescription = "सूचनाएं (Notifications)",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = "Data Privacy Protected",
                                    tint = EmeraldPresent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isParentPortal) {
                                        "डेटा गोपनीयता सुरक्षित: केवल आपके सत्यापित जुड़े बच्चों का रिकॉर्ड (केवल देखने हेतु)।"
                                    } else {
                                        "डेटा गोपनीयता सुरक्षित: केवल आपका स्वयं का विद्यालय रिकॉर्ड (केवल देखने हेतु)।"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (onOpenAdmitCard != null) {
                            Button(
                                onClick = onOpenAdmitCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("family_open_admit_card_btn")
                            ) {
                                Text(
                                    text = if (isParentPortal) "बच्चों का परीक्षा प्रवेश पत्र देखें (View Admit Card)" else "मेरा परीक्षा प्रवेश पत्र देखें / PDF (My Admit Card)",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (onOpenPsychometricAssessment != null) {
                            androidx.compose.material3.FilledTonalButton(
                                onClick = onOpenPsychometricAssessment,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("family_open_psychometric_btn")
                            ) {
                                Text(
                                    text = if (isParentPortal) {
                                        "करियर एवं मनोवैज्ञानिक रिपोर्ट देखें (Career & Psychometric Report)"
                                    } else {
                                        "मनोवैज्ञानिक एवं करियर परीक्षण दें / रिपोर्ट (Psychometric Test)"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Display Preferences (Theme & App Zoom / Text Size 85%-150%) for Students & Parents
            item {
                com.example.ui.components.DisplaySettingsSideBySideCard(
                    themeOption = themeOption,
                    onOpenThemeDialog = onOpenThemeDialog,
                    currentOption = fontSizeOption,
                    onSelectOption = onSelectFontSize
                )
            }

            // 2. Empty Link Notice (when Principal has not yet linked verified student IDs)
            if (linkedStudents.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("family_unlinked_notice_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "सत्यापित विद्यार्थी लिंक लंबित है (Verified Student Link Pending)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isParentPortal) {
                                    "गोपनीयता सुरक्षा के कारण अभी कोई अन्य विद्यार्थी रिकॉर्ड प्रदर्शित नहीं किया जाता। कृपया प्राचार्य/एडमिन से अपने खाते को आपके बच्चे के रिकॉर्ड से सत्यापित लिंक करवाएं।"
                                } else {
                                    "गोपनीयता सुरक्षा के कारण आपका खाता अभी आपके विद्यार्थी रिकॉर्ड से लिंक होना शेष है। कृपया प्राचार्य/एडमिन से संपर्क करें।"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            } else {
                // 3. Multi-child selector (Parent with >= 2 verified children)
                if (isParentPortal && linkedStudents.size > 1) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "आपके सत्यापित बच्चे चुनें (Switch Linked Child):",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                linkedStudents.forEachIndexed { idx, child ->
                                    FilterChip(
                                        selected = idx == selectedStudentIndex,
                                        onClick = { selectedStudentIndex = idx },
                                        label = {
                                            Text("${child.name} (${child.className}-${child.section})")
                                        },
                                        modifier = Modifier.testTag("parent_child_chip_${child.id}")
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Active Student Summary & Attendance KPI Card (Read-Only)
                if (activeStudent != null) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                            text = activeStudent.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = buildString {
                                                append("कक्षा ${activeStudent.className}-${activeStudent.section}")
                                                if (activeStudent.scholarNo.isNotBlank()) append(" • प्रवेश क्र.: ${activeStudent.scholarNo}")
                                                if (activeStudent.rollNo.isNotBlank()) append(" • रोल नं.: ${activeStudent.rollNo}")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (activeStudent.busRouteNo.isNotBlank()) {
                                            Text(
                                                text = "आवंटित बस रूट: ${activeStudent.busRouteNo}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (attendancePct >= 75.0 || totalDays == 0) EmeraldPresentContainer else CrimsonAbsentContainer
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = if (totalDays > 0) String.format(Locale.US, "%.0f%%", attendancePct) else "—",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (attendancePct >= 75.0 || totalDays == 0) OnEmeraldPresentContainer else CrimsonAbsent
                                            )
                                            Text(
                                                text = "उपस्थिति",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FamilyStatPill(
                                        label = "उपस्थित",
                                        value = "$presentCount",
                                        containerColor = EmeraldPresentContainer,
                                        contentColor = OnEmeraldPresentContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FamilyStatPill(
                                        label = "अनुपस्थित",
                                        value = "$absentCount",
                                        containerColor = CrimsonAbsentContainer,
                                        contentColor = CrimsonAbsent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FamilyStatPill(
                                        label = "स्वीकृत अवकाश",
                                        value = "${approvedLeaveCount + otherLeaveCount}",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onOpenLeaveModule,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("family_apply_leave_btn")
                                    ) {
                                        Icon(Icons.Default.EventNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("अवकाश आवेदन करें")
                                    }
                                    OutlinedButton(
                                        onClick = { activeTab = FamilySectionTab.RESULTS },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("family_view_results_btn")
                                    ) {
                                        Icon(Icons.Default.Assignment, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("प्रकाशित परिणाम (${studentResults.size})")
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Section Switcher Chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FamilySectionTab.entries.forEach { tab ->
                            val badgeText = when (tab) {
                                FamilySectionTab.ALERTS -> if (unreadNotificationCount > 0) " ($unreadNotificationCount)" else ""
                                FamilySectionTab.RESULTS -> " (${studentResults.size})"
                                FamilySectionTab.LEAVES -> " (${studentLeaves.size})"
                                else -> ""
                            }
                            FilterChip(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                label = { Text("${tab.hindiLabel}$badgeText") },
                                modifier = Modifier.testTag("family_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                // 6. Active Section Content
                when (activeTab) {
                    FamilySectionTab.ATTENDANCE -> {
                        if (studentEarlyDepartures.isNotEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7ED)),
                                    border = BorderStroke(1.dp, Color(0xFFFDBA74))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Early Departure & Return History (अभिभावक के साथ प्रस्थान एवं वापसी)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF9A3412)
                                        )
                                        studentEarlyDepartures.take(15).forEach { dep ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Text(
                                                        text = "${IstDateTimeHelper.formatDateDdMmYyyyIst(dep.dateIso)} • ${dep.timelineDisplay()}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = "Collected by: ${dep.collectorName} (${dep.relationEnum.englishLabel}) • Reason: ${dep.displayReason}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    if (dep.isReturnedToday) {
                                                        Text(
                                                            text = "Returned at ${dep.returnTimeLabel} with ${dep.returnedByPersonName}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color(0xFF15803D),
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (studentDaily.isEmpty()) {
                            item {
                                FamilyEmptyCard(
                                    title = "अभी कोई दैनिक उपस्थिति दर्ज नहीं है",
                                    subtitle = "शिक्षक द्वारा कक्षा उपस्थिति दर्ज होते ही यहाँ दैनिक विवरण दिखाई देगा।"
                                )
                            }
                        } else {
                            items(studentDaily.take(60), key = { it.id.ifBlank { "${it.studentId}_${it.dateIso}" } }) { rec ->
                                val st = rec.statusEnum
                                val (bg, fg) = when (st) {
                                    AttendanceStatus.PRESENT -> EmeraldPresentContainer to OnEmeraldPresentContainer
                                    AttendanceStatus.ABSENT -> CrimsonAbsentContainer to CrimsonAbsent
                                    AttendanceStatus.LEAVE -> AmberLeaveContainer to AmberLeave
                                    AttendanceStatus.APPROVED_LEAVE -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                                    AttendanceStatus.SICK -> Color(0xFFF3E8FF) to Color(0xFF7E22CE)
                                }
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = IstDateTimeHelper.formatDateDdMmYyyyIst(rec.dateIso),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (rec.markedByName.isNotBlank()) {
                                                Text(
                                                    text = "दर्जकर्ता: ${rec.markedByName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (rec.remark.isNotBlank()) {
                                                Text(
                                                    text = rec.remark,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
                                            Text(
                                                text = "${st.hindiLabel} (${st.shortCode})",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = fg,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    FamilySectionTab.LEAVES -> {
                        if (studentLeaves.isEmpty()) {
                            item {
                                FamilyEmptyCard(
                                    title = "कोई अवकाश आवेदन नहीं",
                                    subtitle = "अवकाश के लिए ऊपर 'अवकाश आवेदन करें' बटन दबाएं। स्वीकृत होने पर उपस्थिति स्वतः 'स्वीकृत अवकाश' के रूप में दर्ज होगी।"
                                )
                            }
                        } else {
                            items(studentLeaves, key = { it.id }) { lv ->
                                val st = lv.statusEnum
                                val (bg, fg) = when (st) {
                                    LeaveApplicationStatus.APPROVED -> EmeraldPresentContainer to OnEmeraldPresentContainer
                                    LeaveApplicationStatus.REJECTED -> CrimsonAbsentContainer to CrimsonAbsent
                                    LeaveApplicationStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                                    LeaveApplicationStatus.PENDING -> AmberLeaveContainer to AmberLeave
                                }
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${IstDateTimeHelper.formatDateDdMmYyyyIst(lv.startDateIso)} → ${IstDateTimeHelper.formatDateDdMmYyyyIst(lv.endDateIso)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
                                                Text(
                                                    text = st.hindiLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = fg,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "कार्यदिवस: ${lv.totalWorkingDays} दिन (कुल ${lv.totalCalendarDays} दिन) • कारण: ${lv.reason}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (lv.submittedDateTimeIst.isNotBlank()) {
                                            Text(
                                                text = "आवेदन समय: ${lv.submittedDateTimeIst}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (lv.reviewerRemarks.isNotBlank()) {
                                            Text(
                                                text = "समीक्षक टिप्पणी (${lv.reviewedByName}): ${lv.reviewerRemarks}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    FamilySectionTab.RESULTS -> {
                        if (studentResults.isEmpty()) {
                            item {
                                FamilyEmptyCard(
                                    title = "कोई प्रकाशित परीक्षा परिणाम उपलब्ध नहीं",
                                    subtitle = "प्राचार्य/एडमिन द्वारा आधिकारिक रूप से परिणाम प्रकाशित किए जाने के बाद ही यहाँ अंक एवं ग्रेड दिखाई देंगे।"
                                )
                            }
                        } else {
                            val grouped = studentResults.groupBy { "${it.examName} (${it.academicSession})" }
                            grouped.forEach { (examHeader, subjectResults) ->
                                item(key = "exam_hdr_$examHeader") {
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("published_result_exam_card"),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = examHeader,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Surface(
                                                    color = EmeraldPresentContainer,
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Verified,
                                                            contentDescription = null,
                                                            tint = OnEmeraldPresentContainer,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = "प्रकाशित",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = OnEmeraldPresentContainer
                                                        )
                                                    }
                                                }
                                            }
                                            HorizontalDivider()
                                            subjectResults.forEach { res ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = res.subjectName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        if (res.publishedByName.isNotBlank()) {
                                                            Text(
                                                                text = "प्रकाशक: ${res.publishedByName} • v${res.versionNumber}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text(
                                                            text = "${res.marksObtained.toInt()} / ${res.maxMarks.toInt()} (${String.format(Locale.US, "%.1f%%", res.percentage)})",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (res.isPassing) EmeraldPresent else CrimsonAbsent
                                                        )
                                                        Text(
                                                            text = "ग्रेड: ${res.grade.ifBlank { "-" }}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    FamilySectionTab.BUS -> {
                        if (studentBus.isEmpty()) {
                            item {
                                FamilyEmptyCard(
                                    title = "बस उपस्थिति रिकॉर्ड उपलब्ध नहीं",
                                    subtitle = "अधिकृत बस चालक/कंडक्टर द्वारा उपस्थिति दर्ज करने के बाद आगमन व प्रस्थान का समय यहाँ दिखेगा।"
                                )
                            }
                        } else {
                            items(studentBus.take(40), key = { it.id }) { busRec ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "${IstDateTimeHelper.formatDateDdMmYyyyIst(busRec.dateIso)} • ${busRec.tripTypeEnum.hindiLabel}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "बस ${busRec.busNumber} (${busRec.busRouteNo}) • समय: ${busRec.markedTimeLabel.ifBlank { "-" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "दर्जकर्ता: ${busRec.markedByName}${if (busRec.crossRoute) " • विशेष अन्य रूट अनुमति" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = busRec.boardingStatusEnum.hindiLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    FamilySectionTab.ALERTS -> {
                        if (studentNotifs.isEmpty()) {
                            item {
                                FamilyEmptyCard(
                                    title = "कोई सूचना नहीं",
                                    subtitle = "अनुपस्थिति अलर्ट, अवकाश निर्णय और प्रकाशित परिणाम की सभी सूचनाएं यहाँ सुरक्षित रहती हैं।"
                                )
                            }
                        } else {
                            items(studentNotifs, key = { it.id }) { notif ->
                                val isUnread = !notif.isReadBy(currentUid)
                                val isAbsence = notif.typeEnum == FamilyNotificationType.ABSENCE_ALERT
                                Card(
                                    onClick = {
                                        if (isUnread) onMarkNotificationRead(notif.id)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("family_notification_card_${notif.id}"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = when {
                                            isUnread && isAbsence -> CrimsonAbsentContainer.copy(alpha = 0.45f)
                                            isUnread -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            else -> MaterialTheme.colorScheme.surface
                                        }
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = notif.title.ifBlank { notif.typeEnum.hindiLabel },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isUnread) {
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "NEW",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = notif.message,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (notif.supersededStatus.isNotBlank()) {
                                            Surface(
                                                color = EmeraldPresentContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "सुधारित स्थिति: ${AttendanceStatus.safeValueOf(notif.supersededStatus).hindiLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = OnEmeraldPresentContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = notif.dateTimeIst.ifBlank { IstDateTimeHelper.formatTimestampIst(notif.createdAtMillis) },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun FamilyStatPill(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FamilyEmptyCard(title: String, subtitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
