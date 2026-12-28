package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.AttendanceLockStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.EffectivePermissions
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.repository.AttendanceRepository
import com.example.data.repository.FirestoreAttendanceRepository
import com.example.util.AttendanceApprovalEngine
import com.example.util.AttendanceApprovalStatus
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Dedicated [ViewModel] responsible for loading, observing, toggling, and persisting student
 * daily attendance records via [AttendanceRepository] (Cloud Firestore).
 */
class AttendanceViewModel(
    private val attendanceRepository: AttendanceRepository,
    val currentUserId: String
) : ViewModel() {

    private val _selectedDateIso = MutableStateFlow(todayIso())
    val selectedDateIso: StateFlow<String> = _selectedDateIso.asStateFlow()

    private val _selectedClass = MutableStateFlow("")
    val selectedClass: StateFlow<String> = _selectedClass.asStateFlow()

    private val _selectedSection = MutableStateFlow("A")
    val selectedSection: StateFlow<String> = _selectedSection.asStateFlow()

    private val _draftEntries = MutableStateFlow<Map<String, AttendanceStatus>>(emptyMap())
    val draftEntries: StateFlow<Map<String, AttendanceStatus>> = _draftEntries.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _centralSchoolOwnerId = MutableStateFlow<String?>(null)

    private val _optimisticAttendanceOverrides = MutableStateFlow<Map<String, AttendanceRecord>>(emptyMap())
    private val _optimisticDeletedRecordIds = MutableStateFlow<Set<String>>(emptySet())

    fun setCentralSchoolOwnerId(ownerId: String?) {
        _centralSchoolOwnerId.value = ownerId?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun recordKey(dateIso: String, className: String, section: String): String =
        "${dateIso.trim()}|${className.trim().lowercase(Locale.ROOT)}|${section.trim().ifBlank { "A" }.lowercase(Locale.ROOT)}"

    /**
     * Live real-time stream of all shared central school daily attendance records from Firestore,
     * merged with optimistic local updates so offline saves appear immediately.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val attendanceRecordsState: StateFlow<UiState<List<AttendanceRecord>>> =
        _centralSchoolOwnerId
            .flatMapLatest { ownerId ->
                if (ownerId.isNullOrBlank()) {
                    flowOf<UiState<List<AttendanceRecord>>>(UiState.Success(emptyList()))
                } else {
                    combine(
                        attendanceRepository.observeAttendanceForSchool(currentUserId, ownerId)
                            .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
                            .catch { error ->
                                val firestoreError = generateSequence(error) { it.cause }
                                    .filterIsInstance<FirebaseFirestoreException>()
                                    .firstOrNull()
                                if (firestoreError == null && error is CancellationException) {
                                    throw error
                                }
                                Log.e(TAG, "Attendance stream error", firestoreError ?: error)
                                val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                                    error = firestoreError ?: error,
                                    fallback = "उपस्थिति डेटा लोड करने में त्रुटि हुई।",
                                    isWriteOperation = false
                                )
                                if (safeMsg == null) {
                                    emit(UiState.Success(emptyList()))
                                } else {
                                    emit(UiState.Error(safeMsg))
                                }
                            },
                        _optimisticAttendanceOverrides,
                        _optimisticDeletedRecordIds
                    ) { baseState, overrides, deletedIds ->
                        if (baseState !is UiState.Success) {
                            baseState
                        } else {
                            val filtered = baseState.data.filterNot { it.id in deletedIds }
                            if (overrides.isEmpty()) {
                                UiState.Success(filtered)
                            } else {
                                val mergedByKey = linkedMapOf<String, AttendanceRecord>()
                                filtered.forEach { rec ->
                                    mergedByKey[recordKey(rec.dateIso, rec.className, rec.section)] = rec
                                }
                                overrides.forEach { (key, localRec) ->
                                    if (localRec.id !in deletedIds) {
                                        val cloudRec = mergedByKey[key]
                                        if (cloudRec == null || localRec.submittedAtMillis >= cloudRec.submittedAtMillis) {
                                            mergedByKey[key] = localRec
                                        }
                                    }
                                }
                                UiState.Success(mergedByKey.values.toList())
                            }
                        }
                    }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Lazily,
                initialValue = UiState.Loading
            )

    /**
     * Attendance records filtered to the currently selected [selectedDateIso].
     */
    val recordsForSelectedDate: StateFlow<List<AttendanceRecord>> =
        combine(attendanceRecordsState, _selectedDateIso) { state, dateIso ->
            (state as? UiState.Success)?.data
                .orEmpty()
                .filter { it.dateIso == dateIso }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = emptyList()
        )

    /**
     * The saved Firestore [AttendanceRecord] for the currently selected date, class, and section,
     * or `null` if attendance has not been recorded yet for that combination.
     */
    val selectedClassRecord: StateFlow<AttendanceRecord?> =
        combine(recordsForSelectedDate, _selectedClass, _selectedSection) { dateRecords, cls, sec ->
            if (cls.isBlank() || sec.isBlank()) {
                null
            } else {
                dateRecords.firstOrNull {
                    it.className.equals(cls.trim(), ignoreCase = true) &&
                        it.section.equals(sec.trim(), ignoreCase = true)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Lazily,
            initialValue = null
        )

    fun selectDate(dateIso: String) {
        val cleaned = dateIso.trim()
        if (FirestoreAttendanceRepository.isValidDateIso(cleaned)) {
            _selectedDateIso.value = cleaned
        }
    }

    fun shiftSelectedDate(deltaDays: Int) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        runCatching { sdf.parse(_selectedDateIso.value) }.getOrNull()?.let { cal.time = it }
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        _selectedDateIso.value = sdf.format(cal.time)
    }

    fun selectToday() {
        _selectedDateIso.value = todayIso()
    }

    fun selectClassAndSection(className: String, section: String) {
        _selectedClass.value = className.trim()
        _selectedSection.value = section.trim().ifBlank { "A" }
    }

    /**
     * Populates [draftEntries] for a class roster using any existing saved [AttendanceRecord],
     * defaulting unmarked students to [AttendanceStatus.PRESENT].
     */
    fun initializeDraftForStudents(
        students: List<Student>,
        existingRecord: AttendanceRecord?
    ) {
        val savedEntries = existingRecord?.entries.orEmpty()
        _draftEntries.value = students.associate { student ->
            val saved = savedEntries[student.id]
            student.id to if (saved != null) {
                AttendanceStatus.safeValueOf(saved)
            } else {
                AttendanceStatus.PRESENT
            }
        }
    }

    /**
     * Toggles a student between [AttendanceStatus.PRESENT] and [AttendanceStatus.ABSENT]
     * in the local draft register.
     */
    fun toggleStudentAttendance(studentId: String, isPresent: Boolean) {
        if (studentId.isBlank()) return
        val nextStatus = if (isPresent) AttendanceStatus.PRESENT else AttendanceStatus.ABSENT
        _draftEntries.update { current -> current + (studentId to nextStatus) }
    }

    /**
     * Sets an explicit [AttendanceStatus] (`PRESENT`, `ABSENT`, or `LEAVE`) for [studentId].
     */
    fun setStudentStatus(studentId: String, status: AttendanceStatus) {
        if (studentId.isBlank()) return
        _draftEntries.update { current -> current + (studentId to status) }
    }

    /**
     * Marks every student in [studentIds] with the given [status] in the local draft register.
     */
    fun markAllStatus(studentIds: List<String>, status: AttendanceStatus) {
        _draftEntries.update { current ->
            val updated = current.toMutableMap()
            studentIds.forEach { id ->
                if (id.isNotBlank()) updated[id] = status
            }
            updated
        }
    }

    private fun putOptimisticRecord(
        ownerId: String,
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, String>,
        markedByRole: StaffRole,
        markedByNameOverride: String?,
        isAutoApproved: Boolean,
        lockStatus: AttendanceLockStatus = if (isAutoApproved) AttendanceLockStatus.LOCKED else AttendanceLockStatus.DRAFT
    ) {
        val cleanOwner = ownerId.trim()
        val cleanDate = dateIso.trim()
        val cleanClass = className.trim()
        val cleanSec = section.trim().ifBlank { "A" }
        val key = recordKey(cleanDate, cleanClass, cleanSec)
        val recordId = FirestoreAttendanceRepository.buildRecordId(cleanOwner, cleanDate, cleanClass, cleanSec)
        val counts = FirestoreAttendanceRepository.summarizeCounts(entries)
        val marker = markedByNameOverride?.trim()?.takeIf { it.isNotBlank() } ?: "Staff"
        val nowMillis = System.currentTimeMillis()
        val optimistic = AttendanceRecord(
            id = recordId,
            ownerId = cleanOwner,
            dateIso = cleanDate,
            className = cleanClass,
            section = cleanSec,
            totalStudents = counts.totalStudents,
            presentCount = counts.presentCount,
            absentCount = counts.absentCount,
            leaveCount = counts.leaveCount,
            entries = entries,
            markedByUid = currentUserId,
            markedByName = marker,
            markedByRole = markedByRole.name,
            markedBy = currentUserId,
            lockStatus = lockStatus.name,
            approvalStatus = if (isAutoApproved) {
                AttendanceApprovalStatus.APPROVED.name
            } else {
                AttendanceApprovalStatus.PENDING_APPROVAL.name
            },
            autoApproved = isAutoApproved,
            submittedAtMillis = nowMillis,
            syncStatus = if (FirestoreCacheConfigurator.isOnlineNow()) "SYNCED" else "PENDING"
        )
        _optimisticDeletedRecordIds.update { it - recordId }
        _optimisticAttendanceOverrides.update { it + (key to optimistic) }
    }

    /**
     * Explicitly loads all accessible attendance records from Firestore in a one-shot call.
     */
    fun loadAttendanceRecords(onComplete: (List<AttendanceRecord>) -> Unit = {}) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val result = attendanceRepository.getAttendanceRecords(currentUserId)
                result.onSuccess { records ->
                    onComplete(records)
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "उपस्थिति लोड विफल: नेटवर्क जांचें",
                        isWriteOperation = false
                    )
                    if (safeMsg != null) {
                        val message = "उपस्थिति लोड विफल: $safeMsg"
                        _errorMessage.value = message
                        _statusMessage.value = message
                    }
                    onComplete(emptyList())
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Explicitly loads a single class-section's attendance document for [dateIso] from Firestore
     * and optionally populates [draftEntries] if [roster] is provided.
     */
    fun loadAttendanceForClass(
        ownerId: String,
        dateIso: String,
        className: String,
        section: String,
        roster: List<Student> = emptyList(),
        onLoaded: (AttendanceRecord?) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val result = attendanceRepository.getAttendanceForClassAndDate(
                    ownerId = ownerId,
                    dateIso = dateIso,
                    className = className,
                    section = section
                )
                result.onSuccess { record ->
                    if (roster.isNotEmpty()) {
                        initializeDraftForStudents(roster, record)
                    }
                    onLoaded(record)
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "कक्षा उपस्थिति लोड विफल",
                        isWriteOperation = false
                    )
                    if (safeMsg != null) {
                        val message = "कक्षा उपस्थिति लोड विफल: $safeMsg"
                        _errorMessage.value = message
                        _statusMessage.value = message
                    }
                    onLoaded(null)
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Saves the full class-section daily attendance register to Cloud Firestore.
     */
    fun saveAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        dateIso: String,
        className: String,
        section: String,
        entries: Map<String, AttendanceStatus>,
        permissions: EffectivePermissions,
        markedByNameOverride: String? = null,
        holidayDatesIso: Set<String> = emptySet(),
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (!permissions.canMarkAttendance) {
                val msg = "प्रिंसिपल द्वारा उपस्थिति दर्ज करने की अनुमति बंद है।"
                _errorMessage.value = msg
                _statusMessage.value = msg
                onComplete(false)
                return@launch
            }
            com.example.util.SchoolHolidayCalendarHelper.validateAttendanceDateAllowed(dateIso, holidayDatesIso)?.let { blockedMsg ->
                _errorMessage.value = blockedMsg
                _statusMessage.value = blockedMsg
                onComplete(false)
                return@launch
            }
            if (entries.isEmpty()) {
                val msg = "सेव करने के लिए कम से कम एक विद्यार्थी की उपस्थिति आवश्यक है।"
                _errorMessage.value = msg
                _statusMessage.value = msg
                onComplete(false)
                return@launch
            }

            val role = permissions.activeRole
            val isAutoApproved = AttendanceApprovalEngine.shouldAutoApprove(
                role = role,
                rawRole = role.name,
                canApproveAttendance = permissions.canApproveAttendance
            )
            _isSaving.value = true
            _errorMessage.value = null

            try {
                val stringEntries = entries.mapValues { it.value.name }
                val result = attendanceRepository.saveAttendance(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    dateIso = dateIso,
                    className = className,
                    section = section,
                    entries = stringEntries,
                    markedByRole = role,
                    markedByNameOverride = markedByNameOverride,
                    canApproveAttendance = permissions.canApproveAttendance
                )

                result.onSuccess {
                    putOptimisticRecord(
                        ownerId = ownerId,
                        dateIso = dateIso,
                        className = className,
                        section = section,
                        entries = stringEntries,
                        markedByRole = role,
                        markedByNameOverride = markedByNameOverride,
                        isAutoApproved = isAutoApproved
                    )
                    com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                        sessionId = FirestoreAttendanceRepository.buildRecordId(ownerId, dateIso, className, section),
                        dateIso = dateIso,
                        className = className,
                        section = section,
                        entries = stringEntries,
                        markedByUid = currentUserId,
                        markedByName = markedByNameOverride?.trim()?.takeIf { it.isNotBlank() } ?: "Staff",
                        markedByRole = role.name,
                        lockStatus = if (isAutoApproved) AttendanceLockStatus.LOCKED.name else AttendanceLockStatus.DRAFT.name,
                        approvalStatus = if (isAutoApproved) AttendanceApprovalStatus.APPROVED.name else AttendanceApprovalStatus.PENDING_APPROVAL.name,
                        recomputeCountsFromRecords = false
                    )
                    _selectedDateIso.value = dateIso
                    _selectedClass.value = className.trim()
                    _selectedSection.value = section.trim()
                    val onlineMsg = if (isAutoApproved) {
                        "कक्षा $className-$section की उपस्थिति ($dateIso) स्वतः अनुमोदित (Auto-Approved) होकर सेव की गई।"
                    } else {
                        "कक्षा $className-$section की उपस्थिति ($dateIso) सेव की गई।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    onComplete(true)
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "उपस्थिति सेव विफल: त्रुटि",
                        isWriteOperation = true
                    )
                    if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        putOptimisticRecord(
                            ownerId = ownerId,
                            dateIso = dateIso,
                            className = className,
                            section = section,
                            entries = stringEntries,
                            markedByRole = role,
                            markedByNameOverride = markedByNameOverride,
                            isAutoApproved = isAutoApproved
                        )
                        com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                            sessionId = FirestoreAttendanceRepository.buildRecordId(ownerId, dateIso, className, section),
                            dateIso = dateIso,
                            className = className,
                            section = section,
                            entries = stringEntries,
                            markedByUid = currentUserId,
                            markedByName = markedByNameOverride?.trim()?.takeIf { it.isNotBlank() } ?: "Staff",
                            markedByRole = role.name,
                            lockStatus = if (isAutoApproved) AttendanceLockStatus.LOCKED.name else AttendanceLockStatus.DRAFT.name,
                            approvalStatus = if (isAutoApproved) AttendanceApprovalStatus.APPROVED.name else AttendanceApprovalStatus.PENDING_APPROVAL.name,
                            recomputeCountsFromRecords = false
                        )
                        _statusMessage.value = safeMsg
                        onComplete(true)
                    } else {
                        val msg = "उपस्थिति सेव विफल: ${safeMsg ?: "त्रुटि"}"
                        _errorMessage.value = msg
                        _statusMessage.value = msg
                        onComplete(false)
                    }
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    /**
     * Saves or updates attendance for a single student on [dateIso] by merging into the
     * class-section's Firestore document.
     */
    fun saveSingleStudentAttendance(
        ownerId: String,
        authorizedUids: List<String>,
        student: Student,
        dateIso: String,
        status: AttendanceStatus,
        permissions: EffectivePermissions,
        markedByNameOverride: String? = null,
        holidayDatesIso: Set<String> = emptySet(),
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (!permissions.canMarkAttendance) {
                val msg = "प्रिंसिपल द्वारा उपस्थिति दर्ज करने की अनुमति बंद है।"
                _errorMessage.value = msg
                _statusMessage.value = msg
                onComplete(false)
                return@launch
            }
            com.example.util.SchoolHolidayCalendarHelper.validateAttendanceDateAllowed(dateIso, holidayDatesIso)?.let { blockedMsg ->
                _errorMessage.value = blockedMsg
                _statusMessage.value = blockedMsg
                onComplete(false)
                return@launch
            }

            val role = permissions.activeRole
            _isSaving.value = true
            _errorMessage.value = null

            try {
                val result = attendanceRepository.saveSingleStudentAttendance(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    student = student,
                    dateIso = dateIso,
                    status = status,
                    markedByRole = role,
                    markedByNameOverride = markedByNameOverride,
                    canApproveAttendance = permissions.canApproveAttendance
                )

                result.onSuccess {
                    _selectedDateIso.value = dateIso
                    val existing = (attendanceRecordsState.value as? UiState.Success)?.data
                        .orEmpty()
                        .firstOrNull {
                            it.dateIso == dateIso &&
                                it.className.equals(student.className, ignoreCase = true) &&
                                it.section.equals(student.section, ignoreCase = true)
                        }
                    val isAutoApprovedSingle = AttendanceApprovalEngine.shouldAutoApprove(
                        role = role,
                        rawRole = role.name,
                        canApproveAttendance = permissions.canApproveAttendance
                    )
                    val mergedEntries = (existing?.entries.orEmpty()) + (student.id to status.name)
                    putOptimisticRecord(
                        ownerId = ownerId,
                        dateIso = dateIso,
                        className = student.className,
                        section = student.section,
                        entries = mergedEntries,
                        markedByRole = role,
                        markedByNameOverride = markedByNameOverride,
                        isAutoApproved = isAutoApprovedSingle
                    )
                    com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                        sessionId = FirestoreAttendanceRepository.buildRecordId(ownerId, dateIso, student.className, student.section),
                        dateIso = dateIso,
                        className = student.className,
                        section = student.section,
                        entries = mergedEntries,
                        markedByUid = currentUserId,
                        markedByName = markedByNameOverride?.trim()?.takeIf { it.isNotBlank() } ?: "Staff",
                        markedByRole = role.name,
                        lockStatus = if (isAutoApprovedSingle) AttendanceLockStatus.LOCKED.name else AttendanceLockStatus.DRAFT.name,
                        approvalStatus = if (isAutoApprovedSingle) AttendanceApprovalStatus.APPROVED.name else AttendanceApprovalStatus.PENDING_APPROVAL.name,
                        recomputeCountsFromRecords = existing == null
                    )
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${student.name} (${student.className}-${student.section}) की उपस्थिति ($dateIso: ${status.hindiLabel}) Firestore में सेव की गई।"
                    )
                    onComplete(true)
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "त्रुटि",
                        isWriteOperation = true
                    )
                    if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        val isAutoApprovedSingle = AttendanceApprovalEngine.shouldAutoApprove(
                            role = role,
                            rawRole = role.name,
                            canApproveAttendance = permissions.canApproveAttendance
                        )
                        val existing = (attendanceRecordsState.value as? UiState.Success)?.data
                            .orEmpty()
                            .firstOrNull {
                                it.dateIso == dateIso &&
                                    it.className.equals(student.className, ignoreCase = true) &&
                                    it.section.equals(student.section, ignoreCase = true)
                            }
                        val mergedEntries = (existing?.entries.orEmpty()) + (student.id to status.name)
                        putOptimisticRecord(
                            ownerId = ownerId,
                            dateIso = dateIso,
                            className = student.className,
                            section = student.section,
                            entries = mergedEntries,
                            markedByRole = role,
                            markedByNameOverride = markedByNameOverride,
                            isAutoApproved = isAutoApprovedSingle
                        )
                        com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                            sessionId = FirestoreAttendanceRepository.buildRecordId(ownerId, dateIso, student.className, student.section),
                            dateIso = dateIso,
                            className = student.className,
                            section = student.section,
                            entries = mergedEntries,
                            markedByUid = currentUserId,
                            markedByName = markedByNameOverride?.trim()?.takeIf { it.isNotBlank() } ?: "Staff",
                            markedByRole = role.name,
                            lockStatus = if (isAutoApprovedSingle) AttendanceLockStatus.LOCKED.name else AttendanceLockStatus.DRAFT.name,
                            approvalStatus = if (isAutoApprovedSingle) AttendanceApprovalStatus.APPROVED.name else AttendanceApprovalStatus.PENDING_APPROVAL.name,
                            recomputeCountsFromRecords = existing == null
                        )
                        _statusMessage.value = safeMsg
                        onComplete(true)
                    } else {
                        val msg = "उपस्थिति सेव विफल: ${safeMsg ?: "त्रुटि"}"
                        _errorMessage.value = msg
                        _statusMessage.value = msg
                        onComplete(false)
                    }
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    /**
     * Marks a single student's attendance immediately upon scanning their Student ID QR code
     * and returns both success flag and human-readable error feedback for the live scanner HUD.
     */
    fun saveSingleStudentAttendanceFromQr(
        ownerId: String,
        authorizedUids: List<String>,
        student: Student,
        dateIso: String,
        status: AttendanceStatus,
        permissions: EffectivePermissions,
        markedByNameOverride: String? = null,
        holidayDatesIso: Set<String> = emptySet(),
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            if (!permissions.canMarkAttendance && !permissions.actingAsPrincipal) {
                val msg = "प्रिंसिपल द्वारा उपस्थिति दर्ज करने की अनुमति बंद है।"
                _errorMessage.value = msg
                onResult(false, msg)
                return@launch
            }
            com.example.util.SchoolHolidayCalendarHelper.validateAttendanceDateAllowed(dateIso, holidayDatesIso)?.let { blockedMsg ->
                _errorMessage.value = blockedMsg
                onResult(false, blockedMsg)
                return@launch
            }

            val role = permissions.activeRole
            val result = attendanceRepository.saveSingleStudentAttendance(
                ownerId = ownerId,
                authorizedUids = authorizedUids,
                student = student,
                dateIso = dateIso,
                status = status,
                markedByRole = role,
                markedByNameOverride = markedByNameOverride,
                canApproveAttendance = permissions.canApproveAttendance
            )

            val isAutoApprovedQr = AttendanceApprovalEngine.shouldAutoApprove(
                role = role,
                rawRole = role.name,
                canApproveAttendance = permissions.canApproveAttendance
            )
            result.onSuccess {
                _selectedDateIso.value = dateIso
                val existing = (attendanceRecordsState.value as? UiState.Success)?.data
                    .orEmpty()
                    .firstOrNull {
                        it.dateIso == dateIso &&
                            it.className.equals(student.className, ignoreCase = true) &&
                            it.section.equals(student.section, ignoreCase = true)
                    }
                val mergedEntries = (existing?.entries.orEmpty()) + (student.id to status.name)
                com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                    sessionId = FirestoreAttendanceRepository.buildRecordId(ownerId, dateIso, student.className, student.section),
                    dateIso = dateIso,
                    className = student.className,
                    section = student.section,
                    entries = mergedEntries,
                    markedByUid = currentUserId,
                    markedByName = markedByNameOverride?.trim()?.takeIf { it.isNotBlank() } ?: "Staff",
                    markedByRole = role.name,
                    lockStatus = if (isAutoApprovedQr) AttendanceLockStatus.LOCKED.name else AttendanceLockStatus.DRAFT.name,
                    approvalStatus = if (isAutoApprovedQr) AttendanceApprovalStatus.APPROVED.name else AttendanceApprovalStatus.PENDING_APPROVAL.name,
                    recomputeCountsFromRecords = existing == null
                )
                onResult(true, null)
            }.onFailure { err ->
                val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                    error = err,
                    fallback = "Firestore उपस्थिति अपडेट विफल हुआ।",
                    isWriteOperation = true
                )
                if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                    val existing = (attendanceRecordsState.value as? UiState.Success)?.data
                        .orEmpty()
                        .firstOrNull {
                            it.dateIso == dateIso &&
                                it.className.equals(student.className, ignoreCase = true) &&
                                it.section.equals(student.section, ignoreCase = true)
                        }
                    val mergedEntries = (existing?.entries.orEmpty()) + (student.id to status.name)
                    com.example.data.migration.HostingerSyncManager.recordLocalAttendanceChange(
                        sessionId = FirestoreAttendanceRepository.buildRecordId(ownerId, dateIso, student.className, student.section),
                        dateIso = dateIso,
                        className = student.className,
                        section = student.section,
                        entries = mergedEntries,
                        markedByUid = currentUserId,
                        markedByName = markedByNameOverride?.trim()?.takeIf { it.isNotBlank() } ?: "Staff",
                        markedByRole = role.name,
                        lockStatus = if (isAutoApprovedQr) AttendanceLockStatus.LOCKED.name else AttendanceLockStatus.DRAFT.name,
                        approvalStatus = if (isAutoApprovedQr) AttendanceApprovalStatus.APPROVED.name else AttendanceApprovalStatus.PENDING_APPROVAL.name,
                        recomputeCountsFromRecords = existing == null
                    )
                    onResult(true, safeMsg)
                } else {
                    val msg = safeMsg ?: "Firestore उपस्थिति अपडेट विफल हुआ।"
                    _errorMessage.value = msg
                    onResult(false, msg)
                }
            }
        }
    }

    /**
     * Deletes a saved attendance register document (Admin / Principal only).
     */
    fun deleteAttendanceRecord(
        recordId: String,
        permissions: EffectivePermissions,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (!permissions.actingAsPrincipal) {
                val msg = "केवल प्रिंसिपल / एडमिन उपस्थिति रिकॉर्ड हटा सकते हैं।"
                _errorMessage.value = msg
                _statusMessage.value = msg
                onComplete(false)
                return@launch
            }
            _isSaving.value = true
            _errorMessage.value = null
            _optimisticDeletedRecordIds.update { it + recordId }
            try {
                val result = attendanceRepository.deleteAttendanceRecord(recordId)
                result.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("उपस्थिति रिकॉर्ड हटाया गया।")
                    onComplete(true)
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "त्रुटि",
                        isWriteOperation = true
                    )
                    if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = safeMsg
                        onComplete(true)
                    } else {
                        _optimisticDeletedRecordIds.update { it - recordId }
                        val msg = "रिकॉर्ड हटाने में त्रुटि: ${safeMsg ?: "त्रुटि"}"
                        _errorMessage.value = msg
                        _statusMessage.value = msg
                        onComplete(false)
                    }
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun reviewAttendanceSubmission(
        ownerId: String,
        record: AttendanceRecord,
        decision: com.example.util.AttendanceApprovalDecision,
        remark: String,
        permissions: EffectivePermissions,
        actorName: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            try {
                val result = attendanceRepository.reviewAttendanceSubmission(
                    ownerId = ownerId,
                    record = record,
                    decision = decision,
                    remark = remark,
                    actorRole = permissions.activeRole,
                    actorName = actorName,
                    canApproveAttendance = permissions.canApproveAttendance
                )
                result.onSuccess {
                    val key = recordKey(record.dateIso, record.className, record.section)
                    val updated = record.copy(
                        approvalStatus = decision.targetStatus.name,
                        approvedByUid = currentUserId,
                        approvedByName = actorName,
                        approvedByRole = permissions.activeRole.name,
                        approvedAtMillis = System.currentTimeMillis(),
                        approvalRemark = remark,
                        submittedAtMillis = System.currentTimeMillis()
                    )
                    _optimisticAttendanceOverrides.update { it + (key to updated) }
                    val onlineMsg = when (decision) {
                        com.example.util.AttendanceApprovalDecision.APPROVE ->
                            "कक्षा ${record.className}-${record.section} (${record.dateIso}) की उपस्थिति स्वीकृत व लॉक की गई।"
                        com.example.util.AttendanceApprovalDecision.RETURN_FOR_CORRECTION ->
                            "कक्षा ${record.className}-${record.section} (${record.dateIso}) सुधार हेतु शिक्षक को वापस भेजी गई।"
                        com.example.util.AttendanceApprovalDecision.REJECT ->
                            "कक्षा ${record.className}-${record.section} (${record.dateIso}) की उपस्थिति अस्वीकृत की गई (इतिहास सुरक्षित)।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    onComplete(true)
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "अनुमोदन क्रिया विफल रही।",
                        isWriteOperation = true
                    )
                    val msg = safeMsg ?: "अनुमोदन क्रिया विफल रही।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                        onComplete(true)
                    } else {
                        _errorMessage.value = msg
                        _statusMessage.value = msg
                        onComplete(false)
                    }
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun repairStuckAdminAttendance(
        ownerId: String,
        records: List<AttendanceRecord>,
        actorName: String,
        actorRole: StaffRole,
        onComplete: (Int, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            try {
                val result = attendanceRepository.repairStuckAdminAttendanceRecords(
                    ownerId = ownerId,
                    records = records,
                    actorName = actorName,
                    actorRole = actorRole
                )
                result.onSuccess { repaired ->
                    val onlineMsg = if (repaired > 0) {
                        "$repaired स्टक एडमिन उपस्थिति रिकॉर्ड स्वतः अनुमोदित (APPROVED) किए गए।"
                    } else {
                        "कोई स्टक एडमिन उपस्थिति रिकॉर्ड नहीं मिला।"
                    }
                    _statusMessage.value = if (repaired > 0) {
                        FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    } else {
                        onlineMsg
                    }
                    onComplete(repaired, null)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        error = err,
                        fallback = "स्टक उपस्थिति सुधारने में त्रुटि हुई।",
                        isWriteOperation = true
                    ) ?: "स्टक उपस्थिति सुधारने में त्रुटि हुई।"
                    _errorMessage.value = msg
                    _statusMessage.value = msg
                    onComplete(0, msg)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    companion object {
        private const val TAG = "AttendanceViewModel"
        private const val STOP_TIMEOUT_MS = 5_000L

        fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
