package com.example.data.repository

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusTripType
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord
import com.example.data.model.TransportMode

/**
 * Route-level bus pickup & departure summary for a class so the Class Teacher can immediately
 * analyze how many students in their class were picked up by bus, on which route, and by whom
 * (Conductor / Driver / Bus In-Charge Teacher) along with Arrival and Departure timestamps.
 */
data class ClassBusRouteBreakdown(
    val routeNo: String,
    val busNumber: String,
    val pickedUpCount: Int,
    val absentCount: Int,
    val departureCount: Int,
    val arrivalMarkedByName: String,
    val arrivalMarkedByRoleLabel: String,
    val arrivalTimeLabel: String,
    val departureMarkedByName: String = "",
    val departureMarkedByRoleLabel: String = "",
    val departureTimeLabel: String = ""
)

/**
 * Snapshot of a student's bus attendance for a specific date (marked by a Bus Conductor,
 * Bus Driver, Bus In-Charge Teacher, or Principal), shown inside Class Teacher login
 * (`AttendanceScreen`) as "Present — Marked by <User> (<Role>)" with Arrival & Departure details.
 */
data class StudentBusAttendanceBadge(
    val studentId: String,
    val dateIso: String = "",
    val routeNo: String,
    val busNumber: String,
    val tripType: BusTripType,
    val boardingStatus: BusBoardingStatus,
    val suggestedClassStatus: AttendanceStatus,
    val timestampLabel: String,
    val markedByUid: String = "",
    val markedByName: String,
    val markedByRole: StaffRole,
    val sourceRole: String = StaffRole.ATTENDANCE_SOURCE_BUS_STAFF,
    val afternoonStatus: BusBoardingStatus? = null,
    val afternoonTimeLabel: String = "",
    val afternoonMarkedByName: String = "",
    val afternoonMarkedByRole: StaffRole? = null
) {
    /**
     * True when the student was actually picked up / boarded on the school bus.
     */
    val isPickedUpByBus: Boolean
        get() = boardingStatus == BusBoardingStatus.BOARDED ||
            boardingStatus == BusBoardingStatus.ARRIVED_DROPPED ||
            boardingStatus == BusBoardingStatus.LATE

    fun markerRoleHindiLabel(): String = roleDisplayLabel(markedByRole)

    fun afternoonMarkerRoleHindiLabel(): String =
        afternoonMarkedByRole?.let { roleDisplayLabel(it) } ?: markerRoleHindiLabel()

    fun boardingStatusHindiLabel(): String = when (tripType) {
        BusTripType.MORNING_PICKUP -> when (boardingStatus) {
            BusBoardingStatus.BOARDED -> "बस पिकअप (Present)"
            BusBoardingStatus.ARRIVED_DROPPED -> "बस से स्कूल पहुँचे (Present)"
            BusBoardingStatus.ABSENT -> "बस में अनुपस्थित"
            BusBoardingStatus.LATE -> "बस से विलंबित (Present)"
            BusBoardingStatus.PARENT_PICKUP -> "अभिभावक द्वारा छोड़े गए"
            BusBoardingStatus.LEFT_INDEPENDENTLY -> "स्वयं विद्यालय आए"
            BusBoardingStatus.NOT_ASSIGNED_TO_BUS -> "बस आवंटित नहीं"
        }
        BusTripType.AFTERNOON_DROP -> when (boardingStatus) {
            BusBoardingStatus.BOARDED -> "दोपहर प्रस्थान (Boarded)"
            BusBoardingStatus.ARRIVED_DROPPED -> "सुरक्षित उतरे (Dropped)"
            BusBoardingStatus.ABSENT -> "वापसी बस अनुपस्थित"
            BusBoardingStatus.LATE -> "विलंब प्रस्थान"
            BusBoardingStatus.PARENT_PICKUP -> "अभिभावक पिकअप (Parent Pickup)"
            BusBoardingStatus.LEFT_INDEPENDENTLY -> "स्वयं प्रस्थान"
            BusBoardingStatus.NOT_ASSIGNED_TO_BUS -> "बस आवंटित नहीं"
        }
    }

    /**
     * Clear attribution text displayed in Class Teacher login showing who marked the student Present on the bus.
     */
    fun presentAttributionSummary(): String {
        val dateTimePart = buildString {
            if (dateIso.isNotBlank()) append(dateIso)
            if (timestampLabel.isNotBlank()) {
                if (isNotEmpty()) append(" ")
                append(timestampLabel)
            }
        }
        val dtSuffix = if (dateTimePart.isNotBlank()) " • $dateTimePart" else ""
        val routeLabel = if (busNumber.isNotBlank() && !busNumber.equals(routeNo, ignoreCase = true)) {
            "$routeNo / $busNumber"
        } else {
            routeNo
        }
        return if (isPickedUpByBus) {
            "Present (बस पिकअप) — Marked by $markedByName (${markerRoleHindiLabel()}) • $routeLabel$dtSuffix"
        } else {
            "${boardingStatusHindiLabel()} — Marked by $markedByName (${markerRoleHindiLabel()}) • $routeLabel$dtSuffix"
        }
    }

    fun departureAttributionSummary(): String? {
        val depStatus = afternoonStatus ?: return null
        val depMarker = afternoonMarkedByName.ifBlank { markedByName }
        val depRole = afternoonMarkerRoleHindiLabel()
        val dtPart = buildString {
            if (dateIso.isNotBlank()) append(dateIso)
            if (afternoonTimeLabel.isNotBlank()) {
                if (isNotEmpty()) append(" ")
                append(afternoonTimeLabel)
            }
        }
        val dtSuffix = if (dtPart.isNotBlank()) " • $dtPart" else ""
        return "प्रस्थान (Departure): ${depStatus.shortLabel(BusTripType.AFTERNOON_DROP)} — $depMarker ($depRole)$dtSuffix"
    }

    /**
     * Returns true when the classroom status chosen by the teacher conflicts with what was
     * recorded on the bus (e.g., bus marked Arrived/Boarded but teacher marked Absent, or
     * bus marked Absent while teacher marked Present). Leave is treated as an intentional override.
     */
    fun hasMismatchWith(classStatus: AttendanceStatus): Boolean = when (classStatus) {
        AttendanceStatus.LEAVE, AttendanceStatus.APPROVED_LEAVE, AttendanceStatus.SICK -> false
        AttendanceStatus.PRESENT -> suggestedClassStatus == AttendanceStatus.ABSENT
        AttendanceStatus.ABSENT -> suggestedClassStatus == AttendanceStatus.PRESENT
    }

    companion object {
        fun roleDisplayLabel(role: StaffRole): String = when (role) {
            StaffRole.BUS_STAFF -> "बस स्टाफ (Bus Staff)"
            StaffRole.DRIVER -> "चालक (Driver)"
            StaffRole.CONDUCTOR -> "कंडक्टर (Conductor)"
            StaffRole.BUS_INCHARGE -> "बस प्रभारी (Bus In-Charge)"
            StaffRole.CLASS_TEACHER -> "कक्षा शिक्षक (Class Teacher)"
            StaffRole.TEACHER -> "बस प्रभारी शिक्षक (Bus In-Charge)"
            StaffRole.PRINCIPAL, StaffRole.ADMIN, StaffRole.SUPER_ADMIN, StaffRole.VICE_PRINCIPAL -> "प्राचार्य / एडमिन"
            else -> role.hindiLabel
        }
    }
}

