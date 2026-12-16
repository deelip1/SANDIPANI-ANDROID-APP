package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusCrossRouteRequest
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.CollectorRelationship
import com.example.data.model.EarlyDepartureReason
import com.example.data.model.PublishedStudentResult
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentBusAttendanceRecord
import com.example.data.model.StudentDailyAttendanceRecord
import com.example.data.model.StudentEarlyDepartureRecord
import com.example.data.model.StudentFamilyNotification
import com.example.data.model.StudentLeaveApplication
import com.example.data.repository.EarlyDepartureRepository
import com.example.data.repository.FamilyPrivacyWorkflowRepository
import com.example.util.ClassSectionKey
import com.example.util.IstDateTimeHelper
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

data class FamilyWorkflowBinding(
    val ownerId: String = "",
    val currentUid: String = "",
    val role: StaffRole = StaffRole.TEACHER,
    val linkedStudentIds: List<String> = emptyList(),
    val teacherClassSections: List<ClassSectionKey> = emptyList(),
    val wingClassSections: List<ClassSectionKey> = emptyList(),
    val wingHasSchoolWideReports: Boolean = false,
    val assignedBusRouteIds: List<String> = emptyList(),
    val selectedDateIso: String = IstDateTimeHelper.todayIsoIst()
)

@OptIn(ExperimentalCoroutinesApi::class)
class FamilyWorkflowViewModel(
    application: Application,
    private val repository: FamilyPrivacyWorkflowRepository,
    private val earlyDepartureRepository: EarlyDepartureRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application,
        FamilyPrivacyWorkflowRepository(application),
        EarlyDepartureRepository(application)
    )

    private val _binding = MutableStateFlow(FamilyWorkflowBinding())
    val binding: StateFlow<FamilyWorkflowBinding> = _binding.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun updateBinding(newBinding: FamilyWorkflowBinding) {
        if (_binding.value != newBinding) {
            _binding.value = newBinding
        }
    }

    fun clearFeedback() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    val studentDailyAttendance: StateFlow<List<StudentDailyAttendanceRecord>> = _binding
        .flatMapLatest { b ->
            if (b.ownerId.isBlank() || b.linkedStudentIds.isEmpty()) flowOf(emptyList())
            else repository.observeStudentDailyAttendance(b.ownerId, b.linkedStudentIds)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studentBusAttendance: StateFlow<List<StudentBusAttendanceRecord>> = _binding
        .flatMapLatest { b ->
            if (b.ownerId.isBlank() || b.linkedStudentIds.isEmpty()) flowOf(emptyList())
            else repository.observeStudentBusAttendance(b.ownerId, b.linkedStudentIds)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Used by Bus Crew & Principal/Admin to check whether any student has already been marked
     * on another bus/route for [FamilyWorkflowBinding.selectedDateIso] (preventing duplicates).
     */
    val busAttendanceForSelectedDate: StateFlow<List<StudentBusAttendanceRecord>> = _binding
        .flatMapLatest { b ->
            if (b.ownerId.isBlank() || b.role.isStudentOrParent) flowOf(emptyList())
            else repository.observeBusAttendanceForDate(b.ownerId, b.selectedDateIso)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val publishedResults: StateFlow<List<PublishedStudentResult>> = _binding
        .flatMapLatest { b ->
            if (b.ownerId.isBlank() || b.linkedStudentIds.isEmpty()) flowOf(emptyList())
            else repository.observePublishedResultsForLinkedStudents(b.ownerId, b.linkedStudentIds)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val familyNotifications: StateFlow<List<StudentFamilyNotification>> = _binding
        .flatMapLatest { b ->
            if (b.ownerId.isBlank() || b.linkedStudentIds.isEmpty()) flowOf(emptyList())
            else repository.observeFamilyNotifications(b.ownerId, b.linkedStudentIds)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadFamilyNotificationCount: StateFlow<Int> = combine(familyNotifications, _binding) { list, b ->
        if (b.currentUid.isBlank()) 0 else list.count { !it.isReadBy(b.currentUid) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val leaveApplications: StateFlow<List<StudentLeaveApplication>> = _binding
        .flatMapLatest { b ->
            if (b.ownerId.isBlank()) flowOf(emptyList())
            else repository.observeLeaveApplications(
                ownerId = b.ownerId,
                role = b.role,
                linkedStudentIds = b.linkedStudentIds,
                teacherClassSections = b.teacherClassSections
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val crossRouteRequests: StateFlow<List<BusCrossRouteRequest>> = _binding
        .flatMapLatest { b ->
            if (b.ownerId.isBlank()) flowOf(emptyList())
            else repository.observeCrossRouteRequests(
                ownerId = b.ownerId,
                role = b.role,
                currentUid = b.currentUid,
                assignedRouteIds = b.assignedBusRouteIds,
                linkedStudentIds = b.linkedStudentIds
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val earlyDepartures: StateFlow<List<StudentEarlyDepartureRecord>> = _binding
        .flatMapLatest { b ->
            if (b.ownerId.isBlank()) flowOf(emptyList())
            else earlyDepartureRepository.observeEarlyDepartures(
                ownerId = b.ownerId,
                role = b.role,
                linkedStudentIds = b.linkedStudentIds,
                teacherClassSections = b.teacherClassSections,
                wingClassSections = b.wingClassSections,
                wingHasSchoolWideReports = b.wingHasSchoolWideReports
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markFamilyNotificationRead(notificationId)
        }
    }

    fun submitLeaveApplication(
        student: Student,
        applicantName: String,
        startDateIso: String,
        endDateIso: String,
        reason: String,
        holidayDatesIso: Collection<String>,
        assignedClassTeacherUid: String = "",
        assignedClassTeacherName: String = "",
        attachmentName: String = "",
        attachmentMimeType: String = "",
        attachmentBase64: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val b = _binding.value
        if (b.ownerId.isBlank()) {
            _errorMessage.value = "विद्यालय डेटाबेस अभी जुड़ा नहीं है।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.submitLeaveApplication(
                    ownerId = b.ownerId,
                    student = student,
                    applicantRole = b.role,
                    applicantName = applicantName,
                    startDateIso = startDateIso,
                    endDateIso = endDateIso,
                    reason = reason,
                    holidayDatesIso = holidayDatesIso,
                    assignedClassTeacherUid = assignedClassTeacherUid,
                    assignedClassTeacherName = assignedClassTeacherName,
                    attachmentName = attachmentName,
                    attachmentMimeType = attachmentMimeType,
                    attachmentBase64 = attachmentBase64,
                    verifiedLinkedStudentIds = b.linkedStudentIds
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${student.name} का अवकाश आवेदन सफलतापूर्वक सबमिट किया गया।"
                    )
                    onSuccess()
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अवकाश आवेदन सबमिट करने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "अवकाश आवेदन सबमिट करने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                        onSuccess()
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun approveLeaveApplication(
        leave: StudentLeaveApplication,
        reviewerName: String,
        remarks: String,
        holidayDatesIso: Collection<String>
    ) {
        val b = _binding.value
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.approveLeaveApplication(
                    leave = leave,
                    reviewerName = reviewerName,
                    reviewerRole = b.role,
                    remarks = remarks,
                    holidayDatesIso = holidayDatesIso
                ).onSuccess { summary ->
                    val onlineMsg = buildString {
                        append("${leave.studentName} का अवकाश स्वीकृत। ")
                        append("${summary.markedDates.size} कार्यदिवस 'स्वीकृत अवकाश (Approved Leave)' दर्ज हुए।")
                        if (summary.conflictDates.isNotEmpty()) {
                            append(" ⚠ ${summary.conflictDates.size} तिथि पर पूर्व उपस्थिति संघर्ष समीक्षा हेतु चिह्नित है।")
                        }
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अवकाश स्वीकृत करने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "अवकाश स्वीकृत करने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun rejectLeaveApplication(
        leave: StudentLeaveApplication,
        reviewerName: String,
        remarks: String
    ) {
        val b = _binding.value
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.rejectLeaveApplication(
                    leave = leave,
                    reviewerName = reviewerName,
                    reviewerRole = b.role,
                    remarks = remarks
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${leave.studentName} का अवकाश आवेदन अस्वीकृत किया गया।"
                    )
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अवकाश अस्वीकृत करने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "अवकाश अस्वीकृत करने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun resolveLeaveConflictDate(
        leave: StudentLeaveApplication,
        dateIso: String,
        replaceWithApprovedLeave: Boolean,
        reason: String,
        actorName: String
    ) {
        val b = _binding.value
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.resolveLeaveConflictDate(
                    leave = leave,
                    dateIso = dateIso,
                    replaceWithApprovedLeave = replaceWithApprovedLeave,
                    reason = reason,
                    actorName = actorName,
                    actorRole = b.role
                ).onSuccess {
                    val onlineMsg = if (replaceWithApprovedLeave) {
                        "$dateIso की उपस्थिति 'स्वीकृत अवकाश' में अपडेट की गई (ऑडिट लॉग सहित)।"
                    } else {
                        "$dateIso की पूर्व उपस्थिति सुरक्षित रखी गई।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "संघर्ष समाधान में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "संघर्ष समाधान में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun cancelApprovedLeave(
        leave: StudentLeaveApplication,
        reason: String,
        actorName: String
    ) {
        val b = _binding.value
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.cancelApprovedLeave(
                    leave = leave,
                    reason = reason,
                    actorName = actorName,
                    actorRole = b.role
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${leave.studentName} का स्वीकृत अवकाश रद्द किया गया और जुड़ी अवकाश उपस्थिति हटाई गई।"
                    )
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अवकाश रद्द करने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "अवकाश रद्द करने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun submitCrossRouteRequest(
        student: Student,
        requestedRoute: BusRoute,
        tripType: BusTripType,
        dateIso: String,
        reason: String,
        requesterName: String,
        onSuccess: () -> Unit = {}
    ) {
        val b = _binding.value
        if (b.ownerId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.submitCrossRouteRequest(
                    ownerId = b.ownerId,
                    student = student,
                    requestedRoute = requestedRoute,
                    tripType = tripType,
                    dateIso = dateIso,
                    reason = reason,
                    requesterName = requesterName,
                    requesterRole = b.role
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${student.name} हेतु अन्य रूट विशेष बस अनुरोध प्राचार्य अनुमोदन हेतु भेजा गया। अनुमोदन से पहले उपस्थिति दर्ज नहीं होगी।"
                    )
                    onSuccess()
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "विशेष अनुरोध सबमिट करने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "विशेष अनुरोध सबमिट करने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                        onSuccess()
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun reviewCrossRouteRequest(
        request: BusCrossRouteRequest,
        approve: Boolean,
        remarks: String,
        reviewerName: String
    ) {
        val b = _binding.value
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.reviewCrossRouteRequest(
                    request = request,
                    approve = approve,
                    remarks = remarks,
                    reviewerName = reviewerName,
                    reviewerRole = b.role
                ).onSuccess {
                    val onlineMsg = if (approve) {
                        "${request.studentName} हेतु एकल-यात्रा विशेष बस अनुमति स्वीकृत की गई।"
                    } else {
                        "${request.studentName} का विशेष बस अनुरोध अस्वीकृत किया गया।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अनुरोध निर्णय सहेजने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "अनुरोध निर्णय सहेजने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun markApprovedCrossRouteAttendance(
        request: BusCrossRouteRequest,
        boardingStatus: BusBoardingStatus,
        markerName: String
    ) {
        val b = _binding.value
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.markApprovedCrossRouteAttendance(
                    request = request,
                    boardingStatus = boardingStatus,
                    markerName = markerName,
                    markerRole = b.role
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${request.studentName} की विशेष बस उपस्थिति दर्ज की गई और एकल-यात्रा अनुमति स्वतः समाप्त हो गई।"
                    )
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "विशेष बस उपस्थिति दर्ज करने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "विशेष बस उपस्थिति दर्ज करने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateVerifiedParentStudentLinks(
        targetUid: String,
        targetName: String,
        targetEmail: String,
        targetRole: StaffRole,
        linkedStudentIds: List<String>,
        previousLinkedStudentIds: List<String>,
        actorName: String
    ) {
        val b = _binding.value
        if (b.ownerId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                repository.updateVerifiedParentStudentLinks(
                    ownerId = b.ownerId,
                    targetUid = targetUid,
                    targetName = targetName,
                    targetEmail = targetEmail,
                    targetRole = targetRole,
                    linkedStudentIds = linkedStudentIds,
                    previousLinkedStudentIds = previousLinkedStudentIds,
                    actorName = actorName,
                    actorRole = b.role
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${targetName.ifBlank { targetEmail }} के सत्यापित विद्यार्थी लिंक सफलतापूर्वक अपडेट हुए (${linkedStudentIds.size})।"
                    )
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "लिंक अपडेट करने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "लिंक अपडेट करने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun recordEarlyDeparture(
        student: Student,
        dateIso: String,
        attendanceRecordId: String,
        currentAttendanceStatus: AttendanceStatus?,
        originalAttendanceTimeLabel: String,
        departureTimeMillis: Long,
        departureTimeLabel: String,
        reason: EarlyDepartureReason,
        reasonDetail: String,
        parentGuardianName: String,
        collectorRelation: CollectorRelationship,
        collectorName: String,
        collectorMobile: String,
        remarks: String,
        teacherConfirmedHandover: Boolean,
        actorName: String,
        onSaved: (StudentEarlyDepartureRecord) -> Unit = {}
    ) {
        val b = _binding.value
        if (b.ownerId.isBlank()) {
            _errorMessage.value = "विद्यालय डेटाबेस अभी जुड़ा नहीं है।"
            return
        }
        val existingToday = earlyDepartures.value.filter {
            it.studentId == student.id && it.dateIso == dateIso
        }
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                earlyDepartureRepository.recordEarlyDeparture(
                    ownerId = b.ownerId,
                    student = student,
                    dateIso = dateIso,
                    attendanceRecordId = attendanceRecordId,
                    currentAttendanceStatus = currentAttendanceStatus,
                    originalAttendanceTimeLabel = originalAttendanceTimeLabel,
                    existingForStudentOnDate = existingToday,
                    departureTimeMillis = departureTimeMillis,
                    departureTimeLabel = departureTimeLabel,
                    reason = reason,
                    reasonDetail = reasonDetail,
                    parentGuardianName = parentGuardianName,
                    collectorRelation = collectorRelation,
                    collectorName = collectorName,
                    collectorMobile = collectorMobile,
                    remarks = remarks,
                    teacherConfirmedHandover = teacherConfirmedHandover,
                    actorName = actorName,
                    actorRole = b.role
                ).onSuccess { saved ->
                    val onlineMsg = if (saved.isPendingApproval) {
                        "${student.name} का अर्ली डिपार्चर अनुरोध प्राचार्य अनुमोदन हेतु भेजा गया। अनुमोदन के बिना हस्तगत पूर्ण न करें।"
                    } else {
                        "${student.name} का अभिभावक के साथ प्रस्थान (${saved.departureTimeLabel}) दर्ज किया गया। दैनिक उपस्थिति 'उपस्थित (Present)' सुरक्षित है।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                    onSaved(saved)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अर्ली डिपार्चर दर्ज करने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "अर्ली डिपार्चर दर्ज करने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun recordStudentReturn(
        record: StudentEarlyDepartureRecord,
        student: Student?,
        returnDateIso: String,
        returnTimeMillis: Long,
        returnTimeLabel: String,
        returnedByPersonName: String,
        returnedByRelation: String,
        returnRemarks: String,
        actorName: String,
        onSaved: () -> Unit = {}
    ) {
        val b = _binding.value
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                earlyDepartureRepository.recordStudentReturn(
                    record = record,
                    student = student,
                    returnDateIso = returnDateIso,
                    returnTimeMillis = returnTimeMillis,
                    returnTimeLabel = returnTimeLabel,
                    returnedByPersonName = returnedByPersonName,
                    returnedByRelation = returnedByRelation,
                    returnRemarks = returnRemarks,
                    actorName = actorName,
                    actorRole = b.role
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${record.studentName} की विद्यालय वापसी सफलतापूर्वक दर्ज की गई।"
                    )
                    onSaved()
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "वापसी दर्ज करने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "वापसी दर्ज करने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                        onSaved()
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun reviewExceptionalHandover(
        record: StudentEarlyDepartureRecord,
        student: Student?,
        approve: Boolean,
        approvalRemarks: String,
        actorName: String
    ) {
        val b = _binding.value
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                earlyDepartureRepository.reviewExceptionalHandover(
                    record = record,
                    student = student,
                    approve = approve,
                    approvalRemarks = approvalRemarks,
                    actorName = actorName,
                    actorRole = b.role
                ).onSuccess {
                    val onlineMsg = if (approve) {
                        "${record.studentName} हेतु विशेष हस्तगत अनुमति स्वीकृत की गई।"
                    } else {
                        "${record.studentName} का विशेष हस्तगत अनुरोध अस्वीकृत किया गया।"
                    }
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(onlineMsg)
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "अनुमोदन सहेजने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "अनुमोदन सहेजने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun adminCorrectEarlyDeparture(
        record: StudentEarlyDepartureRecord,
        newDepartureTimeLabel: String,
        newReason: EarlyDepartureReason,
        newReasonDetail: String,
        newCollectorName: String,
        newCollectorMobile: String,
        newRemarks: String,
        correctionReason: String,
        actorName: String,
        onSaved: () -> Unit = {}
    ) {
        val b = _binding.value
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            try {
                earlyDepartureRepository.adminCorrectEarlyDeparture(
                    record = record,
                    newDepartureTimeLabel = newDepartureTimeLabel,
                    newReason = newReason,
                    newReasonDetail = newReasonDetail,
                    newCollectorName = newCollectorName,
                    newCollectorMobile = newCollectorMobile,
                    newRemarks = newRemarks,
                    correctionReason = correctionReason,
                    actorName = actorName,
                    actorRole = b.role
                ).onSuccess {
                    _statusMessage.value = FirestoreCacheConfigurator.writeFeedback(
                        "${record.studentName} का अर्ली डिपार्चर रिकॉर्ड ऑडिट लॉग सहित संशोधित किया गया।"
                    )
                    onSaved()
                }.onFailure { err ->
                    val msg = FirestoreCacheConfigurator.formatOfflineSafeError(
                        err,
                        "संशोधन सहेजने में त्रुटि।",
                        isWriteOperation = true
                    ) ?: "संशोधन सहेजने में त्रुटि।"
                    if (msg == FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST) {
                        _statusMessage.value = msg
                        onSaved()
                    } else {
                        _errorMessage.value = msg
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
