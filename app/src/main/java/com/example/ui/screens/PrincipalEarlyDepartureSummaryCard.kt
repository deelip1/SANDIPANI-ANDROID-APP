package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.StudentEarlyDepartureRecord
import com.example.util.EarlyDepartureEngine
import java.util.Locale

/**
 * Principal & Admin Dashboard Live Summary Card (Part 5):
 * Filterable by Date, Wing, Class, and Section with all 6 live KPI tiles:
 * 1. Students Present Today
 * 2. Students Absent Today
 * 3. Students on Approved Leave
 * 4. Students Who Left Early Today
 * 5. Students Who Returned After Leaving
 * 6. Students Who Left and Have Not Returned
 */
@Composable
fun PrincipalEarlyDepartureSummaryCard(
    selectedDateIso: String,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    earlyDepartures: List<StudentEarlyDepartureRecord>,
    onOpenDailyAttendanceRegister: () -> Unit,
    onOpenEarlyDepartureReports: () -> Unit
) {
    var selectedWing by remember { mutableStateOf<SchoolWing?>(null) }
    var selectedClass by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf("") }

    val availableClasses = remember(students, selectedWing) {
        students
            .filter { selectedWing == null || SchoolWing.wingForClass(it.className) == selectedWing }
            .map { it.className.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedBy { cls ->
                SCHOOL_CLASSES.indexOfFirst { it.equals(cls, ignoreCase = true) }.let { if (it < 0) 999 else it }
            }
    }

    val availableSections = remember(students, selectedClass) {
        if (selectedClass.isBlank()) emptyList()
        else students
            .filter { it.className.trim().equals(selectedClass, ignoreCase = true) }
            .map { it.section.trim().uppercase(Locale.US) }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    val summary = remember(selectedDateIso, students, attendanceRecords, earlyDepartures, selectedWing, selectedClass, selectedSection) {
        EarlyDepartureEngine.buildDashboardSummary(
            dateIso = selectedDateIso,
            students = students,
            attendanceRecords = attendanceRecords,
            earlyDepartures = earlyDepartures,
            selectedWing = selectedWing,
            selectedClass = selectedClass,
            selectedSection = selectedSection
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("principal_early_departure_summary_card"),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Attendance & Early Departure Live Monitor",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Date: ${summary.dateDisplay}  •  Scope: ${summary.totalStudentsInScope} Students",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (summary.pendingPrincipalApprovals > 0) {
                    Surface(
                        color = Color(0xFFFEF3C7),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "⚠ ${summary.pendingPrincipalApprovals} Pending",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Wing Filter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedWing == null,
                    onClick = { selectedWing = null; selectedClass = ""; selectedSection = "" },
                    label = { Text("All Wings", style = MaterialTheme.typography.labelSmall) }
                )
                SchoolWing.entries.forEach { w ->
                    FilterChip(
                        selected = selectedWing == w,
                        onClick = { selectedWing = w; selectedClass = ""; selectedSection = "" },
                        label = { Text(w.englishLabel, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Class & Section Filter
            if (availableClasses.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedClass.isBlank(),
                        onClick = { selectedClass = ""; selectedSection = "" },
                        label = { Text("All Classes", style = MaterialTheme.typography.labelSmall) }
                    )
                    availableClasses.forEach { cls ->
                        FilterChip(
                            selected = selectedClass.equals(cls, ignoreCase = true),
                            onClick = { selectedClass = cls; selectedSection = "" },
                            label = { Text("Class $cls", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    availableSections.forEach { sec ->
                        FilterChip(
                            selected = selectedSection.equals(sec, ignoreCase = true),
                            onClick = { selectedSection = if (selectedSection.equals(sec, ignoreCase = true)) "" else sec },
                            label = { Text("Sec $sec", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            // 6 KPI Tiles (2 rows x 3 columns)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiMetricTile("Present Today", "${summary.presentToday}", Color(0xFFDCFCE7), Color(0xFF166534), Modifier.weight(1f))
                KpiMetricTile("Absent Today", "${summary.absentToday}", Color(0xFFFEE2E2), Color(0xFF991B1B), Modifier.weight(1f))
                KpiMetricTile("Approved Leave", "${summary.approvedLeaveToday}", Color(0xFFFEF3C7), Color(0xFF92400E), Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiMetricTile("Left Early Today", "${summary.leftEarlyToday}", Color(0xFFFFEDD5), Color(0xFF9A3412), Modifier.weight(1f))
                KpiMetricTile("Returned Today", "${summary.returnedAfterLeavingToday}", Color(0xFFE0F2FE), Color(0xFF075985), Modifier.weight(1f))
                KpiMetricTile("Not Returned", "${summary.leftAndNotReturnedToday}", Color(0xFFFCE7F3), Color(0xFF9D174D), Modifier.weight(1f))
            }

            // Quick Actions
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenDailyAttendanceRegister,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_open_daily_register_btn")
                ) {
                    Text("Daily Register", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = onOpenEarlyDepartureReports,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_open_early_departure_btn")
                ) {
                    Text("Early Departures", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun KpiMetricTile(
    label: String,
    value: String,
    bgColor: Color,
    fgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = fgColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fgColor,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}
