package com.example.util

import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.BusRoute
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportMode
import java.util.Locale

enum class BusReportViewTab(val titleHi: String, val titleEn: String, val tag: String) {
    ROUTE_WISE("रूट-वार रिपोर्ट", "Route-wise Report", "bus_report_tab_route_wise"),
    CLASS_WISE("कक्षा-वार रिपोर्ट", "Class-wise Report", "bus_report_tab_class_wise")
}

enum class BusReportFilterScope(val labelHi: String, val labelEn: String) {
    ALL("सभी (All)", "All"),
    SINGLE_ROUTE("एकल रूट (Single Route)", "Single Route"),
    SINGLE_CLASS("एकल कक्षा (Single Class)", "Single Class"),
    UNASSIGNED_ONLY("अनावंटित (Unassigned)", "Unassigned Only")
}

enum class BusReportSortOption(val labelHi: String, val labelEn: String) {
    CLASS_ORDER("कक्षा क्रम", "Class Order"),
    STOP_ORDER("स्टॉप क्रम", "Stop Order"),
    NAME_AZ("नाम (A–Z)", "Name (A–Z)"),
    SCHOLAR_ROLL_NO("प्रवेश / रोल नं.", "Scholar / Roll No.")
}

data class BusReportAccessScope(
    val canAccess: Boolean,
    val deniedReasonHi: String = "",
    val isFullSchoolAccess: Boolean = false,
    val isTransportCrewScoped: Boolean = false,
    val canUnmaskPhone: Boolean = false,
    val defaultShowFullPhone: Boolean = false,
    val canPrintOrExportPdf: Boolean = false,
    val scopedRoutes: List<BusRoute> = emptyList(),
    val scopedBusStudents: List<Student> = emptyList(),
    val unassignedBusStudents: List<Student> = emptyList(),
    val scopeDescriptionHi: String = ""
)

data class BusReportStudentRow(
    val serialNo: Int,
    val studentId: String,
    val studentName: String,
    val fatherName: String,
    val className: String,
    val section: String,
    val classSectionLabel: String,
    val rollNo: String,
    val scholarNo: String,
    val routeId: String,
    val routeNo: String,
    val busNumber: String,
    val routeName: String,
    val pickupStop: String,
    val stopSequence: Int,
    val rawMobile: String,
    val validTenDigitMobile: String?,
    val maskedMobile: String,
    val isUnassigned: Boolean
) {
    fun displayMobile(showFull: Boolean): String {
        if (rawMobile.isBlank() || rawMobile == "N/A") return "N/A"
        return if (showFull) rawMobile else maskedMobile
    }

    val busAndRouteLabel: String
        get() = when {
            isUnassigned -> "Unassigned"
            busNumber.isNotBlank() && routeName.isNotBlank() && !busNumber.equals(routeName, ignoreCase = true) ->
                "$busNumber • $routeName"
            busNumber.isNotBlank() && routeNo.isNotBlank() ->
                "$busNumber ($routeNo)"
            routeName.isNotBlank() -> routeName
            routeNo.isNotBlank() -> "Route $routeNo"
            else -> "Unassigned"
        }
}

data class BusRouteGroupSummary(
    val routeKey: String,
    val routeId: String,
    val routeNo: String,
    val busNumber: String,
    val routeName: String,
    val driverName: String,
    val driverMobile: String,
    val conductorName: String,
    val conductorMobile: String,
    val inchargeSummary: String,
    val stopCount: Int,
    val stops: List<BusStopOption>,
    val seatCapacity: Int,
    val occupiedCount: Int,
    val isUnassignedBucket: Boolean,
    val active: Boolean,
    val students: List<BusReportStudentRow>
) {
    val capacitySummaryLabel: String
        get() = if (seatCapacity > 0) "$occupiedCount / $seatCapacity सीट" else "$occupiedCount विद्यार्थी"

    val occupancyPercent: Int
        get() = if (seatCapacity > 0) ((occupiedCount * 100f) / seatCapacity).toInt().coerceIn(0, 100) else 0

    val headerTitle: String
        get() = when {
            isUnassignedBucket -> "रूट अनावंटित विद्यार्थी (Unassigned Bus Students)"
            busNumber.isNotBlank() && routeName.isNotBlank() -> "बस $busNumber • $routeName (${routeNo.ifBlank { "-" }})"
            routeName.isNotBlank() -> "$routeName (${routeNo.ifBlank { "-" }})"
            else -> "रूट ${routeNo.ifBlank { "-" }}"
        }
}

data class BusClassGroupSummary(
    val classKey: String,
    val className: String,
    val section: String,
    val classSectionLabel: String,
    val totalStudents: Int,
    val students: List<BusReportStudentRow>
)

data class BusReportFilterState(
    val scope: BusReportFilterScope = BusReportFilterScope.ALL,
    val selectedRouteNo: String = "ALL",
    val selectedClass: String = "ALL",
    val selectedSection: String = "ALL",
    val selectedStop: String = "ALL",
    val searchQuery: String = "",
    val sortOption: BusReportSortOption = BusReportSortOption.CLASS_ORDER
)

