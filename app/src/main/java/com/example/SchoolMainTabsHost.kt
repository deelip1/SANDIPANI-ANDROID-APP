package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.FirestoreCachedQueryStore
import com.example.data.model.AppUpdateLauncher
import com.example.data.model.NotificationDeliveryStatus
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffRole
import com.example.ui.components.AppUpdateNotificationBanner
import com.example.ui.components.BirthdayCelebrationCard
import com.example.ui.components.FirestoreQuotaExceededBanner
import com.example.ui.components.OfflineSyncStatusBanner
import com.example.ui.components.RoleSessionHeaderBar
import com.example.ui.components.UrgentSchoolAlertsBanner
import com.example.ui.components.WhatsAppShareFallbackDialog
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.SchoolNavigationScaffold
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.BirthdayWishesScreen
import com.example.ui.screens.BusCrewDashboardScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ParentDashboardScreen
import com.example.ui.screens.ReportsExportScreen
import com.example.ui.screens.StudentDashboardScreen
import com.example.ui.screens.StudentsListScreen
import com.example.ui.screens.TeacherDashboardScreen
import com.example.ui.screens.TimetableScreen
import com.example.ui.screens.TransportManagementScreen
import com.example.util.AppFontSizeOption
import com.example.util.AttendancePrintScope
import com.example.util.BirthdayHelper
import com.example.util.CentralizedPermissionService
import com.example.util.CommunicationAndLocationHelper
import com.example.util.WhatsAppShareOutcome

@Composable
internal fun SchoolMainTabsHost(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    val isRefreshingData by FirestoreCachedQueryStore.isRefreshing.collectAsStateWithLifecycle()
    val hostingerSyncState by com.example.data.migration.HostingerSyncManager.state.collectAsStateWithLifecycle()

    LaunchedEffect(session.context) {
        com.example.data.migration.HostingerSyncManager.init(session.context)
    }

    val isHeaderSyncRunning = isRefreshingData || hostingerSyncState.isSyncing
    val triggerHeaderSync: () -> Unit = {
        if (hostingerSyncState.backendMode == com.example.data.migration.SyncBackendMode.HOSTINGER_MYSQL) {
            if (!hostingerSyncState.isSyncing) {
                session.scope.launch {
                    when (val outcome = com.example.data.migration.HostingerSyncManager.performTwoWaySync(session.context)) {
                        is com.example.data.migration.TwoWaySyncOutcome.AlreadyInProgress -> Unit
                        is com.example.data.migration.TwoWaySyncOutcome.Success ->
                            session.viewModel.showMessage(outcome.messageHi)
                        is com.example.data.migration.TwoWaySyncOutcome.Failure ->
                            session.viewModel.showMessage(outcome.messageHi)
                    }
                }
            }
        } else {
            session.viewModel.refreshAllWorkspaceData()
        }
    }

    SchoolNavigationScaffold(
        visibleTabs = session.visibleTabs,
        currentTab = nav.currentTab,
        actingAsPrincipal = session.permissions.actingAsPrincipal,
        onSelectTab = { nav.currentTab = it },
        snackbarHostState = session.snackbarHostState,
        topBar = {
            RoleSessionHeaderBar(
                displayName = session.sessionDisplayName,
                email = session.sessionEmail,
                authoritativeRole = session.currentStaffRole,
                actingAsPrincipal = session.permissions.actingAsPrincipal,
                isActualPrincipal = session.isActualPrincipal,
                previewTeacherMode = session.previewTeacherMode,
                roleAccessNotice = session.roleAccessNotice,
                activeRole = session.effectiveRole,
                onReturnToAdminMode = {
                    session.viewModel.setPreviewRole(null)
                    nav.currentTab = MainTab.DASHBOARD
                },
                onDismissAccessNotice = { session.viewModel.dismissRoleAccessNotice() },
                onRequestSignOut = { nav.showSignOutDialog = true },
                onOpenAiChat = { nav.subScreen = SubScreen.AiChat },
                onOpenLocationTracker = { nav.subScreen = SubScreen.LocationTracker },
                onOpenFontSizeDialog = { nav.showFontSizeDialog = true },
                currentZoomLabel = com.example.util.DisplayZoomOption.fromScale(session.fontSizeOption.scaleFactor).let { z ->
                    z.percentLabel.takeIf { z != com.example.util.DisplayZoomOption.DEFAULT }
                },
                activeAlertsCount = if (session.effectiveRole.isStudentOrParent) {
                    session.unreadFamilyNotificationCount
                } else {
                    session.unreadApprovalNotificationsCount
                },
                hasEmergencyAlert = if (session.effectiveRole.isStudentOrParent) {
                    session.unreadFamilyNotificationCount > 0
                } else {
                    session.unreadApprovalNotificationsCount > 0 &&
                        (session.activeEmergencyAlertExists ||
                            (session.isActualPrincipal && session.approvalSummary.pendingApproval > 0) ||
                            (session.permissions.canApproveAttendance && session.pendingAttendanceApprovalsCount > 0))
                },
                onOpenAnnouncements = {
                    if (session.effectiveRole.isStudentOrParent) {
                        nav.currentTab = MainTab.DASHBOARD
                    } else {
                        nav.subScreen = SubScreen.NotificationsCenter
                    }
                },
                onOpenUserManual = { nav.subScreen = SubScreen.UserManual(isFirstLoginPrompt = false) },
                isVerifiedSuperAdminOwner = session.isVerifiedSuperAdminOwner,
                previewRoleOverride = session.previewRoleOverride,
                onOpenLiveRolePreview = if (session.isActualPrincipal) {
                    { nav.showLiveRolePreviewDialog = true }
                } else null,
                userPhotoBase64 = session.currentUserPhotoBase64,
                onOpenProfilePhotoEditor = { nav.showProfilePhotoDialog = true },
                onOpenThemeDialog = { nav.showThemeDialog = true },
                onRefreshData = triggerHeaderSync,
                isRefreshingData = isHeaderSyncRunning,
                refreshButtonLabel = if (hostingerSyncState.backendMode == com.example.data.migration.SyncBackendMode.HOSTINGER_MYSQL) {
                    "सिंक (MySQL)"
                } else {
                    null
                }
            )
        }
    ) { effectiveTab ->
        WorkspaceTopBanners(session = session, nav = nav, effectiveTab = effectiveTab)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (effectiveTab) {
                MainTab.DASHBOARD -> RenderDashboardTab(session, nav)
                MainTab.TIMETABLE -> RenderTimetableTab(session, nav)
                MainTab.ATTENDANCE -> RenderAttendanceTab(session, nav)
                MainTab.STUDENTS -> RenderStudentsTab(session, nav)
                MainTab.BIRTHDAYS -> RenderBirthdaysTab(session, nav)
                MainTab.TRANSPORT -> RenderTransportTab(session, nav)
                MainTab.REPORTS -> RenderReportsTab(session, nav)
                MainTab.ADMIN -> RenderAdminTab(session, nav)
            }
        }
    }
    if (nav.showLiveRolePreviewDialog && session.isActualPrincipal) {
        com.example.ui.components.LiveRolePreviewDialog(
            authoritativeRole = session.currentStaffRole,
            activePreviewRole = session.previewRoleOverride,
            settings = session.settings,
            onSelectPreviewRole = { chosenRole ->
                session.viewModel.setPreviewRole(chosenRole)
                nav.subScreen = SubScreen.None
                nav.currentTab = MainTab.DASHBOARD
                val msg = if (chosenRole == null) {
                    "वास्तविक भूमिका (${session.currentStaffRole.hindiLabel}) पुनः सक्रिय की गई।"
                } else {
                    "लाइव रोल प्रीव्यू सक्रिय: ${chosenRole.hindiLabel} (${chosenRole.englishLabel})"
                }
                session.viewModel.showMessage(msg)
            },
            onDismiss = { nav.showLiveRolePreviewDialog = false }
        )
    }
}

