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
import com.example.data.model.BusRoute
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord
import com.example.data.repository.FirestoreAttendanceRepository
import com.example.data.repository.SchoolRepository
import com.example.ui.components.AttendancePrintExportDialog
import com.example.ui.components.BirthdayCelebrationCard
import com.example.ui.components.ClassWhatsAppGroupDialog
import com.example.ui.components.FontSizeQuickDialog
import com.example.ui.components.RoleSessionHeaderBar
import com.example.ui.components.SignOutConfirmationDialog
import com.example.ui.screens.AddStudentScreen
import com.example.ui.screens.AdminBusRoutesScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BatchImportScreen
import com.example.ui.screens.BusRouteMapScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExportFormat
import com.example.ui.screens.LocationTrackerScreen
import com.example.ui.screens.RecordStudentAttendanceScreen
import com.example.ui.screens.ReportsExportScreen
import com.example.ui.screens.RoleAndDocumentAccessScreen
import com.example.ui.screens.SchoolAiChatScreen
import com.example.ui.screens.StudentDetailScreen
import com.example.ui.screens.StudentFormScreen
import com.example.ui.screens.StudentsListScreen
import com.example.ui.screens.TransportManagementScreen
import com.example.ui.screens.UserCredentialLoginDialog
import com.example.ui.screens.UserRegistrationScreen
import com.example.ui.theme.SandipaniSchoolTheme
import com.example.ui.viewmodel.AttendanceViewModel
import com.example.ui.viewmodel.SchoolAiChatViewModel
import com.example.ui.viewmodel.SchoolViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.AppFontSizeOption
import com.example.util.AttendancePrintManager
import com.example.util.AttendancePrintScope
import com.example.util.BirthdayHelper
import com.example.util.CommunicationAndLocationHelper
import com.example.util.ExportManager
import com.example.util.ExportedArtifact
import com.example.util.FontScalePreferenceStore
import com.example.util.PrintableAttendanceReportData
import com.example.util.PrintableOutputAction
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
    data object AiChat : SubScreen
    data object LocationTracker : SubScreen
    data object RoleAndDocumentAccess : SubScreen
    data object AdminBusRoutes : SubScreen
    data object BusRouteMap : SubScreen
    data object UserRegistration : SubScreen
    data class StudentDetail(val studentId: String) : SubScreen
    data class StudentForm(val editingStudentId: String?) : SubScreen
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

    val aiChatViewModel: SchoolAiChatViewModel = viewModel(key = "ai_chat_$currentUserId")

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

    val settings = (settingsState as? UiState.Success)?.data
        ?: SchoolSettings(ownerId = currentUserId, authorizedUids = listOf(currentUserId))
    val staffProfile = (staffProfileState as? UiState.Success)?.data
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val attendanceRecords = (attendanceState as? UiState.Success)?.data.orEmpty()
    val transportAttendanceRecords = (transportAttendanceState as? UiState.Success)?.data.orEmpty()
    val busLiveLocations = (busLiveLocationsState as? UiState.Success)?.data.orEmpty()
    val allDocuments = accessibleDocuments
    val locationCheckIns = (locationCheckInsState as? UiState.Success)?.data.orEmpty()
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
                LoginPortalChoice.TEACHER -> MainTab.ATTENDANCE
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
    var whatsAppGroupDialogState by remember { mutableStateOf<WhatsAppGroupDialogState?>(null) }
    var attendancePrintDialogRequest by remember { mutableStateOf<AttendancePrintDialogRequest?>(null) }
    var requestedNotificationPerm by remember { mutableStateOf(false) }

    // Android 13+ POST_NOTIFICATIONS runtime request for Today's Birthdays alerts
    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && todaysBirthdays.isNotEmpty()) {
            BirthdayHelper.postBirthdayNotificationIfPermitted(context, todaysBirthdays)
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
            effectiveRole == StaffRole.STAFF -> buildList {
                add(MainTab.DASHBOARD)
                if (permissions.canViewAttendance) add(MainTab.ATTENDANCE)
                if (settings.staffCanViewStudents) add(MainTab.STUDENTS)
                if (permissions.canExportReports) add(MainTab.REPORTS)
                add(MainTab.ADMIN)
            }
            else -> buildList {
                add(MainTab.DASHBOARD)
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

    val authUser = Firebase.auth.currentUser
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
                onShowMessage = { viewModel.showMessage(it) }
            )
            return
        }

        SubScreen.RecordSingleAttendance -> {
            RecordStudentAttendanceScreen(
                students = students,
                attendanceRecords = attendanceRecords,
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

        is SubScreen.StudentDetail -> {
            val student = students.firstOrNull { it.id == screen.studentId }
            if (student == null) {
                subScreen = SubScreen.None
            } else {
                val studentDocs = remember(allDocuments, student.id) {
                    allDocuments.filter { it.studentId == student.id }
                }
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

    attendancePrintDialogRequest?.let { req ->
        AttendancePrintExportDialog(
            schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            initialDateIso = req.dateIso,
            initialClass = req.className,
            initialSection = req.section,
            initialScope = req.scope,
            students = students,
            attendanceRecords = attendanceRecords,
            onDismiss = { attendancePrintDialogRequest = null },
            onExecuteAction = { report, action ->
                handlePrintableAttendanceAction(report, action)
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
                    onOpenFontSizeDialog = { showFontSizeDialog = true }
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
                            MainTab.DASHBOARD -> DashboardScreen(
                                schoolName = settings.schoolName,
                                summary = overallSummary,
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
                                students = students,
                                attendanceRecords = attendanceRecords,
                                onOpenStudentsTab = {
                                    if (MainTab.STUDENTS in visibleTabs) currentTab = MainTab.STUDENTS
                                },
                                onOpenAttendanceTab = {
                                    if (MainTab.ATTENDANCE in visibleTabs) currentTab = MainTab.ATTENDANCE
                                }
                            )

                            MainTab.ATTENDANCE -> {
                                val teacherAssignedClass = activeRegisteredSession?.assignedClass?.takeIf { it.isNotBlank() }
                                    ?: staffProfile?.assignedClass?.takeIf { it.isNotBlank() }
                                val teacherAssignedSection = activeRegisteredSession?.assignedSection?.takeIf { it.isNotBlank() }
                                    ?: staffProfile?.assignedSection?.takeIf { it.isNotBlank() }
                                AttendanceScreen(
                                    dateIso = selectedDateIso,
                                    initialClass = targetAttendanceClass,
                                    initialSection = targetAttendanceSection,
                                    students = students,
                                    attendanceRecords = attendanceRecords,
                                    permissions = permissions,
                                    isBusy = isBusy || attendanceIsSaving,
                                    onPrevDay = { viewModel.shiftSelectedDate(-1) },
                                    onNextDay = { viewModel.shiftSelectedDate(1) },
                                    onTodayClick = { viewModel.setTodayDate() },
                                    onSaveAttendance = { cls, sec, entries ->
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
                                    onOpenStudentProfile = { stu ->
                                        subScreen = SubScreen.StudentDetail(stu.id)
                                    }
                                )
                            }

                            MainTab.STUDENTS -> StudentsListScreen(
                                allStudents = students,
                                filteredStudents = filteredStudents,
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
                                }
                            )

                            MainTab.TRANSPORT -> TransportManagementScreen(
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

                            MainTab.REPORTS -> ReportsExportScreen(
                                students = students,
                                attendanceSummary = overallSummary,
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
                                        className = students.firstOrNull()?.className,
                                        section = null,
                                        scope = AttendancePrintScope.SPECIFIC_DATE_ALL_CLASSES
                                    )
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
                                    whatsAppGroupDialogState = WhatsAppGroupDialogState(
                                        initialClass = students.firstOrNull()?.className ?: "8",
                                        initialSection = students.firstOrNull()?.section ?: "A",
                                        defaultMessage = "📢 विद्यालय सूचना — ${settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI }}\n"
                                    )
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
                                onSelectFontSize = onSelectFontSize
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

