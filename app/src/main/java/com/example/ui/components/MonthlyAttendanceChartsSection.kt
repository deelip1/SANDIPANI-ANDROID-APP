package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.util.MonthlyAttendanceChartHelper
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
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
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import java.util.Locale

private enum class MonthlyChartTab(val label: String, val testTag: String) {
    PERCENT_TREND("उपस्थिति % ट्रेंड", "monthly_chart_tab_percent"),
    PRESENT_ABSENT("उपस्थित बनाम अनुपस्थित", "monthly_chart_tab_counts")
}

/**
 * Dashboard Charts Section powered by Vico Compose M3 (`com.patrykandpatrick.vico:compose-m3`),
 * visually representing daily attendance trends across the current month from live Firestore data.
 */
@Composable
fun MonthlyAttendanceChartsSection(
    selectedDateIso: String,
    attendanceRecords: List<AttendanceRecord>,
    students: List<Student>,
    modifier: Modifier = Modifier,
    canExportPdf: Boolean = false,
    onExportMonthlyPdf: ((year: Int, monthZeroBased: Int) -> Unit)? = null
) {
    val initialYearMonth = remember(selectedDateIso) {
        MonthlyAttendanceChartHelper.parseYearMonthFromIso(selectedDateIso)
    }
    var displayedYear by remember(initialYearMonth) { mutableStateOf(initialYearMonth.first) }
    var displayedMonth by remember(initialYearMonth) { mutableStateOf(initialYearMonth.second) }
    var activeTab by remember { mutableStateOf(MonthlyChartTab.PERCENT_TREND) }

    val report = remember(displayedYear, displayedMonth, attendanceRecords, students) {
        MonthlyAttendanceChartHelper.computeMonthlyReport(
            year = displayedYear,
            monthZeroBased = displayedMonth,
            attendanceRecords = attendanceRecords,
            students = students
        )
    }

    val recordedPoints = remember(report) {
        report.dailyPoints.filter { it.hasData }
    }

    val lineModelProducer = remember { CartesianChartModelProducer() }
    val columnModelProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(recordedPoints) {
        if (recordedPoints.isNotEmpty()) {
            val xDays = recordedPoints.map { it.dayOfMonth }
            val yPercents = recordedPoints.map { it.attendancePercent }
            val yPresent = recordedPoints.map { it.presentCount }
            val yAbsent = recordedPoints.map { it.absentCount + it.leaveCount }

            lineModelProducer.runTransaction {
                lineSeries {
                    series(x = xDays, y = yPercents)
                }
            }
            columnModelProducer.runTransaction {
                columnSeries {
                    series(x = xDays, y = yPresent)
                    series(x = xDays, y = yAbsent)
                }
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_attendance_charts_section"),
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
            // Section Header & Month Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = "मासिक उपस्थिति चार्ट",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "मासिक उपस्थिति चार्ट (Monthly Trends)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${report.monthDisplayLabel} • ${report.recordedDaysCount} कार्यदिवस दर्ज",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val (ny, nm) = MonthlyAttendanceChartHelper.shiftYearMonth(displayedYear, displayedMonth, -1)
                            displayedYear = ny
                            displayedMonth = nm
                        },
                        modifier = Modifier.testTag("monthly_chart_prev_month")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "पिछला माह")
                    }
                    IconButton(
                        onClick = {
                            val (ny, nm) = MonthlyAttendanceChartHelper.shiftYearMonth(displayedYear, displayedMonth, 1)
                            displayedYear = ny
                            displayedMonth = nm
                        },
                        modifier = Modifier.testTag("monthly_chart_next_month")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "अगला माह")
                    }
                }
            }

            // Monthly KPI Summary Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonthlyKpiChip(
                    label = "मासिक औसत",
                    value = if (report.hasAnyData) String.format(Locale.US, "%.1f%%", report.averageAttendancePercent) else "—",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MonthlyKpiChip(
                    label = "कुल उपस्थित",
                    value = "${report.totalPresentSum}",
                    containerColor = EmeraldPresentContainer,
                    contentColor = EmeraldPresent,
                    modifier = Modifier.weight(1f)
                )
                MonthlyKpiChip(
                    label = "अनुपस्थित/अवकाश",
                    value = "${report.totalAbsentSum + report.totalLeaveSum}",
                    containerColor = CrimsonAbsentContainer,
                    contentColor = CrimsonAbsent,
                    modifier = Modifier.weight(1f)
                )
            }

            // Chart Mode Switcher Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonthlyChartTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        leadingIcon = {
                            Icon(
                                imageVector = if (tab == MonthlyChartTab.PERCENT_TREND) {
                                    Icons.AutoMirrored.Filled.ShowChart
                                } else {
                                    Icons.Default.BarChart
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(tab.testTag)
                    )
                }
            }

            if (!report.hasAnyData) {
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
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "${report.monthDisplayLabel} में अभी कोई उपस्थिति दर्ज नहीं है",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "जैसे ही शिक्षक दैनिक उपस्थिति सेव करेंगे, इस माह का लाइव ट्रेंड चार्ट यहाँ स्वतः अपडेट होगा।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val dayAxisFormatter = remember {
                    CartesianValueFormatter { _, value, _ -> "${value.toInt()}" }
                }
                val percentAxisFormatter = remember {
                    CartesianValueFormatter { _, value, _ -> "${value.toInt()}%" }
                }
                val countAxisFormatter = remember {
                    CartesianValueFormatter { _, value, _ -> "${value.toInt()}" }
                }

                ProvideVicoTheme(rememberM3VicoTheme()) {
                    if (activeTab == MonthlyChartTab.PERCENT_TREND) {
                        val lineLayer = rememberLineCartesianLayer(
                            lineProvider = LineCartesianLayer.LineProvider.series(
                                LineCartesianLayer.rememberLine(
                                    fill = LineCartesianLayer.LineFill.single(fill(RoyalIndigo)),
                                    areaFill = LineCartesianLayer.AreaFill.single(
                                        fill(RoyalIndigo.copy(alpha = 0.16f))
                                    )
                                )
                            )
                        )
                        CartesianChartHost(
                            chart = rememberCartesianChart(
                                lineLayer,
                                startAxis = VerticalAxis.rememberStart(
                                    valueFormatter = percentAxisFormatter
                                ),
                                bottomAxis = HorizontalAxis.rememberBottom(
                                    valueFormatter = dayAxisFormatter
                                )
                            ),
                            modelProducer = lineModelProducer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .testTag("vico_monthly_percent_line_chart")
                        )
                    } else {
                        val columnLayer = rememberColumnCartesianLayer(
                            columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                                rememberLineComponent(
                                    fill = fill(EmeraldPresent),
                                    thickness = 10.dp
                                ),
                                rememberLineComponent(
                                    fill = fill(CrimsonAbsent),
                                    thickness = 10.dp
                                )
                            )
                        )
                        CartesianChartHost(
                            chart = rememberCartesianChart(
                                columnLayer,
                                startAxis = VerticalAxis.rememberStart(
                                    valueFormatter = countAxisFormatter
                                ),
                                bottomAxis = HorizontalAxis.rememberBottom(
                                    valueFormatter = dayAxisFormatter
                                )
                            ),
                            modelProducer = columnModelProducer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .testTag("vico_monthly_counts_column_chart")
                        )
                    }
                }

                // Chart Legend & Best/Lowest Day Highlights
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (activeTab == MonthlyChartTab.PERCENT_TREND) {
                            LegendDot(color = RoyalIndigo, label = "दैनिक उपस्थिति % (X-अक्ष: दिनांक)")
                        } else {
                            LegendDot(color = EmeraldPresent, label = "उपस्थित (Present)")
                            LegendDot(color = CrimsonAbsent, label = "अनुपस्थित/अवकाश")
                        }
                    }
                }

                if (report.bestDay != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SaffronContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "सर्वोच्च दिवस: ${report.bestDay.dayOfMonth} तारीख (${String.format(Locale.US, "%.1f%%", report.bestDay.attendancePercent)})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = SaffronGold
                            )
                            if (report.lowestDay != null && report.lowestDay.dayOfMonth != report.bestDay.dayOfMonth) {
                                Text(
                                    text = "न्यूनतम: ${report.lowestDay.dayOfMonth} तारीख (${String.format(Locale.US, "%.1f%%", report.lowestDay.attendancePercent)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (canExportPdf && onExportMonthlyPdf != null && students.isNotEmpty()) {
                FilledTonalButton(
                    onClick = { onExportMonthlyPdf(displayedYear, displayedMonth) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("monthly_chart_export_pdf_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = "मासिक उपस्थिति PDF एक्सपोर्ट",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${report.monthDisplayLabel} मासिक PDF डाउनलोड / शेयर करें",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyKpiChip(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
