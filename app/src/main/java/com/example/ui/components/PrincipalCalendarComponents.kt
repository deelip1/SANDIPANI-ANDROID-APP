package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CalendarDaySummary
import com.example.data.model.ClassAggregatedAttendance
import com.example.data.model.OverallAttendanceSummary
import com.example.data.repository.PrincipalAttendanceAggregator
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import java.util.Locale

private val WEEKDAY_HEADERS = listOf("रवि", "सोम", "मंगल", "बुध", "गुरु", "शुक्र", "शनि")

private fun calendarBandColor(percent: Double): Color = when {
    percent >= 80.0 -> EmeraldPresent
    percent >= 60.0 -> AmberLeave
    else -> CrimsonAbsent
}

private fun calendarBandContainer(percent: Double): Color = when {
    percent >= 80.0 -> EmeraldPresentContainer
    percent >= 60.0 -> AmberLeaveContainer
    else -> CrimsonAbsentContainer
}

/**
 * Interactive monthly calendar card for the Principal dashboard.
 * Color-codes dates that have recorded attendance in Firestore and lets the Principal tap
 * any specific date to view its consolidated attendance report across all classes.
 */
@Composable
fun PrincipalAttendanceCalendarCard(
    selectedDateIso: String,
    todayIso: String,
    daySummaries: Map<String, CalendarDaySummary>,
    onSelectDate: (String) -> Unit,
    onJumpToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (selectedYear, selectedMonth) = remember(selectedDateIso) {
        PrincipalAttendanceAggregator.parseYearMonth(selectedDateIso)
    }
    var displayedYear by remember { mutableIntStateOf(selectedYear) }
    var displayedMonth by remember { mutableIntStateOf(selectedMonth) }

    LaunchedEffect(selectedYear, selectedMonth) {
        displayedYear = selectedYear
        displayedMonth = selectedMonth
    }

    val monthCells = remember(displayedYear, displayedMonth) {
        PrincipalAttendanceAggregator.buildMonthGrid(displayedYear, displayedMonth)
    }
    val monthTitle = remember(displayedYear, displayedMonth) {
        PrincipalAttendanceAggregator.formatMonthTitle(displayedYear, displayedMonth)
    }
    val monthPrefix = remember(displayedYear, displayedMonth) {
        String.format(Locale.US, "%04d-%02d-", displayedYear, displayedMonth + 1)
    }
    val monthRecordedDays = remember(daySummaries, monthPrefix) {
        daySummaries.values.filter { it.hasData && it.dateIso.startsWith(monthPrefix) }
    }
    val monthAveragePct = remember(monthRecordedDays) {
        if (monthRecordedDays.isNotEmpty()) monthRecordedDays.map { it.presentPercent }.average() else 0.0
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("principal_calendar_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header + Jump Today
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(RoyalIndigoContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "उपस्थिति कैलेंडर",
                            tint = RoyalIndigo,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "उपस्थिति कैलेंडर (Attendance Calendar)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "किसी भी तारीख पर टैप कर सभी कक्षाओं की समेकित रिपोर्ट देखें",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onJumpToday,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("calendar_jump_today")
                ) {
                    Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("आज")
                }
            }

            // Month Switcher Row
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (displayedMonth == 0) {
                                displayedMonth = 11
                                displayedYear -= 1
                            } else {
                                displayedMonth -= 1
                            }
                        },
                        modifier = Modifier.testTag("calendar_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "पिछला महीना"
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = monthTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("calendar_month_title")
                        )
                        Text(
                            text = if (monthRecordedDays.isNotEmpty()) {
                                "${monthRecordedDays.size} दिन दर्ज • मासिक औसत ${String.format(Locale.US, "%.1f%%", monthAveragePct)}"
                            } else {
                                "इस माह अभी कोई रिकॉर्ड दर्ज नहीं"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = {
                            if (displayedMonth == 11) {
                                displayedMonth = 0
                                displayedYear += 1
                            } else {
                                displayedMonth += 1
                            }
                        },
                        modifier = Modifier.testTag("calendar_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "अगला महीना"
                        )
                    }
                }
            }

            // Weekday Header Row (Sun .. Sat)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WEEKDAY_HEADERS.forEachIndexed { idx, label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (idx == 0) CrimsonAbsent else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Calendar Grid Rows (6 rows x 7 columns)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                monthCells.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        week.forEach { cell ->
                            val day = cell.dayOfMonth
                            val iso = cell.dateIso
                            if (day == null || iso == null) {
                                Spacer(modifier = Modifier.weight(1f).height(50.dp))
                            } else {
                                val summary = daySummaries[iso]
                                val isSelected = iso == selectedDateIso
                                val isToday = iso == todayIso
                                val hasData = summary?.hasData == true
                                val dotColor = if (hasData) calendarBandColor(summary!!.presentPercent) else Color.Transparent

                                val cellBg = when {
                                    isSelected -> RoyalIndigo
                                    hasData -> calendarBandContainer(summary!!.presentPercent).copy(alpha = 0.65f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                }
                                val dayTextColor = when {
                                    isSelected -> Color.White
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                val borderColor = when {
                                    isSelected -> RoyalIndigo
                                    isToday -> RoyalIndigo.copy(alpha = 0.85f)
                                    else -> Color.Transparent
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 50.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cellBg)
                                        .border(
                                            width = if (isToday || isSelected) 1.5.dp else 0.dp,
                                            color = borderColor,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .semantics {
                                            contentDescription = if (hasData) {
                                                "$iso उपस्थिति ${String.format(Locale.US, "%.0f", summary!!.presentPercent)} प्रतिशत"
                                            } else {
                                                "$iso कोई उपस्थिति दर्ज नहीं"
                                            }
                                        }
                                        .clickable(role = Role.Button) { onSelectDate(iso) }
                                        .testTag("calendar_day_$iso")
                                        .padding(vertical = 4.dp, horizontal = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "$day",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = dayTextColor
                                        )
                                        if (hasData) {
                                            Spacer(Modifier.height(2.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) Color.White else dotColor)
                                                )
                                                Spacer(Modifier.width(2.dp))
                                                Text(
                                                    text = "${String.format(Locale.US, "%.0f", summary!!.presentPercent)}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSelected) Color.White else dotColor,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legend Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegendChip("≥80%", EmeraldPresent)
                CalendarLegendChip("60-79%", AmberLeave)
                CalendarLegendChip("<60%", CrimsonAbsent)
                CalendarLegendChip("चयनित", RoyalIndigo)
            }
        }
    }
}

/**
 * Consolidated attendance table across ALL classes for the specifically selected calendar date.
 */
@Composable
fun ConsolidatedDayReportCard(
    dateIso: String,
    summary: OverallAttendanceSummary,
    classAggregates: List<ClassAggregatedAttendance>,
    canExportPdf: Boolean,
    canEditAttendance: Boolean,
    onExportPdf: () -> Unit,
    onOpenClassAttendance: (className: String, section: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val readableDate = remember(dateIso) { PrincipalAttendanceAggregator.formatReadableDate(dateIso) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("consolidated_day_report_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + PDF Export
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(EmeraldPresentContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Summarize,
                            contentDescription = "समेकित दैनिक रिपोर्ट",
                            tint = EmeraldPresent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "समेकित दैनिक रिपोर्ट (All Classes)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$readableDate ($dateIso)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("consolidated_report_date_label")
                        )
                    }
                }
                if (canExportPdf && summary.totalSectionsCount > 0) {
                    FilledTonalButton(
                        onClick = onExportPdf,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("consolidated_day_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF रिपोर्ट", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Day Totals Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DayKpiBox(
                    label = "कुल विद्यार्थी",
                    value = "${summary.totalEnrolled}",
                    bg = RoyalIndigoContainer,
                    fg = RoyalIndigo,
                    modifier = Modifier.weight(1f)
                )
                DayKpiBox(
                    label = "उपस्थित (P)",
                    value = "${summary.totalPresent}",
                    bg = EmeraldPresentContainer,
                    fg = EmeraldPresent,
                    modifier = Modifier.weight(1f)
                )
                DayKpiBox(
                    label = "अनुपस्थित (A/L)",
                    value = "${summary.totalAbsent + summary.totalLeave}",
                    bg = CrimsonAbsentContainer,
                    fg = CrimsonAbsent,
                    modifier = Modifier.weight(1f)
                )
                DayKpiBox(
                    label = "कुल %",
                    value = if (summary.totalMarkedStudents > 0) {
                        String.format(Locale.US, "%.0f%%", summary.presentPercent)
                    } else "--",
                    bg = if (summary.totalMarkedStudents > 0) calendarBandContainer(summary.presentPercent) else MaterialTheme.colorScheme.surfaceVariant,
                    fg = if (summary.totalMarkedStudents > 0) calendarBandColor(summary.presentPercent) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }

            if (classAggregates.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "इस तिथि ($dateIso) के लिए अभी कोई कक्षा या उपस्थिति रिकॉर्ड उपलब्ध नहीं है।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                // Consolidated Table Header
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("कक्षा", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.4f))
                        Text("कुल", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(0.7f))
                        Text("P", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = EmeraldPresent, textAlign = TextAlign.Center, modifier = Modifier.weight(0.7f))
                        Text("A", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CrimsonAbsent, textAlign = TextAlign.Center, modifier = Modifier.weight(0.7f))
                        Text("L", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = AmberLeave, textAlign = TextAlign.Center, modifier = Modifier.weight(0.6f))
                        Text("उपस्थिति %", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                    }
                }

                // Class Rows
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    classAggregates.forEachIndexed { idx, row ->
                        val defaultSec = row.sections.firstOrNull { !it.attendanceMarked }?.section
                            ?: row.sections.firstOrNull()?.section
                            ?: "A"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = canEditAttendance) {
                                    onOpenClassAttendance(row.className, defaultSec)
                                }
                                .testTag("consolidated_row_class_${row.className}")
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.4f)) {
                                Text(
                                    text = "कक्षा ${row.className}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${row.markedSectionsCount}/${row.sectionsCount} सेक्शन",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${row.totalStudents}",
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.7f)
                            )
                            Text(
                                text = if (row.hasAnyMarked) "${row.presentCount}" else "—",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (row.hasAnyMarked) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.7f)
                            )
                            Text(
                                text = if (row.hasAnyMarked) "${row.absentCount}" else "—",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (row.hasAnyMarked) CrimsonAbsent else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.7f)
                            )
                            Text(
                                text = if (row.hasAnyMarked) "${row.leaveCount}" else "—",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (row.hasAnyMarked) AmberLeave else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.6f)
                            )
                            Box(
                                modifier = Modifier.weight(1.1f),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (row.hasAnyMarked) calendarBandContainer(row.presentPercent) else CrimsonAbsentContainer.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = if (row.hasAnyMarked) {
                                            String.format(Locale.US, "%.1f%%", row.presentPercent)
                                        } else {
                                            "बाकी"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (row.hasAnyMarked) calendarBandColor(row.presentPercent) else CrimsonAbsent,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        if (idx < classAggregates.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                        }
                    }
                }

                // Grand Total Footer Row
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RoyalIndigoContainer,
                    border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("consolidated_grand_total_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "संपूर्ण योग",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigo,
                            modifier = Modifier.weight(1.4f)
                        )
                        Text(
                            text = "${summary.totalEnrolled}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigo,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.7f)
                        )
                        Text(
                            text = "${summary.totalPresent}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPresent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.7f)
                        )
                        Text(
                            text = "${summary.totalAbsent}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CrimsonAbsent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.7f)
                        )
                        Text(
                            text = "${summary.totalLeave}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AmberLeave,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.6f)
                        )
                        Text(
                            text = if (summary.totalMarkedStudents > 0) {
                                String.format(Locale.US, "%.1f%%", summary.presentPercent)
                            } else "--",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigo,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1.1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayKpiBox(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CalendarLegendChip(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
