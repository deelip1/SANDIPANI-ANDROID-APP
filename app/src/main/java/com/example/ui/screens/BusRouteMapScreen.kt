package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonPinCircle
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Switch
import com.example.data.model.BusGpsDevice
import com.example.data.model.BusLiveLocation
import com.example.data.model.BusRoute
import com.example.data.model.GpsTrackingMode
import com.example.data.model.RouteWaypoint
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.ui.components.BusGpsConnectedCelebrationDialog
import com.example.ui.components.BusGpsOnboardingDialog
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.LocalAppThemeOption
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.BusGpsTelemetryHelper
import com.example.util.BusMovementStatus
import com.example.util.CommunicationAndLocationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object BusMapRouteHelper {

    const val LIVE_FRESHNESS_THRESHOLD_MS = 15 * 60_000L

    fun isMapsApiKeyConfigured(rawKey: String?): Boolean {
        val trimmed = rawKey?.trim().orEmpty()
        if (trimmed.length < 20) return false
        if (trimmed.equals("YOUR_GOOGLE_MAPS_API_KEY", ignoreCase = true)) return false
        if (trimmed.startsWith("YOUR_", ignoreCase = true)) return false
        if (trimmed.contains("DEFAULT_VALUE", ignoreCase = true)) return false
        return true
    }

    fun encodeWaypoint(label: String, latitude: Double, longitude: Double): String {
        val safeLabel = label.replace("|", " ").trim().ifBlank { "स्टॉप" }.take(60)
        return String.format(Locale.US, "%s|%.6f|%.6f", safeLabel, latitude, longitude)
    }

    fun parseWaypoints(rawList: List<String>): List<RouteWaypoint> {
        return rawList.mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size < 3) return@mapNotNull null
            val label = parts[0].trim().ifBlank { "स्टॉप" }
            val lat = parts[1].trim().toDoubleOrNull() ?: return@mapNotNull null
            val lng = parts[2].trim().toDoubleOrNull() ?: return@mapNotNull null
            if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return@mapNotNull null
            RouteWaypoint(label = label, latitude = lat, longitude = lng)
        }
    }

    fun calculateRoutePathDistanceKm(
        waypoints: List<RouteWaypoint>,
        includeSchoolOrigin: Boolean = true
    ): Double {
        if (waypoints.isEmpty()) return 0.0
        val points = buildList {
            if (includeSchoolOrigin) {
                add(
                    CommunicationAndLocationHelper.SCHOOL_LATITUDE to
                        CommunicationAndLocationHelper.SCHOOL_LONGITUDE
                )
            }
            waypoints.forEach { add(it.latitude to it.longitude) }
        }
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 0 until points.lastIndex) {
            val (lat1, lng1) = points[i]
            val (lat2, lng2) = points[i + 1]
            total += CommunicationAndLocationHelper.calculateDistanceKm(lat1, lng1, lat2, lng2)
        }
        return total
    }

    fun isLocationFresh(
        capturedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        thresholdMs: Long = LIVE_FRESHNESS_THRESHOLD_MS
    ): Boolean {
        if (capturedAtMillis <= 0L) return false
        return (nowMillis - capturedAtMillis) in 0L..thresholdMs
    }

    fun formatLastUpdatedAgo(
        capturedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (capturedAtMillis <= 0L) return "कोई GPS अपडेट नहीं"
        val diffSec = ((nowMillis - capturedAtMillis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "अभी लाइव (Live)"
            diffSec < 3600L -> "${diffSec / 60L} मिनट पहले"
            diffSec < 86400L -> "${diffSec / 3600L} घंटे पहले"
            else -> "${diffSec / 86400L} दिन पहले"
        }
    }

    fun routePaletteIndex(routeIdOrNo: String, paletteSize: Int): Int {
        if (paletteSize <= 0) return 0
        return abs(routeIdOrNo.hashCode()) % paletteSize
    }
}

private enum class OsmMapLayer(val label: String) {
    STREET("Street Map"),
    TOPO("Terrain / Topo")
}

private val ROUTE_POLYLINE_COLORS = listOf(
    RoyalIndigo,
    SaffronGold,
    EmeraldPresent,
    CrimsonAbsent,
    RoyalIndigoDark,
    AmberLeave
)

