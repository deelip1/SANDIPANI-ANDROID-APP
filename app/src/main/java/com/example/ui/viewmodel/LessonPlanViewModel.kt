package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.LESSON_PLAN_CLASSES
import com.example.data.model.LessonPlanRecord
import com.example.data.model.MpBoardNcertSyllabusDefaults
import com.example.data.model.SyllabusChapterEntry
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.defaultLessonPlanSubjectsForClass
import com.example.data.repository.LessonPlanRepository
import com.example.util.LessonPlanAiGenerator
import com.example.util.LessonPlanAiUiState
import com.example.util.LessonPlanGenerationRequest
import com.example.util.PratibhaParvPaperAiAnalyzer
import com.example.util.TeacherClassAccessScope
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Pure RBAC helper determining which Classes (all school classes: Pre-Primary to Class 12) and Subjects
 * a logged-in teacher is permitted to generate lesson plans for, while giving Principal / Super Admin full access.
 */
object LessonPlanAccessHelper {

    fun allowedClasses(
        isPrincipalOrAdmin: Boolean,
        teacherAccessScope: TeacherClassAccessScope,
        ownPermissionGrant: TeacherPermissionGrant?,
        schoolClasses: List<String> = LESSON_PLAN_CLASSES
    ): List<String> {
        val allClasses = (schoolClasses.ifEmpty { LESSON_PLAN_CLASSES })
            .map { com.example.data.model.normalizeLessonPlanClassName(it) }
            .distinct()
            .sortedBy { com.example.data.model.lessonPlanClassSortOrder(it) }
        if (isPrincipalOrAdmin || ownPermissionGrant?.globalMarkAttendance == true) {
            return allClasses
        }
        val assigned = (teacherAccessScope.primaryAssignedClasses + teacherAccessScope.delegatedClasses)
            .map { com.example.data.model.normalizeLessonPlanClassName(it.normalizedClass) }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedBy { com.example.data.model.lessonPlanClassSortOrder(it) }
        return assigned
    }

    fun allowedSectionsForClass(
        isPrincipalOrAdmin: Boolean,
        className: String,
        availableSections: List<String>,
        teacherAccessScope: TeacherClassAccessScope,
        ownPermissionGrant: TeacherPermissionGrant?
    ): List<String> {
        val cleanClass = com.example.data.model.normalizeLessonPlanClassName(className)
        val base = availableSections.filter { it.isNotBlank() }.ifEmpty { listOf("A", "B", "C") }
        if (isPrincipalOrAdmin || ownPermissionGrant?.globalMarkAttendance == true) {
            return base
        }
        val matching = (teacherAccessScope.primaryAssignedClasses + teacherAccessScope.delegatedClasses)
            .filter { com.example.data.model.normalizeLessonPlanClassName(it.normalizedClass).equals(cleanClass, ignoreCase = true) }
            .map { it.normalizedSection }
            .filter { it.isNotBlank() }
            .distinct()
        return matching.ifEmpty { base.take(1) }
    }

    fun allowedSubjectsForClass(
        isPrincipalOrAdmin: Boolean,
        className: String,
        assignedSubjectsForTeacher: List<String>,
        ownPermissionGrant: TeacherPermissionGrant?
    ): List<String> {
        val defaults = defaultLessonPlanSubjectsForClass(className)
        if (isPrincipalOrAdmin || ownPermissionGrant?.globalMarkAttendance == true) {
            return defaults
        }
        if (assignedSubjectsForTeacher.isEmpty()) {
            return defaults
        }
        val assignedKeys = assignedSubjectsForTeacher
            .map { MpBoardNcertSyllabusDefaults.canonicalSubjectKey(it) }
            .filter { it.isNotBlank() }
            .toSet()
        val matchedDefaults = defaults.filter {
            MpBoardNcertSyllabusDefaults.canonicalSubjectKey(it) in assignedKeys
        }
        return matchedDefaults.ifEmpty { assignedSubjectsForTeacher.distinct() }
    }

    fun canGenerateForClassAndSubject(
        isPrincipalOrAdmin: Boolean,
        className: String,
        subjectName: String,
        teacherAccessScope: TeacherClassAccessScope,
        assignedSubjectsForTeacher: List<String>,
        ownPermissionGrant: TeacherPermissionGrant?
    ): Boolean {
        if (isPrincipalOrAdmin || ownPermissionGrant?.globalMarkAttendance == true) return true
        val cleanClass = com.example.data.model.normalizeLessonPlanClassName(className)
        val allowed = allowedClasses(false, teacherAccessScope, ownPermissionGrant)
        if (allowed.none { it.equals(cleanClass, ignoreCase = true) }) return false
        if (assignedSubjectsForTeacher.isEmpty()) return true
        val targetKey = MpBoardNcertSyllabusDefaults.canonicalSubjectKey(subjectName)
        return assignedSubjectsForTeacher.any {
            MpBoardNcertSyllabusDefaults.canonicalSubjectKey(it) == targetKey
        }
    }
}

