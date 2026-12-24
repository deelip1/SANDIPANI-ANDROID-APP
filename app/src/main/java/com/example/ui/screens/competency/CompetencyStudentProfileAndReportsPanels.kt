package com.example.ui.screens.competency

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CompetencyAchievementLevel
import com.example.data.model.CompetencyAssessmentSchedule
import com.example.data.model.CompetencyDomainColumn
import com.example.data.model.CompetencyMasterItem
import com.example.data.model.CompetencyRemedialPlan
import com.example.data.model.CompetencyRemedialStatus
import com.example.data.model.CompetencyReviewStatus
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.Student
import com.example.data.model.StudentCompetencyAssessment
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronGold
import com.example.util.CompetencyAssessmentAnalyticsEngine
import com.example.util.CompetencyDashboardFilter
import com.example.util.CompetencyPdfReportKind
import com.example.util.CompetencyReportExcelExporter
import com.example.util.CompetencyReportPdfExporter
import com.example.util.ExportedArtifact
import com.example.util.LowAttendanceExportHelper
import com.example.util.ResolvedExamAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun StudentHolisticProfileAndReportCardPanel(
    schoolNameHi: String,
    allStudents: List<Student>,
    assessments: List<StudentCompetencyAssessment>,
    writtenTests: List<CompetencyWrittenTest>,
    remedialPlans: List<CompetencyRemedialPlan>,
    initialStudentId: String?,
    isPrincipalOrAdmin: Boolean,
    onReviewAssessment: (StudentCompetencyAssessment, CompetencyReviewStatus, String) -> Unit,
    onSavePdfArtifact: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedStudentId by remember(initialStudentId, allStudents) {
        mutableStateOf(initialStudentId?.takeIf { it.isNotBlank() } ?: allStudents.firstOrNull()?.id.orEmpty())
    }
    var assessmentPeriod by remember { mutableStateOf("सत्रीय समग्र मूल्यांकन (2026-27)") }
    var teacherRemarks by remember { mutableStateOf("") }
    var principalRemarks by remember { mutableStateOf("") }
    var previewArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isExporting by remember { mutableStateOf(false) }

    val matchingStudents = remember(allStudents, searchQuery) {
        allStudents.filter {
            searchQuery.isBlank() ||
                it.name.contains(searchQuery.trim(), true) ||
                it.rollNo.contains(searchQuery.trim(), true) ||
                it.className.equals(searchQuery.trim(), true)
        }.take(30)
    }
    val activeStudent = allStudents.firstOrNull { it.id == selectedStudentId } ?: matchingStudents.firstOrNull()

    val profile = remember(activeStudent, assessments, writtenTests, remedialPlans) {
        activeStudent?.let {
            CompetencyAssessmentAnalyticsEngine.buildStudentHolisticProfile(
                student = it,
                academicSession = "2026-27",
                assessments = assessments,
                writtenTests = writtenTests,
                remedialPlans = remedialPlans
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.35f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("विद्यार्थी समग्र दक्षता एवं प्रगति रिपोर्ट कार्ड", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("विद्यार्थी खोजें (नाम / रोल / कक्षा)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("comp_reportcard_student_search")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(matchingStudents, key = { it.id }) { stu ->
                            FilterChip(
                                selected = activeStudent?.id == stu.id,
                                onClick = { selectedStudentId = stu.id },
                                label = { Text("${stu.name} (${stu.className}-${stu.section})") }
                            )
                        }
                    }
                }
            }
        }

        if (profile != null) {
            // Header Summary Card + PDF Actions
            item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = RoyalIndigo.copy(alpha = 0.07f))) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile.student.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    "कक्षा ${profile.student.className}-${profile.student.section} • रोल: ${profile.student.rollNo.ifBlank { "—" }} • प्रवेश क्र.: ${profile.student.scholarNo.ifBlank { "—" }}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "कुल मूल्यांकन: ${profile.totalAssessments} (मौखिक ${profile.oralAssessmentsCount} | लिखित ${profile.writtenTestsCount} | गतिविधि ${profile.activityAssessmentsCount})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LevelPillBadge(profile.overallAchievementLevel)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        isExporting = true
                                        val res = withContext(Dispatchers.Default) {
                                            CompetencyReportPdfExporter.generateStudentReportCardPdf(
                                                context = context,
                                                schoolNameHi = schoolNameHi,
                                                profile = profile,
                                                assessmentPeriod = assessmentPeriod,
                                                principalRemarks = principalRemarks,
                                                teacherRemarks = teacherRemarks
                                            )
                                        }
                                        isExporting = false
                                        res.onSuccess { art ->
                                            previewArtifact = art
                                            val pages = withContext(Dispatchers.Default) {
                                                CompetencyReportPdfExporter.renderPdfPreviewPages(art.file).getOrDefault(emptyList())
                                            }
                                            previewPages = pages
                                        }.onFailure { onShowMessage("PDF त्रुटि: ${it.localizedMessage}") }
                                    }
                                },
                                enabled = !isExporting,
                                modifier = Modifier.weight(1f).testTag("comp_preview_reportcard_pdf_btn")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("रिपोर्ट कार्ड PDF प्रीव्यू", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        isExporting = true
                                        val res = withContext(Dispatchers.Default) {
                                            CompetencyReportPdfExporter.generateStudentReportCardPdf(
                                                context = context,
                                                schoolNameHi = schoolNameHi,
                                                profile = profile,
                                                assessmentPeriod = assessmentPeriod,
                                                principalRemarks = principalRemarks,
                                                teacherRemarks = teacherRemarks
                                            )
                                        }
                                        isExporting = false
                                        res.onSuccess { onSavePdfArtifact(it) }
                                            .onFailure { onShowMessage("PDF डाउनलोड त्रुटि: ${it.localizedMessage}") }
                                    }
                                },
                                enabled = !isExporting,
                                modifier = Modifier.testTag("comp_download_reportcard_pdf_btn")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("डाउनलोड")
                            }
                        }
                    }
                }
            }

            // Subject-wise Competency Matrix (with N/A where not applicable)
            item {
                Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("विषयवार दक्षता मैट्रिक्स (N/A = विषय में लागू नहीं)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                        Column(modifier = Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("विषय", fontWeight = FontWeight.Bold, modifier = Modifier.width(96.dp), style = MaterialTheme.typography.labelSmall)
                                CompetencyDomainColumn.entries.forEach { col ->
                                    Text(col.labelHi, fontWeight = FontWeight.Bold, modifier = Modifier.width(86.dp), style = MaterialTheme.typography.labelSmall)
                                }
                                Text("समग्र", fontWeight = FontWeight.Bold, modifier = Modifier.width(92.dp), style = MaterialTheme.typography.labelSmall)
                            }
                            profile.subjectRows.forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(row.subjectName, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(96.dp), style = MaterialTheme.typography.bodySmall)
                                    CompetencyDomainColumn.entries.forEach { col ->
                                        Surface(modifier = Modifier.width(86.dp)) {
                                            LevelPillBadge(row.domainLevels[col])
                                        }
                                    }
                                    Surface(modifier = Modifier.width(92.dp)) {
                                        LevelPillBadge(row.overallLevel)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Progress Comparison Card
            if (profile.progressComparisons.isNotEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.4f))) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("प्रगति तुलना (Previous vs Current)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldPresent)
                            profile.progressComparisons.forEach { cmp ->
                                Text(
                                    "${cmp.trend.symbol} ${cmp.subjectName}: ${cmp.previousLevel.labelHi} (${cmp.previousPeriod}) → ${cmp.currentLevel.labelHi} (${cmp.currentPeriod}) [${cmp.trend.labelHi}]",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // Data-Backed Strengths, Areas Requiring Improvement & Teacher Recommendations
            item {
                Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("प्रमुख विशेषताएँ (वास्तविक अवलोकन आधारित)", fontWeight = FontWeight.Bold, color = EmeraldPresent, style = MaterialTheme.typography.titleSmall)
                        if (profile.strengths.isEmpty()) {
                            Text("अभी कोई उच्च दक्षता अवलोकन दर्ज नहीं है।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            profile.strengths.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }

                        Text("सुधार के क्षेत्र (Learning Gaps)", fontWeight = FontWeight.Bold, color = CrimsonAbsent, style = MaterialTheme.typography.titleSmall)
                        if (profile.areasRequiringImprovement.isEmpty()) {
                            Text("वर्तमान में कोई गंभीर अंतराल चिह्नित नहीं।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            profile.areasRequiringImprovement.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }

                        Text("शिक्षक अनुशंसाएँ (Recommendations)", fontWeight = FontWeight.Bold, color = RoyalIndigo, style = MaterialTheme.typography.titleSmall)
                        if (profile.teacherRecommendations.isEmpty()) {
                            Text("शिक्षक मूल्यांकन में अनुशंसा चुनने पर यहाँ दिखाई देगी।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            profile.teacherRecommendations.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }

                        OutlinedTextField(value = teacherRemarks, onValueChange = { teacherRemarks = it }, label = { Text("रिपोर्ट कार्ड शिक्षक टिप्पणी (PDF हेतु)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (isPrincipalOrAdmin) {
                            OutlinedTextField(value = principalRemarks, onValueChange = { principalRemarks = it }, label = { Text("प्रधानाध्यापक टिप्पणी (PDF हेतु)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // Assessment History with Principal Review Actions
            item {
                Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("मूल्यांकन इतिहास (${profile.historyRecords.size} अभिलेख)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                        if (profile.historyRecords.isEmpty()) {
                            Text("इस विद्यार्थी का अभी कोई मूल्यांकन इतिहास उपलब्ध नहीं है।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            profile.historyRecords.take(12).forEach { rec ->
                                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${rec.assessmentDateIso} • ${rec.subjectName} (${rec.modeEnum.labelHi})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                            LevelPillBadge(rec.overallLevelEnum)
                                        }
                                        if (rec.teacherObservation.isNotBlank()) {
                                            Text("अवलोकन: ${rec.teacherObservation}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text("शिक्षक: ${rec.teacherName} • स्थिति: ${rec.reviewStatusEnum.labelHi}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (isPrincipalOrAdmin && rec.reviewStatusEnum != CompetencyReviewStatus.APPROVED) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(onClick = { onReviewAssessment(rec, CompetencyReviewStatus.RETURNED, "कृपया विस्तृत अवलोकन जोड़ें") }) {
                                                    Text("वापस करें", style = MaterialTheme.typography.labelSmall)
                                                }
                                                Button(onClick = { onReviewAssessment(rec, CompetencyReviewStatus.APPROVED, "प्राचार्य द्वारा सत्यापित") }) {
                                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("अनुमोदित करें", style = MaterialTheme.typography.labelSmall)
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
    }

    PdfPreviewDialogIfAny(
        previewPages = previewPages,
        previewArtifact = previewArtifact,
        onDismiss = {
            previewPages.forEach { if (!it.isRecycled) it.recycle() }
            previewPages = emptyList()
        },
        onPrint = { art -> LowAttendanceExportHelper.printPdfArtifact(context, art, art.displayName) }
    )
}

@Composable
internal fun CompetencyRemedialPanel(
    allStudents: List<Student>,
    allowedClasses: List<String>,
    allowedSubjects: List<String>,
    remedialPlans: List<CompetencyRemedialPlan>,
    actorUid: String,
    actorName: String,
    onSaveRemedialPlan: (CompetencyRemedialPlan) -> Unit
) {
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var showCreateDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("दक्षता संवर्धन एवं उपचारात्मक शिक्षण योजना", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = SaffronGold)
                            Text("पुनर्मूल्यांकन तुलना एवं विद्यार्थी सुधार ट्रैकिंग (${remedialPlans.size} योजनाएँ)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = { showCreateDialog = true }, modifier = Modifier.testTag("comp_add_remedial_btn")) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("नई योजना")
                        }
                    }
                }
            }
        }

        if (remedialPlans.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(14.dp)) {
                    Text(
                        "अभी कोई उपचारात्मक शिक्षण योजना दर्ज नहीं है। सुधार आवश्यक विद्यार्थियों के लिए ऊपर 'नई योजना' जोड़ें।",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(remedialPlans, key = { it.id }) { plan ->
                Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${plan.studentName} (${plan.className}-${plan.section}) • ${plan.subjectName}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Surface(shape = RoundedCornerShape(8.dp), color = RoyalIndigo.copy(alpha = 0.12f)) {
                                Text(plan.statusEnum.labelHi, color = RoyalIndigo, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        Text("दक्षता: ${plan.competencyTitle}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text("अधिगम अंतराल: ${plan.identifiedLearningGap}", style = MaterialTheme.typography.bodySmall)
                        Text("रणनीति: ${plan.remedialStrategy} | गतिविधि: ${plan.proposedActivity.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                        Text("तुलना: पूर्व ${plan.baselineLevelEnum.labelHi} → पुनर्मूल्यांकन ${plan.reassessedLevelEnum.labelHi} • लक्ष्य: ${plan.targetDateIso.ifBlank { "—" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(CompetencyRemedialStatus.entries) { st ->
                                FilterChip(
                                    selected = plan.statusEnum == st,
                                    onClick = {
                                        val nextLevel = if (st == CompetencyRemedialStatus.IMPROVED) CompetencyAchievementLevel.LEVEL_3.name else plan.reassessedLevel
                                        onSaveRemedialPlan(plan.copy(status = st.name, reassessedLevel = nextLevel))
                                    },
                                    label = { Text(st.labelHi, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        val scopedStudents = remember(allStudents, allowedClasses) {
            allStudents.filter { it.className.trim() in allowedClasses }.take(40)
        }
        var selectedStu by remember { mutableStateOf(scopedStudents.firstOrNull()) }
        var subject by remember { mutableStateOf(allowedSubjects.firstOrNull() ?: "English") }
        var compTitle by remember { mutableStateOf("") }
        var gap by remember { mutableStateOf("") }
        var activity by remember { mutableStateOf("") }
        var strategy by remember { mutableStateOf("") }
        var targetIso by remember { mutableStateOf(todayIso) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("नई उपचारात्मक शिक्षण योजना", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(scopedStudents, key = { it.id }) { s ->
                            FilterChip(selected = selectedStu?.id == s.id, onClick = { selectedStu = s }, label = { Text("${s.name} (${s.className}-${s.section})") })
                        }
                    }
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("विषय") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = compTitle, onValueChange = { compTitle = it }, label = { Text("दक्षता का नाम") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = gap, onValueChange = { gap = it }, label = { Text("पहचाना गया अधिगम अंतराल") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = activity, onValueChange = { activity = it }, label = { Text("प्रस्तावित गतिविधि") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = strategy, onValueChange = { strategy = it }, label = { Text("उपचारात्मक शिक्षण रणनीति") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = targetIso, onValueChange = { targetIso = it }, label = { Text("लक्ष्य दिनांक (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val stu = selectedStu
                        if (stu != null && compTitle.isNotBlank() && gap.isNotBlank() && strategy.isNotBlank()) {
                            onSaveRemedialPlan(
                                CompetencyRemedialPlan(
                                    academicSession = "2026-27",
                                    studentId = stu.id,
                                    studentName = stu.name,
                                    rollNo = stu.rollNo.ifBlank { stu.scholarNo },
                                    className = stu.className,
                                    section = stu.section,
                                    subjectName = subject.trim(),
                                    competencyTitle = compTitle.trim(),
                                    identifiedLearningGap = gap.trim(),
                                    proposedActivity = activity.trim(),
                                    remedialStrategy = strategy.trim(),
                                    responsibleTeacherUid = actorUid,
                                    responsibleTeacherName = actorName,
                                    startDateIso = todayIso,
                                    targetDateIso = targetIso.trim(),
                                    baselineLevel = CompetencyAchievementLevel.LEVEL_1.name,
                                    status = CompetencyRemedialStatus.IN_PROGRESS.name
                                )
                            )
                            showCreateDialog = false
                        }
                    }
                ) { Text("योजना सहेजें") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("रद्द करें") } }
        )
    }
}

@Composable
internal fun CompetencyReportsExportPanel(
    schoolNameHi: String,
    hasSchoolWideAccess: Boolean,
    resolvedAccess: ResolvedExamAccess,
    allowedClasses: List<String>,
    allStudents: List<Student>,
    masterItems: List<CompetencyMasterItem>,
    schedules: List<CompetencyAssessmentSchedule>,
    assessments: List<StudentCompetencyAssessment>,
    writtenTests: List<CompetencyWrittenTest>,
    remedialPlans: List<CompetencyRemedialPlan>,
    onSavePdfArtifact: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var previewArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isGenerating by remember { mutableStateOf(false) }

    var selectedClassFilter by remember(allowedClasses) {
        mutableStateOf(if (allowedClasses.size == 1) allowedClasses.first() else "ALL")
    }
    val availableSectionsForClass = remember(selectedClassFilter, hasSchoolWideAccess, resolvedAccess, allStudents) {
        if (selectedClassFilter == "ALL") {
            allStudents.map { it.section.trim().ifBlank { "A" }.uppercase() }.distinct().sorted()
        } else if (hasSchoolWideAccess) {
            allStudents.filter { it.className.trim().equals(selectedClassFilter, true) }
                .map { it.section.trim().ifBlank { "A" }.uppercase() }.distinct().sorted()
        } else {
            resolvedAccess.sectionsForClass(selectedClassFilter)
        }
    }
    val showCombinedSections = availableSectionsForClass.size >= 2
    var selectedSectionFilter by remember(selectedClassFilter, availableSectionsForClass) {
        mutableStateOf("ALL_MY_SECTIONS")
    }

    val filteredStudents = remember(allStudents, selectedClassFilter, selectedSectionFilter) {
        allStudents.filter { stu ->
            (selectedClassFilter == "ALL" || stu.className.trim().equals(selectedClassFilter, true)) &&
                (selectedSectionFilter == "ALL_MY_SECTIONS" || stu.section.trim().ifBlank { "A" }.equals(selectedSectionFilter, true))
        }
    }
    val filteredAssessments = remember(assessments, selectedClassFilter, selectedSectionFilter) {
        assessments.filter { a ->
            (selectedClassFilter == "ALL" || a.className.trim().equals(selectedClassFilter, true)) &&
                (selectedSectionFilter == "ALL_MY_SECTIONS" || a.section.trim().ifBlank { "A" }.equals(selectedSectionFilter, true))
        }
    }
    val filteredWrittenTests = remember(writtenTests, selectedClassFilter, selectedSectionFilter) {
        writtenTests.filter { w ->
            (selectedClassFilter == "ALL" || w.className.trim().equals(selectedClassFilter, true)) &&
                (selectedSectionFilter == "ALL_MY_SECTIONS" || w.section.trim().ifBlank { "A" }.equals(selectedSectionFilter, true))
        }
    }
    val filteredRemedials = remember(remedialPlans, selectedClassFilter, selectedSectionFilter) {
        remedialPlans.filter { r ->
            (selectedClassFilter == "ALL" || r.className.trim().equals(selectedClassFilter, true)) &&
                (selectedSectionFilter == "ALL_MY_SECTIONS" || r.section.trim().ifBlank { "A" }.equals(selectedSectionFilter, true))
        }
    }

    fun openPreview(result: Result<ExportedArtifact>) {
        result.onSuccess { art ->
            previewArtifact = art
            scope.launch {
                val pages = withContext(Dispatchers.Default) {
                    CompetencyReportPdfExporter.renderPdfPreviewPages(art.file).getOrDefault(emptyList())
                }
                previewPages = pages
            }
        }.onFailure { onShowMessage("रिपोर्ट त्रुटि: ${it.localizedMessage}") }
    }

    val dashSummary = remember(filteredStudents, filteredAssessments, filteredWrittenTests, filteredRemedials) {
        CompetencyAssessmentAnalyticsEngine.computeDashboardSummary(
            allStudents = filteredStudents,
            assessments = filteredAssessments,
            writtenTests = filteredWrittenTests,
            remedialPlans = filteredRemedials,
            filter = CompetencyDashboardFilter()
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("रिपोर्ट एवं एक्सपोर्ट स्कोप (Multi-Section Filter)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (allowedClasses.size > 1) {
                            item {
                                FilterChip(selected = selectedClassFilter == "ALL", onClick = { selectedClassFilter = "ALL" }, label = { Text("सभी मेरी कक्षाएँ") })
                            }
                        }
                        items(allowedClasses) { c ->
                            FilterChip(selected = selectedClassFilter == c, onClick = { selectedClassFilter = c }, label = { Text("कक्षा $c") })
                        }
                    }
                    if (availableSectionsForClass.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (showCombinedSections) {
                                item {
                                    FilterChip(
                                        selected = selectedSectionFilter == "ALL_MY_SECTIONS",
                                        onClick = { selectedSectionFilter = "ALL_MY_SECTIONS" },
                                        label = { Text(if (hasSchoolWideAccess) "सभी सेक्शन (${availableSectionsForClass.size})" else "सभी मेरे सेक्शन (${availableSectionsForClass.size})") },
                                        modifier = Modifier.testTag("comp_report_combined_sections_chip")
                                    )
                                }
                            }
                            items(availableSectionsForClass) { sec ->
                                FilterChip(
                                    selected = selectedSectionFilter == sec,
                                    onClick = { selectedSectionFilter = sec },
                                    label = { Text("Sec $sec") }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("संपूर्ण Excel (.xlsx) एक्सपोर्ट (6-वर्कशीट)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldPresent)
                    Text("सभी मौखिक, भाषा कौशल, गतिविधि, लिखित परीक्षा, दक्षता मास्टर, उपचारात्मक योजनाएँ एवं कैलेंडर एक ही Excel फ़ाइल में।", style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = {
                            scope.launch {
                                isGenerating = true
                                val res = withContext(Dispatchers.Default) {
                                    CompetencyReportExcelExporter.generateCompleteAssessmentWorkbook(
                                        context = context,
                                        academicSession = "2026-27",
                                        assessments = filteredAssessments,
                                        writtenTests = filteredWrittenTests,
                                        masterItems = masterItems,
                                        remedialPlans = filteredRemedials,
                                        schedules = schedules
                                    )
                                }
                                isGenerating = false
                                res.onSuccess { art ->
                                    LowAttendanceExportHelper.shareArtifact(context, art, art.displayName)
                                    onShowMessage("Excel फ़ाइल तैयार: ${art.displayName}")
                                }.onFailure { onShowMessage("Excel त्रुटि: ${it.localizedMessage}") }
                            }
                        },
                        enabled = !isGenerating,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                        modifier = Modifier.fillMaxWidth().testTag("comp_export_excel_btn")
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("6-शीट Excel (.xlsx) डाउनलोड / शेयर करें")
                    }
                }
            }
        }

        val reportButtons: List<Triple<String, String, suspend () -> Result<ExportedArtifact>>> = listOf(
            Triple("1. मौखिक परीक्षा अभिलेख PDF", "Oral Assessment Record (${filteredAssessments.count { it.modeEnum.isOralFamily }} अभिलेख)") {
                CompetencyReportPdfExporter.generateOralRecordsPdf(context, schoolNameHi, "सत्र 2026-27", filteredAssessments)
            },
            Triple("2. लिखित परीक्षा अभिलेख PDF", "Written Assessment Record (${filteredWrittenTests.size} टेस्ट)") {
                val wt = filteredWrittenTests.firstOrNull() ?: CompetencyWrittenTest(testName = "लिखित परीक्षा", className = allowedClasses.firstOrNull() ?: "6", section = "A", subjectName = "Mathematics", assessmentDateIso = "2026-10-15")
                CompetencyReportPdfExporter.generateWrittenTestRecordPdf(context, schoolNameHi, wt)
            },
            Triple("3. उपचारात्मक शिक्षण रिपोर्ट PDF", "Remedial Teaching Report (${filteredRemedials.size} योजनाएँ)") {
                CompetencyReportPdfExporter.generateRemedialReportPdf(context, schoolNameHi, "सत्र 2026-27", filteredRemedials)
            },
            Triple("4. शिक्षकवार मूल्यांकन पूर्णता रिपोर्ट PDF", "Teacher-wise Assessment Completion (Supportive Review)") {
                val rows = dashSummary.teacherCompletionSummaries.mapIndexed { i, t ->
                    listOf("${i + 1}", t.teacherName, "${t.uniqueStudentsAssessed}", "${t.oralCount}", "${t.writtenTestCount}", "${t.activityCount}", "${t.pendingRemedials}")
                }
                CompetencyReportPdfExporter.generateTabularReportPdf(
                    context, schoolNameHi, CompetencyPdfReportKind.TEACHER_COMPLETION, "सत्र 2026-27",
                    listOf("कुल सक्रिय शिक्षक: ${dashSummary.teacherCompletionSummaries.size} | कुल मूल्यांकित विद्यार्थी: ${dashSummary.studentsAssessed}"),
                    listOf("क्र.", "शिक्षक", "विद्यार्थी", "मौखिक", "लिखित", "गतिविधि", "लंबित उपचारात्मक"),
                    listOf(0.5f, 2.2f, 1.0f, 0.9f, 0.9f, 1.0f, 1.4f),
                    rows, "CompetencyTeacherCompletion"
                )
            },
            Triple("5. कक्षावार समेकित दक्षता रिपोर्ट PDF", "Class-wise Consolidated Competency Report (Classes 1–8)") {
                val rows = dashSummary.classWiseAchievement.mapIndexed { i, pt ->
                    listOf("${i + 1}", pt.label, "${pt.count}", String.format(Locale.US, "%.1f%%", pt.valuePercent))
                }
                CompetencyReportPdfExporter.generateTabularReportPdf(
                    context, schoolNameHi, CompetencyPdfReportKind.CLASS_CONSOLIDATED, "कक्षा 1–8 समेकित",
                    listOf("कुल विद्यार्थी: ${dashSummary.totalStudents} | मूल्यांकित: ${dashSummary.studentsAssessed} | विशेष सहयोग: ${dashSummary.studentsRequiringSpecialSupportCount}"),
                    listOf("क्र.", "कक्षा", "कुल प्रविष्टियाँ", "औसत दक्षता %"),
                    listOf(0.6f, 2.0f, 1.8f, 1.8f),
                    rows, "CompetencyClassConsolidated"
                )
            },
            Triple("6. विषयवार कक्षा दक्षता रिपोर्ट PDF", "Subject-wise Class Report") {
                val rows = dashSummary.subjectWiseAchievement.mapIndexed { i, pt ->
                    listOf("${i + 1}", pt.label, "${pt.count}", String.format(Locale.US, "%.1f%%", pt.valuePercent))
                }
                CompetencyReportPdfExporter.generateTabularReportPdf(
                    context, schoolNameHi, CompetencyPdfReportKind.SUBJECT_CLASS, "विषयवार विश्लेषण",
                    listOf("मौखिक औसत: ${String.format(Locale.US, "%.1f%%", dashSummary.oralAverageScorePercent)} | लिखित औसत: ${String.format(Locale.US, "%.1f%%", dashSummary.writtenAverageScorePercent)}"),
                    listOf("क्र.", "विषय", "मूल्यांकन संख्या", "औसत दक्षता %"),
                    listOf(0.6f, 2.4f, 1.6f, 1.6f),
                    rows, "CompetencySubjectClass"
                )
            }
        )

        items(reportButtons) { (title, subtitle, generator) ->
            Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    isGenerating = true
                                    val res = withContext(Dispatchers.Default) { generator() }
                                    isGenerating = false
                                    openPreview(res)
                                }
                            },
                            enabled = !isGenerating,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF प्रीव्यू / प्रिंट", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isGenerating = true
                                    val res = withContext(Dispatchers.Default) { generator() }
                                    isGenerating = false
                                    res.onSuccess { onSavePdfArtifact(it) }
                                        .onFailure { onShowMessage("डाउनलोड त्रुटि: ${it.localizedMessage}") }
                                }
                            },
                            enabled = !isGenerating
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("डाउनलोड", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isGenerating = true
                                    val res = withContext(Dispatchers.Default) { generator() }
                                    isGenerating = false
                                    res.onSuccess { LowAttendanceExportHelper.shareArtifact(context, it, it.displayName) }
                                        .onFailure { onShowMessage("शेयर त्रुटि: ${it.localizedMessage}") }
                                }
                            },
                            enabled = !isGenerating
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    PdfPreviewDialogIfAny(
        previewPages = previewPages,
        previewArtifact = previewArtifact,
        onDismiss = {
            previewPages.forEach { if (!it.isRecycled) it.recycle() }
            previewPages = emptyList()
        },
        onPrint = { art -> LowAttendanceExportHelper.printPdfArtifact(context, art, art.displayName) }
    )
}

@Composable
private fun PdfPreviewDialogIfAny(
    previewPages: List<Bitmap>,
    previewArtifact: ExportedArtifact?,
    onDismiss: () -> Unit,
    onPrint: (ExportedArtifact) -> Unit
) {
    if (previewPages.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("A4 PDF प्रीव्यू (${previewPages.size} पृष्ठ)", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(previewPages.indices.toList()) { idx ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("पृष्ठ ${idx + 1} / ${previewPages.size}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Surface(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape = RoundedCornerShape(8.dp)) {
                                Image(
                                    bitmap = previewPages[idx].asImageBitmap(),
                                    contentDescription = "PDF पृष्ठ ${idx + 1}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(595f / 842f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { previewArtifact?.let(onPrint) }) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("प्रिंट करें")
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("बंद करें") } }
        )
    }
}
