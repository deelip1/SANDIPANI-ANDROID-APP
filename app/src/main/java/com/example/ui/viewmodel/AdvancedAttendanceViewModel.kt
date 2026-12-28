package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AttendanceModificationAudit
import com.example.data.model.AttendanceRecord
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.ClassTeacherBusConfirmation
import com.example.data.model.NotificationDeliveryLog
import com.example.data.model.NotificationDeliveryStatus
import com.example.data.model.NotificationTemplateConfig
import com.example.data.model.SchoolWing
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TransportAttendanceRecord
import com.example.data.model.WingAccessLevel
import com.example.data.model.WingAccessStatus
import com.example.data.model.WingModuleKey
import com.example.data.model.WingModulePermissionSet
import com.example.data.model.WingReportScope
import com.example.data.repository.AdvancedAttendanceRepository
import com.example.data.repository.BusAttendanceSubmitSummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AdvancedAttendanceViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = AdvancedAttendanceRepository(application.applicationContext)

    private val _ownerId = MutableStateFlow("")
    private val _currentUid = MutableStateFlow("")
    private val _isAdminOrPrincipal = MutableStateFlow(false)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val allTeacherGrants: StateFlow<List<TeacherPermissionGrant>> =
        combine(_ownerId, _isAdminOrPrincipal) { owner, isAdmin -> owner to isAdmin }
            .flatMapLatest { (owner, isAdmin) ->
                if (owner.isBlank() || !isAdmin) flowOf(emptyList())
                else repo.observeAllTeacherPermissionGrants(owner)
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val ownPermissionGrant: StateFlow<TeacherPermissionGrant?> =
        combine(_ownerId, _currentUid) { owner, uid -> owner to uid }
            .flatMapLatest { (owner, uid) ->
                if (owner.isBlank() || uid.isBlank()) flowOf(null)
                else repo.observeOwnTeacherPermissionGrant(owner, uid)
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, null)

    val classTeacherConfirmations: StateFlow<List<ClassTeacherBusConfirmation>> =
        _ownerId.flatMapLatest { owner ->
            if (owner.isBlank()) flowOf(emptyList())
            else repo.observeClassTeacherConfirmations(owner)
        }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val modificationLogs: StateFlow<List<AttendanceModificationAudit>> =
        _ownerId.flatMapLatest { owner ->
            if (owner.isBlank()) flowOf(emptyList())
            else repo.observeAttendanceModificationLogs(owner)
        }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val deliveryLogs: StateFlow<List<NotificationDeliveryLog>> =
        combine(_ownerId, _isAdminOrPrincipal) { owner, isAdmin -> owner to isAdmin }
            .flatMapLatest { (owner, isAdmin) ->
                if (owner.isBlank() || !isAdmin) flowOf(emptyList())
                else repo.observeNotificationDeliveryLogs(owner)
            }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val templateConfig: StateFlow<NotificationTemplateConfig> =
        _ownerId.flatMapLatest { owner ->
            if (owner.isBlank()) flowOf(NotificationTemplateConfig())
            else repo.observeNotificationTemplateConfig(owner)
        }.stateIn(viewModelScope, SharingStarted.Lazily, NotificationTemplateConfig())

    fun bindSession(ownerId: String, currentUid: String, isAdminOrPrincipal: Boolean) {
        if (_ownerId.value != ownerId) _ownerId.value = ownerId
        if (_currentUid.value != currentUid) _currentUid.value = currentUid
        if (_isAdminOrPrincipal.value != isAdminOrPrincipal) _isAdminOrPrincipal.value = isAdminOrPrincipal
    }

    fun clearMessages() {
        _statusBanner.value = null
        _errorMessage.value = null
    }

    fun saveTeacherPermissionGrant(
        grant: TeacherPermissionGrant,
        actorName: String,
        actorRole: StaffRole,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repo.saveTeacherPermissionGrant(grant, actorName, actorRole)
                res.onSuccess {
                    _statusBanner.value = com.example.data.firestore.FirestoreCacheConfigurator.writeFeedback(
                        "${grant.teacherName} की अनुमतियाँ सफलतापूर्वक सेव की गईं।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    _errorMessage.value = com.example.data.firestore.FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "अनुमतियाँ सेव करने में त्रुटि हुई।",
                        isWriteOperation = true
                    )
                    onComplete(false)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveWingInchargeAssignment(
        ownerId: String,
        targetUid: String,
        targetUserId: String,
        targetName: String,
        targetEmail: String,
        accessLevel: WingAccessLevel,
        accessStatus: WingAccessStatus,
        assignedWings: List<SchoolWing>,
        allowedClassSections: List<String>,
        modulePermissions: Map<WingModuleKey, WingModulePermissionSet>,
        reportScopes: Set<WingReportScope>,
        crossWingReportWings: List<SchoolWing>,
        crossWingReportModules: Set<WingModuleKey>,
        startDateIso: String,
        expiryDateIso: String,
        reason: String,
        actorName: String,
        actorRole: StaffRole,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repo.saveWingInchargeAssignment(
                    ownerId = ownerId,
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
                    actorName = actorName,
                    actorRole = actorRole
                )
                res.onSuccess {
                    _statusBanner.value = com.example.data.firestore.FirestoreCacheConfigurator.writeFeedback(
                        "$targetName की विंग प्रभारी अनुमतियाँ (${accessLevel.hindiLabel}) लाइव अपडेट हो गईं।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    _errorMessage.value = com.example.data.firestore.FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "विंग प्रभारी अनुमतियाँ सेव करने में त्रुटि हुई।",
                        isWriteOperation = true
                    )
                    onComplete(false)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateWingInchargeStatus(
        existingGrant: TeacherPermissionGrant,
        newStatus: WingAccessStatus,
        newLevel: WingAccessLevel = existingGrant.wingLevelEnum,
        reason: String,
        actorName: String,
        actorRole: StaffRole,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repo.updateWingInchargeStatus(
                    existingGrant = existingGrant,
                    newStatus = newStatus,
                    newLevel = newLevel,
                    reason = reason,
                    actorName = actorName,
                    actorRole = actorRole
                )
                res.onSuccess {
                    _statusBanner.value = com.example.data.firestore.FirestoreCacheConfigurator.writeFeedback(
                        "${existingGrant.teacherName} की स्थिति अपडेट हुई: ${newStatus.hindiLabel} (${newLevel.hindiLabel})"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    _errorMessage.value = com.example.data.firestore.FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "स्थिति अपडेट विफल रही।",
                        isWriteOperation = true
                    )
                    onComplete(false)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun submitAndLockClassAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, String>,
        markedByRole: StaffRole,
        markedByName: String,
        lockImmediately: Boolean,
        holidayDatesIso: Set<String> = emptySet(),
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            com.example.util.SchoolHolidayCalendarHelper.validateAttendanceDateAllowed(dateIso, holidayDatesIso)?.let { blockedMsg ->
                _errorMessage.value = blockedMsg
                _statusBanner.value = blockedMsg
                onComplete(false)
                return@launch
            }
            _isBusy.value = true
            try {
                val res = repo.submitAndLockClassAttendance(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    dateIso = dateIso,
                    className = className,
                    section = section,
                    entries = entries,
                    markedByRole = markedByRole,
                    markedByName = markedByName,
                    lockImmediately = lockImmediately
                )
                res.onSuccess {
                    val isAutoApproved = markedByRole.isAdminOrPrincipal
                    val effectiveLock = if (lockImmediately || isAutoApproved) "LOCKED" else "DRAFT"
                    val effectiveApproval = if (isAutoApproved) "APPROVED" else "PENDING_APPROVAL"
                    com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                        context = getApplication<Application>().applicationContext,
                        sessionId = com.example.data.repository.FirestoreAttendanceRepository.buildRecordId(ownerId, dateIso, className, section),
                        dateIso = dateIso,
                        className = className,
                        section = section,
                        entries = entries,
                        markedByUid = _currentUid.value,
                        markedByName = markedByName,
                        markedByRole = markedByRole.name,
                        lockStatus = effectiveLock,
                        approvalStatus = effectiveApproval,
                        recomputeCountsFromRecords = false
                    )
                    val onlineMsg = if (lockImmediately) {
                        "कक्षा $className-$section की उपस्थिति सफलतापूर्वक सबमिट और लॉक हो गई।"
                    } else {
                        "कक्षा $className-$section की ड्राफ्ट उपस्थिति सेव हो गई।"
                    }
                    _statusBanner.value = com.example.data.firestore.FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    onComplete(true)
                }.onFailure { err ->
                    val safeMsg = com.example.data.firestore.FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "उपस्थिति सेव करने में त्रुटि हुई।",
                        isWriteOperation = true
                    )
                    if (safeMsg == com.example.data.firestore.FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        val isAutoApproved = markedByRole.isAdminOrPrincipal
                        com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                            context = getApplication<Application>().applicationContext,
                            sessionId = com.example.data.repository.FirestoreAttendanceRepository.buildRecordId(ownerId, dateIso, className, section),
                            dateIso = dateIso,
                            className = className,
                            section = section,
                            entries = entries,
                            markedByUid = _currentUid.value,
                            markedByName = markedByName,
                            markedByRole = markedByRole.name,
                            lockStatus = if (lockImmediately || isAutoApproved) "LOCKED" else "DRAFT",
                            approvalStatus = if (isAutoApproved) "APPROVED" else "PENDING_APPROVAL",
                            recomputeCountsFromRecords = false
                        )
                        _statusBanner.value = safeMsg
                        onComplete(true)
                    } else {
                        _errorMessage.value = safeMsg
                        onComplete(false)
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun adminModifyLockedClassAttendance(
        existingRecord: AttendanceRecord,
        newEntries: Map<String, String>,
        reason: String,
        adminName: String,
        adminRole: StaffRole,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repo.adminModifyLockedClassAttendance(
                    existingRecord = existingRecord,
                    newEntries = newEntries,
                    reason = reason,
                    adminName = adminName,
                    adminRole = adminRole
                )
                res.onSuccess {
                    val recordId = existingRecord.id.ifBlank {
                        com.example.data.repository.FirestoreAttendanceRepository.buildRecordId(
                            existingRecord.ownerId,
                            existingRecord.dateIso,
                            existingRecord.className,
                            existingRecord.section
                        )
                    }
                    com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                        context = getApplication<Application>().applicationContext,
                        sessionId = recordId,
                        dateIso = existingRecord.dateIso,
                        className = existingRecord.className,
                        section = existingRecord.section,
                        entries = newEntries,
                        markedByUid = _currentUid.value,
                        markedByName = adminName,
                        markedByRole = adminRole.name,
                        lockStatus = "ADMIN_EDITED",
                        approvalStatus = existingRecord.approvalStatus.ifBlank { "APPROVED" },
                        recomputeCountsFromRecords = false
                    )
                    _statusBanner.value = com.example.data.firestore.FirestoreCacheConfigurator.writeFeedback(
                        "लॉक्ड उपस्थिति सफलतापूर्वक संशोधित की गई (ऑडिट लॉग दर्ज)।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val safeMsg = com.example.data.firestore.FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "संशोधन विफल रहा।",
                        isWriteOperation = true
                    )
                    if (safeMsg == com.example.data.firestore.FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        val recordId = existingRecord.id.ifBlank {
                            com.example.data.repository.FirestoreAttendanceRepository.buildRecordId(
                                existingRecord.ownerId,
                                existingRecord.dateIso,
                                existingRecord.className,
                                existingRecord.section
                            )
                        }
                        com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                            context = getApplication<Application>().applicationContext,
                            sessionId = recordId,
                            dateIso = existingRecord.dateIso,
                            className = existingRecord.className,
                            section = existingRecord.section,
                            entries = newEntries,
                            markedByUid = _currentUid.value,
                            markedByName = adminName,
                            markedByRole = adminRole.name,
                            lockStatus = "ADMIN_EDITED",
                            approvalStatus = existingRecord.approvalStatus.ifBlank { "APPROVED" },
                            recomputeCountsFromRecords = false
                        )
                        _statusBanner.value = safeMsg
                        onComplete(true)
                    } else {
                        _errorMessage.value = safeMsg
                        onComplete(false)
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun submitAndLockBusAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        route: BusRoute,
        tripType: BusTripType,
        entries: Map<String, String>,
        entryTimestamps: Map<String, String>,
        entryRemarks: Map<String, String>,
        routeStudents: List<Student>,
        markedByRole: StaffRole,
        markedByName: String,
        lockImmediately: Boolean,
        gpsLat: Double = 0.0,
        gpsLng: Double = 0.0,
        onComplete: (BusAttendanceSubmitSummary?) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repo.submitAndLockBusAttendance(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    dateIso = dateIso,
                    route = route,
                    tripType = tripType,
                    entries = entries,
                    entryTimestamps = entryTimestamps,
                    entryRemarks = entryRemarks,
                    routeStudents = routeStudents,
                    markedByRole = markedByRole,
                    markedByName = markedByName,
                    lockImmediately = lockImmediately,
                    gpsLat = gpsLat,
                    gpsLng = gpsLng,
                    templateConfig = templateConfig.value
                )
                res.onSuccess { summary ->
                    val onlineMsg = if (summary.locked) {
                        "${route.busNumber} (${summary.eventCode}) उपस्थिति लॉक हुई। प्राचार्य/शिक्षक सूचना भेजी गई (${summary.queuedParentLogsCount} अभिभावक लॉग)।"
                    } else {
                        "${route.busNumber} (${summary.eventCode}) ड्राफ्ट सेव हुआ।"
                    }
                    _statusBanner.value = com.example.data.firestore.FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    onComplete(summary)
                }.onFailure { err ->
                    _errorMessage.value = com.example.data.firestore.FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "बस उपस्थिति सेव करने में त्रुटि हुई।",
                        isWriteOperation = true
                    )
                    onComplete(null)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun adminModifyLockedBusAttendance(
        existingRecord: TransportAttendanceRecord,
        newEntries: Map<String, String>,
        newRemarks: Map<String, String>,
        reason: String,
        adminName: String,
        adminRole: StaffRole,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repo.adminModifyLockedBusAttendance(
                    existingRecord = existingRecord,
                    newEntries = newEntries,
                    newRemarks = newRemarks,
                    reason = reason,
                    adminName = adminName,
                    adminRole = adminRole
                )
                res.onSuccess {
                    _statusBanner.value = com.example.data.firestore.FirestoreCacheConfigurator.writeFeedback(
                        "लॉक्ड बस उपस्थिति एडमिन द्वारा संशोधित की गई (ऑडिट सुरक्षित)।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    _errorMessage.value = com.example.data.firestore.FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "बस उपस्थिति संशोधन विफल।",
                        isWriteOperation = true
                    )
                    onComplete(false)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun confirmBusAttendanceReviewed(
        ownerId: String,
        authorizedUids: List<String>,
        teacherName: String,
        className: String,
        section: String,
        dateIso: String,
        attendanceEvent: String,
        discrepancyCount: Int,
        remarks: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repo.confirmBusAttendanceReviewedByClassTeacher(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    teacherName = teacherName,
                    className = className,
                    section = section,
                    dateIso = dateIso,
                    attendanceEvent = attendanceEvent,
                    discrepancyCount = discrepancyCount,
                    remarks = remarks
                )
                res.onSuccess {
                    _statusBanner.value = com.example.data.firestore.FirestoreCacheConfigurator.writeFeedback(
                        "कक्षा $className-$section की बस उपस्थिति समीक्षा सफलतापूर्वक दर्ज हुई।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    _errorMessage.value = com.example.data.firestore.FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "पुष्टि दर्ज करने में त्रुटि हुई।",
                        isWriteOperation = true
                    )
                    onComplete(false)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun retryNotificationDeliveryLog(
        log: NotificationDeliveryLog,
        newStatus: NotificationDeliveryStatus = NotificationDeliveryStatus.RETRYING,
        note: String = "Manual retry triggered by Admin"
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repo.retryOrUpdateNotificationDeliveryLog(log, newStatus, note)
                res.onSuccess {
                    _statusBanner.value = com.example.data.firestore.FirestoreCacheConfigurator.writeFeedback(
                        "${log.studentName} (${log.channel}) लॉग अपडेट: ${newStatus.englishLabel}"
                    )
                }.onFailure { err ->
                    _errorMessage.value = com.example.data.firestore.FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "रीट्राई विफल।",
                        isWriteOperation = true
                    )
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveNotificationTemplateConfig(
        config: NotificationTemplateConfig,
        adminName: String,
        adminRole: StaffRole,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repo.saveNotificationTemplateConfig(config, adminName, adminRole)
                res.onSuccess {
                    _statusBanner.value = com.example.data.firestore.FirestoreCacheConfigurator.writeFeedback(
                        "SMS / WhatsApp संदेश टेम्पलेट एवं गेटवे सेटिंग्स सेव हो गईं।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    _errorMessage.value = com.example.data.firestore.FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "टेम्पलेट सेव करने में त्रुटि हुई।",
                        isWriteOperation = true
                    )
                    onComplete(false)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
