package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.EffectivePermissions
import com.example.data.model.MissingInfoScanReport
import com.example.data.model.OverallAttendanceSummary
import com.example.data.model.Student
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.components.PrincipalPdfExportHubCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ZoomableContainer

enum class ExportFormat(val label: String, val extension: String) {
    EXCEL("Excel (.xlsx)", "xlsx"),
    PDF("PDF (.pdf)", "pdf"),
    CSV("CSV (.csv)", "csv")
}

private enum class ReportsSectionTab(val label: String, val testTag: String) {
    EXPORT_CENTER("PDF व एक्सपोर्ट", "reports_tab_exports"),
    PERFORMANCE_ANALYTICS("प्रदर्शन ग्राफ", "reports_tab_performance_analytics"),
    MISSING_INFO("अपूर्ण डेटा", "reports_tab_missing_info")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsExportScreen(
    students: List<Student>,
    attendanceSummary: OverallAttendanceSummary,
    missingInfoReport: MissingInfoScanReport,
    isScanningMissingInfo: Boolean,
    permissions: EffectivePermissions,
    onScanMissingInfo: () -> Unit,
    onExportAttendancePdf: (saveToDevice: Boolean) -> Unit,
    onExportWeeklyAttendancePdf: (saveToDevice: Boolean) -> Unit = {},
    onExportIndividualStudentPdf: (student: Student, saveToDevice: Boolean) -> Unit = { _, _ -> },
    onExportStudents: (format: ExportFormat, title: String, slug: String, list: List<Student>, saveToDevice: Boolean) -> Unit,
    onEditStudent: (Student) -> Unit,
    onOpenPrintableAttendanceExport: () -> Unit = {},
    onOpenMonthlyAttendancePdfExport: () -> Unit = {},
    onOpenAppPresentation: (() -> Unit)? = null,
    onOpenDakshataExamSystem: () -> Unit = {},
    onOpenTermExamHub: () -> Unit = {},
    onOpenPratibhaParv: () -> Unit = {},
    onOpenEnrollmentReport: () -> Unit = {},
    onOpenMinorityReport: () -> Unit = {},
    onOpenMinorityAutoIdentify: (() -> Unit)? = null,
    onOpenLowAttendanceAnalysis: () -> Unit = {},
    onOpenAttendanceNotices: () -> Unit = {},
    onOpenDailyAttendanceRegister: () -> Unit = {},
    onOpenEarlyDepartureReports: () -> Unit = {},
    showAttendanceOptions: Boolean = true,
    attendanceRecords: List<com.example.data.model.AttendanceRecord> = emptyList(),
    dailyTeacherAttendance: List<com.example.data.model.DailyTeacherAttendanceRecord> = emptyList(),
    approvedTeachers: List<com.example.util.UnifiedTeacherRecord> = emptyList(),
    timetableEntries: List<com.example.data.model.TimetableEntry> = emptyList(),
    termExamSchedules: List<com.example.data.model.TermExamSchedule> = emptyList(),
    termExamMarks: List<com.example.data.model.TermExamMarkRecord> = emptyList(),
    dakshataExams: List<com.example.data.model.DakshataExam> = emptyList(),
    dakshataMarksSheets: List<com.example.data.model.DakshataMarksSheet> = emptyList(),
    pratibhaParvExams: List<com.example.data.model.PratibhaParvExam> = emptyList(),
    pratibhaParvSheets: List<com.example.data.model.PratibhaParvSheet> = emptyList(),
    selectedDateIso: String = attendanceSummary.dateIso,
    lastAttendanceSyncMillis: Long = System.currentTimeMillis(),
    onDownloadPdf: ((com.example.util.ExportedArtifact) -> Unit)? = null,
    onDownloadCsv: ((com.example.util.ExportedArtifact) -> Unit)? = null,
    onOpenClassTeacherReports: (() -> Unit)? = null,
    onOpenBusReports: (() -> Unit)? = null,
    busRoutesCount: Int = 0,
    busStudentsCount: Int = 0,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(ReportsSectionTab.EXPORT_CENTER) }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Segmented Switcher between Export Center, Performance Analytics & Missing Info Scanner
        Surface(
            tonalElevation = 2.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ReportsSectionTab.entries.forEachIndexed { index, tab ->
                        SegmentedButton(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ReportsSectionTab.entries.size
                            ),
                            icon = {
                                SegmentedButtonDefaults.Icon(active = activeTab == tab) {
                                    Icon(
                                        imageVector = when (tab) {
                                            ReportsSectionTab.MISSING_INFO -> Icons.Default.ReportProblem
                                            ReportsSectionTab.PERFORMANCE_ANALYTICS -> Icons.AutoMirrored.Filled.ShowChart
                                            ReportsSectionTab.EXPORT_CENTER -> Icons.Default.Download
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            },
                            modifier = Modifier.testTag(tab.testTag)
                        ) {
                            val badge = if (tab == ReportsSectionTab.MISSING_INFO && missingInfoReport.studentsWithCriticalMissing > 0) {
                                " (${missingInfoReport.studentsWithCriticalMissing})"
                            } else ""
                            Text(
                                text = "${tab.label}$badge",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        when (activeTab) {
            ReportsSectionTab.PERFORMANCE_ANALYTICS -> {
                StudentPerformanceAnalyticsSection(
                    students = students,
                    termExamSchedules = termExamSchedules,
                    termExamMarks = termExamMarks,
                    dakshataExams = dakshataExams,
                    dakshataMarksSheets = dakshataMarksSheets,
                    pratibhaParvExams = pratibhaParvExams,
                    pratibhaParvSheets = pratibhaParvSheets,
                    onOpenTermExamHub = onOpenTermExamHub,
                    onOpenDakshataExamSystem = onOpenDakshataExamSystem,
                    onOpenPratibhaParv = onOpenPratibhaParv,
                    modifier = Modifier.weight(1f)
                )
            }

            ReportsSectionTab.MISSING_INFO -> {
                MissingInfoReportScreen(
                    report = missingInfoReport,
                    isScanning = isScanningMissingInfo,
                    permissions = permissions,
                    onScanFirestore = onScanMissingInfo,
                    onExportStudents = onExportStudents,
                    onEditStudent = onEditStudent,
                    modifier = Modifier.weight(1f)
                )
            }

            ReportsSectionTab.EXPORT_CENTER -> {
                ExportCenterContent(
                    students = students,
                    attendanceSummary = attendanceSummary,
                    permissions = permissions,
                    onExportAttendancePdf = onExportAttendancePdf,
                    onExportWeeklyAttendancePdf = onExportWeeklyAttendancePdf,
                    onExportIndividualStudentPdf = onExportIndividualStudentPdf,
                    onOpenPrintableAttendanceExport = onOpenPrintableAttendanceExport,
                    onOpenMonthlyAttendancePdfExport = onOpenMonthlyAttendancePdfExport,
                    onOpenAppPresentation = onOpenAppPresentation,
                    onOpenDakshataExamSystem = onOpenDakshataExamSystem,
                    onOpenEnrollmentReport = onOpenEnrollmentReport,
                    onOpenMinorityReport = onOpenMinorityReport,
                    onOpenMinorityAutoIdentify = onOpenMinorityAutoIdentify,
                    onOpenLowAttendanceAnalysis = onOpenLowAttendanceAnalysis,
                    onOpenAttendanceNotices = onOpenAttendanceNotices,
                    onOpenDailyAttendanceRegister = onOpenDailyAttendanceRegister,
                    onOpenEarlyDepartureReports = onOpenEarlyDepartureReports,
                    onOpenPerformanceCharts = { activeTab = ReportsSectionTab.PERFORMANCE_ANALYTICS },
                    onExportStudents = onExportStudents,
                    showAttendanceOptions = showAttendanceOptions,
                    attendanceRecords = attendanceRecords,
                    dailyTeacherAttendance = dailyTeacherAttendance,
                    approvedTeachers = approvedTeachers,
                    timetableEntries = timetableEntries,
                    selectedDateIso = selectedDateIso,
                    lastAttendanceSyncMillis = lastAttendanceSyncMillis,
                    onDownloadPdf = onDownloadPdf,
                    onDownloadCsv = onDownloadCsv,
                    onOpenClassTeacherReports = onOpenClassTeacherReports,
                    onOpenBusReports = onOpenBusReports,
                    busRoutesCount = busRoutesCount,
                    busStudentsCount = busStudentsCount,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ExportCenterContent(
    students: List<Student>,
    attendanceSummary: OverallAttendanceSummary,
    permissions: EffectivePermissions,
    onExportAttendancePdf: (saveToDevice: Boolean) -> Unit,
    onExportWeeklyAttendancePdf: (saveToDevice: Boolean) -> Unit,
    onExportIndividualStudentPdf: (student: Student, saveToDevice: Boolean) -> Unit,
    onOpenPrintableAttendanceExport: () -> Unit,
    onOpenMonthlyAttendancePdfExport: () -> Unit,
    onOpenAppPresentation: (() -> Unit)? = null,
    onOpenDakshataExamSystem: () -> Unit,
    onOpenEnrollmentReport: () -> Unit,
    onOpenMinorityReport: () -> Unit,
    onOpenMinorityAutoIdentify: (() -> Unit)? = null,
    onOpenLowAttendanceAnalysis: () -> Unit,
    onOpenAttendanceNotices: () -> Unit,
    onOpenDailyAttendanceRegister: () -> Unit,
    onOpenEarlyDepartureReports: () -> Unit,
    onOpenPerformanceCharts: () -> Unit,
    onExportStudents: (format: ExportFormat, title: String, slug: String, list: List<Student>, saveToDevice: Boolean) -> Unit,
    showAttendanceOptions: Boolean,
    attendanceRecords: List<com.example.data.model.AttendanceRecord> = emptyList(),
    dailyTeacherAttendance: List<com.example.data.model.DailyTeacherAttendanceRecord> = emptyList(),
    approvedTeachers: List<com.example.util.UnifiedTeacherRecord> = emptyList(),
    timetableEntries: List<com.example.data.model.TimetableEntry> = emptyList(),
    selectedDateIso: String = attendanceSummary.dateIso,
    lastAttendanceSyncMillis: Long = System.currentTimeMillis(),
    onDownloadPdf: ((com.example.util.ExportedArtifact) -> Unit)? = null,
    onDownloadCsv: ((com.example.util.ExportedArtifact) -> Unit)? = null,
    onOpenClassTeacherReports: (() -> Unit)? = null,
    onOpenBusReports: (() -> Unit)? = null,
    busRoutesCount: Int = 0,
    busStudentsCount: Int = 0,
    modifier: Modifier = Modifier
) {
    ZoomableContainer(
        testTagPrefix = "reports_export_zoom",
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 72.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        val anyReportOutputAllowed = permissions.canPrintReports ||
            permissions.canExportPdfReports ||
            permissions.canExportExcelReports
        if (!anyReportOutputAllowed) {
            item {
                PermissionLockedBanner(com.example.util.REPORT_EXPORT_DENIED_MESSAGE)
            }
        } else if (!permissions.canPrintReports || !permissions.canExportPdfReports || !permissions.canExportExcelReports) {
            item {
                val allowedParts = buildList {
                    if (permissions.canViewReports) add("View")
                    if (permissions.canPrintReports) add("Print")
                    if (permissions.canExportPdfReports) add("PDF")
                    if (permissions.canExportExcelReports) add("Excel/CSV")
                }.joinToString(" • ")
                PermissionLockedBanner("सक्रिय रिपोर्ट अनुमतियाँ: $allowedParts (बाकी विकल्प Super Admin द्वारा नियंत्रित हैं)")
            }
        }

        // Student Performance Trend & Grade Distribution Vico Charts CTA Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "छात्र प्रदर्शन ट्रेंड एवं ग्रेड वितरण ग्राफ (Vico Charts)",
                        subtitle = "टर्म परीक्षा, दक्षता व प्रतिभा पर्व के अंकों का इंटरएक्टिव ट्रेंड लाइन ग्राफ, A+–E ग्रेड बार चार्ट, विषयवार तुलना एवं छात्र विश्लेषण"
                    )
                    Button(
                        onClick = onOpenPerformanceCharts,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("reports_open_performance_charts_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ShowChart,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("प्रदर्शन ट्रेंड व ग्रेड ग्राफ देखें")
                    }
                }
            }
        }

        if (onOpenClassTeacherReports != null &&
            (permissions.canViewClassTeacherReports || permissions.actingAsPrincipal || permissions.isSuperAdminOwner)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader(
                            title = "कक्षा शिक्षक रिपोर्ट (Class Teacher Reports)",
                            subtitle = "उपस्थिति व <75% डिफॉल्टर अलर्ट • अकादमिक ग्रेड व प्रतिभा पर्व LO मास्टरी • मनोवैज्ञानिक व PTM ट्रैकर • वर्ग, अल्पसंख्यक व बस रोस्टर"
                        )
                        Button(
                            onClick = onOpenClassTeacherReports,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("reports_open_class_teacher_reports_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.TableChart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("कक्षा शिक्षक रिपोर्ट खोलें (Class Teacher Reports)")
                        }
                    }
                }
            }
        }

        if (onOpenBusReports != null && !permissions.isStudentOrParent) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader(
                            title = "स्कूल बस रिपोर्ट एवं PDF (Bus Reports)",
                            subtitle = "रूट-वार व कक्षा-वार विद्यार्थी सूची • पिकअप स्टॉप, मोबाइल मास्क प्राइवेसी टॉग्ल • A4 PDF प्रीव्यू, डाउनलोड, प्रिंट व कॉल/WhatsApp ($busRoutesCount रूट • $busStudentsCount बस विद्यार्थी)"
                        )
                        Button(
                            onClick = onOpenBusReports,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("reports_open_bus_reports_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DirectionsBus,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("स्कूल बस रिपोर्ट खोलें (Open Bus Reports)")
                        }
                    }
                }
            }
        }

        if (showAttendanceOptions) {
            item {
                com.example.ui.components.LiveAutoUpdatingAttendanceReportCard(
                    selectedDateIso = selectedDateIso,
                    lastSyncMillis = lastAttendanceSyncMillis,
                    students = students,
                    attendanceRecords = attendanceRecords,
                    approvedTeachers = approvedTeachers,
                    timetableEntries = timetableEntries,
                    dailyTeacherAttendance = dailyTeacherAttendance,
                    canExport = permissions.canExportPdfReports || permissions.canExportExcelReports,
                    onDownloadPdf = onDownloadPdf,
                    onDownloadCsv = onDownloadCsv
                )
            }
        }

        if (showAttendanceOptions) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader(
                            title = "Daily Student Attendance Register (दैनिक छात्र उपस्थिति रजिस्टर)",
                            subtitle = "Official 17-Column Printed Register Format • Category Totals (SC/ST/OBC/Other), Admission, Struck Off, Sick & % Present • Preview, Print, PDF (A4 Landscape) & Excel"
                        )
                        Button(
                            onClick = onOpenDailyAttendanceRegister,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reports_open_daily_register_btn")
                        ) {
                            Text("Open Daily Student Attendance Register")
                        }
                        androidx.compose.material3.FilledTonalButton(
                            onClick = onOpenEarlyDepartureReports,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reports_open_early_departure_btn")
                        ) {
                            Text("Student Early Departure & Return Reports (7 Reports)")
                        }
                    }
                }
            }
        }

        // 0. Class-Wise, Section-Wise & Gender-Wise Enrolled Students Report
        item {
            val enrollmentPreview = remember(students) {
                com.example.util.StudentEnrollmentReportHelper.buildSummary(students)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "कक्षा-वार, सेक्शन-वार एवं लिंग-वार नामांकन रिपोर्ट",
                        subtitle = "Class, Section & Gender-Wise Enrolled Students • कुल ${enrollmentPreview.grandTotal} विद्यार्थी (बालक ${enrollmentPreview.grandBoys} | बालिका ${enrollmentPreview.grandGirls}) • ${enrollmentPreview.totalClasses} कक्षाएं / ${enrollmentPreview.totalSections} सेक्शन"
                    )
                    Button(
                        onClick = onOpenEnrollmentReport,
                        enabled = students.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("reports_open_enrollment_report_btn")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("नामांकन रिपोर्ट देखें व PDF/Excel/CSV निकालें")
                    }
                }
            }
        }

        // 0.05 Official Minority Student Report (अल्पसंख्यक वर्ग छात्र रिपोर्ट)
        item {
            val minorityPreview = remember(students) {
                com.example.util.MinorityReportHelper.buildReport(students).kpis
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "अल्पसंख्यक वर्ग छात्र रिपोर्ट (Minority Category Report)",
                        subtitle = "MP Govt School / Scholarship Format • कुल अल्पसंख्यक: ${minorityPreview.totalMinority} (${String.format(java.util.Locale.US, "%.1f%%", minorityPreview.minorityPercent)}) • मुस्लिम: ${minorityPreview.muslimTotal} (बालक ${minorityPreview.muslimBoys} | बालिका ${minorityPreview.muslimGirls}) • अन्य अल्पसंख्यक: ${minorityPreview.otherMinorityTotal}"
                    )
                    Button(
                        onClick = onOpenMinorityReport,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("reports_open_minority_report_btn")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("अल्पसंख्यक रिपोर्ट व A4 PDF/Excel/CSV खोलें")
                    }
                    if (onOpenMinorityAutoIdentify != null) {
                        OutlinedButton(
                            onClick = onOpenMinorityAutoIdentify,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("reports_open_minority_auto_identify_btn")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("मुस्लिम छात्र ऑटो-पहचान व बल्क अपडेट (Auto-Identify)")
                        }
                    }
                }
            }
        }

        // 0.1 Low Attendance (<70%) Analysis & Notice Management Report Card
        if (showAttendanceOptions) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader(
                            title = "न्यून उपस्थिति (<70%) विश्लेषण एवं अभिभावक सूचनाएं",
                            subtitle = "Low Attendance Analysis (<70%) • PDF/Excel रिपोर्ट, 9 KPI कार्ड्स, हिंदी/अंग्रेज़ी औपचारिक नोटिस व व्हाट्सएप/प्रिंट"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenLowAttendanceAnalysis,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reports_open_low_attendance_btn")
                            ) {
                                Text("कम उपस्थिति विश्लेषण")
                            }
                            OutlinedButton(
                                onClick = onOpenAttendanceNotices,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reports_open_notices_btn")
                            ) {
                                Text("नोटिस प्रबंधन")
                            }
                        }
                    }
                }
            }

            // Principal PDF Export & External Sharing Hub (Daily, Weekly, Monthly Attendance + Class & Individual Student PDFs)
            item {
                PrincipalPdfExportHubCard(
                    students = students,
                    attendanceSummary = attendanceSummary,
                    canExportReports = permissions.canExportReports,
                    onExportDailyAttendancePdf = onExportAttendancePdf,
                    onExportWeeklyAttendancePdf = onExportWeeklyAttendancePdf,
                    onOpenMonthlyAttendancePdfExport = onOpenMonthlyAttendancePdfExport,
                    onExportStudentRosterPdf = { title, slug, list, saveToDevice ->
                        onExportStudents(ExportFormat.PDF, title, slug, list, saveToDevice)
                    },
                    onExportIndividualStudentPdf = onExportIndividualStudentPdf
                )
            }

            // 0. Monthly Attendance Register PDF Export (Full Month 1-31 Calendar Matrix)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader(
                            title = "मासिक उपस्थिति रजिस्टर PDF (Monthly Attendance PDF)",
                            subtitle = "किसी भी माह एवं कक्षा/सेक्शन का 1–31 तारीख वार छात्र उपस्थिति रजिस्टर PDF में डाउनलोड या शेयर करें"
                        )
                        Button(
                            onClick = onOpenMonthlyAttendancePdfExport,
                            enabled = permissions.canExportReports && students.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("open_monthly_attendance_pdf_studio_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("मासिक PDF चुनें (डाउनलोड / शेयर करें)")
                        }
                    }
                }
            }
        }

        // 0.5 Official App Presentation Deck (Shown ONLY when explicitly provided for Super Admin)
        if (onOpenAppPresentation != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader(
                            title = "ऐप प्रस्तुति PPT एवं PDF व्यू (केवल Super Admin)",
                            subtitle = "हिंदी व अंग्रेज़ी दोनों संस्करण • 27-स्लाइड PPTX/PDF"
                        )
                        Button(
                            onClick = onOpenAppPresentation,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("reports_open_app_presentation_btn")
                        ) {
                            Icon(Icons.Default.Slideshow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("PPT व PDF प्रीव्यू देखें / डाउनलोड करें")
                        }
                    }
                }
            }
        }

        // 0.75 Dakshata Tracker, Student Marksheets (A4 PDF) & Class Exam Reports (Classes 1–8)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "दक्षता ट्रैकर, अंकसूची PDF एवं परीक्षा रिपोर्ट (Classes 1–8)",
                        subtitle = "व्यक्तिगत A4 अंकसूची (हिन्दी/English/द्विभाषी), कक्षा परिणाम संकलन PDF/Excel एवं स्कूल समेकित दक्षता रिपोर्ट"
                    )
                    Button(
                        onClick = onOpenDakshataExamSystem,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("reports_open_dakshata_btn")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("दक्षता एवं अंकसूची केंद्र खोलें")
                    }
                }
            }
        }

        // 1. Printable Student Attendance Export (By Specific Date or Class)
        if (showAttendanceOptions) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader(
                            title = "प्रिंटेबल विद्यार्थी उपस्थिति पंजिका (Print / Export)",
                            subtitle = "किसी भी दिनांक या कक्षा के विद्यार्थियों का नामवार उपस्थिति रिकॉर्ड प्रिंट, PDF, HTML व CSV में निकालें"
                        )
                        Button(
                            onClick = onOpenPrintableAttendanceExport,
                            enabled = permissions.canExportReports && students.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("open_printable_attendance_studio_btn")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("दिनांक / कक्षा अनुसार प्रिंट व एक्सपोर्ट चुनें")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onExportAttendancePdf(false) },
                                enabled = permissions.canExportReports && attendanceSummary.totalSectionsCount > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("export_attendance_pdf_share")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("सारांश PDF (${attendanceSummary.dateIso})")
                            }
                            OutlinedButton(
                                onClick = { onExportAttendancePdf(true) },
                                enabled = permissions.canExportReports && attendanceSummary.totalSectionsCount > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("export_attendance_pdf_save")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("सारांश सेव")
                            }
                        }
                    }
                }
            }
        }

        // 2. Full Student Database Export (Excel / PDF / CSV)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(
                        title = "संपूर्ण विद्यार्थी डेटाबेस डाउनलोड",
                        subtitle = "Full School Database (${students.size} विद्यार्थी) — Excel, PDF एवं CSV फॉर्मेट"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExportFormatButton(
                            label = "Excel\n(.xlsx)",
                            icon = Icons.Default.TableChart,
                            enabled = permissions.canExportReports && students.isNotEmpty(),
                            testTag = "export_all_excel",
                            onClick = {
                                onExportStudents(ExportFormat.EXCEL, "संपूर्ण विद्यार्थी डेटाबेस", "All_Students", students, false)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ExportFormatButton(
                            label = "PDF\n(.pdf)",
                            icon = Icons.Default.PictureAsPdf,
                            enabled = permissions.canExportReports && students.isNotEmpty(),
                            testTag = "export_all_pdf",
                            onClick = {
                                onExportStudents(ExportFormat.PDF, "संपूर्ण विद्यार्थी डेटाबेस", "All_Students", students, false)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ExportFormatButton(
                            label = "CSV\n(.csv)",
                            icon = Icons.Default.TableRows,
                            enabled = permissions.canExportReports && students.isNotEmpty(),
                            testTag = "export_all_csv",
                            onClick = {
                                onExportStudents(ExportFormat.CSV, "संपूर्ण विद्यार्थी डेटाबेस", "All_Students", students, false)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onExportStudents(ExportFormat.EXCEL, "संपूर्ण विद्यार्थी डेटाबेस", "All_Students", students, true)
                            },
                            enabled = permissions.canExportReports && students.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_all_excel")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Excel सेव", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                onExportStudents(ExportFormat.PDF, "संपूर्ण विद्यार्थी डेटाबेस", "All_Students", students, true)
                            },
                            enabled = permissions.canExportReports && students.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_all_pdf")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF सेव", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                onExportStudents(ExportFormat.CSV, "संपूर्ण विद्यार्थी डेटाबेस", "All_Students", students, true)
                            },
                            enabled = permissions.canExportReports && students.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_all_csv")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV सेव", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ExportFormatButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 76.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
