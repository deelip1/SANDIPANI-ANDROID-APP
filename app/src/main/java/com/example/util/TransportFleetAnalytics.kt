package com.example.util

import com.example.data.model.BusRoute
import com.example.data.model.StaffCategory
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.Student
import com.example.data.model.TransportMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class TransportFleetAnalytics(
    val totalBuses: Int = 0,
    val activeBuses: Int = 0,
    val inactiveBuses: Int = 0,
    val totalRoutes: Int = 0,
    val totalBusStops: Int = 0,
    val activeDrivers: Int = 0,
    val activeConductors: Int = 0,
    val studentsUsingTransport: Int = 0,
    val studentsNotUsingTransport: Int = 0,
    val busesWithoutDriver: Int = 0,
    val busesWithoutConductor: Int = 0,
    val incompleteOrConflictingMappings: Int = 0,
    val expiringDocumentsCount: Int = 0,
    val expiringAlerts: List<String> = emptyList(),
    val conflictAlerts: List<String> = emptyList(),
    val routeIdsWithConflicts: Set<String> = emptySet(),
    val routeIdsWithExpiringDocs: Set<String> = emptySet()
)

/**
 * Computes real-time Transportation Dashboard KPIs, incomplete/conflicting mapping alerts,
 * and expiring vehicle document / driving licence warnings (within 30 days or already expired)
 * strictly in Asia/Kolkata timezone.
 */
object TransportFleetAnalyticsEngine {

    private val IST = TimeZone.getTimeZone("Asia/Kolkata")
    private const val THIRTY_DAYS_MILLIS = 30L * 24L * 60L * 60L * 1000L

