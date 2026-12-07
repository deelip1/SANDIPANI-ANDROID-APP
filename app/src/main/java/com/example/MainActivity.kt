package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.AccountStatus
import com.example.data.model.AnnouncementPriority
import com.example.data.model.BusRoute
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherClassIdMapper
import com.example.data.model.TransportAttendanceRecord
import com.example.data.model.WorkspaceAccessState
import com.example.data.local.entities.LocalAuthState
import com.example.data.repository.AcademicManagementRepository
import com.example.data.repository.AttendanceNoticeRepository
import com.example.data.repository.CommunicationRepository
import com.example.data.repository.DakshataRepository
import com.example.data.repository.FirestoreAttendanceRepository
import com.example.data.repository.OfflineSchoolCacheRepository
import com.example.data.repository.SchoolRepository
import com.example.data.repository.StaffManagementRepository
import com.example.data.repository.StaffRecordDeduplicator
import com.example.data.repository.TeacherApprovalRepository
import com.example.ui.navigation.AppStartupRecoveryScaffold
import com.example.ui.navigation.MainTab
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExportFormat
import com.example.ui.theme.SandipaniSchoolTheme
import com.example.ui.viewmodel.AcademicManagementViewModel
import com.example.ui.viewmodel.AdvancedAttendanceViewModel
import com.example.ui.viewmodel.AttendanceViewModel
import com.example.ui.viewmodel.CommunicationViewModel
import com.example.ui.viewmodel.DakshataViewModel
import com.example.ui.viewmodel.LowAttendanceViewModel
import com.example.ui.viewmodel.SchoolAiChatViewModel
import com.example.ui.viewmodel.SchoolViewModel
import com.example.ui.viewmodel.StaffManagementViewModel
import com.example.ui.viewmodel.TeacherApprovalViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.AdvancedAttendanceAndPermissionHelper
import com.example.util.AppFontSizeOption
import com.example.util.AppPresentationPptxGenerator
import com.example.util.AttendancePrintManager
import com.example.util.BirthdayHelper
import com.example.util.BirthdayCelebrant
import com.example.util.BundledTeacherStaffProvisioner
import com.example.util.CentralizedPermissionService
import com.example.util.ClassAccessAndTimetableHelper
import com.example.util.CommunicationBroadcastHelper
import com.example.util.ExportManager
import com.example.util.ExportedArtifact
import com.example.util.FontScalePreferenceStore
import com.example.util.MonthlyAttendanceChartHelper
import com.example.util.MonthlyAttendancePdfHelper
import com.example.util.MonthlyPdfExportAction
import com.example.util.MonthlyPdfReportData
import com.example.util.NetworkConnectivityMonitor
import com.example.util.OfflineAutoSyncEngine
import com.example.util.TeacherDirectoryMerger
import com.example.util.OfflineSyncNotificationHelper
import com.example.util.PrincipalPdfReportGenerator
import com.example.util.PrintableAttendanceReportData
import com.example.util.PrintableOutputAction
import com.example.util.TeacherIdentitySnapshot
import com.example.util.UserManualPreferenceStore
import com.example.util.TimetableScheduleHelper
import com.example.util.TimetableViewPerspective
import com.example.util.WeeklyAttendanceSummaryHelper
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
        FirestoreCacheConfigurator.ensureConfigured(this)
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

@Composable
fun AppContent(
    fontSizeOption: AppFontSizeOption = AppFontSizeOption.DEFAULT,
    onSelectFontSize: (AppFontSizeOption) -> Unit = {}
) {
    var startupRetryTick by remember { mutableStateOf(0) }
    var startupError by remember { mutableStateOf<String?>(null) }
    val firebaseAuth = remember(startupRetryTick) {
        runCatching { Firebase.auth }
            .onSuccess { startupError = null }
            .onFailure { err ->
                Log.e("MainActivity", "FirebaseAuth unavailable during startup", err)
                startupError = err.localizedMessage ?: "Firebase प्रारंभ नहीं हो सका।"
            }
            .getOrNull()
    }

    if (firebaseAuth == null) {
        AppStartupRecoveryScaffold(
            errorMessage = startupError ?: "ऐप सेवाएं प्रारंभ नहीं हो सकीं। कृपया पुनः प्रयास करें।",
            onRetry = { startupRetryTick += 1 }
        )
        return
    }

    var currentUser by remember(firebaseAuth) {
        mutableStateOf(runCatching { firebaseAuth.currentUser }.getOrNull())
    }
    var requestedLoginPortal by remember { mutableStateOf(LoginPortalChoice.ADMIN_PRINCIPAL) }
    var pendingCredentials by remember { mutableStateOf<PendingPortalCredentials?>(null) }

    DisposableEffect(firebaseAuth) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        runCatching { firebaseAuth.addAuthStateListener(listener) }
        onDispose { runCatching { firebaseAuth.removeAuthStateListener(listener) } }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { portal, creds ->
                requestedLoginPortal = portal
                pendingCredentials = creds
                currentUser = runCatching { firebaseAuth.currentUser }.getOrNull()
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
                    currentUser = runCatching { firebaseAuth.currentUser }.getOrNull()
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
    val snackbarHostState = remember { SnackbarHostState() }
    val nav = remember(requestedPortal) { SchoolUiNavState(initialTabForPortal(requestedPortal)) }

    val viewModel: SchoolViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SchoolViewModel(
                    repository = SchoolRepository(db),
                    currentUserId = currentUserId,
                    initialPortal = requestedPortal,
                    initialCredentials = initialCredentials,
                    offlineCacheRepository = OfflineSchoolCacheRepository(app),
                    isOnlineProvider = { NetworkConnectivityMonitor.isOnlineNow(app) },
                    onOfflineSavedNotify = { label ->
                        OfflineSyncNotificationHelper.postOfflineSavedNotificationIfPermitted(app, label)
                    }
                )
            }
        }
    )
    val attendanceViewModel: AttendanceViewModel = viewModel(
        key = "attendance_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AttendanceViewModel(FirestoreAttendanceRepository(db), currentUserId)
            }
        }
    )
    val academicViewModel: AcademicManagementViewModel = viewModel(
        key = "academic_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AcademicManagementViewModel(AcademicManagementRepository(db), currentUserId)
            }
        }
    )
    val communicationViewModel: CommunicationViewModel = viewModel(
        key = "communication_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CommunicationViewModel(CommunicationRepository(db), currentUserId)
            }
        }
    )
    val teacherApprovalViewModel: TeacherApprovalViewModel = viewModel(
        key = "teacher_approval_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                TeacherApprovalViewModel(TeacherApprovalRepository(app), currentUserId)
            }
        }
    )
    val advancedAttendanceViewModel: AdvancedAttendanceViewModel = viewModel(key = "advanced_attendance_$currentUserId")
    val dakshataViewModel: DakshataViewModel = viewModel(
        key = "dakshata_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                DakshataViewModel(app, DakshataRepository(app))
            }
        }
    )
    val staffManagementViewModel: StaffManagementViewModel = viewModel(
        key = "staff_directory_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                StaffManagementViewModel(app, StaffManagementRepository(app))
            }
        }
    )
    val aiChatViewModel: SchoolAiChatViewModel = viewModel(key = "ai_chat_$currentUserId")
    val lowAttendanceViewModel: LowAttendanceViewModel = viewModel(
        key = "low_attendance_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                LowAttendanceViewModel(AttendanceNoticeRepository(db))
            }
        }
    )
    val pratibhaParvViewModel: com.example.ui.viewmodel.PratibhaParvViewModel = viewModel(
        key = "pratibha_parv_$currentUserId"
    )
    val competencyAssessmentViewModel: com.example.ui.viewmodel.CompetencyAssessmentViewModel = viewModel(
        key = "competency_assessment_$currentUserId"
    )
    val lessonPlanViewModel: com.example.ui.viewmodel.LessonPlanViewModel = viewModel(
        key = "lesson_plan_$currentUserId"
    )
    val flnViewModel: com.example.ui.viewmodel.FlnViewModel = viewModel(
        key = "fln_module_$currentUserId"
    )

    val exportLaunchers = rememberSafExportLaunchers(context = context, onMessage = { viewModel.showMessage(it) })

    val session = collectSchoolWorkspaceSession(
        context = context,
        scope = scope,
        credentialManager = credentialManager,
        snackbarHostState = snackbarHostState,
        currentUserId = currentUserId,
        fontSizeOption = fontSizeOption,
        onSelectFontSize = onSelectFontSize,
        onSignedOut = onSignedOut,
        nav = nav,
        exportLaunchers = exportLaunchers,
        viewModel = viewModel,
        attendanceViewModel = attendanceViewModel,
        academicViewModel = academicViewModel,
        communicationViewModel = communicationViewModel,
        teacherApprovalViewModel = teacherApprovalViewModel,
        advancedAttendanceViewModel = advancedAttendanceViewModel,
        dakshataViewModel = dakshataViewModel,
        staffManagementViewModel = staffManagementViewModel,
        aiChatViewModel = aiChatViewModel,
        lowAttendanceViewModel = lowAttendanceViewModel,
        pratibhaParvViewModel = pratibhaParvViewModel,
        competencyAssessmentViewModel = competencyAssessmentViewModel,
        lessonPlanViewModel = lessonPlanViewModel,
        flnViewModel = flnViewModel
    )

    ObserveWorkspaceSideEffects(session = session, nav = nav)

    if (SchoolAccessGateHost(session = session, nav = nav)) return
    if (SchoolSubScreenHost(session = session, nav = nav)) return
    SchoolDialogsHost(session = session, nav = nav)
    SchoolMainTabsHost(session = session, nav = nav)
}

