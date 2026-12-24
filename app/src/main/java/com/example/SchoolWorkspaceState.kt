package com.example

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import com.example.auth.LoginPortalChoice
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppNotification
import com.example.data.model.AppReleaseInfo
import com.example.data.model.ApprovalCredentialsDispatch
import com.example.data.model.AttendanceDelegation
import com.example.data.model.AttendanceModificationAudit
import com.example.data.model.AttendanceRecord
import com.example.data.model.AuditLog
import com.example.data.model.BusGpsDevice
import com.example.data.model.BusLiveLocation
import com.example.data.model.BusRoute
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.ClassTeacherBusConfirmation
import com.example.data.model.ClassWhatsAppGroupLink
import com.example.data.model.DakshataCompetency
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataExam
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.DakshataRemedialPlan
import com.example.data.model.EffectivePermissions
import com.example.data.model.LocationCheckIn
import com.example.data.model.MissingInfoScanReport
import com.example.data.model.NotificationDeliveryLog
import com.example.data.model.NotificationTemplateConfig
import com.example.data.model.OverallAttendanceSummary
import com.example.data.model.PermissionAuditLogDoc
import com.example.data.model.PrincipalDashboardAnalytics
import com.example.data.model.RegisteredUser
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentAttendanceNotice
import com.example.data.model.StudentDocument
import com.example.data.model.TeacherApprovalSummary
import com.example.data.model.TeacherArrangement
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TeacherRegistration
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.data.model.TransportAttendanceRecord
import com.example.data.model.UserPermissionOverrideDoc
import com.example.data.model.WorkspaceAccessState
import com.example.ui.navigation.MainTab
import com.example.ui.screens.ExportFormat
import com.example.ui.viewmodel.AcademicManagementViewModel
import com.example.ui.viewmodel.AdvancedAttendanceViewModel
import com.example.ui.viewmodel.AttendanceViewModel
import com.example.ui.viewmodel.CommunicationViewModel
import com.example.data.model.CompetencyAssessmentSchedule
import com.example.data.model.CompetencyMasterItem
import com.example.data.model.CompetencyRemedialPlan
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvRemedialPlan
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.StudentCompetencyAssessment
import com.example.data.model.FlnAiAssessmentMaterial
import com.example.data.model.FlnAssessmentRecord
import com.example.data.model.FlnFrameworkConfig
import com.example.data.model.FlnRemedialPlanDetail
import com.example.data.model.FlnSupportRecord
import com.example.data.model.LessonPlanRecord
import com.example.data.model.SyllabusChapterEntry
import com.example.data.model.BusCrossRouteRequest
import com.example.data.model.PublishedStudentResult
import com.example.data.model.StudentBusAttendanceRecord
import com.example.data.model.StudentDailyAttendanceRecord
import com.example.data.model.StudentFamilyNotification
import com.example.data.model.StudentLeaveApplication
import com.example.ui.viewmodel.CompetencyAssessmentViewModel
import com.example.ui.viewmodel.DakshataViewModel
import com.example.ui.viewmodel.FamilyWorkflowViewModel
import com.example.ui.viewmodel.FlnViewModel
import com.example.ui.viewmodel.LessonPlanViewModel
import com.example.ui.viewmodel.LowAttendanceViewModel
import com.example.ui.viewmodel.PratibhaParvViewModel
import com.example.data.model.CounselingCaseNote
import com.example.data.model.PsychometricTestTemplate
import com.example.data.model.PtmCounselingRecord
import com.example.data.model.StudentPsychometricResult
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TermExamSchedule
import com.example.ui.viewmodel.PsychometricCounselingViewModel
import com.example.ui.viewmodel.RubricAssessmentViewModel
import com.example.ui.viewmodel.TermExaminationViewModel
import com.example.util.FlnAiUiState
import com.example.util.LessonPlanAiUiState
import com.example.ui.viewmodel.SchoolAiChatViewModel
import com.example.ui.viewmodel.SchoolViewModel
import com.example.ui.viewmodel.StaffManagementViewModel
import com.example.ui.viewmodel.TeacherApprovalViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.AppFontSizeOption
import com.example.util.AppThemeOption
import com.example.util.AttendancePrintScope
import com.example.util.BirthdayCelebrant
import com.example.util.ClassSectionKey
import com.example.util.DailyScheduleSnapshot
import com.example.util.ExportedArtifact
import com.example.util.MonthlyPdfExportAction
import com.example.util.MonthlyPdfReportData
import com.example.util.PrintableAttendanceReportData
import com.example.util.PrintableOutputAction
import com.example.util.ResolvedWingAccess
import com.example.util.StudentVerificationReport
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot
import com.example.util.UnifiedTeacherRecord
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CoroutineScope

