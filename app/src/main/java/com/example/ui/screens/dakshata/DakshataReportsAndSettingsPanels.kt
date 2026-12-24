package com.example.ui.screens.dakshata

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassAssessmentPolicy
import com.example.data.model.CompetencyScaleMode
import com.example.data.model.DAKSHATA_CLASSES
import com.example.data.model.DAKSHATA_DEFAULT_SECTIONS
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataExam
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.DakshataRemedialPlan
import com.example.data.model.DakshataSubjectConfig
import com.example.data.model.MarkEntryStatus
import com.example.data.model.MarksheetLanguage
import com.example.data.model.Student
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.util.DakshataCalculationEngine
import com.example.util.DakshataReportExportHelper
import com.example.util.ExportedArtifact
import com.example.util.ResolvedExamAccess

@Composable
internal fun DakshataMarksheetPanel(
    schoolNameHi: String,
    students: List<Student>,
    exams: List<DakshataExam>,
    marksSheets: List<DakshataMarksSheet>,
    competencyRecords: List<DakshataCompetencyRecord>,
    examConfig: DakshataExamConfig,
    onSaveArtifact: (ExportedArtifact) -> Unit,
    onShareArtifact: (ExportedArtifact) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    val matchingStudents = remember(students, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) students.take(30)
        else students.filter {
            it.name.lowercase().contains(q) || it.rollNo.lowercase().contains(q) || it.scholarNo.lowercase().contains(q)
        }.take(30)
    }
    var selectedStudentId by remember(matchingStudents) { mutableStateOf(matchingStudents.firstOrNull()?.id.orEmpty()) }
    val selectedStudent = students.firstOrNull { it.id == selectedStudentId }

    val examNames = remember(exams, marksSheets) {
        (listOf("All Combined Exams") + exams.map { it.examName } + marksSheets.map { it.examName }).distinct()
    }
    var selectedExamName by remember(examNames) { mutableStateOf(examNames.firstOrNull() ?: "All Combined Exams") }
    var selectedLanguage by remember { mutableStateOf(MarksheetLanguage.BILINGUAL) }
    var teacherRemark by remember { mutableStateOf("") }

    val compilation = remember(selectedStudent, selectedExamName, students, marksSheets, competencyRecords, examConfig) {
        val stu = selectedStudent ?: return@remember null
        val filteredSheets = marksSheets.filter {
            it.className.equals(stu.className, true) &&
                it.section.equals(stu.section, true) &&
                (selectedExamName == "All Combined Exams" || it.examName.equals(selectedExamName, true))
        }
        DakshataCalculationEngine.compileClassResults(
            className = stu.className,
            section = stu.section,
            examName = selectedExamName,
            students = students,
            sheets = filteredSheets,
            competencyRecords = competencyRecords,
            config = examConfig
        )
    }
    val studentSummary = remember(compilation, selectedStudent) {
        compilation?.studentResults?.firstOrNull { it.student.id == selectedStudent?.id }
    }

    // Multi-exam progression for selected student
    val studentProgression = remember(selectedStudent, marksSheets) {
        val stu = selectedStudent ?: return@remember emptyList()
        marksSheets
            .filter { it.className.equals(stu.className, true) && it.section.equals(stu.section, true) }
            .groupBy { it.examName }
            .mapNotNull { (exName, list) ->
                var obt = 0.0
                var max = 0.0
                list.forEach { s ->
                    val c = s.parsedEntries[stu.id]
                    if (c?.status == MarkEntryStatus.PRESENT && c.marks != null) {
                        obt += c.marks
                        max += s.maxMarks
                    }
                }
                if (max > 0.0) exName to DakshataCalculationEngine.calculatePercentage(obt, max) else null
            }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("व्यक्तिगत अंकसूची एवं प्रगति पत्रक (A4 PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        label = { Text("विद्यार्थी नाम, रोल नं. या स्कॉलर नं. से खोजें") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(matchingStudents, key = { it.id }) { stu ->
                            FilterChip(
                                selected = selectedStudentId == stu.id,
                                onClick = { selectedStudentId = stu.id },
                                label = { Text("${stu.name} (${stu.className}-${stu.section})") }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(examNames) { ex ->
                            FilterChip(selected = selectedExamName == ex, onClick = { selectedExamName = ex }, label = { Text(ex) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MarksheetLanguage.entries) { lang ->
                            FilterChip(selected = selectedLanguage == lang, onClick = { selectedLanguage = lang }, label = { Text(lang.label) })
                        }
                    }
                    OutlinedTextField(
                        value = teacherRemark,
                        onValueChange = { teacherRemark = it },
                        label = { Text("शिक्षक टिप्पणी (Optional Custom Remark)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (studentSummary != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, RoyalIndigo.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(schoolNameHi, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                        Text(
                            "${studentSummary.student.name} • कक्षा ${studentSummary.student.className}-${studentSummary.student.section} • रोल ${studentSummary.student.rollNo.ifBlank { "-" }}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        HorizontalDivider()
                        studentSummary.subjectRows.forEach { row ->
                            val scoreTxt = when (row.status) {
                                MarkEntryStatus.PRESENT -> "${row.obtainedMarks?.let { DakshataCalculationEngine.formatNumber(it) } ?: "--"} / ${DakshataCalculationEngine.formatNumber(row.maxMarks)}"
                                MarkEntryStatus.AB -> "AB"
                                MarkEntryStatus.EX -> "EX"
                                MarkEntryStatus.PENDING -> "--"
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(row.subjectName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text(scoreTxt, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(12.dp))
                                Text(row.grade, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                            }
                        }
                        HorizontalDivider()
                        Text(
                            "कुल: ${DakshataCalculationEngine.formatNumber(studentSummary.totalObtained)} / ${DakshataCalculationEngine.formatNumber(studentSummary.totalMax)}  •  ${DakshataCalculationEngine.formatNumber(studentSummary.overallPercent)}%  •  ग्रेड: ${studentSummary.overallGrade}" +
                                (studentSummary.classRank?.let { "  •  रैंक: #$it" }.orEmpty()),
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPresent
                        )
                        Text("परिणाम: ${studentSummary.resultStatus}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text("दक्षता सारांश: ${studentSummary.competencySummaryText}", style = MaterialTheme.typography.bodySmall)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    DakshataReportExportHelper.generateStudentMarksheetPdf(
                                        context = context,
                                        schoolNameHi = schoolNameHi,
                                        academicSession = examConfig.academicSession,
                                        examName = selectedExamName,
                                        summary = studentSummary,
                                        competencyRecords = competencyRecords,
                                        config = examConfig,
                                        language = selectedLanguage,
                                        teacherRemark = teacherRemark
                                    ).onSuccess(onSaveArtifact)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dakshata_save_marksheet_pdf_btn")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF सहेजें")
                            }
                            OutlinedButton(
                                onClick = {
                                    DakshataReportExportHelper.generateStudentMarksheetPdf(
                                        context = context,
                                        schoolNameHi = schoolNameHi,
                                        academicSession = examConfig.academicSession,
                                        examName = selectedExamName,
                                        summary = studentSummary,
                                        competencyRecords = competencyRecords,
                                        config = examConfig,
                                        language = selectedLanguage,
                                        teacherRemark = teacherRemark
                                    ).onSuccess(onShareArtifact)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dakshata_share_marksheet_pdf_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF शेयर")
                            }
                        }
                    }
                }
            }

            if (studentProgression.isNotEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("परीक्षा-वार प्रगति चार्ट (Multi-Exam Progress)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            studentProgression.forEach { (ex, pct) ->
                                ProgressPercentRow(ex, pct)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DakshataReportsPanel(
    schoolNameHi: String,
    isPrincipalOrAdmin: Boolean,
    hasSchoolWideAccess: Boolean,
    resolvedAccess: ResolvedExamAccess,
    allowedClasses: List<String>,
    students: List<Student>,
    exams: List<DakshataExam>,
    marksSheets: List<DakshataMarksSheet>,
    competencyRecords: List<DakshataCompetencyRecord>,
    remedialPlans: List<DakshataRemedialPlan>,
    examConfig: DakshataExamConfig,
    onSaveArtifact: (ExportedArtifact) -> Unit,
    onShareArtifact: (ExportedArtifact) -> Unit
) {
    val context = LocalContext.current
    var selectedClass by remember(allowedClasses) { mutableStateOf(allowedClasses.firstOrNull() ?: "1") }
    val mySectionsForSelectedClass = remember(selectedClass, hasSchoolWideAccess, resolvedAccess, students) {
        if (hasSchoolWideAccess) {
            (students.filter { it.className.equals(selectedClass, true) }
                .map { it.section.trim().ifBlank { "A" }.uppercase() } + DAKSHATA_DEFAULT_SECTIONS)
                .distinct().sorted()
        } else {
            resolvedAccess.sectionsForClass(selectedClass).ifEmpty { DAKSHATA_DEFAULT_SECTIONS }
        }
    }
    val hasMultiSectionCombined = mySectionsForSelectedClass.size >= 2
    val sectionFilterChoices = remember(mySectionsForSelectedClass, hasMultiSectionCombined) {
        if (hasMultiSectionCombined) listOf("ALL_MY_SECTIONS") + mySectionsForSelectedClass
        else mySectionsForSelectedClass
    }
    var selectedSection by remember(sectionFilterChoices) {
        mutableStateOf(sectionFilterChoices.firstOrNull() ?: "ALL_MY_SECTIONS")
    }
    val examNames = remember(exams, marksSheets) {
        (listOf("All Combined Exams") + exams.map { it.examName } + marksSheets.map { it.examName }).distinct()
    }
    var selectedExamName by remember(examNames) { mutableStateOf(examNames.firstOrNull() ?: "All Combined Exams") }

    val classCompilation = remember(selectedClass, selectedSection, selectedExamName, students, marksSheets, competencyRecords, examConfig, mySectionsForSelectedClass) {
        val isCombined = selectedSection == "ALL_MY_SECTIONS" || selectedSection == "ALL"
        val sheets = marksSheets.filter {
            it.className.equals(selectedClass, true) &&
                (if (isCombined) it.section.trim().ifBlank { "A" }.uppercase() in mySectionsForSelectedClass else it.section.equals(selectedSection, true)) &&
                (selectedExamName == "All Combined Exams" || it.examName.equals(selectedExamName, true))
        }
        val filteredStudents = students.filter {
            it.className.equals(selectedClass, true) &&
                (if (isCombined) it.section.trim().ifBlank { "A" }.uppercase() in mySectionsForSelectedClass else it.section.equals(selectedSection, true))
        }
        DakshataCalculationEngine.compileClassResults(
            className = selectedClass,
            section = if (isCombined) "ALL" else selectedSection,
            examName = selectedExamName,
            students = filteredStudents,
            sheets = sheets,
            competencyRecords = competencyRecords,
            config = examConfig
        )
    }

    val schoolConsolidated = remember(students, marksSheets, examConfig) {
        DakshataCalculationEngine.computeSchoolConsolidatedReport(students, marksSheets, examConfig)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Class-Wise Result Compilation Card
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("कक्षा-वार परीक्षा परिणाम संकलन (Class Result Sheet)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allowedClasses) { cls ->
                            FilterChip(selected = selectedClass == cls, onClick = { selectedClass = cls }, label = { Text("कक्षा $cls") })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(sectionFilterChoices) { sec ->
                            val chipLabel = if (sec == "ALL_MY_SECTIONS") {
                                if (hasSchoolWideAccess) "सभी सेक्शन (${mySectionsForSelectedClass.size})"
                                else "सभी मेरे सेक्शन (${mySectionsForSelectedClass.size})"
                            } else "Sec $sec"
                            FilterChip(
                                selected = selectedSection == sec,
                                onClick = { selectedSection = sec },
                                label = { Text(chipLabel) },
                                modifier = Modifier.testTag("dakshata_report_sec_$sec")
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(examNames) { ex ->
                            FilterChip(selected = selectedExamName == ex, onClick = { selectedExamName = ex }, label = { Text(ex) })
                        }
                    }
                    Text(
                        "कुल: ${classCompilation.totalEnrolled} • सम्मिलित: ${classCompilation.appearedCount} • औसत: ${DakshataCalculationEngine.formatNumber(classCompilation.classAveragePercent)}% • उच्चतम: ${DakshataCalculationEngine.formatNumber(classCompilation.highestPercent)}%",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                DakshataReportExportHelper.generateClassResultPdf(context, schoolNameHi, examConfig.academicSession, classCompilation)
                                    .onSuccess(onSaveArtifact)
                            },
                            modifier = Modifier.weight(1f).testTag("dakshata_class_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Class PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                DakshataReportExportHelper.exportClassCompilationCsv(context, classCompilation)
                                    .onSuccess(onShareArtifact)
                            },
                            modifier = Modifier.weight(1f).testTag("dakshata_class_csv_btn")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Excel CSV")
                        }
                    }
                }
            }
        }

        // Top Class Student Results Preview
        items(classCompilation.studentResults.take(25), key = { it.student.id }) { s ->
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${s.student.rollNo.ifBlank { "-" }}. ${s.student.name}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${DakshataCalculationEngine.formatNumber(s.totalObtained)}/${DakshataCalculationEngine.formatNumber(s.totalMax)} • ${s.resultStatus}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${DakshataCalculationEngine.formatNumber(s.overallPercent)}% (${s.overallGrade})", fontWeight = FontWeight.Bold, color = RoyalIndigo)
                        s.classRank?.let { Text("Rank #$it", style = MaterialTheme.typography.labelSmall, color = EmeraldPresent) }
                    }
                }
            }
        }

        // School-Wide Consolidated Report (Classes 1–8)
        if (isPrincipalOrAdmin) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("विद्यालय-स्तरीय समेकित रिपोर्ट (School Consolidated 1–8)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "कुल विद्यार्थी: ${schoolConsolidated.totalStudents} • औसत स्कोर: ${DakshataCalculationEngine.formatNumber(schoolConsolidated.overallSchoolAveragePercent)}% • सफलता दर: ${DakshataCalculationEngine.formatNumber(schoolConsolidated.passOrAchievedPercent)}%",
                            style = MaterialTheme.typography.bodySmall
                        )
                        schoolConsolidated.subjectPerformance.forEach { (sub, avg, _) ->
                            ProgressPercentRow(sub, avg)
                        }
                        OutlinedButton(
                            onClick = {
                                DakshataReportExportHelper.exportCompetencyAndRemedialCsv(context, competencyRecords, remedialPlans, examConfig)
                                    .onSuccess(onShareArtifact)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("dakshata_export_comp_csv_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("दक्षता एवं उपचारात्मक Excel/CSV एक्सपोर्ट करें")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DakshataSettingsPanel(
    isPrincipalOrAdmin: Boolean,
    examConfig: DakshataExamConfig,
    onSaveExamConfig: (DakshataExamConfig) -> Unit
) {
    if (!isPrincipalOrAdmin) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Text("केवल प्राचार्य / स्कूल एडमिन परीक्षा एवं दक्षता सेटिंग्स बदल सकते हैं।", fontWeight = FontWeight.Bold)
        }
        return
    }

    var sessionText by remember(examConfig.academicSession) { mutableStateOf(examConfig.academicSession) }
    var scaleMode by remember(examConfig.competencyScaleMode) { mutableStateOf(examConfig.scaleModeEnum) }
    var enforcePassFail by remember(examConfig.enforcePassFail) { mutableStateOf(examConfig.enforcePassFail) }
    var enableClassRank by remember(examConfig.enableClassRank) { mutableStateOf(examConfig.enableClassRank) }
    var allowNegative by remember(examConfig.allowNegativeMarks) { mutableStateOf(examConfig.allowNegativeMarks) }
    var remedialThresholdText by remember(examConfig.remedialThresholdPercent) {
        mutableStateOf(DakshataCalculationEngine.formatNumber(examConfig.remedialThresholdPercent))
    }
    var subjects by remember(examConfig.subjects) { mutableStateOf(examConfig.resolvedSubjects) }
    var showAddSubjectDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("विद्यालय परीक्षा एवं दक्षता नीति (School Configuration)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = sessionText,
                        onValueChange = { sessionText = it },
                        label = { Text("शैक्षणिक सत्र (Academic Session, e.g. 2026-27)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = remedialThresholdText,
                        onValueChange = { remedialThresholdText = it },
                        label = { Text("उपचारात्मक शिक्षण सीमा % (Remedial Threshold)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("दक्षता मूल्यांकन पैमाना (Competency Scale)", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CompetencyScaleMode.entries) { mode ->
                            FilterChip(selected = scaleMode == mode, onClick = { scaleMode = mode }, label = { Text(mode.englishLabel) })
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("उत्तीर्ण / अनुत्तीर्ण (Pass/Fail) लागू करें", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = enforcePassFail, onCheckedChange = { enforcePassFail = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("कक्षा रैंक (Class Rank) दिखाएँ", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = enableClassRank, onCheckedChange = { enableClassRank = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ऋणात्मक अंक अनुमति (Allow Negative Marks)", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = allowNegative, onCheckedChange = { allowNegative = it })
                    }
                    Text(
                        "कक्षा नीतियाँ: 1–2 (${ClassAssessmentPolicy.COMPETENCY_FIRST.englishLabel}) • 3–5 (${ClassAssessmentPolicy.HYBRID.englishLabel}) • 6–8 (${ClassAssessmentPolicy.MARKS_AND_COMPETENCY.englishLabel})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Configurable Subject Master
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("विषय मास्टर (Classes 1–8 Subjects)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { showAddSubjectDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("नया विषय")
                        }
                    }
                    subjects.forEachIndexed { idx, sub ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${sub.name} (${sub.hindiName.ifBlank { sub.name }})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "कक्षा: ${sub.applicableClasses.joinToString(",")} • Max ${DakshataCalculationEngine.formatNumber(sub.defaultMaxMarks)} • Pass ${DakshataCalculationEngine.formatNumber(sub.defaultPassingMarks)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = sub.active,
                                onCheckedChange = { active ->
                                    subjects = subjects.toMutableList().apply { set(idx, sub.copy(active = active)) }
                                }
                            )
                        }
                        if (idx < subjects.lastIndex) HorizontalDivider()
                    }
                }
            }
        }

        // Save Settings Button
        item {
            Button(
                onClick = {
                    onSaveExamConfig(
                        examConfig.copy(
                            academicSession = sessionText.trim().ifBlank { "2026-27" },
                            competencyScaleMode = scaleMode.name,
                            enforcePassFail = enforcePassFail,
                            enableClassRank = enableClassRank,
                            allowNegativeMarks = allowNegative,
                            remedialThresholdPercent = (remedialThresholdText.toDoubleOrNull() ?: 40.0).coerceIn(0.0, 100.0),
                            subjects = subjects.map { it.toFirestoreMap() }
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("dakshata_save_settings_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("सेटिंग्स सहेजें (Save Configuration)", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAddSubjectDialog) {
        var nameEn by remember { mutableStateOf("") }
        var nameHi by remember { mutableStateOf("") }
        var maxText by remember { mutableStateOf("100") }
        var passText by remember { mutableStateOf("33") }
        AlertDialog(
            onDismissRequest = { showAddSubjectDialog = false },
            title = { Text("नया विषय जोड़ें (Add Subject)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text("Subject Name (English)") }, singleLine = true)
                    OutlinedTextField(value = nameHi, onValueChange = { nameHi = it }, label = { Text("विषय का नाम (हिन्दी)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = maxText, onValueChange = { maxText = it }, label = { Text("Max Marks") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = passText, onValueChange = { passText = it }, label = { Text("Pass Marks") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = nameEn.isNotBlank(),
                    onClick = {
                        val maxM = maxText.toDoubleOrNull() ?: 100.0
                        val passM = passText.toDoubleOrNull() ?: 33.0
                        subjects = subjects + DakshataSubjectConfig(
                            name = nameEn.trim(),
                            hindiName = nameHi.trim(),
                            active = true,
                            applicableClasses = DAKSHATA_CLASSES,
                            defaultMaxMarks = maxM,
                            defaultPassingMarks = passM.coerceAtMost(maxM),
                            competencyEnabled = true
                        )
                        showAddSubjectDialog = false
                    }
                ) { Text("जोड़ें") }
            },
            dismissButton = { TextButton(onClick = { showAddSubjectDialog = false }) { Text("रद्द करें") } }
        )
    }
}
