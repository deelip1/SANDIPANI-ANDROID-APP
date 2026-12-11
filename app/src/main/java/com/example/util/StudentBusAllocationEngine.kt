package com.example.util

import com.example.data.model.BusRoute
import com.example.data.model.Student
import com.example.data.model.TransportMode

enum class TransportWingFilter(val labelHi: String, val labelEn: String) {
    ALL("सभी विंग", "All Wings"),
    PRIMARY("प्राइमरी (1–5)", "Primary (1–5)"),
    MIDDLE("मिडिल (6–8)", "Middle (6–8)"),
    HIGH("हाई स्कूल (9–10)", "High (9–10)"),
    HIGHER_SECONDARY("हायर सेकेंडरी (11–12)", "Higher Sec (11–12)")
}

data class BusClassSectionKey(
    val className: String,
    val section: String
) {
    val normalizedKey: String
        get() = "${className.trim().uppercase()}|${section.trim().uppercase()}"

    val displayLabel: String
        get() = if (section.isBlank()) className.trim() else "${className.trim()}-${section.trim()}"
}

data class BusStopOption(
    val stopName: String,
    val pickupTime: String = "",
    val dropTime: String = "",
    val sequence: Int = 0
)

enum class StudentTransportStatusLabel(val labelHi: String) {
    ACTIVE_BUS("बस सक्रिय (Active Bus)"),
    INACTIVE_TRANSPORT("निष्क्रिय / स्वयं (Inactive)"),
    UNASSIGNED("कोई बस नहीं (Unassigned)")
}

enum class StudentAllocationConflictType(val labelHi: String) {
    OTHER_BUS_OR_ROUTE("पहले से अन्य बस/रूट पर मैप्ड"),
    EXISTING_STOP_CHANGE("मौजूदा बस स्टॉप बदलेगा"),
    INACTIVE_TRANSPORT_REACTIVATION("निष्क्रिय परिवहन पुनः सक्रिय होगा"),
    DUPLICATE_SAME_ASSIGNMENT("पहले से इसी बस/रूट/स्टॉप पर मैप्ड (डुप्लिकेट)"),
    INVALID_BUS_ROUTE_STOP("अमान्य बस–रूट–स्टॉप संयोजन")
}

data class StudentAllocationReviewItem(
    val student: Student,
    val existingStatus: StudentTransportStatusLabel,
    val existingRouteNo: String,
    val existingBusNumber: String,
    val existingStopName: String,
    val proposedRouteNo: String,
    val proposedBusNumber: String,
    val proposedStopName: String,
    val conflictTypes: Set<StudentAllocationConflictType>
) {
    val isDuplicateUnchanged: Boolean
        get() = StudentAllocationConflictType.DUPLICATE_SAME_ASSIGNMENT in conflictTypes

    val changesExistingActiveAssignment: Boolean
        get() = StudentAllocationConflictType.OTHER_BUS_OR_ROUTE in conflictTypes ||
            StudentAllocationConflictType.EXISTING_STOP_CHANGE in conflictTypes
}

data class StudentAllocationReviewPlan(
    val academicYear: String,
    val targetRoute: BusRoute,
    val targetBusNumber: String,
    val targetStopName: String,
    val effectiveFromDate: String,
    val effectiveToDate: String,
    val items: List<StudentAllocationReviewItem>,
    val validationError: String? = null
) {
    val actionableItems: List<StudentAllocationReviewItem>
        get() = items.filter { !it.isDuplicateUnchanged }

    val duplicateSkippedCount: Int
        get() = items.count { it.isDuplicateUnchanged }

    val reassignmentCount: Int
        get() = items.count { it.changesExistingActiveAssignment }

    val newAssignmentCount: Int
        get() = actionableItems.count { !it.changesExistingActiveAssignment }

    val requiresExplicitConfirmation: Boolean
        get() = reassignmentCount > 0 ||
            items.any { StudentAllocationConflictType.INACTIVE_TRANSPORT_REACTIVATION in it.conflictTypes }

    val isValid: Boolean
        get() = validationError.isNullOrBlank() && actionableItems.isNotEmpty()
}

data class StudentTransportAssignmentHistoryEntry(
    val studentId: String,
    val scholarNo: String,
    val studentName: String,
    val classSection: String,
    val previousRouteNo: String,
    val previousBusNumber: String,
    val previousStopName: String,
    val newRouteNo: String,
    val newBusNumber: String,
    val newStopName: String,
    val effectiveFromDate: String,
    val effectiveToDate: String
)

object StudentBusAllocationEngine {

    fun inferWingForClass(className: String): TransportWingFilter {
        val raw = className.trim().uppercase()
        val num = Regex("""\d+""").find(raw)?.value?.toIntOrNull()
        return when {
            num == null && (raw.contains("KG") || raw.contains("NUR") || raw.contains("BAL")) -> TransportWingFilter.PRIMARY
            num != null && num in 1..5 -> TransportWingFilter.PRIMARY
            num != null && num in 6..8 -> TransportWingFilter.MIDDLE
            num != null && num in 9..10 -> TransportWingFilter.HIGH
            num != null && num in 11..12 -> TransportWingFilter.HIGHER_SECONDARY
            else -> TransportWingFilter.ALL
        }
    }

