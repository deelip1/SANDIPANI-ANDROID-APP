package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.MinorityCommunity
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.Student
import com.example.data.model.StudentGender
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.components.ZoomableContainer
import com.example.util.DailyAttendanceRegisterExporter
import com.example.util.ExportManager
import com.example.util.ExportedArtifact
import com.example.util.MinorityClassMatrixRow
import com.example.util.MinorityRegisterEntry
import com.example.util.MinorityReportExporter
import com.example.util.MinorityReportFilter
import com.example.util.MinorityReportHelper
import com.example.util.MinorityWingGroup
import com.example.util.REPORT_EXPORT_DENIED_MESSAGE
import com.example.util.StudentDirectoryFilterHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class MinorityReportViewMode(val labelHi: String, val labelEn: String) {
    SUMMARY_MATRIX("कक्षा-वार तालिका", "Summary Matrix"),
    STUDENT_REGISTER("छात्र-वार पंजिका", "Student Register")
}

/**
 * Official Minority Student Report Screen (MP Govt School / Scholarship Format)
 * featuring live KPI cards, Class-Wise & Gender-Wise Summary Matrix with Wing subtotals,
 * filterable Student-Wise Minority Register, and RBAC-gated Landscape A4 Print / PDF / Excel / CSV export.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MinorityStudentReportScreen(
    schoolName: String,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    permissions: EffectivePermissions,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenAutoIdentify: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var viewMode by rememberSaveable { mutableStateOf(MinorityReportViewMode.SUMMARY_MATRIX) }
    var selectedAcademicYear by rememberSaveable { mutableStateOf("2026-27") }
    var selectedWing by rememberSaveable { mutableStateOf<MinorityWingGroup?>(null) }
    var selectedClass by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedSection by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedGender by rememberSaveable { mutableStateOf<StudentGender?>(null) }
    var selectedCommunity by rememberSaveable { mutableStateOf<MinorityCommunity?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    var pendingSaveArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    val availableClasses = remember(students, selectedWing) {
        students
            .filter { selectedWing == null || MinorityWingGroup.fromClassName(it.className) == selectedWing }
            .map { it.className.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedWith(compareBy({ StudentDirectoryFilterHelper.gradeRank(it) }, { it }))
    }

    val availableSections = remember(students, selectedClass, selectedWing) {
        students
            .filter {
                (selectedWing == null || MinorityWingGroup.fromClassName(it.className) == selectedWing) &&
                    (selectedClass == null || it.className.trim().equals(selectedClass, ignoreCase = true))
            }
            .map { it.section.trim().uppercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    val report by remember(
        students,
        attendanceRecords,
        selectedAcademicYear,
        selectedWing,
        selectedClass,
        selectedSection,
        selectedGender,
        selectedCommunity,
        searchQuery
    ) {
        derivedStateOf {
            MinorityReportHelper.buildReport(
                allStudents = students,
                attendanceRecords = attendanceRecords,
                filter = MinorityReportFilter(
                    academicYear = selectedAcademicYear,
                    wing = selectedWing,
                    className = selectedClass,
                    section = selectedSection,
                    gender = selectedGender,
                    community = selectedCommunity,
                    searchQuery = searchQuery
                )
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
                    onShowMessage("अल्पसंख्यक रिपोर्ट सेव की गई: ${artifact.displayName}")
                } else {
                    onShowMessage("फ़ाइल सेव करने में त्रुटि।")
                }
            }
        }
    }

    fun buildScopeSubtitle(): String = buildList {
        selectedWing?.let { add(it.labelHi) }
        selectedClass?.let { add(StudentDirectoryFilterHelper.formatGradeLabel(it)) }
        selectedSection?.let { add("सेक्शन $it") }
        selectedCommunity?.let { add(it.bilingualLabel) }
        selectedGender?.let { add(it.hindiLabel) }
    }.joinToString(" • ").ifBlank { "सभी कक्षाएं व सेक्शन (All Classes & Sections)" }

    fun handlePrintPdf() {
        if (!permissions.canPrintReports) {
            onShowMessage(REPORT_EXPORT_DENIED_MESSAGE)
            return
        }
        scope.launch {
            isExporting = true
            val res = withContext(Dispatchers.IO) {
                MinorityReportExporter.generateLandscapePdf(
                    context = context,
                    report = report,
                    schoolName = schoolName.ifBlank { SCHOOL_FULL_NAME_EN },
                    scopeSubtitle = buildScopeSubtitle()
                )
            }
            isExporting = false
            res.onSuccess { artifact ->
                DailyAttendanceRegisterExporter.printPdfFile(
                    context = context,
                    pdfFile = artifact.file,
                    jobName = "Minority Student Report - $selectedAcademicYear"
                )
            }.onFailure { err ->
                onShowMessage("प्रिंट PDF तैयार करने में त्रुटि: ${err.localizedMessage ?: "अज्ञात त्रुटि"}")
            }
        }
    }

    fun handleExport(format: ExportFormat, saveToDevice: Boolean) {
        val allowed = when (format) {
            ExportFormat.PDF -> permissions.canExportPdfReports
            ExportFormat.EXCEL, ExportFormat.CSV -> permissions.canExportExcelReports
        }
        if (!allowed) {
            onShowMessage(REPORT_EXPORT_DENIED_MESSAGE)
            return
        }
        scope.launch {
            isExporting = true
            val res = withContext(Dispatchers.IO) {
                when (format) {
                    ExportFormat.PDF -> MinorityReportExporter.generateLandscapePdf(
                        context = context,
                        report = report,
                        schoolName = schoolName.ifBlank { SCHOOL_FULL_NAME_EN },
                        scopeSubtitle = buildScopeSubtitle()
                    )
                    ExportFormat.EXCEL -> MinorityReportExporter.generateXlsx(context, report)
                    ExportFormat.CSV -> MinorityReportExporter.generateCsv(
                        context = context,
                        report = report,
                        schoolName = schoolName.ifBlank { SCHOOL_FULL_NAME_EN }
                    )
                }
            }
            isExporting = false
            res.onSuccess { artifact ->
                if (saveToDevice) {
                    pendingSaveArtifact = artifact
                    saveDocumentLauncher.launch(artifact.displayName)
                } else if (format == ExportFormat.PDF) {
                    ExportManager.openPdfPreview(context, artifact)
                } else {
                    ExportManager.shareExportedFile(context, artifact)
                }
            }.onFailure { err ->
                onShowMessage("रिपोर्ट एक्सपोर्ट विफल: ${err.localizedMessage ?: "अज्ञात त्रुटि"}")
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
                            text = "अल्पसंख्यक वर्ग छात्र रिपोर्ट",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Official Minority Category Report ($selectedAcademicYear)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("minority_report_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                actions = {
                    if (onOpenAutoIdentify != null) {
                        IconButton(
                            onClick = onOpenAutoIdentify,
                            modifier = Modifier.testTag("minority_report_open_auto_identify_icon")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "मुस्लिम छात्र पहचान")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!permissions.canViewReports && !permissions.actingAsPrincipal) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                PermissionLockedBanner(REPORT_EXPORT_DENIED_MESSAGE)
            }
            return@Scaffold
        }

        ZoomableContainer(
            testTagPrefix = "minority_report_zoom",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("minority_report_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // Official Header & Live KPI Summary
            item(key = "minority_kpi_hero") {
                val kpis = report.kpis
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "स्कूल शिक्षा विभाग, मध्यप्रदेश शासन • ${schoolName.ifBlank { SCHOOL_FULL_NAME_EN }}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MinorityKpiTile(
                                    title = "कुल नामांकित",
                                    primary = "${kpis.totalEnrolled}",
                                    sub = "Enrolled",
                                    modifier = Modifier.weight(1f)
                                )
                                MinorityKpiTile(
                                    title = "कुल अल्पसंख्यक",
                                    primary = "${kpis.totalMinority}",
                                    sub = "B:${kpis.totalMinorityBoys} • G:${kpis.totalMinorityGirls} (${String.format(Locale.US, "%.1f%%", kpis.minorityPercent)})",
                                    modifier = Modifier.weight(1.3f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MinorityKpiTile(
                                    title = "मुस्लिम (Muslim)",
                                    primary = "${kpis.muslimTotal}",
                                    sub = "बालक ${kpis.muslimBoys} | बालिका ${kpis.muslimGirls}",
                                    modifier = Modifier.weight(1f)
                                )
                                MinorityKpiTile(
                                    title = "अन्य अल्पसंख्यक",
                                    primary = "${kpis.otherMinorityTotal}",
                                    sub = "बालक ${kpis.otherMinorityBoys} | बालिका ${kpis.otherMinorityGirls}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            // Other Minority Breakdown chips (Jain, Sikh, Christian, Buddhist, Parsi, Other)
                            val nonZeroOthers = kpis.communityCounts.entries.filter {
                                it.key != MinorityCommunity.MUSLIM && it.value > 0
                            }
                            if (nonZeroOthers.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    nonZeroOthers.forEach { (comm, cnt) ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                        ) {
                                            Text(
                                                text = "${comm.bilingualLabel}: $cnt",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Export & Print Action Bar (RBAC-Gated)
            item(key = "export_actions") {
                val canPrint = permissions.canPrintReports
                val canPdf = permissions.canExportPdfReports
                val canExcel = permissions.canExportExcelReports
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "प्रिंट एवं एक्सपोर्ट (Official A4 Landscape PDF / Excel / CSV)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!canPrint && !canPdf && !canExcel) {
                            PermissionLockedBanner(REPORT_EXPORT_DENIED_MESSAGE)
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (canPrint) {
                                    Button(
                                        onClick = { handlePrintPdf() },
                                        enabled = !isExporting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("minority_report_print_button")
                                    ) {
                                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("प्रिंट (Print A4)")
                                    }
                                }
                                if (canPdf) {
                                    FilledTonalButton(
                                        onClick = { handleExport(ExportFormat.PDF, saveToDevice = false) },
                                        enabled = !isExporting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("minority_report_pdf_preview_button")
                                    ) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("PDF देखें")
                                    }
                                    OutlinedButton(
                                        onClick = { handleExport(ExportFormat.PDF, saveToDevice = true) },
                                        enabled = !isExporting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("minority_report_pdf_save_button")
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("PDF सेव")
                                    }
                                }
                                if (canExcel) {
                                    FilledTonalButton(
                                        onClick = { handleExport(ExportFormat.EXCEL, saveToDevice = true) },
                                        enabled = !isExporting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("minority_report_excel_button")
                                    ) {
                                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Excel (.xlsx)")
                                    }
                                    OutlinedButton(
                                        onClick = { handleExport(ExportFormat.CSV, saveToDevice = true) },
                                        enabled = !isExporting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("minority_report_csv_button")
                                    ) {
                                        Icon(Icons.Default.TableRows, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("CSV (.csv)")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Segmented Switch: View 1 (Summary Matrix) vs View 2 (Student Register)
            item(key = "view_mode_switch") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    MinorityReportViewMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = viewMode == mode,
                            onClick = { viewMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = MinorityReportViewMode.entries.size
                            ),
                            modifier = Modifier.testTag("minority_report_mode_${mode.name}")
                        ) {
                            Text(
                                text = "${mode.labelHi} (${mode.labelEn})",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Filters (Wing, Class, Section, Gender, Community)
            item(key = "filters_block") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Academic Year & Wing filter row
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedWing == null,
                                onClick = {
                                    selectedWing = null
                                    selectedClass = null
                                    selectedSection = null
                                },
                                label = { Text("सभी विंग") }
                            )
                        }
                        items(MinorityWingGroup.entries, key = { it.name }) { wing ->
                            FilterChip(
                                selected = selectedWing == wing,
                                onClick = {
                                    selectedWing = if (selectedWing == wing) null else wing
                                    selectedClass = null
                                    selectedSection = null
                                },
                                label = { Text(wing.labelHi) },
                                modifier = Modifier.testTag("minority_wing_filter_${wing.name}")
                            )
                        }
                    }

                    // Class filter row
                    if (availableClasses.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedClass == null,
                                    onClick = {
                                        selectedClass = null
                                        selectedSection = null
                                    },
                                    label = { Text("सभी कक्षाएं") }
                                )
                            }
                            items(availableClasses, key = { it }) { cls ->
                                FilterChip(
                                    selected = selectedClass == cls,
                                    onClick = {
                                        selectedClass = if (selectedClass == cls) null else cls
                                        selectedSection = null
                                    },
                                    label = { Text(StudentDirectoryFilterHelper.formatGradeLabel(cls)) }
                                )
                            }
                        }
                    }

                    // Section + Gender + Community filter row (for Register view)
                    if (viewMode == MinorityReportViewMode.STUDENT_REGISTER) {
                        if (availableSections.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedSection == null,
                                        onClick = { selectedSection = null },
                                        label = { Text("सभी सेक्शन") }
                                    )
                                }
                                items(availableSections, key = { it }) { sec ->
                                    FilterChip(
                                        selected = selectedSection == sec,
                                        onClick = { selectedSection = if (selectedSection == sec) null else sec },
                                        label = { Text("सेक्शन $sec") }
                                    )
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedGender == null,
                                    onClick = { selectedGender = null },
                                    label = { Text("सभी लिंग") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = selectedGender == StudentGender.MALE,
                                    onClick = { selectedGender = if (selectedGender == StudentGender.MALE) null else StudentGender.MALE },
                                    label = { Text("बालक (Boys)") }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = selectedGender == StudentGender.FEMALE,
                                    onClick = { selectedGender = if (selectedGender == StudentGender.FEMALE) null else StudentGender.FEMALE },
                                    label = { Text("बालिका (Girls)") }
                                )
                            }
                            items(MinorityCommunity.SELECTABLE_COMMUNITIES, key = { it.name }) { comm ->
                                FilterChip(
                                    selected = selectedCommunity == comm,
                                    onClick = { selectedCommunity = if (selectedCommunity == comm) null else comm },
                                    label = { Text(comm.bilingualLabel) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("नाम, समग्र आईडी, पिता का नाम या मोबाइल खोजें...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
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
                                .testTag("minority_register_search_input")
                        )
                    }
                }
            }

            if (viewMode == MinorityReportViewMode.SUMMARY_MATRIX) {
                item(key = "matrix_table_card") {
                    MinoritySummaryMatrixCard(
                        report = report
                    )
                }
            } else {
                item(key = "register_count_header") {
                    Text(
                        text = "अल्पसंख्यक छात्र पंजिका: ${report.registerEntries.size} विद्यार्थी",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (report.registerEntries.isEmpty()) {
                    item(key = "empty_register") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "वर्तमान फ़िल्टर में कोई अल्पसंख्यक विद्यार्थी नहीं मिला।",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (onOpenAutoIdentify != null) {
                                    FilledTonalButton(onClick = onOpenAutoIdentify) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("मुस्लिम छात्र पहचान टूल चलाएं")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(report.registerEntries, key = { it.student.id }) { entry ->
                        MinorityRegisterStudentCard(entry = entry)
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(24.dp))
            }
            }
        }
    }
}

@Composable
private fun MinorityKpiTile(
    title: String,
    primary: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = primary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MinoritySummaryMatrixCard(
    report: com.example.util.MinorityReportData
) {
    val hScroll = rememberScrollState()
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("minority_summary_matrix_table")
    ) {
        Column(modifier = Modifier.horizontalScroll(hScroll)) {
            // Table Header
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MatrixCell("कक्षा / विंग", 148.dp, MaterialTheme.colorScheme.onPrimary, bold = true, alignStart = true)
                MatrixCell("नामांकित", 64.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
                MatrixCell("मुस्लिम B", 62.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
                MatrixCell("मुस्लिम G", 62.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
                MatrixCell("मुस्लिम T", 62.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
                MatrixCell("अन्य B", 56.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
                MatrixCell("अन्य G", 56.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
                MatrixCell("अन्य T", 56.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
                MatrixCell("कुल अल्प. B", 68.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
                MatrixCell("कुल अल्प. G", 68.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
                MatrixCell("महायोग", 64.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
                MatrixCell("अल्प. %", 64.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
            }

            val rows = buildList {
                report.wingSections.forEach { sec ->
                    addAll(sec.classRows)
                    add(sec.subtotal)
                }
                add(report.grandTotalRow)
            }

            rows.forEachIndexed { idx, row ->
                val bgColor = when {
                    row.isGrandTotalRow -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                    row.isSubtotalRow -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    idx % 2 == 1 -> MaterialTheme.colorScheme.surfaceContainerLow
                    else -> MaterialTheme.colorScheme.surface
                }
                val textColor = when {
                    row.isGrandTotalRow -> MaterialTheme.colorScheme.onTertiaryContainer
                    row.isSubtotalRow -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
                val isBold = row.isSubtotalRow || row.isGrandTotalRow
                Row(
                    modifier = Modifier
                        .background(bgColor)
                        .padding(vertical = 8.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MatrixCell(row.label, 148.dp, textColor, bold = isBold, alignStart = true)
                    MatrixCell("${row.totalEnrolled}", 64.dp, textColor, bold = isBold)
                    MatrixCell("${row.muslimBoys}", 62.dp, textColor, bold = isBold)
                    MatrixCell("${row.muslimGirls}", 62.dp, textColor, bold = isBold)
                    MatrixCell("${row.muslimTotal}", 62.dp, textColor, bold = true)
                    MatrixCell("${row.otherMinorityBoys}", 56.dp, textColor, bold = isBold)
                    MatrixCell("${row.otherMinorityGirls}", 56.dp, textColor, bold = isBold)
                    MatrixCell("${row.otherMinorityTotal}", 56.dp, textColor, bold = isBold)
                    MatrixCell("${row.grandMinorityBoys}", 68.dp, textColor, bold = isBold)
                    MatrixCell("${row.grandMinorityGirls}", 68.dp, textColor, bold = isBold)
                    MatrixCell("${row.grandMinorityTotal}", 64.dp, MaterialTheme.colorScheme.primary, bold = true)
                    MatrixCell(String.format(Locale.US, "%.1f%%", row.minorityPercent), 64.dp, textColor, bold = isBold)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
private fun MatrixCell(
    text: String,
    width: Dp,
    color: Color,
    bold: Boolean = false,
    alignStart: Boolean = false
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color,
        textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun MinorityRegisterStudentCard(entry: MinorityRegisterEntry) {
    val s = entry.student
    val genderLabel = when (StudentGender.safeValueOf(s.gender)) {
        StudentGender.MALE -> "बालक"
        StudentGender.FEMALE -> "बालिका"
        StudentGender.OTHER -> "अन्य"
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("minority_register_card_${s.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${entry.serialNo}. ${s.name}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = s.effectiveMinorityCommunity.bilingualLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "कक्षा ${s.className}-${s.section} • स्कॉलर क्र.: ${s.scholarNo.ifBlank { "—" }} • समग्र: ${s.samagraId.ifBlank { "—" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "पिता: ${s.fatherName.ifBlank { "—" }} • माता: ${s.motherName.ifBlank { "—" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$genderLabel • सामाजिक वर्ग: ${s.category.ifBlank { "—" }} • मो.: ${s.mobileNumber.ifBlank { "—" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "उप.: ${entry.attendancePercent?.let { String.format(Locale.US, "%.0f%%", it) } ?: "—"}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
