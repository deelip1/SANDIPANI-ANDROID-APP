package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BusRoute
import com.example.data.model.TransportMode
import java.util.Locale

/**
 * Pure helper utilities for School Transportation Route & Pickup/Drop Stop selection in
 * Add Student and Edit Student Profile screens.
 */
object StudentBusRoutePickerHelper {

    const val NO_TRANSPORT_LABEL_HI = "कोई स्कूल बस नहीं / स्वयं के साधन से (None)"

    fun findMatchingRoute(busRoutes: List<BusRoute>, busRouteNo: String): BusRoute? {
        val target = busRouteNo.trim()
        if (target.isBlank()) return null
        val canonicalKey = com.example.util.BusRouteDeduplicator.normalizeRouteKey(target)
        val unique = com.example.util.BusRouteDeduplicator.deduplicate(busRoutes)
        return unique.firstOrNull { r ->
            r.routeNo.trim().equals(target, ignoreCase = true) ||
                (canonicalKey.isNotBlank() && com.example.util.BusRouteDeduplicator.normalizeRouteKey(r.routeNo) == canonicalKey) ||
                r.routeName.trim().equals(target, ignoreCase = true) ||
                r.busNumber.trim().equals(target, ignoreCase = true)
        }
    }

    fun formatRoutePrimaryLabel(route: BusRoute): String {
        val title = route.routeName.trim().ifBlank { route.routeNo.trim() }
        val codePart = if (route.routeNo.isNotBlank() && !title.equals(route.routeNo.trim(), ignoreCase = true)) {
            " (${route.routeNo.trim()})"
        } else {
            ""
        }
        val busPart = route.busNumber.trim().takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
        return "$title$codePart$busPart"
    }

    fun formatRouteSecondarySummary(route: BusRoute): String {
        val stopsPreview = extractStopsForRoute(route).take(4).joinToString(" → ")
        val driverPart = route.driverName.trim().takeIf { it.isNotBlank() }?.let { "ड्राइवर: $it" }.orEmpty()
        return listOf(stopsPreview, driverPart).filter { it.isNotBlank() }.joinToString(" • ")
    }

