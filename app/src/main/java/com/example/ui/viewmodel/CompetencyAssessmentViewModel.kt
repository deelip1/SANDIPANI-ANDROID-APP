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

    fun archiveMasterItem(
        item: CompetencyMasterItem,
        actorName: String,
        actorRole: String,
        reason: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = boundOwnerId ?: item.ownerId.trim()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.archiveMasterItem(ownerId, item.id, item.titleHi.ifBlank { item.titleEn }, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("दक्षता आर्काइव (Soft Delete) की गई।")
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "दक्षता आर्काइव करने में त्रुटि।", isWriteOperation = true)
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreMasterItem(
        item: CompetencyMasterItem,
        actorName: String,
        actorRole: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = boundOwnerId ?: item.ownerId.trim()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.restoreMasterItem(ownerId, item.id, item.titleHi.ifBlank { item.titleEn }, actorName, actorRole)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("दक्षता रिस्टोर की गई।")
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "दक्षता रिस्टोर करने में त्रुटि।", isWriteOperation = true)
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun permanentDeleteMasterItem(
        item: CompetencyMasterItem,
        actorName: String,
        actorRole: String,
        reason: String = "",
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = boundOwnerId ?: item.ownerId.trim()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.permanentDeleteMasterItem(ownerId, item.id, item.titleHi.ifBlank { item.titleEn }, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("दक्षता स्थायी रूप से हटाई गई।")
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "दक्षता स्थायी रूप से हटाने में त्रुटि।", isWriteOperation = true)
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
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

    fun archiveSchedule(
        schedule: CompetencyAssessmentSchedule,
        actorName: String,
        actorRole: String,
        reason: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = boundOwnerId ?: schedule.ownerId.trim()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.archiveSchedule(ownerId, schedule.id, schedule.title, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("अनुसूची आर्काइव (Soft Delete) की गई।")
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "अनुसूची आर्काइव करने में त्रुटि।", isWriteOperation = true)
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreSchedule(
        schedule: CompetencyAssessmentSchedule,
        actorName: String,
        actorRole: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = boundOwnerId ?: schedule.ownerId.trim()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.restoreSchedule(ownerId, schedule.id, schedule.title, actorName, actorRole)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("अनुसूची रिस्टोर की गई।")
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "अनुसूची रिस्टोर करने में त्रुटि।", isWriteOperation = true)
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun permanentDeleteSchedule(
        schedule: CompetencyAssessmentSchedule,
        actorName: String,
        actorRole: String,
        reason: String = "",
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = boundOwnerId ?: schedule.ownerId.trim()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.permanentDeleteSchedule(ownerId, schedule.id, schedule.title, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("अनुसूची स्थायी रूप से हटाई गई।")
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "अनुसूची स्थायी रूप से हटाने में त्रुटि।", isWriteOperation = true)
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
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

    suspend fun countMarksForWrittenTest(test: CompetencyWrittenTest): Pair<Int, Boolean> {
        val ownerId = boundOwnerId ?: test.ownerId.trim()
        return repository.countMarksForWrittenTest(ownerId, test)
    }

    suspend fun countAssessmentsForMasterOrSchedule(): Pair<Int, Boolean> {
        val ownerId = boundOwnerId.orEmpty()
        return repository.countAssessmentsForMasterOrSchedule(ownerId)
    }

    fun archiveWrittenTest(
        test: CompetencyWrittenTest,
        actorName: String,
        actorRole: String,
        reason: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = boundOwnerId ?: test.ownerId.trim()
        val title = "${test.testName.ifBlank { test.assessmentPeriod }} (${test.className}-${test.section} • ${test.subjectName})"
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.archiveWrittenTest(ownerId, test.id, title, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("लिखित परीक्षा आर्काइव (Soft Delete) की गई।")
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "लिखित परीक्षा आर्काइव करने में त्रुटि।", isWriteOperation = true)
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreWrittenTest(
        test: CompetencyWrittenTest,
        actorName: String,
        actorRole: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = boundOwnerId ?: test.ownerId.trim()
        val title = "${test.testName.ifBlank { test.assessmentPeriod }} (${test.className}-${test.section} • ${test.subjectName})"
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.restoreWrittenTest(ownerId, test.id, title, actorName, actorRole)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("लिखित परीक्षा रिस्टोर की गई।")
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "लिखित परीक्षा रिस्टोर करने में त्रुटि।", isWriteOperation = true)
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun permanentDeleteWrittenTest(
        test: CompetencyWrittenTest,
        actorName: String,
        actorRole: String,
        reason: String = "",
        onDone: (Boolean) -> Unit = {}
    ) {
        val ownerId = boundOwnerId ?: test.ownerId.trim()
        val title = "${test.testName.ifBlank { test.assessmentPeriod }} (${test.className}-${test.section} • ${test.subjectName})"
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.permanentDeleteWrittenTest(ownerId, test.id, title, actorName, actorRole, reason)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("लिखित परीक्षा स्थायी रूप से हटाई गई।")
                        onDone(true)
                    }
                    .onFailure {
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "लिखित परीक्षा स्थायी रूप से हटाने में त्रुटि।", isWriteOperation = true)
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) { _statusMessage.value = safe; onDone(true) }
                        else { _errorMessage.value = safe; onDone(false) }
                    }
            } finally {
                _isBusy.value = false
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

    fun copyWrittenTestSetupToSections(
        activeTest: CompetencyWrittenTest,
        targetOrSourceSections: List<String>,
        mode: com.example.util.SectionCopyMode,
        direction: com.example.util.SectionCopyDirection,
        allTests: List<CompetencyWrittenTest>,
        actorUid: String,
        actorName: String,
        onCompleted: () -> Unit = {}
    ) {
        val ownerId = boundOwnerId ?: return
        val cleanSecs = targetOrSourceSections.map { it.trim().ifBlank { "A" }.uppercase() }.distinct()
        if (cleanSecs.isEmpty()) return

        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                val targets = mutableListOf<CompetencyWrittenTest>()
                val existingIds = mutableSetOf<String>()
                var sourceId = activeTest.id.ifBlank { "${activeTest.className}-${activeTest.section}" }

                if (direction == com.example.util.SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                    cleanSecs.forEach { targetSec ->
                        val existing = allTests.firstOrNull {
                            it.academicSession.trim().equals(activeTest.academicSession.trim(), ignoreCase = true) &&
                                it.assessmentPeriod.equals(activeTest.assessmentPeriod, ignoreCase = true) &&
                                it.className.trim().equals(activeTest.className.trim(), ignoreCase = true) &&
                                it.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                                com.example.util.ExamTeacherAccessResolver.subjectsMatch(it.subjectName, activeTest.subjectName)
                        }
                        if (existing?.id?.isNotBlank() == true) existingIds += existing.id
                        targets += com.example.util.ExamSectionCopyEngine.buildCopiedWrittenTest(
                            source = activeTest,
                            targetSection = targetSec,
                            existingTarget = existing,
                            mode = mode,
                            actorUid = actorUid,
                            actorName = actorName
                        )
                    }
                } else {
                    val donorSec = cleanSecs.first()
                    val donor = allTests.firstOrNull {
                        it.academicSession.trim().equals(activeTest.academicSession.trim(), ignoreCase = true) &&
                            it.assessmentPeriod.equals(activeTest.assessmentPeriod, ignoreCase = true) &&
                            it.className.trim().equals(activeTest.className.trim(), ignoreCase = true) &&
                            it.section.trim().ifBlank { "A" }.equals(donorSec, ignoreCase = true) &&
                            com.example.util.ExamTeacherAccessResolver.subjectsMatch(it.subjectName, activeTest.subjectName)
                    }
                    if (donor == null) {
                        _errorMessage.value = "सेक्शन $donorSec का लिखित परीक्षण सेटअप उपलब्ध नहीं है।"
                        return@launch
                    }
                    sourceId = donor.id.ifBlank { "${donor.className}-${donor.section}" }
                    if (activeTest.id.isNotBlank()) existingIds += activeTest.id
                    targets += com.example.util.ExamSectionCopyEngine.buildCopiedWrittenTest(
                        source = donor,
                        targetSection = activeTest.section,
                        existingTarget = activeTest,
                        mode = mode,
                        actorUid = actorUid,
                        actorName = actorName
                    )
                }

                repository.copyWrittenTestSetupToTargetsBatch(
                    ownerId = ownerId,
                    targetTests = targets,
                    existingTargetIds = existingIds,
                    copiedFromSectionId = sourceId,
                    actorName = actorName
                ).onSuccess { count ->
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        if (direction == com.example.util.SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                            "$count सेक्शनों में प्रश्न एवं दक्षता सेटअप कॉपी किया गया (विद्यार्थी अंक सुरक्षित)।"
                        } else {
                            "सेक्शन ${cleanSecs.first()} से लिखित परीक्षण सेटअप इम्पोर्ट किया गया।"
                        }
                    )
                    onCompleted()
                }.onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                        it, "सेटअप कॉपी/इम्पोर्ट करने में त्रुटि।", isWriteOperation = true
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

    override fun onCleared() {
        listenerJobs.forEach { it.cancel() }
        super.onCleared()
    }
}
