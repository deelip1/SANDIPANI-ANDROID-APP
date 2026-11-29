package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.LoginPortalChoice
import com.example.auth.PendingPortalCredentials
import com.example.auth.configureAppCheck
import com.example.auth.signOutUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.example.data.model.AccountStatus
import com.example.data.model.AnnouncementPriority
import com.example.data.model.AppUpdateLauncher
import com.example.data.model.BusRoute
import com.example.data.model.NotificationDeliveryStatus
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherApprovalAssignment
import com.example.data.model.TeacherClassIdMapper
import com.example.data.model.TransportAttendanceRecord
import com.example.data.model.WorkspaceAccessState
import com.example.data.repository.AcademicManagementRepository
import com.example.data.repository.CommunicationRepository
import com.example.data.repository.FirestoreAttendanceRepository
import com.example.data.repository.SchoolRepository
import com.example.data.repository.TeacherApprovalRepository
import com.example.ui.components.AdminAppReleaseManagerDialog
import com.example.ui.components.AppPresentationDialog
import com.example.ui.components.AppUpdateNotificationBanner
import com.example.ui.components.AttendancePrintExportDialog
import com.example.ui.components.BirthdayCelebrationCard
import com.example.ui.components.ClassWhatsAppGroupDialog
import com.example.ui.components.FontSizeQuickDialog
import com.example.ui.components.MandatoryAppUpdateDialog
import com.example.ui.components.MonthlyAttendancePdfExportDialog
import com.example.ui.components.RoleSessionHeaderBar
import com.example.ui.components.SignOutConfirmationDialog
import com.example.ui.components.UrgentSchoolAlertsBanner
import com.example.ui.screens.AccountStatusGateScreen
import com.example.ui.screens.AddStudentScreen
import com.example.ui.screens.AdminBusRoutesScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.ApprovalCredentialsEmailDialog
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BatchImportScreen
import com.example.ui.screens.BusCrewDashboardScreen
import com.example.ui.screens.BusRouteMapScreen
import com.example.ui.screens.ClassTeacherAndDelegationScreen
import com.example.ui.screens.ClassWhatsAppGroupsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExportFormat
import com.example.ui.screens.LocationTrackerScreen
import com.example.ui.screens.NotificationDeliveryCenterScreen
import com.example.ui.screens.NotificationsCenterScreen
import com.example.ui.screens.PrincipalAttendanceControlScreen
import com.example.ui.screens.QrAttendanceScannerScreen
import com.example.ui.screens.RecordStudentAttendanceScreen
import com.example.ui.screens.ReportsExportScreen
import com.example.ui.screens.RoleAndDocumentAccessScreen
import com.example.ui.screens.SchoolAiChatScreen
import com.example.ui.screens.SchoolAnnouncementsScreen
import com.example.ui.screens.StudentDetailScreen
import com.example.ui.screens.StudentFormScreen
import com.example.ui.screens.StudentIdCardScreen
import com.example.ui.screens.StudentsListScreen
import com.example.ui.screens.TeacherApprovalModule
import com.example.ui.screens.TeacherDashboardScreen
import com.example.ui.screens.TeacherPermissionManagementScreen
import com.example.ui.screens.TeacherSelfRegistrationScreen
import com.example.ui.screens.TimetableAndSubjectMappingScreen
import com.example.ui.screens.TimetableScreen
import com.example.ui.screens.TransportManagementScreen
import com.example.ui.screens.UserCredentialLoginDialog
import com.example.ui.screens.UserRegistrationScreen
import com.example.ui.theme.SandipaniSchoolTheme
import com.example.ui.viewmodel.AcademicManagementViewModel
import com.example.ui.viewmodel.AdvancedAttendanceViewModel
import com.example.ui.viewmodel.AttendanceViewModel
import com.example.ui.viewmodel.CommunicationViewModel
import com.example.ui.viewmodel.SchoolAiChatViewModel
import com.example.ui.viewmodel.SchoolViewModel
import com.example.ui.viewmodel.TeacherApprovalViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.AdvancedAttendanceAndPermissionHelper
import com.example.util.AppFontSizeOption
import com.example.util.AppPresentationPptxGenerator
import com.example.util.PresentationDeckContext
import com.example.util.PresentationExportAction
import com.example.util.AttendancePrintManager
import com.example.util.AttendancePrintScope
import com.example.util.BirthdayHelper
import com.example.util.ClassAccessAndTimetableHelper
import com.example.util.CommunicationAndLocationHelper
import com.example.util.CommunicationBroadcastHelper
import com.example.util.ExportManager
import com.example.util.ExportedArtifact
import com.example.util.FontScalePreferenceStore
import com.example.util.MonthlyAttendanceChartHelper
import com.example.util.MonthlyAttendancePdfHelper
import com.example.util.MonthlyPdfExportAction
import com.example.util.MonthlyPdfReportData
import com.example.util.PrintableAttendanceReportData
import com.example.util.PrintableOutputAction
import com.example.util.TeacherIdentitySnapshot
import com.example.util.TimetableScheduleHelper
import com.example.util.TimetableViewPerspective
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Initialize Firebase App Check BEFORE any Firebase AI / Firestore / Compose calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val appContext = applicationContext
            val fontSizeOption by remember(appContext) {
                FontScalePreferenceStore.observeFontSize(appContext)
            }.collectAsStateWithLifecycle(initialValue = AppFontSizeOption.DEFAULT)
            val prefScope = rememberCoroutineScope()

            SandipaniSchoolTheme(fontScaleMultiplier = fontSizeOption.scaleFactor) {
                AppContent(
                    fontSizeOption = fontSizeOption,
                    onSelectFontSize = { newOption ->
                        prefScope.launch {
                            FontScalePreferenceStore.saveFontSize(appContext, newOption)
                        }
                    }
                )
            }
        }
    }
}

private enum class MainTab(val label: String, val icon: ImageVector, val testTag: String) {
    DASHBOARD("होम", Icons.Default.Dashboard, "nav_dashboard"),
    TIMETABLE("सारिणी", Icons.Default.Schedule, "nav_timetable"),
    ATTENDANCE("उपस्थिति", Icons.Default.FactCheck, "nav_attendance"),
    STUDENTS("छात्र", Icons.Default.Groups, "nav_students"),
    TRANSPORT("बस", Icons.Default.DirectionsBus, "nav_transport"),
    REPORTS("रिपोर्ट", Icons.Default.Assessment, "nav_reports"),
    ADMIN("एडमिन", Icons.Default.AdminPanelSettings, "nav_admin")
}

private sealed interface SubScreen {
    data object None : SubScreen
    data object AddStudent : SubScreen
    data object BatchImport : SubScreen
    data object RecordSingleAttendance : SubScreen
    data object QrAttendanceScanner : SubScreen
    data object AiChat : SubScreen
    data object LocationTracker : SubScreen
    data object RoleAndDocumentAccess : SubScreen
    data object AdminBusRoutes : SubScreen
    data object BusRouteMap : SubScreen
    data object UserRegistration : SubScreen
    data object ClassTeacherAndDelegation : SubScreen
    data object TimetableAndSubjectMapping : SubScreen
    data class DailyTimetable(
        val initialClass: String? = null,
        val initialSection: String? = null,
        val initialSubject: String? = null
    ) : SubScreen
    data object ClassWhatsAppGroups : SubScreen
    data object SchoolAnnouncements : SubScreen
    data object TeacherApprovalManagement : SubScreen
    data object NotificationsCenter : SubScreen
    data object TeacherPermissions : SubScreen
    data object PrincipalAttendanceControl : SubScreen
    data object NotificationDeliveryCenter : SubScreen
    data class StudentDetail(val studentId: String) : SubScreen
    data class StudentForm(val editingStudentId: String?) : SubScreen
    data class StudentIdCard(val studentId: String? = null) : SubScreen
}

private data class WhatsAppGroupDialogState(
    val initialClass: String,
    val initialSection: String,
    val defaultMessage: String
)

