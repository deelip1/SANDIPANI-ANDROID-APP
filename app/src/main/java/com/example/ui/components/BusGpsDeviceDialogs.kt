package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.BusGpsDevice
import com.example.data.model.BusRoute
import com.example.data.model.GpsTrackingMode
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.LocalAppThemeOption
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.util.BusGpsTelemetryHelper
import java.util.Locale

/**
 * Admin / Principal / Transport In-Charge dialog to onboard, link, and live-verify a Bus GPS device
 * (Hardware GPS IMEI / API or Driver Mobile App GPS).
 */
@Composable
fun BusGpsOnboardingDialog(
    routes: List<BusRoute>,
    existingDevicesByRouteId: Map<String, BusGpsDevice>,
    initialRouteId: String?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConnectAndVerify: (
        route: BusRoute,
        deviceIdOrImei: String,
        simOrProvider: String,
        trackingMode: GpsTrackingMode,
        webhookOrApiEndpoint: String,
        active: Boolean
    ) -> Unit
) {
    val defaultRoute = routes.firstOrNull { it.id == initialRouteId } ?: routes.firstOrNull()
    var selectedRouteId by remember(routes, initialRouteId) { mutableStateOf(defaultRoute?.id.orEmpty()) }
    val selectedRoute = routes.firstOrNull { it.id == selectedRouteId } ?: defaultRoute
    val existingDevice = selectedRoute?.let { existingDevicesByRouteId[it.id] }

    var deviceIdInput by remember(selectedRouteId, existingDevice) {
        mutableStateOf(
            existingDevice?.deviceIdOrImei?.ifBlank { null }
                ?: selectedRoute?.gpsTrackingId?.ifBlank { null }
                ?: ""
        )
    }
    var simProviderInput by remember(selectedRouteId, existingDevice) {
        mutableStateOf(existingDevice?.simOrProvider ?: "Jio 4G IoT / School SIM")
    }
    var trackingMode by remember(selectedRouteId, existingDevice) {
        mutableStateOf(existingDevice?.trackingModeEnum ?: GpsTrackingMode.DRIVER_MOBILE_GPS)
    }
    var webhookInput by remember(selectedRouteId, existingDevice) {
        mutableStateOf(existingDevice?.webhookOrApiEndpoint ?: "")
    }
    var activeStatus by remember(selectedRouteId, existingDevice) {
        mutableStateOf(existingDevice?.active ?: true)
    }

    val validationError = remember(deviceIdInput, simProviderInput, trackingMode, webhookInput) {
        BusGpsTelemetryHelper.validateDeviceOnboarding(
            deviceIdOrImei = deviceIdInput,
            simOrProvider = simProviderInput,
            trackingMode = trackingMode,
            webhookOrApiEndpoint = webhookInput
        )
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.Router,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "बस GPS डिवाइस जोड़ें / सक्रिय करें",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "बस व रूट चुनें और हार्डवेयर GPS (IMEI/API) या ड्राइवर मोबाइल GPS को लाइव कनेक्ट करें।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (routes.isNotEmpty()) {
                    Text(
                        text = "बस एवं रूट चुनें (Select Bus & Route):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(routes, key = { "gps_rt_${it.id}" }) { rt ->
                            FilterChip(
                                selected = rt.id == selectedRoute?.id,
                                onClick = { selectedRouteId = rt.id },
                                label = { Text("${rt.busNumber} (${rt.routeNo})") }
                            )
                        }
                    }
                }

                Text(
                    text = "ट्रैकिंग मोड (Tracking Mode):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GpsTrackingMode.entries) { mode ->
                        FilterChip(
                            selected = trackingMode == mode,
                            onClick = { trackingMode = mode },
                            label = { Text(mode.hindiLabel) },
                            modifier = Modifier.testTag("gps_mode_${mode.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = deviceIdInput,
                    onValueChange = { deviceIdInput = it },
                    label = { Text("GPS डिवाइस ID / IMEI *") },
                    placeholder = { Text("उदा. 865432051234567 या BUS-GPS-01") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gps_device_imei_input")
                )

                OutlinedTextField(
                    value = simProviderInput,
                    onValueChange = { simProviderInput = it },
                    label = { Text("SIM / GPS प्रोवाइडर विवरण") },
                    placeholder = { Text("उदा. Jio IoT SIM / Airtel M2M / Driver App") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gps_device_sim_input")
                )

                if (trackingMode == GpsTrackingMode.HARDWARE_GPS_API) {
                    OutlinedTextField(
                        value = webhookInput,
                        onValueChange = { webhookInput = it },
                        label = { Text("Webhook / API Endpoint (वैकल्पिक)") },
                        placeholder = { Text("https://gps-provider.example.com/feed") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gps_device_webhook_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "सक्रिय स्थिति (Active GPS Tracking)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "सक्रिय होने पर अभिभावकों व विद्यार्थियों को लाइव बस लोकेशन दिखेगी",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = activeStatus,
                        onCheckedChange = { activeStatus = it },
                        modifier = Modifier.testTag("gps_device_active_switch")
                    )
                }

                if (validationError != null && deviceIdInput.isNotEmpty()) {
                    Text(
                        text = validationError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = selectedRoute ?: return@Button
                    onConnectAndVerify(
                        target,
                        deviceIdInput.trim(),
                        simProviderInput.trim(),
                        trackingMode,
                        webhookInput.trim(),
                        activeStatus
                    )
                },
                enabled = !isBusy && selectedRoute != null && validationError == null,
                modifier = Modifier.testTag("gps_connect_and_verify_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("जाँच हो रही है...")
                } else {
                    Icon(Icons.Default.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("कनेक्ट व लाइव जाँच करें")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("रद्द करें")
            }
        }
    )
}

/**
 * Celebratory confirmation modal shown immediately once a bus GPS device is successfully connected
 * and receiving live signal ("Congratulations! GPS Device Connected & Actively Working").
 */
@Composable
fun BusGpsConnectedCelebrationDialog(
    device: BusGpsDevice,
    assignedStudentCount: Int,
    onNotifyStudentsAndParents: () -> Unit,
    onViewOnLiveMap: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalAppThemeOption.current.isDark
    val successContainer = if (isDark) MaterialTheme.colorScheme.tertiaryContainer else EmeraldPresentContainer
    val successContent = if (isDark) MaterialTheme.colorScheme.onTertiaryContainer else OnEmeraldPresentContainer
    val successAccent = if (isDark) MaterialTheme.colorScheme.tertiary else EmeraldPresent

    val pulseTransition = rememberInfiniteTransition(label = "gps_connected_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gps_badge_scale"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("gps_connected_celebration_dialog"),
        icon = {
            Box(contentAlignment = Alignment.Center) {
                Surface(
                    shape = CircleShape,
                    color = successContainer,
                    border = BorderStroke(2.dp, successAccent),
                    modifier = Modifier
                        .size(64.dp)
                        .scale(pulseScale)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "GPS डिवाइस सफलतापूर्वक जुड़ा",
                            tint = successAccent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "🎉 बधाई हो! जीपीएस डिवाइस सफलतापूर्वक जुड़ गया है और सक्रिय रूप से कार्य कर रहा है",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = successAccent,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Congratulations! GPS Device Connected & Actively Working",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = successContainer,
                    border = BorderStroke(1.dp, successAccent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = successAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "● GPS Actively Working • Live (सक्रिय एवं लाइव)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = successContent
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VerificationDetailRow("बस क्रमांक (Bus No.)", device.busNumber)
                        VerificationDetailRow("रूट (Route)", "${device.routeNo} — ${device.routeName}")
                        VerificationDetailRow("डिवाइस ID / IMEI", device.deviceIdOrImei)
                        VerificationDetailRow("ट्रैकिंग मोड", device.trackingModeEnum.hindiLabel)
                        if (device.simOrProvider.isNotBlank()) {
                            VerificationDetailRow("SIM / प्रोवाइडर", device.simOrProvider)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        VerificationDetailRow(
                            "लाइव निर्देशांक (GPS)",
                            String.format(Locale.US, "%.5f, %.5f", device.lastLatitude, device.lastLongitude)
                        )
                        VerificationDetailRow("सिग्नल गुणवत्ता", device.signalStrength)
                        VerificationDetailRow("संबद्ध विद्यार्थी", "$assignedStudentCount छात्र")
                    }
                }

                Button(
                    onClick = onNotifyStudentsAndParents,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("gps_notify_students_parents_button")
                ) {
                    Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "संबंधित विद्यार्थियों व अभिभावकों को सूचित करें",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = onViewOnLiveMap,
                modifier = Modifier.testTag("gps_celebration_view_map_button")
            ) {
                Icon(Icons.Default.DirectionsBus, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("लाइव मैप देखें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("बंद करें")
            }
        }
    )
}

@Composable
private fun VerificationDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
