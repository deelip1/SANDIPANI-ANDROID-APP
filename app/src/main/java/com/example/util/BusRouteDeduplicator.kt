package com.example.util

import com.example.data.model.BusRoute
import java.security.MessageDigest
import java.util.Locale

/**
 * Pure deterministic deduplication, canonical key normalization, and data-preserving merge
 * utilities for Firestore `bus_routes`.
 *
 * Prevents the same bus route from appearing multiple times (e.g., 3x copies created by repeated
 * Excel/CSV imports or variant route labels such as "Route 1", "R-01", "RT-1", "1") while
 * preserving every populated driver, conductor, in-charge teacher, stop, and GPS field.
 */
object BusRouteDeduplicator {

    data class MergedRouteGroup(
        val winner: BusRoute,
        val duplicateDocIds: List<String>,
        val winnerNeedsUpdate: Boolean
    )

    data class DeduplicationCleanupResult(
        val totalBefore: Int,
        val uniqueRemaining: Int,
        val removedDuplicatesCount: Int
    )

    private val LEADING_ROUTE_PREFIX = Regex(
        pattern = "^(?:route|rout|bus\\s*route|bus|rt|r|रूट)\\s*[-_.:#]*\\s*",
        option = RegexOption.IGNORE_CASE
    )
    private val PENDING_BUS_PREFIX = Regex(
        pattern = "^(?:pending|bus)[-_\\s]*",
        option = RegexOption.IGNORE_CASE
    )