private class SafExportLaunchers(
    val launchPdf: (ExportedArtifact) -> Unit,
    val launchExcel: (ExportedArtifact) -> Unit,
    val launchCsv: (ExportedArtifact) -> Unit,
    val launchHtml: (ExportedArtifact) -> Unit,
    val launchPptx: (ExportedArtifact) -> Unit,
    val launchPng: (ExportedArtifact) -> Unit,
    val launchDocx: (ExportedArtifact) -> Unit
)

@Composable
private fun rememberSafExportLaunchers(
    context: Context,
    onMessage: (String) -> Unit
): SafExportLaunchers {
    var pendingSaveArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { onMessage("PDF फ़ाइल सफलतापूर्वक सेव की गई।") }
                .onFailure { onMessage("फ़ाइल सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }
    val xlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { onMessage("Excel (.xlsx) फ़ाइल सफलतापूर्वक सेव की गई।") }
                .onFailure { onMessage("फ़ाइल सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { onMessage("CSV फ़ाइल सफलतापूर्वक सेव की गई।") }
                .onFailure { onMessage("फ़ाइल सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }
    val htmlLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { onMessage("प्रिंटेबल HTML फ़ाइल सफलतापूर्वक सेव की गई।") }
                .onFailure { onMessage("HTML फ़ाइल सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }
    val pptxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AppPresentationPptxGenerator.MIME_PPTX)
    ) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { onMessage("PowerPoint (.pptx) प्रस्तुति सफलतापूर्वक सेव की गई।") }
                .onFailure { onMessage("PPTX फ़ाइल सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }
    val pngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { onMessage("जन्मदिन पोस्टर सफलतापूर्वक सेव किया गया।") }
                .onFailure { onMessage("पोस्टर सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }
    val docxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(com.example.util.LessonPlanExportManager.MIME_DOCX)
    ) { uri ->
        val art = pendingSaveArtifact
        if (uri != null && art != null) {
            ExportManager.copyArtifactToUri(context, art, uri)
                .onSuccess { onMessage("Word (.docx) पाठ योजना सफलतापूर्वक सेव की गई।") }
                .onFailure { onMessage("Word फ़ाइल सेव करने में त्रुटि हुई।") }
        }
        pendingSaveArtifact = null
    }

    return remember(pdfLauncher, xlsxLauncher, csvLauncher, htmlLauncher, pptxLauncher, pngLauncher, docxLauncher) {
        SafExportLaunchers(
            launchPdf = { art -> pendingSaveArtifact = art; pdfLauncher.launch(art.displayName) },
            launchExcel = { art -> pendingSaveArtifact = art; xlsxLauncher.launch(art.displayName) },
            launchCsv = { art -> pendingSaveArtifact = art; csvLauncher.launch(art.displayName) },
            launchHtml = { art -> pendingSaveArtifact = art; htmlLauncher.launch(art.displayName) },
            launchPptx = { art -> pendingSaveArtifact = art; pptxLauncher.launch(art.displayName) },
            launchPng = { art -> pendingSaveArtifact = art; pngLauncher.launch(art.displayName) },
            launchDocx = { art -> pendingSaveArtifact = art; docxLauncher.launch(art.displayName) }
        )
    }
}

@Composable
private fun collectSchoolWorkspaceSession(
    context: Context,
    scope: kotlinx.coroutines.CoroutineScope,
    credentialManager: CredentialManager,
    snackbarHostState: SnackbarHostState,
    currentUserId: String,
    fontSizeOption: AppFontSizeOption,
    onSelectFontSize: (AppFontSizeOption) -> Unit,
    onSignedOut: () -> Unit,
    nav: SchoolUiNavState,
    exportLaunchers: SafExportLaunchers,
    viewModel: SchoolViewModel,
    attendanceViewModel: AttendanceViewModel,
    academicViewModel: AcademicManagementViewModel,
    communicationViewModel: CommunicationViewModel,
    teacherApprovalViewModel: TeacherApprovalViewModel,
    advancedAttendanceViewModel: AdvancedAttendanceViewModel,
    dakshataViewModel: DakshataViewModel,
    staffManagementViewModel: StaffManagementViewModel,
    aiChatViewModel: SchoolAiChatViewModel,
    lowAttendanceViewModel: LowAttendanceViewModel,
    pratibhaParvViewModel: com.example.ui.viewmodel.PratibhaParvViewModel,
    competencyAssessmentViewModel: com.example.ui.viewmodel.CompetencyAssessmentViewModel,
    lessonPlanViewModel: com.example.ui.viewmodel.LessonPlanViewModel,
    flnViewModel: com.example.ui.viewmodel.FlnViewModel
): SchoolWorkspaceSession {
    val workspaceAccessState by viewModel.workspaceAccessState.collectAsStateWithLifecycle()
    val centralSchoolOwnerId by viewModel.centralSchoolOwnerId.collectAsStateWithLifecycle()
    val workspaceReady by viewModel.workspaceReady.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val staffProfileState by viewModel.staffProfileState.collectAsStateWithLifecycle()
    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val attendanceState by attendanceViewModel.attendanceRecordsState.collectAsStateWithLifecycle()
    val attendanceIsSaving by attendanceViewModel.isSaving.collectAsStateWithLifecycle()
    val accessibleDocuments by viewModel.accessibleDocuments.collectAsStateWithLifecycle()
    val schoolStaffProfiles by viewModel.schoolStaffState.collectAsStateWithLifecycle()
    val registeredUsers by viewModel.registeredUsersState.collectAsStateWithLifecycle()
    val activeRegisteredSession by viewModel.activeRegisteredSession.collectAsStateWithLifecycle()
    val userAuthRole by viewModel.userAuthRoleState.collectAsStateWithLifecycle()
    val locationCheckInsState by viewModel.locationCheckInsState.collectAsStateWithLifecycle()
    val birthdayCelebrants by viewModel.birthdayCelebrants.collectAsStateWithLifecycle()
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
    val teacherArrangements by academicViewModel.teacherArrangements.collectAsStateWithLifecycle()
    val timetableConfig by academicViewModel.timetableConfig.collectAsStateWithLifecycle()
    val academicIsBusy by academicViewModel.isBusy.collectAsStateWithLifecycle()
    val attendanceNotices by lowAttendanceViewModel.notices.collectAsStateWithLifecycle()
    val lowAttendanceIsBusy by lowAttendanceViewModel.isBusy.collectAsStateWithLifecycle()
    val lowAttendanceStatusMessage by lowAttendanceViewModel.statusMessage.collectAsStateWithLifecycle()
    val pratibhaParvExams by pratibhaParvViewModel.exams.collectAsStateWithLifecycle()
    val pratibhaParvLos by pratibhaParvViewModel.learningOutcomes.collectAsStateWithLifecycle()
    val pratibhaParvSheets by pratibhaParvViewModel.sheets.collectAsStateWithLifecycle()
    val pratibhaParvRemedialPlans by pratibhaParvViewModel.remedialPlans.collectAsStateWithLifecycle()
    val pratibhaParvIsBusy by pratibhaParvViewModel.isBusy.collectAsStateWithLifecycle()
    val pratibhaParvStatusMessage by pratibhaParvViewModel.statusMessage.collectAsStateWithLifecycle()
    val pratibhaParvErrorMessage by pratibhaParvViewModel.errorMessage.collectAsStateWithLifecycle()
    val competencyMasterItems by competencyAssessmentViewModel.masterItems.collectAsStateWithLifecycle()
    val competencySchedules by competencyAssessmentViewModel.schedules.collectAsStateWithLifecycle()
    val competencyAssessments by competencyAssessmentViewModel.assessments.collectAsStateWithLifecycle()
    val competencyWrittenTests by competencyAssessmentViewModel.writtenTests.collectAsStateWithLifecycle()
    val competencyRemedialPlans by competencyAssessmentViewModel.remedialPlans.collectAsStateWithLifecycle()
    val competencyIsBusy by competencyAssessmentViewModel.isBusy.collectAsStateWithLifecycle()
    val competencyStatusMessage by competencyAssessmentViewModel.statusMessage.collectAsStateWithLifecycle()
    val competencyErrorMessage by competencyAssessmentViewModel.errorMessage.collectAsStateWithLifecycle()
    val lessonPlans by lessonPlanViewModel.lessonPlans.collectAsStateWithLifecycle()
    val customSyllabusChapters by lessonPlanViewModel.customSyllabusChapters.collectAsStateWithLifecycle()
    val activeLessonPlan by lessonPlanViewModel.activePlan.collectAsStateWithLifecycle()
    val lessonPlanAiState by lessonPlanViewModel.aiState.collectAsStateWithLifecycle()
    val lessonPlanIsBusy by lessonPlanViewModel.isBusy.collectAsStateWithLifecycle()
    val lessonPlanStatusMessage by lessonPlanViewModel.statusMessage.collectAsStateWithLifecycle()
    val lessonPlanErrorMessage by lessonPlanViewModel.errorMessage.collectAsStateWithLifecycle()
    val flnFrameworks by flnViewModel.frameworks.collectAsStateWithLifecycle()
    val flnAssessments by flnViewModel.assessments.collectAsStateWithLifecycle()
    val flnSupportRecords by flnViewModel.supportRecords.collectAsStateWithLifecycle()
    val flnMaterialAiState by flnViewModel.materialAiState.collectAsStateWithLifecycle()
    val flnRemedialAiState by flnViewModel.remedialAiState.collectAsStateWithLifecycle()
    val flnSavingStudentId by flnViewModel.savingStudentId.collectAsStateWithLifecycle()
    val flnStatusMessage by flnViewModel.statusMessage.collectAsStateWithLifecycle()
    val officialWhatsAppGroups by communicationViewModel.classWhatsAppGroups.collectAsStateWithLifecycle()
    val schoolAnnouncements by communicationViewModel.schoolAnnouncements.collectAsStateWithLifecycle()
    val dismissedAlertBannerIds by communicationViewModel.dismissedBannerIds.collectAsStateWithLifecycle()
    val commIsBusy by communicationViewModel.isBusy.collectAsStateWithLifecycle()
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
    val dakshataConfig by dakshataViewModel.examConfig.collectAsStateWithLifecycle()
    val dakshataExams by dakshataViewModel.exams.collectAsStateWithLifecycle()
    val dakshataMarksSheets by dakshataViewModel.marksSheets.collectAsStateWithLifecycle()
    val dakshataCompetencies by dakshataViewModel.allCompetencies.collectAsStateWithLifecycle()
    val dakshataCompetencyRecords by dakshataViewModel.competencyRecords.collectAsStateWithLifecycle()
    val dakshataRemedialPlans by dakshataViewModel.remedialPlans.collectAsStateWithLifecycle()
    val dakshataIsBusy by dakshataViewModel.isBusy.collectAsStateWithLifecycle()
    val dakshataStatusMessage by dakshataViewModel.statusMessage.collectAsStateWithLifecycle()
    val dakshataErrorMessage by dakshataViewModel.errorMessage.collectAsStateWithLifecycle()
    val staffDirectoryRecords by staffManagementViewModel.staffRecords.collectAsStateWithLifecycle()
    val duplicateStaffCount by staffManagementViewModel.duplicateStaffCount.collectAsStateWithLifecycle()
    val staffDirIsBusy by staffManagementViewModel.isBusy.collectAsStateWithLifecycle()
    val lastStudentVerificationReport by viewModel.lastStudentVerificationReport.collectAsStateWithLifecycle()
    val offlineCacheRepo = remember(context) { OfflineSchoolCacheRepository(context) }
    val isOnline by remember(context) {
        NetworkConnectivityMonitor.observeIsOnline(context)
    }.collectAsStateWithLifecycle(initialValue = NetworkConnectivityMonitor.isOnlineNow(context))
    val pendingOfflineSyncCount by remember(offlineCacheRepo) {
        offlineCacheRepo.observeTotalPendingSyncCount()
    }.collectAsStateWithLifecycle(initialValue = 0)
    var isAutoSyncingOffline by remember { mutableStateOf(false) }

    val settings = (settingsState as? UiState.Success)?.data ?: SchoolSettings(ownerId = centralSchoolOwnerId.orEmpty())
    val rawStaffProfile = (staffProfileState as? UiState.Success)?.data
    val authUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    val staffProfile = remember(rawStaffProfile, currentStaffRole, effectiveRole, activeRegisteredSession, userAuthRole, authUser, currentUserId, centralSchoolOwnerId) {
        val base = rawStaffProfile ?: activeRegisteredSession?.let { reg ->
            StaffProfile(
                id = reg.linkedAuthUid.ifBlank { currentUserId },
                userId = currentUserId,
                ownerId = centralSchoolOwnerId.orEmpty(),
                staffUniqueId = reg.userId,
                displayName = reg.fullName,
                email = reg.email,
                role = effectiveRole.name,
                designation = reg.designation.ifBlank { effectiveRole.hindiLabel },
                assignedClass = reg.assignedClass,
                assignedSection = reg.assignedSection,
                mobileNumber = reg.mobileNumber
            )
        }
        base?.let { prof ->
            val previousRole = StaffRole.safeValueOf(prof.role)
            val liveDesig = if (
                prof.designation.isBlank() ||
                prof.designation.equals(previousRole.hindiLabel, ignoreCase = true) ||
                prof.designation.equals(previousRole.englishLabel, ignoreCase = true)
            ) {
                effectiveRole.hindiLabel
            } else {
                prof.designation
            }
            prof.copy(
                role = effectiveRole.name,
                designation = liveDesig
            )
        }
    }
    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val attendanceRecords = (attendanceState as? UiState.Success)?.data.orEmpty()
    val transportAttendanceRecords = (transportAttendanceState as? UiState.Success)?.data.orEmpty()
    val busLiveLocations = (busLiveLocationsState as? UiState.Success)?.data.orEmpty()
    val locationCheckIns = (locationCheckInsState as? UiState.Success)?.data.orEmpty()

    val currentTeacherIdentity = remember(activeRegisteredSession, staffProfile, ownRegistration, currentUserId, authUser) {
        val authEmail = authUser?.email.orEmpty()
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

    val timetableTeacherDisplayName = remember(activeRegisteredSession, staffProfile, authUser) {
        activeRegisteredSession?.fullName?.takeIf { it.isNotBlank() }
            ?: staffProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: authUser?.displayName.orEmpty()
    }

    val centralizedAccess = remember(
        currentUserId, effectiveRole, currentTeacherIdentity, settings, selectedDateIso,
        staffProfile, userAuthRole, classTeacherAssignments, attendanceDelegations, teacherSubjectMappings,
        ownPermissionGrant, timetableEntries, timetableTeacherDisplayName
    ) {
        CentralizedPermissionService.resolveAccess(
            authUid = currentUserId,
            effectiveRole = effectiveRole,
            identity = currentTeacherIdentity,
            settings = settings,
            dateIso = selectedDateIso,
            staffProfile = staffProfile,
            userAuthRole = userAuthRole,
            classTeacherAssignments = classTeacherAssignments,
            delegations = attendanceDelegations,
            subjectMappings = teacherSubjectMappings,
            permissionGrant = ownPermissionGrant,
            timetableEntries = timetableEntries,
            teacherDisplayName = timetableTeacherDisplayName
        )
    }

    val teacherAccessScope = remember(centralizedAccess) {
        CentralizedPermissionService.toTeacherClassAccessScope(centralizedAccess)
    }

    val scopedStudents = remember(students, teacherAccessScope) { teacherAccessScope.filterAccessibleStudents(students) }
    val scopedFilteredStudents = remember(filteredStudents, teacherAccessScope) { teacherAccessScope.filterAccessibleStudents(filteredStudents) }
    val scopedAttendanceRecords = remember(attendanceRecords, teacherAccessScope) { teacherAccessScope.filterAccessibleAttendance(attendanceRecords) }
    val assignedGradeForUser = remember(staffProfile, activeRegisteredSession, students, currentTeacherIdentity.email, teacherAccessScope) {
        TimetableScheduleHelper.resolveAssignedGradeForUser(
            staffProfile = staffProfile,
            registeredUser = activeRegisteredSession,
            students = students,
            userEmail = currentTeacherIdentity.email,
            fallbackPrimaryClass = teacherAccessScope.classTeacherClasses.firstOrNull()
                ?: teacherAccessScope.primaryAssignedClasses.firstOrNull()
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
    val todayTimetableSnapshot = remember(
        timetableEntries, effectiveRole, assignedGradeForUser, assignedSubjectsForTeacher,
        currentTeacherIdentity, timetableTeacherDisplayName, teacherAccessScope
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
        teacherAccessScope, overallSummary, selectedDateIso,
        scopedStudents, scopedAttendanceRecords, transportAttendanceRecords
    ) {
        if (!teacherAccessScope.isRestrictedToAssignedClasses) overallSummary
        else ClassAccessAndTimetableHelper.buildMergedOverallAttendanceSummary(
            dateIso = selectedDateIso,
            students = scopedStudents,
            classRecordsForDate = scopedAttendanceRecords.filter { it.dateIso == selectedDateIso },
            transportRecordsForDate = transportAttendanceRecords.filter { it.dateIso == selectedDateIso }
        )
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
    val unifiedTeachers = remember(
        staffDirectoryRecords,
        registeredUsers,
        schoolStaffProfiles,
        allRegistrations,
        classTeacherAssignments,
        teacherSubjectMappings
    ) {
        TeacherDirectoryMerger.merge(
            staffRecords = staffDirectoryRecords,
            registeredUsers = registeredUsers,
            staffProfiles = schoolStaffProfiles,
            registrations = allRegistrations,
            classTeacherAssignments = classTeacherAssignments,
            teacherSubjectMappings = teacherSubjectMappings
        )
    }
    val unifiedApprovalSummary = remember(unifiedTeachers, approvalSummary) {
        if (unifiedTeachers.isEmpty()) approvalSummary
        else TeacherDirectoryMerger.buildUnifiedSummary(unifiedTeachers)
    }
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
    val visibleTabs = remember(
        permissions.actingAsPrincipal, permissions.isTransportOnlyUser, effectiveRole,
        permissions.canViewAttendance, permissions.canExportReports, settings.staffCanViewStudents,
        centralizedAccess.canMarkAnyClassAttendance
    ) {
        resolveVisibleTabs(permissions, effectiveRole, settings, centralizedAccess.canMarkAnyClassAttendance)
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
        settings.schoolName, students.size, overallSummary.totalPresent,
        overallSummary.totalAbsent, effectiveRole, birthdayCelebrants.size
    ) {
        "विद्यालय: ${settings.schoolName}, कुल विद्यार्थी: ${students.size}, " +
            "आज उपस्थित: ${overallSummary.totalPresent}, अनुपस्थित: ${overallSummary.totalAbsent}, " +
            "उपयोगकर्ता भूमिका: ${effectiveRole.hindiLabel}"
    }

    return SchoolWorkspaceSession(
        context = context,
        scope = scope,
        credentialManager = credentialManager,
        snackbarHostState = snackbarHostState,
        currentUserId = currentUserId,
        authUser = authUser,
        fontSizeOption = fontSizeOption,
        onSelectFontSize = onSelectFontSize,
        onSignedOut = onSignedOut,
        performSignOut = {
            scope.launch { runCatching { offlineCacheRepo.recordSignOut() } }
            signOutUser(credentialManager, scope, onSignedOut)
        },
        viewModel = viewModel,
        attendanceViewModel = attendanceViewModel,
        academicViewModel = academicViewModel,
        communicationViewModel = communicationViewModel,
        teacherApprovalViewModel = teacherApprovalViewModel,
        advancedAttendanceViewModel = advancedAttendanceViewModel,
        dakshataViewModel = dakshataViewModel,
        staffManagementViewModel = staffManagementViewModel,
        aiChatViewModel = aiChatViewModel,
        lowAttendanceViewModel = lowAttendanceViewModel,
        pratibhaParvViewModel = pratibhaParvViewModel,
        competencyAssessmentViewModel = competencyAssessmentViewModel,
        lessonPlanViewModel = lessonPlanViewModel,
        flnViewModel = flnViewModel,
        workspaceAccessState = workspaceAccessState,
        centralSchoolOwnerId = centralSchoolOwnerId,
        workspaceReady = workspaceReady,
        settings = settings,
        staffProfile = staffProfile,
        students = students,
        scopedStudents = scopedStudents,
        scopedFilteredStudents = scopedFilteredStudents,
        attendanceRecords = attendanceRecords,
        scopedAttendanceRecords = scopedAttendanceRecords,
        transportAttendanceRecords = transportAttendanceRecords,
        busLiveLocations = busLiveLocations,
        allDocuments = accessibleDocuments,
        locationCheckIns = locationCheckIns,
        schoolStaffProfiles = schoolStaffProfiles,
        combinedStaffDirectory = combinedStaffDirectory,
        registeredUsers = registeredUsers,
        activeRegisteredSession = activeRegisteredSession,
        birthdayCelebrants = remember(students, schoolStaffProfiles, staffDirectoryRecords) {
            BirthdayHelper.findBirthdayCelebrants(
                students = students,
                staffMembers = schoolStaffProfiles,
                staffRecords = staffDirectoryRecords,
                upcomingWindowDays = 31
            )
        },
        selectedDateIso = selectedDateIso,
        scopedOverallSummary = scopedOverallSummary,
        principalAnalytics = principalAnalytics,
        missingInfoReport = missingInfoReport,
        isScanningMissingInfo = isScanningMissingInfo,
        currentStaffRole = currentStaffRole,
        effectiveRole = effectiveRole,
        previewRoleOverride = previewRoleOverride,
        permissions = permissions,
        isActualPrincipal = isActualPrincipal,
        previewTeacherMode = previewTeacherMode,
        roleAccessNotice = roleAccessNotice,
        isBusy = isBusy,
        attendanceIsSaving = attendanceIsSaving,
        academicIsBusy = academicIsBusy,
        commIsBusy = commIsBusy,
        approvalIsBusy = approvalIsBusy,
        advIsBusy = advIsBusy,
        dakshataIsBusy = dakshataIsBusy,
        staffDirIsBusy = staffDirIsBusy,
        studentSearchQuery = studentSearchQuery,
        selectedStudentClassFilter = selectedStudentClassFilter,
        selectedStudentSectionFilter = selectedStudentSectionFilter,
        accessibleBusRoutes = accessibleBusRoutes,
        classTeacherAssignments = classTeacherAssignments,
        attendanceDelegations = attendanceDelegations,
        teacherSubjectMappings = teacherSubjectMappings,
        timetableEntries = timetableEntries,
        teacherArrangements = teacherArrangements,
        officialWhatsAppGroups = officialWhatsAppGroups,
        schoolAnnouncements = schoolAnnouncements,
        roleScopedAnnouncements = roleScopedAnnouncements,
        activeEmergencyAlertExists = activeEmergencyAlertExists,
        dismissedAlertBannerIds = dismissedAlertBannerIds,
        ownRegistration = ownRegistration,
        allRegistrations = allRegistrations,
        pendingRegistrationsState = pendingRegistrationsState,
        pendingRegistrations = pendingRegistrations,
        approvedRegistrations = approvedRegistrations,
        rejectedRegistrations = rejectedRegistrations,
        approvalSummary = unifiedApprovalSummary,
        allRelevantNotifications = allRelevantNotifications,
        unreadApprovalNotificationsCount = unreadApprovalNotificationsCount,
        auditLogs = auditLogs,
        approvalStatusMessage = approvalStatusMessage,
        approvalErrorMessage = approvalErrorMessage,
        pendingCredentialsDispatch = pendingCredentialsDispatch,
        allTeacherGrants = allTeacherGrants,
        ownPermissionGrant = ownPermissionGrant,
        classTeacherConfirmations = classTeacherConfirmations,
        modificationAudits = modificationAudits,
        deliveryLogs = deliveryLogs,
        notificationTemplateConfig = notificationTemplateConfig,
        advStatusBanner = advStatusBanner,
        advErrorMessage = advErrorMessage,
        latestAppRelease = latestAppRelease,
        dismissedUpdateVersionCode = dismissedUpdateVersionCode,
        dakshataConfig = dakshataConfig,
        dakshataExams = dakshataExams,
        dakshataMarksSheets = dakshataMarksSheets,
        dakshataCompetencies = dakshataCompetencies,
        dakshataCompetencyRecords = dakshataCompetencyRecords,
        dakshataRemedialPlans = dakshataRemedialPlans,
        dakshataStatusMessage = dakshataStatusMessage,
        dakshataErrorMessage = dakshataErrorMessage,
        staffDirectoryRecords = staffDirectoryRecords,
        currentTeacherIdentity = currentTeacherIdentity,
        teacherAccessScope = teacherAccessScope,
        assignedGradeForUser = assignedGradeForUser,
        assignedSubjectsForTeacher = assignedSubjectsForTeacher,
        timetableTeacherDisplayName = timetableTeacherDisplayName,
        todayTimetableSnapshot = todayTimetableSnapshot,
        sessionDisplayName = sessionDisplayName,
        sessionEmail = sessionEmail,
        liveSchoolContext = liveSchoolContext,
        visibleTabs = visibleTabs,
        canMarkAnyClassAttendance = permissions.actingAsPrincipal || centralizedAccess.canMarkAnyClassAttendance,
        attendanceNotices = attendanceNotices,
        lowAttendanceIsBusy = lowAttendanceIsBusy,
        lowAttendanceStatusMessage = lowAttendanceStatusMessage,
        timetableConfig = timetableConfig,
        isSuperAdmin = currentStaffRole == StaffRole.SUPER_ADMIN ||
            authUser?.email?.trim().equals(com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL, ignoreCase = true),
        pratibhaParvExams = pratibhaParvExams,
        pratibhaParvLos = pratibhaParvLos,
        pratibhaParvSheets = pratibhaParvSheets,
        pratibhaParvRemedialPlans = pratibhaParvRemedialPlans,
        pratibhaParvIsBusy = pratibhaParvIsBusy,
        pratibhaParvStatusMessage = pratibhaParvStatusMessage,
        pratibhaParvErrorMessage = pratibhaParvErrorMessage,
        competencyMasterItems = competencyMasterItems,
        competencySchedules = competencySchedules,
        competencyAssessments = competencyAssessments,
        competencyWrittenTests = competencyWrittenTests,
        competencyRemedialPlans = competencyRemedialPlans,
        competencyIsBusy = competencyIsBusy,
        competencyStatusMessage = competencyStatusMessage,
        competencyErrorMessage = competencyErrorMessage,
        lessonPlans = lessonPlans,
        customSyllabusChapters = customSyllabusChapters,
        activeLessonPlan = activeLessonPlan,
        lessonPlanAiState = lessonPlanAiState,
        lessonPlanIsBusy = lessonPlanIsBusy,
        lessonPlanStatusMessage = lessonPlanStatusMessage,
        lessonPlanErrorMessage = lessonPlanErrorMessage,
        flnFrameworks = flnFrameworks,
        flnAssessments = flnAssessments,
        flnSupportRecords = flnSupportRecords,
        flnMaterialAiState = flnMaterialAiState,
        flnRemedialAiState = flnRemedialAiState,
        flnSavingStudentId = flnSavingStudentId,
        flnStatusMessage = flnStatusMessage,
        onExportAttendancePdf = { saveToDevice ->
            exportAttendancePdf(context, settings, overallSummary, saveToDevice, exportLaunchers.launchPdf) {
                viewModel.showMessage(it)
            }
        },
        onExportWeeklyAttendancePdf = { saveToDevice ->
            val weeklySummary = WeeklyAttendanceSummaryHelper.buildLast7DaysSummary(
                students = scopedStudents,
                attendanceRecords = scopedAttendanceRecords,
                anchorDateIso = selectedDateIso
            )
            exportWeeklyAttendancePdf(context, settings, weeklySummary, saveToDevice, exportLaunchers.launchPdf) {
                viewModel.showMessage(it)
            }
        },
        onExportIndividualStudentPdf = { student, saveToDevice ->
            val studentDocs = accessibleDocuments.filter { it.studentId == student.id }
            exportIndividualStudentPdf(
                context = context,
                settings = settings,
                student = student,
                attendanceRecords = attendanceRecords,
                documents = studentDocs,
                saveToDevice = saveToDevice,
                launchPdf = exportLaunchers.launchPdf
            ) {
                viewModel.showMessage(it)
            }
        },
        onOpenMonthlyPdfDialog = { y, m, cls, sec ->
            if (!permissions.canExportReports) {
                viewModel.showMessage("प्रिंसिपल द्वारा रिपोर्ट डाउनलोड/एक्सपोर्ट बंद किया गया है।")
            } else {
                val (dy, dm) = MonthlyAttendanceChartHelper.parseYearMonthFromIso(selectedDateIso)
                nav.monthlyPdfDialogRequest = MonthlyAttendancePdfDialogRequest(y ?: dy, m ?: dm, cls, sec)
            }
        },
        onExecuteMonthlyPdfAction = { report, action ->
            executeMonthlyPdfAction(context, report, action, nav, exportLaunchers.launchPdf) { viewModel.showMessage(it) }
        },
        onExecutePrintableAttendanceAction = { report, action ->
            executePrintableAttendanceAction(context, report, action, nav, exportLaunchers) { viewModel.showMessage(it) }
        },
        onExportStudents = { format, title, slug, list, saveToDevice ->
            executeStudentsExport(context, settings, format, title, slug, list, saveToDevice, exportLaunchers) {
                viewModel.showMessage(it)
            }
        },
        onExportBusRoute = { route, assigned, mRec, aRec, isPdf ->
            executeBusRouteExport(context, settings, selectedDateIso, route, assigned, mRec, aRec, isPdf) {
                viewModel.showMessage(it)
            }
        },
        onSaveArtifactPdf = exportLaunchers.launchPdf,
        onSaveArtifactCsv = exportLaunchers.launchCsv,
        onSaveArtifactPptx = exportLaunchers.launchPptx,
        onSaveArtifactPng = exportLaunchers.launchPng,
        onSaveArtifactDocx = exportLaunchers.launchDocx,
        onSaveArtifactExcel = exportLaunchers.launchExcel,
        duplicateStaffCount = duplicateStaffCount,
        unifiedTeachers = unifiedTeachers,
        lastStudentVerificationReport = lastStudentVerificationReport,
        isOnline = isOnline,
        pendingOfflineSyncCount = pendingOfflineSyncCount,
        isAutoSyncingOffline = isAutoSyncingOffline,
        onTriggerOfflineSyncNow = {
            val ownerId = centralSchoolOwnerId.orEmpty()
            if (ownerId.isNotBlank() && isOnline && !isAutoSyncingOffline) {
                scope.launch {
                    isAutoSyncingOffline = true
                    val res = runCatching {
                        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                        OfflineAutoSyncEngine.syncAllPending(
                            context = context,
                            offlineRepo = offlineCacheRepo,
                            schoolRepository = SchoolRepository(db),
                            staffManagementRepository = StaffManagementRepository(context),
                            dakshataRepository = DakshataRepository(context),
                            ownerId = ownerId,
                            authorizedUids = (settings.authorizedUids + ownerId + currentUserId).distinct(),
                            actorName = sessionDisplayName,
                            currentExamConfig = dakshataConfig
                        )
                    }.getOrNull()
                    isAutoSyncingOffline = false
                    if (res != null && (res.hasAnySynced || res.failedCount > 0)) {
                        snackbarHostState.showSnackbar(res.buildBilingualSummaryMessage())
                    }
                }
            }
        }
    )
}

@Composable
private fun ObserveWorkspaceSideEffects(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    LaunchedEffect(session.centralSchoolOwnerId, session.currentUserId, session.isActualPrincipal) {
        val approvedOwner = session.centralSchoolOwnerId.orEmpty()
        session.attendanceViewModel.setCentralSchoolOwnerId(session.centralSchoolOwnerId)
        session.teacherApprovalViewModel.bindSession(session.centralSchoolOwnerId, session.isActualPrincipal)
        if (approvedOwner.isNotBlank()) {
            session.academicViewModel.bindWorkspaceOwner(approvedOwner)
            session.communicationViewModel.bindWorkspaceOwner(approvedOwner)
            session.dakshataViewModel.bindCentralOwnerId(approvedOwner)
            session.staffManagementViewModel.bindCentralOwnerId(approvedOwner)
            session.lowAttendanceViewModel.bindOwner(approvedOwner)
            session.pratibhaParvViewModel.bindOwner(approvedOwner)
            session.competencyAssessmentViewModel.bindOwner(approvedOwner)
            session.lessonPlanViewModel.bindSession(
                ownerId = approvedOwner,
                currentUid = session.currentUserId,
                isPrincipalOrAdmin = session.isActualPrincipal || session.isSuperAdmin
            )
            session.flnViewModel.bindSession(approvedOwner)
            session.advancedAttendanceViewModel.bindSession(
                ownerId = approvedOwner,
                currentUid = session.currentUserId,
                isAdminOrPrincipal = session.isActualPrincipal
            )
        }
    }

    // Database-level enforcement: restricted roles ONLY issue Firestore student queries for their assigned class-sections
    LaunchedEffect(session.teacherAccessScope) {
        val scopedKeys = if (!session.teacherAccessScope.isRestrictedToAssignedClasses) {
            null
        } else {
            session.teacherAccessScope.allowedClasses.toList()
        }
        session.viewModel.bindStudentQueryScope(scopedKeys)
    }

    LaunchedEffect(session.ownRegistration?.accountStatus, session.isActualPrincipal) {
        val regStatus = session.ownRegistration?.statusEnum
        if (regStatus != null && session.workspaceAccessState !is WorkspaceAccessState.Loading) {
            val needsRefresh = when (session.workspaceAccessState) {
                is WorkspaceAccessState.NeedsSelfRegistration -> true
                is WorkspaceAccessState.NeedsImportedTeacherActivation -> false
                is WorkspaceAccessState.PendingApproval -> regStatus != AccountStatus.PENDING_APPROVAL
                is WorkspaceAccessState.Rejected -> regStatus != AccountStatus.REJECTED
                is WorkspaceAccessState.Inactive -> regStatus != AccountStatus.INACTIVE
                is WorkspaceAccessState.Approved -> !session.isActualPrincipal && regStatus != AccountStatus.APPROVED
                WorkspaceAccessState.Loading -> false
            }
            if (needsRefresh) session.viewModel.refreshWorkspaceAccess()
        }
    }

    LaunchedEffect(
        session.workspaceReady,
        session.visibleTabs,
        session.permissions.actingAsPrincipal,
        session.canMarkAnyClassAttendance,
        session.effectiveRole
    ) {
        if (session.workspaceReady && nav.currentTab !in session.visibleTabs) {
            nav.currentTab = session.visibleTabs.firstOrNull() ?: MainTab.DASHBOARD
        }
        // Real-time access revocation when an Admin/Principal demotes a user or revokes attendance permission
        if (session.workspaceReady) {
            val isAdminOnlyScreen = when (nav.subScreen) {
                SubScreen.RoleAndDocumentAccess,
                SubScreen.TeacherApprovalManagement,
                SubScreen.PrincipalAttendanceControl,
                SubScreen.UserRegistration,
                SubScreen.TeacherPermissions,
                is SubScreen.TeacherClassSubjectMapping,
                SubScreen.SchoolTimetableStudio,
                SubScreen.SectionEAuditAndFix,
                SubScreen.StaffBatchImport,
                SubScreen.AdminBusRoutes -> true
                else -> false
            }
            if (!session.permissions.actingAsPrincipal && isAdminOnlyScreen) {
                nav.subScreen = SubScreen.None
            }
            val isAttendanceOnlyScreen = when (nav.subScreen) {
                SubScreen.RecordSingleAttendance,
                SubScreen.QrAttendanceScanner,
                SubScreen.LowAttendanceAnalysis,
                is SubScreen.AttendanceNoticeManagement -> true
                else -> false
            }
            if (!session.canMarkAnyClassAttendance && !session.permissions.actingAsPrincipal && isAttendanceOnlyScreen) {
                nav.subScreen = SubScreen.None
            }
        }
    }

    LaunchedEffect(session.selectedDateIso) {
        session.attendanceViewModel.selectDate(session.selectedDateIso)
    }

    ObserveOfflineAutoSync(session)
    ObserveBundledTeacherAutoProvision(session)
    ObserveFirstLoginUserManual(session, nav)
    ObserveWorkspaceSnackbars(session)
    ObserveWorkspaceNotifications(session, nav)
}

@Composable
private fun ObserveFirstLoginUserManual(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    val userManualKey = remember(session.activeRegisteredSession?.userId, session.currentUserId) {
        session.activeRegisteredSession?.userId?.takeIf { it.isNotBlank() } ?: session.currentUserId
    }
    var checkedForKey by remember(userManualKey) { mutableStateOf(false) }

    LaunchedEffect(session.workspaceReady, userManualKey, checkedForKey) {
        if (!checkedForKey && session.workspaceReady && userManualKey.isNotBlank()) {
            checkedForKey = true
            val alreadySeen = runCatching {
                UserManualPreferenceStore.hasSeenFirstLoginManualOnce(session.context, userManualKey)
            }.getOrDefault(true)
            if (!alreadySeen && nav.subScreen == SubScreen.None) {
                nav.subScreen = SubScreen.UserManual(isFirstLoginPrompt = true)
            }
        }
    }
}

@Composable
private fun ObserveBundledTeacherAutoProvision(session: SchoolWorkspaceSession) {
    var hasProvisionedRoom by remember(session.currentUserId) { mutableStateOf(false) }
    var hasProvisionedCloud by remember(session.currentUserId, session.centralSchoolOwnerId) { mutableStateOf(false) }

    // 1. Hydrate Room offline cache with canonical IDs ONLY if Room does not yet have teachers
    LaunchedEffect(hasProvisionedRoom, session.centralSchoolOwnerId) {
        val ownerId = session.centralSchoolOwnerId.orEmpty()
        if (!hasProvisionedRoom && ownerId.isNotBlank()) {
            hasProvisionedRoom = true
            runCatching {
                val items = BundledTeacherStaffProvisioner.loadBundledTeacherItems(session.context)
                if (items.isNotEmpty() && session.staffDirectoryRecords.isEmpty()) {
                    val offlineRepo = OfflineSchoolCacheRepository(session.context)
                    offlineRepo.syncTeachersFromCloud(
                        items.map { item ->
                            item.staffRecord.copy(
                                id = StaffRecordDeduplicator.canonicalDocId(ownerId, item.employeeCode),
                                ownerId = ownerId
                            )
                        }
                    )
                }
            }
        }
    }

    // 2. When Principal/Admin is online with workspace ready, auto-deduplicate any existing
    //    duplicate /staff_records docs in Firestore AND provision only truly missing teachers
    //    against live Firestore data (never trusting an unloaded Compose list).
    LaunchedEffect(
        session.isActualPrincipal,
        session.workspaceReady,
        session.centralSchoolOwnerId,
        session.isOnline
    ) {
        val ownerId = session.centralSchoolOwnerId.orEmpty()
        if (
            !hasProvisionedCloud &&
            session.isActualPrincipal &&
            session.workspaceReady &&
            session.isOnline &&
            ownerId.isNotBlank()
        ) {
            hasProvisionedCloud = true
            BundledTeacherStaffProvisioner.provisionAllBundledTeachers(
                context = session.context,
                ownerId = ownerId,
                actorName = session.sessionDisplayName,
                isOnline = session.isOnline,
                existingStaffRecords = session.staffDirectoryRecords,
                existingRegisteredUsers = session.registeredUsers,
                existingRoleByEmail = session.settings.roleByEmail
            ).onSuccess { res ->
                if (res.hasNewChanges) {
                    val msg = buildString {
                        if (res.removedDuplicatesCount > 0) {
                            append("${res.removedDuplicatesCount} डुप्लिकेट शिक्षक एंट्री स्वतः साफ की गईं। ")
                        }
                        if (res.newlyRegisteredLoginAccounts > 0 || res.newlyAddedStaffDirectory > 0) {
                            append("अपलोडेड सूची से ${res.newlyRegisteredLoginAccounts} शिक्षक लॉगिन खाते व ${res.newlyAddedStaffDirectory} स्टाफ रिकॉर्ड जोड़े गए।")
                        } else if (res.removedDuplicatesCount > 0) {
                            append("सभी शिक्षक अब यूनिक हैं।")
                        }
                    }
                    session.snackbarHostState.showSnackbar(msg)
                }
            }
        }
    }

    // 3. Auto-sync the verified 2,399-student master CSV once for Principal/Admin so all
    //    existing students get updated Gender, Section (A–F), Class (LKG–12), DOB, Category,
    //    Blood Group, Parents, Address, Samagra & UDISE Status, and missing students are added.
    var hasTriggeredMasterStudentSync by remember(session.centralSchoolOwnerId) { mutableStateOf(false) }
    LaunchedEffect(
        session.isActualPrincipal,
        session.workspaceReady,
        session.centralSchoolOwnerId,
        session.isOnline
    ) {
        val ownerId = session.centralSchoolOwnerId.orEmpty()
        if (
            !hasTriggeredMasterStudentSync &&
            session.isActualPrincipal &&
            session.workspaceReady &&
            session.isOnline &&
            ownerId.isNotBlank() &&
            !com.example.util.BundledStudentMasterProvisioner.hasCompletedAutoSync(session.context, ownerId)
        ) {
            hasTriggeredMasterStudentSync = true
            session.viewModel.syncBundledMasterStudents(
                context = session.context,
                attendanceRecords = session.attendanceRecords,
                dakshataMarksSheets = session.dakshataMarksSheets,
                dakshataCompetencyRecords = session.dakshataCompetencyRecords,
                dakshataRemedialPlans = session.dakshataRemedialPlans,
                silentIfNoChanges = true
            )
        }
    }
}

@Composable
private fun ObserveOfflineAutoSync(session: SchoolWorkspaceSession) {
    val offlineCacheRepo = remember(session.context) {
        OfflineSchoolCacheRepository(session.context)
    }

    LaunchedEffect(session.students, session.dakshataConfig.academicSession) {
        if (session.students.isNotEmpty()) {
            runCatching {
                offlineCacheRepo.syncStudentsFromCloud(
                    students = session.students,
                    academicSession = session.dakshataConfig.academicSession.ifBlank { "2026-27" }
                )
            }
        }
    }
    LaunchedEffect(session.staffDirectoryRecords) {
        if (session.staffDirectoryRecords.isNotEmpty()) {
            runCatching {
                offlineCacheRepo.syncTeachersFromCloud(session.staffDirectoryRecords)
            }
        }
    }
    LaunchedEffect(session.dakshataConfig) {
        runCatching {
            offlineCacheRepo.syncSubjectsFromExamConfig(session.dakshataConfig)
        }
    }
    LaunchedEffect(
        session.staffProfile,
        session.activeRegisteredSession,
        session.workspaceAccessState,
        session.currentUserId
    ) {
        runCatching {
            val activeReg = session.activeRegisteredSession
            val profile = session.staffProfile
            val localState = when (session.workspaceAccessState) {
                is WorkspaceAccessState.Approved -> LocalAuthState.AUTHENTICATED
                is WorkspaceAccessState.PendingApproval -> LocalAuthState.PENDING_APPROVAL
                is WorkspaceAccessState.Rejected -> LocalAuthState.REJECTED
                is WorkspaceAccessState.Inactive -> LocalAuthState.INACTIVE
                is WorkspaceAccessState.NeedsSelfRegistration -> LocalAuthState.PENDING_APPROVAL
                is WorkspaceAccessState.NeedsImportedTeacherActivation -> LocalAuthState.PENDING_APPROVAL
                WorkspaceAccessState.Loading -> LocalAuthState.AUTHENTICATED
            }
            when {
                activeReg != null -> offlineCacheRepo.recordAuthenticatedRegisteredSession(
                    registeredUser = activeReg,
                    authUid = session.currentUserId
                )
                profile != null -> offlineCacheRepo.recordAuthenticatedStaffSession(
                    profile = profile,
                    authState = localState,
                    authProvider = "GOOGLE"
                )
            }
        }
    }
    LaunchedEffect(session.schoolStaffProfiles) {
        if (session.schoolStaffProfiles.isNotEmpty()) {
            runCatching {
                offlineCacheRepo.syncStaffProfilesFromCloud(session.schoolStaffProfiles)
            }
        }
    }
    LaunchedEffect(session.registeredUsers) {
        if (session.registeredUsers.isNotEmpty()) {
            runCatching {
                offlineCacheRepo.syncRegisteredUsersFromCloud(session.registeredUsers)
            }
        }
    }

    // Automatically push pending offline Room edits to Firestore as soon as connectivity returns
    LaunchedEffect(
        session.isOnline,
        session.pendingOfflineSyncCount,
        session.centralSchoolOwnerId
    ) {
        val ownerId = session.centralSchoolOwnerId.orEmpty()
        if (session.isOnline && session.pendingOfflineSyncCount > 0 && ownerId.isNotBlank()) {
            session.onTriggerOfflineSyncNow()
        }
    }
}

@Composable
private fun ObserveWorkspaceSnackbars(session: SchoolWorkspaceSession) {
    val statusMessage by session.viewModel.statusMessage.collectAsStateWithLifecycle()
    val attendanceStatusMessage by session.attendanceViewModel.statusMessage.collectAsStateWithLifecycle()
    val academicStatusMessage by session.academicViewModel.statusMessage.collectAsStateWithLifecycle()
    val commStatusMessage by session.communicationViewModel.statusMessage.collectAsStateWithLifecycle()
    val staffDirStatusMessage by session.staffManagementViewModel.statusMessage.collectAsStateWithLifecycle()
    val staffDirErrorMessage by session.staffManagementViewModel.errorMessage.collectAsStateWithLifecycle()

    LaunchedEffect(statusMessage) {
        statusMessage?.let { session.snackbarHostState.showSnackbar(it); session.viewModel.clearStatusMessage() }
    }
    LaunchedEffect(attendanceStatusMessage) {
        attendanceStatusMessage?.let { session.snackbarHostState.showSnackbar(it); session.attendanceViewModel.clearStatusMessage() }
    }
    LaunchedEffect(academicStatusMessage) {
        academicStatusMessage?.let { session.snackbarHostState.showSnackbar(it); session.academicViewModel.clearStatusMessage() }
    }
    LaunchedEffect(commStatusMessage) {
        commStatusMessage?.let { session.snackbarHostState.showSnackbar(it); session.communicationViewModel.clearStatusMessage() }
    }
    LaunchedEffect(session.approvalStatusMessage) {
        session.approvalStatusMessage?.let { session.snackbarHostState.showSnackbar(it); session.teacherApprovalViewModel.clearMessages() }
    }
    LaunchedEffect(session.approvalErrorMessage) {
        session.approvalErrorMessage?.let { session.snackbarHostState.showSnackbar(it); session.teacherApprovalViewModel.clearMessages() }
    }
    LaunchedEffect(session.advStatusBanner) {
        session.advStatusBanner?.let { session.snackbarHostState.showSnackbar(it); session.advancedAttendanceViewModel.clearMessages() }
    }
    LaunchedEffect(session.advErrorMessage) {
        session.advErrorMessage?.let { session.snackbarHostState.showSnackbar(it); session.advancedAttendanceViewModel.clearMessages() }
    }
    LaunchedEffect(staffDirStatusMessage) {
        staffDirStatusMessage?.let { session.snackbarHostState.showSnackbar(it); session.staffManagementViewModel.clearFeedback() }
    }
    LaunchedEffect(staffDirErrorMessage) {
        staffDirErrorMessage?.let { session.snackbarHostState.showSnackbar(it); session.staffManagementViewModel.clearFeedback() }
    }
}

@Composable
private fun ObserveWorkspaceNotifications(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    val todaysBirthdays: List<BirthdayCelebrant> = remember(session.birthdayCelebrants) {
        session.birthdayCelebrants.filter { it.isToday }
    }
    var requestedNotificationPerm by remember { mutableStateOf(false) }
    var seenAnnouncementIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var announcementsBaselineReady by remember { mutableStateOf(false) }
    var pendingNotificationAlert by remember { mutableStateOf<SchoolAnnouncement?>(null) }

    LaunchedEffect(session.workspaceReady) {
        val activity = session.context as? MainActivity
        if (session.workspaceReady && activity?.intent?.getBooleanExtra(BirthdayHelper.EXTRA_OPEN_BIRTHDAY_TAB, false) == true) {
            activity.intent.removeExtra(BirthdayHelper.EXTRA_OPEN_BIRTHDAY_TAB)
            if (MainTab.BIRTHDAYS in session.visibleTabs) {
                nav.currentTab = MainTab.BIRTHDAYS
            }
        }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (todaysBirthdays.isNotEmpty()) {
                BirthdayHelper.postBirthdayNotificationIfPermitted(session.context, todaysBirthdays)
            }
            pendingNotificationAlert?.let { alert ->
                CommunicationBroadcastHelper.postUrgentAlertNotificationIfPermitted(session.context, alert)
                pendingNotificationAlert = null
            }
        }
    }

    LaunchedEffect(todaysBirthdays, session.pendingOfflineSyncCount) {
        if (todaysBirthdays.isNotEmpty() || session.pendingOfflineSyncCount > 0) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasPerm = ContextCompat.checkSelfPermission(
                    session.context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPerm && todaysBirthdays.isNotEmpty()) {
                    BirthdayHelper.postBirthdayNotificationIfPermitted(session.context, todaysBirthdays)
                } else if (!hasPerm && !requestedNotificationPerm) {
                    requestedNotificationPerm = true
                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else if (todaysBirthdays.isNotEmpty()) {
                BirthdayHelper.postBirthdayNotificationIfPermitted(session.context, todaysBirthdays)
            }
        }
    }

    LaunchedEffect(session.roleScopedAnnouncements) {
        val currentIds = session.roleScopedAnnouncements.map { it.id }.filter { it.isNotBlank() }.toSet()
        if (!announcementsBaselineReady) {
            seenAnnouncementIds = currentIds
            announcementsBaselineReady = true
            return@LaunchedEffect
        }
        val newlyArrived = CommunicationBroadcastHelper.findNewlyArrivedAlerts(
            previousIds = seenAnnouncementIds,
            currentAnnouncements = session.roleScopedAnnouncements,
            currentUserUid = session.currentUserId
        )
        seenAnnouncementIds = seenAnnouncementIds + currentIds
        if (newlyArrived.isNotEmpty()) {
            val topNew = newlyArrived.first()
            if (topNew.priorityEnum == AnnouncementPriority.EMERGENCY) {
                nav.incomingEmergencyAlert = topNew
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val hasPerm = ContextCompat.checkSelfPermission(
                    session.context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) {
                    newlyArrived.forEach {
                        CommunicationBroadcastHelper.postUrgentAlertNotificationIfPermitted(session.context, it)
                    }
                } else if (!requestedNotificationPerm) {
                    requestedNotificationPerm = true
                    pendingNotificationAlert = topNew
                    notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                newlyArrived.forEach {
                    CommunicationBroadcastHelper.postUrgentAlertNotificationIfPermitted(session.context, it)
                }
            }
        }
    }
}

private fun resolveVisibleTabs(
    permissions: com.example.data.model.EffectivePermissions,
    effectiveRole: StaffRole,
    settings: SchoolSettings,
    canMarkAnyClassAttendance: Boolean = true
): List<MainTab> = when {
    permissions.isTransportOnlyUser -> listOf(MainTab.TRANSPORT, MainTab.BIRTHDAYS, MainTab.ADMIN)
    permissions.actingAsPrincipal -> listOf(
        MainTab.DASHBOARD, MainTab.ATTENDANCE, MainTab.STUDENTS, MainTab.BIRTHDAYS, MainTab.TRANSPORT, MainTab.REPORTS, MainTab.ADMIN
    )
    effectiveRole == StaffRole.TEACHER -> buildList {
        add(MainTab.DASHBOARD)
        if (canMarkAnyClassAttendance) add(MainTab.ATTENDANCE)
        add(MainTab.STUDENTS)
        add(MainTab.BIRTHDAYS)
        add(MainTab.TRANSPORT)
        add(MainTab.REPORTS)
        add(MainTab.ADMIN)
    }
    effectiveRole == StaffRole.REPORT_VIEWER -> listOf(MainTab.REPORTS, MainTab.BIRTHDAYS, MainTab.ADMIN)
    effectiveRole == StaffRole.COMPUTER_OPERATOR -> buildList {
        add(MainTab.DASHBOARD)
        add(MainTab.STUDENTS)
        if (canMarkAnyClassAttendance) add(MainTab.ATTENDANCE)
        add(MainTab.BIRTHDAYS)
        add(MainTab.REPORTS)
        add(MainTab.ADMIN)
    }
    effectiveRole == StaffRole.STAFF -> buildList {
        add(MainTab.DASHBOARD)
        add(MainTab.TIMETABLE)
        if (permissions.canViewAttendance) add(MainTab.ATTENDANCE)
        if (settings.staffCanViewStudents) add(MainTab.STUDENTS)
        add(MainTab.BIRTHDAYS)
        if (permissions.canExportReports) add(MainTab.REPORTS)
        add(MainTab.ADMIN)
    }
    else -> buildList {
        add(MainTab.DASHBOARD)
        add(MainTab.TIMETABLE)
        if (permissions.canViewAttendance) add(MainTab.ATTENDANCE)
        add(MainTab.STUDENTS)
        add(MainTab.BIRTHDAYS)
        add(MainTab.ADMIN)
    }
}

private fun exportAttendancePdf(
    context: Context,
    settings: SchoolSettings,
    summary: com.example.data.model.OverallAttendanceSummary,
    saveToDevice: Boolean,
    launchPdf: (ExportedArtifact) -> Unit,
    onMessage: (String) -> Unit
) {
    val schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI }
    ExportManager.generateAttendanceReportPdf(
        context = context,
        schoolName = schoolName,
        summary = summary
    ).onSuccess { artifact ->
        if (saveToDevice) {
            launchPdf(artifact)
        } else {
            ExportManager.shareExportedFile(
                context = context,
                artifact = artifact,
                shareText = "$schoolName — दैनिक उपस्थिति रिपोर्ट (${summary.dateIso}) | उपस्थित: ${summary.totalPresent}/${summary.totalEnrolled}"
            )
            onMessage("उपस्थिति PDF रिपोर्ट शेयर करने के लिए तैयार है: ${artifact.displayName}")
        }
    }.onFailure { err ->
        onMessage("PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
    }
}

private fun exportWeeklyAttendancePdf(
    context: Context,
    settings: SchoolSettings,
    summary: com.example.util.WeeklyAttendanceSummary,
    saveToDevice: Boolean,
    launchPdf: (ExportedArtifact) -> Unit,
    onMessage: (String) -> Unit
) {
    val schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI }
    PrincipalPdfReportGenerator.generateWeeklyAttendanceReportPdf(
        context = context,
        schoolName = schoolName,
        summary = summary
    ).onSuccess { artifact ->
        if (saveToDevice) {
            launchPdf(artifact)
        } else {
            ExportManager.shareExportedFile(
                context = context,
                artifact = artifact,
                shareText = "$schoolName — साप्ताहिक उपस्थिति सारांश PDF (${summary.startDateIso} से ${summary.endDateIso})"
            )
            onMessage("साप्ताहिक उपस्थिति PDF शेयर करने के लिए तैयार है: ${artifact.displayName}")
        }
    }.onFailure { err ->
        onMessage("साप्ताहिक PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
    }
}

private fun exportIndividualStudentPdf(
    context: Context,
    settings: SchoolSettings,
    student: Student,
    attendanceRecords: List<com.example.data.model.AttendanceRecord>,
    documents: List<com.example.data.model.StudentDocument>,
    saveToDevice: Boolean,
    launchPdf: (ExportedArtifact) -> Unit,
    onMessage: (String) -> Unit
) {
    val schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI }
    PrincipalPdfReportGenerator.generateIndividualStudentReportPdf(
        context = context,
        schoolName = schoolName,
        student = student,
        attendanceRecords = attendanceRecords,
        documents = documents
    ).onSuccess { artifact ->
        if (saveToDevice) {
            launchPdf(artifact)
        } else {
            ExportManager.shareExportedFile(
                context = context,
                artifact = artifact,
                shareText = "$schoolName — विद्यार्थी रिपोर्ट PDF: ${student.name} (कक्षा ${student.className}-${student.section})"
            )
            onMessage("${student.name} की PDF रिपोर्ट शेयर करने के लिए तैयार है।")
        }
    }.onFailure { err ->
        onMessage("विद्यार्थी PDF रिपोर्ट बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
    }
}

private fun executeMonthlyPdfAction(
    context: Context,
    report: MonthlyPdfReportData,
    action: MonthlyPdfExportAction,
    nav: SchoolUiNavState,
    launchPdf: (ExportedArtifact) -> Unit,
    onMessage: (String) -> Unit
) {
    MonthlyAttendancePdfHelper.generateMonthlyAttendancePdf(context, report)
        .onSuccess { artifact ->
            nav.monthlyPdfDialogRequest = null
            when (action) {
                MonthlyPdfExportAction.DOWNLOAD_TO_DEVICE -> launchPdf(artifact)
                MonthlyPdfExportAction.SHARE -> {
                    ExportManager.shareExportedFile(context, artifact)
                    onMessage("मासिक उपस्थिति PDF तैयार है: ${artifact.displayName}")
                }
                MonthlyPdfExportAction.PREVIEW -> {
                    ExportManager.openPdfPreview(context, artifact)
                    onMessage("मासिक उपस्थिति PDF प्रीव्यू खुल रहा है: ${artifact.displayName}")
                }
            }
        }
        .onFailure { err ->
            onMessage("मासिक PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
        }
}

private fun executePrintableAttendanceAction(
    context: Context,
    report: PrintableAttendanceReportData,
    action: PrintableOutputAction,
    nav: SchoolUiNavState,
    launchers: SafExportLaunchers,
    onMessage: (String) -> Unit
) {
    when (action) {
        PrintableOutputAction.PRINT_DIRECT -> {
            AttendancePrintManager.generatePrintableAttendancePdf(context, report)
                .onSuccess { artifact ->
                    AttendancePrintManager.printPdfArtifact(context, artifact, report.fileSlug)
                        .onSuccess {
                            nav.attendancePrintDialogRequest = null
                            onMessage("प्रिंट डायलॉग खुल गया: ${artifact.displayName}")
                        }
                        .onFailure { err -> onMessage("प्रिंट त्रुटि: ${err.localizedMessage ?: "अज्ञात"}") }
                }
                .onFailure { err -> onMessage("प्रिंट PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}") }
        }
        PrintableOutputAction.PDF_PREVIEW_SHARE -> {
            AttendancePrintManager.generatePrintableAttendancePdf(context, report)
                .onSuccess { artifact ->
                    nav.attendancePrintDialogRequest = null
                    ExportManager.openPdfPreview(context, artifact)
                    onMessage("प्रिंटेबल PDF तैयार है: ${artifact.displayName}")
                }
                .onFailure { err -> onMessage("PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}") }
        }
        PrintableOutputAction.SAVE_PDF -> {
            AttendancePrintManager.generatePrintableAttendancePdf(context, report)
                .onSuccess { artifact ->
                    nav.attendancePrintDialogRequest = null
                    launchers.launchPdf(artifact)
                }
                .onFailure { err -> onMessage("PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}") }
        }
        PrintableOutputAction.HTML_PRINT_SHEET -> {
            AttendancePrintManager.generatePrintableAttendanceHtml(context, report)
                .onSuccess { artifact ->
                    nav.attendancePrintDialogRequest = null
                    ExportManager.shareExportedFile(context, artifact)
                    onMessage("प्रिंटेबल HTML शीट तैयार है: ${artifact.displayName}")
                }
                .onFailure { err -> onMessage("HTML बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}") }
        }
        PrintableOutputAction.SAVE_HTML -> {
            AttendancePrintManager.generatePrintableAttendanceHtml(context, report)
                .onSuccess { artifact ->
                    nav.attendancePrintDialogRequest = null
                    launchers.launchHtml(artifact)
                }
                .onFailure { err -> onMessage("HTML बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}") }
        }
        PrintableOutputAction.CSV_EXPORT -> {
            AttendancePrintManager.generatePrintableAttendanceCsv(context, report)
                .onSuccess { artifact ->
                    nav.attendancePrintDialogRequest = null
                    ExportManager.shareExportedFile(context, artifact)
                    onMessage("उपस्थिति CSV तैयार है: ${artifact.displayName}")
                }
                .onFailure { err -> onMessage("CSV बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}") }
        }
        PrintableOutputAction.SAVE_CSV -> {
            AttendancePrintManager.generatePrintableAttendanceCsv(context, report)
                .onSuccess { artifact ->
                    nav.attendancePrintDialogRequest = null
                    launchers.launchCsv(artifact)
                }
                .onFailure { err -> onMessage("CSV बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}") }
        }
    }
}

private fun executeStudentsExport(
    context: Context,
    settings: SchoolSettings,
    format: ExportFormat,
    title: String,
    slug: String,
    list: List<Student>,
    saveToDevice: Boolean,
    launchers: SafExportLaunchers,
    onMessage: (String) -> Unit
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
            when (format) {
                ExportFormat.PDF -> launchers.launchPdf(artifact)
                ExportFormat.EXCEL -> launchers.launchExcel(artifact)
                ExportFormat.CSV -> launchers.launchCsv(artifact)
            }
        } else {
            ExportManager.shareExportedFile(
                context = context,
                artifact = artifact,
                shareText = "${settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI }} — $title (${list.size} विद्यार्थी)"
            )
            onMessage("${format.label} रिपोर्ट शेयर करने के लिए तैयार है: ${artifact.displayName}")
        }
    }.onFailure { err ->
        onMessage("एक्सपोर्ट त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
    }
}

private fun executeBusRouteExport(
    context: Context,
    settings: SchoolSettings,
    selectedDateIso: String,
    route: BusRoute,
    assignedStudents: List<Student>,
    morningRecord: TransportAttendanceRecord?,
    afternoonRecord: TransportAttendanceRecord?,
    isPdf: Boolean,
    onMessage: (String) -> Unit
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
        if (isPdf) ExportManager.openPdfPreview(context, artifact)
        else ExportManager.shareExportedFile(context, artifact)
        onMessage("रूट '${route.routeNo}' रिपोर्ट तैयार है: ${artifact.displayName}")
    }.onFailure { err ->
        onMessage("रूट रिपोर्ट त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
    }
}
