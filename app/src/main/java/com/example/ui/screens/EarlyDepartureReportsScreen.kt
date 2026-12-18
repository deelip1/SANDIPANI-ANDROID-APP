package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EarlyDepartureReason
import com.example.data.model.EarlyDepartureReportType
import com.example.data.model.EarlyDepartureStatus
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentEarlyDepartureRecord
import com.example.ui.components.ZoomableContainer
import com.example.util.DailyAttendanceRegisterEngine
import com.example.util.DailyAttendanceRegisterExporter
import com.example.util.EarlyDepartureEngine
import com.example.util.EarlyDepartureReportExporter
import com.example.util.ExportManager
import com.example.util.ExportedArtifact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EarlyDepartureReportsScreen(
    records: List<StudentEarlyDepartureRecord>,
    students: List<Student>,
    settings: SchoolSettings,
    currentUserRole: StaffRole,
    canMarkReturn: Boolean,
    canDownloadOrPrint: Boolean,
    onRecordReturn: (
        record: StudentEarlyDepartureRecord,
        returnDateIso: String,
        returnTimeMillis: Long,
        returnTimeLabel: String,
        returnedByPersonName: String,
        returnedByRelation: String,
        returnRemarks: String
    ) -> Unit,
    onReviewApproval: (record: StudentEarlyDepartureRecord, approve: Boolean, remarks: String) -> Unit,
    onAdminCorrection: (
        record: StudentEarlyDepartureRecord,
        newDepartureTimeLabel: String,
        newReason: EarlyDepartureReason,
        newReasonDetail: String,
        newCollectorName: String,
        newCollectorMobile: String,
        newRemarks: String,
        correctionReason: String
    ) -> Unit,
    onSaveArtifactPdf: (ExportedArtifact) -> Unit,
    onSaveArtifactExcel: (ExportedArtifact) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val isExecutiveAdmin = currentUserRole == StaffRole.SUPER_ADMIN ||
        currentUserRole == StaffRole.ADMIN ||
        currentUserRole == StaffRole.PRINCIPAL

    val todayIso = remember { DailyAttendanceRegisterEngine.todayIsoIst() }
    val parts = remember(todayIso) { todayIso.split("-") }

    var reportType by remember { mutableStateOf(EarlyDepartureReportType.DAILY_REGISTER) }
    var selectedDateIso by remember { mutableStateOf(todayIso) }
    var selectedYear by remember { mutableIntStateOf(parts.getOrNull(0)?.toIntOrNull() ?: 2026) }
    var selectedMonth by remember { mutableIntStateOf(parts.getOrNull(1)?.toIntOrNull() ?: 4) }
    var selectedWing by remember { mutableStateOf<SchoolWing?>(null) }
    var selectedClass by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var isExporting by remember { mutableStateOf(false) }

    var returnTarget by remember { mutableStateOf<StudentEarlyDepartureRecord?>(null) }
    var editTarget by remember { mutableStateOf<StudentEarlyDepartureRecord?>(null) }

    val monthPrefix = String.format(Locale.US, "%04d-%02d", selectedYear, selectedMonth)

    val filteredRecords = remember(
        records, reportType, selectedDateIso, monthPrefix,
        selectedWing, selectedClass, selectedSection, searchQuery
    ) {
        EarlyDepartureEngine.filterForReport(
            records = records,
            reportType = reportType,
            dateIso = if (reportType == EarlyDepartureReportType.DAILY_REGISTER ||
                reportType == EarlyDepartureReportType.LEFT_NOT_RETURNED ||
                reportType == EarlyDepartureReportType.RETURNED_AFTER_LEAVING
            ) selectedDateIso else "",
            monthPrefix = monthPrefix,
            selectedWing = selectedWing,
            selectedClass = selectedClass,
            selectedSection = selectedSection,
            studentQuery = searchQuery
        )
    }

    val pendingApprovals = remember(records) {
        records.filter { it.isPendingApproval }
    }

    val scopeSubtitle = buildString {
        append(selectedWing?.englishLabel ?: "All Wings")
        if (selectedClass.isNotBlank()) {
            append(" • Class $selectedClass")
            if (selectedSection.isNotBlank()) append("-$selectedSection")
        }
        if (reportType == EarlyDepartureReportType.DAILY_REGISTER ||
            reportType == EarlyDepartureReportType.LEFT_NOT_RETURNED ||
            reportType == EarlyDepartureReportType.RETURNED_AFTER_LEAVING
        ) {
            append(" • ${DailyAttendanceRegisterEngine.formatDateDdMmYyyy(selectedDateIso)}")
        } else if (reportType != EarlyDepartureReportType.STUDENT_HISTORY) {
            append(" • ${DailyAttendanceRegisterEngine.monthDisplayLabel(selectedMonth, selectedYear)}")
        }
    }

    returnTarget?.let { rec ->
        StudentReturnDialog(
            record = rec,
            canEditTime = isExecutiveAdmin,
            onDismiss = { returnTarget = null },
            onConfirmReturn = { retDate, retMillis, retLabel, retPerson, retRel, retRemarks ->
                returnTarget = null
                onRecordReturn(rec, retDate, retMillis, retLabel, retPerson, retRel, retRemarks)
            }
        )
    }

    editTarget?.let { rec ->
        AdminEarlyDepartureCorrectionDialog(
            record = rec,
            onDismiss = { editTarget = null },
            onSaveCorrection = { t, r, rd, cn, cm, rem, cr ->
                editTarget = null
                onAdminCorrection(rec, t, r, rd, cn, cm, rem, cr)
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Early Departure & Return Reports",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "अभिभावक के साथ प्रस्थान एवं वापसी रजिस्टर",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("early_departure_reports_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        ZoomableContainer(
            testTagPrefix = "early_departure_zoom",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            // Principal Approval Queue for Unverified / Exceptional Handovers
            if (isExecutiveAdmin && pendingApprovals.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                        border = BorderStroke(1.dp, Color(0xFFD97706))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "⚠ Pending Principal Handover Approvals (${pendingApprovals.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E)
                            )
                            pendingApprovals.forEach { pending ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "${pending.studentName} (Class ${pending.className}-${pending.section}) • ${DailyAttendanceRegisterEngine.formatDateDdMmYyyy(pending.dateIso)}",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = "Collector: ${pending.collectorName} (${pending.relationEnum.englishLabel}) • ${pending.collectorMobile}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = pending.verificationNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFB45309)
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onReviewApproval(pending, true, "Verified & approved by Principal") },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                                                modifier = Modifier.testTag("approve_handover_${pending.id}")
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Approve Handover")
                                            }
                                            OutlinedButton(
                                                onClick = { onReviewApproval(pending, false, "Unverified collector rejected by Principal") },
                                                modifier = Modifier.testTag("reject_handover_${pending.id}")
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Reject")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7 Report Types & Filters
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Select Report Type (7 Official Reports)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            EarlyDepartureReportType.entries.forEach { type ->
                                FilterChip(
                                    selected = reportType == type,
                                    onClick = { reportType = type },
                                    label = { Text(type.englishLabel, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("early_rep_type_${type.name}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val p = selectedDateIso.split("-")
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            selectedDateIso = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)
                                            selectedYear = y
                                            selectedMonth = m + 1
                                        },
                                        p.getOrNull(0)?.toIntOrNull() ?: selectedYear,
                                        (p.getOrNull(1)?.toIntOrNull() ?: selectedMonth) - 1,
                                        p.getOrNull(2)?.toIntOrNull() ?: 1
                                    ).show()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(DailyAttendanceRegisterEngine.formatDateDdMmYyyy(selectedDateIso))
                            }
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = { Text("Search Student / Adm No") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                        }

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
                            SchoolWing.entries.forEach { w ->
                                FilterChip(
                                    selected = selectedWing == w,
                                    onClick = { selectedWing = w; selectedClass = ""; selectedSection = "" },
                                    label = { Text(w.englishLabel) }
                                )
                            }
                        }

                        val classes = remember(students, records, selectedWing) {
                            (students.map { it.className.trim() } + records.map { it.className.trim() })
                                .filter { it.isNotBlank() }
                                .filter { selectedWing == null || SchoolWing.wingForClass(it) == selectedWing }
                                .distinct()
                                .sorted()
                        }
                        if (classes.isNotEmpty()) {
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
                                classes.forEach { cls ->
                                    FilterChip(
                                        selected = selectedClass.equals(cls, ignoreCase = true),
                                        onClick = { selectedClass = cls; selectedSection = "" },
                                        label = { Text("Class $cls") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Export Actions (PDF / Print / Excel / Share)
            if (canDownloadOrPrint) {
                item {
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
                                        EarlyDepartureReportExporter.exportPdf(context, reportType, filteredRecords, settings, scopeSubtitle)
                                    }
                                    isExporting = false
                                    res.onSuccess {
                                        onSaveArtifactPdf(it)
                                        snackbarHostState.showSnackbar("PDF ready: ${it.displayName}")
                                    }.onFailure { snackbarHostState.showSnackbar("PDF error: ${it.message}") }
                                }
                            },
                            modifier = Modifier.testTag("early_rep_download_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download PDF")
                        }
                        FilledTonalButton(
                            enabled = !isExporting,
                            onClick = {
                                isExporting = true
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        EarlyDepartureReportExporter.exportPdf(context, reportType, filteredRecords, settings, scopeSubtitle)
                                    }
                                    isExporting = false
                                    res.onSuccess {
                                        DailyAttendanceRegisterExporter.printPdfFile(context, it.file, "Early Departure Report")
                                    }.onFailure { snackbarHostState.showSnackbar("Print error: ${it.message}") }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Print")
                        }
                        FilledTonalButton(
                            enabled = !isExporting,
                            onClick = {
                                isExporting = true
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        EarlyDepartureReportExporter.exportExcel(context, reportType, filteredRecords, settings, scopeSubtitle)
                                    }
                                    isExporting = false
                                    res.onSuccess {
                                        onSaveArtifactExcel(it)
                                        snackbarHostState.showSnackbar("Excel ready: ${it.displayName}")
                                    }.onFailure { snackbarHostState.showSnackbar("Excel error: ${it.message}") }
                                }
                            },
                            modifier = Modifier.testTag("early_rep_export_excel_btn")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export Excel")
                        }
                        OutlinedButton(
                            enabled = !isExporting,
                            onClick = {
                                isExporting = true
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        EarlyDepartureReportExporter.exportPdf(context, reportType, filteredRecords, settings, scopeSubtitle)
                                    }
                                    isExporting = false
                                    res.onSuccess { ExportManager.shareExportedFile(context, it) }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }

            // Preview Before Download Header
            item {
                Text(
                    text = "Preview (${filteredRecords.size} records) — ${reportType.englishLabel}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (filteredRecords.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Text(
                            text = "No early departure records match the selected filters.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(filteredRecords, key = { it.id }) { rec ->
                    EarlyDepartureRecordCard(
                        record = rec,
                        canMarkReturn = canMarkReturn && rec.isActiveOutOfSchool,
                        canAdminCorrect = isExecutiveAdmin,
                        onMarkReturn = { returnTarget = rec },
                        onAdminCorrect = { editTarget = rec }
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun EarlyDepartureRecordCard(
    record: StudentEarlyDepartureRecord,
    canMarkReturn: Boolean,
    canAdminCorrect: Boolean,
    onMarkReturn: () -> Unit,
    onAdminCorrect: () -> Unit
) {
    val (badgeBg, badgeFg) = when (record.statusEnum) {
        EarlyDepartureStatus.LEFT_SCHOOL -> Color(0xFFFFEDD5) to Color(0xFF9A3412)
        EarlyDepartureStatus.RETURNED_TO_SCHOOL -> Color(0xFFDCFCE7) to Color(0xFF166534)
        EarlyDepartureStatus.PENDING_APPROVAL -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        EarlyDepartureStatus.REJECTED -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${record.studentName} ${if (record.admissionNo.isNotBlank()) "(${record.admissionNo})" else ""}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Class ${record.className}-${record.section}  •  ${DailyAttendanceRegisterEngine.formatDateDdMmYyyy(record.dateIso)}  •  Attendance: ${record.originalAttendanceStatus}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canAdminCorrect) {
                    IconButton(onClick = onAdminCorrect) {
                        Icon(Icons.Default.Edit, contentDescription = "Audited Correction", modifier = Modifier.size(18.dp))
                    }
                }
            }

            Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
                Text(
                    text = record.timelineDisplay(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }

            Text(
                text = "Reason: ${record.displayReason}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Parent/Guardian: ${record.parentGuardianName.ifBlank { "—" }}  •  Collected by: ${record.collectorName} (${record.relationEnum.englishLabel}) • ${record.collectorMobile}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Verification: ${record.verificationEnum.englishLabel}${if (record.approvedByName.isNotBlank()) " by ${record.approvedByName}" else ""}  •  Recorded by: ${record.recordedByName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (record.isReturnedToday) {
                Text(
                    text = "Returned at ${record.returnTimeLabel} brought by ${record.returnedByPersonName} (${record.returnedByRelation.ifBlank { "Guardian" }}) • Recorded by ${record.returnRecordedByName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF15803D),
                    fontWeight = FontWeight.Medium
                )
            }
            if (record.lastModificationReason.isNotBlank()) {
                Text(
                    text = "Audited Edit by ${record.lastModifiedByName}: ${record.lastModificationReason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            if (canMarkReturn) {
                FilledTonalButton(
                    onClick = onMarkReturn,
                    modifier = Modifier.testTag("report_mark_returned_${record.id}")
                ) {
                    Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mark Student Returned to School")
                }
            }
        }
    }
}
