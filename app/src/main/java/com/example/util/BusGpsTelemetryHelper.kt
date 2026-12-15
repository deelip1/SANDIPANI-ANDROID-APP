package com.example.util

import com.example.data.model.BusLiveLocation
import com.example.data.model.GpsTrackingMode
import com.example.data.model.RouteWaypoint
import kotlin.math.ceil
import kotlin.math.max

/**
 * Real-time movement classification derived from live bus GPS telemetry and route stops.
 */
enum class BusMovementStatus(
    val hindiLabel: String,
    val englishLabel: String
) {
    MOVING("चल रही है", "Moving"),
    STOPPED_AT_STOP("स्टॉप पर रुकी है", "Stopped at Stop"),
    IDLE("खड़ी / प्रतीक्षारत", "Idle"),
    OFFLINE("ऑफ़लाइन / अंतिम लोकेशन", "Offline");
}

data class StopEtaEstimate(
    val stopLabel: String,
    val distanceKm: Double,
    val etaMinutes: Int,
    val isNearbyStop: Boolean
)

data class UserBusProximityInfo(
    val distanceToBusKm: Double,
    val etaMinutes: Int,
    val isBusApproaching: Boolean,
    val nearestStopLabel: String?,
    val distanceToNearestStopKm: Double?
)

/**
 * Pure Kotlin telemetry & ETA helper for Live Bus GPS Tracking, Stop-by-Stop ETA calculation,
 * Opt-in User-to-Bus proximity alerts, and Bus GPS device onboarding validation.
 */
object BusGpsTelemetryHelper {

    const val LIVE_FRESHNESS_MS = 15L * 60_000L
    const val DEFAULT_BUS_AVG_SPEED_KMH = 26.0
    const val PROXIMITY_ALERT_THRESHOLD_KM = 1.0
    const val STOP_RADIUS_KM = 0.15

    fun resolveMovementStatus(
        liveLocation: BusLiveLocation?,
        waypoints: List<RouteWaypoint>,
        nowMillis: Long = System.currentTimeMillis()
    ): BusMovementStatus {
        if (liveLocation == null || liveLocation.capturedAtMillis <= 0L) return BusMovementStatus.OFFLINE
        val ageMs = nowMillis - liveLocation.capturedAtMillis
        if (ageMs < 0L || ageMs > LIVE_FRESHNESS_MS) return BusMovementStatus.OFFLINE
        if (liveLocation.speedKmh >= 5.0) return BusMovementStatus.MOVING
        val nearStop = waypoints.any { wp ->
            CommunicationAndLocationHelper.calculateDistanceKm(
                liveLocation.latitude,
                liveLocation.longitude,
                wp.latitude,
                wp.longitude
            ) <= STOP_RADIUS_KM
        }
        return if (nearStop) BusMovementStatus.STOPPED_AT_STOP else BusMovementStatus.IDLE
    }

    fun computeStopEtas(
        liveLocation: BusLiveLocation?,
        waypoints: List<RouteWaypoint>,
        fallbackSpeedKmh: Double = DEFAULT_BUS_AVG_SPEED_KMH
    ): List<StopEtaEstimate> {
        if (liveLocation == null || waypoints.isEmpty()) return emptyList()
        val effectiveSpeed = if (liveLocation.speedKmh >= 8.0) liveLocation.speedKmh else fallbackSpeedKmh
        return waypoints.map { wp ->
            val distKm = CommunicationAndLocationHelper.calculateDistanceKm(
                liveLocation.latitude,
                liveLocation.longitude,
                wp.latitude,
                wp.longitude
            )
            val isNear = distKm <= STOP_RADIUS_KM
            val etaMins = if (isNear) 0 else max(1, ceil((distKm / effectiveSpeed) * 60.0).toInt())
            StopEtaEstimate(
                stopLabel = wp.label,
                distanceKm = distKm,
                etaMinutes = etaMins,
                isNearbyStop = isNear
            )
        }
    }

    fun computeUserBusProximity(
        userLat: Double,
        userLng: Double,
        liveLocation: BusLiveLocation,
        waypoints: List<RouteWaypoint> = emptyList(),
        proximityThresholdKm: Double = PROXIMITY_ALERT_THRESHOLD_KM
    ): UserBusProximityInfo {
        val distToBus = CommunicationAndLocationHelper.calculateDistanceKm(
            userLat,
            userLng,
            liveLocation.latitude,
            liveLocation.longitude
        )
        val effectiveSpeed = if (liveLocation.speedKmh >= 8.0) liveLocation.speedKmh else DEFAULT_BUS_AVG_SPEED_KMH
        val etaMinutes = if (distToBus <= 0.12) 0 else max(1, ceil((distToBus / effectiveSpeed) * 60.0).toInt())
        val nearestStop = waypoints.minByOrNull { wp ->
            CommunicationAndLocationHelper.calculateDistanceKm(userLat, userLng, wp.latitude, wp.longitude)
        }
        val distToStop = nearestStop?.let {
            CommunicationAndLocationHelper.calculateDistanceKm(userLat, userLng, it.latitude, it.longitude)
        }
        return UserBusProximityInfo(
            distanceToBusKm = distToBus,
            etaMinutes = etaMinutes,
            isBusApproaching = distToBus <= proximityThresholdKm,
            nearestStopLabel = nearestStop?.label,
            distanceToNearestStopKm = distToStop
        )
    }

    fun estimateSignalStrengthLabel(accuracyMeters: Double): String = when {
        accuracyMeters <= 0.0 -> "उत्कृष्ट (Excellent • Verified)"
        accuracyMeters <= 25.0 -> "उत्कृष्ट (Excellent • ±${accuracyMeters.toInt()}m)"
        accuracyMeters <= 80.0 -> "अच्छा (Good • ±${accuracyMeters.toInt()}m)"
        else -> "सामान्य (Fair • ±${accuracyMeters.toInt()}m)"
    }

    /**
     * Validates GPS device onboarding parameters before saving to Firestore.
     * Returns null when valid, or a clear bilingual validation error message.
     */
    fun validateDeviceOnboarding(
        deviceIdOrImei: String,
        simOrProvider: String,
        trackingMode: GpsTrackingMode,
        webhookOrApiEndpoint: String
    ): String? {
        val cleanId = deviceIdOrImei.trim()
        if (cleanId.length < 4) {
            return "कृपया मान्य GPS डिवाइस ID / IMEI दर्ज करें (कम से कम 4 अक्षर)।"
        }
        if (cleanId.length > 64) {
            return "GPS डिवाइस ID / IMEI 64 अक्षरों से अधिक नहीं हो सकता।"
        }
        val cleanEndpoint = webhookOrApiEndpoint.trim()
        if (trackingMode == GpsTrackingMode.HARDWARE_GPS_API && cleanEndpoint.isNotBlank()) {
            val validScheme = cleanEndpoint.startsWith("https://", ignoreCase = true) ||
                cleanEndpoint.startsWith("http://", ignoreCase = true)
            if (!validScheme) {
                return "कृपया मान्य Webhook/API URL दर्ज करें (https://...)"
            }
        }
        if (simOrProvider.trim().length > 80) {
            return "SIM / प्रोवाइडर विवरण 80 अक्षरों से कम होना चाहिए।"
        }
        return null
    }
}
