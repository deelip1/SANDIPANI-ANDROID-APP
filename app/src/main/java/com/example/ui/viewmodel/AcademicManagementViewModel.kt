package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.firestore.toFriendlyAdminFirestoreError
import com.example.data.model.AppNotificationType
import com.example.data.model.AttendanceDelegation
import com.example.data.model.ClassSectionSubjectBatchItem
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.DailyTeacherAttendanceRecord
import com.example.data.model.NotificationExpiryPreset
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherArrangement
import com.example.data.model.TeacherDailyAttendanceStatus
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.data.repository.AcademicManagementRepository
import com.example.util.ClassAccessAndTimetableHelper
import com.example.util.GeneratedTimetableSlot
import com.example.util.SandipaniMasterTimetableSeed
import com.example.util.TimetableArrangementEngine
import com.example.util.TimetableAutoGenerator
import com.example.util.UnifiedTeacherRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel managing Principal/Admin academic controls:
 * 1) Class Teacher Assignments (strict class-scoped teacher access)
 * 2) Temporary Substitute Attendance Delegations (when Class Teacher is absent)
 * 3) Teacher–Subject–Class Mappings
 * 4) Weekly School Timetable with teacher conflict prevention
 */
class AcademicManagementViewModel(
    private val repository: AcademicManagementRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _workspaceOwnerId = MutableStateFlow(currentUserId)
    private val _isAdminOrPrincipal = MutableStateFlow(false)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun bindWorkspaceOwner(
        ownerId: String,
        isAdminOrPrincipal: Boolean = _isAdminOrPrincipal.value
    ) {
        val clean = ownerId.trim()
        if (clean.isNotBlank() && _workspaceOwnerId.value != clean) {
            _workspaceOwnerId.value = clean
        }
        if (_isAdminOrPrincipal.value != isAdminOrPrincipal) {
            _isAdminOrPrincipal.value = isAdminOrPrincipal
        }
    }

    val permissionNotice: StateFlow<String?> = repository.permissionNotice

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun dismissPermissionNotice() {
        repository.clearPermissionNotice()
    }

    private fun formatWriteError(
        err: Throwable,
        fallback: String,
        collection: String? = null
    ): String {
        if (FirestoreCacheConfigurator.isOfflineThrowable(err) || !FirestoreCacheConfigurator.isOnlineNow()) {
            return FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
        }
        return if (collection != null) {
            err.toFriendlyAdminFirestoreError(fallback, collection)
        } else {
            FirestoreCacheConfigurator.formatOfflineSafeError(err, fallback, isWriteOperation = true) ?: fallback
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val classTeacherAssignments: StateFlow<List<ClassTeacherAssignment>> =
        _workspaceOwnerId
            .flatMapLatest { ownerId ->
                repository.observeClassTeacherAssignments(currentUserId, ownerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val attendanceDelegations: StateFlow<List<AttendanceDelegation>> =
        _workspaceOwnerId
            .flatMapLatest { ownerId ->
                repository.observeAttendanceDelegations(currentUserId, ownerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val teacherSubjectMappings: StateFlow<List<TeacherSubjectMapping>> =
        _workspaceOwnerId
            .flatMapLatest { ownerId ->
                repository.observeTeacherSubjectMappings(currentUserId, ownerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val timetableEntries: StateFlow<List<TimetableEntry>> =
        _workspaceOwnerId
            .flatMapLatest { ownerId ->
                repository.observeTimetableEntries(currentUserId, ownerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val teacherArrangements: StateFlow<List<TeacherArrangement>> =
        _workspaceOwnerId
            .flatMapLatest { ownerId ->
                repository.observeTeacherArrangements(currentUserId, ownerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val timetableConfig: StateFlow<TimetableConfig> =
        _workspaceOwnerId
            .flatMapLatest { ownerId ->
                repository.observeTimetableConfig(ownerId)
            }
            .catch { emit(TimetableConfig()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, TimetableConfig())

    private val _lastAttendanceSyncMillis = MutableStateFlow(System.currentTimeMillis())
    val lastAttendanceSyncMillis: StateFlow<Long> = _lastAttendanceSyncMillis.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val dailyTeacherAttendance: StateFlow<List<DailyTeacherAttendanceRecord>> =
        combine(_workspaceOwnerId, _isAdminOrPrincipal) { ownerId, isAdmin ->
            ownerId to isAdmin
        }
            .flatMapLatest { (ownerId, isAdmin) ->
                repository.observeDailyTeacherAttendance(
                    userId = currentUserId,
                    ownerId = ownerId,
                    isAdminOrPrincipal = isAdmin
                )
            }
            .onEach { _lastAttendanceSyncMillis.value = System.currentTimeMillis() }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun assignClassTeacher(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        className: String,
        section: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        teacherEmail: String,
        teacherMobile: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन कक्षा शिक्षक आवंटित कर सकते हैं।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.saveClassTeacherAssignment(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    className = className,
                    section = section,
                    teacherUserId = teacherUserId,
                    teacherAuthUid = teacherAuthUid,
                    teacherName = teacherName,
                    teacherEmail = teacherEmail,
                    teacherMobile = teacherMobile
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "कक्षा $className-$section के कक्षा शिक्षक '$teacherName ($teacherUserId)' नियुक्त किए गए।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "कक्षा शिक्षक आवंटन विफल।")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun removeClassTeacherAssignment(
        isPrincipalOrAdmin: Boolean,
        assignment: ClassTeacherAssignment
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन कक्षा शिक्षक आवंटन हटा सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.deleteClassTeacherAssignment(assignment.id)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "कक्षा ${assignment.classSectionKey} से कक्षा शिक्षक आवंटन हटाया गया।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = formatWriteError(err, "आवंटन हटाने में त्रुटि।")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun grantSubstituteDelegation(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        className: String,
        section: String,
        dateIso: String,
        endDateIso: String,
        absentTeacherUserId: String,
        absentTeacherName: String,
        substituteTeacherUserId: String,
        substituteTeacherAuthUid: String,
        substituteTeacherName: String,
        substituteTeacherEmail: String,
        reason: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन वैकल्पिक उपस्थिति अनुमति दे सकते हैं।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.saveAttendanceDelegation(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    className = className,
                    section = section,
                    dateIso = dateIso,
                    endDateIso = endDateIso,
                    absentTeacherUserId = absentTeacherUserId,
                    absentTeacherName = absentTeacherName,
                    substituteTeacherUserId = substituteTeacherUserId,
                    substituteTeacherAuthUid = substituteTeacherAuthUid,
                    substituteTeacherName = substituteTeacherName,
                    substituteTeacherEmail = substituteTeacherEmail,
                    reason = reason
                )
                res.onSuccess {
                    val rangeText = if (endDateIso.isBlank() || endDateIso == dateIso) dateIso else "$dateIso से $endDateIso"
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "कक्षा $className-$section ($rangeText) की वैकल्पिक उपस्थिति अनुमति '$substituteTeacherName' को दी गई।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "वैकल्पिक अनुमति सेव नहीं हो सकी।")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun toggleDelegationActive(
        isPrincipalOrAdmin: Boolean,
        delegation: AttendanceDelegation,
        active: Boolean
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन अनुमति स्थिति बदल सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.setDelegationActive(delegation.id, active)
                res.onSuccess {
                    val onlineMsg = if (active) {
                        "वैकल्पिक अनुमति पुनः सक्रिय की गई।"
                    } else {
                        "कक्षा ${delegation.classSectionKey} की वैकल्पिक अनुमति निरस्त (Revoke) की गई।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                }.onFailure { err ->
                    _statusMessage.value = formatWriteError(err, "अनुमति अपडेट विफल।")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteDelegation(
        isPrincipalOrAdmin: Boolean,
        delegation: AttendanceDelegation
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन रिकॉर्ड हटा सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.deleteAttendanceDelegation(delegation.id)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "वैकल्पिक उपस्थिति रिकॉर्ड हटाया गया।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = formatWriteError(err, "हटाने में त्रुटि।")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveTeacherSubjectMapping(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        teacherEmail: String,
        subjectName: String,
        className: String,
        section: String,
        periodsPerWeek: Int,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन शिक्षक–विषय मैपिंग कर सकते हैं।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.saveTeacherSubjectMapping(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    teacherUserId = teacherUserId,
                    teacherAuthUid = teacherAuthUid,
                    teacherName = teacherName,
                    teacherEmail = teacherEmail,
                    subjectName = subjectName,
                    className = className,
                    section = section,
                    periodsPerWeek = periodsPerWeek
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "$teacherName → $subjectName (कक्षा $className-$section) मैपिंग सेव की गई।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "मैपिंग सेव विफल।")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteTeacherSubjectMapping(
        isPrincipalOrAdmin: Boolean,
        mapping: TeacherSubjectMapping
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन मैपिंग हटा सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.deleteTeacherSubjectMapping(mapping.id)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "'${mapping.subjectName}' (${mapping.classSectionKey}) मैपिंग हटाई गई।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = formatWriteError(err, "मैपिंग हटाने में त्रुटि।")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveTeacherClassSubjectAssignmentsBatch(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        actorRole: com.example.data.model.StaffRole,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        teacherEmail: String,
        teacherMobile: String,
        staffRecordId: String,
        classTeacherPairs: List<Pair<String, String>>,
        subjectPairs: List<Pair<String, String>>,
        subjects: List<String>,
        periodsPerWeek: Int = 6,
        notificationExpiry: NotificationExpiryPreset = NotificationExpiryPreset.INFINITE,
        customExpiresAtMillis: Long? = null,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन शिक्षक–कक्षा–विषय आवंटन सेव कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.saveTeacherClassSubjectAssignmentsBatch(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    actorRole = actorRole,
                    teacherUserId = teacherUserId,
                    teacherAuthUid = teacherAuthUid,
                    teacherName = teacherName,
                    teacherEmail = teacherEmail,
                    teacherMobile = teacherMobile,
                    staffRecordId = staffRecordId,
                    classTeacherPairs = classTeacherPairs,
                    subjectPairs = subjectPairs,
                    subjects = subjects,
                    periodsPerWeek = periodsPerWeek,
                    existingClassTeacherAssignments = classTeacherAssignments.value
                )
                res.onSuccess { (ctSaved, subSaved) ->
                    val parts = buildList {
                        if (ctSaved > 0) add("$ctSaved कक्षा शिक्षक")
                        if (subSaved > 0) add("$subSaved विषय-कक्षा मैपिंग")
                    }.joinToString(" व ")
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "$teacherName के लिए $parts सफलतापूर्वक सेव किया गया। (Assignments saved successfully.)"
                    )
                    _statusMessage.value = msg

                    val ctText = classTeacherPairs.joinToString(", ") { "${it.first}-${it.second}" }
                    val subText = subjects.joinToString(", ")
                    val notifType = if (ctSaved > 0 && subSaved == 0) {
                        AppNotificationType.CLASS_TEACHER_ASSIGNED
                    } else {
                        AppNotificationType.CLASS_SUBJECT_MAPPING_UPDATED
                    }
                    val notifTitle = if (ctSaved > 0 && subSaved == 0) {
                        "कक्षा शिक्षक आवंटन अपडेट ($ctText)"
                    } else {
                        "शिक्षक कक्षा-विषय आवंटन अपडेट"
                    }
                    val detailMsg = buildString {
                        append("$teacherName ($teacherUserId) को नया आवंटन: ")
                        if (ctText.isNotBlank()) append("कक्षा शिक्षक: $ctText. ")
                        if (subText.isNotBlank()) {
                            val clsList = subjectPairs.joinToString(", ") { "${it.first}-${it.second}" }
                            append("विषय: $subText ($clsList).")
                        }
                    }
                    repository.dispatchAcademicChangeNotification(
                        ownerId = ownerId,
                        targetAudience = if (teacherAuthUid.isNotBlank()) "USER" else "APPROVED_STAFF",
                        targetUid = teacherAuthUid,
                        type = notifType,
                        title = notifTitle,
                        message = detailMsg,
                        targetName = teacherName,
                        targetEmail = teacherEmail,
                        expiryPreset = notificationExpiry,
                        customExpiresAtMillis = customExpiresAtMillis
                    )
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "शिक्षक आवंटन सेव करने में त्रुटि।")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun generateAndSaveTimetableFromMappings(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        preserveExisting: Boolean = true,
        notificationExpiry: NotificationExpiryPreset = NotificationExpiryPreset.SEVEN_DAYS,
        customExpiresAtMillis: Long? = null,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन समय सारिणी तैयार कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        val mappings = teacherSubjectMappings.value
        if (mappings.isEmpty()) {
            val msg = "पहले 'शिक्षक-कक्षा-विषय आवंटन सूची' में विषय आवंटित करें।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val plan = TimetableArrangementEngine.generateTimetableFromSubjectMappings(
                    mappings = mappings,
                    existingEntries = timetableEntries.value,
                    preserveExisting = preserveExisting
                )
                if (plan.generatedSlots.isEmpty()) {
                    val msg = "सभी आवंटित पीरियड पहले से समय सारिणी में निर्धारित हैं।"
                    _statusMessage.value = msg
                    onComplete(true, msg)
                    return@launch
                }
                val saveRes = repository.saveTimetableBatchEntries(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    slots = plan.generatedSlots
                )
                saveRes.onSuccess { written ->
                    val unplacedCount = plan.unplacedMappings.sumOf { it.second }
                    val summaryMsg = FirestoreCacheConfigurator.writeFeedback(
                        buildString {
                            append("समय सारिणी तैयार: $written नए पीरियड (${plan.classesCovered} कक्षाएँ, ${plan.teachersScheduled} शिक्षक) सेव किए गए।")
                            if (unplacedCount > 0) append(" ($unplacedCount पीरियड स्लॉट अभाव से शेष।)")
                        }
                    )
                    _statusMessage.value = summaryMsg
                    repository.dispatchAcademicChangeNotification(
                        ownerId = ownerId,
                        targetAudience = "APPROVED_STAFF",
                        targetUid = "",
                        type = AppNotificationType.TIMETABLE_UPDATED,
                        title = "नई समय सारिणी अपडेट (Timetable Updated)",
                        message = "शिक्षक-कक्षा-विषय आवंटन सूची से $written पीरियड (${plan.classesCovered} कक्षाएँ) समय सारिणी में अपडेट किए गए हैं। कृपया अपनी समय सारिणी देखें।",
                        expiryPreset = notificationExpiry,
                        customExpiresAtMillis = customExpiresAtMillis
                    )
                    onComplete(true, summaryMsg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "समय सारिणी तैयार करने में त्रुटि।")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveDailyTeacherArrangement(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        startTime: String,
        endTime: String,
        className: String,
        section: String,
        subjectName: String,
        absentTeacher: UnifiedTeacherRecord,
        substituteTeacher: UnifiedTeacherRecord,
        reason: String,
        allApprovedTeachers: List<UnifiedTeacherRecord>,
        absentTeachersForDate: List<UnifiedTeacherRecord>,
        notificationExpiry: NotificationExpiryPreset = NotificationExpiryPreset.TODAY,
        customExpiresAtMillis: Long? = null,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन शिक्षक अरेंजमेंट कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        // Strict Free-Teacher Enforcement: verify substituteTeacher is genuinely FREE in this period & not absent
        val freeCandidates = TimetableArrangementEngine.findFreeTeachersForSlot(
            dateIso = dateIso,
            dayOfWeek = dayOfWeek,
            periodNumber = periodNumber,
            allApprovedTeachers = allApprovedTeachers,
            timetableEntries = timetableEntries.value,
            arrangementsForDate = teacherArrangements.value,
            absentTeachersForDate = absentTeachersForDate
        )
        val isVerifiedFree = freeCandidates.any { it.teacher.canonicalKey == substituteTeacher.canonicalKey }
        if (!isVerifiedFree) {
            val msg = "अरेंजमेंट अमान्य: ${substituteTeacher.fullName} पीरियड $periodNumber ($dateIso) में व्यस्त या अनुपस्थित हैं। केवल फ्री शिक्षक चुनें।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.saveTeacherArrangement(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    dateIso = dateIso,
                    dayOfWeek = dayOfWeek,
                    periodNumber = periodNumber,
                    startTime = startTime,
                    endTime = endTime,
                    className = className,
                    section = section,
                    subjectName = subjectName,
                    absentTeacherUserId = absentTeacher.displayTeacherId,
                    absentTeacherAuthUid = absentTeacher.authUid,
                    absentTeacherName = absentTeacher.fullName,
                    substituteTeacherUserId = substituteTeacher.displayTeacherId,
                    substituteTeacherAuthUid = substituteTeacher.authUid,
                    substituteTeacherName = substituteTeacher.fullName,
                    substituteTeacherEmail = substituteTeacher.normalizedEmail,
                    reason = reason
                )
                res.onSuccess {
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "अरेंजमेंट सेव: $dateIso पीरियड $periodNumber (कक्षा $className-$section, $subjectName) → ${substituteTeacher.fullName} (अनुपस्थित: ${absentTeacher.fullName})।"
                    )
                    _statusMessage.value = msg

                    val notifTitle = "अरेंजमेंट ड्यूटी: पीरियड $periodNumber — कक्षा $className-$section ($dateIso)"
                    val notifMsg = "${absentTeacher.fullName} के अनुपस्थित रहने पर दिनांक $dateIso (${dayOfWeek.hindiLabel}) पीरियड $periodNumber ($startTime-$endTime) कक्षा $className-$section ($subjectName) हेतु ${substituteTeacher.fullName} को अरेंजमेंट सौंपा गया है।" +
                        if (reason.isNotBlank()) " कारण: $reason" else ""

                    if (substituteTeacher.authUid.isNotBlank()) {
                        repository.dispatchAcademicChangeNotification(
                            ownerId = ownerId,
                            targetAudience = "USER",
                            targetUid = substituteTeacher.authUid,
                            type = AppNotificationType.TEACHER_ARRANGEMENT_ASSIGNED,
                            title = notifTitle,
                            message = notifMsg,
                            targetName = substituteTeacher.fullName,
                            targetEmail = substituteTeacher.normalizedEmail,
                            expiryPreset = notificationExpiry,
                            customExpiresAtMillis = customExpiresAtMillis
                        )
                    }
                    repository.dispatchAcademicChangeNotification(
                        ownerId = ownerId,
                        targetAudience = "APPROVED_STAFF",
                        targetUid = "",
                        type = AppNotificationType.TEACHER_ARRANGEMENT_ASSIGNED,
                        title = notifTitle,
                        message = notifMsg,
                        targetName = substituteTeacher.fullName,
                        targetEmail = substituteTeacher.normalizedEmail,
                        expiryPreset = notificationExpiry,
                        customExpiresAtMillis = customExpiresAtMillis
                    )
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "अरेंजमेंट सेव करने में त्रुटि।")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteDailyTeacherArrangement(
        isPrincipalOrAdmin: Boolean,
        arrangement: TeacherArrangement
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन अरेंजमेंट हटा सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.deleteTeacherArrangement(arrangement.id)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${arrangement.dateIso} पीरियड ${arrangement.periodNumber} (कक्षा ${arrangement.classSectionKey}) का अरेंजमेंट हटाया गया।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = formatWriteError(err, "अरेंजमेंट हटाने में त्रुटि।")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveTimetableSlot(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        className: String,
        section: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        startTime: String,
        endTime: String,
        subjectName: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        roomNo: String,
        allowReplaceSameSectionSlot: Boolean = true,
        editingEntryId: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन समय सारिणी संपादित कर सकते हैं।"
            onComplete(false)
            return
        }
        // Strict Allocation-Backed + Conflict + Workload Validation
        val validation = com.example.util.TeacherAllocationEngine.validateSlotPlacement(
            targetClassName = className,
            targetSection = section,
            dayOfWeek = dayOfWeek,
            periodNumber = periodNumber,
            subjectName = subjectName,
            teacherUserId = teacherUserId,
            teacherAuthUid = teacherAuthUid,
            teacherName = teacherName,
            existingEntries = timetableEntries.value,
            mappings = teacherSubjectMappings.value,
            config = timetableConfig.value,
            allowReplaceSameSectionSlot = allowReplaceSameSectionSlot,
            editingEntryId = editingEntryId
        )
        if (!validation.isValid) {
            val suggestionSuffix = if (validation.suggestedFreeSlots.isNotEmpty()) {
                " Free slots: ${validation.suggestedFreeSlots.joinToString(", ") { it.label }}."
            } else ""
            _statusMessage.value = validation.errorMessage + suggestionSuffix
            onComplete(false)
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.saveTimetableEntry(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    className = className,
                    section = section,
                    dayOfWeek = dayOfWeek,
                    periodNumber = periodNumber,
                    startTime = startTime,
                    endTime = endTime,
                    subjectName = subjectName,
                    teacherUserId = teacherUserId,
                    teacherAuthUid = teacherAuthUid,
                    teacherName = teacherName,
                    roomNo = roomNo,
                    assignmentId = validation.matchedAssignmentId,
                    syncStatus = "VALID",
                    syncNote = ""
                )
                res.onSuccess {
                    com.example.data.migration.HostingerSyncManager.recordLocalTimetableSlotChange(
                        com.example.data.model.TimetableEntry(
                            className = className,
                            section = section,
                            dayOfWeek = dayOfWeek.name,
                            periodNumber = periodNumber,
                            startTime = startTime,
                            endTime = endTime,
                            subjectName = subjectName,
                            teacherUserId = teacherUserId,
                            teacherAuthUid = teacherAuthUid,
                            teacherName = teacherName,
                            roomNo = roomNo
                        )
                    )
                    val warn = if (validation.warningMessage.isNotBlank()) " (${validation.warningMessage})" else ""
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${dayOfWeek.hindiLabel} पीरियड $periodNumber (कक्षा $className-$section): $subjectName — $teacherName सेव किया गया।$warn"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "समय सारिणी स्लॉट सेव विफल।")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteTimetableSlot(
        isPrincipalOrAdmin: Boolean,
        entry: TimetableEntry
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन समय सारिणी स्लॉट हटा सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.deleteTimetableEntry(entry.id)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${entry.dayEnum.hindiLabel} पीरियड ${entry.periodNumber} स्लॉट खाली किया गया।"
                    )
                }.onFailure { err ->
                    _statusMessage.value = formatWriteError(err, "स्लॉट हटाने में त्रुटि।")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveTimetableConfig(
        ownerId: String,
        isPrincipalOrAdmin: Boolean,
        config: TimetableConfig,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / सुपर एडमिन समय-सारिणी कॉन्फ़िगरेशन बदल सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.saveTimetableConfig(ownerId, config)
                res.onSuccess {
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "समय-सारिणी कॉन्फ़िगरेशन सेव किया गया (${config.periodsPerDay} पीरियड/दिन, ${config.periodDurationMinutes} मिनट)।"
                    )
                    _statusMessage.value = msg
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "कॉन्फ़िगरेशन सेव करने में त्रुटि।")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveMultiSubjectBatchItems(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        teacher: UnifiedTeacherRecord,
        items: List<ClassSectionSubjectBatchItem>,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन विषय आवंटन कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.saveMultiSubjectBatchItems(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    teacherUserId = teacher.displayTeacherId,
                    teacherAuthUid = teacher.authUid,
                    teacherName = teacher.fullName,
                    teacherEmail = teacher.normalizedEmail,
                    items = items
                )
                res.onSuccess { count ->
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "${teacher.fullName} के लिए $count नए बहु-विषय आवंटन सुरक्षित रूप से सेव किए गए।"
                    )
                    _statusMessage.value = msg
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "बहु-विषय आवंटन सेव करने में त्रुटि।")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun reconcileTeacherAllocations(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        actorRole: com.example.data.model.StaffRole,
        teacher: UnifiedTeacherRecord,
        desiredItems: List<ClassSectionSubjectBatchItem>,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन शिक्षक आवंटन अपडेट कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        val existingForTeacher = teacherSubjectMappings.value.filter {
            com.example.util.TeacherAllocationEngine.matchesMappingTeacher(it, teacher)
        }
        val plan = com.example.util.TeacherAllocationEngine.planReconciliation(
            teacher = teacher,
            existingMappingsForTeacher = existingForTeacher,
            desiredItems = desiredItems,
            allTimetableEntries = timetableEntries.value
        )
        if (!plan.hasChanges) {
            val msg = "${teacher.fullName} के आवंटन में कोई बदलाव नहीं है।"
            _statusMessage.value = msg
            onComplete(true, msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.reconcileTeacherAllocations(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    actorRole = actorRole,
                    teacherUserId = teacher.displayTeacherId,
                    teacherAuthUid = teacher.authUid,
                    teacherName = teacher.fullName,
                    teacherEmail = teacher.normalizedEmail,
                    staffRecordId = teacher.staffRecord?.id.orEmpty(),
                    plan = plan,
                    academicSession = timetableConfig.value.academicSession
                )
                res.onSuccess { (created, updated, flagged) ->
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        buildString {
                            append("${teacher.fullName} आवंटन सेव: +$created नए, $updated अपडेट, -${plan.toRemove.size} हटाए गए।")
                            if (flagged > 0) append(" ($flagged टाइमटेबल स्लॉट समीक्षा हेतु चिह्नित)")
                        }
                    )
                    _statusMessage.value = msg
                    repository.dispatchAcademicChangeNotification(
                        ownerId = ownerId,
                        targetAudience = if (teacher.authUid.isNotBlank()) "USER" else "APPROVED_STAFF",
                        targetUid = teacher.authUid,
                        type = AppNotificationType.CLASS_SUBJECT_MAPPING_UPDATED,
                        title = "शिक्षक विषय-कक्षा आवंटन अपडेट",
                        message = msg,
                        targetName = teacher.fullName,
                        targetEmail = teacher.normalizedEmail
                    )
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "शिक्षक आवंटन अपडेट विफल।")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun generateConflictFreeTimetableWithConfig(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        config: TimetableConfig,
        preserveExisting: Boolean,
        targetClassName: String? = null,
        targetSection: String? = null,
        targetWing: com.example.data.model.SchoolWing? = null,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / सुपर एडमिन / अधिकृत विंग प्रभारी समय-सारिणी ऑटो-जेनरेट कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        val mappings = teacherSubjectMappings.value
        if (mappings.isEmpty()) {
            val msg = "पहले 'शिक्षक-कक्षा-विषय आवंटन' में विषय आवंटित करें।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                // 1. Save config first
                repository.saveTimetableConfig(ownerId, config)
                // 2. Run conflict-free scheduler off main thread (Fixed 6-Day Master or per-day / wing / single class)
                val result = withContext(Dispatchers.Default) {
                    if (config.fixedSixDayMode && targetClassName.isNullOrBlank()) {
                        val existingTags = timetableEntries.value
                            .filter { it.activityTags.isNotBlank() }
                            .associate { e ->
                                (TimetableAutoGenerator.classSectionKeyOf(e.className, e.section) to
                                    e.subjectName.trim().lowercase()) to e.activityTags
                            }
                        TimetableAutoGenerator.generateFixedSixDayMasterTimetable(
                            mappings = mappings,
                            config = config.copy(workingDays = SchoolDayOfWeek.entries.map { it.name }),
                            existingActivityTagsByClassSubject = existingTags,
                            existingEntries = timetableEntries.value,
                            targetWing = targetWing,
                            preserveExisting = preserveExisting
                        )
                    } else {
                        TimetableAutoGenerator.generateConflictFreeTimetable(
                            mappings = mappings,
                            config = config,
                            existingEntries = timetableEntries.value,
                            preserveExisting = preserveExisting,
                            targetClassName = targetClassName,
                            targetSection = targetSection,
                            targetWing = targetWing
                        )
                    }
                }
                if (result.generatedSlots.isEmpty()) {
                    val reason = result.unplacedReports.firstOrNull()?.reason
                    val wingHint = targetWing?.let { " (${it.hindiLabel} में पहले शिक्षक-विषय आवंटन जोड़ें)" }.orEmpty()
                    val msg = reason ?: "चयनित विंग/कक्षा के लिए कोई नया पीरियड शेड्यूल नहीं हो सका$wingHint।"
                    _statusMessage.value = msg
                    onComplete(false, msg)
                    return@launch
                }
                // 3. Persist generated slots (preserving all other wings / classes!)
                val saveRes = repository.replaceTimetableWithGeneratedSlots(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    slots = result.generatedSlots,
                    existingEntries = timetableEntries.value,
                    preserveExisting = preserveExisting,
                    targetClassName = targetClassName,
                    targetSection = targetSection,
                    targetWing = targetWing
                )
                saveRes.onSuccess { written ->
                    val unplaced = result.unplacedRequests.sumOf { it.second }
                    val scopeLabel = when {
                        !targetClassName.isNullOrBlank() ->
                            "कक्षा ${targetClassName.trim()}-${targetSection?.trim()?.ifBlank { "A" } ?: "All"}"
                        targetWing != null ->
                            "${targetWing.hindiLabel} (${result.classesCovered} कक्षाएँ)"
                        else ->
                            "सभी 5 विंग (${result.classesCovered} कक्षाएँ)"
                    }
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        buildString {
                            append("टकराव-मुक्त समय-सारिणी ($scopeLabel): $written पीरियड (${result.teachersScheduled} शिक्षक, ${result.conflicts.size} टकराव)।")
                            if (unplaced > 0) {
                                val firstReason = result.unplacedReports.firstOrNull()?.reason.orEmpty()
                                append(" $unplaced शेष: $firstReason")
                            }
                        }
                    )
                    _statusMessage.value = msg
                    repository.dispatchAcademicChangeNotification(
                        ownerId = ownerId,
                        targetAudience = "APPROVED_STAFF",
                        targetUid = "",
                        type = AppNotificationType.TIMETABLE_UPDATED,
                        title = "नई समय-सारिणी प्रकाशित (Timetable Updated)",
                        message = msg
                    )
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "समय-सारिणी सेव करने में त्रुटि।")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun swapOrMoveTimetablePeriod(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        sourceEntry: TimetableEntry,
        targetDay: SchoolDayOfWeek,
        targetPeriod: Int,
        config: TimetableConfig,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन पीरियड बदल सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        val validation = TimetableAutoGenerator.validateSwapOrMovePeriod(
            allEntries = timetableEntries.value,
            sourceEntry = sourceEntry,
            targetDay = targetDay,
            targetPeriod = targetPeriod,
            mappings = teacherSubjectMappings.value,
            config = config
        )
        validation.onFailure { err ->
            val msg = "Swap टकराव (Blocked): ${err.localizedMessage}"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        val (movedSource, swappedTarget) = validation.getOrThrow()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                // If moving to an empty slot, delete original slot first
                if (swappedTarget == null && sourceEntry.id.isNotBlank()) {
                    repository.deleteTimetableEntry(sourceEntry.id)
                }
                val r1 = repository.saveTimetableEntry(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    className = movedSource.className,
                    section = movedSource.section,
                    dayOfWeek = movedSource.dayEnum,
                    periodNumber = movedSource.periodNumber,
                    startTime = movedSource.startTime,
                    endTime = movedSource.endTime,
                    subjectName = movedSource.subjectName,
                    teacherUserId = movedSource.teacherUserId,
                    teacherAuthUid = movedSource.teacherAuthUid,
                    teacherName = movedSource.teacherName,
                    roomNo = movedSource.roomNo
                )
                val r2 = if (swappedTarget != null) {
                    repository.saveTimetableEntry(
                        ownerId = ownerId,
                        authorizedUids = authorizedUids,
                        className = swappedTarget.className,
                        section = swappedTarget.section,
                        dayOfWeek = swappedTarget.dayEnum,
                        periodNumber = swappedTarget.periodNumber,
                        startTime = swappedTarget.startTime,
                        endTime = swappedTarget.endTime,
                        subjectName = swappedTarget.subjectName,
                        teacherUserId = swappedTarget.teacherUserId,
                        teacherAuthUid = swappedTarget.teacherAuthUid,
                        teacherName = swappedTarget.teacherName,
                        roomNo = swappedTarget.roomNo
                    )
                } else {
                    Result.success(Unit)
                }
                if (r1.isSuccess && r2.isSuccess) {
                    val onlineMsg = if (swappedTarget != null) {
                        "पीरियड Swap सफल: ${movedSource.subjectName} ↔ ${swappedTarget.subjectName} (0 टकराव)।"
                    } else {
                        "पीरियड Move सफल: ${movedSource.subjectName} → ${targetDay.hindiLabel} P$targetPeriod।"
                    }
                    val msg = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    _statusMessage.value = msg
                    onComplete(true, msg)
                } else {
                    val firstErr = r1.exceptionOrNull() ?: r2.exceptionOrNull()
                    val msg = if (firstErr != null) {
                        formatWriteError(firstErr, "पीरियड Swap विफल।")
                    } else {
                        "पीरियड Swap विफल।"
                    }
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- FIXED 6-DAY MASTER TIMETABLE (MON–SAT) & SVBP SANDIPANI SEED / CSV IMPORT ---

    fun loadSvbpSandipaniMasterSeed(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        approvedTeachers: List<UnifiedTeacherRecord>,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन मास्टर समय-सारिणी लोड कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val seedConfig = SandipaniMasterTimetableSeed.DEFAULT_CONFIG
                repository.saveTimetableConfig(ownerId, seedConfig)
                val slots = withContext(Dispatchers.Default) {
                    SandipaniMasterTimetableSeed.buildSixDayGeneratedSlots(
                        config = seedConfig,
                        cells = SandipaniMasterTimetableSeed.MASTER_GRID_CELLS,
                        approvedTeachers = approvedTeachers
                    )
                }
                val saveRes = repository.replaceTimetableWithGeneratedSlots(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    slots = slots,
                    existingEntries = timetableEntries.value,
                    preserveExisting = false
                )
                saveRes.onSuccess { written ->
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "SVBP सान्दीपनि मास्टर टाइमटेबल (6A–8D, 25 शिक्षक, 6 कार्यदिवस, P7 दक्षता, 0 टकराव) लोड हो गया ($written स्लॉट)।"
                    )
                    _statusMessage.value = msg
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "मास्टर टाइमटेबल लोड करने में त्रुटि।", "timetable_entries")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importMasterTimetableCsv(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        csvText: String,
        config: TimetableConfig,
        approvedTeachers: List<UnifiedTeacherRecord>,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन CSV इम्पोर्ट कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        val parsed = SandipaniMasterTimetableSeed.parseMasterGridCsv(csvText, config)
        parsed.onFailure { err ->
            val msg = err.localizedMessage ?: "CSV पढ़ने में त्रुटि।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        val cells = parsed.getOrThrow()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val fixedConfig = config.copy(
                    fixedSixDayMode = true,
                    workingDays = SchoolDayOfWeek.entries.map { it.name }
                )
                repository.saveTimetableConfig(ownerId, fixedConfig)
                val slots = withContext(Dispatchers.Default) {
                    SandipaniMasterTimetableSeed.buildSixDayGeneratedSlots(
                        config = fixedConfig,
                        cells = cells,
                        approvedTeachers = approvedTeachers
                    )
                }
                val saveRes = repository.replaceTimetableWithGeneratedSlots(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    slots = slots,
                    existingEntries = timetableEntries.value,
                    preserveExisting = false
                )
                saveRes.onSuccess { written ->
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "CSV मास्टर टाइमटेबल इम्पोर्ट सफल: ${cells.size} सेल × 6 दिन ($written स्लॉट) सेव किए गए।"
                    )
                    _statusMessage.value = msg
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "CSV इम्पोर्ट सेव विफल।", "timetable_entries")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun lockSchoolWideFixedPeriod(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        config: TimetableConfig,
        classSections: List<Pair<String, String>>,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन स्कूल-व्यापी पीरियड लॉक कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        val periodNum = config.fixedSchoolWidePeriod.coerceIn(1, config.periodsPerDay.coerceAtLeast(1))
        val label = config.fixedSchoolWideLabel.trim().ifBlank { SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_SUBJECT }
        val resolvedClasses = classSections.ifEmpty { SandipaniMasterTimetableSeed.DEFAULT_CLASSES_6_TO_8 }
        val periodTiming = TimetableAutoGenerator.computePeriodTimeSlots(config).firstOrNull { it.periodNumber == periodNum }
        val activeDays = config.activeDayEnums.ifEmpty { SchoolDayOfWeek.entries.toList() }

        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveTimetableConfig(ownerId, config.copy(fixedSchoolWidePeriod = periodNum, fixedSchoolWideLabel = label))
                val slots = buildList {
                    for ((cls, sec) in resolvedClasses) {
                        for (day in activeDays) {
                            add(
                                GeneratedTimetableSlot(
                                    className = cls.trim(),
                                    section = sec.trim().ifBlank { "A" }.uppercase(),
                                    dayOfWeek = day,
                                    periodNumber = periodNum,
                                    startTime = periodTiming?.startTime ?: "04:00",
                                    endTime = periodTiming?.endTime ?: "04:35",
                                    subjectName = label,
                                    teacherUserId = SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_CODE,
                                    teacherAuthUid = "",
                                    teacherName = SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_TEACHER,
                                    roomNo = "R-${cls.trim()}${sec.trim().uppercase()}",
                                    assignmentId = "fixed_p${periodNum}_${cls.trim()}_${sec.trim().uppercase()}",
                                    activityTags = ""
                                )
                            )
                        }
                    }
                }
                val saveRes = repository.saveTimetableBatchEntries(ownerId, authorizedUids, slots)
                saveRes.onSuccess {
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "P$periodNum ('$label') सभी ${resolvedClasses.size} कक्षाओं (सोम–शनि) में लॉक कर दिया गया।"
                    )
                    _statusMessage.value = msg
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "पीरियड लॉक विफल।", "timetable_entries")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveFixedMasterCellAcrossSixDays(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        config: TimetableConfig,
        className: String,
        section: String,
        periodNumber: Int,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        subjectName: String,
        activityTags: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / सुपर एडमिन / अधिकृत विंग प्रभारी मास्टर सेल संपादित कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        val periodTiming = TimetableAutoGenerator.computePeriodTimeSlots(config).firstOrNull { it.periodNumber == periodNumber }
        val activeDays = if (config.fixedSixDayMode) SchoolDayOfWeek.entries.toList() else config.activeDayEnums
        val cleanClass = className.trim()
        val cleanSec = section.trim().ifBlank { "A" }.uppercase()
        val cleanTeacherId = teacherUserId.trim().ifBlank { "TCH-${teacherName.trim().hashCode()}" }

        // Enforce GLOBAL 0-Clash across all 5 wings before persisting
        val globalClashMsg = TimetableAutoGenerator.validateGlobalCrossWingCellAssignment(
            allEntries = timetableEntries.value,
            config = config,
            targetClassName = cleanClass,
            targetSection = cleanSec,
            periodNumber = periodNumber,
            teacherAuthUid = teacherAuthUid,
            teacherUserId = cleanTeacherId,
            teacherName = teacherName
        )
        if (globalClashMsg != null) {
            _statusMessage.value = globalClashMsg
            onComplete(false, globalClashMsg)
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            try {
                val slots = activeDays.map { day ->
                    GeneratedTimetableSlot(
                        className = cleanClass,
                        section = cleanSec,
                        dayOfWeek = day,
                        periodNumber = periodNumber,
                        startTime = periodTiming?.startTime ?: "11:00",
                        endTime = periodTiming?.endTime ?: "11:50",
                        subjectName = subjectName.trim(),
                        teacherUserId = cleanTeacherId,
                        teacherAuthUid = teacherAuthUid.trim(),
                        teacherName = teacherName.trim(),
                        roomNo = "R-$cleanClass$cleanSec",
                        assignmentId = "master_${cleanClass}_${cleanSec}_P$periodNumber",
                        activityTags = activityTags.trim()
                    )
                }
                val res = repository.saveTimetableBatchEntries(ownerId, authorizedUids, slots)
                res.onSuccess {
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "कक्षा $cleanClass$cleanSec पीरियड P$periodNumber (${teacherName.trim()} - ${subjectName.trim()}) सभी 6 दिनों में अपडेट हुआ।"
                    )
                    _statusMessage.value = msg
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "सेल अपडेट विफल।", "timetable_entries")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun swapFixedMasterPeriodsAcrossSixDays(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        config: TimetableConfig,
        className: String,
        section: String,
        periodA: Int,
        periodB: Int,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन पीरियड स्वैप कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        val cleanClass = className.trim()
        val cleanSec = section.trim().ifBlank { "A" }.uppercase()
        val masterDay = config.activeDayEnums.firstOrNull() ?: SchoolDayOfWeek.MONDAY
        val dayEntries = timetableEntries.value.filter { it.dayEnum == masterDay }.ifEmpty { timetableEntries.value }
        val entryA = dayEntries.firstOrNull {
            it.className.trim().equals(cleanClass, true) &&
                it.section.trim().ifBlank { "A" }.equals(cleanSec, true) &&
                it.periodNumber == periodA
        }
        val entryB = dayEntries.firstOrNull {
            it.className.trim().equals(cleanClass, true) &&
                it.section.trim().ifBlank { "A" }.equals(cleanSec, true) &&
                it.periodNumber == periodB
        }
        if (entryA == null && entryB == null) {
            onComplete(false, "चयनित पीरियड खाली हैं।")
            return
        }
        // Enforce GLOBAL 5-Wing 0-Clash check on both sides of the swap before writing to Firestore
        if (entryA != null) {
            val clashA = TimetableAutoGenerator.validateGlobalCrossWingCellAssignment(
                allEntries = timetableEntries.value,
                config = config,
                targetClassName = cleanClass,
                targetSection = cleanSec,
                periodNumber = periodB,
                teacherAuthUid = entryA.teacherAuthUid,
                teacherUserId = entryA.teacherUserId,
                teacherName = entryA.teacherName
            )
            if (clashA != null) {
                _statusMessage.value = "Swap अवरुद्ध — $clashA"
                onComplete(false, "Swap अवरुद्ध — $clashA")
                return
            }
        }
        if (entryB != null) {
            val clashB = TimetableAutoGenerator.validateGlobalCrossWingCellAssignment(
                allEntries = timetableEntries.value,
                config = config,
                targetClassName = cleanClass,
                targetSection = cleanSec,
                periodNumber = periodA,
                teacherAuthUid = entryB.teacherAuthUid,
                teacherUserId = entryB.teacherUserId,
                teacherName = entryB.teacherName
            )
            if (clashB != null) {
                _statusMessage.value = "Swap अवरुद्ध — $clashB"
                onComplete(false, "Swap अवरुद्ध — $clashB")
                return
            }
        }
        val timingMap = TimetableAutoGenerator.computePeriodTimeSlots(config).associateBy { it.periodNumber }
        val activeDays = if (config.fixedSixDayMode) SchoolDayOfWeek.entries.toList() else config.activeDayEnums
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val slotsToWrite = mutableListOf<GeneratedTimetableSlot>()
                for (day in activeDays) {
                    if (entryA != null) {
                        val tB = timingMap[periodB]
                        slotsToWrite += GeneratedTimetableSlot(
                            className = cleanClass,
                            section = cleanSec,
                            dayOfWeek = day,
                            periodNumber = periodB,
                            startTime = tB?.startTime ?: entryA.startTime,
                            endTime = tB?.endTime ?: entryA.endTime,
                            subjectName = entryA.subjectName,
                            teacherUserId = entryA.teacherUserId,
                            teacherAuthUid = entryA.teacherAuthUid,
                            teacherName = entryA.teacherName,
                            roomNo = entryA.roomNo.ifBlank { "R-$cleanClass$cleanSec" },
                            assignmentId = entryA.assignmentId,
                            activityTags = entryA.activityTags
                        )
                    }
                    if (entryB != null) {
                        val tA = timingMap[periodA]
                        slotsToWrite += GeneratedTimetableSlot(
                            className = cleanClass,
                            section = cleanSec,
                            dayOfWeek = day,
                            periodNumber = periodA,
                            startTime = tA?.startTime ?: entryB.startTime,
                            endTime = tA?.endTime ?: entryB.endTime,
                            subjectName = entryB.subjectName,
                            teacherUserId = entryB.teacherUserId,
                            teacherAuthUid = entryB.teacherAuthUid,
                            teacherName = entryB.teacherName,
                            roomNo = entryB.roomNo.ifBlank { "R-$cleanClass$cleanSec" },
                            assignmentId = entryB.assignmentId,
                            activityTags = entryB.activityTags
                        )
                    }
                }
                // If one side was empty, delete the old slots for that emptied period
                if (entryB == null) {
                    timetableEntries.value
                        .filter {
                            it.className.trim().equals(cleanClass, true) &&
                                it.section.trim().ifBlank { "A" }.equals(cleanSec, true) &&
                                it.periodNumber == periodA
                        }
                        .forEach { if (it.id.isNotBlank()) repository.deleteTimetableEntry(it.id) }
                }
                val res = repository.saveTimetableBatchEntries(ownerId, authorizedUids, slotsToWrite)
                res.onSuccess {
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "कक्षा $cleanClass$cleanSec: P$periodA ↔ P$periodB टकराव-मुक्त स्वैप (सोम–शनि) सफल!"
                    )
                    _statusMessage.value = msg
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "पीरियड स्वैप विफल।", "timetable_entries")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- LIVE DAILY TEACHER ATTENDANCE & PROXY ARRANGEMENT ---

    fun markTeacherDailyAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        dateIso: String,
        teacherKey: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        status: TeacherDailyAttendanceStatus,
        remark: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन शिक्षक उपस्थिति दर्ज कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.saveDailyTeacherAttendance(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    dateIso = dateIso,
                    teacherKey = teacherKey,
                    teacherUserId = teacherUserId,
                    teacherAuthUid = teacherAuthUid,
                    teacherName = teacherName,
                    status = status,
                    remark = remark
                )
                res.onSuccess {
                    _lastAttendanceSyncMillis.value = System.currentTimeMillis()
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "$teacherName ($dateIso): ${status.englishLabel} / ${status.hindiLabel} दर्ज।"
                    )
                    _statusMessage.value = msg
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "शिक्षक उपस्थिति सेव विफल।", "staff_daily_attendance")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun markAllTeachersPresentForDate(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        dateIso: String,
        teachers: List<DailyTeacherAttendanceRecord>,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन सभी शिक्षकों की उपस्थिति दर्ज कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.bulkMarkAllTeachersPresent(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    dateIso = dateIso,
                    teachers = teachers
                )
                res.onSuccess { count ->
                    _lastAttendanceSyncMillis.value = System.currentTimeMillis()
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "$dateIso: सभी $count शिक्षक 'उपस्थित (Present)' चिह्नित किए गए।"
                    )
                    _statusMessage.value = msg
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "सभी शिक्षक उपस्थिति सेव विफल।", "staff_daily_attendance")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveDirectProxyArrangement(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        startTime: String,
        endTime: String,
        className: String,
        section: String,
        subjectName: String,
        absentTeacherUserId: String,
        absentTeacherAuthUid: String,
        absentTeacherName: String,
        substituteTeacherUserId: String,
        substituteTeacherAuthUid: String,
        substituteTeacherName: String,
        substituteTeacherEmail: String,
        reason: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन प्रॉक्सी अरेंजमेंट कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.saveTeacherArrangement(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    dateIso = dateIso,
                    dayOfWeek = dayOfWeek,
                    periodNumber = periodNumber,
                    startTime = startTime,
                    endTime = endTime,
                    className = className,
                    section = section,
                    subjectName = subjectName,
                    absentTeacherUserId = absentTeacherUserId,
                    absentTeacherAuthUid = absentTeacherAuthUid,
                    absentTeacherName = absentTeacherName,
                    substituteTeacherUserId = substituteTeacherUserId,
                    substituteTeacherAuthUid = substituteTeacherAuthUid,
                    substituteTeacherName = substituteTeacherName,
                    substituteTeacherEmail = substituteTeacherEmail,
                    reason = reason
                )
                res.onSuccess {
                    _lastAttendanceSyncMillis.value = System.currentTimeMillis()
                    val msg = FirestoreCacheConfigurator.writeFeedback(
                        "प्रॉक्सी अरेंजमेंट सेव: P$periodNumber (कक्षा $className$section, $subjectName) → $substituteTeacherName।"
                    )
                    _statusMessage.value = msg
                    onComplete(true, msg)
                }.onFailure { err ->
                    val msg = formatWriteError(err, "प्रॉक्सी अरेंजमेंट सेव विफल।", "daily_teacher_arrangements")
                    _statusMessage.value = msg
                    onComplete(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