@Composable
private fun WorkspaceTopBanners(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState,
    effectiveTab: MainTab
) {
    val activePreview = session.previewRoleOverride
    if (session.isActualPrincipal && activePreview != null) {
        com.example.ui.components.LiveRolePreviewBanner(
            previewRole = activePreview,
            actualRole = session.currentStaffRole,
            onSwitchPreviewRole = { nav.showLiveRolePreviewDialog = true },
            onExitPreview = {
                session.viewModel.setPreviewRole(null)
                nav.currentTab = MainTab.DASHBOARD
                session.viewModel.showMessage("लाइव रोल प्रीव्यू बंद किया गया — ${session.currentStaffRole.hindiLabel} मोड सक्रिय।")
            }
        )
    }

    val quotaExceededNotice by FirestoreCacheConfigurator.quotaExceededNotice.collectAsStateWithLifecycle()
    FirestoreQuotaExceededBanner(
        message = quotaExceededNotice,
        onRetrySync = { session.viewModel.refreshAllWorkspaceData() },
        onDismiss = { FirestoreCacheConfigurator.dismissQuotaNotice() },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    )

    OfflineSyncStatusBanner(
        isOnline = session.isOnline,
        pendingSyncCount = session.pendingOfflineSyncCount,
        isAutoSyncing = session.isAutoSyncingOffline,
        onRetrySyncNow = session.onTriggerOfflineSyncNow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
    )

    val hostingerSyncBannerState by com.example.data.migration.HostingerSyncManager.state.collectAsStateWithLifecycle()
    if (hostingerSyncBannerState.backendMode == com.example.data.migration.SyncBackendMode.HOSTINGER_MYSQL &&
        !hostingerSyncBannerState.statusBannerMessage.isNullOrBlank()
    ) {
        com.example.ui.screens.HostingerSyncErrorBanner(
            message = hostingerSyncBannerState.statusBannerMessage,
            isError = hostingerSyncBannerState.statusBannerIsError,
            onRetry = {
                if (!hostingerSyncBannerState.isSyncing) {
                    session.scope.launch {
                        when (val out = com.example.data.migration.HostingerSyncManager.performTwoWaySync(session.context)) {
                            is com.example.data.migration.TwoWaySyncOutcome.AlreadyInProgress -> Unit
                            is com.example.data.migration.TwoWaySyncOutcome.Success ->
                                session.viewModel.showMessage(out.messageHi)
                            is com.example.data.migration.TwoWaySyncOutcome.Failure ->
                                session.viewModel.showMessage(out.messageHi)
                        }
                    }
                }
            },
            onDismiss = { com.example.data.migration.HostingerSyncManager.dismissBanner() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }

    val bannerRelease = session.latestAppRelease?.takeIf {
        it.isUpdateAvailable(BuildConfig.VERSION_CODE) &&
            session.dismissedUpdateVersionCode != it.latestVersionCode
    }
    if (bannerRelease != null) {
        AppUpdateNotificationBanner(
            release = bannerRelease,
            installedVersionName = BuildConfig.VERSION_NAME,
            onOneTapUpdate = {
                AppUpdateLauncher.openOneTapUpdate(session.context, bannerRelease)
                    .onFailure { err ->
                        session.viewModel.showMessage(err.localizedMessage ?: "अपडेट पेज नहीं खुल सका।")
                    }
            },
            onDismiss = { session.viewModel.dismissAppUpdateBanner(bannerRelease.latestVersionCode) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }

    val isPrimaryTab = effectiveTab == MainTab.DASHBOARD || effectiveTab == session.visibleTabs.firstOrNull()
    if (session.roleScopedAnnouncements.isNotEmpty() && isPrimaryTab) {
        UrgentSchoolAlertsBanner(
            announcements = session.roleScopedAnnouncements,
            dismissedIds = session.dismissedAlertBannerIds,
            isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
            onOpenAllAnnouncements = { nav.subScreen = SubScreen.SchoolAnnouncements },
            onDismissBanner = { id -> session.communicationViewModel.dismissBanner(id) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }

    var failedShareInfo by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var birthdayBannerDismissed by remember(session.context) {
        mutableStateOf(BirthdayHelper.isBirthdayBannerDismissedToday(session.context))
    }

    if (!birthdayBannerDismissed &&
        !session.effectiveRole.isStudentOrParent &&
        effectiveTab != MainTab.BIRTHDAYS &&
        session.birthdayCelebrants.isNotEmpty() &&
        isPrimaryTab
    ) {
        BirthdayCelebrationCard(
            celebrants = session.birthdayCelebrants,
            schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            onSendDirectWish = { person, wish ->
                when (val outcome = CommunicationAndLocationHelper.shareToWhatsAppWithOutcome(session.context, person.mobileNumber, wish)) {
                    is WhatsAppShareOutcome.OpenedWhatsApp,
                    is WhatsAppShareOutcome.OpenedBrowserClickToChat,
                    is WhatsAppShareOutcome.OpenedSystemShareSheet -> Unit
                    is WhatsAppShareOutcome.InvalidPhoneNumber -> {
                        failedShareInfo = Triple("", wish, outcome.message)
                    }
                    is WhatsAppShareOutcome.EmptyMessage -> {
                        failedShareInfo = Triple(person.mobileNumber, wish, outcome.message)
                    }
                    is WhatsAppShareOutcome.Failed -> {
                        failedShareInfo = Triple(person.mobileNumber, wish, outcome.message)
                    }
                }
            },
            onShareWishToGroup = { _, wish ->
                CommunicationAndLocationHelper.shareTextToWhatsAppGroup(session.context, wish)
                    .onFailure {
                        failedShareInfo = Triple("", wish, it.localizedMessage ?: "WhatsApp शेयर करने में समस्या आई। कृपया नीचे दिए गए विकल्प उपयोग करें।")
                    }
            },
            onDismissBanner = {
                BirthdayHelper.dismissBirthdayBannerForToday(session.context)
                birthdayBannerDismissed = true
                session.viewModel.showMessage("आज की जन्मदिन सूचना खारिज की गई। आप 'जन्मदिन' टैब से कभी भी शुभकामना भेज सकते हैं।")
            },
            onOpenBirthdayTab = {
                if (MainTab.BIRTHDAYS in session.visibleTabs) {
                    nav.currentTab = MainTab.BIRTHDAYS
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }

    val pendingFallback = failedShareInfo
    if (pendingFallback != null) {
        val (phone, message, reason) = pendingFallback
        WhatsAppShareFallbackDialog(
            recipientPhone = phone,
            messageText = message,
            errorReason = reason,
            onDismiss = { failedShareInfo = null },
            onShowMessage = { session.viewModel.showMessage(it) }
        )
    }
}

@Composable
private fun RenderBirthdaysTab(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    var failedShareInfo by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    BirthdayWishesScreen(
        celebrants = session.birthdayCelebrants,
        allStudents = session.scopedStudents,
        allStaffProfiles = session.schoolStaffProfiles,
        allStaffRecords = session.staffDirectoryRecords,
        schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
        onSendDirectWhatsAppText = { person, wish ->
            when (val outcome = CommunicationAndLocationHelper.shareToWhatsAppWithOutcome(session.context, person.mobileNumber, wish)) {
                is WhatsAppShareOutcome.OpenedWhatsApp,
                is WhatsAppShareOutcome.OpenedBrowserClickToChat,
                is WhatsAppShareOutcome.OpenedSystemShareSheet -> Unit
                is WhatsAppShareOutcome.InvalidPhoneNumber -> {
                    failedShareInfo = Triple("", wish, outcome.message)
                }
                is WhatsAppShareOutcome.EmptyMessage -> {
                    failedShareInfo = Triple(person.mobileNumber, wish, outcome.message)
                }
                is WhatsAppShareOutcome.Failed -> {
                    failedShareInfo = Triple(person.mobileNumber, wish, outcome.message)
                }
            }
        },
        onShareTextToGroup = { _, wish ->
            CommunicationAndLocationHelper.shareTextToWhatsAppGroup(session.context, wish)
                .onFailure {
                    failedShareInfo = Triple("", wish, it.localizedMessage ?: "WhatsApp शेयर करने में समस्या आई।")
                }
        },
        onSavePosterToDevice = { artifact ->
            session.onSaveArtifactPng(artifact)
        },
        onShowMessage = { session.viewModel.showMessage(it) }
    )

    val pendingFallback = failedShareInfo
    if (pendingFallback != null) {
        val (phone, message, reason) = pendingFallback
        WhatsAppShareFallbackDialog(
            recipientPhone = phone,
            messageText = message,
            errorReason = reason,
            onDismiss = { failedShareInfo = null },
            onShowMessage = { session.viewModel.showMessage(it) }
        )
    }
}

@Composable
private fun RenderDashboardTab(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    val clipboardManager = LocalClipboardManager.current
    if (session.effectiveRole == StaffRole.PARENT && !session.permissions.actingAsPrincipal) {
        ParentDashboardScreen(
            parentName = session.sessionDisplayName,
            currentUid = session.currentUserId,
            linkedChildren = session.students,
            dailyAttendance = session.studentDailyAttendance,
            busAttendance = session.studentBusAttendance,
            publishedResults = session.publishedStudentResults,
            leaveApplications = session.studentLeaveApplications,
            notifications = session.familyNotifications,
            unreadNotificationCount = session.unreadFamilyNotificationCount,
            earlyDepartures = session.earlyDepartures,
            onOpenLeaveModule = { nav.subScreen = SubScreen.StudentLeaveManagement },
            onMarkNotificationRead = { id -> session.familyWorkflowViewModel.markNotificationRead(id) },
            userPhotoBase64 = session.currentUserPhotoBase64,
            onOpenProfilePhotoEditor = { nav.showProfilePhotoDialog = true },
            onOpenAdmitCard = if (session.permissions.canViewOwnAdmitCard) {
                { nav.subScreen = SubScreen.TermExaminationHub }
            } else null,
            onOpenPsychometricAssessment = if (session.permissions.canViewCounselingReports || session.permissions.canStudentTakePsychometricTest) {
                { nav.subScreen = SubScreen.PsychometricCounselingHub(initialTab = 1, preselectedStudentId = session.verifiedLinkedStudentIds.firstOrNull()) }
            } else null,
            fontSizeOption = session.fontSizeOption,
            onSelectFontSize = session.onSelectFontSize,
            themeOption = session.themeOption,
            onOpenThemeDialog = { nav.showThemeDialog = true }
        )
        return
    }
    if (session.effectiveRole == StaffRole.STUDENT && !session.permissions.actingAsPrincipal) {
        StudentDashboardScreen(
            studentAccountName = session.sessionDisplayName,
            currentUid = session.currentUserId,
            ownStudentProfile = session.students.firstOrNull(),
            dailyAttendance = session.studentDailyAttendance,
            busAttendance = session.studentBusAttendance,
            publishedResults = session.publishedStudentResults,
            leaveApplications = session.studentLeaveApplications,
            notifications = session.familyNotifications,
            unreadNotificationCount = session.unreadFamilyNotificationCount,
            earlyDepartures = session.earlyDepartures,
            onOpenLeaveModule = { nav.subScreen = SubScreen.StudentLeaveManagement },
            onMarkNotificationRead = { id -> session.familyWorkflowViewModel.markNotificationRead(id) },
            userPhotoBase64 = session.currentUserPhotoBase64,
            onOpenProfilePhotoEditor = { nav.showProfilePhotoDialog = true },
            onOpenAdmitCard = if (session.permissions.canViewOwnAdmitCard) {
                { nav.subScreen = SubScreen.TermExaminationHub }
            } else null,
            onOpenPsychometricAssessment = if (session.permissions.canStudentTakePsychometricTest || session.permissions.canViewCounselingReports) {
                { nav.subScreen = SubScreen.PsychometricCounselingHub(initialTab = 0, preselectedStudentId = session.verifiedLinkedStudentIds.firstOrNull()) }
            } else null,
            fontSizeOption = session.fontSizeOption,
            onSelectFontSize = session.onSelectFontSize,
            themeOption = session.themeOption,
            onOpenThemeDialog = { nav.showThemeDialog = true }
        )
        return
    }
    if (session.effectiveRole == StaffRole.WING_INCHARGE && !session.permissions.actingAsPrincipal) {
        val effectiveWingAccess = remember(
            session.resolvedWingAccess,
            session.isActualPrincipal,
            session.previewRoleOverride,
            session.settings,
            session.students
        ) {
            if (session.isActualPrincipal &&
                session.previewRoleOverride == StaffRole.WING_INCHARGE &&
                !session.resolvedWingAccess.isActiveNow
            ) {
                com.example.util.WingPermissionEngine.buildDefaultHydratedWingAccess(
                    settings = session.settings,
                    availableStudents = session.students,
                    isLivePreview = true
                )
            } else {
                session.resolvedWingAccess
            }
        }
        com.example.ui.screens.WingInchargeDashboardScreen(
            displayName = session.sessionDisplayName,
            selectedDateIso = session.selectedDateIso,
            wingAccess = effectiveWingAccess,
            allStudents = session.students,
            allAttendanceRecords = session.attendanceRecords,
            onOpenModule = { module ->
                if (!effectiveWingAccess.canAccessModule(module)) {
                    session.viewModel.showMessage("इस मॉड्यूल की अनुमति आपको नहीं दी गई है।")
                    return@WingInchargeDashboardScreen
                }
                when (module) {
                    com.example.data.model.WingModuleKey.STUDENT_INFORMATION -> {
                        if (MainTab.STUDENTS in session.visibleTabs) nav.currentTab = MainTab.STUDENTS
                    }
                    com.example.data.model.WingModuleKey.ATTENDANCE_DASHBOARD -> {
                        if (MainTab.ATTENDANCE in session.visibleTabs) nav.currentTab = MainTab.ATTENDANCE
                    }
                    com.example.data.model.WingModuleKey.ATTENDANCE_REPORTS,
                    com.example.data.model.WingModuleKey.EXAMINATION_REPORTS,
                    com.example.data.model.WingModuleKey.PUBLISHED_RESULTS -> {
                        if (MainTab.REPORTS in session.visibleTabs) nav.currentTab = MainTab.REPORTS
                    }
                    com.example.data.model.WingModuleKey.TIMETABLE -> {
                        if (session.permissions.canEditTimetable) {
                            nav.timetableStudioInitialTab = 0
                            nav.timetableStudioInitialTeacherKey = null
                            nav.subScreen = SubScreen.SchoolTimetableStudio
                        } else if (MainTab.TIMETABLE in session.visibleTabs) {
                            nav.currentTab = MainTab.TIMETABLE
                        } else {
                            nav.subScreen = SubScreen.DailyTimetable()
                        }
                    }
                    com.example.data.model.WingModuleKey.DAKSHATA -> nav.subScreen = SubScreen.DakshataExamSystem
                    com.example.data.model.WingModuleKey.PRATIBHA_PARV -> nav.subScreen = SubScreen.PratibhaParvModule
                    com.example.data.model.WingModuleKey.FLN -> nav.subScreen = SubScreen.FlnModule
                    com.example.data.model.WingModuleKey.HOMEWORK -> nav.subScreen = SubScreen.AiLessonPlanGenerator
                    com.example.data.model.WingModuleKey.TRANSPORT_REPORTS -> {
                        if (MainTab.TRANSPORT in session.visibleTabs) nav.currentTab = MainTab.TRANSPORT
                    }
                    com.example.data.model.WingModuleKey.LEAVE_REPORTS -> nav.subScreen = SubScreen.StudentLeaveManagement
                }
            },
            onExportAttendancePdf = {
                if (session.resolvedWingAccess.canDownloadOrExportAnyReport) {
                    session.onExportAttendancePdf(true)
                } else {
                    session.viewModel.showMessage("PDF डाउनलोड की अनुमति सक्रिय नहीं है।")
                }
            },
            onOpenMonthlyPdf = {
                if (session.resolvedWingAccess.canDownloadOrExportAnyReport) {
                    session.onOpenMonthlyPdfDialog(null, null, null, null)
                } else {
                    session.viewModel.showMessage("रिपोर्ट डाउनलोड की अनुमति सक्रिय नहीं है।")
                }
            }
        )
        return
    }
    if ((session.effectiveRole == StaffRole.TEACHER || session.effectiveRole == StaffRole.CLASS_TEACHER) && !session.permissions.actingAsPrincipal) {
        val teacherSubjects = remember(session.teacherSubjectMappings, session.currentTeacherIdentity) {
            session.teacherSubjectMappings.filter { mapping ->
                mapping.active && (
                    (session.currentTeacherIdentity.uniqueUserId.isNotBlank() &&
                        mapping.teacherUserId.equals(session.currentTeacherIdentity.uniqueUserId, ignoreCase = true)) ||
                        (session.currentTeacherIdentity.authUid.isNotBlank() &&
                            mapping.teacherAuthUid == session.currentTeacherIdentity.authUid) ||
                        (session.currentTeacherIdentity.email.isNotBlank() &&
                            mapping.teacherEmail.equals(session.currentTeacherIdentity.email, ignoreCase = true))
                )
            }
        }
        val todayScopedRecords = remember(session.scopedAttendanceRecords, session.selectedDateIso) {
            session.scopedAttendanceRecords.filter { it.dateIso == session.selectedDateIso }
        }
        val todayTransportRecords = remember(session.transportAttendanceRecords, session.selectedDateIso) {
            session.transportAttendanceRecords.filter { it.dateIso == session.selectedDateIso }
        }
        TeacherDashboardScreen(
            schoolName = session.settings.schoolName,
            academicSession = session.settings.academicSession,
            teacherProfile = session.staffProfile,
            ownRegistration = session.ownRegistration,
            teacherAccessScope = session.teacherAccessScope,
            accessibleStudents = session.scopedStudents,
            todayAttendanceRecords = todayScopedRecords,
            subjectMappings = teacherSubjects,
            announcements = session.roleScopedAnnouncements,
            notifications = session.allRelevantNotifications,
            unreadNotificationCount = session.unreadApprovalNotificationsCount,
            onOpenProfile = { nav.currentTab = MainTab.ADMIN },
            onOpenStudentsList = {
                session.viewModel.clearStudentFilters()
                nav.currentTab = MainTab.STUDENTS
            },
            onOpenStudentSearch = { nav.subScreen = SubScreen.StudentDirectory() },
            onOpenDailyAttendance = {
                if (session.canMarkAnyClassAttendance && MainTab.ATTENDANCE in session.visibleTabs) {
                    nav.currentTab = MainTab.ATTENDANCE
                } else {
                    session.viewModel.showMessage("उपस्थिति दर्ज करने का अधिकार केवल कक्षा शिक्षक या अधिकृत शिक्षक के पास है।")
                }
            },
            onOpenQrAttendanceScanner = if (session.canMarkAnyClassAttendance) {
                { nav.subScreen = SubScreen.QrAttendanceScanner }
            } else null,
            onOpenMonthlyAttendancePdfExport = {
                val primary = session.teacherAccessScope.primaryAssignedClasses.firstOrNull()
                session.onOpenMonthlyPdfDialog(null, null, primary?.normalizedClass, primary?.normalizedSection)
            },
            onOpenReports = { nav.currentTab = MainTab.REPORTS },
            onOpenTimetable = { nav.subScreen = SubScreen.DailyTimetable() },
            onOpenAnnouncements = { nav.subScreen = SubScreen.SchoolAnnouncements },
            onOpenNotifications = { nav.subScreen = SubScreen.NotificationsCenter },
            onOpenWhatsAppGroups = { nav.subScreen = SubScreen.ClassWhatsAppGroups },
            onChangePassword = { currPw, newPw, onDone ->
                session.teacherApprovalViewModel.changeOwnPassword(currPw, newPw, onDone)
            },
            onSignOut = { nav.showSignOutDialog = true },
            todayTimetableSnapshot = session.todayTimetableSnapshot,
            onOpenDakshataExamSystem = { nav.subScreen = SubScreen.DakshataExamSystem },
            onOpenTermExaminationHub = { nav.subScreen = SubScreen.TermExaminationHub },
            onOpenPsychometricCounseling = if (session.permissions.canConductPsychometricTest ||
                session.permissions.canViewCounselingReports ||
                session.permissions.canManagePtmTracker
            ) {
                { nav.subScreen = SubScreen.PsychometricCounselingHub() }
            } else null,
            onOpenPratibhaParv = { nav.subScreen = SubScreen.PratibhaParvModule },
            onOpenCompetencyAssessment = { nav.subScreen = SubScreen.CompetencyAssessmentModule },
            onOpenAiLessonPlan = { nav.subScreen = SubScreen.AiLessonPlanGenerator },
            onOpenFlnModule = { nav.subScreen = SubScreen.FlnModule },
            onOpenUserManual = { nav.subScreen = SubScreen.UserManual(isFirstLoginPrompt = false) },
            todayTransportRecords = todayTransportRecords,
            selectedDateIso = session.selectedDateIso,
            canMarkAnyClassAttendance = session.canMarkAnyClassAttendance,
            pendingLeaveCount = session.studentLeaveApplications.count {
                it.statusEnum == com.example.data.model.LeaveApplicationStatus.PENDING
            },
            onOpenStudentLeaves = { nav.subScreen = SubScreen.StudentLeaveManagement },
            earlyDepartures = session.earlyDepartures,
            onOpenDailyAttendanceRegister = { nav.subScreen = SubScreen.DailyAttendanceRegister },
            onOpenEarlyDepartureReports = { nav.subScreen = SubScreen.EarlyDepartureReports },
            onOpenRubricHub = { tab -> nav.subScreen = SubScreen.RubricAndLoHub(tab) },
            userPhotoBase64 = session.currentUserPhotoBase64,
            onOpenProfilePhotoEditor = { nav.showProfilePhotoDialog = true },
            onOpenClassTeacherReports = if (session.permissions.canViewClassTeacherReports || session.permissions.actingAsPrincipal || session.isSuperAdmin) {
                { nav.subScreen = SubScreen.ClassTeacherReports }
            } else null,
            fontSizeOption = session.fontSizeOption,
            onSelectFontSize = session.onSelectFontSize,
            themeOption = session.themeOption,
            onOpenThemeDialog = { nav.showThemeDialog = true }
        )
    } else {
        DashboardScreen(
            schoolName = session.settings.schoolName,
            summary = session.scopedOverallSummary,
            analytics = session.principalAnalytics,
            permissions = session.permissions,
            isActualPrincipal = session.isActualPrincipal,
            previewTeacherMode = session.previewTeacherMode,
            onSelectDate = { session.viewModel.setSelectedDate(it) },
            onPrevDay = { session.viewModel.shiftSelectedDate(-1) },
            onNextDay = { session.viewModel.shiftSelectedDate(1) },
            onTodayClick = { session.viewModel.setTodayDate() },
            onToggleTeacherPreview = { session.viewModel.toggleTeacherPreview(it) },
            onOpenClassAttendance = { cls, sec ->
                nav.targetAttendanceClass = cls
                nav.targetAttendanceSection = sec
                nav.currentTab = MainTab.ATTENDANCE
            },
            onExportAttendancePdf = { session.onExportAttendancePdf(false) },
            onAddFirstStudent = { nav.subScreen = SubScreen.AddStudent },
            students = session.scopedStudents,
            attendanceRecords = session.scopedAttendanceRecords,
            onOpenStudentsTab = {
                if (MainTab.STUDENTS in session.visibleTabs) nav.currentTab = MainTab.STUDENTS
            },
            onOpenAttendanceTab = {
                if (MainTab.ATTENDANCE in session.visibleTabs) nav.currentTab = MainTab.ATTENDANCE
            },
            classWhatsAppGroups = session.officialWhatsAppGroups,
            canManageWhatsAppGroups = session.permissions.actingAsPrincipal || session.effectiveRole == StaffRole.TEACHER || session.effectiveRole == StaffRole.CLASS_TEACHER,
            preferredWhatsAppClass = session.teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedClass
                ?: session.activeRegisteredSession?.assignedClass?.takeIf { it.isNotBlank() }
                ?: session.staffProfile?.assignedClass?.takeIf { it.isNotBlank() }
                ?: session.scopedStudents.firstOrNull()?.className,
            preferredWhatsAppSection = session.teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedSection
                ?: session.activeRegisteredSession?.assignedSection?.takeIf { it.isNotBlank() }
                ?: session.staffProfile?.assignedSection?.takeIf { it.isNotBlank() }
                ?: session.scopedStudents.firstOrNull()?.section,
            onJoinWhatsAppGroup = { group ->
                CommunicationAndLocationHelper.openWhatsAppGroupLink(session.context, group.inviteUrl)
                    .onFailure { session.viewModel.showMessage(it.localizedMessage ?: "मान्य WhatsApp ग्रुप लिंक उपलब्ध नहीं है।") }
            },
            onCopyWhatsAppGroupLink = { group ->
                clipboardManager.setText(AnnotatedString(group.inviteUrl))
                session.viewModel.showMessage("${group.displayClassLabel} का WhatsApp लिंक कॉपी किया गया।")
            },
            onOpenWhatsAppGroupsModule = { nav.subScreen = SubScreen.ClassWhatsAppGroups },
            teacherApprovalSummary = session.approvalSummary,
            pendingTeacherRegistrations = session.pendingRegistrations,
            onOpenTeacherApproval = { nav.subScreen = SubScreen.TeacherApprovalManagement },
            onOpenStudentIdCards = { nav.subScreen = SubScreen.StudentIdCard(null) },
            onOpenQrAttendanceScanner = if (session.permissions.actingAsPrincipal || session.permissions.canMarkAttendance) {
                { nav.subScreen = SubScreen.QrAttendanceScanner }
            } else null,
            onOpenMonthlyAttendancePdfExport = { y, m -> session.onOpenMonthlyPdfDialog(y, m, null, null) },
            todayTimetableSnapshot = session.todayTimetableSnapshot,
            timetableSubtitle = session.assignedGradeForUser?.let { "कक्षा ${it.displayKey}" } ?: "विद्यालय समय सारिणी",
            onOpenTimetable = {
                if (MainTab.TIMETABLE in session.visibleTabs) {
                    nav.currentTab = MainTab.TIMETABLE
                } else {
                    nav.subScreen = SubScreen.DailyTimetable()
                }
            },
            announcements = session.roleScopedAnnouncements,
            canPostNotices = session.permissions.actingAsPrincipal || session.effectiveRole == StaffRole.TEACHER || session.effectiveRole == StaffRole.CLASS_TEACHER,
            onOpenAnnouncements = { nav.subScreen = SubScreen.SchoolAnnouncements },
            onOpenDakshataExamSystem = { nav.subScreen = SubScreen.DakshataExamSystem },
            onOpenTermExaminationHub = { nav.subScreen = SubScreen.TermExaminationHub },
            onOpenPsychometricCounseling = { nav.subScreen = SubScreen.PsychometricCounselingHub() },
            staffDirectoryCount = session.unifiedTeacherTotalCount,
            onOpenStaffDirectory = { nav.subScreen = SubScreen.StaffDirectory },
            onOpenStudentDirectory = { nav.subScreen = SubScreen.StudentDirectory() },
            classAssignmentsCount = session.classTeacherAssignments.count { it.active },
            subjectMappingsCount = session.teacherSubjectMappings.count { it.active },
            onOpenTeacherClassMapping = { nav.subScreen = SubScreen.TeacherClassSubjectMapping() },
            unreadNotificationsCount = session.unreadApprovalNotificationsCount,
            todayArrangementsCount = session.teacherArrangements.count {
                it.active && it.dateIso == session.selectedDateIso
            },
            onOpenDailyArrangements = { nav.subScreen = SubScreen.TimetableAndSubjectMapping },
            onOpenNotifications = { nav.subScreen = SubScreen.NotificationsCenter },
            onOpenTransportTab = {
                if (MainTab.TRANSPORT in session.visibleTabs) nav.currentTab = MainTab.TRANSPORT
            },
            onOpenReportsTab = {
                if (MainTab.REPORTS in session.visibleTabs) nav.currentTab = MainTab.REPORTS
            },
            onOpenEnrollmentReport = { nav.subScreen = SubScreen.StudentEnrollmentReport },
            onOpenAppPresentation = null,
            lowAttendanceStudentsCount = remember(session.scopedStudents, session.scopedAttendanceRecords, session.attendanceNotices, session.settings) {
                val policy = com.example.data.model.AttendancePolicyConfig.fromSettings(session.settings)
                com.example.util.LowAttendanceAnalyticsEngine.buildAnalysisRows(
                    students = session.scopedStudents,
                    attendanceRecords = session.scopedAttendanceRecords,
                    notices = session.attendanceNotices,
                    policy = policy
                ).count {
                    it.band == com.example.data.model.AttendanceBand.LOW_NOTICE_REQUIRED &&
                        !it.isTransferredOrWithdrawn
                }
            },
            activeAttendanceNoticesCount = session.attendanceNotices.count {
                it.statusEnum != com.example.data.model.AttendanceNoticeStatus.RESOLVED
            },
            onOpenLowAttendanceAnalysis = { nav.subScreen = SubScreen.LowAttendanceAnalysis },
            onOpenAttendanceNotices = { nav.subScreen = SubScreen.AttendanceNoticeManagement(null) },
            onOpenTimetableStudio = { nav.subScreen = SubScreen.SchoolTimetableStudio },
            onOpenPratibhaParv = { nav.subScreen = SubScreen.PratibhaParvModule },
            onOpenCompetencyAssessment = { nav.subScreen = SubScreen.CompetencyAssessmentModule },
            onOpenAiLessonPlan = { nav.subScreen = SubScreen.AiLessonPlanGenerator },
            onOpenFlnModule = { nav.subScreen = SubScreen.FlnModule },
            earlyDepartures = session.earlyDepartures,
            onOpenDailyAttendanceRegister = { nav.subScreen = SubScreen.DailyAttendanceRegister },
            onOpenEarlyDepartureReports = { nav.subScreen = SubScreen.EarlyDepartureReports },
            dailyTeacherAttendance = session.dailyTeacherAttendance,
            approvedTeachers = session.unifiedApprovedTeachers,
            timetableEntries = session.timetableEntries,
            teacherArrangements = session.teacherArrangements,
            timetableConfig = session.timetableConfig,
            lastAttendanceSyncMillis = session.lastAttendanceSyncMillis,
            onOpenTeacherAttendanceAndProxy = {
                nav.timetableStudioInitialTab = 2
                nav.subScreen = SubScreen.SchoolTimetableStudio
            },
            isVerifiedSuperAdminOwner = session.isVerifiedSuperAdminOwner,
            pendingAttendanceApprovalsCount = session.pendingAttendanceApprovalsCount,
            onOpenAttendanceApproval = { nav.subScreen = SubScreen.AttendanceApproval },
            onOpenOwnerSuperAdminConsole = if (session.isVerifiedSuperAdminOwner) {
                {
                    nav.ownerConsoleInitialTab = 0
                    nav.subScreen = SubScreen.OwnerSuperAdminConsole
                }
            } else null,
            onOpenDatabaseMigration = if (session.isVerifiedSuperAdminOwner) {
                {
                    nav.ownerConsoleInitialTab = com.example.ui.screens.OWNER_CONSOLE_DATABASE_TAB_INDEX
                    nav.subScreen = SubScreen.OwnerSuperAdminConsole
                }
            } else null,
            pendingRubricReviewsCount = session.pendingRubricReviewsCount,
            onOpenRubricHub = { tab -> nav.subScreen = SubScreen.RubricAndLoHub(tab) }
        )
    }
}

@Composable
private fun RenderTimetableTab(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    TimetableScreen(
        effectiveRole = session.effectiveRole,
        userDisplayName = session.sessionDisplayName,
        classes = session.settings.effectiveClasses,
        sections = session.settings.effectiveSections,
        timetableEntries = session.timetableEntries,
        teacherSubjectMappings = session.teacherSubjectMappings,
        teacherIdentity = session.currentTeacherIdentity,
        teacherAccessScope = session.teacherAccessScope,
        assignedGradeForUser = session.assignedGradeForUser,
        assignedSubjectsForTeacher = session.assignedSubjectsForTeacher,
        isPrincipalOrAdmin = session.permissions.actingAsPrincipal || session.permissions.canEditTimetable,
        onOpenAdminTimetableEditor = if (session.permissions.actingAsPrincipal || session.permissions.canEditTimetable) {
            {
                nav.timetableStudioInitialTab = 0
                nav.timetableStudioInitialTeacherKey = null
                nav.subScreen = SubScreen.SchoolTimetableStudio
            }
        } else null,
        teacherArrangements = session.teacherArrangements,
        selectedDateIso = session.selectedDateIso,
        schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
        timetableConfig = session.timetableConfig,
        onDownloadPdf = session.onSaveArtifactPdf,
        onShowMessage = { session.viewModel.showMessage(it) }
    )
}

@Composable
private fun RenderAttendanceTab(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    val teacherAssignedClass = session.teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedClass
        ?: session.activeRegisteredSession?.assignedClass?.takeIf { it.isNotBlank() }
        ?: session.staffProfile?.assignedClass?.takeIf { it.isNotBlank() }
    val teacherAssignedSection = session.teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedSection
        ?: session.activeRegisteredSession?.assignedSection?.takeIf { it.isNotBlank() }
        ?: session.staffProfile?.assignedSection?.takeIf { it.isNotBlank() }

    val resolveCaps: (String, String) -> com.example.util.ResolvedClassCapabilities = { cls, sec ->
        CentralizedPermissionService.resolveClassCapabilities(
            role = session.effectiveRole,
            identity = session.currentTeacherIdentity,
            settings = session.settings,
            className = cls,
            section = sec,
            dateIso = session.selectedDateIso,
            classTeacherAssignments = session.classTeacherAssignments,
            delegations = session.attendanceDelegations,
            subjectMappings = session.teacherSubjectMappings,
            permissionGrant = session.ownPermissionGrant,
            timetableEntries = session.timetableEntries,
            teacherDisplayName = session.timetableTeacherDisplayName
        )
    }

    val holidaySet = remember(session.settings.holidayDatesIso) {
        session.settings.holidayDatesIso.map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }
    var showHolidayCalendarDialog by remember { mutableStateOf(false) }

    if (showHolidayCalendarDialog) {
        com.example.ui.components.SchoolHolidayCalendarDialog(
            initialHolidayDatesIso = holidaySet,
            canEdit = session.permissions.actingAsPrincipal || session.isSuperAdmin,
            onSaveHolidays = { updated ->
                val updatedPolicy = com.example.data.model.AttendancePolicyConfig
                    .fromSettings(session.settings)
                    .copy(holidayDatesIso = updated)
                session.lowAttendanceViewModel.saveAttendancePolicy(
                    policy = updatedPolicy,
                    isSuperAdmin = session.isSuperAdmin
                )
                showHolidayCalendarDialog = false
            },
            onDismiss = { showHolidayCalendarDialog = false }
        )
    }

    AttendanceScreen(
        dateIso = session.selectedDateIso,
        initialClass = nav.targetAttendanceClass,
        initialSection = nav.targetAttendanceSection,
        students = session.scopedStudents,
        attendanceRecords = session.scopedAttendanceRecords,
        permissions = session.permissions,
        isBusy = session.isBusy || session.attendanceIsSaving || session.advIsBusy,
        holidayDatesIso = holidaySet,
        onOpenHolidayCalendar = { showHolidayCalendarDialog = true },
        onPrevDay = { session.viewModel.shiftSelectedDate(-1) },
        onNextDay = { session.viewModel.shiftSelectedDate(1) },
        onTodayClick = { session.viewModel.setTodayDate() },
        onSaveAttendance = { cls, sec, entries ->
            val caps = resolveCaps(cls, sec)
            if (!session.permissions.actingAsPrincipal && !caps.canMarkAttendance) {
                session.viewModel.showMessage("सुरक्षा प्रतिबंध: विषय शिक्षकों को केवल देखने की अनुमति है। कक्षा $cls-$sec की उपस्थिति दर्ज करने हेतु कक्षा शिक्षक या प्राचार्य की अनुमति आवश्यक है।")
            } else {
                session.attendanceViewModel.saveAttendance(
                    ownerId = session.settings.ownerId,
                    authorizedUids = session.settings.authorizedUids,
                    dateIso = session.selectedDateIso,
                    className = cls,
                    section = sec,
                    entries = entries,
                    permissions = session.permissions,
                    markedByNameOverride = session.sessionDisplayName,
                    holidayDatesIso = holidaySet
                )
            }
        },
        onExportPdf = { session.onExportAttendancePdf(false) },
        onOpenSingleAttendanceForm = { nav.subScreen = SubScreen.RecordSingleAttendance },
        classWhatsAppGroups = session.settings.classWhatsAppGroups,
        onOpenClassWhatsAppGroup = { cls, sec, summaryText ->
            nav.whatsAppGroupDialogState = WhatsAppGroupDialogState(cls, sec, summaryText)
        },
        transportRecords = session.transportAttendanceRecords,
        defaultAssignedClass = teacherAssignedClass,
        defaultAssignedSection = teacherAssignedSection,
        onAddStudentClick = if (session.permissions.canAddStudent) {
            { nav.subScreen = SubScreen.AddStudent }
        } else null,
        onOpenPrintableAttendanceExport = { cls, sec ->
            nav.attendancePrintDialogRequest = AttendancePrintDialogRequest(
                dateIso = session.selectedDateIso,
                className = cls,
                section = sec,
                scope = AttendancePrintScope.SPECIFIC_CLASS_AND_DATE
            )
        },
        onOpenMonthlyAttendancePdfExport = { cls, sec ->
            session.onOpenMonthlyPdfDialog(
                null,
                null,
                cls.takeIf { it.isNotBlank() },
                sec.takeIf { it.isNotBlank() }
            )
        },
        onOpenStudentProfile = { stu -> nav.subScreen = SubScreen.StudentDetail(stu.id) },
        teacherAccessScope = session.teacherAccessScope,
        resolveClassCapabilities = resolveCaps,
        onSubmitAndLockAttendance = { cls, sec, entries, lockNow ->
            val caps = resolveCaps(cls, sec)
            if (!session.permissions.actingAsPrincipal && !caps.canMarkAttendance) {
                session.viewModel.showMessage("सुरक्षा प्रतिबंध: विषय शिक्षकों को केवल देखने की अनुमति है। कक्षा $cls-$sec की उपस्थिति दर्ज नहीं की जा सकती।")
            } else {
                session.advancedAttendanceViewModel.submitAndLockClassAttendance(
                    ownerId = session.settings.ownerId,
                    authorizedUids = session.settings.authorizedUids,
                    dateIso = session.selectedDateIso,
                    className = cls,
                    section = sec,
                    entries = entries.mapValues { it.value.name },
                    markedByRole = session.effectiveRole,
                    markedByName = session.sessionDisplayName,
                    lockImmediately = lockNow,
                    holidayDatesIso = holidaySet
                )
            }
        },
        onAdminModifyLockedAttendance = { record, newEntries, reason ->
            session.advancedAttendanceViewModel.adminModifyLockedClassAttendance(
                existingRecord = record,
                newEntries = newEntries.mapValues { it.value.name },
                reason = reason,
                adminName = session.sessionDisplayName,
                adminRole = session.currentStaffRole
            )
        },
        classTeacherConfirmations = session.classTeacherConfirmations,
        onConfirmBusAttendanceReviewed = { cls, sec, evCode, discrepancies, remarks ->
            session.advancedAttendanceViewModel.confirmBusAttendanceReviewed(
                ownerId = session.settings.ownerId,
                authorizedUids = session.settings.authorizedUids,
                teacherName = session.sessionDisplayName,
                className = cls,
                section = sec,
                dateIso = session.selectedDateIso,
                attendanceEvent = evCode,
                discrepancyCount = discrepancies,
                remarks = remarks
            )
        },
        onOpenQrScanner = { nav.subScreen = SubScreen.QrAttendanceScanner },
        earlyDepartures = session.earlyDepartures,
        canRecordEarlyDeparture = session.effectiveRole != StaffRole.VICE_PRINCIPAL &&
            !session.effectiveRole.isStudentOrParent &&
            !session.effectiveRole.isTransportCrew &&
            (session.effectiveRole != StaffRole.WING_INCHARGE || session.resolvedWingAccess.canMarkOrSubmitAttendance),
        canEditEarlyDepartureTime = session.effectiveRole in setOf(
            StaffRole.SUPER_ADMIN, StaffRole.ADMIN, StaffRole.PRINCIPAL
        ),
        isExecutiveAdmin = session.effectiveRole in setOf(
            StaffRole.SUPER_ADMIN, StaffRole.ADMIN, StaffRole.PRINCIPAL
        ),
        onRecordEarlyDeparture = { stu, dateIso, recId, curStatus, origTime, depMillis, depLabel, reason, detail, parentName, rel, colName, colMob, rem, confirmed, onSaved ->
            session.familyWorkflowViewModel.recordEarlyDeparture(
                student = stu,
                dateIso = dateIso,
                attendanceRecordId = recId,
                currentAttendanceStatus = curStatus,
                originalAttendanceTimeLabel = origTime,
                departureTimeMillis = depMillis,
                departureTimeLabel = depLabel,
                reason = reason,
                reasonDetail = detail,
                parentGuardianName = parentName,
                collectorRelation = rel,
                collectorName = colName,
                collectorMobile = colMob,
                remarks = rem,
                teacherConfirmedHandover = confirmed,
                actorName = session.sessionDisplayName,
                onSaved = onSaved
            )
        },
        onRecordStudentReturn = { depRec, stu, retDate, retMillis, retLabel, retPerson, retRel, retRemarks ->
            session.familyWorkflowViewModel.recordStudentReturn(
                record = depRec,
                student = stu,
                returnDateIso = retDate,
                returnTimeMillis = retMillis,
                returnTimeLabel = retLabel,
                returnedByPersonName = retPerson,
                returnedByRelation = retRel,
                returnRemarks = retRemarks,
                actorName = session.sessionDisplayName
            )
        },
        onOpenEarlyDepartureReports = { nav.subScreen = SubScreen.EarlyDepartureReports },
        schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
        resolvedAcademicDataScope = session.resolvedAcademicDataScope,
        onShowMessage = { session.viewModel.showMessage(it) }
    )
}

@Composable
private fun RenderStudentsTab(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    val canEditSpecificStudent: (com.example.data.model.Student) -> Boolean = remember(
        session.permissions.actingAsPrincipal,
        session.effectiveRole,
        session.currentTeacherIdentity,
        session.selectedDateIso,
        session.classTeacherAssignments,
        session.attendanceDelegations,
        session.teacherSubjectMappings,
        session.ownPermissionGrant,
        session.timetableEntries,
        session.timetableTeacherDisplayName
    ) {
        { stu ->
            if (session.permissions.actingAsPrincipal) {
                true
            } else {
                val caps = CentralizedPermissionService.resolveClassCapabilities(
                    role = session.effectiveRole,
                    identity = session.currentTeacherIdentity,
                    settings = session.settings,
                    className = stu.className,
                    section = stu.section,
                    dateIso = session.selectedDateIso,
                    classTeacherAssignments = session.classTeacherAssignments,
                    delegations = session.attendanceDelegations,
                    subjectMappings = session.teacherSubjectMappings,
                    permissionGrant = session.ownPermissionGrant,
                    timetableEntries = session.timetableEntries,
                    teacherDisplayName = session.timetableTeacherDisplayName
                )
                caps.canEditAnyStudentField
            }
        }
    }
    val canAddInScope = session.permissions.actingAsPrincipal ||
        (session.permissions.canAddStudent &&
            (!session.teacherAccessScope.isRestrictedToAssignedClasses ||
                session.teacherAccessScope.classTeacherClasses.isNotEmpty()))

    StudentsListScreen(
        allStudents = session.scopedStudents,
        filteredStudents = session.scopedFilteredStudents,
        searchQuery = session.studentSearchQuery,
        selectedClass = session.selectedStudentClassFilter,
        selectedSection = session.selectedStudentSectionFilter,
        onSearchQueryChange = { session.viewModel.updateStudentSearchQuery(it) },
        onSelectClass = { session.viewModel.selectStudentClassFilter(it) },
        onSelectSection = { session.viewModel.selectStudentSectionFilter(it) },
        onClearFilters = { session.viewModel.clearStudentFilters() },
        permissions = session.permissions,
        resolvedAcademicDataScope = session.resolvedAcademicDataScope,
        onAddStudent = { nav.subScreen = SubScreen.AddStudent },
        onBatchImport = { nav.subScreen = SubScreen.BatchImport },
        onSelectStudent = { student -> nav.subScreen = SubScreen.StudentDetail(student.id) },
        schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
        classWhatsAppGroups = session.settings.classWhatsAppGroups,
        onOpenClassWhatsAppGroup = { cls, sec, msg ->
            nav.whatsAppGroupDialogState = WhatsAppGroupDialogState(cls, sec, msg)
        },
        onShowMessage = { session.viewModel.showMessage(it) },
        isBusy = session.isBusy,
        onQuickCreateStudent = { newStudent, onDone ->
            session.viewModel.createStudent(newStudent, onComplete = onDone)
        },
        onQuickUpdateStudent = { existing, updated, onDone ->
            if (!canEditSpecificStudent(existing)) {
                session.viewModel.showMessage("केवल कक्षा ${existing.className}-${existing.section} के कक्षा शिक्षक या प्राचार्य ही संपादन कर सकते हैं।")
                onDone(false)
            } else {
                session.viewModel.updateStudent(existing, updated, onComplete = onDone)
            }
        },
        onDeleteStudent = { target, onDone ->
            if (!session.permissions.actingAsPrincipal && !canEditSpecificStudent(target)) {
                session.viewModel.showMessage("केवल कक्षा शिक्षक या प्राचार्य ही विद्यार्थी रिकॉर्ड हटा सकते हैं।")
                onDone(false)
            } else {
                session.viewModel.deleteStudent(target, onComplete = onDone)
            }
        },
        onOpenFullEditForm = { target ->
            if (canEditSpecificStudent(target)) {
                nav.subScreen = SubScreen.StudentForm(target.id)
            } else {
                session.viewModel.showMessage("केवल कक्षा ${target.className}-${target.section} के कक्षा शिक्षक या प्राचार्य ही संपादन कर सकते हैं।")
            }
        },
        onOpenStudentIdCards = { studentId -> nav.subScreen = SubScreen.StudentIdCard(studentId) },
        teacherAccessScope = session.teacherAccessScope,
        canEditStudent = canEditSpecificStudent,
        canAddInCurrentScope = canAddInScope,
        availableSchoolClasses = session.settings.effectiveClasses,
        availableSchoolSections = session.settings.effectiveSections,
        onBulkMoveStudents = { selectedIds, targetClass, targetSection, onDone ->
            session.viewModel.bulkMoveStudentsToClassSection(
                context = session.context,
                studentIds = selectedIds,
                targetClassName = targetClass,
                targetSection = targetSection,
                attendanceRecords = session.attendanceRecords,
                dakshataMarksSheets = session.dakshataMarksSheets,
                dakshataCompetencyRecords = session.dakshataCompetencyRecords,
                dakshataRemedialPlans = session.dakshataRemedialPlans,
                onComplete = { report -> onDone(report != null) }
            )
        },
        attendanceNotices = session.attendanceNotices,
        studentAttendancePctById = remember(session.scopedStudents, session.scopedAttendanceRecords, session.attendanceNotices, session.settings) {
            val policy = com.example.data.model.AttendancePolicyConfig.fromSettings(session.settings)
            com.example.util.LowAttendanceAnalyticsEngine.buildAnalysisRows(
                students = session.scopedStudents,
                attendanceRecords = session.scopedAttendanceRecords,
                notices = session.attendanceNotices,
                policy = policy
            ).filter { it.workingDays > 0 }
                .associate { it.student.id to it.attendancePercentage }
        },
        lowAttendanceThresholdPct = session.settings.lowAttendanceThresholdPercent,
        onOpenStudentNotices = { stuId ->
            nav.subScreen = SubScreen.AttendanceNoticeManagement(studentIdFilter = stuId)
        },
        busRoutes = session.accessibleBusRoutes,
        onOpenStudentDirectory = { cls, sec ->
            nav.subScreen = SubScreen.StudentDirectory(
                initialGrade = cls.ifBlank { "ALL" },
                initialSection = sec.ifBlank { "ALL" }
            )
        },
        onOpenMinorityAutoIdentify = if (session.permissions.actingAsPrincipal || session.permissions.canEditAnyStudentField) {
            { nav.subScreen = SubScreen.MinorityAutoIdentify }
        } else null,
        onOpenMinorityReport = if (session.permissions.canViewReports || session.permissions.actingAsPrincipal) {
            { nav.subScreen = SubScreen.MinorityStudentReport }
        } else null
    )
}

@Composable
private fun RenderTransportTab(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    val isBusInchargeTeacher = (session.effectiveRole == StaffRole.TEACHER || session.effectiveRole == StaffRole.CLASS_TEACHER) &&
        session.accessibleBusRoutes.any {
            it.isInchargeTeacher(session.currentUserId, session.staffProfile?.resolvedUniqueId.orEmpty())
        }
    if (session.permissions.isTransportOnlyUser || isBusInchargeTeacher) {
        BusCrewDashboardScreen(
            staffProfile = session.staffProfile,
            effectiveRole = session.effectiveRole,
            allRoutes = session.accessibleBusRoutes,
            allStudents = session.students,
            transportRecords = session.transportAttendanceRecords,
            notifications = session.allRelevantNotifications,
            isBusy = session.isBusy || session.advIsBusy,
            statusBanner = session.advStatusBanner,
            errorMessage = session.advErrorMessage,
            onSubmitBusAttendance = { date, route, trip, entries, times, remarks, routeStudents, lockNow ->
                session.advancedAttendanceViewModel.submitAndLockBusAttendance(
                    ownerId = session.settings.ownerId,
                    authorizedUids = session.settings.authorizedUids,
                    dateIso = date,
                    route = route,
                    tripType = trip,
                    entries = entries,
                    entryTimestamps = times,
                    entryRemarks = remarks,
                    routeStudents = routeStudents,
                    markedByRole = session.effectiveRole,
                    markedByName = session.sessionDisplayName,
                    lockImmediately = lockNow
                )
            },
            onSignOut = { nav.showSignOutDialog = true },
            crossRouteRequests = session.busCrossRouteRequests,
            busAttendanceForDate = session.busAttendanceForDate,
            onSubmitCrossRouteRequest = { student, route, trip, dateIso, reason, onDone ->
                session.familyWorkflowViewModel.submitCrossRouteRequest(
                    student = student,
                    requestedRoute = route,
                    tripType = trip,
                    dateIso = dateIso,
                    reason = reason,
                    requesterName = session.sessionDisplayName,
                    onSuccess = onDone
                )
            },
            onMarkApprovedCrossRoute = { req, status ->
                session.familyWorkflowViewModel.markApprovedCrossRouteAttendance(
                    request = req,
                    boardingStatus = status,
                    markerName = session.sessionDisplayName
                )
            },
            fontSizeOption = session.fontSizeOption,
            onSelectFontSize = session.onSelectFontSize,
            themeOption = session.themeOption,
            onOpenThemeDialog = { nav.showThemeDialog = true },
            onOpenBusReports = { nav.subScreen = SubScreen.BusReports(0) }
        )
    } else {
        TransportManagementScreen(
            settings = session.settings,
            currentUserId = session.currentUserId,
            effectiveRole = session.effectiveRole,
            permissions = session.permissions,
            dateIso = session.selectedDateIso,
            routes = session.accessibleBusRoutes,
            students = session.students,
            transportRecords = session.transportAttendanceRecords,
            staffProfiles = session.combinedStaffDirectory,
            isBusy = session.isBusy,
            onPrevDay = { session.viewModel.shiftSelectedDate(-1) },
            onNextDay = { session.viewModel.shiftSelectedDate(1) },
            onTodayClick = { session.viewModel.setTodayDate() },
            onSaveBusRoute = { route, onDone -> session.viewModel.saveBusRoute(route, onDone) },
            onDeleteBusRoute = { route -> session.viewModel.deleteBusRoute(route) },
            onSaveTransportAttendance = { date, route, trip, entries, times ->
                session.viewModel.saveTransportAttendance(date, route, trip, entries, times)
            },
            onAssignStudentsToRoute = { assignIds, unassignIds, routeNo ->
                session.viewModel.assignStudentsToBusRoute(assignIds, unassignIds, routeNo)
            },
            onUpdateClassesAndSections = { clsList, secList ->
                session.viewModel.updateCustomClassesAndSections(clsList, secList)
            },
            onExportRouteReportPdf = { route, assigned, mRec, aRec ->
                session.onExportBusRoute(route, assigned, mRec, aRec, true)
            },
            onExportRouteReportCsv = { route, assigned, mRec, aRec ->
                session.onExportBusRoute(route, assigned, mRec, aRec, false)
            },
            onShowMessage = { session.viewModel.showMessage(it) },
            onOpenAdminBusRoutes = if (session.permissions.canManageBusRoutes) {
                { nav.subScreen = SubScreen.AdminBusRoutes }
            } else null,
            onOpenBusRouteMap = { nav.subScreen = SubScreen.BusRouteMap },
            onOpenTransportationImport = if (session.permissions.canManageBusRoutes) {
                { nav.subScreen = SubScreen.TransportationImport }
            } else null,
            scopedStudents = session.scopedStudents,
            teacherAccessScope = session.teacherAccessScope,
            resolvedAcademicDataScope = session.resolvedAcademicDataScope
        )
    }
}

@Composable
private fun RenderReportsTab(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    ReportsExportScreen(
        students = session.scopedStudents,
        attendanceSummary = session.scopedOverallSummary,
        missingInfoReport = session.missingInfoReport,
        isScanningMissingInfo = session.isScanningMissingInfo,
        permissions = session.permissions,
        onScanMissingInfo = { session.viewModel.scanMissingInfoFromFirestore() },
        onExportAttendancePdf = { saveToDevice -> session.onExportAttendancePdf(saveToDevice) },
        onExportWeeklyAttendancePdf = { saveToDevice -> session.onExportWeeklyAttendancePdf(saveToDevice) },
        onExportIndividualStudentPdf = { student, saveToDevice ->
            session.onExportIndividualStudentPdf(student, saveToDevice)
        },
        onExportStudents = { format, title, slug, list, saveToDevice ->
            session.onExportStudents(format, title, slug, list, saveToDevice)
        },
        onEditStudent = { student -> nav.subScreen = SubScreen.StudentForm(student.id) },
        onOpenPrintableAttendanceExport = {
            nav.attendancePrintDialogRequest = AttendancePrintDialogRequest(
                dateIso = session.selectedDateIso,
                className = session.scopedStudents.firstOrNull()?.className,
                section = null,
                scope = AttendancePrintScope.SPECIFIC_DATE_ALL_CLASSES
            )
        },
        onOpenMonthlyAttendancePdfExport = { session.onOpenMonthlyPdfDialog(null, null, null, null) },
        onOpenAppPresentation = null,
        onOpenDakshataExamSystem = { nav.subScreen = SubScreen.DakshataExamSystem },
        onOpenTermExamHub = { nav.subScreen = SubScreen.TermExaminationHub },
        onOpenPratibhaParv = { nav.subScreen = SubScreen.PratibhaParvModule },
        onOpenEnrollmentReport = { nav.subScreen = SubScreen.StudentEnrollmentReport },
        onOpenMinorityReport = { nav.subScreen = SubScreen.MinorityStudentReport },
        onOpenMinorityAutoIdentify = if (session.permissions.actingAsPrincipal || session.permissions.canEditAnyStudentField) {
            { nav.subScreen = SubScreen.MinorityAutoIdentify }
        } else null,
        onOpenLowAttendanceAnalysis = { nav.subScreen = SubScreen.LowAttendanceAnalysis },
        onOpenAttendanceNotices = { nav.subScreen = SubScreen.AttendanceNoticeManagement(null) },
        onOpenDailyAttendanceRegister = { nav.subScreen = SubScreen.DailyAttendanceRegister },
        onOpenEarlyDepartureReports = { nav.subScreen = SubScreen.EarlyDepartureReports },
        attendanceRecords = session.scopedAttendanceRecords,
        dailyTeacherAttendance = session.dailyTeacherAttendance,
        approvedTeachers = session.unifiedApprovedTeachers,
        timetableEntries = session.timetableEntries,
        termExamSchedules = session.termExamSchedules,
        termExamMarks = session.termExamMarks,
        dakshataExams = session.dakshataExams,
        dakshataMarksSheets = session.dakshataMarksSheets,
        pratibhaParvExams = session.pratibhaParvExams,
        pratibhaParvSheets = session.pratibhaParvSheets,
        selectedDateIso = session.selectedDateIso,
        lastAttendanceSyncMillis = session.lastAttendanceSyncMillis,
        onDownloadPdf = session.onSaveArtifactPdf,
        onDownloadCsv = session.onSaveArtifactCsv,
        onOpenClassTeacherReports = if (session.permissions.canViewClassTeacherReports || session.permissions.actingAsPrincipal || session.isSuperAdmin) {
            { nav.subScreen = SubScreen.ClassTeacherReports }
        } else null,
        onOpenBusReports = if (!session.effectiveRole.isStudentOrParent && !session.permissions.isStudentOrParent) {
            { nav.subScreen = SubScreen.BusReports(0) }
        } else null,
        busRoutesCount = session.accessibleBusRoutes.size,
        busStudentsCount = session.scopedStudents.count { com.example.util.BusReportEngine.isBusUsingStudent(it) },
        showAttendanceOptions = session.permissions.actingAsPrincipal ||
            session.canMarkAnyClassAttendance ||
            session.effectiveRole == StaffRole.REPORT_VIEWER ||
            (session.effectiveRole == StaffRole.WING_INCHARGE &&
                session.resolvedWingAccess.canAccessModule(com.example.data.model.WingModuleKey.ATTENDANCE_REPORTS))
    )
}

@Composable
private fun RenderAdminTab(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    AdminPanelScreen(
        settings = session.settings,
        staffProfile = session.staffProfile,
        currentUserId = session.currentUserId,
        isActualPrincipal = session.isActualPrincipal,
        previewTeacherMode = session.previewTeacherMode,
        isBusy = session.isBusy,
        onUpdateSettings = { session.viewModel.updatePermissions(it) },
        onToggleTeacherPreview = { session.viewModel.toggleTeacherPreview(it) },
        onAuthorizeTeacherUid = { uid -> session.viewModel.addAuthorizedTeacher(uid) },
        onRevokeTeacherUid = { uid -> session.viewModel.removeAuthorizedTeacher(uid) },
        onShowMessage = { session.viewModel.showMessage(it) },
        onSignOut = {
            session.performSignOut()
        },
        previewRoleOverride = session.previewRoleOverride,
        onSelectPreviewRole = { role -> session.viewModel.setPreviewRole(role) },
        onAuthorizeMemberWithRole = { uid, role -> session.viewModel.addAuthorizedMember(uid, role) },
        onUpdateOwnProfile = { name, desig, dob, mob ->
            session.viewModel.updateOwnStaffProfile(name, desig, dob, mob)
        },
        onOpenClassWhatsAppGroups = { nav.subScreen = SubScreen.ClassWhatsAppGroups },
        onOpenRoleDocumentConsole = { nav.subScreen = SubScreen.RoleAndDocumentAccess },
        isTransportOnlyUser = session.permissions.isTransportOnlyUser,
        busRoutesCount = session.accessibleBusRoutes.size,
        onOpenAdminBusRoutes = { nav.subScreen = SubScreen.AdminBusRoutes },
        onOpenBusRouteMap = { nav.subScreen = SubScreen.BusRouteMap },
        onOpenTransportationImport = { nav.subScreen = SubScreen.TransportationImport },
        registeredUsersCount = session.registeredUsers.size,
        activeRegisteredUserId = session.activeRegisteredSession?.userId,
        activeRegisteredUserName = session.activeRegisteredSession?.fullName,
        onOpenUserRegistration = { nav.subScreen = SubScreen.UserRegistration },
        onOpenCredentialSwitchDialog = { nav.showCredentialSwitchDialog = true },
        onClearRegisteredSession = { session.viewModel.clearRegisteredSession() },
        fontSizeOption = session.fontSizeOption,
        onSelectFontSize = session.onSelectFontSize,
        classAssignmentsCount = session.classTeacherAssignments.count { it.active },
        activeDelegationsCount = session.attendanceDelegations.count { it.isActiveOnDate(session.selectedDateIso) },
        subjectMappingsCount = session.teacherSubjectMappings.count { it.active },
        timetableSlotsCount = session.timetableEntries.size,
        onOpenClassTeacherAndDelegation = { nav.subScreen = SubScreen.ClassTeacherAndDelegation },
        onOpenTimetableAndSubjectMapping = { nav.subScreen = SubScreen.TimetableAndSubjectMapping },
        activeAnnouncementsCount = session.roleScopedAnnouncements.size,
        officialWhatsAppGroupsCount = session.officialWhatsAppGroups.count { it.active },
        onOpenSchoolAnnouncements = { nav.subScreen = SubScreen.SchoolAnnouncements },
        pendingTeacherRegistrationsCount = session.approvalSummary.pendingApproval,
        totalTeacherRegistrationsCount = session.unifiedTeacherTotalCount,
        onOpenTeacherApproval = { nav.subScreen = SubScreen.TeacherApprovalManagement },
        teacherGrantsCount = session.allTeacherGrants.size,
        onOpenTeacherPermissions = { nav.subScreen = SubScreen.TeacherPermissions },
        modificationAuditsCount = session.modificationAudits.size,
        onOpenPrincipalAttendanceControl = { nav.subScreen = SubScreen.PrincipalAttendanceControl },
        deliveryLogsCount = session.deliveryLogs.size,
        failedDeliveryLogsCount = session.deliveryLogs.count {
            it.statusEnum == NotificationDeliveryStatus.FAILED ||
                it.statusEnum == NotificationDeliveryStatus.PENDING
        },
        onOpenNotificationDeliveryCenter = { nav.subScreen = SubScreen.NotificationDeliveryCenter },
        onOpenStudentIdCards = { nav.subScreen = SubScreen.StudentIdCard(null) },
        latestAppRelease = session.latestAppRelease,
        onOpenAppReleaseManager = { nav.showAppReleaseManagerDialog = true },
        onOpenAppPresentation = null,
        onOpenDakshataExamSystem = { nav.subScreen = SubScreen.DakshataExamSystem },
        onOpenStaffBatchImport = { nav.subScreen = SubScreen.StaffBatchImport },
        staffDirectoryCount = session.unifiedTeacherTotalCount,
        onOpenStaffDirectory = { nav.subScreen = SubScreen.StaffDirectory },
        onOpenTeacherClassMapping = { nav.subScreen = SubScreen.TeacherClassSubjectMapping() },
        todayArrangementsCount = session.teacherArrangements.count {
            it.active && it.dateIso == session.selectedDateIso
        },
        pendingLeaveApplicationsCount = session.studentLeaveApplications.count {
            it.statusEnum == com.example.data.model.LeaveApplicationStatus.PENDING
        },
        pendingCrossRouteRequestsCount = session.busCrossRouteRequests.count {
            it.statusEnum == com.example.data.model.CrossRouteRequestStatus.PENDING
        },
        onOpenStudentLeaves = { nav.subScreen = SubScreen.StudentLeaveManagement },
        onOpenParentStudentLinking = { nav.subScreen = SubScreen.ParentStudentLinking },
        onOpenBusCrossRouteApprovals = { nav.subScreen = SubScreen.BusCrossRouteApprovals },
        wingInchargesCount = session.allTeacherGrants.count {
            it.wingAccessEnabled && it.wingStatusEnum == com.example.data.model.WingAccessStatus.ACTIVE
        },
        onOpenWingInchargeManagement = { nav.subScreen = SubScreen.WingInchargeManagement },
        isVerifiedSuperAdminOwner = session.isVerifiedSuperAdminOwner,
        canApproveAttendance = session.permissions.canApproveAttendance,
        pendingAttendanceApprovalsCount = session.pendingAttendanceApprovalsCount,
        onOpenAttendanceApproval = { nav.subScreen = SubScreen.AttendanceApproval },
        onOpenOwnerSuperAdminConsole = if (session.isVerifiedSuperAdminOwner) {
            {
                nav.ownerConsoleInitialTab = 0
                nav.subScreen = SubScreen.OwnerSuperAdminConsole
            }
        } else null,
        onOpenDatabaseMigration = if (session.isVerifiedSuperAdminOwner) {
            {
                nav.ownerConsoleInitialTab = com.example.ui.screens.OWNER_CONSOLE_DATABASE_TAB_INDEX
                nav.subScreen = SubScreen.OwnerSuperAdminConsole
            }
        } else null,
        themeOption = session.themeOption,
        onOpenThemeDialog = { nav.showThemeDialog = true },
        userPhotoBase64 = session.currentUserPhotoBase64,
        onOpenProfilePhotoEditor = { nav.showProfilePhotoDialog = true },
        canManageUserPermissions = session.isActualPrincipal ||
            session.isSuperAdmin ||
            session.permissions.canManagePermissions ||
            session.permissions.canManageDynamicPermissions,
        userPermissionOverridesCount = session.allUserPermissionOverrides.count { it.hasAnyActiveOverride() },
        onOpenUserPermissionOverrides = { nav.subScreen = SubScreen.UserPermissionOverrides }
    )
}
