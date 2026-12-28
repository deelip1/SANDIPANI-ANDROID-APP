package com.example

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.example.data.model.AppNotificationType
import com.example.data.model.ManualModuleAction
import com.example.data.model.NotificationExpiryPreset
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.TeacherApprovalAssignment
import com.example.ui.navigation.MainTab
import com.example.util.BundledTeacherStaffProvisioner
import com.example.util.UserManualPreferenceStore
import kotlinx.coroutines.launch
import java.util.Locale
import com.example.ui.screens.AddStudentScreen
import com.example.ui.screens.AdminBusRoutesScreen
import com.example.ui.screens.AppUserManualScreen
import com.example.ui.screens.ApprovalCredentialsEmailDialog
import com.example.ui.screens.BatchImportScreen
import com.example.ui.screens.BusRouteMapScreen
import com.example.ui.screens.ClassTeacherAndDelegationScreen
import com.example.ui.screens.ClassWhatsAppGroupsScreen
import com.example.ui.screens.LocationTrackerScreen
import com.example.ui.screens.LowAttendanceAnalysisScreen
import com.example.ui.screens.NotificationDeliveryCenterScreen
import com.example.ui.screens.NotificationsCenterScreen
import com.example.ui.screens.PrincipalAttendanceControlScreen
import com.example.ui.screens.QrAttendanceScannerScreen
import com.example.ui.screens.RecordStudentAttendanceScreen
import com.example.ui.screens.RoleAndDocumentAccessScreen
import com.example.ui.screens.SchoolAiChatScreen
import com.example.ui.screens.SchoolAnnouncementsScreen
import com.example.ui.screens.SchoolTimetableStudioScreen
import com.example.ui.screens.StaffBatchImportScreen
import com.example.ui.screens.StaffManagementScreen
import com.example.ui.screens.StaffRecordFormScreen
import com.example.ui.screens.StudentAttendanceNoticeScreen
import com.example.ui.screens.StudentDetailScreen
import com.example.ui.screens.StudentEnrollmentReportScreen
import com.example.ui.screens.StudentFormScreen
import com.example.ui.screens.StaffIdCardScreen
import com.example.ui.screens.StudentIdCardScreen
import com.example.ui.screens.TeacherApprovalModule
import com.example.ui.screens.TeacherClassSubjectMappingScreen
import com.example.ui.screens.TeacherPermissionManagementScreen
import com.example.ui.screens.TimetableAndSubjectMappingScreen
import com.example.ui.screens.TimetableScreen
import com.example.ui.screens.BusCrossRouteApprovalScreen
import com.example.ui.screens.ParentStudentLinkingScreen
import com.example.ui.screens.StudentLeaveModuleScreen
import com.example.ui.screens.TransportImportExecutionSummary
import com.example.ui.screens.TransportationImportScreen
import com.example.ui.screens.UserRegistrationScreen
import com.example.ui.screens.dakshata.DakshataHubScreen
import com.example.util.AdvancedAttendanceAndPermissionHelper
import com.example.util.CommunicationAndLocationHelper
import com.example.util.CommunicationBroadcastHelper
import com.example.util.ExportManager
import com.example.util.PrintableOutputAction

/**
 * Full-screen sub-screen router. Returns `true` when an active sub-screen is rendered.
 * Split across focused sub-routers to keep each Composable compact and fast to compile.
 */
@Composable
internal fun SchoolSubScreenHost(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
): Boolean {
    val screen = nav.subScreen
    if (screen == SubScreen.None) return false

    // Strict zero-bypass guard: prevent Wing In-charge from opening unauthorized sub-screens
    if (session.effectiveRole == StaffRole.WING_INCHARGE && !session.permissions.actingAsPrincipal) {
        if (!isWingInchargeAllowedSubScreen(screen, session.resolvedWingAccess)) {
            nav.subScreen = SubScreen.None
            session.viewModel.showMessage("इस मॉड्यूल या क्रिया की अनुमति आपके विंग प्रभारी खाते में सक्षम नहीं है।")
            return false
        }
    }

    val activePreview = session.previewRoleOverride
    val showPreviewBanner = session.isActualPrincipal && activePreview != null

    var rendered = false
    if (showPreviewBanner && activePreview != null) {
        androidx.compose.foundation.layout.Column(
            modifier = androidx.compose.ui.Modifier.fillMaxSize()
        ) {
            com.example.ui.components.LiveRolePreviewBanner(
                previewRole = activePreview,
                actualRole = session.currentStaffRole,
                applyStatusBarPadding = true,
                onSwitchPreviewRole = { nav.showLiveRolePreviewDialog = true },
                onExitPreview = {
                    session.viewModel.setPreviewRole(null)
                    nav.subScreen = SubScreen.None
                    nav.currentTab = MainTab.DASHBOARD
                    session.viewModel.showMessage("लाइव रोल प्रीव्यू बंद किया गया — ${session.currentStaffRole.hindiLabel} मोड सक्रिय।")
                }
            )
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                rendered = renderAdminAndStaffSubScreens(screen, session, nav) ||
                    renderAcademicAndCommSubScreens(screen, session, nav) ||
                    renderApprovalAndOpsSubScreens(screen, session, nav) ||
                    renderStudentAndAttendanceSubScreens(screen, session, nav)
            }
        }
    } else {
        rendered = renderAdminAndStaffSubScreens(screen, session, nav) ||
            renderAcademicAndCommSubScreens(screen, session, nav) ||
            renderApprovalAndOpsSubScreens(screen, session, nav) ||
            renderStudentAndAttendanceSubScreens(screen, session, nav)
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

    return rendered
}

