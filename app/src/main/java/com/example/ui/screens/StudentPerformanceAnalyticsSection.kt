package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Grading
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DakshataExam
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.Student
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TermExamSchedule
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.GradeDistributionBucket
import com.example.util.PerformanceSourceFilter
import com.example.util.PerformanceTrendPoint
import com.example.util.StudentPerformanceAnalyticsEngine
import com.example.util.StudentPerformanceSummaryRow
import com.example.util.SubjectPerformanceBar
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
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class SpotlightCategory(val label: String, val testTag: String) {
    TOP("शीर्ष विद्यार्थी", "perf_spotlight_top"),
    IMPROVED("सुधार ट्रेंड", "perf_spotlight_improved"),
    SUPPORT("सुधार आवश्यक", "perf_spotlight_support")
}

@Composable
fun StudentPerformanceAnalyticsSection(
    students: List<Student>,
    termExamSchedules: List<TermExamSchedule>,
    termExamMarks: List<TermExamMarkRecord>,
    dakshataExams: List<DakshataExam>,
    dakshataMarksSheets: List<DakshataMarksSheet>,
    pratibhaParvExams: List<PratibhaParvExam>,
    pratibhaParvSheets: List<PratibhaParvSheet>,
    onOpenTermExamHub: () -> Unit = {},
    onOpenDakshataExamSystem: () -> Unit = {},
    onOpenPratibhaParv: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var sourceFilter by remember { mutableStateOf(PerformanceSourceFilter.ALL) }
    var classFilter by remember { mutableStateOf("ALL") }
    var sectionFilter by remember { mutableStateOf("ALL") }
    var subjectFilter by remember { mutableStateOf("ALL") }
    var selectedStudentId by remember { mutableStateOf<String?>(null) }
    var showPassOverlay by remember { mutableStateOf(true) }
    var activeSpotlight by remember { mutableStateOf(SpotlightCategory.TOP) }
    var showStudentPicker by remember { mutableStateOf(false) }

    val allPoints = remember(
        students,
        termExamSchedules,
        termExamMarks,
        dakshataExams,
        dakshataMarksSheets,
        pratibhaParvExams,
        pratibhaParvSheets
    ) {
        StudentPerformanceAnalyticsEngine.extractAllAssessmentPoints(
            students = students,
            termExamSchedules = termExamSchedules,
            termExamMarks = termExamMarks,
            dakshataExams = dakshataExams,
            dakshataMarksSheets = dakshataMarksSheets,
            pratibhaParvExams = pratibhaParvExams,
            pratibhaParvSheets = pratibhaParvSheets
        )
    }

    val report = remember(
        allPoints,
        sourceFilter,
        classFilter,
        sectionFilter,
        subjectFilter,
        selectedStudentId
    ) {
        StudentPerformanceAnalyticsEngine.buildReport(
            allPoints = allPoints,
            sourceFilter = sourceFilter,
            classFilter = classFilter,
            sectionFilter = sectionFilter,
            subjectFilter = subjectFilter,
            selectedStudentId = selectedStudentId
        )
    }

    // Reset stale dependent filters if data source narrows available options
    LaunchedEffect(report.availableClasses) {
        if (classFilter != "ALL" && classFilter !in report.availableClasses) {
            classFilter = "ALL"
            sectionFilter = "ALL"
        }
    }
    LaunchedEffect(report.availableSections) {
        if (sectionFilter != "ALL" && sectionFilter !in report.availableSections) {
            sectionFilter = "ALL"
        }
    }
    LaunchedEffect(report.availableSubjects) {
        if (subjectFilter != "ALL" && subjectFilter !in report.availableSubjects) {
            subjectFilter = "ALL"
        }
    }

    val selectedStudentSummary = remember(selectedStudentId, report.allStudentSummaries) {
        selectedStudentId?.let { id -> report.allStudentSummaries.firstOrNull { it.studentId == id } }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.tertiary

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("student_performance_analytics_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Hero Header with Tonal Gradient + Source Filter Chips
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    primaryColor.copy(alpha = 0.14f),
                                    secondaryColor.copy(alpha = 0.06f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = primaryColor,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                        contentDescription = "छात्र प्रदर्शन विश्लेषण",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "छात्र प्रदर्शन ट्रेंड एवं ग्रेड विश्लेषण",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Performance Trends & Grade Distribution • Live Vico Charts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${report.totalEvaluatedEntries} अंक",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Source Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PerformanceSourceFilter.entries.forEach { src ->
                            FilterChip(
                                selected = sourceFilter == src,
                                onClick = {
                                    sourceFilter = src
                                    selectedStudentId = null
                                },
                                label = {
                                    Text(src.hindiLabel, style = MaterialTheme.typography.labelMedium)
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("perf_source_${src.name.lowercase(Locale.ROOT)}")
                            )
                        }
                    }

                    // Class / Section / Subject Dropdown Filters
                    if (allPoints.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompactFilterDropdown(
                                label = if (classFilter == "ALL") "कक्षा: सभी" else "कक्षा $classFilter",
                                options = listOf("ALL" to "सभी कक्षाएँ") + report.availableClasses.map { it to "कक्षा $it" },
                                selectedKey = classFilter,
                                onSelect = { chosen ->
                                    classFilter = chosen
                                    sectionFilter = "ALL"
                                    selectedStudentId = null
                                },
                                testTag = "perf_filter_class"
                            )
                            CompactFilterDropdown(
                                label = if (sectionFilter == "ALL") "सेक्शन: सभी" else "सेक्शन $sectionFilter",
                                options = listOf("ALL" to "सभी सेक्शन") + report.availableSections.map { it to "सेक्शन $it" },
                                selectedKey = sectionFilter,
                                onSelect = { chosen ->
                                    sectionFilter = chosen
                                    selectedStudentId = null
                                },
                                testTag = "perf_filter_section"
                            )
                            CompactFilterDropdown(
                                label = if (subjectFilter == "ALL") "विषय: सभी" else subjectFilter.substringBefore("(").trim(),
                                options = listOf("ALL" to "सभी विषय") + report.availableSubjects.map { it to it },
                                selectedKey = subjectFilter,
                                onSelect = { subjectFilter = it },
                                testTag = "perf_filter_subject"
                            )
                            FilledTonalButton(
                                onClick = { showStudentPicker = true },
                                enabled = report.allStudentSummaries.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("perf_pick_student_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonSearch,
                                    contentDescription = "छात्र चुनें",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = selectedStudentSummary?.studentName?.take(14) ?: "छात्र तुलना",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Active Student Comparison Pill
                        AnimatedVisibility(visible = selectedStudentSummary != null) {
                            selectedStudentSummary?.let { stu ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SaffronContainer.copy(alpha = 0.72f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "व्यक्तिगत तुलना सक्रिय: ${stu.studentName} (कक्षा ${stu.className}-${stu.section})",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "औसत: ${formatPct(stu.averagePercent)} • ग्रेड ${stu.overallGrade} • ${stu.assessmentsCount} मूल्यांकन",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = { selectedStudentId = null },
                                            modifier = Modifier.testTag("perf_clear_student_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "छात्र तुलना हटाएँ"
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

        // 2. Empty State if no marks recorded yet
        if (!report.hasChartData) {
            item {
                PerformanceEmptyStateCard(
                    hasAnyDataInOtherFilters = allPoints.isNotEmpty(),
                    onResetFilters = {
                        sourceFilter = PerformanceSourceFilter.ALL
                        classFilter = "ALL"
                        sectionFilter = "ALL"
                        subjectFilter = "ALL"
                        selectedStudentId = null
                    },
                    onOpenTermExamHub = onOpenTermExamHub,
                    onOpenDakshataExamSystem = onOpenDakshataExamSystem,
                    onOpenPratibhaParv = onOpenPratibhaParv
                )
            }
        } else {
            // 3. 4-Metric KPI Bento Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PerfKpiCard(
                            title = "औसत प्राप्तांक %",
                            value = formatPct(report.overallAveragePercent),
                            subtitle = "${report.uniqueStudentsAssessed} छात्र मूल्यांकित",
                            icon = Icons.AutoMirrored.Filled.ShowChart,
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        PerfKpiCard(
                            title = "उत्तीर्ण दर (Pass %)",
                            value = formatPct(report.overallPassRatePercent),
                            subtitle = "${report.totalEvaluatedEntries} विषय प्रविष्टियाँ",
                            icon = Icons.Default.CheckCircle,
                            containerColor = EmeraldPresentContainer.copy(alpha = 0.78f),
                            accentColor = EmeraldPresent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PerfKpiCard(
                            title = "उत्कृष्ट ग्रेड (A+/A)",
                            value = formatPct(report.topGradeSharePercent),
                            subtitle = "शीर्ष प्रदर्शन हिस्सेदारी",
                            icon = Icons.Default.EmojiEvents,
                            containerColor = SaffronContainer.copy(alpha = 0.78f),
                            accentColor = SaffronGold,
                            modifier = Modifier.weight(1f)
                        )
                        val deltaPositive = report.trendDeltaPercent >= 0.0
                        val deltaText = when {
                            report.trendPoints.size < 2 -> "1 परीक्षा"
                            deltaPositive -> "+${formatPct(report.trendDeltaPercent)}"
                            else -> "-${formatPct(abs(report.trendDeltaPercent))}"
                        }
                        PerfKpiCard(
                            title = if (selectedStudentSummary != null) "छात्र ट्रेंड बदलाव" else "प्रदर्शन ट्रेंड",
                            value = deltaText,
                            subtitle = if (report.trendPoints.size < 2) "अधिक टर्म पर ट्रेंड बनेगा" else "${report.trendPoints.size} परीक्षा चक्र",
                            icon = if (deltaPositive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                            containerColor = if (deltaPositive) EmeraldPresentContainer.copy(alpha = 0.65f) else CrimsonAbsentContainer.copy(alpha = 0.72f),
                            accentColor = if (deltaPositive) EmeraldPresent else CrimsonAbsent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Vico Chart 1: Student Performance Trend Analysis (Line Chart)
            item {
                PerformanceTrendVicoLineCard(
                    trendPoints = report.trendPoints,
                    selectedStudentName = selectedStudentSummary?.studentName,
                    showPassRateOverlay = showPassOverlay,
                    onTogglePassOverlay = { showPassOverlay = !showPassOverlay }
                )
            }

            // 5. Vico Chart 2: Grade Distribution Graph (A+ .. E Column Chart)
            item {
                GradeDistributionVicoBarCard(
                    gradeBuckets = report.gradeBuckets,
                    absentCount = report.totalAbsentEntries,
                    scopeSubtitle = selectedStudentSummary?.let { "${it.studentName} का ग्रेड वितरण" }
                        ?: "सभी मूल्यांकित प्रविष्टियों का ग्रेड वितरण (A+ से E)"
                )
            }

            // 6. Vico Chart 3: Subject-Wise Average Performance (Column Chart)
            if (report.subjectBars.isNotEmpty()) {
                item {
                    SubjectPerformanceVicoBarCard(
                        subjectBars = report.subjectBars,
                        scopeSubtitle = selectedStudentSummary?.let { "${it.studentName} — विषयवार औसत %" }
                            ?: "विषयवार औसत प्राप्तांक % (Subject-Wise Average)"
                    )
                }
            }

            // 7. Interactive Student Spotlight (Tap any student to overlay on Trend Chart)
            item {
                StudentSpotlightCard(
                    activeCategory = activeSpotlight,
                    onSelectCategory = { activeSpotlight = it },
                    topPerformers = report.topPerformers,
                    mostImproved = report.mostImproved,
                    needsSupport = report.needsSupport,
                    selectedStudentId = selectedStudentId,
                    onSelectStudent = { stuId ->
                        selectedStudentId = if (selectedStudentId == stuId) null else stuId
                    }
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showStudentPicker) {
        StudentPerformancePickerDialog(
            students = report.allStudentSummaries,
            selectedStudentId = selectedStudentId,
            onSelect = { id ->
                selectedStudentId = id
                showStudentPicker = false
            },
            onDismiss = { showStudentPicker = false }
        )
    }
}

@Composable
private fun PerformanceTrendVicoLineCard(
    trendPoints: List<PerformanceTrendPoint>,
    selectedStudentName: String?,
    showPassRateOverlay: Boolean,
    onTogglePassOverlay: () -> Unit
) {
    val hasStudentOverlay = selectedStudentName != null &&
        trendPoints.any { it.selectedStudentPercent != null }

    val lineModelProducer = remember { CartesianChartModelProducer() }
    val primaryLineColor = MaterialTheme.colorScheme.primary
    val studentLineColor = SaffronGold
    val passLineColor = EmeraldPresent

    // Prepare safe points for Vico lineSeries (Vico renders smoothly with >=1 points;
    // duplicating single-point horizontally into a 2-step flat baseline ensures visible stroke)
    val chartLabels = remember(trendPoints) {
        if (trendPoints.size == 1) {
            listOf(trendPoints.first().shortLabel, trendPoints.first().shortLabel)
        } else {
            trendPoints.map { it.shortLabel }
        }
    }

    LaunchedEffect(trendPoints, hasStudentOverlay, showPassRateOverlay) {
        if (trendPoints.isNotEmpty()) {
            val classY = if (trendPoints.size == 1) {
                listOf(trendPoints.first().classAveragePercent, trendPoints.first().classAveragePercent)
            } else {
                trendPoints.map { it.classAveragePercent }
            }
            val xIdx = classY.indices.map { it }

            lineModelProducer.runTransaction {
                lineSeries {
                    series(x = xIdx, y = classY)
                    if (hasStudentOverlay) {
                        val stuY = if (trendPoints.size == 1) {
                            val v = trendPoints.first().selectedStudentPercent ?: trendPoints.first().classAveragePercent
                            listOf(v, v)
                        } else {
                            trendPoints.map { it.selectedStudentPercent ?: it.classAveragePercent }
                        }
                        series(x = xIdx, y = stuY)
                    } else if (showPassRateOverlay) {
                        val passY = if (trendPoints.size == 1) {
                            listOf(trendPoints.first().passRatePercent, trendPoints.first().passRatePercent)
                        } else {
                            trendPoints.map { it.passRatePercent }
                        }
                        series(x = xIdx, y = passY)
                    }
                }
            }
        }
    }

    val percentFormatter = remember {
        CartesianValueFormatter { _, value, _ -> "${value.roundToInt()}%" }
    }
    val bottomFormatter = remember(chartLabels) {
        CartesianValueFormatter { _, value, _ ->
            val idx = value.roundToInt().coerceIn(0, (chartLabels.size - 1).coerceAtLeast(0))
            chartLabels.getOrElse(idx) { "" }.ifBlank { " " }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vico_performance_trend_card"),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "प्रदर्शन ट्रेंड ग्राफ (Performance Trend)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hasStudentOverlay) {
                            "$selectedStudentName बनाम कक्षा औसत % (परीक्षा अनुसार)"
                        } else {
                            "परीक्षा / टर्म अनुसार औसत प्राप्तांक % एवं उत्तीर्ण दर"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!hasStudentOverlay) {
                    FilterChip(
                        selected = showPassRateOverlay,
                        onClick = onTogglePassOverlay,
                        label = { Text("Pass %", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("perf_toggle_pass_overlay")
                    )
                }
            }

            ProvideVicoTheme(rememberM3VicoTheme()) {
                val primaryLine = LineCartesianLayer.rememberLine(
                    fill = LineCartesianLayer.LineFill.single(fill(primaryLineColor)),
                    areaFill = LineCartesianLayer.AreaFill.single(fill(primaryLineColor.copy(alpha = 0.16f)))
                )
                val secondaryLineColor = if (hasStudentOverlay) studentLineColor else passLineColor
                val secondaryLine = LineCartesianLayer.rememberLine(
                    fill = LineCartesianLayer.LineFill.single(fill(secondaryLineColor)),
                    areaFill = LineCartesianLayer.AreaFill.single(fill(secondaryLineColor.copy(alpha = 0.10f)))
                )

                val lineLayer = if (hasStudentOverlay || showPassRateOverlay) {
                    rememberLineCartesianLayer(
                        lineProvider = LineCartesianLayer.LineProvider.series(primaryLine, secondaryLine)
                    )
                } else {
                    rememberLineCartesianLayer(
                        lineProvider = LineCartesianLayer.LineProvider.series(primaryLine)
                    )
                }

                CartesianChartHost(
                    chart = rememberCartesianChart(
                        lineLayer,
                        startAxis = VerticalAxis.rememberStart(valueFormatter = percentFormatter),
                        bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = bottomFormatter)
                    ),
                    modelProducer = lineModelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .testTag("vico_performance_trend_line_chart")
                )
            }

            // Legend Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendItem(color = primaryLineColor, label = "कक्षा / विद्यालय औसत %")
                if (hasStudentOverlay) {
                    ChartLegendItem(color = studentLineColor, label = "$selectedStudentName %")
                } else if (showPassRateOverlay) {
                    ChartLegendItem(color = passLineColor, label = "उत्तीर्ण दर (Pass %)")
                }
            }

            // Per-Assessment Exact Breakdown Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                trendPoints.forEach { pt ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(12.dp)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = pt.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "औसत ${formatPct(pt.classAveragePercent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = primaryLineColor,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (pt.selectedStudentPercent != null) {
                                Text(
                                    text = "छात्र ${formatPct(pt.selectedStudentPercent)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SaffronGold,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Text(
                                    text = "उत्तीर्ण ${formatPct(pt.passRatePercent)} (${pt.appearedCount})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeDistributionVicoBarCard(
    gradeBuckets: List<GradeDistributionBucket>,
    absentCount: Int,
    scopeSubtitle: String
) {
    val columnModelProducer = remember { CartesianChartModelProducer() }
    val barColor = MaterialTheme.colorScheme.primary

    LaunchedEffect(gradeBuckets) {
        if (gradeBuckets.isNotEmpty()) {
            val xValues = gradeBuckets.indices.map { it }
            val yCounts = gradeBuckets.map { it.count }
            columnModelProducer.runTransaction {
                columnSeries {
                    series(x = xValues, y = yCounts)
                }
            }
        }
    }

    val countFormatter = remember {
        CartesianValueFormatter { _, value, _ -> "${value.roundToInt()}" }
    }
    val gradeAxisFormatter = remember(gradeBuckets) {
        CartesianValueFormatter { _, value, _ ->
            val idx = value.roundToInt().coerceIn(0, (gradeBuckets.size - 1).coerceAtLeast(0))
            gradeBuckets.getOrElse(idx) { return@CartesianValueFormatter " " }.grade
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vico_grade_distribution_card"),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldPresentContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = "ग्रेड वितरण ग्राफ",
                                tint = EmeraldPresent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "ग्रेड वितरण ग्राफ (Grade Distribution)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = scopeSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (absentCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CrimsonAbsentContainer
                    ) {
                        Text(
                            text = "AB: $absentCount",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = CrimsonAbsent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            ProvideVicoTheme(rememberM3VicoTheme()) {
                val columnLayer = rememberColumnCartesianLayer(
                    columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                        rememberLineComponent(
                            fill = fill(barColor),
                            thickness = 18.dp
                        )
                    )
                )
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        columnLayer,
                        startAxis = VerticalAxis.rememberStart(valueFormatter = countFormatter),
                        bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = gradeAxisFormatter)
                    ),
                    modelProducer = columnModelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .testTag("vico_grade_distribution_column_chart")
                )
            }

            // Color-coded Grade Band Chips (2 rows of 4 for clean readability)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                gradeBuckets.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { bucket ->
                            val tint = gradeTintColor(bucket.grade)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = tint.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(1.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = bucket.grade,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = tint
                                    )
                                    Text(
                                        text = "${bucket.count}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${bucket.sharePercent.roundToInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun SubjectPerformanceVicoBarCard(
    subjectBars: List<SubjectPerformanceBar>,
    scopeSubtitle: String
) {
    val displayed = remember(subjectBars) { subjectBars.take(8) }
    val modelProducer = remember { CartesianChartModelProducer() }
    val barTint = RoyalIndigo

    LaunchedEffect(displayed) {
        if (displayed.isNotEmpty()) {
            val xIdx = displayed.indices.map { it }
            val yAvg = displayed.map { it.averagePercent }
            modelProducer.runTransaction {
                columnSeries {
                    series(x = xIdx, y = yAvg)
                }
            }
        }
    }

    val pctFormatter = remember {
        CartesianValueFormatter { _, value, _ -> "${value.roundToInt()}%" }
    }
    val subAxisFormatter = remember(displayed) {
        CartesianValueFormatter { _, value, _ ->
            val idx = value.roundToInt().coerceIn(0, (displayed.size - 1).coerceAtLeast(0))
            displayed.getOrElse(idx) { return@CartesianValueFormatter " " }.shortLabel
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vico_subject_performance_card"),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Grading,
                            contentDescription = "विषयवार प्रदर्शन",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "विषयवार प्रदर्शन ग्राफ (Subject Comparison)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = scopeSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ProvideVicoTheme(rememberM3VicoTheme()) {
                val columnLayer = rememberColumnCartesianLayer(
                    columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                        rememberLineComponent(
                            fill = fill(barTint),
                            thickness = 16.dp
                        )
                    )
                )
                CartesianChartHost(
                    chart = rememberCartesianChart(
                        columnLayer,
                        startAxis = VerticalAxis.rememberStart(valueFormatter = pctFormatter),
                        bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = subAxisFormatter)
                    ),
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .testTag("vico_subject_performance_column_chart")
                )
            }

            // Strongest & Focus-Needed Subject Highlights
            val strongest = displayed.firstOrNull()
            val weakest = displayed.lastOrNull()?.takeIf { displayed.size > 1 }
            if (strongest != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "सर्वश्रेष्ठ विषय: ${strongest.subjectName} — औसत ${formatPct(strongest.averagePercent)} (उत्तीर्ण ${formatPct(strongest.passRatePercent)})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = EmeraldPresent
                        )
                        if (weakest != null) {
                            Text(
                                text = "अतिरिक्त ध्यान आवश्यक: ${weakest.subjectName} — औसत ${formatPct(weakest.averagePercent)} (उत्तीर्ण ${formatPct(weakest.passRatePercent)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonAbsent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentSpotlightCard(
    activeCategory: SpotlightCategory,
    onSelectCategory: (SpotlightCategory) -> Unit,
    topPerformers: List<StudentPerformanceSummaryRow>,
    mostImproved: List<StudentPerformanceSummaryRow>,
    needsSupport: List<StudentPerformanceSummaryRow>,
    selectedStudentId: String?,
    onSelectStudent: (String) -> Unit
) {
    val activeRows = when (activeCategory) {
        SpotlightCategory.TOP -> topPerformers
        SpotlightCategory.IMPROVED -> mostImproved
        SpotlightCategory.SUPPORT -> needsSupport
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("perf_student_spotlight_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(
                    text = "छात्र प्रदर्शन सूची (Student Insights)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "किसी भी छात्र पर टैप करें और ऊपर ट्रेंड ग्राफ में कक्षा औसत से तुलना देखें",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpotlightCategory.entries.forEach { cat ->
                    val count = when (cat) {
                        SpotlightCategory.TOP -> topPerformers.size
                        SpotlightCategory.IMPROVED -> mostImproved.size
                        SpotlightCategory.SUPPORT -> needsSupport.size
                    }
                    FilterChip(
                        selected = activeCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text("${cat.label} ($count)", style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(cat.testTag)
                    )
                }
            }

            if (activeRows.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when (activeCategory) {
                            SpotlightCategory.IMPROVED -> "सुधार ट्रेंड की गणना के लिए कम से कम 2 परीक्षाओं के अंक आवश्यक हैं।"
                            SpotlightCategory.SUPPORT -> "इस फ़िल्टर में कोई भी छात्र सुधार-आवश्यक श्रेणी (<50%) में नहीं है।"
                            SpotlightCategory.TOP -> "इस फ़िल्टर में कोई छात्र प्रविष्टि उपलब्ध नहीं है।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeRows.forEachIndexed { idx, row ->
                        val isSelected = selectedStudentId == row.studentId
                        val gradeTint = gradeTintColor(row.overallGrade)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectStudent(row.studentId) }
                                .testTag("perf_spotlight_row_${row.studentId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(gradeTint.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = gradeTint
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.studentName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val deltaStr = if (row.assessmentsCount >= 2) {
                                        val sign = if (row.trendDeltaPercent >= 0) "+" else ""
                                        " • ट्रेंड $sign${formatPct(row.trendDeltaPercent)}"
                                    } else ""
                                    Text(
                                        text = "कक्षा ${row.className}-${row.section}${if (row.rollNo.isNotBlank()) " • रोल ${row.rollNo}" else ""}$deltaStr",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatPct(row.averagePercent),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = gradeTint
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = gradeTint.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "ग्रेड ${row.overallGrade}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = gradeTint,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
}

@Composable
private fun PerformanceEmptyStateCard(
    hasAnyDataInOtherFilters: Boolean,
    onResetFilters: () -> Unit,
    onOpenTermExamHub: () -> Unit,
    onOpenDakshataExamSystem: () -> Unit,
    onOpenPratibhaParv: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("perf_empty_state_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (hasAnyDataInOtherFilters) Icons.Default.FilterList else Icons.Default.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                text = if (hasAnyDataInOtherFilters) {
                    "चुने गए फ़िल्टर में कोई परीक्षा अंक उपलब्ध नहीं हैं"
                } else {
                    "अभी कोई परीक्षा अंक दर्ज नहीं हैं"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (hasAnyDataInOtherFilters) {
                    "सभी कक्षाओं या परीक्षा स्रोतों का डेटा देखने के लिए फ़िल्टर रीसेट करें।"
                } else {
                    "जैसे ही टर्म परीक्षा, दक्षता या प्रतिभा पर्व मॉड्यूल में विद्यार्थियों के अंक दर्ज होंगे, यहाँ लाइव Vico प्रदर्शन ट्रेंड और ग्रेड वितरण ग्राफ स्वतः तैयार हो जाएँगे।"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (hasAnyDataInOtherFilters) {
                Button(
                    onClick = onResetFilters,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("perf_reset_filters_btn")
                ) {
                    Text("सभी फ़िल्टर रीसेट करें")
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenTermExamHub,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("perf_empty_open_term_exam_btn")
                    ) {
                        Text("टर्म परीक्षा अंक प्रविष्टि खोलें")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenDakshataExamSystem,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("perf_empty_open_dakshata_btn")
                        ) {
                            Text("दक्षता परीक्षा")
                        }
                        OutlinedButton(
                            onClick = onOpenPratibhaParv,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("perf_empty_open_pratibha_btn")
                        ) {
                            Text("प्रतिभा पर्व")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentPerformancePickerDialog(
    students: List<StudentPerformanceSummaryRow>,
    selectedStudentId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(students, query) {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) students else students.filter {
            it.studentName.lowercase(Locale.ROOT).contains(q) ||
                it.rollNo.lowercase(Locale.ROOT).contains(q) ||
                it.className.lowercase(Locale.ROOT).contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "छात्र चुनें (व्यक्तिगत ट्रेंड तुलना)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("नाम, रोल नंबर या कक्षा खोजें") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perf_student_search_input")
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedStudentId == null) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelect(null) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "सभी विद्यार्थी (कक्षा / विद्यालय औसत)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    items(filtered, key = { it.studentId }) { stu ->
                        val active = selectedStudentId == stu.studentId
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelect(stu.studentId) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stu.studentName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "कक्षा ${stu.className}-${stu.section} • ${stu.assessmentsCount} परीक्षाएँ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${formatPct(stu.averagePercent)} (${stu.overallGrade})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = gradeTintColor(stu.overallGrade)
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("बंद करें")
            }
        }
    )
}

@Composable
private fun CompactFilterDropdown(
    label: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTag)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (key, title) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (key == selectedKey) FontWeight.Bold else FontWeight.Normal,
                            color = if (key == selectedKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        onSelect(key)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun PerfKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun gradeTintColor(grade: String): Color = when (grade.trim().uppercase(Locale.ROOT)) {
    "A+" -> EmeraldPresent
    "A" -> EmeraldSecondary
    "B+", "B" -> RoyalIndigo
    "C+", "C" -> SaffronGold
    "D" -> AmberLeave
    else -> CrimsonAbsent
}

private fun formatPct(value: Double): String = String.format(Locale.US, "%.1f%%", value)
