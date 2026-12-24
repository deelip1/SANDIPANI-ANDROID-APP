package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.CommunicationAndLocationHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class TransportSubTab(val label: String, val tag: String) {
    ATTENDANCE("बस उपस्थिति", "transport_tab_attendance"),
    BUS_REPORTS("बस रिपोर्ट", "transport_tab_bus_reports"),
    ASSIGN_STUDENTS("छात्र रूट", "transport_tab_assign"),
    ROUTES_MASTER("बस व प्रभारी", "transport_tab_routes"),
    CLASSES_MASTER("कक्षा व सेक्शन", "transport_tab_classes")
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TransportManagementScreen(
    settings: SchoolSettings,
    currentUserId: String,
    effectiveRole: StaffRole,
    permissions: EffectivePermissions,
    dateIso: String,
    routes: List<BusRoute>,
    students: List<Student>,
    transportRecords: List<TransportAttendanceRecord>,
    staffProfiles: List<StaffProfile>,
    isBusy: Boolean,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onTodayClick: () -> Unit,
    onSaveBusRoute: (BusRoute, (Boolean) -> Unit) -> Unit,
    onDeleteBusRoute: (BusRoute) -> Unit,
    onSaveTransportAttendance: (
        dateIso: String,
        route: BusRoute,
        tripType: BusTripType,
        entries: Map<String, BusBoardingStatus>,
        entryTimestamps: Map<String, String>
    ) -> Unit,
    onAssignStudentsToRoute: (
        assignIds: List<String>,
        unassignIds: List<String>,
        routeNo: String
    ) -> Unit,
    onUpdateClassesAndSections: (List<String>, List<String>) -> Unit,
    onExportRouteReportPdf: (
        route: BusRoute,
        assignedStudents: List<Student>,
        morningRecord: TransportAttendanceRecord?,
        afternoonRecord: TransportAttendanceRecord?
    ) -> Unit,
    onExportRouteReportCsv: (
        route: BusRoute,
        assignedStudents: List<Student>,
        morningRecord: TransportAttendanceRecord?,
        afternoonRecord: TransportAttendanceRecord?
    ) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenAdminBusRoutes: (() -> Unit)? = null,
    onOpenBusRouteMap: (() -> Unit)? = null,
    onOpenTransportationImport: (() -> Unit)? = null,
    scopedStudents: List<Student> = students,
    teacherAccessScope: com.example.util.TeacherClassAccessScope? = null,
    resolvedAcademicDataScope: com.example.data.model.AcademicDataScopeOverride = com.example.data.model.AcademicDataScopeOverride.ASSIGNED_ONLY
) {
    val context = LocalContext.current
    val schoolName = settings.schoolName.ifBlank { SCHOOL_FULL_NAME_HI }

    val availableTabs = remember(permissions.canManageBusRoutes, permissions.canAssignStudentRoutes, effectiveRole, permissions.isStudentOrParent) {
        buildList {
            add(TransportSubTab.ATTENDANCE)
            if (!effectiveRole.isStudentOrParent && !permissions.isStudentOrParent) {
                add(TransportSubTab.BUS_REPORTS)
            }
            if (permissions.canAssignStudentRoutes) add(TransportSubTab.ASSIGN_STUDENTS)
            if (permissions.canManageBusRoutes) {
                add(TransportSubTab.ROUTES_MASTER)
                add(TransportSubTab.CLASSES_MASTER)
            }
        }
    }
    var selectedTabIndex by remember(availableTabs) { mutableIntStateOf(0) }
    val activeTab = availableTabs.getOrElse(selectedTabIndex) { TransportSubTab.ATTENDANCE }

    val currentStaffUniqueId = remember(staffProfiles, currentUserId) {
        staffProfiles.firstOrNull { (it.userId.ifBlank { it.id }) == currentUserId }?.resolvedUniqueId.orEmpty()
    }

    // Default selected route: prioritize Bus In-Charge Teacher's (1 or 2) own route if applicable
    val preferredRouteId = remember(routes, currentUserId, currentStaffUniqueId) {
        routes.firstOrNull {
            it.isInchargeTeacher(currentUserId, currentStaffUniqueId) ||
                it.isAssignedCrew(currentUserId, currentStaffUniqueId)
        }?.id ?: routes.firstOrNull()?.id.orEmpty()
    }
    var selectedRouteId by remember(preferredRouteId) { mutableStateOf(preferredRouteId) }
    val selectedRoute = remember(routes, selectedRouteId) {
        routes.firstOrNull { it.id == selectedRouteId } ?: routes.firstOrNull()
    }

    var selectedTripType by remember { mutableStateOf(BusTripType.MORNING_PICKUP) }

    // Dialog states
    var showRouteEditor by remember { mutableStateOf(false) }
    var editingRoute by remember { mutableStateOf<BusRoute?>(null) }
    var routePendingDelete by remember { mutableStateOf<BusRoute?>(null) }

    var classDialogState by remember { mutableStateOf<Pair<Boolean, String?>?>(null) } // (isClass, oldNameOrNull)
    var deleteClassOrSectionState by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    if (showRouteEditor) {
        BusRouteEditorDialog(
            initialRoute = editingRoute,
            staffProfiles = staffProfiles,
            isBusy = isBusy,
            onDismiss = {
                showRouteEditor = false
                editingRoute = null
            },
            onSave = { updatedRoute ->
                onSaveBusRoute(updatedRoute) { ok ->
                    if (ok) {
                        showRouteEditor = false
                        editingRoute = null
                    }
                }
            }
        )
    }

    routePendingDelete?.let { target ->
        ConfirmMasterDeleteDialog(
            title = "बस रूट हटाएँ?",
            message = "क्या आप बस रूट '${target.routeNo} (${target.busNumber})' को स्थायी रूप से हटाना चाहते हैं?",
            onDismiss = { routePendingDelete = null },
            onConfirm = {
                onDeleteBusRoute(target)
                routePendingDelete = null
            }
        )
    }

    classDialogState?.let { (isClass, existingVal) ->
        ClassOrSectionEditorDialog(
            title = when {
                isClass && existingVal == null -> "नई कक्षा जोड़ें (Add Class)"
                isClass -> "कक्षा संपादित करें (Edit Class)"
                existingVal == null -> "नया सेक्शन जोड़ें (Add Section)"
                else -> "सेक्शन संपादित करें (Edit Section)"
            },
            fieldLabel = if (isClass) "कक्षा का नाम (जैसे: 10, 12, KG-1)" else "सेक्शन (जैसे: A, B, C, E)",
            placeholder = if (isClass) "12" else "E",
            initialValue = existingVal.orEmpty(),
            onDismiss = { classDialogState = null },
            onConfirm = { newVal ->
                if (isClass) {
                    val list = settings.effectiveClasses.toMutableList()
                    if (existingVal == null) {
                        if (!list.contains(newVal)) list.add(newVal)
                    } else {
                        val idx = list.indexOf(existingVal)
                        if (idx >= 0) list[idx] = newVal
                    }
                    onUpdateClassesAndSections(list, settings.effectiveSections)
                } else {
                    val normalized = newVal.uppercase()
                    val list = settings.effectiveSections.toMutableList()
                    if (existingVal == null) {
                        if (!list.contains(normalized)) list.add(normalized)
                    } else {
                        val idx = list.indexOf(existingVal)
                        if (idx >= 0) list[idx] = normalized
                    }
                    onUpdateClassesAndSections(settings.effectiveClasses, list)
                }
                classDialogState = null
            }
        )
    }

    deleteClassOrSectionState?.let { (isClass, itemName) ->
        ConfirmMasterDeleteDialog(
            title = if (isClass) "कक्षा '$itemName' हटाएँ?" else "सेक्शन '$itemName' हटाएँ?",
            message = "यह आइटम विद्यालय की सक्रिय सूची से हटा दिया जाएगा। पुराने विद्यार्थी रिकॉर्ड सुरक्षित रहेंगे।",
            onDismiss = { deleteClassOrSectionState = null },
            onConfirm = {
                if (isClass) {
                    val next = settings.effectiveClasses.filterNot { it == itemName }
                    if (next.isEmpty()) {
                        onShowMessage("कम से कम 1 कक्षा होना आवश्यक है।")
                    } else {
                        onUpdateClassesAndSections(next, settings.effectiveSections)
                    }
                } else {
                    val next = settings.effectiveSections.filterNot { it == itemName }
                    if (next.isEmpty()) {
                        onShowMessage("कम से कम 1 सेक्शन होना आवश्यक है।")
                    } else {
                        onUpdateClassesAndSections(settings.effectiveClasses, next)
                    }
                }
                deleteClassOrSectionState = null
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Gradient Transport Header Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(listOf(RoyalIndigoDark, RoyalIndigo))
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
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
                        shape = CircleShape,
                        color = SaffronGold,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.DirectionsBus,
                                contentDescription = "विद्यालय बस परिवहन",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (effectiveRole.isTransportCrew) {
                                "बस चालक / कंडक्टर पोर्टल"
                            } else {
                                "स्कूल बस परिवहन व रूट प्रबंधन"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${routes.size} रूट • ${students.count { it.busRouteNo.isNotBlank() }} बस विद्यार्थी • ${effectiveRole.hindiLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SaffronContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onOpenBusRouteMap != null) {
                        FilledTonalButton(
                            onClick = onOpenBusRouteMap,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("transport_open_live_map_button")
                        ) {
                            Icon(Icons.Default.Map, contentDescription = "लाइव बस मैप", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("मैप", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (permissions.canManageBusRoutes) {
                        FilledTonalButton(
                            onClick = {
                                editingRoute = null
                                showRouteEditor = true
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("transport_quick_add_route_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("नया रूट", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Role-scoped sub-tabs
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTabIndex.coerceIn(0, availableTabs.lastIndex),
            edgePadding = 12.dp
        ) {
            availableTabs.forEachIndexed { idx, tab ->
                Tab(
                    selected = selectedTabIndex == idx,
                    onClick = { selectedTabIndex = idx },
                    text = {
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (selectedTabIndex == idx) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier.testTag(tab.tag)
                )
            }
        }

        when (activeTab) {
            TransportSubTab.ATTENDANCE -> BusAttendanceTabContent(
                schoolName = schoolName,
                currentUserId = currentUserId,
                currentStaffUniqueId = currentStaffUniqueId,
                effectiveRole = effectiveRole,
                permissions = permissions,
                dateIso = dateIso,
                routes = routes,
                selectedRoute = selectedRoute,
                onSelectRoute = { selectedRouteId = it.id },
                selectedTripType = selectedTripType,
                onSelectTripType = { selectedTripType = it },
                students = students,
                transportRecords = transportRecords,
                isBusy = isBusy,
                onPrevDay = onPrevDay,
                onNextDay = onNextDay,
                onTodayClick = onTodayClick,
                onSaveTransportAttendance = onSaveTransportAttendance,
                onExportPdf = onExportRouteReportPdf,
                onExportCsv = onExportRouteReportCsv,
                onOpenCreateRoute = {
                    editingRoute = null
                    showRouteEditor = true
                },
                onShowMessage = onShowMessage,
                context = context
            )

            TransportSubTab.ASSIGN_STUDENTS -> AssignStudentsToRouteTabContent(
                routes = routes,
                selectedRoute = selectedRoute,
                onSelectRoute = { selectedRouteId = it.id },
                students = students,
                availableClasses = settings.effectiveClasses,
                isBusy = isBusy,
                onSaveAssignment = onAssignStudentsToRoute
            )

            TransportSubTab.ROUTES_MASTER -> RoutesAndInchargeMasterTabContent(
                routes = routes,
                students = students,
                transportRecords = transportRecords,
                dateIso = dateIso,
                onAddRoute = {
                    editingRoute = null
                    showRouteEditor = true
                },
                onEditRoute = { route ->
                    editingRoute = route
                    showRouteEditor = true
                },
                onDeleteRoute = { route ->
                    routePendingDelete = route
                },
                onExportPdf = onExportRouteReportPdf,
                onExportCsv = onExportRouteReportCsv,
                onOpenAdminBusRoutes = onOpenAdminBusRoutes,
                onOpenTransportationImport = onOpenTransportationImport
            )

            TransportSubTab.BUS_REPORTS -> {
                val matchedStaff = remember(staffProfiles, currentUserId) {
                    staffProfiles.firstOrNull { (it.userId.ifBlank { it.id }) == currentUserId }
                }
                BusReportsScreen(
                    schoolName = schoolName,
                    dateIso = dateIso,
                    currentUserId = currentUserId,
                    currentUserName = matchedStaff?.displayName.orEmpty().ifBlank { effectiveRole.hindiLabel },
                    effectiveRole = effectiveRole,
                    staffProfile = matchedStaff,
                    permissions = permissions,
                    allStudents = students,
                    scopedStudents = scopedStudents,
                    accessibleRoutes = routes,
                    teacherAccessScope = teacherAccessScope,
                    resolvedAcademicDataScope = resolvedAcademicDataScope,
                    initialTab = 0,
                    showTopBar = false,
                    onShowMessage = onShowMessage,
                    onBack = { selectedTabIndex = 0 }
                )
            }

            TransportSubTab.CLASSES_MASTER -> ClassesAndSectionsMasterTabContent(
                classes = settings.effectiveClasses,
                sections = settings.effectiveSections,
                students = students,
                onAddClass = { classDialogState = true to null },
                onEditClass = { cls -> classDialogState = true to cls },
                onDeleteClass = { cls -> deleteClassOrSectionState = true to cls },
                onAddSection = { classDialogState = false to null },
                onEditSection = { sec -> classDialogState = false to sec },
                onDeleteSection = { sec -> deleteClassOrSectionState = false to sec }
            )
        }
    }
}

@Composable
private fun BusAttendanceTabContent(
    schoolName: String,
    currentUserId: String,
    currentStaffUniqueId: String,
    effectiveRole: StaffRole,
    permissions: EffectivePermissions,
    dateIso: String,
    routes: List<BusRoute>,
    selectedRoute: BusRoute?,
    onSelectRoute: (BusRoute) -> Unit,
    selectedTripType: BusTripType,
    onSelectTripType: (BusTripType) -> Unit,
    students: List<Student>,
    transportRecords: List<TransportAttendanceRecord>,
    isBusy: Boolean,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onTodayClick: () -> Unit,
    onSaveTransportAttendance: (
        String,
        BusRoute,
        BusTripType,
        Map<String, BusBoardingStatus>,
        Map<String, String>
    ) -> Unit,
    onExportPdf: (BusRoute, List<Student>, TransportAttendanceRecord?, TransportAttendanceRecord?) -> Unit,
    onExportCsv: (BusRoute, List<Student>, TransportAttendanceRecord?, TransportAttendanceRecord?) -> Unit,
    onOpenCreateRoute: () -> Unit,
    onShowMessage: (String) -> Unit,
    context: Context
) {
    if (routes.isEmpty() || selectedRoute == null) {
        EmptyBusRoutePrompt(
            isTransportCrew = effectiveRole.isTransportCrew,
            canCreateRoute = permissions.canManageBusRoutes,
            currentUserId = currentUserId,
            onCreateRoute = onOpenCreateRoute,
            onCopyUid = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Transport UID", currentUserId))
                onShowMessage("आपका यूज़र UID कॉपी किया गया — प्रिंसिपल को साझा करें।")
            }
        )
        return
    }

    val routeStudents = remember(students, selectedRoute.routeNo) {
        students.filter {
            it.busRouteNo.trim().equals(selectedRoute.routeNo.trim(), ignoreCase = true)
        }.sortedWith(compareBy({ it.className }, { it.section }, { it.name.lowercase() }))
    }

    val morningRecord = remember(transportRecords, dateIso, selectedRoute) {
        transportRecords.firstOrNull {
            it.dateIso == dateIso &&
                (it.routeId == selectedRoute.id || it.routeNo.equals(selectedRoute.routeNo, ignoreCase = true)) &&
                it.tripType == BusTripType.MORNING_PICKUP.name
        }
    }
    val afternoonRecord = remember(transportRecords, dateIso, selectedRoute) {
        transportRecords.firstOrNull {
            it.dateIso == dateIso &&
                (it.routeId == selectedRoute.id || it.routeNo.equals(selectedRoute.routeNo, ignoreCase = true)) &&
                it.tripType == BusTripType.AFTERNOON_DROP.name
        }
    }
    val currentRecord = if (selectedTripType == BusTripType.MORNING_PICKUP) morningRecord else afternoonRecord

    val draftStatuses = remember(selectedRoute.id, dateIso, selectedTripType) {
        mutableStateMapOf<String, BusBoardingStatus>()
    }
    val draftTimestamps = remember(selectedRoute.id, dateIso, selectedTripType) {
        mutableStateMapOf<String, String>()
    }

    LaunchedEffect(routeStudents, currentRecord, selectedRoute.id, dateIso, selectedTripType) {
        draftStatuses.clear()
        draftTimestamps.clear()
        routeStudents.forEach { stu ->
            val savedRaw = currentRecord?.entries?.get(stu.id)
            if (savedRaw != null) {
                draftStatuses[stu.id] = BusBoardingStatus.safeValueOf(savedRaw)
            }
            val savedTime = currentRecord?.entryTimestamps?.get(stu.id)
            if (!savedTime.isNullOrBlank()) {
                draftTimestamps[stu.id] = savedTime
            }
        }
    }

    val currentTimeFormatter = remember { SimpleDateFormat("hh:mm a", Locale.US) }
    val boardedCount = draftStatuses.values.count { it == BusBoardingStatus.BOARDED }
    val arrivedDroppedCount = draftStatuses.values.count { it == BusBoardingStatus.ARRIVED_DROPPED }
    val absentCount = draftStatuses.values.count { it == BusBoardingStatus.ABSENT }

    val canMarkCurrentRoute = permissions.actingAsPrincipal ||
        effectiveRole.isTransportCrew ||
        (effectiveRole == StaffRole.TEACHER && (
            selectedRoute.isInchargeTeacher(currentUserId, currentStaffUniqueId) ||
                permissions.canMarkTransportAttendance
            ))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Date Selector Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onPrevDay) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "पिछला दिन")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Today, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "दिनांक: $dateIso",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onTodayClick) { Text("आज") }
                        IconButton(onClick = onNextDay) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "अगला दिन")
                        }
                    }
                }
            }
        }

        // Route Selector Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(routes, key = { it.id.ifBlank { it.routeNo } }) { route ->
                    val isMyIncharge = route.isInchargeTeacher(currentUserId, currentStaffUniqueId)
                    val isSelected = route.id == selectedRoute.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectRoute(route) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.DirectionsBus,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = buildString {
                                    append("${route.routeNo} (${route.busNumber})")
                                    if (isMyIncharge) append(" ★ प्रभारी")
                                }
                            )
                        },
                        modifier = Modifier.testTag("select_route_chip_${route.routeNo}")
                    )
                }
            }
        }

        // Selected Bus Details + Crew + Bus In-Charge Teacher Card + Export Report Buttons
        item {
            BusRouteSummaryDetailCard(
                route = selectedRoute,
                assignedStudentCount = routeStudents.size,
                isCurrentUserIncharge = selectedRoute.isInchargeTeacher(currentUserId, currentStaffUniqueId),
                onCallPhone = { phone ->
                    CommunicationAndLocationHelper.openPhoneDialer(context, phone)
                        .onFailure { onShowMessage("मान्य मोबाइल नंबर उपलब्ध नहीं है।") }
                },
                onExportPdf = { onExportPdf(selectedRoute, routeStudents, morningRecord, afternoonRecord) },
                onExportCsv = { onExportCsv(selectedRoute, routeStudents, morningRecord, afternoonRecord) },
                onShareSummaryWhatsApp = {
                    val timeNow = currentTimeFormatter.format(Date())
                    val msg = buildString {
                        appendLine("🚌 *बस रूट उपस्थिति रिपोर्ट — $schoolName*")
                        appendLine("📅 दिनांक: $dateIso | समय: $timeNow")
                        appendLine("🛣️ रूट: ${selectedRoute.routeNo} (${selectedRoute.routeName}) | बस: ${selectedRoute.busNumber}")
                        appendLine("🔄 यात्रा: ${selectedTripType.hindiLabel}")
                        appendLine("👨‍✈️ चालक: ${selectedRoute.driverName.ifBlank { "-" }} | कंडक्टर: ${selectedRoute.conductorName.ifBlank { "-" }}")
                        appendLine("👩‍🏫 बस प्रभारी शिक्षक 1 (आगमन): ${selectedRoute.inchargeTeacherName.ifBlank { "-" }}")
                        if (selectedRoute.inchargeTeacher2Name.isNotBlank()) {
                            appendLine("👨‍🏫 बस प्रभारी शिक्षक 2 (प्रस्थान): ${selectedRoute.inchargeTeacher2Name}")
                        }
                        appendLine("📊 कुल छात्र: ${routeStudents.size} | बोर्डेड: $boardedCount | पहुँचे/उतरे: $arrivedDroppedCount | अनुपस्थित: $absentCount")
                    }
                    CommunicationAndLocationHelper.shareTextToWhatsAppGroup(context, msg)
                        .onFailure { onShowMessage("WhatsApp शेयर विफल।") }
                }
            )
        }

        // Trip Type Toggle (Morning Pickup vs Afternoon Drop)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BusTripType.entries.forEach { trip ->
                    val selected = selectedTripType == trip
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTripType(trip) }
                            .testTag("trip_type_${trip.name}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = trip.hindiLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = trip.englishLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Already Marked By Banner for Cross-Checking (visible to Teachers, Principal & Crew)
        if (currentRecord != null) {
            item {
                val markerRole = StaffRole.safeValueOf(currentRecord.markedByRole)
                val markerRoleLabel = when (markerRole) {
                    StaffRole.BUS_STAFF -> "बस स्टाफ (Bus Staff)"
                    StaffRole.BUS_INCHARGE -> "बस प्रभारी (Bus In-Charge)"
                    StaffRole.DRIVER -> "चालक (Driver)"
                    StaffRole.CONDUCTOR -> "कंडक्टर (Conductor)"
                    StaffRole.TEACHER -> "बस प्रभारी शिक्षक (Bus In-Charge)"
                    StaffRole.PRINCIPAL, StaffRole.ADMIN -> "प्रिंसिपल / एडमिन"
                    else -> markerRole.hindiLabel
                }
                val markerName = currentRecord.markedByName.ifBlank { markerRoleLabel }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldPresentContainer.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transport_already_marked_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "उपस्थिति पहले से दर्ज",
                            tint = EmeraldPresent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "उपस्थिति पहले से दर्ज — क्रॉस-चेक करें (Already Marked)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPresent
                            )
                            Text(
                                text = "दर्जकर्ता: $markerName ($markerRoleLabel) • ${currentRecord.entries.size} छात्र दर्ज (${selectedTripType.hindiLabel})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Live KPI Strip + Mark All Boarded Quick Button
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        MiniTransportStat("कुल", "${routeStudents.size}", MaterialTheme.colorScheme.primary)
                        MiniTransportStat("बोर्डेड", "$boardedCount", SaffronGold)
                        MiniTransportStat(
                            if (selectedTripType == BusTripType.MORNING_PICKUP) "पहुँचे" else "उतरे",
                            "$arrivedDroppedCount",
                            EmeraldPresent
                        )
                        MiniTransportStat("अनुपस्थित", "$absentCount", CrimsonAbsent)
                    }
                    if (canMarkCurrentRoute && routeStudents.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val now = currentTimeFormatter.format(Date())
                                    routeStudents.forEach { s ->
                                        draftStatuses[s.id] = BusBoardingStatus.BOARDED
                                        draftTimestamps[s.id] = now
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("mark_all_boarded_button")
                            ) {
                                Text("सभी बोर्डेड करें", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = {
                                    val now = currentTimeFormatter.format(Date())
                                    routeStudents.forEach { s ->
                                        draftStatuses[s.id] = BusBoardingStatus.ARRIVED_DROPPED
                                        draftTimestamps[s.id] = now
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("mark_all_arrived_button")
                            ) {
                                Text(
                                    if (selectedTripType == BusTripType.MORNING_PICKUP) "सभी स्कूल पहुँचे" else "सभी सुरक्षित उतरे",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Student Boarding Cards
        if (routeStudents.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "इस रूट (${selectedRoute.routeNo}) पर अभी कोई विद्यार्थी आवंटित नहीं है।",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "'छात्र रूट' टैब में जाकर विद्यार्थियों को इस बस रूट में जोड़ें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(routeStudents, key = { it.id }) { student ->
                val currentStatus = draftStatuses[student.id]
                val currentTime = draftTimestamps[student.id].orEmpty()

                BusStudentAttendanceRowCard(
                    student = student,
                    tripType = selectedTripType,
                    status = currentStatus,
                    timeLabel = currentTime,
                    canEdit = canMarkCurrentRoute,
                    hasInchargePhone = selectedRoute.primaryAvailableInchargeMobile.isNotBlank(),
                    onSelectStatus = { nextStatus ->
                        val now = currentTimeFormatter.format(Date())
                        draftStatuses[student.id] = nextStatus
                        draftTimestamps[student.id] = now
                    },
                    onSendParentWhatsApp = {
                        val effectiveStatus = currentStatus ?: BusBoardingStatus.BOARDED
                        val stamp = currentTime.ifBlank { currentTimeFormatter.format(Date()) }
                        val msg = CommunicationAndLocationHelper.buildBusBoardingAlertMessage(
                            student = student,
                            route = selectedRoute,
                            tripType = selectedTripType,
                            status = effectiveStatus,
                            dateIso = dateIso,
                            timeLabel = stamp,
                            schoolName = schoolName
                        )
                        val phone = student.mobileNumber.ifBlank { student.alternateMobile }
                        CommunicationAndLocationHelper.openWhatsAppChat(context, phone, msg)
                            .onFailure { onShowMessage(it.localizedMessage ?: "अभिभावक का मान्य मोबाइल नंबर नहीं है।") }
                    },
                    onSendParentSms = {
                        val effectiveStatus = currentStatus ?: BusBoardingStatus.BOARDED
                        val stamp = currentTime.ifBlank { currentTimeFormatter.format(Date()) }
                        val msg = CommunicationAndLocationHelper.buildBusBoardingAlertMessage(
                            student = student,
                            route = selectedRoute,
                            tripType = selectedTripType,
                            status = effectiveStatus,
                            dateIso = dateIso,
                            timeLabel = stamp,
                            schoolName = schoolName
                        )
                        val phone = student.mobileNumber.ifBlank { student.alternateMobile }
                        CommunicationAndLocationHelper.openSmsMessage(context, phone, msg)
                            .onFailure { onShowMessage(it.localizedMessage ?: "अभिभावक का मान्य मोबाइल नंबर नहीं है।") }
                    },
                    onNotifyTeacher = {
                        val effectiveStatus = currentStatus ?: BusBoardingStatus.BOARDED
                        val stamp = currentTime.ifBlank { currentTimeFormatter.format(Date()) }
                        val msg = CommunicationAndLocationHelper.buildBusBoardingAlertMessage(
                            student = student,
                            route = selectedRoute,
                            tripType = selectedTripType,
                            status = effectiveStatus,
                            dateIso = dateIso,
                            timeLabel = stamp,
                            schoolName = schoolName
                        )
                        val targetInchargePhone = selectedRoute.primaryAvailableInchargeMobile
                        CommunicationAndLocationHelper.openWhatsAppChat(context, targetInchargePhone, msg)
                            .onFailure {
                                CommunicationAndLocationHelper.openSmsMessage(context, targetInchargePhone, msg)
                                    .onFailure { err -> onShowMessage(err.localizedMessage ?: "बस प्रभारी शिक्षक का मोबाइल नंबर नहीं है।") }
                            }
                    }
                )
            }

            // Save Transport Attendance CTA
            if (canMarkCurrentRoute) {
                item {
                    Button(
                        onClick = {
                            val now = currentTimeFormatter.format(Date())
                            val finalEntries = routeStudents.associate { s ->
                                s.id to (draftStatuses[s.id] ?: BusBoardingStatus.ABSENT)
                            }
                            val finalTimes = routeStudents.associate { s ->
                                s.id to (draftTimestamps[s.id]?.ifBlank { now } ?: now)
                            }
                            onSaveTransportAttendance(
                                dateIso,
                                selectedRoute,
                                selectedTripType,
                                finalEntries,
                                finalTimes
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_transport_attendance_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "बस उपस्थिति सेव करें (${selectedRoute.routeNo} • ${selectedTripType.hindiLabel})",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun BusRouteSummaryDetailCard(
    route: BusRoute,
    assignedStudentCount: Int,
    isCurrentUserIncharge: Boolean,
    onCallPhone: (String) -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onShareSummaryWhatsApp: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${route.routeNo} — ${route.routeName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "बस क्र.: ${route.busNumber} • कुल छात्र: $assignedStudentCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isCurrentUserIncharge) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EmeraldPresentContainer
                    ) {
                        Text(
                            text = "मेरी प्रभारी बस",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPresent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (route.stops.isNotBlank()) {
                Text(
                    text = "स्टॉपेज: ${route.stops}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            CrewContactRow(
                "चालक (Driver)",
                listOf(route.driverName, route.driverStaffId.takeIf { it.isNotBlank() }?.let { "[$it]" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" "),
                route.driverMobile,
                onCallPhone
            )
            CrewContactRow(
                "कंडक्टर (Conductor)",
                listOf(route.conductorName, route.conductorStaffId.takeIf { it.isNotBlank() }?.let { "[$it]" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" "),
                route.conductorMobile,
                onCallPhone
            )
            CrewContactRow(
                "बस प्रभारी शिक्षक 1 (आगमन)",
                listOf(route.inchargeTeacherName, route.inchargeTeacherStaffId.takeIf { it.isNotBlank() }?.let { "[$it]" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" "),
                route.inchargeTeacherMobile,
                onCallPhone
            )
            CrewContactRow(
                "बस प्रभारी शिक्षक 2 (प्रस्थान)",
                listOf(route.inchargeTeacher2Name, route.inchargeTeacher2StaffId.takeIf { it.isNotBlank() }?.let { "[$it]" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" "),
                route.inchargeTeacher2Mobile,
                onCallPhone
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onExportPdf,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_route_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF रिपोर्ट", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_route_csv_button")
                ) {
                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CSV रिपोर्ट", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onShareSummaryWhatsApp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_route_whatsapp_summary")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("WhatsApp", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CrewContactRow(
    roleLabel: String,
    name: String,
    mobile: String,
    onCall: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$roleLabel: ${name.ifBlank { "अनिर्धारित (Not Mapped)" }}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (mobile.isNotBlank()) {
                Text(
                    text = mobile,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (mobile.isNotBlank()) {
            IconButton(
                onClick = { onCall(mobile) },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "$roleLabel को कॉल करें",
                    tint = EmeraldPresent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun BusStudentAttendanceRowCard(
    student: Student,
    tripType: BusTripType,
    status: BusBoardingStatus?,
    timeLabel: String,
    canEdit: Boolean,
    hasInchargePhone: Boolean,
    onSelectStatus: (BusBoardingStatus) -> Unit,
    onSendParentWhatsApp: () -> Unit,
    onSendParentSms: () -> Unit,
    onNotifyTeacher: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bus_student_card_${student.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "कक्षा ${student.className}-${student.section} • पिता: ${student.fatherName.ifBlank { "-" }} • ${student.villageName.ifBlank { "-" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (timeLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Boarding / Arrival / Departure / Absent chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BusBoardingStatus.optionsFor(tripType).take(3).forEach { option ->
                    val isSelected = status == option
                    val (bg, fg) = when (option) {
                        BusBoardingStatus.BOARDED -> SaffronContainer to SaffronGold
                        BusBoardingStatus.ARRIVED_DROPPED -> EmeraldPresentContainer to EmeraldPresent
                        BusBoardingStatus.ABSENT -> CrimsonAbsentContainer to CrimsonAbsent
                        BusBoardingStatus.LATE -> SaffronContainer to SaffronGold
                        BusBoardingStatus.PARENT_PICKUP -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
                        BusBoardingStatus.LEFT_INDEPENDENTLY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
                        BusBoardingStatus.NOT_ASSIGNED_TO_BUS -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { if (canEdit) onSelectStatus(option) },
                        enabled = canEdit,
                        label = {
                            Text(
                                text = option.shortLabel(tripType),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = bg,
                            selectedLabelColor = fg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bus_status_${student.id}_${option.name}")
                    )
                }
            }

            // 1-Tap Parent WhatsApp, Parent SMS & Bus In-Charge Teacher Alert Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = onSendParentWhatsApp,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = EmeraldPresent,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Parent WA", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("parent_whatsapp_alert_${student.id}")
                )
                AssistChip(
                    onClick = onSendParentSms,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Sms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Parent SMS", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("parent_sms_alert_${student.id}")
                )
                if (hasInchargePhone) {
                    AssistChip(
                        onClick = onNotifyTeacher,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.SupervisorAccount,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("प्रभारी Alert", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("teacher_alert_${student.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun AssignStudentsToRouteTabContent(
    routes: List<BusRoute>,
    selectedRoute: BusRoute?,
    onSelectRoute: (BusRoute) -> Unit,
    students: List<Student>,
    availableClasses: List<String>,
    isBusy: Boolean,
    onSaveAssignment: (assignIds: List<String>, unassignIds: List<String>, routeNo: String) -> Unit
) {
    if (routes.isEmpty() || selectedRoute == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "विद्यार्थी जोड़ने से पहले कम से कम एक बस रूट बनाया जाना आवश्यक है।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var classFilter by remember { mutableStateOf("ALL") }

    val initialAssignedIds = remember(students, selectedRoute.routeNo) {
        students.filter { it.busRouteNo.trim().equals(selectedRoute.routeNo.trim(), ignoreCase = true) }
            .map { it.id }
            .toSet()
    }
    var selectedIds by remember(selectedRoute.id, initialAssignedIds) {
        mutableStateOf(initialAssignedIds)
    }

    val filteredStudents = remember(students, searchQuery, classFilter) {
        val q = searchQuery.trim().lowercase()
        students.filter { s ->
            val matchClass = classFilter == "ALL" || s.className.equals(classFilter, ignoreCase = true)
            val matchQuery = q.isBlank() ||
                s.name.lowercase().contains(q) ||
                s.fatherName.lowercase().contains(q) ||
                s.villageName.lowercase().contains(q) ||
                s.busRouteNo.lowercase().contains(q)
            matchClass && matchQuery
        }.sortedWith(compareBy({ it.className }, { it.section }, { it.name.lowercase() }))
    }

    val toAssign = remember(selectedIds, initialAssignedIds) {
        (selectedIds - initialAssignedIds).toList()
    }
    val toUnassign = remember(selectedIds, initialAssignedIds) {
        (initialAssignedIds - selectedIds).toList()
    }
    val pendingChanges = toAssign.size + toUnassign.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "विद्यार्थी ↔ बस रूट असाइनमेंट (Assign Students to Bus Route)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(routes, key = { it.id.ifBlank { it.routeNo } }) { route ->
                    FilterChip(
                        selected = route.id == selectedRoute.id,
                        onClick = { onSelectRoute(route) },
                        label = { Text("${route.routeNo} (${route.busNumber})") }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("विद्यार्थी का नाम, पिता या गांव खोजें...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("assign_route_student_search")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = classFilter == "ALL",
                        onClick = { classFilter = "ALL" },
                        label = { Text("सभी कक्षाएं") }
                    )
                }
                items(availableClasses) { cls ->
                    FilterChip(
                        selected = classFilter == cls,
                        onClick = { classFilter = cls },
                        label = { Text("कक्षा $cls") }
                    )
                }
            }
        }

        item {
            Button(
                onClick = {
                    onSaveAssignment(toAssign, toUnassign, selectedRoute.routeNo)
                },
                enabled = pendingChanges > 0 && !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_route_assignments_button")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (pendingChanges > 0) {
                        "रूट '${selectedRoute.routeNo}' में $pendingChanges बदलाव सेव करें"
                    } else {
                        "रूट '${selectedRoute.routeNo}' में ${selectedIds.size} छात्र चयनित"
                    }
                )
            }
        }

        items(filteredStudents, key = { it.id }) { student ->
            val checked = student.id in selectedIds
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        selectedIds = if (checked) selectedIds - student.id else selectedIds + student.id
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            selectedIds = if (isChecked) selectedIds + student.id else selectedIds - student.id
                        }
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "कक्षा ${student.className}-${student.section} • गांव: ${student.villageName.ifBlank { "-" }} • वर्तमान रूट: ${student.busRouteNo.ifBlank { "कोई नहीं" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun RoutesAndInchargeMasterTabContent(
    routes: List<BusRoute>,
    students: List<Student>,
    transportRecords: List<TransportAttendanceRecord>,
    dateIso: String,
    onAddRoute: () -> Unit,
    onEditRoute: (BusRoute) -> Unit,
    onDeleteRoute: (BusRoute) -> Unit,
    onExportPdf: (BusRoute, List<Student>, TransportAttendanceRecord?, TransportAttendanceRecord?) -> Unit,
    onExportCsv: (BusRoute, List<Student>, TransportAttendanceRecord?, TransportAttendanceRecord?) -> Unit,
    onOpenAdminBusRoutes: (() -> Unit)? = null,
    onOpenTransportationImport: (() -> Unit)? = null
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAddRoute,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("add_bus_route_master_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("नया बस रूट व प्रभारी शिक्षक जोड़ें (Add Bus Route)")
                }
                if (onOpenTransportationImport != null) {
                    FilledTonalButton(
                        onClick = onOpenTransportationImport,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("transport_tab_import_data_button")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Import Transportation Data (Excel / CSV)")
                    }
                }
                if (onOpenAdminBusRoutes != null) {
                    OutlinedButton(
                        onClick = onOpenAdminBusRoutes,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_full_admin_bus_routes_button")
                    ) {
                        Icon(Icons.Default.DirectionsBus, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("पूर्ण एडमिन बस रूट कंसोल खोलें (Search & Manage)")
                    }
                }
            }
        }

        if (routes.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "अभी कोई बस रूट दर्ज नहीं है। ऊपर बटन दबाकर बस नंबर, चालक, कंडक्टर व बस प्रभारी शिक्षक जोड़ें।",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(routes, key = { it.id.ifBlank { it.routeNo } }) { route ->
                val routeStudents = remember(students, route.routeNo) {
                    students.filter { it.busRouteNo.trim().equals(route.routeNo.trim(), ignoreCase = true) }
                }
                val mRec = transportRecords.firstOrNull {
                    it.dateIso == dateIso &&
                        (it.routeId == route.id || it.routeNo.equals(route.routeNo, ignoreCase = true)) &&
                        it.tripType == BusTripType.MORNING_PICKUP.name
                }
                val aRec = transportRecords.firstOrNull {
                    it.dateIso == dateIso &&
                        (it.routeId == route.id || it.routeNo.equals(route.routeNo, ignoreCase = true)) &&
                        it.tripType == BusTripType.AFTERNOON_DROP.name
                }

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("master_route_card_${route.routeNo}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${route.routeNo} — ${route.routeName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "बस नं.: ${route.busNumber} • आवंटित छात्र: ${routeStudents.size}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { onEditRoute(route) },
                                    modifier = Modifier.testTag("edit_route_${route.routeNo}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "रूट एडिट करें")
                                }
                                IconButton(
                                    onClick = { onDeleteRoute(route) },
                                    modifier = Modifier.testTag("delete_route_${route.routeNo}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "रूट हटाएं", tint = CrimsonAbsent)
                                }
                            }
                        }

                        if (route.stops.isNotBlank()) {
                            Text(
                                text = "स्टॉपेज: ${route.stops}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "चालक: ${route.driverName.ifBlank { "-" }} (${route.driverMobile.ifBlank { "-" }})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "कंडक्टर: ${route.conductorName.ifBlank { "-" }} (${route.conductorMobile.ifBlank { "-" }})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "बस प्रभारी शिक्षक 1 (आगमन): ${route.inchargeTeacherName.ifBlank { "अनिर्धारित" }} (${route.inchargeTeacherMobile.ifBlank { "-" }})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "बस प्रभारी शिक्षक 2 (प्रस्थान): ${route.inchargeTeacher2Name.ifBlank { "अनिर्धारित" }} (${route.inchargeTeacher2Mobile.ifBlank { "-" }})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onExportPdf(route, routeStudents, mRec, aRec) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("रूट PDF", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { onExportCsv(route, routeStudents, mRec, aRec) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("रूट CSV", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun ClassesAndSectionsMasterTabContent(
    classes: List<String>,
    sections: List<String>,
    students: List<Student>,
    onAddClass: () -> Unit,
    onEditClass: (String) -> Unit,
    onDeleteClass: (String) -> Unit,
    onAddSection: () -> Unit,
    onEditSection: (String) -> Unit,
    onDeleteSection: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Classes Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Class, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "कक्षाएं प्रबंधन (Classes — ${classes.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FilledTonalButton(
                            onClick = onAddClass,
                            modifier = Modifier.testTag("add_class_master_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("कक्षा जोड़ें")
                        }
                    }

                    classes.forEach { cls ->
                        val count = students.count { it.className.equals(cls, ignoreCase = true) }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "कक्षा $cls",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "$count नामांकित विद्यार्थी",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { onEditClass(cls) },
                                    modifier = Modifier.testTag("edit_class_$cls")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "कक्षा एडिट करें")
                                }
                                IconButton(
                                    onClick = { onDeleteClass(cls) },
                                    modifier = Modifier.testTag("delete_class_$cls")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "कक्षा हटाएं", tint = CrimsonAbsent)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sections Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.School, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = "सेक्शन प्रबंधन (Sections — ${sections.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FilledTonalButton(
                            onClick = onAddSection,
                            modifier = Modifier.testTag("add_section_master_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("सेक्शन जोड़ें")
                        }
                    }

                    sections.forEach { sec ->
                        val count = students.count { it.section.equals(sec, ignoreCase = true) }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "सेक्शन $sec",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "$count नामांकित विद्यार्थी",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { onEditSection(sec) },
                                    modifier = Modifier.testTag("edit_section_$sec")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "सेक्शन एडिट करें")
                                }
                                IconButton(
                                    onClick = { onDeleteSection(sec) },
                                    modifier = Modifier.testTag("delete_section_$sec")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "सेक्शन हटाएं", tint = CrimsonAbsent)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun EmptyBusRoutePrompt(
    isTransportCrew: Boolean,
    canCreateRoute: Boolean,
    currentUserId: String,
    onCreateRoute: () -> Unit,
    onCopyUid: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DirectionsBus,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = if (isTransportCrew) {
                        "आपको अभी कोई बस रूट आवंटित नहीं किया गया है"
                    } else {
                        "अभी कोई स्कूल बस रूट दर्ज नहीं है"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isTransportCrew) {
                        "कृपया अपना UID प्रिंसिपल / एडमिन को साझा करें ताकि वे आपको आपकी बस रूट से मैप कर सकें।"
                    } else {
                        "प्रिंसिपल / एडमिन नया बस रूट जोड़कर चालक, कंडक्टर और बस प्रभारी शिक्षक को मैप कर सकते हैं।"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (canCreateRoute) {
                    Button(
                        onClick = onCreateRoute,
                        modifier = Modifier.testTag("empty_create_bus_route_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("पहला बस रूट जोड़ें")
                    }
                } else {
                    OutlinedButton(onClick = onCopyUid) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("मेरा UID कॉपी करें ($currentUserId)".take(34))
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniTransportStat(
    label: String,
    value: String,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
