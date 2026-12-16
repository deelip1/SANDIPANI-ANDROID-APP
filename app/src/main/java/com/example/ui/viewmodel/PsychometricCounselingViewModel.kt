package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.CounselingCaseNote
import com.example.data.model.CounselingLanguageMode
import com.example.data.model.PsychometricTestTemplate
import com.example.data.model.PtmCounselingRecord
import com.example.data.model.Student
import com.example.data.model.StudentPsychometricResult
import com.example.data.repository.PsychometricCounselingRepository
import com.example.util.PsychometricAssessmentEngine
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

data class CounselingSessionBinding(
    val ownerId: String = "",
    val canViewAllResults: Boolean = false,
    val canManagePrivateNotes: Boolean = false,
    val canManagePtm: Boolean = false,
    val linkedStudentId: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class PsychometricCounselingViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = PsychometricCounselingRepository(application.applicationContext)

    private val _binding = MutableStateFlow(CounselingSessionBinding())

    val customTests: StateFlow<List<PsychometricTestTemplate>> = _binding
        .flatMapLatest { b ->
            if (b.ownerId.isBlank()) flowOf(emptyList()) else repo.observeCustomTests(b.ownerId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val results: StateFlow<List<StudentPsychometricResult>> = _binding
        .flatMapLatest { b ->
            when {
                b.ownerId.isBlank() -> flowOf(emptyList())
                b.canViewAllResults -> repo.observeResultsForStaff(b.ownerId)
                !b.linkedStudentId.isNullOrBlank() -> repo.observeResultsForLinkedStudent(b.ownerId, b.linkedStudentId)
                else -> flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Strictly privacy-gated stream: only attaches Firestore listener when the active user holds
     * `counseling.manage_private_notes` (Counselor/Mentor, Principal, Admin, Super Admin).
     */
    val privateCaseNotes: StateFlow<List<CounselingCaseNote>> = _binding
        .flatMapLatest { b ->
            if (b.ownerId.isBlank() || !b.canManagePrivateNotes) {
                flowOf(emptyList())
            } else {
                repo.observePrivateCaseNotes(b.ownerId)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ptmRecords: StateFlow<List<PtmCounselingRecord>> = _binding
        .flatMapLatest { b ->
            if (b.ownerId.isBlank() || (!b.canManagePtm && !b.canViewAllResults)) {
                flowOf(emptyList())
            } else {
                repo.observePtmRecords(b.ownerId)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTestTemplates: StateFlow<List<PsychometricTestTemplate>> = combine(_binding, customTests) { b, custom ->
        val builtIns = if (b.ownerId.isBlank()) emptyList() else PsychometricAssessmentEngine.builtInTestTemplates(b.ownerId)
        builtIns + custom.filter { it.active }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun bindSession(binding: CounselingSessionBinding) {
        if (_binding.value != binding) {
            _binding.value = binding
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun saveCustomTest(
        template: PsychometricTestTemplate,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val ownerId = _binding.value.ownerId
        if (ownerId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.saveCustomTest(ownerId, template)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "कस्टम प्रश्नावली सफलतापूर्वक सहेजी गई! (Custom questionnaire saved.)"
                        )
                        onComplete(true)
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "कस्टम प्रश्नावली सहेजने में त्रुटि।", isWriteOperation = true
                        )
                        _statusMessage.value = safe
                        onComplete(safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteCustomTest(testId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.deleteCustomTest(testId)
                    .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("कस्टम प्रश्नावली हटाई गई।") }
                    .onFailure {
                        _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "हटाने में त्रुटि।", isWriteOperation = true
                        )
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveOrSubmitAssessment(
        student: Student,
        template: PsychometricTestTemplate,
        rawAnswers: Map<String, Int>,
        attemptMode: String,
        languageMode: CounselingLanguageMode,
        conductedByUid: String,
        conductedByName: String,
        isFinalSubmit: Boolean,
        existingResultId: String = "",
        onSaved: (StudentPsychometricResult?) -> Unit = {}
    ) {
        val ownerId = _binding.value.ownerId
        if (ownerId.isBlank()) {
            onSaved(null)
            return
        }
        val evaluated = PsychometricAssessmentEngine.evaluateAssessment(
            ownerId = ownerId,
            student = student,
            template = template,
            rawAnswers = rawAnswers,
            attemptMode = attemptMode,
            languageUsed = languageMode,
            conductedByUid = conductedByUid,
            conductedByName = conductedByName,
            attemptStatus = if (isFinalSubmit) "COMPLETED" else "IN_PROGRESS",
            existingResultId = existingResultId
        )
        viewModelScope.launch {
            if (isFinalSubmit) _isBusy.value = true
            try {
                repo.savePsychometricResult(evaluated)
                    .onSuccess { docId ->
                        val saved = evaluated.copy(id = docId)
                        if (isFinalSubmit) {
                            _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                                "${student.name} का मनोवैज्ञानिक एवं करियर मूल्यांकन सफलतापूर्वक पूर्ण हुआ! (Holland: ${saved.top3RiasecCode})"
                            )
                        }
                        onSaved(saved)
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "मूल्यांकन सहेजने में त्रुटि।", isWriteOperation = true
                        )
                        if (isFinalSubmit) {
                            _statusMessage.value = safe
                        }
                        onSaved(if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) evaluated else null)
                    }
            } finally {
                if (isFinalSubmit) _isBusy.value = false
            }
        }
    }

    fun savePrivateCaseNote(
        note: CounselingCaseNote,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val ownerId = _binding.value.ownerId
        if (ownerId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.savePrivateCaseNote(note.copy(ownerId = ownerId))
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "गोपनीय काउंसलिंग केस सुरक्षित रूप से सहेजा गया। (Confidential case saved.)"
                        )
                        onComplete(true)
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "गोपनीय केस सहेजने में त्रुटि।", isWriteOperation = true
                        )
                        _statusMessage.value = safe
                        onComplete(safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deletePrivateCaseNote(noteId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.deletePrivateCaseNote(noteId)
                    .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("काउंसलिंग केस नोट हटाया गया।") }
                    .onFailure {
                        _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "केस हटाने में त्रुटि।", isWriteOperation = true
                        )
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun savePtmRecord(
        record: PtmCounselingRecord,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val ownerId = _binding.value.ownerId
        if (ownerId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.savePtmRecord(record.copy(ownerId = ownerId))
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "${record.studentName} का PTM काउंसलिंग व अभिभावक फीडबैक सहेजा गया!"
                        )
                        onComplete(true)
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "PTM रिकॉर्ड सहेजने में त्रुटि।", isWriteOperation = true
                        )
                        _statusMessage.value = safe
                        onComplete(safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
