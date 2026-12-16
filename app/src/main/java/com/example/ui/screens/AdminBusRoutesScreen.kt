package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.model.BusRoute
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.data.model.Student
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.theme.SandipaniSchoolTheme
import com.example.util.CommunicationAndLocationHelper
import com.example.util.TransportFleetAnalytics
import com.example.util.TransportFleetAnalyticsEngine

enum class BusRouteFilterMode(val label: String, val tag: String) {
    ALL("सभी रूट (All)", "route_filter_all"),
    ACTIVE("सक्रिय (Active)", "route_filter_active"),
    INACTIVE("निष्क्रिय (Inactive)", "route_filter_inactive"),
    MISSING_CONTACT("अधूरी जानकारी", "route_filter_missing"),
    NO_DRIVER("बिना चालक", "route_filter_no_driver"),
    NO_CONDUCTOR("बिना कंडक्टर", "route_filter_no_conductor"),
    EXPIRING_DOCS("दस्तावेज़ समाप्ति", "route_filter_expiring_docs")
}

object BusRouteFilterHelper {
    fun filterRoutes(
        routes: List<BusRoute>,
        query: String,
        filterMode: BusRouteFilterMode
    ): List<BusRoute> {
        val uniqueRoutes = com.example.util.BusRouteDeduplicator.deduplicate(routes)
        val q = query.trim().lowercase()
        return uniqueRoutes.filter { route ->
            val matchesMode = when (filterMode) {
                BusRouteFilterMode.ALL -> true
                BusRouteFilterMode.ACTIVE -> route.active
                BusRouteFilterMode.INACTIVE -> !route.active
                BusRouteFilterMode.MISSING_CONTACT ->
                    route.driverName.isBlank() ||
                        route.driverMobile.isBlank() ||
                        route.inchargeTeacherName.isBlank()
                BusRouteFilterMode.NO_DRIVER -> route.active && route.driverName.isBlank()
                BusRouteFilterMode.NO_CONDUCTOR -> route.active && route.conductorName.isBlank()
                BusRouteFilterMode.EXPIRING_DOCS -> {
                    val now = System.currentTimeMillis()
                    val threshold = 30L * 24L * 60L * 60L * 1000L
                    listOf(route.fitnessExpiry, route.insuranceExpiry, route.permitExpiry).any { raw ->
                        val ms = TransportFleetAnalyticsEngine.parseFlexibleDateMillis(raw)
                        ms != null && (ms - now) <= threshold
                    }
                }
            }
            val matchesQuery = q.isEmpty() ||
                route.routeNo.lowercase().contains(q) ||
                route.routeName.lowercase().contains(q) ||
                route.busNumber.lowercase().contains(q) ||
                route.stops.lowercase().contains(q) ||
                route.driverName.lowercase().contains(q) ||
                route.driverMobile.lowercase().contains(q) ||
                route.driverStaffId.lowercase().contains(q) ||
                route.conductorName.lowercase().contains(q) ||
                route.conductorMobile.lowercase().contains(q) ||
                route.conductorStaffId.lowercase().contains(q) ||
                route.inchargeTeacherName.lowercase().contains(q) ||
                route.inchargeTeacherMobile.lowercase().contains(q) ||
                route.inchargeTeacherStaffId.lowercase().contains(q) ||
                route.inchargeTeacher2Name.lowercase().contains(q) ||
                route.inchargeTeacher2Mobile.lowercase().contains(q) ||
                route.inchargeTeacher2StaffId.lowercase().contains(q)
            matchesMode && matchesQuery
        }.sortedWith(
            compareByDescending<BusRoute> { it.active }
                .then(com.example.util.BusRouteDeduplicator.naturalRouteComparator())
        )
    }