data class BusReportKpis(
    val totalActiveRoutes: Int,
    val totalBusStudents: Int,
    val filteredResultCount: Int,
    val unassignedCount: Int
)

data class BusReportSnapshot(
    val access: BusReportAccessScope,
    val kpis: BusReportKpis,
    val filteredRows: List<BusReportStudentRow>,
    val routeGroups: List<BusRouteGroupSummary>,
    val classGroups: List<BusClassGroupSummary>,
    val availableRouteOptions: List<BusRoute>,
    val availableClassOptions: List<String>,
    val availableSectionOptions: List<String>,
    val availableStopOptions: List<String>
)

object BusReportEngine {

    private val MULTI_PHONE_SPLIT_REGEX = Regex("[,;/|\\n]+")
    const val UNASSIGNED_ROUTE_KEY = "__UNASSIGNED__"

    fun resolveAccessScope(
        role: StaffRole,
        permissions: EffectivePermissions,
        currentUserId: String,
        staffProfile: StaffProfile?,
        allStudents: List<Student>,
        scopedStudents: List<Student>,
        accessibleRoutes: List<BusRoute>,
        teacherAccessScope: TeacherClassAccessScope? = null,
        resolvedAcademicDataScope: AcademicDataScopeOverride = AcademicDataScopeOverride.ASSIGNED_ONLY
    ): BusReportAccessScope {
        // Strict privacy rule: Students & Parents can NEVER view Bus Reports (contains other students' mobile numbers)
        if (role.isStudentOrParent || permissions.isStudentOrParent) {
            return BusReportAccessScope(
                canAccess = false,
                deniedReasonHi = "सुरक्षा नियम: विद्यार्थी एवं अभिभावक खातों को बस रिपोर्ट व अन्य विद्यार्थियों के मोबाइल नंबर देखने की अनुमति नहीं है।"
            )
        }

        val uniqueStaffId = staffProfile?.resolvedUniqueId.orEmpty()
        val dedupedRoutes = deduplicateRoutes(accessibleRoutes)

        // Management / Principal / Super Admin / Admin / Vice Principal
        val isManagement = role.isAdminOrPrincipal ||
            permissions.actingAsPrincipal ||
            permissions.isSuperAdminOwner
        if (isManagement) {
            val activeOrAllRoutes = dedupedRoutes
            val routeNosSet = activeOrAllRoutes.map { normalizeKey(it.routeNo) }.filter { it.isNotBlank() }.toSet()
            val busStudents = allStudents.filter { isBusUsingStudent(it, routeNosSet) }
            val unassigned = busStudents.filter { it.busRouteNo.isBlank() }
            return BusReportAccessScope(
                canAccess = true,
                isFullSchoolAccess = true,
                isTransportCrewScoped = false,
                canUnmaskPhone = true,
                defaultShowFullPhone = true,
                canPrintOrExportPdf = true,
                scopedRoutes = activeOrAllRoutes,
                scopedBusStudents = busStudents,
                unassignedBusStudents = unassigned,
                scopeDescriptionHi = "संपूर्ण विद्यालय (सभी रूट व सभी कक्षाएँ)"
            )
        }

        // Dedicated Bus In-Charge (BUS_INCHARGE role)
        if (role == StaffRole.BUS_INCHARGE) {
            val assignedRoutes = dedupedRoutes.filter { route ->
                route.isInchargeTeacher(currentUserId, uniqueStaffId) ||
                    route.isAssignedCrew(currentUserId, uniqueStaffId) ||
                    staffProfile?.assignedBusRoutes.orEmpty().any {
                        it.equals(route.id, ignoreCase = true) || it.equals(route.routeNo, ignoreCase = true)
                    }
            }.ifEmpty {
                // If ViewModel already scoped accessibleBusRoutes, trust that filtered set
                dedupedRoutes
            }
            val assignedRouteNos = assignedRoutes.map { normalizeKey(it.routeNo) }.filter { it.isNotBlank() }.toSet()
            val isSchoolWideIncharge = permissions.canManageBusRoutes &&
                assignedRoutes.size == dedupedRoutes.size &&
                dedupedRoutes.isNotEmpty()

            val busStudents = allStudents.filter { stu ->
                val stuRoute = normalizeKey(stu.busRouteNo)
                (stuRoute.isNotBlank() && stuRoute in assignedRouteNos) ||
                    (isSchoolWideIncharge && stu.transportModeEnum == TransportMode.SCHOOL_BUS && stuRoute.isBlank())
            }
            val unassigned = if (isSchoolWideIncharge) {
                busStudents.filter { it.busRouteNo.isBlank() }
            } else {
                emptyList()
            }
            return BusReportAccessScope(
                canAccess = true,
                isFullSchoolAccess = isSchoolWideIncharge,
                isTransportCrewScoped = !isSchoolWideIncharge,
                canUnmaskPhone = true,
                defaultShowFullPhone = true,
                canPrintOrExportPdf = true,
                scopedRoutes = assignedRoutes,
                scopedBusStudents = busStudents,
                unassignedBusStudents = unassigned,
                scopeDescriptionHi = if (isSchoolWideIncharge) {
                    "बस प्रभारी (सभी सक्रिय रूट)"
                } else {
                    "बस प्रभारी (${assignedRoutes.joinToString(", ") { it.routeNo.ifBlank { it.busNumber } }.ifBlank { "कोई रूट नहीं" }})"
                }
            )
        }

        // Driver / Conductor / Bus Staff — STRICTLY restricted to assigned route(s) only
        if (role.isTransportCrew) {
            val crewRoutes = dedupedRoutes.filter { route ->
                route.isAssignedCrew(currentUserId, uniqueStaffId) ||
                    route.isInchargeTeacher(currentUserId, uniqueStaffId) ||
                    staffProfile?.assignedBusRoutes.orEmpty().any {
                        it.equals(route.id, ignoreCase = true) || it.equals(route.routeNo, ignoreCase = true)
                    }
            }.ifEmpty {
                // ViewModel already scopes `accessibleBusRoutes` for transport crew
                dedupedRoutes
            }
            val crewRouteNos = crewRoutes.map { normalizeKey(it.routeNo) }.filter { it.isNotBlank() }.toSet()
            val busStudents = allStudents.filter { stu ->
                val stuRoute = normalizeKey(stu.busRouteNo)
                stuRoute.isNotBlank() && stuRoute in crewRouteNos
            }
            return BusReportAccessScope(
                canAccess = true,
                isFullSchoolAccess = false,
                isTransportCrewScoped = true,
                canUnmaskPhone = permissions.canSendWhatsApp || crewRoutes.isNotEmpty(),
                defaultShowFullPhone = false,
                canPrintOrExportPdf = true,
                scopedRoutes = crewRoutes,
                scopedBusStudents = busStudents,
                unassignedBusStudents = emptyList(),
                scopeDescriptionHi = "निर्धारित बस रूट: ${crewRoutes.joinToString(", ") { it.routeNo.ifBlank { it.busNumber } }.ifBlank { "आवंटन लंबित" }}"
            )
        }

        // Classroom Teachers / Class Teachers / Wing In-Charge / Counselors / Report Viewer / Computer Operator
        val inchargeTeacherRoutes = dedupedRoutes.filter {
            it.isInchargeTeacher(currentUserId, uniqueStaffId)
        }
        val inchargeRouteNos = inchargeTeacherRoutes.map { normalizeKey(it.routeNo) }.filter { it.isNotBlank() }.toSet()

        val hasExplicitAllClasses = resolvedAcademicDataScope == AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS ||
            role == StaffRole.REPORT_VIEWER ||
            role == StaffRole.COUNSELOR ||
            role == StaffRole.COMPUTER_OPERATOR

        val allowedStudentPool = when {
            hasExplicitAllClasses && inchargeRouteNos.isEmpty() -> scopedStudents.ifEmpty { allStudents }
            inchargeRouteNos.isNotEmpty() -> {
                val baseIds = scopedStudents.map { it.id }.toSet()
                allStudents.filter { stu ->
                    stu.id in baseIds || normalizeKey(stu.busRouteNo) in inchargeRouteNos
                }
            }
            teacherAccessScope != null && teacherAccessScope.isRestrictedToAssignedClasses -> {
                allStudents.filter { stu -> teacherAccessScope.canAccessClass(stu.className, stu.section) }
            }
            else -> scopedStudents
        }

        val allRouteNos = dedupedRoutes.map { normalizeKey(it.routeNo) }.filter { it.isNotBlank() }.toSet()
        val scopedBusStudents = allowedStudentPool.filter { isBusUsingStudent(it, allRouteNos) }
        val visibleRoutes = if (hasExplicitAllClasses) {
            dedupedRoutes
        } else {
            val studentRouteNos = scopedBusStudents.map { normalizeKey(it.busRouteNo) }.filter { it.isNotBlank() }.toSet()
            dedupedRoutes.filter { normalizeKey(it.routeNo) in studentRouteNos || it in inchargeTeacherRoutes }
        }
        val unassigned = scopedBusStudents.filter { it.busRouteNo.isBlank() }
        val canSeeContact = permissions.canSendWhatsApp || inchargeRouteNos.isNotEmpty() ||
            role == StaffRole.CLASS_TEACHER || role == StaffRole.TEACHER || role == StaffRole.WING_INCHARGE

        return BusReportAccessScope(
            canAccess = permissions.canViewReports || role == StaffRole.TEACHER || role == StaffRole.CLASS_TEACHER || inchargeRouteNos.isNotEmpty(),
            deniedReasonHi = "आपके खाते में बस रिपोर्ट देखने की अनुमति सक्रिय नहीं है।",
            isFullSchoolAccess = hasExplicitAllClasses,
            isTransportCrewScoped = false,
            canUnmaskPhone = canSeeContact,
            defaultShowFullPhone = inchargeRouteNos.isNotEmpty(),
            canPrintOrExportPdf = true,
            scopedRoutes = visibleRoutes,
            scopedBusStudents = scopedBusStudents,
            unassignedBusStudents = unassigned,
            scopeDescriptionHi = if (hasExplicitAllClasses) {
                "विद्यालय स्तरीय दृश्य (${role.hindiLabel})"
            } else if (inchargeRouteNos.isNotEmpty()) {
                "आवंटित कक्षाएँ + बस प्रभारी रूट"
            } else {
                "आवंटित कक्षा/सेक्शन के विद्यार्थी"
            }
        )
    }

