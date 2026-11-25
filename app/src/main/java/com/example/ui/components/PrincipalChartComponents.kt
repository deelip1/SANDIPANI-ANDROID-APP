package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassAggregatedAttendance
import com.example.data.model.DailyAttendanceTrendPoint
import com.example.data.model.PrincipalDashboardAnalytics
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronGold
import java.util.Locale

private fun attendanceBarColor(item: ClassAggregatedAttendance, muted: Color): Color = when {
    !item.hasAnyMarked -> muted
    item.presentPercent >= 80.0 -> EmeraldPresent
    item.presentPercent >= 60.0 -> AmberLeave
    else -> CrimsonAbsent
}

/**
 * Interactive vertical bar chart visualizing class-wise attendance percentages aggregated from
 * Firestore, complete with a 75% benchmark line, color-coded thresholds, tap-to-inspect details,
 * and highest/lowest class insights.
 */
@Composable
fun ClassAttendanceBarChartCard(
    analytics: PrincipalDashboardAnalytics,
    canEditAttendance: Boolean,
    onOpenClassAttendance: (className: String, section: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val classes = analytics.classAggregates
    var selectedClassName by remember(analytics.dateIso, classes) {
        mutableStateOf(
            classes.firstOrNull { it.hasAnyMarked }?.className ?: classes.firstOrNull()?.className
        )
    }
    val selectedClass = classes.firstOrNull { it.className == selectedClassName }
    val mutedBarColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("principal_class_bar_chart_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                            imageVector = Icons.Default.BarChart,
                            contentDescription = "कक्षावार चार्ट",
                            tint = RoyalIndigo,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "कक्षावार उपस्थिति प्रतिशत चार्ट",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Class-wise Attendance % • Firestore लाइव विश्लेषण",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (analytics.averageClassPresentPercent > 0.0) {
                    Surface(
                        color = RoyalIndigoContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "औसत ${String.format(Locale.US, "%.0f%%", analytics.averageClassPresentPercent)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigo,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Color Legend Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot("≥80% उत्तम", EmeraldPresent)
                LegendDot("60-79%", AmberLeave)
                LegendDot("<60% कम", CrimsonAbsent)
                LegendDot("बाकी", mutedBarColor)
            }

            if (classes.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "कक्षावार चार्ट देखने के लिए पहले विद्यार्थी और उपस्थिति दर्ज करें।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                // Bar Chart Area with Y-Axis + 75% Benchmark Line + Scrollable Class Bars
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Y-Axis Labels
                    Column(
                        modifier = Modifier
                            .width(34.dp)
                            .fillMaxHeight()
                            .padding(top = 18.dp, bottom = 30.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text("100%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("75%", style = MaterialTheme.typography.labelSmall, color = SaffronGold, fontWeight = FontWeight.Bold)
                        Text("50%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("0%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Spacer(Modifier.width(6.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        // Background Grid Lines + 75% Dashed Target Benchmark Line
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 22.dp, bottom = 30.dp)
                        ) {
                            val strokeW = 1.dp.toPx()
                            listOf(0f, 0.5f, 1f).forEach { frac ->
                                val y = size.height * (1f - frac)
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = strokeW
                                )
                            }
                            // 75% Target Benchmark Line
                            val y75 = size.height * 0.25f
                            drawLine(
                                color = SaffronGold.copy(alpha = 0.75f),
                                start = Offset(0f, y75),
                                end = Offset(size.width, y75),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )
                        }

                        // Horizontally scrollable bars so even all 15 classes render cleanly
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            classes.forEach { item ->
                                val isSelected = item.className == selectedClassName
                                val barColor = attendanceBarColor(item, mutedBarColor)
                                val targetFrac = if (item.hasAnyMarked) {
                                    (item.presentPercent / 100.0).toFloat().coerceIn(0.05f, 1f)
                                } else {
                                    0.08f
                                }
                                val animatedFrac by animateFloatAsState(
                                    targetValue = targetFrac,
                                    animationSpec = tween(durationMillis = 550),
                                    label = "bar_${item.className}"
                                )
                                val pctLabel = if (item.hasAnyMarked) {
                                    "${String.format(Locale.US, "%.0f", item.presentPercent)}%"
                                } else {
                                    "—"
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(52.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) RoyalIndigoContainer.copy(alpha = 0.45f)
                                            else Color.Transparent
                                        )
                                        .semantics {
                                            contentDescription = "कक्षा ${item.className} उपस्थिति $pctLabel"
                                        }
                                        .clickable(role = Role.Button) {
                                            selectedClassName = item.className
                                        }
                                        .testTag("chart_bar_class_${item.className}")
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = pctLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (item.hasAnyMarked) barColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )

                                    Spacer(Modifier.height(4.dp))

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val barWidth = (size.width * 0.68f).coerceAtLeast(16.dp.toPx())
                                            val barHeight = (size.height * animatedFrac).coerceAtLeast(6.dp.toPx())
                                            val left = (size.width - barWidth) / 2f
                                            val top = size.height - barHeight
                                            drawRoundRect(
                                                color = barColor,
                                                topLeft = Offset(left, top),
                                                size = Size(barWidth, barHeight),
                                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                            )
                                            if (isSelected) {
                                                drawRoundRect(
                                                    color = RoyalIndigo,
                                                    topLeft = Offset(left, top),
                                                    size = Size(barWidth, barHeight),
                                                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                                                    style = Stroke(width = 2.dp.toPx())
                                                )
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(6.dp))

                                    Text(
                                        text = item.className.take(5),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) RoyalIndigo else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Selected Class Interactive Inspector
                if (selectedClass != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chart_selected_class_inspector")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "कक्षा ${selectedClass.className} (${selectedClass.markedSectionsCount}/${selectedClass.sectionsCount} सेक्शन दर्ज)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (selectedClass.hasAnyMarked) {
                                        "उपस्थित: ${selectedClass.presentCount} (${String.format(Locale.US, "%.1f%%", selectedClass.presentPercent)}) • अनुपस्थित: ${selectedClass.absentCount} • अवकाश: ${selectedClass.leaveCount}"
                                    } else {
                                        "कुल ${selectedClass.totalStudents} विद्यार्थी • अभी उपस्थिति दर्ज नहीं हुई"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canEditAttendance) {
                                val targetSection = selectedClass.sections
                                    .firstOrNull { !it.attendanceMarked }?.section
                                    ?: selectedClass.sections.firstOrNull()?.section
                                    ?: "A"
                                Button(
                                    onClick = { onOpenClassAttendance(selectedClass.className, targetSection) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalIndigo),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("chart_inspect_open_attendance")
                                ) {
                                    Icon(Icons.Default.EditCalendar, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("खोलें", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                // Highest / Lowest Class Insights Strip
                if (analytics.highestClass != null && analytics.lowestClass != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InsightHighlightPill(
                            icon = Icons.Default.TrendingUp,
                            title = "सर्वश्रेष्ठ कक्षा",
                            value = "कक्षा ${analytics.highestClass.className} (${String.format(Locale.US, "%.0f%%", analytics.highestClass.presentPercent)})",
                            bg = EmeraldPresentContainer,
                            fg = EmeraldPresent,
                            modifier = Modifier.weight(1f)
                        )
                        InsightHighlightPill(
                            icon = Icons.Default.TrendingDown,
                            title = if (analytics.lowAttendanceClassesCount > 0) "ध्यान आवश्यक (<75%)" else "सबसे कम कक्षा",
                            value = "कक्षा ${analytics.lowestClass.className} (${String.format(Locale.US, "%.0f%%", analytics.lowestClass.presentPercent)})",
                            bg = if (analytics.lowestClass.presentPercent < 75.0) CrimsonAbsentContainer else AmberLeaveContainer,
                            fg = if (analytics.lowestClass.presentPercent < 75.0) CrimsonAbsent else AmberLeave,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 7-Day School Attendance Trend Line & Area Chart aggregated from Firestore `attendance_records`.
 */
@Composable
fun AttendanceTrendLineChartCard(
    trendPoints: List<DailyAttendanceTrendPoint>,
    modifier: Modifier = Modifier
) {
    val recordedDays = trendPoints.count { it.hasData }
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("principal_trend_line_chart_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                            imageVector = Icons.Default.ShowChart,
                            contentDescription = "7-दिन का ट्रेंड",
                            tint = EmeraldPresent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "7-दिवसीय विद्यालय उपस्थिति ट्रेंड",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "7-Day School Attendance Trend ($recordedDays/7 दिन दर्ज)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (trendPoints.isEmpty()) {
                Text(
                    text = "अभी ट्रेंड डेटा उपलब्ध नहीं है।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Percentage labels row above chart
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        trendPoints.forEach { pt ->
                            Text(
                                text = if (pt.hasData) "${String.format(Locale.US, "%.0f%%", pt.presentPercent)}" else "—",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (pt.hasData) FontWeight.Bold else FontWeight.Normal,
                                color = if (pt.hasData) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Line + Gradient Area Canvas
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .padding(horizontal = 12.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val topPad = 10.dp.toPx()
                        val botPad = 10.dp.toPx()
                        val usableH = (h - topPad - botPad).coerceAtLeast(1f)

                        // Grid lines at 0%, 50%, 100%
                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            val y = topPad + usableH * (1f - frac)
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        val stepX = if (trendPoints.size > 1) w / (trendPoints.size - 1) else 0f
                        val activeOffsets = mutableListOf<Offset>()

                        trendPoints.forEachIndexed { idx, pt ->
                            if (pt.hasData) {
                                val x = idx * stepX
                                val y = topPad + usableH * (1f - (pt.presentPercent / 100.0).toFloat().coerceIn(0f, 1f))
                                activeOffsets += Offset(x, y)
                            }
                        }

                        if (activeOffsets.size >= 2) {
                            val linePath = Path().apply {
                                moveTo(activeOffsets.first().x, activeOffsets.first().y)
                                for (i in 1 until activeOffsets.size) {
                                    lineTo(activeOffsets[i].x, activeOffsets[i].y)
                                }
                            }
                            val fillPath = Path().apply {
                                addPath(linePath)
                                lineTo(activeOffsets.last().x, topPad + usableH)
                                lineTo(activeOffsets.first().x, topPad + usableH)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        EmeraldPresent.copy(alpha = 0.28f),
                                        EmeraldPresent.copy(alpha = 0.02f)
                                    ),
                                    startY = topPad,
                                    endY = topPad + usableH
                                )
                            )
                            drawPath(
                                path = linePath,
                                color = EmeraldPresent,
                                style = Stroke(
                                    width = 3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        // Draw point markers
                        trendPoints.forEachIndexed { idx, pt ->
                            val x = idx * stepX
                            if (pt.hasData) {
                                val y = topPad + usableH * (1f - (pt.presentPercent / 100.0).toFloat().coerceIn(0f, 1f))
                                drawCircle(color = Color.White, radius = 5.5.dp.toPx(), center = Offset(x, y))
                                drawCircle(color = EmeraldPresent, radius = 3.8.dp.toPx(), center = Offset(x, y))
                            } else {
                                drawCircle(
                                    color = gridColor,
                                    radius = 3.dp.toPx(),
                                    center = Offset(x, topPad + usableH)
                                )
                            }
                        }
                    }

                    // Date axis labels row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        trendPoints.forEach { pt ->
                            Text(
                                text = pt.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Class-level aggregated card showing combined class attendance percentage bar + individual
 * section chips that jump straight into that section's attendance register.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClassAggregateRowCard(
    aggregate: ClassAggregatedAttendance,
    canEdit: Boolean,
    onOpenSection: (className: String, section: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = attendanceBarColor(aggregate, MaterialTheme.colorScheme.outline)
    val defaultSection = aggregate.sections.firstOrNull { !it.attendanceMarked }?.section
        ?: aggregate.sections.firstOrNull()?.section
        ?: "A"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = canEdit) { onOpenSection(aggregate.className, defaultSection) }
            .testTag("class_aggregate_card_${aggregate.className}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = aggregate.className.take(3),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "कक्षा ${aggregate.className}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${aggregate.totalStudents} विद्यार्थी • ${aggregate.markedSectionsCount}/${aggregate.sectionsCount} सेक्शन दर्ज",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (aggregate.hasAnyMarked) accent.copy(alpha = 0.14f) else CrimsonAbsentContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (aggregate.isFullyMarked) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = if (aggregate.hasAnyMarked) {
                                String.format(Locale.US, "%.1f%%", aggregate.presentPercent)
                            } else {
                                "बाकी"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (aggregate.hasAnyMarked) accent else CrimsonAbsent
                        )
                    }
                }
            }

            // Stacked Visual Attendance Bar (Present / Absent / Leave)
            if (aggregate.hasAnyMarked) {
                val pWeight = (aggregate.presentCount.toFloat() / aggregate.markedStudents.toFloat()).coerceIn(0f, 1f)
                val aWeight = (aggregate.absentCount.toFloat() / aggregate.markedStudents.toFloat()).coerceIn(0f, 1f)
                val lWeight = (aggregate.leaveCount.toFloat() / aggregate.markedStudents.toFloat()).coerceIn(0f, 1f)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (pWeight > 0f) {
                        Box(modifier = Modifier.weight(pWeight).fillMaxHeight().background(EmeraldPresent))
                    }
                    if (aWeight > 0f) {
                        Box(modifier = Modifier.weight(aWeight).fillMaxHeight().background(CrimsonAbsent))
                    }
                    if (lWeight > 0f) {
                        Box(modifier = Modifier.weight(lWeight).fillMaxHeight().background(AmberLeave))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "उपस्थित: ${aggregate.presentCount}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldPresent
                    )
                    Text(
                        text = "अनुपस्थित: ${aggregate.absentCount}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = CrimsonAbsent
                    )
                    Text(
                        text = "अवकाश: ${aggregate.leaveCount}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = AmberLeave
                    )
                }
            }

            // Individual Section Quick-Jump Pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                aggregate.sections.forEach { sec ->
                    val secText = if (sec.attendanceMarked) {
                        "सेक्शन ${sec.section}: ${String.format(Locale.US, "%.0f%%", sec.presentPercent)}"
                    } else {
                        "सेक्शन ${sec.section}: दर्ज करें"
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (sec.attendanceMarked) EmeraldPresentContainer else CrimsonAbsentContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .clickable(enabled = canEdit) { onOpenSection(sec.className, sec.section) }
                            .testTag("class_summary_card_${sec.className}_${sec.section}")
                    ) {
                        Text(
                            text = secText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (sec.attendanceMarked) EmeraldPresent else CrimsonAbsent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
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

@Composable
private fun InsightHighlightPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.labelSmall, color = fg)
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
