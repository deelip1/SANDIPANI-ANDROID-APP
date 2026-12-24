package com.example

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.auth.signOutUser
import com.example.data.model.AccountStatus
import com.example.data.model.AppUpdateLauncher
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.WorkspaceAccessState
import com.example.ui.components.AdminAppReleaseManagerDialog
import com.example.ui.components.AppPresentationDialog
import com.example.ui.components.AttendancePrintExportDialog
import com.example.ui.components.ClassWhatsAppGroupDialog
import com.example.ui.components.FontSizeQuickDialog
import com.example.ui.components.MandatoryAppUpdateDialog
import com.example.ui.components.MonthlyAttendancePdfExportDialog
import com.example.ui.components.SignOutConfirmationDialog
import com.example.ui.screens.AccountStatusGateScreen
import com.example.ui.screens.BusCrewDashboardScreen
import com.example.ui.screens.ImportedTeacherActivationScreen
import com.example.ui.screens.TeacherSelfRegistrationScreen
import com.example.ui.screens.UserCredentialLoginDialog
import com.example.util.AppPresentationPptxGenerator
import com.example.util.CommunicationAndLocationHelper
import com.example.util.CommunicationBroadcastHelper
import com.example.util.ExportManager
import com.example.util.PresentationDeckContext
import com.example.util.PresentationExportAction

/**
 * Renders strict server-backed access gates (loading, self-registration, pending/rejected/inactive,
 * and dedicated bus crew portal). Returns `true` if a full-screen gate was displayed.
 */
@Composable
internal fun SchoolAccessGateHost(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
): Boolean {
    val activeZoomLabel = remember(session.fontSizeOption) {
        com.example.util.DisplayZoomOption.fromScale(session.fontSizeOption.scaleFactor).percentLabel
    }
    when (val access = session.workspaceAccessState) {
        WorkspaceAccessState.Loading -> {
            WorkspaceLoadingSurface(
                subtitle = "विद्यालय डेटाबेस एवं खाता स्थिति की जाँच हो रही है...",
                isOffline = !session.isOnline,
                onRetry = { session.viewModel.refreshWorkspaceAccess() }
            )
            return true
        }

        is WorkspaceAccessState.NeedsSelfRegistration -> {
            TeacherSelfRegistrationScreen(
                centralSchoolOwnerId = access.centralSchoolOwnerId,
                schoolName = access.schoolName,
                schoolNameEn = access.schoolNameEn,
                signedInEmail = session.authUser?.email.orEmpty(),
                signedInDisplayName = session.authUser?.displayName.orEmpty(),
                isBusy = session.approvalIsBusy || session.isBusy,
                errorMessage = session.approvalErrorMessage,
                onSubmitRegistration = { fullName, email, mobile, password, designation, employeeId, requestedRole, subject, reqClass, reqSection, reqClasses, reqSections, reqSubjects, reqSession, isClassTeacher, ctClass, ctSection, onResult ->
                    session.teacherApprovalViewModel.submitSelfRegistration(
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
                        onSubmitted = { session.viewModel.refreshWorkspaceAccess() },
                        onResult = onResult
                    )
                },
                onRefreshStatus = { session.viewModel.refreshWorkspaceAccess() },
                onSignOut = session.performSignOut,
                currentZoomLabel = activeZoomLabel,
                onOpenZoomDialog = { nav.showFontSizeDialog = true }
            )
            return true
        }

        is WorkspaceAccessState.NeedsImportedTeacherActivation -> {
            ImportedTeacherActivationScreen(
                activation = access,
                isBusy = session.isBusy,
                errorMessage = session.approvalErrorMessage,
                onActivateAccount = {
                    session.viewModel.activateImportedTeacherAccount(access)
                },
                onSignOut = session.performSignOut,
                currentZoomLabel = activeZoomLabel,
                onOpenZoomDialog = { nav.showFontSizeDialog = true }
            )
            return true
        }

        is WorkspaceAccessState.PendingApproval -> {
            nav.reRegisterOverride = false
            AccountStatusGateScreen(
                status = AccountStatus.PENDING_APPROVAL,
                registration = session.ownRegistration ?: access.registration,
                schoolName = access.schoolName,
                isBusy = session.isBusy,
                onRefreshStatus = { session.viewModel.refreshWorkspaceAccess() },
                onSignOut = session.performSignOut,
                currentZoomLabel = activeZoomLabel,
                onOpenZoomDialog = { nav.showFontSizeDialog = true }
            )
            return true
        }

        is WorkspaceAccessState.Rejected -> {
            RenderBlockedOrReRegisterGate(
                session = session,
                nav = nav,
                status = AccountStatus.REJECTED,
                schoolName = access.schoolName,
                fallbackRegistration = access.registration
            )
            return true
        }

        is WorkspaceAccessState.Inactive -> {
            RenderBlockedOrReRegisterGate(
                session = session,
                nav = nav,
                status = AccountStatus.INACTIVE,
                schoolName = access.schoolName,
                fallbackRegistration = access.registration
            )
            return true
        }

        is WorkspaceAccessState.Approved -> {
            if (!session.workspaceReady) {
                WorkspaceLoadingSurface(
                    subtitle = "विद्यालय डेटाबेस लोड हो रहा है...",
                    isOffline = !session.isOnline,
                    onRetry = { session.viewModel.refreshWorkspaceAccess() }
                )
                return true
            }
        }
    }

    if (session.permissions.isTransportOnlyUser && !session.isActualPrincipal) {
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
            onSignOut = session.performSignOut,
            fontSizeOption = session.fontSizeOption,
            onSelectFontSize = session.onSelectFontSize,
            themeOption = session.themeOption,
            onOpenThemeDialog = { nav.showThemeDialog = true },
            onOpenZoomDialog = { nav.showFontSizeDialog = true }
        )
        return true
    }

    return false
}

