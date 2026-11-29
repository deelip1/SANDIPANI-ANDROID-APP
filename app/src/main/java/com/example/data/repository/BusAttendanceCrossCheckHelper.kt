package com.example.data.repository

import com.example.data.model.AttendanceStatus
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusTripType
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord

/**
 * Snapshot of a student's bus attendance for a specific date (marked by a Bus In-Charge Teacher,
 * Driver, Conductor, or Principal), used inside Teacher login (`AttendanceScreen`) to indicate
 * that the student's attendance is already marked on the bus and ready for classroom cross-check.
 */
data class StudentBusAttendanceBadge(
    val studentId: String,
    val routeNo: String,
    val busNumber: String,
    val tripType: BusTripType,
    val boardingStatus: BusBoardingStatus,
    val suggestedClassStatus: AttendanceStatus,
    val timestampLabel: String,
    val markedByName: String,
    val markedByRole: StaffRole,
    val afternoonStatus: BusBoardingStatus? = null,
    val afternoonTimeLabel: String = ""
) {
    fun markerRoleHindiLabel(): String = when (markedByRole) {
        StaffRole.DRIVER -> "चालक (Driver)"
        StaffRole.CONDUCTOR -> "कंडक्टर (Conductor)"
        StaffRole.TEACHER -> "बस प्रभारी शिक्षक"
        StaffRole.PRINCIPAL, StaffRole.ADMIN -> "प्रिंसिपल / एडमिन"
        else -> markedByRole.hindiLabel
    }

    fun boardingStatusHindiLabel(): String = when (tripType) {
        BusTripType.MORNING_PICKUP -> when (boardingStatus) {
            BusBoardingStatus.BOARDED -> "बस में चढ़े"
            BusBoardingStatus.ARRIVED_DROPPED -> "स्कूल पहुँचे"
            BusBoardingStatus.ABSENT -> "बस में अनुपस्थित"
            BusBoardingStatus.LATE -> "बस से विलंबित"
            BusBoardingStatus.PARENT_PICKUP -> "अभिभावक द्वारा छोड़े गए"
            BusBoardingStatus.LEFT_INDEPENDENTLY -> "स्वयं विद्यालय आए"
            BusBoardingStatus.NOT_ASSIGNED_TO_BUS -> "बस आवंटित नहीं"
        }
        BusTripType.AFTERNOON_DROP -> when (boardingStatus) {
            BusBoardingStatus.BOARDED -> "वापसी प्रस्थान"
            BusBoardingStatus.ARRIVED_DROPPED -> "सुरक्षित उतरे"
            BusBoardingStatus.ABSENT -> "वापसी बस अनुपस्थित"
            BusBoardingStatus.LATE -> "विलंब प्रस्थान"
            BusBoardingStatus.PARENT_PICKUP -> "अभिभावक पिकअप (Parent Pickup)"
            BusBoardingStatus.LEFT_INDEPENDENTLY -> "स्वयं प्रस्थान"
            BusBoardingStatus.NOT_ASSIGNED_TO_BUS -> "बस आवंटित नहीं"
        }
    }

    /**
     * Returns true when the classroom status chosen by the teacher conflicts with what was
     * recorded on the bus (e.g., bus marked Arrived/Boarded but teacher marked Absent, or
     * bus marked Absent while teacher marked Present). Leave is treated as an intentional override.
     */
    fun hasMismatchWith(classStatus: AttendanceStatus): Boolean = when (classStatus) {
        AttendanceStatus.LEAVE -> false
        AttendanceStatus.PRESENT -> suggestedClassStatus == AttendanceStatus.ABSENT
        AttendanceStatus.ABSENT -> suggestedClassStatus == AttendanceStatus.PRESENT
    }
}

/**
 * Class-section level summary of bus-marked attendance records for teacher cross-checking.
 */
data class ClassBusCrossCheckSummary(
    val totalBusMarkedInClass: Int,
    val busPresentCount: Int,
    val busAbsentCount: Int,
    val mismatchCount: Int,
    val studentBadges: Map<String, StudentBusAttendanceBadge>,
    val markedByLabels: List<String>
) {
    val hasBusAttendance: Boolean get() = totalBusMarkedInClass > 0
}

object BusAttendanceCrossCheckHelper {