    fun extractStopsForRoute(route: BusRoute?): List<String> {
        if (route == null) return emptyList()
        val combined = mutableListOf<String>()
        route.startingPoint.trim().takeIf { it.isNotBlank() }?.let { combined.add(it) }
        route.routeWaypoints.map { it.trim() }.filter { it.isNotBlank() }.forEach { combined.add(it) }
        if (route.stops.isNotBlank()) {
            route.stops
                .split(Regex("[,;|→>\\n]+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .forEach { combined.add(it) }
        }
        route.destination.trim().takeIf { it.isNotBlank() }?.let { combined.add(it) }
        return combined.distinctBy { it.lowercase(Locale.ROOT) }
    }

    fun filterRoutes(routes: List<BusRoute>, query: String): List<BusRoute> {
        val activeFirst = com.example.util.BusRouteDeduplicator.deduplicate(routes).sortedWith(
            compareByDescending<BusRoute> { it.active }
                .then(com.example.util.BusRouteDeduplicator.naturalRouteComparator())
        )
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) return activeFirst
        return activeFirst.filter { r ->
            r.routeNo.lowercase(Locale.ROOT).contains(q) ||
                r.routeName.lowercase(Locale.ROOT).contains(q) ||
                r.busNumber.lowercase(Locale.ROOT).contains(q) ||
                r.stops.lowercase(Locale.ROOT).contains(q) ||
                r.driverName.lowercase(Locale.ROOT).contains(q) ||
                r.routeWaypoints.any { it.lowercase(Locale.ROOT).contains(q) }
        }
    }
}

/**
 * Searchable School Transportation Route + Pickup/Drop Stop dropdown section synced dynamically
 * with live Firestore `bus_routes`. Auto-syncs [transportMode] (`SCHOOL_BUS` vs `SELF`) when
 * selecting or clearing a route.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentBusRoutePickerSection(
    busRoutes: List<BusRoute>,
    selectedRouteNo: String,
    selectedStopName: String,
    transportMode: String,
    enabled: Boolean = true,
    testTagPrefix: String = "student",
    onRouteSelected: (routeNo: String, stopName: String, updatedTransportMode: String) -> Unit
) {
    var showRoutePickerDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val matchedRoute = remember(busRoutes, selectedRouteNo) {
        StudentBusRoutePickerHelper.findMatchingRoute(busRoutes, selectedRouteNo)
    }
    val availableStops = remember(matchedRoute) {
        StudentBusRoutePickerHelper.extractStopsForRoute(matchedRoute)
    }

    val currentDisplayTitle = when {
        matchedRoute != null -> StudentBusRoutePickerHelper.formatRoutePrimaryLabel(matchedRoute)
        selectedRouteNo.isNotBlank() -> "रूट: $selectedRouteNo"
        else -> StudentBusRoutePickerHelper.NO_TRANSPORT_LABEL_HI
    }
    val currentDisplaySubtitle = when {
        matchedRoute != null -> StudentBusRoutePickerHelper.formatRouteSecondarySummary(matchedRoute)
        selectedRouteNo.isNotBlank() -> "बस रूट असाइन है (${busRoutes.size} सक्रिय रूट उपलब्ध)"
        busRoutes.isNotEmpty() -> "${busRoutes.count { it.active }} विद्यालय बस रूट उपलब्ध — चुनने के लिए टैप करें"
        else -> "कोई बस रूट कॉन्फ़िगर नहीं है (स्वयं के साधन से)"
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "विद्यालय बस रूट (School Transportation Route)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (selectedRouteNo.isNotBlank()) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            },
            border = BorderStroke(
                1.dp,
                if (selectedRouteNo.isNotBlank()) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) {
                    searchQuery = ""
                    showRoutePickerDialog = true
                }
                .testTag("${testTagPrefix}_bus_route_dropdown_trigger")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DirectionsBus,
                    contentDescription = "School Bus Route",
                    tint = if (selectedRouteNo.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentDisplayTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (currentDisplaySubtitle.isNotBlank()) {
                        Text(
                            text = currentDisplaySubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Select Bus Route",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Secondary Pickup / Drop Stop picker when a bus route is selected
        if (selectedRouteNo.isNotBlank()) {
            if (availableStops.isNotEmpty()) {
                Text(
                    text = "पिकअप / ड्रॉप स्टॉप चुनें (Pickup / Drop Stop — Optional)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedStopName.isBlank(),
                        onClick = {
                            if (enabled) onRouteSelected(selectedRouteNo, "", TransportMode.SCHOOL_BUS.name)
                        },
                        enabled = enabled,
                        label = { Text("कोई भी स्टॉप") },
                        modifier = Modifier.testTag("${testTagPrefix}_bus_stop_none_chip")
                    )
                    availableStops.forEachIndexed { idx, stop ->
                        FilterChip(
                            selected = selectedStopName.trim().equals(stop, ignoreCase = true),
                            onClick = {
                                if (enabled) onRouteSelected(selectedRouteNo, stop, TransportMode.SCHOOL_BUS.name)
                            },
                            enabled = enabled,
                            label = { Text(stop) },
                            modifier = Modifier.testTag("${testTagPrefix}_bus_stop_chip_$idx")
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = selectedStopName,
                    onValueChange = { stop ->
                        onRouteSelected(selectedRouteNo, stop.take(120), TransportMode.SCHOOL_BUS.name)
                    },
                    label = { Text("पिकअप / ड्रॉप स्टॉप (Bus Stop - Optional)") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    enabled = enabled,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTagPrefix}_bus_stop_input")
                )
            }
        }
    }

    if (showRoutePickerDialog) {
        val filteredRoutes = remember(busRoutes, searchQuery) {
            StudentBusRoutePickerHelper.filterRoutes(busRoutes, searchQuery)
        }
        AlertDialog(
            onDismissRequest = { showRoutePickerDialog = false },
            title = {
                Column {
                    Text(
                        text = "विद्यालय बस रूट चुनें",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "School Transportation Route (${busRoutes.size} routes)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("रूट नं., बस नं., स्टॉप या ड्राइवर खोजें...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_bus_route_search_input")
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Default "None / Self Transport" option
                        item(key = "none_route_option") {
                            val noneSelected = selectedRouteNo.isBlank()
                            Surface(
                                onClick = {
                                    val nextMode = if (transportMode == TransportMode.SCHOOL_BUS.name) {
                                        TransportMode.SELF.name
                                    } else {
                                        transportMode
                                    }
                                    onRouteSelected("", "", nextMode)
                                    showRoutePickerDialog = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (noneSelected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (noneSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("${testTagPrefix}_bus_route_option_none")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (noneSelected) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = StudentBusRoutePickerHelper.NO_TRANSPORT_LABEL_HI,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "स्कूल बस का उपयोग नहीं करते",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredRoutes.isEmpty()) {
                            item(key = "empty_routes_msg") {
                                Text(
                                    text = "कोई मिलता-जुलता बस रूट नहीं मिला।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        } else {
                            items(filteredRoutes, key = { it.id.ifBlank { "${it.routeNo}_${it.busNumber}" } }) { route ->
                                val isSelected = selectedRouteNo.trim().equals(route.routeNo.trim(), ignoreCase = true)
                                val routeStops = StudentBusRoutePickerHelper.extractStopsForRoute(route)
                                val summary = StudentBusRoutePickerHelper.formatRouteSecondarySummary(route)

                                Surface(
                                    onClick = {
                                        val keepStop = if (selectedStopName.isNotBlank() &&
                                            routeStops.any { it.equals(selectedStopName.trim(), ignoreCase = true) }
                                        ) {
                                            selectedStopName.trim()
                                        } else {
                                            ""
                                        }
                                        onRouteSelected(route.routeNo.trim(), keepStop, TransportMode.SCHOOL_BUS.name)
                                        showRoutePickerDialog = false
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        if (isSelected) 1.5.dp else 1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("${testTagPrefix}_bus_route_option_${route.routeNo}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.DirectionsBus,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = StudentBusRoutePickerHelper.formatRoutePrimaryLabel(route),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (summary.isNotBlank()) {
                                                Text(
                                                    text = summary,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (!route.active) {
                                                Text(
                                                    text = "निष्क्रिय रूट (Inactive)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()
                }
            },
            confirmButton = {
                TextButton(onClick = { showRoutePickerDialog = false }) {
                    Text("बंद करें")
                }
            }
        )
    }
}
