package com.example.ui.screens.pratibha

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PRATIBHA_PARV_CLASSES
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvRemedialPlan
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetAnalysis
import com.example.data.model.PratibhaParvSheetStatus
import com.example.data.model.Student
import com.example.data.model.formatPratibhaNumber
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronGold
import com.example.util.ExportedArtifact
import com.example.util.LowAttendanceExportHelper
import com.example.util.PratibhaParvAnalyticsEngine
import com.example.util.PratibhaParvExcelExporter
import com.example.util.PratibhaParvPdfExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Tab 1: School-Level Consolidated Pratibha Parv Dashboard (Classes 3–8, subject-separated comparisons).
 */
@Composable
fun PratibhaParvConsolidatedDashboardPanel(
    schoolNameHi: String,
    academicSession: String,
    sheets: List<PratibhaParvSheet>,
    allStudents: List<Student>,
    remedialPlans: List<PratibhaParvRemedialPlan>,
    onOpenSheetExam: (String) -> Unit,
    onExportConsolidatedPdf: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    multiSectionHighlightClass: String = "",
    multiSectionHighlightSubject: String = "",
    multiSectionCombinedSections: List<String> = emptyList()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var filterClass by remember { mutableStateOf("") }
    var filterSection by remember { mutableStateOf("") }
    var filterSubject by remember { mutableStateOf("") }
    var filterTeacher by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf("") }
    var combinedOnlyMode by remember { mutableStateOf(false) }

    val availableSections = remember(sheets) { sheets.map { it.section }.filter { it.isNotBlank() }.distinct().sorted() }
    val availableSubjects = remember(sheets) { sheets.map { it.subjectName }.filter { it.isNotBlank() }.distinct().sorted() }
    val availableTeachers = remember(sheets) { sheets.map { it.teacherName }.filter { it.isNotBlank() }.distinct().sorted() }

    val filteredSheets = remember(
        sheets, filterClass, filterSection, filterSubject, filterTeacher, filterStatus,
        combinedOnlyMode, multiSectionHighlightClass, multiSectionHighlightSubject, multiSectionCombinedSections
    ) {
        if (combinedOnlyMode && multiSectionCombinedSections.size >= 2) {
            val secSet = multiSectionCombinedSections.map { it.trim().uppercase() }.toSet()
            sheets.filter { s ->
                s.className.trim().equals(multiSectionHighlightClass.trim(), ignoreCase = true) &&
                    com.example.util.ExamTeacherAccessResolver.subjectsMatch(s.subjectName, multiSectionHighlightSubject) &&
                    s.section.trim().ifBlank { "A" }.uppercase() in secSet
            }
        } else {
            sheets.filter { s ->
                (filterClass.isBlank() || s.className.equals(filterClass, ignoreCase = true)) &&
                    (filterSection.isBlank() || s.section.equals(filterSection, ignoreCase = true)) &&
                    (filterSubject.isBlank() || s.subjectName.equals(filterSubject, ignoreCase = true)) &&
                    (filterTeacher.isBlank() || s.teacherName.equals(filterTeacher, ignoreCase = true)) &&
                    (filterStatus.isBlank() || s.status.equals(filterStatus, ignoreCase = true))
            }
        }
    }

    val dashboard = remember(filteredSheets, allStudents, remedialPlans) {
        PratibhaParvAnalyticsEngine.buildConsolidatedDashboard(filteredSheets, allStudents, remedialPlans)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Banner & Consolidated PDF Button
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = RoyalIndigo)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "विद्यालय स्तरीय समेकित प्रतिभा पर्व डैशबोर्ड",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "सत्र: $academicSession • कक्षा 3 से 8 • प्रत्येक विषय की पृथक विश्लेषण रिपोर्ट",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFDBEAFE)
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val res = withContext(Dispatchers.Default) {
                                        PratibhaParvPdfExporter.generateConsolidatedSchoolPdf(
                                            context = context,
                                            schoolNameHi = schoolNameHi,
                                            academicSession = academicSession,
                                            dashboard = dashboard,
                                            remedialPlans = remedialPlans
                                        )
                                    }
                                    res.onSuccess { onExportConsolidatedPdf(it) }
                                        .onFailure { onShowMessage("समेकित PDF बनाने में त्रुटि: ${it.localizedMessage}") }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = RoyalIndigo),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("समेकित स्कूल PDF", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Filters Row (Class 3–8, Section, Subject, Teacher, Status)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("फ़िल्टर (कक्षा 3–8, सेक्शन, विषय, स्थिति)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (multiSectionCombinedSections.size >= 2) {
                        item {
                            FilterChip(
                                selected = combinedOnlyMode,
                                onClick = { combinedOnlyMode = !combinedOnlyMode },
                                label = {
                                    Text(
                                        "सभी मेरे सेक्शन (${multiSectionHighlightClass}-${multiSectionCombinedSections.joinToString("/")})",
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                modifier = Modifier.testTag("pratibha_dashboard_combined_sections_chip")
                            )
                        }
                    }
                    item {
                        FilterChip(
                            selected = !combinedOnlyMode && filterClass.isBlank(),
                            onClick = { combinedOnlyMode = false; filterClass = "" },
                            label = { Text("सभी कक्षाएँ") }
                        )
                    }
                    items(PRATIBHA_PARV_CLASSES) { cls ->
                        FilterChip(
                            selected = !combinedOnlyMode && filterClass == cls,
                            onClick = { combinedOnlyMode = false; filterClass = if (filterClass == cls) "" else cls },
                            label = { Text("कक्षा $cls") }
                        )
                    }
                }
                if (availableSections.isNotEmpty() || availableSubjects.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableSections) { sec ->
                            FilterChip(selected = filterSection == sec, onClick = { filterSection = if (filterSection == sec) "" else sec }, label = { Text("से. $sec") })
                        }
                        items(availableSubjects) { sub ->
                            FilterChip(selected = filterSubject == sub, onClick = { filterSubject = if (filterSubject == sub) "" else sub }, label = { Text(sub) })
                        }
                        items(PratibhaParvSheetStatus.entries) { st ->
                            FilterChip(selected = filterStatus == st.name, onClick = { filterStatus = if (filterStatus == st.name) "" else st.name }, label = { Text(st.labelHi) })
                        }
                        items(availableTeachers) { t ->
                            FilterChip(selected = filterTeacher == t, onClick = { filterTeacher = if (filterTeacher == t) "" else t }, label = { Text(t) })
                        }
                    }
                }
            }
        }

        // KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard("कुल पत्रक", "${dashboard.totalSheets}", "अनुमोदित: ${dashboard.approvedOrPublishedSheets}", RoyalIndigo, Modifier.weight(1f))
                    KpiCard("उपस्थित (पूर्ण)", "${dashboard.totalAppearedComplete}", "दर्ज: ${dashboard.totalStudentsRegistered}", EmeraldPresent, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiCard("अनुपस्थित / अपूर्ण", "${dashboard.totalAbsent} / ${dashboard.totalIncomplete}", "पृथक गणना", CrimsonAbsent, Modifier.weight(1f))
                    KpiCard("औसत अंक / %", formatPratibhaNumber(dashboard.averageMarks), "${String.format(Locale.US, "%.1f", dashboard.averagePercentage)}%", SaffronGold, Modifier.weight(1f))
                }
            }
        }

        // Grade Distribution Visual Bars
        item {
            Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("समग्र ग्रेडवार वितरण (A+ से E)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                    val maxGradeCount = (dashboard.gradeCounts.maxOfOrNull { it.studentCount } ?: 1).coerceAtLeast(1)
                    dashboard.gradeCounts.forEach { g ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(g.grade, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(30.dp))
                            LinearProgressIndicator(
                                progress = { (g.studentCount.toFloat() / maxGradeCount.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)),
                                color = if (g.grade == "D" || g.grade == "E") CrimsonAbsent else if (g.grade.startsWith("A")) EmeraldPresent else RoyalIndigo
                            )
                            Text("${g.studentCount}", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.width(32.dp), textAlign = TextAlign.End)
                        }
                    }
                }
            }
        }

        // Class-wise & Subject-wise Separate Comparison Chart
        item {
            Text("कक्षा एवं विषयवार प्रदर्शन तुलना (विषय पृथक)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
        }
        if (dashboard.subjectStats.isEmpty()) {
            item {
                Text(
                    "चयनित फ़िल्टर के लिए अभी कोई अंक पत्रक उपलब्ध नहीं है। 'परीक्षा एवं प्रश्नपत्र' टैब से विषय परीक्षा बनाकर अंक प्रविष्टि करें।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(dashboard.subjectStats) { stat ->
                val matchingSheet = filteredSheets.firstOrNull {
                    it.className == stat.className && it.section == stat.section && it.subjectName == stat.subjectName
                }
                Card(
                    onClick = { matchingSheet?.examId?.let(onOpenSheetExam) },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("कक्षा ${stat.className}-${stat.section} • ${stat.subjectName}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("${String.format(Locale.US, "%.1f", stat.averagePercentage)}%", fontWeight = FontWeight.Bold, color = RoyalIndigo)
                        }
                        LinearProgressIndicator(
                            progress = { (stat.averagePercentage / 100.0).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = if (stat.averagePercentage < 50.0) CrimsonAbsent else if (stat.averagePercentage < 75.0) SaffronGold else EmeraldPresent
                        )
                        Text(
                            "शिक्षक: ${stat.teacherName.ifBlank { "—" }} | उपस्थित: ${stat.appearedCount}/${stat.enrolledCount} | औसत: ${formatPratibhaNumber(stat.averageMarks)}/${formatPratibhaNumber(stat.maxMarks)} | A+/A: ${stat.aPlusAndACount} | D/E: ${stat.lowGradeDAndECount} | ${stat.status.labelHi}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Remedial Summary
        item {
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = RoyalIndigoContainer.copy(alpha = 0.4f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("उपचारात्मक शिक्षण प्रगति", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                    Text(
                        "लंबित: ${dashboard.remedialPendingCount} | प्रगति पर: ${dashboard.remedialInProgressCount} | पूर्ण: ${dashboard.remedialCompletedCount} | पुनर्मूल्यांकन पूर्ण: ${dashboard.remedialReassessedCount}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

/**
 * Tab 7: Automatic 11-Report Center + Official 3-Page A4 Landscape PDF Preview/Print/Download + 7-Sheet Excel Export.
 */
@Composable
fun PratibhaParvReportsAndExportsPanel(
    schoolNameHi: String,
    exam: PratibhaParvExam?,
    sheet: PratibhaParvSheet?,
    analysis: PratibhaParvSheetAnalysis?,
    remedialPlans: List<PratibhaParvRemedialPlan>,
    onSavePdfArtifact: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    allStudents: List<Student> = emptyList(),
    allSheets: List<PratibhaParvSheet> = emptyList(),
    defaultHeadmasterName: String = "",
    combinedMultiSectionMode: Boolean = false,
    combinedSections: List<String> = emptyList(),
    onOpenPrapatra1: (() -> Unit)? = null,
    onOpenPrapatra2: (() -> Unit)? = null,
    onOpenPrapatra3: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var previewArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }
    var isGenerating by remember { mutableStateOf(false) }

    val schoolGradeSummaryReport = remember(allStudents, allSheets) {
        com.example.util.PratibhaParvSchoolGradeSummaryEngine.buildReport(allStudents, allSheets)
    }

    fun generateHeadmasterSummaryPdf(
        mode: com.example.util.PratibhaSummaryPdfMode,
        action: (ExportedArtifact) -> Unit
    ) {
        if (isGenerating) return
        scope.launch {
            isGenerating = true
            val meta = com.example.util.PratibhaSummaryPdfMeta(
                schoolName = schoolNameHi.ifBlank { com.example.data.model.SCHOOL_FULL_NAME_HI },
                headmasterName = defaultHeadmasterName
            )
            val res = withContext(Dispatchers.Default) {
                com.example.util.PratibhaParvGradeSummaryPdfExporter.generatePdf(
                    context = context,
                    meta = meta,
                    report = schoolGradeSummaryReport,
                    mode = mode
                )
            }
            isGenerating = false
            res.onSuccess(action)
                .onFailure { onShowMessage("प्रधानाध्यापक सारांश PDF त्रुटि: ${it.localizedMessage}") }
        }
    }

    val effectiveSheet = exam?.let { ex ->
        sheet ?: PratibhaParvSheet(
            examId = ex.id,
            academicSession = ex.academicSession,
            examYear = ex.examYear,
            examName = ex.examName,
            className = ex.className,
            section = ex.section,
            subjectName = ex.subjectName,
            examDateIso = ex.examDateIso,
            teacherUid = ex.teacherUid,
            teacherName = ex.teacherName,
            totalMaxMarks = ex.computedMaxMarks,
            questionsSnapshot = ex.effectiveQuestions,
            gradeBandsSnapshot = ex.effectiveGradeBands
        )
    }

    val scopedRemedial = remember(remedialPlans, exam) {
        if (exam == null) emptyList() else remedialPlans.filter {
            it.className.equals(exam.className, ignoreCase = true) &&
                it.section.equals(exam.section, ignoreCase = true) &&
                it.subjectName.equals(exam.subjectName, ignoreCase = true)
        }
    }

    fun generateOfficialPdf(action: (ExportedArtifact) -> Unit) {
        if (isGenerating || effectiveSheet == null || analysis == null) return
        scope.launch {
            isGenerating = true
            val res = withContext(Dispatchers.Default) {
                PratibhaParvPdfExporter.generateOfficialPratibhaParvPdf(
                    context = context,
                    schoolNameHi = schoolNameHi,
                    sheet = effectiveSheet,
                    analysis = analysis
                )
            }
            isGenerating = false
            res.onSuccess(action)
                .onFailure { onShowMessage("PDF बनाने में त्रुटि: ${it.localizedMessage}") }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (onOpenPrapatra1 != null) {
            item(key = "prapatra1_shortcut_card") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFDF8EE)),
                    border = BorderStroke(1.2.dp, SaffronGold.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "शैक्षिक मूल्यांकन प्रपत्र-1, 2 एवं 3 (कक्षा 6–8 आधिकारिक पैक)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF78350F)
                        )
                        Text(
                            "प्रपत्र-1 (विद्यार्थीवार 6 विषय), प्रपत्र-2 (कक्षावार व विषयवार ग्रेड सारांश — प्रपत्र-1 से लाइव संकलित), तथा प्रपत्र-3 (प्रश्नवार एवं LO विश्लेषण) प्रिंट, PDF व Excel फॉर्मूला एक्सपोर्ट।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenPrapatra1,
                            colors = ButtonDefaults.buttonColors(containerColor = SaffronGold, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().testTag("pratibha_reports_open_prapatra1_btn")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("प्रपत्र-1 खोलें (A3 प्रिंट / PDF / Excel)", fontWeight = FontWeight.Bold)
                        }
                        if (onOpenPrapatra2 != null || onOpenPrapatra3 != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (onOpenPrapatra2 != null) {
                                    OutlinedButton(
                                        onClick = onOpenPrapatra2,
                                        modifier = Modifier.weight(1f).testTag("pratibha_reports_open_prapatra2_btn")
                                    ) {
                                        Text("प्रपत्र-2 (सारांश)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                if (onOpenPrapatra3 != null) {
                                    OutlinedButton(
                                        onClick = onOpenPrapatra3,
                                        modifier = Modifier.weight(1f).testTag("pratibha_reports_open_prapatra3_btn")
                                    ) {
                                        Text("प्रपत्र-3 (प्रश्न/LO)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // 0. Uploaded Official Principal Grade Summary & Cumulative Grade Summary Formats (Classes 4–8)
        item(key = "headmaster_official_uploaded_formats") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF5F9)),
                border = BorderStroke(1.2.dp, Color(0xFF1496A0))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "प्रधानाध्यापक ग्रेड सारांश एवं संचयी सारांश PDF (कक्षा 4–8)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF1E355E)
                    )
                    Text(
                        "अपलोड किए गए सांदीपनि विद्यालय प्रारूप के अनुसार दोनों A4 Landscape PDF: (1) कक्षावार–विषयवार ग्रेड सारांश (A+–E, अनुपस्थित, योग, शिक्षक हस्ताक्षर) तथा (2) संचयी ग्रेड सारांश + ग्रेडिंग संरचना (240 / 360 अंक) व 4 हस्ताक्षर ब्लॉक।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                generateHeadmasterSummaryPdf(com.example.util.PratibhaSummaryPdfMode.BOTH_FORMATS) { art ->
                                    scope.launch {
                                        val pages = withContext(Dispatchers.IO) {
                                            PratibhaParvPdfExporter.renderPdfPreviewPages(art.file).getOrDefault(emptyList())
                                        }
                                        previewArtifact = art
                                        previewPages = pages
                                    }
                                }
                            },
                            enabled = !isGenerating,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E355E)),
                            modifier = Modifier.weight(1f).testTag("pratibha_hm_both_preview_btn")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("दोनों PDF प्रीव्यू", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                generateHeadmasterSummaryPdf(com.example.util.PratibhaSummaryPdfMode.BOTH_FORMATS) { art ->
                                    onSavePdfArtifact(art)
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.weight(1f).testTag("pratibha_hm_both_download_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("2-पृष्ठ PDF सेव", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                generateHeadmasterSummaryPdf(com.example.util.PratibhaSummaryPdfMode.CLASS_SUBJECT_ONLY) { art ->
                                    LowAttendanceExportHelper.printPdfArtifact(context, art, art.displayName)
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.weight(1f).testTag("pratibha_hm_class_subject_print_btn")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("विषयवार सारांश", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                generateHeadmasterSummaryPdf(com.example.util.PratibhaSummaryPdfMode.CUMULATIVE_ONLY) { art ->
                                    LowAttendanceExportHelper.printPdfArtifact(context, art, art.displayName)
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.weight(1f).testTag("pratibha_hm_cumulative_print_btn")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("संचयी सारांश", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            }
        }

        if (combinedMultiSectionMode && combinedSections.size >= 2 && exam != null) {
            item(key = "combined_multi_section_report_card") {
                val secSet = combinedSections.map { it.trim().uppercase() }.toSet()
                val matchingCombinedSheets = remember(allSheets, exam, secSet) {
                    allSheets.filter { s ->
                        s.className.trim().equals(exam.className.trim(), ignoreCase = true) &&
                            com.example.util.ExamTeacherAccessResolver.subjectsMatch(s.subjectName, exam.subjectName) &&
                            s.section.trim().ifBlank { "A" }.uppercase() in secSet
                    }
                }
                val combinedDash = remember(matchingCombinedSheets, allStudents, remedialPlans) {
                    PratibhaParvAnalyticsEngine.buildConsolidatedDashboard(matchingCombinedSheets, allStudents, remedialPlans)
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "संयुक्त मल्टी-सेक्शन रिपोर्ट • कक्षा ${exam.className} (${combinedSections.joinToString(", ")}) • ${exam.subjectName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            "कुल पत्रक: ${combinedDash.totalSheets} • मूल्यांकित: ${combinedDash.totalAppearedComplete}/${combinedDash.totalStudentsRegistered} • औसत: ${formatPratibhaNumber(combinedDash.averageMarks)} (${String.format(Locale.US, "%.1f", combinedDash.averagePercentage)}%)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Button(
                            onClick = {
                                if (isGenerating) return@Button
                                scope.launch {
                                    isGenerating = true
                                    val res = withContext(Dispatchers.Default) {
                                        PratibhaParvPdfExporter.generateConsolidatedSchoolPdf(
                                            context = context,
                                            schoolNameHi = schoolNameHi,
                                            academicSession = exam.academicSession,
                                            dashboard = combinedDash,
                                            remedialPlans = remedialPlans
                                        )
                                    }
                                    isGenerating = false
                                    res.onSuccess { onSavePdfArtifact(it) }
                                        .onFailure { onShowMessage("संयुक्त सेक्शन PDF त्रुटि: ${it.localizedMessage}") }
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.fillMaxWidth().testTag("pratibha_combined_sections_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("मेरे सभी सेक्शन संयुक्त PDF डाउनलोड करें (${combinedSections.size})")
                        }
                    }
                }
            }
        }

        if (exam == null || analysis == null || effectiveSheet == null) {
            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Text(
                        "व्यक्तिगत विषय के 3-पृष्ठ प्रश्नवार विश्लेषण पत्रक एवं Excel के लिए ऊपर से कोई प्रतिभा पर्व विषय परीक्षा चुनें।",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = RoyalIndigoContainer.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "आधिकारिक 3-पृष्ठ A4 Landscape PDF (सांदीपनि विद्यालय प्रारूप)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = RoyalIndigo
                    )
                    Text(
                        "पृष्ठ 1: शीट 1 (क) विद्यार्थी 1–25 • पृष्ठ 2: शीट 1 (ख) विद्यार्थी 26–50 + 5-पंक्ति प्रश्नवार योग (50 से अधिक विद्यार्थी होने पर अतिरिक्त पृष्ठ स्वतः बनेंगे) • अंतिम पृष्ठ: शीट 2 सारांश (शीर्ष 10 कमजोर प्रश्न, ग्रेड तालिका A+–E, हस्ताक्षर ब्लॉक)। हर पृष्ठ पर ठीक 1 आधिकारिक विद्यालय लोगो।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                generateOfficialPdf { art ->
                                    scope.launch {
                                        val pages = withContext(Dispatchers.IO) {
                                            PratibhaParvPdfExporter.renderPdfPreviewPages(art.file).getOrDefault(emptyList())
                                        }
                                        previewArtifact = art
                                        previewPages = pages
                                    }
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.weight(1f).testTag("pratibha_preview_pdf_btn")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF प्रीव्यू", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                generateOfficialPdf { art ->
                                    LowAttendanceExportHelper.printPdfArtifact(context, art, art.displayName)
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.weight(1f).testTag("pratibha_print_pdf_btn")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("प्रिंट करें", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { generateOfficialPdf { onSavePdfArtifact(it) } },
                            enabled = !isGenerating,
                            modifier = Modifier.weight(1f).testTag("pratibha_download_pdf_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF डाउनलोड", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                generateOfficialPdf { art ->
                                    LowAttendanceExportHelper.shareArtifact(context, art, art.displayName)
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("शेयर करें", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // 7-Worksheet Excel Export Card
        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "7-वर्कशीट Excel (.xlsx) एक्सपोर्ट (SUM फ़ॉर्मूला सहित)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPresent
                    )
                    Text(
                        "1. Student_Question_Marks  2. Question_Wise_Analysis  3. LO_Wise_Analysis  4. Grade_Wise_Summary  5. Top_10_Low_Questions  6. Improvement_Plan  7. Class_Section_Summary",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                isGenerating = true
                                val res = withContext(Dispatchers.Default) {
                                    PratibhaParvExcelExporter.generate7SheetExcelWorkbook(
                                        context = context,
                                        schoolNameHi = schoolNameHi,
                                        sheet = effectiveSheet,
                                        analysis = analysis,
                                        remedialPlans = scopedRemedial
                                    )
                                }
                                isGenerating = false
                                res.onSuccess { art ->
                                    LowAttendanceExportHelper.shareArtifact(context, art, art.displayName)
                                    onShowMessage("7-शीट Excel फ़ाइल तैयार है: ${art.displayName}")
                                }.onFailure {
                                    onShowMessage("Excel बनाने में त्रुटि: ${it.localizedMessage}")
                                }
                            }
                        },
                        enabled = !isGenerating,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                        modifier = Modifier.fillMaxWidth().testTag("pratibha_export_excel_btn")
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("7-शीट Excel (.xlsx) डाउनलोड / शेयर करें")
                    }
                }
            }
        }

        // Checklist of all 11 automatically generated reports from the single live database
        item {
            Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("स्वतः निर्मित 11 प्रतिभा पर्व रिपोर्ट्स (सक्रिय डेटा से)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                    val reportChecklist = listOf(
                        "1. विद्यार्थीवार–प्रश्नवार विश्लेषण पत्रक (शीट 1 क · विद्यार्थी 1–25)",
                        "2. विद्यार्थीवार–प्रश्नवार विश्लेषण पत्रक (शीट 1 ख · विद्यार्थी 26–50+)",
                        "3. प्रश्नवार पूर्ण सही, आंशिक सही, गलत और प्रयास नहीं रिपोर्ट",
                        "4. प्रश्नवार प्रतिशत पूर्ण सही रिपोर्ट",
                        "5. अधिगम प्रतिफल (LO) विश्लेषण रिपोर्ट (${analysis.loRows.size} LO)",
                        "6. शीर्ष 10 कम प्रदर्शन वाले प्रश्न रिपोर्ट",
                        "7. ग्रेडवार विद्यार्थी संख्या (A+ से E + अनुपस्थित)",
                        "8. सुधार की योजना एवं उपचारात्मक रिपोर्ट (${scopedRemedial.size} योजनाएँ)",
                        "9. विद्यार्थीवार प्रदर्शन रिपोर्ट (${analysis.studentRows.size} विद्यार्थी)",
                        "10. कक्षा एवं सेक्शनवार विषय रिपोर्ट (${exam.className}-${exam.section} • ${exam.subjectName})",
                        "11. विद्यालय स्तरीय समेकित प्रतिभा पर्व रिपोर्ट (डैशबोर्ड टैब से PDF)"
                    )
                    reportChecklist.forEach { itemTxt ->
                        Text("✓ $itemTxt", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        }
    }

    // Native PDF Preview Dialog
    if (previewPages.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = {
                previewPages.forEach { if (!it.isRecycled) it.recycle() }
                previewPages = emptyList()
            },
            title = { Text("PDF प्रीव्यू (${previewPages.size} पृष्ठ)", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(
                    modifier = Modifier.height(420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(previewPages.indices.toList()) { idx ->
                        val bmp = previewPages[idx]
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("पृष्ठ ${idx + 1} / ${previewPages.size}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Surface(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape = RoundedCornerShape(8.dp)) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "PDF पृष्ठ ${idx + 1}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(842f / 595f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    previewArtifact?.let { LowAttendanceExportHelper.printPdfArtifact(context, it, it.displayName) }
                }) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("प्रिंट करें")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    previewPages.forEach { if (!it.isRecycled) it.recycle() }
                    previewPages = emptyList()
                }) { Text("बंद करें") }
            }
        )
    }
}

@Composable
private fun KpiCard(title: String, value: String, subtitle: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = accent)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
        }
    }
}