internal sealed interface SubScreen {
    data object None : SubScreen
    data object AddStudent : SubScreen
    data object BatchImport : SubScreen
    data object StudentEnrollmentReport : SubScreen
    data object MinorityAutoIdentify : SubScreen
    data object MinorityStudentReport : SubScreen
    data object RecordSingleAttendance : SubScreen
    data object QrAttendanceScanner : SubScreen
    data object AiChat : SubScreen
    data object LocationTracker : SubScreen
    data object RoleAndDocumentAccess : SubScreen
    data object AdminBusRoutes : SubScreen
    data object TransportationImport : SubScreen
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
    data class TeacherClassSubjectMapping(val preselectedTeacherKey: String? = null) : SubScreen
    data object NotificationsCenter : SubScreen
    data object TeacherPermissions : SubScreen
    data object PrincipalAttendanceControl : SubScreen
    data object NotificationDeliveryCenter : SubScreen
    data object DakshataExamSystem : SubScreen
    data object StaffBatchImport : SubScreen
    data object StaffDirectory : SubScreen
    data class StudentDirectory(
        val initialGrade: String = "ALL",
        val initialSection: String = "ALL"
    ) : SubScreen
    data class StaffRecordForm(val editingStaffId: String?) : SubScreen
    data class StudentDetail(val studentId: String) : SubScreen
    data class StudentForm(val editingStudentId: String?) : SubScreen
    data class StudentIdCard(val studentId: String? = null) : SubScreen
    data class StaffIdCard(val staffId: String? = null) : SubScreen
    data class UserManual(val isFirstLoginPrompt: Boolean = false) : SubScreen
    data object LowAttendanceAnalysis : SubScreen
    data class AttendanceNoticeManagement(val studentIdFilter: String? = null) : SubScreen
    data object SchoolTimetableStudio : SubScreen
    data object PratibhaParvModule : SubScreen
    data object CompetencyAssessmentModule : SubScreen
    data object AiLessonPlanGenerator : SubScreen
    data object FlnModule : SubScreen
    data object StudentLeaveManagement : SubScreen
    data object ParentStudentLinking : SubScreen
    data object BusCrossRouteApprovals : SubScreen
    data object WingInchargeManagement : SubScreen
    data object DailyAttendanceRegister : SubScreen
    data object EarlyDepartureReports : SubScreen
    data object OwnerSuperAdminConsole : SubScreen
    data object AttendanceApproval : SubScreen
    data class RubricAndLoHub(val initialTab: Int = 0) : SubScreen
    data object TermExaminationHub : SubScreen
    data class PsychometricCounselingHub(
        val initialTab: Int = 0,
        val preselectedStudentId: String? = null
    ) : SubScreen
    data object ClassTeacherReports : SubScreen
    data object UserPermissionOverrides : SubScreen
    data class BusReports(val initialTab: Int = 0) : SubScreen
}

internal data class WhatsAppGroupDialogState(
    val initialClass: String,
    val initialSection: String,
    val defaultMessage: String
)

internal data class AttendancePrintDialogRequest(
    val dateIso: String,
    val className: String?,
    val section: String?,
    val scope: AttendancePrintScope
)

internal data class MonthlyAttendancePdfDialogRequest(
    val year: Int,
    val monthZeroBased: Int,
    val className: String?,
    val section: String?
)

