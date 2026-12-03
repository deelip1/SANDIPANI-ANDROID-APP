package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AttendanceDelegation
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import com.example.data.repository.AcademicManagementRepository
import com.example.util.ClassAccessAndTimetableHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel managing Principal/Admin academic controls:
 * 1) Class Teacher Assignments (strict class-scoped teacher access)
 * 2) Temporary Substitute Attendance Delegations (when Class Teacher is absent)
 * 3) Teacher–Subject–Class Mappings
 * 4) Weekly School Timetable with teacher conflict prevention
 */
class AcademicManagementViewModel(
    private val repository: AcademicManagementRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _workspaceOwnerId = MutableStateFlow(currentUserId)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun bindWorkspaceOwner(ownerId: String) {
        val clean = ownerId.trim()
        if (clean.isNotBlank() && _workspaceOwnerId.value != clean) {
            _workspaceOwnerId.value = clean
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val classTeacherAssignments: StateFlow<List<ClassTeacherAssignment>> =
        _workspaceOwnerId
            .flatMapLatest { ownerId ->
                repository.observeClassTeacherAssignments(currentUserId, ownerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val attendanceDelegations: StateFlow<List<AttendanceDelegation>> =
        _workspaceOwnerId
            .flatMapLatest { ownerId ->
                repository.observeAttendanceDelegations(currentUserId, ownerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val teacherSubjectMappings: StateFlow<List<TeacherSubjectMapping>> =
        _workspaceOwnerId
            .flatMapLatest { ownerId ->
                repository.observeTeacherSubjectMappings(currentUserId, ownerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val timetableEntries: StateFlow<List<TimetableEntry>> =
        _workspaceOwnerId
            .flatMapLatest { ownerId ->
                repository.observeTimetableEntries(currentUserId, ownerId)
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun assignClassTeacher(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        className: String,
        section: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        teacherEmail: String,
        teacherMobile: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन कक्षा शिक्षक आवंटित कर सकते हैं।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveClassTeacherAssignment(
                ownerId = ownerId,
                authorizedUids = authorizedUids,
                className = className,
                section = section,
                teacherUserId = teacherUserId,
                teacherAuthUid = teacherAuthUid,
                teacherName = teacherName,
                teacherEmail = teacherEmail,
                teacherMobile = teacherMobile
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "कक्षा $className-$section के कक्षा शिक्षक '$teacherName ($teacherUserId)' नियुक्त किए गए।"
                onComplete(true)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "कक्षा शिक्षक आवंटन विफल।"
                onComplete(false)
            }
        }
    }

    fun removeClassTeacherAssignment(
        isPrincipalOrAdmin: Boolean,
        assignment: ClassTeacherAssignment
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन कक्षा शिक्षक आवंटन हटा सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteClassTeacherAssignment(assignment.id)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "कक्षा ${assignment.classSectionKey} से कक्षा शिक्षक आवंटन हटाया गया।"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "आवंटन हटाने में त्रुटि।"
            }
        }
    }

    fun grantSubstituteDelegation(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        className: String,
        section: String,
        dateIso: String,
        endDateIso: String,
        absentTeacherUserId: String,
        absentTeacherName: String,
        substituteTeacherUserId: String,
        substituteTeacherAuthUid: String,
        substituteTeacherName: String,
        substituteTeacherEmail: String,
        reason: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन वैकल्पिक उपस्थिति अनुमति दे सकते हैं।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveAttendanceDelegation(
                ownerId = ownerId,
                authorizedUids = authorizedUids,
                className = className,
                section = section,
                dateIso = dateIso,
                endDateIso = endDateIso,
                absentTeacherUserId = absentTeacherUserId,
                absentTeacherName = absentTeacherName,
                substituteTeacherUserId = substituteTeacherUserId,
                substituteTeacherAuthUid = substituteTeacherAuthUid,
                substituteTeacherName = substituteTeacherName,
                substituteTeacherEmail = substituteTeacherEmail,
                reason = reason
            )
            _isBusy.value = false
            res.onSuccess {
                val rangeText = if (endDateIso.isBlank() || endDateIso == dateIso) dateIso else "$dateIso से $endDateIso"
                _statusMessage.value = "कक्षा $className-$section ($rangeText) की वैकल्पिक उपस्थिति अनुमति '$substituteTeacherName' को दी गई।"
                onComplete(true)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "वैकल्पिक अनुमति सेव नहीं हो सकी।"
                onComplete(false)
            }
        }
    }

    fun toggleDelegationActive(
        isPrincipalOrAdmin: Boolean,
        delegation: AttendanceDelegation,
        active: Boolean
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन अनुमति स्थिति बदल सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.setDelegationActive(delegation.id, active)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = if (active) {
                    "वैकल्पिक अनुमति पुनः सक्रिय की गई।"
                } else {
                    "कक्षा ${delegation.classSectionKey} की वैकल्पिक अनुमति निरस्त (Revoke) की गई।"
                }
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "अनुमति अपडेट विफल।"
            }
        }
    }

    fun deleteDelegation(
        isPrincipalOrAdmin: Boolean,
        delegation: AttendanceDelegation
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन रिकॉर्ड हटा सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteAttendanceDelegation(delegation.id)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "वैकल्पिक उपस्थिति रिकॉर्ड हटाया गया।"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "हटाने में त्रुटि।"
            }
        }
    }

    fun saveTeacherSubjectMapping(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        teacherEmail: String,
        subjectName: String,
        className: String,
        section: String,
        periodsPerWeek: Int,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन शिक्षक–विषय मैपिंग कर सकते हैं।"
            onComplete(false)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveTeacherSubjectMapping(
                ownerId = ownerId,
                authorizedUids = authorizedUids,
                teacherUserId = teacherUserId,
                teacherAuthUid = teacherAuthUid,
                teacherName = teacherName,
                teacherEmail = teacherEmail,
                subjectName = subjectName,
                className = className,
                section = section,
                periodsPerWeek = periodsPerWeek
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "$teacherName → $subjectName (कक्षा $className-$section) मैपिंग सेव की गई।"
                onComplete(true)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "मैपिंग सेव विफल।"
                onComplete(false)
            }
        }
    }

    fun deleteTeacherSubjectMapping(
        isPrincipalOrAdmin: Boolean,
        mapping: TeacherSubjectMapping
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन मैपिंग हटा सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteTeacherSubjectMapping(mapping.id)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "'${mapping.subjectName}' (${mapping.classSectionKey}) मैपिंग हटाई गई।"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "मैपिंग हटाने में त्रुटि।"
            }
        }
    }

    fun saveTeacherClassSubjectAssignmentsBatch(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        actorRole: com.example.data.model.StaffRole,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        teacherEmail: String,
        teacherMobile: String,
        staffRecordId: String,
        classTeacherPairs: List<Pair<String, String>>,
        subjectPairs: List<Pair<String, String>>,
        subjects: List<String>,
        periodsPerWeek: Int = 6,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        if (!isPrincipalOrAdmin) {
            val msg = "केवल प्राचार्य / एडमिन शिक्षक–कक्षा–विषय आवंटन सेव कर सकते हैं।"
            _statusMessage.value = msg
            onComplete(false, msg)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveTeacherClassSubjectAssignmentsBatch(
                ownerId = ownerId,
                authorizedUids = authorizedUids,
                actorRole = actorRole,
                teacherUserId = teacherUserId,
                teacherAuthUid = teacherAuthUid,
                teacherName = teacherName,
                teacherEmail = teacherEmail,
                teacherMobile = teacherMobile,
                staffRecordId = staffRecordId,
                classTeacherPairs = classTeacherPairs,
                subjectPairs = subjectPairs,
                subjects = subjects,
                periodsPerWeek = periodsPerWeek,
                existingClassTeacherAssignments = classTeacherAssignments.value
            )
            _isBusy.value = false
            res.onSuccess { (ctSaved, subSaved) ->
                val parts = buildList {
                    if (ctSaved > 0) add("$ctSaved कक्षा शिक्षक")
                    if (subSaved > 0) add("$subSaved विषय-कक्षा मैपिंग")
                }.joinToString(" व ")
                val msg = "$teacherName के लिए $parts सफलतापूर्वक सेव किया गया। (Assignments saved successfully.)"
                _statusMessage.value = msg
                onComplete(true, msg)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "शिक्षक आवंटन सेव करने में त्रुटि।"
                _statusMessage.value = msg
                onComplete(false, msg)
            }
        }
    }

    fun saveTimetableSlot(
        ownerId: String,
        authorizedUids: List<String>,
        isPrincipalOrAdmin: Boolean,
        className: String,
        section: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        startTime: String,
        endTime: String,
        subjectName: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        roomNo: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन समय सारिणी संपादित कर सकते हैं।"
            onComplete(false)
            return
        }
        // Prevent scheduling the same teacher in two classes during the same day & period
        val conflict = ClassAccessAndTimetableHelper.findTeacherTimetableConflict(
            entries = timetableEntries.value,
            dayOfWeek = dayOfWeek,
            periodNumber = periodNumber,
            teacherUserId = teacherUserId,
            teacherAuthUid = teacherAuthUid,
            targetClassName = className,
            targetSection = section
        )
        if (conflict != null) {
            _statusMessage.value = "समय टकराव (Conflict): $teacherName पहले से ${dayOfWeek.hindiLabel} पीरियड $periodNumber में कक्षा ${conflict.classSectionKey} (${conflict.subjectName}) पढ़ा रहे हैं।"
            onComplete(false)
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveTimetableEntry(
                ownerId = ownerId,
                authorizedUids = authorizedUids,
                className = className,
                section = section,
                dayOfWeek = dayOfWeek,
                periodNumber = periodNumber,
                startTime = startTime,
                endTime = endTime,
                subjectName = subjectName,
                teacherUserId = teacherUserId,
                teacherAuthUid = teacherAuthUid,
                teacherName = teacherName,
                roomNo = roomNo
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "${dayOfWeek.hindiLabel} पीरियड $periodNumber (कक्षा $className-$section): $subjectName — $teacherName सेव किया गया।"
                onComplete(true)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "समय सारिणी स्लॉट सेव विफल।"
                onComplete(false)
            }
        }
    }

    fun deleteTimetableSlot(
        isPrincipalOrAdmin: Boolean,
        entry: TimetableEntry
    ) {
        if (!isPrincipalOrAdmin) {
            _statusMessage.value = "केवल प्राचार्य / एडमिन समय सारिणी स्लॉट हटा सकते हैं।"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteTimetableEntry(entry.id)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "${entry.dayEnum.hindiLabel} पीरियड ${entry.periodNumber} स्लॉट खाली किया गया।"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "स्लॉट हटाने में त्रुटि।"
            }
        }
    }
}
