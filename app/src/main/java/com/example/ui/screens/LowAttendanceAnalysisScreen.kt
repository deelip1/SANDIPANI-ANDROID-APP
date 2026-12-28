package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceBand
import com.example.data.model.AttendanceNoticeStatus
import com.example.data.model.AttendancePolicyConfig
import com.example.data.model.AttendanceRecord
import com.example.data.model.LowAttendanceDashboardSummary
import com.example.data.model.LowAttendanceFilterState
import com.example.data.model.NoticeLanguage
import com.example.data.model.PercentageFilterMode
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.model.StudentAttendanceAnalysisRow
import com.example.data.model.StudentAttendanceNotice
import com.example.data.model.StudentDayAttendanceState
import com.example.data.model.StudentGender
import com.example.ui.components.ZoomableContainer
import com.example.util.LowAttendanceAnalyticsEngine
import com.example.util.LowAttendanceExportHelper
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Dedicated Module: Low Attendance Analysis & Student Monitoring.
 * Identifies students below 70% (configurable by Super Admin), shows 9 KPI cards,
 * Class-wise & Distribution charts, 9 filters, student attendance history, individual & bulk
 * notice generation, and Excel/PDF exports.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LowAttendanceAnalysisScreen(
    schoolName: String,
    settings: SchoolSettings,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    notices: List<StudentAttendanceNotice>,
    canManageNotices: Boolean,
    isSuperAdmin: Boolean,
    isBusy: Boolean,
    statusMessage: String?,
    onBack: () -> Unit,
    onOpenNoticeManagement: (studentIdFilter: String?) -> Unit,
    onGenerateSingleNotice: (
        row: StudentAttendanceAnalysisRow,
        language: NoticeLanguage,
        periodStart: String,
        periodEnd: String,
        forceAuthorized: Boolean
    ) -> Unit,
    onBulkGenerateNotices: (
        rows: List<StudentAttendanceAnalysisRow>,
        language: NoticeLanguage,
        periodStart: String,
        periodEnd: String
    ) -> Unit,
    onSavePolicy: (AttendancePolicyConfig) -> Unit,
    onShowToast: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val policy = remember(settings) { AttendancePolicyConfig.fromSettings(settings) }

    var filter by remember(settings.academicSession) {
        mutableStateOf(LowAttendanceFilterState(academicSession = settings.academicSession))
    }
    var showAdvancedFilters by remember { mutableStateOf(false) }
    var showPolicyDialog by remember { mutableStateOf(false) }
    var inspectingRow by remember { mutableStateOf<StudentAttendanceAnalysisRow?>(null) }
    var bulkSelectionMode by remember { mutableStateOf(false) }
    val selectedStudentIds = remember { mutableStateListOf<String>() }

    // Offload analytics computation for large student rosters (2,399+ students) onto Dispatchers.Default
    var allRows by remember { mutableStateOf<List<StudentAttendanceAnalysisRow>>(emptyList()) }
    var isComputing by remember { mutableStateOf(true) }

    LaunchedEffect(students, attendanceRecords, notices, policy, filter.startDateIso, filter.endDateIso) {
        isComputing = true
        allRows = withContext(Dispatchers.Default) {
            LowAttendanceAnalyticsEngine.buildAnalysisRows(
                students = students,
                attendanceRecords = attendanceRecords,
                notices = notices,
                policy = policy,
                startDateIso = filter.startDateIso.trim(),
                endDateIso = filter.endDateIso.trim()
            )
        }
        isComputing = false
    }

    val summary = remember(allRows, notices) {
        LowAttendanceAnalyticsEngine.buildDashboardSummary(allRows, notices)
    }

    val filteredRows = remember(allRows, filter) {
        LowAttendanceAnalyticsEngine.applyFilters(allRows, filter)
    }

    val availableClasses = remember(students) {
        students.map { it.className.trim() }.filter { it.isNotBlank() }.distinct()
            .sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it }))
    }
    val availableSections = remember(students, filter.selectedClass) {
        students.filter {
            filter.selectedClass.isBlank() || it.className.equals(filter.selectedClass, ignoreCase = true)
        }.map { it.section.trim().uppercase() }.filter { it.isNotBlank() }.distinct().sorted()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "न्यून उपस्थिति विश्लेषण (Low Attendance)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "सत्र ${filter.academicSession} • न्यूनतम सीमा ${policy.lowThresholdPercent.toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("low_att_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onOpenNoticeManagement(null) },
                        modifier = Modifier.testTag("low_att_open_notices_btn")
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = "सूचना प्रबंधन (Notices)")
                    }
                    if (canManageNotices) {
                        IconButton(
                            onClick = { showPolicyDialog = true },
                            modifier = Modifier.testTag("low_att_policy_settings_btn")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "उपस्थिति नीति सेटिंग्स")
                        }
                    }
                }
            )
        }
    ) { padding ->
        ZoomableContainer(
            testTagPrefix = "low_attendance_zoom",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .testTag("low_attendance_analysis_screen"),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 72.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            if (isComputing || isBusy) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // 1. All 9 Dashboard KPI Cards
            item {
                LowAttendanceKpiGrid(
                    summary = summary,
                    onFilterBand = { mode -> filter = filter.copy(percentageMode = mode) },
                    onOpenNotices = { onOpenNoticeManagement(null) }
                )
            }

            // 2. Attendance Distribution & Class-wise Bar Charts
            item {
                AttendanceDistributionAndClassChartCard(summary = summary)
            }

            // 3. Export & Bulk Action Strip
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    LowAttendanceExportHelper.generateLowAttendanceExcel(
                                        context = context,
                                        schoolName = schoolName,
                                        academicSession = filter.academicSession,
                                        rows = filteredRows
                                    ).onSuccess { art ->
                                        LowAttendanceExportHelper.shareArtifact(context, art, "Low Attendance Report Excel")
                                        onShowToast("Excel रिपोर्ट तैयार: ${art.displayName}")
                                    }.onFailure {
                                        onShowToast(it.localizedMessage ?: "Excel एक्सपोर्ट विफल।")
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("low_att_export_excel_btn"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Excel (.xlsx)", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    LowAttendanceExportHelper.generateLowAttendanceReportPdf(
                                        context = context,
                                        schoolName = schoolName,
                                        academicSession = filter.academicSession,
                                        rows = filteredRows,
                                        summary = summary
                                    ).onSuccess { art ->
                                        LowAttendanceExportHelper.shareArtifact(context, art, "Low Attendance Report PDF")
                                        onShowToast("PDF रिपोर्ट तैयार: ${art.displayName}")
                                    }.onFailure {
                                        onShowToast(it.localizedMessage ?: "PDF एक्सपोर्ट विफल।")
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("low_att_export_pdf_btn"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PDF रिपोर्ट", maxLines = 1)
                            }
                        }

                        if (canManageNotices) {
                            val eligibleFiltered = filteredRows.filter { it.isBelowLowThreshold }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val targetRows = if (bulkSelectionMode && selectedStudentIds.isNotEmpty()) {
                                            eligibleFiltered.filter { it.student.id in selectedStudentIds }
                                        } else {
                                            eligibleFiltered
                                        }
                                        if (targetRows.isEmpty()) {
                                            onShowToast("70% से कम उपस्थिति वाले कोई पात्र विद्यार्थी चयनित नहीं हैं।")
                                        } else {
                                            onBulkGenerateNotices(
                                                targetRows,
                                                NoticeLanguage.BILINGUAL,
                                                filter.startDateIso,
                                                filter.endDateIso
                                            )
                                            bulkSelectionMode = false
                                            selectedStudentIds.clear()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C)),
                                    modifier = Modifier.weight(1f).testTag("low_att_bulk_notice_btn"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    val countLbl = if (bulkSelectionMode && selectedStudentIds.isNotEmpty()) {
                                        "चयनित (${selectedStudentIds.size}) सूचनाएं बनाएं"
                                    } else {
                                        "सभी <${policy.lowThresholdPercent.toInt()}% (${eligibleFiltered.size}) बल्क सूचना"
                                    }
                                    Text(countLbl, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = {
                                        bulkSelectionMode = !bulkSelectionMode
                                        if (!bulkSelectionMode) selectedStudentIds.clear()
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("low_att_toggle_select_btn")
                                ) {
                                    Text(if (bulkSelectionMode) "रद्द" else "चुनें")
                                }
                            }
                        }
                    }
                }
            }

            // 4. Search & Comprehensive 9-Field Filters
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = filter.studentNameQuery,
                                onValueChange = { filter = filter.copy(studentNameQuery = it) },
                                label = { Text("विद्यार्थी नाम / स्कॉलर नं.") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("low_att_search_name")
                            )
                            IconButton(
                                onClick = { showAdvancedFilters = !showAdvancedFilters },
                                modifier = Modifier.testTag("low_att_toggle_filters_btn")
                            ) {
                                Icon(Icons.Default.FilterList, contentDescription = "अधिक फ़िल्टर")
                            }
                            IconButton(
                                onClick = { filter = filter.copy(sortLowestFirst = !filter.sortLowestFirst) },
                                modifier = Modifier.testTag("low_att_sort_btn")
                            ) {
                                Icon(Icons.Default.Sort, contentDescription = "क्रम बदलें")
                            }
                        }

                        // Attendance % Band Quick Filter Chips
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PercentageFilterMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = filter.percentageMode == mode,
                                    onClick = { filter = filter.copy(percentageMode = mode) },
                                    label = { Text(mode.labelHi, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        // Class Filter Chips
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = filter.selectedClass.isBlank(),
                                onClick = { filter = filter.copy(selectedClass = "", selectedSection = "") },
                                label = { Text("सभी कक्षाएं") }
                            )
                            availableClasses.forEach { cls ->
                                FilterChip(
                                    selected = filter.selectedClass.equals(cls, ignoreCase = true),
                                    onClick = { filter = filter.copy(selectedClass = cls, selectedSection = "") },
                                    label = { Text("कक्षा $cls") }
                                )
                            }
                        }

                        if (availableSections.isNotEmpty() && filter.selectedClass.isNotBlank()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = filter.selectedSection.isBlank(),
                                    onClick = { filter = filter.copy(selectedSection = "") },
                                    label = { Text("सभी वर्ग") }
                                )
                                availableSections.forEach { sec ->
                                    FilterChip(
                                        selected = filter.selectedSection.equals(sec, ignoreCase = true),
                                        onClick = { filter = filter.copy(selectedSection = sec) },
                                        label = { Text("वर्ग $sec") }
                                    )
                                }
                            }
                        }

                        if (showAdvancedFilters) {
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = filter.rollNumberQuery,
                                    onValueChange = { filter = filter.copy(rollNumberQuery = it) },
                                    label = { Text("रोल नं. (Roll No)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = filter.academicSession,
                                    onValueChange = { filter = filter.copy(academicSession = it) },
                                    label = { Text("सत्र (Session)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = filter.startDateIso,
                                    onValueChange = { filter = filter.copy(startDateIso = it) },
                                    label = { Text("प्रारंभ (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = filter.endDateIso,
                                    onValueChange = { filter = filter.copy(endDateIso = it) },
                                    label = { Text("अंत (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            // Gender filter
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = filter.genderFilter.isBlank(),
                                    onClick = { filter = filter.copy(genderFilter = "") },
                                    label = { Text("सभी लिंग") }
                                )
                                StudentGender.entries.forEach { g ->
                                    FilterChip(
                                        selected = filter.genderFilter == g.name,
                                        onClick = { filter = filter.copy(genderFilter = g.name) },
                                        label = { Text(g.hindiLabel) }
                                    )
                                }
                            }
                            // Notice Status filter
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = filter.noticeStatusFilter.isBlank(),
                                    onClick = { filter = filter.copy(noticeStatusFilter = "") },
                                    label = { Text("सभी सूचना स्थिति") }
                                )
                                AttendanceNoticeStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = filter.noticeStatusFilter == st.name,
                                        onClick = { filter = filter.copy(noticeStatusFilter = st.name) },
                                        label = { Text(st.labelHi, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "परिणाम: ${filteredRows.size} विद्यार्थी • ${if (filter.sortLowestFirst) "सबसे कम उपस्थिति पहले" else "सर्वाधिक पहले"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = {
                                    filter = LowAttendanceFilterState(academicSession = settings.academicSession)
                                }
                            ) {
                                Text("फ़िल्टर रीसेट")
                            }
                        }
                    }
                }
            }

            // 5. Searchable Low Attendance Student Rows (capped at lazy rendering for instant scrolling)
            if (filteredRows.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(36.dp))
                            Text("चयनित फ़िल्टर के अनुसार कोई विद्यार्थी नहीं मिला।", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                items(filteredRows, key = { it.student.id }) { row ->
                    LowAttendanceStudentCard(
                        row = row,
                        canManageNotices = canManageNotices,
                        selectionMode = bulkSelectionMode && row.isBelowLowThreshold,
                        isSelected = row.student.id in selectedStudentIds,
                        onToggleSelect = {
                            if (row.student.id in selectedStudentIds) selectedStudentIds.remove(row.student.id)
                            else selectedStudentIds.add(row.student.id)
                        },
                        onInspectHistory = { inspectingRow = row },
                        onGenerateNotice = {
                            onGenerateSingleNotice(
                                row,
                                NoticeLanguage.BILINGUAL,
                                filter.startDateIso,
                                filter.endDateIso,
                                row.requiresFollowUp
                            )
                        },
                        onOpenNoticeHistory = { onOpenNoticeManagement(row.student.id) }
                    )
                }
            }
            }
        }
    }

    // Complete Attendance History Dialog on Student Click
    inspectingRow?.let { row ->
        StudentAttendanceHistoryDialog(
            row = row,
            canManageNotices = canManageNotices,
            onDismiss = { inspectingRow = null },
            onGenerateNotice = {
                inspectingRow = null
                onGenerateSingleNotice(row, NoticeLanguage.BILINGUAL, filter.startDateIso, filter.endDateIso, row.requiresFollowUp)
            },
            onOpenNoticeHistory = {
                inspectingRow = null
                onOpenNoticeManagement(row.student.id)
            }
        )
    }

    // Super Admin / Admin Attendance Policy Dialog
    if (showPolicyDialog) {
        AttendancePolicyConfigDialog(
            currentPolicy = policy,
            isSuperAdmin = isSuperAdmin,
            onDismiss = { showPolicyDialog = false },
            onSave = { updated ->
                showPolicyDialog = false
                onSavePolicy(updated)
            }
        )
    }
}