@Composable
private fun WorkspaceLoadingSurface(
    subtitle: String,
    isOffline: Boolean = false,
    onRetry: (() -> Unit)? = null
) {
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
                text = if (isOffline) {
                    "ऑफ़लाइन मोड सक्रिय — स्थानीय डेटा लोड हो रहा है..."
                } else {
                    subtitle
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.testTag("workspace_loading_retry_button")
                ) {
                    Text("पुनः प्रयास करें (Retry)")
                }
            }
        }
    }
}

@Composable
private fun RenderBlockedOrReRegisterGate(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState,
    status: AccountStatus,
    schoolName: String,
    fallbackRegistration: com.example.data.model.TeacherRegistration?
) {
    val activeReg = session.ownRegistration ?: fallbackRegistration
    val targetOwnerId = activeReg?.ownerId?.ifBlank { session.centralSchoolOwnerId.orEmpty() }.orEmpty()
    val activeZoomLabel = remember(session.fontSizeOption) {
        com.example.util.DisplayZoomOption.fromScale(session.fontSizeOption.scaleFactor).percentLabel
    }
    if (nav.reRegisterOverride && targetOwnerId.isNotBlank()) {
        TeacherSelfRegistrationScreen(
            centralSchoolOwnerId = targetOwnerId,
            schoolName = schoolName,
            schoolNameEn = "",
            signedInEmail = session.authUser?.email.orEmpty(),
            signedInDisplayName = activeReg?.fullName?.ifBlank { session.authUser?.displayName.orEmpty() }.orEmpty(),
            isBusy = session.approvalIsBusy || session.isBusy,
            errorMessage = session.approvalErrorMessage,
            onSubmitRegistration = { fullName, email, mobile, password, designation, employeeId, requestedRole, subject, reqClass, reqSection, reqClasses, reqSections, reqSubjects, reqSession, isClassTeacher, ctClass, ctSection, onResult ->
                session.teacherApprovalViewModel.submitSelfRegistration(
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
                        nav.reRegisterOverride = false
                        session.viewModel.refreshWorkspaceAccess()
                    },
                    onResult = onResult
                )
            },
            onRefreshStatus = {
                nav.reRegisterOverride = false
                session.viewModel.refreshWorkspaceAccess()
            },
            onSignOut = session.performSignOut,
            currentZoomLabel = activeZoomLabel,
            onOpenZoomDialog = { nav.showFontSizeDialog = true }
        )
    } else {
        AccountStatusGateScreen(
            status = status,
            registration = activeReg,
            schoolName = schoolName,
            isBusy = session.isBusy,
            onRefreshStatus = { session.viewModel.refreshWorkspaceAccess() },
            onReRegister = if (targetOwnerId.isNotBlank()) {
                { nav.reRegisterOverride = true }
            } else null,
            onSignOut = session.performSignOut,
            currentZoomLabel = activeZoomLabel,
            onOpenZoomDialog = { nav.showFontSizeDialog = true }
        )
    }
}

