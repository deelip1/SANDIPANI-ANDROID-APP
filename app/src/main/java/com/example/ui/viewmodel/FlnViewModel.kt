package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.FLN_CLASSES
import com.example.data.model.FlnAiAssessmentMaterial
import com.example.data.model.FlnAssessmentRecord
import com.example.data.model.FlnCompetencyColumn
import com.example.data.model.FlnDateClock
import com.example.data.model.FlnFrameworkConfig
import com.example.data.model.FlnOriginalFormsCatalog
import com.example.data.model.FlnRemedialPlanDetail
import com.example.data.model.FlnSubject
import com.example.data.model.FlnSupportRecord
import com.example.data.model.FlnSupportRecordType
import com.example.data.model.FlnSupportStatus
import com.example.data.model.Student
import com.example.data.model.TeacherPermissionGrant
import com.example.data.repository.FlnRepository
import com.example.util.FlnAiGenerator
import com.example.util.FlnAiUiState
import com.example.util.FlnMaterialRequest
import com.example.util.FlnRemedialPlanRequest
import com.example.util.TeacherClassAccessScope
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Pure RBAC helper for FLN Classes 1–5:
 * - Super Admin / Principal / Admin / FLN Broad Grant: full access to Classes 1–5 & both Hindi/Math
 * - Class Teacher / Subject Teacher: restricted to their assigned Classes 1–5, Sections & Subjects
 */
object FlnAccessHelper {

    fun allowedClasses(
        isPrincipalOrAdmin: Boolean,
        teacherAccessScope: TeacherClassAccessScope,
        ownPermissionGrant: TeacherPermissionGrant?
    ): List<String> {
        if (isPrincipalOrAdmin || ownPermissionGrant?.globalMarkAttendance == true) {
            return FLN_CLASSES
        }
        return (teacherAccessScope.primaryAssignedClasses + teacherAccessScope.delegatedClasses)
            .map { it.normalizedClass.filter { ch -> ch.isDigit() } }
            .filter { it in FLN_CLASSES }
            .distinct()
            .sortedBy { it.toIntOrNull() ?: 99 }
    }

    fun allowedSectionsForClass(
        isPrincipalOrAdmin: Boolean,
        className: String,
        availableSections: List<String>,
        teacherAccessScope: TeacherClassAccessScope,
        ownPermissionGrant: TeacherPermissionGrant?
    ): List<String> {
        val cleanClass = className.filter { it.isDigit() }
        val base = availableSections.filter { it.isNotBlank() }.distinct().sorted().ifEmpty { listOf("A") }
        if (isPrincipalOrAdmin || ownPermissionGrant?.globalMarkAttendance == true) {
            return base
        }
        val matched = (teacherAccessScope.primaryAssignedClasses + teacherAccessScope.delegatedClasses)
            .filter { it.normalizedClass.filter { ch -> ch.isDigit() } == cleanClass }
            .map { it.normalizedSection }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        return matched
    }

    fun allowedSubjects(
        isPrincipalOrAdmin: Boolean,
        assignedSubjectNames: List<String>,
        isClassTeacherForSelectedClass: Boolean,
        ownPermissionGrant: TeacherPermissionGrant?
    ): List<FlnSubject> {
        if (isPrincipalOrAdmin || isClassTeacherForSelectedClass || ownPermissionGrant?.globalMarkAttendance == true) {
            return FlnSubject.entries
        }
        if (assignedSubjectNames.isEmpty()) return FlnSubject.entries
        val matched = mutableListOf<FlnSubject>()
        if (assignedSubjectNames.any { it.contains("hindi", true) || it.contains("हिंदी") }) {
            matched.add(FlnSubject.HINDI)
        }
        if (assignedSubjectNames.any { it.contains("math", true) || it.contains("गणित") }) {
            matched.add(FlnSubject.MATH)
        }
        return matched.ifEmpty { FlnSubject.entries }
    }

    fun canAssessStudent(
        isPrincipalOrAdmin: Boolean,
        className: String,
        section: String,
        subject: FlnSubject,
        teacherAccessScope: TeacherClassAccessScope,
        assignedSubjectNames: List<String>,
        ownPermissionGrant: TeacherPermissionGrant?
    ): Boolean {
        if (isPrincipalOrAdmin || ownPermissionGrant?.globalMarkAttendance == true) return true
        val cleanClass = className.filter { it.isDigit() }
        if (cleanClass !in FLN_CLASSES) return false
        val hasClassAccess = (teacherAccessScope.primaryAssignedClasses + teacherAccessScope.delegatedClasses)
            .any {
                it.normalizedClass.filter { ch -> ch.isDigit() } == cleanClass &&
                    (it.normalizedSection.isBlank() || it.normalizedSection.equals(section.trim(), ignoreCase = true))
            }
        if (!hasClassAccess) return false
        val isPrimaryClassTeacher = teacherAccessScope.primaryAssignedClasses.any {
            it.normalizedClass.filter { ch -> ch.isDigit() } == cleanClass &&
                it.normalizedSection.equals(section.trim(), ignoreCase = true)
        }
        return subject in allowedSubjects(false, assignedSubjectNames, isPrimaryClassTeacher, ownPermissionGrant)
    }
}