    fun buildReport(
        access: BusReportAccessScope,
        filters: BusReportFilterState = BusReportFilterState()
    ): BusReportSnapshot {
        if (!access.canAccess) {
            return BusReportSnapshot(
                access = access,
                kpis = BusReportKpis(0, 0, 0, 0),
                filteredRows = emptyList(),
                routeGroups = emptyList(),
                classGroups = emptyList(),
                availableRouteOptions = emptyList(),
                availableClassOptions = emptyList(),
                availableSectionOptions = emptyList(),
                availableStopOptions = emptyList()
            )
        }

        val routeLookup = access.scopedRoutes.associateBy { normalizeKey(it.routeNo) }
        val stopsLookupByRoute = access.scopedRoutes.associate { r ->
            val opts = StudentBusAllocationEngine.extractStopsForRoute(r)
            normalizeKey(r.routeNo) to opts
        }

        // Convert all scoped bus students to normalized rows (before filtering)
        val allRowsUnnumbered = access.scopedBusStudents.map { stu ->
            val normRouteNo = normalizeKey(stu.busRouteNo)
            val matchedRoute = if (normRouteNo.isNotBlank()) routeLookup[normRouteNo] else null
            val isUnassigned = stu.busRouteNo.isBlank()
            val pickupStop = stu.busStopName.trim()
                .ifBlank { stu.villageName.trim() }
                .ifBlank { "Unassigned" }
            val routeStops = stopsLookupByRoute[normRouteNo].orEmpty()
            val matchedStopSeq = routeStops.firstOrNull {
                it.stopName.equals(pickupStop, ignoreCase = true) ||
                    pickupStop.contains(it.stopName, ignoreCase = true) ||
                    it.stopName.contains(pickupStop, ignoreCase = true)
            }?.sequence ?: Int.MAX_VALUE

            val (bestRawPhone, validTenDigit) = resolveBestContactPhone(stu)
            BusReportStudentRow(
                serialNo = 0,
                studentId = stu.id,
                studentName = stu.name.trim().ifBlank { "N/A" },
                fatherName = stu.fatherName.trim().ifBlank { "N/A" },
                className = stu.className.trim().ifBlank { "N/A" },
                section = stu.section.trim(),
                classSectionLabel = if (stu.section.isBlank()) {
                    stu.className.trim().ifBlank { "N/A" }
                } else {
                    "${stu.className.trim()}-${stu.section.trim().uppercase(Locale.US)}"
                },
                rollNo = stu.rollNo.trim().ifBlank { "N/A" },
                scholarNo = stu.scholarNo.trim().ifBlank { stu.rollNo.trim() }.ifBlank { "N/A" },
                routeId = matchedRoute?.id.orEmpty(),
                routeNo = matchedRoute?.routeNo?.trim().orEmpty().ifBlank { stu.busRouteNo.trim() },
                busNumber = matchedRoute?.busNumber?.trim().orEmpty()
                    .ifBlank { matchedRoute?.busId?.trim().orEmpty() }
                    .ifBlank { if (isUnassigned) "Unassigned" else stu.busRouteNo.trim() },
                routeName = matchedRoute?.routeName?.trim().orEmpty()
                    .ifBlank {
                        if (isUnassigned) "Unassigned"
                        else if (stu.busRouteNo.isNotBlank()) "Route ${stu.busRouteNo.trim()}"
                        else "Unassigned"
                    },
                pickupStop = pickupStop,
                stopSequence = matchedStopSeq,
                rawMobile = bestRawPhone,
                validTenDigitMobile = validTenDigit,
                maskedMobile = maskPhoneForDisplay(bestRawPhone),
                isUnassigned = isUnassigned
            )
        }

        val availableClasses = allRowsUnnumbered
            .map { it.className }
            .filter { it.isNotBlank() && it != "N/A" }
            .distinct()
            .sortedWith(compareBy({ classSortOrder(it) }, { it }))

        val classFilteredForSections = if (filters.selectedClass == "ALL") {
            allRowsUnnumbered
        } else {
            allRowsUnnumbered.filter { it.className.equals(filters.selectedClass, ignoreCase = true) }
        }
        val availableSections = classFilteredForSections
            .map { it.section.trim().uppercase(Locale.US) }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

        val routeFilteredForStops = if (filters.selectedRouteNo == "ALL") {
            allRowsUnnumbered
        } else if (filters.selectedRouteNo == UNASSIGNED_ROUTE_KEY) {
            allRowsUnnumbered.filter { it.isUnassigned }
        } else {
            allRowsUnnumbered.filter { normalizeKey(it.routeNo) == normalizeKey(filters.selectedRouteNo) }
        }
        val routeDefinedStops = if (filters.selectedRouteNo != "ALL" && filters.selectedRouteNo != UNASSIGNED_ROUTE_KEY) {
            stopsLookupByRoute[normalizeKey(filters.selectedRouteNo)].orEmpty().map { it.stopName }
        } else {
            access.scopedRoutes.flatMap { stopsLookupByRoute[normalizeKey(it.routeNo)].orEmpty().map { s -> s.stopName } }
        }
        val availableStops = (routeDefinedStops + routeFilteredForStops.map { it.pickupStop })
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals("Unassigned", ignoreCase = true) && !it.equals("N/A", ignoreCase = true) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sorted()

        // Apply active filters
        val query = filters.searchQuery.trim().lowercase(Locale.ROOT)
        val filteredSorted = allRowsUnnumbered.filter { row ->
            val scopeMatch = when (filters.scope) {
                BusReportFilterScope.ALL -> true
                BusReportFilterScope.SINGLE_ROUTE -> {
                    filters.selectedRouteNo == "ALL" ||
                        (filters.selectedRouteNo == UNASSIGNED_ROUTE_KEY && row.isUnassigned) ||
                        normalizeKey(row.routeNo) == normalizeKey(filters.selectedRouteNo)
                }
                BusReportFilterScope.SINGLE_CLASS -> {
                    filters.selectedClass == "ALL" ||
                        row.className.equals(filters.selectedClass, ignoreCase = true)
                }
                BusReportFilterScope.UNASSIGNED_ONLY -> row.isUnassigned
            }
            val routeFilterMatch = when (filters.selectedRouteNo) {
                "ALL" -> true
                UNASSIGNED_ROUTE_KEY -> row.isUnassigned
                else -> normalizeKey(row.routeNo) == normalizeKey(filters.selectedRouteNo)
            }
            val classMatch = filters.selectedClass == "ALL" ||
                row.className.equals(filters.selectedClass, ignoreCase = true)
            val sectionMatch = filters.selectedSection == "ALL" ||
                row.section.equals(filters.selectedSection, ignoreCase = true)
            val stopMatch = filters.selectedStop == "ALL" ||
                row.pickupStop.equals(filters.selectedStop, ignoreCase = true)
            val queryMatch = query.isBlank() ||
                row.studentName.lowercase(Locale.ROOT).contains(query) ||
                row.fatherName.lowercase(Locale.ROOT).contains(query) ||
                row.classSectionLabel.lowercase(Locale.ROOT).contains(query) ||
                row.rawMobile.lowercase(Locale.ROOT).contains(query) ||
                row.routeNo.lowercase(Locale.ROOT).contains(query) ||
                row.routeName.lowercase(Locale.ROOT).contains(query) ||
                row.busNumber.lowercase(Locale.ROOT).contains(query) ||
                row.pickupStop.lowercase(Locale.ROOT).contains(query) ||
                row.scholarNo.lowercase(Locale.ROOT).contains(query) ||
                row.rollNo.lowercase(Locale.ROOT).contains(query)

            scopeMatch && routeFilterMatch && classMatch && sectionMatch && stopMatch && queryMatch
        }.sortedWith(rowComparator(filters.sortOption))
            .mapIndexed { idx, row -> row.copy(serialNo = idx + 1) }

        // Build Route-wise Groups
        val routeGroups = buildRouteGroups(
            scopedRoutes = access.scopedRoutes,
            filteredRows = filteredSorted,
            allRowsUnnumbered = allRowsUnnumbered,
            filters = filters,
            stopsLookupByRoute = stopsLookupByRoute
        )

        // Build Class-wise Groups
        val classGroups = buildClassGroups(filteredSorted)

        val activeRoutesCount = access.scopedRoutes.count { it.active }
            .let { if (it > 0) it else access.scopedRoutes.size }

        val kpis = BusReportKpis(
            totalActiveRoutes = activeRoutesCount,
            totalBusStudents = allRowsUnnumbered.size,
            filteredResultCount = filteredSorted.size,
            unassignedCount = allRowsUnnumbered.count { it.isUnassigned }
        )

        return BusReportSnapshot(
            access = access,
            kpis = kpis,
            filteredRows = filteredSorted,
            routeGroups = routeGroups,
            classGroups = classGroups,
            availableRouteOptions = access.scopedRoutes.sortedBy { naturalRouteSortKey(it.routeNo) },
            availableClassOptions = availableClasses,
            availableSectionOptions = availableSections,
            availableStopOptions = availableStops
        )
    }

