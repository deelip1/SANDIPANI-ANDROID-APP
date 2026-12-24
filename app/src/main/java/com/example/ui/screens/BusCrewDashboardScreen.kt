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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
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
import com.example.data.model.BusCrossRouteRequest
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.CrossRouteRequestStatus
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentBusAttendanceRecord
import com.example.data.model.TransportAttendanceRecord
import com.example.util.AdvancedAttendanceAndPermissionHelper
import com.example.util.BusCrossRouteAndDuplicateEngine
import com.example.util.IstDateTimeHelper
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
    onSignOut: () -> Unit,
    crossRouteRequests: List<BusCrossRouteRequest> = emptyList(),
    busAttendanceForDate: List<StudentBusAttendanceRecord> = emptyList(),
    onSubmitCrossRouteRequest: (
        student: Student,
        route: BusRoute,
        tripType: BusTripType,
        dateIso: String,
        reason: String,
        onSuccess: () -> Unit
    ) -> Unit = { _, _, _, _, _, _ -> },
    onMarkApprovedCrossRoute: (BusCrossRouteRequest, BusBoardingStatus) -> Unit = { _, _ -> },
    fontSizeOption: com.example.util.AppFontSizeOption = com.example.util.AppFontSizeOption.DEFAULT,
    onSelectFontSize: (com.example.util.AppFontSizeOption) -> Unit = {},
    themeOption: com.example.util.AppThemeOption = com.example.util.AppThemeOption.CLASSIC_LIGHT,
    onOpenThemeDialog: (() -> Unit)? = null,
    onOpenZoomDialog: (() -> Unit)? = null,
    onOpenBusReports: (() -> Unit)? = null
) {
    val todayIso = remember { IstDateTimeHelper.todayIsoIst() }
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
                    if (onOpenBusReports != null) {
                        IconButton(
                            onClick = onOpenBusReports,
                            modifier = Modifier.testTag("bus_crew_bus_reports_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureAsPdf,
                                contentDescription = "बस रिपोर्ट व PDF (Bus Reports)"
                            )
                        }
                    }
                    if (onOpenZoomDialog != null) {
                        IconButton(
                            onClick = onOpenZoomDialog,
                            modifier = Modifier.testTag("bus_crew_zoom_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FormatSize,
                                contentDescription = "ऐप ज़ूम स्तर (${com.example.util.DisplayZoomOption.fromScale(fontSizeOption.scaleFactor).percentLabel}) / App Zoom"
                            )
                        }
                    }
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
                        allSchoolStudents = allStudents,
                        existingRecord = transportRecords.firstOrNull {
                            it.dateIso == selectedDateIso &&
                                it.routeNo.equals(activeRoute.routeNo, ignoreCase = true) &&
                                it.resolvedTripType == BusTripType.MORNING_PICKUP
                        },
                        crossRouteRequests = crossRouteRequests,
                        busAttendanceForDate = busAttendanceForDate,
                        isBusy = isBusy,
                        onSubmit = { entries, times, remarks, lock ->
                            onSubmitBusAttendance(
                                selectedDateIso, activeRoute, BusTripType.MORNING_PICKUP,
                                entries, times, remarks, routeStudents, lock
                            )
                        },
                        onSubmitCrossRouteRequest = { stu, reason, onDone ->
                            onSubmitCrossRouteRequest(stu, activeRoute, BusTripType.MORNING_PICKUP, selectedDateIso, reason, onDone)
                        },
                        onMarkApprovedCrossRoute = onMarkApprovedCrossRoute
                    )

                    BusCrewTab.DEPARTURE -> BusEventAttendancePane(
                        dateIso = selectedDateIso,
                        route = activeRoute,
                        tripType = BusTripType.AFTERNOON_DROP,
                        routeStudents = routeStudents,
                        allSchoolStudents = allStudents,
                        existingRecord = transportRecords.firstOrNull {
                            it.dateIso == selectedDateIso &&
                                it.routeNo.equals(activeRoute.routeNo, ignoreCase = true) &&
                                it.resolvedTripType == BusTripType.AFTERNOON_DROP
                        },
                        crossRouteRequests = crossRouteRequests,
                        busAttendanceForDate = busAttendanceForDate,
                        isBusy = isBusy,
                        onSubmit = { entries, times, remarks, lock ->
                            onSubmitBusAttendance(
                                selectedDateIso, activeRoute, BusTripType.AFTERNOON_DROP,
                                entries, times, remarks, routeStudents, lock
                            )
                        },
                        onSubmitCrossRouteRequest = { stu, reason, onDone ->
                            onSubmitCrossRouteRequest(stu, activeRoute, BusTripType.AFTERNOON_DROP, selectedDateIso, reason, onDone)
                        },
                        onMarkApprovedCrossRoute = onMarkApprovedCrossRoute
                    )

                    BusCrewTab.STUDENTS -> BusAssignedStudentsPane(activeRoute, routeStudents)

                    BusCrewTab.HISTORY -> BusCrewHistoryPane(
                        route = activeRoute,
                        records = transportRecords.filter {
                            it.routeNo.equals(activeRoute.routeNo, ignoreCase = true)
                        }
                    )

                    BusCrewTab.NOTIFICATIONS -> BusCrewNotificationsPane(notifications)

                    BusCrewTab.PROFILE -> BusCrewProfilePane(
                        profile = staffProfile,
                        role = effectiveRole,
                        route = activeRoute,
                        fontSizeOption = fontSizeOption,
                        onSelectFontSize = onSelectFontSize,
                        themeOption = themeOption,
                        onOpenThemeDialog = onOpenThemeDialog,
                        onSignOut = onSignOut
                    )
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
    allSchoolStudents: List<Student>,
    existingRecord: TransportAttendanceRecord?,
    crossRouteRequests: List<BusCrossRouteRequest>,
    busAttendanceForDate: List<StudentBusAttendanceRecord>,
    isBusy: Boolean,
    onSubmit: (Map<String, String>, Map<String, String>, Map<String, String>, Boolean) -> Unit,
    onSubmitCrossRouteRequest: (Student, String, () -> Unit) -> Unit,
    onMarkApprovedCrossRoute: (BusCrossRouteRequest, BusBoardingStatus) -> Unit
) {
    val isLocked = existingRecord?.isLocked == true
    val statusOptions = remember(tripType) { BusBoardingStatus.optionsFor(tripType) }
    val statusMap = remember(dateIso, route.id, tripType) { mutableStateMapOf<String, BusBoardingStatus>() }
    val timeMap = remember(dateIso, route.id, tripType) { mutableStateMapOf<String, String>() }
    val remarkMap = remember(dateIso, route.id, tripType) { mutableStateMapOf<String, String>() }
    var showLockDialog by remember { mutableStateOf(false) }
    var showCrossRouteDialog by remember { mutableStateOf(false) }
    var crossRouteSearch by remember { mutableStateOf("") }
    var selectedCrossStudent by remember { mutableStateOf<Student?>(null) }
    var crossRouteReason by remember { mutableStateOf("") }

    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.US) }
    val routeStudentIds = remember(routeStudents) { routeStudents.map { it.id }.toSet() }
    val otherRouteStudents = remember(allSchoolStudents, routeStudentIds) {
        allSchoolStudents.filter { it.id !in routeStudentIds }
    }
    val tripCrossRequests = remember(crossRouteRequests, route.id, route.routeNo, tripType, dateIso) {
        crossRouteRequests.filter {
            it.dateIso == dateIso &&
                it.tripTypeEnum == tripType &&
                (it.requestedBusRouteId == route.id || it.requestedBusRouteNo.equals(route.routeNo, ignoreCase = true))
        }
    }
    val usableApprovedCrossRequests = remember(tripCrossRequests, route.id, route.routeNo, tripType, dateIso) {
        tripCrossRequests.filter { it.isUsableForTrip(route.id, route.routeNo, tripType, dateIso) }
    }
    val existingBusMarkByStudent = remember(busAttendanceForDate, dateIso, tripType) {
        busAttendanceForDate
            .filter { it.dateIso == dateIso && it.eventCode.equals(tripType.eventCode, ignoreCase = true) }
            .associateBy { it.studentId }
    }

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

    if (showCrossRouteDialog) {
        val searchMatches = remember(otherRouteStudents, crossRouteSearch) {
            val q = crossRouteSearch.trim().lowercase(Locale.ROOT)
            if (q.isEmpty()) otherRouteStudents.take(40)
            else otherRouteStudents.filter {
                it.name.lowercase(Locale.ROOT).contains(q) ||
                    it.className.lowercase(Locale.ROOT).contains(q) ||
                    it.busRouteNo.lowercase(Locale.ROOT).contains(q) ||
                    it.fatherName.lowercase(Locale.ROOT).contains(q)
            }.take(40)
        }
        val reasonError = BusCrossRouteAndDuplicateEngine.validateRequestReason(crossRouteReason)
        AlertDialog(
            onDismissRequest = { showCrossRouteDialog = false },
            icon = { Icon(Icons.Default.Route, contentDescription = null) },
            title = { Text("अन्य रूट विशेष बस अनुरोध (Cross-Route Request)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "नियम: प्राचार्य / एडमिन अनुमोदन के बिना अन्य रूट के विद्यार्थी की उपस्थिति दर्ज नहीं की जाएगी। अनुमोदन केवल इस एकल यात्रा (${tripType.eventCode}, $dateIso) के लिए मान्य होगा।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedTextField(
                        value = crossRouteSearch,
                        onValueChange = { crossRouteSearch = it },
                        label = { Text("विद्यार्थी खोजें (नाम / कक्षा / रूट)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(searchMatches, key = { it.id }) { stu ->
                            val picked = selectedCrossStudent?.id == stu.id
                            FilterChip(
                                selected = picked,
                                onClick = { selectedCrossStudent = stu },
                                label = {
                                    Text("${stu.name} (${stu.className}-${stu.section} • मूल रूट: ${stu.busRouteNo.ifBlank { "कोई नहीं" }})")
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    OutlinedTextField(
                        value = crossRouteReason,
                        onValueChange = { crossRouteReason = it.take(200) },
                        label = { Text("अनिवार्य कारण (Mandatory Reason)") },
                        placeholder = { Text("जैसे: मूल बस छूट गई / आपात स्थिति...") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cross_route_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy && selectedCrossStudent != null && reasonError == null,
                    onClick = {
                        val stu = selectedCrossStudent ?: return@Button
                        onSubmitCrossRouteRequest(stu, crossRouteReason.trim()) {
                            selectedCrossStudent = null
                            crossRouteReason = ""
                            crossRouteSearch = ""
                            showCrossRouteDialog = false
                        }
                    },
                    modifier = Modifier.testTag("submit_cross_route_request_btn")
                ) {
                    Text("प्राचार्य अनुमोदन हेतु भेजें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCrossRouteDialog = false }) { Text("रद्द करें") }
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
                    OutlinedButton(
                        onClick = { showCrossRouteDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_cross_route_request_btn")
                    ) {
                        Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("अन्य रूट विद्यार्थी हेतु विशेष अनुमति अनुरोध (Cross-Route Request)")
                    }
                }
            }
        }

        if (usableApprovedCrossRequests.isNotEmpty() || tripCrossRequests.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "अन्य-रूट विशेष एकल-यात्रा अनुमतियाँ (Cross-Route Single Trip)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        usableApprovedCrossRequests.forEach { req ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "${req.studentName} (${req.className}-${req.section}) • स्वीकृत (1 Trip Only)",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "कारण: ${req.reason} • अनुमोदक: ${req.reviewedByName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            enabled = !isBusy,
                                            onClick = { onMarkApprovedCrossRoute(req, BusBoardingStatus.BOARDED) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("mark_cross_boarded_${req.id}")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (tripType == BusTripType.MORNING_PICKUP) "चढ़े (Boarded)" else "प्रस्थान दर्ज करें")
                                        }
                                        OutlinedButton(
                                            enabled = !isBusy,
                                            onClick = { onMarkApprovedCrossRoute(req, BusBoardingStatus.ARRIVED_DROPPED) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(if (tripType == BusTripType.MORNING_PICKUP) "पहुँचे" else "उतरे (Dropped)")
                                        }
                                    }
                                }
                            }
                        }
                        tripCrossRequests
                            .filter { req -> usableApprovedCrossRequests.none { it.id == req.id } }
                            .forEach { req ->
                                val st = req.effectiveStatusForDate(dateIso)
                                Text(
                                    text = "• ${req.studentName} (${req.className}-${req.section}): ${st.hindiLabel} (${st.englishLabel})" +
                                        if (req.reviewerRemarks.isNotBlank()) " — ${req.reviewerRemarks}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (st == CrossRouteRequestStatus.PENDING) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                    }
                }
            }
        }

        items(routeStudents, key = { it.id }) { student ->
            val currentStatus = statusMap[student.id] ?: BusBoardingStatus.BOARDED
            val existingGlobalMark = existingBusMarkByStudent[student.id]
            val markedElsewhere = existingGlobalMark != null &&
                !existingGlobalMark.busRouteNo.equals(route.routeNo, ignoreCase = true)
            val rowReadOnly = isLocked || markedElsewhere
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (markedElsewhere && existingGlobalMark != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "अन्य बस/रूट पर पहले ही दर्ज (Duplicate Blocked): ${existingGlobalMark.boardingStatusEnum.shortLabel(tripType)} • बस ${existingGlobalMark.busNumber} (${existingGlobalMark.busRouteNo}) • दर्जकर्ता: ${existingGlobalMark.markedByName} (${existingGlobalMark.markedByRole}) • ${existingGlobalMark.dateIso} ${existingGlobalMark.markedTimeLabel}" +
                                        (if (existingGlobalMark.reason.isNotBlank()) " • कारण: ${existingGlobalMark.reason}" else "") +
                                        " — संशोधन केवल प्राचार्य/एडमिन द्वारा संभव है।",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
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
                                enabled = !rowReadOnly,
                                onClick = {
                                    statusMap[student.id] = option
                                    timeMap[student.id] = timeFmt.format(Date())
                                },
                                label = { Text(option.shortLabel(tripType), style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("bus_status_${student.id}_${option.name}")
                            )
                        }
                    }

                    if (!rowReadOnly || !remarkMap[student.id].isNullOrBlank()) {
                        OutlinedTextField(
                            value = remarkMap[student.id].orEmpty(),
                            onValueChange = { if (!rowReadOnly) remarkMap[student.id] = it.take(120) },
                            readOnly = rowReadOnly,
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
    fontSizeOption: com.example.util.AppFontSizeOption,
    onSelectFontSize: (com.example.util.AppFontSizeOption) -> Unit,
    themeOption: com.example.util.AppThemeOption,
    onOpenThemeDialog: (() -> Unit)?,
    onSignOut: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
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
        }
        item {
            com.example.ui.components.DisplaySettingsSideBySideCard(
                themeOption = themeOption,
                onOpenThemeDialog = onOpenThemeDialog,
                currentOption = fontSizeOption,
                onSelectOption = onSelectFontSize
            )
        }
        item {
            Button(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("लॉगआउट (Sign Out)")
            }
        }
    }
}