class FlnViewModel(application: Application) : AndroidViewModel(application) {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        application.getString(R.string.firestore_database_id)
    )
    private val repository = FlnRepository(db)

    private var boundOwnerId: String = ""
    private var frameworksJob: Job? = null
    private var assessmentsJob: Job? = null
    private var supportJob: Job? = null

    private val _frameworks = MutableStateFlow<List<FlnFrameworkConfig>>(emptyList())
    val frameworks: StateFlow<List<FlnFrameworkConfig>> = _frameworks.asStateFlow()

    private val _assessments = MutableStateFlow<List<FlnAssessmentRecord>>(emptyList())
    val assessments: StateFlow<List<FlnAssessmentRecord>> = _assessments.asStateFlow()

    private val _supportRecords = MutableStateFlow<List<FlnSupportRecord>>(emptyList())
    val supportRecords: StateFlow<List<FlnSupportRecord>> = _supportRecords.asStateFlow()

    private val _materialAiState = MutableStateFlow<FlnAiUiState<FlnAiAssessmentMaterial>>(FlnAiUiState.Idle)
    val materialAiState: StateFlow<FlnAiUiState<FlnAiAssessmentMaterial>> = _materialAiState.asStateFlow()

    private val _remedialAiState = MutableStateFlow<FlnAiUiState<FlnRemedialPlanDetail>>(FlnAiUiState.Idle)
    val remedialAiState: StateFlow<FlnAiUiState<FlnRemedialPlanDetail>> = _remedialAiState.asStateFlow()

    private val _savingStudentId = MutableStateFlow<String?>(null)
    val savingStudentId: StateFlow<String?> = _savingStudentId.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun resetMaterialAiState() {
        _materialAiState.value = FlnAiUiState.Idle
    }

    fun resetRemedialAiState() {
        _remedialAiState.value = FlnAiUiState.Idle
    }

    fun bindSession(ownerId: String) {
        if (ownerId.isBlank()) {
            frameworksJob?.cancel()
            assessmentsJob?.cancel()
            supportJob?.cancel()
            boundOwnerId = ""
            _frameworks.value = emptyList()
            _assessments.value = emptyList()
            _supportRecords.value = emptyList()
            return
        }
        if (ownerId == boundOwnerId) return
        boundOwnerId = ownerId

        frameworksJob?.cancel()
        frameworksJob = viewModelScope.launch {
            repository.observeFrameworks(ownerId).collect { _frameworks.value = it }
        }
        assessmentsJob?.cancel()
        assessmentsJob = viewModelScope.launch {
            repository.observeAssessments(ownerId).collect { _assessments.value = it }
        }
        supportJob?.cancel()
        supportJob = viewModelScope.launch {
            repository.observeSupportRecords(ownerId).collect { _supportRecords.value = it }
        }
    }

    /**
     * Quick single-tick auto-save for the Spreadsheet Register & Individual Assessment (Modules 5 & 6).
     * Passing `highestLevel = -1` sets explicit Not Assessed (`assessed = false, highestLevel = -1`).
     * Passing `highestLevel = 0..N` marks ONLY that highest demonstrated competency (`assessed = true`).
     */
    fun recordStudentCompetency(
        ownerId: String,
        academicSession: String,
        assessmentPeriod: String,
        assessmentDateDdMmYyyy: String,
        weekLabel: String,
        dayLabel: String,
        monthLabel: String,
        student: Student,
        subject: FlnSubject,
        highestLevel: Int,
        teacherUid: String,
        teacherName: String,
        evidenceNote: String = "",
        teacherRemarks: String = "",
        parentGuidance: String = "",
        nextAssessmentDate: String = "",
        existingRecord: FlnAssessmentRecord? = null
    ) {
        if (ownerId.isBlank()) return
        val cleanClass = student.className.filter { it.isDigit() }.ifBlank { "1" }
        val template = FlnOriginalFormsCatalog.resolveTemplate(cleanClass, subject, _frameworks.value)
        val isAssessed = highestLevel >= 0
        val clampedLevel = if (isAssessed) highestLevel.coerceIn(0, template.maxLevel) else -1
        val levelLabel = if (isAssessed) {
            "स्तर $clampedLevel (${template.columnForLevel(clampedLevel)?.titleHi.orEmpty()})"
        } else {
            "आकलन लंबित (Not Assessed)"
        }
        val prevLabel = if (existingRecord?.assessed == true && existingRecord.highestLevel >= 0) {
            "स्तर ${existingRecord.highestLevel}"
        } else {
            "आकलन लंबित"
        }

        val record = FlnAssessmentRecord(
            id = existingRecord?.id.orEmpty(),
            ownerId = ownerId,
            academicSession = academicSession,
            assessmentPeriod = assessmentPeriod,
            assessmentDateDdMmYyyy = assessmentDateDdMmYyyy.ifBlank { FlnDateClock.todayDdMmYyyy() },
            assessmentDateIso = FlnDateClock.ddMmYyyyToIso(assessmentDateDdMmYyyy),
            weekLabel = weekLabel,
            dayLabel = dayLabel,
            monthLabel = monthLabel.ifBlank { FlnDateClock.currentHindiMonth() },
            className = cleanClass,
            section = student.section.ifBlank { "A" },
            subject = subject.name,
            formCode = template.formCode,
            studentId = student.id,
            studentName = student.name,
            scholarNo = student.scholarNo,
            rollNo = student.rollNo,
            assessed = isAssessed,
            highestLevel = clampedLevel,
            evidenceNote = evidenceNote.ifBlank { existingRecord?.evidenceNote.orEmpty() },
            teacherRemarks = teacherRemarks.ifBlank { existingRecord?.teacherRemarks.orEmpty() },
            parentGuidance = parentGuidance.ifBlank { existingRecord?.parentGuidance.orEmpty() },
            nextAssessmentDate = nextAssessmentDate.ifBlank { existingRecord?.nextAssessmentDate.orEmpty() },
            teacherUid = teacherUid,
            teacherName = teacherName,
            auditLogs = existingRecord?.auditLogs.orEmpty()
        )

        viewModelScope.launch {
            _savingStudentId.value = student.id
            try {
                val result = repository.saveAssessment(
                    ownerId = ownerId,
                    record = record,
                    auditActionSummary = "$prevLabel → $levelLabel ($assessmentPeriod)"
                )
                result.onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("${student.name}: $levelLabel सहेजा गया ✓")
                }.onFailure { err ->
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err, "सहेजने में त्रुटि।", isWriteOperation = true
                    )
                    _statusMessage.value = if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safe else "सहेजने में त्रुटि: $safe"
                }
            } finally {
                _savingStudentId.value = null
            }
        }
    }

    fun generateAssessmentMaterial(request: FlnMaterialRequest) {
        viewModelScope.launch {
            _materialAiState.value = FlnAiUiState.Loading("AI कक्षा ${request.className} ${request.subject.labelHi} आकलन सामग्री तैयार कर रहा है...")
            try {
                val result = FlnAiGenerator.generateAssessmentMaterial(request)
                _materialAiState.value = FlnAiUiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "FLN material generation timed out", e)
                _materialAiState.value = FlnAiUiState.Error("AI प्रतिक्रिया में समय अधिक लगा। कृपया पुनः प्रयास करें।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "FLN material generation failed", e)
                _materialAiState.value = FlnAiUiState.Error(e.localizedMessage ?: "AI आकलन सामग्री तैयार करने में त्रुटि हुई।")
            }
        }
    }

    fun saveAssessmentMaterial(
        ownerId: String,
        academicSession: String,
        material: FlnAiAssessmentMaterial,
        teacherUid: String,
        teacherName: String
    ) {
        viewModelScope.launch {
            val rec = FlnSupportRecord(
                ownerId = ownerId,
                academicSession = academicSession,
                recordType = FlnSupportRecordType.AI_MATERIAL.name,
                className = material.className,
                section = "A",
                subject = material.subject.name,
                title = material.titleHi,
                groupOrLevelTag = material.materialCategoryHi,
                status = FlnSupportStatus.ACTIVE.name,
                dueDateDdMmYyyy = FlnDateClock.todayDdMmYyyy(),
                targetLevel = material.level,
                payloadJson = FlnAiGenerator.materialToJson(material),
                teacherUid = teacherUid,
                teacherName = teacherName
            )
            repository.saveSupportRecord(ownerId, rec)
                .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("आकलन सामग्री पुनः उपयोग के लिए सहेजी गई ✓") }
                .onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "सामग्री सहेजने में त्रुटि।", isWriteOperation = true)
                    _statusMessage.value = if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safe else "सामग्री सहेजने में त्रुटि: $safe"
                }
        }
    }

    fun generateRemedialPlan(request: FlnRemedialPlanRequest) {
        viewModelScope.launch {
            _remedialAiState.value = FlnAiUiState.Loading("AI ${request.studentOrGroupName} हेतु हिंदी उपचारात्मक शिक्षण योजना तैयार कर रहा है...")
            try {
                val plan = FlnAiGenerator.generateRemedialPlan(request)
                _remedialAiState.value = FlnAiUiState.Success(plan)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "FLN remedial plan timed out", e)
                _remedialAiState.value = FlnAiUiState.Error("AI प्रतिक्रिया में समय अधिक लगा। कृपया पुनः प्रयास करें।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "FLN remedial plan failed", e)
                _remedialAiState.value = FlnAiUiState.Error(e.localizedMessage ?: "उपचारात्मक योजना बनाने में त्रुटि हुई।")
            }
        }
    }

    fun saveRemedialPlan(
        ownerId: String,
        academicSession: String,
        className: String,
        section: String,
        subject: FlnSubject,
        studentId: String,
        plan: FlnRemedialPlanDetail,
        targetLevel: Int,
        teacherUid: String,
        teacherName: String
    ) {
        viewModelScope.launch {
            val rec = FlnSupportRecord(
                ownerId = ownerId,
                academicSession = academicSession,
                recordType = FlnSupportRecordType.REMEDIAL_PLAN.name,
                className = className,
                section = section.ifBlank { "A" },
                subject = subject.name,
                studentId = studentId,
                studentName = plan.studentName,
                title = "${plan.studentName} — ${plan.targetLevelLabel}",
                groupOrLevelTag = plan.planScope,
                status = FlnSupportStatus.IN_PROGRESS.name,
                dueDateDdMmYyyy = plan.reassessmentDateDdMmYyyy,
                targetLevel = targetLevel,
                payloadJson = FlnAiGenerator.remedialPlanToJson(plan),
                teacherUid = teacherUid,
                teacherName = teacherName
            )
            repository.saveSupportRecord(ownerId, rec)
                .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("उपचारात्मक शिक्षण योजना सहेजी गई ✓") }
                .onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "योजना सहेजने में त्रुटि।", isWriteOperation = true)
                    _statusMessage.value = if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safe else "योजना सहेजने में त्रुटि: $safe"
                }
        }
    }

    fun saveLearningGroupOverride(
        ownerId: String,
        academicSession: String,
        student: Student,
        subject: FlnSubject,
        groupKey: String,
        groupNameHi: String,
        teacherUid: String,
        teacherName: String
    ) {
        viewModelScope.launch {
            val existing = _supportRecords.value.firstOrNull {
                it.recordTypeEnum == FlnSupportRecordType.LEARNING_GROUP &&
                    it.studentId == student.id &&
                    it.subject.equals(subject.name, ignoreCase = true)
            }
            val rec = FlnSupportRecord(
                id = existing?.id.orEmpty(),
                ownerId = ownerId,
                academicSession = academicSession,
                recordType = FlnSupportRecordType.LEARNING_GROUP.name,
                className = student.className.filter { it.isDigit() }.ifBlank { "1" },
                section = student.section.ifBlank { "A" },
                subject = subject.name,
                studentId = student.id,
                studentName = student.name,
                title = groupNameHi,
                groupOrLevelTag = groupKey,
                status = FlnSupportStatus.ACTIVE.name,
                dueDateDdMmYyyy = FlnDateClock.todayDdMmYyyy(),
                targetLevel = 0,
                payloadJson = "{}",
                teacherUid = teacherUid,
                teacherName = teacherName
            )
            repository.saveSupportRecord(ownerId, rec)
                .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("${student.name} को '$groupNameHi' में समायोजित किया गया ✓") }
                .onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "समूह बदलने में त्रुटि।", isWriteOperation = true)
                    _statusMessage.value = if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safe else "समूह बदलने में त्रुटि: $safe"
                }
        }
    }

    fun saveReminder(
        ownerId: String,
        academicSession: String,
        className: String,
        section: String,
        subject: String,
        title: String,
        categoryTag: String,
        dueDateDdMmYyyy: String,
        notes: String,
        teacherUid: String,
        teacherName: String
    ) {
        viewModelScope.launch {
            val rec = FlnSupportRecord(
                ownerId = ownerId,
                academicSession = academicSession,
                recordType = FlnSupportRecordType.REMINDER.name,
                className = className,
                section = section.ifBlank { "A" },
                subject = subject,
                title = title.trim(),
                groupOrLevelTag = categoryTag,
                status = FlnSupportStatus.ACTIVE.name,
                dueDateDdMmYyyy = dueDateDdMmYyyy.ifBlank { FlnDateClock.todayDdMmYyyy() },
                targetLevel = -1,
                payloadJson = """{"notes":${org.json.JSONObject.quote(notes)}}""",
                teacherUid = teacherUid,
                teacherName = teacherName
            )
            repository.saveSupportRecord(ownerId, rec)
                .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("FLN रिमाइंडर सहेजा गया ✓") }
                .onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "रिमाइंडर सहेजने में त्रुटि।", isWriteOperation = true)
                    _statusMessage.value = if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safe else "रिमाइंडर सहेजने में त्रुटि: $safe"
                }
        }
    }

    fun updateSupportRecordStatus(ownerId: String, record: FlnSupportRecord, newStatus: FlnSupportStatus) {
        viewModelScope.launch {
            repository.saveSupportRecord(ownerId, record.copy(status = newStatus.name))
                .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("स्थिति '${newStatus.labelHi}' अपडेट की गई ✓") }
                .onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "अपडेट त्रुटि।", isWriteOperation = true)
                    _statusMessage.value = if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safe else "अपडेट त्रुटि: $safe"
                }
        }
    }

    fun deleteSupportRecord(recordId: String) {
        viewModelScope.launch {
            repository.deleteSupportRecord(recordId)
                .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("रिकॉर्ड हटाया गया") }
                .onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "हटाने में त्रुटि।", isWriteOperation = true)
                    _statusMessage.value = if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safe else "हटाने में त्रुटि: $safe"
                }
        }
    }

    fun saveSchoolFlnMetadata(
        ownerId: String,
        academicSession: String,
        janShikshaKendra: String,
        janShikshakName: String,
        defaultWeek: String,
        defaultDay: String
    ) {
        viewModelScope.launch {
            val existing = _frameworks.value.firstOrNull { it.className == "SCHOOL_META" }
            val cfg = FlnFrameworkConfig(
                id = existing?.id.orEmpty().ifBlank { "fw_${ownerId.take(12)}_SCHOOL_META" },
                ownerId = ownerId,
                academicSession = academicSession,
                className = "SCHOOL_META",
                subject = "ALL",
                formCode = "SCHOOL_META",
                titleHi = "विद्यालय FLN प्रशासनिक विवरण",
                officialOriginal = false,
                janShikshaKendra = janShikshaKendra.trim(),
                janShikshakName = janShikshakName.trim(),
                defaultWeek = defaultWeek.trim(),
                defaultDay = defaultDay.trim()
            )
            repository.saveFramework(ownerId, cfg)
                .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("जनशिक्षा केन्द्र एवं FLN सेटिंग्स सहेजी गईं ✓") }
                .onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "सेटिंग्स सहेजने में त्रुटि।", isWriteOperation = true)
                    _statusMessage.value = if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safe else "सेटिंग्स सहेजने में त्रुटि: $safe"
                }
        }
    }

    fun saveConfigurableClassFramework(
        ownerId: String,
        academicSession: String,
        className: String,
        subject: FlnSubject,
        titleHi: String,
        columns: List<FlnCompetencyColumn>
    ) {
        if (className !in listOf("4", "5")) {
            _statusMessage.value = "कक्षा 1–3 के मूल शासकीय प्रपत्र (H1–M3) अपरिवर्तनीय हैं।"
            return
        }
        viewModelScope.launch {
            val existing = _frameworks.value.firstOrNull {
                it.className == className && it.subject.equals(subject.name, ignoreCase = true)
            }
            val cfg = FlnFrameworkConfig(
                id = existing?.id.orEmpty().ifBlank { "fw_${ownerId.take(12)}_c${className}_${subject.name}" },
                ownerId = ownerId,
                academicSession = academicSession,
                className = className,
                subject = subject.name,
                formCode = "${subject.codePrefix}${className}_CONFIG",
                titleHi = titleHi.trim(),
                officialOriginal = false,
                competencies = columns.sortedBy { it.level }.map { it.toMap() }
            )
            repository.saveFramework(ownerId, cfg)
                .onSuccess { _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("कक्षा $className ${subject.labelHi} FLN ढाँचा सहेजा गया ✓") }
                .onFailure {
                    val safe = FirestoreCacheConfigurator.formatOfflineSafeError(it, "ढाँचा सहेजने में त्रुटि।", isWriteOperation = true)
                    _statusMessage.value = if (safe == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) safe else "ढाँचा सहेजने में त्रुटि: $safe"
                }
        }
    }

    companion object {
        private const val TAG = "FlnViewModel"
    }
}