    private fun buildRouteGroups(
        scopedRoutes: List<BusRoute>,
        filteredRows: List<BusReportStudentRow>,
        allRowsUnnumbered: List<BusReportStudentRow>,
        filters: BusReportFilterState,
        stopsLookupByRoute: Map<String, List<BusStopOption>>
    ): List<BusRouteGroupSummary> {
        val groupedFiltered = filteredRows.groupBy { row ->
            if (row.isUnassigned) UNASSIGNED_ROUTE_KEY else normalizeKey(row.routeNo)
        }
        val groupedAll = allRowsUnnumbered.groupBy { row ->
            if (row.isUnassigned) UNASSIGNED_ROUTE_KEY else normalizeKey(row.routeNo)
        }

        val hasNarrowStudentFilter = filters.searchQuery.isNotBlank() ||
            filters.selectedClass != "ALL" ||
            filters.selectedSection != "ALL" ||
            filters.selectedStop != "ALL" ||
            filters.scope == BusReportFilterScope.SINGLE_CLASS ||
            filters.scope == BusReportFilterScope.UNASSIGNED_ONLY

        val result = mutableListOf<BusRouteGroupSummary>()
        val coveredKeys = mutableSetOf<String>()

        // 1. Add defined routes matching route filter
        scopedRoutes
            .sortedBy { naturalRouteSortKey(it.routeNo) }
            .forEach { route ->
                val rKey = normalizeKey(route.routeNo)
                if (rKey.isBlank() || rKey in coveredKeys) return@forEach
                if (filters.selectedRouteNo != "ALL" && normalizeKey(filters.selectedRouteNo) != rKey) return@forEach
                if (filters.scope == BusReportFilterScope.UNASSIGNED_ONLY) return@forEach

                coveredKeys.add(rKey)
                val rowsForRoute = groupedFiltered[rKey].orEmpty()
                    .mapIndexed { idx, row -> row.copy(serialNo = idx + 1) }
                if (hasNarrowStudentFilter && rowsForRoute.isEmpty()) return@forEach

                val totalAssignedOnRoute = groupedAll[rKey]?.size ?: 0
                val stops = stopsLookupByRoute[rKey].orEmpty()
                result.add(
                    BusRouteGroupSummary(
                        routeKey = rKey,
                        routeId = route.id,
                        routeNo = route.routeNo.trim(),
                        busNumber = route.busNumber.trim().ifBlank { route.busId.trim() }.ifBlank { "-" },
                        routeName = route.routeName.trim().ifBlank { "Route ${route.routeNo}" },
                        driverName = route.driverName.trim().ifBlank { "N/A" },
                        driverMobile = route.driverMobile.trim(),
                        conductorName = route.conductorName.trim().ifBlank { "N/A" },
                        conductorMobile = route.conductorMobile.trim(),
                        inchargeSummary = route.inchargeTeachersSummary,
                        stopCount = stops.size,
                        stops = stops,
                        seatCapacity = route.busCapacity,
                        occupiedCount = if (hasNarrowStudentFilter) rowsForRoute.size else totalAssignedOnRoute.coerceAtLeast(rowsForRoute.size),
                        isUnassignedBucket = false,
                        active = route.active,
                        students = rowsForRoute
                    )
                )
            }

        // 2. Add any orphan/unlinked route keys found on students (so no bus student is silently dropped)
        groupedFiltered.entries
            .filter { (key, _) -> key != UNASSIGNED_ROUTE_KEY && key !in coveredKeys }
            .sortedBy { naturalRouteSortKey(it.key) }
            .forEach { (key, rows) ->
                val sample = rows.first()
                val renumbered = rows.mapIndexed { idx, r -> r.copy(serialNo = idx + 1) }
                result.add(
                    BusRouteGroupSummary(
                        routeKey = key,
                        routeId = "",
                        routeNo = sample.routeNo,
                        busNumber = sample.busNumber,
                        routeName = "${sample.routeName} (रूट मास्टर में अपंजीकृत)",
                        driverName = "N/A",
                        driverMobile = "",
                        conductorName = "N/A",
                        conductorMobile = "",
                        inchargeSummary = "अनिर्धारित",
                        stopCount = rows.map { it.pickupStop }.filter { it != "Unassigned" }.distinct().size,
                        stops = emptyList(),
                        seatCapacity = 0,
                        occupiedCount = renumbered.size,
                        isUnassignedBucket = false,
                        active = true,
                        students = renumbered
                    )
                )
            }

        // 3. Add Unassigned Bus Students bucket if present in filtered rows
        val unassignedRows = groupedFiltered[UNASSIGNED_ROUTE_KEY].orEmpty()
        if (unassignedRows.isNotEmpty()) {
            val renumbered = unassignedRows.mapIndexed { idx, r -> r.copy(serialNo = idx + 1) }
            result.add(
                BusRouteGroupSummary(
                    routeKey = UNASSIGNED_ROUTE_KEY,
                    routeId = "",
                    routeNo = "Unassigned",
                    busNumber = "Unassigned",
                    routeName = "रूट अनावंटित (Unassigned Route)",
                    driverName = "N/A",
                    driverMobile = "",
                    conductorName = "N/A",
                    conductorMobile = "",
                    inchargeSummary = "अनिर्धारित",
                    stopCount = 0,
                    stops = emptyList(),
                    seatCapacity = 0,
                    occupiedCount = renumbered.size,
                    isUnassignedBucket = true,
                    active = true,
                    students = renumbered
                )
            )
        }

        return result
    }

