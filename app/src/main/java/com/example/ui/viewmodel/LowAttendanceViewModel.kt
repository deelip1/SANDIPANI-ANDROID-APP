package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.AttendanceNoticeStatus
import com.example.data.model.AttendancePolicyConfig
import com.example.data.model.NoticeLanguage
import com.example.data.model.StudentAttendanceAnalysisRow
import com.example.data.model.StudentAttendanceNotice
import com.example.data.repository.AttendanceNoticeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel managing real-time Firestore `/attendance_notices` and Super Admin attendance policy updates.
 */
class LowAttendanceViewModel(
    private val repository: AttendanceNoticeRepository = AttendanceNoticeRepository()
) : ViewModel() {

    private var activeOwnerId: String = ""
    private var noticesJob: Job? = null

    private val _notices = MutableStateFlow<List<StudentAttendanceNotice>>(emptyList())
    val notices: StateFlow<List<StudentAttendanceNotice>> = _notices.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun bindOwner(ownerId: String) {
        val clean = ownerId.trim()
        if (clean.isBlank() || clean == activeOwnerId) return
        activeOwnerId = clean
        noticesJob?.cancel()
        noticesJob = viewModelScope.launch {
            repository.observeNotices(clean).collect { list ->
                _notices.value = list
            }
        }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun generateSingleNotice(
        row: StudentAttendanceAnalysisRow,
        academicSession: String,
        policy: AttendancePolicyConfig,
        language: NoticeLanguage = NoticeLanguage.BILINGUAL,
        customTitleHi: String? = null,
        customTitleEn: String? = null,
        customBodyHi: String? = null,
        customBodyEn: String? = null,
        periodStartIso: String = "",
        periodEndIso: String = "",
        initialStatus: AttendanceNoticeStatus = AttendanceNoticeStatus.GENERATED,
        forceAuthorized: Boolean = false,
        onCreated: (StudentAttendanceNotice) -> Unit = {}
    ) {
        if (activeOwnerId.isBlank()) {
            _statusMessage.value = "विद्यालय सत्र लोड हो रहा है, कृपया पुनः प्रयास करें।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.createNotice(
                    ownerId = activeOwnerId,
                    row = row,
                    academicSession = academicSession,
                    policy = policy,
                    existingNotices = _notices.value,
                    language = language,
                    customTitleHi = customTitleHi,
                    customTitleEn = customTitleEn,
                    customBodyHi = customBodyHi,
                    customBodyEn = customBodyEn,
                    periodStartIso = periodStartIso,
                    periodEndIso = periodEndIso,
                    initialStatus = initialStatus,
                    forceAuthorized = forceAuthorized
                )
                res.onSuccess { created ->
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "सूचना ${created.noticeNumber} सफलतापूर्वक तैयार की गई (${created.studentName})।"
                    )
                    onCreated(created)
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err, "सूचना तैयार करने में त्रुटि हुई।", isWriteOperation = true
                    )
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun bulkGenerateNotices(
        eligibleRows: List<StudentAttendanceAnalysisRow>,
        academicSession: String,
        policy: AttendancePolicyConfig,
        language: NoticeLanguage = NoticeLanguage.BILINGUAL,
        periodStartIso: String = "",
        periodEndIso: String = "",
        onCompleted: (List<StudentAttendanceNotice>, Int) -> Unit = { _, _ -> }
    ) {
        if (activeOwnerId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.bulkGenerateNotices(
                    ownerId = activeOwnerId,
                    eligibleRows = eligibleRows,
                    academicSession = academicSession,
                    policy = policy,
                    existingNotices = _notices.value,
                    language = language,
                    periodStartIso = periodStartIso,
                    periodEndIso = periodEndIso
                )
                res.onSuccess { (created, skipped) ->
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${created.size} विद्यार्थियों के लिए सूचनाएं तैयार की गईं (डुप्लिकेट/अपात्र छोड़े गए: $skipped)।"
                    )
                    onCompleted(created, skipped)
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err, "बल्क सूचना निर्माण विफल।", isWriteOperation = true
                    )
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateNotice(
        notice: StudentAttendanceNotice,
        newStatus: AttendanceNoticeStatus = notice.statusEnum,
        newTitleHi: String = notice.noticeTitleHi,
        newTitleEn: String = notice.noticeTitleEn,
        newBodyHi: String = notice.noticeBodyHi,
        newBodyEn: String = notice.noticeBodyEn,
        newLanguage: NoticeLanguage = notice.languageEnum,
        communicationMethod: String = notice.communicationMethod,
        parentAcknowledgement: String = notice.parentAcknowledgement,
        followUpDateIso: String = notice.followUpDateIso,
        remarks: String = notice.remarks,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.updateNotice(
                    notice = notice,
                    newStatus = newStatus,
                    newTitleHi = newTitleHi,
                    newTitleEn = newTitleEn,
                    newBodyHi = newBodyHi,
                    newBodyEn = newBodyEn,
                    newLanguage = newLanguage,
                    communicationMethod = communicationMethod,
                    parentAcknowledgement = parentAcknowledgement,
                    followUpDateIso = followUpDateIso,
                    remarks = remarks
                )
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "सूचना ${notice.noticeNumber} अद्यतन की गई (${newStatus.labelHi})।"
                    )
                    onDone()
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err, "सूचना अद्यतन विफल।", isWriteOperation = true
                    )
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteNotice(noticeId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.deleteNotice(noticeId)
                res.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("सूचना हटाई गई।")
                }.onFailure { err ->
                    _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err, "सूचना हटाने में त्रुटि।", isWriteOperation = true
                    )
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveAttendancePolicy(
        policy: AttendancePolicyConfig,
        isSuperAdmin: Boolean,
        onDone: () -> Unit = {}
    ) {
        if (activeOwnerId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.updateAttendancePolicySettings(
                    ownerId = activeOwnerId,
                    policy = policy,
                    updateThresholds = isSuperAdmin
                )
                res.onSuccess {
                    com.example.data.migration.HostingerSyncManager.recordLocalSchoolHolidaysChange(
                        policy.holidayDatesIso.toSet()
                    )
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "उपस्थिति नीति (Attendance Policy) सफलतापूर्वक सहेजी गई।"
                    )
                    onDone()
                }.onFailure { err ->
                    val safeMsg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err, "उपस्थिति नीति सहेजने में त्रुटि।", isWriteOperation = true
                    )
                    if (safeMsg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        com.example.data.migration.HostingerSyncManager.recordLocalSchoolHolidaysChange(
                            policy.holidayDatesIso.toSet()
                        )
                        onDone()
                    }
                    _statusMessage.value = safeMsg
                }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
