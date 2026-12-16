package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.AdmitCardEligibilityStatus
import com.example.data.model.CcleUmangSessionRecord
import com.example.data.model.Class10MathLevel
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.Student
import com.example.data.model.StudentCoScholasticRecord
import com.example.data.model.StudentExamAdmitCardRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TermExamSchedule
import com.example.data.repository.TermExaminationRepository
import com.example.util.ExamTimetableAndAdmitCardEngine
import com.example.util.TermExaminationEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TermExaminationViewModel(
    private val repository: TermExaminationRepository
) : ViewModel() {

    private val _ownerId = MutableStateFlow("")

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun bindOwner(ownerId: String?) {
        _ownerId.value = ownerId?.trim().orEmpty()
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val schedules: StateFlow<List<TermExamSchedule>> = _ownerId
        .flatMapLatest { oid ->
            if (oid.isBlank()) flowOf(emptyList()) else repository.observeSchedules(oid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val marks: StateFlow<List<TermExamMarkRecord>> = _ownerId
        .flatMapLatest { oid ->
            if (oid.isBlank()) flowOf(emptyList()) else repository.observeMarks(oid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val mpbsePolicy: StateFlow<MpbseExamPolicyConfig> = _ownerId
        .flatMapLatest { oid ->
            if (oid.isBlank()) flowOf(MpbseExamPolicyConfig()) else repository.observeMpbsePolicy(oid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), MpbseExamPolicyConfig())

    @OptIn(ExperimentalCoroutinesApi::class)
    val studentStreams: StateFlow<List<StudentStreamAssignment>> = _ownerId
        .flatMapLatest { oid ->
            if (oid.isBlank()) flowOf(emptyList()) else repository.observeStudentStreams(oid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val ccleUmangSessions: StateFlow<List<CcleUmangSessionRecord>> = _ownerId
        .flatMapLatest { oid ->
            if (oid.isBlank()) flowOf(emptyList()) else repository.observeCcleUmangSessions(oid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val coScholasticRecords: StateFlow<List<StudentCoScholasticRecord>> = _ownerId
        .flatMapLatest { oid ->
            if (oid.isBlank()) flowOf(emptyList()) else repository.observeCoScholasticRecords(oid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val admitCardPolicy: StateFlow<ExamAdmitCardPolicy> = _ownerId
        .flatMapLatest { oid ->
            if (oid.isBlank()) flowOf(ExamAdmitCardPolicy()) else repository.observeAdmitCardPolicy(oid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), ExamAdmitCardPolicy())

    @OptIn(ExperimentalCoroutinesApi::class)
    val admitCards: StateFlow<List<StudentExamAdmitCardRecord>> = _ownerId
        .flatMapLatest { oid ->
            if (oid.isBlank()) flowOf(emptyList()) else repository.observeAdmitCards(oid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun saveSchedule(
        schedule: TermExamSchedule,
        actorName: String,
        holidayDatesIso: Set<String> = emptySet(),
        students: List<Student> = emptyList(),
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ownerId = _ownerId.value
        if (ownerId.isBlank()) {
            onDone(false, "विद्यालय सत्र लोड हो रहा है।")
            return
        }
        val clash = ExamTimetableAndAdmitCardEngine.detectComprehensiveClash(
            candidate = schedule,
            existingSchedules = schedules.value,
            studentStreams = studentStreams.value,
            students = students,
            holidayDatesIso = holidayDatesIso
        )
        if (clash != null) {
            _statusMessage.value = clash
            onDone(false, clash)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveSchedule(ownerId, schedule, actorName)
                    .onSuccess {
                        val msg = FirestoreCacheConfigurator.writeFeedback(
                            "परीक्षा समय-सारिणी सहेजी गई: ${schedule.classSectionLabel} • ${schedule.subjectName}"
                        )
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "समय-सारिणी सहेजने में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveSchedulesBatch(
        newSchedules: List<TermExamSchedule>,
        actorName: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ownerId = _ownerId.value
        if (ownerId.isBlank()) {
            onDone(false, "विद्यालय सत्र लोड हो रहा है।")
            return
        }
        if (newSchedules.isEmpty()) {
            onDone(false, "सहेजने हेतु कोई परीक्षा तिथि उपलब्ध नहीं है।")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveSchedulesBatch(ownerId, newSchedules, actorName)
                    .onSuccess { count ->
                        val msg = FirestoreCacheConfigurator.writeFeedback(
                            "$count परीक्षा समय-सारिणी प्रविष्टियाँ सफलतापूर्वक सहेजी गईं।"
                        )
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "समय-सारिणी सहेजने में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteSchedule(
        schedule: TermExamSchedule,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteSchedule(schedule.id)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                            "${schedule.classSectionLabel} (${schedule.subjectName}) समय-सारिणी हटाई गई।"
                        )
                        onDone(true)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "हटाने में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveMarksBatch(
        schedule: TermExamSchedule,
        records: List<TermExamMarkRecord>,
        actorName: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ownerId = _ownerId.value
        if (ownerId.isBlank()) {
            onDone(false, "विद्यालय सत्र लोड हो रहा है।")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveMarksBatch(ownerId, schedule, records, actorName)
                    .onSuccess { count ->
                        val msg = FirestoreCacheConfigurator.writeFeedback(
                            "$count विद्यार्थियों के अंक व ग्रेड सफलतापूर्वक सहेजे गए (ऑफ़लाइन सुरक्षित)।"
                        )
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "अंक सहेजने में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun approveTermResults(
        markRecords: List<TermExamMarkRecord>,
        actorName: String,
        publishStatus: String = "APPROVED",
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.approveTermMarksBatch(markRecords, actorName, publishStatus)
                    .onSuccess { count ->
                        val msg = FirestoreCacheConfigurator.writeFeedback(
                            "$count परीक्षा अंक प्रविष्टियाँ अनुमोदित ($publishStatus) की गईं।"
                        )
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "परिणाम अनुमोदन में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveMpbsePolicy(
        policy: MpbseExamPolicyConfig,
        actorName: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ownerId = _ownerId.value
        if (ownerId.isBlank()) {
            onDone(false, "विद्यालय सत्र लोड हो रहा है।")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveMpbsePolicy(ownerId, policy, actorName)
                    .onSuccess {
                        val msg = FirestoreCacheConfigurator.writeFeedback(
                            "MPBSE कक्षा 9–12 नीति, बेस्ट-ऑफ-5 व बोर्ड कोड सहेजे गए।"
                        )
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "नीति सहेजने में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveStudentStream(
        assignment: StudentStreamAssignment,
        actorName: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ownerId = _ownerId.value
        if (ownerId.isBlank()) {
            onDone(false, "विद्यालय सत्र लोड हो रहा है।")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveStudentStreamAssignment(ownerId, assignment, actorName)
                    .onSuccess {
                        val msg = FirestoreCacheConfigurator.writeFeedback(
                            "${assignment.studentName} का संकाय (${assignment.streamEnum.hindiLabel}) सहेजा गया।"
                        )
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "संकाय सहेजने में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun bulkAssignStream(
        students: List<Student>,
        stream: MpbseStreamGroup,
        mainSubjects: List<String>,
        additionalSubject: String,
        medium: String,
        actorName: String,
        mathLevel: String = Class10MathLevel.STANDARD.code,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ownerId = _ownerId.value
        if (ownerId.isBlank()) {
            onDone(false, "विद्यालय सत्र लोड हो रहा है।")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.bulkAssignStreamToStudents(ownerId, students, stream, mainSubjects, additionalSubject, medium, actorName, mathLevel)
                    .onSuccess { count ->
                        val msg = FirestoreCacheConfigurator.writeFeedback(
                            "$count विद्यार्थियों को ${stream.hindiLabel} आवंटित किया गया।"
                        )
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "सामूहिक संकाय आवंटन में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveCcleUmangSession(
        session: CcleUmangSessionRecord,
        actorName: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ownerId = _ownerId.value
        if (ownerId.isBlank()) {
            onDone(false, "विद्यालय सत्र लोड हो रहा है।")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveCcleUmangSession(ownerId, session, actorName)
                    .onSuccess {
                        val msg = FirestoreCacheConfigurator.writeFeedback(
                            "${session.programType} गतिविधि सत्र सहेजा गया: ${session.activityTitle}"
                        )
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "गतिविधि सहेजने में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteCcleUmangSession(session: CcleUmangSessionRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.deleteCcleUmangSession(session.id)
                    .onSuccess {
                        _statusMessage.value = FirestoreCacheConfigurator.writeFeedback("सत्र हटाया गया।")
                    }
                    .onFailure { err ->
                        _statusMessage.value = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "हटाने में त्रुटि हुई।", isWriteOperation = true
                        )
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveCoScholasticRecord(
        record: StudentCoScholasticRecord,
        actorName: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ownerId = _ownerId.value
        if (ownerId.isBlank()) {
            onDone(false, "विद्यालय सत्र लोड हो रहा है।")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveStudentCoScholasticRecord(ownerId, record, actorName)
                    .onSuccess {
                        val msg = FirestoreCacheConfigurator.writeFeedback(
                            "${record.studentName} के CCLE / UMANG व सह-शैक्षिक ग्रेड सहेजे गए।"
                        )
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "सह-शैक्षिक रिकॉर्ड सहेजने में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveAdmitCardPolicy(
        policy: ExamAdmitCardPolicy,
        actorName: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ownerId = _ownerId.value
        if (ownerId.isBlank()) {
            onDone(false, "विद्यालय सत्र लोड हो रहा है।")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveAdmitCardPolicy(ownerId, policy, actorName)
                    .onSuccess {
                        val msg = FirestoreCacheConfigurator.writeFeedback("प्रवेश पत्र निर्देश एवं नियम सहेजे गए।")
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "प्रवेश पत्र नीति सहेजने में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveAdmitCardsBatch(
        records: List<StudentExamAdmitCardRecord>,
        actorName: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ownerId = _ownerId.value
        if (ownerId.isBlank()) {
            onDone(false, "विद्यालय सत्र लोड हो रहा है।")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.saveAdmitCardsBatch(ownerId, records, actorName)
                    .onSuccess { count ->
                        val msg = FirestoreCacheConfigurator.writeFeedback(
                            "$count विद्यार्थियों के रोल नंबर, परीक्षा कक्ष एवं प्रवेश पत्र आवंटन सहेजे गए।"
                        )
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "प्रवेश पत्र आवंटन सहेजने में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateAdmitCardEligibility(
        record: StudentExamAdmitCardRecord,
        newStatus: AdmitCardEligibilityStatus,
        reason: String,
        actorName: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val ownerId = _ownerId.value
        if (ownerId.isBlank()) {
            onDone(false, "विद्यालय सत्र लोड हो रहा है।")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.updateAdmitCardEligibility(ownerId, record, newStatus, reason, actorName)
                    .onSuccess {
                        val msg = FirestoreCacheConfigurator.writeFeedback(
                            "${record.studentName}: ${newStatus.hindiLabel} अपडेट किया गया।"
                        )
                        _statusMessage.value = msg
                        onDone(true, msg)
                    }
                    .onFailure { err ->
                        val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                            err, "पात्रता स्थिति अपडेट करने में त्रुटि हुई।", isWriteOperation = true
                        ) ?: FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST
                        _statusMessage.value = msg
                        onDone(msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, msg)
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
