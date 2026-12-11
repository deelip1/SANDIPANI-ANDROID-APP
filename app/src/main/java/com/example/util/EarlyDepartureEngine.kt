package com.example.util

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.CollectorRelationship
import com.example.data.model.EarlyDepartureDashboardSummary
import com.example.data.model.EarlyDepartureReason
import com.example.data.model.EarlyDepartureReportType
import com.example.data.model.EarlyDepartureStatus
import com.example.data.model.HandoverVerificationStatus
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.StudentEarlyDepartureRecord
import java.util.Locale

data class HandoverVerificationOutcome(
    val verifiedOnAuthorizedList: Boolean,
    val requiresPrincipalApproval: Boolean,
    val verificationStatus: HandoverVerificationStatus,
    val initialStatus: EarlyDepartureStatus,
    val verificationNote: String
)

data class EarlyDepartureValidationResult(
    val isValid: Boolean,
    val errorMessage: String = "",
    val verification: HandoverVerificationOutcome? = null
)

data class EarlyDepartureReturnValidationResult(
    val isValid: Boolean,
    val errorMessage: String = ""
)

/**
 * Pure Kotlin domain engine for Student Early Departure & Return Tracking.
 *
 * Enforces:
 * 1. Student safety verification (verified Father/Mother/Authorized Pickup Guardian list vs
 *    mandatory Principal approval for unlisted or `OTHER_AUTHORIZED` persons).
 * 2. Mandatory teacher confirmation of child handover (`teacherConfirmedHandover == true`).
 * 3. Present-only eligibility — early departure is ONLY allowed for students marked `PRESENT`,
 *    and NEVER changes daily `PRESENT` attendance to `ABSENT`, `LEAVE`, or `SICK`.
 * 4. Duplicate active departure prevention while supporting multiple valid depart -> return
 *    cycles on the same day.
 * 5. Dashboard summary calculation and filtering for all 7 Early Departure reports.
 */
object EarlyDepartureEngine {

    /**
     * Evaluates whether the collecting person is verified on the student's official Parent /
     * Authorized Pickup Guardian list.
     *
     * CRITICAL SAFETY RULE:
     * Never assume simple name selection equals verified identity!
     * - If relation is `OTHER_AUTHORIZED`, Principal approval is ALWAYS required.
     * - If relation is `FATHER`, collector name must match student's recorded `fatherName`
     *   (case-insensitive normalized) and student must have a recorded father name.
     * - If relation is `MOTHER`, collector name must match student's recorded `motherName`.
     * - If relation is `AUTHORIZED_GUARDIAN`, collector name must match an entry in
     *   `student.authorizedPickupGuardians`.
     * - Any unlisted person automatically triggers `requiresPrincipalApproval = true` and
     *   `status = PENDING_APPROVAL` (unless recorded directly by an authorized Principal/Admin).
     */
    fun evaluateHandoverVerification(
        student: Student,
        relation: CollectorRelationship,
        collectorName: String,
        collectorMobile: String,
        isExecutiveAdminOverride: Boolean = false
    ): HandoverVerificationOutcome {
        val normCollector = normalizeName(collectorName)
        val normFather = normalizeName(student.fatherName)
        val normMother = normalizeName(student.motherName)
        val normGuardians = student.authorizedPickupGuardians
            .map { normalizeName(it) }
            .filter { it.isNotBlank() }

        val mobileDigits = collectorMobile.filter { it.isDigit() }
        val knownMobiles = listOf(student.mobileNumber, student.alternateMobile)
            .map { it.filter { ch -> ch.isDigit() } }
            .filter { it.length >= 10 }
        val mobileMatches = mobileDigits.length >= 10 && knownMobiles.any {
            it.takeLast(10) == mobileDigits.takeLast(10)
        }

        val verifiedOnList = when (relation) {
            CollectorRelationship.FATHER ->
                normFather.isNotBlank() && normCollector.isNotBlank() &&
                    (normCollector == normFather || normFather.contains(normCollector) && normCollector.length >= 4)
            CollectorRelationship.MOTHER ->
                normMother.isNotBlank() && normCollector.isNotBlank() &&
                    (normCollector == normMother || normMother.contains(normCollector) && normCollector.length >= 4)
            CollectorRelationship.AUTHORIZED_GUARDIAN ->
                normCollector.isNotBlank() && normGuardians.any { it == normCollector }
            CollectorRelationship.OTHER_AUTHORIZED -> false
        }

        if (verifiedOnList) {
            val mobileTag = if (mobileMatches) " + verified registered mobile" else " (verify photo ID at gate)"
            return HandoverVerificationOutcome(
                verifiedOnAuthorizedList = true,
                requiresPrincipalApproval = false,
                verificationStatus = HandoverVerificationStatus.VERIFIED_PARENT_LIST,
                initialStatus = EarlyDepartureStatus.LEFT_SCHOOL,
                verificationNote = "Matched verified ${relation.englishLabel} record$mobileTag"
            )
        }

        if (isExecutiveAdminOverride) {
            return HandoverVerificationOutcome(
                verifiedOnAuthorizedList = false,
                requiresPrincipalApproval = false,
                verificationStatus = HandoverVerificationStatus.PRINCIPAL_APPROVED,
                initialStatus = EarlyDepartureStatus.LEFT_SCHOOL,
                verificationNote = "Directly authorized by Principal/Admin for unlisted collector ($collectorName)"
            )
        }

        val reasonText = if (relation == CollectorRelationship.OTHER_AUTHORIZED) {
            "Other authorized person selected — requires Principal/Admin approval before handover."
        } else {
            "Collector '$collectorName' is NOT on the student's verified Parent / Authorized Pickup Guardian list — Principal/Admin authorization required."
        }

        return HandoverVerificationOutcome(
            verifiedOnAuthorizedList = false,
            requiresPrincipalApproval = true,
            verificationStatus = HandoverVerificationStatus.PENDING_PRINCIPAL_APPROVAL,
            initialStatus = EarlyDepartureStatus.PENDING_APPROVAL,
            verificationNote = reasonText
        )
    }