    fun validateRouteInput(
        routeNo: String,
        routeName: String,
        busNumber: String,
        driverMobile: String,
        conductorMobile: String,
        inchargeMobile: String,
        incharge2Mobile: String = ""
    ): String? {
        if (routeNo.trim().isEmpty()) return "रूट क्रमांक (Route No) आवश्यक है।"
        if (busNumber.trim().isEmpty()) return "बस नंबर (Bus Number) आवश्यक है।"
        if (routeName.trim().isEmpty()) return "रूट का नाम (Route Name) आवश्यक है।"
        if (driverMobile.isNotBlank() && driverMobile.filter { it.isDigit() }.length < 10) {
            return "चालक का मान्य 10 अंकों का मोबाइल नंबर दर्ज करें।"
        }
        if (conductorMobile.isNotBlank() && conductorMobile.filter { it.isDigit() }.length < 10) {
            return "कंडक्टर का मान्य 10 अंकों का मोबाइल नंबर दर्ज करें।"
        }
        if (inchargeMobile.isNotBlank() && inchargeMobile.filter { it.isDigit() }.length < 10) {
            return "प्रभारी शिक्षक 1 का मान्य 10 अंकों का मोबाइल नंबर दर्ज करें।"
        }
        if (incharge2Mobile.isNotBlank() && incharge2Mobile.filter { it.isDigit() }.length < 10) {
            return "प्रभारी शिक्षक 2 का मान्य 10 अंकों का मोबाइल नंबर दर्ज करें।"
        }
        return null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminBusRoutesScreen(
    routes: List<BusRoute>,
    students: List<Student>,
    staffProfiles: List<StaffProfile>,
    canManageRoutes: Boolean,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSaveRoute: (BusRoute, (Boolean) -> Unit) -> Unit,
    onDeleteRoute: (BusRoute) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenBusRouteMap: (() -> Unit)? = null,
    onOpenTransportationImport: (() -> Unit)? = null,
    staffRecords: List<StaffRecord> = emptyList()
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(BusRouteFilterMode.ALL) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingRoute by remember { mutableStateOf<BusRoute?>(null) }
    var deletingRoute by remember { mutableStateOf<BusRoute?>(null) }

    val filteredRoutes = remember(routes, searchQuery, selectedFilter) {
        BusRouteFilterHelper.filterRoutes(routes, searchQuery, selectedFilter)
    }
    val fleetAnalytics = remember(routes, students, staffRecords) {
        TransportFleetAnalyticsEngine.compute(routes, students, staffRecords)
    }
    val activeCount = fleetAnalytics.activeBuses
    val mappedDriverCount = remember(routes) { routes.count { it.driverName.isNotBlank() } }
    val totalBusStudents = fleetAnalytics.studentsUsingTransport

    if (showEditorDialog && canManageRoutes) {
        BusRouteEditorDialog(
            initialRoute = editingRoute,
            staffProfiles = staffProfiles,
            isBusy = isBusy,
            onDismiss = {
                showEditorDialog = false
                editingRoute = null
            },
            onSave = { route ->
                onSaveRoute(route) { ok ->
                    if (ok) {
                        showEditorDialog = false
                        editingRoute = null
                    }
                }
            }
        )
    }

    deletingRoute?.let { target ->
        ConfirmMasterDeleteDialog(
            title = "बस रूट हटाएँ (Delete Bus Route)?",
            message = "क्या आप बस रूट '${target.routeNo} — ${target.routeName}' (बस क्र. ${target.busNumber}) को Firestore से स्थायी रूप से हटाना चाहते हैं?",
            onDismiss = { deletingRoute = null },
            onConfirm = {
                onDeleteRoute(target)
                deletingRoute = null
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
                            text = "बस रूट प्रबंधन (Admin Bus Routes)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Firestore • ${routes.size} रूट • $activeCount सक्रिय बसें",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_bus_routes_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                },
                actions = {
                    if (onOpenBusRouteMap != null) {
                        IconButton(
                            onClick = onOpenBusRouteMap,
                            modifier = Modifier.testTag("admin_bus_routes_open_map_button")
                        ) {
                            Icon(Icons.Default.Map, contentDescription = "लाइव बस मैप देखें")
                        }
                    }
                    if (canManageRoutes && onOpenTransportationImport != null) {
                        IconButton(
                            onClick = onOpenTransportationImport,
                            modifier = Modifier.testTag("admin_bus_routes_top_import_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = "परिवहन डेटा इम्पोर्ट (Excel / CSV)")
                        }
                    }
                    if (canManageRoutes) {
                        IconButton(
                            onClick = {
                                editingRoute = null
                                showEditorDialog = true
                            },
                            modifier = Modifier.testTag("admin_bus_routes_top_add_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "नया बस रूट जोड़ें")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (canManageRoutes) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingRoute = null
                        showEditorDialog = true
                    },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("नया बस रूट") },
                    modifier = Modifier.testTag("admin_bus_routes_fab")
                )
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            val isDesktopWidth = maxWidth >= 840.dp
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1240.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            if (!canManageRoutes) {
                item {
                    PermissionLockedBanner(
                        "बस रूट जोड़ने, एडिट करने या हटाने का अधिकार केवल Admin / Principal को है (Firestore Security Rules द्वारा सुरक्षित)।"
                    )
                }
            }

            // Fleet Overview Gradient Hero Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(listOf(RoyalIndigoDark, RoyalIndigo))
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SaffronGold,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.DirectionsBus,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "विद्यालय परिवहन बेड़ा (Bus Fleet Master)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "बस नंबर, चालक, कंडक्टर, संपर्क व प्रभारी शिक्षक विवरण",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.86f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FleetStatPill("कुल रूट", "${routes.size}", Modifier.weight(1f))
                            FleetStatPill("सक्रिय", "$activeCount", Modifier.weight(1f))
                            FleetStatPill("चालक मैप्ड", "$mappedDriverCount", Modifier.weight(1f))
                            FleetStatPill("बस छात्र", "$totalBusStudents", Modifier.weight(1f))
                        }

                        if (canManageRoutes && onOpenTransportationImport != null) {
                            Button(
                                onClick = onOpenTransportationImport,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_bus_routes_hero_import_button")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("परिवहन डेटा इम्पोर्ट करें (Excel / CSV)")
                            }
                        }
                    }
                }
            }

            // Comprehensive Transportation Fleet Analytics & Health Dashboard (Part 7.E)
            item {
                TransportationFleetDashboardCard(analytics = fleetAnalytics)
            }

            // Search Bar & Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("बस नंबर, रूट, चालक, मोबाइल या स्टॉप खोजें...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "खोजें") },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_bus_routes_search_input")
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BusRouteFilterMode.entries) { mode ->
                            FilterChip(
                                selected = selectedFilter == mode,
                                onClick = { selectedFilter = mode },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag(mode.tag)
                            )
                        }
                    }
                }
            }

            if (filteredRoutes.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DirectionsBus,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = if (routes.isEmpty()) "अभी कोई बस रूट दर्ज नहीं है" else "इस खोज के लिए कोई बस रूट नहीं मिला",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "नया बस रूट जोड़कर बस नंबर, चालक, कंडक्टर व मोबाइल संपर्क विवरण Firestore में सुरक्षित सेव करें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (canManageRoutes) {
                                Button(
                                    onClick = {
                                        editingRoute = null
                                        showEditorDialog = true
                                    },
                                    modifier = Modifier.testTag("admin_bus_routes_empty_add_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("नया बस रूट जोड़ें")
                                }
                                if (onOpenTransportationImport != null) {
                                    OutlinedButton(
                                        onClick = onOpenTransportationImport,
                                        modifier = Modifier.testTag("admin_bus_routes_empty_import_button")
                                    ) {
                                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Excel / CSV से बस व रूट इम्पोर्ट करें")
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (isDesktopWidth) {
                val routePairs = filteredRoutes.chunked(2)
                items(routePairs, key = { pair -> pair.joinToString("_") { it.id.ifBlank { it.routeNo } } }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        pair.forEach { route ->
                            val assignedCount = remember(students, route.routeNo) {
                                students.count { it.busRouteNo.trim().equals(route.routeNo.trim(), ignoreCase = true) }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                AdminBusRouteDetailCard(
                                    route = route,
                                    assignedStudentCount = assignedCount,
                                    canManage = canManageRoutes,
                                    isBusy = isBusy,
                                    onToggleActive = { isActive ->
                                        onSaveRoute(route.copy(active = isActive)) {}
                                    },
                                    onEdit = {
                                        editingRoute = route
                                        showEditorDialog = true
                                    },
                                    onDelete = { deletingRoute = route },
                                    onCall = { phone ->
                                        CommunicationAndLocationHelper.openPhoneDialer(context, phone)
                                            .onFailure { onShowMessage("मान्य मोबाइल नंबर उपलब्ध नहीं है।") }
                                    },
                                    onWhatsApp = { phone, label ->
                                        val msg = "नमस्ते $label, विद्यालय बस रूट ${route.routeNo} (बस क्र. ${route.busNumber}) के संबंध में संदेश।"
                                        CommunicationAndLocationHelper.openWhatsAppChat(context, phone, msg)
                                            .onFailure { onShowMessage("मान्य WhatsApp नंबर उपलब्ध नहीं है।") }
                                    }
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(filteredRoutes, key = { it.id.ifBlank { it.routeNo } }) { route ->
                    val assignedCount = remember(students, route.routeNo) {
                        students.count { it.busRouteNo.trim().equals(route.routeNo.trim(), ignoreCase = true) }
                    }
                    AdminBusRouteDetailCard(
                        route = route,
                        assignedStudentCount = assignedCount,
                        canManage = canManageRoutes,
                        isBusy = isBusy,
                        onToggleActive = { isActive ->
                            onSaveRoute(route.copy(active = isActive)) {}
                        },
                        onEdit = {
                            editingRoute = route
                            showEditorDialog = true
                        },
                        onDelete = { deletingRoute = route },
                        onCall = { phone ->
                            CommunicationAndLocationHelper.openPhoneDialer(context, phone)
                                .onFailure { onShowMessage("मान्य मोबाइल नंबर उपलब्ध नहीं है।") }
                        },
                        onWhatsApp = { phone, label ->
                            val msg = "नमस्ते $label, विद्यालय बस रूट ${route.routeNo} (बस क्र. ${route.busNumber}) के संबंध में संदेश।"
                            CommunicationAndLocationHelper.openWhatsAppChat(context, phone, msg)
                                .onFailure { onShowMessage("मान्य WhatsApp नंबर उपलब्ध नहीं है।") }
                        }
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun FleetStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.16f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TransportationFleetDashboardCard(
    analytics: TransportFleetAnalytics
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("transportation_fleet_dashboard_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "परिवहन डैशबोर्ड एवं स्वास्थ्य सारांश (Transportation Dashboard)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DashboardMiniTile("सक्रिय / बंद बस", "${analytics.activeBuses}/${analytics.inactiveBuses}", RoyalIndigo, Modifier.weight(1f))
                DashboardMiniTile("कुल स्टॉप", "${analytics.totalBusStops}", EmeraldPresent, Modifier.weight(1f))
                DashboardMiniTile("सक्रिय चालक/कंड.", "${analytics.activeDrivers}/${analytics.activeConductors}", SaffronGold, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DashboardMiniTile("बस / गैर-बस छात्र", "${analytics.studentsUsingTransport}/${analytics.studentsNotUsingTransport}", RoyalIndigo, Modifier.weight(1f))
                DashboardMiniTile("बिना चालक/कंड.", "${analytics.busesWithoutDriver}/${analytics.busesWithoutConductor}", if (analytics.busesWithoutDriver > 0) CrimsonAbsent else EmeraldPresent, Modifier.weight(1f))
                DashboardMiniTile("चेतावनी / समाप्ति", "${analytics.incompleteOrConflictingMappings}/${analytics.expiringDocumentsCount}", if (analytics.expiringDocumentsCount > 0 || analytics.incompleteOrConflictingMappings > 0) CrimsonAbsent else EmeraldPresent, Modifier.weight(1f))
            }
            if (analytics.expiringAlerts.isNotEmpty() || analytics.conflictAlerts.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonAbsentContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "ध्यान दें: दस्तावेज़ समाप्ति / मैपिंग संघर्ष",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = CrimsonAbsent
                        )
                        (analytics.expiringAlerts + analytics.conflictAlerts).take(5).forEach { msg ->
                            Text(
                                text = "• $msg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardMiniTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.10f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminBusRouteDetailCard(
    route: BusRoute,
    assignedStudentCount: Int,
    canManage: Boolean,
    isBusy: Boolean,
    onToggleActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCall: (String) -> Unit,
    onWhatsApp: (phone: String, personName: String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_bus_route_card_${route.routeNo}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Route No, Route Name, Bus Number Plate, Active Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = route.routeNo,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SaffronContainer
                        ) {
                            Text(
                                text = route.busNumber,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = SaffronGold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (route.active) EmeraldPresentContainer else CrimsonAbsentContainer
                        ) {
                            Text(
                                text = if (route.active) "सक्रिय" else "बंद",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (route.active) EmeraldPresent else CrimsonAbsent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = route.routeName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "आवंटित विद्यार्थी: $assignedStudentCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (route.assignedInchargeTeacherCount >= 2) {
                                EmeraldPresentContainer
                            } else {
                                SaffronContainer
                            }
                        ) {
                            Text(
                                text = "${route.assignedInchargeTeacherCount}/2 प्रभारी शिक्षक",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (route.assignedInchargeTeacherCount >= 2) EmeraldPresent else SaffronGold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (canManage) {
                    Switch(
                        checked = route.active,
                        onCheckedChange = onToggleActive,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("toggle_route_active_${route.routeNo}")
                    )
                }
            }

            if (route.stops.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = route.stops,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val metaParts = buildList {
                if (route.busCapacity > 0) add("क्षमता: ${route.busCapacity}")
                if (route.busType.isNotBlank()) add(route.busType)
                if (route.startingPoint.isNotBlank() || route.destination.isNotBlank()) {
                    add("${route.startingPoint} → ${route.destination}".trim())
                }
                if (route.estimatedDistance.isNotBlank()) add(route.estimatedDistance)
                if (route.estimatedTravelTime.isNotBlank()) add(route.estimatedTravelTime)
                if (route.fitnessExpiry.isNotBlank()) add("फिटनेस: ${route.fitnessExpiry}")
                if (route.insuranceExpiry.isNotBlank()) add("बीमा: ${route.insuranceExpiry}")
                if (route.stopTimings.isNotEmpty()) add("${route.stopTimings.size} स्टॉप शेड्यूल")
            }
            if (metaParts.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider()

            // Driver, Conductor & Bus In-Charge Teacher Contacts
            RouteContactLine(
                roleBadge = "चालक (Driver)",
                name = route.driverName,
                mobile = route.driverMobile,
                staffId = route.driverStaffId,
                isTeacher = false,
                onCall = onCall,
                onWhatsApp = onWhatsApp
            )
            RouteContactLine(
                roleBadge = "कंडक्टर (Conductor)",
                name = route.conductorName,
                mobile = route.conductorMobile,
                staffId = route.conductorStaffId,
                isTeacher = false,
                onCall = onCall,
                onWhatsApp = onWhatsApp
            )
            RouteContactLine(
                roleBadge = "बस प्रभारी शिक्षक 1 (आगमन)",
                name = route.inchargeTeacherName,
                mobile = route.inchargeTeacherMobile,
                staffId = route.inchargeTeacherStaffId,
                isTeacher = true,
                onCall = onCall,
                onWhatsApp = onWhatsApp
            )
            RouteContactLine(
                roleBadge = "बस प्रभारी शिक्षक 2 (प्रस्थान)",
                name = route.inchargeTeacher2Name,
                mobile = route.inchargeTeacher2Mobile,
                staffId = route.inchargeTeacher2StaffId,
                isTeacher = true,
                onCall = onCall,
                onWhatsApp = onWhatsApp
            )

            if (canManage) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("admin_edit_bus_route_${route.routeNo}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("एडिट करें (Edit)")
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("admin_delete_bus_route_${route.routeNo}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = CrimsonAbsent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("हटाएँ (Delete)", color = CrimsonAbsent)
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteContactLine(
    roleBadge: String,
    name: String,
    mobile: String,
    staffId: String = "",
    isTeacher: Boolean,
    onCall: (String) -> Unit,
    onWhatsApp: (String, String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isTeacher) Icons.Default.School else Icons.Default.Person,
                contentDescription = null,
                tint = if (isTeacher) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append("$roleBadge: ${name.ifBlank { "अनिर्धारित" }}")
                        if (staffId.isNotBlank()) append(" • [$staffId]")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mobile.ifBlank { "मोबाइल नंबर दर्ज नहीं" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (mobile.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = { onCall(mobile) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "$roleBadge को कॉल करें",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { onWhatsApp(mobile, name.ifBlank { roleBadge }) },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "$roleBadge को WhatsApp भेजें",
                        tint = EmeraldPresent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AdminBusRoutesScreenPreview() {
    SandipaniSchoolTheme {
        AdminBusRoutesScreen(
            routes = listOf(
                BusRoute(
                    id = "r1",
                    routeNo = "Route-01",
                    routeName = "शाजापुर - मक्सी - दुपाड़ा रोड",
                    busNumber = "MP-42-P-1024",
                    stops = "एबी रोड, टंकी चौराहा, लालघाटी, मक्सी",
                    driverName = "रमेश पाटीदार",
                    driverMobile = "9826011111",
                    conductorName = "सुरेश वर्मा",
                    conductorMobile = "9826022222",
                    inchargeTeacherName = "सुनीता शर्मा",
                    inchargeTeacherMobile = "9826033333",
                    inchargeTeacher2Name = "राजेश जोशी",
                    inchargeTeacher2Mobile = "9826044444",
                    active = true
                )
            ),
            students = emptyList(),
            staffProfiles = emptyList(),
            canManageRoutes = true,
            isBusy = false,
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onSaveRoute = { _, _ -> },
            onDeleteRoute = {},
            onShowMessage = {}
        )
    }
}