@Stable
internal class SchoolUiNavState(initialTab: MainTab) {
    var currentTab by mutableStateOf(initialTab)
    var subScreen by mutableStateOf<SubScreen>(SubScreen.None)
    var targetAttendanceClass by mutableStateOf<String?>(null)
    var targetAttendanceSection by mutableStateOf<String?>(null)
    var showSignOutDialog by mutableStateOf(false)
    var showCredentialSwitchDialog by mutableStateOf(false)
    var showFontSizeDialog by mutableStateOf(false)
    var showThemeDialog by mutableStateOf(false)
    var showProfilePhotoDialog by mutableStateOf(false)
    var showAppReleaseManagerDialog by mutableStateOf(false)
    var showAppPresentationDialog by mutableStateOf(false)
    var showLiveRolePreviewDialog by mutableStateOf(false)
    var reRegisterOverride by mutableStateOf(false)
    var whatsAppGroupDialogState by mutableStateOf<WhatsAppGroupDialogState?>(null)
    var attendancePrintDialogRequest by mutableStateOf<AttendancePrintDialogRequest?>(null)
    var monthlyPdfDialogRequest by mutableStateOf<MonthlyAttendancePdfDialogRequest?>(null)
    var incomingEmergencyAlert by mutableStateOf<SchoolAnnouncement?>(null)
    var timetableStudioInitialTab by mutableStateOf(0)
    var timetableStudioInitialTeacherKey by mutableStateOf<String?>(null)
    var ownerConsoleInitialTab by mutableStateOf(0)
}

internal fun initialTabForPortal(portal: LoginPortalChoice): MainTab = when (portal) {
    LoginPortalChoice.ADMIN_PRINCIPAL -> MainTab.DASHBOARD
    LoginPortalChoice.TEACHER -> MainTab.DASHBOARD
    LoginPortalChoice.STUDENT_PARENT -> MainTab.DASHBOARD
    LoginPortalChoice.TRANSPORT_CREW -> MainTab.TRANSPORT
}