    /**
     * Validates a new early departure submission.
     */
    fun validateNewDeparture(
        student: Student,
        dateIso: String,
        currentAttendanceStatus: AttendanceStatus?,
        existingDeparturesForStudentOnDate: List<StudentEarlyDepartureRecord>,
        reason: EarlyDepartureReason,
        reasonDetail: String,
        relation: CollectorRelationship,
        collectorName: String,
        collectorMobile: String,
        teacherConfirmedHandover: Boolean,
        isExecutiveAdminOverride: Boolean = false
    ): EarlyDepartureValidationResult {
        if (dateIso.isBlank()) {
            return EarlyDepartureValidationResult(false, "Date is required.")
        }
        if (currentAttendanceStatus != AttendanceStatus.PRESENT) {
            return EarlyDepartureValidationResult(
                false,
                "Early departure can only be marked for students who are marked PRESENT today."
            )
        }
        val activeUnreturned = existingDeparturesForStudentOnDate.firstOrNull { it.isActiveOutOfSchool }
        if (activeUnreturned != null) {
            return EarlyDepartureValidationResult(
                false,
                "${student.name} already left school at ${activeUnreturned.departureTimeLabel} and has not returned yet. Mark student as Returned first before recording another departure."
            )
        }
        val pending = existingDeparturesForStudentOnDate.firstOrNull { it.isPendingApproval }
        if (pending != null) {
            return EarlyDepartureValidationResult(
                false,
                "An early departure handover request for ${student.name} is already pending Principal approval."
            )
        }
        if (reason.requiresExplanation && reasonDetail.trim().length < 4) {
            return EarlyDepartureValidationResult(
                false,
                "Please enter a clear explanation (at least 4 characters) when selecting 'Other' reason."
            )
        }
        if (collectorName.trim().length < 2) {
            return EarlyDepartureValidationResult(false, "Please enter the collecting parent/guardian's full name.")
        }
        val digits = collectorMobile.filter { it.isDigit() }
        if (digits.length < 10) {
            return EarlyDepartureValidationResult(false, "Please enter a valid 10-digit mobile number for the collecting person.")
        }
        if (!teacherConfirmedHandover) {
            return EarlyDepartureValidationResult(
                false,
                "Safety Confirmation Required: You must confirm that the student's identity and parent/guardian handover have been verified."
            )
        }

        val outcome = evaluateHandoverVerification(
            student = student,
            relation = relation,
            collectorName = collectorName.trim(),
            collectorMobile = collectorMobile.trim(),
            isExecutiveAdminOverride = isExecutiveAdminOverride
        )
        return EarlyDepartureValidationResult(isValid = true, verification = outcome)
    }

