package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.AccountStatus
import com.example.data.model.AppNotification
import com.example.data.model.AppNotificationType
import com.example.data.model.ApprovalCredentialsDispatch
import com.example.data.model.AuditLog
import com.example.data.model.DEFAULT_SCHOOL_ID
import com.example.data.model.StaffRole
import com.example.data.model.TeacherApprovalAssignment
import com.example.data.model.TeacherApprovalSummary
import com.example.data.model.TeacherRegistration
import com.example.data.repository.TeacherApprovalRepository
import com.example.util.ApprovalNotificationReconciler
import com.example.util.RegistrationsSnapshotState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel powering:
 * - Teacher Self-Registration (`submitSelfRegistration`)
 * - Principal / Admin Teacher Approval Panel (Pending / Approved / Rejected tabs + assignments)
 * - Persistent database-backed Notifications & Unread Badge Counter
 * - Audit Trail Logs & Admin Notification Email Settings
 * - Teacher Change Password flow
 */
class TeacherApprovalViewModel(
    private val repository: TeacherApprovalRepository,
    val currentUserUid: String
) : ViewModel() {

    private val _centralOwnerId = MutableStateFlow("")
    private val _isAdminOrPrincipal = MutableStateFlow(false)
    private val _pendingQueryRetryTrigger = MutableStateFlow(0)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _locallyReadNotificationIds = MutableStateFlow(
        repository.loadLocallyReadNotificationIds(currentUserUid)
    )
    private val _locallyDismissedNotificationIds = MutableStateFlow(
        repository.loadLocallyDismissedNotificationIds(currentUserUid)
    )

    /** Ephemeral in-memory credentials payload shown right after approval to send email. */
    private val _pendingCredentialsDispatch = MutableStateFlow<ApprovalCredentialsDispatch?>(null)
    val pendingCredentialsDispatch: StateFlow<ApprovalCredentialsDispatch?> =
        _pendingCredentialsDispatch.asStateFlow()

    fun clearPendingCredentialsDispatch() {
        _pendingCredentialsDispatch.value = null
    }

    fun bindSession(centralOwnerId: String?, isAdminOrPrincipal: Boolean) {
        _centralOwnerId.value = centralOwnerId?.trim().orEmpty()
        _isAdminOrPrincipal.value = isAdminOrPrincipal
    }

    fun retryPendingQuery() {
        _pendingQueryRetryTrigger.value += 1
    }

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    // Live own registration (even while pending / rejected so status updates in real time!)
    val ownRegistration: StateFlow<TeacherRegistration?> =
        repository.observeOwnRegistration(currentUserUid)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    // Live all registrations with server-confirmation metadata for Principal/Admin approval panel
    @OptIn(ExperimentalCoroutinesApi::class)
    private val registrationsSnapshotState: StateFlow<RegistrationsSnapshotState> =
        combine(_centralOwnerId, _isAdminOrPrincipal) { owner, isAdmin ->
            if (isAdmin && owner.isNotBlank()) owner else ""
        }.flatMapLatest { owner ->
            if (owner.isBlank()) flowOf(RegistrationsSnapshotState())
            else repository.observeAllRegistrationsState(owner)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RegistrationsSnapshotState())

    val allRegistrations: StateFlow<List<TeacherRegistration>> =
        registrationsSnapshotState
            .map { it.registrations }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /**
     * Authoritative real-time state from Firestore query:
     * `teacher_registrations` where `ownerId == centralOwnerId` AND `accountStatus == 'PENDING_APPROVAL'`.
     * Properly unwraps CancellationException causes so real Firestore errors surface as UiState.Error
     * while pure coroutine cancellations are re-thrown.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val pendingRegistrationsState: StateFlow<UiState<List<TeacherRegistration>>> =
        combine(_centralOwnerId, _isAdminOrPrincipal, _pendingQueryRetryTrigger) { owner, isAdmin, _ ->
            if (isAdmin && owner.isNotBlank()) owner else ""
        }.flatMapLatest { owner ->
            if (owner.isBlank()) {
                flowOf<UiState<List<TeacherRegistration>>>(UiState.Success(emptyList()))
            } else {
                repository.observePendingApprovalRegistrations(owner)
                    .map<List<TeacherRegistration>, UiState<List<TeacherRegistration>>> { list ->
                        UiState.Success(list)
                    }
                    .onStart { emit(UiState.Loading) }
                    .catch { e ->
                        val realCause = if (e is CancellationException) e.cause else e
                        if (e is CancellationException && realCause == null) {
                            throw e
                        }
                        val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            realCause,
                            "लंबित शिक्षक पंजीयन लोड करने में त्रुटि हुई।",
                            isWriteOperation = false
                        )
                        if (safeMsg == null) {
                            emit(UiState.Success(emptyList()))
                        } else {
                            emit(UiState.Error(safeMsg))
                        }
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val pendingRegistrations: StateFlow<List<TeacherRegistration>> =
        combine(pendingRegistrationsState, allRegistrations) { pendingState, allList ->
            val fromAll = allList.filter { it.statusEnum == AccountStatus.PENDING_APPROVAL }
            val fromPendingQuery = (pendingState as? UiState.Success)?.data.orEmpty()
            (fromPendingQuery + fromAll)
                .distinctBy { it.resolvedUid.ifBlank { it.id } }
                .sortedByDescending { it.registeredAtMillis }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val approvalSummary: StateFlow<TeacherApprovalSummary> =
        combine(allRegistrations, pendingRegistrations) { allList, livePending ->
            val base = TeacherApprovalSummary.from(allList)
            if (livePending.size != base.pendingApproval) {
                base.copy(
                    pendingApproval = livePending.size,
                    totalTeachers = maxOf(base.totalTeachers, livePending.size + base.approvedActive + base.rejected + base.inactive)
                )
            } else {
                base
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TeacherApprovalSummary())

    val approvedRegistrations: StateFlow<List<TeacherRegistration>> =
        allRegistrations
            .map { list ->
                list.filter {
                    it.statusEnum == AccountStatus.APPROVED || it.statusEnum == AccountStatus.INACTIVE
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val rejectedRegistrations: StateFlow<List<TeacherRegistration>> =
        allRegistrations
            .map { list -> list.filter { it.statusEnum == AccountStatus.REJECTED } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Persistent Principal/Admin notifications (new teacher registrations)
    @OptIn(ExperimentalCoroutinesApi::class)
    val adminNotifications: StateFlow<List<AppNotification>> =
        combine(_centralOwnerId, _isAdminOrPrincipal) { owner, isAdmin ->
            if (isAdmin && owner.isNotBlank()) owner else ""
        }.flatMapLatest { owner ->
            if (owner.isBlank()) flowOf(emptyList())
            else repository.observeAdminNotifications(owner)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Persistent User-specific notifications (teacher approved / rejected)
    val userNotifications: StateFlow<List<AppNotification>> =
        repository.observeUserNotifications(currentUserUid)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Persistent School Staff Broadcast notifications (e.g., Bus Arrival / Departure locked alerts)
    @OptIn(ExperimentalCoroutinesApi::class)
    val staffBroadcastNotifications: StateFlow<List<AppNotification>> =
        _centralOwnerId.flatMapLatest { owner ->
            if (owner.isBlank()) flowOf(emptyList())
            else repository.observeStaffBroadcastNotifications(owner)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val purgedOrphanNotificationIds = mutableSetOf<String>()
    private val syncedStaleNotificationKeys = mutableSetOf<String>()

    // Unified notifications relevant to the signed-in user, reconciled against live teacher_registrations
    // and filtered against dismissed/deleted notification IDs so deleted items vanish immediately and never get stuck.
    private val rawRelevantNotifications: StateFlow<List<AppNotification>> =
        combine(
            adminNotifications,
            userNotifications,
            staffBroadcastNotifications,
            _isAdminOrPrincipal,
            registrationsSnapshotState
        ) { adminList, userList, staffList, isAdmin, regSnapshot ->
            val nowMillis = System.currentTimeMillis()
            val combined = if (isAdmin) {
                (adminList + userList + staffList).distinctBy { it.id }
            } else {
                (userList + staffList).distinctBy { it.id }
            }
                .distinctBy { "${it.type}|${it.title}|${it.createdAtMillis}" }
                .filter { !it.isExpiredAt(nowMillis) && !it.isDismissedBy(currentUserUid) }
                .sortedByDescending { it.createdAtMillis }
            if (!isAdmin) {
                combined
            } else {
                val reconciled = ApprovalNotificationReconciler.reconcile(combined, regSnapshot)
                if (reconciled.orphanedNotificationIds.isNotEmpty() || reconciled.staleStatusUpdates.isNotEmpty()) {
                    purgeOrSyncReconciledNotifications(
                        orphanedIds = reconciled.orphanedNotificationIds,
                        staleUpdates = reconciled.staleStatusUpdates
                    )
                }
                reconciled.activeNotifications
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val allRelevantNotifications: StateFlow<List<AppNotification>> =
        combine(
            rawRelevantNotifications,
            _locallyDismissedNotificationIds,
            _locallyReadNotificationIds
        ) { list, dismissedIds, readIds ->
            list.filter { it.id.isBlank() || it.id !in dismissedIds }
                .map { notif ->
                    if (notif.id.isNotBlank() && notif.id in readIds && !notif.isReadBy(currentUserUid)) {
                        notif.copy(
                            readByUids = (notif.readByUids + currentUserUid).distinct(),
                            readFlag = if (notif.targetAudience == "USER") true else notif.readFlag
                        )
                    } else {
                        notif
                    }
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val unreadNotificationCount: StateFlow<Int> =
        allRelevantNotifications
            .map { list -> list.count { !it.isReadBy(currentUserUid) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    private fun purgeOrSyncReconciledNotifications(
        orphanedIds: List<String>,
        staleUpdates: List<Pair<String, AccountStatus>>
    ) {
        val toDelete = orphanedIds.filter { it.isNotBlank() && purgedOrphanNotificationIds.add(it) }
        val toSync = staleUpdates.filter { (id, status) ->
            id.isNotBlank() && syncedStaleNotificationKeys.add("$id|${status.name}")
        }
        if (toDelete.isEmpty() && toSync.isEmpty()) return

        viewModelScope.launch {
            for (notifId in toDelete) {
                repository.deleteNotification(notifId).onFailure {
                    purgedOrphanNotificationIds.remove(notifId)
                }
            }
            for ((notifId, liveStatus) in toSync) {
                repository.syncNotificationStatusById(
                    notificationId = notifId,
                    newStatus = liveStatus,
                    markReadByUid = if (liveStatus != AccountStatus.PENDING_APPROVAL) currentUserUid else null
                ).onFailure {
                    syncedStaleNotificationKeys.remove("$notifId|${liveStatus.name}")
                }
            }
        }
    }

    // Immutable Audit Logs for Principal/Admin
    @OptIn(ExperimentalCoroutinesApi::class)
    val auditLogs: StateFlow<List<AuditLog>> =
        combine(_centralOwnerId, _isAdminOrPrincipal) { owner, isAdmin ->
            if (isAdmin && owner.isNotBlank()) owner else ""
        }.flatMapLatest { owner ->
            if (owner.isBlank()) flowOf(emptyList())
            else repository.observeAuditLogs(owner)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // =========================================================================
    // ACTIONS
    // =========================================================================

    fun submitSelfRegistration(
        centralOwnerId: String,
        schoolId: String = DEFAULT_SCHOOL_ID,
        fullName: String,
        email: String,
        mobileNumber: String,
        password: String,
        designation: String,
        employeeId: String,
        requestedRole: StaffRole = StaffRole.TEACHER,
        requestedSubject: String,
        requestedClass: String,
        requestedSection: String,
        requestedClasses: List<String> = emptyList(),
        requestedSections: List<String> = emptyList(),
        requestedSubjects: List<String> = emptyList(),
        requestedAcademicSession: String = "2026-27",
        requestedIsClassTeacher: Boolean = false,
        requestedClassTeacherClass: String = "",
        requestedClassTeacherSection: String = "",
        onSubmitted: () -> Unit = {},
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            _statusMessage.value = null
            try {
                repository.submitTeacherSelfRegistration(
                    centralOwnerId = centralOwnerId,
                    schoolId = schoolId,
                    fullName = fullName,
                    email = email,
                    mobileNumber = mobileNumber,
                    password = password,
                    designation = designation,
                    employeeId = employeeId,
                    requestedRole = requestedRole,
                    requestedSubject = requestedSubject,
                    requestedClass = requestedClass,
                    requestedSection = requestedSection,
                    requestedClasses = requestedClasses,
                    requestedSections = requestedSections,
                    requestedSubjects = requestedSubjects,
                    requestedAcademicSession = requestedAcademicSession,
                    requestedIsClassTeacher = requestedIsClassTeacher,
                    requestedClassTeacherClass = requestedClassTeacherClass,
                    requestedClassTeacherSection = requestedClassTeacherSection
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "पंजीयन सफलतापूर्वक सबमिट हो गया। प्राचार्य/एडमिन अनुमोदन की प्रतीक्षा है।"
                    )
                    onResult(true, null)
                    onSubmitted()
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "पंजीयन सबमिट करने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "पंजीयन सबमिट करने में त्रुटि हुई।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                        onResult(true, null)
                        onSubmitted()
                    } else {
                        _errorMessage.value = msg
                        onResult(false, msg)
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun approveRegistration(
        registration: TeacherRegistration,
        assignment: TeacherApprovalAssignment,
        approverName: String,
        approverRole: StaffRole,
        onDone: (ApprovalCredentialsDispatch) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.approveTeacherRegistration(
                    registration = registration,
                    assignment = assignment,
                    approverName = approverName,
                    approverRole = approverRole
                ).onSuccess { dispatch ->
                    val onlineMsg = if (dispatch.isNewlyIssuedCredentials) {
                        "शिक्षक '${registration.fullName}' स्वीकृत (User ID: ${dispatch.userId}) — ईमेल विवरण तैयार है।"
                    } else {
                        "शिक्षक '${registration.fullName}' की मैपिंग सहेजी गई (${assignment.role.englishLabel})।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    if (dispatch.isNewlyIssuedCredentials) {
                        _pendingCredentialsDispatch.value = dispatch
                    }
                    onDone(dispatch)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "स्वीकृति में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "स्वीकृति में त्रुटि हुई।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun rejectRegistration(
        registration: TeacherRegistration,
        reason: String,
        reviewerName: String,
        reviewerRole: StaffRole,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.rejectTeacherRegistration(
                    registration = registration,
                    reason = reason,
                    reviewerName = reviewerName,
                    reviewerRole = reviewerRole
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "पंजीयन '${registration.fullName}' अस्वीकृत किया गया।"
                    )
                    onDone()
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अस्वीकृति में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "अस्वीकृति में त्रुटि हुई।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                        onDone()
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun toggleTeacherActive(
        registration: TeacherRegistration,
        active: Boolean,
        actorName: String,
        actorRole: StaffRole
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.setTeacherActiveState(
                    registration = registration,
                    active = active,
                    actorName = actorName,
                    actorRole = actorRole
                ).onSuccess {
                    val onlineMsg = if (active) {
                        "खाता '${registration.fullName}' स्वीकृत व सक्रिय (Approved) कर दिया गया।"
                    } else {
                        "खाता '${registration.fullName}' निष्क्रिय (Deactivated) कर दिया गया।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "खाता स्थिति अपडेट करने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "खाता स्थिति अपडेट करने में त्रुटि हुई।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun toggleTeacherAttendancePermission(
        registration: TeacherRegistration,
        canMarkAttendance: Boolean,
        actorName: String,
        actorRole: StaffRole
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.toggleTeacherAttendancePermission(
                    registration = registration,
                    canMarkAttendance = canMarkAttendance,
                    actorName = actorName,
                    actorRole = actorRole
                ).onSuccess {
                    val onlineMsg = if (canMarkAttendance) {
                        "'${registration.fullName}' को उपस्थिति दर्ज करने की अनुमति दे दी गई।"
                    } else {
                        "'${registration.fullName}' की उपस्थिति अनुमति हटा दी गई।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "उपस्थिति अनुमति अपडेट करने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "उपस्थिति अनुमति अपडेट करने में त्रुटि हुई।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteRegistration(
        registration: TeacherRegistration,
        actorName: String,
        actorRole: StaffRole,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.deleteTeacherRegistration(
                    registration = registration,
                    actorName = actorName,
                    actorRole = actorRole
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "पंजीयन '${registration.fullName}' हटाया गया।"
                    )
                    onDone()
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "पंजीयन हटाने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "पंजीयन हटाने में त्रुटि हुई।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                        onDone()
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun markNotificationRead(notification: AppNotification) {
        val cleanId = notification.id.trim()
        if (cleanId.isNotBlank()) {
            val nextRead = _locallyReadNotificationIds.value + cleanId
            _locallyReadNotificationIds.value = nextRead
            repository.persistLocallyReadNotificationIds(currentUserUid, nextRead)
        }
        viewModelScope.launch {
            repository.markNotificationRead(notification, currentUserUid)
        }
    }

    fun markAllNotificationsRead() {
        val allCurrent = allRelevantNotifications.value
        val allIds = allCurrent.mapNotNull { it.id.trim().takeIf { id -> id.isNotBlank() } }.toSet()
        if (allIds.isNotEmpty()) {
            val nextRead = _locallyReadNotificationIds.value + allIds
            _locallyReadNotificationIds.value = nextRead
            repository.persistLocallyReadNotificationIds(currentUserUid, nextRead)
        }
        viewModelScope.launch {
            val unread = allCurrent.filter { !it.isReadBy(currentUserUid) }
            unread.forEach { repository.markNotificationRead(it, currentUserUid) }
        }
    }

    fun deleteNotification(notification: AppNotification) {
        val cleanId = notification.id.trim()
        if (cleanId.isBlank()) return
        // Optimistically remove & persist locally first so deleted notifications NEVER get stuck!
        val nextDismissed = _locallyDismissedNotificationIds.value + cleanId
        val nextRead = _locallyReadNotificationIds.value + cleanId
        _locallyDismissedNotificationIds.value = nextDismissed
        _locallyReadNotificationIds.value = nextRead
        repository.persistLocallyDismissedNotificationIds(currentUserUid, nextDismissed)
        repository.persistLocallyReadNotificationIds(currentUserUid, nextRead)
        _statusMessage.value = "नोटिफिकेशन हटाया गया। (Notification deleted.)"

        viewModelScope.launch {
            val canHardDelete = _isAdminOrPrincipal.value || notification.targetUid == currentUserUid
            if (canHardDelete) {
                val res = repository.deleteNotification(cleanId)
                if (res.isFailure) {
                    // Fallback to per-user dismissal in Firestore if delete rule/offline defers hard delete
                    repository.dismissNotificationForUser(notification, currentUserUid)
                }
            } else {
                repository.dismissNotificationForUser(notification, currentUserUid)
            }
        }
    }

    fun sendCustomAdminNotification(
        ownerId: String,
        targetAudience: String,
        targetUid: String,
        type: AppNotificationType = AppNotificationType.GENERAL_NOTICE,
        title: String,
        message: String,
        actorName: String,
        isInfinite: Boolean = true,
        expiresAtMillis: Long = 0L,
        expiryLabel: String = "स्थायी (Infinite)",
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.sendCustomAdminNotification(
                    ownerId = ownerId,
                    targetAudience = targetAudience,
                    targetUid = targetUid,
                    type = type,
                    title = title,
                    message = message,
                    actorName = actorName,
                    isInfinite = isInfinite,
                    expiresAtMillis = expiresAtMillis,
                    expiryLabel = expiryLabel
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "सूचना सफलतापूर्वक भेजी गई ($expiryLabel)।"
                    )
                    onDone(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "सूचना भेजने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "सूचना भेजने में त्रुटि हुई।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                        onDone(true)
                    } else {
                        _errorMessage.value = msg
                        onDone(false)
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateAdminNotificationEmails(
        ownerId: String,
        rawEmailsText: String,
        actorName: String,
        actorRole: StaffRole
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                val emails = rawEmailsText
                    .split(",", ";", "\n", " ")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                repository.updateAdminNotificationEmails(
                    ownerId = ownerId,
                    emails = emails,
                    actorName = actorName,
                    actorRole = actorRole
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "सूचना प्राप्तकर्ता ईमेल सूची सहेजी गई (${emails.size} ईमेल)।"
                    )
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "ईमेल सेटिंग सहेजने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "ईमेल सेटिंग सहेजने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun changeOwnPassword(
        currentPassword: String,
        newPassword: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.changeOwnTeacherPassword(
                    currentPassword = currentPassword,
                    newPassword = newPassword
                ).onSuccess {
                    _statusMessage.value = "पासवर्ड सफलतापूर्वक बदल दिया गया! (Password updated successfully.)"
                    onDone()
                }.onFailure { err ->
                    _errorMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "पासवर्ड बदलने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "पासवर्ड बदलने में त्रुटि हुई।"
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L
    }
}
