package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.model.AppNotification
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord
import com.example.util.AdvancedAttendanceAndPermissionHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BusCrewTab(val title: String) {
    ARRIVAL("आगमन (Arrival)"),
    DEPARTURE("प्रस्थान (Departure)"),
    STUDENTS("मेरे विद्यार्थी"),
    HISTORY("इतिहास / रिपोर्ट"),
    NOTIFICATIONS("सूचनाएँ"),
    PROFILE("मेरी प्रोफ़ाइल")
}

/**
 * Restricted, mobile-friendly dashboard exclusively for Bus Drivers, Bus Conductors,
 * and Bus In-Charge Teachers.
 *
 * Security & Scope:
 *  - Shows ONLY My Bus, My Route, Assigned Students (strictly scoped to assigned bus),
 *    Arrival Attendance, Departure Attendance, History/Reports, Notifications, Profile, Logout.
 *  - ZERO access to Principal/Admin dashboards, Teacher Management, School Settings, or Student Editing.
 *  - Enforces mandatory Lock Confirmation Dialog (`[REVIEW ATTENDANCE]` / `[SUBMIT & LOCK]`).
 *  - Once LOCKED, Arrival/Departure records are strictly read-only (enforced both in UI & Firestore Rules).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BusCrewDashboardScreen(
    staffProfile: StaffProfile?,
    effectiveRole: StaffRole,
    allRoutes: List<BusRoute>,
    allStudents: List<Student>,
    transportRecords: List<TransportAttendanceRecord>,
    notifications: List<AppNotification>,
    isBusy: Boolean,
    statusBanner: String?,
    errorMessage: String?,
    onSubmitBusAttendance: (
        dateIso: String,
        route: BusRoute,
        tripType: BusTripType,
        entries: Map<String, String>,
        timestamps: Map<String, String>,
        remarks: Map<String, String>,
        routeStudents: List<Student>,
        lockImmediately: Boolean
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var selectedDateIso by remember { mutableStateOf(todayIso) }
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    val assignedRoutes = remember(allRoutes, staffProfile, effectiveRole) {
        AdvancedAttendanceAndPermissionHelper.filterAssignedRoutesForCrew(
            role = effectiveRole,
            uid = staffProfile?.userId.orEmpty(),
            staffUniqueId = staffProfile?.resolvedUniqueId.orEmpty(),
            routes = allRoutes
        )
    }
    var selectedRouteId by remember(assignedRoutes) {
        mutableStateOf(assignedRoutes.firstOrNull()?.id.orEmpty())
    }
    val activeRoute = assignedRoutes.firstOrNull { it.id == selectedRouteId } ?: assignedRoutes.firstOrNull()

    val routeStudents = remember(allStudents, activeRoute) {
        if (activeRoute == null) emptyList()
        else AdvancedAttendanceAndPermissionHelper.studentsAssignedToRoute(allStudents, activeRoute)
    }

    val currentTab = BusCrewTab.entries[selectedTabIndex]

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = activeRoute?.let { "बस ${it.busNumber} • ${it.routeNo}" }
                                ?: "बस स्टाफ डैशबोर्ड (Bus Crew)",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${staffProfile?.displayName.orEmpty()} (${effectiveRole.hindiLabel}) • $selectedDateIso",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("bus_crew_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "लॉगआउट")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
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
            if (assignedRoutes.size > 1) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    assignedRoutes.forEach { r ->
                        FilterChip(
                            selected = r.id == activeRoute?.id,
                            onClick = { selectedRouteId = r.id },
                            label = { Text("${r.busNumber} (${r.routeNo})") }
                        )
                    }
                }
            }

            ScrollableTabRow(selectedTabIndex = selectedTabIndex, edgePadding = 8.dp) {
                BusCrewTab.entries.forEachIndexed { idx, tab ->
                    Tab(
                        selected = selectedTabIndex == idx,
                        onClick = { selectedTabIndex = idx },
                        text = { Text(tab.title, maxLines = 1) },
                        modifier = Modifier.testTag("bus_tab_${tab.name.lowercase()}")
                    )
                }
            }

            if (!statusBanner.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusBanner,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            if (activeRoute == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.DirectionsBus,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "आपको अभी कोई बस रूट आवंटित नहीं किया गया है।",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "कृपया प्राचार्य / एडमिन से अपना बस रूट लिंक करवाएँ।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                when (currentTab) {
                    BusCrewTab.ARRIVAL -> BusEventAttendancePane(
                        dateIso = selectedDateIso,
                        route = activeRoute,
                        tripType = BusTripType.MORNING_PICKUP,
                        routeStudents = routeStudents,
                        existingRecord = transportRecords.firstOrNull {
                            it.dateIso == selectedDateIso &&
                                it.routeNo.equals(activeRoute.routeNo, ignoreCase = true) &&
                                it.resolvedTripType == BusTripType.MORNING_PICKUP
                        },
                        isBusy = isBusy,
                        onSubmit = { entries, times, remarks, lock ->
                            onSubmitBusAttendance(
                                selectedDateIso, activeRoute, BusTripType.MORNING_PICKUP,
                                entries, times, remarks, routeStudents, lock
                            )
                        }
                    )

                    BusCrewTab.DEPARTURE -> BusEventAttendancePane(
                        dateIso = selectedDateIso,
                        route = activeRoute,
                        tripType = BusTripType.AFTERNOON_DROP,
                        routeStudents = routeStudents,
                        existingRecord = transportRecords.firstOrNull {
                            it.dateIso == selectedDateIso &&
                                it.routeNo.equals(activeRoute.routeNo, ignoreCase = true) &&
                                it.resolvedTripType == BusTripType.AFTERNOON_DROP
                        },
                        isBusy = isBusy,
                        onSubmit = { entries, times, remarks, lock ->
                            onSubmitBusAttendance(
                                selectedDateIso, activeRoute, BusTripType.AFTERNOON_DROP,
                                entries, times, remarks, routeStudents, lock
                            )
                        }
                    )

                    BusCrewTab.STUDENTS -> BusAssignedStudentsPane(activeRoute, routeStudents)

                    BusCrewTab.HISTORY -> BusCrewHistoryPane(
                        route = activeRoute,
                        records = transportRecords.filter {
                            it.routeNo.equals(activeRoute.routeNo, ignoreCase = true)
                        }
                    )

                    BusCrewTab.NOTIFICATIONS -> BusCrewNotificationsPane(notifications)

                    BusCrewTab.PROFILE -> BusCrewProfilePane(staffProfile, effectiveRole, activeRoute, onSignOut)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BusEventAttendancePane(
    dateIso: String,
    route: BusRoute,
    tripType: BusTripType,
    routeStudents: List<Student>,
    existingRecord: TransportAttendanceRecord?,
    isBusy: Boolean,
    onSubmit: (Map<String, String>, Map<String, String>, Map<String, String>, Boolean) -> Unit
) {
    val isLocked = existingRecord?.isLocked == true
    val statusOptions = remember(tripType) { BusBoardingStatus.optionsFor(tripType) }
    val statusMap = remember(dateIso, route.id, tripType) { mutableStateMapOf<String, BusBoardingStatus>() }
    val timeMap = remember(dateIso, route.id, tripType) { mutableStateMapOf<String, String>() }
    val remarkMap = remember(dateIso, route.id, tripType) { mutableStateMapOf<String, String>() }
    var showLockDialog by remember { mutableStateOf(false) }

    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.US) }

    LaunchedEffect(existingRecord, routeStudents) {
        routeStudents.forEach { stu ->
            val saved = existingRecord?.entries?.get(stu.id)
            if (saved != null) {
                statusMap[stu.id] = BusBoardingStatus.safeValueOf(saved)
            } else if (stu.id !in statusMap) {
                statusMap[stu.id] = BusBoardingStatus.BOARDED
            }
            existingRecord?.entryTimestamps?.get(stu.id)?.let { timeMap[stu.id] = it }
            existingRecord?.entryRemarks?.get(stu.id)?.let { remarkMap[stu.id] = it }
        }
    }

    val boardedCount = routeStudents.count { (statusMap[it.id] ?: BusBoardingStatus.BOARDED).countsAsBoardedOrPresent }
    val absentCount = routeStudents.count { statusMap[it.id] == BusBoardingStatus.ABSENT }
    val parentPickupCount = routeStudents.count { statusMap[it.id] == BusBoardingStatus.PARENT_PICKUP }

    if (showLockDialog) {
        AlertDialog(
            onDismissRequest = { showLockDialog = false },
            icon = { Icon(Icons.Default.Lock, contentDescription = null) },
            title = { Text("उपस्थिति सबमिट व लॉक करें? (Confirm Submit & Lock)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Once submitted, attendance will be LOCKED and cannot be edited by Driver, Conductor, or Bus In-Charge. Only Principal/Admin can edit locked attendance.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text("• Bus: ${route.busNumber} (${route.routeNo})")
                    Text("• Event: ${tripType.eventCode} ($dateIso)")
                    Text("• Total Students: ${routeStudents.size}")
                    Text("• Present / Boarded: $boardedCount")
                    Text("• Absent / Not Boarded: $absentCount")
                    if (parentPickupCount > 0) Text("• Parent Pickup: $parentPickupCount")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showLockDialog = false },
                    modifier = Modifier.testTag("bus_review_attendance_button")
                ) {
                    Text("REVIEW ATTENDANCE")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLockDialog = false
                        val nowTime = timeFmt.format(Date())
                        val entriesOut = routeStudents.associate { it.id to (statusMap[it.id] ?: BusBoardingStatus.BOARDED).name }
                        val timesOut = routeStudents.associate { it.id to (timeMap[it.id].orEmpty().ifBlank { nowTime }) }
                        val remarksOut = remarkMap.filterValues { it.isNotBlank() }.toMap()
                        onSubmit(entriesOut, timesOut, remarksOut, true)
                    },
                    modifier = Modifier.testTag("bus_confirm_submit_lock_button")
                ) {
                    Text("SUBMIT & LOCK")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isLocked) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.DirectionsBus,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${tripType.hindiLabel} — ${if (isLocked) "LOCKED" else "OPEN"}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "कुल: ${routeStudents.size} | चढ़े/उपस्थित: $boardedCount | अनुपस्थित: $absentCount" +
                            if (parentPickupCount > 0) " | अभिभावक पिकअप: $parentPickupCount" else "",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isLocked) {
                        Text(
                            text = "यह ${tripType.eventCode} उपस्थिति लॉक है (${existingRecord?.lockedByName.orEmpty()})। लॉक के बाद संपादन केवल प्राचार्य/एडमिन द्वारा ही संभव है।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }

        items(routeStudents, key = { it.id }) { student ->
            val currentStatus = statusMap[student.id] ?: BusBoardingStatus.BOARDED
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(student.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "कक्षा ${student.className}-${student.section} • पिता: ${student.fatherName.ifBlank { "-" }} • ${student.mobileNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!timeMap[student.id].isNullOrBlank()) {
                            Text(
                                text = timeMap[student.id].orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        statusOptions.forEach { option ->
                            FilterChip(
                                selected = currentStatus == option,
                                enabled = !isLocked,
                                onClick = {
                                    statusMap[student.id] = option
                                    timeMap[student.id] = timeFmt.format(Date())
                                },
                                label = { Text(option.shortLabel(tripType), style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("bus_status_${student.id}_${option.name}")
                            )
                        }
                    }

                    if (!isLocked || !remarkMap[student.id].isNullOrBlank()) {
                        OutlinedTextField(
                            value = remarkMap[student.id].orEmpty(),
                            onValueChange = { if (!isLocked) remarkMap[student.id] = it.take(120) },
                            readOnly = isLocked,
                            label = { Text("टिप्पणी (Remarks — वैकल्पिक)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        if (!isLocked && routeStudents.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val nowTime = timeFmt.format(Date())
                            val entriesOut = routeStudents.associate { it.id to (statusMap[it.id] ?: BusBoardingStatus.BOARDED).name }
                            val timesOut = routeStudents.associate { it.id to (timeMap[it.id].orEmpty().ifBlank { nowTime }) }
                            onSubmit(entriesOut, timesOut, remarkMap.filterValues { it.isNotBlank() }.toMap(), false)
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("bus_save_draft_button")
                    ) {
                        Text("ड्राफ्ट सेव")
                    }
                    Button(
                        onClick = { showLockDialog = true },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                            .testTag("bus_submit_lock_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SUBMIT & LOCK", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun BusAssignedStudentsPane(route: BusRoute, students: List<Student>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Route, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("${route.routeName} (${route.routeNo})", fontWeight = FontWeight.Bold)
                    }
                    Text("बस नंबर: ${route.busNumber} • कुल आवंटित विद्यार्थी: ${students.size}", style = MaterialTheme.typography.bodySmall)
                    if (route.stops.isNotBlank()) {
                        Text("स्टॉप: ${route.stops}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        items(students, key = { it.id }) { stu ->
            Card(shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stu.name, fontWeight = FontWeight.Bold)
                    Text("कक्षा ${stu.className}-${stu.section} • पिता: ${stu.fatherName}", style = MaterialTheme.typography.bodySmall)
                    Text("अभिभावक मोबाइल: ${stu.mobileNumber.ifBlank { "उपलब्ध नहीं" }} • ग्राम/पता: ${stu.villageName.ifBlank { stu.address }}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun BusCrewHistoryPane(route: BusRoute, records: List<TransportAttendanceRecord>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (records.isEmpty()) {
            item {
                Text("इस बस (${route.busNumber}) का कोई पुराना उपस्थिति रिकॉर्ड नहीं है।")
            }
        } else {
            items(records.sortedByDescending { it.dateIso }, key = { it.id }) { rec ->
                Card(shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${rec.dateIso} • ${rec.resolvedEventCode}", fontWeight = FontWeight.Bold)
                            Text(
                                rec.resolvedLockStatus.englishLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (rec.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                            )
                        }
                        Text(
                            "कुल: ${rec.totalStudents} | चढ़े/पहुँचे: ${rec.boardedCount + rec.arrivedDroppedCount} | अनुपस्थित: ${rec.absentCount}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text("दर्जकर्ता: ${rec.markedByName} (${rec.markedByRole})", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun BusCrewNotificationsPane(notifications: List<AppNotification>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (notifications.isEmpty()) {
            item { Text("अभी कोई सूचना उपलब्ध नहीं है।") }
        } else {
            items(notifications, key = { it.id }) { n ->
                Card(shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(n.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(n.message, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun BusCrewProfilePane(
    profile: StaffProfile?,
    role: StaffRole,
    route: BusRoute,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(profile?.displayName ?: "Bus Staff", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text("भूमिका: ${role.hindiLabel}")
                Text("स्टाफ आईडी: ${profile?.resolvedUniqueId ?: "-"}")
                Text("मोबाइल: ${profile?.mobileNumber?.ifBlank { "-" } ?: "-"}")
                Text("आवंटित बस: ${route.busNumber} (${route.routeNo} — ${route.routeName})")
                Text("बस प्रभारी शिक्षक: ${route.inchargeTeachersSummary}", style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("लॉगआउट (Sign Out)")
        }
    }
}
