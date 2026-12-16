package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.StaffRecord
import com.example.data.repository.BulkStaffRecordImportResult
import com.example.data.repository.OfflineSchoolCacheRepository
import com.example.data.repository.StaffManagementRepository
import com.example.util.NetworkConnectivityMonitor
import com.example.util.OfflineSyncNotificationHelper
import com.example.util.isLikelyOfflineError
import com.example.util.mergeCloudAndPendingOfflineTeachers
import com.example.util.newOfflineTeacherId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ViewModel for the `/staff_records` Staff & Teacher Master Directory & Bulk Import module.
 * Exposes a clean 1-arg `(Application)` constructor so AndroidViewModelFactory never fails.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StaffManagementViewModel(
    application: Application,
    private val repository: StaffManagementRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, StaffManagementRepository(application))

    private val offlineCacheRepository = OfflineSchoolCacheRepository(application)

    private val _centralOwnerId = MutableStateFlow("")
    val centralOwnerId: StateFlow<String> = _centralOwnerId.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val cloudStaffWithDuplicates = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList<StaffRecord>() to 0)
            else repository.observeStaffRecordsWithDuplicateCount(ownerId)
                .catch { emit(emptyList<StaffRecord>() to 0) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList<StaffRecord>() to 0)

    val duplicateStaffCount: StateFlow<Int> = cloudStaffWithDuplicates
        .combine(flowOf(Unit)) { pair, _ -> pair.second }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), 0)

    val staffRecords: StateFlow<List<StaffRecord>> = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else combine(
                cloudStaffWithDuplicates,
                offlineCacheRepository.allTeachers.catch { emit(emptyList()) },
                offlineCacheRepository.pendingSyncTeachers.catch { emit(emptyList()) }
            ) { cloudPair, cachedAll, pendingLocal ->
                val cloudList = cloudPair.first
                val base = if (cloudList.isNotEmpty() || NetworkConnectivityMonitor.isOnlineNow(getApplication())) {
                    cloudList
                } else {
                    cachedAll
                }
                mergeCloudAndPendingOfflineTeachers(base, pendingLocal)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun bindCentralOwnerId(ownerId: String) {
        val clean = ownerId.trim()
        if (clean.isNotBlank() && _centralOwnerId.value != clean) {
            _centralOwnerId.value = clean
        }
    }

    fun clearFeedback() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun saveStaffRecord(
        record: StaffRecord,
        actorName: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) {
            _errorMessage.value = "विद्यालय डेटाबेस अभी जुड़ा नहीं है। कृपया प्रतीक्षा करें।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null

            val appContext = getApplication<Application>()
            if (!NetworkConnectivityMonitor.isOnlineNow(appContext)) {
                val localRecord = record.copy(
                    id = record.id.ifBlank { newOfflineTeacherId() },
                    ownerId = ownerId,
                    updatedByName = actorName
                )
                offlineCacheRepository.upsertTeacherLocally(localRecord, syncPending = true)
                OfflineSyncNotificationHelper.postOfflineSavedNotificationIfPermitted(
                    appContext,
                    "शिक्षक/स्टाफ '${record.fullName}'"
                )
                _statusMessage.value =
                    "आप ऑफ़लाइन हैं — '${record.fullName}' लोकल सेव किया गया। ऑनलाइन आते ही ऑटो-सिंक और नोटिफिकेशन मिलेगा।"
                _isBusy.value = false
                onComplete(true)
                return@launch
            }

            val res = withTimeoutOrNull(12_000L) {
                repository.saveStaffRecord(ownerId, record, actorName)
            }
            if (res == null) {
                val localRecord = record.copy(
                    id = record.id.ifBlank { newOfflineTeacherId() },
                    ownerId = ownerId,
                    updatedByName = actorName
                )
                offlineCacheRepository.upsertTeacherLocally(localRecord, syncPending = true)
                OfflineSyncNotificationHelper.postOfflineSavedNotificationIfPermitted(
                    appContext,
                    "शिक्षक/स्टाफ '${record.fullName}'"
                )
                _statusMessage.value =
                    "नेटवर्क अनुपलब्ध — '${record.fullName}' लोकल सेव हुआ। इंटरनेट आते ही ऑटो-सिंक होगा।"
                _isBusy.value = false
                onComplete(true)
                return@launch
            }

            res.onSuccess { savedId ->
                offlineCacheRepository.upsertTeacherLocally(
                    record.copy(id = savedId, ownerId = ownerId, updatedByName = actorName),
                    syncPending = false
                )
                _statusMessage.value = if (record.id.isBlank()) {
                    "${record.fullName} (${record.employeeCode}) का स्टाफ रिकॉर्ड सफलतापूर्वक जोड़ा गया।"
                } else {
                    "${record.fullName} का स्टाफ रिकॉर्ड सफलतापूर्वक अपडेट किया गया।"
                }
                onComplete(true)
            }.onFailure { err ->
                if (isLikelyOfflineError(err)) {
                    val localRecord = record.copy(
                        id = record.id.ifBlank { newOfflineTeacherId() },
                        ownerId = ownerId,
                        updatedByName = actorName
                    )
                    offlineCacheRepository.upsertTeacherLocally(localRecord, syncPending = true)
                    OfflineSyncNotificationHelper.postOfflineSavedNotificationIfPermitted(
                        appContext,
                        "शिक्षक/स्टाफ '${record.fullName}'"
                    )
                    _statusMessage.value =
                        "ऑफ़लाइन लोकल सेव: '${record.fullName}' सुरक्षित सेव है। ऑनलाइन आते ही ऑटो-सिंक होगा।"
                    onComplete(true)
                } else {
                    _errorMessage.value = err.message ?: "स्टाफ रिकॉर्ड सेव करने में त्रुटि हुई।"
                    onComplete(false)
                }
            }
            _isBusy.value = false
        }
    }

    fun updateStaffPhoto(
        staff: StaffRecord,
        photoBase64: String,
        thumbnailBase64: String,
        actorName: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank() || staff.id.isBlank()) {
            _errorMessage.value = "स्टाफ फोटो अपडेट के लिए वैध रिकॉर्ड उपलब्ध नहीं है।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                val res = repository.updateStaffPhoto(
                    ownerId = ownerId,
                    staffRecordId = staff.id,
                    staffEmail = staff.email,
                    photoBase64 = photoBase64,
                    thumbnailBase64 = thumbnailBase64,
                    actorName = actorName
                )
                res.onSuccess {
                    offlineCacheRepository.upsertTeacherLocally(
                        staff.copy(photoBase64 = photoBase64, updatedByName = actorName),
                        syncPending = !FirestoreCacheConfigurator.isOnlineNow()
                    )
                    val onlineMsg = if (photoBase64.isBlank()) {
                        "${staff.fullName} की फोटो हटाई गई।"
                    } else {
                        "${staff.fullName} की प्रोफ़ाइल फोटो सफलतापूर्वक अपडेट की गई।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    onComplete(true)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "स्टाफ फोटो अपडेट विफल।",
                        isWriteOperation = true
                    ) ?: "स्टाफ फोटो अपडेट विफल।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        offlineCacheRepository.upsertTeacherLocally(
                            staff.copy(photoBase64 = photoBase64, updatedByName = actorName),
                            syncPending = true
                        )
                        _statusMessage.value = msg
                        onComplete(true)
                    } else {
                        _errorMessage.value = msg
                        onComplete(false)
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteStaffRecord(
        record: StaffRecord,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.deleteStaffRecord(record.id)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("${record.fullName} का रिकॉर्ड हटाया गया।")
                        onComplete(true)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err,
                            "स्टाफ रिकॉर्ड हटाने में त्रुटि हुई।",
                            isWriteOperation = true
                        ) ?: "स्टाफ रिकॉर्ड हटाने में त्रुटि हुई।"
                        if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = msg
                            onComplete(true)
                        } else {
                            _errorMessage.value = msg
                            onComplete(false)
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun bulkImportStaffRecords(
        candidates: List<StaffRecord>,
        actorName: String,
        onComplete: (BulkStaffRecordImportResult?) -> Unit = {}
    ) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) {
            _errorMessage.value = "विद्यालय डेटाबेस अभी जुड़ा नहीं है।"
            onComplete(null)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.bulkImportStaffRecords(
                    ownerId = ownerId,
                    candidates = candidates,
                    existingRecords = staffRecords.value,
                    actorName = actorName
                )
                    .onSuccess { outcome ->
                        val onlineMsg = "${outcome.importedCount} स्टाफ/शिक्षक रिकॉर्ड सफलतापूर्वक इम्पोर्ट हुए" +
                            if (outcome.skippedDuplicatesCount > 0) " (${outcome.skippedDuplicatesCount} डुप्लिकेट छोड़े गए)।" else "।"
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                        onComplete(outcome)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err,
                            "बल्क इम्पोर्ट में त्रुटि हुई।",
                            isWriteOperation = true
                        ) ?: "बल्क इम्पोर्ट में त्रुटि हुई।"
                        if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = msg
                        } else {
                            _errorMessage.value = msg
                        }
                        onComplete(null)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    suspend fun bulkUpsertTransportStaffRecordsSuspend(
        candidates: List<StaffRecord>,
        actorName: String
    ): Result<Pair<Int, Int>> {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) {
            return Result.failure(IllegalStateException("विद्यालय डेटाबेस अभी जुड़ा नहीं है।"))
        }
        _isBusy.value = true
        _errorMessage.value = null
        return try {
            repository.bulkUpsertTransportStaffRecords(
                ownerId = ownerId,
                candidates = candidates,
                existingRecords = staffRecords.value,
                actorName = actorName
            )
        } finally {
            _isBusy.value = false
        }
    }

    fun deduplicateStaffDirectory(onComplete: (Int) -> Unit = {}) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) {
            onComplete(0)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.deduplicateStaffRecordsInFirestore(ownerId)
                    .onSuccess { res ->
                        val onlineMsg = if (res.removedDuplicatesCount > 0) {
                            "${res.removedDuplicatesCount} डुप्लिकेट शिक्षक/स्टाफ एंट्री हटाई गईं — अब ${res.uniqueRemaining} यूनिक रिकॉर्ड शेष हैं।"
                        } else {
                            "सभी ${res.uniqueRemaining} शिक्षक/स्टाफ रिकॉर्ड पहले से यूनिक हैं।"
                        }
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                        onComplete(res.removedDuplicatesCount)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err,
                            "डुप्लिकेट सफाई में त्रुटि हुई।",
                            isWriteOperation = true
                        ) ?: "डुप्लिकेट सफाई में त्रुटि हुई।"
                        if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = msg
                        } else {
                            _errorMessage.value = msg
                        }
                        onComplete(0)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun mergeDuplicateStaffProfiles(
        primary: com.example.util.DuplicateStaffCandidate,
        duplicates: List<com.example.util.DuplicateStaffCandidate>,
        actorName: String,
        onComplete: (com.example.util.DuplicateStaffMergeReport?) -> Unit = {}
    ) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) {
            _errorMessage.value = "विद्यालय डेटाबेस अभी जुड़ा नहीं है।"
            onComplete(null)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.mergeDuplicateStaffProfiles(
                    ownerId = ownerId,
                    primary = primary,
                    duplicates = duplicates,
                    actorName = actorName
                )
                    .onSuccess { report ->
                        val totalRelinked = report.relinkedMappings +
                            report.relinkedClassTeachers +
                            report.relinkedTimetablePeriods +
                            report.relinkedAttendance +
                            report.relinkedRubrics +
                            report.relinkedExamSchedules
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "'${report.primaryName}' (${report.primaryId}) में ${report.mergedDuplicateIds.size} डुप्लिकेट आईडी सुरक्षित रूप से मर्ज हुईं — $totalRelinked रिकॉर्ड री-लिंक किए गए।"
                        )
                        onComplete(report)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err,
                            "डुप्लिकेट प्रोफ़ाइल मर्ज करने में त्रुटि हुई।",
                            isWriteOperation = true
                        ) ?: "डुप्लिकेट प्रोफ़ाइल मर्ज करने में त्रुटि हुई।"
                        if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = msg
                        } else {
                            _errorMessage.value = msg
                        }
                        onComplete(null)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
