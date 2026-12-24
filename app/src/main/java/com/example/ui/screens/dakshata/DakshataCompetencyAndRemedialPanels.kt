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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CompetencyLevel
import com.example.data.model.DAKSHATA_ASSESSMENT_METHODS
import com.example.data.model.DAKSHATA_DEFAULT_SECTIONS
import com.example.data.model.DakshataCompetency
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.DakshataRemedialPlan
import com.example.data.model.RemedialActivityType
import com.example.data.model.RemedialCompletionStatus
import com.example.data.model.Student
import com.example.data.model.todayDdMmYyyyIst
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.DakshataCalculationEngine
import com.example.util.ResolvedExamAccess
import com.example.util.TeacherClassAccessScope

@Composable
internal fun DakshataCompetencyPanel(
    isPrincipalOrAdmin: Boolean,
    hasSchoolWideAccess: Boolean,
    resolvedAccess: ResolvedExamAccess,
    allowedClasses: List<String>,
    teacherAccessScope: TeacherClassAccessScope,
    students: List<Student>,
    examConfig: DakshataExamConfig,
    allCompetencies: List<DakshataCompetency>,
    competencyRecords: List<DakshataCompetencyRecord>,
    onSaveCustomCompetency: (DakshataCompetency) -> Unit,
    onSaveCompetencyRecord: (DakshataCompetencyRecord) -> Unit
) {
    var selectedClass by remember { mutableStateOf(allowedClasses.firstOrNull() ?: "1") }
    val sections = remember(selectedClass, students, hasSchoolWideAccess, resolvedAccess) {
        val list = students.filter { it.className.equals(selectedClass, true) }.map { it.section.trim().ifBlank { "A" }.uppercase() }.distinct().sorted()
        val base = list.ifEmpty { DAKSHATA_DEFAULT_SECTIONS }
        if (hasSchoolWideAccess) base
        else resolvedAccess.sectionsForClass(selectedClass).ifEmpty {
            base.filter { resolvedAccess.canViewEntry(selectedClass, it) }.ifEmpty { base }
        }
    }
    var selectedSection by remember(sections) { mutableStateOf(sections.firstOrNull() ?: "A") }
    val scopedStudents = remember(students, selectedClass, selectedSection) {
        students.filter { it.className.equals(selectedClass, true) && it.section.equals(selectedSection, true) }
    }
    var selectedStudentId by remember(scopedStudents) { mutableStateOf(scopedStudents.firstOrNull()?.id.orEmpty()) }
    val subjects = remember(selectedClass, examConfig, hasSchoolWideAccess, resolvedAccess) {
        val base = examConfig.subjectsForClass(selectedClass).map { it.name }
        if (hasSchoolWideAccess) base
        else resolvedAccess.subjectsForClass(selectedClass, base).ifEmpty { base }
    }
    var selectedSubject by remember(subjects) { mutableStateOf(subjects.firstOrNull() ?: "Hindi") }

    val subjectCompetencies = remember(allCompetencies, selectedSubject, selectedClass) {
        allCompetencies.filter {
            it.active && it.subjectName.equals(selectedSubject, true) &&
                (it.className.equals("ALL", true) || it.className.equals(selectedClass, true))
        }
    }
    var selectedCompetencyId by remember(subjectCompetencies) { mutableStateOf(subjectCompetencies.firstOrNull()?.id.orEmpty()) }
    var selectedMethod by remember { mutableStateOf(DAKSHATA_ASSESSMENT_METHODS.first()) }
    var selectedLevel by remember { mutableIntStateOf(3) }
    var remarks by remember { mutableStateOf("") }
    var evidence by remember { mutableStateOf("") }
    var showAddCompetencyDialog by remember { mutableStateOf(false) }

    val dashboardStats = remember(competencyRecords, allCompetencies, students) {
        DakshataCalculationEngine.computeCompetencyDashboard(competencyRecords, allCompetencies, students)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Competency Dashboard Summary
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("दक्षता मूल्यांकन डैशबोर्ड (Dakshata)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("प्राप्ति दर: ${DakshataCalculationEngine.formatNumber(dashboardStats.achievedPercent)}% • कुल मूल्यांकन: ${dashboardStats.totalAssessedRecords}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (isPrincipalOrAdmin) {
                            OutlinedButton(onClick = { showAddCompetencyDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("दक्षता")
                            }
                        }
                    }
                    dashboardStats.subjectProgressPercent.forEach { (sub, pct) ->
                        ProgressPercentRow(sub, pct)
                    }
                    if (dashboardStats.lowAchievementCompetencies.isNotEmpty()) {
                        Text(
                            "ध्यान आवश्यक दक्षताएँ: ${dashboardStats.lowAchievementCompetencies.take(3).joinToString { "${it.first} (${DakshataCalculationEngine.formatNumber(it.second)}%)" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonAbsent
                        )
                    }
                }
            }
        }

        // Quick Competency Assessment Entry Form
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("नई दक्षता मूल्यांकन प्रविष्टि (Assess Competency)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allowedClasses) { cls ->
                            FilterChip(selected = selectedClass == cls, onClick = { selectedClass = cls }, label = { Text("कक्षा $cls") })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(sections) { sec ->
                            FilterChip(selected = selectedSection == sec, onClick = { selectedSection = sec }, label = { Text("Sec $sec") })
                        }
                    }
                    Text("विद्यार्थी चुनें (${scopedStudents.size})", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(scopedStudents, key = { it.id }) { stu ->
                            FilterChip(
                                selected = selectedStudentId == stu.id,
                                onClick = { selectedStudentId = stu.id },
                                label = { Text("${stu.rollNo.ifBlank { "-" }}. ${stu.name}") }
                            )
                        }
                    }
                    Text("विषय चुनें", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjects) { sub ->
                            FilterChip(selected = selectedSubject == sub, onClick = { selectedSubject = sub }, label = { Text(sub) })
                        }
                    }
                    Text("दक्षता चुनें", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjectCompetencies, key = { it.id }) { comp ->
                            FilterChip(
                                selected = selectedCompetencyId == comp.id,
                                onClick = { selectedCompetencyId = comp.id },
                                label = { Text(comp.displayTitle) }
                            )
                        }
                    }
                    Text("मूल्यांकन विधि (Method)", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DAKSHATA_ASSESSMENT_METHODS) { m ->
                            FilterChip(selected = selectedMethod == m, onClick = { selectedMethod = m }, label = { Text(m) })
                        }
                    }
                    Text("दक्षता स्तर (Level)", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CompetencyLevel.entries) { lvl ->
                            FilterChip(
                                selected = selectedLevel == lvl.levelNumber,
                                onClick = { selectedLevel = lvl.levelNumber },
                                label = { Text(lvl.shortLabelFor(examConfig.scaleModeEnum)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("शिक्षक टिप्पणी (Remarks)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = evidence,
                        onValueChange = { evidence = it },
                        label = { Text("अवलोकन / साक्ष्य (Evidence Note - Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val stu = scopedStudents.firstOrNull { it.id == selectedStudentId } ?: return@Button
                            val comp = subjectCompetencies.firstOrNull { it.id == selectedCompetencyId } ?: return@Button
                            onSaveCompetencyRecord(
                                DakshataCompetencyRecord(
                                    academicSession = examConfig.academicSession,
                                    studentId = stu.id,
                                    studentName = stu.name,
                                    className = selectedClass,
                                    section = selectedSection,
                                    subjectName = selectedSubject,
                                    competencyId = comp.id,
                                    competencyTitle = comp.displayTitle,
                                    assessmentDateDdMmYyyy = todayDdMmYyyyIst(),
                                    assessmentMethod = selectedMethod,
                                    level = selectedLevel,
                                    remarks = remarks.trim(),
                                    evidenceNote = evidence.trim()
                                )
                            )
                            remarks = ""
                            evidence = ""
                        },
                        enabled = selectedStudentId.isNotBlank() && selectedCompetencyId.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dakshata_save_competency_btn")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("दक्षता मूल्यांकन सहेजें", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Recent Records Log
        item {
            Text("हाल की दक्षता प्रविष्टियाँ (${competencyRecords.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(competencyRecords.take(20), key = { it.id.ifBlank { "${it.studentId}_${it.assessedAtMillis}" } }) { rec ->
            val lvlColor = when (rec.level) {
                4 -> EmeraldPresent
                3 -> RoyalIndigo
                2 -> SaffronGold
                else -> CrimsonAbsent
            }
            Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${rec.studentName} (कक्षा ${rec.className}-${rec.section})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Text(rec.levelEnum.shortLabelFor(examConfig.scaleModeEnum), color = lvlColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    }
                    Text("${rec.subjectName} • ${rec.competencyTitle}", style = MaterialTheme.typography.bodySmall)
                    Text("${rec.assessmentDateDdMmYyyy} • ${rec.assessmentMethod} • ${rec.assessedByName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (rec.remarks.isNotBlank()) {
                        Text("टिप्पणी: ${rec.remarks}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    if (showAddCompetencyDialog) {
        var titleEn by remember { mutableStateOf("") }
        var titleHi by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Core Competency") }
        AlertDialog(
            onDismissRequest = { showAddCompetencyDialog = false },
            title = { Text("नई दक्षता जोड़ें ($selectedSubject)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = titleEn, onValueChange = { titleEn = it }, label = { Text("Competency Title (English)") }, singleLine = true)
                    OutlinedTextField(value = titleHi, onValueChange = { titleHi = it }, label = { Text("दक्षता का नाम (हिन्दी)") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("श्रेणी (Category)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = titleEn.isNotBlank(),
                    onClick = {
                        onSaveCustomCompetency(
                            DakshataCompetency(
                                className = "ALL",
                                subjectName = selectedSubject,
                                category = category.ifBlank { "Core Competency" },
                                titleEn = titleEn.trim(),
                                titleHi = titleHi.trim(),
                                active = true
                            )
                        )
                        showAddCompetencyDialog = false
                    }
                ) { Text("जोड़ें") }
            },
            dismissButton = { TextButton(onClick = { showAddCompetencyDialog = false }) { Text("रद्द करें") } }
        )
    }
}

@Composable
internal fun DakshataRemedialPanel(
    actorName: String,
    students: List<Student>,
    marksSheets: List<DakshataMarksSheet>,
    competencyRecords: List<DakshataCompetencyRecord>,
    remedialPlans: List<DakshataRemedialPlan>,
    examConfig: DakshataExamConfig,
    onSaveRemedialPlan: (DakshataRemedialPlan) -> Unit,
    onUpdateRemedialProgress: (String, RemedialCompletionStatus, Int, Double, String) -> Unit
) {
    val autoCandidates = remember(students, marksSheets, competencyRecords, examConfig) {
        DakshataCalculationEngine.detectRemedialCandidates(students, marksSheets, competencyRecords, examConfig)
    }
    var updatingPlan by remember { mutableStateOf<DakshataRemedialPlan?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SaffronContainer.copy(alpha = 0.65f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Healing, contentDescription = null, tint = SaffronGold)
                        Text("स्वचालित उपचारात्मक पहचान (Auto-Remedial Detection)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        "थ्रेशोल्ड < ${DakshataCalculationEngine.formatNumber(examConfig.remedialThresholdPercent)}% या दक्षता स्तर 1–2 वाले विद्यार्थी: ${autoCandidates.size}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (autoCandidates.isNotEmpty()) {
            items(autoCandidates.take(15), key = { "${it.student.id}_${it.subjectName}" }) { cand ->
                val alreadyAssigned = remedialPlans.any {
                    it.studentId == cand.student.id &&
                        it.subjectName.equals(cand.subjectName, true) &&
                        it.statusEnum != RemedialCompletionStatus.COMPLETED
                }
                Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${cand.student.name} (कक्षा ${cand.student.className}-${cand.student.section})", fontWeight = FontWeight.Bold)
                                Text("${cand.subjectName} • ${cand.triggerReason}", style = MaterialTheme.typography.bodySmall, color = CrimsonAbsent)
                                Text("सुझाव: ${cand.recommendedActivity}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (!alreadyAssigned) {
                            Button(
                                onClick = {
                                    val actType = when {
                                        cand.subjectName.contains("Hindi", true) || cand.subjectName.contains("English", true) -> RemedialActivityType.READING_SUPPORT
                                        cand.subjectName.contains("Math", true) -> RemedialActivityType.MATH_SUPPORT
                                        else -> RemedialActivityType.WORKSHEET
                                    }
                                    onSaveRemedialPlan(
                                        DakshataRemedialPlan(
                                            academicSession = examConfig.academicSession,
                                            studentId = cand.student.id,
                                            studentName = cand.student.name,
                                            className = cand.student.className,
                                            section = cand.student.section,
                                            subjectName = cand.subjectName,
                                            triggerReason = cand.triggerReason,
                                            activityType = actType.name,
                                            activityDescription = cand.recommendedActivity,
                                            assignedDateDdMmYyyy = todayDdMmYyyyIst(),
                                            teacherName = actorName,
                                            completionStatus = RemedialCompletionStatus.ASSIGNED.name,
                                            initialCompetencyLevel = cand.lowestCompetencyLevel ?: 1
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("उपचारात्मक योजना सौंपें (Assign Remedial)")
                            }
                        } else {
                            Text("✓ उपचारात्मक योजना सक्रिय है", color = EmeraldPresent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        item {
            Text("सक्रिय एवं पूर्ण उपचारात्मक योजनाएँ (${remedialPlans.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }

        items(remedialPlans, key = { it.id.ifBlank { "${it.studentId}_${it.assignedDateDdMmYyyy}" } }) { plan ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (plan.hasImproved) EmeraldPresentContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${plan.studentName} • ${plan.subjectName}", fontWeight = FontWeight.Bold)
                        Surface(shape = RoundedCornerShape(8.dp), color = RoyalIndigo.copy(alpha = 0.12f)) {
                            Text(plan.statusEnum.hindiLabel, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = RoyalIndigo, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("${plan.activityTypeEnum.hindiLabel}: ${plan.activityDescription}", style = MaterialTheme.typography.bodySmall)
                    if (plan.reassessmentCompetencyLevel > 0 || plan.reassessmentMarksPercent > 0.0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.TrendingUp, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(16.dp))
                            Text(
                                "पुनर्मूल्यांकन: L${plan.initialCompetencyLevel} → L${plan.reassessmentCompetencyLevel} • ${DakshataCalculationEngine.formatNumber(plan.reassessmentMarksPercent)}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPresent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    OutlinedButton(onClick = { updatingPlan = plan }, modifier = Modifier.fillMaxWidth()) {
                        Text("प्रगति एवं पुनर्मूल्यांकन अपडेट करें")
                    }
                }
            }
        }
    }

    updatingPlan?.let { plan ->
        var status by remember(plan.id) { mutableStateOf(plan.statusEnum) }
        var reassLevel by remember(plan.id) { mutableIntStateOf(plan.reassessmentCompetencyLevel.coerceAtLeast(2)) }
        var reassPctText by remember(plan.id) { mutableStateOf(DakshataCalculationEngine.formatNumber(plan.reassessmentMarksPercent)) }
        var note by remember(plan.id) { mutableStateOf(plan.improvementNote) }

        AlertDialog(
            onDismissRequest = { updatingPlan = null },
            title = { Text("पुनर्मूल्यांकन अपडेट: ${plan.studentName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RemedialCompletionStatus.entries) { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.hindiLabel) })
                        }
                    }
                    Text("पुनर्मूल्यांकन दक्षता स्तर (L1–L4)", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(1, 2, 3, 4)) { l ->
                            FilterChip(selected = reassLevel == l, onClick = { reassLevel = l }, label = { Text("Level $l") })
                        }
                    }
                    OutlinedTextField(
                        value = reassPctText,
                        onValueChange = { reassPctText = it },
                        label = { Text("पुनर्मूल्यांकन प्रतिशत (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("सुधार टिप्पणी (Improvement Note)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateRemedialProgress(plan.id, status, reassLevel, reassPctText.toDoubleOrNull() ?: 0.0, note.trim())
                    updatingPlan = null
                }) { Text("सहेजें") }
            },
            dismissButton = { TextButton(onClick = { updatingPlan = null }) { Text("रद्द करें") } }
        )
    }
}
