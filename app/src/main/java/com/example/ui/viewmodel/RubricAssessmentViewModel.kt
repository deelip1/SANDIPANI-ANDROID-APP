package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.AssessmentRubricDoc
import com.example.data.model.LearningOutcomeDoc
import com.example.data.model.MpBoardGradeBand
import com.example.data.model.StudentRubricEvaluationDoc
import com.example.data.model.StudentRubricRow
import com.example.data.repository.RubricAssessmentRepository
import com.example.util.MpBoardRubricEngine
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

/**
 * ViewModel for MP Board / RSKMP Rubric Assessment, Learning Level & Learning Outcome (LO) Module.
 * Seamlessly merges Firestore custom LOs & Rubrics with pre-loaded editable Classes 6–8 RSKMP samples
 * so Teacher & Principal workflows function immediately out of the box.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RubricAssessmentViewModel(
    application: Application,
    private val repository: RubricAssessmentRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, RubricAssessmentRepository(application))

    private val _centralOwnerId = MutableStateFlow("")
    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun bindCentralOwnerId(ownerId: String) {
        val clean = ownerId.trim()
        if (_centralOwnerId.value != clean) {
            _centralOwnerId.value = clean
        }
    }

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    private val firestoreLearningOutcomes: StateFlow<List<LearningOutcomeDoc>> = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else repository.observeLearningOutcomes(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Effective Learning Outcomes: custom/saved Firestore LOs override matching built-in sample codes.
     */
    val learningOutcomes: StateFlow<List<LearningOutcomeDoc>> = combine(
        _centralOwnerId,
        firestoreLearningOutcomes
    ) { ownerId, customList ->
        val samples = MpBoardRubricEngine.builtInSampleLearningOutcomes(ownerId)
        val customCodes = customList.map { it.loCode.trim().uppercase() }.toSet()
        (customList + samples.filterNot { it.loCode.trim().uppercase() in customCodes })
            .sortedWith(
                compareBy<LearningOutcomeDoc> { it.className.filter { c -> c.isDigit() }.toIntOrNull() ?: 99 }
                    .thenBy { it.subject }
                    .thenBy { it.loCode }
            )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MpBoardRubricEngine.builtInSampleLearningOutcomes(""))

    private val firestoreRubrics: StateFlow<List<AssessmentRubricDoc>> = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else repository.observeAssessmentRubrics(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Effective Analytic Rubrics: saved Firestore rubrics + pre-loaded editable Classes 6–8 RSKMP rubrics.
     */
    val assessmentRubrics: StateFlow<List<AssessmentRubricDoc>> = combine(
        _centralOwnerId,
        firestoreRubrics
    ) { ownerId, customList ->
        val samples = MpBoardRubricEngine.builtInSampleRubrics(ownerId)
        (customList + samples)
            .sortedWith(
                compareBy<AssessmentRubricDoc> { it.isBuiltInSample }
                    .thenBy { it.className.filter { c -> c.isDigit() }.toIntOrNull() ?: 99 }
                    .thenBy { it.subject }
            )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MpBoardRubricEngine.builtInSampleRubrics(""))

    val evaluationSheets: StateFlow<List<StudentRubricEvaluationDoc>> = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else repository.observeRubricEvaluations(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveLearningOutcome(
        ownerId: String,
        authorizedUids: List<String>,
        lo: LearningOutcomeDoc
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.saveLearningOutcome(ownerId, authorizedUids, lo)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "Learning Outcome (${lo.loCode.uppercase()}) सुरक्षित किया गया।"
                        )
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "LO सुरक्षित नहीं हो सका।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteLearningOutcome(docId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.deleteLearningOutcome(docId)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("Learning Outcome हटाया गया।")
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "LO हटाया नहीं जा सका।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveAssessmentRubric(
        ownerId: String,
        authorizedUids: List<String>,
        actorName: String,
        rubric: AssessmentRubricDoc
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.saveAssessmentRubric(ownerId, authorizedUids, actorName, rubric)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "रुब्रिक '${rubric.titleHi.ifBlank { rubric.titleEn }}' सुरक्षित किया गया।"
                        )
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "रुब्रिक सुरक्षित नहीं हो सका।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveOrSubmitEvaluationSheet(
        ownerId: String,
        authorizedUids: List<String>,
        actorName: String,
        sheet: StudentRubricEvaluationDoc,
        rows: List<StudentRubricRow>,
        submitToPrincipal: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.saveOrSubmitEvaluationSheet(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    actorName = actorName,
                    sheet = sheet,
                    rows = rows,
                    submitToPrincipal = submitToPrincipal
                ).onSuccess {
                    val onlineMsg = if (submitToPrincipal) {
                        "रुब्रिक मूल्यांकन प्राचार्य समीक्षा हेतु सफलतापूर्वक प्रस्तुत व लॉक किया गया।"
                    } else {
                        "रुब्रिक ड्राफ्ट सफलतापूर्वक सुरक्षित किया गया।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                }.onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                        it, "मूल्यांकन सुरक्षित नहीं हो सका।", isWriteOperation = true
                    )
                    if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                    else _errorMessage.value = safe
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun reviewEvaluationSheet(
        ownerId: String,
        sheet: StudentRubricEvaluationDoc,
        approve: Boolean,
        remark: String,
        reviewerName: String,
        reviewerCanApprove: Boolean,
        isSuperAdmin: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.reviewEvaluationSheet(
                    ownerId = ownerId,
                    sheet = sheet,
                    approve = approve,
                    remark = remark,
                    reviewerName = reviewerName,
                    reviewerCanApprove = reviewerCanApprove,
                    isSuperAdmin = isSuperAdmin
                ).onSuccess {
                    val onlineMsg = if (approve) {
                        "कक्षा ${sheet.className}-${sheet.section} (${sheet.subject}) का रुब्रिक मूल्यांकन अनुमोदित किया गया।"
                    } else {
                        "मूल्यांकन शीट सुधार हेतु शिक्षक को वापस भेजी गई।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                }.onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                        it, "समीक्षा कार्रवाई विफल रही।", isWriteOperation = true
                    )
                    if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                    else _errorMessage.value = safe
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveMpBoardGradingBands(
        ownerId: String,
        bands: List<MpBoardGradeBand>,
        isSuperAdmin: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.saveMpBoardGradingBands(ownerId, bands, isSuperAdmin)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "MP Board / RSKMP ग्रेडिंग बैंड अपडेट किए गए।"
                        )
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "ग्रेडिंग बैंड अपडेट नहीं हो सके।", isWriteOperation = true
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