    private fun buildClassGroups(filteredRows: List<BusReportStudentRow>): List<BusClassGroupSummary> {
        return filteredRows
            .groupBy { row ->
                "${normalizeKey(row.className)}|${normalizeKey(row.section)}"
            }
            .entries
            .sortedWith(
                compareBy(
                    { classSortOrder(it.value.first().className) },
                    { it.value.first().className },
                    { it.value.first().section }
                )
            )
            .map { (key, rows) ->
                val sample = rows.first()
                val renumbered = rows.mapIndexed { idx, r -> r.copy(serialNo = idx + 1) }
                BusClassGroupSummary(
                    classKey = key,
                    className = sample.className,
                    section = sample.section,
                    classSectionLabel = sample.classSectionLabel,
                    totalStudents = renumbered.size,
                    students = renumbered
                )
            }
    }

    fun buildWhatsAppTextSummary(
        schoolName: String,
        activeTab: BusReportViewTab,
        snapshot: BusReportSnapshot,
        filters: BusReportFilterState,
        includePhoneNumbers: Boolean
    ): String {
        val cleanSchool = schoolName.ifBlank { SCHOOL_FULL_NAME_HI }
        return buildString {
            appendLine("🚌 *$cleanSchool*")
            appendLine("*बस परिवहन रिपोर्ट (${activeTab.titleHi} / ${activeTab.titleEn})*")
            appendLine("कुल सक्रिय रूट: ${snapshot.kpis.totalActiveRoutes} | कुल बस विद्यार्थी: ${snapshot.kpis.totalBusStudents} | फ़िल्टर परिणाम: ${snapshot.kpis.filteredResultCount}")
            if (snapshot.kpis.unassignedCount > 0) {
                appendLine("⚠️ रूट अनावंटित विद्यार्थी: ${snapshot.kpis.unassignedCount}")
            }
            if (filters.selectedRouteNo != "ALL" || filters.selectedClass != "ALL" || filters.selectedStop != "ALL") {
                val activeFilters = listOfNotNull(
                    filters.selectedRouteNo.takeIf { it != "ALL" }?.let { "रूट: $it" },
                    filters.selectedClass.takeIf { it != "ALL" }?.let { "कक्षा: $it" },
                    filters.selectedSection.takeIf { it != "ALL" }?.let { "सेक्शन: $it" },
                    filters.selectedStop.takeIf { it != "ALL" }?.let { "स्टॉप: $it" }
                ).joinToString(" | ")
                appendLine("फ़िल्टर: $activeFilters")
            }
            appendLine()

            if (activeTab == BusReportViewTab.ROUTE_WISE) {
                snapshot.routeGroups.forEach { group ->
                    appendLine("• *${group.headerTitle}*: ${group.students.size} विद्यार्थी" +
                        if (group.seatCapacity > 0) " (क्षमता: ${group.students.size}/${group.seatCapacity})" else "")
                    if (group.driverName != "N/A") {
                        appendLine("  चालक: ${group.driverName}${if (group.driverMobile.isNotBlank()) " (${group.driverMobile})" else ""}")
                    }
                    if (group.students.isNotEmpty() && filters.selectedRouteNo != "ALL") {
                        group.students.forEach { s ->
                            val phoneSuffix = if (includePhoneNumbers) " • ${s.displayMobile(true)}" else ""
                            appendLine("  ${s.serialNo}. ${s.studentName} (${s.classSectionLabel}) • ${s.pickupStop}$phoneSuffix")
                        }
                    }
                }
            } else {
                snapshot.classGroups.forEach { clsGroup ->
                    appendLine("• *कक्षा ${clsGroup.classSectionLabel}*: ${clsGroup.totalStudents} बस विद्यार्थी")
                    if (filters.selectedClass != "ALL") {
                        clsGroup.students.forEach { s ->
                            val phoneSuffix = if (includePhoneNumbers) " • ${s.displayMobile(true)}" else ""
                            appendLine("  ${s.serialNo}. ${s.studentName} • ${s.busAndRouteLabel} (${s.pickupStop})$phoneSuffix")
                        }
                    }
                }
            }
            appendLine()
            appendLine("— $SCHOOL_FULL_NAME_EN (100% On-Device Report)")
        }.trim()
    }