    fun mapBoardingToClassStatus(status: BusBoardingStatus): AttendanceStatus = when (status) {
        BusBoardingStatus.BOARDED,
        BusBoardingStatus.ARRIVED_DROPPED,
        BusBoardingStatus.LATE,
        BusBoardingStatus.PARENT_PICKUP,
        BusBoardingStatus.LEFT_INDEPENDENTLY -> AttendanceStatus.PRESENT
        BusBoardingStatus.ABSENT -> AttendanceStatus.ABSENT
        BusBoardingStatus.NOT_ASSIGNED_TO_BUS -> AttendanceStatus.PRESENT
    }

    /**
     * Builds per-student bus attendance badges and class-level cross-check metrics for [dateIso]
     * from Firestore `transport_attendance` records. Prioritizes Morning Pickup (arrival to school)
     * as the primary daily cross-check source and attaches Afternoon Drop details when present.
     */
    fun buildClassCrossCheck(
        dateIso: String,
        classStudents: List<Student>,
        transportRecords: List<TransportAttendanceRecord>,
        currentClassStatuses: Map<String, AttendanceStatus>
    ): ClassBusCrossCheckSummary {
        if (classStudents.isEmpty() || transportRecords.isEmpty()) {
            return ClassBusCrossCheckSummary(0, 0, 0, 0, emptyMap(), emptyList())
        }

        val dateRecords = transportRecords.filter { it.dateIso == dateIso }
        if (dateRecords.isEmpty()) {
            return ClassBusCrossCheckSummary(0, 0, 0, 0, emptyMap(), emptyList())
        }

        val morningRecords = dateRecords.filter { it.tripType == BusTripType.MORNING_PICKUP.name }
        val afternoonRecords = dateRecords.filter { it.tripType == BusTripType.AFTERNOON_DROP.name }

        val badges = LinkedHashMap<String, StudentBusAttendanceBadge>()
        val markerLabels = LinkedHashSet<String>()

        classStudents.forEach { student ->
            val morningRec = morningRecords.firstOrNull { student.id in it.entries }
            val afternoonRec = afternoonRecords.firstOrNull { student.id in it.entries }

            val primaryRec = morningRec ?: afternoonRec ?: return@forEach
            val primaryTrip = if (morningRec != null) BusTripType.MORNING_PICKUP else BusTripType.AFTERNOON_DROP
            val primaryStatus = BusBoardingStatus.safeValueOf(primaryRec.entries[student.id])
            val primaryTime = primaryRec.entryTimestamps[student.id].orEmpty()
            val afternoonStatus = afternoonRec?.entries?.get(student.id)?.let { BusBoardingStatus.safeValueOf(it) }
            val afternoonTime = afternoonRec?.entryTimestamps?.get(student.id).orEmpty()
            val role = StaffRole.safeValueOf(primaryRec.markedByRole)

            val badge = StudentBusAttendanceBadge(
                studentId = student.id,
                routeNo = primaryRec.routeNo,
                busNumber = primaryRec.busNumber,
                tripType = primaryTrip,
                boardingStatus = primaryStatus,
                suggestedClassStatus = mapBoardingToClassStatus(primaryStatus),
                timestampLabel = primaryTime,
                markedByName = primaryRec.markedByName.ifBlank { role.hindiLabel },
                markedByRole = role,
                afternoonStatus = afternoonStatus,
                afternoonTimeLabel = afternoonTime
            )
            badges[student.id] = badge
            markerLabels.add("${badge.markedByName} (${badge.markerRoleHindiLabel()})")
        }

        val busPresent = badges.values.count { it.suggestedClassStatus == AttendanceStatus.PRESENT }
        val busAbsent = badges.values.count { it.suggestedClassStatus == AttendanceStatus.ABSENT }
        val mismatches = badges.entries.count { (studentId, badge) ->
            val classStatus = currentClassStatuses[studentId] ?: AttendanceStatus.PRESENT
            badge.hasMismatchWith(classStatus)
        }

        return ClassBusCrossCheckSummary(
            totalBusMarkedInClass = badges.size,
            busPresentCount = busPresent,
            busAbsentCount = busAbsent,
            mismatchCount = mismatches,
            studentBadges = badges,
            markedByLabels = markerLabels.toList()
        )
    }
}
