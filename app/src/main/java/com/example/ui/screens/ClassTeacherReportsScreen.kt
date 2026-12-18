package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.BusRoute
import com.example.data.model.EffectivePermissions
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PtmCounselingRecord
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentPsychometricResult
import com.example.data.model.TermExamMarkRecord
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.components.ZoomableContainer
import com.example.util.ClassSectionKey
import com.example.util.ClassTeacherReportHelper
import com.example.util.ClassTeacherReportSummary
import com.example.util.ClassTeacherReportTab
import com.example.util.DynamicRbacEngine
import com.example.util.ExportedArtifact
import com.example.util.REPORT_EXPORT_DENIED_MESSAGE
import com.example.util.ReportOutputAction
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClassTeacherReportsScreen(
    schoolName: String,
    academicSession: String,
    effectiveRole: StaffRole,
    actorDisplayName: String,
    permissions: EffectivePermissions,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    termExamMarks: List<TermExamMarkRecord>,
    pratibhaParvSheets: List<PratibhaParvSheet>,
    psychometricResults: List<StudentPsychometricResult>,
    ptmRecords: List<PtmCounselingRecord>,
    busRoutes: List<BusRoute>,
    assignedClassSections: List<ClassSectionKey>,
    snackbarHostState: SnackbarHostState,
    onDownloadPdf: (ExportedArtifact) -> Unit,
    onDownloadCsv: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    val canSwitchAllClasses = permissions.actingAsPrincipal ||
        permissions.isSuperAdminOwner ||
        effectiveRole == StaffRole.WING_INCHARGE ||
        effectiveRole == StaffRole.REPORT_VIEWER

    val availableClassSections = remember(students, assignedClassSections, canSwitchAllClasses) {
        val fromStudents = students
            .filter { it.className.isNotBlank() }
            .map { ClassSectionKey(it.className.trim(), it.section.trim().ifBlank { "A" }) }
        val pool = if (canSwitchAllClasses) {
            (assignedClassSections + fromStudents).distinct()
        } else {
            assignedClassSections.ifEmpty { fromStudents }.distinct()
        }
        pool.sortedWith(
            compareBy(
                { it.normalizedClass.toIntOrNull() ?: 99 },
                { it.normalizedClass },
                { it.normalizedSection }
            )
        ).ifEmpty { listOf(ClassSectionKey("8", "A")) }
    }

    var selectedClassKey by remember(availableClassSections) {
        mutableStateOf(availableClassSections.first())
    }
    var showClassPicker by remember { mutableStateOf(false) }
    var activeTab by rememberSaveable { mutableStateOf(ClassTeacherReportTab.ATTENDANCE) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var onlyDefaulters by rememberSaveable { mutableStateOf(false) }

    val report: ClassTeacherReportSummary = remember(
        selectedClassKey,
        actorDisplayName,
        students,
        attendanceRecords,
        termExamMarks,
        pratibhaParvSheets,
        psychometricResults,
        ptmRecords,
        busRoutes
    ) {
        ClassTeacherReportHelper.buildReport(
            className = selectedClassKey.normalizedClass,
            section = selectedClassKey.normalizedSection,
            classTeacherName = actorDisplayName,
            students = students,
            attendanceRecords = attendanceRecords,
            termExamMarks = termExamMarks,
            pratibhaParvSheets = pratibhaParvSheets,
            psychometricResults = psychometricResults,
            ptmRecords = ptmRecords,
            busRoutes = busRoutes
        )
    }

    val cleanQuery = searchQuery.trim().lowercase(Locale.ROOT)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("class_teacher_reports_screen"),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "कक्षा शिक्षक रिपोर्ट (Class Teacher Reports)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${report.classSectionLabel} • कुल ${report.totalStudents} विद्यार्थी",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ct_reports_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Class switcher + Export controls strip
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box {
                            FilledTonalButton(
                                onClick = {
                                    if (availableClassSections.size > 1 || canSwitchAllClasses) {
                                        showClassPicker = true
                                    }
                                },
                                modifier = Modifier.testTag("ct_reports_class_picker_btn")
                            ) {
                                Text("कक्षा: ${report.classSectionLabel}")
                            }
                            DropdownMenu(
                                expanded = showClassPicker,
                                onDismissRequest = { showClassPicker = false }
                            ) {
                                availableClassSections.forEach { key ->
                                    DropdownMenuItem(
                                        text = { Text("कक्षा ${key.displayKey}") },
                                        onClick = {
                                            selectedClassKey = key
                                            showClassPicker = false
                                        }
                                    )
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (permissions.canPrintReports) {
                                OutlinedButton(
                                    onClick = {
                                        DynamicRbacEngine.authorizeReportOutput(permissions, ReportOutputAction.PRINT)
                                            .onSuccess {
                                                ClassTeacherReportHelper.printReport(
                                                    context = context,
                                                    schoolName = schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                                                    academicSession = academicSession,
                                                    report = report,
                                                    tab = activeTab
                                                ).onFailure { err ->
                                                    onShowMessage(err.localizedMessage ?: "प्रिंट विफल।")
                                                }
                                            }
                                            .onFailure { onShowMessage(REPORT_EXPORT_DENIED_MESSAGE) }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("ct_reports_print_btn")
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = "Print", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("प्रिंट", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (permissions.canExportPdfReports) {
                                OutlinedButton(
                                    onClick = {
                                        DynamicRbacEngine.authorizeReportOutput(permissions, ReportOutputAction.EXPORT_PDF)
                                            .onSuccess {
                                                ClassTeacherReportHelper.exportPdf(
                                                    context = context,
                                                    schoolName = schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                                                    academicSession = academicSession,
                                                    report = report,
                                                    tab = activeTab
                                                ).onSuccess(onDownloadPdf)
                                                    .onFailure { err -> onShowMessage(err.localizedMessage ?: "PDF विफल।") }
                                            }
                                            .onFailure { onShowMessage(REPORT_EXPORT_DENIED_MESSAGE) }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("ct_reports_pdf_btn")
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (permissions.canExportExcelReports) {
                                OutlinedButton(
                                    onClick = {
                                        DynamicRbacEngine.authorizeReportOutput(permissions, ReportOutputAction.EXPORT_EXCEL)
                                            .onSuccess {
                                                ClassTeacherReportHelper.exportCsv(
                                                    context = context,
                                                    schoolName = schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
                                                    report = report,
                                                    tab = activeTab
                                                ).onSuccess(onDownloadCsv)
                                                    .onFailure { err -> onShowMessage(err.localizedMessage ?: "Excel/CSV विफल।") }
                                            }
                                            .onFailure { onShowMessage(REPORT_EXPORT_DENIED_MESSAGE) }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("ct_reports_csv_btn")
                                ) {
                                    Icon(Icons.Default.TableChart, contentDescription = "Excel CSV", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Excel/CSV", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    if (!permissions.hasAnyReportOutputPermission) {
                        PermissionLockedBanner("प्रिंट / PDF / Excel डाउनलोड वर्तमान में Super Admin द्वारा नियंत्रित हैं (केवल रिपोर्ट अवलोकन सक्रिय)।")
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("विद्यार्थी नाम, रोल नं. या स्कॉलर नं. खोजें...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ct_reports_search_field")
                    )
                }
            }

            // 4 Tabs
            PrimaryScrollableTabRow(
                selectedTabIndex = ClassTeacherReportTab.entries.indexOf(activeTab),
                edgePadding = 8.dp
            ) {
                ClassTeacherReportTab.entries.forEach { tab ->
                    Tab(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        text = {
                            Text(
                                text = tab.hindiLabel,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.testTag(tab.testTag)
                    )
                }
            }

            // Tab Content
            ZoomableContainer(
                testTagPrefix = "class_teacher_reports_zoom",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                when (activeTab) {
                    ClassTeacherReportTab.ATTENDANCE -> {
                        item {
                            SummaryKpiRow(
                                items = listOf(
                                    "कुल विद्यार्थी" to "${report.totalStudents}",
                                    "औसत उपस्थिति" to String.format(Locale.US, "%.1f%%", report.averageAttendancePct),
                                    "<75% चेतावनी" to "${report.defaulterCount}"
                                ),
                                highlightLastAsWarning = report.defaulterCount > 0
                            )
                        }
                        item {
                            FilterChip(
                                selected = onlyDefaulters,
                                onClick = { onlyDefaulters = !onlyDefaulters },
                                label = { Text("केवल <75% कम उपस्थिति वाले विद्यार्थी (${report.defaulterCount})") },
                                leadingIcon = {
                                    Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("ct_reports_defaulter_filter_chip")
                            )
                        }
                        val filtered = report.attendanceRows.filter { r ->
                            (!onlyDefaulters || r.isDefaulter) &&
                                (cleanQuery.isBlank() ||
                                    r.studentName.lowercase(Locale.ROOT).contains(cleanQuery) ||
                                    r.rollNo.lowercase(Locale.ROOT).contains(cleanQuery) ||
                                    r.scholarNo.lowercase(Locale.ROOT).contains(cleanQuery))
                        }
                        if (filtered.isEmpty()) {
                            item { EmptyReportPlaceholder() }
                        } else {
                            items(filtered, key = { it.studentId.ifBlank { it.rollNo + it.studentName } }) { row ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (row.isDefaulter) {
                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    )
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
                                                text = "${row.rollNo}. ${row.studentName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            val pctText = if (row.workingDays > 0) {
                                                String.format(Locale.US, "%.1f%%", row.attendancePercent)
                                            } else "—"
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (row.isDefaulter) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = if (row.isDefaulter) "$pctText (<75%)" else pctText,
                                                    color = if (row.isDefaulter) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "स्कॉलर: ${row.scholarNo} • कुल: ${row.workingDays} दिन | उपस्थित: ${row.presentDays} | अनुपस्थित: ${row.absentDays} | अवकाश: ${row.leaveDays}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (row.guardianMobile.isNotBlank()) {
                                            Text(
                                                text = "अभिभावक संपर्क: ${row.guardianMobile}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ClassTeacherReportTab.ACADEMIC -> {
                        item {
                            SummaryKpiRow(
                                items = listOf(
                                    "औसत प्राप्तांक" to String.format(Locale.US, "%.1f%%", report.averageAcademicPct),
                                    "A+ / A ग्रेड" to "${(report.gradeCounts["A+"] ?: 0) + (report.gradeCounts["A"] ?: 0)}",
                                    "सुधार (D/E)" to "${(report.gradeCounts["D"] ?: 0) + (report.gradeCounts["E"] ?: 0)}"
                                )
                            )
                        }
                        if (report.topClassLos.isNotEmpty() || report.weakClassLos.isNotEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "प्रतिभा पर्व / लर्निंग आउटकम (LO) विश्लेषण",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (report.topClassLos.isNotEmpty()) {
                                            Text(
                                                text = "मजबूत LOs: ${report.topClassLos.joinToString(" | ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (report.weakClassLos.isNotEmpty()) {
                                            Text(
                                                text = "सुधार आवश्यक LOs: ${report.weakClassLos.joinToString(" | ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        val filtered = report.academicRows.filter { r ->
                            cleanQuery.isBlank() ||
                                r.studentName.lowercase(Locale.ROOT).contains(cleanQuery) ||
                                r.rollNo.lowercase(Locale.ROOT).contains(cleanQuery) ||
                                r.scholarNo.lowercase(Locale.ROOT).contains(cleanQuery)
                        }
                        if (filtered.isEmpty()) {
                            item { EmptyReportPlaceholder() }
                        } else {
                            items(filtered, key = { it.studentId.ifBlank { it.rollNo + it.studentName } }) { row ->
                                Card(shape = RoundedCornerShape(14.dp)) {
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
                                                text = "${row.rollNo}. ${row.studentName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            AssistChip(
                                                onClick = {},
                                                label = { Text("ग्रेड: ${row.mpBoardGrade}") }
                                            )
                                        }
                                        val pctText = if (row.totalMax > 0.0) {
                                            "${String.format(Locale.US, "%.1f%%", row.percentage)} (${row.divisionLabel})"
                                        } else {
                                            "अंक प्रविष्टि शेष"
                                        }
                                        Text(
                                            text = "स्कॉलर: ${row.scholarNo} • परिणाम: $pctText",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (row.pratibhaParvDisplay != "—") {
                                            Text(
                                                text = "प्रतिभा पर्व स्कोर: ${row.pratibhaParvDisplay}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ClassTeacherReportTab.PSYCHOMETRIC_PTM -> {
                        item {
                            SummaryKpiRow(
                                items = listOf(
                                    "कुल विद्यार्थी" to "${report.totalStudents}",
                                    "मनोवैज्ञानिक पूर्ण" to "${report.psychometricCompletedCount}",
                                    "PTM पूर्ण" to "${report.ptmCompletedCount}"
                                )
                            )
                        }
                        val filtered = report.psychometricRows.filter { r ->
                            cleanQuery.isBlank() ||
                                r.studentName.lowercase(Locale.ROOT).contains(cleanQuery) ||
                                r.rollNo.lowercase(Locale.ROOT).contains(cleanQuery) ||
                                r.scholarNo.lowercase(Locale.ROOT).contains(cleanQuery)
                        }
                        if (filtered.isEmpty()) {
                            item { EmptyReportPlaceholder() }
                        } else {
                            items(filtered, key = { it.studentId.ifBlank { it.rollNo + it.studentName } }) { row ->
                                Card(shape = RoundedCornerShape(14.dp)) {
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
                                                text = "${row.rollNo}. ${row.studentName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = row.assessmentStatus,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (row.assessmentStatus.startsWith("पूर्ण")) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "RIASEC: ${row.top3Riasec} • VARK: ${row.dominantVark} • सुझावित संकाय: ${row.recommendedStream}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                        Text(
                                            text = if (row.ptmCompleted) {
                                                "PTM: पूर्ण (${row.ptmDateIso}) • सहमति: ${row.parentConsentLabel}"
                                            } else {
                                                "PTM: अभी आयोजित नहीं (लंबित)"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (row.ptmCompleted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ClassTeacherReportTab.ROSTER_MINORITY_BUS -> {
                        item {
                            SummaryKpiRow(
                                items = listOf(
                                    "कुल विद्यार्थी" to "${report.totalStudents}",
                                    "अल्पसंख्यक (Minority)" to "${report.minorityCount}",
                                    "स्कूल बस यात्री" to "${report.busStudentsCount}"
                                )
                            )
                        }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(report.categoryCounts.entries.toList()) { (cat, cnt) ->
                                    AssistChip(onClick = {}, label = { Text("$cat: $cnt") })
                                }
                            }
                        }
                        val filtered = report.rosterRows.filter { r ->
                            cleanQuery.isBlank() ||
                                r.studentName.lowercase(Locale.ROOT).contains(cleanQuery) ||
                                r.rollNo.lowercase(Locale.ROOT).contains(cleanQuery) ||
                                r.scholarNo.lowercase(Locale.ROOT).contains(cleanQuery) ||
                                r.busRouteNo.lowercase(Locale.ROOT).contains(cleanQuery)
                        }
                        if (filtered.isEmpty()) {
                            item { EmptyReportPlaceholder() }
                        } else {
                            items(filtered, key = { it.studentId.ifBlank { it.rollNo + it.studentName } }) { row ->
                                Card(shape = RoundedCornerShape(14.dp)) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${row.rollNo}. ${row.studentName} (${row.genderLabel})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            AssistChip(onClick = {}, label = { Text(row.socialCategory) })
                                        }
                                        Text(
                                            text = "पिता: ${row.fatherName} • स्कॉलर: ${row.scholarNo}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "अल्पसंख्यक: ${row.minorityCommunityLabel} • बस रूट: ${row.busRouteNo} (${row.busStopName})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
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
}

@Composable
private fun SummaryKpiRow(
    items: List<Pair<String, String>>,
    highlightLastAsWarning: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEachIndexed { index, (label, value) ->
            val isWarn = highlightLastAsWarning && index == items.lastIndex
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isWarn) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isWarn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyReportPlaceholder() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = "चयनित फ़िल्टर के लिए कोई रिकॉर्ड नहीं मिला।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
