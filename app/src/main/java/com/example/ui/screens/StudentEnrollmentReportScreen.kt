package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.ui.components.ZoomableContainer
import com.example.util.ClassEnrollmentGroup
import com.example.util.ExportManager
import com.example.util.ExportedArtifact
import com.example.util.SchoolEnrollmentSummary
import com.example.util.StudentEnrollmentExportHelper
import com.example.util.StudentEnrollmentReportHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentEnrollmentReportScreen(
    schoolName: String,
    students: List<Student>,
    permissions: EffectivePermissions,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedClass by remember { mutableStateOf<String?>(null) }
    var selectedSection by remember { mutableStateOf<String?>(null) }
    var showCategoryColumns by remember { mutableStateOf(false) }
    var pendingSaveArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    val availableClasses by remember(students) {
        derivedStateOf { StudentEnrollmentReportHelper.availableClasses(students) }
    }
    val availableSections by remember(students, selectedClass) {
        derivedStateOf { StudentEnrollmentReportHelper.availableSections(students, selectedClass) }
    }
    val summary by remember(students, selectedClass, selectedSection) {
        derivedStateOf {
            StudentEnrollmentReportHelper.buildSummary(
                students = students,
                filterClass = selectedClass,
                filterSection = selectedSection
            )
        }
    }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val artifact = pendingSaveArtifact
        pendingSaveArtifact = null
        if (uri != null && artifact != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    ExportManager.copyArtifactToUri(context, artifact, uri)
                }
                if (res.isSuccess) {
                    onShowMessage("रिपोर्ट फ़ाइल सेव की गई: ${artifact.displayName}")
                } else {
                    onShowMessage("फ़ाइल सेव करने में त्रुटि।")
                }
            }
        }
    }

    fun buildFilterSubtitle(): String = buildString {
        append(if (selectedClass != null) "कक्षा $selectedClass" else "सभी कक्षाएं")
        append(" • ")
        append(if (selectedSection != null) "सेक्शन $selectedSection" else "सभी सेक्शन")
    }

    fun exportReport(format: ExportFormat, saveToDevice: Boolean) {
        if (summary.grandTotal == 0) {
            onShowMessage("एक्सपोर्ट के लिए कोई नामांकित विद्यार्थी नहीं मिला।")
            return
        }
        scope.launch {
            isExporting = true
            val result = withContext(Dispatchers.IO) {
                when (format) {
                    ExportFormat.PDF -> StudentEnrollmentExportHelper.generateEnrollmentReportPdf(
                        context = context,
                        schoolName = schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                        summary = summary,
                        filterSubtitle = buildFilterSubtitle()
                    )
                    ExportFormat.EXCEL -> StudentEnrollmentExportHelper.generateEnrollmentReportXlsx(
                        context = context,
                        summary = summary
                    )
                    ExportFormat.CSV -> StudentEnrollmentExportHelper.generateEnrollmentReportCsv(
                        context = context,
                        summary = summary
                    )
                }
            }
            isExporting = false
            result.onSuccess { artifact ->
                if (saveToDevice) {
                    pendingSaveArtifact = artifact
                    saveDocumentLauncher.launch(artifact.displayName)
                } else if (format == ExportFormat.PDF) {
                    ExportManager.openPdfPreview(context, artifact)
                } else {
                    ExportManager.shareExportedFile(context, artifact)
                }
            }.onFailure { err ->
                onShowMessage("रिपोर्ट तैयार करने में त्रुटि: ${err.localizedMessage ?: "अज्ञात त्रुटि"}")
            }
        }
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
                            text = "नामांकन रिपोर्ट (कक्षा • सेक्शन • लिंग)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Class-Wise, Section-Wise & Gender-Wise Enrollment",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("enrollment_report_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "वापस जाएं"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        ZoomableContainer(
            testTagPrefix = "enrollment_report_zoom",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("enrollment_report_lazy_column"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // 1. Hero KPI Banner + Gender Proportion Bar
            item {
                EnrollmentSummaryHeroCard(summary = summary)
            }

            // 2. Export Actions Strip (PDF / Excel / CSV + Save)
            if (permissions.canExportReports) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "रिपोर्ट डाउनलोड / शेयर करें (Export Report)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { exportReport(ExportFormat.PDF, saveToDevice = false) },
                                    enabled = !isExporting && summary.grandTotal > 0,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("enrollment_export_pdf_btn")
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { exportReport(ExportFormat.EXCEL, saveToDevice = false) },
                                    enabled = !isExporting && summary.grandTotal > 0,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("enrollment_export_excel_btn")
                                ) {
                                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Excel", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { exportReport(ExportFormat.CSV, saveToDevice = false) },
                                    enabled = !isExporting && summary.grandTotal > 0,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("enrollment_export_csv_btn")
                                ) {
                                    Icon(Icons.Default.TableRows, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("CSV", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { exportReport(ExportFormat.PDF, saveToDevice = true) },
                                    enabled = !isExporting && summary.grandTotal > 0,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("enrollment_save_pdf_btn")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF सेव करें", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = { exportReport(ExportFormat.EXCEL, saveToDevice = true) },
                                    enabled = !isExporting && summary.grandTotal > 0,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("enrollment_save_excel_btn")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Excel सेव करें", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Interactive Class & Section Filter Chips + Category Toggle
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "कक्षा चुनें (Class Filter)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedClass == null,
                                onClick = {
                                    selectedClass = null
                                    selectedSection = null
                                },
                                label = { Text("सभी (${students.size})") },
                                modifier = Modifier.testTag("enrollment_filter_class_all")
                            )
                        }
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = {
                                    selectedClass = if (selectedClass == cls) null else cls
                                    selectedSection = null
                                },
                                label = { Text("कक्षा $cls") },
                                modifier = Modifier.testTag("enrollment_filter_class_$cls")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "सेक्शन चुनें (Section Filter)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilterChip(
                            selected = showCategoryColumns,
                            onClick = { showCategoryColumns = !showCategoryColumns },
                            label = { Text(if (showCategoryColumns) "वर्ग (GEN/OBC/SC/ST) ✓" else "+ वर्ग विवरण") },
                            modifier = Modifier.testTag("enrollment_toggle_category_chip")
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSection == null,
                                onClick = { selectedSection = null },
                                label = { Text("सभी सेक्शन") },
                                modifier = Modifier.testTag("enrollment_filter_section_all")
                            )
                        }
                        items(availableSections) { sec ->
                            FilterChip(
                                selected = selectedSection == sec,
                                onClick = { selectedSection = if (selectedSection == sec) null else sec },
                                label = { Text("सेक्शन $sec") },
                                modifier = Modifier.testTag("enrollment_filter_section_$sec")
                            )
                        }
                    }
                }
            }

            // 4. Class-Wise & Section-Wise Breakdown Cards
            if (summary.classGroups.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "चयनित फ़िल्टर के लिए कोई नामांकित विद्यार्थी नहीं मिला।",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(summary.classGroups, key = { it.className }) { group ->
                    ClassEnrollmentBreakdownCard(
                        group = group,
                        showCategoryBreakdown = showCategoryColumns
                    )
                }

                // 5. Grand School Total Card
                item {
                    GrandTotalEnrollmentCard(
                        summary = summary,
                        showCategoryBreakdown = showCategoryColumns
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun EnrollmentSummaryHeroCard(summary: SchoolEnrollmentSummary) {
    val boysPctText = String.format(Locale.US, "%.1f%%", summary.boysPercent)
    val girlsPctText = String.format(Locale.US, "%.1f%%", summary.girlsPercent)
    val boysWeight = if (summary.grandTotal > 0) (summary.grandBoys.toFloat() / summary.grandTotal).coerceIn(0.02f, 0.98f) else 0.5f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("enrollment_hero_summary_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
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
                Column {
                    Text(
                        text = "कुल नामांकित विद्यार्थी (Total Enrolled)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Text(
                        text = "${summary.grandTotal}",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "${summary.totalClasses} कक्षाएं",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${summary.totalSections} सेक्शन",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EnrollmentStatTile(
                    label = "बालक (Boys)",
                    value = "${summary.grandBoys}",
                    subtext = boysPctText,
                    containerColor = MaterialTheme.colorScheme.surface,
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                EnrollmentStatTile(
                    label = "बालिका (Girls)",
                    value = "${summary.grandGirls}",
                    subtext = girlsPctText,
                    containerColor = MaterialTheme.colorScheme.surface,
                    valueColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                if (summary.grandOther > 0) {
                    EnrollmentStatTile(
                        label = "अन्य (Other)",
                        value = "${summary.grandOther}",
                        subtext = "",
                        containerColor = MaterialTheme.colorScheme.surface,
                        valueColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(0.8f)
                    )
                }
            }

            // Boys vs Girls Proportion Bar
            if (summary.grandTotal > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(boysWeight)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight((1f - boysWeight).coerceAtLeast(0.02f))
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "बालक $boysPctText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "बालिका $girlsPctText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EnrollmentStatTile(
    label: String,
    value: String,
    subtext: String,
    containerColor: androidx.compose.ui.graphics.Color,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (subtext.isNotBlank()) {
                Text(
                    text = subtext,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = valueColor
                )
            }
        }
    }
}

@Composable
private fun ClassEnrollmentBreakdownCard(
    group: ClassEnrollmentGroup,
    showCategoryBreakdown: Boolean
) {
    val boysWeight = if (group.totalStudents > 0) (group.totalBoys.toFloat() / group.totalStudents).coerceIn(0.03f, 0.97f) else 0.5f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("enrollment_class_card_${group.className}"),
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
                Column {
                    Text(
                        text = "कक्षा ${group.className} (Class ${group.className})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${group.sections.size} सेक्शन • बालक ${group.totalBoys} | बालिका ${group.totalGirls}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "कुल ${group.totalStudents}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Mini ratio bar
            if (group.totalStudents > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(boysWeight)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight((1f - boysWeight).coerceAtLeast(0.03f))
                            .background(MaterialTheme.colorScheme.tertiary)
                    )
                }
            }

            // Table Header
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("सेक्शन", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f))
                    Text("बालक", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    Text("बालिका", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    if (group.totalOther > 0) {
                        Text("अन्य", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(0.75f))
                    }
                    Text("कुल", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.95f))
                }
            }

            // Per-Section Rows
            group.sections.forEachIndexed { idx, row ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "सेक्शन ${row.section}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1.2f)
                        )
                        Text(
                            text = "${row.boysCount}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${row.girlsCount}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        if (group.totalOther > 0) {
                            Text(
                                text = "${row.otherCount}",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                        Text(
                            text = "${row.totalCount}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.95f)
                        )
                    }
                    if (showCategoryBreakdown) {
                        Text(
                            text = "GEN: ${row.genCount}  •  OBC: ${row.obcCount}  •  SC: ${row.scCount}  •  ST: ${row.stCount}  •  EWS: ${row.ewsCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 10.dp, bottom = 4.dp)
                        )
                    }
                    if (idx < group.sections.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }

            // Class Subtotal Footer
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "कक्षा ${group.className} योग",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1.2f)
                        )
                        Text(
                            text = "${group.totalBoys}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${group.totalGirls}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        if (group.totalOther > 0) {
                            Text(
                                text = "${group.totalOther}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                        Text(
                            text = "${group.totalStudents}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.95f)
                        )
                    }
                    if (showCategoryBreakdown) {
                        Text(
                            text = "कुल वर्ग — GEN: ${group.totalGen} | OBC: ${group.totalObc} | SC: ${group.totalSc} | ST: ${group.totalSt} | EWS: ${group.totalEws}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GrandTotalEnrollmentCard(
    summary: SchoolEnrollmentSummary,
    showCategoryBreakdown: Boolean
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("enrollment_grand_total_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "विद्यालय महायोग (Grand School Total)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "बालक (Boys): ${summary.grandBoys}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Text(
                    text = "बालिका (Girls): ${summary.grandGirls}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Text(
                    text = "कुल: ${summary.grandTotal}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            if (showCategoryBreakdown) {
                Text(
                    text = "GEN: ${summary.grandGen}  •  OBC: ${summary.grandObc}  •  SC: ${summary.grandSc}  •  ST: ${summary.grandSt}  •  EWS: ${summary.grandEws}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f)
                )
            }
        }
    }
}