@Composable
private fun LowAttendanceKpiGrid(
    summary: LowAttendanceDashboardSummary,
    onFilterBand: (PercentageFilterMode) -> Unit,
    onOpenNotices: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiStatTile("कुल छात्र", summary.totalStudents, Color(0xFF1D4ED8), Modifier.weight(1f)) {
                onFilterBand(PercentageFilterMode.ALL)
            }
            KpiStatTile("90%+ उत्कृष्ट", summary.above90Count, Color(0xFF15803D), Modifier.weight(1f)) {
                onFilterBand(PercentageFilterMode.ABOVE_90)
            }
            KpiStatTile("80–89% अच्छा", summary.band80To89Count, Color(0xFF0D9488), Modifier.weight(1f)) {
                onFilterBand(PercentageFilterMode.BAND_80_89)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiStatTile("70–79% निगरानी", summary.band70To79Count, Color(0xFFD97706), Modifier.weight(1f)) {
                onFilterBand(PercentageFilterMode.BAND_70_79)
            }
            KpiStatTile("<70% न्यून", summary.below70Count, Color(0xFFDC2626), Modifier.weight(1f)) {
                onFilterBand(PercentageFilterMode.BELOW_70)
            }
            KpiStatTile("सूचना आवश्यक", summary.requiringNoticeCount, Color(0xFF991B1B), Modifier.weight(1f)) {
                onFilterBand(PercentageFilterMode.BELOW_70)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KpiStatTile("कुल सूचनाएं", summary.noticesGeneratedCount, Color(0xFF4F46E5), Modifier.weight(1f), onOpenNotices)
            KpiStatTile("लंबित सूचनाएं", summary.noticesPendingCount, Color(0xFFEA580C), Modifier.weight(1f), onOpenNotices)
            KpiStatTile("अभिभावक पावती", summary.noticesAcknowledgedCount, Color(0xFF047857), Modifier.weight(1f), onOpenNotices)
        }
    }
}

