package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.DailyAttendanceRegisterRow
import com.example.data.model.DailyRegisterFilter
import com.example.data.model.DailyRegisterViewMode
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.StudentEarlyDepartureRecord
import com.example.ui.components.ZoomableContainer
import com.example.util.DailyAttendanceRegisterEngine
import com.example.util.DailyAttendanceRegisterExporter
import com.example.util.ExportManager
import com.example.util.ExportedArtifact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

private val REGISTER_MONTHS = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DailyAttendanceRegisterScreen(
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    earlyDepartures: List<StudentEarlyDepartureRecord>,
    settings: SchoolSettings,
    canDownloadOrPrint: Boolean,
    onSaveArtifactPdf: (ExportedArtifact) -> Unit,
    onSaveArtifactExcel: (ExportedArtifact) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val todayIso = remember { DailyAttendanceRegisterEngine.todayIsoIst() }
    val initParts = remember(todayIso) { todayIso.split("-") }

    var viewMode by remember { mutableStateOf(DailyRegisterViewMode.ONE_DAY_REGISTER) }
    var academicYear by remember { mutableStateOf(settings.academicSession.ifBlank { "2026-27" }) }
    var selectedYear by remember { mutableIntStateOf(initParts.getOrNull(0)?.toIntOrNull() ?: 2026) }
    var selectedMonth by remember { mutableIntStateOf(initParts.getOrNull(1)?.toIntOrNull() ?: 4) }
    var singleDateIso by remember { mutableStateOf(todayIso) }
    var selectedWing by remember { mutableStateOf<SchoolWing?>(null) }
    var selectedClass by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf("") }
    var teacherFilter by remember { mutableStateOf("") }
    var excludeApprovedLeave by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }

    val availableClasses = remember(students, selectedWing) {
        students
            .filter { selectedWing == null || SchoolWing.wingForClass(it.className) == selectedWing }
            .map { it.className.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedBy { cls ->
                com.example.data.model.SCHOOL_CLASSES.indexOfFirst { it.equals(cls, ignoreCase = true) }
                    .let { if (it < 0) 999 else it }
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

    val filter = remember(
        viewMode, academicYear, selectedMonth, selectedYear, singleDateIso,
        selectedWing, selectedClass, selectedSection, teacherFilter, excludeApprovedLeave
    ) {
        DailyRegisterFilter(
            viewMode = viewMode,
            academicYear = academicYear,
            monthNumber = selectedMonth,
            year = selectedYear,
            singleDateIso = singleDateIso,
            selectedWing = selectedWing,
            selectedClass = selectedClass,
            selectedSection = selectedSection,
            selectedTeacherName = teacherFilter,
            excludeApprovedLeaveFromDenominator = excludeApprovedLeave
        )
    }

    val report = remember(students, attendanceRecords, earlyDepartures, settings, filter) {
        DailyAttendanceRegisterEngine.generateReport(
            students = students,
            attendanceRecords = attendanceRecords,
            earlyDepartures = earlyDepartures,
            settings = settings,
            filter = filter
        )
    }

    fun pickDate() {
        val parts = singleDateIso.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: selectedYear
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: selectedMonth) - 1
        val d = parts.getOrNull(2)?.toIntOrNull() ?: 1
        DatePickerDialog(context, { _, year, month, day ->
            singleDateIso = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)
            selectedYear = year
            selectedMonth = month + 1
        }, y, m, d).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Daily Student Attendance Register",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "दैनिक छात्र उपस्थिति रजिस्टर (17-Column Official Format)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("daily_register_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        ZoomableContainer(
            testTagPrefix = "daily_register_zoom",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // 1. Report View Mode & Filter Controls
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "1. Report View Mode (रिपोर्ट प्रारूप चुनें)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DailyRegisterViewMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = viewMode == mode,
                                    onClick = { viewMode = mode },
                                    label = { Text(mode.englishLabel, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("register_mode_${mode.name}")
                                )
                            }
                        }

                        HorizontalDivider()

                        // Date / Month / Academic Year Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (viewMode == DailyRegisterViewMode.ONE_DAY_REGISTER) {
                                OutlinedButton(
                                    onClick = { pickDate() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("register_pick_date_button")
                                ) {
                                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Date: ${DailyAttendanceRegisterEngine.formatDateDdMmYyyy(singleDateIso)}")
                                }
                            } else {
                                OutlinedTextField(
                                    value = academicYear,
                                    onValueChange = { academicYear = it },
                                    label = { Text("Academic Year") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (viewMode != DailyRegisterViewMode.ONE_DAY_REGISTER && viewMode != DailyRegisterViewMode.ACADEMIC_YEAR_SUMMARY) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(onClick = { selectedYear -= 1 }) { Text("-") }
                                    Text(
                                        text = "$selectedYear",
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedButton(onClick = { selectedYear += 1 }) { Text("+") }
                                }
                            }
                        }

                        if (viewMode != DailyRegisterViewMode.ONE_DAY_REGISTER && viewMode != DailyRegisterViewMode.ACADEMIC_YEAR_SUMMARY) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                REGISTER_MONTHS.forEachIndexed { idx, label ->
                                    val mNum = idx + 1
                                    FilterChip(
                                        selected = selectedMonth == mNum,
                                        onClick = { selectedMonth = mNum },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        // Wing Filter
                        Text("Wing (विंग फ़िल्टर)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedWing == null,
                                onClick = { selectedWing = null; selectedClass = ""; selectedSection = "" },
                                label = { Text("All Wings") }
                            )
                            SchoolWing.entries.forEach { wing ->
                                FilterChip(
                                    selected = selectedWing == wing,
                                    onClick = { selectedWing = wing; selectedClass = ""; selectedSection = "" },
                                    label = { Text(wing.englishLabel) }
                                )
                            }
                        }

                        // Class & Section Filters
                        Text("Class & Section (कक्षा एवं वर्ग)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedClass.isBlank(),
                                onClick = { selectedClass = ""; selectedSection = "" },
                                label = { Text("All Classes") }
                            )
                            availableClasses.forEach { cls ->
                                FilterChip(
                                    selected = selectedClass.equals(cls, ignoreCase = true),
                                    onClick = { selectedClass = cls; selectedSection = "" },
                                    label = { Text("Class $cls") }
                                )
                            }
                        }
                        if (availableSections.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedSection.isBlank(),
                                    onClick = { selectedSection = "" },
                                    label = { Text("All Sections") }
                                )
                                availableSections.forEach { sec ->
                                    FilterChip(
                                        selected = selectedSection.equals(sec, ignoreCase = true),
                                        onClick = { selectedSection = sec },
                                        label = { Text("Sec $sec") }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = teacherFilter,
                            onValueChange = { teacherFilter = it },
                            label = { Text("Filter by Class Teacher Name (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Exclude Approved Leave from % Denominator",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = report.percentageFormulaNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = excludeApprovedLeave,
                                onCheckedChange = { excludeApprovedLeave = it }
                            )
                        }
                    }
                }
            }

            // 2. Action Bar (PDF / Print / Excel / Share)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Preview Ready (${report.rows.size} rows) — Download, Print, or Export Excel",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (canDownloadOrPrint) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    enabled = !isExporting,
                                    onClick = {
                                        isExporting = true
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                DailyAttendanceRegisterExporter.exportPdf(context, report)
                                            }
                                            isExporting = false
                                            res.onSuccess { artifact ->
                                                onSaveArtifactPdf(artifact)
                                                snackbarHostState.showSnackbar("A4 Landscape PDF ready: ${artifact.displayName}")
                                            }.onFailure {
                                                snackbarHostState.showSnackbar("PDF error: ${it.message}")
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("daily_register_download_pdf_btn")
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Download PDF (A4)")
                                }

                                FilledTonalButton(
                                    enabled = !isExporting,
                                    onClick = {
                                        isExporting = true
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                DailyAttendanceRegisterExporter.exportPdf(context, report)
                                            }
                                            isExporting = false
                                            res.onSuccess { artifact ->
                                                DailyAttendanceRegisterExporter.printPdfFile(
                                                    context,
                                                    artifact.file,
                                                    "Daily Student Attendance Register"
                                                )
                                            }.onFailure {
                                                snackbarHostState.showSnackbar("Print error: ${it.message}")
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("daily_register_print_btn")
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Print Report")
                                }

                                FilledTonalButton(
                                    enabled = !isExporting,
                                    onClick = {
                                        isExporting = true
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                DailyAttendanceRegisterExporter.exportExcel(context, report)
                                            }
                                            isExporting = false
                                            res.onSuccess { artifact ->
                                                onSaveArtifactExcel(artifact)
                                                snackbarHostState.showSnackbar("Excel (.xlsx) ready: ${artifact.displayName}")
                                            }.onFailure {
                                                snackbarHostState.showSnackbar("Excel error: ${it.message}")
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("daily_register_export_excel_btn")
                                ) {
                                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export Excel (.xlsx)")
                                }

                                OutlinedButton(
                                    enabled = !isExporting,
                                    onClick = {
                                        isExporting = true
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                DailyAttendanceRegisterExporter.exportPdf(context, report)
                                            }
                                            isExporting = false
                                            res.onSuccess { artifact ->
                                                ExportManager.shareExportedFile(context, artifact)
                                            }.onFailure {
                                                snackbarHostState.showSnackbar("Share error: ${it.message}")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share PDF")
                                }
                            }
                        } else {
                            Text(
                                text = "Read-only preview access (downloads restricted for your role).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 3. Official Digital Register Preview Header + 17-Column Scrollable Table
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = report.schoolNameHi,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${report.schoolNameEn} • Daily Student Attendance Register",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Session: ${report.academicYear}  •  Period: ${report.monthYearLabel}  •  Scope: ${report.scopeLabel}  •  Wing: ${report.wingLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Generated: ${report.generatedOnDisplay}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (report.grandTotal.categoryReconciled) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(15.dp))
                                Text(
                                    text = "Category Totals Reconciled (SC + ST + OBC + Other = ${report.grandTotal.totalByCategory} = Total On Roll)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF15803D),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        // Horizontally scrollable 17-column printed register preview
                        val hScroll = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(hScroll)
                                .border(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            RegisterTableHeaderRow()
                            if (report.rows.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp)
                                ) {
                                    Text(
                                        text = "No saved attendance records found for the selected period/filters.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                report.rows.forEachIndexed { idx, row ->
                                    RegisterTableDataRow(
                                        row = row,
                                        isTotal = false,
                                        altBg = idx % 2 == 1
                                    )
                                }
                            }
                            RegisterTableDataRow(
                                row = report.grandTotal,
                                isTotal = true,
                                altBg = false
                            )
                        }

                        Text(
                            text = "Formula: ${report.percentageFormulaNote}",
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

private val PREVIEW_COLS: List<Pair<String, Dp>> = listOf(
    "Date\nदिनांक" to 82.dp,
    "Class & Sec\nकक्षा/वर्ग" to 112.dp,
    "On Roll\nकुल दर्ज" to 64.dp,
    "Adm.\nप्रवेश" to 56.dp,
    "Struck Off\nनाम कटे" to 68.dp,
    "Present\nउपस्थित" to 64.dp,
    "Absent\nअनुप." to 60.dp,
    "Leave\nअवकाश" to 58.dp,
    "Sick\nबीमार" to 56.dp,
    "Total Att.\nकुल योग" to 68.dp,
    "SC\nअ.जा." to 54.dp,
    "ST\nअ.ज.जा." to 56.dp,
    "OBC\nअ.पि.व." to 58.dp,
    "Other\nअन्य" to 58.dp,
    "Cat. Total\nवर्ग योग" to 68.dp,
    "% Present\n% उप." to 74.dp,
    "Teacher's Signature\nशिक्षक हस्ताक्षर" to 132.dp
)

@Composable
private fun RegisterTableHeaderRow() {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primaryContainer)
            .border(0.5.dp, MaterialTheme.colorScheme.outline)
    ) {
        PREVIEW_COLS.forEach { (label, width) ->
            Box(
                modifier = Modifier
                    .width(width)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun RegisterTableDataRow(
    row: DailyAttendanceRegisterRow,
    isTotal: Boolean,
    altBg: Boolean
) {
    val bg = when {
        isTotal -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        altBg -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surface
    }
    val values = listOf(
        row.dateDisplay,
        row.classAndSection,
        row.totalOnRoll.toString(),
        row.admissionCount.toString(),
        row.struckOffCount.toString(),
        row.presentCount.toString(),
        row.absentCount.toString(),
        row.leaveCount.toString(),
        row.sickCount.toString(),
        row.totalAttendanceMarked.toString(),
        row.scStudents.toString(),
        row.stStudents.toString(),
        row.obcStudents.toString(),
        row.otherCategoryStudents.toString(),
        row.totalByCategory.toString(),
        String.format(Locale.US, "%.1f%%", row.percentagePresent),
        row.teacherSignatureLabel
    )
    Row(modifier = Modifier.background(bg)) {
        values.forEachIndexed { idx, value ->
            val width = PREVIEW_COLS[idx].second
            Box(
                modifier = Modifier
                    .width(width)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = if (idx == 1 || idx == 16) Alignment.CenterStart else Alignment.Center
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isTotal || idx == 5 || idx == 15) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (idx == 1 || idx == 16) TextAlign.Start else TextAlign.Center
                )
            }
        }
    }
}