    fun resolveBestContactPhone(student: Student): Pair<String, String?> {
        val rawPool = buildList {
            if (student.mobileNumber.isNotBlank()) add(student.mobileNumber)
            if (student.alternateMobile.isNotBlank()) add(student.alternateMobile)
            student.extraPhoneCandidates.forEach { if (it.isNotBlank()) add(it) }
        }
        var firstFallback = ""
        for (raw in rawPool) {
            val parts = raw.split(MULTI_PHONE_SPLIT_REGEX).map { it.trim() }.filter { it.isNotBlank() }
            val candidates = if (parts.isEmpty()) listOf(raw.trim()) else parts
            for (candidate in candidates) {
                if (firstFallback.isBlank() && candidate.any { it.isDigit() }) {
                    firstFallback = candidate
                }
                val wa = CommunicationAndLocationHelper.formatIndianWhatsAppNumber(candidate)
                if (wa != null && wa.length == 12 && wa.startsWith("91")) {
                    val tenDigits = wa.substring(2)
                    return tenDigits to tenDigits
                }
            }
        }
        return firstFallback to null
    }

    fun maskPhoneForDisplay(rawPhone: String): String {
        val trimmed = rawPhone.trim()
        if (trimmed.isBlank() || trimmed.equals("N/A", ignoreCase = true)) return "N/A"
        val digits = trimmed.filter { it.isDigit() }
        return when {
            digits.length >= 10 -> "XXXXXX${digits.takeLast(4)}"
            digits.length >= 5 -> "XXXX${digits.takeLast(digits.length - 4)}"
            else -> "XXXX"
        }
    }

