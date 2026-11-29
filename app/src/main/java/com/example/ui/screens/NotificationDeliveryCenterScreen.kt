package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.NotificationDeliveryChannel
import com.example.data.model.NotificationDeliveryLog
import com.example.data.model.NotificationDeliveryStatus
import com.example.data.model.NotificationGatewayMode
import com.example.data.model.NotificationTemplateConfig

/**
 * Admin SMS & WhatsApp Parent Notification Delivery Log and Bilingual Template Center.
 *
 * Honesty & Security Rules:
 *  - NEVER hardcodes external SMS / WhatsApp API secrets or credentials in client code.
 *  - NEVER falsely marks messages as SENT when external API gateways are not configured.
 *  - Displays honest PENDING / FAILED / RETRYING / SENT states with retry and assisted device SMS/WhatsApp share.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotificationDeliveryCenterScreen(
    ownerId: String,
    logs: List<NotificationDeliveryLog>,
    templateConfig: NotificationTemplateConfig,
    isBusy: Boolean,
    statusBanner: String?,
    onRetryLog: (NotificationDeliveryLog, NotificationDeliveryStatus, String) -> Unit,
    onSaveTemplateConfig: (NotificationTemplateConfig) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var statusFilter by remember { mutableStateOf("ALL") }

    var draftConfig by remember(templateConfig) {
        mutableStateOf(templateConfig.copy(ownerId = ownerId))
    }

    val filteredLogs = remember(logs, statusFilter) {
        if (statusFilter == "ALL") logs
        else logs.filter { it.deliveryStatus.equals(statusFilter, ignoreCase = true) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("SMS / WhatsApp डिलीवरी सेंटर", fontWeight = FontWeight.Bold)
                        Text(
                            "Idempotent Parent Alerts • Templates & Retry Logs",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("delivery_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (!statusBanner.isNullOrBlank()) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        statusBanner,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            TabRow(selectedTabIndex = tabIndex) {
                Tab(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    text = { Text("डिलीवरी लॉग (${logs.size})") },
                    modifier = Modifier.testTag("delivery_tab_logs")
                )
                Tab(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    text = { Text("टेम्पलेट व गेटवे सेटिंग") },
                    modifier = Modifier.testTag("delivery_tab_templates")
                )
            }

            if (tabIndex == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.tertiary)
                                    Spacer(Modifier.width(6.dp))
                                    Text("गेटवे स्थिति (Gateway Configuration Status)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                }
                                Text("SMS Gateway: ${templateConfig.resolvedSmsMode.label}", style = MaterialTheme.typography.bodySmall)
                                Text("WhatsApp API: ${templateConfig.resolvedWhatsAppMode.label}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "जब बाहरी API कॉन्फ़िगर न हो तो संदेश PENDING स्थिति में लॉग होते हैं — कभी भी झूठा 'SENT' नहीं दिखाया जाता।",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ALL", "PENDING", "FAILED", "RETRYING", "SENT", "DELIVERED").forEach { st ->
                                FilterChip(
                                    selected = statusFilter == st,
                                    onClick = { statusFilter = st },
                                    label = { Text(st) }
                                )
                            }
                        }
                    }

                    if (filteredLogs.isEmpty()) {
                        item { Text("इस श्रेणी में अभी कोई डिलीवरी लॉग उपलब्ध नहीं है।") }
                    } else {
                        items(filteredLogs, key = { it.idempotencyKey.ifBlank { it.id } }) { log ->
                            Card(shape = RoundedCornerShape(14.dp)) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${log.studentName} (${log.className}-${log.section}) • ${log.channel}",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = when (log.statusEnum) {
                                                NotificationDeliveryStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
                                                NotificationDeliveryStatus.SENT, NotificationDeliveryStatus.DELIVERED -> MaterialTheme.colorScheme.primaryContainer
                                                else -> MaterialTheme.colorScheme.tertiaryContainer
                                            }
                                        ) {
                                            Text(
                                                log.deliveryStatus,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "मोबाइल: ${log.parentMobile.ifBlank { "अनुपलब्ध" }} | इवेंट: ${log.attendanceEvent} (${log.dateIso}) | प्रयास: ${log.attemptCount}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(log.messageContent, style = MaterialTheme.typography.bodySmall)
                                    if (log.errorDetails.isNotBlank()) {
                                        Text(
                                            "स्थिति विवरण: ${log.errorDetails}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                onRetryLog(
                                                    log,
                                                    NotificationDeliveryStatus.RETRYING,
                                                    "Admin retry requested (${log.attemptCount + 1})"
                                                )
                                            },
                                            enabled = !isBusy,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Retry")
                                        }
                                        if (log.parentMobile.filter { it.isDigit() }.length >= 10) {
                                            Button(
                                                onClick = {
                                                    val digits = log.parentMobile.filter { it.isDigit() }
                                                    if (log.channelEnum == NotificationDeliveryChannel.SMS) {
                                                        val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                                                            data = Uri.parse("smsto:$digits")
                                                            putExtra("sms_body", log.messageContent)
                                                        }
                                                        runCatching { context.startActivity(smsIntent) }
                                                    } else {
                                                        val waNumber = if (digits.length == 10) "91$digits" else digits
                                                        val waUri = Uri.parse("https://wa.me/$waNumber?text=${Uri.encode(log.messageContent)}")
                                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, waUri)) }
                                                    }
                                                },
                                                modifier = Modifier.weight(1.2f)
                                            ) {
                                                Icon(
                                                    if (log.channelEnum == NotificationDeliveryChannel.SMS) Icons.Default.Sms else Icons.AutoMirrored.Filled.Send,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (log.channelEnum == NotificationDeliveryChannel.SMS) "SMS भेजें" else "WhatsApp")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Settings, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("SMS & WhatsApp गेटवे मोड (No Secrets Stored Here)", fontWeight = FontWeight.Bold)
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    NotificationGatewayMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = draftConfig.resolvedSmsMode == mode,
                                            onClick = { draftConfig = draftConfig.copy(smsGatewayMode = mode.name) },
                                            label = { Text("SMS: ${mode.name}") }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("बस लॉक पर SMS लॉग कतारबद्ध करें")
                                    Switch(
                                        checked = draftConfig.autoQueueSmsOnBusLock,
                                        onCheckedChange = { draftConfig = draftConfig.copy(autoQueueSmsOnBusLock = it) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("बस लॉक पर WhatsApp लॉग कतारबद्ध करें")
                                    Switch(
                                        checked = draftConfig.autoQueueWhatsAppOnBusLock,
                                        onCheckedChange = { draftConfig = draftConfig.copy(autoQueueWhatsAppOnBusLock = it) }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("संदेश टेम्पलेट (Hindi & English Templates)", fontWeight = FontWeight.Bold)
                                Text(
                                    "Placeholders: {student_name}, {class}, {section}, {bus_number}, {route_no}, {time}, {date}, {school_name}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                OutlinedTextField(
                                    value = draftConfig.arrivalBoardedTemplateHi,
                                    onValueChange = { draftConfig = draftConfig.copy(arrivalBoardedTemplateHi = it) },
                                    label = { Text("Arrival Boarded (Hindi)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = draftConfig.arrivalAbsentTemplateHi,
                                    onValueChange = { draftConfig = draftConfig.copy(arrivalAbsentTemplateHi = it) },
                                    label = { Text("Arrival Absent / Not Boarded (Hindi)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = draftConfig.departureBoardedTemplateHi,
                                    onValueChange = { draftConfig = draftConfig.copy(departureBoardedTemplateHi = it) },
                                    label = { Text("Departure Boarded (Hindi)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = draftConfig.parentPickupTemplateHi,
                                    onValueChange = { draftConfig = draftConfig.copy(parentPickupTemplateHi = it) },
                                    label = { Text("Parent Pickup (Hindi)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = { onSaveTemplateConfig(draftConfig) },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("save_notification_templates_button")
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("टेम्पलेट व सेटिंग्स सेव करें", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
