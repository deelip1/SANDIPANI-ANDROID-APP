package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.EffectivePermissions
import com.example.data.model.LocationCheckIn
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PermissionLockedBanner
import com.example.util.CommunicationAndLocationHelper
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LocationFilter(val label: String) {
    ALL("सभी (All)"),
    STAFF("शिक्षक / स्टाफ"),
    STUDENTS("विद्यार्थी / अभिभावक")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationTrackerScreen(
    checkIns: List<LocationCheckIn>,
    students: List<Student>,
    currentDisplayName: String,
    activeRole: StaffRole,
    permissions: EffectivePermissions,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSaveCheckIn: (
        subjectName: String,
        subjectRole: StaffRole,
        className: String,
        section: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        addressNote: String
    ) -> Unit,
    onShowMessage: (String) -> Unit,
    hasMoreCheckIns: Boolean = false,
    isLoadingMoreCheckIns: Boolean = false,
    onLoadMoreCheckIns: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var filter by remember { mutableStateOf(LocationFilter.ALL) }
    var noteInput by remember { mutableStateOf("") }
    var selectedStudentForCheckIn by remember { mutableStateOf<Student?>(null) }
    var isFetchingGps by remember { mutableStateOf(false) }

    fun captureAndSaveLocation() {
        scope.launch {
            isFetchingGps = true
            val res = CommunicationAndLocationHelper.fetchCurrentDeviceLocation(context)
            isFetchingGps = false
            res.onSuccess { reading ->
                val targetStudent = selectedStudentForCheckIn
                val subjectName = targetStudent?.name ?: currentDisplayName
                val subjectRole = if (targetStudent != null) StaffRole.STUDENT else activeRole
                onSaveCheckIn(
                    subjectName,
                    subjectRole,
                    targetStudent?.className.orEmpty(),
                    targetStudent?.section.orEmpty(),
                    reading.latitude,
                    reading.longitude,
                    reading.accuracyMeters,
                    noteInput.trim().ifBlank {
                        if (targetStudent != null) "बस/स्कूल चेक-इन" else "लाइव मोबाइल GPS चेक-इन"
                    }
                )
                noteInput = ""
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
            captureAndSaveLocation()
        } else {
            onShowMessage("लाइव GPS लोकेशन के लिए Location अनुमति आवश्यक है।")
        }
    }

    fun requestAndCaptureGps() {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            captureAndSaveLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val filteredCheckIns = remember(checkIns, filter) {
        checkIns.filter { item ->
            val role = StaffRole.safeValueOf(item.subjectRole)
            when (filter) {
                LocationFilter.ALL -> true
                LocationFilter.STAFF -> !role.isStudentOrParent
                LocationFilter.STUDENTS -> role.isStudentOrParent
            }
        }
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
                            text = "मोबाइल GPS लोकेशन ट्रैकिंग",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Students & Teachers Live Location • Google Maps",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("location_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            CommunicationAndLocationHelper.openGoogleMapsCoordinates(
                                context = context,
                                latitude = CommunicationAndLocationHelper.SCHOOL_LATITUDE,
                                longitude = CommunicationAndLocationHelper.SCHOOL_LONGITUDE,
                                label = CommunicationAndLocationHelper.SCHOOL_MAP_LABEL
                            ).onFailure { onShowMessage("Google Maps खोलने में त्रुटि।") }
                        },
                        modifier = Modifier.testTag("location_open_school_maps")
                    ) {
                        Icon(Icons.Default.Map, contentDescription = "विद्यालय लोकेशन Google Maps पर")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!permissions.canTrackLocation && !permissions.canShareOwnLocation) {
                item {
                    PermissionLockedBanner(
                        "प्रिंसिपल / एडमिन द्वारा आपकी भूमिका के लिए GPS लोकेशन ट्रैकिंग बंद की गई है।"
                    )
                }
            }

            // Live Campus Radar Plot (Relative to Sandipani Vidyalaya Shajapur)
            item {
                CampusLocationRadarCard(
                    checkIns = filteredCheckIns,
                    onOpenSchoolInMaps = {
                        CommunicationAndLocationHelper.openGoogleMapsCoordinates(
                            context = context,
                            latitude = CommunicationAndLocationHelper.SCHOOL_LATITUDE,
                            longitude = CommunicationAndLocationHelper.SCHOOL_LONGITUDE,
                            label = CommunicationAndLocationHelper.SCHOOL_MAP_LABEL
                        ).onFailure { onShowMessage("Google Maps खोलने में त्रुटि।") }
                    }
                )
            }

            // Share Live GPS Check-In Card
            if (permissions.canShareOwnLocation || permissions.actingAsPrincipal) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "लाइव GPS चेक-इन दर्ज करें",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "असली मोबाइल GPS से वर्तमान लोकेशन कैप्चर कर Firestore में सेव करें और Google Maps पर देखें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (students.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        FilterChip(
                                            selected = selectedStudentForCheckIn == null,
                                            onClick = { selectedStudentForCheckIn = null },
                                            label = { Text("मेरा लोकेशन (${activeRole.englishLabel})") }
                                        )
                                    }
                                    items(students.take(12), key = { it.id }) { stu ->
                                        FilterChip(
                                            selected = selectedStudentForCheckIn?.id == stu.id,
                                            onClick = { selectedStudentForCheckIn = stu },
                                            label = { Text("${stu.name} (${stu.className}-${stu.section})") }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = noteInput,
                                onValueChange = { noteInput = it },
                                label = { Text("लोकेशन टिप्पणी (जैसे: स्कूल बस रूट 2, स्कूल गेट)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("location_note_input")
                            )

                            Button(
                                onClick = { requestAndCaptureGps() },
                                enabled = !isFetchingGps && !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("capture_gps_location_button")
                            ) {
                                if (isFetchingGps || isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("GPS लोकेशन प्राप्त की जा रही है...")
                                } else {
                                    Icon(Icons.Default.MyLocation, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("मेरा लाइव GPS लोकेशन सेव करें")
                                }
                            }
                        }
                    }
                }
            }

            // Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LocationFilter.entries) { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label) },
                            modifier = Modifier.testTag("location_filter_${f.name}")
                        )
                    }
                }
            }

            if (filteredCheckIns.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.LocationOn,
                        title = "अभी कोई GPS चेक-इन दर्ज नहीं है",
                        description = "ऊपर 'मेरा लाइव GPS लोकेशन सेव करें' बटन दबाकर पहला वास्तविक GPS चेक-इन रिकॉर्ड करें।"
                    )
                }
            } else {
                items(filteredCheckIns, key = { it.id }) { item ->
                    LocationCheckInCard(
                        item = item,
                        onOpenGoogleMaps = {
                            CommunicationAndLocationHelper.openGoogleMapsCoordinates(
                                context = context,
                                latitude = item.latitude,
                                longitude = item.longitude,
                                label = "${item.subjectName} (${item.subjectRole})"
                            ).onFailure { onShowMessage("Google Maps खोलने में त्रुटि हुई।") }
                        },
                        onShareWhatsApp = {
                            val mapUrl = "https://www.google.com/maps/search/?api=1&query=${item.latitude},${item.longitude}"
                            val msg = "📍 लाइव लोकेशन अपडेट — ${item.subjectName} (${StaffRole.safeValueOf(item.subjectRole).hindiLabel})\n" +
                                if (item.addressNote.isNotBlank()) "नोट: ${item.addressNote}\n" else "" +
                                "Google Maps: $mapUrl"
                            CommunicationAndLocationHelper.shareTextToWhatsAppGroup(context, msg)
                                .onFailure { onShowMessage("WhatsApp शेयर विफल।") }
                        }
                    )
                }
                if (hasMoreCheckIns && onLoadMoreCheckIns != null) {
                    item(key = "load_more_location_checkins") {
                        OutlinedButton(
                            onClick = onLoadMoreCheckIns,
                            enabled = !isLoadingMoreCheckIns,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("location_load_more_button")
                        ) {
                            if (isLoadingMoreCheckIns) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("पुराने चेक-इन लोड हो रहे हैं...")
                            } else {
                                Text("और चेक-इन लोड करें (Load More)")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CampusLocationRadarCard(
    checkIns: List<LocationCheckIn>,
    onOpenSchoolInMaps: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val teacherPinColor = MaterialTheme.colorScheme.secondary
    val studentPinColor = MaterialTheme.colorScheme.tertiary
    val ringColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "शाजापुर कैंपस लोकेशन मैप",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "23.4273° N, 76.2730° E • ${checkIns.size} लाइव पिन",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onOpenSchoolInMaps,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Maps", style = MaterialTheme.typography.labelMedium)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val maxRadius = (minOf(size.width, size.height) / 2f) * 0.88f

                    // Concentric distance rings (1km, 3km, 5km)
                    listOf(0.33f, 0.66f, 1.0f).forEach { factor ->
                        drawCircle(
                            color = ringColor.copy(alpha = 0.55f),
                            radius = maxRadius * factor,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.5f)
                        )
                    }
                    // Crosshairs
                    drawLine(ringColor.copy(alpha = 0.4f), Offset(cx - maxRadius, cy), Offset(cx + maxRadius, cy), 1f)
                    drawLine(ringColor.copy(alpha = 0.4f), Offset(cx, cy - maxRadius), Offset(cx, cy + maxRadius), 1f)

                    // School center marker
                    drawCircle(color = primaryColor.copy(alpha = 0.2f), radius = 18f, center = Offset(cx, cy))
                    drawCircle(color = primaryColor, radius = 8f, center = Offset(cx, cy))

                    // Plot live check-ins relative to school (~0.05 deg ≈ 5.5 km)
                    checkIns.take(25).forEach { pin ->
                        val dLat = (pin.latitude - CommunicationAndLocationHelper.SCHOOL_LATITUDE).toFloat()
                        val dLng = (pin.longitude - CommunicationAndLocationHelper.SCHOOL_LONGITUDE).toFloat()
                        val normX = (dLng / 0.05f).coerceIn(-0.92f, 0.92f)
                        val normY = (-dLat / 0.05f).coerceIn(-0.92f, 0.92f)
                        val px = cx + normX * maxRadius
                        val py = cy + normY * maxRadius
                        val pinColor = if (StaffRole.safeValueOf(pin.subjectRole).isStudentOrParent) {
                            studentPinColor
                        } else {
                            teacherPinColor
                        }
                        drawCircle(color = pinColor.copy(alpha = 0.25f), radius = 14f, center = Offset(px, py))
                        drawCircle(color = pinColor, radius = 6.5f, center = Offset(px, py))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                LegendDot("विद्यालय (केंद्र)", primaryColor)
                LegendDot("शिक्षक / स्टाफ", teacherPinColor)
                LegendDot("विद्यार्थी / अभिभावक", studentPinColor)
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(color = color, shape = RoundedCornerShape(50), modifier = Modifier.size(9.dp)) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LocationCheckInCard(
    item: LocationCheckIn,
    onOpenGoogleMaps: () -> Unit,
    onShareWhatsApp: () -> Unit
) {
    val role = StaffRole.safeValueOf(item.subjectRole)
    val distanceKm = remember(item.latitude, item.longitude) {
        CommunicationAndLocationHelper.calculateDistanceKm(
            CommunicationAndLocationHelper.SCHOOL_LATITUDE,
            CommunicationAndLocationHelper.SCHOOL_LONGITUDE,
            item.latitude,
            item.longitude
        )
    }
    val formattedTime = remember(item.capturedAtMillis) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(item.capturedAtMillis))
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.subjectName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(role.hindiLabel)
                            if (item.className.isNotBlank()) {
                                append(" • कक्षा ${item.className}-${item.section}")
                            }
                            append(" • $formattedTime")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f km", distanceKm),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (item.addressNote.isNotBlank()) {
                Text(
                    text = item.addressNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = String.format(
                    Locale.US,
                    "GPS: %.5f, %.5f (±%.0fm)",
                    item.latitude,
                    item.longitude,
                    item.accuracyMeters
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenGoogleMaps,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Google Maps")
                }
                OutlinedButton(
                    onClick = onShareWhatsApp,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }
        }
    }
}