/**
 * Class-section level summary of bus-marked attendance records for Class Teacher bus-pickup analysis
 * and classroom cross-checking.
 */
data class ClassBusCrossCheckSummary(
    val totalBusMarkedInClass: Int,
    val busPresentCount: Int,
    val busAbsentCount: Int,
    val mismatchCount: Int,
    val studentBadges: Map<String, StudentBusAttendanceBadge>,
    val markedByLabels: List<String>,
    val totalBusAssignedInClass: Int = 0,
    val pickedUpByBusCount: Int = 0,
    val parentOrSelfCount: Int = 0,
    val departureMarkedCount: Int = 0,
    val routeBreakdowns: List<ClassBusRouteBreakdown> = emptyList()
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
     * Builds per-student bus attendance badges and class-level pickup analysis metrics for [dateIso]
     * from Firestore `transport_attendance` records. Prioritizes Morning Pickup (arrival to school)
     * as the primary daily cross-check source and attaches Afternoon Departure details when present.
     */
    fun buildClassCrossCheck(
        dateIso: String,
        classStudents: List<Student>,
        transportRecords: List<TransportAttendanceRecord>,
        currentClassStatuses: Map<String, AttendanceStatus>
    ): ClassBusCrossCheckSummary {
        val busAssignedCount = classStudents.count { stu ->
            stu.transportMode.equals(TransportMode.SCHOOL_BUS.name, ignoreCase = true) || stu.busRouteNo.isNotBlank()
        }
        if (classStudents.isEmpty() || transportRecords.isEmpty()) {
            return ClassBusCrossCheckSummary(
                totalBusMarkedInClass = 0,
                busPresentCount = 0,
                busAbsentCount = 0,
                mismatchCount = 0,
                studentBadges = emptyMap(),
                markedByLabels = emptyList(),
                totalBusAssignedInClass = busAssignedCount
            )
        }

        val dateRecords = transportRecords.filter { it.dateIso == dateIso }
        if (dateRecords.isEmpty()) {
            return ClassBusCrossCheckSummary(
                totalBusMarkedInClass = 0,
                busPresentCount = 0,
                busAbsentCount = 0,
                mismatchCount = 0,
                studentBadges = emptyMap(),
                markedByLabels = emptyList(),
                totalBusAssignedInClass = busAssignedCount
            )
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
            val afternoonRole = afternoonRec?.markedByRole?.let { StaffRole.safeValueOf(it) }

            val badge = StudentBusAttendanceBadge(
                studentId = student.id,
                dateIso = dateIso,
                routeNo = primaryRec.routeNo,
                busNumber = primaryRec.busNumber,
                tripType = primaryTrip,
                boardingStatus = primaryStatus,
                suggestedClassStatus = mapBoardingToClassStatus(primaryStatus),
                timestampLabel = primaryTime,
                markedByUid = primaryRec.resolvedMarkedByUid,
                markedByName = primaryRec.markedByName.ifBlank { StudentBusAttendanceBadge.roleDisplayLabel(role) },
                markedByRole = role,
                sourceRole = primaryRec.resolvedAttendanceSourceRole,
                afternoonStatus = afternoonStatus,
                afternoonTimeLabel = afternoonTime,
                afternoonMarkedByName = afternoonRec?.markedByName.orEmpty(),
                afternoonMarkedByRole = afternoonRole
            )
            badges[student.id] = badge
            markerLabels.add("${badge.markedByName} (${badge.markerRoleHindiLabel()})")
        }

        val busPresent = badges.values.count { it.suggestedClassStatus == AttendanceStatus.PRESENT }
        val busAbsent = badges.values.count { it.suggestedClassStatus == AttendanceStatus.ABSENT }
        val pickedUpByBus = badges.values.count { it.isPickedUpByBus }
        val parentOrSelf = badges.values.count {
            it.boardingStatus == BusBoardingStatus.PARENT_PICKUP ||
                it.boardingStatus == BusBoardingStatus.LEFT_INDEPENDENTLY
        }
        val departureMarked = badges.values.count {
            it.afternoonStatus != null || it.tripType == BusTripType.AFTERNOON_DROP
        }
        val mismatches = badges.entries.count { (studentId, badge) ->
            val classStatus = currentClassStatuses[studentId] ?: AttendanceStatus.PRESENT
            badge.hasMismatchWith(classStatus)
        }

        // Group route-wise breakdown so Class Teacher sees exact pickup count per bus route & marker
        val routeBreakdowns = badges.values
            .groupBy { "${it.routeNo.trim().uppercase()}|${it.busNumber.trim().uppercase()}" }
            .values
            .map { routeBadges ->
                val sample = routeBadges.first()
                val depSample = routeBadges.firstOrNull { it.afternoonStatus != null }
                ClassBusRouteBreakdown(
                    routeNo = sample.routeNo,
                    busNumber = sample.busNumber,
                    pickedUpCount = routeBadges.count { it.isPickedUpByBus },
                    absentCount = routeBadges.count { it.boardingStatus == BusBoardingStatus.ABSENT },
                    departureCount = routeBadges.count { it.afternoonStatus != null || it.tripType == BusTripType.AFTERNOON_DROP },
                    arrivalMarkedByName = sample.markedByName,
                    arrivalMarkedByRoleLabel = sample.markerRoleHindiLabel(),
                    arrivalTimeLabel = routeBadges.mapNotNull { it.timestampLabel.takeIf(String::isNotBlank) }.firstOrNull().orEmpty(),
                    departureMarkedByName = depSample?.afternoonMarkedByName.orEmpty(),
                    departureMarkedByRoleLabel = depSample?.afternoonMarkerRoleHindiLabel().orEmpty(),
                    departureTimeLabel = routeBadges.mapNotNull { it.afternoonTimeLabel.takeIf(String::isNotBlank) }.firstOrNull().orEmpty()
                )
            }
            .sortedBy { it.routeNo }

        return ClassBusCrossCheckSummary(
            totalBusMarkedInClass = badges.size,
            busPresentCount = busPresent,
            busAbsentCount = busAbsent,
            mismatchCount = mismatches,
            studentBadges = badges,
            markedByLabels = markerLabels.toList(),
            totalBusAssignedInClass = maxOf(busAssignedCount, badges.size),
            pickedUpByBusCount = pickedUpByBus,
            parentOrSelfCount = parentOrSelf,
            departureMarkedCount = departureMarked,
            routeBreakdowns = routeBreakdowns
        )
    }

    /**
     * Builds the Attendance Source summary displayed on the Class Teacher Dashboard so the teacher
     * immediately sees which students/classes were marked by **Teacher** vs **Bus Staff** along with
     * each marker's name and `markedBy` UID.
     */
    fun buildDashboardAttendanceSourceSummary(
        accessibleStudents: List<Student>,
        todayClassRecords: List<AttendanceRecord>,
        todayTransportRecords: List<TransportAttendanceRecord>
    ): TeacherDashboardAttendanceSourceSummary {
        val accessibleStudentIds = accessibleStudents.map { it.id }.filter { it.isNotBlank() }.toSet()
        val entries = mutableListOf<AttendanceSourceBreakdownItem>()

        // 1) Classroom attendance records (source role: "Teacher" or "Bus Staff" from record.role)
        var teacherMarkedStudentCount = 0
        var busStaffMarkedFromClassCount = 0
        todayClassRecords.forEach { record ->
            val srcRole = record.resolvedAttendanceSourceRole
            val uid = record.resolvedMarkedByUid
            val markerRoleEnum = StaffRole.safeValueOf(record.markedByRole)
            val markerName = record.markedByName.ifBlank { markerRoleEnum.englishLabel }
            val presentCnt = record.presentCount.toInt()
            val totalCnt = record.totalStudents.toInt().coerceAtLeast(record.entries.size)
            if (srcRole.equals(StaffRole.ATTENDANCE_SOURCE_BUS_STAFF, ignoreCase = true)) {
                busStaffMarkedFromClassCount += totalCnt
            } else {
                teacherMarkedStudentCount += totalCnt
            }
            entries += AttendanceSourceBreakdownItem(
                sourceRole = srcRole,
                markedByUid = uid,
                markedByName = markerName,
                detailedRoleLabel = markerRoleEnum.hindiLabel,
                scopeLabel = "कक्षा ${record.className}-${record.section}",
                presentOrPickedUpCount = presentCnt,
                totalMarkedCount = totalCnt,
                isBusRecord = srcRole.equals(StaffRole.ATTENDANCE_SOURCE_BUS_STAFF, ignoreCase = true)
            )
        }

        // 2) Bus attendance records filtered strictly to the Class Teacher's accessible students
        val busStudentIdsMarked = LinkedHashSet<String>()
        val busStudentIdsPickedUp = LinkedHashSet<String>()
        val preferredTransportRecords = todayTransportRecords.sortedBy {
            if (it.resolvedTripType == BusTripType.MORNING_PICKUP) 0 else 1
        }
        preferredTransportRecords.forEach { rec ->
            val matchingEntries = if (accessibleStudentIds.isNotEmpty()) {
                rec.entries.filterKeys { it in accessibleStudentIds }
            } else {
                emptyMap()
            }
            if (matchingEntries.isEmpty()) return@forEach

            var pickedCount = 0
            matchingEntries.forEach { (studentId, rawStatus) ->
                busStudentIdsMarked.add(studentId)
                val status = BusBoardingStatus.safeValueOf(rawStatus)
                if (status == BusBoardingStatus.BOARDED ||
                    status == BusBoardingStatus.ARRIVED_DROPPED ||
                    status == BusBoardingStatus.LATE
                ) {
                    pickedCount++
                    busStudentIdsPickedUp.add(studentId)
                }
            }

            val srcRole = rec.resolvedAttendanceSourceRole
            val uid = rec.resolvedMarkedByUid
            val markerRoleEnum = StaffRole.safeValueOf(rec.markedByRole)
            val markerName = rec.markedByName.ifBlank { StudentBusAttendanceBadge.roleDisplayLabel(markerRoleEnum) }
            val tripBadge = if (rec.resolvedTripType == BusTripType.MORNING_PICKUP) "आगमन (Arrival)" else "प्रस्थान (Departure)"
            val routeText = if (rec.busNumber.isNotBlank() && !rec.busNumber.equals(rec.routeNo, ignoreCase = true)) {
                "बस ${rec.routeNo} (${rec.busNumber}) • $tripBadge"
            } else {
                "बस ${rec.routeNo} • $tripBadge"
            }

            entries += AttendanceSourceBreakdownItem(
                sourceRole = srcRole,
                markedByUid = uid,
                markedByName = markerName,
                detailedRoleLabel = StudentBusAttendanceBadge.roleDisplayLabel(markerRoleEnum),
                scopeLabel = routeText,
                presentOrPickedUpCount = pickedCount,
                totalMarkedCount = matchingEntries.size,
                isBusRecord = true
            )
        }

        val totalBusStaffStudents = maxOf(busStudentIdsMarked.size, busStaffMarkedFromClassCount)
        return TeacherDashboardAttendanceSourceSummary(
            teacherMarkedStudentCount = teacherMarkedStudentCount,
            busStaffMarkedStudentCount = totalBusStaffStudents,
            busStaffPickedUpStudentCount = busStudentIdsPickedUp.size,
            sourceEntries = entries
        )
    }
}