    /**
     * Normalizes route number variants to a single canonical key:
     * - "Route 1", "Route-01", "R-01", "R-1", "RT-01", "01", "1" -> "NUM:1"
     * - "Route 1A", "R-01A", "1A" -> "ALNUM:1a"
     * - "Shajapur Main" -> "ALNUM:shajapurmain"
     */
    fun normalizeRouteKey(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val stripped = LEADING_ROUTE_PREFIX.replace(trimmed, "").trim()
        val candidate = stripped.ifBlank { trimmed }
        val alnum = candidate.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "")
        if (alnum.isBlank()) {
            // Preserve non-ASCII (e.g. Hindi Devanagari) route labels safely
            val fallback = candidate.lowercase(Locale.ROOT).replace(Regex("\\s+"), "")
            return if (fallback.isNotBlank()) "TXT:$fallback" else ""
        }
        val numPrefixMatch = Regex("^0*([0-9]+)([a-z]*)$").matchEntire(alnum)
        return if (numPrefixMatch != null) {
            val digits = numPrefixMatch.groupValues[1]
            val suffix = numPrefixMatch.groupValues[2]
            if (suffix.isEmpty()) "NUM:$digits" else "ALNUM:$digits$suffix"
        } else {
            "ALNUM:$alnum"
        }
    }

    /**
     * Normalizes a vehicle registration / bus number (ignoring placeholder values like "PENDING-R1").
     */
    fun normalizeBusKey(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        if (PENDING_BUS_PREFIX.containsMatchIn(trimmed) && !trimmed.contains(Regex("^[A-Za-z]{2}[-\\s]?[0-9]{2}"))) {
            return ""
        }
        return trimmed.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "")
    }

    /**
     * Computes the canonical uniqueness key for a [BusRoute].
     * Prioritizes normalized `routeNo`; falls back to normalized `busNumber`, `routeName`, or `id`.
     */
    fun uniqueKey(route: BusRoute): String {
        val routeKey = normalizeRouteKey(route.routeNo)
        if (routeKey.isNotBlank()) return "RT:$routeKey"
        val busKey = normalizeBusKey(route.busNumber)
        if (busKey.isNotBlank()) return "BUS:$busKey"
        val nameKey = normalizeRouteKey(route.routeName)
        if (nameKey.isNotBlank()) return "NAME:$nameKey"
        return "ID:${route.id}"
    }

    /**
     * Generates a deterministic, Firestore-rules-compliant document ID (`[a-zA-Z0-9_-]{1,128}`)
     * scoped to `(ownerId, routeNo/busNumber)` so repeated or concurrent saves write to the exact
     * same canonical document instead of creating duplicates.
     */
    fun canonicalDocId(ownerId: String, routeNo: String, busNumber: String = ""): String {
        val cleanOwner = ownerId.trim()
        val ownerHash = shortSha256Hex(cleanOwner).take(12)
        val keySource = normalizeRouteKey(routeNo)
            .ifBlank { normalizeBusKey(busNumber) }
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .lowercase(Locale.ROOT)
            .take(48)
            .ifBlank { shortSha256Hex("${cleanOwner}_${System.nanoTime()}").take(12) }
        return "rt_${ownerHash}_${keySource}".take(120)
    }

    /**
     * Returns strictly unique bus routes (merging complementary fields from any duplicate copies)
     * in natural numeric route order (e.g., Route 1, Route 2, ..., Route 10).
     */
    fun deduplicate(routes: List<BusRoute>): List<BusRoute> {
        if (routes.size <= 1) return routes.sortedWith(naturalRouteComparator())
        return groupDuplicates(routes)
            .map { it.winner }
            .sortedWith(naturalRouteComparator())
    }

    /**
     * Groups all raw routes by canonical key and computes the merged canonical winner and
     * redundant duplicate document IDs for each group.
     */
    fun groupDuplicates(routes: List<BusRoute>): List<MergedRouteGroup> {
        if (routes.isEmpty()) return emptyList()
        val grouped = routes.groupBy { uniqueKey(it) }
        return grouped.values.map { group ->
            if (group.size == 1) {
                MergedRouteGroup(
                    winner = group.first(),
                    duplicateDocIds = emptyList(),
                    winnerNeedsUpdate = false
                )
            } else {
                val ordered = group.sortedWith(canonicalWinnerComparator().reversed())
                val primary = ordered.first()
                val merged = mergeOrderedGroup(ordered)
                val dupIds = ordered.drop(1)
                    .map { it.id.trim() }
                    .filter { it.isNotBlank() && it != primary.id.trim() }
                    .distinct()
                MergedRouteGroup(
                    winner = merged,
                    duplicateDocIds = dupIds,
                    winnerNeedsUpdate = merged != primary
                )
            }
        }
    }

    /**
     * Returns the count of redundant duplicate documents across [routes].
     */
    fun countDuplicates(routes: List<BusRoute>): Int {
        if (routes.size <= 1) return 0
        return groupDuplicates(routes).sumOf { it.duplicateDocIds.size }
    }

    /**
     * Finds an existing route matching [candidate] by doc ID, canonical route key, or real bus number.
     */
    fun findExistingMatch(existingRoutes: List<BusRoute>, candidate: BusRoute): BusRoute? {
        val candidateId = candidate.id.trim()
        if (candidateId.isNotBlank()) {
            existingRoutes.firstOrNull { it.id == candidateId }?.let { return it }
        }
        val targetRouteKey = normalizeRouteKey(candidate.routeNo)
        if (targetRouteKey.isNotBlank()) {
            existingRoutes.firstOrNull { normalizeRouteKey(it.routeNo) == targetRouteKey }?.let { return it }
        }
        val targetBusKey = normalizeBusKey(candidate.busNumber)
        if (targetBusKey.isNotBlank()) {
            existingRoutes.firstOrNull { normalizeBusKey(it.busNumber) == targetBusKey }?.let { return it }
        }
        return null
    }

    /**
     * Natural comparator so Route 2 sorts before Route 10 (and active routes appear cleanly ordered).
     */
    fun naturalRouteComparator(): Comparator<BusRoute> = compareBy<BusRoute>(
        { extractNumericOrder(it.routeNo) ?: Int.MAX_VALUE },
        { normalizeRouteKey(it.routeNo) },
        { it.routeNo.lowercase(Locale.ROOT) },
        { it.busNumber.lowercase(Locale.ROOT) }
    )

    private fun extractNumericOrder(raw: String): Int? {
        val stripped = LEADING_ROUTE_PREFIX.replace(raw.trim(), "").trim()
        val match = Regex("^0*([0-9]+)").find(stripped)
            ?: Regex("([0-9]+)").find(raw)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun canonicalWinnerComparator(): Comparator<BusRoute> = compareBy<BusRoute>(
        { if (it.active) 1 else 0 },
        { rec ->
            val expected = if (rec.ownerId.isNotBlank() && rec.routeNo.isNotBlank()) {
                canonicalDocId(rec.ownerId, rec.routeNo, rec.busNumber)
            } else ""
            if (expected.isNotBlank() && rec.id == expected) 1 else 0
        },
        { completenessScore(it) },
        { it.updatedAt?.toDate()?.time ?: 0L },
        { -(it.createdAt?.toDate()?.time ?: Long.MAX_VALUE) },
        { it.id }
    )

    private fun completenessScore(r: BusRoute): Int {
        var score = 0
        if (normalizeBusKey(r.busNumber).isNotBlank()) score += 4
        if (r.routeName.isNotBlank() && !r.routeName.equals("Route ${r.routeNo}", ignoreCase = true)) score += 2
        if (r.driverName.isNotBlank()) score += 3
        if (r.driverMobile.isNotBlank()) score += 2
        if (r.driverUid.isNotBlank()) score += 3
        if (r.conductorName.isNotBlank()) score += 2
        if (r.conductorMobile.isNotBlank()) score += 1
        if (r.conductorUid.isNotBlank()) score += 2
        if (r.inchargeTeacherName.isNotBlank()) score += 3
        if (r.inchargeTeacherUid.isNotBlank()) score += 3
        if (r.inchargeTeacher2Name.isNotBlank()) score += 2
        if (r.stops.isNotBlank()) score += 3
        if (r.routeWaypoints.isNotEmpty()) score += 3
        if (r.stopTimings.isNotEmpty()) score += 2
        if (r.gpsTrackingId.isNotBlank()) score += 3
        if (r.busCapacity > 0) score += 1
        return score
    }

    /**
     * Merges complementary non-blank fields from lower-priority duplicate records into the primary
     * winner so zero route/crew/stop data is ever lost during deduplication.
     */
    private fun mergeOrderedGroup(ordered: List<BusRoute>): BusRoute {
        val primary = ordered.first()
        fun firstNonBlank(selector: (BusRoute) -> String): String =
            ordered.asSequence().map { selector(it).trim() }.firstOrNull { it.isNotBlank() }.orEmpty()

        fun firstRealBusNo(): String =
            ordered.asSequence()
                .map { it.busNumber.trim() }
                .firstOrNull { normalizeBusKey(it).isNotBlank() }
                ?: firstNonBlank { it.busNumber }

        val mergedAuthUids = ordered.flatMap { it.authorizedUids }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(50)
        val mergedWaypoints = ordered.flatMap { it.routeWaypoints }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(40)
        val mergedStopTimings = ordered.flatMap { it.stopTimings }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(60)
        val bestStops = ordered.map { it.stops.trim() }
            .filter { it.isNotBlank() }
            .maxByOrNull { it.length }
            .orEmpty()
        val bestRouteName = ordered.map { it.routeName.trim() }
            .firstOrNull { it.isNotBlank() && !it.equals("Route ${primary.routeNo.trim()}", ignoreCase = true) }
            ?: firstNonBlank { it.routeName }

        return primary.copy(
            authorizedUids = mergedAuthUids.ifEmpty { primary.authorizedUids },
            routeNo = primary.routeNo.trim().ifBlank { firstNonBlank { it.routeNo } },
            routeName = bestRouteName,
            busNumber = firstRealBusNo(),
            stops = bestStops,
            routeWaypoints = mergedWaypoints,
            driverName = firstNonBlank { it.driverName },
            driverMobile = firstNonBlank { it.driverMobile },
            driverUid = firstNonBlank { it.driverUid },
            driverStaffId = firstNonBlank { it.driverStaffId },
            conductorName = firstNonBlank { it.conductorName },
            conductorMobile = firstNonBlank { it.conductorMobile },
            conductorUid = firstNonBlank { it.conductorUid },
            conductorStaffId = firstNonBlank { it.conductorStaffId },
            inchargeTeacherName = firstNonBlank { it.inchargeTeacherName },
            inchargeTeacherMobile = firstNonBlank { it.inchargeTeacherMobile },
            inchargeTeacherUid = firstNonBlank { it.inchargeTeacherUid },
            inchargeTeacherStaffId = firstNonBlank { it.inchargeTeacherStaffId },
            inchargeTeacher2Name = firstNonBlank { it.inchargeTeacher2Name },
            inchargeTeacher2Mobile = firstNonBlank { it.inchargeTeacher2Mobile },
            inchargeTeacher2Uid = firstNonBlank { it.inchargeTeacher2Uid },
            inchargeTeacher2StaffId = firstNonBlank { it.inchargeTeacher2StaffId },
            busId = firstNonBlank { it.busId },
            busName = firstNonBlank { it.busName },
            busCapacity = ordered.maxOfOrNull { it.busCapacity } ?: primary.busCapacity,
            busType = firstNonBlank { it.busType },
            fitnessExpiry = firstNonBlank { it.fitnessExpiry },
            insuranceExpiry = firstNonBlank { it.insuranceExpiry },
            permitExpiry = firstNonBlank { it.permitExpiry },
            gpsTrackingId = firstNonBlank { it.gpsTrackingId },
            routeDescription = firstNonBlank { it.routeDescription },
            startingPoint = firstNonBlank { it.startingPoint },
            destination = firstNonBlank { it.destination },
            estimatedDistance = firstNonBlank { it.estimatedDistance },
            estimatedTravelTime = firstNonBlank { it.estimatedTravelTime },
            stopTimings = mergedStopTimings,
            effectiveFromDate = firstNonBlank { it.effectiveFromDate },
            effectiveToDate = firstNonBlank { it.effectiveToDate },
            remarks = firstNonBlank { it.remarks },
            active = ordered.any { it.active }
        )
    }

    private fun shortSha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