@Composable
private fun renderAdminAndStaffSubScreens(
    screen: SubScreen,
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
): Boolean {
    when (screen) {
        is SubScreen.UserManual -> {
            val userManualKey = session.activeRegisteredSession?.userId?.takeIf { it.isNotBlank() }
                ?: session.currentUserId
            val markSeenAndClose: () -> Unit = {
                session.scope.launch {
                    runCatching {
                        UserManualPreferenceStore.markFirstLoginManualSeen(session.context, userManualKey)
                    }
                }
                nav.subScreen = SubScreen.None
            }
            AppUserManualScreen(
                effectiveRole = session.effectiveRole,
                userDisplayName = session.sessionDisplayName,
                isFirstLoginPrompt = screen.isFirstLoginPrompt,
                onClose = markSeenAndClose,
                onQuickJumpToModule = { action ->
                    session.scope.launch {
                        runCatching {
                            UserManualPreferenceStore.markFirstLoginManualSeen(session.context, userManualKey)
                        }
                    }
                    when (action) {
                        ManualModuleAction.OPEN_DASHBOARD -> {
                            nav.subScreen = SubScreen.None
                            if (MainTab.DASHBOARD in session.visibleTabs) nav.currentTab = MainTab.DASHBOARD
                        }
                        ManualModuleAction.OPEN_STUDENTS -> {
                            nav.subScreen = SubScreen.None
                            if (MainTab.STUDENTS in session.visibleTabs) nav.currentTab = MainTab.STUDENTS
                        }
                        ManualModuleAction.OPEN_ATTENDANCE -> {
                            nav.subScreen = SubScreen.None
                            if (MainTab.ATTENDANCE in session.visibleTabs) nav.currentTab = MainTab.ATTENDANCE
                        }
                        ManualModuleAction.OPEN_TIMETABLE -> {
                            if (MainTab.TIMETABLE in session.visibleTabs) {
                                nav.subScreen = SubScreen.None
                                nav.currentTab = MainTab.TIMETABLE
                            } else {
                                nav.subScreen = SubScreen.DailyTimetable()
                            }
                        }
                        ManualModuleAction.OPEN_DAKSHATA -> nav.subScreen = SubScreen.DakshataExamSystem
                        ManualModuleAction.OPEN_STAFF_DIRECTORY -> {
                            if (session.permissions.actingAsPrincipal) {
                                nav.subScreen = SubScreen.StaffDirectory
                            } else {
                                nav.subScreen = SubScreen.None
                                session.viewModel.showMessage("स्टाफ डायरेक्टरी प्रबंधन केवल प्राचार्य / एडमिन के लिए उपलब्ध है।")
                            }
                        }
                        ManualModuleAction.OPEN_TRANSPORT -> {
                            nav.subScreen = SubScreen.None
                            if (MainTab.TRANSPORT in session.visibleTabs) nav.currentTab = MainTab.TRANSPORT
                        }
                        ManualModuleAction.OPEN_REPORTS -> {
                            nav.subScreen = SubScreen.None
                            if (MainTab.REPORTS in session.visibleTabs) nav.currentTab = MainTab.REPORTS
                        }
                        ManualModuleAction.OPEN_ANNOUNCEMENTS -> nav.subScreen = SubScreen.SchoolAnnouncements
                        ManualModuleAction.OPEN_ADMIN -> {
                            nav.subScreen = SubScreen.None
                            if (MainTab.ADMIN in session.visibleTabs) nav.currentTab = MainTab.ADMIN
                        }
                    }
                }
            )
            return true
        }

        SubScreen.AiChat -> {
            SchoolAiChatScreen(
                chatViewModel = session.aiChatViewModel,
                liveSchoolContext = session.liveSchoolContext,
                onBack = { nav.subScreen = SubScreen.None },
                onShowMessage = { session.viewModel.showMessage(it) }
            )
            return true
        }

        SubScreen.LocationTracker -> {
            LocationTrackerScreen(
                checkIns = session.locationCheckIns,
                students = session.students,
                currentDisplayName = session.sessionDisplayName,
                activeRole = session.effectiveRole,
                permissions = session.permissions,
                isBusy = session.isBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onSaveCheckIn = { name, role, cls, sec, lat, lng, acc, note ->
                    session.viewModel.recordLocationCheckIn(name, role, cls, sec, lat, lng, acc, note)
                },
                onShowMessage = { session.viewModel.showMessage(it) },
                hasMoreCheckIns = session.hasMoreLocationCheckIns,
                isLoadingMoreCheckIns = session.isLoadingMoreLocationCheckIns,
                onLoadMoreCheckIns = { session.viewModel.loadMoreLocationCheckIns() }
            )
            return true
        }

        SubScreen.OwnerSuperAdminConsole -> {
            com.example.ui.screens.OwnerSuperAdminConsoleScreen(
                isVerifiedSuperAdminOwner = session.isVerifiedSuperAdminOwner,
                settings = session.settings,
                staffProfiles = session.combinedStaffDirectory,
                auditLogs = session.auditLogs,
                isBusy = session.isBusy,
                onSaveDynamicPermissionMatrix = { roleMatrix, userOverrides, summary ->
                    session.viewModel.saveDynamicPermissionMatrix(roleMatrix, userOverrides, summary)
                },
                onSaveDynamicPermissionMatrixWithResult = { roleMatrix, userOverrides, summary, notifyUsers, broadcastToAll, affectedUids, onResult ->
                    session.viewModel.saveDynamicPermissionMatrix(
                        roleMatrix = roleMatrix,
                        userOverrides = userOverrides,
                        changeSummary = summary,
                        notifyUsers = notifyUsers,
                        broadcastToAllUsers = broadcastToAll,
                        affectedUserUids = affectedUids,
                        onDetailedResult = onResult
                    )
                },
                onToggleSuperAdminNotifications = { enabled ->
                    session.viewModel.updateSuperAdminGovernanceSettings(
                        superAdminNotificationsEnabled = enabled
                    )
                },
                onSetSchoolDefaultTheme = { chosenTheme, notifyUsers ->
                    session.onSetSchoolDefaultTheme(chosenTheme, notifyUsers)
                },
                onAppointPrincipal = { uid, name, email, empId, desig, fromDate, toDate, remarks ->
                    session.viewModel.appointPrincipalByOwner(
                        targetUid = uid,
                        targetName = name,
                        targetEmail = email,
                        employeeId = empId,
                        designation = desig,
                        effectiveFromDate = fromDate,
                        effectiveToDate = toDate,
                        remarks = remarks
                    )
                },
                onAppointPrincipalWithNotify = { uid, name, email, empId, desig, fromDate, toDate, remarks, notifyUsers ->
                    session.viewModel.appointPrincipalByOwner(
                        targetUid = uid,
                        targetName = name,
                        targetEmail = email,
                        employeeId = empId,
                        designation = desig,
                        effectiveFromDate = fromDate,
                        effectiveToDate = toDate,
                        remarks = remarks,
                        notifyUsers = notifyUsers
                    )
                },
                onUpdatePrincipalStatus = { apptId, targetUid, newStatus, remarks ->
                    session.viewModel.updatePrincipalAppointmentStatus(
                        appointmentId = apptId,
                        targetUid = targetUid,
                        newStatus = newStatus,
                        remarks = remarks
                    )
                },
                onUpdatePrincipalStatusWithNotify = { apptId, targetUid, newStatus, remarks, notifyUsers ->
                    session.viewModel.updatePrincipalAppointmentStatus(
                        appointmentId = apptId,
                        targetUid = targetUid,
                        newStatus = newStatus,
                        remarks = remarks,
                        notifyUsers = notifyUsers
                    )
                },
                onOpenLiveRolePreview = { nav.showLiveRolePreviewDialog = true },
                onOpenAppPresentation = if (session.isVerifiedSuperAdminOwner) {
                    { nav.showAppPresentationDialog = true }
                } else null,
                onAppointVicePrincipal = { uid, name, email, empId, desig, wingScope, fromDate, toDate, remarks, notifyUsers ->
                    session.viewModel.appointVicePrincipalByOwner(
                        targetUid = uid,
                        targetName = name,
                        targetEmail = email,
                        employeeId = empId,
                        designation = desig,
                        wingScope = wingScope,
                        effectiveFromDate = fromDate,
                        effectiveToDate = toDate,
                        remarks = remarks,
                        notifyUsers = notifyUsers
                    )
                },
                onUpdateVicePrincipalStatus = { apptId, targetUid, newStatus, remarks, notifyUsers ->
                    session.viewModel.updateVicePrincipalAppointmentStatus(
                        appointmentId = apptId,
                        targetUid = targetUid,
                        newStatus = newStatus,
                        remarks = remarks,
                        notifyUsers = notifyUsers
                    )
                },
                onBack = { nav.subScreen = SubScreen.None },
                currentZoomLabel = com.example.util.DisplayZoomOption.fromScale(session.fontSizeOption.scaleFactor).percentLabel,
                onOpenZoomDialog = { nav.showFontSizeDialog = true },
                actorName = session.sessionDisplayName,
                initialTabIndex = nav.ownerConsoleInitialTab
            )
            return true
        }

        SubScreen.AttendanceApproval -> {
            com.example.ui.screens.AttendanceApprovalScreen(
                attendanceRecords = session.scopedAttendanceRecords,
                students = session.scopedStudents,
                currentUserId = session.currentUserId,
                canApproveAttendance = session.permissions.canApproveAttendance,
                academicSession = session.settings.academicSession,
                isBusy = session.attendanceIsSaving || session.isBusy,
                onReviewDecision = { record, decision, remark ->
                    session.attendanceViewModel.reviewAttendanceSubmission(
                        ownerId = session.settings.ownerId,
                        record = record,
                        decision = decision,
                        remark = remark,
                        permissions = session.permissions,
                        actorName = session.sessionDisplayName
                    )
                },
                onRepairStuckAdminRecords = { stuckRecords, onDone ->
                    session.attendanceViewModel.repairStuckAdminAttendance(
                        ownerId = session.settings.ownerId,
                        records = stuckRecords,
                        actorName = session.sessionDisplayName,
                        actorRole = session.effectiveRole,
                        onComplete = onDone
                    )
                },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        SubScreen.RoleAndDocumentAccess -> {
            RoleAndDocumentAccessScreen(
                settings = session.settings,
                schoolStaffProfiles = session.schoolStaffProfiles,
                currentUserId = session.currentUserId,
                isActualPrincipal = session.isActualPrincipal,
                previewRoleOverride = session.previewRoleOverride,
                isBusy = session.isBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onUpdateSettings = { session.viewModel.updatePermissions(it) },
                onUpdateSettingsWithResult = { updated, onResult ->
                    session.viewModel.updatePermissions(updated, onResult)
                },
                onAuthorizeMember = { uid, role -> session.viewModel.addAuthorizedMember(uid, role) },
                onUpdateMemberRole = { uid, newRole -> session.viewModel.updateMemberRole(uid, newRole) },
                onRevokeMember = { uid -> session.viewModel.removeAuthorizedTeacher(uid) },
                onSelectPreviewRole = { role -> session.viewModel.setPreviewRole(role) },
                isVerifiedSuperAdminOwner = session.isVerifiedSuperAdminOwner,
                onOpenOwnerSuperAdminConsole = if (session.isVerifiedSuperAdminOwner) {
                    {
                        nav.ownerConsoleInitialTab = 0
                        nav.subScreen = SubScreen.OwnerSuperAdminConsole
                    }
                } else null,
                onOpenUserPermissionOverrides = { nav.subScreen = SubScreen.UserPermissionOverrides }
            )
            return true
        }

        SubScreen.UserPermissionOverrides -> {
            val canManagePerms = session.permissions.actingAsPrincipal ||
                session.isSuperAdmin ||
                session.permissions.canManagePermissions ||
                session.permissions.canManageDynamicPermissions
            com.example.ui.screens.UserPermissionOverridesScreen(
                canManageUserPermissions = canManagePerms,
                actorRole = session.currentStaffRole,
                actorEmail = session.sessionEmail,
                actorPermissions = session.permissions,
                settings = session.settings,
                staffDirectory = session.combinedStaffDirectory,
                existingOverrides = session.allUserPermissionOverrides,
                auditLogs = session.permissionAuditLogs,
                isBusy = session.isBusy,
                snackbarHostState = session.snackbarHostState,
                onSaveOverride = { targetProfile, modules, dataScope, note, expiresAtMillis, onDone ->
                    session.viewModel.saveUserPermissionOverride(
                        targetProfile = targetProfile,
                        modules = modules,
                        dataScope = dataScope,
                        note = note,
                        expiresAtMillis = expiresAtMillis,
                        onComplete = onDone
                    )
                },
                onResetOverride = { targetProfile, note, onDone ->
                    session.viewModel.resetUserPermissionOverride(
                        targetProfile = targetProfile,
                        note = note,
                        onComplete = onDone
                    )
                },
                onBack = { nav.subScreen = SubScreen.None },
                hasMoreAuditLogs = session.hasMorePermissionAuditLogs,
                isLoadingMoreAuditLogs = session.isLoadingMorePermissionAuditLogs,
                onLoadMoreAuditLogs = { session.viewModel.loadMorePermissionAuditLogs() }
            )
            return true
        }

        SubScreen.AdminBusRoutes -> {
            AdminBusRoutesScreen(
                routes = session.accessibleBusRoutes,
                students = session.students,
                staffProfiles = session.combinedStaffDirectory,
                canManageRoutes = session.permissions.canManageBusRoutes,
                isBusy = session.isBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onSaveRoute = { route, onDone -> session.viewModel.saveBusRoute(route, onDone) },
                onDeleteRoute = { route -> session.viewModel.deleteBusRoute(route) },
                onShowMessage = { session.viewModel.showMessage(it) },
                onOpenBusRouteMap = { nav.subScreen = SubScreen.BusRouteMap },
                onOpenTransportationImport = if (session.permissions.canManageBusRoutes) {
                    { nav.subScreen = SubScreen.TransportationImport }
                } else null,
                staffRecords = session.staffDirectoryRecords
            )
            return true
        }

        SubScreen.TransportationImport -> {
            TransportationImportScreen(
                existingRoutes = session.accessibleBusRoutes,
                existingStudents = session.students,
                existingStaff = session.staffDirectoryRecords,
                canManageRoutes = session.permissions.canManageBusRoutes,
                isBusy = session.isBusy || session.staffDirIsBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onOpenBusRoutesMaster = { nav.subScreen = SubScreen.AdminBusRoutes },
                onSaveTemplateExcel = { artifact -> session.onSaveArtifactExcel(artifact) },
                onSaveTemplateCsv = { artifact -> session.onSaveArtifactCsv(artifact) },
                onExecuteImport = { plan, sourceFileName ->
                    runCatching {
                        val routeAndStudentRes = session.viewModel.bulkUpsertBusRoutesAndStudentsSuspend(
                            routesToUpsert = plan.allRoutesToUpsert,
                            studentAllocations = plan.studentAllocations.map {
                                Triple(it.studentId, it.routeNo, it.transportMode.name)
                            },
                            optionalVillageByStudentId = plan.studentAllocations
                                .filter { it.stopName.isNotBlank() }
                                .associate { it.studentId to it.stopName },
                            datasetLabel = plan.datasetType.hindiLabel,
                            sourceFileName = sourceFileName,
                            plannedStaffCount = plan.staffToUpsert.size,
                            skippedCount = plan.skippedRowCount
                        ).getOrThrow()

                        var staffCreated = 0
                        var staffUpdated = 0
                        if (plan.staffToUpsert.isNotEmpty()) {
                            val staffRes = session.staffManagementViewModel.bulkUpsertTransportStaffRecordsSuspend(
                                candidates = plan.staffToUpsert,
                                actorName = session.sessionDisplayName
                            ).getOrThrow()
                            staffCreated = staffRes.first
                            staffUpdated = staffRes.second
                        }

                        TransportImportExecutionSummary(
                            datasetType = plan.datasetType,
                            sourceFileName = sourceFileName,
                            routesCreated = routeAndStudentRes.first,
                            routesUpdated = routeAndStudentRes.second,
                            staffCreated = staffCreated,
                            staffUpdated = staffUpdated,
                            studentsMapped = routeAndStudentRes.third,
                            skippedCount = plan.skippedRowCount,
                            warnings = plan.warnings
                        )
                    }
                },
                onShowMessage = { session.viewModel.showMessage(it) },
                importHistoryLogs = session.auditLogs,
                actorName = session.sessionDisplayName
            )
            return true
        }

        SubScreen.BusRouteMap -> {
            BusRouteMapScreen(
                routes = session.accessibleBusRoutes,
                liveLocations = session.busLiveLocations,
                gpsDevices = session.busGpsDevices,
                students = session.students,
                effectiveRole = session.effectiveRole,
                canManageRoutes = session.permissions.canManageBusRoutes ||
                    session.permissions.actingAsPrincipal ||
                    session.effectiveRole == StaffRole.BUS_INCHARGE,
                canBroadcastLocation = session.permissions.actingAsPrincipal ||
                    session.effectiveRole.isTransportCrew ||
                    session.permissions.canMarkTransportAttendance,
                isBusy = session.isBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onPublishLiveLocation = { route, lat, lng, speed, bearing, acc, note ->
                    session.viewModel.publishBusLiveLocation(route, lat, lng, speed, bearing, acc, note)
                },
                onSaveRouteWaypoints = { route, waypoints, onDone ->
                    session.viewModel.updateBusRouteWaypoints(route, waypoints, onDone)
                },
                onConnectBusGpsDevice = { route, deviceId, simProvider, mode, webhook, active, lat, lng, acc, onVerified ->
                    session.viewModel.saveAndVerifyBusGpsDevice(
                        route = route,
                        deviceIdOrImei = deviceId,
                        simOrProvider = simProvider,
                        trackingMode = mode,
                        webhookOrApiEndpoint = webhook,
                        active = active,
                        verifiedLatitude = lat,
                        verifiedLongitude = lng,
                        accuracyMeters = acc,
                        onComplete = onVerified
                    )
                },
                onNotifyBusUsersGpsActive = { device ->
                    val expiry24h = System.currentTimeMillis() + 24L * 3_600_000L
                    session.communicationViewModel.broadcastAnnouncement(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        canPostNotice = true,
                        title = "🚌 लाइव बस GPS सक्रिय — ${device.busNumber} (${device.routeNo})",
                        message = "बधाई हो! बस ${device.busNumber} (${device.routeNo} — ${device.routeName}) पर GPS डिवाइस (${device.deviceIdOrImei}) सफलतापूर्वक जुड़ गया है और सक्रिय रूप से कार्य कर रहा है। विद्यार्थी व अभिभावक अब 'लाइव बस मैप' में वास्तविक समय की लोकेशन और ETA देख सकते हैं।",
                        priority = com.example.data.model.AnnouncementPriority.INFO,
                        audience = com.example.data.model.AnnouncementAudience.STUDENTS_PARENTS,
                        pinned = false,
                        senderName = session.sessionDisplayName,
                        senderRole = if (session.currentStaffRole.isAdminOrPrincipal) session.currentStaffRole.name else "PRINCIPAL",
                        expiresAtMillis = expiry24h
                    ) { ok ->
                        if (ok) {
                            session.viewModel.showMessage("📢 बस ${device.busNumber} के विद्यार्थियों व अभिभावकों को लाइव GPS सूचना भेजी गई!")
                        }
                    }
                },
                onShowMessage = { session.viewModel.showMessage(it) }
            )
            return true
        }

        SubScreen.UserRegistration -> {
            UserRegistrationScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                registeredUsers = session.registeredUsers,
                isActualPrincipal = session.isActualPrincipal,
                isBusy = session.isBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onRegisterUser = { id, name, email, mob, role, desig, cls, sec, bus, pw, onDone ->
                    session.viewModel.registerNewUser(id, name, email, mob, role, desig, cls, sec, bus, pw, onDone)
                },
                onUpdateUser = { existing, name, email, mob, role, desig, cls, sec, bus, active, onDone ->
                    session.viewModel.updateRegisteredUserDetails(existing, name, email, mob, role, desig, cls, sec, bus, active, onDone)
                },
                onResetPassword = { target, newPw, onDone ->
                    session.viewModel.resetRegisteredUserPassword(target, newPw, onDone)
                },
                onDeleteUser = { target -> session.viewModel.deleteRegisteredUser(target) },
                onShowMessage = { session.viewModel.showMessage(it) },
                onOpenStaffBatchImport = { nav.subScreen = SubScreen.StaffBatchImport }
            )
            return true
        }

        SubScreen.StaffBatchImport -> {
            StaffBatchImportScreen(
                isActualPrincipal = session.isActualPrincipal,
                existingUsers = session.registeredUsers,
                isBusy = session.isBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onConfirmBulkImport = { candidates, onDone ->
                    session.viewModel.bulkRegisterSchoolUsers(candidates, onDone)
                },
                onShareArtifact = { artifact ->
                    ExportManager.shareExportedFile(session.context, artifact)
                },
                onShowMessage = { session.viewModel.showMessage(it) }
            )
            return true
        }

        SubScreen.StaffDirectory -> {
            var isSyncingBundled by remember { mutableStateOf(false) }
            val registeredIds = remember(session.registeredUsers) {
                session.registeredUsers.map { it.userId.trim().uppercase(Locale.ROOT) }.toSet()
            }
            val duplicateClusters = remember(
                session.unifiedTeachers,
                session.staffDirectoryRecords,
                session.teacherSubjectMappings,
                session.classTeacherAssignments,
                session.timetableEntries,
                session.attendanceRecords
            ) {
                com.example.util.StaffDuplicateMergeEngine.detectDuplicateClusters(
                    unifiedRecords = session.unifiedTeachers,
                    staffRecords = session.staffDirectoryRecords,
                    mappings = session.teacherSubjectMappings,
                    classTeacherAssignments = session.classTeacherAssignments,
                    timetableEntries = session.timetableEntries,
                    attendanceRecords = session.attendanceRecords
                )
            }
            StaffManagementScreen(
                staffRecords = session.staffDirectoryRecords,
                canManageStaff = session.permissions.actingAsPrincipal || session.isActualPrincipal,
                isBusy = session.staffDirIsBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onAddStaffClick = { nav.subScreen = SubScreen.StaffRecordForm(null) },
                onEditStaffClick = { rec ->
                    nav.subScreen = SubScreen.StaffRecordForm(rec.id.ifBlank { rec.employeeCode.ifBlank { null } })
                },
                onDeleteStaff = { rec -> session.staffManagementViewModel.deleteStaffRecord(rec) },
                onBulkImportStaff = { candidates, onDone ->
                    session.staffManagementViewModel.bulkImportStaffRecords(
                        candidates = candidates,
                        actorName = session.sessionDisplayName,
                        onComplete = onDone
                    )
                },
                onSaveCsvArtifact = { artifact -> session.onSaveArtifactCsv(artifact) },
                onShareCsvArtifact = { artifact ->
                    ExportManager.shareExportedFile(session.context, artifact)
                },
                onShowMessage = { session.viewModel.showMessage(it) },
                registeredUserIds = registeredIds,
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                isProvisioningBundledTeachers = isSyncingBundled,
                duplicateStaffCount = session.duplicateStaffCount,
                unifiedTeachers = session.unifiedTeachers,
                duplicateClusters = duplicateClusters,
                onMergeDuplicateCluster = { primary, duplicates, onDone ->
                    session.staffManagementViewModel.mergeDuplicateStaffProfiles(
                        primary = primary,
                        duplicates = duplicates,
                        actorName = session.sessionDisplayName,
                        onComplete = onDone
                    )
                },
                onCleanupDuplicates = {
                    session.staffManagementViewModel.deduplicateStaffDirectory()
                },
                onOpenStaffIdCards = { staffId ->
                    nav.subScreen = SubScreen.StaffIdCard(staffId)
                },
                isVerifiedSuperAdminOwner = session.isVerifiedSuperAdminOwner,
                onChangeStaffRole = { staffRec, newRole ->
                    if (!session.isVerifiedSuperAdminOwner && (newRole == StaffRole.PRINCIPAL || newRole == StaffRole.SUPER_ADMIN)) {
                        session.viewModel.showMessage("केवल Owner / Super Admin ही Principal भूमिका नियुक्त कर सकते हैं।")
                    } else {
                        val updatedRecord = staffRec.copy(
                            role = newRole.name,
                            designation = staffRec.designation.ifBlank { newRole.hindiLabel }
                        )
                        session.staffManagementViewModel.saveStaffRecord(
                            record = updatedRecord,
                            actorName = session.sessionDisplayName
                        )
                        val cleanEmail = staffRec.email.trim().lowercase(Locale.ROOT)
                        val cleanCode = staffRec.employeeCode.trim().uppercase(Locale.ROOT)
                        val matchedProfile = session.schoolStaffProfiles.firstOrNull { prof ->
                            (cleanEmail.isNotBlank() && prof.email.trim().lowercase(Locale.ROOT) == cleanEmail) ||
                                (cleanCode.isNotBlank() && (
                                    prof.employeeId.trim().uppercase(Locale.ROOT) == cleanCode ||
                                        prof.resolvedUniqueId.trim().uppercase(Locale.ROOT) == cleanCode
                                    ))
                        }
                        if (matchedProfile != null) {
                            val targetUid = matchedProfile.userId.ifBlank { matchedProfile.id }
                            if (targetUid.isNotBlank()) {
                                session.viewModel.updateMemberRole(targetUid, newRole)
                            }
                        } else if (cleanEmail.isNotBlank()) {
                            val nextRoleByEmail = session.settings.roleByEmail.toMutableMap().apply {
                                put(cleanEmail, newRole.name)
                            }
                            session.viewModel.updatePermissions(
                                session.settings.copy(roleByEmail = nextRoleByEmail)
                            )
                        }
                        val matchedReg = session.registeredUsers.firstOrNull { reg ->
                            (cleanCode.isNotBlank() && reg.userId.trim().uppercase(Locale.ROOT) == cleanCode) ||
                                (cleanEmail.isNotBlank() && reg.email.trim().lowercase(Locale.ROOT) == cleanEmail)
                        }
                        if (matchedReg != null) {
                            session.viewModel.updateRegisteredUserDetails(
                                existing = matchedReg,
                                fullName = matchedReg.fullName,
                                email = matchedReg.email,
                                mobileNumber = matchedReg.mobileNumber,
                                role = newRole,
                                designation = matchedReg.designation.ifBlank { newRole.hindiLabel },
                                assignedClass = matchedReg.assignedClass,
                                assignedSection = matchedReg.assignedSection,
                                busRouteNo = matchedReg.busRouteNo,
                                active = matchedReg.active,
                                onComplete = {}
                            )
                        }
                        session.viewModel.showMessage(
                            "${staffRec.fullName} की भूमिका '${newRole.hindiLabel} (${newRole.englishLabel})' में सफलतापूर्वक बदल दी गई।"
                        )
                    }
                },
                onUpdateStaffPhoto = { staffRec, photoBase64, thumbBase64, onDone ->
                    session.staffManagementViewModel.updateStaffPhoto(
                        staff = staffRec,
                        photoBase64 = photoBase64,
                        thumbnailBase64 = thumbBase64,
                        actorName = session.sessionDisplayName,
                        onComplete = onDone
                    )
                },
                onSyncBundledTeachers = {
                    val ownerId = session.centralSchoolOwnerId.orEmpty()
                    if (ownerId.isBlank() || isSyncingBundled) return@StaffManagementScreen
                    session.scope.launch {
                        isSyncingBundled = true
                        BundledTeacherStaffProvisioner.provisionAllBundledTeachers(
                            context = session.context,
                            ownerId = ownerId,
                            actorName = session.sessionDisplayName,
                            isOnline = session.isOnline,
                            existingStaffRecords = session.staffDirectoryRecords,
                            existingRegisteredUsers = session.registeredUsers,
                            existingRoleByEmail = session.settings.roleByEmail
                        ).onSuccess { res ->
                            session.viewModel.showMessage(
                                buildString {
                                    if (res.removedDuplicatesCount > 0) {
                                        append("${res.removedDuplicatesCount} डुप्लिकेट एंट्री हटाई गईं। ")
                                    }
                                    if (res.newlyRegisteredLoginAccounts > 0 || res.newlyAddedStaffDirectory > 0) {
                                        append("${res.newlyRegisteredLoginAccounts} लॉगिन खाते व ${res.newlyAddedStaffDirectory} स्टाफ रिकॉर्ड सिंक हुए।")
                                    } else if (res.removedDuplicatesCount == 0) {
                                        append("सभी ${res.totalInCsv} शिक्षक खाते पहले से यूनिक व सक्रिय हैं।")
                                    } else {
                                        append("सभी ${res.totalInCsv} शिक्षक अब यूनिक हैं।")
                                    }
                                }
                            )
                        }.onFailure { err ->
                            session.viewModel.showMessage(err.localizedMessage ?: "शिक्षक सिंक विफल।")
                        }
                        isSyncingBundled = false
                    }
                }
            )
            return true
        }

        is SubScreen.StaffRecordForm -> {
            val editingStaff = screen.editingStaffId?.let { targetId ->
                session.staffDirectoryRecords.firstOrNull {
                    it.id == targetId || it.employeeCode.equals(targetId, ignoreCase = true)
                } ?: com.example.util.StaffDuplicateMergeEngine
                    .buildUnifiedStaffRecordsForDisplay(session.staffDirectoryRecords, session.unifiedTeachers)
                    .firstOrNull {
                        it.id == targetId || it.employeeCode.equals(targetId, ignoreCase = true)
                    }
            }
            StaffRecordFormScreen(
                existingRecord = editingStaff,
                allExistingRecords = session.staffDirectoryRecords,
                canEdit = session.permissions.actingAsPrincipal || session.isActualPrincipal,
                isBusy = session.staffDirIsBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.StaffDirectory },
                onSave = { updated ->
                    session.staffManagementViewModel.saveStaffRecord(
                        record = updated,
                        actorName = session.sessionDisplayName
                    ) { ok ->
                        if (ok) nav.subScreen = SubScreen.StaffDirectory
                    }
                }
            )
            return true
        }

        SubScreen.DakshataExamSystem -> {
            val actorDisplayName = session.timetableTeacherDisplayName.ifBlank { session.sessionDisplayName.ifBlank { "Staff" } }
            DakshataHubScreen(
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                effectiveRole = session.effectiveRole,
                actorName = actorDisplayName,
                isPrincipalOrAdmin = session.permissions.actingAsPrincipal || session.isActualPrincipal || session.isSuperAdmin,
                teacherAccessScope = session.teacherAccessScope,
                assignedSubjectsForTeacher = session.assignedSubjectsForTeacher,
                allStudents = session.students,
                examConfig = session.dakshataConfig,
                exams = session.dakshataExams,
                marksSheets = session.dakshataMarksSheets,
                allCompetencies = session.dakshataCompetencies,
                competencyRecords = session.dakshataCompetencyRecords,
                remedialPlans = session.dakshataRemedialPlans,
                isBusy = session.dakshataIsBusy,
                statusMessage = session.dakshataStatusMessage,
                errorMessage = session.dakshataErrorMessage,
                onClearFeedback = { session.dakshataViewModel.clearFeedback() },
                onSaveExamConfig = { cfg -> session.dakshataViewModel.saveExamConfig(cfg) },
                onSaveCustomCompetency = { comp -> session.dakshataViewModel.saveCustomCompetency(comp) },
                onSaveExam = { exam -> session.dakshataViewModel.saveExam(exam, actorDisplayName) },
                onDeleteExam = { examId -> session.dakshataViewModel.deleteExam(examId) },
                onSaveMarksSheet = { exam, cls, sec, sub, entries, status, existing, audit, remarks ->
                    session.dakshataViewModel.saveMarksSheet(
                        exam = exam,
                        className = cls,
                        section = sec,
                        subjectName = sub,
                        entries = entries,
                        targetStatus = status,
                        actorName = actorDisplayName,
                        existingSheet = existing,
                        auditEntriesToAppend = audit,
                        reviewRemarks = remarks
                    )
                },
                onTransitionSheetStatus = { sheet, newStatus, remarks, auditReason ->
                    session.dakshataViewModel.transitionMarksSheetStatus(
                        sheet = sheet,
                        newStatus = newStatus,
                        actorName = session.timetableTeacherDisplayName.ifBlank { "Principal" },
                        remarks = remarks,
                        auditReason = auditReason
                    )
                },
                onSaveCompetencyRecord = { rec ->
                    session.dakshataViewModel.saveCompetencyRecord(rec, session.timetableTeacherDisplayName.ifBlank { "Teacher" })
                },
                onSaveRemedialPlan = { plan ->
                    session.dakshataViewModel.saveRemedialPlan(plan, session.timetableTeacherDisplayName.ifBlank { "Teacher" })
                },
                onUpdateRemedialProgress = { id, status, lvl, pct, note ->
                    session.dakshataViewModel.updateRemedialProgress(id, status, lvl, pct, note)
                },
                onSaveArtifact = { artifact ->
                    if (artifact.mimeType == "application/pdf") {
                        session.onSaveArtifactPdf(artifact)
                    } else {
                        session.onSaveArtifactCsv(artifact)
                    }
                },
                onShareArtifact = { artifact ->
                    ExportManager.shareExportedFile(session.context, artifact)
                },
                onOpenPratibhaParv = { nav.subScreen = SubScreen.PratibhaParvModule },
                onOpenCompetencyAssessment = { nav.subScreen = SubScreen.CompetencyAssessmentModule },
                onBack = { nav.subScreen = SubScreen.None },
                actorUid = session.currentUserId,
                currentTeacherIdentity = session.currentTeacherIdentity,
                teacherSubjectMappings = session.teacherSubjectMappings,
                classTeacherAssignments = session.classTeacherAssignments,
                ownUserPermissionOverride = session.ownUserPermissionOverride,
                staffProfile = session.staffProfile,
                resolvedAcademicDataScope = session.resolvedAcademicDataScope,
                schoolSettings = session.settings,
                effectivePermissions = session.permissions,
                onCopyExamSetup = { activeExam, targetOrSourceSections, mode, direction, allExams, allSheets, onCompleted ->
                    session.dakshataViewModel.copyExamSetupToSections(
                        activeExam = activeExam,
                        targetOrSourceSections = targetOrSourceSections,
                        mode = mode,
                        direction = direction,
                        allExams = allExams,
                        allSheets = allSheets,
                        actorUid = session.currentUserId,
                        actorName = actorDisplayName,
                        onCompleted = onCompleted
                    )
                },
                actorEmail = session.sessionEmail,
                rawRole = session.staffProfile?.role.orEmpty(),
                isSuperAdmin = session.isSuperAdmin,
                onCountMarksForExam = { examId -> session.dakshataViewModel.countMarksForExam(examId) },
                onArchiveExam = { exam, reason, onDone ->
                    session.dakshataViewModel.archiveExam(exam, actorDisplayName, session.effectiveRole.name, reason, onDone)
                },
                onRestoreExam = { exam, onDone ->
                    session.dakshataViewModel.restoreExam(exam, actorDisplayName, session.effectiveRole.name, onDone)
                },
                onPermanentDeleteExam = { exam, reason, onDone ->
                    session.dakshataViewModel.permanentDeleteExam(exam, actorDisplayName, session.effectiveRole.name, reason, onDone)
                }
            )
            return true
        }

        else -> return false
    }
}