class LessonPlanViewModel(application: Application) : AndroidViewModel(application) {
    private val firestore: FirebaseFirestore =
        FirebaseFirestore.getInstance(application.getString(R.string.firestore_database_id))
    private val repository = LessonPlanRepository(firestore)

    private var boundKey: String? = null
    private var boundOwnerId: String? = null
    private val listenerJobs = mutableListOf<Job>()

    private val _lessonPlans = MutableStateFlow<List<LessonPlanRecord>>(emptyList())
    val lessonPlans: StateFlow<List<LessonPlanRecord>> = _lessonPlans.asStateFlow()

    private val _customSyllabusChapters = MutableStateFlow<List<SyllabusChapterEntry>>(emptyList())
    val customSyllabusChapters: StateFlow<List<SyllabusChapterEntry>> = _customSyllabusChapters.asStateFlow()

    private val _aiState = MutableStateFlow<LessonPlanAiUiState>(LessonPlanAiUiState.Idle)
    val aiState: StateFlow<LessonPlanAiUiState> = _aiState.asStateFlow()

    private val _activePlan = MutableStateFlow<LessonPlanRecord?>(null)
    val activePlan: StateFlow<LessonPlanRecord?> = _activePlan.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var lastRequest: LessonPlanGenerationRequest? = null
    private var lastImageUris: List<Uri> = emptyList()
    private var lastPdfUri: Uri? = null

    fun bindSession(
        ownerId: String?,
        currentUid: String,
        isPrincipalOrAdmin: Boolean
    ) {
        val cleanOwner = ownerId?.trim()?.takeIf { it.isNotBlank() }
        val key = "$cleanOwner|$currentUid|$isPrincipalOrAdmin"
        if (key == boundKey) return
        listenerJobs.forEach { it.cancel() }
        listenerJobs.clear()
        boundKey = key
        boundOwnerId = cleanOwner
        if (cleanOwner == null || currentUid.isBlank()) {
            _lessonPlans.value = emptyList()
            _customSyllabusChapters.value = emptyList()
            return
        }
        listenerJobs += viewModelScope.launch {
            repository.observeLessonPlans(cleanOwner, currentUid, isPrincipalOrAdmin)
                .collect { _lessonPlans.value = it }
        }
        listenerJobs += viewModelScope.launch {
            repository.observeSyllabusChapters(cleanOwner)
                .collect { _customSyllabusChapters.value = it }
        }
    }

    fun clearFeedback() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun selectExistingPlan(plan: LessonPlanRecord) {
        _activePlan.value = plan
        _aiState.value = LessonPlanAiUiState.Ready(plan)
    }

    fun updateActivePlanDraft(updated: LessonPlanRecord) {
        val marked = updated.copy(editedByTeacher = true)
        _activePlan.value = marked
        _aiState.value = LessonPlanAiUiState.Ready(marked)
    }

    fun duplicatePlanForNewDate(source: LessonPlanRecord, newDateIso: String) {
        val duplicated = source.copy(
            id = "",
            teachingDateIso = newDateIso,
            duplicatedFromPlanId = source.id,
            editedByTeacher = true,
            createdAt = null,
            updatedAt = null
        )
        _activePlan.value = duplicated
        _aiState.value = LessonPlanAiUiState.Ready(duplicated)
        _statusMessage.value = "पिछली पाठ योजना नई दिनांक ($newDateIso) के लिए कॉपी की गई — संपादित कर सेव करें।"
    }

