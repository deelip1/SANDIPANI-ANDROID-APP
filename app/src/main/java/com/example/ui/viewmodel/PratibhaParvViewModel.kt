package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvQuestionSupportNote
import com.example.data.model.PratibhaParvRemedialPlan
import com.example.data.model.PratibhaParvRemedialStatus
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetStatus
import com.example.data.model.PratibhaParvSnapshot
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.repository.PratibhaParvRepository
import com.example.util.PratibhaPaperAiUiState
import com.example.util.PratibhaParvPaperAiAnalyzer
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * ViewModel managing all live Pratibha Parv 2026 state:
 * - Exam & 26-question paper configurations (Classes 3–8)
 * - Learning Outcome (LO) Master
 * - Question-wise marks sheets with auto-save draft, submission & Principal approval
 * - Remedial Teaching & Improvement Plan tracking
 */
class PratibhaParvViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = PratibhaParvRepository(
        db = FirebaseFirestore.getInstance(application.getString(R.string.firestore_database_id))
    )

    private var boundOwnerId: String? = null
    private var boundIsAdminActor: Boolean = false
    private val observerJobs = mutableListOf<Job>()

    private val _exams = MutableStateFlow<List<PratibhaParvExam>>(emptyList())
    val exams: StateFlow<List<PratibhaParvExam>> = _exams.asStateFlow()

    private val _learningOutcomes = MutableStateFlow<List<PratibhaParvLearningOutcome>>(emptyList())
    val learningOutcomes: StateFlow<List<PratibhaParvLearningOutcome>> = _learningOutcomes.asStateFlow()

    private val _sheets = MutableStateFlow<List<PratibhaParvSheet>>(emptyList())
    val sheets: StateFlow<List<PratibhaParvSheet>> = _sheets.asStateFlow()

    private val _remedialPlans = MutableStateFlow<List<PratibhaParvRemedialPlan>>(emptyList())
    val remedialPlans: StateFlow<List<PratibhaParvRemedialPlan>> = _remedialPlans.asStateFlow()

    private val _snapshots = MutableStateFlow<List<PratibhaParvSnapshot>>(emptyList())
    val snapshots: StateFlow<List<PratibhaParvSnapshot>> = _snapshots.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _warningMessage = MutableStateFlow<String?>(null)
    val warningMessage: StateFlow<String?> = _warningMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _aiScanState = MutableStateFlow<PratibhaPaperAiUiState>(PratibhaPaperAiUiState.Idle)
    val aiScanState: StateFlow<PratibhaPaperAiUiState> = _aiScanState.asStateFlow()

    private var aiAnalysisJob: Job? = null

    fun bindOwner(ownerId: String?, isAdminActor: Boolean = false) {
        boundIsAdminActor = isAdminActor
        val clean = ownerId?.trim().orEmpty()
        if (clean == boundOwnerId) return
        boundOwnerId = clean
        observerJobs.forEach { it.cancel() }
        observerJobs.clear()

        if (clean.isBlank()) {
            _exams.value = emptyList()
            _learningOutcomes.value = emptyList()
            _sheets.value = emptyList()
            _remedialPlans.value = emptyList()
            _snapshots.value = emptyList()
            return
        }

        observerJobs += viewModelScope.launch {
            repo.observeExams(clean)
                .catch { err ->
                    PratibhaParvRepository.formatPermissionAwareError(
                        operation = "observe_exams",
                        collection = PratibhaParvRepository.COL_EXAMS,
                        err = err,
                        fallback = "प्रतिभा पर्व परीक्षाएँ लोड करने में त्रुटि",
                        isWriteOperation = false,
                        isAdminActor = boundIsAdminActor
                    )?.let { _errorMessage.value = it }
                }
                .collect { _exams.value = it }
        }
        observerJobs += viewModelScope.launch {
            repo.observeLearningOutcomes(clean)
                .catch { err ->
                    PratibhaParvRepository.formatPermissionAwareError(
                        operation = "observe_los",
                        collection = PratibhaParvRepository.COL_LOS,
                        err = err,
                        fallback = "अधिगम प्रतिफल (LO) लोड करने में त्रुटि",
                        isWriteOperation = false,
                        isAdminActor = boundIsAdminActor
                    )?.let { _errorMessage.value = it }
                }
                .collect { _learningOutcomes.value = it }
        }
        observerJobs += viewModelScope.launch {
            repo.observeSheets(clean)
                .catch { err ->
                    PratibhaParvRepository.formatPermissionAwareError(
                        operation = "observe_sheets",
                        collection = PratibhaParvRepository.COL_SHEETS,
                        err = err,
                        fallback = "विश्लेषण पत्रक लोड करने में त्रुटि",
                        isWriteOperation = false,
                        isAdminActor = boundIsAdminActor
                    )?.let { _errorMessage.value = it }
                }
                .collect { _sheets.value = it }
        }
        observerJobs += viewModelScope.launch {
            repo.observeRemedialPlans(clean)
                .catch { err ->
                    PratibhaParvRepository.formatPermissionAwareError(
                        operation = "observe_remedial",
                        collection = PratibhaParvRepository.COL_REMEDIAL,
                        err = err,
                        fallback = "उपचारात्मक योजना लोड करने में त्रुटि",
                        isWriteOperation = false,
                        isAdminActor = boundIsAdminActor
                    )?.let { _errorMessage.value = it }
                }
                .collect { _remedialPlans.value = it }
        }
        observerJobs += viewModelScope.launch {
            repo.observeSnapshots(clean)
                .catch { err ->
                    PratibhaParvRepository.formatPermissionAwareError(
                        operation = "observe_snapshots",
                        collection = PratibhaParvRepository.COL_SNAPSHOTS,
                        err = err,
                        fallback = "स्नैपशॉट लोड करने में त्रुटि",
                        isWriteOperation = false,
                        isAdminActor = boundIsAdminActor
                    )?.let { _errorMessage.value = it }
                }
                .collect { _snapshots.value = it }
        }
    }

    fun clearFeedback() {
        _statusMessage.value = null
        _warningMessage.value = null
        _errorMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun saveExam(exam: PratibhaParvExam, onSaved: (String) -> Unit = {}) {
        val owner = boundOwnerId?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.saveExam(owner, exam)
                    .onSuccess { id ->
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "प्रतिभा पर्व परीक्षा व प्रश्नपत्र सहेजा गया (${exam.className}-${exam.section} • ${exam.subjectName})।"
                        )
                        onSaved(id)
                    }
                    .onFailure { err ->
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "save_exam",
                            collection = PratibhaParvRepository.COL_EXAMS,
                            err = err,
                            fallback = "परीक्षा सहेजने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = boundIsAdminActor
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    suspend fun countMarksForExam(examId: String): Pair<Int, Boolean> {
        val owner = boundOwnerId?.trim().orEmpty()
        return repo.countMarksForExam(owner, examId, _sheets.value)
    }

    fun archiveExam(
        exam: PratibhaParvExam,
        actorName: String,
        actorRole: String,
        reason: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val owner = boundOwnerId?.takeIf { it.isNotBlank() } ?: exam.ownerId.trim()
        val title = "${exam.examName} (${exam.className}-${exam.section} • ${exam.subjectName})"
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.archiveExam(owner, exam.id, title, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "परीक्षा आर्काइव (Soft Delete) की गई — एडमिन इसे कभी भी रिस्टोर कर सकते हैं।"
                        )
                        onDone(true)
                    }
                    .onFailure {
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "archive_exam",
                            collection = PratibhaParvRepository.COL_EXAMS,
                            err = it,
                            fallback = "परीक्षा आर्काइव करने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = boundIsAdminActor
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
        exam: PratibhaParvExam,
        actorName: String,
        actorRole: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val owner = boundOwnerId?.takeIf { it.isNotBlank() } ?: exam.ownerId.trim()
        val title = "${exam.examName} (${exam.className}-${exam.section} • ${exam.subjectName})"
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.restoreExam(owner, exam.id, title, actorName, actorRole)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "परीक्षा सफलतापूर्वक रिस्टोर की गई (${exam.className}-${exam.section} • ${exam.subjectName})।"
                        )
                        onDone(true)
                    }
                    .onFailure {
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "restore_exam",
                            collection = PratibhaParvRepository.COL_EXAMS,
                            err = it,
                            fallback = "परीक्षा रिस्टोर करने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = boundIsAdminActor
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
        exam: PratibhaParvExam,
        actorName: String,
        actorRole: String,
        reason: String = "",
        onDone: (Boolean) -> Unit = {}
    ) {
        val owner = boundOwnerId?.takeIf { it.isNotBlank() } ?: exam.ownerId.trim()
        val title = "${exam.examName} (${exam.className}-${exam.section} • ${exam.subjectName})"
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.permanentDeleteExam(owner, exam.id, title, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "प्रतिभा पर्व परीक्षा स्थायी रूप से हटाई गई।"
                        )
                        onDone(true)
                    }
                    .onFailure {
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "delete_exam",
                            collection = PratibhaParvRepository.COL_EXAMS,
                            err = it,
                            fallback = "परीक्षा स्थायी रूप से हटाने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = boundIsAdminActor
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
            try {
                repo.deleteExam(examId)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("प्रतिभा पर्व परीक्षा रिकॉर्ड हटाया गया।")
                    }
                    .onFailure {
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "delete_exam",
                            collection = PratibhaParvRepository.COL_EXAMS,
                            err = it,
                            fallback = "परीक्षा हटाने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = boundIsAdminActor
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveLearningOutcome(lo: PratibhaParvLearningOutcome, onSaved: (String) -> Unit = {}) {
        val owner = boundOwnerId?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.saveLearningOutcome(owner, lo)
                    .onSuccess { id ->
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "अधिगम प्रतिफल (${lo.loCode}) सहेजा गया।"
                        )
                        onSaved(id)
                    }
                    .onFailure {
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "save_lo",
                            collection = PratibhaParvRepository.COL_LOS,
                            err = it,
                            fallback = "LO सहेजने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = boundIsAdminActor
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteLearningOutcome(loId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.deleteLearningOutcome(loId)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("अधिगम प्रतिफल हटाया गया।")
                    }
                    .onFailure {
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "delete_lo",
                            collection = PratibhaParvRepository.COL_LOS,
                            err = it,
                            fallback = "LO हटाने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = boundIsAdminActor
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveMarksSheet(
        exam: PratibhaParvExam,
        existingSheet: PratibhaParvSheet?,
        studentEntries: Map<String, PratibhaParvStudentEntry>,
        top10Notes: Map<String, PratibhaParvQuestionSupportNote>,
        targetStatus: PratibhaParvSheetStatus,
        actorName: String,
        actorRole: String,
        auditSummary: String,
        reviewRemarks: String? = null,
        silentAutoSave: Boolean = false
    ) {
        val owner = boundOwnerId?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            if (!silentAutoSave) _isBusy.value = true
            try {
                repo.saveMarksSheet(
                    ownerId = owner,
                    exam = exam,
                    existingSheet = existingSheet,
                    studentEntries = studentEntries,
                    top10Notes = top10Notes,
                    targetStatus = targetStatus,
                    actorName = actorName,
                    actorRole = actorRole,
                    auditSummary = auditSummary,
                    reviewRemarks = reviewRemarks
                ).onSuccess {
                    if (!silentAutoSave) {
                        val onlineMsg = when (targetStatus) {
                            PratibhaParvSheetStatus.DRAFT -> "ड्राफ्ट सुरक्षित किया गया।"
                            PratibhaParvSheetStatus.SUBMITTED -> "पत्रक प्राचार्य के अनुमोदन हेतु प्रस्तुत किया गया।"
                            PratibhaParvSheetStatus.RETURNED -> "पत्रक सुधार हेतु विषय शिक्षक को वापस किया गया।"
                            PratibhaParvSheetStatus.APPROVED -> "पत्रक प्राचार्य द्वारा अनुमोदित किया गया।"
                            PratibhaParvSheetStatus.PUBLISHED -> "प्रतिभा पर्व रिपोर्ट आधिकारिक रूप से प्रकाशित की गई।"
                        }
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    }
                }.onFailure { err ->
                    val safe = PratibhaParvRepository.formatPermissionAwareError(
                        operation = "save_marks_sheet",
                        collection = PratibhaParvRepository.COL_SHEETS,
                        err = err,
                        fallback = "पत्रक सहेजने में त्रुटि।",
                        isWriteOperation = true,
                        isAdminActor = actorRole.uppercase() in setOf("SUPER_ADMIN", "ADMIN", "PRINCIPAL", "VICE_PRINCIPAL")
                    )
                    if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        if (!silentAutoSave) _statusMessage.value = safe
                    } else {
                        _errorMessage.value = safe
                    }
                }
            } finally {
                if (!silentAutoSave) _isBusy.value = false
            }
        }
    }

    fun saveRemedialPlan(plan: PratibhaParvRemedialPlan) {
        val owner = boundOwnerId?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.saveRemedialPlan(owner, plan)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "उपचारात्मक शिक्षण योजना सहेजी गई (${PratibhaParvRemedialStatus.safeValueOf(plan.status).labelHi})।"
                        )
                    }
                    .onFailure {
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "save_remedial",
                            collection = PratibhaParvRepository.COL_REMEDIAL,
                            err = it,
                            fallback = "उपचारात्मक योजना सहेजने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = boundIsAdminActor
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteRemedialPlan(planId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.deleteRemedialPlan(planId)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("उपचारात्मक योजना हटाई गई।")
                    }
                    .onFailure {
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "delete_remedial",
                            collection = PratibhaParvRepository.COL_REMEDIAL,
                            err = it,
                            fallback = "हटाने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = boundIsAdminActor
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveSnapshot(snapshot: PratibhaParvSnapshot, onSaved: (String) -> Unit = {}) {
        val owner = boundOwnerId?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.saveSnapshot(owner, snapshot)
                    .onSuccess { id ->
                        val typeLabel = if (snapshot.reportType == "prapatra_3") "प्रपत्र-3 विश्लेषण" else "प्रपत्र-2 संकलित"
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "$typeLabel स्नैपशॉट सुरक्षित किया गया (${snapshot.scopeLabel})।"
                        )
                        onSaved(id)
                    }
                    .onFailure { err ->
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "save_snapshot",
                            collection = PratibhaParvRepository.COL_SNAPSHOTS,
                            err = err,
                            fallback = "स्नैपशॉट सहेजने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = boundIsAdminActor
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteSnapshot(snapshotId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.deleteSnapshot(snapshotId)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("स्नैपशॉट हटाया गया।")
                    }
                    .onFailure { err ->
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "delete_snapshot",
                            collection = PratibhaParvRepository.COL_SNAPSHOTS,
                            err = err,
                            fallback = "स्नैपशॉट हटाने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = boundIsAdminActor
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- AI EXAM PAPER PHOTO SCANNER & AUTO-FILL ---

    fun clearAiScanState() {
        aiAnalysisJob?.cancel()
        aiAnalysisJob = null
        _aiScanState.value = PratibhaPaperAiUiState.Idle
    }

    fun importBlueprintFromFileContent(
        rawContent: String,
        expectedClass: String,
        expectedSubject: String,
        fileName: String
    ) {
        val result = com.example.util.PratibhaParvBlueprintImporter.parseCsvOrJson(
            rawContent = rawContent,
            fallbackClass = expectedClass,
            fallbackSubject = expectedSubject,
            sourceLabel = fileName.ifBlank { "CSV/JSON" }
        )
        result.onSuccess { parsed ->
            val enriched = com.example.util.PratibhaParvLoCatalog.autoSuggestLosForQuestions(
                questions = parsed.questions,
                className = expectedClass,
                subjectName = expectedSubject,
                schoolLos = _learningOutcomes.value
            )
            val updatedLos = PratibhaParvPaperAiAnalyzer.extractDistinctLearningOutcomes(
                questions = enriched,
                className = parsed.detectedClass,
                subjectName = parsed.detectedSubject
            )
            _aiScanState.value = PratibhaPaperAiUiState.Success(
                parsed.copy(questions = enriched, distinctLearningOutcomes = updatedLos)
            )
        }.onFailure { err ->
            _aiScanState.value = PratibhaPaperAiUiState.Error(
                message = err.localizedMessage ?: "CSV/JSON फ़ाइल या पेस्ट टेक्स्ट पढ़ने में त्रुटि हुई। कृपया सही प्रारूप जाँचें।"
            )
        }
    }

    /**
     * Runs 100% free, local on-device ML Kit OCR (Devanagari + Latin) on captured exam paper photos.
     * Never calls external servers or consumes paid Gemini API credits.
     */
    fun runOnDeviceOcrScan(
        imageUris: List<Uri>,
        expectedClass: String,
        expectedSubject: String
    ) {
        if (imageUris.isEmpty()) {
            _aiScanState.value = PratibhaPaperAiUiState.Error(
                "ऑन-डिवाइस OCR के लिए कृपया कम से कम एक स्पष्ट प्रश्नपत्र फोटो चुनें या खींचें।"
            )
            return
        }
        aiAnalysisJob?.cancel()
        aiAnalysisJob = viewModelScope.launch {
            val bounded = imageUris.take(PratibhaParvPaperAiAnalyzer.MAX_SCAN_PAGES)
            _aiScanState.value = PratibhaPaperAiUiState.Analyzing(
                pageCount = bounded.size,
                statusHint = "पृष्ठ 1/${bounded.size} पढ़ा जा रहा है (ऑन-डिवाइस OCR)..."
            )
            val result = com.example.util.OnDeviceOcrScanner.scanPaperUris(
                context = getApplication(),
                imageUris = bounded,
                expectedClass = expectedClass,
                expectedSubject = expectedSubject,
                schoolLos = _learningOutcomes.value,
                onProgress = { hint ->
                    _aiScanState.value = PratibhaPaperAiUiState.Analyzing(
                        pageCount = bounded.size,
                        statusHint = hint
                    )
                }
            )
            result.onSuccess { parsed ->
                _aiScanState.value = PratibhaPaperAiUiState.Success(parsed)
            }.onFailure { err ->
                _aiScanState.value = PratibhaPaperAiUiState.Error(
                    message = err.localizedMessage ?: "ऑन-डिवाइस OCR असफल रहा। कृपया स्पष्ट मुद्रित फोटो लें या JSON/CSV पेस्ट टैब उपयोग करें।"
                )
            }
        }
    }

    /**
     * Admin one-time bulk import of official RSK MP / NCERT LO Master CSV or JSON into `pratibha_parv_los`.
     */
    fun importLoMasterFromFileContent(
        rawContent: String,
        defaultClass: String,
        defaultSubject: String,
        onCompleted: (Int) -> Unit = {}
    ) {
        val owner = boundOwnerId?.takeIf { it.isNotBlank() } ?: run {
            _errorMessage.value = "सत्र लोड हो रहा है, कृपया पुनः प्रयास करें।"
            return
        }
        if (!boundIsAdminActor) {
            _errorMessage.value = "केवल Admin / प्राचार्य ही स्कूल LO मास्टर CSV/JSON आयात कर सकते हैं।"
            return
        }
        val parsed = com.example.util.PratibhaParvLoCatalog.parseLoMasterCsvOrJson(
            rawContent = rawContent,
            defaultClass = defaultClass,
            defaultSubject = defaultSubject
        )
        parsed.onFailure { err ->
            _errorMessage.value = err.localizedMessage ?: "LO Master फ़ाइल पढ़ने में त्रुटि।"
        }.onSuccess { loList ->
            viewModelScope.launch {
                _isBusy.value = true
                try {
                    repo.saveLearningOutcomesBatch(
                        ownerId = owner,
                        los = loList,
                        existingLos = _learningOutcomes.value
                    ).onSuccess { savedMap ->
                        val count = savedMap.size.coerceAtLeast(loList.size)
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "$count आधिकारिक/मास्टर LO स्कूल लाइब्रेरी में सहेजे गए।"
                        )
                        onCompleted(count)
                    }.onFailure { err ->
                        val safe = PratibhaParvRepository.formatPermissionAwareError(
                            operation = "import_lo_master",
                            collection = PratibhaParvRepository.COL_LOS,
                            err = err,
                            fallback = "LO मास्टर आयात करने में त्रुटि।",
                            isWriteOperation = true,
                            isAdminActor = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
                } finally {
                    _isBusy.value = false
                }
            }
        }
    }

    fun analyzeExamPaperPhotos(
        imageUris: List<Uri>,
        expectedClass: String,
        expectedSubject: String
    ) {
        if (imageUris.isEmpty()) {
            _aiScanState.value = PratibhaPaperAiUiState.Error("कृपया प्रश्नपत्र की कम से कम एक फोटो खींचें या चुनें।")
            return
        }
        aiAnalysisJob?.cancel()
        aiAnalysisJob = viewModelScope.launch {
            val boundedUris = imageUris.take(PratibhaParvPaperAiAnalyzer.MAX_SCAN_PAGES)
            _aiScanState.value = PratibhaPaperAiUiState.Analyzing(
                pageCount = boundedUris.size,
                statusHint = "प्रश्नपत्र की ${boundedUris.size} फोटो तैयार की जा रही हैं..."
            )

            val bitmaps = mutableListOf<android.graphics.Bitmap>()
            try {
                for (uri in boundedUris) {
                    val bmp = PratibhaParvPaperAiAnalyzer.decodeScaledBitmapForAi(getApplication(), uri)
                    if (bmp != null) bitmaps += bmp
                }
                if (bitmaps.isEmpty()) {
                    _aiScanState.value = PratibhaPaperAiUiState.Error(
                        "चुनी गई फोटो लोड नहीं हो सकी। कृपया कैमरे से पुनः स्पष्ट फोटो खींचें।"
                    )
                    return@launch
                }

                val result = PratibhaParvPaperAiAnalyzer.analyzeExamPaperBitmaps(
                    bitmaps = bitmaps,
                    expectedClass = expectedClass,
                    expectedSubject = expectedSubject,
                    context = getApplication(),
                    onStatusUpdate = { hint ->
                        _aiScanState.value = PratibhaPaperAiUiState.Analyzing(
                            pageCount = bitmaps.size,
                            statusHint = hint
                        )
                    }
                )

                result.onSuccess { parsed ->
                    _aiScanState.value = PratibhaPaperAiUiState.Success(parsed)
                }.onFailure { err ->
                    val diag = (err as? com.example.util.PratibhaPaperAiAnalysisException)?.diagnosticCode
                    val autoTime = (err as? com.example.util.PratibhaPaperAiAnalysisException)?.autoTimeEnabled ?: true
                    _aiScanState.value = PratibhaPaperAiUiState.Error(
                        message = err.localizedMessage ?: "AI प्रश्नपत्र विश्लेषण असफल रहा। कृपया पुनः प्रयास करें।",
                        diagnosticCode = diag,
                        autoTimeEnabled = autoTime
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _aiScanState.value = PratibhaPaperAiUiState.Error(
                    message = e.localizedMessage ?: "AI प्रश्नपत्र विश्लेषण में अप्रत्याशित त्रुटि हुई।"
                )
            } finally {
                bitmaps.forEach { runCatching { if (!it.isRecycled) it.recycle() } }
            }
        }
    }

    /**
     * Auto-fills AI-extracted questions and Learning Outcomes into Firestore with strict RBAC:
     * - Saves deduplicated LOs to `pratibha_parv_los` (allowed for Admin/Principal & assigned teachers).
     * - Principal/Admin: updates `pratibha_parv_exams` AND syncs active DRAFT/RETURNED sheet snapshot.
     * - Subject Teacher: updates `questionsSnapshot` on their editable DRAFT/RETURNED sheet without
     *   touching Principal-only `pratibha_parv_exams`, preserving all existing student marks.
     */
    fun applyAiPaperAnalysis(
        exam: PratibhaParvExam,
        existingSheet: PratibhaParvSheet?,
        selectedQuestions: List<PratibhaParvQuestionItem>,
        saveLosToMaster: Boolean,
        applyQuestionsToPaper: Boolean,
        isPrincipalOrAdmin: Boolean,
        actorName: String,
        actorRole: String,
        onCompleted: () -> Unit = {}
    ) {
        val owner = boundOwnerId?.takeIf { it.isNotBlank() } ?: return
        val cleanQuestions = selectedQuestions
            .distinctBy { it.questionNumber }
            .sortedBy { it.questionNumber }
        if (cleanQuestions.isEmpty()) {
            _errorMessage.value = "स्वतः भरने के लिए कम से कम एक प्रश्न चुनें।"
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            try {
                var savedLoCount = 0
                var savedLoIdByCode = emptyMap<String, String>()
                val warnings = mutableListOf<String>()

                if (saveLosToMaster) {
                    val distinctLos = PratibhaParvPaperAiAnalyzer.extractDistinctLearningOutcomes(
                        questions = cleanQuestions,
                        className = exam.className,
                        subjectName = exam.subjectName
                    )
                    if (distinctLos.isNotEmpty()) {
                        repo.saveLearningOutcomesBatch(
                            ownerId = owner,
                            los = distinctLos,
                            existingLos = _learningOutcomes.value
                        ).onSuccess { idMap ->
                            savedLoIdByCode = idMap
                            savedLoCount = idMap.size
                        }.onFailure { err ->
                            warnings += "LO मास्टर सहेजने में आंशिक त्रुटि: ${err.localizedMessage ?: "अनुमति नहीं"}"
                        }
                    }
                }

                val enrichedQuestions = cleanQuestions.map { q ->
                    val normCode = PratibhaParvPaperAiAnalyzer.normalizeLoCode(q.loCode)
                    val matchedId = savedLoIdByCode[normCode].orEmpty()
                    q.copy(
                        loId = matchedId.ifBlank { q.loId },
                        loCode = normCode.ifBlank { q.loCode }
                    )
                }

                var updatedExamMaster = false
                var updatedSheetSnapshot = false

                if (applyQuestionsToPaper) {
                    val updatedExam = exam.copy(
                        questions = enrichedQuestions,
                        totalMaxMarks = enrichedQuestions.sumOf { it.maxMarks }.coerceAtLeast(1.0)
                    )

                    if (isPrincipalOrAdmin) {
                        repo.saveExam(owner, updatedExam)
                            .onSuccess { updatedExamMaster = true }
                            .onFailure { err ->
                                warnings += "परीक्षा प्रश्नपत्र अपडेट त्रुटि: ${err.localizedMessage ?: "अनुमति नहीं"}"
                            }
                    }

                    val sheetIsEditable = existingSheet == null || existingSheet.isEditableByTeacher || isPrincipalOrAdmin
                    val shouldSyncSheet = (!isPrincipalOrAdmin) ||
                        (existingSheet != null && existingSheet.statusEnum in setOf(PratibhaParvSheetStatus.DRAFT, PratibhaParvSheetStatus.RETURNED))

                    if (shouldSyncSheet && sheetIsEditable) {
                        repo.saveMarksSheet(
                            ownerId = owner,
                            exam = updatedExam,
                            existingSheet = existingSheet,
                            studentEntries = existingSheet?.studentEntries.orEmpty(),
                            top10Notes = existingSheet?.top10Notes.orEmpty(),
                            targetStatus = existingSheet?.statusEnum ?: PratibhaParvSheetStatus.DRAFT,
                            actorName = actorName,
                            actorRole = actorRole,
                            auditSummary = "AI प्रश्नपत्र स्कैनर से ${enrichedQuestions.size} प्रश्न व $savedLoCount LO स्वतः भरे गए"
                        ).onSuccess { updatedSheetSnapshot = true }
                            .onFailure { err ->
                                warnings += "पत्रक प्रश्न-सूची अपडेट त्रुटि: ${err.localizedMessage ?: "अनुमति नहीं"}"
                            }
                    }
                }

                if (warnings.isNotEmpty() && !updatedExamMaster && !updatedSheetSnapshot && savedLoCount == 0) {
                    _errorMessage.value = warnings.joinToString(" | ")
                } else {
                    val parts = buildList {
                        if (updatedExamMaster) add("${enrichedQuestions.size} प्रश्न परीक्षा प्रारूप में")
                        else if (updatedSheetSnapshot) add("${enrichedQuestions.size} प्रश्न आपके ड्राफ्ट पत्रक में")
                        if (savedLoCount > 0) add("$savedLoCount अद्वितीय LO मास्टर में")
                    }
                    val summaryMsg = if (parts.isNotEmpty()) {
                        "AI विश्लेषण से ${parts.joinToString(" एवं ")} स्वतः भरकर सहेजे गए!"
                    } else {
                        "AI विश्लेषण लागू किया गया।"
                    }
                    _statusMessage.value = if (warnings.isNotEmpty()) "$summaryMsg (${warnings.first()})" else summaryMsg
                    _aiScanState.value = PratibhaPaperAiUiState.Idle
                    onCompleted()
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun copyExamSetupToSections(
        activeExam: PratibhaParvExam,
        targetOrSourceSections: List<String>,
        mode: com.example.util.SectionCopyMode,
        direction: com.example.util.SectionCopyDirection,
        allExams: List<PratibhaParvExam>,
        allSheets: List<PratibhaParvSheet>,
        actorUid: String,
        actorName: String,
        onCompleted: () -> Unit = {}
    ) {
        val owner = boundOwnerId?.takeIf { it.isNotBlank() } ?: return
        val cleanSecs = targetOrSourceSections.map { it.trim().ifBlank { "A" }.uppercase() }.distinct()
        if (cleanSecs.isEmpty()) return

        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            _warningMessage.value = null
            try {
                val combinedExamsPool = (allExams + _exams.value).distinctBy {
                    it.id.ifBlank { "${it.examYear}|${it.className}|${it.section}|${it.subjectName}" }
                }
                val combinedSheetsPool = (allSheets + _sheets.value).distinctBy {
                    it.id.ifBlank { "${it.examYear}|${it.className}|${it.section}|${it.subjectName}" }
                }

                val targetExamsToWrite = mutableListOf<PratibhaParvExam>()
                val syncedSheetsToWrite = mutableListOf<PratibhaParvSheet>()
                var totalUpdatedItems = 0
                var totalUpdatedLos = 0
                var totalSkipped = 0
                var sourceId = activeExam.id.ifBlank { "${activeExam.className}-${activeExam.section}" }
                val affectedSectionLabels = mutableListOf<String>()

                if (direction == com.example.util.SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                    val sourceMappedLos = activeExam.effectiveQuestions.count { it.hasMappedLo }
                    if (sourceMappedLos == 0) {
                        _errorMessage.value = "स्रोत सेक्शन (${activeExam.className}-${activeExam.section}) में 0 LO मैप हैं — कॉपी करने से पहले कम से कम 1 LO मैप करें।"
                        return@launch
                    }
                    cleanSecs.forEach { targetSec ->
                        val existingTarget = com.example.util.ExamSectionCopyEngine.findMatchingPratibhaExam(
                            exams = combinedExamsPool,
                            examYear = activeExam.examYear,
                            academicSession = activeExam.academicSession,
                            className = activeExam.className,
                            section = targetSec,
                            subjectName = activeExam.subjectName
                        )
                        val buildRes = com.example.util.ExamSectionCopyEngine.buildCopiedPratibhaExamDetailed(
                            sourceExam = activeExam,
                            targetSection = targetSec,
                            existingTargetExam = existingTarget,
                            mode = mode,
                            actorUid = actorUid,
                            actorName = actorName
                        )
                        val existingSheet = combinedSheetsPool.firstOrNull { s ->
                            (existingTarget != null && s.examId == existingTarget.id) || (
                                s.examYear == activeExam.examYear &&
                                    com.example.util.ExamSectionCopyEngine.academicSessionsMatch(s.academicSession, activeExam.academicSession) &&
                                    s.className.trim().equals(activeExam.className.trim(), ignoreCase = true) &&
                                    s.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                                    com.example.util.ExamTeacherAccessResolver.subjectsMatch(s.subjectName, activeExam.subjectName)
                                )
                        }
                        val syncedSheet = com.example.util.ExamSectionCopyEngine.buildSyncedPratibhaSheetSetup(
                            buildRes.exam,
                            existingSheet,
                            actorUid
                        )
                        val sheetChanged = syncedSheet != null && existingSheet != null &&
                            syncedSheet.questionsSnapshot != existingSheet.questionsSnapshot

                        totalUpdatedItems += buildRes.updatedQuestionsCount
                        totalUpdatedLos += buildRes.updatedLoCount
                        totalSkipped += buildRes.skippedCount
                        affectedSectionLabels += "${activeExam.className}-$targetSec"

                        if (buildRes.updatedQuestionsCount > 0 || buildRes.isNewTargetExam || sheetChanged) {
                            targetExamsToWrite += buildRes.exam
                            if (syncedSheet != null && (buildRes.updatedQuestionsCount > 0 || sheetChanged)) {
                                syncedSheetsToWrite += syncedSheet
                            }
                        }
                    }
                } else {
                    val donorSec = cleanSecs.first()
                    val donorExam = com.example.util.ExamSectionCopyEngine.findMatchingPratibhaExam(
                        exams = combinedExamsPool,
                        examYear = activeExam.examYear,
                        academicSession = activeExam.academicSession,
                        className = activeExam.className,
                        section = donorSec,
                        subjectName = activeExam.subjectName
                    )
                    if (donorExam == null) {
                        _errorMessage.value = "चयनित स्रोत सेक्शन ($donorSec) का प्रश्नपत्र सेटअप उपलब्ध नहीं है।"
                        return@launch
                    }
                    val donorMappedLos = donorExam.effectiveQuestions.count { it.hasMappedLo }
                    if (donorMappedLos == 0) {
                        _errorMessage.value = "स्रोत सेक्शन (${donorExam.className}-$donorSec) में 0 LO मैप हैं — इम्पोर्ट करने के लिए मैप्ड LO वाला सेक्शन चुनें।"
                        return@launch
                    }
                    sourceId = donorExam.id.ifBlank { "${donorExam.className}-${donorExam.section}" }
                    val existingActive = com.example.util.ExamSectionCopyEngine.findMatchingPratibhaExam(
                        exams = combinedExamsPool,
                        examYear = activeExam.examYear,
                        academicSession = activeExam.academicSession,
                        className = activeExam.className,
                        section = activeExam.section,
                        subjectName = activeExam.subjectName
                    ) ?: activeExam
                    val buildRes = com.example.util.ExamSectionCopyEngine.buildCopiedPratibhaExamDetailed(
                        sourceExam = donorExam,
                        targetSection = activeExam.section,
                        existingTargetExam = existingActive,
                        mode = mode,
                        actorUid = actorUid,
                        actorName = actorName
                    )
                    val activeSheet = combinedSheetsPool.firstOrNull { s ->
                        s.examId == existingActive.id || (
                            s.examYear == activeExam.examYear &&
                                com.example.util.ExamSectionCopyEngine.academicSessionsMatch(s.academicSession, activeExam.academicSession) &&
                                s.className.trim().equals(activeExam.className.trim(), ignoreCase = true) &&
                                s.section.trim().ifBlank { "A" }.equals(activeExam.section.trim().ifBlank { "A" }, ignoreCase = true) &&
                                com.example.util.ExamTeacherAccessResolver.subjectsMatch(s.subjectName, activeExam.subjectName)
                            )
                    }
                    val syncedSheet = com.example.util.ExamSectionCopyEngine.buildSyncedPratibhaSheetSetup(
                        buildRes.exam,
                        activeSheet,
                        actorUid
                    )
                    val sheetChanged = syncedSheet != null && activeSheet != null &&
                        syncedSheet.questionsSnapshot != activeSheet.questionsSnapshot

                    totalUpdatedItems += buildRes.updatedQuestionsCount
                    totalUpdatedLos += buildRes.updatedLoCount
                    totalSkipped += buildRes.skippedCount
                    affectedSectionLabels += "${activeExam.className}-${activeExam.section.trim().ifBlank { "A" }}"

                    if (buildRes.updatedQuestionsCount > 0 || buildRes.isNewTargetExam || sheetChanged) {
                        targetExamsToWrite += buildRes.exam
                        if (syncedSheet != null && (buildRes.updatedQuestionsCount > 0 || sheetChanged)) {
                            syncedSheetsToWrite += syncedSheet
                        }
                    }
                }

                if (targetExamsToWrite.isEmpty() && syncedSheetsToWrite.isEmpty()) {
                    val targetListLabel = affectedSectionLabels.distinct().joinToString(", ")
                    _warningMessage.value =
                        "कोई नया LO कॉपी नहीं हुआ — $targetListLabel में सभी $totalSkipped प्रश्न व LO पहले से मौजूद हैं। बदलने के लिए 'Replace Existing Setup' चुनें।"
                    onCompleted()
                    return@launch
                }

                val existingExamIds = combinedExamsPool
                    .mapNotNull { it.id.takeIf(String::isNotBlank) }
                    .toSet()
                repo.copyExamSetupToTargetsBatch(
                    ownerId = owner,
                    targetExams = targetExamsToWrite,
                    syncedDraftSheets = syncedSheetsToWrite,
                    copiedFromSectionId = sourceId,
                    actorName = actorName,
                    existingExamIds = existingExamIds
                ).onSuccess { copyResult ->
                    // Immediate optimistic/verified in-memory state update so card LO counts (0/26 -> 26/26)
                    // and editor modal reflect changes instantaneously without waiting for observer roundtrip.
                    if (copyResult.updatedExams.isNotEmpty()) {
                        val currentList = _exams.value.toMutableList()
                        copyResult.updatedExams.forEach { updated ->
                            val idx = currentList.indexOfFirst { cur ->
                                (updated.id.isNotBlank() && cur.id == updated.id) || (
                                    cur.examYear == updated.examYear &&
                                        cur.className.trim().equals(updated.className.trim(), ignoreCase = true) &&
                                        cur.section.trim().ifBlank { "A" }.equals(updated.section.trim().ifBlank { "A" }, ignoreCase = true) &&
                                        com.example.util.ExamTeacherAccessResolver.subjectsMatch(cur.subjectName, updated.subjectName)
                                    )
                            }
                            if (idx >= 0) currentList[idx] = updated else currentList += updated
                        }
                        _exams.value = currentList
                    }
                    if (copyResult.updatedSheets.isNotEmpty()) {
                        val sheetList = _sheets.value.toMutableList()
                        copyResult.updatedSheets.forEach { updatedSheet ->
                            val idx = sheetList.indexOfFirst { it.id == updatedSheet.id }
                            if (idx >= 0) sheetList[idx] = updatedSheet else sheetList += updatedSheet
                        }
                        _sheets.value = sheetList
                    }

                    val targetListLabel = affectedSectionLabels.distinct().joinToString(", ")
                    val onlineMsg = if (direction == com.example.util.SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                        "सफल: $targetListLabel में $totalUpdatedItems प्रश्न / $totalUpdatedLos नए LO अपडेट हुए ($totalSkipped पहले से मैप्ड, विद्यार्थी अंक सुरक्षित रहे)।"
                    } else {
                        "सफल: सेक्शन ${cleanSecs.first()} से $targetListLabel में $totalUpdatedItems प्रश्न / $totalUpdatedLos नए LO इम्पोर्ट हुए ($totalSkipped पहले से मैप्ड, अंक सुरक्षित रहे)।"
                    }
                    _statusMessage.value = if (copyResult.writeOutcome == com.example.data.firestore.WriteSyncOutcome.QUEUED_OFFLINE) {
                        "$onlineMsg (ऑफ़लाइन सेव • नेटवर्क आने पर सिंक होगा)"
                    } else {
                        onlineMsg
                    }
                    onCompleted()
                }.onFailure { err ->
                    val safe = PratibhaParvRepository.formatPermissionAwareError(
                        operation = if (direction == com.example.util.SectionCopyDirection.PUSH_COPY_TO_OTHERS) "copy_to_sections" else "import_from_section",
                        collection = PratibhaParvRepository.COL_EXAMS,
                        err = err,
                        fallback = "सेक्शन सेटअप कॉपी/इम्पोर्ट करने में त्रुटि।",
                        isWriteOperation = true,
                        isAdminActor = boundIsAdminActor
                    )
                    _errorMessage.value = safe ?: (err.localizedMessage ?: "सेक्शन सेटअप कॉपी/इम्पोर्ट करने में त्रुटि।")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