    /**
     * Validates a return-to-school event for an existing active early departure.
     */
    fun validateReturn(
        departure: StudentEarlyDepartureRecord,
        returnTimeMillis: Long,
        returnedByPersonName: String
    ): EarlyDepartureReturnValidationResult {
        if (departure.statusEnum != EarlyDepartureStatus.LEFT_SCHOOL || departure.returned) {
            return EarlyDepartureReturnValidationResult(
                false,
                "Return can only be recorded for a student who is currently out of school (Left School)."
            )
        }
        if (returnedByPersonName.trim().length < 2) {
            return EarlyDepartureReturnValidationResult(
                false,
                "Please enter the name of the parent/guardian who brought the student back to school."
            )
        }
        if (departure.departureTimeMillis > 0L && returnTimeMillis > 0L && returnTimeMillis < departure.departureTimeMillis) {
            return EarlyDepartureReturnValidationResult(
                false,
                "Return time cannot be earlier than the student's departure time (${departure.departureTimeLabel})."
            )
        }
        return EarlyDepartureReturnValidationResult(isValid = true)
    }

    /**
     * Next sequence index (1, 2, ...) for multiple valid departure/return cycles on the same day.
     */
    fun nextEventSequence(existingForStudentOnDate: List<StudentEarlyDepartureRecord>): Int =
        (existingForStudentOnDate.maxOfOrNull { it.eventSequence } ?: 0) + 1

    /**
     * Computes live dashboard summary tiles filtered by Date, Wing, Class, and Section.
     */
    fun buildDashboardSummary(
        dateIso: String,
        students: List<Student>,
        attendanceRecords: List<AttendanceRecord>,
        earlyDepartures: List<StudentEarlyDepartureRecord>,
        selectedWing: SchoolWing? = null,
        selectedClass: String = "",
        selectedSection: String = ""
    ): EarlyDepartureDashboardSummary {
        val normClass = selectedClass.trim()
        val normSection = selectedSection.trim().uppercase(Locale.US)

        val scopedStudents = students.filter { st ->
            (selectedWing == null || SchoolWing.wingForClass(st.className) == selectedWing) &&
                (normClass.isBlank() || st.className.trim().equals(normClass, ignoreCase = true)) &&
                (normSection.isBlank() || st.section.trim().equals(normSection, ignoreCase = true))
        }
        val scopedIds = scopedStudents.map { it.id }.toSet()

        val dayAttendance = attendanceRecords.filter { rec ->
            rec.dateIso == dateIso &&
                (selectedWing == null || SchoolWing.wingForClass(rec.className) == selectedWing) &&
                (normClass.isBlank() || rec.className.trim().equals(normClass, ignoreCase = true)) &&
                (normSection.isBlank() || rec.section.trim().equals(normSection, ignoreCase = true))
        }

        var present = 0
        var absent = 0
        var approvedLeave = 0
        var sick = 0
        val seenStudents = mutableSetOf<String>()
        dayAttendance.forEach { rec ->
            rec.entries.forEach { (sid, rawStatus) ->
                if (scopedIds.isEmpty() || sid in scopedIds) {
                    if (seenStudents.add(sid)) {
                        when (AttendanceStatus.safeValueOf(rawStatus)) {
                            AttendanceStatus.PRESENT -> present++
                            AttendanceStatus.ABSENT -> absent++
                            AttendanceStatus.LEAVE, AttendanceStatus.APPROVED_LEAVE -> approvedLeave++
                            AttendanceStatus.SICK -> sick++
                        }
                    }
                }
            }
        }

        val dayDepartures = earlyDepartures.filter { dep ->
            dep.dateIso == dateIso &&
                (selectedWing == null || SchoolWing.wingForClass(dep.className) == selectedWing) &&
                (normClass.isBlank() || dep.className.trim().equals(normClass, ignoreCase = true)) &&
                (normSection.isBlank() || dep.section.trim().equals(normSection, ignoreCase = true))
        }

        val approvedOrLeft = dayDepartures.filter {
            it.statusEnum == EarlyDepartureStatus.LEFT_SCHOOL ||
                it.statusEnum == EarlyDepartureStatus.RETURNED_TO_SCHOOL
        }
        val leftDistinct = approvedOrLeft.map { it.studentId }.distinct().size
        val returnedDistinct = approvedOrLeft
            .groupBy { it.studentId }
            .count { (_, list) ->
                val latest = list.maxByOrNull { it.eventSequence }
                latest?.isReturnedToday == true
            }
        val notReturnedDistinct = approvedOrLeft
            .groupBy { it.studentId }
            .count { (_, list) ->
                val latest = list.maxByOrNull { it.eventSequence }
                latest?.isActiveOutOfSchool == true
            }
        val pendingCount = dayDepartures.count { it.isPendingApproval }

        return EarlyDepartureDashboardSummary(
            dateIso = dateIso,
            dateDisplay = DailyAttendanceRegisterEngine.formatDateDdMmYyyy(dateIso),
            totalStudentsInScope = scopedStudents.size,
            presentToday = present,
            absentToday = absent,
            approvedLeaveToday = approvedLeave,
            sickToday = sick,
            leftEarlyToday = leftDistinct,
            returnedAfterLeavingToday = returnedDistinct,
            leftAndNotReturnedToday = notReturnedDistinct,
            pendingPrincipalApprovals = pendingCount
        )
    }