@Composable
internal fun SchoolDialogsHost(
    session: SchoolWorkspaceSession,
    nav: SchoolUiNavState
) {
    if (nav.showSignOutDialog) {
        SignOutConfirmationDialog(
            displayName = session.sessionDisplayName,
            roleLabel = session.effectiveRole.hindiLabel,
            onDismiss = { nav.showSignOutDialog = false },
            onConfirmSignOut = {
                nav.showSignOutDialog = false
                session.performSignOut()
            },
            onConfirmSignOutWithCache = { clearLocalCache ->
                nav.showSignOutDialog = false
                session.scope.launch {
                    com.example.data.firestore.FirestoreCachedQueryStore.clearMemoryCache()
                    val cacheRepo = com.example.data.repository.OfflineSchoolCacheRepository(session.context)
                    runCatching { cacheRepo.recordSignOut() }
                    if (clearLocalCache) {
                        runCatching { cacheRepo.clearAllLocalCaches(session.context) }
                    }
                    signOutUser(
                        credentialManager = session.credentialManager,
                        scope = session.scope,
                        onSignOutComplete = session.onSignedOut
                    )
                }
            }
        )
    }

    if (nav.showCredentialSwitchDialog) {
        UserCredentialLoginDialog(
            isBusy = session.isBusy,
            onDismiss = { nav.showCredentialSwitchDialog = false },
            onVerifyCredentials = { identifier, password, onResult ->
                session.viewModel.verifyAndSwitchRegisteredSession(identifier, password, onResult)
            }
        )
    }

    nav.whatsAppGroupDialogState?.let { dialogState ->
        ClassWhatsAppGroupDialog(
            initialClass = dialogState.initialClass,
            initialSection = dialogState.initialSection,
            existingGroups = session.settings.classWhatsAppGroups,
            canEditGroups = session.permissions.actingAsPrincipal || session.permissions.canSendWhatsApp,
            defaultActivityMessage = dialogState.defaultMessage,
            onDismiss = { nav.whatsAppGroupDialogState = null },
            onSaveGroupLink = { classKey, groupUrl ->
                session.viewModel.saveClassWhatsAppGroup(classKey, groupUrl)
            },
            onOpenGroupLink = { link ->
                CommunicationAndLocationHelper.openWhatsAppGroupLink(session.context, link)
                    .onFailure { session.viewModel.showMessage(it.localizedMessage ?: "मान्य WhatsApp ग्रुप लिंक दर्ज करें।") }
            },
            onShareActivityToWhatsApp = { text ->
                CommunicationAndLocationHelper.shareTextToWhatsAppGroup(session.context, text)
                    .onFailure { session.viewModel.showMessage(it.localizedMessage ?: "WhatsApp शेयर विफल।") }
            }
        )
    }

    if (nav.showFontSizeDialog) {
        FontSizeQuickDialog(
            currentOption = session.fontSizeOption,
            onSelectOption = session.onSelectFontSize,
            onDismiss = { nav.showFontSizeDialog = false }
        )
    }

    if (nav.showThemeDialog) {
        com.example.ui.components.ThemeSwitcherDialog(
            currentTheme = session.themeOption,
            schoolDefaultTheme = session.schoolDefaultTheme,
            onSelectTheme = { chosen ->
                session.onSelectTheme(chosen)
            },
            onDismiss = { nav.showThemeDialog = false },
            isSuperAdmin = session.isVerifiedSuperAdminOwner,
            onSetSchoolDefaultTheme = if (session.isVerifiedSuperAdminOwner) {
                { chosen ->
                    session.onSetSchoolDefaultTheme(chosen, session.settings.superAdminNotificationsEnabled)
                }
            } else null
        )
    }

    if (nav.showProfilePhotoDialog) {
        com.example.ui.components.ProfilePhotoEditorDialog(
            personName = session.sessionDisplayName,
            personSubtitle = "${session.effectiveRole.hindiLabel} (${session.effectiveRole.englishLabel})",
            existingPhotoBase64 = session.currentUserPhotoBase64,
            isSaving = session.isBusy,
            onSavePhoto = { photoBase64, thumbBase64 ->
                session.viewModel.saveOwnProfilePhoto(
                    photoBase64 = photoBase64,
                    thumbnailBase64 = thumbBase64
                ) { ok ->
                    if (ok) {
                        val cleanEmail = session.sessionEmail.trim().lowercase()
                        val matchingStaff = session.staffDirectoryRecords.firstOrNull { rec ->
                            (cleanEmail.isNotBlank() && rec.email.trim().lowercase() == cleanEmail) ||
                                rec.id.equals(session.currentUserId, ignoreCase = true)
                        }
                        if (matchingStaff != null) {
                            session.staffManagementViewModel.updateStaffPhoto(
                                staff = matchingStaff,
                                photoBase64 = photoBase64,
                                thumbnailBase64 = thumbBase64,
                                actorName = session.sessionDisplayName
                            )
                        }
                        nav.showProfilePhotoDialog = false
                    }
                }
            },
            onRemovePhoto = if (session.currentUserPhotoBase64.isNotBlank()) {
                {
                    session.viewModel.saveOwnProfilePhoto("", "") { ok ->
                        if (ok) {
                            val cleanEmail = session.sessionEmail.trim().lowercase()
                            val matchingStaff = session.staffDirectoryRecords.firstOrNull { rec ->
                                (cleanEmail.isNotBlank() && rec.email.trim().lowercase() == cleanEmail) ||
                                    rec.id.equals(session.currentUserId, ignoreCase = true)
                            }
                            if (matchingStaff != null) {
                                session.staffManagementViewModel.updateStaffPhoto(
                                    staff = matchingStaff,
                                    photoBase64 = "",
                                    thumbnailBase64 = "",
                                    actorName = session.sessionDisplayName
                                )
                            }
                            nav.showProfilePhotoDialog = false
                        }
                    }
                }
            } else null,
            onDismiss = { nav.showProfilePhotoDialog = false }
        )
    }

    if (nav.showAppReleaseManagerDialog && session.isActualPrincipal) {
        AdminAppReleaseManagerDialog(
            currentPublishedRelease = session.latestAppRelease,
            isBusy = session.isBusy,
            onPublish = { code, name, minCode, title, notes, url, force ->
                session.viewModel.publishAppRelease(
                    latestVersionCode = code,
                    latestVersionName = name,
                    minSupportedVersionCode = minCode,
                    releaseTitle = title,
                    releaseNotes = notes,
                    updateUrl = url,
                    forceUpdate = force
                ) { ok ->
                    if (ok) nav.showAppReleaseManagerDialog = false
                }
            },
            onDismiss = { nav.showAppReleaseManagerDialog = false }
        )
    }

    val activeMandatoryRelease = session.latestAppRelease?.takeIf {
        it.isForceUpdateRequired(BuildConfig.VERSION_CODE) && !session.isActualPrincipal
    }
    if (activeMandatoryRelease != null) {
        MandatoryAppUpdateDialog(
            release = activeMandatoryRelease,
            installedVersionName = BuildConfig.VERSION_NAME,
            onOneTapUpdate = {
                AppUpdateLauncher.openOneTapUpdate(session.context, activeMandatoryRelease)
                    .onFailure { err ->
                        session.viewModel.showMessage(err.localizedMessage ?: "अपडेट पेज नहीं खुल सका।")
                    }
            }
        )
    }

    nav.incomingEmergencyAlert?.let { alert ->
        AlertDialog(
            onDismissRequest = { nav.incomingEmergencyAlert = null },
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
                    Text(text = alert.message, style = MaterialTheme.typography.bodyMedium)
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
                        nav.incomingEmergencyAlert = null
                        nav.subScreen = SubScreen.SchoolAnnouncements
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("emergency_popup_view_all_button")
                ) {
                    Text("सूचना केंद्र खोलें")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { nav.incomingEmergencyAlert = null },
                    modifier = Modifier.testTag("emergency_popup_acknowledge_button")
                ) {
                    Text("समझ लिया")
                }
            }
        )
    }

    nav.attendancePrintDialogRequest?.let { req ->
        AttendancePrintExportDialog(
            schoolName = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            initialDateIso = req.dateIso,
            initialClass = req.className,
            initialSection = req.section,
            initialScope = req.scope,
            students = session.scopedStudents,
            attendanceRecords = session.scopedAttendanceRecords,
            onDismiss = { nav.attendancePrintDialogRequest = null },
            onExecuteAction = { report, action ->
                session.onExecutePrintableAttendanceAction(report, action)
            }
        )
    }

    nav.monthlyPdfDialogRequest?.let { req ->
        MonthlyAttendancePdfExportDialog(
            schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            academicSession = session.settings.academicSession.ifBlank { "2026-27" },
            generatedByName = session.sessionDisplayName,
            initialYear = req.year,
            initialMonthZeroBased = req.monthZeroBased,
            initialClass = req.className,
            initialSection = req.section,
            students = session.scopedStudents,
            attendanceRecords = session.scopedAttendanceRecords,
            onDismiss = { nav.monthlyPdfDialogRequest = null },
            onExportMonthlyPdf = { reportData, action ->
                session.onExecuteMonthlyPdfAction(reportData, action)
            }
        )
    }

    if (nav.showAppPresentationDialog && session.isVerifiedSuperAdminOwner) {
        val deckContext = remember(
            session.settings,
            session.students.size,
            session.combinedStaffDirectory.size,
            session.accessibleBusRoutes.size,
            session.roleScopedAnnouncements.size,
            session.timetableEntries.size
        ) {
            PresentationDeckContext(
                schoolNameHi = session.settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                academicSession = session.settings.academicSession.ifBlank { "2026-27" },
                totalStudents = session.students.size,
                totalClasses = session.settings.effectiveClasses.size,
                totalTeachers = session.combinedStaffDirectory.size.coerceAtLeast(session.approvalSummary.approvedActive),
                totalBusRoutes = session.accessibleBusRoutes.size,
                activeNoticesCount = session.roleScopedAnnouncements.count { it.active },
                timetableSlotsCount = session.timetableEntries.size
            )
        }
        AppPresentationDialog(
            deckContext = deckContext,
            onDismiss = { nav.showAppPresentationDialog = false },
            onExportAction = { action, selectedLanguage ->
                val exportContext = deckContext.copy(language = selectedLanguage)
                when (action) {
                    PresentationExportAction.DOWNLOAD_PPTX -> {
                        AppPresentationPptxGenerator.generatePptxFile(session.context, exportContext)
                            .onSuccess { artifact ->
                                nav.showAppPresentationDialog = false
                                session.onSaveArtifactPptx(artifact)
                            }
                            .onFailure { err ->
                                session.viewModel.showMessage("PPTX बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                            }
                    }
                    PresentationExportAction.SHARE_PPTX -> {
                        AppPresentationPptxGenerator.generatePptxFile(session.context, exportContext)
                            .onSuccess { artifact ->
                                nav.showAppPresentationDialog = false
                                ExportManager.shareExportedFile(session.context, artifact)
                                session.viewModel.showMessage("PowerPoint (.pptx) प्रस्तुति तैयार है: ${artifact.displayName}")
                            }
                            .onFailure { err ->
                                session.viewModel.showMessage("PPTX शेयर करने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                            }
                    }
                    PresentationExportAction.PREVIEW_PDF -> {
                        AppPresentationPptxGenerator.generateSlideDeckPdf(session.context, exportContext)
                            .onSuccess { artifact ->
                                nav.showAppPresentationDialog = false
                                ExportManager.openPdfPreview(session.context, artifact)
                                session.viewModel.showMessage("PDF स्लाइड डेक खुल रहा है: ${artifact.displayName}")
                            }
                            .onFailure { err ->
                                session.viewModel.showMessage("PDF स्लाइड बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                            }
                    }
                    PresentationExportAction.DOWNLOAD_PDF -> {
                        AppPresentationPptxGenerator.generateSlideDeckPdf(session.context, exportContext)
                            .onSuccess { artifact ->
                                nav.showAppPresentationDialog = false
                                session.onSaveArtifactPdf(artifact)
                            }
                            .onFailure { err ->
                                session.viewModel.showMessage("PDF स्लाइड सेव करने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                            }
                    }
                }
            }
        )
    } else if (nav.showAppPresentationDialog && !session.isVerifiedSuperAdminOwner) {
        nav.showAppPresentationDialog = false
    }
}