    fun generateLessonPlan(
        request: LessonPlanGenerationRequest,
        imageUris: List<Uri> = emptyList(),
        pdfUri: Uri? = null,
        onGeneratedSuccess: () -> Unit = {}
    ) {
        lastRequest = request
        lastImageUris = imageUris
        lastPdfUri = pdfUri

        viewModelScope.launch {
            val app = getApplication<Application>()
            val bitmaps = mutableListOf<Bitmap>()
            try {
                if (pdfUri != null) {
                    _aiState.value = LessonPlanAiUiState.Generating("अपलोड PDF के पृष्ठ पढ़े जा रहे हैं...")
                    bitmaps += LessonPlanAiGenerator.renderPdfPagesToBitmaps(app, pdfUri)
                    if (bitmaps.isEmpty()) {
                        _aiState.value = LessonPlanAiUiState.Error("PDF फ़ाइल पढ़ी नहीं जा सकी। कृपया मान्य PDF चुनें या पाठ्यपुस्तक की फोटो खींचें।")
                        return@launch
                    }
                }
                if (imageUris.isNotEmpty()) {
                    _aiState.value = LessonPlanAiUiState.Generating("अपलोड फोटो तैयार की जा रही हैं (${imageUris.size} पृष्ठ)...")
                    val remaining = (LessonPlanAiGenerator.MAX_UPLOAD_PAGES - bitmaps.size).coerceAtLeast(0)
                    for (uri in imageUris.take(remaining)) {
                        PratibhaParvPaperAiAnalyzer.decodeScaledBitmapForAi(app, uri, maxDimensionPx = 1500)
                            ?.let { bitmaps += it }
                    }
                    if (bitmaps.isEmpty()) {
                        _aiState.value = LessonPlanAiUiState.Error("चुनी गई फोटो लोड नहीं हो सकी। कृपया स्पष्ट JPG/PNG फोटो चुनें।")
                        return@launch
                    }
                }

                _aiState.value = LessonPlanAiUiState.Generating("AI दैनिक पाठ योजना तैयार की जा रही है...")
                val result = LessonPlanAiGenerator.generateLessonPlan(
                    request = request,
                    attachedBitmaps = bitmaps,
                    onStatusUpdate = { hint ->
                        _aiState.value = LessonPlanAiUiState.Generating(hint)
                    }
                )
                result.onSuccess { outcome ->
                    if (!outcome.sourceImageReadable) {
                        val hint = outcome.imageClarityFeedbackHi.ifBlank {
                            "अपलोड की गई फोटो स्पष्ट नहीं है। कृपया अच्छी रोशनी में सीधी फोटो खींचें या अध्याय व विषय का नाम दर्ज करें।"
                        }
                        _aiState.value = LessonPlanAiUiState.UnclearSource(hint, outcome.plan)
                    } else {
                        _activePlan.value = outcome.plan
                        _aiState.value = LessonPlanAiUiState.Ready(outcome.plan, outcome.imageClarityFeedbackHi)
                        _statusMessage.value = "AI पाठ योजना तैयार है — कृपया प्रीव्यू देखकर सेव करें।"
                        onGeneratedSuccess()
                    }
                }.onFailure { err ->
                    _aiState.value = LessonPlanAiUiState.Error(err.localizedMessage ?: "AI पाठ योजना तैयार नहीं हो सकी।")
                }
            } finally {
                bitmaps.forEach { runCatching { if (!it.isRecycled) it.recycle() } }
            }
        }
    }

    fun regenerateLastPlan(onGeneratedSuccess: () -> Unit = {}) {
        val req = lastRequest
        if (req == null) {
            _errorMessage.value = "पुनः तैयार करने के लिए पहले विषय व कक्षा चुनकर पाठ योजना बनाएं।"
            return
        }
        generateLessonPlan(req, lastImageUris, lastPdfUri, onGeneratedSuccess)
    }

    fun saveActivePlan(planToSave: LessonPlanRecord, onSaved: (String) -> Unit = {}) {
        val ownerId = boundOwnerId
        if (ownerId.isNullOrBlank()) {
            _errorMessage.value = "विद्यालय कार्यक्षेत्र उपलब्ध नहीं है।"
            return
        }
        if (planToSave.chapterName.isBlank()) {
            _errorMessage.value = "कृपया पाठ/अध्याय का नाम भरें।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveLessonPlan(ownerId, planToSave)
                    .onSuccess { docId ->
                        val saved = planToSave.copy(id = docId, ownerId = ownerId)
                        _activePlan.value = saved
                        _aiState.value = LessonPlanAiUiState.Ready(saved)
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "दैनिक पाठ योजना सफलतापूर्वक डेटाबेस में सेव की गई।"
                        )
                        onSaved(docId)
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "पाठ योजना सेव करने में त्रुटि (अनुमति जांचें)।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteLessonPlan(planId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteLessonPlan(planId)
                    .onSuccess {
                        if (_activePlan.value?.id == planId) {
                            _activePlan.value = null
                            _aiState.value = LessonPlanAiUiState.Idle
                        }
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("पाठ योजना हटाई गई।")
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "पाठ योजना हटाने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveSyllabusChapter(entry: SyllabusChapterEntry, onDone: () -> Unit = {}) {
        val ownerId = boundOwnerId ?: return
        if (entry.chapterName.isBlank()) {
            _errorMessage.value = "कृपया अध्याय का नाम दर्ज करें।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveSyllabusChapter(ownerId, entry)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("MP बोर्ड / NCERT पाठ्यक्रम अध्याय सहेजा गया।")
                        onDone()
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "पाठ्यक्रम सहेजने में त्रुटि।", isWriteOperation = true
                        )
                        if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) _statusMessage.value = safe
                        else _errorMessage.value = safe
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteSyllabusChapter(chapterId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteSyllabusChapter(chapterId)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("कस्टम पाठ्यक्रम अध्याय हटाया गया।")
                    }
                    .onFailure { err ->
                        val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "अध्याय हटाने में त्रुटि।", isWriteOperation = true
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