    fun availableClassSections(
        students: List<Student>,
        wingFilter: TransportWingFilter
    ): List<BusClassSectionKey> {
        return students
            .filter { s ->
                wingFilter == TransportWingFilter.ALL || inferWingForClass(s.className) == wingFilter
            }
            .map { BusClassSectionKey(it.className.trim(), it.section.trim()) }
            .filter { it.className.isNotBlank() }
            .distinctBy { it.normalizedKey }
            .sortedWith(
                compareBy<BusClassSectionKey>(
                    { Regex("""\d+""").find(it.className)?.value?.toIntOrNull() ?: 99 },
                    { it.className.lowercase() },
                    { it.section.lowercase() }
                )
            )
    }

    /**
     * Filters students by Wing, one or multiple selected Class-Sections (e.g. 6A, 6B, 7A, 7B, 8A),
     * and search query (Student Name, Admission/Scholar No, Roll No, Village/Stop).
     */
    fun filterEligibleStudents(
        students: List<Student>,
        wingFilter: TransportWingFilter,
        selectedClassSections: Set<String>,
        searchQuery: String
    ): List<Student> {
        val q = searchQuery.trim().lowercase()
        return students.filter { s ->
            val wingOk = wingFilter == TransportWingFilter.ALL || inferWingForClass(s.className) == wingFilter
            val csKey = BusClassSectionKey(s.className, s.section).normalizedKey
            val csOk = selectedClassSections.isEmpty() || csKey in selectedClassSections
            val queryOk = q.isBlank() ||
                s.name.lowercase().contains(q) ||
                s.scholarNo.lowercase().contains(q) ||
                s.rollNo.lowercase().contains(q) ||
                s.fatherName.lowercase().contains(q) ||
                s.villageName.lowercase().contains(q) ||
                s.busRouteNo.lowercase().contains(q)
            wingOk && csOk && queryOk
        }.sortedWith(
            compareBy<Student>(
                { Regex("""\d+""").find(it.className)?.value?.toIntOrNull() ?: 99 },
                { it.className.lowercase() },
                { it.section.lowercase() },
                { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE },
                { it.name.lowercase() }
            )
        )
    }

    /**
     * Extracts ordered bus stop options from a [BusRoute]'s `stopTimings`, `stops`, and `routeWaypoints`.
     */
    fun extractStopsForRoute(route: BusRoute): List<BusStopOption> {
        val seen = LinkedHashMap<String, BusStopOption>()
        var seq = 1

        route.stopTimings.forEach { raw ->
            val clean = raw.trim()
            if (clean.isBlank()) return@forEach
            val parts = clean.split("|").map { it.trim() }
            val stopName = parts.firstOrNull().orEmpty()
            if (stopName.isNotBlank()) {
                val key = stopName.lowercase()
                if (key !in seen) {
                    seen[key] = BusStopOption(
                        stopName = stopName,
                        pickupTime = parts.getOrNull(1).orEmpty(),
                        dropTime = parts.getOrNull(2).orEmpty(),
                        sequence = seq++
                    )
                }
            }
        }

        route.stops.split(",", ";", "->", "→", "\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { stopName ->
                val key = stopName.lowercase()
                if (key !in seen) {
                    seen[key] = BusStopOption(stopName = stopName, sequence = seq++)
                }
            }

        route.routeWaypoints.forEach { wp ->
            val stopName = wp.substringBefore("|").trim()
            if (stopName.isNotBlank()) {
                val key = stopName.lowercase()
                if (key !in seen) {
                    seen[key] = BusStopOption(stopName = stopName, sequence = seq++)
                }
            }
        }

        return seen.values.toList()
    }

