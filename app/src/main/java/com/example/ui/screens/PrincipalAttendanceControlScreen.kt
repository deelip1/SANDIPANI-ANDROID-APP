package com.example.ui.screens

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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceModificationAudit
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusRoute
import com.example.data.model.ClassTeacherBusConfirmation
import com.example.data.model.NotificationDeliveryLog
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord
import com.example.util.AdvancedAttendanceAndPermissionHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PrincipalControlTab(val label: String) {
    OVERVIEW("सारांश (Overview)"),
    BUS_RECORDS("बस रिकॉर्ड (Arrival/Departure)"),
    TEACHER_CONFIRM("कक्षा शिक्षक पुष्टि"),
    AUDIT_HISTORY("संशोधन ऑडिट (Audit Log)")
}

/**
 * Principal & Admin Attendance Control & Bus Oversight Dashboard.
 * Displays Arrival vs Departure summary cards, Bus-wise & Route-wise records,
 * Class Teacher review confirmations, immutable Admin modification audit logs,
 * and allows Principal/Admin to modify locked bus attendance with a mandatory reason.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrincipalAttendanceControlScreen(
    students: List<Student>,
    routes: List<BusRoute>,
    transportRecords: List<TransportAttendanceRecord>,
    confirmations: List<ClassTeacherBusConfirmation>,
    modificationAudits: List<AttendanceModificationAudit>,
    deliveryLogs: List<NotificationDeliveryLog>,
    isBusy: Boolean,
    statusBanner: String?,
    onAdminModifyLockedBus: (
        record: TransportAttendanceRecord,
        newEntries: Map<String, String>,
        newRemarks: Map<String, String>,
        reason: String
    ) -> Unit,
    onOpenDeliveryCenter: () -> Unit,
    onOpenHolidayCalendar: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var dateIso by remember { mutableStateOf(todayIso) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var eventFilter by remember { mutableStateOf("ALL") } // ALL | ARRIVAL | DEPARTURE
    var routeFilter by remember { mutableStateOf("ALL") }
    var editingBusRecord by remember { mutableStateOf<TransportAttendanceRecord?>(null) }

    val metrics = remember(dateIso, students, routes, transportRecords, deliveryLogs) {
        AdvancedAttendanceAndPermissionHelper.computePrincipalBusControlMetrics(
            dateIso = dateIso,
            students = students,
            routes = routes,
            transportRecords = transportRecords,
            deliveryLogs = deliveryLogs
        )
    }

    val filteredBusRecords = remember(transportRecords, dateIso, eventFilter, routeFilter) {
        transportRecords.filter { rec ->
            (dateIso.isBlank() || rec.dateIso == dateIso) &&
                (eventFilter == "ALL" || rec.resolvedEventCode == eventFilter) &&
                (routeFilter == "ALL" || rec.routeNo.equals(routeFilter, ignoreCase = true))
        }.sortedByDescending { it.dateIso }
    }

    val studentById = remember(students) { students.associateBy { it.id } }

    editingBusRecord?.let { targetRecord ->
        AdminModifyBusAttendanceDialog(
            record = targetRecord,
            studentById = studentById,
            onDismiss = { editingBusRecord = null },
            onConfirmModify = { newEntries, newRemarks, reason ->
                editingBusRecord = null
                onAdminModifyLockedBus(targetRecord, newEntries, newRemarks, reason)
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("प्रिंसिपल उपस्थिति नियंत्रण (Attendance Control)", fontWeight = FontWeight.Bold)
                        Text(
                            "Arrival/Departure Oversight • Lock & Audit Control",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("control_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                },
                actions = {
                    if (onOpenHolidayCalendar != null) {
                        IconButton(
                            onClick = onOpenHolidayCalendar,
                            modifier = Modifier.testTag("control_open_holiday_calendar")
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = "अवकाश कैलेंडर खोलें")
                        }
                    }
                    IconButton(
                        onClick = onOpenDeliveryCenter,
                        modifier = Modifier.testTag("control_open_delivery_center")
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = "SMS/WhatsApp Delivery Log")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = dateIso,
                    onValueChange = { dateIso = it.take(10) },
                    label = { Text("दिनांक (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onOpenDeliveryCenter,
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("SMS/WA लॉग (${metrics.totalDeliveryLogs})")
                }
            }

            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
                PrincipalControlTab.entries.forEachIndexed { idx, tab ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(tab.label, maxLines = 1) },
                        modifier = Modifier.testTag("control_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (PrincipalControlTab.entries[selectedTab]) {
                PrincipalControlTab.OVERVIEW -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            SummaryMetricRow(
                                leftTitle = "आगमन (Arrival) चढ़े",
                                leftValue = "${metrics.arrivalBoardedCount}",
                                rightTitle = "आगमन अनुपस्थित",
                                rightValue = "${metrics.arrivalAbsentCount}"
                            )
                        }
                        item {
                            SummaryMetricRow(
                                leftTitle = "प्रस्थान (Departure) चढ़े",
                                leftValue = "${metrics.departureBoardedCount}",
                                rightTitle = "अभिभावक पिकअप (Parent Pickup)",
                                rightValue = "${metrics.parentPickupCount}"
                            )
                        }
                        item {
                            SummaryMetricRow(
                                leftTitle = "लॉक्ड रिकॉर्ड (Arr / Dep)",
                                leftValue = "${metrics.arrivalLockedCount} / ${metrics.departureLockedCount}",
                                rightTitle = "लंबित बसें (Pending Arr / Dep)",
                                rightValue = "${metrics.pendingBusesArrival} / ${metrics.pendingBusesDeparture}"
                            )
                        }
                        item {
                            Card(shape = RoundedCornerShape(14.dp)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "अभिभावक नोटिफिकेशन डिलीवरी स्थिति (SMS & WhatsApp)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "कुल लॉग: ${metrics.totalDeliveryLogs} | Sent/Delivered: ${metrics.sentDeliveries} | Pending: ${metrics.pendingDeliveries} | Failed: ${metrics.failedDeliveries}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Button(
                                        onClick = onOpenDeliveryCenter,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Delivery Log व Retry सेंटर खोलें")
                                    }
                                }
                            }
                        }
                    }
                }

                PrincipalControlTab.BUS_RECORDS -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("ALL" to "सभी", "ARRIVAL" to "Arrival", "DEPARTURE" to "Departure").forEach { (code, lbl) ->
                                    FilterChip(
                                        selected = eventFilter == code,
                                        onClick = { eventFilter = code },
                                        label = { Text(lbl) }
                                    )
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = routeFilter == "ALL",
                                    onClick = { routeFilter = "ALL" },
                                    label = { Text("All Buses") }
                                )
                                routes.forEach { r ->
                                    FilterChip(
                                        selected = routeFilter.equals(r.routeNo, ignoreCase = true),
                                        onClick = { routeFilter = r.routeNo },
                                        label = { Text("${r.busNumber} (${r.routeNo})") }
                                    )
                                }
                            }
                        }
                        if (filteredBusRecords.isEmpty()) {
                            item { Text("चुने गए फ़िल्टर हेतु कोई बस उपस्थिति रिकॉर्ड नहीं मिला।") }
                        } else {
                            items(filteredBusRecords, key = { it.id }) { rec ->
                                Card(shape = RoundedCornerShape(14.dp)) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.DirectionsBus, contentDescription = null, modifier = Modifier.size(20.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    "${rec.busNumber} (${rec.routeNo}) • ${rec.resolvedEventCode}",
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Surface(
                                                color = if (rec.isLocked) MaterialTheme.colorScheme.tertiaryContainer
                                                else MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    rec.resolvedLockStatus.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            "दिनांक: ${rec.dateIso} | कुल: ${rec.totalStudents} | चढ़े: ${rec.boardedCount + rec.arrivedDroppedCount} | अनुपस्थित: ${rec.absentCount}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "दर्जकर्ता: ${rec.markedByName} (${rec.markedByRole})",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        if (rec.lastEditReason.isNotBlank()) {
                                            Text(
                                                "अंतिम एडमिन संशोधन (${rec.lastEditedByName}): ${rec.lastEditReason}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { editingBusRecord = rec },
                                            enabled = !isBusy,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("admin_edit_bus_${rec.id}")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("एडमिन अनलॉक व संशोधन (Admin Edit with Reason)")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PrincipalControlTab.TEACHER_CONFIRM -> {
                    val dayConfirmations = confirmations.filter { dateIso.isBlank() || it.dateIso == dateIso }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (dayConfirmations.isEmpty()) {
                            item { Text("इस दिनांक पर अभी तक किसी कक्षा शिक्षक की बस उपस्थिति समीक्षा पुष्टि दर्ज नहीं हुई है।") }
                        } else {
                            items(dayConfirmations, key = { it.id }) { conf ->
                                Card(shape = RoundedCornerShape(12.dp)) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (conf.discrepancyCount > 0) Icons.Default.Warning else Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = if (conf.discrepancyCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                "कक्षा ${conf.className}-${conf.section} • ${conf.attendanceEvent} • ${conf.status}",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text("शिक्षक: ${conf.teacherName} | दिनांक: ${conf.dateIso} | विसंगतियाँ: ${conf.discrepancyCount}", style = MaterialTheme.typography.bodySmall)
                                        if (conf.remarks.isNotBlank()) {
                                            Text("टिप्पणी: ${conf.remarks}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PrincipalControlTab.AUDIT_HISTORY -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (modificationAudits.isEmpty()) {
                            item { Text("अभी तक कोई लॉक्ड उपस्थिति संशोधन इतिहास (Audit Log) नहीं है।") }
                        } else {
                            items(modificationAudits, key = { it.id }) { log ->
                                Card(shape = RoundedCornerShape(12.dp)) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "${log.attendanceType} • ${log.attendanceEvent} • ${log.dateIso}",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            if (log.attendanceType == "CLASS") "कक्षा ${log.className}-${log.section}"
                                            else "बस ${log.busNumber} (${log.routeNo})",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text("पहले: ${log.previousStatusSummary}  →  अब: ${log.newStatusSummary}", style = MaterialTheme.typography.bodySmall)
                                        Text("कारण (Reason): ${log.reason}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("संशोधनकर्ता: ${log.modifiedByName} (${log.modifiedByRole})", style = MaterialTheme.typography.labelSmall)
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

@Composable
private fun SummaryMetricRow(
    leftTitle: String,
    leftValue: String,
    rightTitle: String,
    rightValue: String
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(leftTitle, style = MaterialTheme.typography.labelSmall)
                Text(leftValue, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        }
        Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(rightTitle, style = MaterialTheme.typography.labelSmall)
                Text(rightValue, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminModifyBusAttendanceDialog(
    record: TransportAttendanceRecord,
    studentById: Map<String, Student>,
    onDismiss: () -> Unit,
    onConfirmModify: (Map<String, String>, Map<String, String>, String) -> Unit
) {
    val editableEntries = remember(record.id) {
        mutableStateMapOf<String, BusBoardingStatus>().apply {
            record.entries.forEach { (k, v) -> put(k, BusBoardingStatus.safeValueOf(v)) }
        }
    }
    var reason by remember { mutableStateOf("") }
    var reasonError by remember { mutableStateOf(false) }
    val options = remember(record.tripType) { BusBoardingStatus.optionsFor(record.resolvedTripType) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Lock, contentDescription = null) },
        title = { Text("लॉक्ड बस उपस्थिति संशोधन (Admin Override)") },
        text = {
            LazyColumn(
                modifier = Modifier.height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        "${record.busNumber} (${record.routeNo}) • ${record.resolvedEventCode} • ${record.dateIso}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(300); reasonError = false },
                        label = { Text("संशोधन का अनिवार्य कारण (Mandatory Reason) *") },
                        isError = reasonError,
                        supportingText = {
                            if (reasonError) Text("कृपया कम से कम 3 अक्षरों का कारण दर्ज करें।")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_bus_edit_reason_input")
                    )
                }
                items(editableEntries.keys.toList()) { sid ->
                    val name = studentById[sid]?.name ?: sid
                    val current = editableEntries[sid] ?: BusBoardingStatus.BOARDED
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            options.forEach { opt ->
                                FilterChip(
                                    selected = current == opt,
                                    onClick = { editableEntries[sid] = opt },
                                    label = { Text(opt.shortCode) }
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("रद्द करें") }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (reason.trim().length < 3) {
                        reasonError = true
                    } else {
                        onConfirmModify(
                            editableEntries.mapValues { it.value.name },
                            record.entryRemarks,
                            reason.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("admin_confirm_bus_edit_button")
            ) {
                Text("संशोधन सेव करें")
            }
        }
    )
}
