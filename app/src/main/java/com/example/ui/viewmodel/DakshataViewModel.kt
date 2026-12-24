package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.DakshataCompetency
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataDefaults
import com.example.data.model.DakshataExam
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.DakshataRemedialPlan
import com.example.data.model.MarksAuditEntry
import com.example.data.model.MarksSheetStatus
import com.example.data.model.RemedialCompletionStatus
import com.example.data.model.StudentMarkCell
import com.example.data.repository.DakshataRepository
import com.example.data.repository.OfflineSchoolCacheRepository
import com.example.util.NetworkConnectivityMonitor
import com.example.util.OfflineSyncNotificationHelper
import com.example.util.isLikelyOfflineError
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
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ViewModel for the Dakshata Tracker & Student Examination Management System (Classes 1–8).
 * Observes real-time Firestore collections scoped to the central school ownerId and coordinates
 * exam creation, marks entry/approval/locking with audit trail, competency tracking, and remedial plans.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DakshataViewModel(
    application: Application,
    private val repository: DakshataRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, DakshataRepository(application))

    private val offlineCacheRepository = OfflineSchoolCacheRepository(application)

    private val _centralOwnerId = MutableStateFlow("")
    val centralOwnerId: StateFlow<String> = _centralOwnerId.asStateFlow()

    private val _isStudentOrParent = MutableStateFlow(false)

    fun bindIsStudentOrParent(restricted: Boolean) {
        if (_isStudentOrParent.value != restricted) {
            _isStudentOrParent.value = restricted
        }
    }

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val examConfig: StateFlow<DakshataExamConfig> = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(DakshataExamConfig())
            else repository.observeExamConfig(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, DakshataExamConfig())

    val exams: StateFlow<List<DakshataExam>> = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else repository.observeExams(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val marksSheets: StateFlow<List<DakshataMarksSheet>> = combine(_centralOwnerId, _isStudentOrParent) { ownerId, restricted ->
        ownerId to restricted
    }
        .flatMapLatest { (ownerId, restricted) ->
            // Parents and Students MUST NEVER read raw/unpublished dakshata_marks_sheets;
            // they read ONLY their verified linked published_student_results via FamilyWorkflowViewModel.
            if (ownerId.isBlank() || restricted) flowOf(emptyList())
            else repository.observeMarksSheets(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val customCompetencies: StateFlow<List<DakshataCompetency>> = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else repository.observeCustomCompetencies(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val allCompetencies: StateFlow<List<DakshataCompetency>> = combine(
        _centralOwnerId,
        customCompetencies
    ) { ownerId, customList ->
        val builtIn = DakshataDefaults.defaultCompetencyBank().map { it.copy(ownerId = ownerId) }
        val customIds = customList.map { it.id }.toSet()
        builtIn.filter { it.id !in customIds } + customList
    }.stateIn(viewModelScope, SharingStarted.Lazily, DakshataDefaults.defaultCompetencyBank())

    val competencyRecords: StateFlow<List<DakshataCompetencyRecord>> = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else repository.observeCompetencyRecords(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val remedialPlans: StateFlow<List<DakshataRemedialPlan>> = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else repository.observeRemedialPlans(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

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

    fun saveExamConfig(config: DakshataExamConfig) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) {
            _errorMessage.value = "विद्यालय डेटाबेस अभी जुड़ा नहीं है। (School database not ready.)"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            val scopedConfig = config.copy(ownerId = ownerId)
            val appContext = getApplication<Application>()

            if (!NetworkConnectivityMonitor.isOnlineNow(appContext)) {
                offlineCacheRepository.saveExamConfigSubjectsPendingLocally(scopedConfig)
                OfflineSyncNotificationHelper.postOfflineSavedNotificationIfPermitted(
                    appContext,
                    "विषय एवं परीक्षा सेटिंग्स"
                )
                _statusMessage.value =
                    "आप ऑफ़लाइन हैं — विषय एवं परीक्षा सेटिंग्स लोकल सेव की गईं। ऑनलाइन आते ही ऑटो-सिंक और नोटिफिकेशन मिलेगा।"
                _isBusy.value = false
                return@launch
            }

            val res = withTimeoutOrNull(12_000L) {
                repository.saveExamConfig(scopedConfig)
            }
            if (res == null) {
                offlineCacheRepository.saveExamConfigSubjectsPendingLocally(scopedConfig)
                OfflineSyncNotificationHelper.postOfflineSavedNotificationIfPermitted(
                    appContext,
                    "विषय एवं परीक्षा सेटिंग्स"
                )
                _statusMessage.value =
                    "नेटवर्क अनुपलब्ध — विषय सेटिंग्स लोकल सेव हुईं। इंटरनेट आते ही ऑटो-सिंक होगा।"
                _isBusy.value = false
                return@launch
            }

            res.onSuccess {
                offlineCacheRepository.syncSubjectsFromExamConfig(scopedConfig)
                _statusMessage.value = "परीक्षा एवं दक्षता सेटिंग्स सफलतापूर्वक सहेजी गईं। (Settings saved.)"
            }.onFailure { err ->
                if (isLikelyOfflineError(err)) {
                    offlineCacheRepository.saveExamConfigSubjectsPendingLocally(scopedConfig)
                    OfflineSyncNotificationHelper.postOfflineSavedNotificationIfPermitted(
                        appContext,
                        "विषय एवं परीक्षा सेटिंग्स"
                    )
                    _statusMessage.value =
                        "ऑफ़लाइन लोकल सेव: विषय सेटिंग्स सुरक्षित सेव हैं। ऑनलाइन आते ही ऑटो-सिंक होगा।"
                } else {
                    _errorMessage.value = err.message ?: "सेटिंग्स सहेजने में त्रुटि हुई।"
                }
            }
            _isBusy.value = false
        }
    }

    fun saveCustomCompetency(competency: DakshataCompetency) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.saveCustomCompetency(competency.copy(ownerId = ownerId))
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "दक्षता (Competency) सफलतापूर्वक जोड़ी/अपडेट की गई।"
                        )
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "दक्षता सहेजने में त्रुटि हुई।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = safe
                        } else {
                            _errorMessage.value = safe
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveExam(exam: DakshataExam, actorName: String, onSaved: ((String) -> Unit)? = null) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) {
            _errorMessage.value = "विद्यालय डेटाबेस अभी जुड़ा नहीं है।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.saveExam(exam.copy(ownerId = ownerId), actorName)
                    .onSuccess { examId ->
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "परीक्षा '${exam.examName}' सफलतापूर्वक सहेजी गई।"
                        )
                        onSaved?.invoke(examId)
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "परीक्षा सहेजने में त्रुटि हुई।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = safe
                        } else {
                            _errorMessage.value = safe
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    suspend fun countMarksForExam(examId: String): Pair<Int, Boolean> {
        val ownerId = _centralOwnerId.value
        return repository.countMarksForExam(ownerId, examId, marksSheets.value)
    }

    fun archiveExam(
        exam: DakshataExam,
        actorName: String,
        actorRole: String,
        reason: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = _centralOwnerId.value.ifBlank { exam.ownerId.trim() }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.archiveExam(ownerId, exam.id, exam.examName, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "परीक्षा '${exam.examName}' आर्काइव (Soft Delete) की गई।"
                        )
                        onDone(true)
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "परीक्षा आर्काइव करने में त्रुटि हुई।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = safe
                            onDone(true)
                        } else {
                            _errorMessage.value = safe
                            onDone(false)
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreExam(
        exam: DakshataExam,
        actorName: String,
        actorRole: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = _centralOwnerId.value.ifBlank { exam.ownerId.trim() }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.restoreExam(ownerId, exam.id, exam.examName, actorName, actorRole)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "परीक्षा '${exam.examName}' सफलतापूर्वक रिस्टोर की गई।"
                        )
                        onDone(true)
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "परीक्षा रिस्टोर करने में त्रुटि हुई।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = safe
                            onDone(true)
                        } else {
                            _errorMessage.value = safe
                            onDone(false)
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun permanentDeleteExam(
        exam: DakshataExam,
        actorName: String,
        actorRole: String,
        reason: String = "",
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = _centralOwnerId.value.ifBlank { exam.ownerId.trim() }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.permanentDeleteExam(ownerId, exam.id, exam.examName, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "परीक्षा '${exam.examName}' स्थायी रूप से हटा दी गई।"
                        )
                        onDone(true)
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "परीक्षा स्थायी रूप से हटाने में त्रुटि हुई।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = safe
                            onDone(true)
                        } else {
                            _errorMessage.value = safe
                            onDone(false)
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteExam(examId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.deleteExam(examId)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("परीक्षा हटा दी गई।")
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "परीक्षा हटाने में त्रुटि हुई।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = safe
                        } else {
                            _errorMessage.value = safe
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveMarksSheet(
        exam: DakshataExam,
        className: String,
        section: String,
        subjectName: String,
        entries: Map<String, StudentMarkCell>,
        targetStatus: MarksSheetStatus,
        actorName: String,
        existingSheet: DakshataMarksSheet?,
        auditEntriesToAppend: List<MarksAuditEntry> = emptyList(),
        reviewRemarks: String? = null
    ) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) {
            _errorMessage.value = "विद्यालय डेटाबेस अभी जुड़ा नहीं है।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.saveMarksSheet(
                    ownerId = ownerId,
                    exam = exam,
                    className = className,
                    section = section,
                    subjectName = subjectName,
                    entries = entries,
                    targetStatus = targetStatus,
                    actorName = actorName,
                    existingSheet = existingSheet,
                    auditEntriesToAppend = auditEntriesToAppend,
                    reviewRemarks = reviewRemarks
                )
                    .onSuccess {
                        val onlineMsg = when (targetStatus) {
                            MarksSheetStatus.DRAFT -> "अंक ड्राफ्ट के रूप में सहेजे गए। (Saved as Draft.)"
                            MarksSheetStatus.SUBMITTED -> "अंक प्राचार्य अनुमोदन हेतु सबमिट किए गए। (Submitted for Approval.)"
                            MarksSheetStatus.APPROVED -> "अंक शीट स्वीकृत की गई। (Approved.)"
                            MarksSheetStatus.REJECTED -> "अंक शीट अस्वीकृत की गई। (Rejected.)"
                            MarksSheetStatus.PUBLISHED -> "परिणाम प्रकाशित किया गया। (Published.)"
                            MarksSheetStatus.LOCKED -> "अंक शीट लॉक की गई। (Locked.)"
                            MarksSheetStatus.RETURNED -> "अंक शीट सुधार हेतु वापस भेजी गई। (Returned for Correction.)"
                        }
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "अंक सहेजने में त्रुटि हुई।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = safe
                        } else {
                            _errorMessage.value = safe
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun transitionMarksSheetStatus(
        sheet: DakshataMarksSheet,
        newStatus: MarksSheetStatus,
        actorName: String,
        remarks: String = "",
        auditReason: String = ""
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.transitionMarksSheetStatus(
                    sheet = sheet,
                    newStatus = newStatus,
                    actorName = actorName,
                    remarks = remarks,
                    auditReason = auditReason
                )
                    .onSuccess {
                        val onlineMsg = when (newStatus) {
                            MarksSheetStatus.APPROVED -> "अंक शीट प्राचार्य द्वारा स्वीकृत की गई।"
                            MarksSheetStatus.REJECTED -> "अंक शीट प्राचार्य द्वारा अस्वीकृत की गई।"
                            MarksSheetStatus.RETURNED -> "अंक शीट शिक्षक को सुधार हेतु वापस भेजी गई।"
                            MarksSheetStatus.PUBLISHED -> "परीक्षा परिणाम आधिकारिक रूप से प्रकाशित किया गया।"
                            MarksSheetStatus.LOCKED -> "अंक शीट स्थायी रूप से लॉक की गई।"
                            MarksSheetStatus.DRAFT -> "अंक शीट ऑडिट लॉग सहित अनलॉक की गई।"
                            MarksSheetStatus.SUBMITTED -> "अंक शीट सबमिट की गई।"
                        }
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "स्थिति अपडेट करने में त्रुटि हुई।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = safe
                        } else {
                            _errorMessage.value = safe
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveCompetencyRecord(record: DakshataCompetencyRecord, actorName: String) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.saveCompetencyRecord(record.copy(ownerId = ownerId), actorName)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "${record.studentName} की दक्षता मूल्यांकन प्रविष्टि सहेजी गई।"
                        )
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "दक्षता प्रविष्टि सहेजने में त्रुटि हुई।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = safe
                        } else {
                            _errorMessage.value = safe
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveRemedialPlan(plan: DakshataRemedialPlan, actorName: String) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.saveRemedialPlan(plan.copy(ownerId = ownerId), actorName)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "${plan.studentName} हेतु उपचारात्मक शिक्षण योजना सहेजी गई।"
                        )
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "उपचारात्मक योजना सहेजने में त्रुटि हुई।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = safe
                        } else {
                            _errorMessage.value = safe
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateRemedialProgress(
        planId: String,
        newStatus: RemedialCompletionStatus,
        reassessmentLevel: Int,
        reassessmentPercent: Double,
        improvementNote: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.updateRemedialProgress(
                    planId = planId,
                    newStatus = newStatus,
                    reassessmentLevel = reassessmentLevel,
                    reassessmentPercent = reassessmentPercent,
                    improvementNote = improvementNote
                )
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "उपचारात्मक प्रगति एवं पुनर्मूल्यांकन सहेजा गया।"
                        )
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "उपचारात्मक प्रगति अपडेट करने में त्रुटि हुई।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            _statusMessage.value = safe
                        } else {
                            _errorMessage.value = safe
                        }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun copyExamSetupToSections(
        activeExam: DakshataExam,
        targetOrSourceSections: List<String>,
        mode: com.example.util.SectionCopyMode,
        direction: com.example.util.SectionCopyDirection,
        allExams: List<DakshataExam>,
        allSheets: List<DakshataMarksSheet>,
        actorUid: String,
        actorName: String,
        onCompleted: () -> Unit = {}
    ) {
        val ownerId = _centralOwnerId.value
        if (ownerId.isBlank()) {
            _errorMessage.value = "विद्यालय डेटाबेस अभी जुड़ा नहीं है।"
            return
        }
        val cleanSecs = targetOrSourceSections.map { it.trim().ifBlank { "A" }.uppercase() }.distinct()
        if (cleanSecs.isEmpty()) return

        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                val targetExams = mutableListOf<DakshataExam>()
                val syncedSheets = mutableListOf<DakshataMarksSheet>()
                var sourceId = activeExam.id.ifBlank { "${activeExam.className}-${activeExam.section}" }

                if (direction == com.example.util.SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                    cleanSecs.forEach { targetSec ->
                        val existingTarget = allExams.firstOrNull {
                            it.academicSession.trim().equals(activeExam.academicSession.trim(), ignoreCase = true) &&
                                it.examType.equals(activeExam.examType, ignoreCase = true) &&
                                it.className.trim().equals(activeExam.className.trim(), ignoreCase = true) &&
                                it.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                                com.example.util.ExamTeacherAccessResolver.subjectsMatch(it.subjectName, activeExam.subjectName)
                        }
                        val copied = com.example.util.ExamSectionCopyEngine.buildCopiedDakshataExam(
                            source = activeExam,
                            targetSection = targetSec,
                            existingTarget = existingTarget,
                            mode = mode,
                            actorUid = actorUid,
                            actorName = actorName
                        )
                        targetExams += copied
                        allSheets.filter { s ->
                            s.statusEnum.isTeacherEditable &&
                                s.className.trim().equals(activeExam.className.trim(), ignoreCase = true) &&
                                s.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                                s.examType.equals(activeExam.examType, ignoreCase = true) &&
                                com.example.util.ExamTeacherAccessResolver.subjectsMatch(s.subjectName, activeExam.subjectName)
                        }.forEach { s ->
                            syncedSheets += s.copy(maxMarks = copied.maxMarks, passingMarks = copied.passingMarks)
                        }
                    }
                } else {
                    val donorSec = cleanSecs.first()
                    val donor = allExams.firstOrNull {
                        it.academicSession.trim().equals(activeExam.academicSession.trim(), ignoreCase = true) &&
                            it.examType.equals(activeExam.examType, ignoreCase = true) &&
                            it.className.trim().equals(activeExam.className.trim(), ignoreCase = true) &&
                            it.section.trim().ifBlank { "A" }.equals(donorSec, ignoreCase = true) &&
                            com.example.util.ExamTeacherAccessResolver.subjectsMatch(it.subjectName, activeExam.subjectName)
                    }
                    if (donor == null) {
                        _errorMessage.value = "सेक्शन $donorSec की दक्षता परीक्षा संरचना उपलब्ध नहीं है।"
                        return@launch
                    }
                    sourceId = donor.id.ifBlank { "${donor.className}-${donor.section}" }
                    val copied = com.example.util.ExamSectionCopyEngine.buildCopiedDakshataExam(
                        source = donor,
                        targetSection = activeExam.section,
                        existingTarget = activeExam,
                        mode = mode,
                        actorUid = actorUid,
                        actorName = actorName
                    )
                    targetExams += copied
                    allSheets.filter { s ->
                        s.statusEnum.isTeacherEditable &&
                            s.className.trim().equals(activeExam.className.trim(), ignoreCase = true) &&
                            s.section.trim().ifBlank { "A" }.equals(activeExam.section.trim().ifBlank { "A" }, ignoreCase = true) &&
                            s.examType.equals(activeExam.examType, ignoreCase = true) &&
                            com.example.util.ExamTeacherAccessResolver.subjectsMatch(s.subjectName, activeExam.subjectName)
                    }.forEach { s ->
                        syncedSheets += s.copy(maxMarks = copied.maxMarks, passingMarks = copied.passingMarks)
                    }
                }

                repository.copyExamSetupToTargetsBatch(
                    ownerId = ownerId,
                    targetExams = targetExams,
                    sheetsToUpdateSetupOnly = syncedSheets,
                    copiedFromSectionId = sourceId,
                    actorName = actorName
                ).onSuccess { count ->
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        if (direction == com.example.util.SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                            "$count सेक्शनों में दक्षता परीक्षा संरचना व दक्षताएँ कॉपी की गईं।"
                        } else {
                            "सेक्शन ${cleanSecs.first()} से दक्षता परीक्षा सेटअप इम्पोर्ट किया गया।"
                        }
                    )
                    onCompleted()
                }.onFailure { err ->
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err, "सेक्शन सेटअप कॉपी/इम्पोर्ट करने में त्रुटि हुई।", isWriteOperation = true
                    )
                    if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = safe
                        onCompleted()
                    } else {
                        _errorMessage.value = safe
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