/**
 * Single attendance-source entry displayed on the Class Teacher Dashboard.
 */
data class AttendanceSourceBreakdownItem(
    val sourceRole: String,
    val markedByUid: String,
    val markedByName: String,
    val detailedRoleLabel: String,
    val scopeLabel: String,
    val presentOrPickedUpCount: Int,
    val totalMarkedCount: Int,
    val isBusRecord: Boolean
) {
    val isBusStaffSource: Boolean
        get() = sourceRole.equals(StaffRole.ATTENDANCE_SOURCE_BUS_STAFF, ignoreCase = true) || isBusRecord

    val shortUidLabel: String
        get() = if (markedByUid.length > 12) "${markedByUid.take(6)}…${markedByUid.takeLast(4)}" else markedByUid
}

/**
 * Aggregated Teacher vs Bus Staff attendance source summary for the Class Teacher Dashboard.
 */
data class TeacherDashboardAttendanceSourceSummary(
    val teacherMarkedStudentCount: Int = 0,
    val busStaffMarkedStudentCount: Int = 0,
    val busStaffPickedUpStudentCount: Int = 0,
    val sourceEntries: List<AttendanceSourceBreakdownItem> = emptyList()
) {
    val hasAnySourceData: Boolean
        get() = sourceEntries.isNotEmpty()
}
