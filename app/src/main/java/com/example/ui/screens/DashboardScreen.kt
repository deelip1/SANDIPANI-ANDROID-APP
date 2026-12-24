package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttendanceRecord
import com.example.data.model.ClassWhatsAppGroupLink
import com.example.data.model.EffectivePermissions
import com.example.data.model.OverallAttendanceSummary
import com.example.data.model.PrincipalDashboardAnalytics
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.model.TeacherApprovalSummary
import com.example.data.model.TeacherRegistration
import com.example.data.repository.PrincipalAttendanceAggregator
import com.example.ui.components.AttendanceDonutChart
import com.example.ui.components.AttendanceTrendLineChartCard
import com.example.ui.components.ClassAggregateRowCard
import com.example.ui.components.ClassAttendanceBarChartCard
import com.example.ui.components.ConsolidatedDayReportCard
import com.example.ui.components.DateSelectorBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MainAttendanceSummarySpotlightCard
import com.example.ui.components.MonthlyAttendanceChartsSection
import com.example.ui.components.OfficialClassWhatsAppDashboardCard
import com.example.ui.components.PrincipalAttendanceCalendarCard
import com.example.ui.components.RecentAttendanceStatsCard
import com.example.ui.components.SchoolManagementQuickActionsGrid
import com.example.ui.components.SchoolNoticeBoardHomeCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudentCountSummaryGrid
import com.example.ui.components.WeeklyAttendanceVicoBarChartCard
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.OnSaffronContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SandipaniSchoolTheme
import com.example.ui.viewmodel.SchoolViewModel
import com.example.util.DailyScheduleSnapshot
import java.util.Locale

private enum class DashboardViewMode(val label: String, val testTag: String) {
    OVERVIEW("विश्लेषण चार्ट", "dashboard_mode_overview"),
    CALENDAR("कैलेंडर रिपोर्ट", "dashboard_mode_calendar")
}