    /**
     * Filters early departure records for any of the 7 required Part 3 report types.
     */
    fun filterForReport(
        records: List<StudentEarlyDepartureRecord>,
        reportType: EarlyDepartureReportType,
        dateIso: String = "",
        monthPrefix: String = "", // yyyy-MM
        selectedWing: SchoolWing? = null,
        selectedClass: String = "",
        selectedSection: String = "",
        studentQuery: String = ""
    ): List<StudentEarlyDepartureRecord> {
        val normClass = selectedClass.trim()
        val normSection = selectedSection.trim().uppercase(Locale.US)
        val normQuery = studentQuery.trim().lowercase(Locale.US)

        return records.filter { rec ->
            val wingOk = selectedWing == null || SchoolWing.wingForClass(rec.className) == selectedWing
            val classOk = normClass.isBlank() || rec.className.trim().equals(normClass, ignoreCase = true)
            val secOk = normSection.isBlank() || rec.section.trim().equals(normSection, ignoreCase = true)
            val queryOk = normQuery.isBlank() ||
                rec.studentName.lowercase(Locale.US).contains(normQuery) ||
                rec.admissionNo.lowercase(Locale.US).contains(normQuery) ||
                rec.collectorName.lowercase(Locale.US).contains(normQuery)

            val modeOk = when (reportType) {
                EarlyDepartureReportType.DAILY_REGISTER ->
                    dateIso.isBlank() || rec.dateIso == dateIso
                EarlyDepartureReportType.MONTHLY_REPORT,
                EarlyDepartureReportType.CLASS_WISE,
                EarlyDepartureReportType.WING_WISE ->
                    monthPrefix.isBlank() || rec.dateIso.startsWith(monthPrefix)
                EarlyDepartureReportType.STUDENT_HISTORY -> true
                EarlyDepartureReportType.LEFT_NOT_RETURNED ->
                    (dateIso.isBlank() || rec.dateIso == dateIso) && rec.isActiveOutOfSchool
                EarlyDepartureReportType.RETURNED_AFTER_LEAVING ->
                    (dateIso.isBlank() || rec.dateIso == dateIso) && rec.isReturnedToday
            }
            wingOk && classOk && secOk && queryOk && modeOk
        }.sortedWith(
            compareByDescending<StudentEarlyDepartureRecord> { it.dateIso }
                .thenBy { it.className }
                .thenBy { it.section }
                .thenBy { it.studentName.lowercase(Locale.US) }
                .thenBy { it.eventSequence }
        )
    }

    private fun normalizeName(raw: String): String =
        raw.trim()
            .lowercase(Locale.US)
            .replace(Regex("^(mr\\.?|mrs\\.?|ms\\.?|shri|smt\\.?|dr\\.?)\\s+"), "")
            .replace(Regex("\\s+"), " ")
}
