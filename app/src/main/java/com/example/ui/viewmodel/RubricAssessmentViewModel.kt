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
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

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
    }.stateIn(viewModelScope, SharingStarted.Lazily, MpBoardRubricEngine.builtInSampleLearningOutcomes(""))

    private val firestoreRubrics: StateFlow<List<AssessmentRubricDoc>> = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else repository.observeAssessmentRubrics(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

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
    }.stateIn(viewModelScope, SharingStarted.Lazily, MpBoardRubricEngine.builtInSampleRubrics(""))

    val evaluationSheets: StateFlow<List<StudentRubricEvaluationDoc>> = _centralOwnerId
        .flatMapLatest { ownerId ->
            if (ownerId.isBlank()) flowOf(emptyList())
            else repository.observeRubricEvaluations(ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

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

    suspend fun countEvaluationsForRubric(rubricId: String): Pair<Int, Boolean> {
        val ownerId = _centralOwnerId.value
        return repository.countEvaluationsForRubric(ownerId, rubricId, evaluationSheets.value)
    }

    fun archiveRubric(
        rubric: AssessmentRubricDoc,
        actorName: String,
        actorRole: String,
        reason: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = _centralOwnerId.value.ifBlank { rubric.ownerId.trim() }
        val title = rubric.titleHi.ifBlank { rubric.titleEn }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.archiveRubric(ownerId, rubric.id, title, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "रुब्रिक '$title' आर्काइव (Soft Delete) किया गया।"
                        )
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "रुब्रिक आर्काइव करने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreRubric(
        rubric: AssessmentRubricDoc,
        actorName: String,
        actorRole: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = _centralOwnerId.value.ifBlank { rubric.ownerId.trim() }
        val title = rubric.titleHi.ifBlank { rubric.titleEn }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.restoreRubric(ownerId, rubric.id, title, actorName, actorRole)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "रुब्रिक '$title' सफलतापूर्वक रिस्टोर किया गया।"
                        )
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "रुब्रिक रिस्टोर करने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun permanentDeleteRubric(
        rubric: AssessmentRubricDoc,
        actorName: String,
        actorRole: String,
        reason: String = "",
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = _centralOwnerId.value.ifBlank { rubric.ownerId.trim() }
        val title = rubric.titleHi.ifBlank { rubric.titleEn }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.permanentDeleteRubric(ownerId, rubric.id, title, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "रुब्रिक '$title' स्थायी रूप से हटा दिया गया।"
                        )
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "रुब्रिक स्थायी रूप से हटाने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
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

    fun copyRubricSetupToSections(
        ownerId: String,
        authorizedUids: List<String>,
        activeSheet: StudentRubricEvaluationDoc,
        targetOrSourceSections: List<String>,
        mode: com.example.util.SectionCopyMode,
        direction: com.example.util.SectionCopyDirection,
        allSheets: List<StudentRubricEvaluationDoc>,
        actorName: String,
        onCompleted: () -> Unit = {}
    ) {
        val cleanSecs = targetOrSourceSections.map { it.trim().ifBlank { "A" }.uppercase() }.distinct()
        if (cleanSecs.isEmpty() || ownerId.isBlank()) return

        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                val targetSheets = mutableListOf<StudentRubricEvaluationDoc>()
                val existingIds = mutableSetOf<String>()
                var sourceId = activeSheet.id.ifBlank { "${activeSheet.className}-${activeSheet.section}" }

                if (direction == com.example.util.SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                    cleanSecs.forEach { targetSec ->
                        val existing = allSheets.firstOrNull {
                            it.academicYear.trim().equals(activeSheet.academicYear.trim(), ignoreCase = true) &&
                                it.assessmentType.equals(activeSheet.assessmentType, ignoreCase = true) &&
                                it.className.trim().equals(activeSheet.className.trim(), ignoreCase = true) &&
                                it.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                                com.example.util.ExamTeacherAccessResolver.subjectsMatch(it.subject, activeSheet.subject)
                        }
                        if (mode == com.example.util.SectionCopyMode.FILL_EMPTY_ONLY &&
                            existing != null && existing.rubricId.isNotBlank()
                        ) {
                            return@forEach
                        }
                        val docId = existing?.id?.takeIf { it.isNotBlank() }
                            ?: com.example.util.ExamSectionCopyEngine.buildCopiedRubricSheetId(
                                ownerId = ownerId,
                                academicYear = activeSheet.academicYear,
                                className = activeSheet.className,
                                targetSection = targetSec,
                                subject = activeSheet.subject,
                                assessmentType = activeSheet.assessmentType
                            )
                        if (existing?.id?.isNotBlank() == true) existingIds += existing.id
                        targetSheets += activeSheet.copy(
                            id = docId,
                            ownerId = ownerId,
                            section = targetSec,
                            studentRows = emptyList()
                        )
                    }
                } else {
                    val donorSec = cleanSecs.first()
                    val donor = allSheets.firstOrNull {
                        it.academicYear.trim().equals(activeSheet.academicYear.trim(), ignoreCase = true) &&
                            it.assessmentType.equals(activeSheet.assessmentType, ignoreCase = true) &&
                            it.className.trim().equals(activeSheet.className.trim(), ignoreCase = true) &&
                            it.section.trim().ifBlank { "A" }.equals(donorSec, ignoreCase = true) &&
                            com.example.util.ExamTeacherAccessResolver.subjectsMatch(it.subject, activeSheet.subject)
                    }
                    if (donor == null || donor.rubricId.isBlank()) {
                        _errorMessage.value = "सेक्शन $donorSec में कोई रुब्रिक संबद्ध नहीं मिला।"
                        return@launch
                    }
                    sourceId = donor.id.ifBlank { "${donor.className}-${donor.section}" }
                    if (!(mode == com.example.util.SectionCopyMode.FILL_EMPTY_ONLY && activeSheet.rubricId.isNotBlank())) {
                        val docId = activeSheet.id.takeIf { it.isNotBlank() }
                            ?: com.example.util.ExamSectionCopyEngine.buildCopiedRubricSheetId(
                                ownerId = ownerId,
                                academicYear = activeSheet.academicYear,
                                className = activeSheet.className,
                                targetSection = activeSheet.section,
                                subject = activeSheet.subject,
                                assessmentType = activeSheet.assessmentType
                            )
                        if (activeSheet.id.isNotBlank()) existingIds += activeSheet.id
                        targetSheets += donor.copy(
                            id = docId,
                            ownerId = ownerId,
                            section = activeSheet.section.trim().ifBlank { "A" }.uppercase(),
                            studentRows = emptyList()
                        )
                    }
                }

                if (targetSheets.isEmpty()) {
                    _statusMessage.value = "चयनित सेक्शनों में पहले से रुब्रिक मौजूद हैं (Fill Empty मोड सक्रिय)।"
                    onCompleted()
                    return@launch
                }

                repository.copyRubricAssignmentToTargetsBatch(
                    ownerId = ownerId,
                    authorizedUids = authorizedUids,
                    targetSheets = targetSheets,
                    existingIds = existingIds,
                    copiedFromSectionId = sourceId,
                    actorName = actorName
                ).onSuccess { count ->
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        if (direction == com.example.util.SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                            "$count सेक्शनों में रुब्रिक सेटअप कॉपी किया गया (विद्यार्थी अंक सुरक्षित)।"
                        } else {
                            "सेक्शन ${cleanSecs.first()} से रुब्रिक सेटअप इम्पोर्ट किया गया।"
                        }
                    )
                    onCompleted()
                }.onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                        it, "रुब्रिक सेटअप कॉपी/इम्पोर्ट नहीं हो सका।", isWriteOperation = true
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