@Composable
fun AppContent(
    fontSizeOption: AppFontSizeOption = AppFontSizeOption.DEFAULT,
    onSelectFontSize: (AppFontSizeOption) -> Unit = {}
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var requestedLoginPortal by remember { mutableStateOf(LoginPortalChoice.ADMIN_PRINCIPAL) }
    var pendingCredentials by remember { mutableStateOf<PendingPortalCredentials?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { portal, creds ->
                requestedLoginPortal = portal
                pendingCredentials = creds
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedSchoolApp(
                currentUserId = uid,
                requestedPortal = requestedLoginPortal,
                initialCredentials = pendingCredentials,
                fontSizeOption = fontSizeOption,
                onSelectFontSize = onSelectFontSize,
                onSignedOut = {
                    requestedLoginPortal = LoginPortalChoice.ADMIN_PRINCIPAL
                    pendingCredentials = null
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedSchoolApp(
    currentUserId: String,
    requestedPortal: LoginPortalChoice,
    initialCredentials: PendingPortalCredentials?,
    fontSizeOption: AppFontSizeOption,
    onSelectFontSize: (AppFontSizeOption) -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SchoolViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SchoolViewModel(SchoolRepository(db), currentUserId, requestedPortal, initialCredentials)
            }
        }
    )

    val attendanceViewModel: AttendanceViewModel = viewModel(
        key = "attendance_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AttendanceViewModel(FirestoreAttendanceRepository(db), currentUserId)
            }
        }
    )

    val academicViewModel: AcademicManagementViewModel = viewModel(
        key = "academic_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AcademicManagementViewModel(AcademicManagementRepository(db), currentUserId)
            }
        }
    )

    val communicationViewModel: CommunicationViewModel = viewModel(
        key = "communication_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CommunicationViewModel(CommunicationRepository(db), currentUserId)
            }
        }
    )

    val teacherApprovalViewModel: TeacherApprovalViewModel = viewModel(
        key = "teacher_approval_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                TeacherApprovalViewModel(TeacherApprovalRepository(app), currentUserId)
            }
        }
    )

    val advancedAttendanceViewModel: AdvancedAttendanceViewModel = viewModel(
        key = "advanced_attendance_$currentUserId"
    )
    val aiChatViewModel: SchoolAiChatViewModel = viewModel(key = "ai_chat_$currentUserId")
    val clipboardManager = LocalClipboardManager.current

    val workspaceAccessState by viewModel.workspaceAccessState.collectAsStateWithLifecycle()
    val centralSchoolOwnerId by viewModel.centralSchoolOwnerId.collectAsStateWithLifecycle()
    val workspaceReady by viewModel.workspaceReady.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val staffProfileState by viewModel.staffProfileState.collectAsStateWithLifecycle()
    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val attendanceState by attendanceViewModel.attendanceRecordsState.collectAsStateWithLifecycle()
    val attendanceIsSaving by attendanceViewModel.isSaving.collectAsStateWithLifecycle()
    val attendanceStatusMessage by attendanceViewModel.statusMessage.collectAsStateWithLifecycle()
    val accessibleDocuments by viewModel.accessibleDocuments.collectAsStateWithLifecycle()
    val schoolStaffProfiles by viewModel.schoolStaffState.collectAsStateWithLifecycle()
    val registeredUsers by viewModel.registeredUsersState.collectAsStateWithLifecycle()
    val activeRegisteredSession by viewModel.activeRegisteredSession.collectAsStateWithLifecycle()
    val locationCheckInsState by viewModel.locationCheckInsState.collectAsStateWithLifecycle()
    val birthdayCelebrants by viewModel.birthdayCelebrants.collectAsStateWithLifecycle()
    val todaysBirthdays by viewModel.todaysBirthdays.collectAsStateWithLifecycle()
    val selectedDateIso by viewModel.selectedDateIso.collectAsStateWithLifecycle()
    val overallSummary by viewModel.overallAttendanceSummary.collectAsStateWithLifecycle()
    val principalAnalytics by viewModel.principalDashboardAnalytics.collectAsStateWithLifecycle()
    val missingInfoReport by viewModel.missingInfoReport.collectAsStateWithLifecycle()
    val isScanningMissingInfo by viewModel.isScanningMissingInfo.collectAsStateWithLifecycle()
    val currentStaffRole by viewModel.currentStaffRole.collectAsStateWithLifecycle()
    val effectiveRole by viewModel.effectiveRole.collectAsStateWithLifecycle()
    val previewRoleOverride by viewModel.previewRoleOverride.collectAsStateWithLifecycle()
    val permissions by viewModel.effectivePermissions.collectAsStateWithLifecycle()
    val isActualPrincipal by viewModel.isActualPrincipal.collectAsStateWithLifecycle()
    val previewTeacherMode by viewModel.previewTeacherMode.collectAsStateWithLifecycle()
    val roleAccessNotice by viewModel.roleAccessNotice.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val studentSearchQuery by viewModel.studentSearchQuery.collectAsStateWithLifecycle()
    val selectedStudentClassFilter by viewModel.selectedStudentClassFilter.collectAsStateWithLifecycle()
    val selectedStudentSectionFilter by viewModel.selectedStudentSectionFilter.collectAsStateWithLifecycle()
    val accessibleBusRoutes by viewModel.accessibleBusRoutes.collectAsStateWithLifecycle()
    val transportAttendanceState by viewModel.transportAttendanceState.collectAsStateWithLifecycle()
    val busLiveLocationsState by viewModel.busLiveLocationsState.collectAsStateWithLifecycle()
    val filteredStudents by viewModel.filteredStudents.collectAsStateWithLifecycle()
    val classTeacherAssignments by academicViewModel.classTeacherAssignments.collectAsStateWithLifecycle()
    val attendanceDelegations by academicViewModel.attendanceDelegations.collectAsStateWithLifecycle()
    val teacherSubjectMappings by academicViewModel.teacherSubjectMappings.collectAsStateWithLifecycle()
    val timetableEntries by academicViewModel.timetableEntries.collectAsStateWithLifecycle()
    val academicIsBusy by academicViewModel.isBusy.collectAsStateWithLifecycle()
    val academicStatusMessage by academicViewModel.statusMessage.collectAsStateWithLifecycle()
    val officialWhatsAppGroups by communicationViewModel.classWhatsAppGroups.collectAsStateWithLifecycle()
    val schoolAnnouncements by communicationViewModel.schoolAnnouncements.collectAsStateWithLifecycle()
    val dismissedAlertBannerIds by communicationViewModel.dismissedBannerIds.collectAsStateWithLifecycle()
    val commIsBusy by communicationViewModel.isBusy.collectAsStateWithLifecycle()
    val commStatusMessage by communicationViewModel.statusMessage.collectAsStateWithLifecycle()
    val ownRegistration by teacherApprovalViewModel.ownRegistration.collectAsStateWithLifecycle()
    val allRegistrations by teacherApprovalViewModel.allRegistrations.collectAsStateWithLifecycle()
    val pendingRegistrationsState by teacherApprovalViewModel.pendingRegistrationsState.collectAsStateWithLifecycle()
    val pendingRegistrations by teacherApprovalViewModel.pendingRegistrations.collectAsStateWithLifecycle()
    val approvedRegistrations by teacherApprovalViewModel.approvedRegistrations.collectAsStateWithLifecycle()
    val rejectedRegistrations by teacherApprovalViewModel.rejectedRegistrations.collectAsStateWithLifecycle()
    val approvalSummary by teacherApprovalViewModel.approvalSummary.collectAsStateWithLifecycle()
    val allRelevantNotifications by teacherApprovalViewModel.allRelevantNotifications.collectAsStateWithLifecycle()
    val unreadApprovalNotificationsCount by teacherApprovalViewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val auditLogs by teacherApprovalViewModel.auditLogs.collectAsStateWithLifecycle()
    val approvalIsBusy by teacherApprovalViewModel.isBusy.collectAsStateWithLifecycle()
    val approvalStatusMessage by teacherApprovalViewModel.statusMessage.collectAsStateWithLifecycle()
    val approvalErrorMessage by teacherApprovalViewModel.errorMessage.collectAsStateWithLifecycle()
    val pendingCredentialsDispatch by teacherApprovalViewModel.pendingCredentialsDispatch.collectAsStateWithLifecycle()
    val allTeacherGrants by advancedAttendanceViewModel.allTeacherGrants.collectAsStateWithLifecycle()
    val ownPermissionGrant by advancedAttendanceViewModel.ownPermissionGrant.collectAsStateWithLifecycle()
    val classTeacherConfirmations by advancedAttendanceViewModel.classTeacherConfirmations.collectAsStateWithLifecycle()
    val modificationAudits by advancedAttendanceViewModel.modificationLogs.collectAsStateWithLifecycle()
    val deliveryLogs by advancedAttendanceViewModel.deliveryLogs.collectAsStateWithLifecycle()
    val notificationTemplateConfig by advancedAttendanceViewModel.templateConfig.collectAsStateWithLifecycle()
    val advIsBusy by advancedAttendanceViewModel.isBusy.collectAsStateWithLifecycle()
    val advStatusBanner by advancedAttendanceViewModel.statusBanner.collectAsStateWithLifecycle()
    val advErrorMessage by advancedAttendanceViewModel.errorMessage.collectAsStateWithLifecycle()
    val latestAppRelease by viewModel.latestAppRelease.collectAsStateWithLifecycle()
    val dismissedUpdateVersionCode by viewModel.dismissedUpdateVersionCode.collectAsStateWithLifecycle()

    val settings = (settingsState as? UiState.Success)?.data
        ?: SchoolSettings(ownerId = centralSchoolOwnerId.orEmpty())
    LaunchedEffect(centralSchoolOwnerId, currentUserId, isActualPrincipal) {
        val approvedOwner = centralSchoolOwnerId.orEmpty()
        attendanceViewModel.setCentralSchoolOwnerId(centralSchoolOwnerId)
        teacherApprovalViewModel.bindSession(centralSchoolOwnerId, isActualPrincipal)
        if (approvedOwner.isNotBlank()) {
            academicViewModel.bindWorkspaceOwner(approvedOwner)
            communicationViewModel.bindWorkspaceOwner(approvedOwner)
            advancedAttendanceViewModel.bindSession(
                ownerId = approvedOwner,
                currentUid = currentUserId,
                isAdminOrPrincipal = isActualPrincipal
            )
        }
    }
    LaunchedEffect(ownRegistration?.accountStatus, isActualPrincipal) {
        val regStatus = ownRegistration?.statusEnum
        if (regStatus != null && workspaceAccessState !is WorkspaceAccessState.Loading) {
            val needsRefresh = when (workspaceAccessState) {
                is WorkspaceAccessState.NeedsSelfRegistration -> true
                is WorkspaceAccessState.PendingApproval -> regStatus != AccountStatus.PENDING_APPROVAL
                is WorkspaceAccessState.Rejected -> regStatus != AccountStatus.REJECTED
                is WorkspaceAccessState.Inactive -> regStatus != AccountStatus.INACTIVE
                is WorkspaceAccessState.Approved -> !isActualPrincipal && regStatus != AccountStatus.APPROVED
                WorkspaceAccessState.Loading -> false
            }
            if (needsRefresh) {
                viewModel.refreshWorkspaceAccess()
            }
        }
    }
    val staffProfile = (staffProfileState as? UiState.Success)?.data
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val attendanceRecords = (attendanceState as? UiState.Success)?.data.orEmpty()
    val transportAttendanceRecords = (transportAttendanceState as? UiState.Success)?.data.orEmpty()
    val busLiveLocations = (busLiveLocationsState as? UiState.Success)?.data.orEmpty()
    val allDocuments = accessibleDocuments
    val locationCheckIns = (locationCheckInsState as? UiState.Success)?.data.orEmpty()

    val currentTeacherIdentity = remember(activeRegisteredSession, staffProfile, ownRegistration, currentUserId) {
        val authEmail = Firebase.auth.currentUser?.email.orEmpty()
        TeacherIdentitySnapshot(
            uniqueUserId = activeRegisteredSession?.userId?.takeIf { it.isNotBlank() }
                ?: staffProfile?.resolvedUniqueId.orEmpty(),
            authUid = activeRegisteredSession?.linkedAuthUid?.takeIf { it.isNotBlank() }
                ?: if (activeRegisteredSession == null) currentUserId else "",
            email = activeRegisteredSession?.email?.takeIf { it.isNotBlank() }
                ?: staffProfile?.email?.takeIf { it.isNotBlank() }
                ?: authEmail,
            fallbackAssignedClass = activeRegisteredSession?.assignedClass?.takeIf { it.isNotBlank() }
                ?: staffProfile?.assignedClass?.takeIf { it.isNotBlank() }
                ?: ownRegistration?.classTeacherClass.orEmpty(),
            fallbackAssignedSection = activeRegisteredSession?.assignedSection?.takeIf { it.isNotBlank() }
                ?: staffProfile?.assignedSection?.takeIf { it.isNotBlank() }
                ?: ownRegistration?.classTeacherSection.orEmpty(),
            approvedAssignedClasses = staffProfile?.assignedClasses.orEmpty()
                .ifEmpty { TeacherClassIdMapper.fromClassIds(staffProfile?.classIds.orEmpty()) }
                .ifEmpty { ownRegistration?.assignedClasses.orEmpty() }
                .ifEmpty { TeacherClassIdMapper.fromClassIds(ownRegistration?.classIds.orEmpty()) },
            approvedAssignedSections = staffProfile?.assignedSections.orEmpty()
                .ifEmpty { TeacherClassIdMapper.fromSectionIds(staffProfile?.sectionIds.orEmpty()) }
                .ifEmpty { ownRegistration?.assignedSections.orEmpty() }
                .ifEmpty { TeacherClassIdMapper.fromSectionIds(ownRegistration?.sectionIds.orEmpty()) }
        )
    }

    val teacherAccessScope = remember(
        effectiveRole,
        currentTeacherIdentity,
        selectedDateIso,
        classTeacherAssignments,
        attendanceDelegations,
        teacherSubjectMappings,
        ownPermissionGrant
    ) {
        val baseScope = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = effectiveRole,
            identity = currentTeacherIdentity,
            dateIso = selectedDateIso,
            assignments = classTeacherAssignments,
            delegations = attendanceDelegations
        )
        if (!baseScope.isRestrictedToAssignedClasses) {
            baseScope
        } else {
            val allAccessible = AdvancedAttendanceAndPermissionHelper.collectAllTeacherAccessibleClassSections(
                identity = currentTeacherIdentity,
                dateIso = selectedDateIso,
                assignments = classTeacherAssignments,
                delegations = attendanceDelegations,
                subjectMappings = teacherSubjectMappings,
                permissionGrant = ownPermissionGrant
            )
            baseScope.copy(
                primaryAssignedClasses = (baseScope.primaryAssignedClasses + allAccessible).distinct()
            )
        }
    }

    val scopedStudents = remember(students, teacherAccessScope) {
        teacherAccessScope.filterAccessibleStudents(students)
    }
    val scopedFilteredStudents = remember(filteredStudents, teacherAccessScope) {
        teacherAccessScope.filterAccessibleStudents(filteredStudents)
    }
    val scopedAttendanceRecords = remember(attendanceRecords, teacherAccessScope) {
        teacherAccessScope.filterAccessibleAttendance(attendanceRecords)
    }
    val assignedGradeForUser = remember(staffProfile, activeRegisteredSession, students, currentTeacherIdentity.email, teacherAccessScope) {
        TimetableScheduleHelper.resolveAssignedGradeForUser(
            staffProfile = staffProfile,
            registeredUser = activeRegisteredSession,
            students = students,
            userEmail = currentTeacherIdentity.email,
            fallbackPrimaryClass = teacherAccessScope.primaryAssignedClasses.firstOrNull()
        )
    }
    val assignedSubjectsForTeacher = remember(staffProfile, ownRegistration, teacherSubjectMappings, timetableEntries, currentTeacherIdentity) {
        TimetableScheduleHelper.resolveAssignedSubjectsForTeacher(
            staffProfile = staffProfile,
            ownRegistration = ownRegistration,
            mappings = teacherSubjectMappings,
            timetableEntries = timetableEntries,
            identity = currentTeacherIdentity
        )
    }
    val timetableTeacherDisplayName = remember(activeRegisteredSession, staffProfile) {
        activeRegisteredSession?.fullName?.takeIf { it.isNotBlank() }
            ?: staffProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: Firebase.auth.currentUser?.displayName.orEmpty()
    }
    val todayTimetableSnapshot = remember(
        timetableEntries,
        effectiveRole,
        assignedGradeForUser,
        assignedSubjectsForTeacher,
        currentTeacherIdentity,
        timetableTeacherDisplayName,
        teacherAccessScope
    ) {
        val (todayDay, isSunday) = TimetableScheduleHelper.resolveTodaySchoolDay()
        val perspective = when (effectiveRole) {
            StaffRole.TEACHER, StaffRole.STUDENT, StaffRole.PARENT -> TimetableViewPerspective.MY_SCHEDULE
            else -> TimetableViewPerspective.BY_GRADE
        }
        val filtered = TimetableScheduleHelper.filterEntriesForPerspective(
            entries = timetableEntries,
            perspective = perspective,
            effectiveRole = effectiveRole,
            selectedClass = assignedGradeForUser?.normalizedClass.orEmpty(),
            selectedSection = assignedGradeForUser?.normalizedSection.orEmpty(),
            selectedSubject = assignedSubjectsForTeacher.firstOrNull().orEmpty(),
            teacherIdentity = currentTeacherIdentity,
            teacherDisplayName = timetableTeacherDisplayName,
            teacherAssignedSubjects = assignedSubjectsForTeacher,
            teacherAccessScope = teacherAccessScope,
            assignedGradeForUser = assignedGradeForUser
        )
        TimetableScheduleHelper.buildDailySchedule(
            filteredWeekEntries = filtered,
            selectedDay = todayDay,
            isToday = true,
            isSundayHoliday = isSunday,
            includeEmptyGradePeriods = false
        )
    }
    val scopedOverallSummary = remember(
        teacherAccessScope,
        overallSummary,
        selectedDateIso,
        scopedStudents,
        scopedAttendanceRecords,
        transportAttendanceRecords
    ) {
        if (!teacherAccessScope.isRestrictedToAssignedClasses) {
            overallSummary
        } else {
            ClassAccessAndTimetableHelper.buildMergedOverallAttendanceSummary(
                dateIso = selectedDateIso,
                students = scopedStudents,
                classRecordsForDate = scopedAttendanceRecords.filter { it.dateIso == selectedDateIso },
                transportRecordsForDate = transportAttendanceRecords.filter { it.dateIso == selectedDateIso }
            )
        }
    }
    val combinedStaffDirectory = remember(schoolStaffProfiles, registeredUsers) {
        val existingUniqueIds = schoolStaffProfiles.map { it.resolvedUniqueId.uppercase() }.toSet()
        val syntheticRegistered = registeredUsers
            .filter { it.active && it.userId.uppercase() !in existingUniqueIds }
            .map { reg ->
                StaffProfile(
                    id = reg.linkedAuthUid.ifBlank { reg.userId },
                    userId = reg.linkedAuthUid,
                    ownerId = reg.ownerId,
                    staffUniqueId = reg.userId,
                    displayName = reg.fullName,
                    email = reg.email,
                    role = reg.role,
                    designation = reg.designation,
                    assignedClass = reg.assignedClass,
                    assignedSection = reg.assignedSection,
                    mobileNumber = reg.mobileNumber
                )
            }
        (schoolStaffProfiles + syntheticRegistered).sortedBy { it.displayName.lowercase() }
    }

    var currentTab by remember {
        mutableStateOf(
            when (requestedPortal) {
                LoginPortalChoice.ADMIN_PRINCIPAL -> MainTab.DASHBOARD
                LoginPortalChoice.TEACHER -> MainTab.DASHBOARD
                LoginPortalChoice.STUDENT_PARENT -> MainTab.ATTENDANCE
                LoginPortalChoice.TRANSPORT_CREW -> MainTab.TRANSPORT
            }
        )
    }
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }
    var targetAttendanceClass by remember { mutableStateOf<String?>(null) }
    var targetAttendanceSection by remember { mutableStateOf<String?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showCredentialSwitchDialog by remember { mutableStateOf(false) }
    var showFontSizeDialog by remember { mutableStateOf(false) }
    var showAppReleaseManagerDialog by remember { mutableStateOf(false) }
    var showAppPresentationDialog by remember { mutableStateOf(false) }
    var reRegisterOverride by remember { mutableStateOf(false) }
    var whatsAppGroupDialogState by remember { mutableStateOf<WhatsAppGroupDialogState?>(null) }
    var attendancePrintDialogRequest by remember { mutableStateOf<AttendancePrintDialogRequest?>(null) }
    var monthlyPdfDialogRequest by remember { mutableStateOf<MonthlyAttendancePdfDialogRequest?>(null) }
    var requestedNotificationPerm by remember { mutableStateOf(false) }
    var seenAnnouncementIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var announcementsBaselineReady by remember { mutableStateOf(false) }
    var incomingEmergencyAlert by remember { mutableStateOf<SchoolAnnouncement?>(null) }
    var pendingNotificationAlert by remember { mutableStateOf<SchoolAnnouncement?>(null) }

    val roleScopedAnnouncements = remember(schoolAnnouncements, effectiveRole) {
        CommunicationBroadcastHelper.filterAndSortAnnouncementsForRole(
            announcements = schoolAnnouncements,
            role = effectiveRole,
            includeInactiveForAdmin = false
        )
    }
    val activeEmergencyAlertExists = remember(roleScopedAnnouncements) {
        roleScopedAnnouncements.any { it.active && it.priorityEnum == AnnouncementPriority.EMERGENCY }
    }

    // Android 13+ POST_NOTIFICATIONS runtime request for Birthdays & Real-Time School Urgent Broadcasts
    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (todaysBirthdays.isNotEmpty()) {
                BirthdayHelper.postBirthdayNotificationIfPermitted(context, todaysBirthdays)
            }
            pendingNotificationAlert?.let { alert ->
                CommunicationBroadcastHelper.postUrgentAlertNotificationIfPermitted(context, alert)
                pendingNotificationAlert = null
            }
        }
    }

    LaunchedEffect(todaysBirthdays) {
        if (todaysBirthdays.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasPerm = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) {
                    BirthdayHelper.postBirthdayNotificationIfPermitted(context, todaysBirthdays)
                } else if (!requestedNotificationPerm) {
                    requestedNotificationPerm = true
                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                BirthdayHelper.postBirthdayNotificationIfPermitted(context, todaysBirthdays)
            }
        }
    }

    // Real-time Firestore listener notification dispatcher for newly broadcast Principal alerts
    LaunchedEffect(roleScopedAnnouncements) {
        val currentIds = roleScopedAnnouncements.map { it.id }.filter { it.isNotBlank() }.toSet()
        if (!announcementsBaselineReady) {
            seenAnnouncementIds = currentIds
            announcementsBaselineReady = true
            return@LaunchedEffect
        }
        val newlyArrived = CommunicationBroadcastHelper.findNewlyArrivedAlerts(
            previousIds = seenAnnouncementIds,
            currentAnnouncements = roleScopedAnnouncements,
            currentUserUid = currentUserId
        )
        seenAnnouncementIds = seenAnnouncementIds + currentIds
        if (newlyArrived.isNotEmpty()) {
            val topNew = newlyArrived.first()
            if (topNew.priorityEnum == AnnouncementPriority.EMERGENCY) {
                incomingEmergencyAlert = topNew
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasPerm = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) {
                    newlyArrived.forEach {
                        CommunicationBroadcastHelper.postUrgentAlertNotificationIfPermitted(context, it)
                    }
                } else if (!requestedNotificationPerm) {
                    requestedNotificationPerm = true
                    pendingNotificationAlert = topNew
                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                newlyArrived.forEach {
                    CommunicationBroadcastHelper.postUrgentAlertNotificationIfPermitted(context, it)
                }
            }
        }
    }

    val visibleTabs = remember(permissions.actingAsPrincipal, permissions.isTransportOnlyUser, effectiveRole, permissions.canViewAttendance, permissions.canExportReports, settings.staffCanViewStudents) {
        when {
            permissions.isTransportOnlyUser -> listOf(
                MainTab.TRANSPORT,
                MainTab.ADMIN
            )
            permissions.actingAsPrincipal -> listOf(
                MainTab.DASHBOARD,
                MainTab.ATTENDANCE,
                MainTab.STUDENTS,
                MainTab.TRANSPORT,
                MainTab.REPORTS,
                MainTab.ADMIN
            )
            effectiveRole == StaffRole.TEACHER -> listOf(
                MainTab.DASHBOARD,
                MainTab.ATTENDANCE,
                MainTab.STUDENTS,
                MainTab.TRANSPORT,
                MainTab.REPORTS,
                MainTab.ADMIN
            )
            effectiveRole == StaffRole.REPORT_VIEWER -> listOf(
                MainTab.REPORTS,
                MainTab.ADMIN
            )
            effectiveRole == StaffRole.COMPUTER_OPERATOR -> listOf(
                MainTab.DASHBOARD,
                MainTab.STUDENTS,
                MainTab.ATTENDANCE,
                MainTab.REPORTS,
                MainTab.ADMIN
            )
            effectiveRole == StaffRole.STAFF -> buildList {
                add(MainTab.DASHBOARD)
                add(MainTab.TIMETABLE)
                if (permissions.canViewAttendance) add(MainTab.ATTENDANCE)
                if (settings.staffCanViewStudents) add(MainTab.STUDENTS)
                if (permissions.canExportReports) add(MainTab.REPORTS)
                add(MainTab.ADMIN)
            }
            else -> buildList {
                add(MainTab.DASHBOARD)
                add(MainTab.TIMETABLE)
                if (permissions.canViewAttendance) add(MainTab.ATTENDANCE)
                add(MainTab.STUDENTS)
                add(MainTab.ADMIN)
            }
        }
    }

    LaunchedEffect(workspaceReady, visibleTabs) {
        if (workspaceReady && currentTab !in visibleTabs) {
            currentTab = visibleTabs.first()
        }
    }

    LaunchedEffect(selectedDateIso) {
        attendanceViewModel.selectDate(selectedDateIso)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }
    LaunchedEffect(attendanceStatusMessage) {
        attendanceStatusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            attendanceViewModel.clearStatusMessage()
        }
    }
    LaunchedEffect(academicStatusMessage) {
        academicStatusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            academicViewModel.clearStatusMessage()
        }
    }
    LaunchedEffect(commStatusMessage) {
        commStatusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            communicationViewModel.clearStatusMessage()
        }
    }
    LaunchedEffect(approvalStatusMessage) {
        approvalStatusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            teacherApprovalViewModel.clearMessages()
        }
    }
    LaunchedEffect(approvalErrorMessage) {
        approvalErrorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            teacherApprovalViewModel.clearMessages()
        }
    }
    LaunchedEffect(advStatusBanner) {
        advStatusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            advancedAttendanceViewModel.clearMessages()
        }
    }
    LaunchedEffect(advErrorMessage) {
        advErrorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            advancedAttendanceViewModel.clearMessages()
        }
    }

    // Storage Access Framework (SAF) CreateDocument for saving PDF / Excel / CSV cleanly with zero storage permissions
    var pendingSaveArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }
    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { viewModel.showMessage("PDF फ़ाइल सफलतापूर्वक सेव की गई।") }
                .onFailure { viewModel.showMessage("फ़ाइल सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }
    val saveExcelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { viewModel.showMessage("Excel (.xlsx) फ़ाइल सफलतापूर्वक सेव की गई।") }
                .onFailure { viewModel.showMessage("फ़ाइल सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }
    val saveCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { viewModel.showMessage("CSV फ़ाइल सफलतापूर्वक सेव की गई।") }
                .onFailure { viewModel.showMessage("फ़ाइल सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }
    val saveHtmlLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { viewModel.showMessage("प्रिंटेबल HTML फ़ाइल सफलतापूर्वक सेव की गई।") }
                .onFailure { viewModel.showMessage("HTML फ़ाइल सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }
    val savePptxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AppPresentationPptxGenerator.MIME_PPTX)
    ) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { viewModel.showMessage("PowerPoint (.pptx) प्रस्तुति सफलतापूर्वक सेव की गई।") }
                .onFailure { viewModel.showMessage("PPTX फ़ाइल सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }

    fun handleAttendancePdfExport(saveToDevice: Boolean) {
        ExportManager.generateAttendanceReportPdf(
            context = context,
            schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            summary = overallSummary
        ).onSuccess { artifact ->
            if (saveToDevice) {
                pendingSaveArtifact = artifact
                savePdfLauncher.launch(artifact.displayName)
            } else {
                ExportManager.openPdfPreview(context, artifact)
                viewModel.showMessage("उपस्थिति PDF रिपोर्ट तैयार है: ${artifact.displayName}")
            }
        }.onFailure { err ->
            viewModel.showMessage("PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
        }
    }

    fun openMonthlyPdfDialog(
        year: Int? = null,
        monthZeroBased: Int? = null,
        className: String? = null,
        section: String? = null
    ) {
        if (!permissions.canExportReports) {
            viewModel.showMessage("प्रिंसिपल द्वारा रिपोर्ट डाउनलोड/एक्सपोर्ट बंद किया गया है।")
            return
        }
        val (defaultYear, defaultMonth) = MonthlyAttendanceChartHelper.parseYearMonthFromIso(selectedDateIso)
        monthlyPdfDialogRequest = MonthlyAttendancePdfDialogRequest(
            year = year ?: defaultYear,
            monthZeroBased = monthZeroBased ?: defaultMonth,
            className = className,
            section = section
        )
    }

    fun handleMonthlyAttendancePdfAction(
        report: MonthlyPdfReportData,
        action: MonthlyPdfExportAction
    ) {
        MonthlyAttendancePdfHelper.generateMonthlyAttendancePdf(context, report)
            .onSuccess { artifact ->
                monthlyPdfDialogRequest = null
                when (action) {
                    MonthlyPdfExportAction.DOWNLOAD_TO_DEVICE -> {
                        pendingSaveArtifact = artifact
                        savePdfLauncher.launch(artifact.displayName)
                    }
                    MonthlyPdfExportAction.SHARE -> {
                        ExportManager.shareExportedFile(context, artifact)
                        viewModel.showMessage("मासिक उपस्थिति PDF तैयार है: ${artifact.displayName}")
                    }
                    MonthlyPdfExportAction.PREVIEW -> {
                        ExportManager.openPdfPreview(context, artifact)
                        viewModel.showMessage("मासिक उपस्थिति PDF प्रीव्यू खुल रहा है: ${artifact.displayName}")
                    }
                }
            }
            .onFailure { err ->
                viewModel.showMessage("मासिक PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
            }
    }

    fun handlePrintableAttendanceAction(
        report: PrintableAttendanceReportData,
        action: PrintableOutputAction
    ) {
        when (action) {
            PrintableOutputAction.PRINT_DIRECT -> {
                AttendancePrintManager.generatePrintableAttendancePdf(context, report)
                    .onSuccess { artifact ->
                        AttendancePrintManager.printPdfArtifact(context, artifact, report.fileSlug)
                            .onSuccess {
                                attendancePrintDialogRequest = null
                                viewModel.showMessage("प्रिंट डायलॉग खुल गया: ${artifact.displayName}")
                            }
                            .onFailure { err ->
                                viewModel.showMessage("प्रिंट त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                            }
                    }
                    .onFailure { err ->
                        viewModel.showMessage("प्रिंट PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                    }
            }
            PrintableOutputAction.PDF_PREVIEW_SHARE -> {
                AttendancePrintManager.generatePrintableAttendancePdf(context, report)
                    .onSuccess { artifact ->
                        attendancePrintDialogRequest = null
                        ExportManager.openPdfPreview(context, artifact)
                        viewModel.showMessage("प्रिंटेबल PDF तैयार है: ${artifact.displayName}")
                    }
                    .onFailure { err ->
                        viewModel.showMessage("PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                    }
            }
            PrintableOutputAction.SAVE_PDF -> {
                AttendancePrintManager.generatePrintableAttendancePdf(context, report)
                    .onSuccess { artifact ->
                        attendancePrintDialogRequest = null
                        pendingSaveArtifact = artifact
                        savePdfLauncher.launch(artifact.displayName)
                    }
                    .onFailure { err ->
                        viewModel.showMessage("PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                    }
            }
            PrintableOutputAction.HTML_PRINT_SHEET -> {
                AttendancePrintManager.generatePrintableAttendanceHtml(context, report)
                    .onSuccess { artifact ->
                        attendancePrintDialogRequest = null
                        ExportManager.shareExportedFile(context, artifact)
                        viewModel.showMessage("प्रिंटेबल HTML शीट तैयार है: ${artifact.displayName}")
                    }
                    .onFailure { err ->
                        viewModel.showMessage("HTML बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                    }
            }
            PrintableOutputAction.SAVE_HTML -> {
                AttendancePrintManager.generatePrintableAttendanceHtml(context, report)
                    .onSuccess { artifact ->
                        attendancePrintDialogRequest = null
                        pendingSaveArtifact = artifact
                        saveHtmlLauncher.launch(artifact.displayName)
                    }
                    .onFailure { err ->
                        viewModel.showMessage("HTML बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                    }
            }
            PrintableOutputAction.CSV_EXPORT -> {
                AttendancePrintManager.generatePrintableAttendanceCsv(context, report)
                    .onSuccess { artifact ->
                        attendancePrintDialogRequest = null
                        ExportManager.shareExportedFile(context, artifact)
                        viewModel.showMessage("उपस्थिति CSV तैयार है: ${artifact.displayName}")
                    }
                    .onFailure { err ->
                        viewModel.showMessage("CSV बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                    }
            }
            PrintableOutputAction.SAVE_CSV -> {
                AttendancePrintManager.generatePrintableAttendanceCsv(context, report)
                    .onSuccess { artifact ->
                        attendancePrintDialogRequest = null
                        pendingSaveArtifact = artifact
                        saveCsvLauncher.launch(artifact.displayName)
                    }
                    .onFailure { err ->
                        viewModel.showMessage("CSV बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                    }
            }
        }
    }

    fun handleStudentsExport(
        format: ExportFormat,
        title: String,
        slug: String,
        list: List<Student>,
        saveToDevice: Boolean
    ) {
        val result = when (format) {
            ExportFormat.PDF -> ExportManager.generateStudentsPdf(
                context = context,
                schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                reportTitle = title,
                students = list
            )
            ExportFormat.EXCEL -> ExportManager.generateStudentsExcelXlsx(
                context = context,
                reportSlug = slug,
                sheetTitle = title,
                students = list
            )
            ExportFormat.CSV -> ExportManager.generateStudentsCsv(
                context = context,
                reportSlug = slug,
                students = list
            )
        }
        result.onSuccess { artifact ->
            if (saveToDevice) {
                pendingSaveArtifact = artifact
                when (format) {
                    ExportFormat.PDF -> savePdfLauncher.launch(artifact.displayName)
                    ExportFormat.EXCEL -> saveExcelLauncher.launch(artifact.displayName)
                    ExportFormat.CSV -> saveCsvLauncher.launch(artifact.displayName)
                }
            } else {
                if (format == ExportFormat.PDF) {
                    ExportManager.openPdfPreview(context, artifact)
                } else {
                    ExportManager.shareExportedFile(context, artifact)
                }
                viewModel.showMessage("${format.label} रिपोर्ट तैयार है: ${artifact.displayName}")
            }
        }.onFailure { err ->
            viewModel.showMessage("एक्सपोर्ट त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
        }
    }

    fun handleBusRouteExport(
        route: BusRoute,
        assignedStudents: List<Student>,
        morningRecord: TransportAttendanceRecord?,
        afternoonRecord: TransportAttendanceRecord?,
        isPdf: Boolean
    ) {
        val result = if (isPdf) {
            ExportManager.generateBusRouteReportPdf(
                context = context,
                schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                route = route,
                students = assignedStudents,
                dateIso = selectedDateIso,
                morningRecord = morningRecord,
                afternoonRecord = afternoonRecord
            )
        } else {
            ExportManager.generateBusRouteReportCsv(
                context = context,
                schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                route = route,
                students = assignedStudents,
                dateIso = selectedDateIso,
                morningRecord = morningRecord,
                afternoonRecord = afternoonRecord
            )
        }
        result.onSuccess { artifact ->
            if (isPdf) {
                ExportManager.openPdfPreview(context, artifact)
            } else {
                ExportManager.shareExportedFile(context, artifact)
            }
            viewModel.showMessage("रूट '${route.routeNo}' रिपोर्ट तैयार है: ${artifact.displayName}")
        }.onFailure { err ->
            viewModel.showMessage("रूट रिपोर्ट त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
        }
    }

    val authUser = Firebase.auth.currentUser
    val performSignOut: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = onSignedOut
        )
    }

    // STRICT SERVER-BACKED ACCESS GATE:
    // Newly registered, pending, rejected, or inactive teachers can NEVER see the Principal Dashboard,
    // student lists, attendance records, or any confidential school data until approved by Principal/Admin.
    when (val access = workspaceAccessState) {
        WorkspaceAccessState.Loading -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = SCHOOL_FULL_NAME_HI,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "विद्यालय डेटाबेस एवं खाता स्थिति की जाँच हो रही है...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return
        }

        is WorkspaceAccessState.NeedsSelfRegistration -> {
            TeacherSelfRegistrationScreen(
                centralSchoolOwnerId = access.centralSchoolOwnerId,
                schoolName = access.schoolName,
                schoolNameEn = access.schoolNameEn,
                signedInEmail = authUser?.email.orEmpty(),
                signedInDisplayName = authUser?.displayName.orEmpty(),
                isBusy = approvalIsBusy || isBusy,
                errorMessage = approvalErrorMessage,
                onSubmitRegistration = { fullName, email, mobile, password, designation, employeeId, requestedRole, subject, reqClass, reqSection, reqClasses, reqSections, reqSubjects, reqSession, isClassTeacher, ctClass, ctSection, onResult ->
                    teacherApprovalViewModel.submitSelfRegistration(
                        centralOwnerId = access.centralSchoolOwnerId,
                        fullName = fullName,
                        email = email,
                        mobileNumber = mobile,
                        password = password,
                        designation = designation,
                        employeeId = employeeId,
                        requestedRole = requestedRole,
                        requestedSubject = subject,
                        requestedClass = reqClass,
                        requestedSection = reqSection,
                        requestedClasses = reqClasses,
                        requestedSections = reqSections,
                        requestedSubjects = reqSubjects,
                        requestedAcademicSession = reqSession,
                        requestedIsClassTeacher = isClassTeacher,
                        requestedClassTeacherClass = ctClass,
                        requestedClassTeacherSection = ctSection,
                        onSubmitted = { viewModel.refreshWorkspaceAccess() },
                        onResult = onResult
                    )
                },
                onRefreshStatus = { viewModel.refreshWorkspaceAccess() },
                onSignOut = performSignOut
            )
            return
        }

        is WorkspaceAccessState.PendingApproval -> {
            reRegisterOverride = false
            AccountStatusGateScreen(
                status = AccountStatus.PENDING_APPROVAL,
                registration = ownRegistration ?: access.registration,
                schoolName = access.schoolName,
                isBusy = isBusy,
                onRefreshStatus = { viewModel.refreshWorkspaceAccess() },
                onSignOut = performSignOut
            )
            return
        }

        is WorkspaceAccessState.Rejected -> {
            val activeReg = ownRegistration ?: access.registration
            val targetOwnerId = activeReg?.ownerId?.ifBlank { centralSchoolOwnerId.orEmpty() }.orEmpty()
            if (reRegisterOverride && targetOwnerId.isNotBlank()) {
                TeacherSelfRegistrationScreen(
                    centralSchoolOwnerId = targetOwnerId,
                    schoolName = access.schoolName,
                    schoolNameEn = "",
                    signedInEmail = authUser?.email.orEmpty(),
                    signedInDisplayName = activeReg?.fullName?.ifBlank { authUser?.displayName.orEmpty() }.orEmpty(),
                    isBusy = approvalIsBusy || isBusy,
                    errorMessage = approvalErrorMessage,
                    onSubmitRegistration = { fullName, email, mobile, password, designation, employeeId, requestedRole, subject, reqClass, reqSection, reqClasses, reqSections, reqSubjects, reqSession, isClassTeacher, ctClass, ctSection, onResult ->
                        teacherApprovalViewModel.submitSelfRegistration(
                            centralOwnerId = targetOwnerId,
                            fullName = fullName,
                            email = email,
                            mobileNumber = mobile,
                            password = password,
                            designation = designation,
                            employeeId = employeeId,
                            requestedRole = requestedRole,
                            requestedSubject = subject,
                            requestedClass = reqClass,
                            requestedSection = reqSection,
                            requestedClasses = reqClasses,
                            requestedSections = reqSections,
                            requestedSubjects = reqSubjects,
                            requestedAcademicSession = reqSession,
                            requestedIsClassTeacher = isClassTeacher,
                            requestedClassTeacherClass = ctClass,
                            requestedClassTeacherSection = ctSection,
                            onSubmitted = {
                                reRegisterOverride = false
                                viewModel.refreshWorkspaceAccess()
                            },
                            onResult = onResult
                        )
                    },
                    onRefreshStatus = {
                        reRegisterOverride = false
                        viewModel.refreshWorkspaceAccess()
                    },
                    onSignOut = performSignOut
                )
            } else {
                AccountStatusGateScreen(
                    status = AccountStatus.REJECTED,
                    registration = activeReg,
                    schoolName = access.schoolName,
                    isBusy = isBusy,
                    onRefreshStatus = { viewModel.refreshWorkspaceAccess() },
                    onReRegister = if (targetOwnerId.isNotBlank()) {
                        { reRegisterOverride = true }
                    } else null,
                    onSignOut = performSignOut
                )
            }
            return
        }

        is WorkspaceAccessState.Inactive -> {
            val activeReg = ownRegistration ?: access.registration
            val targetOwnerId = activeReg?.ownerId?.ifBlank { centralSchoolOwnerId.orEmpty() }.orEmpty()
            if (reRegisterOverride && targetOwnerId.isNotBlank()) {
                TeacherSelfRegistrationScreen(
                    centralSchoolOwnerId = targetOwnerId,
                    schoolName = access.schoolName,
                    schoolNameEn = "",
                    signedInEmail = authUser?.email.orEmpty(),
                    signedInDisplayName = activeReg?.fullName?.ifBlank { authUser?.displayName.orEmpty() }.orEmpty(),
                    isBusy = approvalIsBusy || isBusy,
                    errorMessage = approvalErrorMessage,
                    onSubmitRegistration = { fullName, email, mobile, password, designation, employeeId, requestedRole, subject, reqClass, reqSection, reqClasses, reqSections, reqSubjects, reqSession, isClassTeacher, ctClass, ctSection, onResult ->
                        teacherApprovalViewModel.submitSelfRegistration(
                            centralOwnerId = targetOwnerId,
                            fullName = fullName,
                            email = email,
                            mobileNumber = mobile,
                            password = password,
                            designation = designation,
                            employeeId = employeeId,
                            requestedRole = requestedRole,
                            requestedSubject = subject,
                            requestedClass = reqClass,
                            requestedSection = reqSection,
                            requestedClasses = reqClasses,
                            requestedSections = reqSections,
                            requestedSubjects = reqSubjects,
                            requestedAcademicSession = reqSession,
                            requestedIsClassTeacher = isClassTeacher,
                            requestedClassTeacherClass = ctClass,
                            requestedClassTeacherSection = ctSection,
                            onSubmitted = {
                                reRegisterOverride = false
                                viewModel.refreshWorkspaceAccess()
                            },
                            onResult = onResult
                        )
                    },
                    onRefreshStatus = {
                        reRegisterOverride = false
                        viewModel.refreshWorkspaceAccess()
                    },
                    onSignOut = performSignOut
                )
            } else {
                AccountStatusGateScreen(
                    status = AccountStatus.INACTIVE,
                    registration = activeReg,
                    schoolName = access.schoolName,
                    isBusy = isBusy,
                    onRefreshStatus = { viewModel.refreshWorkspaceAccess() },
                    onReRegister = if (targetOwnerId.isNotBlank()) {
                        { reRegisterOverride = true }
                    } else null,
                    onSignOut = performSignOut
                )
            }
            return
        }

        is WorkspaceAccessState.Approved -> {
            if (!workspaceReady) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = SCHOOL_FULL_NAME_HI,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "विद्यालय डेटाबेस लोड हो रहा है...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                return
            }
        }
    }
    val sessionDisplayName = activeRegisteredSession?.let { "${it.fullName} (${it.userId})" }
        ?: staffProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: authUser?.displayName?.takeIf { it.isNotBlank() }
        ?: authUser?.email?.substringBefore("@")
        ?: "विद्यालय सदस्य"
    val sessionEmail = activeRegisteredSession?.email?.takeIf { it.isNotBlank() }
        ?: staffProfile?.email?.takeIf { it.isNotBlank() }
        ?: authUser?.email.orEmpty()
    val liveSchoolContext = remember(
        settings.schoolName,
        students.size,
        overallSummary.totalPresent,
        overallSummary.totalAbsent,
        effectiveRole,
        todaysBirthdays.size
    ) {
        "विद्यालय: ${settings.schoolName}, कुल विद्यार्थी: ${students.size}, " +
            "आज उपस्थित: ${overallSummary.totalPresent}, अनुपस्थित: ${overallSummary.totalAbsent}, " +
            "आज जन्मदिन: ${todaysBirthdays.size}, उपयोगकर्ता भूमिका: ${effectiveRole.hindiLabel}"
    }

    // Dedicated restricted portal for Bus Drivers & Bus Conductors (zero exposure to school admin/teacher data)
    if (permissions.isTransportOnlyUser && !isActualPrincipal) {
        BusCrewDashboardScreen(
            staffProfile = staffProfile,
            effectiveRole = effectiveRole,
            allRoutes = accessibleBusRoutes,
            allStudents = students,
            transportRecords = transportAttendanceRecords,
            notifications = allRelevantNotifications,
            isBusy = isBusy || advIsBusy,
            statusBanner = advStatusBanner,
            errorMessage = advErrorMessage,
            onSubmitBusAttendance = { date, route, trip, entries, times, remarks, routeStudents, lockNow ->
                advancedAttendanceViewModel.submitAndLockBusAttendance(
                    ownerId = settings.ownerId,
                    authorizedUids = settings.authorizedUids,
                    dateIso = date,
                    route = route,
                    tripType = trip,
                    entries = entries,
                    entryTimestamps = times,
                    entryRemarks = remarks,
                    routeStudents = routeStudents,
                    markedByRole = effectiveRole,
                    markedByName = sessionDisplayName,
                    lockImmediately = lockNow
                )
            },
            onSignOut = performSignOut
        )
        return
    }

    // Sub-screens take full screen with explicit BackHandler inside
    when (val screen = subScreen) {
        SubScreen.AiChat -> {
            SchoolAiChatScreen(
                chatViewModel = aiChatViewModel,
                liveSchoolContext = liveSchoolContext,
                onBack = { subScreen = SubScreen.None },
                onShowMessage = { viewModel.showMessage(it) }
            )
            return
        }

        SubScreen.LocationTracker -> {
            LocationTrackerScreen(
                checkIns = locationCheckIns,
                students = students,
                currentDisplayName = sessionDisplayName,
                activeRole = effectiveRole,
                permissions = permissions,
                isBusy = isBusy,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onSaveCheckIn = { name, role, cls, sec, lat, lng, acc, note ->
                    viewModel.recordLocationCheckIn(name, role, cls, sec, lat, lng, acc, note)
                },
                onShowMessage = { viewModel.showMessage(it) }
            )
            return
        }

        SubScreen.RoleAndDocumentAccess -> {
            RoleAndDocumentAccessScreen(
                settings = settings,
                schoolStaffProfiles = schoolStaffProfiles,
                currentUserId = currentUserId,
                isActualPrincipal = isActualPrincipal,
                previewRoleOverride = previewRoleOverride,
                isBusy = isBusy,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onUpdateSettings = { viewModel.updatePermissions(it) },
                onAuthorizeMember = { uid, role -> viewModel.addAuthorizedMember(uid, role) },
                onUpdateMemberRole = { uid, newRole -> viewModel.updateMemberRole(uid, newRole) },
                onRevokeMember = { uid -> viewModel.removeAuthorizedTeacher(uid) },
                onSelectPreviewRole = { role -> viewModel.setPreviewRole(role) }
            )
            return
        }

        SubScreen.AdminBusRoutes -> {
            AdminBusRoutesScreen(
                routes = accessibleBusRoutes,
                students = students,
                staffProfiles = combinedStaffDirectory,
                canManageRoutes = permissions.canManageBusRoutes,
                isBusy = isBusy,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onSaveRoute = { route, onDone -> viewModel.saveBusRoute(route, onDone) },
                onDeleteRoute = { route -> viewModel.deleteBusRoute(route) },
                onShowMessage = { viewModel.showMessage(it) },
                onOpenBusRouteMap = { subScreen = SubScreen.BusRouteMap }
            )
            return
        }

        SubScreen.BusRouteMap -> {
            BusRouteMapScreen(
                routes = accessibleBusRoutes,
                liveLocations = busLiveLocations,
                students = students,
                effectiveRole = effectiveRole,
                canManageRoutes = permissions.canManageBusRoutes,
                canBroadcastLocation = permissions.actingAsPrincipal ||
                    effectiveRole.isTransportCrew ||
                    permissions.canMarkTransportAttendance,
                isBusy = isBusy,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onPublishLiveLocation = { route, lat, lng, speed, bearing, acc, note ->
                    viewModel.publishBusLiveLocation(route, lat, lng, speed, bearing, acc, note)
                },
                onSaveRouteWaypoints = { route, waypoints, onDone ->
                    viewModel.updateBusRouteWaypoints(route, waypoints, onDone)
                },
                onShowMessage = { viewModel.showMessage(it) }
            )
            return
        }

        SubScreen.UserRegistration -> {
            UserRegistrationScreen(
                schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                registeredUsers = registeredUsers,
                isActualPrincipal = isActualPrincipal,
                isBusy = isBusy,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onRegisterUser = { id, name, email, mob, role, desig, cls, sec, bus, pw, onDone ->
                    viewModel.registerNewUser(id, name, email, mob, role, desig, cls, sec, bus, pw, onDone)
                },
                onUpdateUser = { existing, name, email, mob, role, desig, cls, sec, bus, active, onDone ->
                    viewModel.updateRegisteredUserDetails(existing, name, email, mob, role, desig, cls, sec, bus, active, onDone)
                },
                onResetPassword = { target, newPw, onDone ->
                    viewModel.resetRegisteredUserPassword(target, newPw, onDone)
                },
                onDeleteUser = { target -> viewModel.deleteRegisteredUser(target) },
                onShowMessage = { viewModel.showMessage(it) }
            )
            return
        }

        SubScreen.ClassTeacherAndDelegation -> {
            ClassTeacherAndDelegationScreen(
                classes = settings.effectiveClasses,
                sections = settings.effectiveSections,
                staffDirectory = combinedStaffDirectory,
                assignments = classTeacherAssignments,
                delegations = attendanceDelegations,
                todayDateIso = selectedDateIso,
                isPrincipalOrAdmin = permissions.actingAsPrincipal,
                isBusy = isBusy || academicIsBusy,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onAssignClassTeacher = { cls, sec, teacher, onDone ->
                    academicViewModel.assignClassTeacher(
                        ownerId = settings.ownerId,
                        authorizedUids = settings.authorizedUids,
                        isPrincipalOrAdmin = permissions.actingAsPrincipal,
                        className = cls,
                        section = sec,
                        teacherUserId = teacher.resolvedUniqueId,
                        teacherAuthUid = teacher.userId,
                        teacherName = teacher.displayName,
                        teacherEmail = teacher.email,
                        teacherMobile = teacher.mobileNumber,
                        onComplete = onDone
                    )
                },
                onRemoveAssignment = { asgn ->
                    academicViewModel.removeClassTeacherAssignment(permissions.actingAsPrincipal, asgn)
                },
                onGrantDelegation = { cls, sec, start, end, absId, absName, sub, reason, onDone ->
                    academicViewModel.grantSubstituteDelegation(
                        ownerId = settings.ownerId,
                        authorizedUids = settings.authorizedUids,
                        isPrincipalOrAdmin = permissions.actingAsPrincipal,
                        className = cls,
                        section = sec,
                        dateIso = start,
                        endDateIso = end,
                        absentTeacherUserId = absId,
                        absentTeacherName = absName,
                        substituteTeacherUserId = sub.resolvedUniqueId,
                        substituteTeacherAuthUid = sub.userId,
                        substituteTeacherName = sub.displayName,
                        substituteTeacherEmail = sub.email,
                        reason = reason,
                        onComplete = onDone
                    )
                },
                onToggleDelegationActive = { del, active ->
                    academicViewModel.toggleDelegationActive(permissions.actingAsPrincipal, del, active)
                },
                onDeleteDelegation = { del ->
                    academicViewModel.deleteDelegation(permissions.actingAsPrincipal, del)
                }
            )
            return
        }

        SubScreen.TimetableAndSubjectMapping -> {
            TimetableAndSubjectMappingScreen(
                classes = settings.effectiveClasses,
                sections = settings.effectiveSections,
                staffDirectory = combinedStaffDirectory,
                mappings = teacherSubjectMappings,
                timetableEntries = timetableEntries,
                currentTeacherUniqueId = currentTeacherIdentity.uniqueUserId,
                isPrincipalOrAdmin = permissions.actingAsPrincipal,
                isBusy = isBusy || academicIsBusy,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onSaveMapping = { teacher, subj, cls, sec, periods, onDone ->
                    academicViewModel.saveTeacherSubjectMapping(
                        ownerId = settings.ownerId,
                        authorizedUids = settings.authorizedUids,
                        isPrincipalOrAdmin = permissions.actingAsPrincipal,
                        teacherUserId = teacher.resolvedUniqueId,
                        teacherAuthUid = teacher.userId,
                        teacherName = teacher.displayName,
                        teacherEmail = teacher.email,
                        subjectName = subj,
                        className = cls,
                        section = sec,
                        periodsPerWeek = periods,
                        onComplete = onDone
                    )
                },
                onDeleteMapping = { mapping ->
                    academicViewModel.deleteTeacherSubjectMapping(permissions.actingAsPrincipal, mapping)
                },
                onSaveTimetableSlot = { cls, sec, day, period, start, end, subj, tId, tUid, tName, room, onDone ->
                    academicViewModel.saveTimetableSlot(
                        ownerId = settings.ownerId,
                        authorizedUids = settings.authorizedUids,
                        isPrincipalOrAdmin = permissions.actingAsPrincipal,
                        className = cls,
                        section = sec,
                        dayOfWeek = day,
                        periodNumber = period,
                        startTime = start,
                        endTime = end,
                        subjectName = subj,
                        teacherUserId = tId,
                        teacherAuthUid = tUid,
                        teacherName = tName,
                        roomNo = room,
                        onComplete = onDone
                    )
                },
                onDeleteTimetableSlot = { entry ->
                    academicViewModel.deleteTimetableSlot(permissions.actingAsPrincipal, entry)
                }
            )
            return
        }

        is SubScreen.DailyTimetable -> {
            TimetableScreen(
                effectiveRole = effectiveRole,
                userDisplayName = sessionDisplayName,
                classes = settings.effectiveClasses,
                sections = settings.effectiveSections,
                timetableEntries = timetableEntries,
                teacherSubjectMappings = teacherSubjectMappings,
                teacherIdentity = currentTeacherIdentity,
                teacherAccessScope = teacherAccessScope,
                assignedGradeForUser = assignedGradeForUser,
                assignedSubjectsForTeacher = assignedSubjectsForTeacher,
                isPrincipalOrAdmin = permissions.actingAsPrincipal,
                initialClass = screen.initialClass,
                initialSection = screen.initialSection,
                initialSubject = screen.initialSubject,
                onBack = { subScreen = SubScreen.None },
                onOpenAdminTimetableEditor = if (permissions.actingAsPrincipal) {
                    { subScreen = SubScreen.TimetableAndSubjectMapping }
                } else null
            )
            return
        }

        SubScreen.ClassWhatsAppGroups -> {
            val preferredClass = teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedClass
                ?: activeRegisteredSession?.assignedClass?.takeIf { it.isNotBlank() }
                ?: staffProfile?.assignedClass?.takeIf { it.isNotBlank() }
                ?: scopedStudents.firstOrNull()?.className
            val preferredSection = teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedSection
                ?: activeRegisteredSession?.assignedSection?.takeIf { it.isNotBlank() }
                ?: staffProfile?.assignedSection?.takeIf { it.isNotBlank() }
                ?: scopedStudents.firstOrNull()?.section
            ClassWhatsAppGroupsScreen(
                classes = settings.effectiveClasses,
                sections = settings.effectiveSections,
                groups = officialWhatsAppGroups,
                effectiveRole = effectiveRole,
                teacherAccessScope = teacherAccessScope,
                currentUserDisplayName = sessionDisplayName,
                currentTeacherUserId = currentTeacherIdentity.uniqueUserId,
                preferredClass = preferredClass,
                preferredSection = preferredSection,
                isBusy = isBusy || commIsBusy,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onSaveGroupLink = { cls, sec, gName, url, desc, active, existing, onDone ->
                    val canEdit = CommunicationBroadcastHelper.canEditClassWhatsAppGroup(
                        effectiveRole = effectiveRole,
                        teacherScope = teacherAccessScope,
                        className = cls,
                        section = sec
                    )
                    communicationViewModel.saveClassWhatsAppGroup(
                        ownerId = settings.ownerId,
                        authorizedUids = settings.authorizedUids,
                        canEditTargetClass = canEdit,
                        className = cls,
                        section = sec,
                        groupName = gName,
                        inviteUrl = url,
                        description = desc,
                        classTeacherUserId = currentTeacherIdentity.uniqueUserId,
                        classTeacherName = sessionDisplayName,
                        active = active,
                        updatedByName = sessionDisplayName,
                        updatedByRole = if (permissions.actingAsPrincipal) "PRINCIPAL" else "TEACHER",
                        existingGroup = existing,
                        onComplete = onDone
                    )
                },
                onDeleteGroupLink = { group ->
                    val canEdit = CommunicationBroadcastHelper.canEditClassWhatsAppGroup(
                        effectiveRole = effectiveRole,
                        teacherScope = teacherAccessScope,
                        className = group.className,
                        section = group.section
                    )
                    communicationViewModel.deleteClassWhatsAppGroup(canEdit, group)
                },
                onOpenGroupLink = { link ->
                    CommunicationAndLocationHelper.openWhatsAppGroupLink(context, link)
                        .onFailure { viewModel.showMessage(it.localizedMessage ?: "मान्य WhatsApp ग्रुप लिंक उपलब्ध नहीं है।") }
                },
                onShareGroupInvite = { group ->
                    val inviteMsg = "📢 ${settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI }}\n" +
                        "${group.displayClassLabel} — ${group.groupName}\n" +
                        "आधिकारिक WhatsApp ग्रुप से जुड़ने का लिंक:\n${group.inviteUrl}"
                    CommunicationAndLocationHelper.shareTextToWhatsAppGroup(context, inviteMsg)
                        .onFailure { viewModel.showMessage("WhatsApp शेयर विफल।") }
                },
                onShowMessage = { viewModel.showMessage(it) }
            )
            return
        }

        SubScreen.SchoolAnnouncements -> {
            val canPostNoticesHere = permissions.actingAsPrincipal || effectiveRole == StaffRole.TEACHER
            val resolvedAuthorRole = if (permissions.actingAsPrincipal) {
                if (currentStaffRole.isAdminOrPrincipal) currentStaffRole.name else "PRINCIPAL"
            } else {
                "TEACHER"
            }
            SchoolAnnouncementsScreen(
                schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                announcements = schoolAnnouncements,
                effectiveRole = effectiveRole,
                isPrincipalOrAdmin = permissions.actingAsPrincipal,
                isBusy = isBusy || commIsBusy,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onBroadcastAnnouncement = { title, msg, prio, aud, pinned, onDone ->
                    communicationViewModel.broadcastAnnouncement(
                        ownerId = settings.ownerId,
                        authorizedUids = settings.authorizedUids,
                        canPostNotice = canPostNoticesHere,
                        title = title,
                        message = msg,
                        priority = prio,
                        audience = aud,
                        pinned = pinned,
                        senderName = sessionDisplayName,
                        senderRole = resolvedAuthorRole,
                        onComplete = onDone
                    )
                },
                onToggleActive = { ann, active ->
                    val canManage = permissions.actingAsPrincipal ||
                        (effectiveRole == StaffRole.TEACHER && ann.createdByUid == currentUserId)
                    communicationViewModel.toggleAnnouncementActive(canManage, ann, active)
                },
                onTogglePinned = { ann, pinned ->
                    val canManage = permissions.actingAsPrincipal ||
                        (effectiveRole == StaffRole.TEACHER && ann.createdByUid == currentUserId)
                    communicationViewModel.toggleAnnouncementPinned(canManage, ann, pinned)
                },
                onDeleteAnnouncement = { ann ->
                    val canManage = permissions.actingAsPrincipal ||
                        (effectiveRole == StaffRole.TEACHER && ann.createdByUid == currentUserId)
                    communicationViewModel.deleteAnnouncement(canManage, ann)
                },
                onShareToWhatsApp = { text ->
                    CommunicationAndLocationHelper.shareTextToWhatsAppGroup(context, text)
                        .onFailure { viewModel.showMessage("WhatsApp शेयर विफल।") }
                },
                currentUserUid = currentUserId
            )
            return
        }

        SubScreen.TeacherApprovalManagement -> {
            TeacherApprovalModule(
                pendingRegistrationsState = pendingRegistrationsState,
                pendingRegistrations = pendingRegistrations,
                approvedRegistrations = approvedRegistrations,
                rejectedRegistrations = rejectedRegistrations,
                summary = approvalSummary,
                availableClasses = settings.effectiveClasses,
                availableSections = settings.effectiveSections,
                adminNotificationEmails = settings.adminNotificationEmails,
                auditLogs = auditLogs,
                isBusy = approvalIsBusy || isBusy,
                statusMessage = approvalStatusMessage,
                errorMessage = approvalErrorMessage,
                onRetryPendingQuery = { teacherApprovalViewModel.retryPendingQuery() },
                onApproveWithAssignment = { reg, assignment ->
                    teacherApprovalViewModel.approveRegistration(
                        registration = reg,
                        assignment = assignment,
                        approverName = sessionDisplayName,
                        approverRole = currentStaffRole,
                        onDone = { dispatch ->
                            if (dispatch.isNewlyIssuedCredentials && dispatch.recipientEmail.isNotBlank()) {
                                CommunicationAndLocationHelper.openApprovalCredentialsEmail(context, dispatch)
                                    .onFailure { err ->
                                        viewModel.showMessage(
                                            err.localizedMessage ?: "ईमेल ऐप नहीं खुला — नीचे दिए गए बटन से भेजें या कॉपी करें।"
                                        )
                                    }
                            }
                        }
                    )
                },
                onRejectWithReason = { reg, reason ->
                    teacherApprovalViewModel.rejectRegistration(
                        registration = reg,
                        reason = reason,
                        reviewerName = sessionDisplayName,
                        reviewerRole = currentStaffRole
                    )
                },
                onToggleActive = { reg, active ->
                    teacherApprovalViewModel.toggleTeacherActive(
                        registration = reg,
                        active = active,
                        actorName = sessionDisplayName,
                        actorRole = currentStaffRole
                    )
                },
                onDeleteRegistration = { reg ->
                    teacherApprovalViewModel.deleteRegistration(
                        registration = reg,
                        actorName = sessionDisplayName,
                        actorRole = currentStaffRole
                    )
                },
                onSaveNotificationEmails = { rawEmails ->
                    teacherApprovalViewModel.updateAdminNotificationEmails(
                        ownerId = settings.ownerId,
                        rawEmailsText = rawEmails,
                        actorName = sessionDisplayName,
                        actorRole = currentStaffRole
                    )
                },
                onBack = { subScreen = SubScreen.None }
            )
            pendingCredentialsDispatch?.let { dispatch ->
                ApprovalCredentialsEmailDialog(
                    dispatch = dispatch,
                    onSendEmail = {
                        CommunicationAndLocationHelper.openApprovalCredentialsEmail(context, dispatch)
                            .onFailure { err ->
                                viewModel.showMessage(err.localizedMessage ?: "ईमेल ऐप उपलब्ध नहीं है।")
                            }
                    },
                    onCopyCredentials = {
                        val copyText = CommunicationAndLocationHelper.buildApprovalCredentialsEmailBody(dispatch)
                        clipboardManager.setText(AnnotatedString(copyText))
                        viewModel.showMessage("User ID (${dispatch.userId}) व अस्थायी पासवर्ड कॉपी किया गया।")
                    },
                    onShareWhatsApp = if (dispatch.recipientMobile.isNotBlank()) {
                        {
                            val msg = CommunicationAndLocationHelper.buildApprovalCredentialsEmailBody(dispatch)
                            CommunicationAndLocationHelper.openWhatsAppChat(context, dispatch.recipientMobile, msg)
                                .onFailure { viewModel.showMessage("WhatsApp उपलब्ध नहीं है।") }
                        }
                    } else null,
                    onDismiss = { teacherApprovalViewModel.clearPendingCredentialsDispatch() }
                )
            }
            return
        }

        SubScreen.TeacherPermissions -> {
            TeacherPermissionManagementScreen(
                ownerId = settings.ownerId,
                teachers = combinedStaffDirectory,
                existingGrants = allTeacherGrants,
                availableClasses = settings.effectiveClasses,
                availableSections = settings.effectiveSections,
                isBusy = advIsBusy || isBusy,
                statusBanner = advStatusBanner,
                onSaveGrant = { grant ->
                    advancedAttendanceViewModel.saveTeacherPermissionGrant(
                        grant = grant,
                        actorName = sessionDisplayName,
                        actorRole = currentStaffRole
                    )
                },
                onBack = { subScreen = SubScreen.None }
            )
            return
        }

        SubScreen.PrincipalAttendanceControl -> {
            PrincipalAttendanceControlScreen(
                students = students,
                routes = accessibleBusRoutes,
                transportRecords = transportAttendanceRecords,
                confirmations = classTeacherConfirmations,
                modificationAudits = modificationAudits,
                deliveryLogs = deliveryLogs,
                isBusy = advIsBusy || isBusy,
                statusBanner = advStatusBanner,
                onAdminModifyLockedBus = { rec, newEntries, newRemarks, reason ->
                    advancedAttendanceViewModel.adminModifyLockedBusAttendance(
                        existingRecord = rec,
                        newEntries = newEntries,
                        newRemarks = newRemarks,
                        reason = reason,
                        adminName = sessionDisplayName,
                        adminRole = currentStaffRole
                    )
                },
                onOpenDeliveryCenter = { subScreen = SubScreen.NotificationDeliveryCenter },
                onBack = { subScreen = SubScreen.None }
            )
            return
        }

        SubScreen.NotificationDeliveryCenter -> {
            NotificationDeliveryCenterScreen(
                ownerId = settings.ownerId,
                logs = deliveryLogs,
                templateConfig = notificationTemplateConfig,
                isBusy = advIsBusy || isBusy,
                statusBanner = advStatusBanner,
                onRetryLog = { log, newStatus, note ->
                    advancedAttendanceViewModel.retryNotificationDeliveryLog(
                        log = log,
                        newStatus = newStatus,
                        note = note
                    )
                },
                onSaveTemplateConfig = { cfg ->
                    advancedAttendanceViewModel.saveNotificationTemplateConfig(
                        config = cfg,
                        adminName = sessionDisplayName,
                        adminRole = currentStaffRole
                    )
                },
                onBack = { subScreen = SubScreen.None }
            )
            return
        }

        SubScreen.NotificationsCenter -> {
            NotificationsCenterScreen(
                notifications = allRelevantNotifications,
                registrations = allRegistrations,
                currentUserUid = currentUserId,
                isAdminOrPrincipal = permissions.actingAsPrincipal,
                adminNotificationEmails = settings.adminNotificationEmails,
                onMarkRead = { notif -> teacherApprovalViewModel.markNotificationRead(notif) },
                onMarkAllRead = { teacherApprovalViewModel.markAllNotificationsRead() },
                onOpenTeacherApproval = { subScreen = SubScreen.TeacherApprovalManagement },
                onQuickApproveRegistration = { reg ->
                    teacherApprovalViewModel.approveRegistration(
                        registration = reg,
                        assignment = TeacherApprovalAssignment(
                            role = reg.resolvedRequestedRole,
                            assignedClasses = reg.requestedClasses.ifEmpty { listOfNotNull(reg.requestedClass.takeIf { it.isNotBlank() }) },
                            assignedSections = reg.requestedSections.ifEmpty { listOfNotNull(reg.requestedSection.takeIf { it.isNotBlank() }) },
                            assignedSubjects = reg.requestedSubjects.ifEmpty { listOfNotNull(reg.requestedSubject.takeIf { it.isNotBlank() }) },
                            isClassTeacher = reg.requestedIsClassTeacher,
                            classTeacherClass = reg.requestedClassTeacherClass,
                            classTeacherSection = reg.requestedClassTeacherSection,
                            canMarkAttendance = true,
                            canAccessStudents = true
                        ),
                        approverName = sessionDisplayName,
                        approverRole = currentStaffRole,
                        onDone = { dispatch ->
                            if (dispatch.isNewlyIssuedCredentials && dispatch.recipientEmail.isNotBlank()) {
                                CommunicationAndLocationHelper.openApprovalCredentialsEmail(context, dispatch)
                                    .onFailure { err ->
                                        viewModel.showMessage(
                                            err.localizedMessage ?: "ईमेल ऐप नहीं खुला — संवाद बॉक्स से भेजें या कॉपी करें।"
                                        )
                                    }
                            }
                        }
                    )
                },
                onQuickRejectRegistration = { reg ->
                    teacherApprovalViewModel.rejectRegistration(
                        registration = reg,
                        reason = "प्राचार्य/एडमिन द्वारा सूचना केंद्र से अस्वीकृत (Rejected via Notifications)",
                        reviewerName = sessionDisplayName,
                        reviewerRole = currentStaffRole
                    )
                },
                onQuickDeleteRegistration = { reg ->
                    teacherApprovalViewModel.deleteRegistration(
                        registration = reg,
                        actorName = sessionDisplayName,
                        actorRole = currentStaffRole
                    )
                },
                onOpenAnnouncements = { subScreen = SubScreen.SchoolAnnouncements },
                onBack = { subScreen = SubScreen.None }
            )
            pendingCredentialsDispatch?.let { dispatch ->
                ApprovalCredentialsEmailDialog(
                    dispatch = dispatch,
                    onSendEmail = {
                        CommunicationAndLocationHelper.openApprovalCredentialsEmail(context, dispatch)
                            .onFailure { err ->
                                viewModel.showMessage(err.localizedMessage ?: "ईमेल ऐप उपलब्ध नहीं है।")
                            }
                    },
                    onCopyCredentials = {
                        val copyText = CommunicationAndLocationHelper.buildApprovalCredentialsEmailBody(dispatch)
                        clipboardManager.setText(AnnotatedString(copyText))
                        viewModel.showMessage("User ID (${dispatch.userId}) व अस्थायी पासवर्ड कॉपी किया गया।")
                    },
                    onShareWhatsApp = if (dispatch.recipientMobile.isNotBlank()) {
                        {
                            val msg = CommunicationAndLocationHelper.buildApprovalCredentialsEmailBody(dispatch)
                            CommunicationAndLocationHelper.openWhatsAppChat(context, dispatch.recipientMobile, msg)
                                .onFailure { viewModel.showMessage("WhatsApp उपलब्ध नहीं है।") }
                        }
                    } else null,
                    onDismiss = { teacherApprovalViewModel.clearPendingCredentialsDispatch() }
                )
            }
            return
        }

        SubScreen.AddStudent -> {
            AddStudentScreen(
                existingStudents = students,
                permissions = permissions,
                isBusy = isBusy,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onSaveStudent = { newStudent, addAnother, onResetForNext ->
                    viewModel.createStudent(newStudent) { ok ->
                        if (ok) {
                            if (addAnother) {
                                onResetForNext()
                            } else {
                                subScreen = SubScreen.None
                            }
                        }
                    }
                },
                onShowMessage = { viewModel.showMessage(it) }
            )
            return
        }

        SubScreen.BatchImport -> {
            BatchImportScreen(
                permissions = permissions,
                isBusy = isBusy,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onConfirmImport = { importedStudents ->
                    viewModel.importStudentsBatch(importedStudents) { ok, _ ->
                        if (ok) {
                            subScreen = SubScreen.None
                        }
                    }
                },
                onShowMessage = { viewModel.showMessage(it) },
                existingStudents = students
            )
            return
        }

        SubScreen.RecordSingleAttendance -> {
            RecordStudentAttendanceScreen(
                students = scopedStudents,
                attendanceRecords = scopedAttendanceRecords,
                initialDateIso = selectedDateIso,
                permissions = permissions,
                isBusy = isBusy || attendanceIsSaving,
                snackbarHostState = snackbarHostState,
                onBack = { subScreen = SubScreen.None },
                onSaveSingleAttendance = { student, dateIso, status, recordAnother, onResetNext ->
                    attendanceViewModel.saveSingleStudentAttendance(
                        ownerId = settings.ownerId,
                        authorizedUids = settings.authorizedUids,
                        student = student,
                        dateIso = dateIso,
                        status = status,
                        permissions = permissions,
                        markedByNameOverride = sessionDisplayName
                    ) { ok ->
                        if (ok) {
                            viewModel.setSelectedDate(dateIso)
                            if (recordAnother) {
                                onResetNext()
                            } else {
                                subScreen = SubScreen.None
                            }
                        }
                    }
                },
                onShowMessage = { viewModel.showMessage(it) }
            )
            return
        }

        SubScreen.QrAttendanceScanner -> {
            QrAttendanceScannerScreen(
                dateIso = selectedDateIso,
                students = scopedStudents,
                attendanceRecords = scopedAttendanceRecords,
                permissions = permissions,
                resolveClassCapabilities = { cls, sec ->
                    AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
                        role = effectiveRole,
                        identity = currentTeacherIdentity,
                        className = cls,
                        section = sec,
                        dateIso = selectedDateIso,
                        classTeacherAssignments = classTeacherAssignments,
                        delegations = attendanceDelegations,
                        subjectMappings = teacherSubjectMappings,
                        permissionGrant = ownPermissionGrant
                    )
                },
                onMarkStudentAttendance = { student, dateIso, status, onComplete ->
                    attendanceViewModel.saveSingleStudentAttendanceFromQr(
                        ownerId = settings.ownerId,
                        authorizedUids = settings.authorizedUids,
                        student = student,
                        dateIso = dateIso,
                        status = status,
                        permissions = permissions,
                        markedByNameOverride = sessionDisplayName,
                        onResult = { ok, err ->
                            if (ok) {
                                viewModel.setSelectedDate(dateIso)
                            }
                            onComplete(ok, err)
                        }
                    )
                },
                onOpenStudentProfile = { stu ->
                    subScreen = SubScreen.StudentDetail(stu.id)
                },
                onBack = { subScreen = SubScreen.None }
            )
            return
        }

        is SubScreen.StudentDetail -> {
            val student = students.firstOrNull { it.id == screen.studentId }
            if (student == null) {
                subScreen = SubScreen.None
            } else {
                val studentDocs = remember(allDocuments, student.id) {
                    allDocuments.filter { it.studentId == student.id }
                }
                val studentClassCaps = remember(
                    effectiveRole,
                    currentTeacherIdentity,
                    student.className,
                    student.section,
                    selectedDateIso,
                    classTeacherAssignments,
                    attendanceDelegations,
                    teacherSubjectMappings,
                    ownPermissionGrant
                ) {
                    AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
                        role = effectiveRole,
                        identity = currentTeacherIdentity,
                        className = student.className,
                        section = student.section,
                        dateIso = selectedDateIso,
                        classTeacherAssignments = classTeacherAssignments,
                        delegations = attendanceDelegations,
                        subjectMappings = teacherSubjectMappings,
                        permissionGrant = ownPermissionGrant
                    )
                }
                val canEditThisStudent = permissions.actingAsPrincipal ||
                    permissions.canEditAnyStudentField ||
                    studentClassCaps.canEditAnyStudentField
                StudentDetailScreen(
                    student = student,
                    documents = studentDocs,
                    permissions = permissions,
                    isBusy = isBusy,
                    onBack = { subScreen = SubScreen.None },
                    onEdit = { subScreen = SubScreen.StudentForm(student.id) },
                    onDelete = {
                        viewModel.deleteStudent(student) { ok ->
                            if (ok) subScreen = SubScreen.None
                        }
                    },
                    onUploadDocument = { docType, title, fileName, mimeType, sizeBytes, base64 ->
                        viewModel.uploadDocument(
                            student = student,
                            docType = docType.name,
                            title = title,
                            fileName = fileName,
                            mimeType = mimeType,
                            fileSizeBytes = sizeBytes,
                            base64Content = base64
                        )
                    },
                    onDeleteDocument = { doc -> viewModel.deleteDocument(doc) },
                    onShowMessage = { viewModel.showMessage(it) },
                    attendanceRecords = attendanceRecords,
                    schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                    onPrintStudentAttendance = { report ->
                        handlePrintableAttendanceAction(report, PrintableOutputAction.PRINT_DIRECT)
                    },
                    transportRecords = transportAttendanceRecords,
                    busConfirmations = classTeacherConfirmations,
                    modificationAudits = modificationAudits,
                    canEditThisStudent = canEditThisStudent,
                    isSubjectTeacherViewOnly = !permissions.actingAsPrincipal && studentClassCaps.isViewOnlySubjectAccess,
                    onGenerateIdCard = { subScreen = SubScreen.StudentIdCard(student.id) },
                    onViewClassTimetable = {
                        subScreen = SubScreen.DailyTimetable(
                            initialClass = student.className,
                            initialSection = student.section
                        )
                    }
                )
            }
            return
        }

        is SubScreen.StudentForm -> {
            val editingStudent = screen.editingStudentId?.let { id ->
                students.firstOrNull { it.id == id }
            }
            val editingDocs = remember(allDocuments, editingStudent?.id) {
                if (editingStudent != null) allDocuments.filter { it.studentId == editingStudent.id }
                else emptyList()
            }
            StudentFormScreen(
                existingStudent = editingStudent,
                existingDocuments = editingDocs,
                permissions = permissions,
                isBusy = isBusy,
                onBack = {
                    subScreen = if (editingStudent != null) {
                        SubScreen.StudentDetail(editingStudent.id)
                    } else {
                        SubScreen.None
                    }
                },
                onSave = { updated, pendingDocs ->
                    if (editingStudent == null) {
                        viewModel.createStudent(updated, pendingDocs) { ok ->
                            if (ok) subScreen = SubScreen.None
                        }
                    } else {
                        viewModel.updateStudent(editingStudent, updated, pendingDocs) { ok ->
                            if (ok) subScreen = SubScreen.StudentDetail(editingStudent.id)
                        }
                    }
                },
                onShowMessage = { viewModel.showMessage(it) }
            )
            return
        }

        is SubScreen.StudentIdCard -> {
            StudentIdCardScreen(
                students = scopedStudents.ifEmpty { students },
                initialStudentId = screen.studentId,
                schoolNameHi = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                academicSession = settings.academicSession.ifBlank { "2026-27" },
                onBack = { subScreen = SubScreen.None },
                onShowMessage = { viewModel.showMessage(it) }
            )
            return
        }

        SubScreen.None -> Unit
    }

    if (showSignOutDialog) {
        SignOutConfirmationDialog(
            displayName = sessionDisplayName,
            roleLabel = effectiveRole.hindiLabel,
            onDismiss = { showSignOutDialog = false },
            onConfirmSignOut = {
                showSignOutDialog = false
                signOutUser(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = onSignedOut
                )
            }
        )
    }

    if (showCredentialSwitchDialog) {
        UserCredentialLoginDialog(
            isBusy = isBusy,
            onDismiss = { showCredentialSwitchDialog = false },
            onVerifyCredentials = { identifier, password, onResult ->
                viewModel.verifyAndSwitchRegisteredSession(identifier, password, onResult)
            }
        )
    }

    whatsAppGroupDialogState?.let { dialogState ->
        ClassWhatsAppGroupDialog(
            initialClass = dialogState.initialClass,
            initialSection = dialogState.initialSection,
            existingGroups = settings.classWhatsAppGroups,
            canEditGroups = permissions.actingAsPrincipal || permissions.canSendWhatsApp,
            defaultActivityMessage = dialogState.defaultMessage,
            onDismiss = { whatsAppGroupDialogState = null },
            onSaveGroupLink = { classKey, groupUrl ->
                viewModel.saveClassWhatsAppGroup(classKey, groupUrl)
            },
            onOpenGroupLink = { link ->
                CommunicationAndLocationHelper.openWhatsAppGroupLink(context, link)
                    .onFailure { viewModel.showMessage(it.localizedMessage ?: "मान्य WhatsApp ग्रुप लिंक दर्ज करें।") }
            },
            onShareActivityToWhatsApp = { text ->
                CommunicationAndLocationHelper.shareTextToWhatsAppGroup(context, text)
                    .onFailure { viewModel.showMessage(it.localizedMessage ?: "WhatsApp शेयर विफल।") }
            }
        )
    }

    if (showFontSizeDialog) {
        FontSizeQuickDialog(
            currentOption = fontSizeOption,
            onSelectOption = onSelectFontSize,
            onDismiss = { showFontSizeDialog = false }
        )
    }

    if (showAppReleaseManagerDialog && isActualPrincipal) {
        AdminAppReleaseManagerDialog(
            currentPublishedRelease = latestAppRelease,
            isBusy = isBusy,
            onPublish = { code, name, minCode, title, notes, url, force ->
                viewModel.publishAppRelease(
                    latestVersionCode = code,
                    latestVersionName = name,
                    minSupportedVersionCode = minCode,
                    releaseTitle = title,
                    releaseNotes = notes,
                    updateUrl = url,
                    forceUpdate = force
                ) { ok ->
                    if (ok) showAppReleaseManagerDialog = false
                }
            },
            onDismiss = { showAppReleaseManagerDialog = false }
        )
    }

    // Play-Policy-compliant mandatory update dialog when older app falls below minSupportedVersionCode or forceUpdate=true
    val activeMandatoryRelease = latestAppRelease?.takeIf {
        it.isForceUpdateRequired(BuildConfig.VERSION_CODE) && !isActualPrincipal
    }
    if (activeMandatoryRelease != null) {
        MandatoryAppUpdateDialog(
            release = activeMandatoryRelease,
            installedVersionName = BuildConfig.VERSION_NAME,
            onOneTapUpdate = {
                AppUpdateLauncher.openOneTapUpdate(context, activeMandatoryRelease)
                    .onFailure { err ->
                        viewModel.showMessage(err.localizedMessage ?: "अपडेट पेज नहीं खुल सका।")
                    }
            }
        )
    }

    incomingEmergencyAlert?.let { alert ->
        AlertDialog(
            onDismissRequest = { incomingEmergencyAlert = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = "आपातकालीन अलर्ट",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "🚨 ${alert.title}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.error
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = alert.message,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "— ${alert.createdByName.ifBlank { "प्राचार्य" }} (${CommunicationBroadcastHelper.formatBroadcastTime(alert.createdAtMillis)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        incomingEmergencyAlert = null
                        subScreen = SubScreen.SchoolAnnouncements
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("emergency_popup_view_all_button")
                ) {
                    Text("सूचना केंद्र खोलें")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { incomingEmergencyAlert = null },
                    modifier = Modifier.testTag("emergency_popup_acknowledge_button")
                ) {
                    Text("समझ लिया")
                }
            }
        )
    }

    attendancePrintDialogRequest?.let { req ->
        AttendancePrintExportDialog(
            schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            initialDateIso = req.dateIso,
            initialClass = req.className,
            initialSection = req.section,
            initialScope = req.scope,
            students = scopedStudents,
            attendanceRecords = scopedAttendanceRecords,
            onDismiss = { attendancePrintDialogRequest = null },
            onExecuteAction = { report, action ->
                handlePrintableAttendanceAction(report, action)
            }
        )
    }

    monthlyPdfDialogRequest?.let { req ->
        MonthlyAttendancePdfExportDialog(
            schoolNameHi = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            academicSession = settings.academicSession.ifBlank { "2026-27" },
            generatedByName = sessionDisplayName,
            initialYear = req.year,
            initialMonthZeroBased = req.monthZeroBased,
            initialClass = req.className,
            initialSection = req.section,
            students = scopedStudents,
            attendanceRecords = scopedAttendanceRecords,
            onDismiss = { monthlyPdfDialogRequest = null },
            onExportMonthlyPdf = { reportData, action ->
                handleMonthlyAttendancePdfAction(reportData, action)
            }
        )
    }

    if (showAppPresentationDialog) {
        val deckContext = remember(
            settings,
            students.size,
            combinedStaffDirectory.size,
            accessibleBusRoutes.size,
            roleScopedAnnouncements.size,
            timetableEntries.size
        ) {
            PresentationDeckContext(
                schoolNameHi = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                academicSession = settings.academicSession.ifBlank { "2026-27" },
                totalStudents = students.size,
                totalClasses = settings.effectiveClasses.size,
                totalTeachers = combinedStaffDirectory.size.coerceAtLeast(approvalSummary.approvedTeachers),
                totalBusRoutes = accessibleBusRoutes.size,
                activeNoticesCount = roleScopedAnnouncements.count { it.active },
                timetableSlotsCount = timetableEntries.size
            )
        }
        AppPresentationDialog(
            deckContext = deckContext,
            onDismiss = { showAppPresentationDialog = false },
            onExportAction = { action ->
                when (action) {
                    PresentationExportAction.DOWNLOAD_PPTX -> {
                        AppPresentationPptxGenerator.generatePptxFile(context, deckContext)
                            .onSuccess { artifact ->
                                showAppPresentationDialog = false
                                pendingSaveArtifact = artifact
                                savePptxLauncher.launch(artifact.displayName)
                            }
                            .onFailure { err ->
                                viewModel.showMessage("PPTX बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                            }
                    }
                    PresentationExportAction.SHARE_PPTX -> {
                        AppPresentationPptxGenerator.generatePptxFile(context, deckContext)
                            .onSuccess { artifact ->
                                showAppPresentationDialog = false
                                ExportManager.shareExportedFile(context, artifact)
                                viewModel.showMessage("PowerPoint (.pptx) प्रस्तुति तैयार है: ${artifact.displayName}")
                            }
                            .onFailure { err ->
                                viewModel.showMessage("PPTX शेयर करने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                            }
                    }
                    PresentationExportAction.PREVIEW_PDF -> {
                        AppPresentationPptxGenerator.generateSlideDeckPdf(context, deckContext)
                            .onSuccess { artifact ->
                                showAppPresentationDialog = false
                                ExportManager.openPdfPreview(context, artifact)
                                viewModel.showMessage("PDF स्लाइड डेक खुल रहा है: ${artifact.displayName}")
                            }
                            .onFailure { err ->
                                viewModel.showMessage("PDF स्लाइड बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                            }
                    }
                    PresentationExportAction.DOWNLOAD_PDF -> {
                        AppPresentationPptxGenerator.generateSlideDeckPdf(context, deckContext)
                            .onSuccess { artifact ->
                                showAppPresentationDialog = false
                                pendingSaveArtifact = artifact
                                savePdfLauncher.launch(artifact.displayName)
                            }
                            .onFailure { err ->
                                viewModel.showMessage("PDF स्लाइड सेव करने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                            }
                    }
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                RoleSessionHeaderBar(
                    displayName = sessionDisplayName,
                    email = sessionEmail,
                    authoritativeRole = currentStaffRole,
                    actingAsPrincipal = permissions.actingAsPrincipal,
                    isActualPrincipal = isActualPrincipal,
                    previewTeacherMode = previewTeacherMode,
                    roleAccessNotice = roleAccessNotice,
                    activeRole = effectiveRole,
                    onReturnToAdminMode = {
                        viewModel.setPreviewRole(null)
                        currentTab = MainTab.DASHBOARD
                    },
                    onDismissAccessNotice = { viewModel.dismissRoleAccessNotice() },
                    onRequestSignOut = { showSignOutDialog = true },
                    onOpenAiChat = { subScreen = SubScreen.AiChat },
                    onOpenLocationTracker = { subScreen = SubScreen.LocationTracker },
                    onOpenFontSizeDialog = { showFontSizeDialog = true },
                    activeAlertsCount = unreadApprovalNotificationsCount + roleScopedAnnouncements.size,
                    hasEmergencyAlert = activeEmergencyAlertExists || (isActualPrincipal && approvalSummary.pendingApproval > 0),
                    onOpenAnnouncements = { subScreen = SubScreen.NotificationsCenter }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        visibleTabs.forEach { tab ->
                            val tabLabel = if (tab == MainTab.ADMIN && !permissions.actingAsPrincipal) {
                                "प्रोफ़ाइल"
                            } else {
                                tab.label
                            }
                            val tabIcon = if (tab == MainTab.ADMIN && !permissions.actingAsPrincipal) {
                                Icons.Default.ManageAccounts
                            } else {
                                tab.icon
                            }
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tabIcon, contentDescription = tabLabel) },
                                label = {
                                    Text(
                                        text = tabLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail {
                        visibleTabs.forEach { tab ->
                            val tabLabel = if (tab == MainTab.ADMIN && !permissions.actingAsPrincipal) {
                                "प्रोफ़ाइल"
                            } else {
                                tab.label
                            }
                            val tabIcon = if (tab == MainTab.ADMIN && !permissions.actingAsPrincipal) {
                                Icons.Default.ManageAccounts
                            } else {
                                tab.icon
                            }
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tabIcon, contentDescription = tabLabel) },
                                label = { Text(tabLabel) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val effectiveTab = if (currentTab in visibleTabs) currentTab else visibleTabs.first()

                    // Automatic App Version Update Notification Banner with One-Tap Update for all older app versions
                    val bannerRelease = latestAppRelease?.takeIf {
                        it.isUpdateAvailable(BuildConfig.VERSION_CODE) &&
                            dismissedUpdateVersionCode != it.latestVersionCode
                    }
                    if (bannerRelease != null) {
                        AppUpdateNotificationBanner(
                            release = bannerRelease,
                            installedVersionName = BuildConfig.VERSION_NAME,
                            onOneTapUpdate = {
                                AppUpdateLauncher.openOneTapUpdate(context, bannerRelease)
                                    .onFailure { err ->
                                        viewModel.showMessage(err.localizedMessage ?: "अपडेट पेज नहीं खुल सका।")
                                    }
                            },
                            onDismiss = { viewModel.dismissAppUpdateBanner(bannerRelease.latestVersionCode) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    // Real-time Principal Urgent Announcements / Emergency Alerts Banner (visible on ALL user dashboards)
                    if (roleScopedAnnouncements.isNotEmpty() && (effectiveTab == MainTab.DASHBOARD || effectiveTab == visibleTabs.first())) {
                        UrgentSchoolAlertsBanner(
                            announcements = roleScopedAnnouncements,
                            dismissedIds = dismissedAlertBannerIds,
                            isPrincipalOrAdmin = permissions.actingAsPrincipal,
                            onOpenAllAnnouncements = { subScreen = SubScreen.SchoolAnnouncements },
                            onDismissBanner = { id -> communicationViewModel.dismissBanner(id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    // Birthday Notifications Banner (hidden for transport-only Driver/Conductor)
                    if (!permissions.isTransportOnlyUser && birthdayCelebrants.isNotEmpty() && (effectiveTab == MainTab.DASHBOARD || effectiveTab == visibleTabs.first())) {
                        BirthdayCelebrationCard(
                            celebrants = birthdayCelebrants,
                            schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                            onSendDirectWish = { person, wish ->
                                CommunicationAndLocationHelper.openWhatsAppChat(context, person.mobileNumber, wish)
                                    .onFailure { viewModel.showMessage(it.localizedMessage ?: "मान्य मोबाइल नंबर उपलब्ध नहीं है।") }
                            },
                            onShareWishToGroup = { _, wish ->
                                CommunicationAndLocationHelper.shareTextToWhatsAppGroup(context, wish)
                                    .onFailure { viewModel.showMessage("WhatsApp ग्रुप शेयर विफल।") }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (effectiveTab) {
                            MainTab.DASHBOARD -> {
                                if (effectiveRole == StaffRole.TEACHER && !permissions.actingAsPrincipal) {
                                    // Dedicated Bilingual Teacher Dashboard — NEVER shows Principal Dashboard
                                    val teacherSubjects = remember(teacherSubjectMappings, currentTeacherIdentity) {
                                        teacherSubjectMappings.filter { mapping ->
                                            mapping.active && (
                                                (currentTeacherIdentity.uniqueUserId.isNotBlank() &&
                                                    mapping.teacherUserId.equals(currentTeacherIdentity.uniqueUserId, ignoreCase = true)) ||
                                                    (currentTeacherIdentity.authUid.isNotBlank() &&
                                                        mapping.teacherAuthUid == currentTeacherIdentity.authUid) ||
                                                    (currentTeacherIdentity.email.isNotBlank() &&
                                                        mapping.teacherEmail.equals(currentTeacherIdentity.email, ignoreCase = true))
                                            )
                                        }
                                    }
                                    val todayScopedRecords = remember(scopedAttendanceRecords, selectedDateIso) {
                                        scopedAttendanceRecords.filter { it.dateIso == selectedDateIso }
                                    }
                                    TeacherDashboardScreen(
                                        schoolName = settings.schoolName,
                                        academicSession = settings.academicSession,
                                        teacherProfile = staffProfile,
                                        ownRegistration = ownRegistration,
                                        teacherAccessScope = teacherAccessScope,
                                        accessibleStudents = scopedStudents,
                                        todayAttendanceRecords = todayScopedRecords,
                                        subjectMappings = teacherSubjects,
                                        announcements = roleScopedAnnouncements,
                                        notifications = allRelevantNotifications,
                                        unreadNotificationCount = unreadApprovalNotificationsCount,
                                        onOpenProfile = { currentTab = MainTab.ADMIN },
                                        onOpenStudentsList = {
                                            viewModel.clearStudentFilters()
                                            currentTab = MainTab.STUDENTS
                                        },
                                        onOpenStudentSearch = {
                                            currentTab = MainTab.STUDENTS
                                        },
                                        onOpenDailyAttendance = { currentTab = MainTab.ATTENDANCE },
                                        onOpenQrAttendanceScanner = {
                                            subScreen = SubScreen.QrAttendanceScanner
                                        },
                                        onOpenMonthlyAttendancePdfExport = {
                                            val primary = teacherAccessScope.primaryAssignedClasses.firstOrNull()
                                            openMonthlyPdfDialog(
                                                className = primary?.normalizedClass,
                                                section = primary?.normalizedSection
                                            )
                                        },
                                        onOpenReports = { currentTab = MainTab.REPORTS },
                                        onOpenTimetable = { subScreen = SubScreen.DailyTimetable() },
                                        onOpenAnnouncements = { subScreen = SubScreen.SchoolAnnouncements },
                                        onOpenNotifications = { subScreen = SubScreen.NotificationsCenter },
                                        onOpenWhatsAppGroups = { subScreen = SubScreen.ClassWhatsAppGroups },
                                        onChangePassword = { currPw, newPw, onDone ->
                                            teacherApprovalViewModel.changeOwnPassword(currPw, newPw, onDone)
                                        },
                                        onSignOut = { showSignOutDialog = true },
                                        todayTimetableSnapshot = todayTimetableSnapshot
                                    )
                                } else {
                                    DashboardScreen(
                                        schoolName = settings.schoolName,
                                        summary = scopedOverallSummary,
                                        analytics = principalAnalytics,
                                        permissions = permissions,
                                        isActualPrincipal = isActualPrincipal,
                                        previewTeacherMode = previewTeacherMode,
                                        onSelectDate = { viewModel.setSelectedDate(it) },
                                        onPrevDay = { viewModel.shiftSelectedDate(-1) },
                                        onNextDay = { viewModel.shiftSelectedDate(1) },
                                        onTodayClick = { viewModel.setTodayDate() },
                                        onToggleTeacherPreview = { viewModel.toggleTeacherPreview(it) },
                                        onOpenClassAttendance = { cls, sec ->
                                            targetAttendanceClass = cls
                                            targetAttendanceSection = sec
                                            currentTab = MainTab.ATTENDANCE
                                        },
                                        onExportAttendancePdf = { handleAttendancePdfExport(false) },
                                        onAddFirstStudent = { subScreen = SubScreen.AddStudent },
                                        students = scopedStudents,
                                        attendanceRecords = scopedAttendanceRecords,
                                        onOpenStudentsTab = {
                                            if (MainTab.STUDENTS in visibleTabs) currentTab = MainTab.STUDENTS
                                        },
                                        onOpenAttendanceTab = {
                                            if (MainTab.ATTENDANCE in visibleTabs) currentTab = MainTab.ATTENDANCE
                                        },
                                        classWhatsAppGroups = officialWhatsAppGroups,
                                        canManageWhatsAppGroups = permissions.actingAsPrincipal || effectiveRole == StaffRole.TEACHER,
                                        preferredWhatsAppClass = teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedClass
                                            ?: activeRegisteredSession?.assignedClass?.takeIf { it.isNotBlank() }
                                            ?: staffProfile?.assignedClass?.takeIf { it.isNotBlank() }
                                            ?: scopedStudents.firstOrNull()?.className,
                                        preferredWhatsAppSection = teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedSection
                                            ?: activeRegisteredSession?.assignedSection?.takeIf { it.isNotBlank() }
                                            ?: staffProfile?.assignedSection?.takeIf { it.isNotBlank() }
                                            ?: scopedStudents.firstOrNull()?.section,
                                        onJoinWhatsAppGroup = { group ->
                                            CommunicationAndLocationHelper.openWhatsAppGroupLink(context, group.inviteUrl)
                                                .onFailure { viewModel.showMessage(it.localizedMessage ?: "मान्य WhatsApp ग्रुप लिंक उपलब्ध नहीं है।") }
                                        },
                                        onCopyWhatsAppGroupLink = { group ->
                                            clipboardManager.setText(AnnotatedString(group.inviteUrl))
                                            viewModel.showMessage("${group.displayClassLabel} का WhatsApp लिंक कॉपी किया गया।")
                                        },
                                        onOpenWhatsAppGroupsModule = {
                                            subScreen = SubScreen.ClassWhatsAppGroups
                                        },
                                        teacherApprovalSummary = approvalSummary,
                                        pendingTeacherRegistrations = pendingRegistrations,
                                        onOpenTeacherApproval = {
                                            subScreen = SubScreen.TeacherApprovalManagement
                                        },
                                        onOpenStudentIdCards = {
                                            subScreen = SubScreen.StudentIdCard(null)
                                        },
                                        onOpenQrAttendanceScanner = if (permissions.actingAsPrincipal || permissions.canMarkAttendance) {
                                            { subScreen = SubScreen.QrAttendanceScanner }
                                        } else null,
                                        onOpenMonthlyAttendancePdfExport = { y, m ->
                                            openMonthlyPdfDialog(year = y, monthZeroBased = m)
                                        },
                                        todayTimetableSnapshot = todayTimetableSnapshot,
                                        timetableSubtitle = assignedGradeForUser?.let { "कक्षा ${it.displayKey}" } ?: "विद्यालय समय सारिणी",
                                        onOpenTimetable = {
                                            if (MainTab.TIMETABLE in visibleTabs) {
                                                currentTab = MainTab.TIMETABLE
                                            } else {
                                                subScreen = SubScreen.DailyTimetable()
                                            }
                                        },
                                        announcements = roleScopedAnnouncements,
                                        canPostNotices = permissions.actingAsPrincipal || effectiveRole == StaffRole.TEACHER,
                                        onOpenAnnouncements = {
                                            subScreen = SubScreen.SchoolAnnouncements
                                        }
                                    )
                                }
                            }

                            MainTab.TIMETABLE -> TimetableScreen(
                                effectiveRole = effectiveRole,
                                userDisplayName = sessionDisplayName,
                                classes = settings.effectiveClasses,
                                sections = settings.effectiveSections,
                                timetableEntries = timetableEntries,
                                teacherSubjectMappings = teacherSubjectMappings,
                                teacherIdentity = currentTeacherIdentity,
                                teacherAccessScope = teacherAccessScope,
                                assignedGradeForUser = assignedGradeForUser,
                                assignedSubjectsForTeacher = assignedSubjectsForTeacher,
                                isPrincipalOrAdmin = permissions.actingAsPrincipal,
                                onOpenAdminTimetableEditor = if (permissions.actingAsPrincipal) {
                                    { subScreen = SubScreen.TimetableAndSubjectMapping }
                                } else null
                            )

                            MainTab.ATTENDANCE -> {
                                val teacherAssignedClass = teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedClass
                                    ?: activeRegisteredSession?.assignedClass?.takeIf { it.isNotBlank() }
                                    ?: staffProfile?.assignedClass?.takeIf { it.isNotBlank() }
                                val teacherAssignedSection = teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedSection
                                    ?: activeRegisteredSession?.assignedSection?.takeIf { it.isNotBlank() }
                                    ?: staffProfile?.assignedSection?.takeIf { it.isNotBlank() }
                                AttendanceScreen(
                                    dateIso = selectedDateIso,
                                    initialClass = targetAttendanceClass,
                                    initialSection = targetAttendanceSection,
                                    students = scopedStudents,
                                    attendanceRecords = scopedAttendanceRecords,
                                    permissions = permissions,
                                    isBusy = isBusy || attendanceIsSaving || advIsBusy,
                                    onPrevDay = { viewModel.shiftSelectedDate(-1) },
                                    onNextDay = { viewModel.shiftSelectedDate(1) },
                                    onTodayClick = { viewModel.setTodayDate() },
                                    onSaveAttendance = { cls, sec, entries ->
                                        val caps = AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
                                            role = effectiveRole,
                                            identity = currentTeacherIdentity,
                                            className = cls,
                                            section = sec,
                                            dateIso = selectedDateIso,
                                            classTeacherAssignments = classTeacherAssignments,
                                            delegations = attendanceDelegations,
                                            subjectMappings = teacherSubjectMappings,
                                            permissionGrant = ownPermissionGrant
                                        )
                                        if (!permissions.actingAsPrincipal && !caps.canMarkAttendance) {
                                            viewModel.showMessage("सुरक्षा प्रतिबंध: विषय शिक्षकों को केवल देखने की अनुमति है। कक्षा $cls-$sec की उपस्थिति दर्ज करने हेतु कक्षा शिक्षक या प्राचार्य की अनुमति आवश्यक है।")
                                        } else {
                                            attendanceViewModel.saveAttendance(
                                                ownerId = settings.ownerId,
                                                authorizedUids = settings.authorizedUids,
                                                dateIso = selectedDateIso,
                                                className = cls,
                                                section = sec,
                                                entries = entries,
                                                permissions = permissions,
                                                markedByNameOverride = sessionDisplayName
                                            )
                                        }
                                    },
                                    onExportPdf = { handleAttendancePdfExport(false) },
                                    onOpenSingleAttendanceForm = { subScreen = SubScreen.RecordSingleAttendance },
                                    classWhatsAppGroups = settings.classWhatsAppGroups,
                                    onOpenClassWhatsAppGroup = { cls, sec, summaryText ->
                                        whatsAppGroupDialogState = WhatsAppGroupDialogState(cls, sec, summaryText)
                                    },
                                    transportRecords = transportAttendanceRecords,
                                    defaultAssignedClass = teacherAssignedClass,
                                    defaultAssignedSection = teacherAssignedSection,
                                    onAddStudentClick = if (permissions.canAddStudent) {
                                        { subScreen = SubScreen.AddStudent }
                                    } else null,
                                    onOpenPrintableAttendanceExport = { cls, sec ->
                                        attendancePrintDialogRequest = AttendancePrintDialogRequest(
                                            dateIso = selectedDateIso,
                                            className = cls,
                                            section = sec,
                                            scope = AttendancePrintScope.SPECIFIC_CLASS_AND_DATE
                                        )
                                    },
                                    onOpenMonthlyAttendancePdfExport = { cls, sec ->
                                        openMonthlyPdfDialog(
                                            className = cls.takeIf { it.isNotBlank() },
                                            section = sec.takeIf { it.isNotBlank() }
                                        )
                                    },
                                    onOpenStudentProfile = { stu ->
                                        subScreen = SubScreen.StudentDetail(stu.id)
                                    },
                                    teacherAccessScope = teacherAccessScope,
                                    resolveClassCapabilities = { cls, sec ->
                                        AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
                                            role = effectiveRole,
                                            identity = currentTeacherIdentity,
                                            className = cls,
                                            section = sec,
                                            dateIso = selectedDateIso,
                                            classTeacherAssignments = classTeacherAssignments,
                                            delegations = attendanceDelegations,
                                            subjectMappings = teacherSubjectMappings,
                                            permissionGrant = ownPermissionGrant
                                        )
                                    },
                                    onSubmitAndLockAttendance = { cls, sec, entries, lockNow ->
                                        val caps = AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
                                            role = effectiveRole,
                                            identity = currentTeacherIdentity,
                                            className = cls,
                                            section = sec,
                                            dateIso = selectedDateIso,
                                            classTeacherAssignments = classTeacherAssignments,
                                            delegations = attendanceDelegations,
                                            subjectMappings = teacherSubjectMappings,
                                            permissionGrant = ownPermissionGrant
                                        )
                                        if (!permissions.actingAsPrincipal && !caps.canMarkAttendance) {
                                            viewModel.showMessage("सुरक्षा प्रतिबंध: विषय शिक्षकों को केवल देखने की अनुमति है। कक्षा $cls-$sec की उपस्थिति दर्ज नहीं की जा सकती।")
                                        } else {
                                            advancedAttendanceViewModel.submitAndLockClassAttendance(
                                                ownerId = settings.ownerId,
                                                authorizedUids = settings.authorizedUids,
                                                dateIso = selectedDateIso,
                                                className = cls,
                                                section = sec,
                                                entries = entries.mapValues { it.value.name },
                                                markedByRole = effectiveRole,
                                                markedByName = sessionDisplayName,
                                                lockImmediately = lockNow
                                            )
                                        }
                                    },
                                    onAdminModifyLockedAttendance = { record, newEntries, reason ->
                                        advancedAttendanceViewModel.adminModifyLockedClassAttendance(
                                            existingRecord = record,
                                            newEntries = newEntries.mapValues { it.value.name },
                                            reason = reason,
                                            adminName = sessionDisplayName,
                                            adminRole = currentStaffRole
                                        )
                                    },
                                    classTeacherConfirmations = classTeacherConfirmations,
                                    onConfirmBusAttendanceReviewed = { cls, sec, evCode, discrepancies, remarks ->
                                        advancedAttendanceViewModel.confirmBusAttendanceReviewed(
                                            ownerId = settings.ownerId,
                                            authorizedUids = settings.authorizedUids,
                                            teacherName = sessionDisplayName,
                                            className = cls,
                                            section = sec,
                                            dateIso = selectedDateIso,
                                            attendanceEvent = evCode,
                                            discrepancyCount = discrepancies,
                                            remarks = remarks
                                        )
                                    },
                                    onOpenQrScanner = {
                                        subScreen = SubScreen.QrAttendanceScanner
                                    }
                                )
                            }

                            MainTab.STUDENTS -> StudentsListScreen(
                                allStudents = scopedStudents,
                                filteredStudents = scopedFilteredStudents,
                                searchQuery = studentSearchQuery,
                                selectedClass = selectedStudentClassFilter,
                                selectedSection = selectedStudentSectionFilter,
                                onSearchQueryChange = { viewModel.updateStudentSearchQuery(it) },
                                onSelectClass = { viewModel.selectStudentClassFilter(it) },
                                onSelectSection = { viewModel.selectStudentSectionFilter(it) },
                                onClearFilters = { viewModel.clearStudentFilters() },
                                permissions = permissions,
                                onAddStudent = { subScreen = SubScreen.AddStudent },
                                onBatchImport = { subScreen = SubScreen.BatchImport },
                                onSelectStudent = { student -> subScreen = SubScreen.StudentDetail(student.id) },
                                schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                                classWhatsAppGroups = settings.classWhatsAppGroups,
                                onOpenClassWhatsAppGroup = { cls, sec, msg ->
                                    whatsAppGroupDialogState = WhatsAppGroupDialogState(cls, sec, msg)
                                },
                                onShowMessage = { viewModel.showMessage(it) },
                                isBusy = isBusy,
                                onQuickCreateStudent = { newStudent, onDone ->
                                    viewModel.createStudent(newStudent, onComplete = onDone)
                                },
                                onQuickUpdateStudent = { existing, updated, onDone ->
                                    viewModel.updateStudent(existing, updated, onComplete = onDone)
                                },
                                onDeleteStudent = { target, onDone ->
                                    viewModel.deleteStudent(target, onComplete = onDone)
                                },
                                onOpenFullEditForm = { target ->
                                    subScreen = SubScreen.StudentForm(target.id)
                                },
                                onOpenStudentIdCards = { studentId ->
                                    subScreen = SubScreen.StudentIdCard(studentId)
                                }
                            )

                            MainTab.TRANSPORT -> {
                                val isBusInchargeTeacher = effectiveRole == StaffRole.TEACHER &&
                                    accessibleBusRoutes.any {
                                        it.isInchargeTeacher(currentUserId, staffProfile?.resolvedUniqueId.orEmpty())
                                    }
                                if (permissions.isTransportOnlyUser || isBusInchargeTeacher) {
                                    BusCrewDashboardScreen(
                                        staffProfile = staffProfile,
                                        effectiveRole = effectiveRole,
                                        allRoutes = accessibleBusRoutes,
                                        allStudents = students,
                                        transportRecords = transportAttendanceRecords,
                                        notifications = allRelevantNotifications,
                                        isBusy = isBusy || advIsBusy,
                                        statusBanner = advStatusBanner,
                                        errorMessage = advErrorMessage,
                                        onSubmitBusAttendance = { date, route, trip, entries, times, remarks, routeStudents, lockNow ->
                                            advancedAttendanceViewModel.submitAndLockBusAttendance(
                                                ownerId = settings.ownerId,
                                                authorizedUids = settings.authorizedUids,
                                                dateIso = date,
                                                route = route,
                                                tripType = trip,
                                                entries = entries,
                                                entryTimestamps = times,
                                                entryRemarks = remarks,
                                                routeStudents = routeStudents,
                                                markedByRole = effectiveRole,
                                                markedByName = sessionDisplayName,
                                                lockImmediately = lockNow
                                            )
                                        },
                                        onSignOut = { showSignOutDialog = true }
                                    )
                                } else {
                                    TransportManagementScreen(
                                        settings = settings,
                                        currentUserId = currentUserId,
                                        effectiveRole = effectiveRole,
                                        permissions = permissions,
                                        dateIso = selectedDateIso,
                                        routes = accessibleBusRoutes,
                                        students = students,
                                        transportRecords = transportAttendanceRecords,
                                        staffProfiles = combinedStaffDirectory,
                                        isBusy = isBusy,
                                        onPrevDay = { viewModel.shiftSelectedDate(-1) },
                                        onNextDay = { viewModel.shiftSelectedDate(1) },
                                        onTodayClick = { viewModel.setTodayDate() },
                                        onSaveBusRoute = { route, onDone -> viewModel.saveBusRoute(route, onDone) },
                                        onDeleteBusRoute = { route -> viewModel.deleteBusRoute(route) },
                                        onSaveTransportAttendance = { date, route, trip, entries, times ->
                                            viewModel.saveTransportAttendance(date, route, trip, entries, times)
                                        },
                                        onAssignStudentsToRoute = { assignIds, unassignIds, routeNo ->
                                            viewModel.assignStudentsToBusRoute(assignIds, unassignIds, routeNo)
                                        },
                                        onUpdateClassesAndSections = { clsList, secList ->
                                            viewModel.updateCustomClassesAndSections(clsList, secList)
                                        },
                                        onExportRouteReportPdf = { route, assigned, mRec, aRec ->
                                            handleBusRouteExport(route, assigned, mRec, aRec, isPdf = true)
                                        },
                                        onExportRouteReportCsv = { route, assigned, mRec, aRec ->
                                            handleBusRouteExport(route, assigned, mRec, aRec, isPdf = false)
                                        },
                                        onShowMessage = { viewModel.showMessage(it) },
                                        onOpenAdminBusRoutes = if (permissions.canManageBusRoutes) {
                                            { subScreen = SubScreen.AdminBusRoutes }
                                        } else null,
                                        onOpenBusRouteMap = { subScreen = SubScreen.BusRouteMap }
                                    )
                                }
                            }

                            MainTab.REPORTS -> ReportsExportScreen(
                                students = scopedStudents,
                                attendanceSummary = scopedOverallSummary,
                                missingInfoReport = missingInfoReport,
                                isScanningMissingInfo = isScanningMissingInfo,
                                permissions = permissions,
                                onScanMissingInfo = { viewModel.scanMissingInfoFromFirestore() },
                                onExportAttendancePdf = { saveToDevice -> handleAttendancePdfExport(saveToDevice) },
                                onExportStudents = { format, title, slug, list, saveToDevice ->
                                    handleStudentsExport(format, title, slug, list, saveToDevice)
                                },
                                onEditStudent = { student -> subScreen = SubScreen.StudentForm(student.id) },
                                onOpenPrintableAttendanceExport = {
                                    attendancePrintDialogRequest = AttendancePrintDialogRequest(
                                        dateIso = selectedDateIso,
                                        className = scopedStudents.firstOrNull()?.className,
                                        section = null,
                                        scope = AttendancePrintScope.SPECIFIC_DATE_ALL_CLASSES
                                    )
                                },
                                onOpenMonthlyAttendancePdfExport = {
                                    openMonthlyPdfDialog()
                                },
                                onOpenAppPresentation = {
                                    showAppPresentationDialog = true
                                }
                            )

                            MainTab.ADMIN -> AdminPanelScreen(
                                settings = settings,
                                staffProfile = staffProfile,
                                currentUserId = currentUserId,
                                isActualPrincipal = isActualPrincipal,
                                previewTeacherMode = previewTeacherMode,
                                isBusy = isBusy,
                                onUpdateSettings = { viewModel.updatePermissions(it) },
                                onToggleTeacherPreview = { viewModel.toggleTeacherPreview(it) },
                                onAuthorizeTeacherUid = { uid -> viewModel.addAuthorizedTeacher(uid) },
                                onRevokeTeacherUid = { uid -> viewModel.removeAuthorizedTeacher(uid) },
                                onShowMessage = { viewModel.showMessage(it) },
                                onSignOut = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = onSignedOut
                                    )
                                },
                                previewRoleOverride = previewRoleOverride,
                                onSelectPreviewRole = { role -> viewModel.setPreviewRole(role) },
                                onAuthorizeMemberWithRole = { uid, role ->
                                    viewModel.addAuthorizedMember(uid, role)
                                },
                                onUpdateOwnProfile = { name, desig, dob, mob ->
                                    viewModel.updateOwnStaffProfile(name, desig, dob, mob)
                                },
                                onOpenClassWhatsAppGroups = {
                                    subScreen = SubScreen.ClassWhatsAppGroups
                                },
                                onOpenRoleDocumentConsole = {
                                    subScreen = SubScreen.RoleAndDocumentAccess
                                },
                                isTransportOnlyUser = permissions.isTransportOnlyUser,
                                busRoutesCount = accessibleBusRoutes.size,
                                onOpenAdminBusRoutes = {
                                    subScreen = SubScreen.AdminBusRoutes
                                },
                                onOpenBusRouteMap = {
                                    subScreen = SubScreen.BusRouteMap
                                },
                                registeredUsersCount = registeredUsers.size,
                                activeRegisteredUserId = activeRegisteredSession?.userId,
                                activeRegisteredUserName = activeRegisteredSession?.fullName,
                                onOpenUserRegistration = {
                                    subScreen = SubScreen.UserRegistration
                                },
                                onOpenCredentialSwitchDialog = {
                                    showCredentialSwitchDialog = true
                                },
                                onClearRegisteredSession = {
                                    viewModel.clearRegisteredSession()
                                },
                                fontSizeOption = fontSizeOption,
                                onSelectFontSize = onSelectFontSize,
                                classAssignmentsCount = classTeacherAssignments.count { it.active },
                                activeDelegationsCount = attendanceDelegations.count { it.isActiveOnDate(selectedDateIso) },
                                subjectMappingsCount = teacherSubjectMappings.count { it.active },
                                timetableSlotsCount = timetableEntries.size,
                                onOpenClassTeacherAndDelegation = {
                                    subScreen = SubScreen.ClassTeacherAndDelegation
                                },
                                onOpenTimetableAndSubjectMapping = {
                                    subScreen = SubScreen.TimetableAndSubjectMapping
                                },
                                activeAnnouncementsCount = roleScopedAnnouncements.size,
                                officialWhatsAppGroupsCount = officialWhatsAppGroups.count { it.active },
                                onOpenSchoolAnnouncements = {
                                    subScreen = SubScreen.SchoolAnnouncements
                                },
                                pendingTeacherRegistrationsCount = approvalSummary.pendingApproval,
                                totalTeacherRegistrationsCount = approvalSummary.totalTeachers,
                                onOpenTeacherApproval = {
                                    subScreen = SubScreen.TeacherApprovalManagement
                                },
                                teacherGrantsCount = allTeacherGrants.size,
                                onOpenTeacherPermissions = {
                                    subScreen = SubScreen.TeacherPermissions
                                },
                                modificationAuditsCount = modificationAudits.size,
                                onOpenPrincipalAttendanceControl = {
                                    subScreen = SubScreen.PrincipalAttendanceControl
                                },
                                deliveryLogsCount = deliveryLogs.size,
                                failedDeliveryLogsCount = deliveryLogs.count {
                                    it.statusEnum == NotificationDeliveryStatus.FAILED ||
                                        it.statusEnum == NotificationDeliveryStatus.PENDING
                                },
                                onOpenNotificationDeliveryCenter = {
                                    subScreen = SubScreen.NotificationDeliveryCenter
                                },
                                onOpenStudentIdCards = {
                                    subScreen = SubScreen.StudentIdCard(null)
                                },
                                latestAppRelease = latestAppRelease,
                                onOpenAppReleaseManager = {
                                    showAppReleaseManagerDialog = true
                                },
                                onOpenAppPresentation = {
                                    showAppPresentationDialog = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class AttendancePrintDialogRequest(
    val dateIso: String,
    val className: String?,
    val section: String?,
    val scope: AttendancePrintScope
)

private data class MonthlyAttendancePdfDialogRequest(
    val year: Int,
    val monthZeroBased: Int,
    val className: String?,
    val section: String?
)