internal data class SchoolWorkspaceSession(
    val context: Context,
    val scope: CoroutineScope,
    val credentialManager: CredentialManager,
    val snackbarHostState: SnackbarHostState,
    val currentUserId: String,
    val authUser: FirebaseUser?,
    val fontSizeOption: AppFontSizeOption,
    val onSelectFontSize: (AppFontSizeOption) -> Unit,
    val themeOption: AppThemeOption = AppThemeOption.CLASSIC_LIGHT,
    val schoolDefaultTheme: AppThemeOption = AppThemeOption.CLASSIC_LIGHT,
    val onSelectTheme: (AppThemeOption) -> Unit = {},
    val onSetSchoolDefaultTheme: (AppThemeOption, Boolean) -> Unit = { _, _ -> },
    val currentUserPhotoBase64: String = "",
    val onSignedOut: () -> Unit,
    val performSignOut: () -> Unit,
    val viewModel: SchoolViewModel,
    val attendanceViewModel: AttendanceViewModel,
    val academicViewModel: AcademicManagementViewModel,
    val communicationViewModel: CommunicationViewModel,
    val teacherApprovalViewModel: TeacherApprovalViewModel,
    val advancedAttendanceViewModel: AdvancedAttendanceViewModel,
    val dakshataViewModel: DakshataViewModel,
    val staffManagementViewModel: StaffManagementViewModel,
    val aiChatViewModel: SchoolAiChatViewModel,
    val lowAttendanceViewModel: LowAttendanceViewModel,
    val pratibhaParvViewModel: PratibhaParvViewModel,
    val competencyAssessmentViewModel: CompetencyAssessmentViewModel,
    val lessonPlanViewModel: LessonPlanViewModel,
    val flnViewModel: FlnViewModel,
    val familyWorkflowViewModel: FamilyWorkflowViewModel,
    val rubricViewModel: RubricAssessmentViewModel,
    val termExaminationViewModel: TermExaminationViewModel,
    val psychometricCounselingViewModel: PsychometricCounselingViewModel,
    val workspaceAccessState: WorkspaceAccessState,
    val centralSchoolOwnerId: String?,
    val workspaceReady: Boolean,
    val settings: SchoolSettings,
    val staffProfile: StaffProfile?,
    val students: List<Student>,
    val scopedStudents: List<Student>,
    val scopedFilteredStudents: List<Student>,
    val attendanceRecords: List<AttendanceRecord>,
    val scopedAttendanceRecords: List<AttendanceRecord>,
    val transportAttendanceRecords: List<TransportAttendanceRecord>,
    val busLiveLocations: List<BusLiveLocation>,
    val busGpsDevices: List<BusGpsDevice> = emptyList(),
    val allDocuments: List<StudentDocument>,
    val locationCheckIns: List<LocationCheckIn>,
    val schoolStaffProfiles: List<StaffProfile>,
    val combinedStaffDirectory: List<StaffProfile>,
    val registeredUsers: List<RegisteredUser>,
    val activeRegisteredSession: RegisteredUser?,
    val birthdayCelebrants: List<BirthdayCelebrant>,
    val selectedDateIso: String,
    val scopedOverallSummary: OverallAttendanceSummary,
    val principalAnalytics: PrincipalDashboardAnalytics,
    val missingInfoReport: MissingInfoScanReport,
    val isScanningMissingInfo: Boolean,
    val currentStaffRole: StaffRole,
    val effectiveRole: StaffRole,
    val previewRoleOverride: StaffRole?,
    val permissions: EffectivePermissions,
    val isActualPrincipal: Boolean,
    val previewTeacherMode: Boolean,
    val roleAccessNotice: String?,
    val isBusy: Boolean,
    val attendanceIsSaving: Boolean,
    val academicIsBusy: Boolean,
    val commIsBusy: Boolean,
    val approvalIsBusy: Boolean,
    val advIsBusy: Boolean,
    val dakshataIsBusy: Boolean,
    val staffDirIsBusy: Boolean,
    val studentSearchQuery: String,
    val selectedStudentClassFilter: String,
    val selectedStudentSectionFilter: String,
    val accessibleBusRoutes: List<BusRoute>,
    val classTeacherAssignments: List<ClassTeacherAssignment>,
    val attendanceDelegations: List<AttendanceDelegation>,
    val teacherSubjectMappings: List<TeacherSubjectMapping>,
    val timetableEntries: List<TimetableEntry>,
    val teacherArrangements: List<TeacherArrangement> = emptyList(),
    val dailyTeacherAttendance: List<com.example.data.model.DailyTeacherAttendanceRecord> = emptyList(),
    val lastAttendanceSyncMillis: Long = System.currentTimeMillis(),
    val officialWhatsAppGroups: List<ClassWhatsAppGroupLink>,
    val schoolAnnouncements: List<SchoolAnnouncement>,
    val roleScopedAnnouncements: List<SchoolAnnouncement>,
    val activeEmergencyAlertExists: Boolean,
    val dismissedAlertBannerIds: Set<String>,
    val ownRegistration: TeacherRegistration?,
    val allRegistrations: List<TeacherRegistration>,
    val pendingRegistrationsState: UiState<List<TeacherRegistration>>,
    val pendingRegistrations: List<TeacherRegistration>,
    val approvedRegistrations: List<TeacherRegistration>,
    val rejectedRegistrations: List<TeacherRegistration>,
    val approvalSummary: TeacherApprovalSummary,
    val allRelevantNotifications: List<AppNotification>,
    val unreadApprovalNotificationsCount: Int,
    val auditLogs: List<AuditLog>,
    val approvalStatusMessage: String?,
    val approvalErrorMessage: String?,
    val pendingCredentialsDispatch: ApprovalCredentialsDispatch?,
    val allTeacherGrants: List<TeacherPermissionGrant>,
    val ownPermissionGrant: TeacherPermissionGrant?,
    val classTeacherConfirmations: List<ClassTeacherBusConfirmation>,
    val modificationAudits: List<AttendanceModificationAudit>,
    val deliveryLogs: List<NotificationDeliveryLog>,
    val notificationTemplateConfig: NotificationTemplateConfig,
    val advStatusBanner: String?,
    val advErrorMessage: String?,
    val latestAppRelease: AppReleaseInfo?,
    val dismissedUpdateVersionCode: Int?,
    val dakshataConfig: DakshataExamConfig,
    val dakshataExams: List<DakshataExam>,
    val dakshataMarksSheets: List<DakshataMarksSheet>,
    val dakshataCompetencies: List<DakshataCompetency>,
    val dakshataCompetencyRecords: List<DakshataCompetencyRecord>,
    val dakshataRemedialPlans: List<DakshataRemedialPlan>,
    val dakshataStatusMessage: String?,
    val dakshataErrorMessage: String?,
    val staffDirectoryRecords: List<StaffRecord>,
    val currentTeacherIdentity: TeacherIdentitySnapshot,
    val teacherAccessScope: TeacherClassAccessScope,
    val assignedGradeForUser: ClassSectionKey?,
    val assignedSubjectsForTeacher: List<String>,
    val timetableTeacherDisplayName: String,
    val todayTimetableSnapshot: DailyScheduleSnapshot,
    val sessionDisplayName: String,
    val sessionEmail: String,
    val liveSchoolContext: String,
    val visibleTabs: List<MainTab>,
    val canMarkAnyClassAttendance: Boolean = true,
    val onExportAttendancePdf: (Boolean) -> Unit,
    val onExportWeeklyAttendancePdf: (Boolean) -> Unit = {},
    val onExportIndividualStudentPdf: (Student, Boolean) -> Unit = { _, _ -> },
    val onOpenMonthlyPdfDialog: (Int?, Int?, String?, String?) -> Unit,
    val onExecuteMonthlyPdfAction: (MonthlyPdfReportData, MonthlyPdfExportAction) -> Unit,
    val onExecutePrintableAttendanceAction: (PrintableAttendanceReportData, PrintableOutputAction) -> Unit,
    val onExportStudents: (ExportFormat, String, String, List<Student>, Boolean) -> Unit,
    val onExportBusRoute: (BusRoute, List<Student>, TransportAttendanceRecord?, TransportAttendanceRecord?, Boolean) -> Unit,
    val onSaveArtifactPdf: (ExportedArtifact) -> Unit,
    val onSaveArtifactCsv: (ExportedArtifact) -> Unit,
    val onSaveArtifactPptx: (ExportedArtifact) -> Unit,
    val onSaveArtifactPng: (ExportedArtifact) -> Unit = {},
    val onSaveArtifactDocx: (ExportedArtifact) -> Unit = {},
    val onSaveArtifactExcel: (ExportedArtifact) -> Unit = {},
    val duplicateStaffCount: Int = 0,
    val unifiedTeachers: List<UnifiedTeacherRecord> = emptyList(),
    val lastStudentVerificationReport: StudentVerificationReport? = null,
    val lastIdCardSyncResult: com.example.util.StudentIdCardSyncResult? = null,
    val isOnline: Boolean = true,
    val pendingOfflineSyncCount: Int = 0,
    val isAutoSyncingOffline: Boolean = false,
    val onTriggerOfflineSyncNow: () -> Unit = {},
    val attendanceNotices: List<StudentAttendanceNotice> = emptyList(),
    val lowAttendanceIsBusy: Boolean = false,
    val lowAttendanceStatusMessage: String? = null,
    val timetableConfig: TimetableConfig = TimetableConfig(),
    val isSuperAdmin: Boolean = false,
    val isVerifiedSuperAdminOwner: Boolean = false,
    val pendingAttendanceApprovalsCount: Int = 0,
    val pendingRubricReviewsCount: Int = 0,
    val pratibhaParvExams: List<PratibhaParvExam> = emptyList(),
    val pratibhaParvLos: List<PratibhaParvLearningOutcome> = emptyList(),
    val pratibhaParvSheets: List<PratibhaParvSheet> = emptyList(),
    val pratibhaParvRemedialPlans: List<PratibhaParvRemedialPlan> = emptyList(),
    val pratibhaParvIsBusy: Boolean = false,
    val pratibhaParvStatusMessage: String? = null,
    val pratibhaParvWarningMessage: String? = null,
    val pratibhaParvErrorMessage: String? = null,
    val competencyMasterItems: List<CompetencyMasterItem> = emptyList(),
    val competencySchedules: List<CompetencyAssessmentSchedule> = emptyList(),
    val competencyAssessments: List<StudentCompetencyAssessment> = emptyList(),
    val competencyWrittenTests: List<CompetencyWrittenTest> = emptyList(),
    val competencyRemedialPlans: List<CompetencyRemedialPlan> = emptyList(),
    val competencyIsBusy: Boolean = false,
    val competencyStatusMessage: String? = null,
    val competencyErrorMessage: String? = null,
    val lessonPlans: List<LessonPlanRecord> = emptyList(),
    val customSyllabusChapters: List<SyllabusChapterEntry> = emptyList(),
    val activeLessonPlan: LessonPlanRecord? = null,
    val lessonPlanAiState: LessonPlanAiUiState = LessonPlanAiUiState.Idle,
    val lessonPlanIsBusy: Boolean = false,
    val lessonPlanStatusMessage: String? = null,
    val lessonPlanErrorMessage: String? = null,
    val flnFrameworks: List<FlnFrameworkConfig> = emptyList(),
    val flnAssessments: List<FlnAssessmentRecord> = emptyList(),
    val flnSupportRecords: List<FlnSupportRecord> = emptyList(),
    val flnMaterialAiState: FlnAiUiState<FlnAiAssessmentMaterial> = FlnAiUiState.Idle,
    val flnRemedialAiState: FlnAiUiState<FlnRemedialPlanDetail> = FlnAiUiState.Idle,
    val flnSavingStudentId: String? = null,
    val flnStatusMessage: String? = null,
    val verifiedLinkedStudentIds: List<String> = emptyList(),
    val studentDailyAttendance: List<StudentDailyAttendanceRecord> = emptyList(),
    val studentBusAttendance: List<StudentBusAttendanceRecord> = emptyList(),
    val busAttendanceForDate: List<StudentBusAttendanceRecord> = emptyList(),
    val publishedStudentResults: List<PublishedStudentResult> = emptyList(),
    val familyNotifications: List<StudentFamilyNotification> = emptyList(),
    val unreadFamilyNotificationCount: Int = 0,
    val studentLeaveApplications: List<StudentLeaveApplication> = emptyList(),
    val busCrossRouteRequests: List<BusCrossRouteRequest> = emptyList(),
    val earlyDepartures: List<com.example.data.model.StudentEarlyDepartureRecord> = emptyList(),
    val familyIsBusy: Boolean = false,
    val familyStatusMessage: String? = null,
    val familyErrorMessage: String? = null,
    val resolvedWingAccess: ResolvedWingAccess = ResolvedWingAccess(),
    val termExamSchedules: List<TermExamSchedule> = emptyList(),
    val termExamMarks: List<TermExamMarkRecord> = emptyList(),
    val termExamIsBusy: Boolean = false,
    val termExamStatusMessage: String? = null,
    val psychometricTestTemplates: List<PsychometricTestTemplate> = emptyList(),
    val psychometricResults: List<StudentPsychometricResult> = emptyList(),
    val counselingCaseNotes: List<CounselingCaseNote> = emptyList(),
    val ptmCounselingRecords: List<PtmCounselingRecord> = emptyList(),
    val counselingIsBusy: Boolean = false,
    val counselingStatusMessage: String? = null,
    val ownUserPermissionOverride: UserPermissionOverrideDoc? = null,
    val allUserPermissionOverrides: List<UserPermissionOverrideDoc> = emptyList(),
    val permissionAuditLogs: List<PermissionAuditLogDoc> = emptyList(),
    val hasMoreLocationCheckIns: Boolean = false,
    val isLoadingMoreLocationCheckIns: Boolean = false,
    val hasMorePermissionAuditLogs: Boolean = false,
    val isLoadingMorePermissionAuditLogs: Boolean = false,
    val resolvedAcademicDataScope: AcademicDataScopeOverride = AcademicDataScopeOverride.ASSIGNED_ONLY
) {
    val unifiedApprovedTeachers: List<UnifiedTeacherRecord>
        get() = unifiedTeachers.filter { it.isApprovedAndActive }

    val unifiedTeacherTotalCount: Int
        get() = unifiedTeachers.size

    val unifiedApprovedTeacherCount: Int
        get() = unifiedApprovedTeachers.size
}
