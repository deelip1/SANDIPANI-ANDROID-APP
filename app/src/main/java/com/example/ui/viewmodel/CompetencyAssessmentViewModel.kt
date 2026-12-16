package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.CompetencyAssessmentSchedule
import com.example.data.model.CompetencyAuditEntry
import com.example.data.model.CompetencyMasterItem
import com.example.data.model.CompetencyRemedialPlan
import com.example.data.model.CompetencyReviewStatus
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.StudentCompetencyAssessment
import com.example.data.repository.CompetencyAssessmentRepository
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CompetencyAssessmentViewModel(application: Application) : AndroidViewModel(application) {
    private val firestore: FirebaseFirestore =
        FirebaseFirestore.getInstance(application.getString(R.string.firestore_database_id))
    private val repository = CompetencyAssessmentRepository(firestore)

    private var boundOwnerId: String? = null
    private val listenerJobs = mutableListOf<Job>()

    private val _masterItems = MutableStateFlow<List<CompetencyMasterItem>>(emptyList())
    val masterItems: StateFlow<List<CompetencyMasterItem>> = _masterItems.asStateFlow()

    private val _schedules = MutableStateFlow<List<CompetencyAssessmentSchedule>>(emptyList())
    val schedules: StateFlow<List<CompetencyAssessmentSchedule>> = _schedules.asStateFlow()

    private val _assessments = MutableStateFlow<List<StudentCompetencyAssessment>>(emptyList())
    val assessments: StateFlow<List<StudentCompetencyAssessment>> = _assessments.asStateFlow()

    private val _writtenTests = MutableStateFlow<List<CompetencyWrittenTest>>(emptyList())
    val writtenTests: StateFlow<List<CompetencyWrittenTest>> = _writtenTests.asStateFlow()

    private val _remedialPlans = MutableStateFlow<List<CompetencyRemedialPlan>>(emptyList())
    val remedialPlans: StateFlow<List<CompetencyRemedialPlan>> = _remedialPlans.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun bindOwner(ownerId: String?) {
        val clean = ownerId?.trim()?.takeIf { it.isNotBlank() }
        if (clean == boundOwnerId) return
        listenerJobs.forEach { it.cancel() }
        listenerJobs.clear()
        boundOwnerId = clean
        if (clean == null) {
            _masterItems.value = emptyList()
            _schedules.value = emptyList()
            _assessments.value = emptyList()
            _writtenTests.value = emptyList()
            _remedialPlans.value = emptyList()
            return
        }
        listenerJobs += viewModelScope.launch { repository.observeMasterItems(clean).collect { _masterItems.value = it } }
        listenerJobs += viewModelScope.launch { repository.observeSchedules(clean).collect { _schedules.value = it } }
        listenerJobs += viewModelScope.launch { repository.observeAssessments(clean).collect { _assessments.value = it } }
        listenerJobs += viewModelScope.launch { repository.observeWrittenTests(clean).collect { _writtenTests.value = it } }
        listenerJobs += viewModelScope.launch { repository.observeRemedialPlans(clean).collect { _remedialPlans.value = it } }
    }

    fun clearFeedback() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun seedDefaultCompetencyFramework() {
        val ownerId = boundOwnerId ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val existingIds = _masterItems.value.map { it.id }.toSet()
                repository.seedDefaultCompetencyMaster(ownerId, existingIds)
                    .onSuccess { added ->
                        val onlineMsg = if (added > 0) {
                            "कक्षा 1–8 की $added विषयवार दक्षताएँ सफलतापूर्वक लोड की गईं।"
                        } else {
                            "सभी मानक विषयवार दक्षताएँ पहले से उपलब्ध हैं।"
                        }
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "दक्षता मास्टर लोड नहीं हो सका।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveMasterItem(item: CompetencyMasterItem) {
        val ownerId = boundOwnerId ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveMasterItem(ownerId, item)
                    .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("दक्षता सफलतापूर्वक सहेजी गई।") }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "दक्षता सहेजने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteMasterItem(itemId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteMasterItem(itemId)
                    .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("दक्षता हटाई गई।") }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "दक्षता हटाने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveSchedule(schedule: CompetencyAssessmentSchedule) {
        val ownerId = boundOwnerId ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveSchedule(ownerId, schedule)
                    .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("मूल्यांकन कैलेंडर अनुसूची सहेजी गई।") }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "अनुसूची सहेजने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteSchedule(scheduleId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteSchedule(scheduleId)
                    .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("अनुसूची हटाई गई।") }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "अनुसूची हटाने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveAssessment(
        assessment: StudentCompetencyAssessment,
        actorUid: String,
        actorName: String,
        actorRole: String,
        silentAutoSave: Boolean = false
    ) {
        val ownerId = boundOwnerId ?: return
        viewModelScope.launch {
            if (!silentAutoSave) _isBusy.value = true
            try {
                val audit = CompetencyAuditEntry(
                    action = if (assessment.reviewStatus == CompetencyReviewStatus.DRAFT.name) "DRAFT_SAVED" else "ASSESSMENT_SAVED",
                    actorUid = actorUid,
                    actorName = actorName,
                    actorRole = actorRole,
                    summary = "${assessment.modeEnum.labelHi} — ${assessment.studentName} (${assessment.subjectName})",
                    timestampMillis = System.currentTimeMillis()
                )
                repository.saveAssessment(ownerId, assessment, audit)
                    .onSuccess {
                        if (!silentAutoSave) {
                            _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                                "${assessment.studentName} का ${assessment.modeEnum.labelHi} सफलतापूर्वक सहेजा गया।"
                            )
                        }
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "मूल्यांकन सहेजने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            if (!silentAutoSave) _statusMessage.value = safe
                        } else if (!silentAutoSave) {
                            _errorMessage.value = safe
                        }
                    }
            } finally {
                if (!silentAutoSave) _isBusy.value = false
            }
        }
    }

    fun reviewAssessment(
        assessment: StudentCompetencyAssessment,
        targetStatus: CompetencyReviewStatus,
        reviewerUid: String,
        reviewerName: String,
        reviewerRole: String,
        remarks: String
    ) {
        val ownerId = boundOwnerId ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val updated = assessment.copy(
                    reviewStatus = targetStatus.name,
                    reviewedByUid = reviewerUid,
                    reviewedByName = reviewerName,
                    reviewRemarks = remarks
                )
                val audit = CompetencyAuditEntry(
                    action = "REVIEW_${targetStatus.name}",
                    actorUid = reviewerUid,
                    actorName = reviewerName,
                    actorRole = reviewerRole,
                    summary = "${targetStatus.labelHi}: $remarks",
                    timestampMillis = System.currentTimeMillis()
                )
                repository.saveAssessment(ownerId, updated, audit)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "समीक्षा स्थिति अपडेट हुई: ${targetStatus.labelHi}"
                        )
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "समीक्षा अपडेट नहीं हो सकी।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteAssessment(assessmentId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteAssessment(assessmentId)
                    .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("मूल्यांकन अभिलेख हटाया गया।") }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "अभिलेख हटाने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveWrittenTest(
        test: CompetencyWrittenTest,
        actorUid: String,
        actorName: String,
        actorRole: String,
        silentAutoSave: Boolean = false
    ) {
        val ownerId = boundOwnerId ?: return
        viewModelScope.launch {
            if (!silentAutoSave) _isBusy.value = true
            try {
                val audit = CompetencyAuditEntry(
                    action = if (test.reviewStatus == CompetencyReviewStatus.DRAFT.name) "WRITTEN_DRAFT" else "WRITTEN_SAVED",
                    actorUid = actorUid,
                    actorName = actorName,
                    actorRole = actorRole,
                    summary = "${test.testName} (${test.className}-${test.section} ${test.subjectName})",
                    timestampMillis = System.currentTimeMillis()
                )
                repository.saveWrittenTest(ownerId, test, audit)
                    .onSuccess {
                        if (!silentAutoSave) {
                            _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                                "लिखित परीक्षा '${test.testName}' सफलतापूर्वक सहेजी गई।"
                            )
                        }
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "लिखित परीक्षा सहेजने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                            if (!silentAutoSave) _statusMessage.value = safe
                        } else if (!silentAutoSave) {
                            _errorMessage.value = safe
                        }
                    }
            } finally {
                if (!silentAutoSave) _isBusy.value = false
            }
        }
    }

    fun deleteWrittenTest(testId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteWrittenTest(testId)
                    .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("लिखित परीक्षा हटाई गई।") }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "लिखित परीक्षा हटाने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveRemedialPlan(
        plan: CompetencyRemedialPlan,
        actorUid: String,
        actorName: String,
        actorRole: String
    ) {
        val ownerId = boundOwnerId ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val audit = CompetencyAuditEntry(
                    action = "REMEDIAL_${plan.status}",
                    actorUid = actorUid,
                    actorName = actorName,
                    actorRole = actorRole,
                    summary = "${plan.studentName} (${plan.subjectName}) — ${plan.statusEnum.labelHi}",
                    timestampMillis = System.currentTimeMillis()
                )
                repository.saveRemedialPlan(ownerId, plan, audit)
                    .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("उपचारात्मक शिक्षण योजना सहेजी गई।") }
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
                repository.deleteRemedialPlan(planId)
                    .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("उपचारात्मक योजना हटाई गई।") }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            it, "योजना हटाने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    override fun onCleared() {
        listenerJobs.forEach { it.cancel() }
        super.onCleared()
    }
}