    fun compute(
        routes: List<BusRoute>,
        students: List<Student>,
        staffRecords: List<StaffRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): TransportFleetAnalytics {
        val activeRoutes = routes.filter { it.active }
        val inactiveRoutes = routes.filterNot { it.active }

        val uniqueBuses = routes
            .map { it.busNumber.trim().uppercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .distinct()
        val activeBusCount = activeRoutes
            .map { it.busNumber.trim().uppercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val inactiveBusCount = (uniqueBuses.size - activeBusCount).coerceAtLeast(inactiveRoutes.size)

        val totalStops = routes.sumOf { route ->
            when {
                route.stopTimings.isNotEmpty() -> route.stopTimings.size
                route.routeWaypoints.isNotEmpty() -> route.routeWaypoints.size
                route.stops.isNotBlank() -> route.stops.split(",", ";", "->").count { it.trim().isNotBlank() }
                else -> 0
            }
        }

        val staffDriversActive = staffRecords.count {
            it.role.equals(StaffRole.DRIVER.name, ignoreCase = true) &&
                it.status.equals(StaffServiceStatus.ACTIVE.name, ignoreCase = true)
        }
        val routeDriversDistinct = activeRoutes
            .map { it.driverName.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val activeDrivers = maxOf(staffDriversActive, routeDriversDistinct)

        val staffConductorsActive = staffRecords.count {
            it.role.equals(StaffRole.CONDUCTOR.name, ignoreCase = true) &&
                it.status.equals(StaffServiceStatus.ACTIVE.name, ignoreCase = true)
        }
        val routeConductorsDistinct = activeRoutes
            .map { it.conductorName.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val activeConductors = maxOf(staffConductorsActive, routeConductorsDistinct)

        val studentsUsing = students.count {
            it.busRouteNo.isNotBlank() || it.transportMode.equals(TransportMode.SCHOOL_BUS.name, ignoreCase = true)
        }
        val studentsNotUsing = (students.size - studentsUsing).coerceAtLeast(0)

        val busesWithoutDriver = activeRoutes.count { it.driverName.isBlank() }
        val busesWithoutConductor = activeRoutes.count { it.conductorName.isBlank() }

        val conflictAlerts = mutableListOf<String>()
        val conflictRouteIds = mutableSetOf<String>()

        // Detect conflicting active bus registration numbers mapped to >1 active route
        activeRoutes
            .filter { it.busNumber.isNotBlank() && !it.busNumber.startsWith("PENDING-", ignoreCase = true) }
            .groupBy { it.busNumber.trim().uppercase(Locale.ROOT) }
            .filter { it.value.size > 1 }
            .forEach { (busNo, group) ->
                conflictAlerts.add(
                    "बस '$busNo' एक से अधिक सक्रिय रूट (${group.joinToString(", ") { it.routeNo }}) पर मैप है।"
                )
                group.forEach { conflictRouteIds.add(it.id.ifBlank { it.routeNo }) }
            }

        // Detect conflicting active driver assigned to >1 active route
        activeRoutes
            .filter { it.driverName.isNotBlank() }
            .groupBy { (it.driverMobile.filter { c -> c.isDigit() }.takeLast(10).ifBlank { it.driverName.trim().lowercase(Locale.ROOT) }) }
            .filter { it.value.size > 1 }
            .forEach { (_, group) ->
                val drv = group.first().driverName
                conflictAlerts.add(
                    "चालक '$drv' एक साथ ${group.size} सक्रिय रूट (${group.joinToString(", ") { it.routeNo }}) पर आवंटित हैं।"
                )
                group.forEach { conflictRouteIds.add(it.id.ifBlank { it.routeNo }) }
            }

        // Incomplete active routes (missing driver, bus number pending, or no stops)
        activeRoutes.forEach { r ->
            val missing = mutableListOf<String>()
            if (r.busNumber.isBlank() || r.busNumber.startsWith("PENDING-", ignoreCase = true)) missing.add("बस नंबर")
            if (r.driverName.isBlank()) missing.add("चालक")
            if (r.stops.isBlank() && r.routeWaypoints.isEmpty()) missing.add("स्टॉप")
            if (missing.isNotEmpty()) {
                conflictRouteIds.add(r.id.ifBlank { r.routeNo })
                conflictAlerts.add("रूट '${r.routeNo}': अधूरी मैपिंग (${missing.joinToString(", ")} नहीं है)।")
            }
        }

        // Expiring vehicle documents (Fitness, Insurance, Permit) & Driver Licences within 30 days
        val expiringAlerts = mutableListOf<String>()
        val expiringRouteIds = mutableSetOf<String>()

        routes.forEach { route ->
            val checks = listOf(
                "फिटनेस प्रमाणपत्र" to route.fitnessExpiry,
                "बीमा (Insurance)" to route.insuranceExpiry,
                "परमिट (Permit)" to route.permitExpiry
            )
            checks.forEach { (label, rawDate) ->
                val expiryMillis = parseFlexibleDateMillis(rawDate) ?: return@forEach
                val diff = expiryMillis - nowMillis
                if (diff <= THIRTY_DAYS_MILLIS) {
                    expiringRouteIds.add(route.id.ifBlank { route.routeNo })
                    val statusTag = if (diff < 0L) "समाप्त (Expired)" else "30 दिनों में समाप्त"
                    expiringAlerts.add("${route.busNumber} (${route.routeNo}) — $label $statusTag: $rawDate")
                }
            }
        }

        staffRecords
            .filter {
                it.staffCategory.equals(StaffCategory.TRANSPORT.name, ignoreCase = true) ||
                    it.role.equals(StaffRole.DRIVER.name, ignoreCase = true)
            }
            .forEach { drv ->
                val expMatch = Regex("Exp:\\s*([0-9]{2,4}[-/][0-9]{2}[-/][0-9]{2,4})").find(drv.qualification)
                val rawDate = expMatch?.groupValues?.getOrNull(1).orEmpty()
                val expiryMillis = parseFlexibleDateMillis(rawDate) ?: return@forEach
                val diff = expiryMillis - nowMillis
                if (diff <= THIRTY_DAYS_MILLIS) {
                    val statusTag = if (diff < 0L) "समाप्त (Expired)" else "30 दिनों में समाप्त"
                    expiringAlerts.add("चालक ${drv.fullName} — ड्राइविंग लाइसेंस $statusTag: $rawDate")
                }
            }

        val computedTotalBuses = if (uniqueBuses.isNotEmpty()) uniqueBuses.size else routes.size
        val computedActiveBuses = if (uniqueBuses.isNotEmpty()) activeBusCount else activeRoutes.size
        val computedInactiveBuses = (computedTotalBuses - computedActiveBuses).coerceAtLeast(0)

        return TransportFleetAnalytics(
            totalBuses = computedTotalBuses,
            activeBuses = computedActiveBuses,
            inactiveBuses = computedInactiveBuses,
            totalRoutes = routes.size,
            totalBusStops = totalStops,
            activeDrivers = activeDrivers,
            activeConductors = activeConductors,
            studentsUsingTransport = studentsUsing,
            studentsNotUsingTransport = studentsNotUsing,
            busesWithoutDriver = busesWithoutDriver,
            busesWithoutConductor = busesWithoutConductor,
            incompleteOrConflictingMappings = conflictRouteIds.size,
            expiringDocumentsCount = expiringAlerts.size,
            expiringAlerts = expiringAlerts,
            conflictAlerts = conflictAlerts,
            routeIdsWithConflicts = conflictRouteIds,
            routeIdsWithExpiringDocs = expiringRouteIds
        )
    }

    internal fun parseFlexibleDateMillis(raw: String): Long? {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return null
        val patterns = listOf("yyyy-MM-dd", "dd-MM-yyyy", "dd/MM/yyyy", "yyyy/MM/dd")
        for (pattern in patterns) {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                timeZone = IST
            }
            val parsed: Date? = runCatching { sdf.parse(cleaned) }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }
}