@Composable
private fun KpiStatTile(
    label: String,
    value: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.1f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AttendanceDistributionAndClassChartCard(summary: LowAttendanceDashboardSummary) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "उपस्थिति वितरण एवं कक्षा-वार चार्ट (Distribution & Class Chart)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            // Stacked horizontal distribution bar
            val totalMarked = (summary.above90Count + summary.band80To89Count + summary.band70To79Count + summary.below70Count)
                .coerceAtLeast(1)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                val w = size.width
                val h = size.height
                val segments = listOf(
                    summary.above90Count to Color(0xFF16A34A),
                    summary.band80To89Count to Color(0xFF0D9488),
                    summary.band70To79Count to Color(0xFFF59E0B),
                    summary.below70Count to Color(0xFFDC2626)
                )
                var x = 0f
                segments.forEach { (count, col) ->
                    val segW = (count.toFloat() / totalMarked.toFloat()) * w
                    if (segW > 1f) {
                        drawRoundRect(
                            color = col,
                            topLeft = Offset(x, 0f),
                            size = Size(segW, h),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        x += segW
                    }
                }
            }

            // Class-wise bar chart
            if (summary.classWiseStats.isNotEmpty()) {
                val stats = summary.classWiseStats
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    stats.forEach { st ->
                        val barColor = when {
                            st.averagePercentage >= 85.0 -> Color(0xFF15803D)
                            st.averagePercentage >= 70.0 -> Color(0xFFD97706)
                            else -> Color(0xFFDC2626)
                        }
                        val barH = ((st.averagePercentage / 100.0) * 76.0).toFloat().coerceIn(8f, 76f)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(44.dp)
                        ) {
                            Text(
                                text = "${st.averagePercentage.toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = barColor
                            )
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(barH.dp)
                                    .background(barColor, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            )
                            Text(
                                text = "क.${st.className}",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                            if (st.lowAttendanceCount > 0) {
                                Text(
                                    text = "${st.lowAttendanceCount}⚠",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFDC2626)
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
private fun LowAttendanceStudentCard(
    row: StudentAttendanceAnalysisRow,
    canManageNotices: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onInspectHistory: () -> Unit,
    onGenerateNotice: () -> Unit,
    onOpenNoticeHistory: () -> Unit
) {
    val containerColor = when (row.band) {
        AttendanceBand.LOW_NOTICE_REQUIRED -> Color(0xFFFEF2F2)
        AttendanceBand.SATISFACTORY_WATCH -> Color(0xFFFFF7ED)
        else -> MaterialTheme.colorScheme.surface
    }
    val accentColor = when (row.band) {
        AttendanceBand.LOW_NOTICE_REQUIRED -> Color(0xFFDC2626)
        AttendanceBand.SATISFACTORY_WATCH -> Color(0xFFEA580C)
        AttendanceBand.GOOD -> Color(0xFF0D9488)
        AttendanceBand.EXCELLENT -> Color(0xFF15803D)
        AttendanceBand.NOT_ENOUGH_DATA -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onInspectHistory() }
            .testTag("low_att_student_row_${row.student.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectionMode) {
                    Checkbox(checked = isSelected, onCheckedChange = { onToggleSelect() })
                }
                if (row.isBelowLowThreshold) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "न्यून उपस्थिति चेतावनी",
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = row.student.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (row.latestNotice != null) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = "सूचना जारी",
                                tint = Color(0xFFB91C1C),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "कक्षा ${row.student.className}-${row.student.section} • रोल: ${row.student.rollNo.ifBlank { row.student.scholarNo.ifBlank { "—" } }} • पिता: ${row.student.fatherName.ifBlank { "—" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor
                ) {
                    Text(
                        text = if (row.workingDays > 0) String.format(Locale.US, "%.1f%%", row.attendancePercentage) else "N/A",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "कार्य दिवस: ${row.workingDays} | उपस्थित: ${row.presentDays} | अनुपस्थित: ${row.absentDays}" +
                        if (row.approvedLeaveDays > 0) " | अवकाश: ${row.approvedLeaveDays}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val statusLabel = when {
                    row.requiresFollowUp -> "फॉलो-अप आवश्यक (${row.latestNotice?.noticeDateIso.orEmpty()})"
                    row.effectiveNoticeStatus != null -> row.effectiveNoticeStatus.labelHi +
                        (row.latestNotice?.let { " • ${it.noticeDateIso}" } ?: "")
                    else -> row.band.labelHi
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (row.isBelowLowThreshold) Color(0xFFFEE2E2) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (row.isBelowLowThreshold) Color(0xFF991B1B) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (row.noticeHistory.isNotEmpty()) {
                        TextButton(onClick = onOpenNoticeHistory, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("सूचना (${row.noticeHistory.size})", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (canManageNotices && row.isBelowLowThreshold) {
                        Button(
                            onClick = onGenerateNotice,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (row.latestNotice == null) "सूचना बनाएं" else "नई सूचना",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentAttendanceHistoryDialog(
    row: StudentAttendanceAnalysisRow,
    canManageNotices: Boolean,
    onDismiss: () -> Unit,
    onGenerateNotice: () -> Unit,
    onOpenNoticeHistory: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("${row.student.name} (${row.student.className}-${row.student.section})", fontWeight = FontWeight.Bold)
                Text(
                    text = "उपस्थिति: ${String.format(Locale.US, "%.2f%%", row.attendancePercentage)} (${row.presentDays}/${row.workingDays} दिन) • अनुपस्थित: ${row.absentDays} • अवकाश: ${row.approvedLeaveDays} • दर्ज नहीं: ${row.unmarkedDays}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.height(280.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (row.dayHistory.isEmpty()) {
                    item {
                        Text("चयनित अवधि में कोई उपस्थिति रिकॉर्ड उपलब्ध नहीं है।")
                    }
                } else {
                    items(row.dayHistory) { entry ->
                        val chipColor = when (entry.state) {
                            StudentDayAttendanceState.PRESENT -> Color(0xFF15803D)
                            StudentDayAttendanceState.ABSENT -> Color(0xFFDC2626)
                            StudentDayAttendanceState.APPROVED_LEAVE -> Color(0xFFD97706)
                            StudentDayAttendanceState.NOT_MARKED -> Color(0xFF64748B)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(entry.dateIso, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                if (entry.markedByName.isNotBlank()) {
                                    Text(
                                        "${entry.markedByName} (${entry.markedByRole.ifBlank { "TEACHER" }})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(color = chipColor, shape = CircleShape) {
                                Text(
                                    text = "${entry.state.shortCode} • ${entry.state.labelHi}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (row.noticeHistory.isNotEmpty()) {
                    TextButton(onClick = onOpenNoticeHistory) { Text("सूचना इतिहास") }
                }
                if (canManageNotices && row.isBelowLowThreshold) {
                    Button(onClick = onGenerateNotice) { Text("सूचना बनाएं") }
                }
                TextButton(onClick = onDismiss) { Text("बंद करें") }
            }
        }
    )
}

@Composable
private fun AttendancePolicyConfigDialog(
    currentPolicy: AttendancePolicyConfig,
    isSuperAdmin: Boolean,
    onDismiss: () -> Unit,
    onSave: (AttendancePolicyConfig) -> Unit
) {
    var lowText by remember { mutableStateOf(currentPolicy.lowThresholdPercent.toInt().toString()) }
    var watchText by remember { mutableStateOf(currentPolicy.watchThresholdPercent.toInt().toString()) }
    var goodText by remember { mutableStateOf(currentPolicy.goodThresholdPercent.toInt().toString()) }
    var excludeLeave by remember { mutableStateOf(currentPolicy.excludeApprovedLeaveFromDenominator) }
    var cooldownText by remember { mutableStateOf(currentPolicy.noticeFollowUpCooldownDays.toString()) }
    var holidaysText by remember { mutableStateOf(currentPolicy.holidayDatesIso.sorted().joinToString(", ")) }
    var showVisualHolidayCalendar by remember { mutableStateOf(false) }

    if (showVisualHolidayCalendar) {
        val currentHolidaySet = remember(holidaysText) {
            holidaysText.split(",", "\n", " ")
                .map { it.trim() }
                .filter { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
                .toSet()
        }
        com.example.ui.components.SchoolHolidayCalendarDialog(
            initialHolidayDatesIso = currentHolidaySet,
            canEdit = true,
            onSaveHolidays = { updated ->
                holidaysText = updated.sorted().joinToString(", ")
                showVisualHolidayCalendar = false
            },
            onDismiss = { showVisualHolidayCalendar = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("उपस्थिति नीति एवं सीमाएं (Attendance Policy)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isSuperAdmin) {
                    Text(
                        text = "नोट: उपस्थिति प्रतिशत सीमाएं (70% / 80% / 90%) केवल सुपर एडमिन द्वारा बदली जा सकती हैं।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = lowText,
                        onValueChange = { lowText = it.filter { c -> c.isDigit() } },
                        label = { Text("Low %") },
                        enabled = isSuperAdmin,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = watchText,
                        onValueChange = { watchText = it.filter { c -> c.isDigit() } },
                        label = { Text("Watch %") },
                        enabled = isSuperAdmin,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = goodText,
                        onValueChange = { goodText = it.filter { c -> c.isDigit() } },
                        label = { Text("Excel %") },
                        enabled = isSuperAdmin,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "स्वीकृत अवकाश को कार्य दिवस (Denominator) से हटाएं",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = excludeLeave, onCheckedChange = { excludeLeave = it })
                }
                OutlinedTextField(
                    value = cooldownText,
                    onValueChange = { cooldownText = it.filter { c -> c.isDigit() } },
                    label = { Text("डुप्लिकेट सूचना अंतराल (Cooldown Days)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showVisualHolidayCalendar = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("policy_open_holiday_calendar_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("अवकाश कैलेंडर खोलें (Visual Calendar)")
                }
                OutlinedTextField(
                    value = holidaysText,
                    onValueChange = { holidaysText = it },
                    label = { Text("अवकाश तिथियाँ (YYYY-MM-DD, कॉमा से अलग)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val low = lowText.toDoubleOrNull()?.coerceIn(10.0, 95.0) ?: currentPolicy.lowThresholdPercent
                    val watch = watchText.toDoubleOrNull()?.coerceIn(low + 1.0, 98.0) ?: currentPolicy.watchThresholdPercent
                    val good = goodText.toDoubleOrNull()?.coerceIn(watch + 1.0, 100.0) ?: currentPolicy.goodThresholdPercent
                    val cooldown = cooldownText.toIntOrNull()?.coerceIn(0, 90) ?: currentPolicy.noticeFollowUpCooldownDays
                    val holidays = holidaysText.split(",", "\n", " ")
                        .map { it.trim() }
                        .filter { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
                        .toSet()
                    onSave(
                        AttendancePolicyConfig(
                            lowThresholdPercent = low,
                            watchThresholdPercent = watch,
                            goodThresholdPercent = good,
                            excludeApprovedLeaveFromDenominator = excludeLeave,
                            holidayDatesIso = holidays,
                            noticeFollowUpCooldownDays = cooldown
                        )
                    )
                }
            ) {
                Text("सहेजें (Save)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}
