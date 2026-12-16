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
    private val observerJobs = mutableListOf<Job>()

    private val _exams = MutableStateFlow<List<PratibhaParvExam>>(emptyList())
    val exams: StateFlow<List<PratibhaParvExam>> = _exams.asStateFlow()

    private val _learningOutcomes = MutableStateFlow<List<PratibhaParvLearningOutcome>>(emptyList())
    val learningOutcomes: StateFlow<List<PratibhaParvLearningOutcome>> = _learningOutcomes.asStateFlow()

    private val _sheets = MutableStateFlow<List<PratibhaParvSheet>>(emptyList())
    val sheets: StateFlow<List<PratibhaParvSheet>> = _sheets.asStateFlow()

    private val _remedialPlans = MutableStateFlow<List<PratibhaParvRemedialPlan>>(emptyList())
    val remedialPlans: StateFlow<List<PratibhaParvRemedialPlan>> = _remedialPlans.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _aiScanState = MutableStateFlow<PratibhaPaperAiUiState>(PratibhaPaperAiUiState.Idle)
    val aiScanState: StateFlow<PratibhaPaperAiUiState> = _aiScanState.asStateFlow()

    private var aiAnalysisJob: Job? = null

    fun bindOwner(ownerId: String?) {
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
            return
        }

        observerJobs += viewModelScope.launch {
            repo.observeExams(clean)
                .catch { err ->
                    FirestoreCacheConfigurator.formatOfflineSafeError(err, "प्रतिभा पर्व परीक्षाएँ लोड करने में त्रुटि", isWriteOperation = false)
                        ?.let { _errorMessage.value = it }
                }
                .collect { _exams.value = it }
        }
        observerJobs += viewModelScope.launch {
            repo.observeLearningOutcomes(clean)
                .catch { err ->
                    FirestoreCacheConfigurator.formatOfflineSafeError(err, "अधिगम प्रतिफल (LO) लोड करने में त्रुटि", isWriteOperation = false)
                        ?.let { _errorMessage.value = it }
                }
                .collect { _learningOutcomes.value = it }
        }
        observerJobs += viewModelScope.launch {
            repo.observeSheets(clean)
                .catch { err ->
                    FirestoreCacheConfigurator.formatOfflineSafeError(err, "विश्लेषण पत्रक लोड करने में त्रुटि", isWriteOperation = false)
                        ?.let { _errorMessage.value = it }
                }
                .collect { _sheets.value = it }
        }
        observerJobs += viewModelScope.launch {
            repo.observeRemedialPlans(clean)
                .catch { err ->
                    FirestoreCacheConfigurator.formatOfflineSafeError(err, "उपचारात्मक योजना लोड करने में त्रुटि", isWriteOperation = false)
                        ?.let { _errorMessage.value = it }
                }
                .collect { _remedialPlans.value = it }
        }
    }

    fun clearFeedback() {
        _statusMessage.value = null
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
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "परीक्षा सहेजने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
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
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "परीक्षा हटाने में त्रुटि।", isWriteOperation = true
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
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "LO सहेजने में त्रुटि।", isWriteOperation = true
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
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "LO हटाने में त्रुटि।", isWriteOperation = true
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
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err, "पत्रक सहेजने में त्रुटि।", isWriteOperation = true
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
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "उपचारात्मक योजना सहेजने में त्रुटि।", isWriteOperation = true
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
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "हटाने में त्रुटि।", isWriteOperation = true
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
                    _aiScanState.value = PratibhaPaperAiUiState.Error(
                        err.localizedMessage ?: "AI प्रश्नपत्र विश्लेषण असफल रहा। कृपया पुनः प्रयास करें।"
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _aiScanState.value = PratibhaPaperAiUiState.Error(
                    e.localizedMessage ?: "AI प्रश्नपत्र विश्लेषण में अप्रत्याशित त्रुटि हुई।"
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
}
