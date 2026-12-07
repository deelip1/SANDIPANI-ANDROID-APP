package com.example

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
import com.example.ui.screens.StudentSectionEAuditScreen
import com.example.ui.screens.TeacherApprovalModule
import com.example.ui.screens.TeacherClassSubjectMappingScreen
import com.example.ui.screens.TeacherPermissionManagementScreen
import com.example.ui.screens.TimetableAndSubjectMappingScreen
import com.example.ui.screens.TimetableScreen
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

    if (renderAdminAndStaffSubScreens(screen, session, nav)) return true
    if (renderAcademicAndCommSubScreens(screen, session, nav)) return true
    if (renderApprovalAndOpsSubScreens(screen, session, nav)) return true
    if (renderStudentAndAttendanceSubScreens(screen, session, nav)) return true
    return false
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
                onShowMessage = { session.viewModel.showMessage(it) }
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
                onAuthorizeMember = { uid, role -> session.viewModel.addAuthorizedMember(uid, role) },
                onUpdateMemberRole = { uid, newRole -> session.viewModel.updateMemberRole(uid, newRole) },
                onRevokeMember = { uid -> session.viewModel.removeAuthorizedTeacher(uid) },
                onSelectPreviewRole = { role -> session.viewModel.setPreviewRole(role) }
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
                onOpenBusRouteMap = { nav.subScreen = SubScreen.BusRouteMap }
            )
            return true
        }

        SubScreen.BusRouteMap -> {
            BusRouteMapScreen(
                routes = session.accessibleBusRoutes,
                liveLocations = session.busLiveLocations,
                students = session.students,
                effectiveRole = session.effectiveRole,
                canManageRoutes = session.permissions.canManageBusRoutes,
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
            StaffManagementScreen(
                staffRecords = session.staffDirectoryRecords,
                canManageStaff = session.permissions.actingAsPrincipal || session.isActualPrincipal,
                isBusy = session.staffDirIsBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onAddStaffClick = { nav.subScreen = SubScreen.StaffRecordForm(null) },
                onEditStaffClick = { rec -> nav.subScreen = SubScreen.StaffRecordForm(rec.id) },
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
                onCleanupDuplicates = {
                    session.staffManagementViewModel.deduplicateStaffDirectory()
                },
                onOpenStaffIdCards = { staffId ->
                    nav.subScreen = SubScreen.StaffIdCard(staffId)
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
                session.staffDirectoryRecords.firstOrNull { it.id == targetId }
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
            DakshataHubScreen(
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                effectiveRole = session.effectiveRole,
                actorName = session.timetableTeacherDisplayName.ifBlank { "Staff" },
                isPrincipalOrAdmin = session.permissions.actingAsPrincipal || session.isActualPrincipal,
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
                onSaveExam = { exam -> session.dakshataViewModel.saveExam(exam, session.timetableTeacherDisplayName.ifBlank { "Staff" }) },
                onDeleteExam = { examId -> session.dakshataViewModel.deleteExam(examId) },
                onSaveMarksSheet = { exam, cls, sec, sub, entries, status, existing, audit, remarks ->
                    session.dakshataViewModel.saveMarksSheet(
                        exam = exam,
                        className = cls,
                        section = sec,
                        subjectName = sub,
                        entries = entries,
                        targetStatus = status,
                        actorName = session.timetableTeacherDisplayName.ifBlank { "Staff" },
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
                onBack = { nav.subScreen = SubScreen.None }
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
            val canPostNoticesHere = session.permissions.actingAsPrincipal || session.effectiveRole == StaffRole.TEACHER
            val resolvedAuthorRole = if (session.permissions.actingAsPrincipal) {
                if (session.currentStaffRole.isAdminOrPrincipal) session.currentStaffRole.name else "PRINCIPAL"
            } else {
                "TEACHER"
            }
            SchoolAnnouncementsScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                announcements = session.schoolAnnouncements,
                effectiveRole = session.effectiveRole,
                isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                isBusy = session.isBusy || session.commIsBusy,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onBroadcastAnnouncement = { title, msg, prio, aud, pinned, onDone ->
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
                        onComplete = onDone
                    )
                },
                onToggleActive = { ann, active ->
                    val canManage = session.permissions.actingAsPrincipal ||
                        (session.effectiveRole == StaffRole.TEACHER && ann.createdByUid == session.currentUserId)
                    session.communicationViewModel.toggleAnnouncementActive(canManage, ann, active)
                },
                onTogglePinned = { ann, pinned ->
                    val canManage = session.permissions.actingAsPrincipal ||
                        (session.effectiveRole == StaffRole.TEACHER && ann.createdByUid == session.currentUserId)
                    session.communicationViewModel.toggleAnnouncementPinned(canManage, ann, pinned)
                },
                onDeleteAnnouncement = { ann ->
                    val canManage = session.permissions.actingAsPrincipal ||
                        (session.effectiveRole == StaffRole.TEACHER && ann.createdByUid == session.currentUserId)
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
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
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
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                        assignment = assignment
                    )
                },
                onDeleteSubjectMapping = { mapping ->
                    session.academicViewModel.deleteTeacherSubjectMapping(
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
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
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                        preserveExisting = preserveExisting,
                        notificationExpiry = expiry,
                        onComplete = onDone
                    )
                },
                onOpenTimetableAndArrangements = { nav.subScreen = SubScreen.SchoolTimetableStudio },
                onSaveMultiSubjectBatch = { teacher, items, onDone ->
                    session.academicViewModel.saveMultiSubjectBatchItems(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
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
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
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

        SubScreen.PrincipalAttendanceControl -> {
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
                onBack = { nav.subScreen = SubScreen.None }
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
                onShowMessage = { session.viewModel.showMessage(it) }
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

        SubScreen.SectionEAuditAndFix -> {
            StudentSectionEAuditScreen(
                schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                students = session.students,
                attendanceRecords = session.attendanceRecords,
                dakshataMarksSheets = session.dakshataMarksSheets,
                dakshataCompetencyRecords = session.dakshataCompetencyRecords,
                dakshataRemedialPlans = session.dakshataRemedialPlans,
                permissions = session.permissions,
                isBusy = session.isBusy,
                lastVerificationReport = session.lastStudentVerificationReport,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onOpenFileReconciliation = { nav.subScreen = SubScreen.BatchImport },
                onApplyDirectCorrections = { targetMap ->
                    session.viewModel.applyDirectSectionCorrections(
                        context = session.context,
                        targetSectionByStudentId = targetMap,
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
                onShowMessage = { session.viewModel.showMessage(it) }
            )
            return true
        }

        SubScreen.RecordSingleAttendance -> {
            RecordStudentAttendanceScreen(
                students = session.scopedStudents,
                attendanceRecords = session.scopedAttendanceRecords,
                initialDateIso = session.selectedDateIso,
                permissions = session.permissions,
                isBusy = session.isBusy || session.attendanceIsSaving,
                snackbarHostState = session.snackbarHostState,
                onBack = { nav.subScreen = SubScreen.None },
                onSaveSingleAttendance = { student, dateIso, status, recordAnother, onResetNext ->
                    session.attendanceViewModel.saveSingleStudentAttendance(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        student = student,
                        dateIso = dateIso,
                        status = status,
                        permissions = session.permissions,
                        markedByNameOverride = session.sessionDisplayName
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
            QrAttendanceScannerScreen(
                dateIso = session.selectedDateIso,
                students = session.scopedStudents,
                attendanceRecords = session.scopedAttendanceRecords,
                permissions = session.permissions,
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
                onShowMessage = { session.viewModel.showMessage(it) }
            )
            return true
        }

        is SubScreen.StudentIdCard -> {
            StudentIdCardScreen(
                students = session.scopedStudents.ifEmpty { session.students },
                initialStudentId = screen.studentId,
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                schoolAddress = session.settings.schoolAddress.ifBlank { com.example.data.model.SCHOOL_ADDRESS_HI },
                academicSession = session.settings.academicSession.ifBlank { "2026-27" },
                onOpenStaffIdCards = { nav.subScreen = SubScreen.StaffIdCard(null) },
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
            val academicStatus by session.academicViewModel.statusMessage.collectAsStateWithLifecycle()
            SchoolTimetableStudioScreen(
                settings = session.settings,
                students = session.students,
                approvedTeachers = approvedUnified,
                mappings = session.teacherSubjectMappings,
                timetableEntries = session.timetableEntries,
                timetableConfig = session.timetableConfig,
                isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                currentUserUid = session.currentUserId,
                currentTeacherKey = session.currentTeacherIdentity.uniqueUserId,
                isBusy = session.academicIsBusy,
                statusMessage = academicStatus,
                onClearStatusMessage = { session.academicViewModel.clearStatusMessage() },
                onSaveConfig = { cfg, onDone ->
                    session.academicViewModel.saveTimetableConfig(
                        ownerId = session.settings.ownerId,
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                        config = cfg,
                        onComplete = onDone
                    )
                },
                onAutoGenerateAndSave = { cfg, preserveExisting, onDone ->
                    session.academicViewModel.generateConflictFreeTimetableWithConfig(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                        config = cfg,
                        preserveExisting = preserveExisting,
                        onComplete = onDone
                    )
                },
                onSwapOrMovePeriod = { src, day, period, cfg, onDone ->
                    session.academicViewModel.swapOrMoveTimetablePeriod(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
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
                onDeleteSlot = { entry ->
                    session.academicViewModel.deleteTimetableSlot(
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                        entry = entry
                    )
                },
                onOpenTeacherAllocation = { nav.subScreen = SubScreen.TeacherClassSubjectMapping() },
                onAutoGenerateScopedAndSave = { cfg, preserveExisting, targetCls, targetSec, onDone ->
                    session.academicViewModel.generateConflictFreeTimetableWithConfig(
                        ownerId = session.settings.ownerId,
                        authorizedUids = session.settings.authorizedUids,
                        isPrincipalOrAdmin = session.permissions.actingAsPrincipal,
                        config = cfg,
                        preserveExisting = preserveExisting,
                        targetClassName = targetCls,
                        targetSection = targetSec,
                        onComplete = onDone
                    )
                },
                classTeacherAssignments = session.classTeacherAssignments,
                onDownloadPdf = session.onSaveArtifactPdf,
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        SubScreen.PratibhaParvModule -> {
            val aiScanState by session.pratibhaParvViewModel.aiScanState.collectAsStateWithLifecycle()
            val actorDisplayName = session.timetableTeacherDisplayName.ifBlank { session.sessionDisplayName }
            val actingPrincipalOrAdmin = session.permissions.actingAsPrincipal || session.isActualPrincipal
            com.example.ui.screens.pratibha.PratibhaParvHubScreen(
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                academicSession = session.settings.academicSession.ifBlank { "2026-27" },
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
                onBack = { nav.subScreen = SubScreen.None }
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
                onBack = { nav.subScreen = SubScreen.None }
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
                allStudents = session.scopedStudents,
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
                onBack = { nav.subScreen = SubScreen.None }
            )
            return true
        }

        else -> return false
    }
}
