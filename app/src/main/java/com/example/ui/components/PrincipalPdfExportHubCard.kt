package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.OverallAttendanceSummary
import com.example.data.model.Student

/**
 * Dedicated Principal PDF Export & External Sharing Hub.
 * Enables 1-tap generation and external sharing (WhatsApp, Gmail, Drive, Telegram, etc.)
 * or device saving (Android SAF) for:
 * - Daily School Attendance Summary PDF
 * - 7-Day Weekly Attendance Summary PDF
 * - Monthly 1-31 Attendance Register PDF
 * - Class-wise / Full School Student Report PDF
 * - Individual Student Comprehensive Report Card PDF (via searchable picker)
 */
@Composable
fun PrincipalPdfExportHubCard(
    students: List<Student>,
    attendanceSummary: OverallAttendanceSummary,
    canExportReports: Boolean,
    onExportDailyAttendancePdf: (saveToDevice: Boolean) -> Unit,
    onExportWeeklyAttendancePdf: (saveToDevice: Boolean) -> Unit,
    onOpenMonthlyAttendancePdfExport: () -> Unit,
    onExportStudentRosterPdf: (title: String, slug: String, list: List<Student>, saveToDevice: Boolean) -> Unit,
    onExportIndividualStudentPdf: (student: Student, saveToDevice: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val availableClasses = remember(students) {
        students.map { it.className.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedWith(compareBy<String> { it.toIntOrNull() ?: 99 }.thenBy { it })
    }
    var selectedClassFilter by remember { mutableStateOf<String?>(null) }
    var showStudentPickerDialog by remember { mutableStateOf(false) }

    val filteredStudents = remember(students, selectedClassFilter) {
        if (selectedClassFilter == null) students
        else students.filter { it.className.equals(selectedClassFilter, ignoreCase = true) }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("principal_pdf_export_hub_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Hero Header Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "PDF Export Center",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "प्राचार्य PDF रिपोर्ट एवं शेयर केंद्र",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = "Principal PDF Export & External Share (Attendance & Student Reports)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // SECTION A: Attendance Data PDF Exports
                Text(
                    text = "1. उपस्थिति डेटा PDF (Attendance Data PDFs)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                // Daily Attendance Summary PDF
                PdfActionRowCard(
                    title = "दैनिक उपस्थिति सारांश PDF (${attendanceSummary.dateIso})",
                    subtitle = "कक्षावार उपस्थित/अनुपस्थित प्रतिशत, KPI कार्ड व प्राचार्य हस्ताक्षर",
                    enabled = canExportReports && attendanceSummary.totalSectionsCount > 0,
                    shareTestTag = "pdf_hub_share_daily_attendance",
                    saveTestTag = "pdf_hub_save_daily_attendance",
                    onShareClick = { onExportDailyAttendancePdf(false) },
                    onSaveClick = { onExportDailyAttendancePdf(true) }
                )

                // 7-Day Weekly Attendance Summary PDF
                PdfActionRowCard(
                    title = "साप्ताहिक उपस्थिति सारांश PDF (7-Day Weekly PDF)",
                    subtitle = "पिछले 7 दिनों का विद्यालय उपस्थिति ग्राफ, औसत % व दिवसवार तालिका",
                    enabled = canExportReports && students.isNotEmpty(),
                    shareTestTag = "pdf_hub_share_weekly_attendance",
                    saveTestTag = "pdf_hub_save_weekly_attendance",
                    onShareClick = { onExportWeeklyAttendancePdf(false) },
                    onSaveClick = { onExportWeeklyAttendancePdf(true) }
                )

                // Monthly Register PDF shortcut
                OutlinedButton(
                    onClick = onOpenMonthlyAttendancePdfExport,
                    enabled = canExportReports && students.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("pdf_hub_open_monthly_register")
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("मासिक उपस्थिति रजिस्टर PDF (1–31 कैलेंडर मैट्रिक्स)")
                }

                HorizontalDivider()

                // SECTION B: Student Reports PDF Exports
                Text(
                    text = "2. विद्यार्थी रिपोर्ट PDF (Student Reports PDFs)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                // Class Filter Chips for Student Roster Report PDF
                if (availableClasses.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedClassFilter == null,
                            onClick = { selectedClassFilter = null },
                            label = { Text("सभी कक्षाएँ (${students.size})") },
                            modifier = Modifier.testTag("pdf_hub_class_chip_all")
                        )
                        availableClasses.forEach { cls ->
                            val count = students.count { it.className.equals(cls, ignoreCase = true) }
                            FilterChip(
                                selected = selectedClassFilter == cls,
                                onClick = { selectedClassFilter = if (selectedClassFilter == cls) null else cls },
                                label = { Text("कक्षा $cls ($count)") },
                                modifier = Modifier.testTag("pdf_hub_class_chip_$cls")
                            )
                        }
                    }
                }

                val rosterTitle = if (selectedClassFilter == null) {
                    "संपूर्ण विद्यालय विद्यार्थी रिपोर्ट (All Students)"
                } else {
                    "कक्षा $selectedClassFilter विद्यार्थी रिपोर्ट (Class $selectedClassFilter)"
                }
                val rosterSlug = if (selectedClassFilter == null) {
                    "All_Students_Report"
                } else {
                    "Class_${selectedClassFilter}_Student_Report"
                }

                PdfActionRowCard(
                    title = "$rosterTitle (${filteredStudents.size})",
                    subtitle = "स्कॉलर नं., माता-पिता, मोबाइल, आधार, समग्र, APAAR, UDISE+ व बस रूट",
                    enabled = canExportReports && filteredStudents.isNotEmpty(),
                    shareTestTag = "pdf_hub_share_student_roster",
                    saveTestTag = "pdf_hub_save_student_roster",
                    onShareClick = {
                        onExportStudentRosterPdf(rosterTitle, rosterSlug, filteredStudents, false)
                    },
                    onSaveClick = {
                        onExportStudentRosterPdf(rosterTitle, rosterSlug, filteredStudents, true)
                    }
                )

                // Individual Student Comprehensive Report Card PDF Picker
                Button(
                    onClick = { showStudentPickerDialog = true },
                    enabled = canExportReports && students.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("pdf_hub_open_individual_student_picker")
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "व्यक्तिगत विद्यार्थी रिपोर्ट कार्ड PDF चुनें व शेयर करें",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showStudentPickerDialog) {
        IndividualStudentPdfPickerDialog(
            students = students,
            onSharePdf = { student ->
                showStudentPickerDialog = false
                onExportIndividualStudentPdf(student, false)
            },
            onSavePdf = { student ->
                showStudentPickerDialog = false
                onExportIndividualStudentPdf(student, true)
            },
            onDismiss = { showStudentPickerDialog = false }
        )
    }
}

@Composable
private fun PdfActionRowCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    shareTestTag: String,
    saveTestTag: String,
    onShareClick: () -> Unit,
    onSaveClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onShareClick,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp)
                        .testTag(shareTestTag)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF शेयर करें", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onSaveClick,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(saveTestTag)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("सेव PDF", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun IndividualStudentPdfPickerDialog(
    students: List<Student>,
    onSharePdf: (Student) -> Unit,
    onSavePdf: (Student) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(students, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) students.take(40)
        else students.filter {
            it.name.lowercase().contains(q) ||
                it.fatherName.lowercase().contains(q) ||
                it.scholarNo.lowercase().contains(q) ||
                it.rollNo.lowercase().contains(q) ||
                "${it.className}-${it.section}".lowercase().contains(q)
        }.take(40)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(
                "व्यक्तिगत विद्यार्थी रिपोर्ट PDF चुनें",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("नाम, स्कॉलर नं. या कक्षा (उदा. 9-A) खोजें...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_pdf_picker_search")
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = "कोई मिलता-जुलता विद्यार्थी नहीं मिला।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id.ifBlank { "${it.name}_${it.rollNo}" } }) { student ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSharePdf(student) }
                                    .testTag("student_pdf_picker_row_${student.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = student.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "कक्षा ${student.className}-${student.section} • पिता: ${student.fatherName.ifBlank { "-" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onSharePdf(student) },
                                        modifier = Modifier.testTag("student_pdf_share_${student.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Share,
                                            contentDescription = "PDF शेयर करें",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { onSavePdf(student) },
                                        modifier = Modifier.testTag("student_pdf_save_${student.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Download,
                                            contentDescription = "PDF सेव करें",
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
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
