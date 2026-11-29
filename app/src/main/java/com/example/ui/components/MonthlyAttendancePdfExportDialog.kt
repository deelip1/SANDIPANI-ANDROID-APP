package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AttendanceRecord
import com.example.data.model.Student
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.MonthlyAttendanceChartHelper
import com.example.util.MonthlyAttendancePdfHelper
import com.example.util.MonthlyPdfExportAction
import com.example.util.MonthlyPdfReportData
import java.util.Calendar
import java.util.Locale

/**
 * Interactive Monthly Attendance PDF Export Studio dialog for Teachers & Administrators.
 * Allows picking any Month/Year and Class/Section (respecting the caller's role-scoped student list),
 * previews live Firestore monthly totals, and lets users Download (SAF), Share, or Preview the A4 PDF.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlyAttendancePdfExportDialog(
    schoolNameHi: String,
    academicSession: String,
    generatedByName: String,
    initialYear: Int,
    initialMonthZeroBased: Int,
    initialClass: String? = null,
    initialSection: String? = null,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    onDismiss: () -> Unit,
    onExportMonthlyPdf: (data: MonthlyPdfReportData, action: MonthlyPdfExportAction) -> Unit
) {
    var selectedYear by remember(initialYear) { mutableIntStateOf(initialYear) }
    var selectedMonth by remember(initialMonthZeroBased) { mutableIntStateOf(initialMonthZeroBased.coerceIn(0, 11)) }

    val availableClasses = remember(students) {
        students.map { it.className.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedWith(compareBy({ it.toIntOrNull() ?: 999 }, { it }))
    }

    var selectedClass by remember(initialClass, availableClasses) {
        mutableStateOf(
            initialClass?.takeIf { cls ->
                cls.isNotBlank() && availableClasses.any { it.equals(cls, ignoreCase = true) }
            }
        )
    }

    val availableSections = remember(students, selectedClass) {
        if (selectedClass == null) {
            emptyList()
        } else {
            students.filter { it.className.equals(selectedClass, ignoreCase = true) }
                .map { it.section.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
        }
    }

    var selectedSection by remember(initialSection, selectedClass, availableSections) {
        mutableStateOf(
            if (selectedClass == null) {
                null
            } else {
                initialSection?.takeIf { sec ->
                    sec.isNotBlank() && availableSections.any { it.equals(sec, ignoreCase = true) }
                }
            }
        )
    }

    val previewData = remember(
        schoolNameHi,
        academicSession,
        generatedByName,
        selectedYear,
        selectedMonth,
        selectedClass,
        selectedSection,
        students,
        attendanceRecords
    ) {
        MonthlyAttendancePdfHelper.buildMonthlyPdfData(
            schoolNameHi = schoolNameHi,
            academicSession = academicSession,
            year = selectedYear,
            monthZeroBased = selectedMonth,
            students = students,
            attendanceRecords = attendanceRecords,
            classNameFilter = selectedClass,
            sectionFilter = selectedSection,
            generatedByName = generatedByName
        )
    }

    val currentCal = remember { Calendar.getInstance() }
    val isCurrentMonth = selectedYear == currentCal.get(Calendar.YEAR) &&
        selectedMonth == currentCal.get(Calendar.MONTH)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .testTag("monthly_attendance_pdf_dialog"),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "मासिक PDF एक्सपोर्ट",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "मासिक उपस्थिति PDF रिपोर्ट",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Monthly Attendance Register PDF (A4 Landscape • 1–31 Days)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("monthly_pdf_dialog_close")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "बंद करें")
                    }
                }

                HorizontalDivider()

                // 1. Month & Year Selector
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val (ny, nm) = MonthlyAttendanceChartHelper.shiftYearMonth(selectedYear, selectedMonth, -1)
                                selectedYear = ny
                                selectedMonth = nm
                            },
                            modifier = Modifier.testTag("monthly_pdf_prev_month")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "पिछला माह")
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = previewData.monthDisplayLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("monthly_pdf_selected_month_label")
                                )
                            }
                            if (!isCurrentMonth) {
                                TextButton(
                                    onClick = {
                                        selectedYear = currentCal.get(Calendar.YEAR)
                                        selectedMonth = currentCal.get(Calendar.MONTH)
                                    },
                                    modifier = Modifier.testTag("monthly_pdf_current_month_btn")
                                ) {
                                    Text("वर्तमान माह पर लौटें", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                val (ny, nm) = MonthlyAttendanceChartHelper.shiftYearMonth(selectedYear, selectedMonth, 1)
                                selectedYear = ny
                                selectedMonth = nm
                            },
                            modifier = Modifier.testTag("monthly_pdf_next_month")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "अगला माह")
                        }
                    }
                }

                // 2. Class Filter Chips
                if (availableClasses.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "कक्षा चुनें (Class Scope)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedClass == null,
                                onClick = {
                                    selectedClass = null
                                    selectedSection = null
                                },
                                label = { Text("सभी कक्षाएं (All)") },
                                modifier = Modifier.testTag("monthly_pdf_class_all")
                            )
                            availableClasses.forEach { cls ->
                                FilterChip(
                                    selected = selectedClass.equals(cls, ignoreCase = true),
                                    onClick = {
                                        selectedClass = cls
                                        selectedSection = null
                                    },
                                    label = { Text("कक्षा $cls") },
                                    modifier = Modifier.testTag("monthly_pdf_class_$cls")
                                )
                            }
                        }
                    }
                }

                // 3. Section Filter Chips (when a specific class is picked and has sections)
                if (selectedClass != null && availableSections.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "सेक्शन चुनें (Section)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedSection == null,
                                onClick = { selectedSection = null },
                                label = { Text("सभी सेक्शन") },
                                modifier = Modifier.testTag("monthly_pdf_section_all")
                            )
                            availableSections.forEach { sec ->
                                FilterChip(
                                    selected = selectedSection.equals(sec, ignoreCase = true),
                                    onClick = { selectedSection = sec },
                                    label = { Text("सेक्शन $sec") },
                                    modifier = Modifier.testTag("monthly_pdf_section_$sec")
                                )
                            }
                        }
                    }
                }

                // 4. Live Monthly Summary Preview Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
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
                            Text(
                                text = "रिपोर्ट प्रीव्यू (${previewData.scopeLabel})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${previewData.totalStudentsCount} छात्र",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PreviewStatPill(
                                label = "दर्ज दिवस",
                                value = "${previewData.recordedDaysCount}/${previewData.daysInMonth}",
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            PreviewStatPill(
                                label = "औसत %",
                                value = if (previewData.hasAnyAttendanceData) {
                                    String.format(Locale.US, "%.1f%%", previewData.averageAttendancePercent)
                                } else "—",
                                containerColor = EmeraldPresentContainer,
                                contentColor = EmeraldPresent,
                                modifier = Modifier.weight(1f)
                            )
                            PreviewStatPill(
                                label = "उप./अनु.",
                                value = "${previewData.totalPresentSum}/${previewData.totalAbsentSum}",
                                containerColor = CrimsonAbsentContainer,
                                contentColor = CrimsonAbsent,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!previewData.hasAnyAttendanceData) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SaffronContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${previewData.monthDisplayLabel} में अभी कोई उपस्थिति दर्ज नहीं है। आप फिर भी खाली मासिक उपस्थिति रजिस्टर PDF डाउनलोड या शेयर कर सकते हैं।",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SaffronGold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "PDF में शामिल: विद्यालय मोहर/शीर्षक, 1 से ${previewData.daysInMonth} तारीख तक छात्रवार P/A/L रजिस्टर, कुल P/A/L/%, कक्षावार व तिथिवार सारांश और प्राचार्य हस्ताक्षर ब्लॉक।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 5. Primary Action Buttons (Download, Share, Preview)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onExportMonthlyPdf(previewData, MonthlyPdfExportAction.DOWNLOAD_TO_DEVICE) },
                        enabled = previewData.totalStudentsCount > 0,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("monthly_pdf_download_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "PDF डाउनलोड / सेव करें (Download PDF)",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onExportMonthlyPdf(previewData, MonthlyPdfExportAction.SHARE) },
                            enabled = previewData.totalStudentsCount > 0,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("monthly_pdf_share_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("शेयर करें (Share)", fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = { onExportMonthlyPdf(previewData, MonthlyPdfExportAction.PREVIEW) },
                            enabled = previewData.totalStudentsCount > 0,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("monthly_pdf_preview_btn")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("प्रीव्यू देखें (View)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewStatPill(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