private enum class DashboardClassFilter(val label: String) {
    ALL("सभी कक्षाएं"),
    MARKED("दर्ज"),
    PENDING("बाकी"),
    LOW_ATTENDANCE("<75% कम")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    schoolName: String,
    summary: OverallAttendanceSummary,
    analytics: PrincipalDashboardAnalytics,
    permissions: EffectivePermissions,
    isActualPrincipal: Boolean,
    previewTeacherMode: Boolean,
    onSelectDate: (String) -> Unit,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onTodayClick: () -> Unit,
    onToggleTeacherPreview: (Boolean) -> Unit,
    onOpenClassAttendance: (className: String, section: String) -> Unit,
    onExportAttendancePdf: () -> Unit,
    onAddFirstStudent: () -> Unit,
    modifier: Modifier = Modifier,
    students: List<Student> = emptyList(),
    attendanceRecords: List<AttendanceRecord> = emptyList(),
    onOpenStudentsTab: () -> Unit = {},
    onOpenAttendanceTab: () -> Unit = {},
    classWhatsAppGroups: List<ClassWhatsAppGroupLink> = emptyList(),
    canManageWhatsAppGroups: Boolean = false,
    preferredWhatsAppClass: String? = null,
    preferredWhatsAppSection: String? = null,
    onJoinWhatsAppGroup: (ClassWhatsAppGroupLink) -> Unit = {},
    onCopyWhatsAppGroupLink: (ClassWhatsAppGroupLink) -> Unit = {},
    onOpenWhatsAppGroupsModule: () -> Unit = {},
    teacherApprovalSummary: TeacherApprovalSummary = TeacherApprovalSummary(),
    pendingTeacherRegistrations: List<TeacherRegistration> = emptyList(),
    onOpenTeacherApproval: () -> Unit = {},
    onOpenStudentIdCards: () -> Unit = {},
    onOpenQrAttendanceScanner: (() -> Unit)? = null,
    onOpenMonthlyAttendancePdfExport: ((year: Int, monthZeroBased: Int) -> Unit)? = null,
    todayTimetableSnapshot: DailyScheduleSnapshot? = null,
    timetableSubtitle: String = "कक्षा समय सारिणी",
    onOpenTimetable: (() -> Unit)? = null,
    announcements: List<SchoolAnnouncement> = emptyList(),
    canPostNotices: Boolean = false,
    onOpenAnnouncements: () -> Unit = {},
    onOpenDakshataExamSystem: () -> Unit = {},
    onOpenTermExaminationHub: () -> Unit = {},
    onOpenPsychometricCounseling: () -> Unit = {},
    staffDirectoryCount: Int = 0,
    onOpenStaffDirectory: () -> Unit = {},
    onOpenStudentDirectory: () -> Unit = {},
    classAssignmentsCount: Int = 0,
    subjectMappingsCount: Int = 0,
    onOpenTeacherClassMapping: () -> Unit = {},
    unreadNotificationsCount: Int = 0,
    todayArrangementsCount: Int = 0,
    onOpenDailyArrangements: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenTransportTab: () -> Unit = {},
    onOpenReportsTab: () -> Unit = {},
    onOpenEnrollmentReport: () -> Unit = {},
    onOpenAppPresentation: (() -> Unit)? = null,
    lowAttendanceStudentsCount: Int = 0,
    activeAttendanceNoticesCount: Int = 0,
    onOpenLowAttendanceAnalysis: () -> Unit = {},
    onOpenAttendanceNotices: () -> Unit = {},
    onOpenTimetableStudio: () -> Unit = {},
    onOpenPratibhaParv: () -> Unit = {},
    onOpenCompetencyAssessment: () -> Unit = {},
    onOpenAiLessonPlan: () -> Unit = {},
    onOpenFlnModule: () -> Unit = {},
    earlyDepartures: List<com.example.data.model.StudentEarlyDepartureRecord> = emptyList(),
    onOpenDailyAttendanceRegister: () -> Unit = {},
    onOpenEarlyDepartureReports: () -> Unit = {},
    dailyTeacherAttendance: List<com.example.data.model.DailyTeacherAttendanceRecord> = emptyList(),
    approvedTeachers: List<com.example.util.UnifiedTeacherRecord> = emptyList(),
    timetableEntries: List<com.example.data.model.TimetableEntry> = emptyList(),
    teacherArrangements: List<com.example.data.model.TeacherArrangement> = emptyList(),
    timetableConfig: com.example.data.model.TimetableConfig = com.example.data.model.TimetableConfig(),
    lastAttendanceSyncMillis: Long = System.currentTimeMillis(),
    onOpenTeacherAttendanceAndProxy: () -> Unit = {},
    isVerifiedSuperAdminOwner: Boolean = false,
    pendingAttendanceApprovalsCount: Int = 0,
    onOpenAttendanceApproval: () -> Unit = {},
    onOpenOwnerSuperAdminConsole: (() -> Unit)? = null,
    onOpenDatabaseMigration: (() -> Unit)? = null,
    pendingRubricReviewsCount: Int = 0,
    onOpenRubricHub: (Int) -> Unit = {}
) {
    val todayIso = remember { SchoolViewModel.todayIso() }
    val isToday = summary.dateIso == todayIso
    var viewMode by remember { mutableStateOf(DashboardViewMode.OVERVIEW) }
    var classFilter by remember { mutableStateOf(DashboardClassFilter.ALL) }

    val filteredClasses by remember(analytics.classAggregates, classFilter) {
        derivedStateOf {
            when (classFilter) {
                DashboardClassFilter.ALL -> analytics.classAggregates
                DashboardClassFilter.MARKED -> analytics.classAggregates.filter { it.hasAnyMarked }
                DashboardClassFilter.PENDING -> analytics.classAggregates.filter { !it.isFullyMarked }
                DashboardClassFilter.LOW_ATTENDANCE -> analytics.classAggregates.filter {
                    it.hasAnyMarked && it.presentPercent < PrincipalAttendanceAggregator.LOW_ATTENDANCE_THRESHOLD_PCT
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_lazy_column"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Official School Identity & Principal/Teacher Header Card
        item {
            SchoolIdentityHeaderCard(
                schoolName = schoolName,
                actingAsPrincipal = permissions.actingAsPrincipal,
                isActualPrincipal = isActualPrincipal,
                previewTeacherMode = previewTeacherMode,
                onToggleTeacherPreview = onToggleTeacherPreview
            )
        }

        // 1.01 Owner / Super Admin Verified Identity & Dynamic RBAC / Principal Appointment Card
        if (isVerifiedSuperAdminOwner && onOpenOwnerSuperAdminConsole != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_owner_super_admin_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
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
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Owner Super Admin",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = com.example.util.OWNER_ROLE_DISPLAY,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "प्राचार्य नियुक्ति • अनुमति मैट्रिक्स • डेटाबेस बैकअप (.json) • Hostinger MySQL स्विच",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                        Button(
                            onClick = onOpenOwnerSuperAdminConsole,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_open_owner_console_btn")
                        ) {
                            Text("Super Admin Console: Principal & Permission Matrix")
                        }
                        if (onOpenDatabaseMigration != null) {
                            FilledTonalButton(
                                onClick = onOpenDatabaseMigration,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("dashboard_open_db_migration_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storage,
                                    contentDescription = "Database Backup and MySQL Switch",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "डेटाबेस बैकअप व MySQL स्विच (.json)",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1.02 Dedicated Attendance Approval Notification Banner & Live Pending Count Badge
        if (permissions.canApproveAttendance) {
            item {
                val hasPending = pendingAttendanceApprovalsCount > 0
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_attendance_approval_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasPending) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                        }
                    ),
                    border = if (hasPending) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)) else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "उपस्थिति अनुमोदन (Attendance Approval)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (hasPending) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = "$pendingAttendanceApprovalsCount Pending",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasPending) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (hasPending) {
                                    "$pendingAttendanceApprovalsCount कक्षा उपस्थिति सबमिशन अनुमोदन के लिए लंबित हैं — समीक्षा कर Approve / Return / Reject करें।"
                                } else {
                                    "सभी सिंक की गई उपस्थिति समीक्षा की जा चुकी हैं। इतिहास व विवरण देखने के लिए खोलें।"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(
                            onClick = onOpenAttendanceApproval,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("dashboard_open_attendance_approval_btn")
                        ) {
                            Text("खोलें")
                        }
                    }
                }
            }
        }

        // 1.05 Live Attendance & Early Departure Summary Card (Date, Wing, Class, Section Filterable)
        item {
            PrincipalEarlyDepartureSummaryCard(
                selectedDateIso = summary.dateIso,
                students = students,
                attendanceRecords = attendanceRecords,
                earlyDepartures = earlyDepartures,
                onOpenDailyAttendanceRegister = onOpenDailyAttendanceRegister,
                onOpenEarlyDepartureReports = onOpenEarlyDepartureReports
            )
        }

        // 1.08 Live Teacher Attendance & 0-Clash Proxy Status Widget (with Real-Time Last Updated Sync Badge)
        if (permissions.actingAsPrincipal || approvedTeachers.isNotEmpty() || timetableEntries.isNotEmpty()) {
            item {
                com.example.ui.components.LiveTeacherStatusDashboardWidget(
                    dateIso = summary.dateIso,
                    lastSyncMillis = lastAttendanceSyncMillis,
                    approvedTeachers = approvedTeachers,
                    timetableEntries = timetableEntries,
                    dailyTeacherAttendance = dailyTeacherAttendance,
                    teacherArrangements = teacherArrangements,
                    timetableConfig = timetableConfig,
                    onOpenTeacherAttendanceAndProxy = onOpenTeacherAttendanceAndProxy
                )
            }
        }

        // 1.1 Main Student Attendance Statistics Spotlight Card (Above-the-Fold Hero Summary)
        item {
            MainAttendanceSummarySpotlightCard(
                selectedDateIso = summary.dateIso,
                summary = summary,
                totalStudents = students.size,
                markedSectionsCount = analytics.classAggregates.count { it.hasAnyMarked },
                totalSectionsCount = analytics.classAggregates.size,
                canMarkAttendance = permissions.actingAsPrincipal || permissions.canMarkAttendance,
                onMarkAttendanceClick = onOpenAttendanceTab,
                onExportPdfClick = onExportAttendancePdf
            )
        }

        // 1.2 Quick-Access Buttons Grid for Core School Management Tasks
        item {
            SchoolManagementQuickActionsGrid(
                isAdminOrPrincipal = permissions.actingAsPrincipal,
                unifiedTeacherCount = staffDirectoryCount,
                pendingApprovalsCount = maxOf(teacherApprovalSummary.pendingApproval, pendingTeacherRegistrations.size),
                unreadNotificationsCount = unreadNotificationsCount,
                todayArrangementsCount = todayArrangementsCount,
                onOpenAttendance = onOpenAttendanceTab,
                onOpenStudents = onOpenStudentsTab,
                onOpenTimetable = { onOpenTimetable?.invoke() },
                onOpenCentralizedTeacherHub = onOpenTeacherClassMapping,
                onOpenDailyArrangements = onOpenDailyArrangements,
                onOpenDakshata = onOpenDakshataExamSystem,
                onOpenNotifications = onOpenNotifications,
                onOpenTransport = onOpenTransportTab,
                onOpenReports = onOpenReportsTab,
                onOpenAnnouncements = onOpenAnnouncements
            )
        }

        // 1.25 Principal/Admin Pending Teacher Registration Alert Banner & Summary Card
        if (permissions.actingAsPrincipal) {
            val livePendingCount = maxOf(teacherApprovalSummary.pendingApproval, pendingTeacherRegistrations.size)
            if (livePendingCount > 0) {
                item {
                    PendingTeacherApprovalAlertBanner(
                        pendingCount = livePendingCount,
                        onOpenTeacherApproval = onOpenTeacherApproval
                    )
                }
            }
            item {
                TeacherRegistrationSummaryCard(
                    summary = teacherApprovalSummary.copy(pendingApproval = livePendingCount),
                    pendingRegistrations = pendingTeacherRegistrations,
                    onOpenTeacherApproval = onOpenTeacherApproval
                )
            }
            if (onOpenAppPresentation != null) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_admin_ppt_pdf_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "आधिकारिक ऐप प्रस्तुति PPT एवं PDF व्यू (केवल एडमिन • Admin Only)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "हिंदी व अंग्रेज़ी दोनों संस्करण • मॉड्यूल स्क्रीनशॉट, 8-चरणीय कार्यप्रणाली (Workflow) व विद्यालय/छात्र/शिक्षक/अभिभावक लाभ",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.88f)
                            )
                            Button(
                                onClick = onOpenAppPresentation,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("dashboard_open_app_presentation_btn")
                            ) {
                                Text("PPT व PDF प्रीव्यू खोलें / डाउनलोड करें (Admin Only)")
                            }
                        }
                    }
                }
            }
        }

        // 1.35 Low Attendance (<70%) Monitoring, Notice System & Auto-Timetable Studio Hub
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_low_attendance_and_timetable_hub"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = CrimsonAbsentContainer.copy(alpha = 0.42f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "न्यून उपस्थिति (<70%) निगरानी, सूचना एवं ऑटो-टाइमटेबल",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = CrimsonAbsent
                    )
                    Text(
                        text = "70% से कम उपस्थिति वाले विद्यार्थी: $lowAttendanceStudentsCount • सक्रिय सूचनाएं: $activeAttendanceNoticesCount • टकराव-मुक्त स्वचालित समय-सारिणी",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenLowAttendanceAnalysis,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonAbsent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_open_low_attendance_btn")
                        ) {
                            Text("कम उपस्थिति (<70%)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onOpenAttendanceNotices,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_open_notices_btn")
                        ) {
                            Text("सूचनाएं ($activeAttendanceNoticesCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenTimetableStudio,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_timetable_studio_btn")
                    ) {
                        Text("स्वचालित समय-सारिणी स्टूडियो (Auto-Generate & Config)")
                    }
                }
            }
        }

        // 1.4 Class-Wise, Section-Wise & Gender-Wise Enrolled Students Quick Report Card
        item {
            val enrollStats = remember(students) {
                com.example.util.StudentEnrollmentReportHelper.buildSummary(students)
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_enrollment_report_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "कक्षा-वार, सेक्शन-वार एवं लिंग-वार नामांकन रिपोर्ट",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "कुल ${enrollStats.grandTotal} विद्यार्थी • बालक ${enrollStats.grandBoys} | बालिका ${enrollStats.grandGirls} • ${enrollStats.totalClasses} कक्षाएं (${enrollStats.totalSections} सेक्शन)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
                    )
                    Button(
                        onClick = onOpenEnrollmentReport,
                        enabled = students.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_enrollment_report_btn")
                    ) {
                        Text("कक्षा / सेक्शन / लिंग रिपोर्ट खोलें (PDF • Excel • CSV)")
                    }
                }
            }
        }

        // 1.5 Student Counts Summary Cards Grid (Total, Gender Split, Today's Rate, Contact Readiness)
        item {
            StudentCountSummaryGrid(
                students = students,
                summary = summary,
                onOpenStudentsTab = onOpenStudentsTab,
                onOpenAttendanceTab = onOpenAttendanceTab
            )
        }

        // 1.54 Quick Access: 5-Wing Term-Wise Examination Scheduler, Marks Entry & Auto MP-Board Grade System
        item {
            Card(
                onClick = onOpenTermExaminationHub,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_term_exam_hub_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = "टर्म-वार परीक्षा एवं अंक प्रणाली",
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "टर्म-वार परीक्षा एवं अंक प्रणाली (सभी 5 विंग)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "प्री-प्राइमरी से हायर सेकेंडरी • समय-सारिणी, मोबाइल अंक प्रविष्टि, स्वतः ग्रेड (A+–E) व CSV",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenTermExaminationHub,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_term_exam_button")
                    ) {
                        Text("खोलें", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 1.54b Quick Access: Student Psychological Assessment, Career Counseling & PTM Guidance Hub
        if (permissions.isSuperAdminOwner ||
            permissions.actingAsPrincipal ||
            permissions.canConductPsychometricTest ||
            permissions.canViewCounselingReports ||
            permissions.canManagePrivateCounselingNotes ||
            permissions.canManagePtmTracker
        ) {
            item {
                Card(
                    onClick = onOpenPsychometricCounseling,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_psychometric_counseling_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Default.Psychology,
                                    contentDescription = "मनोवैज्ञानिक परीक्षण एवं करियर काउंसलिंग",
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "मनोवैज्ञानिक परीक्षण, करियर काउंसलिंग व PTM हब",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "RIASEC (MP Board स्ट्रीम), MI, OCEAN, VARK • 30-प्रश्न टेस्ट, गोपनीय केस लॉग, PDF व WhatsApp",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenPsychometricCounseling,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_open_psychometric_counseling_button")
                        ) {
                            Text("खोलें", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 1.55 Quick Access: Dakshata Tracker & Student Examination Management System (Classes 1–8)
        item {
            Card(
                onClick = onOpenDakshataExamSystem,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_dakshata_exam_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = RoyalIndigo,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = "दक्षता ट्रैकर एवं परीक्षा प्रबंधन",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "दक्षता ट्रैकर एवं परीक्षा प्रणाली (Classes 1–8)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "यूनिट टेस्ट, त्रैमासिक/वार्षिक अंक, दक्षता स्तर, A4 अंकसूची PDF व उपचारात्मक शिक्षण",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenDakshataExamSystem,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_dakshata_button")
                    ) {
                        Text("खोलें", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 1.56 Quick Access: Pratibha Parv 2026 (Half-Yearly Examination • Classes 3–8)
        item {
            Card(
                onClick = onOpenPratibhaParv,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_pratibha_parv_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = SaffronGold,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = "प्रतिभा पर्व 2026 अर्धवार्षिक परीक्षा",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "प्रतिभा पर्व 2026 – अर्धवार्षिक परीक्षा (कक्षा 3–8)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "विद्यार्थीवार–प्रश्नवार विश्लेषण (26 प्रश्न / 60 अंक), LO विश्लेषण, शीर्ष 10 कमजोर प्रश्न, 3-पृष्ठ PDF व 7-शीट Excel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenPratibhaParv,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_pratibha_parv_button")
                    ) {
                        Text("खोलें", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 1.565 Quick Access: MP Board / RSKMP Rubric Assessment, Learning Level & LO Analytics Hub
        item {
            Card(
                onClick = { onOpenRubricHub(1) },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_rubric_lo_hub_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = "MP Board / RSKMP रुब्रिक व LO विश्लेषण",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "MP Board / RSKMP रुब्रिक व LO विश्लेषण",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (pendingRubricReviewsCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.error
                                ) {
                                    Text(
                                        text = "$pendingRubricReviewsCount समीक्षा",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "4-स्तरीय लर्निंग लेवल डोनट चार्ट, A+–E ग्रेड वितरण, LO गैप विश्लेषण, होलिस्टिक कार्ड व उपचारात्मक सूची",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    FilledTonalButton(
                        onClick = { onOpenRubricHub(1) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_rubric_hub_button")
                    ) {
                        Text("खोलें", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 1.57 Quick Access: Student Competency Assessment & Holistic Progress (Classes 1–8)
        item {
            Card(
                onClick = onOpenCompetencyAssessment,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_competency_assessment_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = EmeraldPresent,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Checklist,
                                contentDescription = "विद्यार्थी दक्षता मूल्यांकन एवं समग्र प्रगति",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "विद्यार्थी दक्षता मूल्यांकन एवं समग्र प्रगति (कक्षा 1–8)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "मौखिक परीक्षा, लिखित परीक्षा, भाषा कौशल, गतिविधि मूल्यांकन, समग्र रिपोर्ट कार्ड PDF व उपचारात्मक योजना",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenCompetencyAssessment,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_competency_assessment_button")
                    ) {
                        Text("खोलें", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 1.575 Quick Access: AI Daily Lesson Plan Generator (Classes 1–8)
        item {
            Card(
                onClick = onOpenAiLessonPlan,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_ai_lesson_plan_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = RoyalIndigo,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.EditCalendar,
                                contentDescription = "AI दैनिक पाठ योजना निर्माता",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI दैनिक पाठ योजना निर्माता (सभी कक्षाएँ: Pre-Primary–12)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "MP बोर्ड / NCERT संक्षिप्त शिक्षक डायरी, 19-बिंदु विस्तृत प्लान, फोटो/PDF स्कैन, प्रिंट, PDF व Word एक्सपोर्ट",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenAiLessonPlan,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_ai_lesson_plan_button")
                    ) {
                        Text("खोलें", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 1.575 Quick Access: FLN – Foundational Literacy & Numeracy (Classes 1–5)
        item {
            Card(
                onClick = onOpenFlnModule,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_fln_module_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AutoStories,
                                contentDescription = "FLN – बुनियादी साक्षरता एवं संख्यात्मक ज्ञान",
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FLN – बुनियादी साक्षरता एवं संख्यात्मक ज्ञान (कक्षा 1–5)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "मूल प्रपत्र H1–M3 (15 विद्यार्थी/पृष्ठ प्रिंट PDF व Excel), कक्षा 4–5 ढाँचा, AI सामग्री, उपचारात्मक योजना व प्रगति कार्ड",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenFlnModule,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_fln_module_button")
                    ) {
                        Text("खोलें", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 1.57 Quick Access: Student Directory (Search, Grade/Section Filter & Profile Details)
        item {
            Card(
                onClick = onOpenStudentDirectory,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_student_directory_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = "विद्यार्थी डायरेक्टरी",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "विद्यार्थी डायरेक्टरी (${students.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "खोज, कक्षा/सेक्शन फ़िल्टर एवं विद्यार्थी प्रोफ़ाइल विवरण",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenStudentDirectory,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_student_directory_button")
                    ) {
                        Text("खोलें", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 1.58 Quick Access: Staff & Teacher Master Directory & Bulk Import
        item {
            Card(
                onClick = onOpenStaffDirectory,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_staff_directory_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = EmeraldPresent,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = "स्टाफ एवं शिक्षक डायरेक्टरी",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "स्टाफ एवं शिक्षक डायरेक्टरी ($staffDirectoryCount)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "शिक्षक/स्टाफ फॉर्म, विषय-कक्षा आवंटन व Excel/CSV बल्क इम्पोर्ट",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenStaffDirectory,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_staff_directory_button")
                    ) {
                        Text("खोलें", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 1.59 Quick Access: Teacher-Class-Subject Mapping & Class Teacher Assignment (Principal/Admin)
        if (permissions.actingAsPrincipal) {
            item {
                Card(
                    onClick = onOpenTeacherClassMapping,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_teacher_class_mapping_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.School,
                                    contentDescription = "शिक्षक–कक्षा–विषय मैपिंग",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "शिक्षक–कक्षा–विषय मैपिंग एवं कक्षा शिक्षक",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "$classAssignmentsCount कक्षा शिक्षक • $subjectMappingsCount विषय मैपिंग • Classes 1–8 (Section A–E)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenTeacherClassMapping,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_teacher_class_mapping_button")
                        ) {
                            Text("असाइन करें", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 1.6 Quick Access: Official Student ID Card Generator (Logo + Photo + Code-128B Barcode)
        item {
            Card(
                onClick = onOpenStudentIdCards,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_student_id_card_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = "विद्यार्थी पहचान पत्र",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "विद्यार्थी पहचान पत्र (Student ID Cards)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "आधिकारिक स्कूल लोगो, फोटो, विवरण व बारकोड सहित PDF / PNG कार्ड बनाएं",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenStudentIdCards,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_open_id_cards_button")
                    ) {
                        Text("खोलें", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 1.65 Quick Access: Camera QR Code Student Attendance Scanner
        if (onOpenQrAttendanceScanner != null) {
            item {
                Card(
                    onClick = onOpenQrAttendanceScanner,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = EmeraldPresentContainer.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_qr_attendance_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = EmeraldPresent,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = "QR उपस्थिति स्कैनर",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "QR कोड उपस्थिति स्कैनर (Scan ID Card QR)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = OnEmeraldPresentContainer
                            )
                            Text(
                                text = "कैमरे से विद्यार्थी ID कार्ड का QR स्कैन करें व तुरंत उपस्थिति दर्ज करें",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnEmeraldPresentContainer.copy(alpha = 0.85f)
                            )
                        }
                        Button(
                            onClick = onOpenQrAttendanceScanner,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_open_qr_scanner_button")
                        ) {
                            Text("स्कैन", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        // 1.75 Official Class WhatsApp Groups Card (Students & Parents 1-tap Join, Teachers/Principal Manage)
        item {
            OfficialClassWhatsAppDashboardCard(
                groups = classWhatsAppGroups,
                canManageLinks = canManageWhatsAppGroups,
                preferredClass = preferredWhatsAppClass,
                preferredSection = preferredWhatsAppSection,
                onJoinGroup = onJoinWhatsAppGroup,
                onCopyGroupLink = onCopyWhatsAppGroupLink,
                onOpenWhatsAppGroupsModule = onOpenWhatsAppGroupsModule
            )
        }

        // 1.80 Live School Notices & Announcements Card (Visible on ALL users' home screens)
        item {
            SchoolNoticeBoardHomeCard(
                announcements = announcements,
                canPostNotices = canPostNotices,
                onOpenAnnouncements = onOpenAnnouncements
            )
        }

        // 1.85 Live Today's Timetable Preview Card (Fetched from Firestore)
        if (todayTimetableSnapshot != null && onOpenTimetable != null) {
            item {
                TodayTimetableDashboardCard(
                    title = "आज की समय सारिणी (Today's Timetable)",
                    subtitle = timetableSubtitle,
                    snapshot = todayTimetableSnapshot,
                    onOpenFullTimetable = onOpenTimetable
                )
            }
        }

        // 2. View Mode Switcher: Visual Analytics Overview vs Calendar Consolidated Report
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                DashboardViewMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = viewMode == mode,
                        onClick = { viewMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = DashboardViewMode.entries.size
                        ),
                        icon = {
                            SegmentedButtonDefaults.Icon(active = viewMode == mode) {
                                Icon(
                                    imageVector = if (mode == DashboardViewMode.OVERVIEW) {
                                        Icons.Default.BarChart
                                    } else {
                                        Icons.Default.CalendarMonth
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        modifier = Modifier.testTag(mode.testTag)
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (viewMode == DashboardViewMode.CALENDAR) {
            // Calendar-based Date Picker with Daily Attendance Badges
            item {
                PrincipalAttendanceCalendarCard(
                    selectedDateIso = summary.dateIso,
                    todayIso = todayIso,
                    daySummaries = analytics.calendarDaySummaries,
                    onSelectDate = onSelectDate,
                    onJumpToday = onTodayClick
                )
            }

            // Consolidated All-Classes Attendance Report for the Selected Date
            item {
                ConsolidatedDayReportCard(
                    dateIso = summary.dateIso,
                    summary = summary,
                    classAggregates = analytics.classAggregates,
                    canExportPdf = permissions.canExportReports,
                    canEditAttendance = permissions.canMarkAttendance || permissions.actingAsPrincipal,
                    onExportPdf = onExportAttendancePdf,
                    onOpenClassAttendance = onOpenClassAttendance
                )
            }

            // Class-wise Visual Bar Chart for the Selected Calendar Date
            item {
                ClassAttendanceBarChartCard(
                    analytics = analytics,
                    canEditAttendance = permissions.canMarkAttendance || permissions.actingAsPrincipal,
                    onOpenClassAttendance = onOpenClassAttendance
                )
            }
        } else {
            // Date Selector Bar
            item {
                DateSelectorBar(
                    dateIso = summary.dateIso,
                    isToday = isToday,
                    onPrevDay = onPrevDay,
                    onNextDay = onNextDay,
                    onTodayClick = onTodayClick
                )
            }

            // Overall Attendance Hero Card (Donut Chart + KPIs + PDF Export)
            item {
                OverallAttendanceHeroCard(
                    summary = summary,
                    canExportReports = permissions.canExportReports,
                    onExportAttendancePdf = onExportAttendancePdf
                )
            }

            // Weekly Attendance Summary Bar Chart (Vico Compose M3 7-Day Bar Chart)
            item {
                WeeklyAttendanceVicoBarChartCard(
                    anchorDateIso = summary.dateIso,
                    attendanceRecords = attendanceRecords,
                    students = students
                )
            }

            // Monthly Attendance Trends Charts Section (Vico Compose M3 Line & Column Charts)
            item {
                MonthlyAttendanceChartsSection(
                    selectedDateIso = summary.dateIso,
                    attendanceRecords = attendanceRecords,
                    students = students,
                    canExportPdf = permissions.canExportReports,
                    onExportMonthlyPdf = onOpenMonthlyAttendancePdfExport
                )
            }

            // Interactive Class-wise Attendance Percentage Bar Chart (Firestore Aggregated)
            item {
                ClassAttendanceBarChartCard(
                    analytics = analytics,
                    canEditAttendance = permissions.canMarkAttendance || permissions.actingAsPrincipal,
                    onOpenClassAttendance = onOpenClassAttendance
                )
            }

            // Recent Attendance Stats & Latest Sessions Summary Card
            item {
                RecentAttendanceStatsCard(
                    attendanceRecords = attendanceRecords,
                    sevenDayTrend = analytics.sevenDayTrend,
                    canMarkAttendance = permissions.canMarkAttendance || permissions.actingAsPrincipal,
                    onOpenClassAttendance = onOpenClassAttendance,
                    onOpenAttendanceTab = onOpenAttendanceTab
                )
            }

            // 7-Day School Attendance Trend Line Chart (Firestore Aggregated)
            item {
                AttendanceTrendLineChartCard(trendPoints = analytics.sevenDayTrend)
            }
        }

        // 6. Unmarked Classes Alert Banner (Direct Principal Manual Entry)
        if (summary.unmarkedSections.isNotEmpty()) {
            item {
                UnmarkedSectionsAlertCard(
                    summary = summary,
                    actingAsPrincipal = permissions.actingAsPrincipal,
                    onOpenClassAttendance = onOpenClassAttendance
                )
            }
        }

        // 7. Class-wise & Section-wise Detailed Breakdown + Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "कक्षावार एवं सेक्शनवार उपस्थिति",
                    subtitle = "Class-wise Combined % & Section Quick Jump"
                )
                if (analytics.classAggregates.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DashboardClassFilter.entries) { filter ->
                            val count = when (filter) {
                                DashboardClassFilter.ALL -> analytics.classAggregates.size
                                DashboardClassFilter.MARKED -> analytics.classAggregates.count { it.hasAnyMarked }
                                DashboardClassFilter.PENDING -> analytics.classAggregates.count { !it.isFullyMarked }
                                DashboardClassFilter.LOW_ATTENDANCE -> analytics.lowAttendanceClassesCount
                            }
                            FilterChip(
                                selected = classFilter == filter,
                                onClick = { classFilter = filter },
                                label = { Text("${filter.label} ($count)") },
                                modifier = Modifier.testTag("dashboard_filter_${filter.name}")
                            )
                        }
                    }
                }
            }
        }

        if (analytics.classAggregates.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.School,
                    title = "अभी कोई विद्यार्थी दर्ज नहीं है",
                    description = "कक्षावार उपस्थिति चार्ट और PDF रिपोर्ट देखने के लिए पहले विद्यार्थी जोड़ें।",
                    action = if (permissions.canAddStudent) {
                        {
                            Button(
                                onClick = onAddFirstStudent,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dashboard_add_first_student")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("पहला विद्यार्थी जोड़ें")
                            }
                        }
                    } else null
                )
            }
        } else if (filteredClasses.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.School,
                    title = "इस श्रेणी में कोई कक्षा नहीं मिली",
                    description = "सभी कक्षाओं को देखने के लिए ऊपर 'सभी कक्षाएं' फ़िल्टर चुनें।"
                )
            }
        } else {
            items(
                items = filteredClasses,
                key = { it.className }
            ) { aggregate ->
                ClassAggregateRowCard(
                    aggregate = aggregate,
                    canEdit = permissions.canMarkAttendance || permissions.actingAsPrincipal,
                    onOpenSection = onOpenClassAttendance
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SchoolIdentityHeaderCard(
    schoolName: String,
    actingAsPrincipal: Boolean,
    isActualPrincipal: Boolean,
    previewTeacherMode: Boolean,
    onToggleTeacherPreview: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_school_banner),
                contentDescription = SCHOOL_FULL_NAME_HI,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_official_school_banner")
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(RoyalIndigoDark, RoyalIndigo)))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = SaffronGold,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (actingAsPrincipal) "प्राचार्य / एडमिन डैशबोर्ड" else "शिक्षक डैशबोर्ड",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (isActualPrincipal) {
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .clickable { onToggleTeacherPreview(!previewTeacherMode) }
                                    .testTag("toggle_teacher_preview_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (previewTeacherMode) "प्रिंसिपल व्यू" else "शिक्षक प्रीव्यू",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_school_logo),
                                contentDescription = "विद्यालय लोगो",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp)
                                    .testTag("dashboard_official_school_logo")
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "समेकित कक्षावार उपस्थिति चार्ट एवं विश्लेषण डैशबोर्ड",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverallAttendanceHeroCard(
    summary: OverallAttendanceSummary,
    canExportReports: Boolean,
    onExportAttendancePdf: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ओवरऑल उपस्थिति सारांश",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Overall School Attendance (${summary.markedSectionsCount}/${summary.totalSectionsCount} सेक्शन दर्ज)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canExportReports && summary.totalSectionsCount > 0) {
                    FilledTonalButton(
                        onClick = onExportAttendancePdf,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_export_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "PDF रिपोर्ट",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("PDF रिपोर्ट", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AttendanceDonutChart(
                    presentPercent = summary.presentPercent,
                    absentPercent = summary.absentPercent,
                    hasData = summary.totalMarkedStudents > 0,
                    size = 126.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiRowBadge(
                        label = "कुल विद्यार्थी (Total)",
                        value = "${summary.totalEnrolled}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        accentColor = MaterialTheme.colorScheme.primary
                    )
                    KpiRowBadge(
                        label = "उपस्थित (Present)",
                        value = "${summary.totalPresent} (${formatPct(summary.presentPercent)})",
                        containerColor = EmeraldPresentContainer,
                        accentColor = EmeraldPresent
                    )
                    KpiRowBadge(
                        label = "अनुपस्थित (Absent/Leave)",
                        value = "${summary.totalAbsent + summary.totalLeave} (${formatPct(summary.absentPercent)})",
                        containerColor = CrimsonAbsentContainer,
                        accentColor = CrimsonAbsent
                    )
                }
            }
        }
    }
}

@Composable
private fun UnmarkedSectionsAlertCard(
    summary: OverallAttendanceSummary,
    actingAsPrincipal: Boolean,
    onOpenClassAttendance: (className: String, section: String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SaffronContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = "अपूर्ण उपस्थिति",
                    tint = SaffronGold,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${summary.unmarkedSections.size} सेक्शन की उपस्थिति अभी दर्ज नहीं हुई",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = OnSaffronContainer
                    )
                    Text(
                        text = if (actingAsPrincipal)
                            "यदि शिक्षक ने उपस्थिति नहीं लगाई है, तो आप सीधे यहीं से दर्ज कर सकते हैं:"
                        else
                            "नीचे किसी भी कक्षा पर टैप करके दैनिक उपस्थिति दर्ज करें:",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSaffronContainer
                    )
                }
            }

            summary.unmarkedSections.take(5).forEach { pending ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "कक्षा ${pending.className} - सेक्शन ${pending.section}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${pending.totalStudents} विद्यार्थी",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onOpenClassAttendance(pending.className, pending.section) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SaffronGold),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("direct_mark_${pending.className}_${pending.section}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.EditCalendar,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("सीधे दर्ज करें", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiRowBadge(
    label: String,
    value: String,
    containerColor: Color,
    accentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}

@Composable
private fun PendingTeacherApprovalAlertBanner(
    pendingCount: Int,
    onOpenTeacherApproval: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenTeacherApproval)
            .testTag("dashboard_pending_teacher_alert_banner"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = "लंबित शिक्षक पंजीयन",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "⚠️ $pendingCount Teacher Registrations Pending Approval",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = "$pendingCount नए शिक्षक पंजीयन प्राचार्य/एडमिन अनुमोदन की प्रतीक्षा में हैं • समीक्षा के लिए टैप करें",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.88f)
                )
            }
            FilledTonalButton(
                onClick = onOpenTeacherApproval,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dashboard_pending_teacher_review_button")
            ) {
                Text("समीक्षा करें", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TeacherRegistrationSummaryCard(
    summary: TeacherApprovalSummary,
    pendingRegistrations: List<TeacherRegistration> = emptyList(),
    onOpenTeacherApproval: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_teacher_registration_summary_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                        imageVector = Icons.Default.HowToReg,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "शिक्षक पंजीयन सारांश (Teacher Registration Summary)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "कुल पंजीयन व अनुमोदन स्थिति (RBAC Approval Overview)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TeacherSummaryStatPill(
                    label = "कुल (Total)",
                    count = summary.totalTeachers,
                    container = MaterialTheme.colorScheme.primaryContainer,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TeacherSummaryStatPill(
                    label = "लंबित (Pending)",
                    count = summary.pendingApproval,
                    container = SaffronContainer,
                    accent = OnSaffronContainer,
                    modifier = Modifier.weight(1f)
                )
                TeacherSummaryStatPill(
                    label = "स्वीकृत (Approved)",
                    count = summary.approvedActive,
                    container = EmeraldPresentContainer,
                    accent = EmeraldPresent,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TeacherSummaryStatPill(
                    label = "अस्वीकृत (Rejected)",
                    count = summary.rejected,
                    container = CrimsonAbsentContainer,
                    accent = CrimsonAbsent,
                    modifier = Modifier.weight(1f)
                )
                TeacherSummaryStatPill(
                    label = "निष्क्रिय (Inactive)",
                    count = summary.inactive,
                    container = MaterialTheme.colorScheme.surfaceVariant,
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            if (pendingRegistrations.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "लंबित आवेदक (Pending Queue Preview)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = OnSaffronContainer
                    )
                    pendingRegistrations.take(3).forEach { applicant ->
                        Surface(
                            onClick = onOpenTeacherApproval,
                            shape = RoundedCornerShape(10.dp),
                            color = SaffronContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = applicant.fullName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${applicant.designation} • ${applicant.requestedSubject.ifBlank { applicant.email }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "Approve / Map →",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onOpenTeacherApproval,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("dashboard_open_teacher_approval_button")
            ) {
                Icon(Icons.Default.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("शिक्षक पंजीयन एवं अनुमोदन पैनल खोलें (Teacher Approval)")
            }
        }
    }
}

@Composable
private fun TeacherSummaryStatPill(
    label: String,
    count: Int,
    container: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatPct(value: Double): String = String.format(Locale.US, "%.1f%%", value)

@Preview(showBackground = true)
@Composable
private fun DashboardScreenPreview() {
    val dateIso = "2026-11-21"
    val students = listOf(
        Student(id = "1", name = "आरव", className = "8", section = "A"),
        Student(id = "2", name = "प्रिया", className = "8", section = "A"),
        Student(id = "3", name = "कबीर", className = "10", section = "A")
    )
    val records = listOf(
        AttendanceRecord(
            id = "r1",
            dateIso = dateIso,
            className = "8",
            section = "A",
            totalStudents = 20,
            presentCount = 17,
            absentCount = 2,
            leaveCount = 1
        ),
        AttendanceRecord(
            id = "r2",
            dateIso = dateIso,
            className = "10",
            section = "A",
            totalStudents = 25,
            presentCount = 15,
            absentCount = 10,
            leaveCount = 0
        )
    )
    val analytics = PrincipalAttendanceAggregator.aggregate(dateIso, students, records)
    val summary = OverallAttendanceSummary(
        dateIso = dateIso,
        totalEnrolled = 45,
        totalMarkedStudents = 45,
        totalPresent = 32,
        totalAbsent = 12,
        totalLeave = 1,
        markedSectionsCount = 2,
        totalSectionsCount = 2,
        classSummaries = analytics.classAggregates.flatMap { it.sections }
    )
    SandipaniSchoolTheme {
        DashboardScreen(
            schoolName = SCHOOL_FULL_NAME_HI,
            summary = summary,
            analytics = analytics,
            permissions = EffectivePermissions.from(SchoolSettings(), actingAsPrincipal = true),
            isActualPrincipal = true,
            previewTeacherMode = false,
            onSelectDate = {},
            onPrevDay = {},
            onNextDay = {},
            onTodayClick = {},
            onToggleTeacherPreview = {},
            onOpenClassAttendance = { _, _ -> },
            onExportAttendancePdf = {},
            onAddFirstStudent = {},
            students = students,
            attendanceRecords = records
        )
    }
}