    fun isBusUsingStudent(student: Student, knownRouteNos: Set<String> = emptySet()): Boolean {
        if (student.transportModeEnum == TransportMode.SCHOOL_BUS) return true
        val routeNo = normalizeKey(student.busRouteNo)
        return routeNo.isNotBlank() && (knownRouteNos.isEmpty() || routeNo in knownRouteNos)
    }

    fun classSortOrder(className: String): Int {
        val clean = className.trim()
        if (clean.isBlank()) return 999
        val upper = clean.uppercase(Locale.US)
        val predefinedIdx = SCHOOL_CLASSES.indexOfFirst { it.equals(clean, ignoreCase = true) }
        if (predefinedIdx >= 0) return predefinedIdx
        return when {
            upper.contains("NUR") || upper.contains("PLAY") || upper.contains("BAL") -> -10
            upper.contains("LKG") || upper.contains("KG-1") || upper == "KG1" || upper == "PP1" -> -5
            upper.contains("UKG") || upper.contains("KG-2") || upper == "KG2" || upper == "PP2" -> -3
            else -> {
                val num = Regex("""\d+""").find(clean)?.value?.toIntOrNull()
                if (num != null) 10 + num else 500
            }
        }
    }

    private fun rowComparator(sortOption: BusReportSortOption): Comparator<BusReportStudentRow> = when (sortOption) {
        BusReportSortOption.CLASS_ORDER -> compareBy(
            { classSortOrder(it.className) },
            { it.className.lowercase(Locale.ROOT) },
            { it.section.uppercase(Locale.US) },
            { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE },
            { it.studentName.lowercase(Locale.ROOT) }
        )
        BusReportSortOption.STOP_ORDER -> compareBy(
            { it.stopSequence },
            { it.pickupStop.lowercase(Locale.ROOT) },
            { classSortOrder(it.className) },
            { it.section.uppercase(Locale.US) },
            { it.studentName.lowercase(Locale.ROOT) }
        )
        BusReportSortOption.NAME_AZ -> compareBy(
            { it.studentName.lowercase(Locale.ROOT) },
            { classSortOrder(it.className) },
            { it.section.uppercase(Locale.US) }
        )
        BusReportSortOption.SCHOLAR_ROLL_NO -> compareBy(
            { Regex("""\d+""").find(it.scholarNo)?.value?.toIntOrNull() ?: Int.MAX_VALUE },
            { it.scholarNo.lowercase(Locale.ROOT) },
            { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE },
            { it.studentName.lowercase(Locale.ROOT) }
        )
    }

    private fun deduplicateRoutes(routes: List<BusRoute>): List<BusRoute> {
        val byKey = LinkedHashMap<String, BusRoute>()
        routes.forEach { route ->
            val key = normalizeKey(route.routeNo).ifBlank { route.id }
            val existing = byKey[key]
            if (existing == null || (!existing.active && route.active)) {
                byKey[key] = route
            }
        }
        return byKey.values.toList()
    }

    private fun naturalRouteSortKey(routeNo: String): String {
        val num = Regex("""\d+""").find(routeNo)?.value?.toIntOrNull()
        return if (num != null) {
            "%04d_%s".format(Locale.US, num, routeNo.trim().lowercase(Locale.US))
        } else {
            "9999_${routeNo.trim().lowercase(Locale.US)}"
        }
    }

    private fun normalizeKey(raw: String): String = raw.trim().lowercase(Locale.ROOT)
}