    /**
     * Builds a full side-by-side Existing vs Proposed review plan and detects conflicts:
     * - Already assigned to another bus/route
     * - Existing bus stop change
     * - Inactive transport status reactivation
     * - Duplicate unchanged assignment
     * - Invalid bus–route–stop combinations or inactive routes
     */
    fun buildReviewPlan(
        academicYear: String,
        targetRoute: BusRoute,
        targetBusNumber: String,
        targetStopName: String,
        effectiveFromDate: String,
        effectiveToDate: String,
        selectedStudents: List<Student>,
        allRoutes: List<BusRoute>
    ): StudentAllocationReviewPlan {
        val cleanBus = targetBusNumber.trim().uppercase().ifBlank { targetRoute.busNumber.trim().uppercase() }
        val cleanStop = targetStopName.trim()
        val routeStops = extractStopsForRoute(targetRoute)

        // Validate bus-route-stop combination
        val validationError = when {
            !targetRoute.active -> "चयनित बस रूट '${targetRoute.routeNo}' निष्क्रिय (Inactive) है। पहले रूट सक्रिय करें।"
            targetRoute.routeNo.isBlank() || cleanBus.isBlank() -> "कृपया मान्य बस रूट और बस नंबर चुनें।"
            targetRoute.busNumber.isNotBlank() &&
                !targetRoute.busNumber.equals(cleanBus, ignoreCase = true) ->
                "अमान्य बस–रूट संयोजन: बस '$cleanBus' रूट '${targetRoute.routeNo}' (${targetRoute.busNumber}) से मैप नहीं है।"
            routeStops.isNotEmpty() && cleanStop.isNotBlank() &&
                routeStops.none { it.stopName.equals(cleanStop, ignoreCase = true) } ->
                "अमान्य स्टॉप संयोजन: '$cleanStop' रूट '${targetRoute.routeNo}' के मान्य स्टॉप में नहीं है।"
            effectiveFromDate.isNotBlank() && effectiveToDate.isNotBlank() &&
                effectiveToDate.trim() < effectiveFromDate.trim() ->
                "समाप्ति तिथि ($effectiveToDate), प्रारंभ तिथि ($effectiveFromDate) से पहले नहीं हो सकती।"
            selectedStudents.isEmpty() -> "कम से कम एक विद्यार्थी चुनें।"
            else -> null
        }

        val routeByNo = allRoutes.associateBy { it.routeNo.trim().lowercase() }

        val items = selectedStudents.map { student ->
            val existingRouteNo = student.busRouteNo.trim()
            val existingBusNo = routeByNo[existingRouteNo.lowercase()]?.busNumber.orEmpty()
            val existingStop = student.villageName.trim()
            val existingMode = student.transportModeEnum
            val existingStatus = when {
                existingRouteNo.isNotBlank() && existingMode == TransportMode.SCHOOL_BUS ->
                    StudentTransportStatusLabel.ACTIVE_BUS
                existingRouteNo.isBlank() && existingMode != TransportMode.SCHOOL_BUS ->
                    StudentTransportStatusLabel.INACTIVE_TRANSPORT
                existingRouteNo.isBlank() ->
                    StudentTransportStatusLabel.UNASSIGNED
                else ->
                    StudentTransportStatusLabel.INACTIVE_TRANSPORT
            }

            val conflicts = linkedSetOf<StudentAllocationConflictType>()
            val sameRoute = existingRouteNo.equals(targetRoute.routeNo.trim(), ignoreCase = true)
            val sameStop = cleanStop.isBlank() || existingStop.equals(cleanStop, ignoreCase = true)

            if (existingStatus == StudentTransportStatusLabel.ACTIVE_BUS) {
                if (sameRoute && sameStop) {
                    conflicts.add(StudentAllocationConflictType.DUPLICATE_SAME_ASSIGNMENT)
                } else {
                    if (!sameRoute) {
                        conflicts.add(StudentAllocationConflictType.OTHER_BUS_OR_ROUTE)
                    }
                    if (!sameStop && existingStop.isNotBlank()) {
                        conflicts.add(StudentAllocationConflictType.EXISTING_STOP_CHANGE)
                    }
                }
            } else if (existingStatus == StudentTransportStatusLabel.INACTIVE_TRANSPORT &&
                (existingMode == TransportMode.SELF || existingMode == TransportMode.PRIVATE_VAN || existingMode == TransportMode.WALKING)
            ) {
                conflicts.add(StudentAllocationConflictType.INACTIVE_TRANSPORT_REACTIVATION)
            }

            if (validationError != null && validationError.contains("संयोजन")) {
                conflicts.add(StudentAllocationConflictType.INVALID_BUS_ROUTE_STOP)
            }

            StudentAllocationReviewItem(
                student = student,
                existingStatus = existingStatus,
                existingRouteNo = existingRouteNo,
                existingBusNumber = existingBusNo,
                existingStopName = existingStop,
                proposedRouteNo = targetRoute.routeNo.trim(),
                proposedBusNumber = cleanBus,
                proposedStopName = cleanStop.ifBlank { existingStop },
                conflictTypes = conflicts
            )
        }

        return StudentAllocationReviewPlan(
            academicYear = academicYear,
            targetRoute = targetRoute,
            targetBusNumber = cleanBus,
            targetStopName = cleanStop,
            effectiveFromDate = effectiveFromDate.trim(),
            effectiveToDate = effectiveToDate.trim(),
            items = items,
            validationError = validationError
        )
    }

    /**
     * Converts actionable items into historical assignment records for audit trail persistence.
     */
    fun buildHistoryEntries(plan: StudentAllocationReviewPlan): List<StudentTransportAssignmentHistoryEntry> {
        return plan.actionableItems.map { item ->
            StudentTransportAssignmentHistoryEntry(
                studentId = item.student.id,
                scholarNo = item.student.scholarNo,
                studentName = item.student.name,
                classSection = "${item.student.className}-${item.student.section}",
                previousRouteNo = item.existingRouteNo,
                previousBusNumber = item.existingBusNumber,
                previousStopName = item.existingStopName,
                newRouteNo = item.proposedRouteNo,
                newBusNumber = item.proposedBusNumber,
                newStopName = item.proposedStopName,
                effectiveFromDate = plan.effectiveFromDate,
                effectiveToDate = plan.effectiveToDate
            )
        }
    }
}
