package com.example.ui.screens.rubric

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AssessmentRubricDoc
import com.example.data.model.AttendanceRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.LearningOutcomeDoc
import com.example.data.model.MpBoardAssessmentType
import com.example.data.model.MpBoardGradeBand
import com.example.data.model.RubricCriterion
import com.example.ui.components.ArchivedExamDisplayRow
import com.example.ui.components.ArchivedExamsSectionCard
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.model.StudentRubricEvaluationDoc
import com.example.util.DynamicRbacEngine
import com.example.util.ExportedArtifact
import com.example.util.MpBoardRubricEngine
import com.example.util.REPORT_EXPORT_DENIED_MESSAGE
import com.example.util.ReportOutputAction
import com.example.util.RubricReportExportManager

/**
 * Tab 2: Reports, Holistic Progress Cards & Remedial Action List
 * Strictly enforces dynamic live permissions (`rubric.view_reports`, `rubric.print_export`, `reports.*`)
 * managed by Super Admin — ZERO hardcoded role blocks!
 */
@Composable
fun RubricReportsTab(
    settings: SchoolSettings,
    permissions: EffectivePermissions,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    learningOutcomes: List<LearningOutcomeDoc>,
    evaluationSheets: List<StudentRubricEvaluationDoc>,
    onSharePdfArtifact: (ExportedArtifact) -> Unit,
    onShareCsvArtifact: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    onLogDeniedExport: (actionLabel: String, reportTitle: String) -> Unit,
    resolvedAccess: com.example.util.ResolvedExamAccess? = null
) {
    val context = LocalContext.current

    val distinctSections = remember(evaluationSheets, students) {
        (evaluationSheets.map { it.section.trim().ifBlank { "A" }.uppercase() } +
            students.map { it.section.trim().ifBlank { "A" }.uppercase() })
            .distinct()
            .sorted()
    }
    var selectedSectionScope by remember(distinctSections) {
        mutableStateOf(if (distinctSections.size >= 2) "ALL_MY_SECTIONS" else distinctSections.firstOrNull() ?: "ALL_MY_SECTIONS")
    }
    val scopedStudents = remember(students, selectedSectionScope) {
        if (selectedSectionScope == "ALL_MY_SECTIONS") students
        else students.filter { it.section.trim().ifBlank { "A" }.equals(selectedSectionScope, ignoreCase = true) }
    }
    val scopedSheets = remember(evaluationSheets, selectedSectionScope) {
        if (selectedSectionScope == "ALL_MY_SECTIONS") evaluationSheets
        else evaluationSheets.filter { it.section.trim().ifBlank { "A" }.equals(selectedSectionScope, ignoreCase = true) }
    }

    val analytics = remember(scopedSheets, learningOutcomes) {
        MpBoardRubricEngine.computeSchoolAnalytics(scopedSheets, learningOutcomes)
    }

    var selectedStudentId by remember(scopedStudents) { mutableStateOf(scopedStudents.firstOrNull()?.id.orEmpty()) }
    var selectedSheetId by remember(scopedSheets) { mutableStateOf(scopedSheets.firstOrNull()?.id.orEmpty()) }
    val selectedStudent = remember(scopedStudents, selectedStudentId) {
        scopedStudents.firstOrNull { it.id == selectedStudentId } ?: scopedStudents.firstOrNull()
    }
    val selectedSheet = remember(scopedSheets, selectedSheetId) {
        scopedSheets.firstOrNull { it.id == selectedSheetId } ?: scopedSheets.firstOrNull()
    }

    fun guardAndRun(action: ReportOutputAction, title: String, block: () -> Unit) {
        val check = DynamicRbacEngine.authorizeRubricReportOutput(permissions, action)
        if (check.isFailure) {
            onLogDeniedExport(action.name, title)
            onShowMessage(REPORT_EXPORT_DENIED_MESSAGE)
        } else {
            block()
        }
    }

    val canView = DynamicRbacEngine.authorizeRubricReportOutput(permissions, ReportOutputAction.VIEW).isSuccess
    if (!canView) {
        BoxedNoticeCard("आपके खाते के लिए रुब्रिक रिपोर्ट देखने (rubric.view_reports) की अनुमति बंद है।")
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (distinctSections.size >= 2) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "रिपोर्ट सेक्शन दायरा (Report Section Scope)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedSectionScope == "ALL_MY_SECTIONS",
                                    onClick = { selectedSectionScope = "ALL_MY_SECTIONS" },
                                    label = {
                                        Text(
                                            if (resolvedAccess?.hasSchoolWideAccess == true) "सभी सेक्शन (${distinctSections.size})"
                                            else "सभी मेरे सेक्शन (${distinctSections.size})"
                                        )
                                    },
                                    modifier = Modifier.testTag("rubric_reports_all_my_sections_chip")
                                )
                            }
                            items(distinctSections) { sec ->
                                FilterChip(
                                    selected = selectedSectionScope == sec,
                                    onClick = { selectedSectionScope = sec },
                                    label = { Text("सेक्शन $sec") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1. Individual Student Holistic Progress & Rubric Report Card (A4 Portrait)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "1. विद्यार्थी समग्र प्रगति एवं रुब्रिक कार्ड (A4 Portrait)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(scopedStudents.take(40), key = { it.id }) { st ->
                            FilterChip(
                                selected = selectedStudent?.id == st.id,
                                onClick = { selectedStudentId = st.id },
                                label = { Text("${st.name} (${st.className}-${st.section})") }
                            )
                        }
                    }

                    if (selectedStudent != null) {
                        val card = remember(selectedStudent, scopedSheets, attendanceRecords, settings) {
                            MpBoardRubricEngine.buildStudentHolisticCard(
                                student = selectedStudent,
                                academicYear = settings.academicSession.ifBlank { "2026-27" },
                                sheets = scopedSheets,
                                attendanceRecords = attendanceRecords,
                                gradingBands = settings.parsedMpBoardGradingBands
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${card.student.name} · कक्षा ${card.student.className}-${card.student.section}",
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "उपस्थिति: ${card.attendancePercent}% (${card.presentDays}/${card.totalAttendanceDays}) · समग्र ग्रेड: ${card.overallGrade} (${card.overallAveragePercent}%) · ${card.overallLevel.shortBadge}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "प्राप्त LO: ${card.totalAchievedLos.joinToString(", ").ifBlank { "-" }} | लंबित LO: ${card.totalPendingLos.joinToString(", ").ifBlank { "शून्य" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    guardAndRun(ReportOutputAction.EXPORT_PDF, "Holistic_Progress_Card_${card.student.name}") {
                                        RubricReportExportManager.generateStudentHolisticProgressCardPdf(context, card)
                                            .onSuccess(onSharePdfArtifact)
                                            .onFailure { onShowMessage(it.localizedMessage ?: "PDF त्रुटि") }
                                    }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("holistic_card_pdf_btn")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PDF डाउनलोड")
                            }
                            OutlinedButton(
                                onClick = {
                                    guardAndRun(ReportOutputAction.PRINT, "Holistic_Progress_Card_${card.student.name}") {
                                        RubricReportExportManager.generateStudentHolisticProgressCardPdf(context, card)
                                            .onSuccess { art ->
                                                RubricReportExportManager.printPdfArtifact(context, art, landscape = false)
                                                    .onFailure { onShowMessage(it.localizedMessage ?: "प्रिंट त्रुटि") }
                                            }
                                            .onFailure { onShowMessage(it.localizedMessage ?: "PDF त्रुटि") }
                                    }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("holistic_card_print_btn")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("प्रिंट (A4)")
                            }
                        }
                    }
                }
            }
        }

        // 2. Class-Wise LO Mastery Matrix (A4 Landscape PDF + Excel CSV)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "2. कक्षा LO दक्षता मैट्रिक्स रिपोर्ट (A4 Landscape + Excel CSV)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (scopedSheets.isEmpty()) {
                        Text("अभी तक कोई रुब्रिक मूल्यांकन शीट उपलब्ध नहीं है।", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(scopedSheets, key = { it.id }) { sheet ->
                                FilterChip(
                                    selected = selectedSheet?.id == sheet.id,
                                    onClick = { selectedSheetId = sheet.id },
                                    label = { Text("${sheet.className}-${sheet.section} ${sheet.subject}") }
                                )
                            }
                        }

                        selectedSheet?.let { sheet ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        guardAndRun(ReportOutputAction.EXPORT_PDF, "Class_LO_Matrix_${sheet.className}${sheet.section}") {
                                            RubricReportExportManager.generateClassLoMatrixLandscapePdf(context, sheet, analytics)
                                                .onSuccess(onSharePdfArtifact)
                                                .onFailure { onShowMessage(it.localizedMessage ?: "PDF त्रुटि") }
                                        }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("lo_matrix_pdf_btn")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF (A4)")
                                }
                                OutlinedButton(
                                    onClick = {
                                        guardAndRun(ReportOutputAction.PRINT, "Class_LO_Matrix_${sheet.className}${sheet.section}") {
                                            RubricReportExportManager.generateClassLoMatrixLandscapePdf(context, sheet, analytics)
                                                .onSuccess { art ->
                                                    RubricReportExportManager.printPdfArtifact(context, art, landscape = true)
                                                        .onFailure { onShowMessage(it.localizedMessage ?: "प्रिंट त्रुटि") }
                                                }
                                        }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("lo_matrix_print_btn")
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("प्रिंट")
                                }
                                OutlinedButton(
                                    onClick = {
                                        guardAndRun(ReportOutputAction.EXPORT_EXCEL, "LO_Mastery_${sheet.className}${sheet.section}") {
                                            RubricReportExportManager.generateClassLoMasteryExcelCsv(context, sheet)
                                                .onSuccess(onShareCsvArtifact)
                                                .onFailure { onShowMessage(it.localizedMessage ?: "CSV त्रुटि") }
                                        }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("lo_matrix_csv_btn")
                                ) {
                                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Excel CSV")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Remedial Action List grouped by Weak LO Codes
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Color(0xFFFCA5A5))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "3. उपचारात्मक शिक्षण सूची (Remedial Action List — Weak LO Wise)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF991B1B)
                    )
                    if (analytics.remedialByLo.isEmpty()) {
                        Text(
                            text = "वर्तमान में कोई कमज़ोर LO उपचारात्मक सूची लंबित नहीं है।",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF166534)
                        )
                    } else {
                        analytics.remedialByLo.forEach { (loCode, weakList) ->
                            Surface(
                                color = Color(0xFFFEF2F2),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "$loCode · ${weakList.size} विद्यार्थियों को उपचारात्मक सहयोग आवश्यक",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFB91C1C)
                                    )
                                    weakList.take(10).forEach { w ->
                                        Text(
                                            text = "• ${w.studentName} (${w.className}-${w.section}, ${w.subject}) — ${w.mpBoardGrade} / ${w.overallLevel.shortBadge}",
                                            style = MaterialTheme.typography.bodySmall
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

/**
 * Tab 3: Bilingual LO Library, Analytic Rubric Builder & Super Admin MP Board Grading Scale Editor.
 */
@Composable
fun RubricBuilderAndLoLibraryTab(
    settings: SchoolSettings,
    permissions: EffectivePermissions,
    learningOutcomes: List<LearningOutcomeDoc>,
    rubrics: List<AssessmentRubricDoc>,
    isBusy: Boolean,
    onSaveLo: (LearningOutcomeDoc) -> Unit,
    onDeleteLo: (String) -> Unit,
    onSaveRubric: (AssessmentRubricDoc) -> Unit,
    onSaveGradingBands: (List<MpBoardGradeBand>) -> Unit,
    canDeleteRubrics: Boolean = permissions.canCreateEditRubrics || permissions.isSuperAdminOwner,
    isSuperAdmin: Boolean = permissions.isSuperAdminOwner,
    archivedRubrics: List<AssessmentRubricDoc> = emptyList(),
    onRequestDeleteRubric: (AssessmentRubricDoc) -> Unit = {},
    onRestoreRubric: (AssessmentRubricDoc) -> Unit = {},
    onRequestPermanentDeleteRubric: (AssessmentRubricDoc) -> Unit = {}
) {
    var showAddLoDialog by remember { mutableStateOf(false) }
    var showAddRubricDialog by remember { mutableStateOf(false) }
    var editingBands by remember(settings.parsedMpBoardGradingBands) {
        mutableStateOf(settings.parsedMpBoardGradingBands)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. LO Library Header + Add Button
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("RSKMP लर्निंग आउटकम (LO) लाइब्रेरी", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("कुल ${learningOutcomes.size} द्विभाषी LO (Classes 6–8 प्री-लोडेड + कस्टम)", style = MaterialTheme.typography.labelSmall)
                        }
                        if (permissions.canCreateEditRubrics || permissions.isSuperAdminOwner) {
                            Button(
                                onClick = { showAddLoDialog = true },
                                modifier = Modifier.heightIn(min = 44.dp).testTag("add_lo_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("नया LO")
                            }
                        }
                    }

                    learningOutcomes.take(18).forEach { lo ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${lo.loCode} · कक्षा ${lo.className} · ${lo.subject}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(lo.descriptionHi, style = MaterialTheme.typography.bodySmall)
                                    Text(lo.descriptionEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (!lo.isBuiltInSample && (permissions.canCreateEditRubrics || permissions.isSuperAdminOwner)) {
                                    IconButton(onClick = { onDeleteLo(lo.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "LO हटाएँ", tint = Color(0xFFDC2626))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Analytic Rubric Builder
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("एनालिटिक रुब्रिक बिल्डर (Rubric Builder)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("कुल ${rubrics.size} सक्रिय रुब्रिक टेम्पलेट", style = MaterialTheme.typography.labelSmall)
                        }
                        if (permissions.canCreateEditRubrics || permissions.isSuperAdminOwner) {
                            Button(
                                onClick = { showAddRubricDialog = true },
                                modifier = Modifier.heightIn(min = 44.dp).testTag("add_rubric_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("नया रुब्रिक")
                            }
                        }
                    }
                    rubrics.take(20).forEach { r ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(r.titleHi.ifBlank { r.titleEn }, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "कक्षा ${r.className} · ${r.subject} · ${r.parsedCriteria.size} मानदंड · पूर्णांक ${r.maxTotalMarks} · LOs: ${r.mappedLoCodes.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!r.isBuiltInSample && canDeleteRubrics) {
                                    IconButton(
                                        onClick = { onRequestDeleteRubric(r) },
                                        modifier = Modifier.testTag("rubric_delete_${r.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "रुब्रिक हटाएँ / आर्काइव करें",
                                            tint = Color(0xFFDC2626)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (archivedRubrics.isNotEmpty() && canDeleteRubrics) {
            item(key = "archived_rubrics_section") {
                val rows = remember(archivedRubrics) {
                    archivedRubrics.map { r ->
                        ArchivedExamDisplayRow(
                            item = r,
                            id = r.id,
                            title = r.titleHi.ifBlank { r.titleEn },
                            subtitle = "कक्षा ${r.className} · ${r.subject} · पूर्णांक ${r.maxTotalMarks}",
                            deletedByName = r.deletedByName,
                            deleteReason = r.deleteReason
                        )
                    }
                }
                ArchivedExamsSectionCard(
                    archivedItems = rows,
                    canRestore = canDeleteRubrics,
                    isSuperAdmin = isSuperAdmin,
                    onRestore = onRestoreRubric,
                    onRequestPermanentDelete = onRequestPermanentDeleteRubric
                )
            }
        }

        // 3. MP Board / RSKMP Grading Scale (Editable by Super Admin)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "MP Board / RSKMP ग्रेडिंग बैंड (A+ से E)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    editingBands.forEachIndexed { idx, band ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${band.grade} (${band.labelHi})",
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${band.minPercent.toInt()}% – ${band.maxPercent.toInt()}%",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (idx < editingBands.lastIndex) HorizontalDivider()
                    }
                    if (permissions.isSuperAdminOwner) {
                        Button(
                            onClick = { onSaveGradingBands(editingBands) },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_mp_grade_bands_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Super Admin: MP Board ग्रेड बैंड सुरक्षित करें")
                        }
                    }
                }
            }
        }
    }

    // Add Custom LO Dialog
    if (showAddLoDialog) {
        var loCode by remember { mutableStateOf("HIN-603") }
        var loClass by remember { mutableStateOf("6") }
        var loSubject by remember { mutableStateOf("Hindi") }
        var loDescHi by remember { mutableStateOf("") }
        var loDescEn by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddLoDialog = false },
            title = { Text("नया लर्निंग आउटकम (LO) जोड़ें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = loCode, onValueChange = { loCode = it }, label = { Text("LO कोड (उदा. MAT-706)") }, singleLine = true)
                    OutlinedTextField(value = loClass, onValueChange = { loClass = it }, label = { Text("कक्षा (उदा. 6, 7, 8)") }, singleLine = true)
                    OutlinedTextField(value = loSubject, onValueChange = { loSubject = it }, label = { Text("विषय (Hindi / Maths / Science)") }, singleLine = true)
                    OutlinedTextField(value = loDescHi, onValueChange = { loDescHi = it }, label = { Text("हिन्दी विवरण") })
                    OutlinedTextField(value = loDescEn, onValueChange = { loDescEn = it }, label = { Text("English Description") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveLo(
                            LearningOutcomeDoc(
                                loCode = loCode.trim().uppercase(),
                                className = loClass.trim(),
                                subject = loSubject.trim(),
                                descriptionHi = loDescHi.trim(),
                                descriptionEn = loDescEn.trim(),
                                active = true
                            )
                        )
                        showAddLoDialog = false
                    },
                    enabled = loCode.trim().length >= 2 && (loDescHi.isNotBlank() || loDescEn.isNotBlank())
                ) { Text("सुरक्षित करें") }
            },
            dismissButton = { TextButton(onClick = { showAddLoDialog = false }) { Text("रद्द करें") } }
        )
    }

    // Add Custom Analytic Rubric Dialog
    if (showAddRubricDialog) {
        var titleHi by remember { mutableStateOf("") }
        var titleEn by remember { mutableStateOf("") }
        var cls by remember { mutableStateOf("6") }
        var subj by remember { mutableStateOf("Hindi") }
        var critTitle by remember { mutableStateOf("अवधारणात्मक समझ एवं अनुप्रयोग") }
        var loCsv by remember { mutableStateOf("HIN-601, HIN-602") }

        AlertDialog(
            onDismissRequest = { showAddRubricDialog = false },
            title = { Text("नया एनालिटिक रुब्रिक बनाएँ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = titleHi, onValueChange = { titleHi = it }, label = { Text("रुब्रिक शीर्षक (हिन्दी)") }, singleLine = true)
                    OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text("Rubric Title (English)") }, singleLine = true)
                    OutlinedTextField(value = cls, onValueChange = { cls = it }, label = { Text("कक्षा") }, singleLine = true)
                    OutlinedTextField(value = subj, onValueChange = { subj = it }, label = { Text("विषय") }, singleLine = true)
                    OutlinedTextField(value = critTitle, onValueChange = { critTitle = it }, label = { Text("प्राथमिक मानदंड (Criterion)") }, singleLine = true)
                    OutlinedTextField(value = loCsv, onValueChange = { loCsv = it }, label = { Text("मैप्ड LO कोड (कॉमा से अलग)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val codes = loCsv.split(",").map { it.trim().uppercase() }.filter { it.isNotBlank() }
                        val cList = listOf(
                            RubricCriterion(
                                criterionId = "c_custom_1",
                                titleHi = critTitle.trim(),
                                titleEn = critTitle.trim(),
                                maxMarks = 4,
                                weightagePercent = 50,
                                mappedLoCodes = codes
                            ),
                            RubricCriterion(
                                criterionId = "c_custom_2",
                                titleHi = "गतिविधि एवं प्रस्तुति",
                                titleEn = "Activity & Presentation",
                                maxMarks = 4,
                                weightagePercent = 50,
                                mappedLoCodes = codes
                            )
                        )
                        onSaveRubric(
                            AssessmentRubricDoc(
                                titleHi = titleHi.trim().ifBlank { "कक्षा $cls $subj कस्टम रुब्रिक" },
                                titleEn = titleEn.trim().ifBlank { "Class $cls $subj Custom Rubric" },
                                academicYear = settings.academicSession.ifBlank { "2026-27" },
                                wing = MpBoardRubricEngine.wingForClass(cls),
                                className = cls.trim(),
                                subject = subj.trim(),
                                assessmentType = MpBoardAssessmentType.PRATIBHA_PARV.name,
                                maxTotalMarks = cList.sumOf { it.maxMarks },
                                criteria = cList.map { it.toMap() },
                                mappedLoCodes = codes,
                                active = true
                            )
                        )
                        showAddRubricDialog = false
                    },
                    enabled = critTitle.isNotBlank()
                ) { Text("बनाएँ") }
            },
            dismissButton = { TextButton(onClick = { showAddRubricDialog = false }) { Text("रद्द करें") } }
        )
    }
}

@Composable
private fun BoxedNoticeCard(message: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(16.dp)
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