@Composable
private fun renderAcademicAndCommSubScreens(
    screen: SubScreen,
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
): Boolean {
    when (screen) {
        SubScreen.ClassTeacherAndDelegation -> {
            ClassTeacherAndDelegationScreen(
                classes = session.settings.effectiveClasses,
                sections = session.settings.effectiveSections,
                staffDirectory = session.combinedStaffDirectory,
                assignments = session.classTeacherAssignments,
                delegations = session.attendanceDelegations,
                todayDateIso = session.selectedDateIso,
                isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                isBusy = session.isBusy || session.academicIsBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onAssignClassTeacher = { cls, sec, teacher, onDone ->
                    session.academicViewModel.assignClassTeacher(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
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
                    session.academicViewModel.removeClassTeacherAssignment(session.permissions.actingAsPrincipal, asgn)
                },
                onGrantDelegation = { cls, sec, start, end, absId, absName, sub, reason, onDone ->
                    session.academicViewModel.grantSubstituteDelegation(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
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
                    session.academicViewModel.toggleDelegationActive(session.permissions.actingAsPrincipal, del, active)
                },
                onDeleteDelegation = { del ->
                    session.academicViewModel.deleteDelegation(session.permissions.actingAsPrincipal, del)
                }
            )
            return true
        }

        SubScreen.TimetableAndSubjectMapping -> {
            TimetableAndSubjectMappingScreen(
                classes = session.settings.effectiveClasses,
                sections = session.settings.effectiveSections,
                staffDirectory = session.combinedStaffDirectory,
                mappings = session.teacherSubjectMappings,
                timetableEntries = session.timetableEntries,
                currentTeacherUniqueId = session.currentTeacherIdentity.uniqueUserId,
                isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                isBusy = session.isBusy || session.academicIsBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onSaveMapping = { teacher, subj, cls, sec, periods, onDone ->
                    session.academicViewModel.saveTeacherSubjectMapping(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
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
                    session.academicViewModel.deleteTeacherSubjectMapping(session.permissions.actingAsPrincipal, mapping)
                },
                onSaveTimetableSlot = { cls, sec, day, period, start, end, subj, tId, tUid, tName, room, onDone ->
                    session.academicViewModel.saveTimetableSlot(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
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
                    session.academicViewModel.deleteTimetableSlot(session.permissions.actingAsPrincipal, entry)
                },
                approvedTeachers = session.unifiedApprovedTeachers,
                teacherArrangements = session.teacherArrangements,
                selectedDateIso = session.selectedDateIso,
                onGenerateTimetableFromMappings = { preserveExisting, expiry, onDone ->
                    session.academicViewModel.generateAndSaveTimetableFromMappings(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                        preserveExisting = preserveExisting,
                        notificationExpiry = expiry,
                        onComplete = onDone
                    )
                },
                onSaveDailyArrangement = { dateIso, day, period, start, end, cls, sec, subj, absentTeacher, subTeacher, reason, absentList, expiry, onDone ->
                    session.academicViewModel.saveDailyTeacherArrangement(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                        dateIso = dateIso,
                        dayOfWeek = day,
                        periodNumber = period,
                        startTime = start,
                        endTime = end,
                        className = cls,
                        section = sec,
                        subjectName = subj,
                        absentTeacher = absentTeacher,
                        substituteTeacher = subTeacher,
                        reason = reason,
                        allApprovedTeachers = session.unifiedApprovedTeachers,
                        absentTeachersForDate = absentList,
                        notificationExpiry = expiry,
                        onComplete = onDone
                    )
                },
                onDeleteDailyArrangement = { arr ->
                    session.academicViewModel.deleteDailyTeacherArrangement(session.permissions.actingAsPrincipal, arr)
                }
            )
            return true
        }

        is SubScreen.DailyTimetable -> {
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
                isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                initialClass = screen.initialClass,
                initialSection = screen.initialSection,
                initialSubject = screen.initialSubject,
                onBack = { nav.subScreen = SubScreen.None },
                onOpenAdminTimetableEditor = if (session.permissions.actingAsPrincipal) {
                    { nav.subScreen = SubScreen.SchoolTimetableStudio }
                } else null,
                teacherArrangements = session.teacherArrangements,
                selectedDateIso = session.selectedDateIso,
                schoolName = session.settings.schoolName.ifBlank { com.example.data.model.SCHOOL_FULL_NAME_HI },
                timetableConfig = session.timetableConfig,
                onDownloadPdf = session.onSaveArtifactPdf,
                onShowMessage = { session.viewModel.showMessage(it) }
            )
            return true
        }

        SubScreen.ClassWhatsAppGroups -> {
            val preferredClass = session.teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedClass
                ?: session.activeRegisteredSession?.assignedClass?.takeIf { it.isNotBlank() }
                ?: session.staffProfile?.assignedClass?.takeIf { it.isNotBlank() }
                ?: session.scopedStudents.firstOrNull()?.className
            val preferredSection = session.teacherAccessScope.primaryAssignedClasses.firstOrNull()?.normalizedSection
                ?: session.activeRegisteredSession?.assignedSection?.takeIf { it.isNotBlank() }
                ?: session.staffProfile?.assignedSection?.takeIf { it.isNotBlank() }
                ?: session.scopedStudents.firstOrNull()?.section
            ClassWhatsAppGroupsScreen(
                classes = session.settings.effectiveClasses,
                sections = session.settings.effectiveSections,
                groups = session.officialWhatsAppGroups,
                effectiveRole = session.effectiveRole,
                teacherAccessScope = session.teacherAccessScope,
                currentUserDisplayName = session.sessionDisplayName,
                currentTeacherUserId = session.currentTeacherIdentity.uniqueUserId,
                preferredClass = preferredClass,
                preferredSection = preferredSection,
                isBusy = session.isBusy || session.commIsBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onSaveGroupLink = { cls, sec, gName, url, desc, active, existing, onDone ->
                    val canEdit = CommunicationBroadcastHelper.canEditClassWhatsAppGroup(
                        effectiveRole = session.effectiveRole,
                        teacherScope = session.teacherAccessScope,
                        className = cls,
                        section = sec
                    )
                    session.communicationViewModel.saveClassWhatsAppGroup(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        canEditTargetClass = canEdit,
                        className = cls,
                        section = sec,
                        groupName = gName,
                        inviteUrl = url,
                        description = desc,
                        classTeacherUserId = session.currentTeacherIdentity.uniqueUserId,
                        classTeacherName = session.sessionDisplayName,
                        active = active,
                        updatedByName = session.sessionDisplayName,
                        updatedByRole = if (session.permissions.actingAsPrincipal) "PRINCIPAL" else "TEACHER",
                        existingGroup = existing,
                        onComplete = onDone
                    )
                },
                onDeleteGroupLink = { group ->
                    val canEdit = CommunicationBroadcastHelper.canEditClassWhatsAppGroup(
                        effectiveRole = session.effectiveRole,
                        teacherScope = session.teacherAccessScope,
                        className = group.className,
                        section = group.section
                    )
                    session.communicationViewModel.deleteClassWhatsAppGroup(canEdit, group)
                },
                onOpenGroupLink = { link ->
                    CommunicationAndLocationHelper.openWhatsAppGroupLink(session.context, link)
                        .onFailure { session.viewModel.showMessage(it.localizedMessage ?: "मान्य WhatsApp ग्रुप लिंक उपलब्ध नहीं है।") }
                },
                onShareGroupInvite = { group ->
                    val inviteMsg = "📢 ${session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI }}\n" +
                        "${group.displayClassLabel} — ${group.groupName}\n" +
                        "आधिकारिक WhatsApp ग्रुप से जुड़ने का लिंक:\n${group.inviteUrl}"
                    CommunicationAndLocationHelper.shareTextToWhatsAppGroup(session.context, inviteMsg)
                        .onFailure { session.viewModel.showMessage("WhatsApp शेयर विफल।") }
                },
                onShowMessage = { session.viewModel.showMessage(it) }
            )
            return true
        }

        SubScreen.SchoolAnnouncements -> {
            val canPostNoticesHere = session.permissions.actingAsPrincipal ||
                session.effectiveRole == StaffRole.TEACHER ||
                session.effectiveRole == StaffRole.CLASS_TEACHER
            val resolvedAuthorRole = if (session.permissions.actingAsPrincipal) {
                if (session.currentStaffRole.isAdminOrPrincipal) session.currentStaffRole.name else "PRINCIPAL"
            } else {
                session.effectiveRole.name
            }
            SchoolAnnouncementsScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                announcements = session.schoolAnnouncements,
                effectiveRole = session.effectiveRole,
                isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                isBusy = session.isBusy || session.commIsBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onBroadcastAnnouncement = { title, msg, prio, aud, pinned, expiresAtMillis, onDone ->
                    session.communicationViewModel.broadcastAnnouncement(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        canPostNotice = canPostNoticesHere,
                        title = title,
                        message = msg,
                        priority = prio,
                        audience = aud,
                        pinned = pinned,
                        senderName = session.sessionDisplayName,
                        senderRole = resolvedAuthorRole,
                        expiresAtMillis = expiresAtMillis,
                        onComplete = onDone
                    )
                },
                onToggleActive = { ann, active ->
                    val canManage = session.permissions.actingAsPrincipal ||
                        ((session.effectiveRole == StaffRole.TEACHER || session.effectiveRole == StaffRole.CLASS_TEACHER) && ann.createdByUid == session.currentUserId)
                    session.communicationViewModel.toggleAnnouncementActive(canManage, ann, active)
                },
                onTogglePinned = { ann, pinned ->
                    val canManage = session.permissions.actingAsPrincipal ||
                        ((session.effectiveRole == StaffRole.TEACHER || session.effectiveRole == StaffRole.CLASS_TEACHER) && ann.createdByUid == session.currentUserId)
                    session.communicationViewModel.toggleAnnouncementPinned(canManage, ann, pinned)
                },
                onUpdateExpiry = { ann, newExpiresAtMillis ->
                    val canManage = session.permissions.actingAsPrincipal ||
                        ((session.effectiveRole == StaffRole.TEACHER || session.effectiveRole == StaffRole.CLASS_TEACHER) && ann.createdByUid == session.currentUserId)
                    session.communicationViewModel.updateAnnouncementExpiry(canManage, ann, newExpiresAtMillis)
                },
                onDeleteAnnouncement = { ann ->
                    val canManage = session.permissions.actingAsPrincipal ||
                        ((session.effectiveRole == StaffRole.TEACHER || session.effectiveRole == StaffRole.CLASS_TEACHER) && ann.createdByUid == session.currentUserId)
                    session.communicationViewModel.deleteAnnouncement(canManage, ann)
                },
                onShareToWhatsApp = { text ->
                    CommunicationAndLocationHelper.shareTextToWhatsAppGroup(session.context, text)
                        .onFailure { session.viewModel.showMessage("WhatsApp शेयर विफल।") }
                },
                currentUserUid = session.currentUserId
            )
            return true
        }

        else -> return false
    }
}

@Composable
private fun renderApprovalAndOpsSubScreens(
    screen: SubScreen,
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
): Boolean {
    val clipboardManager = LocalClipboardManager.current
    when (screen) {
        SubScreen.TeacherApprovalManagement -> {
            TeacherApprovalModule(
                pendingRegistrationsState = session.pendingRegistrationsState,
                pendingRegistrations = session.pendingRegistrations,
                approvedRegistrations = session.approvedRegistrations,
                rejectedRegistrations = session.rejectedRegistrations,
                summary = session.approvalSummary,
                availableClasses = session.settings.effectiveClasses,
                availableSections = session.settings.effectiveSections,
                adminNotificationEmails = session.settings.adminNotificationEmails,
                auditLogs = session.auditLogs,
                isBusy = session.approvalIsBusy || session.isBusy,
                statusMessage = session.approvalStatusMessage,
                errorMessage = session.approvalErrorMessage,
                onRetryPendingQuery = { session.teacherApprovalViewModel.retryPendingQuery() },
                onApproveWithAssignment = { reg, assignment ->
                    session.teacherApprovalViewModel.approveRegistration(
                        registration = reg,
                        assignment = assignment,
                        approverName = session.sessionDisplayName,
                        approverRole = session.currentStaffRole,
                        onDone = { dispatch ->
                            if (dispatch.isNewlyIssuedCredentials && dispatch.recipientEmail.isNotBlank()) {
                                CommunicationAndLocationHelper.openApprovalCredentialsEmail(session.context, dispatch)
                                    .onFailure { err ->
                                        session.viewModel.showMessage(
                                            err.localizedMessage ?: "ईमेल ऐप नहीं खुला — नीचे दिए गए बटन से भेजें या कॉपी करें।"
                                        )
                                    }
                            }
                        }
                    )
                },
                onRejectWithReason = { reg, reason ->
                    session.teacherApprovalViewModel.rejectRegistration(
                        registration = reg,
                        reason = reason,
                        reviewerName = session.sessionDisplayName,
                        reviewerRole = session.currentStaffRole
                    )
                },
                onToggleActive = { reg, active ->
                    session.teacherApprovalViewModel.toggleTeacherActive(
                        registration = reg,
                        active = active,
                        actorName = session.sessionDisplayName,
                        actorRole = session.currentStaffRole
                    )
                },
                onToggleAttendancePermission = { reg, canMark ->
                    session.teacherApprovalViewModel.toggleTeacherAttendancePermission(
                        registration = reg,
                        canMarkAttendance = canMark,
                        actorName = session.sessionDisplayName,
                        actorRole = session.currentStaffRole
                    )
                },
                onDeleteRegistration = { reg ->
                    session.teacherApprovalViewModel.deleteRegistration(
                        registration = reg,
                        actorName = session.sessionDisplayName,
                        actorRole = session.currentStaffRole
                    )
                },
                onSaveNotificationEmails = { rawEmails ->
                    session.teacherApprovalViewModel.updateAdminNotificationEmails(
                        ownerId = session.settings.ownerId,
                        rawEmailsText = rawEmails,
                        actorName = session.sessionDisplayName,
                        actorRole = session.currentStaffRole
                    )
                },
                onBack = { nav.subScreen = SubScreen.None },
                unifiedTeachers = session.unifiedTeachers,
                onOpenAssignClasses = { teacher ->
                    nav.subScreen = SubScreen.TeacherClassSubjectMapping(preselectedTeacherKey = teacher.canonicalKey)
                },
                onEditImportedTeacher = { teacher ->
                    val staffId = teacher.staffRecord?.id
                    if (!staffId.isNullOrBlank()) {
                        nav.subScreen = SubScreen.StaffRecordForm(staffId)
                    } else {
                        nav.subScreen = SubScreen.TeacherClassSubjectMapping(preselectedTeacherKey = teacher.canonicalKey)
                    }
                },
                onToggleImportedTeacherActive = { teacher, enable ->
                    teacher.staffRecord?.let { rec ->
                        val updatedStatus = if (enable) StaffServiceStatus.ACTIVE.name else StaffServiceStatus.RESIGNED.name
                        session.staffManagementViewModel.saveStaffRecord(
                            record = rec.copy(status = updatedStatus),
                            actorName = session.sessionDisplayName
                        )
                    }
                    teacher.registeredUser?.let { regUser ->
                        session.viewModel.updateRegisteredUserDetails(
                            existing = regUser,
                            fullName = regUser.fullName,
                            email = regUser.email,
                            mobileNumber = regUser.mobileNumber,
                            role = regUser.staffRole,
                            designation = regUser.designation,
                            assignedClass = regUser.assignedClass,
                            assignedSection = regUser.assignedSection,
                            busRouteNo = regUser.busRouteNo,
                            active = enable
                        )
                    }
                    teacher.teacherRegistration?.let { reg ->
                        session.teacherApprovalViewModel.toggleTeacherActive(
                            registration = reg,
                            active = enable,
                            actorName = session.sessionDisplayName,
                            actorRole = session.currentStaffRole
                        )
                    }
                }
            )
            RenderPendingCredentialsDispatchDialog(session, clipboardManager)
            return true
        }

        is SubScreen.TeacherClassSubjectMapping -> {
            val approvedUnified = remember(session.unifiedTeachers) {
                session.unifiedTeachers.filter { it.isApprovedAndActive }
            }
            val canManageTimetableOrAlloc = session.permissions.actingAsPrincipal || session.permissions.canEditTimetable
            val academicStatus by session.academicViewModel.statusMessage.collectAsStateWithLifecycle()
            TeacherClassSubjectMappingScreen(
                approvedTeachers = approvedUnified,
                settings = session.settings,
                students = session.students,
                classTeacherAssignments = session.classTeacherAssignments,
                teacherSubjectMappings = session.teacherSubjectMappings,
                preselectedTeacherKey = screen.preselectedTeacherKey,
                isBusy = session.academicIsBusy || session.isBusy,
                statusMessage = academicStatus,
                onAddSectionToClass = { cls, sec, onDone ->
                    session.viewModel.addSectionToClass(cls, sec, onDone)
                },
                onSaveBatchAssignments = { teacher, ctPairs, subPairs, subjects, notificationExpiry, onDone ->
                    session.academicViewModel.saveTeacherClassSubjectAssignmentsBatch(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canManageTimetableOrAlloc,
                        actorRole = session.currentStaffRole,
                        teacherUserId = teacher.displayTeacherId,
                        teacherAuthUid = teacher.authUid,
                        teacherName = teacher.fullName,
                        teacherEmail = teacher.normalizedEmail,
                        teacherMobile = teacher.mobileNumber,
                        staffRecordId = teacher.staffRecord?.id.orEmpty(),
                        classTeacherPairs = ctPairs,
                        subjectPairs = subPairs,
                        subjects = subjects,
                        notificationExpiry = notificationExpiry,
                        onComplete = onDone
                    )
                },
                onRemoveClassTeacherAssignment = { assignment ->
                    session.academicViewModel.removeClassTeacherAssignment(
                        isPrincipalOrAdmin = canManageTimetableOrAlloc,
                        assignment = assignment
                    )
                },
                onDeleteSubjectMapping = { mapping ->
                    session.academicViewModel.deleteTeacherSubjectMapping(
                        isPrincipalOrAdmin = canManageTimetableOrAlloc,
                        mapping = mapping
                    )
                },
                allTeacherGrants = session.allTeacherGrants,
                timetableEntriesCount = session.timetableEntries.size,
                onSavePermissionGrant = { grant, expiry ->
                    session.advancedAttendanceViewModel.saveTeacherPermissionGrant(
                        grant = grant,
                        actorName = session.sessionDisplayName,
                        actorRole = session.currentStaffRole
                    )
                    val now = System.currentTimeMillis()
                    val isInf = expiry == NotificationExpiryPreset.INFINITE
                    val expMillis = expiry.computeExpiresAtMillis(now)
                    session.teacherApprovalViewModel.sendCustomAdminNotification(
                        ownerId = session.settings.ownerId,
                        targetAudience = if (grant.teacherUid.isNotBlank()) "USER" else "APPROVED_STAFF",
                        targetUid = grant.teacherUid,
                        type = AppNotificationType.TEACHER_PERMISSIONS_UPDATED,
                        title = "शिक्षक अनुमतियाँ अपडेट (Permissions Updated)",
                        message = "${grant.teacherName} (${grant.teacherUserId}) की ऐप अनुमतियाँ एडमिन द्वारा अपडेट की गई हैं।",
                        actorName = session.sessionDisplayName,
                        isInfinite = isInf,
                        expiresAtMillis = expMillis,
                        expiryLabel = expiry.hindiLabel
                    )
                },
                onOpenFullPermissionMatrix = { nav.subScreen = SubScreen.TeacherPermissions },
                onPrepareTimetableFromMappings = { preserveExisting, expiry, onDone ->
                    session.academicViewModel.generateAndSaveTimetableFromMappings(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canManageTimetableOrAlloc,
                        preserveExisting = preserveExisting,
                        notificationExpiry = expiry,
                        onComplete = onDone
                    )
                },
                onOpenTimetableAndArrangements = {
                    nav.timetableStudioInitialTeacherKey = null
                    nav.subScreen = SubScreen.SchoolTimetableStudio
                },
                onOpenTeacherPersonalTimetable = { teacher ->
                    nav.timetableStudioInitialTab = 0
                    nav.timetableStudioInitialTeacherKey = teacher.canonicalKey
                    nav.subScreen = SubScreen.SchoolTimetableStudio
                },
                onSaveMultiSubjectBatch = { teacher, items, onDone ->
                    session.academicViewModel.saveMultiSubjectBatchItems(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canManageTimetableOrAlloc,
                        teacher = teacher,
                        items = items,
                        onComplete = onDone
                    )
                },
                timetableEntries = session.timetableEntries,
                timetableConfig = session.timetableConfig,
                onReconcileTeacherAllocations = { teacher, desiredItems, onDone ->
                    session.academicViewModel.reconcileTeacherAllocations(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canManageTimetableOrAlloc,
                        actorRole = session.currentStaffRole,
                        teacher = teacher,
                        desiredItems = desiredItems,
                        onComplete = onDone
                    )
                },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        SubScreen.TeacherPermissions -> {
            TeacherPermissionManagementScreen(
                ownerId = session.settings.ownerId,
                teachers = session.combinedStaffDirectory,
                existingGrants = session.allTeacherGrants,
                classTeacherAssignments = session.classTeacherAssignments,
                settings = session.settings,
                availableClasses = session.settings.effectiveClasses,
                availableSections = session.settings.effectiveSections,
                isBusy = session.advIsBusy || session.isBusy,
                statusBanner = session.advStatusBanner,
                onSaveGrant = { grant ->
                    session.advancedAttendanceViewModel.saveTeacherPermissionGrant(
                        grant = grant,
                        actorName = session.sessionDisplayName,
                        actorRole = session.currentStaffRole
                    )
                },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        SubScreen.WingInchargeManagement -> {
            if (!session.permissions.actingAsPrincipal) {
                nav.subScreen = SubScreen.None
                session.viewModel.showMessage("विंग प्रभारी परमिशन प्रबंधन केवल सुपर एडमिन / प्राचार्य के लिए है।")
                return false
            }
            com.example.ui.screens.WingInchargeManagementScreen(
                ownerId = session.settings.ownerId,
                currentActorUid = session.currentUserId,
                currentActorName = session.sessionDisplayName,
                currentActorRole = session.currentStaffRole,
                allTeacherGrants = session.allTeacherGrants,
                schoolStaffProfiles = session.combinedStaffDirectory,
                unifiedTeachers = session.unifiedTeachers,
                students = session.students,
                isBusy = session.advIsBusy || session.isBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onSaveWingAssignment = { targetUid, targetUserId, targetName, targetEmail, accessLevel, accessStatus, assignedWings, allowedClassSections, modulePermissions, reportScopes, crossWingReportWings, crossWingReportModules, startDateIso, expiryDateIso, reason, onComplete ->
                    session.advancedAttendanceViewModel.saveWingInchargeAssignment(
                        ownerId = session.settings.ownerId,
                        targetUid = targetUid,
                        targetUserId = targetUserId,
                        targetName = targetName,
                        targetEmail = targetEmail,
                        accessLevel = accessLevel,
                        accessStatus = accessStatus,
                        assignedWings = assignedWings,
                        allowedClassSections = allowedClassSections,
                        modulePermissions = modulePermissions,
                        reportScopes = reportScopes,
                        crossWingReportWings = crossWingReportWings,
                        crossWingReportModules = crossWingReportModules,
                        startDateIso = startDateIso,
                        expiryDateIso = expiryDateIso,
                        reason = reason,
                        actorName = session.sessionDisplayName,
                        actorRole = session.currentStaffRole,
                        onComplete = onComplete
                    )
                },
                onUpdateWingStatus = { grant, newStatus, newLevel, reason ->
                    session.advancedAttendanceViewModel.updateWingInchargeStatus(
                        existingGrant = grant,
                        newStatus = newStatus,
                        newLevel = newLevel,
                        reason = reason,
                        actorName = session.sessionDisplayName,
                        actorRole = session.currentStaffRole
                    )
                }
            )
            return true
        }

        SubScreen.PrincipalAttendanceControl -> {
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
            PrincipalAttendanceControlScreen(
                students = session.students,
                routes = session.accessibleBusRoutes,
                transportRecords = session.transportAttendanceRecords,
                confirmations = session.classTeacherConfirmations,
                modificationAudits = session.modificationAudits,
                deliveryLogs = session.deliveryLogs,
                isBusy = session.advIsBusy || session.isBusy,
                statusBanner = session.advStatusBanner,
                onAdminModifyLockedBus = { rec, newEntries, newRemarks, reason ->
                    session.advancedAttendanceViewModel.adminModifyLockedBusAttendance(
                        existingRecord = rec,
                        newEntries = newEntries,
                        newRemarks = newRemarks,
                        reason = reason,
                        adminName = session.sessionDisplayName,
                        adminRole = session.currentStaffRole
                    )
                },
                onOpenDeliveryCenter = { nav.subScreen = SubScreen.NotificationDeliveryCenter },
                onOpenHolidayCalendar = { showHolidayCalendarDialog = true },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        SubScreen.NotificationDeliveryCenter -> {
            NotificationDeliveryCenterScreen(
                ownerId = session.settings.ownerId,
                logs = session.deliveryLogs,
                templateConfig = session.notificationTemplateConfig,
                isBusy = session.advIsBusy || session.isBusy,
                statusBanner = session.advStatusBanner,
                onRetryLog = { log, newStatus, note ->
                    session.advancedAttendanceViewModel.retryNotificationDeliveryLog(
                        log = log,
                        newStatus = newStatus,
                        note = note
                    )
                },
                onSaveTemplateConfig = { cfg ->
                    session.advancedAttendanceViewModel.saveNotificationTemplateConfig(
                        config = cfg,
                        adminName = session.sessionDisplayName,
                        adminRole = session.currentStaffRole
                    )
                },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        SubScreen.NotificationsCenter -> {
            NotificationsCenterScreen(
                notifications = session.allRelevantNotifications,
                registrations = session.allRegistrations,
                currentUserUid = session.currentUserId,
                isAdminOrPrincipal = session.permissions.actingAsPrincipal,
                adminNotificationEmails = session.settings.adminNotificationEmails,
                onMarkRead = { notif -> session.teacherApprovalViewModel.markNotificationRead(notif) },
                onMarkAllRead = { session.teacherApprovalViewModel.markAllNotificationsRead() },
                onOpenTeacherApproval = { nav.subScreen = SubScreen.TeacherApprovalManagement },
                onQuickApproveRegistration = { reg ->
                    session.teacherApprovalViewModel.approveRegistration(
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
                        approverName = session.sessionDisplayName,
                        approverRole = session.currentStaffRole,
                        onDone = { dispatch ->
                            if (dispatch.isNewlyIssuedCredentials && dispatch.recipientEmail.isNotBlank()) {
                                CommunicationAndLocationHelper.openApprovalCredentialsEmail(session.context, dispatch)
                                    .onFailure { err ->
                                        session.viewModel.showMessage(
                                            err.localizedMessage ?: "ईमेल ऐप नहीं खुला — संवाद बॉक्स से भेजें या कॉपी करें।"
                                        )
                                    }
                            }
                        }
                    )
                },
                onQuickRejectRegistration = { reg ->
                    session.teacherApprovalViewModel.rejectRegistration(
                        registration = reg,
                        reason = "प्राचार्य/एडमिन द्वारा सूचना केंद्र से अस्वीकृत (Rejected via Notifications)",
                        reviewerName = session.sessionDisplayName,
                        reviewerRole = session.currentStaffRole
                    )
                },
                onQuickDeleteRegistration = { reg ->
                    session.teacherApprovalViewModel.deleteRegistration(
                        registration = reg,
                        actorName = session.sessionDisplayName,
                        actorRole = session.currentStaffRole
                    )
                },
                onDeleteNotification = { notif -> session.teacherApprovalViewModel.deleteNotification(notif) },
                onOpenAnnouncements = { nav.subScreen = SubScreen.SchoolAnnouncements },
                approvedTeachers = session.unifiedApprovedTeachers,
                onSendAdminNotification = { audience, targetUid, title, message, isInf, expMillis, expLabel, onDone ->
                    session.teacherApprovalViewModel.sendCustomAdminNotification(
                        ownerId = session.settings.ownerId,
                        targetAudience = audience,
                        targetUid = targetUid,
                        type = AppNotificationType.GENERAL_NOTICE,
                        title = title,
                        message = message,
                        actorName = session.sessionDisplayName,
                        isInfinite = isInf,
                        expiresAtMillis = expMillis,
                        expiryLabel = expLabel,
                        onDone = onDone
                    )
                },
                onBack = { nav.subScreen = SubScreen.None },
                currentZoomLabel = com.example.util.DisplayZoomOption.fromScale(session.fontSizeOption.scaleFactor).percentLabel,
                onOpenZoomDialog = { nav.showFontSizeDialog = true }
            )
            RenderPendingCredentialsDispatchDialog(session, clipboardManager)
            return true
        }

        else -> return false
    }
}

@Composable
private fun RenderPendingCredentialsDispatchDialog(
    session: SchoolWorkspaceSession,
    clipboardManager: androidx.compose.ui.platform.ClipboardManager
) {
    session.pendingCredentialsDispatch?.let { dispatch ->
        ApprovalCredentialsEmailDialog(
            dispatch = dispatch,
            onSendEmail = {
                CommunicationAndLocationHelper.openApprovalCredentialsEmail(session.context, dispatch)
                    .onFailure { err ->
                        session.viewModel.showMessage(err.localizedMessage ?: "ईमेल ऐप उपलब्ध नहीं है।")
                    }
            },
            onCopyCredentials = {
                val copyText = CommunicationAndLocationHelper.buildApprovalCredentialsEmailBody(dispatch)
                clipboardManager.setText(AnnotatedString(copyText))
                session.viewModel.showMessage("User ID (${dispatch.userId}) व अस्थायी पासवर्ड कॉपी किया गया।")
            },
            onShareWhatsApp = if (dispatch.recipientMobile.isNotBlank()) {
                {
                    val msg = CommunicationAndLocationHelper.buildApprovalCredentialsEmailBody(dispatch)
                    CommunicationAndLocationHelper.openWhatsAppChat(session.context, dispatch.recipientMobile, msg)
                        .onFailure { session.viewModel.showMessage("WhatsApp उपलब्ध नहीं है।") }
                }
            } else null,
            onDismiss = { session.teacherApprovalViewModel.clearPendingCredentialsDispatch() }
        )
    }
}

@Composable
private fun renderStudentAndAttendanceSubScreens(
    screen: SubScreen,
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
): Boolean {
    when (screen) {
        SubScreen.AddStudent -> {
            AddStudentScreen(
                existingStudents = session.students,
                permissions = session.permissions,
                isBusy = session.isBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onSaveStudent = { newStudent, addAnother, onResetForNext ->
                    session.viewModel.createStudent(newStudent) { ok ->
                        if (ok) {
                            if (addAnother) onResetForNext() else nav.subScreen = SubScreen.None
                        }
                    }
                },
                onShowMessage = { session.viewModel.showMessage(it) },
                busRoutes = session.accessibleBusRoutes
            )
            return true
        }

        SubScreen.BatchImport -> {
            BatchImportScreen(
                permissions = session.permissions,
                isBusy = session.isBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onConfirmImport = { importedStudents ->
                    session.viewModel.importStudentsBatch(importedStudents) { ok, _ ->
                        if (ok) nav.subScreen = SubScreen.None
                    }
                },
                onShowMessage = { session.viewModel.showMessage(it) },
                existingStudents = session.students,
                existingClassSectionsMap = session.settings.classSectionsMap,
                lastVerificationReport = session.lastStudentVerificationReport,
                onReconcileStudents = { importedStudents, sourceFileName ->
                    session.viewModel.reconcileStudentsFromImport(
                        context = session.context,
                        importedStudents = importedStudents,
                        sourceFileName = sourceFileName,
                        attendanceRecords = session.attendanceRecords,
                        dakshataMarksSheets = session.dakshataMarksSheets,
                        dakshataCompetencyRecords = session.dakshataCompetencyRecords,
                        dakshataRemedialPlans = session.dakshataRemedialPlans
                    )
                },
                onRestoreBackup = { snapshotFileName ->
                    session.viewModel.restoreStudentsFromBackup(
                        context = session.context,
                        snapshotFileName = snapshotFileName
                    )
                },
                onSyncBundledMasterStudents = {
                    session.viewModel.syncBundledMasterStudents(
                        context = session.context,
                        attendanceRecords = session.attendanceRecords,
                        dakshataMarksSheets = session.dakshataMarksSheets,
                        dakshataCompetencyRecords = session.dakshataCompetencyRecords,
                        dakshataRemedialPlans = session.dakshataRemedialPlans,
                        silentIfNoChanges = false
                    )
                },
                lastIdCardSyncResult = session.lastIdCardSyncResult,
                onSyncBundledStudentIdCards = {
                    session.viewModel.syncBundledStudentIdCardsAndPhotos(
                        context = session.context,
                        silentIfNoChanges = false
                    )
                }
            )
            return true
        }

        SubScreen.StudentEnrollmentReport -> {
            StudentEnrollmentReportScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                students = session.scopedStudents,
                permissions = session.permissions,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onShowMessage = { session.viewModel.showMessage(it) }
            )
            return true
        }

        SubScreen.MinorityAutoIdentify -> {
            com.example.ui.screens.MinorityAutoIdentifyScreen(
                students = session.scopedStudents,
                permissions = session.permissions,
                isBusy = session.isBusy,
                onBack = { nav.subScreen = SubScreen.None },
                onOpenMinorityReport = { nav.subScreen = SubScreen.MinorityStudentReport },
                onBulkApplyMinorityUpdates = { updates, onProgress, onDone ->
                    session.viewModel.bulkUpdateMinorityStatus(
                        updates = updates,
                        onProgress = onProgress,
                        onComplete = onDone
                    )
                }
            )
            return true
        }

        SubScreen.MinorityStudentReport -> {
            com.example.ui.screens.MinorityStudentReportScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                students = session.scopedStudents,
                attendanceRecords = session.scopedAttendanceRecords,
                permissions = session.permissions,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onShowMessage = { session.viewModel.showMessage(it) },
                onOpenAutoIdentify = if (session.permissions.actingAsPrincipal || session.permissions.canEditAnyStudentField) {
                    { nav.subScreen = SubScreen.MinorityAutoIdentify }
                } else null
            )
            return true
        }

        SubScreen.RecordSingleAttendance -> {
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
            RecordStudentAttendanceScreen(
                students = session.scopedStudents,
                attendanceRecords = session.scopedAttendanceRecords,
                initialDateIso = session.selectedDateIso,
                permissions = session.permissions,
                isBusy = session.isBusy || session.attendanceIsSaving,
                snackbarHostState = session.snackbarHostState,
                holidayDatesIso = holidaySet,
                onOpenHolidayCalendar = { showHolidayCalendarDialog = true },
                onBack = { nav.subScreen = SubScreen.None },
                onSaveSingleAttendance = { student, dateIso, status, recordAnother, onResetNext ->
                    session.attendanceViewModel.saveSingleStudentAttendance(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        student = student,
                        dateIso = dateIso,
                        status = status,
                        permissions = session.permissions,
                        markedByNameOverride = session.sessionDisplayName,
                        holidayDatesIso = holidaySet
                    ) { ok ->
                        if (ok) {
                            session.viewModel.setSelectedDate(dateIso)
                            if (recordAnother) onResetNext() else nav.subScreen = SubScreen.None
                        }
                    }
                },
                onShowMessage = { session.viewModel.showMessage(it) }
            )
            return true
        }

        SubScreen.QrAttendanceScanner -> {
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
            QrAttendanceScannerScreen(
                dateIso = session.selectedDateIso,
                students = session.scopedStudents,
                attendanceRecords = session.scopedAttendanceRecords,
                permissions = session.permissions,
                holidayDatesIso = holidaySet,
                onOpenHolidayCalendar = { showHolidayCalendarDialog = true },
                resolveClassCapabilities = { cls, sec ->
                    com.example.util.CentralizedPermissionService.resolveClassCapabilities(
                        role = session.effectiveRole,
                        identity = session.currentTeacherIdentity,
                        settings = session.settings,
                        className = cls,
                        section = sec,
                        dateIso = session.selectedDateIso,
                        classTeacherAssignments = session.classTeacherAssignments,
                        delegations = session.attendanceDelegations,
                        subjectMappings = session.teacherSubjectMappings,
                        permissionGrant = session.ownPermissionGrant
                    )
                },
                onMarkStudentAttendance = { student, dateIso, status, onComplete ->
                    session.attendanceViewModel.saveSingleStudentAttendanceFromQr(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        student = student,
                        dateIso = dateIso,
                        status = status,
                        permissions = session.permissions,
                        markedByNameOverride = session.sessionDisplayName,
                        holidayDatesIso = holidaySet,
                        onResult = { ok, err ->
                            if (ok) session.viewModel.setSelectedDate(dateIso)
                            onComplete(ok, err)
                        }
                    )
                },
                onOpenStudentProfile = { stu -> nav.subScreen = SubScreen.StudentDetail(stu.id) },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        is SubScreen.StudentDirectory -> {
            com.example.ui.screens.StudentDirectoryScreen(
                students = session.scopedStudents,
                attendanceRecords = session.scopedAttendanceRecords,
                permissions = session.permissions,
                canEditStudent = { target ->
                    session.permissions.actingAsPrincipal ||
                        com.example.util.CentralizedPermissionService.resolveClassCapabilities(
                            role = session.effectiveRole,
                            identity = session.currentTeacherIdentity,
                            settings = session.settings,
                            className = target.className,
                            section = target.section,
                            dateIso = session.selectedDateIso,
                            classTeacherAssignments = session.classTeacherAssignments,
                            delegations = session.attendanceDelegations,
                            subjectMappings = session.teacherSubjectMappings,
                            permissionGrant = session.ownPermissionGrant,
                            timetableEntries = session.timetableEntries,
                            teacherDisplayName = session.timetableTeacherDisplayName
                        ).canEditAnyStudentField
                },
                onBack = { nav.subScreen = SubScreen.None },
                onOpenFullStudentProfile = { target ->
                    nav.subScreen = SubScreen.StudentDetail(target.id)
                },
                onOpenEditStudentForm = { target ->
                    nav.subScreen = SubScreen.StudentForm(target.id)
                },
                onOpenStudentIdCard = { target ->
                    nav.subScreen = SubScreen.StudentIdCard(target.id)
                },
                onOpenClassTimetable = { cls, sec ->
                    nav.subScreen = SubScreen.DailyTimetable(initialClass = cls, initialSection = sec)
                },
                onShowMessage = { session.viewModel.showMessage(it) },
                initialGrade = screen.initialGrade,
                initialSection = screen.initialSection,
                onOpenMinorityAutoIdentify = if (session.permissions.actingAsPrincipal || session.permissions.canEditAnyStudentField) {
                    { nav.subScreen = SubScreen.MinorityAutoIdentify }
                } else null,
                onOpenMinorityReport = if (session.permissions.canViewReports || session.permissions.actingAsPrincipal) {
                    { nav.subScreen = SubScreen.MinorityStudentReport }
                } else null,
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                teacherAccessScope = session.teacherAccessScope,
                resolvedAcademicDataScope = session.resolvedAcademicDataScope
            )
            return true
        }

        is SubScreen.StudentDetail -> {
            val student = session.students.firstOrNull { it.id == screen.studentId }
            if (student == null) {
                nav.subScreen = SubScreen.None
            } else {
                val studentDocs = remember(session.allDocuments, student.id) {
                    session.allDocuments.filter { it.studentId == student.id }
                }
                val studentClassCaps = remember(
                    session.effectiveRole,
                    session.currentTeacherIdentity,
                    student.className,
                    student.section,
                    session.selectedDateIso,
                    session.classTeacherAssignments,
                    session.attendanceDelegations,
                    session.teacherSubjectMappings,
                    session.ownPermissionGrant,
                    session.timetableEntries,
                    session.timetableTeacherDisplayName
                ) {
                    com.example.util.CentralizedPermissionService.resolveClassCapabilities(
                        role = session.effectiveRole,
                        identity = session.currentTeacherIdentity,
                        settings = session.settings,
                        className = student.className,
                        section = student.section,
                        dateIso = session.selectedDateIso,
                        classTeacherAssignments = session.classTeacherAssignments,
                        delegations = session.attendanceDelegations,
                        subjectMappings = session.teacherSubjectMappings,
                        permissionGrant = session.ownPermissionGrant,
                        timetableEntries = session.timetableEntries,
                        teacherDisplayName = session.timetableTeacherDisplayName
                    )
                }
                // STRICT: Edit access is ONLY for Principal/Admin, the Class Teacher of THIS student's
                // class-section, or an explicit per-class Admin override — NEVER period-only teachers!
                val canEditThisStudent = session.permissions.actingAsPrincipal ||
                    studentClassCaps.canEditAnyStudentField
                StudentDetailScreen(
                    student = student,
                    documents = studentDocs,
                    permissions = session.permissions,
                    isBusy = session.isBusy,
                    onBack = { nav.subScreen = SubScreen.None },
                    onEdit = {
                        if (canEditThisStudent) {
                            nav.subScreen = SubScreen.StudentForm(student.id)
                        } else {
                            session.viewModel.showMessage("केवल कक्षा ${student.className}-${student.section} के कक्षा शिक्षक या प्राचार्य ही विद्यार्थी विवरण संपादित कर सकते हैं।")
                        }
                    },
                    onDelete = {
                        session.viewModel.deleteStudent(student) { ok ->
                            if (ok) nav.subScreen = SubScreen.None
                        }
                    },
                    onUploadDocument = { docType, title, fileName, mimeType, sizeBytes, base64 ->
                        session.viewModel.uploadDocument(
                            student = student,
                            docType = docType.name,
                            title = title,
                            fileName = fileName,
                            mimeType = mimeType,
                            fileSizeBytes = sizeBytes,
                            base64Content = base64
                        )
                    },
                    onDeleteDocument = { doc -> session.viewModel.deleteDocument(doc) },
                    onShowMessage = { session.viewModel.showMessage(it) },
                    attendanceRecords = session.attendanceRecords,
                    schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                    onPrintStudentAttendance = { report ->
                        session.onExecutePrintableAttendanceAction(report, PrintableOutputAction.PRINT_DIRECT)
                    },
                    transportRecords = session.transportAttendanceRecords,
                    busConfirmations = session.classTeacherConfirmations,
                    modificationAudits = session.modificationAudits,
                    canEditThisStudent = canEditThisStudent,
                    canContactWhatsApp = com.example.util.StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                        student = student,
                        permissions = session.permissions,
                        teacherClassAccessScope = session.teacherAccessScope,
                        resolvedAcademicDataScope = session.resolvedAcademicDataScope
                    ),
                    isSubjectTeacherViewOnly = !session.permissions.actingAsPrincipal && !canEditThisStudent &&
                        (studentClassCaps.isViewOnlySubjectAccess || studentClassCaps.isPeriodAssignedForThisClass || studentClassCaps.isSubjectTeacherForThisClass),
                    onGenerateIdCard = { nav.subScreen = SubScreen.StudentIdCard(student.id) },
                    onViewClassTimetable = {
                        nav.subScreen = SubScreen.DailyTimetable(
                            initialClass = student.className,
                            initialSection = student.section
                        )
                    },
                    onExportStudentReportPdf = { saveToDevice ->
                        session.onExportIndividualStudentPdf(student, saveToDevice)
                    },
                    onLoadDocumentContent = { doc ->
                        session.viewModel.loadStudentDocumentContent(doc)
                    },
                    onLoadStudentFullMedia = { studentId ->
                        session.viewModel.loadStudentFullMedia(studentId)
                    }
                )
            }
            return true
        }

        is SubScreen.StudentForm -> {
            val editingStudent = screen.editingStudentId?.let { id ->
                session.students.firstOrNull { it.id == id }
            }
            val canSaveEdit = remember(
                editingStudent,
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
                if (editingStudent == null || session.permissions.actingAsPrincipal) true
                else {
                    AdvancedAttendanceAndPermissionHelper.resolveClassCapabilities(
                        role = session.effectiveRole,
                        identity = session.currentTeacherIdentity,
                        className = editingStudent.className,
                        section = editingStudent.section,
                        dateIso = session.selectedDateIso,
                        classTeacherAssignments = session.classTeacherAssignments,
                        delegations = session.attendanceDelegations,
                        subjectMappings = session.teacherSubjectMappings,
                        permissionGrant = session.ownPermissionGrant,
                        timetableEntries = session.timetableEntries,
                        teacherDisplayName = session.timetableTeacherDisplayName
                    ).canEditAnyStudentField
                }
            }
            val editingDocs = remember(session.allDocuments, editingStudent?.id) {
                if (editingStudent != null) session.allDocuments.filter { it.studentId == editingStudent.id }
                else emptyList()
            }
            StudentFormScreen(
                existingStudent = editingStudent,
                existingDocuments = editingDocs,
                permissions = session.permissions,
                isBusy = session.isBusy,
                onBack = {
                    nav.subScreen = if (editingStudent != null) {
                        SubScreen.StudentDetail(editingStudent.id)
                    } else {
                        SubScreen.None
                    }
                },
                onSave = { updated, pendingDocs ->
                    if (editingStudent == null) {
                        session.viewModel.createStudent(updated, pendingDocs) { ok ->
                            if (ok) nav.subScreen = SubScreen.None
                        }
                    } else if (!canSaveEdit) {
                        session.viewModel.showMessage("सुरक्षा प्रतिबंध: केवल कक्षा ${editingStudent.className}-${editingStudent.section} के कक्षा शिक्षक या प्राचार्य ही संपादन कर सकते हैं।")
                        nav.subScreen = SubScreen.StudentDetail(editingStudent.id)
                    } else {
                        session.viewModel.updateStudent(editingStudent, updated, pendingDocs) { ok ->
                            if (ok) nav.subScreen = SubScreen.StudentDetail(editingStudent.id)
                        }
                    }
                },
                onShowMessage = { session.viewModel.showMessage(it) },
                busRoutes = session.accessibleBusRoutes,
                onLoadStudentFullMedia = { studentId ->
                    session.viewModel.loadStudentFullMedia(studentId)
                }
            )
            return true
        }

        is SubScreen.StudentIdCard -> {
            val canSyncIdCards = session.permissions.actingAsPrincipal || session.isActualPrincipal || session.permissions.canEditAnyStudentField
            StudentIdCardScreen(
                students = session.scopedStudents.ifEmpty { session.students },
                initialStudentId = screen.studentId,
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                schoolAddress = session.settings.schoolAddress.ifBlank { com.example.data.model.SCHOOL_ADDRESS_HI },
                academicSession = session.settings.academicSession.ifBlank { "2026-27" },
                onOpenStaffIdCards = { nav.subScreen = SubScreen.StaffIdCard(null) },
                onSyncBundledIdCards = if (canSyncIdCards) {
                    {
                        session.viewModel.syncBundledStudentIdCardsAndPhotos(
                            context = session.context,
                            silentIfNoChanges = false
                        )
                    }
                } else null,
                isSyncingIdCards = session.isBusy,
                lastIdCardSyncResult = session.lastIdCardSyncResult,
                onBack = { nav.subScreen = SubScreen.None },
                onShowMessage = { session.viewModel.showMessage(it) }
            )
            return true
        }

        is SubScreen.StaffIdCard -> {
            val canManageStaffPhoto = session.permissions.actingAsPrincipal || session.isActualPrincipal
            StaffIdCardScreen(
                staffRecords = session.staffDirectoryRecords,
                staffProfiles = session.schoolStaffProfiles,
                initialStaffId = screen.staffId,
                canEditStaffPhoto = canManageStaffPhoto,
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                schoolAddress = session.settings.schoolAddress.ifBlank { com.example.data.model.SCHOOL_ADDRESS_HI },
                academicSession = session.settings.academicSession.ifBlank { "2026-27" },
                onSaveStaffPhoto = if (canManageStaffPhoto) {
                    { member, base64 ->
                        session.staffManagementViewModel.saveStaffRecord(
                            record = member.copy(photoBase64 = base64),
                            actorName = session.sessionDisplayName
                        ) {}
                    }
                } else null,
                onBack = { nav.subScreen = SubScreen.None },
                onShowMessage = { session.viewModel.showMessage(it) }
            )
            return true
        }

        SubScreen.LowAttendanceAnalysis -> {
            LowAttendanceAnalysisScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                settings = session.settings,
                students = session.scopedStudents.ifEmpty { session.students },
                attendanceRecords = session.scopedAttendanceRecords,
                notices = session.attendanceNotices,
                canManageNotices = session.permissions.actingAsPrincipal,
                isSuperAdmin = session.isSuperAdmin,
                isBusy = session.lowAttendanceIsBusy,
                statusMessage = session.lowAttendanceStatusMessage,
                onBack = { nav.subScreen = SubScreen.None },
                onOpenNoticeManagement = { stuId ->
                    nav.subScreen = SubScreen.AttendanceNoticeManagement(studentIdFilter = stuId)
                },
                onGenerateSingleNotice = { row, lang, pStart, pEnd, forceAuth ->
                    session.lowAttendanceViewModel.generateSingleNotice(
                        row = row,
                        academicSession = session.settings.academicSession.ifBlank { "2026-27" },
                        policy = com.example.data.model.AttendancePolicyConfig.fromSettings(session.settings),
                        language = lang,
                        periodStartIso = pStart,
                        periodEndIso = pEnd,
                        forceAuthorized = forceAuth
                    )
                },
                onBulkGenerateNotices = { rows, lang, pStart, pEnd ->
                    session.lowAttendanceViewModel.bulkGenerateNotices(
                        eligibleRows = rows,
                        academicSession = session.settings.academicSession.ifBlank { "2026-27" },
                        policy = com.example.data.model.AttendancePolicyConfig.fromSettings(session.settings),
                        language = lang,
                        periodStartIso = pStart,
                        periodEndIso = pEnd
                    )
                },
                onSavePolicy = { policy ->
                    session.lowAttendanceViewModel.saveAttendancePolicy(
                        policy = policy,
                        isSuperAdmin = session.isSuperAdmin
                    )
                },
                onShowToast = { session.viewModel.showMessage(it) }
            )
            return true
        }

        is SubScreen.AttendanceNoticeManagement -> {
            StudentAttendanceNoticeScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                notices = session.attendanceNotices,
                initialStudentIdFilter = screen.studentIdFilter,
                canManageNotices = session.permissions.actingAsPrincipal,
                isBusy = session.lowAttendanceIsBusy,
                statusMessage = session.lowAttendanceStatusMessage,
                onBack = { nav.subScreen = SubScreen.None },
                onUpdateNotice = { notice, newStatus, titleHi, titleEn, bodyHi, bodyEn, lang, commMethod, ack, followUp, remarks ->
                    session.lowAttendanceViewModel.updateNotice(
                        notice = notice,
                        newStatus = newStatus,
                        newTitleHi = titleHi,
                        newTitleEn = titleEn,
                        newBodyHi = bodyHi,
                        newBodyEn = bodyEn,
                        newLanguage = lang,
                        communicationMethod = commMethod,
                        parentAcknowledgement = ack,
                        followUpDateIso = followUp,
                        remarks = remarks
                    )
                },
                onDeleteNotice = { noticeId ->
                    session.lowAttendanceViewModel.deleteNotice(noticeId)
                },
                onShowToast = { session.viewModel.showMessage(it) }
            )
            return true
        }

        SubScreen.SchoolTimetableStudio -> {
            val approvedUnified = remember(session.unifiedTeachers) {
                session.unifiedTeachers.filter { it.isApprovedAndActive }
            }
            val canEditTimetable = session.permissions.actingAsPrincipal || session.permissions.canEditTimetable
            val academicStatus by session.academicViewModel.statusMessage.collectAsStateWithLifecycle()
            val academicPermissionNotice by session.academicViewModel.permissionNotice.collectAsStateWithLifecycle()
            SchoolTimetableStudioScreen(
                settings = session.settings,
                students = session.students,
                approvedTeachers = approvedUnified,
                mappings = session.teacherSubjectMappings,
                timetableEntries = session.timetableEntries,
                timetableConfig = session.timetableConfig,
                isPrincipalOrAdmin = canEditTimetable,
                currentUserUid = session.currentUserId,
                currentTeacherKey = session.currentTeacherIdentity.uniqueUserId,
                isBusy = session.academicIsBusy,
                statusMessage = academicStatus,
                onClearStatusMessage = { session.academicViewModel.clearStatusMessage() },
                permissionNotice = academicPermissionNotice,
                onDismissPermissionNotice = { session.academicViewModel.dismissPermissionNotice() },
                initialTeacherKey = nav.timetableStudioInitialTeacherKey,
                onAutoGenerateForWing = { cfg, preserveExisting, wing, onDone ->
                    session.academicViewModel.generateConflictFreeTimetableWithConfig(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        config = cfg,
                        preserveExisting = preserveExisting,
                        targetWing = wing,
                        onComplete = onDone
                    )
                },
                onSaveConfig = { cfg, onDone ->
                    session.academicViewModel.saveTimetableConfig(
                        ownerId = session.settings.ownerId,
                        isPrincipalOrAdmin = canEditTimetable,
                        config = cfg,
                        onComplete = onDone
                    )
                },
                onAutoGenerateAndSave = { cfg, preserveExisting, onDone ->
                    session.academicViewModel.generateConflictFreeTimetableWithConfig(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        config = cfg,
                        preserveExisting = preserveExisting,
                        onComplete = onDone
                    )
                },
                onSwapOrMovePeriod = { src, day, period, cfg, onDone ->
                    session.academicViewModel.swapOrMoveTimetablePeriod(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        sourceEntry = src,
                        targetDay = day,
                        targetPeriod = period,
                        config = cfg,
                        onComplete = onDone
                    )
                },
                onSaveManualSlot = { cls, sec, day, period, start, end, subj, tId, tUid, tName, room, onDone ->
                    session.academicViewModel.saveTimetableSlot(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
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
                onDeleteSlot = { entry ->
                    session.academicViewModel.deleteTimetableSlot(
                        isPrincipalOrAdmin = canEditTimetable,
                        entry = entry
                    )
                },
                onOpenTeacherAllocation = {
                    nav.timetableStudioInitialTeacherKey = null
                    nav.subScreen = SubScreen.TeacherClassSubjectMapping()
                },
                onAutoGenerateScopedAndSave = { cfg, preserveExisting, targetCls, targetSec, onDone ->
                    session.academicViewModel.generateConflictFreeTimetableWithConfig(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        config = cfg,
                        preserveExisting = preserveExisting,
                        targetClassName = targetCls,
                        targetSection = targetSec,
                        onComplete = onDone
                    )
                },
                classTeacherAssignments = session.classTeacherAssignments,
                onDownloadPdf = session.onSaveArtifactPdf,
                onDownloadCsv = session.onSaveArtifactCsv,
                initialTab = nav.timetableStudioInitialTab,
                selectedDateIso = session.selectedDateIso,
                dailyTeacherAttendance = session.dailyTeacherAttendance,
                teacherArrangements = session.teacherArrangements,
                lastAttendanceSyncMillis = session.lastAttendanceSyncMillis,
                onLoadSvbpMasterSeed = { onDone ->
                    session.academicViewModel.loadSvbpSandipaniMasterSeed(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        approvedTeachers = approvedUnified,
                        onComplete = onDone
                    )
                },
                onImportMasterCsv = { csvText, cfg, onDone ->
                    session.academicViewModel.importMasterTimetableCsv(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        csvText = csvText,
                        config = cfg,
                        approvedTeachers = approvedUnified,
                        onComplete = onDone
                    )
                },
                onLockSchoolWidePeriod = { cfg, classes, onDone ->
                    session.academicViewModel.lockSchoolWideFixedPeriod(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        config = cfg,
                        classSections = classes,
                        onComplete = onDone
                    )
                },
                onSaveFixedMasterCell = { cfg, cls, sec, period, tId, tUid, tName, subj, tags, onDone ->
                    session.academicViewModel.saveFixedMasterCellAcrossSixDays(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        config = cfg,
                        className = cls,
                        section = sec,
                        periodNumber = period,
                        teacherUserId = tId,
                        teacherAuthUid = tUid,
                        teacherName = tName,
                        subjectName = subj,
                        activityTags = tags,
                        onComplete = onDone
                    )
                },
                onSwapFixedMasterPeriods = { cfg, cls, sec, pA, pB, onDone ->
                    session.academicViewModel.swapFixedMasterPeriodsAcrossSixDays(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        config = cfg,
                        className = cls,
                        section = sec,
                        periodA = pA,
                        periodB = pB,
                        onComplete = onDone
                    )
                },
                onMarkTeacherDailyAttendance = { dateIso, tKey, tId, tUid, tName, status ->
                    session.academicViewModel.markTeacherDailyAttendance(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        dateIso = dateIso,
                        teacherKey = tKey,
                        teacherUserId = tId,
                        teacherAuthUid = tUid,
                        teacherName = tName,
                        status = status
                    )
                },
                onMarkAllTeachersPresent = { dateIso, rosterItems ->
                    val records = rosterItems.map { item ->
                        com.example.data.model.DailyTeacherAttendanceRecord(
                            dateIso = dateIso,
                            teacherKey = item.canonicalKey,
                            teacherUserId = item.teacherUserId,
                            teacherAuthUid = item.teacherAuthUid,
                            teacherName = item.teacherName,
                            status = com.example.data.model.TeacherDailyAttendanceStatus.PRESENT.name
                        )
                    }
                    session.academicViewModel.markAllTeachersPresentForDate(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        dateIso = dateIso,
                        teachers = records
                    )
                },
                onSaveProxyArrangement = { dateIso, dayOfWeek, period, start, end, cls, sec, subj, absId, absUid, absName, subId, subUid, subName, subEmail ->
                    session.academicViewModel.saveDirectProxyArrangement(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = canEditTimetable,
                        dateIso = dateIso,
                        dayOfWeek = dayOfWeek,
                        periodNumber = period,
                        startTime = start,
                        endTime = end,
                        className = cls,
                        section = sec,
                        subjectName = subj,
                        absentTeacherUserId = absId,
                        absentTeacherAuthUid = absUid,
                        absentTeacherName = absName,
                        substituteTeacherUserId = subId,
                        substituteTeacherAuthUid = subUid,
                        substituteTeacherName = subName,
                        substituteTeacherEmail = subEmail,
                        reason = "Live Attendance Auto-Proxy"
                    )
                },
                onDeleteProxyArrangement = { arr ->
                    session.academicViewModel.deleteDailyTeacherArrangement(
                        isPrincipalOrAdmin = canEditTimetable,
                        arrangement = arr
                    )
                },
                onBack = {
                    val returnToAllocation = nav.timetableStudioInitialTeacherKey != null
                    nav.timetableStudioInitialTab = 0
                    nav.timetableStudioInitialTeacherKey = null
                    nav.subScreen = if (returnToAllocation) {
                        SubScreen.TeacherClassSubjectMapping()
                    } else {
                        SubScreen.None
                    }
                }
            )
            return true
        }

        SubScreen.PratibhaParvModule -> {
            val aiScanState by session.pratibhaParvViewModel.aiScanState.collectAsStateWithLifecycle()
            val snapshots by session.pratibhaParvViewModel.snapshots.collectAsStateWithLifecycle()
            val mpbsePolicy by session.termExaminationViewModel.mpbsePolicy.collectAsStateWithLifecycle()
            val actorDisplayName = session.timetableTeacherDisplayName.ifBlank { session.sessionDisplayName }
            val actingPrincipalOrAdmin = session.permissions.actingAsPrincipal || session.isActualPrincipal || session.isSuperAdmin
            com.example.ui.screens.pratibha.PratibhaParvHubScreen(
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                academicSession = session.settings.academicSession.ifBlank { "2026-27" },
                udiseCode = mpbsePolicy.udiseCode,
                clusterName = mpbsePolicy.sankulName,
                effectiveRole = session.effectiveRole,
                actorUid = session.currentUserId,
                actorName = actorDisplayName,
                isPrincipalOrAdmin = actingPrincipalOrAdmin,
                isSuperAdmin = session.isSuperAdmin,
                sections = session.settings.effectiveSections,
                allStudents = session.students,
                teachers = session.unifiedApprovedTeachers,
                teacherAccessScope = session.teacherAccessScope,
                teacherSubjectMappings = session.teacherSubjectMappings,
                exams = session.pratibhaParvExams,
                learningOutcomes = session.pratibhaParvLos,
                sheets = session.pratibhaParvSheets,
                remedialPlans = session.pratibhaParvRemedialPlans,
                isBusy = session.pratibhaParvIsBusy,
                statusMessage = session.pratibhaParvStatusMessage,
                warningMessage = session.pratibhaParvWarningMessage,
                errorMessage = session.pratibhaParvErrorMessage,
                aiScanState = aiScanState,
                onAnalyzePaperPhotos = { uris, expectedClass, expectedSubject ->
                    session.pratibhaParvViewModel.analyzeExamPaperPhotos(
                        imageUris = uris,
                        expectedClass = expectedClass,
                        expectedSubject = expectedSubject
                    )
                },
                onApplyAiPaperAnalysis = { exam, existingSheet, selectedQs, saveLos, applyQs, onDone ->
                    session.pratibhaParvViewModel.applyAiPaperAnalysis(
                        exam = exam,
                        existingSheet = existingSheet,
                        selectedQuestions = selectedQs,
                        saveLosToMaster = saveLos,
                        applyQuestionsToPaper = applyQs,
                        isPrincipalOrAdmin = actingPrincipalOrAdmin,
                        actorName = actorDisplayName,
                        actorRole = session.effectiveRole.name,
                        onCompleted = onDone
                    )
                },
                onClearAiScanState = { session.pratibhaParvViewModel.clearAiScanState() },
                onImportBlueprintFile = { content, cls, sub, name ->
                    session.pratibhaParvViewModel.importBlueprintFromFileContent(
                        rawContent = content,
                        expectedClass = cls,
                        expectedSubject = sub,
                        fileName = name
                    )
                },
                onRunOnDeviceOcr = { uris, expectedClass, expectedSubject ->
                    session.pratibhaParvViewModel.runOnDeviceOcrScan(
                        imageUris = uris,
                        expectedClass = expectedClass,
                        expectedSubject = expectedSubject
                    )
                },
                onImportLoMasterFile = { content, defaultClass, defaultSubject ->
                    session.pratibhaParvViewModel.importLoMasterFromFileContent(
                        rawContent = content,
                        defaultClass = defaultClass,
                        defaultSubject = defaultSubject
                    )
                },
                onClearFeedback = { session.pratibhaParvViewModel.clearFeedback() },
                onShowMessage = { session.pratibhaParvViewModel.showMessage(it) },
                onSaveExam = { exam -> session.pratibhaParvViewModel.saveExam(exam) },
                onDeleteExam = { examId -> session.pratibhaParvViewModel.deleteExam(examId) },
                onSaveLo = { lo -> session.pratibhaParvViewModel.saveLearningOutcome(lo) },
                onDeleteLo = { loId -> session.pratibhaParvViewModel.deleteLearningOutcome(loId) },
                onSaveMarksSheet = { exam, existing, entries, notes, status, summary, remarks, silent ->
                    session.pratibhaParvViewModel.saveMarksSheet(
                        exam = exam,
                        existingSheet = existing,
                        studentEntries = entries,
                        top10Notes = notes,
                        targetStatus = status,
                        actorName = actorDisplayName,
                        actorRole = session.effectiveRole.name,
                        auditSummary = summary,
                        reviewRemarks = remarks,
                        silentAutoSave = silent
                    )
                },
                onSaveRemedialPlan = { plan -> session.pratibhaParvViewModel.saveRemedialPlan(plan) },
                onDeleteRemedialPlan = { id -> session.pratibhaParvViewModel.deleteRemedialPlan(id) },
                onSavePdfArtifact = { art -> session.onSaveArtifactPdf(art) },
                onBack = { nav.subScreen = SubScreen.None },
                permissions = session.permissions,
                settings = session.settings,
                currentTeacherIdentity = session.currentTeacherIdentity,
                classTeacherAssignments = session.classTeacherAssignments,
                ownUserPermissionOverride = session.ownUserPermissionOverride,
                staffProfile = session.staffProfile,
                resolvedAcademicDataScope = session.resolvedAcademicDataScope,
                onCopyExamSetup = { activeExam, targetOrSourceSections, mode, direction, allExams, allSheets, onCompleted ->
                    session.pratibhaParvViewModel.copyExamSetupToSections(
                        activeExam = activeExam,
                        targetOrSourceSections = targetOrSourceSections,
                        mode = mode,
                        direction = direction,
                        allExams = allExams,
                        allSheets = allSheets,
                        actorUid = session.currentUserId,
                        actorName = actorDisplayName,
                        onCompleted = onCompleted
                    )
                },
                snapshots = snapshots,
                onSaveSnapshot = { snapshot -> session.pratibhaParvViewModel.saveSnapshot(snapshot) },
                onDeleteSnapshot = { snapshotId -> session.pratibhaParvViewModel.deleteSnapshot(snapshotId) },
                actorEmail = session.sessionEmail,
                rawRole = session.staffProfile?.role.orEmpty(),
                onCountMarksForExam = { examId -> session.pratibhaParvViewModel.countMarksForExam(examId) },
                onArchiveExam = { exam, reason, onDone ->
                    session.pratibhaParvViewModel.archiveExam(exam, actorDisplayName, session.effectiveRole.name, reason, onDone)
                },
                onRestoreExam = { exam, onDone ->
                    session.pratibhaParvViewModel.restoreExam(exam, actorDisplayName, session.effectiveRole.name, onDone)
                },
                onPermanentDeleteExam = { exam, reason, onDone ->
                    session.pratibhaParvViewModel.permanentDeleteExam(exam, actorDisplayName, session.effectiveRole.name, reason, onDone)
                }
            )
            return true
        }

        SubScreen.CompetencyAssessmentModule -> {
            val actorDisplayName = session.timetableTeacherDisplayName.ifBlank { session.sessionDisplayName }
            com.example.ui.screens.competency.CompetencyAssessmentHubScreen(
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                effectiveRole = session.effectiveRole,
                actorUid = session.currentUserId,
                actorName = actorDisplayName,
                isPrincipalOrAdmin = session.permissions.actingAsPrincipal || session.isActualPrincipal || session.isSuperAdmin,
                teacherAccessScope = session.teacherAccessScope,
                assignedSubjectsForTeacher = session.assignedSubjectsForTeacher,
                allStudents = session.students,
                masterItems = session.competencyMasterItems,
                schedules = session.competencySchedules,
                assessments = session.competencyAssessments,
                writtenTests = session.competencyWrittenTests,
                remedialPlans = session.competencyRemedialPlans,
                isBusy = session.competencyIsBusy,
                statusMessage = session.competencyStatusMessage,
                errorMessage = session.competencyErrorMessage,
                onClearFeedback = { session.competencyAssessmentViewModel.clearFeedback() },
                onSeedDefaultFramework = { session.competencyAssessmentViewModel.seedDefaultCompetencyFramework() },
                onSaveMasterItem = { item -> session.competencyAssessmentViewModel.saveMasterItem(item) },
                onDeleteMasterItem = { id -> session.competencyAssessmentViewModel.deleteMasterItem(id) },
                onSaveSchedule = { sc -> session.competencyAssessmentViewModel.saveSchedule(sc) },
                onDeleteSchedule = { id -> session.competencyAssessmentViewModel.deleteSchedule(id) },
                onSaveAssessment = { rec, silent ->
                    session.competencyAssessmentViewModel.saveAssessment(
                        assessment = rec,
                        actorUid = session.currentUserId,
                        actorName = actorDisplayName,
                        actorRole = session.effectiveRole.name,
                        silentAutoSave = silent
                    )
                },
                onReviewAssessment = { rec, targetStatus, remarks ->
                    session.competencyAssessmentViewModel.reviewAssessment(
                        assessment = rec,
                        targetStatus = targetStatus,
                        reviewerUid = session.currentUserId,
                        reviewerName = actorDisplayName,
                        reviewerRole = session.effectiveRole.name,
                        remarks = remarks
                    )
                },
                onSaveWrittenTest = { wt, silent ->
                    session.competencyAssessmentViewModel.saveWrittenTest(
                        test = wt,
                        actorUid = session.currentUserId,
                        actorName = actorDisplayName,
                        actorRole = session.effectiveRole.name,
                        silentAutoSave = silent
                    )
                },
                onSaveRemedialPlan = { plan ->
                    session.competencyAssessmentViewModel.saveRemedialPlan(
                        plan = plan,
                        actorUid = session.currentUserId,
                        actorName = actorDisplayName,
                        actorRole = session.effectiveRole.name
                    )
                },
                onSavePdfArtifact = { art -> session.onSaveArtifactPdf(art) },
                onBack = { nav.subScreen = SubScreen.None },
                currentTeacherIdentity = session.currentTeacherIdentity,
                teacherSubjectMappings = session.teacherSubjectMappings,
                classTeacherAssignments = session.classTeacherAssignments,
                ownUserPermissionOverride = session.ownUserPermissionOverride,
                staffProfile = session.staffProfile,
                resolvedAcademicDataScope = session.resolvedAcademicDataScope,
                schoolSettings = session.settings,
                effectivePermissions = session.permissions,
                onCopyWrittenTestSetup = { activeTest, targetOrSourceSections, mode, direction, allTests, onCompleted ->
                    session.competencyAssessmentViewModel.copyWrittenTestSetupToSections(
                        activeTest = activeTest,
                        targetOrSourceSections = targetOrSourceSections,
                        mode = mode,
                        direction = direction,
                        allTests = allTests,
                        actorUid = session.currentUserId,
                        actorName = actorDisplayName,
                        onCompleted = onCompleted
                    )
                },
                actorEmail = session.sessionEmail,
                rawRole = session.staffProfile?.role.orEmpty(),
                isSuperAdmin = session.isSuperAdmin,
                onCountMarksForWrittenTest = { wt -> session.competencyAssessmentViewModel.countMarksForWrittenTest(wt) },
                onCountAssessmentsForMasterOrSchedule = { session.competencyAssessmentViewModel.countAssessmentsForMasterOrSchedule() },
                onArchiveMasterItem = { item, reason, onDone ->
                    session.competencyAssessmentViewModel.archiveMasterItem(item, actorDisplayName, session.effectiveRole.name, reason, onDone)
                },
                onRestoreMasterItem = { item, onDone ->
                    session.competencyAssessmentViewModel.restoreMasterItem(item, actorDisplayName, session.effectiveRole.name, onDone)
                },
                onPermanentDeleteMasterItem = { item, reason, onDone ->
                    session.competencyAssessmentViewModel.permanentDeleteMasterItem(item, actorDisplayName, session.effectiveRole.name, reason, onDone)
                },
                onArchiveSchedule = { sc, reason, onDone ->
                    session.competencyAssessmentViewModel.archiveSchedule(sc, actorDisplayName, session.effectiveRole.name, reason, onDone)
                },
                onRestoreSchedule = { sc, onDone ->
                    session.competencyAssessmentViewModel.restoreSchedule(sc, actorDisplayName, session.effectiveRole.name, onDone)
                },
                onPermanentDeleteSchedule = { sc, reason, onDone ->
                    session.competencyAssessmentViewModel.permanentDeleteSchedule(sc, actorDisplayName, session.effectiveRole.name, reason, onDone)
                },
                onArchiveWrittenTest = { wt, reason, onDone ->
                    session.competencyAssessmentViewModel.archiveWrittenTest(wt, actorDisplayName, session.effectiveRole.name, reason, onDone)
                },
                onRestoreWrittenTest = { wt, onDone ->
                    session.competencyAssessmentViewModel.restoreWrittenTest(wt, actorDisplayName, session.effectiveRole.name, onDone)
                },
                onPermanentDeleteWrittenTest = { wt, reason, onDone ->
                    session.competencyAssessmentViewModel.permanentDeleteWrittenTest(wt, actorDisplayName, session.effectiveRole.name, reason, onDone)
                }
            )
            return true
        }

        SubScreen.AiLessonPlanGenerator -> {
            val actorDisplayName = session.timetableTeacherDisplayName.ifBlank { session.sessionDisplayName }
            com.example.ui.screens.lessonplan.LessonPlanHubScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                academicSession = session.settings.academicSession.ifBlank { "2026-27" },
                todayDateIso = session.selectedDateIso,
                isPrincipalOrAdmin = session.permissions.actingAsPrincipal || session.isActualPrincipal || session.isSuperAdmin,
                currentUid = session.currentUserId,
                teacherName = actorDisplayName,
                teacherUniqueId = session.currentTeacherIdentity.uniqueUserId,
                availableSections = session.settings.effectiveSections,
                teacherAccessScope = session.teacherAccessScope,
                assignedSubjectsForTeacher = session.assignedSubjectsForTeacher,
                ownPermissionGrant = session.ownPermissionGrant,
                lessonPlans = session.lessonPlans,
                customSyllabusChapters = session.customSyllabusChapters,
                activePlan = session.activeLessonPlan,
                aiState = session.lessonPlanAiState,
                isBusy = session.lessonPlanIsBusy,
                statusMessage = session.lessonPlanStatusMessage,
                errorMessage = session.lessonPlanErrorMessage,
                onClearFeedback = { session.lessonPlanViewModel.clearFeedback() },
                onGeneratePlan = { req, imgs, pdf, onOk ->
                    session.lessonPlanViewModel.generateLessonPlan(req, imgs, pdf, onOk)
                },
                onRegeneratePlan = { onOk -> session.lessonPlanViewModel.regenerateLastPlan(onOk) },
                onSelectExistingPlan = { plan -> session.lessonPlanViewModel.selectExistingPlan(plan) },
                onUpdateDraft = { updated -> session.lessonPlanViewModel.updateActivePlanDraft(updated) },
                onSavePlan = { plan -> session.lessonPlanViewModel.saveActivePlan(plan) },
                onDuplicatePlan = { plan, date -> session.lessonPlanViewModel.duplicatePlanForNewDate(plan, date) },
                onDeletePlan = { id -> session.lessonPlanViewModel.deleteLessonPlan(id) },
                onSaveSyllabusChapter = { ch -> session.lessonPlanViewModel.saveSyllabusChapter(ch) },
                onDeleteSyllabusChapter = { id -> session.lessonPlanViewModel.deleteSyllabusChapter(id) },
                onSaveArtifactPdf = { art -> session.onSaveArtifactPdf(art) },
                onSaveArtifactDocx = { art -> session.onSaveArtifactDocx(art) },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        SubScreen.FlnModule -> {
            val actorDisplayName = session.timetableTeacherDisplayName.ifBlank { session.sessionDisplayName }
            val ownerId = session.centralSchoolOwnerId.orEmpty().ifBlank { session.currentUserId }
            val academicSession = session.settings.academicSession.ifBlank { "2026-27" }
            com.example.ui.screens.fln.FlnHubScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                academicSession = academicSession,
                ownerId = ownerId,
                currentUid = session.currentUserId,
                currentUserName = actorDisplayName,
                isPrincipalOrAdmin = session.permissions.actingAsPrincipal || session.isActualPrincipal || session.isSuperAdmin,
                teacherAccessScope = session.teacherAccessScope,
                assignedSubjectsForTeacher = session.assignedSubjectsForTeacher,
                ownPermissionGrant = session.ownPermissionGrant,
                allStudents = session.students,
                frameworks = session.flnFrameworks,
                assessments = session.flnAssessments,
                supportRecords = session.flnSupportRecords,
                materialAiState = session.flnMaterialAiState,
                remedialAiState = session.flnRemedialAiState,
                savingStudentId = session.flnSavingStudentId,
                statusMessage = session.flnStatusMessage,
                onClearStatusMessage = { session.flnViewModel.clearStatusMessage() },
                onRecordStudentCompetency = { period, dateDdMmYyyy, weekLabel, dayLabel, monthLabel, student, subject, highestLevel, evidenceNote, teacherRemarks, parentGuidance, nextAssessmentDate, existing ->
                    session.flnViewModel.recordStudentCompetency(
                        ownerId = ownerId,
                        academicSession = academicSession,
                        assessmentPeriod = period,
                        assessmentDateDdMmYyyy = dateDdMmYyyy,
                        weekLabel = weekLabel,
                        dayLabel = dayLabel,
                        monthLabel = monthLabel,
                        student = student,
                        subject = subject,
                        highestLevel = highestLevel,
                        teacherUid = session.currentUserId,
                        teacherName = actorDisplayName,
                        evidenceNote = evidenceNote,
                        teacherRemarks = teacherRemarks,
                        parentGuidance = parentGuidance,
                        nextAssessmentDate = nextAssessmentDate,
                        existingRecord = existing
                    )
                },
                onGenerateMaterial = { req -> session.flnViewModel.generateAssessmentMaterial(req) },
                onSaveMaterial = { material ->
                    session.flnViewModel.saveAssessmentMaterial(
                        ownerId = ownerId,
                        academicSession = academicSession,
                        material = material,
                        teacherUid = session.currentUserId,
                        teacherName = actorDisplayName
                    )
                },
                onGenerateRemedial = { req -> session.flnViewModel.generateRemedialPlan(req) },
                onSaveRemedial = { className, section, subject, studentId, targetLevel, plan ->
                    session.flnViewModel.saveRemedialPlan(
                        ownerId = ownerId,
                        academicSession = academicSession,
                        className = className,
                        section = section,
                        subject = subject,
                        studentId = studentId,
                        plan = plan,
                        targetLevel = targetLevel,
                        teacherUid = session.currentUserId,
                        teacherName = actorDisplayName
                    )
                },
                onSaveGroupOverride = { student, subject, groupKey, groupNameHi ->
                    session.flnViewModel.saveLearningGroupOverride(
                        ownerId = ownerId,
                        academicSession = academicSession,
                        student = student,
                        subject = subject,
                        groupKey = groupKey,
                        groupNameHi = groupNameHi,
                        teacherUid = session.currentUserId,
                        teacherName = actorDisplayName
                    )
                },
                onSaveReminder = { className, section, subject, title, category, dueDate, notes ->
                    session.flnViewModel.saveReminder(
                        ownerId = ownerId,
                        academicSession = academicSession,
                        className = className,
                        section = section,
                        subject = subject,
                        title = title,
                        categoryTag = category,
                        dueDateDdMmYyyy = dueDate,
                        notes = notes,
                        teacherUid = session.currentUserId,
                        teacherName = actorDisplayName
                    )
                },
                onUpdateSupportStatus = { record, newStatus ->
                    session.flnViewModel.updateSupportRecordStatus(ownerId, record, newStatus)
                },
                onDeleteSupportRecord = { recordId ->
                    session.flnViewModel.deleteSupportRecord(recordId)
                },
                onSaveSchoolMeta = { jsk, janShikshak, week, day ->
                    session.flnViewModel.saveSchoolFlnMetadata(
                        ownerId = ownerId,
                        academicSession = academicSession,
                        janShikshaKendra = jsk,
                        janShikshakName = janShikshak,
                        defaultWeek = week,
                        defaultDay = day
                    )
                },
                onSaveClass45Framework = { className, subject, titleHi, cols ->
                    session.flnViewModel.saveConfigurableClassFramework(
                        ownerId = ownerId,
                        academicSession = academicSession,
                        className = className,
                        subject = subject,
                        titleHi = titleHi,
                        columns = cols
                    )
                },
                onSaveArtifactPdf = { art -> session.onSaveArtifactPdf(art) },
                onSaveArtifactExcel = { art -> session.onSaveArtifactExcel(art) },
                onBack = { nav.subScreen = SubScreen.None },
                effectiveRole = session.effectiveRole,
                currentTeacherIdentity = session.currentTeacherIdentity,
                teacherSubjectMappings = session.teacherSubjectMappings,
                classTeacherAssignments = session.classTeacherAssignments,
                ownUserPermissionOverride = session.ownUserPermissionOverride,
                staffProfile = session.staffProfile,
                resolvedAcademicDataScope = session.resolvedAcademicDataScope,
                schoolSettings = session.settings,
                effectivePermissions = session.permissions
            )
            return true
        }

        SubScreen.StudentLeaveManagement -> {
            StudentLeaveModuleScreen(
                role = session.effectiveRole,
                actorName = session.sessionDisplayName,
                linkedStudents = session.students,
                leaveApplications = session.studentLeaveApplications,
                classTeacherAssignments = session.classTeacherAssignments,
                holidayDatesIso = session.settings.holidayDatesIso,
                isBusy = session.familyIsBusy,
                statusMessage = session.familyStatusMessage,
                errorMessage = session.familyErrorMessage,
                onClearFeedback = { session.familyWorkflowViewModel.clearFeedback() },
                onSubmitLeave = { student, startIso, endIso, reason, teacherUid, teacherName, attName, attMime, attB64, onSuccess ->
                    session.familyWorkflowViewModel.submitLeaveApplication(
                        student = student,
                        applicantName = session.sessionDisplayName,
                        startDateIso = startIso,
                        endDateIso = endIso,
                        reason = reason,
                        holidayDatesIso = session.settings.holidayDatesIso,
                        assignedClassTeacherUid = teacherUid,
                        assignedClassTeacherName = teacherName,
                        attachmentName = attName,
                        attachmentMimeType = attMime,
                        attachmentBase64 = attB64,
                        onSuccess = onSuccess
                    )
                },
                onApproveLeave = { leave, remarks ->
                    session.familyWorkflowViewModel.approveLeaveApplication(
                        leave = leave,
                        reviewerName = session.sessionDisplayName,
                        remarks = remarks,
                        holidayDatesIso = session.settings.holidayDatesIso
                    )
                },
                onRejectLeave = { leave, remarks ->
                    session.familyWorkflowViewModel.rejectLeaveApplication(
                        leave = leave,
                        reviewerName = session.sessionDisplayName,
                        remarks = remarks
                    )
                },
                onResolveConflictDate = { leave, dateIso, replaceWithLeave, reason ->
                    session.familyWorkflowViewModel.resolveLeaveConflictDate(
                        leave = leave,
                        dateIso = dateIso,
                        replaceWithApprovedLeave = replaceWithLeave,
                        reason = reason,
                        actorName = session.sessionDisplayName
                    )
                },
                onCancelApprovedLeave = { leave, reason ->
                    session.familyWorkflowViewModel.cancelApprovedLeave(
                        leave = leave,
                        reason = reason,
                        actorName = session.sessionDisplayName
                    )
                },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        SubScreen.ParentStudentLinking -> {
            ParentStudentLinkingScreen(
                staffProfiles = session.schoolStaffProfiles,
                allStudents = session.students,
                isBusy = session.familyIsBusy,
                statusMessage = session.familyStatusMessage,
                errorMessage = session.familyErrorMessage,
                onClearFeedback = { session.familyWorkflowViewModel.clearFeedback() },
                onSaveLinks = { targetUid, targetName, targetEmail, targetRole, newLinkedIds, prevLinkedIds ->
                    session.familyWorkflowViewModel.updateVerifiedParentStudentLinks(
                        targetUid = targetUid,
                        targetName = targetName,
                        targetEmail = targetEmail,
                        targetRole = targetRole,
                        linkedStudentIds = newLinkedIds,
                        previousLinkedStudentIds = prevLinkedIds,
                        actorName = session.sessionDisplayName
                    )
                },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        SubScreen.BusCrossRouteApprovals -> {
            BusCrossRouteApprovalScreen(
                requests = session.busCrossRouteRequests,
                isBusy = session.familyIsBusy,
                statusMessage = session.familyStatusMessage,
                errorMessage = session.familyErrorMessage,
                onClearFeedback = { session.familyWorkflowViewModel.clearFeedback() },
                onReviewRequest = { req, approve, remarks ->
                    session.familyWorkflowViewModel.reviewCrossRouteRequest(
                        request = req,
                        approve = approve,
                        remarks = remarks,
                        reviewerName = session.sessionDisplayName
                    )
                },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        SubScreen.DailyAttendanceRegister -> {
            val canExportDynamic = session.permissions.canExportPdfReports ||
                session.permissions.canExportExcelReports ||
                session.permissions.canPrintReports
            val canExport = canExportDynamic && (session.effectiveRole != StaffRole.WING_INCHARGE ||
                session.resolvedWingAccess.canDownloadOrExportAnyReport)
            com.example.ui.screens.DailyAttendanceRegisterScreen(
                students = session.scopedStudents,
                attendanceRecords = session.scopedAttendanceRecords,
                earlyDepartures = session.earlyDepartures,
                settings = session.settings,
                canDownloadOrPrint = canExport,
                onSaveArtifactPdf = session.onSaveArtifactPdf,
                onSaveArtifactExcel = session.onSaveArtifactExcel,
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        SubScreen.EarlyDepartureReports -> {
            val canExportDynamic = session.permissions.canExportPdfReports ||
                session.permissions.canExportExcelReports ||
                session.permissions.canPrintReports
            val canExport = canExportDynamic && (session.effectiveRole != StaffRole.WING_INCHARGE ||
                session.resolvedWingAccess.canDownloadOrExportAnyReport)
            val canReturn = session.effectiveRole != StaffRole.VICE_PRINCIPAL &&
                !session.effectiveRole.isStudentOrParent &&
                !session.effectiveRole.isTransportCrew &&
                (session.effectiveRole != StaffRole.WING_INCHARGE ||
                    session.resolvedWingAccess.canMarkOrSubmitAttendance)
            com.example.ui.screens.EarlyDepartureReportsScreen(
                records = session.earlyDepartures,
                students = session.scopedStudents,
                settings = session.settings,
                currentUserRole = session.effectiveRole,
                canMarkReturn = canReturn,
                canDownloadOrPrint = canExport,
                onRecordReturn = { rec, retDate, retMillis, retLabel, retPerson, retRel, retRemarks ->
                    val stu = session.scopedStudents.firstOrNull { it.id == rec.studentId }
                    session.familyWorkflowViewModel.recordStudentReturn(
                        record = rec,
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
                onReviewApproval = { rec, approve, remarks ->
                    val stu = session.scopedStudents.firstOrNull { it.id == rec.studentId }
                    session.familyWorkflowViewModel.reviewExceptionalHandover(
                        record = rec,
                        student = stu,
                        approve = approve,
                        approvalRemarks = remarks,
                        actorName = session.sessionDisplayName
                    )
                },
                onAdminCorrection = { rec, newTime, newReason, newDetail, newCol, newMob, newRem, corrReason ->
                    session.familyWorkflowViewModel.adminCorrectEarlyDeparture(
                        record = rec,
                        newDepartureTimeLabel = newTime,
                        newReason = newReason,
                        newReasonDetail = newDetail,
                        newCollectorName = newCol,
                        newCollectorMobile = newMob,
                        newRemarks = newRem,
                        correctionReason = corrReason,
                        actorName = session.sessionDisplayName
                    )
                },
                onSaveArtifactPdf = session.onSaveArtifactPdf,
                onSaveArtifactExcel = session.onSaveArtifactExcel,
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        is SubScreen.RubricAndLoHub -> {
            com.example.ui.screens.rubric.RubricAndLoHubScreen(
                initialTab = screen.initialTab,
                ownerId = session.settings.ownerId,
                currentUserId = session.currentUserId,
                currentUserName = session.sessionDisplayName,
                settings = session.settings,
                permissions = session.permissions,
                students = session.students,
                attendanceRecords = session.attendanceRecords,
                rubricViewModel = session.rubricViewModel,
                onSharePdfArtifact = session.onSaveArtifactPdf,
                onShareCsvArtifact = session.onSaveArtifactCsv,
                onLogDeniedExport = { actionLabel, reportTitle ->
                    session.viewModel.logReportExportDenied(actionLabel, reportTitle)
                },
                onBack = { nav.subScreen = SubScreen.None },
                effectiveRole = session.effectiveRole,
                currentTeacherIdentity = session.currentTeacherIdentity,
                teacherSubjectMappings = session.teacherSubjectMappings,
                classTeacherAssignments = session.classTeacherAssignments,
                teacherAccessScope = session.teacherAccessScope,
                ownUserPermissionOverride = session.ownUserPermissionOverride,
                staffProfile = session.staffProfile,
                resolvedAcademicDataScope = session.resolvedAcademicDataScope,
                actorEmail = session.sessionEmail,
                rawRole = session.staffProfile?.role.orEmpty(),
                isSuperAdmin = session.isSuperAdmin
            )
            return true
        }

        SubScreen.TermExaminationHub -> {
            val mpbsePolicy by session.termExaminationViewModel.mpbsePolicy.collectAsStateWithLifecycle()
            val studentStreams by session.termExaminationViewModel.studentStreams.collectAsStateWithLifecycle()
            val ccleUmangSessions by session.termExaminationViewModel.ccleUmangSessions.collectAsStateWithLifecycle()
            val coScholasticRecords by session.termExaminationViewModel.coScholasticRecords.collectAsStateWithLifecycle()
            val admitCardPolicy by session.termExaminationViewModel.admitCardPolicy.collectAsStateWithLifecycle()
            val admitCards by session.termExaminationViewModel.admitCards.collectAsStateWithLifecycle()

            val isStudentOrParentSelfView = !session.permissions.actingAsPrincipal &&
                (session.effectiveRole == StaffRole.STUDENT || session.effectiveRole == StaffRole.PARENT)
            val termStudentsRoster = if (isStudentOrParentSelfView) session.scopedStudents else session.students
            val termAttendanceRoster = if (isStudentOrParentSelfView) session.scopedAttendanceRecords else session.attendanceRecords
            val holidayDatesSet = session.settings.holidayDatesIso.map { it.trim() }.filter { it.isNotBlank() }.toSet()

            val canManageSchedules = session.permissions.actingAsPrincipal ||
                session.isSuperAdmin ||
                session.permissions.canManageExamTimetable ||
                session.permissions.canManageStreamsSubjects
            val canEnterMarks = canManageSchedules ||
                session.permissions.canEnterMarks9To12 ||
                session.effectiveRole == StaffRole.TEACHER ||
                session.effectiveRole == StaffRole.CLASS_TEACHER ||
                session.effectiveRole == StaffRole.WING_INCHARGE
            com.example.ui.screens.TermExaminationHubScreen(
                settings = session.settings,
                students = termStudentsRoster,
                teachers = session.unifiedApprovedTeachers,
                schedules = session.termExamSchedules,
                marks = session.termExamMarks,
                attendanceRecords = termAttendanceRoster,
                mpbsePolicy = mpbsePolicy,
                studentStreams = studentStreams,
                ccleUmangSessions = ccleUmangSessions,
                coScholasticRecords = coScholasticRecords,
                admitCardPolicy = admitCardPolicy,
                admitCards = admitCards,
                isStudentOrParentSelfView = isStudentOrParentSelfView,
                permissions = session.permissions,
                canManageSchedules = canManageSchedules,
                canEnterMarks = canEnterMarks,
                actorName = session.sessionDisplayName,
                isBusy = session.termExamIsBusy,
                statusMessage = session.termExamStatusMessage,
                snackbarHostState = session.snackbarHostState,
                onSaveSchedule = { schedule, onDone ->
                    session.termExaminationViewModel.saveSchedule(
                        schedule = schedule,
                        actorName = session.sessionDisplayName,
                        holidayDatesIso = holidayDatesSet,
                        students = termStudentsRoster,
                        onDone = onDone
                    )
                },
                onSaveSchedulesBatch = { list, onDone ->
                    session.termExaminationViewModel.saveSchedulesBatch(
                        newSchedules = list,
                        actorName = session.sessionDisplayName,
                        onDone = onDone
                    )
                },
                onDeleteSchedule = { schedule ->
                    session.termExaminationViewModel.deleteSchedule(schedule)
                },
                onSaveMarksBatch = { schedule, records, onDone ->
                    session.termExaminationViewModel.saveMarksBatch(
                        schedule = schedule,
                        records = records,
                        actorName = session.sessionDisplayName,
                        onDone = onDone
                    )
                },
                onApproveClassMarks = { classTermMarks ->
                    session.termExaminationViewModel.approveTermResults(
                        markRecords = classTermMarks,
                        actorName = session.sessionDisplayName
                    )
                },
                onSaveMpbsePolicy = { updatedPolicy ->
                    session.termExaminationViewModel.saveMpbsePolicy(
                        policy = updatedPolicy,
                        actorName = session.sessionDisplayName
                    )
                },
                onSaveStudentStream = { assignment ->
                    session.termExaminationViewModel.saveStudentStream(
                        assignment = assignment,
                        actorName = session.sessionDisplayName
                    )
                },
                onBulkAssignStream = { targetStudents, stream, mainSubjects, additionalSub, medium, mathLevel ->
                    session.termExaminationViewModel.bulkAssignStream(
                        students = targetStudents,
                        stream = stream,
                        mainSubjects = mainSubjects,
                        additionalSubject = additionalSub,
                        medium = medium,
                        actorName = session.sessionDisplayName,
                        mathLevel = mathLevel
                    )
                },
                onSaveCcleUmangSession = { ccleSession ->
                    session.termExaminationViewModel.saveCcleUmangSession(
                        session = ccleSession,
                        actorName = session.sessionDisplayName
                    )
                },
                onDeleteCcleUmangSession = { ccleSession ->
                    session.termExaminationViewModel.deleteCcleUmangSession(ccleSession)
                },
                onSaveCoScholastic = { rec ->
                    session.termExaminationViewModel.saveCoScholasticRecord(
                        record = rec,
                        actorName = session.sessionDisplayName
                    )
                },
                onSaveAdmitCardPolicy = { updatedPolicy ->
                    session.termExaminationViewModel.saveAdmitCardPolicy(
                        policy = updatedPolicy,
                        actorName = session.sessionDisplayName
                    )
                },
                onSaveAdmitCardsBatch = { records, onDone ->
                    session.termExaminationViewModel.saveAdmitCardsBatch(
                        records = records,
                        actorName = session.sessionDisplayName,
                        onDone = onDone
                    )
                },
                onUpdateAdmitCardEligibility = { record, newStatus, reason ->
                    session.termExaminationViewModel.updateAdmitCardEligibility(
                        record = record,
                        newStatus = newStatus,
                        reason = reason,
                        actorName = session.sessionDisplayName
                    )
                },
                onExportCsv = { fileName, csvContent ->
                    runCatching {
                        val outDir = java.io.File(session.context.cacheDir, "exports").apply { mkdirs() }
                        val outFile = java.io.File(outDir, fileName)
                        outFile.writeText("\uFEFF$csvContent", Charsets.UTF_8)
                        session.onSaveArtifactCsv(
                            com.example.util.ExportedArtifact(
                                file = outFile,
                                mimeType = "text/csv",
                                displayName = fileName
                            )
                        )
                    }.onFailure { err ->
                        session.viewModel.showMessage(err.localizedMessage ?: "CSV निर्यात करने में समस्या आई।")
                    }
                },
                onClearMessage = { session.termExaminationViewModel.clearMessage() },
                onBack = { nav.subScreen = SubScreen.None },
                effectiveRole = session.effectiveRole,
                actorUid = session.currentUserId,
                currentTeacherIdentity = session.currentTeacherIdentity,
                teacherSubjectMappings = session.teacherSubjectMappings,
                classTeacherAssignments = session.classTeacherAssignments,
                teacherAccessScope = session.teacherAccessScope,
                ownUserPermissionOverride = session.ownUserPermissionOverride,
                staffProfile = session.staffProfile,
                resolvedAcademicDataScope = session.resolvedAcademicDataScope,
                onCopyScheduleSetup = { activeSchedule, targetOrSourceSections, mode, direction, allSchedules, onDone ->
                    session.termExaminationViewModel.copyScheduleSetupToSections(
                        activeSchedule = activeSchedule,
                        targetOrSourceSections = targetOrSourceSections,
                        mode = mode,
                        direction = direction,
                        allSchedules = allSchedules,
                        actorUid = session.currentUserId,
                        actorName = session.sessionDisplayName,
                        onDone = onDone
                    )
                },
                actorEmail = session.sessionEmail,
                rawRole = session.staffProfile?.role.orEmpty(),
                isSuperAdmin = session.isSuperAdmin,
                onCountMarksForSchedule = { scId -> session.termExaminationViewModel.countMarksForSchedule(scId) },
                onArchiveSchedule = { sc, reason, onDone ->
                    session.termExaminationViewModel.archiveSchedule(sc, session.sessionDisplayName, session.effectiveRole.name, reason, onDone)
                },
                onRestoreSchedule = { sc, onDone ->
                    session.termExaminationViewModel.restoreSchedule(sc, session.sessionDisplayName, session.effectiveRole.name, onDone)
                },
                onPermanentDeleteSchedule = { sc, reason, onDone ->
                    session.termExaminationViewModel.permanentDeleteSchedule(sc, session.sessionDisplayName, session.effectiveRole.name, reason, onDone)
                }
            )
            return true
        }

        is SubScreen.PsychometricCounselingHub -> {
            com.example.ui.screens.counseling.PsychometricCounselingHubScreen(
                ownerId = session.settings.ownerId,
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                effectiveRole = session.effectiveRole,
                actorUid = session.currentUserId,
                actorName = session.sessionDisplayName,
                permissions = session.permissions,
                students = session.scopedStudents,
                attendanceRecords = session.scopedAttendanceRecords,
                termExamMarks = session.termExamMarks,
                testTemplates = session.psychometricTestTemplates,
                results = session.psychometricResults,
                privateCaseNotes = session.counselingCaseNotes,
                ptmRecords = session.ptmCounselingRecords,
                isBusy = session.counselingIsBusy,
                statusMessage = session.counselingStatusMessage,
                onClearStatusMessage = { session.psychometricCounselingViewModel.clearStatusMessage() },
                onSaveCustomTest = { tpl, onDone ->
                    session.psychometricCounselingViewModel.saveCustomTest(tpl, onDone)
                },
                onDeleteCustomTest = { id ->
                    session.psychometricCounselingViewModel.deleteCustomTest(id)
                },
                onSaveOrSubmitAssessment = { student, tpl, answers, mode, lang, isFinal, existingId, onSaved ->
                    session.psychometricCounselingViewModel.saveOrSubmitAssessment(
                        student = student,
                        template = tpl,
                        rawAnswers = answers,
                        attemptMode = mode,
                        languageMode = lang,
                        conductedByUid = session.currentUserId,
                        conductedByName = session.sessionDisplayName,
                        isFinalSubmit = isFinal,
                        existingResultId = existingId,
                        onSaved = onSaved
                    )
                },
                onSavePrivateCaseNote = { note, onDone ->
                    session.psychometricCounselingViewModel.savePrivateCaseNote(note, onDone)
                },
                onDeletePrivateCaseNote = { id ->
                    session.psychometricCounselingViewModel.deletePrivateCaseNote(id)
                },
                onSavePtmRecord = { rec, onDone ->
                    session.psychometricCounselingViewModel.savePtmRecord(rec, onDone)
                },
                onSavePdfArtifact = { artifact ->
                    session.onSaveArtifactPdf(artifact)
                },
                onShowMessage = { msg -> session.viewModel.showMessage(msg) },
                onBack = { nav.subScreen = SubScreen.None },
                initialTab = screen.initialTab,
                preselectedStudentId = screen.preselectedStudentId,
                teacherAccessScope = session.teacherAccessScope,
                resolvedAcademicDataScope = session.resolvedAcademicDataScope
            )
            return true
        }

        SubScreen.ClassTeacherReports -> {
            com.example.ui.screens.ClassTeacherReportsScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                academicSession = session.settings.academicSession,
                effectiveRole = session.effectiveRole,
                actorDisplayName = session.sessionDisplayName,
                permissions = session.permissions,
                students = session.scopedStudents,
                attendanceRecords = session.scopedAttendanceRecords,
                termExamMarks = session.termExamMarks,
                pratibhaParvSheets = session.pratibhaParvSheets,
                psychometricResults = session.psychometricResults,
                ptmRecords = session.ptmCounselingRecords,
                busRoutes = session.accessibleBusRoutes,
                assignedClassSections = session.teacherAccessScope.classTeacherClasses
                    .ifEmpty { session.teacherAccessScope.primaryAssignedClasses },
                snackbarHostState = session.snackbarHostState,
                onDownloadPdf = session.onSaveArtifactPdf,
                onDownloadCsv = session.onSaveArtifactCsv,
                onShowMessage = { msg -> session.viewModel.showMessage(msg) },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        is SubScreen.BusReports -> {
            com.example.ui.screens.BusReportsScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                schoolAddress = com.example.data.model.SCHOOL_ADDRESS_HI,
                dateIso = session.selectedDateIso,
                currentUserId = session.currentUserId,
                currentUserName = session.sessionDisplayName,
                effectiveRole = session.effectiveRole,
                staffProfile = session.staffProfile,
                permissions = session.permissions,
                allStudents = session.students,
                scopedStudents = session.scopedStudents,
                accessibleRoutes = session.accessibleBusRoutes,
                teacherAccessScope = session.teacherAccessScope,
                resolvedAcademicDataScope = session.resolvedAcademicDataScope,
                initialTab = screen.initialTab,
                showTopBar = true,
                onShowMessage = { msg -> session.viewModel.showMessage(msg) },
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        else -> return false
    }
}
