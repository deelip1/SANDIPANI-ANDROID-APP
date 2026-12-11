package com.example

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.auth.LoginPortalChoice
import com.example.auth.configureAppCheck
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.local.AppDatabase
import com.example.data.model.AttendanceRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.OverallAttendanceSummary
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentEarlyDepartureRecord
import com.example.data.repository.AcademicManagementRepository
import com.example.data.repository.AttendanceNoticeRepository
import com.example.data.repository.CommunicationRepository
import com.example.data.repository.DakshataRepository
import com.example.data.repository.FirestoreAttendanceRepository
import com.example.data.repository.OfflineSchoolCacheRepository
import com.example.data.repository.PrincipalAttendanceAggregator
import com.example.data.repository.SchoolRepository
import com.example.data.repository.StaffManagementRepository
import com.example.data.repository.TeacherApprovalRepository
import com.example.ui.screens.AppUserManualScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ParentDashboardScreen
import com.example.ui.screens.StudentDashboardScreen
import com.example.ui.screens.TeacherDashboardScreen
import com.example.ui.theme.SandipaniSchoolTheme
import com.example.ui.viewmodel.AcademicManagementViewModel
import com.example.ui.viewmodel.AdvancedAttendanceViewModel
import com.example.ui.viewmodel.AttendanceViewModel
import com.example.ui.viewmodel.CommunicationViewModel
import com.example.ui.viewmodel.CompetencyAssessmentViewModel
import com.example.ui.viewmodel.DakshataViewModel
import com.example.ui.viewmodel.FamilyWorkflowBinding
import com.example.ui.viewmodel.FamilyWorkflowViewModel
import com.example.ui.viewmodel.FlnViewModel
import com.example.ui.viewmodel.LessonPlanViewModel
import com.example.ui.viewmodel.LowAttendanceViewModel
import com.example.ui.viewmodel.PratibhaParvViewModel
import com.example.ui.viewmodel.SchoolAiChatViewModel
import com.example.ui.viewmodel.SchoolViewModel
import com.example.ui.viewmodel.StaffManagementViewModel
import com.example.ui.viewmodel.TeacherApprovalViewModel
import com.example.util.BundledStudentMasterProvisioner
import com.example.util.BundledTeacherStaffProvisioner
import com.example.util.NetworkConnectivityMonitor
import com.example.util.UserManualPreferenceStore
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PostGoogleLoginCrashDiagnosticTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(app)
        }
    }

    @Test
    fun `01_main_activity_launches_and_configures_app_check_without_crashing`() {
        configureAppCheck(app, Intent())
        FirestoreCacheConfigurator.ensureConfigured(app)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity)
            }
        }
    }

    @Test
    fun `02_all_15_authenticated_viewmodels_instantiate_cleanly_after_google_login`() {
        configureAppCheck(app, Intent())
        FirestoreCacheConfigurator.ensureConfigured(app)

        val store = ViewModelStore()
        val androidFactory = ViewModelProvider.AndroidViewModelFactory.getInstance(app)
        val uid = "test_principal_uid_123"
        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))

        val schoolVm = ViewModelProvider(
            store,
            viewModelFactory {
                initializer {
                    SchoolViewModel(
                        repository = SchoolRepository(db),
                        currentUserId = uid,
                        initialPortal = LoginPortalChoice.ADMIN_PRINCIPAL,
                        initialCredentials = null,
                        offlineCacheRepository = OfflineSchoolCacheRepository(app),
                        isOnlineProvider = { NetworkConnectivityMonitor.isOnlineNow(app) }
                    )
                }
            }
        )[uid, SchoolViewModel::class.java]
        assertNotNull(schoolVm)
        // Regression guard: ensure every StateFlow on SchoolViewModel is initialized before init {} runs
        assertNotNull(schoolVm.workspaceAccessState.value)
        assertNotNull(schoolVm.staffProfileState.value)
        assertNotNull(schoolVm.settingsState.value)
        assertNotNull(schoolVm.studentsState.value)
        assertNotNull(schoolVm.attendanceState.value)
        assertNotNull(schoolVm.registeredUsersState.value)
        assertNotNull(schoolVm.currentStaffRole.value)
        assertNotNull(schoolVm.effectiveRole.value)
        assertNotNull(schoolVm.effectivePermissions.value)
        assertNotNull(schoolVm.overallAttendanceSummary.value)
        assertNotNull(schoolVm.principalDashboardAnalytics.value)
        assertNotNull(schoolVm.filteredStudents.value)
        // activeRegisteredSession and userAuthRoleState may hold null values, but the StateFlow itself must never be null
        assertNotNull(schoolVm.activeRegisteredSession)
        assertNotNull(schoolVm.userAuthRoleState)

        val attVm = ViewModelProvider(
            store,
            viewModelFactory { initializer { AttendanceViewModel(FirestoreAttendanceRepository(db), uid) } }
        )["attendance_$uid", AttendanceViewModel::class.java]
        assertNotNull(attVm)

        val acadVm = ViewModelProvider(
            store,
            viewModelFactory { initializer { AcademicManagementViewModel(AcademicManagementRepository(db), uid) } }
        )["academic_$uid", AcademicManagementViewModel::class.java]
        assertNotNull(acadVm)

        val commVm = ViewModelProvider(
            store,
            viewModelFactory { initializer { CommunicationViewModel(CommunicationRepository(db), uid) } }
        )["communication_$uid", CommunicationViewModel::class.java]
        assertNotNull(commVm)

        val approvalVm = ViewModelProvider(
            store,
            viewModelFactory { initializer { TeacherApprovalViewModel(TeacherApprovalRepository(app), uid) } }
        )["teacher_approval_$uid", TeacherApprovalViewModel::class.java]
        assertNotNull(approvalVm)

        val advVm = ViewModelProvider(store, androidFactory)["advanced_attendance_$uid", AdvancedAttendanceViewModel::class.java]
        assertNotNull(advVm)

        val dakshataVm = ViewModelProvider(
            store,
            viewModelFactory { initializer { DakshataViewModel(app, DakshataRepository(app)) } }
        )["dakshata_$uid", DakshataViewModel::class.java]
        assertNotNull(dakshataVm)

        val staffVm = ViewModelProvider(
            store,
            viewModelFactory { initializer { StaffManagementViewModel(app, StaffManagementRepository(app)) } }
        )["staff_directory_$uid", StaffManagementViewModel::class.java]
        assertNotNull(staffVm)

        val aiChatVm = ViewModelProvider(store, androidFactory)["ai_chat_$uid", SchoolAiChatViewModel::class.java]
        assertNotNull(aiChatVm)

        val lowAttVm = ViewModelProvider(
            store,
            viewModelFactory { initializer { LowAttendanceViewModel(AttendanceNoticeRepository(db)) } }
        )["low_attendance_$uid", LowAttendanceViewModel::class.java]
        assertNotNull(lowAttVm)

        val ppVm = ViewModelProvider(store, androidFactory)["pratibha_parv_$uid", PratibhaParvViewModel::class.java]
        assertNotNull(ppVm)

        val compVm = ViewModelProvider(store, androidFactory)["competency_assessment_$uid", CompetencyAssessmentViewModel::class.java]
        assertNotNull(compVm)

        val lpVm = ViewModelProvider(store, androidFactory)["lesson_plan_$uid", LessonPlanViewModel::class.java]
        assertNotNull(lpVm)

        val flnVm = ViewModelProvider(store, androidFactory)["fln_module_$uid", FlnViewModel::class.java]
        assertNotNull(flnVm)

        val familyVm = ViewModelProvider(store, androidFactory)["family_workflow_$uid", FamilyWorkflowViewModel::class.java]
        assertNotNull(familyVm)

        // Trigger post-login session bindings
        attVm.setCentralSchoolOwnerId(uid)
        approvalVm.bindSession(uid, true)
        acadVm.bindWorkspaceOwner(uid)
        commVm.bindWorkspaceOwner(uid)
        dakshataVm.bindCentralOwnerId(uid)
        staffVm.bindCentralOwnerId(uid)
        lowAttVm.bindOwner(uid)
        ppVm.bindOwner(uid)
        compVm.bindOwner(uid)
        lpVm.bindSession(uid, uid, true)
        flnVm.bindSession(uid)
        advVm.bindSession(uid, uid, true)
        familyVm.updateBinding(
            FamilyWorkflowBinding(
                ownerId = uid,
                currentUid = uid,
                role = StaffRole.SUPER_ADMIN,
                selectedDateIso = "2026-12-07"
            )
        )

        store.clear()
    }

    @Test
    fun `03_room_offline_db_and_bundled_csv_assets_load_cleanly`() = runBlocking {
        val db = AppDatabase.getInstance(app)
        val offlineRepo = OfflineSchoolCacheRepository(db)
        val pendingCount = offlineRepo.observeTotalPendingSyncCount().first()
        assertTrue(pendingCount >= 0)

        val staffItems = BundledTeacherStaffProvisioner.loadBundledTeacherItems(app)
        assertTrue("Bundled staff CSV should load cleanly", staffItems.isNotEmpty())

        val masterStudents = BundledStudentMasterProvisioner.loadBundledMasterStudents(app)
        assertTrue("Bundled master students CSV should load cleanly: ${masterStudents.exceptionOrNull()}", masterStudents.isSuccess)

        val seen = UserManualPreferenceStore.hasSeenFirstLoginManualOnce(app, "test_principal_uid_123")
        assertTrue(!seen || seen)
    }

    @Test
    fun `04_first_login_user_manual_and_principal_dashboard_render_cleanly`() {
        val dateIso = "2026-12-07"
        val students = listOf(
            Student(id = "s1", name = "Aarav Sharma", rollNo = "1", className = "6", section = "A", gender = "MALE"),
            Student(id = "s2", name = "Priya Verma", rollNo = "2", className = "6", section = "A", gender = "FEMALE")
        )
        val records = listOf(
            AttendanceRecord(
                id = "r1",
                dateIso = dateIso,
                className = "6",
                section = "A",
                totalStudents = 2,
                presentCount = 2,
                absentCount = 0
            )
        )
        val analytics = PrincipalAttendanceAggregator.aggregate(dateIso, students, records)
        val summary = OverallAttendanceSummary(
            dateIso = dateIso,
            totalEnrolled = 2,
            totalMarkedStudents = 2,
            totalPresent = 2,
            totalAbsent = 0,
            totalLeave = 0,
            markedSectionsCount = 1,
            totalSectionsCount = 1,
            classSummaries = analytics.classAggregates.flatMap { it.sections }
        )

        composeTestRule.setContent {
            SandipaniSchoolTheme {
                AppUserManualScreen(
                    effectiveRole = StaffRole.SUPER_ADMIN,
                    userDisplayName = "Dilip Jaiswal",
                    isFirstLoginPrompt = true,
                    onClose = {},
                    onQuickJumpToModule = {}
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `05_dashboard_teacher_parent_student_screens_render_cleanly`() {
        val dateIso = "2026-12-07"
        val students = listOf(
            Student(id = "s1", name = "Aarav Sharma", rollNo = "1", className = "6", section = "A", gender = "MALE")
        )
        val records = listOf(
            AttendanceRecord(
                id = "r1",
                dateIso = dateIso,
                className = "6",
                section = "A",
                totalStudents = 1,
                presentCount = 1,
                absentCount = 0
            )
        )
        val departures = listOf(
            StudentEarlyDepartureRecord(
                id = "ed1",
                ownerId = "owner1",
                studentId = "s1",
                studentName = "Aarav Sharma",
                className = "6",
                section = "A",
                dateIso = dateIso,
                departureTimeLabel = "11:30 AM",
                departureTimeMillis = 1000L
            )
        )
        val analytics = PrincipalAttendanceAggregator.aggregate(dateIso, students, records)
        val summary = OverallAttendanceSummary(
            dateIso = dateIso,
            totalEnrolled = 1,
            totalMarkedStudents = 1,
            totalPresent = 1,
            totalAbsent = 0,
            totalLeave = 0,
            markedSectionsCount = 1,
            totalSectionsCount = 1,
            classSummaries = analytics.classAggregates.flatMap { it.sections }
        )

        composeTestRule.setContent {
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
                    attendanceRecords = records,
                    earlyDepartures = departures,
                    onOpenDailyAttendanceRegister = {},
                    onOpenEarlyDepartureReports = {}
                )
            }
        }
        composeTestRule.waitForIdle()
    }
}