private fun createBadgeMarkerDrawable(
    context: Context,
    badgeText: String,
    fillColorArgb: Int
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val radiusPx = (16f * density).toInt().coerceAtLeast(24)
    val diameter = radiusPx * 2
    val pointerHeight = (8f * density).toInt().coerceAtLeast(10)
    val bitmap = Bitmap.createBitmap(diameter + 6, diameter + pointerHeight + 6, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val cx = (diameter + 6) / 2f
    val cy = radiusPx + 3f

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColorArgb
        style = Paint.Style.FILL
    }

    // Drop pointer triangle
    val pointerPath = android.graphics.Path().apply {
        moveTo(cx - radiusPx * 0.45f, cy + radiusPx * 0.6f)
        lineTo(cx + radiusPx * 0.45f, cy + radiusPx * 0.6f)
        lineTo(cx, cy + radiusPx + pointerHeight.toFloat())
        close()
    }
    canvas.drawPath(pointerPath, borderPaint)
    canvas.drawCircle(cx, cy, radiusPx + 2f, borderPaint)
    canvas.drawCircle(cx, cy, radiusPx - 1.5f, fillPaint)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = (if (badgeText.length <= 2) 12f else 9.5f) * density
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val bounds = Rect()
    val shortLabel = badgeText.take(4)
    textPaint.getTextBounds(shortLabel, 0, shortLabel.length, bounds)
    canvas.drawText(shortLabel, cx, cy + bounds.height() / 2f - 1f, textPaint)

    return BitmapDrawable(context.resources, bitmap)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusRouteMapScreen(
    routes: List<BusRoute>,
    liveLocations: List<BusLiveLocation>,
    students: List<Student>,
    effectiveRole: StaffRole,
    canManageRoutes: Boolean,
    canBroadcastLocation: Boolean,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onPublishLiveLocation: (
        route: BusRoute,
        latitude: Double,
        longitude: Double,
        speedKmh: Double,
        bearing: Double,
        accuracyMeters: Double,
        statusNote: String
    ) -> Unit,
    onSaveRouteWaypoints: (route: BusRoute, waypoints: List<String>, onDone: (Boolean) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    gpsDevices: List<BusGpsDevice> = emptyList(),
    onConnectBusGpsDevice: (
        route: BusRoute,
        deviceIdOrImei: String,
        simOrProvider: String,
        trackingMode: GpsTrackingMode,
        webhookOrApiEndpoint: String,
        active: Boolean,
        verifiedLat: Double,
        verifiedLng: Double,
        accuracyMeters: Double,
        onVerified: (BusGpsDevice?) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, done -> done(null) },
    onNotifyBusUsersGpsActive: (BusGpsDevice) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    // Initialize osmdroid configuration with app cache directory (zero storage permissions, zero API key!)
    remember(context) {
        val cfg = Configuration.getInstance()
        cfg.userAgentValue = context.packageName
        val baseDir = File(context.cacheDir, "osmdroid").apply { mkdirs() }
        val tileDir = File(baseDir, "tiles").apply { mkdirs() }
        cfg.osmdroidBasePath = baseDir
        cfg.osmdroidTileCache = tileDir
        true
    }

    val schoolGeoPoint = remember {
        GeoPoint(
            CommunicationAndLocationHelper.SCHOOL_LATITUDE,
            CommunicationAndLocationHelper.SCHOOL_LONGITUDE
        )
    }

    var selectedRouteId by remember { mutableStateOf<String?>(null) } // null = All Routes
    var selectedLayer by remember { mutableStateOf(OsmMapLayer.STREET) }
    var isEditingWaypoints by remember { mutableStateOf(false) }
    val draftWaypoints = remember { mutableStateListOf<RouteWaypoint>() }
    var pendingMapTapPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var pendingStopLabelInput by remember { mutableStateOf("") }

    var broadcastRouteId by remember(routes) { mutableStateOf(routes.firstOrNull()?.id.orEmpty()) }
    var broadcastNote by remember { mutableStateOf("") }
    var isFetchingGps by remember { mutableStateOf(false) }
    var gpsActionPurpose by remember { mutableStateOf("BROADCAST") }

    // Bus GPS Device Onboarding & Celebration Confirmation Modal states
    var showGpsOnboardingDialog by remember { mutableStateOf(false) }
    var onboardingInitialRouteId by remember { mutableStateOf<String?>(null) }
    var connectedCelebrationDevice by remember { mutableStateOf<BusGpsDevice?>(null) }

    // Opt-in User Live GPS Tracking (foreground-only while screen is active; 0 background location permission)
    var userGpsTrackingEnabled by remember { mutableStateOf(false) }
    var userGeoPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var userGpsAccuracyMeters by remember { mutableStateOf<Double?>(null) }

    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    // Manage osmdroid MapView lifecycle cleanly
    DisposableEffect(lifecycleOwner, mapViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapViewRef?.onPause()
        }
    }

    val liveByRouteId = remember(liveLocations) {
        liveLocations.associateBy { it.routeId.ifBlank { it.id } }
    }
    val gpsDeviceByRouteId = remember(gpsDevices) {
        gpsDevices.associateBy { it.routeId.ifBlank { it.id } }
    }
    val selectedRoute = remember(routes, selectedRouteId) {
        routes.firstOrNull { it.id == selectedRouteId }
    }
    val visibleRoutes = remember(routes, selectedRouteId) {
        if (selectedRouteId == null) routes else routes.filter { it.id == selectedRouteId }
    }
    val liveOnlineCount = remember(liveLocations) {
        val now = System.currentTimeMillis()
        liveLocations.count { BusMapRouteHelper.isLocationFresh(it.capturedAtMillis, now) }
    }
    val mappedPathsCount = remember(routes) {
        routes.count { BusMapRouteHelper.parseWaypoints(it.routeWaypoints).isNotEmpty() }
    }

    // Focus route for User-to-Bus proximity & ETA display
    val proximityTargetRoute = remember(selectedRoute, visibleRoutes, liveByRouteId) {
        selectedRoute
            ?: visibleRoutes.firstOrNull { liveByRouteId[it.id] != null }
            ?: visibleRoutes.firstOrNull()
    }
    val userProximityInfo = remember(userGeoPoint, proximityTargetRoute, liveByRouteId) {
        val pt = userGeoPoint ?: return@remember null
        val rt = proximityTargetRoute ?: return@remember null
        val live = liveByRouteId[rt.id] ?: return@remember null
        BusGpsTelemetryHelper.computeUserBusProximity(
            userLat = pt.latitude,
            userLng = pt.longitude,
            liveLocation = live,
            waypoints = BusMapRouteHelper.parseWaypoints(rt.routeWaypoints)
        )
    }

    fun animateCameraTo(point: GeoPoint, zoom: Double = 15.0) {
        mapViewRef?.controller?.animateTo(point, zoom, 500L)
    }

    // Periodic foreground-only refresh for Opt-In User Live GPS Tracking
    LaunchedEffect(userGpsTrackingEnabled) {
        if (!userGpsTrackingEnabled) {
            userGeoPoint = null
            userGpsAccuracyMeters = null
            return@LaunchedEffect
        }
        while (userGpsTrackingEnabled) {
            val res = CommunicationAndLocationHelper.fetchCurrentDeviceLocation(context)
            res.onSuccess { reading ->
                userGeoPoint = GeoPoint(reading.latitude, reading.longitude)
                userGpsAccuracyMeters = reading.accuracyMeters
            }
            delay(15_000L)
        }
    }

    LaunchedEffect(selectedRouteId, isEditingWaypoints) {
        if (isEditingWaypoints) {
            val target = routes.firstOrNull { it.id == selectedRouteId }
            draftWaypoints.clear()
            if (target != null) {
                draftWaypoints.addAll(BusMapRouteHelper.parseWaypoints(target.routeWaypoints))
            }
        }
    }

    fun executeGpsCapture() {
        if (gpsActionPurpose == "USER_SELF_TRACK") {
            userGpsTrackingEnabled = true
            scope.launch {
                isFetchingGps = true
                val res = CommunicationAndLocationHelper.fetchCurrentDeviceLocation(context)
                isFetchingGps = false
                res.onSuccess { reading ->
                    val pt = GeoPoint(reading.latitude, reading.longitude)
                    userGeoPoint = pt
                    userGpsAccuracyMeters = reading.accuracyMeters
                    animateCameraTo(pt, 15.2)
                    onShowMessage("आपकी लाइव GPS लोकेशन मैप पर सक्रिय हो गई है।")
                }.onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "आपकी GPS लोकेशन प्राप्त नहीं हो सकी।")
                }
            }
            return
        }
        val targetRoute = if (gpsActionPurpose == "ADD_WAYPOINT") {
            selectedRoute
        } else {
            routes.firstOrNull { it.id == broadcastRouteId } ?: selectedRoute ?: routes.firstOrNull()
        }
        if (targetRoute == null) {
            onShowMessage("पहले कम से कम 1 बस रूट चुनें या जोड़ें।")
            return
        }
        scope.launch {
            isFetchingGps = true
            val result = CommunicationAndLocationHelper.fetchCurrentDeviceLocation(context)
            isFetchingGps = false
            result.onSuccess { reading ->
                if (gpsActionPurpose == "ADD_WAYPOINT") {
                    val stopName = "स्टॉप #${draftWaypoints.size + 1}"
                    draftWaypoints.add(
                        RouteWaypoint(
                            label = stopName,
                            latitude = reading.latitude,
                            longitude = reading.longitude
                        )
                    )
                    onShowMessage("वर्तमान GPS बिंदु '$stopName' मार्ग में जोड़ा गया। अब 'पथ सेव करें' दबाएँ।")
                    animateCameraTo(GeoPoint(reading.latitude, reading.longitude), 15.5)
                } else {
                    onPublishLiveLocation(
                        targetRoute,
                        reading.latitude,
                        reading.longitude,
                        reading.speedKmh,
                        reading.bearing,
                        reading.accuracyMeters,
                        broadcastNote.trim().ifBlank { "रूट ${targetRoute.routeNo} सक्रिय संचालन" }
                    )
                    broadcastNote = ""
                    animateCameraTo(GeoPoint(reading.latitude, reading.longitude), 15.5)
                }
            }.onFailure { err ->
                onShowMessage(err.localizedMessage ?: "GPS लोकेशन प्राप्त नहीं हो सकी।")
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            executeGpsCapture()
        } else {
            if (gpsActionPurpose == "USER_SELF_TRACK") {
                userGpsTrackingEnabled = false
            }
            onShowMessage("लाइव GPS लोकेशन के लिए Location अनुमति आवश्यक है।")
        }
    }

    fun requestGpsAndRun(purpose: String) {
        gpsActionPurpose = purpose
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            executeGpsCapture()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Bus GPS Device Onboarding Dialog
    if (showGpsOnboardingDialog && canManageRoutes) {
        BusGpsOnboardingDialog(
            routes = routes,
            existingDevicesByRouteId = gpsDeviceByRouteId,
            initialRouteId = onboardingInitialRouteId ?: selectedRouteId ?: routes.firstOrNull()?.id,
            isBusy = isBusy || isFetchingGps,
            onDismiss = { showGpsOnboardingDialog = false },
            onConnectAndVerify = { route, deviceId, simProvider, mode, webhook, active ->
                scope.launch {
                    isFetchingGps = true
                    val hasLocPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED ||
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                    val liveFix = if (hasLocPerm) {
                        CommunicationAndLocationHelper.fetchCurrentDeviceLocation(context).getOrNull()
                    } else null
                    isFetchingGps = false

                    val existingLive = liveByRouteId[route.id]
                    val firstStop = BusMapRouteHelper.parseWaypoints(route.routeWaypoints).firstOrNull()
                    val resolvedLat = liveFix?.latitude
                        ?: existingLive?.latitude
                        ?: firstStop?.latitude
                        ?: CommunicationAndLocationHelper.SCHOOL_LATITUDE
                    val resolvedLng = liveFix?.longitude
                        ?: existingLive?.longitude
                        ?: firstStop?.longitude
                        ?: CommunicationAndLocationHelper.SCHOOL_LONGITUDE
                    val resolvedAcc = liveFix?.accuracyMeters ?: existingLive?.accuracyMeters ?: 12.0

                    onConnectBusGpsDevice(
                        route,
                        deviceId,
                        simProvider,
                        mode,
                        webhook,
                        active,
                        resolvedLat,
                        resolvedLng,
                        resolvedAcc
                    ) { verifiedDevice ->
                        showGpsOnboardingDialog = false
                        if (verifiedDevice != null && verifiedDevice.active) {
                            connectedCelebrationDevice = verifiedDevice
                            selectedRouteId = verifiedDevice.routeId
                            animateCameraTo(GeoPoint(verifiedDevice.lastLatitude, verifiedDevice.lastLongitude), 15.2)
                        }
                    }
                }
            }
        )
    }

    // Celebratory GPS Device Connected & Actively Working Modal
    connectedCelebrationDevice?.let { verified ->
        val busStudentCount = remember(students, verified.routeNo) {
            students.count { it.busRouteNo.equals(verified.routeNo, ignoreCase = true) }
        }
        BusGpsConnectedCelebrationDialog(
            device = verified,
            assignedStudentCount = busStudentCount,
            onNotifyStudentsAndParents = {
                onNotifyBusUsersGpsActive(verified)
                connectedCelebrationDevice = null
            },
            onViewOnLiveMap = {
                selectedRouteId = verified.routeId
                animateCameraTo(GeoPoint(verified.lastLatitude, verified.lastLongitude), 15.5)
                connectedCelebrationDevice = null
            },
            onDismiss = { connectedCelebrationDevice = null }
        )
    }

    // Dialog to name a map-tapped route waypoint
    pendingMapTapPoint?.let { tapped ->
        AlertDialog(
            onDismissRequest = { pendingMapTapPoint = null },
            title = { Text("नया बस स्टॉप जोड़ें (Add Stop Waypoint)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "GPS: %.5f, %.5f",
                            tapped.latitude,
                            tapped.longitude
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = pendingStopLabelInput,
                        onValueChange = { pendingStopLabelInput = it },
                        label = { Text("स्टॉप का नाम (जैसे: बस स्टैंड, टंकी चौराहा)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("waypoint_label_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val label = pendingStopLabelInput.trim()
                            .ifBlank { "स्टॉप #${draftWaypoints.size + 1}" }
                        draftWaypoints.add(
                            RouteWaypoint(
                                label = label,
                                latitude = tapped.latitude,
                                longitude = tapped.longitude
                            )
                        )
                        pendingStopLabelInput = ""
                        pendingMapTapPoint = null
                    },
                    modifier = Modifier.testTag("confirm_add_waypoint_button")
                ) {
                    Text("जोड़ें (Add)")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingMapTapPoint = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "बस रूट व लाइव लोकेशन मैप",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Free OpenStreetMap • ${routes.size} रूट • $liveOnlineCount लाइव बसें",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("bus_map_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "वापस जाएँ"
                        )
                    }
                },
                actions = {
                    if (canManageRoutes && routes.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onboardingInitialRouteId = selectedRouteId ?: routes.firstOrNull()?.id
                                showGpsOnboardingDialog = true
                            },
                            modifier = Modifier.testTag("bus_map_add_gps_device_action")
                        ) {
                            Icon(
                                Icons.Default.Router,
                                contentDescription = "बस GPS डिवाइस जोड़ें / सक्रिय करें"
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            selectedLayer = if (selectedLayer == OsmMapLayer.STREET) {
                                OsmMapLayer.TOPO
                            } else {
                                OsmMapLayer.STREET
                            }
                        },
                        modifier = Modifier.testTag("bus_map_type_toggle")
                    ) {
                        Icon(
                            Icons.Default.Layers,
                            contentDescription = "मैप लेयर बदलें"
                        )
                    }
                    IconButton(
                        onClick = { animateCameraTo(schoolGeoPoint, 14.0) },
                        modifier = Modifier.testTag("bus_map_recenter_school")
                    ) {
                        Icon(
                            Icons.Default.School,
                            contentDescription = "विद्यालय कैंपस पर केंद्रित करें"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Live Fleet KPI Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .background(
                            brush = Brush.horizontalGradient(listOf(RoyalIndigoDark, RoyalIndigo)),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MapKpiItem(
                            value = "${routes.count { it.active }}/${routes.size}",
                            label = "सक्रिय बसें",
                            modifier = Modifier.weight(1f)
                        )
                        MapKpiItem(
                            value = "$liveOnlineCount",
                            label = "लाइव GPS",
                            accentColor = EmeraldPresentContainer,
                            modifier = Modifier.weight(1f)
                        )
                        MapKpiItem(
                            value = "$mappedPathsCount",
                            label = "मैप्ड मार्ग",
                            accentColor = SaffronContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 2. Route Filter Chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedRouteId == null,
                            onClick = {
                                selectedRouteId = null
                                isEditingWaypoints = false
                                animateCameraTo(schoolGeoPoint, 13.8)
                            },
                            label = { Text("सभी रूट (${routes.size})") },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.DirectionsBus,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("bus_map_filter_all")
                        )
                    }
                    items(routes, key = { it.id }) { route ->
                        val live = liveByRouteId[route.id]
                        val isFresh = live != null && BusMapRouteHelper.isLocationFresh(live.capturedAtMillis)
                        FilterChip(
                            selected = selectedRouteId == route.id,
                            onClick = {
                                selectedRouteId = route.id
                                broadcastRouteId = route.id
                                val focusTarget = when {
                                    live != null -> GeoPoint(live.latitude, live.longitude)
                                    BusMapRouteHelper.parseWaypoints(route.routeWaypoints).isNotEmpty() -> {
                                        val first = BusMapRouteHelper.parseWaypoints(route.routeWaypoints).first()
                                        GeoPoint(first.latitude, first.longitude)
                                    }
                                    else -> schoolGeoPoint
                                }
                                animateCameraTo(focusTarget, 15.0)
                            },
                            label = { Text("${route.routeNo} • ${route.busNumber}") },
                            leadingIcon = if (isFresh) {
                                {
                                    Surface(
                                        color = EmeraldPresent,
                                        shape = CircleShape,
                                        modifier = Modifier.size(8.dp)
                                    ) {}
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("bus_map_filter_${route.id}")
                        )
                    }
                }
            }

            // 3. Free Zero-API-Key Interactive OpenStreetMap Viewport
            item {
                val draftSnapshot = draftWaypoints.toList()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("bus_route_osm_map_card"),
                    shape = RoundedCornerShape(22.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                        ) {
                            AndroidView(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("bus_route_osm_map"),
                                factory = { ctx ->
                                    MapView(ctx).apply {
                                        setTileSource(TileSourceFactory.MAPNIK)
                                        setMultiTouchControls(true)
                                        zoomController.setVisibility(
                                            CustomZoomButtonsController.Visibility.NEVER
                                        )
                                        controller.setZoom(14.0)
                                        controller.setCenter(schoolGeoPoint)
                                        mapViewRef = this
                                    }
                                },
                                update = { mapView ->
                                    mapViewRef = mapView

                                    // Switch tile source when layer changes
                                    val desiredSource = when (selectedLayer) {
                                        OsmMapLayer.STREET -> TileSourceFactory.MAPNIK
                                        OsmMapLayer.TOPO -> TileSourceFactory.OpenTopo
                                    }
                                    if (mapView.tileProvider.tileSource.name() != desiredSource.name()) {
                                        mapView.setTileSource(desiredSource)
                                    }

                                    // Rebuild overlays cleanly for current routes, waypoints, and live bus pins
                                    mapView.overlays.clear()

                                    // Tap listener for Admin route waypoint plotting
                                    mapView.overlays.add(
                                        MapEventsOverlay(object : MapEventsReceiver {
                                            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                                                if (isEditingWaypoints && canManageRoutes && selectedRoute != null) {
                                                    pendingStopLabelInput = ""
                                                    pendingMapTapPoint = p
                                                    return true
                                                }
                                                return false
                                            }

                                            override fun longPressHelper(p: GeoPoint): Boolean = false
                                        })
                                    )

                                    // Draw route polylines first (underneath pins)
                                    visibleRoutes.forEach { route ->
                                        val isCurrentEditing = isEditingWaypoints && selectedRoute?.id == route.id
                                        val waypoints = if (isCurrentEditing) {
                                            draftSnapshot
                                        } else {
                                            BusMapRouteHelper.parseWaypoints(route.routeWaypoints)
                                        }
                                        val routeColor = ROUTE_POLYLINE_COLORS[
                                            BusMapRouteHelper.routePaletteIndex(
                                                route.id.ifBlank { route.routeNo },
                                                ROUTE_POLYLINE_COLORS.size
                                            )
                                        ]

                                        if (waypoints.isNotEmpty()) {
                                            val polyPoints = buildList {
                                                add(schoolGeoPoint)
                                                waypoints.forEach { wp ->
                                                    add(GeoPoint(wp.latitude, wp.longitude))
                                                }
                                            }
                                            val polyline = Polyline(mapView).apply {
                                                setPoints(polyPoints)
                                                outlinePaint.color = routeColor.toArgb()
                                                outlinePaint.strokeWidth =
                                                    if (selectedRouteId == route.id) 12f else 8f
                                                title = "रूट ${route.routeNo} (${route.busNumber})"
                                            }
                                            mapView.overlays.add(polyline)

                                            // Show numbered waypoint stop pins when editing or focused
                                            if (selectedRouteId == route.id || visibleRoutes.size == 1) {
                                                waypoints.forEachIndexed { idx, wp ->
                                                    val stopMarker = Marker(mapView).apply {
                                                        position = GeoPoint(wp.latitude, wp.longitude)
                                                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                                        title = "${idx + 1}. ${wp.label}"
                                                        snippet = "रूट ${route.routeNo} • बस ${route.busNumber}"
                                                        icon = createBadgeMarkerDrawable(
                                                            mapView.context,
                                                            "${idx + 1}",
                                                            routeColor.toArgb()
                                                        )
                                                    }
                                                    mapView.overlays.add(stopMarker)
                                                }
                                            }
                                        }
                                    }

                                    // School Campus Origin Marker
                                    val schoolMarker = Marker(mapView).apply {
                                        position = schoolGeoPoint
                                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                        title = "सांदीपनि विद्यालय शाजापुर (कैंपस)"
                                        snippet = "विद्यालय प्रारंभ बिंदु • 23.4273, 76.2730"
                                        icon = createBadgeMarkerDrawable(
                                            mapView.context,
                                            "SCH",
                                            CrimsonAbsent.toArgb()
                                        )
                                    }
                                    mapView.overlays.add(schoolMarker)

                                    // Live Bus Markers (real GPS from Firestore bus_live_locations)
                                    visibleRoutes.forEach { route ->
                                        val live = liveByRouteId[route.id] ?: return@forEach
                                        val isFresh = BusMapRouteHelper.isLocationFresh(live.capturedAtMillis)
                                        val agoText = BusMapRouteHelper.formatLastUpdatedAgo(live.capturedAtMillis)
                                        val speedLabel = String.format(Locale.US, "%.0f km/h", live.speedKmh)
                                        val busMarker = Marker(mapView).apply {
                                            position = GeoPoint(live.latitude, live.longitude)
                                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                            title = "🚌 ${live.busNumber} (${live.routeNo})"
                                            snippet = buildString {
                                                if (live.driverName.isNotBlank()) append("${live.driverName} • ")
                                                append("$speedLabel • $agoText")
                                                if (live.statusNote.isNotBlank()) append(" • ${live.statusNote}")
                                            }
                                            icon = createBadgeMarkerDrawable(
                                                mapView.context,
                                                "BUS",
                                                if (isFresh) EmeraldPresent.toArgb() else SaffronGold.toArgb()
                                            )
                                        }
                                        mapView.overlays.add(busMarker)
                                    }

                                    // Opt-in User Live GPS Marker ("YOU")
                                    userGeoPoint?.let { uPt ->
                                        val userMarker = Marker(mapView).apply {
                                            position = uPt
                                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                            title = "📍 आपकी लाइव लोकेशन (YOU)"
                                            snippet = userProximityInfo?.let { info ->
                                                String.format(
                                                    Locale.US,
                                                    "बस से दूरी: %.2f km • अनुमानित समय: ~%d मिनट",
                                                    info.distanceToBusKm,
                                                    info.etaMinutes
                                                )
                                            } ?: "लाइव उपयोगकर्ता GPS सक्रिय"
                                            icon = createBadgeMarkerDrawable(
                                                mapView.context,
                                                "YOU",
                                                Color(0xFF0284C7).toArgb()
                                            )
                                        }
                                        mapView.overlays.add(userMarker)
                                    }

                                    mapView.invalidate()
                                }
                            )

                            // Top-left Status / Edit Hint Pill
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(12.dp),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = if (isEditingWaypoints && selectedRoute != null) {
                                        "📍 मैप पर टैप कर रूट ${selectedRoute.routeNo} के स्टॉप जोड़ें (${draftWaypoints.size})"
                                    } else {
                                        "OpenStreetMap • ${selectedLayer.label} • No API Key Needed"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isEditingWaypoints) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

                            // Bottom-right Zoom Controls (48dp accessible touch targets)
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilledTonalIconButton(
                                    onClick = { mapViewRef?.controller?.zoomIn() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("bus_map_zoom_in")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "ज़ूम इन")
                                }
                                FilledTonalIconButton(
                                    onClick = { mapViewRef?.controller?.zoomOut() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("bus_map_zoom_out")
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "ज़ूम आउट")
                                }
                            }
                        }

                        // Map Legend & Admin Waypoint Path Editor Bar
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                MapLegendPill("विद्यालय", CrimsonAbsent)
                                MapLegendPill("लाइव बस", EmeraldPresent)
                                MapLegendPill("आप (YOU)", Color(0xFF0284C7))
                                MapLegendPill("रूट स्टॉप", RoyalIndigo)
                            }

                            if (canManageRoutes && routes.isNotEmpty() && !isEditingWaypoints) {
                                Button(
                                    onClick = {
                                        onboardingInitialRouteId = selectedRouteId ?: routes.firstOrNull()?.id
                                        showGpsOnboardingDialog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("bus_map_open_gps_onboarding_button")
                                ) {
                                    Icon(Icons.Default.Router, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "बस GPS डिवाइस जोड़ें / लाइव जाँच करें (${gpsDevices.count { it.isActivelyWorking }}/${routes.size} सक्रिय)",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (canManageRoutes) {
                                if (!isEditingWaypoints) {
                                    FilledTonalButton(
                                        onClick = {
                                            val target = selectedRoute ?: routes.firstOrNull()
                                            if (target == null) {
                                                onShowMessage("रूट पथ जोड़ने से पहले एक बस रूट बनाएँ।")
                                            } else {
                                                selectedRouteId = target.id
                                                draftWaypoints.clear()
                                                draftWaypoints.addAll(
                                                    BusMapRouteHelper.parseWaypoints(target.routeWaypoints)
                                                )
                                                isEditingWaypoints = true
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("bus_map_start_edit_waypoints_button")
                                    ) {
                                        Icon(
                                            Icons.Default.EditLocationAlt,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (selectedRoute != null) {
                                                "रूट ${selectedRoute.routeNo} का GPS मार्ग संपादित करें (Edit Path)"
                                            } else {
                                                "रूट पथ / स्टॉप GPS मैप पर प्लॉट करें (Plot Route Path)"
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else if (selectedRoute != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            val pathKm = BusMapRouteHelper.calculateRoutePathDistanceKm(
                                                draftWaypoints.toList()
                                            )
                                            Text(
                                                text = "मार्ग संपादन: ${selectedRoute.routeNo} (${draftWaypoints.size} स्टॉप • ${String.format(Locale.US, "%.1f km", pathKm)})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { requestGpsAndRun("ADD_WAYPOINT") },
                                                    enabled = !isFetchingGps && !isBusy,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("bus_map_add_current_gps_waypoint")
                                                ) {
                                                    Icon(
                                                        Icons.Default.AddLocationAlt,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("मेरा GPS जोड़ें", maxLines = 1)
                                                }
                                                FilledTonalIconButton(
                                                    onClick = {
                                                        if (draftWaypoints.isNotEmpty()) {
                                                            draftWaypoints.removeAt(draftWaypoints.lastIndex)
                                                        }
                                                    },
                                                    enabled = draftWaypoints.isNotEmpty(),
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("bus_map_undo_waypoint")
                                                ) {
                                                    Icon(Icons.Default.Undo, contentDescription = "अंतिम स्टॉप हटाएँ")
                                                }
                                                FilledTonalIconButton(
                                                    onClick = { draftWaypoints.clear() },
                                                    enabled = draftWaypoints.isNotEmpty(),
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("bus_map_clear_waypoints")
                                                ) {
                                                    Icon(Icons.Default.DeleteSweep, contentDescription = "सभी स्टॉप साफ करें")
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { isEditingWaypoints = false },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("bus_map_cancel_waypoints")
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("रद्द करें")
                                                }
                                                Button(
                                                    onClick = {
                                                        val encoded = draftWaypoints.map {
                                                            BusMapRouteHelper.encodeWaypoint(
                                                                it.label,
                                                                it.latitude,
                                                                it.longitude
                                                            )
                                                        }
                                                        onSaveRouteWaypoints(selectedRoute, encoded) { ok ->
                                                            if (ok) isEditingWaypoints = false
                                                        }
                                                    },
                                                    enabled = !isBusy,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("bus_map_save_waypoints_button")
                                                ) {
                                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("पथ सेव करें")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3B. Opt-In User Live GPS Tracking & Bus Proximity / ETA Card (Students, Parents, Staff)
            item {
                val isDark = LocalAppThemeOption.current.isDark
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("user_opt_in_gps_tracking_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (userGpsTrackingEnabled) Color(0xFF0284C7).copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (userGpsTrackingEnabled) {
                                        Color(0xFF0284C7).copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.PersonPinCircle,
                                            contentDescription = "मेरी लाइव लोकेशन",
                                            tint = if (userGpsTrackingEnabled) Color(0xFF0284C7) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "मेरी लाइव लोकेशन व बस दूरी (My Live GPS)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (userGpsTrackingEnabled) {
                                            "सक्रिय • मैप पर आपकी नीली पिन (YOU) और बस से सटीक दूरी दिख रही है"
                                        } else {
                                            "वैकल्पिक: चालू करने पर आपकी लोकेशन, बस से दूरी और ETA दिखेगा"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = userGpsTrackingEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        requestGpsAndRun("USER_SELF_TRACK")
                                    } else {
                                        userGpsTrackingEnabled = false
                                        userGeoPoint = null
                                        userGpsAccuracyMeters = null
                                    }
                                },
                                modifier = Modifier.testTag("user_gps_tracking_switch")
                            )
                        }

                        if (userGpsTrackingEnabled && userProximityInfo != null && proximityTargetRoute != null) {
                            if (userProximityInfo.isBusApproaching) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDark) MaterialTheme.colorScheme.tertiaryContainer else EmeraldPresentContainer,
                                    border = BorderStroke(1.2.dp, if (isDark) MaterialTheme.colorScheme.tertiary else EmeraldPresent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bus_proximity_alert_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = null,
                                            tint = if (isDark) MaterialTheme.colorScheme.tertiary else EmeraldPresent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = String.format(
                                                Locale.US,
                                                "🚌 बस %s आपके बहुत नज़दीक है! (%.2f km • ~%d मिनट में पहुँच रही है)",
                                                proximityTargetRoute.busNumber,
                                                userProximityInfo.distanceToBusKm,
                                                userProximityInfo.etaMinutes
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDark) MaterialTheme.colorScheme.onTertiaryContainer else OnEmeraldPresentContainer
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "आपसे बस %s (%s) की दूरी: %.2f km • अनुमानित ETA: ~%d मिनट",
                                            proximityTargetRoute.busNumber,
                                            proximityTargetRoute.routeNo,
                                            userProximityInfo.distanceToBusKm,
                                            userProximityInfo.etaMinutes
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (userProximityInfo.nearestStopLabel != null && userProximityInfo.distanceToNearestStopKm != null) {
                                        Text(
                                            text = String.format(
                                                Locale.US,
                                                "नज़दीकी पिकअप स्टॉप: %s (आपसे %.2f km)",
                                                userProximityInfo.nearestStopLabel,
                                                userProximityInfo.distanceToNearestStopKm
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else if (userGpsTrackingEnabled && userGeoPoint != null) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "आपकी लोकेशन कैप्चर हुई: %.5f, %.5f (±%.0fm) — बस का लाइव GPS आते ही दूरी व ETA दिखेगा।",
                                    userGeoPoint!!.latitude,
                                    userGeoPoint!!.longitude,
                                    userGpsAccuracyMeters ?: 0.0
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 4. Real-Time Bus GPS Broadcast Card (Admin / Driver / Conductor / Bus In-Charge Teacher)
            if (canBroadcastLocation && routes.isNotEmpty()) {
                item {
                    val activeBroadcastRoute = routes.firstOrNull { it.id == broadcastRouteId }
                        ?: selectedRoute ?: routes.first()
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.GpsFixed,
                                    contentDescription = null,
                                    tint = EmeraldPresent
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "लाइव बस GPS लोकेशन ब्रॉडकास्ट करें",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "चयनित बस: ${activeBroadcastRoute.busNumber} (${activeBroadcastRoute.routeNo}) • ${effectiveRole.hindiLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (routes.size > 1) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(routes, key = { "bcast_${it.id}" }) { rt ->
                                        FilterChip(
                                            selected = rt.id == activeBroadcastRoute.id,
                                            onClick = { broadcastRouteId = rt.id },
                                            label = { Text(rt.routeNo) }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = broadcastNote,
                                onValueChange = { broadcastNote = it },
                                label = { Text("स्थिति नोट (जैसे: बस स्टैंड से रवाना, विद्यालय पहुँची)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bus_live_status_note_input")
                            )

                            Button(
                                onClick = { requestGpsAndRun("BROADCAST") },
                                enabled = !isFetchingGps && !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("broadcast_live_bus_gps_button")
                            ) {
                                if (isFetchingGps || isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("वास्तविक GPS कैप्चर हो रहा है...")
                                } else {
                                    Icon(Icons.Default.MyLocation, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("असली GPS से बस लोकेशन अपडेट करें (Update Live GPS)")
                                }
                            }
                        }
                    }
                }
            }

            // 5. Section Header for Fleet & Routes Live Cards
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "बस फ्लीट व लाइव स्थिति (${visibleRoutes.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Firestore Real-Time",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPresent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (visibleRoutes.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.DirectionsBus,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "अभी कोई बस रूट पंजीकृत नहीं है",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "एडमिन पैनल या 'बस रूट प्रबंधन' से रूट जोड़ने के बाद उनके मार्ग और लाइव GPS यहाँ दिखाई देंगे।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(visibleRoutes, key = { "fleet_${it.id}" }) { route ->
                    val live = liveByRouteId[route.id]
                    val gpsDevice = gpsDeviceByRouteId[route.id]
                    val routeWaypoints = remember(route.routeWaypoints) {
                        BusMapRouteHelper.parseWaypoints(route.routeWaypoints)
                    }
                    val assignedStudentCount = remember(students, route.routeNo) {
                        students.count { it.busRouteNo.equals(route.routeNo, ignoreCase = true) }
                    }
                    BusFleetLiveCard(
                        route = route,
                        liveLocation = live,
                        gpsDevice = gpsDevice,
                        waypoints = routeWaypoints,
                        assignedStudentCount = assignedStudentCount,
                        canManageGpsDevice = canManageRoutes,
                        routeAccentColor = ROUTE_POLYLINE_COLORS[
                            BusMapRouteHelper.routePaletteIndex(
                                route.id.ifBlank { route.routeNo },
                                ROUTE_POLYLINE_COLORS.size
                            )
                        ],
                        onFocusOnMap = {
                            selectedRouteId = route.id
                            val target = when {
                                live != null -> GeoPoint(live.latitude, live.longitude)
                                routeWaypoints.isNotEmpty() -> GeoPoint(
                                    routeWaypoints.first().latitude,
                                    routeWaypoints.first().longitude
                                )
                                else -> schoolGeoPoint
                            }
                            animateCameraTo(target, 15.5)
                        },
                        onOpenExternalMaps = {
                            val targetLat = live?.latitude
                                ?: routeWaypoints.firstOrNull()?.latitude
                                ?: CommunicationAndLocationHelper.SCHOOL_LATITUDE
                            val targetLng = live?.longitude
                                ?: routeWaypoints.firstOrNull()?.longitude
                                ?: CommunicationAndLocationHelper.SCHOOL_LONGITUDE
                            CommunicationAndLocationHelper.openGoogleMapsCoordinates(
                                context = context,
                                latitude = targetLat,
                                longitude = targetLng,
                                label = "बस ${route.busNumber} (${route.routeNo})"
                            ).onFailure { onShowMessage("Google Maps खोलने में त्रुटि हुई।") }
                        },
                        onCallDriver = {
                            CommunicationAndLocationHelper.openPhoneDialer(context, route.driverMobile)
                                .onFailure { onShowMessage(it.localizedMessage ?: "मान्य चालक मोबाइल नंबर उपलब्ध नहीं।") }
                        },
                        onConfigureGpsDevice = {
                            onboardingInitialRouteId = route.id
                            showGpsOnboardingDialog = true
                        },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MapKpiItem(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    accentColor: Color = Color.White
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = accentColor
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun MapLegendPill(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            color = color,
            shape = CircleShape,
            modifier = Modifier.size(9.dp)
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BusFleetLiveCard(
    route: BusRoute,
    liveLocation: BusLiveLocation?,
    gpsDevice: BusGpsDevice?,
    waypoints: List<RouteWaypoint>,
    assignedStudentCount: Int,
    canManageGpsDevice: Boolean,
    routeAccentColor: Color,
    onFocusOnMap: () -> Unit,
    onOpenExternalMaps: () -> Unit,
    onCallDriver: () -> Unit,
    onConfigureGpsDevice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalAppThemeOption.current.isDark
    val isFresh = liveLocation != null && BusMapRouteHelper.isLocationFresh(liveLocation.capturedAtMillis)
    val isDeviceActivelyWorking = gpsDevice?.isActivelyWorking == true
    val movementStatus = remember(liveLocation, waypoints) {
        BusGpsTelemetryHelper.resolveMovementStatus(liveLocation, waypoints)
    }
    val stopEtas = remember(liveLocation, waypoints) {
        BusGpsTelemetryHelper.computeStopEtas(liveLocation, waypoints)
    }
    val pathKm = remember(waypoints) { BusMapRouteHelper.calculateRoutePathDistanceKm(waypoints) }
    val distanceFromSchoolKm = remember(liveLocation) {
        liveLocation?.let {
            CommunicationAndLocationHelper.calculateDistanceKm(
                CommunicationAndLocationHelper.SCHOOL_LATITUDE,
                CommunicationAndLocationHelper.SCHOOL_LONGITUDE,
                it.latitude,
                it.longitude
            )
        }
    }
    val updatedClock = remember(liveLocation?.capturedAtMillis) {
        liveLocation?.capturedAtMillis?.takeIf { it > 0L }?.let { millis ->
            SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()).format(Date(millis))
        }.orEmpty()
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("fleet_live_card_${route.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = routeAccentColor,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.DirectionsBus,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "${route.busNumber} • ${route.routeNo}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${route.routeName} • $assignedStudentCount छात्र",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        isDeviceActivelyWorking || isFresh -> if (isDark) MaterialTheme.colorScheme.tertiaryContainer else EmeraldPresentContainer
                        liveLocation != null -> if (isDark) MaterialTheme.colorScheme.secondaryContainer else SaffronContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = when {
                            isDeviceActivelyWorking -> "● GPS Actively Working • Live"
                            isFresh -> "● LIVE"
                            liveLocation != null -> "अंतिम GPS"
                            else -> "GPS प्रतीक्षित"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isDeviceActivelyWorking || isFresh -> if (isDark) MaterialTheme.colorScheme.onTertiaryContainer else OnEmeraldPresentContainer
                            liveLocation != null -> if (isDark) MaterialTheme.colorScheme.onSecondaryContainer else SaffronGold
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Linked GPS Device IMEI / Mode pill
            if (gpsDevice != null && gpsDevice.deviceIdOrImei.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Router,
                        contentDescription = null,
                        tint = if (isDark) MaterialTheme.colorScheme.tertiary else EmeraldPresent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "डिवाइस: ${gpsDevice.deviceIdOrImei} • ${gpsDevice.trackingModeEnum.hindiLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Live GPS Telemetry Row + Movement State
            if (liveLocation != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Speed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%.0f km/h • %s (%s)",
                                        liveLocation.speedKmh,
                                        movementStatus.hindiLabel,
                                        movementStatus.englishLabel
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = BusMapRouteHelper.formatLastUpdatedAgo(liveLocation.capturedAtMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isFresh) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            text = String.format(
                                Locale.US,
                                "विद्यालय से %.1f km • GPS: %.5f, %.5f (±%.0fm) • %s",
                                distanceFromSchoolKm ?: 0.0,
                                liveLocation.latitude,
                                liveLocation.longitude,
                                liveLocation.accuracyMeters,
                                updatedClock
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (liveLocation.statusNote.isNotBlank()) {
                            Text(
                                text = "नोट: ${liveLocation.statusNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "इस बस का अभी लाइव GPS अपडेट प्राप्त नहीं हुआ है। ऊपर से GPS डिवाइस जोड़ें या लाइव GPS ब्रॉडकास्ट करें।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Route Stop-by-Stop ETA Chips
            if (stopEtas.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "रूट स्टॉप एवं अनुमानित समय (Stop ETA):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(stopEtas) { eta ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (eta.isNearbyStop) {
                                    if (isDark) MaterialTheme.colorScheme.tertiaryContainer else EmeraldPresentContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Text(
                                    text = if (eta.isNearbyStop) {
                                        "${eta.stopLabel} • बस यहीं"
                                    } else {
                                        "${eta.stopLabel} • ~${eta.etaMinutes} मि."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (eta.isNearbyStop) {
                                        if (isDark) MaterialTheme.colorScheme.onTertiaryContainer else OnEmeraldPresentContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Route Waypoints & Crew Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.Route,
                        contentDescription = null,
                        tint = routeAccentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (waypoints.isNotEmpty()) {
                            "${waypoints.size} GPS स्टॉप • मार्ग ${String.format(Locale.US, "%.1f km", pathKm)}"
                        } else {
                            "GPS मार्ग स्टॉप अभी प्लॉट नहीं"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (route.driverName.isNotBlank()) {
                    Text(
                        text = "चालक: ${route.driverName}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onFocusOnMap,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("fleet_focus_map_${route.id}")
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("मैप पर देखें", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenExternalMaps,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("fleet_open_gmaps_${route.id}")
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Maps ऐप", maxLines = 1)
                }
                if (canManageGpsDevice) {
                    FilledTonalIconButton(
                        onClick = onConfigureGpsDevice,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("fleet_setup_gps_${route.id}")
                    ) {
                        Icon(Icons.Default.Router, contentDescription = "GPS डिवाइस सेटअप")
                    }
                }
                if (route.driverMobile.isNotBlank()) {
                    FilledTonalIconButton(
                        onClick = onCallDriver,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("fleet_call_driver_${route.id}")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "चालक को कॉल करें")
                    }
                }
            }
        }
    }
}
