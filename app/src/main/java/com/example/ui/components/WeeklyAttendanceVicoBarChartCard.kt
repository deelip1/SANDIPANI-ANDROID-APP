package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.Student
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.WeeklyAttendanceSummaryHelper
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import java.util.Locale

private enum class WeeklyBarChartMetric(val label: String, val testTag: String) {
    PRESENT_ABSENT("उपस्थित / अनुपस्थित", "weekly_bar_mode_counts"),
    ATTENDANCE_PERCENT("उपस्थिति %", "weekly_bar_mode_percent")
}

/**
 * Dashboard Weekly Attendance Summary Bar Chart powered by Vico Compose M3.
 * Displays a 7-day rolling school-wide summary with grouped Present vs. Absent bars
 * and a toggleable Attendance % bar view.
 */
@Composable
fun WeeklyAttendanceVicoBarChartCard(
    anchorDateIso: String,
    attendanceRecords: List<AttendanceRecord>,
    students: List<Student>,
    modifier: Modifier = Modifier
) {
    var selectedMetric by remember { mutableStateOf(WeeklyBarChartMetric.PRESENT_ABSENT) }

    val weeklySummary = remember(anchorDateIso, attendanceRecords, students) {
        WeeklyAttendanceSummaryHelper.buildLast7DaysSummary(
            attendanceRecords = attendanceRecords,
            students = students,
            anchorDateIso = anchorDateIso
        )
    }

    val countsProducer = remember { CartesianChartModelProducer() }
    val percentProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(weeklySummary) {
        if (weeklySummary.hasAnyData) {
            val xIndices = weeklySummary.days.indices.toList()
            val presentSeries = weeklySummary.days.map { it.presentCount }
            val absentLeaveSeries = weeklySummary.days.map { it.absentCount + it.leaveCount }
            val percentSeries = weeklySummary.days.map { it.attendancePercent }

            countsProducer.runTransaction {
                columnSeries {
                    series(x = xIndices, y = presentSeries)
                    series(x = xIndices, y = absentLeaveSeries)
                }
            }
            percentProducer.runTransaction {
                columnSeries {
                    series(x = xIndices, y = percentSeries)
                }
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_attendance_vico_bar_chart_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldPresentContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = "साप्ताहिक उपस्थिति बार चार्ट",
                                tint = EmeraldPresent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "साप्ताहिक उपस्थिति सारांश (Weekly Bar Chart)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${weeklySummary.rangeDisplayLabel} • ${weeklySummary.markedDaysCount}/7 दिन दर्ज",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (weeklySummary.hasAnyData) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1f%%", weeklySummary.averageAttendancePercent),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Weekly KPI Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WeeklyKpiTile(
                    label = "साप्ताहिक औसत",
                    value = if (weeklySummary.hasAnyData) {
                        String.format(Locale.US, "%.1f%%", weeklySummary.averageAttendancePercent)
                    } else "—",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                WeeklyKpiTile(
                    label = "कुल उपस्थित",
                    value = weeklySummary.totalPresent.toString(),
                    containerColor = EmeraldPresentContainer,
                    contentColor = EmeraldPresent,
                    modifier = Modifier.weight(1f)
                )
                WeeklyKpiTile(
                    label = "अनुपस्थित/अवकाश",
                    value = (weeklySummary.totalAbsent + weeklySummary.totalLeave).toString(),
                    containerColor = CrimsonAbsentContainer,
                    contentColor = CrimsonAbsent,
                    modifier = Modifier.weight(1f)
                )
            }

            // Metric Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WeeklyBarChartMetric.entries.forEach { mode ->
                    FilterChip(
                        selected = selectedMetric == mode,
                        onClick = { selectedMetric = mode },
                        leadingIcon = {
                            Icon(
                                imageVector = if (mode == WeeklyBarChartMetric.PRESENT_ABSENT) {
                                    Icons.Default.BarChart
                                } else {
                                    Icons.Default.Percent
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(mode.testTag)
                    )
                }
            }

            if (!weeklySummary.hasAnyData) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarViewWeek,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "पिछले 7 दिनों में उपस्थिति दर्ज नहीं है",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "जैसे ही शिक्षक दैनिक उपस्थिति सेव करेंगे, साप्ताहिक बार चार्ट यहाँ लाइव दिखेगा।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val weekdayAxisFormatter = remember(weeklySummary.days) {
                    CartesianValueFormatter { _, value, _ ->
                        val idx = value.toInt().coerceIn(0, weeklySummary.days.lastIndex)
                        val pt = weeklySummary.days[idx]
                        "${pt.shortDayLabel} ${pt.dayNumberLabel}"
                    }
                }
                val countAxisFormatter = remember {
                    CartesianValueFormatter { _, value, _ -> "${value.toInt()}" }
                }
                val percentAxisFormatter = remember {
                    CartesianValueFormatter { _, value, _ -> "${value.toInt()}%" }
                }

                ProvideVicoTheme(rememberM3VicoTheme()) {
                    if (selectedMetric == WeeklyBarChartMetric.PRESENT_ABSENT) {
                        val groupedColumnLayer = rememberColumnCartesianLayer(
                            columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                                rememberLineComponent(
                                    fill = fill(EmeraldPresent),
                                    thickness = 12.dp
                                ),
                                rememberLineComponent(
                                    fill = fill(CrimsonAbsent),
                                    thickness = 12.dp
                                )
                            )
                        )
                        CartesianChartHost(
                            chart = rememberCartesianChart(
                                groupedColumnLayer,
                                startAxis = VerticalAxis.rememberStart(
                                    valueFormatter = countAxisFormatter
                                ),
                                bottomAxis = HorizontalAxis.rememberBottom(
                                    valueFormatter = weekdayAxisFormatter
                                )
                            ),
                            modelProducer = countsProducer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .testTag("vico_weekly_attendance_counts_bar_chart")
                        )
                    } else {
                        val percentColumnLayer = rememberColumnCartesianLayer(
                            columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                                rememberLineComponent(
                                    fill = fill(RoyalIndigo),
                                    thickness = 18.dp
                                )
                            )
                        )
                        CartesianChartHost(
                            chart = rememberCartesianChart(
                                percentColumnLayer,
                                startAxis = VerticalAxis.rememberStart(
                                    valueFormatter = percentAxisFormatter
                                ),
                                bottomAxis = HorizontalAxis.rememberBottom(
                                    valueFormatter = weekdayAxisFormatter
                                )
                            ),
                            modelProducer = percentProducer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .testTag("vico_weekly_attendance_percent_bar_chart")
                        )
                    }
                }

                // Legend & Peak Day Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selectedMetric == WeeklyBarChartMetric.PRESENT_ABSENT) {
                            WeeklyLegendItem(color = EmeraldPresent, label = "उपस्थित (Present)")
                            WeeklyLegendItem(color = CrimsonAbsent, label = "अनुपस्थित/अवकाश")
                        } else {
                            WeeklyLegendItem(color = RoyalIndigo, label = "दैनिक उपस्थिति % (7 दिन)")
                        }
                    }
                }

                weeklySummary.peakDay?.let { peak ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SaffronContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "सप्ताह का श्रेष्ठ दिन: ${peak.shortDayLabel} (${peak.dateIso}) — ${peak.presentCount} उपस्थित (${String.format(Locale.US, "%.1f%%", peak.attendancePercent)})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = SaffronGold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyKpiTile(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor.copy(alpha = 0.75f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WeeklyLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color = color, shape = CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
