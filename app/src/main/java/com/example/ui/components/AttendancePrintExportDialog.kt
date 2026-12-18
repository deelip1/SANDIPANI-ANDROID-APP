package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.ui.components.ZoomableContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnCrimsonAbsentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.AttendanceMarkingHelper
import com.example.util.AttendancePrintReportHelper
import com.example.util.AttendancePrintScope
import com.example.util.PrintableAttendanceReportData
import com.example.util.PrintableOutputAction
import java.util.Locale

/**
 * Interactive Printable Attendance Export Studio dialog.
 * Allows teachers and administrators to choose a specific Date, a specific Class/Section,
 * or full Class attendance history, preview the exact student register rows, and either
 * print directly via Android PrintManager or export as A4 PDF, Printable HTML, or CSV.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendancePrintExportDialog(
    schoolName: String,
    initialDateIso: String,
    initialClass: String?,
    initialSection: String?,
    initialScope: AttendancePrintScope = AttendancePrintScope.SPECIFIC_CLASS_AND_DATE,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    onDismiss: () -> Unit,
    onExecuteAction: (report: PrintableAttendanceReportData, action: PrintableOutputAction) -> Unit
) {
    val availableClasses = remember(students) {
        AttendanceMarkingHelper.availableClasses(students)
    }
    val recordedDates = remember(attendanceRecords, initialDateIso) {
        AttendancePrintReportHelper.availableRecordedDates(attendanceRecords, initialDateIso)
    }

    var selectedScope by remember { mutableStateOf(initialScope) }
    var selectedDateIso by remember { mutableStateOf(initialDateIso) }
    var selectedClass by remember {
        mutableStateOf(
            initialClass?.takeIf { it.isNotBlank() }
                ?: availableClasses.firstOrNull()
                ?: "1"
        )
    }
    var selectedSection by remember {
        mutableStateOf(initialSection?.takeIf { it.isNotBlank() } ?: AttendancePrintReportHelper.ALL_SECTIONS)
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val availableSections = remember(students, selectedClass) {
        val dynamic = students
            .filter { it.className.trim().equals(selectedClass.trim(), ignoreCase = true) }
            .map { it.section.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        listOf(AttendancePrintReportHelper.ALL_SECTIONS) + (SCHOOL_SECTIONS + dynamic).distinct()
    }

    val reportData = remember(
        schoolName,
        selectedScope,
        selectedDateIso,
        selectedClass,
        selectedSection,
        students,
        attendanceRecords
    ) {
        AttendancePrintReportHelper.buildReportData(
            schoolName = schoolName,
            scope = selectedScope,
            dateIso = selectedDateIso,
            className = selectedClass,
            section = selectedSection,
            students = students,
            attendanceRecords = attendanceRecords
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = AttendancePrintReportHelper.isoDateToUtcMillis(selectedDateIso)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            selectedDateIso = AttendancePrintReportHelper.utcMillisToIsoDate(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("चुनें (Select)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("रद्द करें")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 640.dp)
                .heightIn(max = 760.dp)
                .testTag("attendance_print_export_dialog"),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "प्रिंटेबल उपस्थिति एक्सपोर्ट (Print & Export)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "दिनांक या कक्षा के अनुसार A4 प्रिंट, PDF, HTML एवं CSV पंजिका",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_print_export_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "बंद करें",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Export Scope Segmented Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "1. रिपोर्ट का प्रकार चुनें (Select Scope)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            AttendancePrintScope.entries.forEachIndexed { idx, scope ->
                                SegmentedButton(
                                    selected = selectedScope == scope,
                                    onClick = { selectedScope = scope },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = idx,
                                        count = AttendancePrintScope.entries.size
                                    ),
                                    modifier = Modifier.testTag("print_scope_${scope.name}")
                                ) {
                                    Text(
                                        text = scope.hindiLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 2. Date Picker Section (when date-scoped)
                    if (selectedScope != AttendancePrintScope.CLASS_HISTORY_ALL_DATES) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "2. दिनांक चुनें (Select Date)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    IconButton(
                                        onClick = {
                                            selectedDateIso = AttendancePrintReportHelper.shiftIsoDate(selectedDateIso, -1)
                                        },
                                        modifier = Modifier.testTag("print_prev_day_btn")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "पिछला दिन")
                                    }
                                    TextButton(
                                        onClick = { showDatePicker = true },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("print_open_calendar_btn")
                                    ) {
                                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = selectedDateIso,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            selectedDateIso = AttendancePrintReportHelper.shiftIsoDate(selectedDateIso, 1)
                                        },
                                        modifier = Modifier.testTag("print_next_day_btn")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "अगला दिन")
                                    }
                                }
                            }

                            if (recordedDates.size > 1) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(recordedDates.take(8), key = { it }) { recDate ->
                                        FilterChip(
                                            selected = selectedDateIso == recDate,
                                            onClick = { selectedDateIso = recDate },
                                            label = { Text(recDate, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Class & Section Picker (when class-scoped)
                    if (selectedScope != AttendancePrintScope.SPECIFIC_DATE_ALL_CLASSES) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "कक्षा और सेक्शन चुनें (Select Class & Section)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(availableClasses, key = { it }) { cls ->
                                    FilterChip(
                                        selected = selectedClass.equals(cls, ignoreCase = true),
                                        onClick = { selectedClass = cls },
                                        label = { Text("कक्षा $cls") },
                                        modifier = Modifier.testTag("print_class_$cls")
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(availableSections, key = { it }) { sec ->
                                    val label = if (sec == AttendancePrintReportHelper.ALL_SECTIONS) {
                                        "सभी सेक्शन (All)"
                                    } else {
                                        "सेक्शन $sec"
                                    }
                                    FilterChip(
                                        selected = selectedSection.equals(sec, ignoreCase = true),
                                        onClick = { selectedSection = sec },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("print_section_$sec")
                                    )
                                }
                            }
                        }
                    }

                    // 4. Live Printable Register Preview Card (Zoomable)
                    ZoomableContainer(
                        testTagPrefix = "attendance_print_preview_zoom",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 52.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = reportData.reportTitleHi,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = reportData.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PreviewStatBadge(
                                        label = "उपस्थित",
                                        value = "${reportData.presentCount} (${String.format(Locale.US, "%.0f%%", reportData.presentPercent)})",
                                        bg = EmeraldPresentContainer,
                                        fg = OnEmeraldPresentContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PreviewStatBadge(
                                        label = "अनुपस्थित",
                                        value = "${reportData.absentCount}",
                                        bg = CrimsonAbsentContainer,
                                        fg = OnCrimsonAbsentContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PreviewStatBadge(
                                        label = "अवकाश / अपूर्ण",
                                        value = "${reportData.leaveCount} / ${reportData.notMarkedCount}",
                                        bg = SaffronContainer,
                                        fg = SaffronGold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (reportData.rows.isNotEmpty()) {
                                    HorizontalDivider()
                                    Text(
                                        text = "प्रिंट प्रीव्यू (प्रथम ${minOf(5, reportData.rows.size)} प्रविष्टियां):",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    reportData.rows.take(5).forEach { row ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${row.serialNo}. [${row.className}-${row.section}] ${row.studentName} (Roll ${row.rollNo})",
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            val statusColor = when (row.status) {
                                                AttendanceStatus.PRESENT.name -> EmeraldPresent
                                                AttendanceStatus.ABSENT.name -> CrimsonAbsent
                                                AttendanceStatus.LEAVE.name -> SaffronGold
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Text(
                                                text = row.statusHindiLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = statusColor
                                            )
                                        }
                                    }
                                    if (reportData.rows.size > 5) {
                                        Text(
                                            text = "+ ${reportData.rows.size - 5} और प्रविष्टियां PDF / Print में शामिल हैं",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "चयनित फ़िल्टर के लिए कोई विद्यार्थी रिकॉर्ड नहीं मिला।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CrimsonAbsent
                                    )
                                }
                            }
                        }
                    }

                    // 5. Direct Print & Printable Export Action Buttons
                    val hasRows = reportData.rows.isNotEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onExecuteAction(reportData, PrintableOutputAction.PRINT_DIRECT) },
                            enabled = hasRows,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("print_attendance_direct_button")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("सीधे प्रिंट करें / Save as PDF (Print Dialog)")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onExecuteAction(reportData, PrintableOutputAction.PDF_PREVIEW_SHARE) },
                                enabled = hasRows,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_printable_pdf_share")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PDF खोलें / शेयर", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { onExecuteAction(reportData, PrintableOutputAction.SAVE_PDF) },
                                enabled = hasRows,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_printable_pdf_save")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PDF सेव करें", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onExecuteAction(reportData, PrintableOutputAction.HTML_PRINT_SHEET) },
                                enabled = hasRows,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_printable_html_button")
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("HTML प्रिंट शीट", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onExecuteAction(reportData, PrintableOutputAction.CSV_EXPORT) },
                                enabled = hasRows,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_printable_csv_button")
                            ) {
                                Icon(Icons.Default.TableRows, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV (Excel)", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewStatBadge(
    label: String,
    value: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1
            )
        }
    }
}
