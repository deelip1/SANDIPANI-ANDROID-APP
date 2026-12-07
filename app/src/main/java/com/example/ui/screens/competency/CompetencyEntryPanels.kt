package com.example.ui.screens.competency

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityAssessmentType
import com.example.data.model.CompetencyAchievementLevel
import com.example.data.model.CompetencyAssessmentMode
import com.example.data.model.CompetencyDomainColumn
import com.example.data.model.CompetencyMasterItem
import com.example.data.model.CompetencyReviewStatus
import com.example.data.model.CompetencyRubricEntry
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.OralAssessmentType
import com.example.data.model.QUICK_TEACHER_OBSERVATIONS
import com.example.data.model.STANDARD_TEACHER_RECOMMENDATIONS
import com.example.data.model.Student
import com.example.data.model.StudentCompetencyAssessment
import com.example.data.model.WrittenAssessmentType
import com.example.data.model.WrittenTestQuestionDef
import com.example.data.model.WrittenTestStudentScore
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronGold
import com.example.util.CompetencyAssessmentAnalyticsEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LANGUAGE_SUBMETRICS: Map<CompetencyAssessmentMode, List<String>> = mapOf(
    CompetencyAssessmentMode.READING to listOf("Reading Accuracy", "Fluency", "Pronunciation", "Pauses", "Expression", "Comprehension"),
    CompetencyAssessmentMode.LISTENING to listOf("Listening Comprehension", "Understanding of Instructions", "Recall of Information", "Correct Responses"),
    CompetencyAssessmentMode.SPEAKING to listOf("Confidence", "Clarity", "Vocabulary", "Sentence Formation", "Pronunciation", "Expressing Ideas"),
    CompetencyAssessmentMode.COMPREHENSION to listOf("Passage Meaning", "Main Idea", "Characters & Details", "Simple Inferences", "Vocabulary in Context"),
    CompetencyAssessmentMode.WRITING to listOf("Spelling", "Sentence Construction", "Grammar", "Vocabulary", "Presentation", "Content Understanding", "Logical Sequence")
)

/**
 * Unified high-speed mobile entry panel for:
 * - Oral Test (मौखिक दक्षता मूल्यांकन — 12 Oral Types, Individual or Bulk Class)
 * - Language Skills (Reading, Listening, Speaking, Comprehension, Writing for English & Hindi)
 * - Activity & Practical Assessments (12 Activity Types, individual scoring even during group activities)
 */
@Composable
internal fun OralLanguageActivityEntryPanel(
    modeFamily: String, // "ORAL", "LANGUAGE", "ACTIVITY"
    allowedClasses: List<String>,
    allowedSubjects: List<String>,
    allStudents: List<Student>,
    masterItems: List<CompetencyMasterItem>,
    actorUid: String,
    actorName: String,
    onSaveAssessment: (StudentCompetencyAssessment, Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var selectedClass by remember(allowedClasses) { mutableStateOf(allowedClasses.firstOrNull() ?: "6") }
    val sections = remember(allStudents, selectedClass) {
        allStudents.filter { it.className.trim() == selectedClass }.map { it.section.trim() }.filter { it.isNotBlank() }.distinct().sorted().ifEmpty { listOf("A") }
    }
    var selectedSection by remember(selectedClass, sections) { mutableStateOf(sections.firstOrNull() ?: "A") }
    var selectedSubject by remember(allowedSubjects) {
        mutableStateOf(
            if (modeFamily == "LANGUAGE") allowedSubjects.firstOrNull { it.equals("English", true) || it.equals("Hindi", true) } ?: "English"
            else allowedSubjects.firstOrNull() ?: "English"
        )
    }

    val modeOptions = remember(modeFamily) {
        when (modeFamily) {
            "ORAL" -> listOf(CompetencyAssessmentMode.ORAL)
            "LANGUAGE" -> listOf(
                CompetencyAssessmentMode.READING,
                CompetencyAssessmentMode.LISTENING,
                CompetencyAssessmentMode.SPEAKING,
                CompetencyAssessmentMode.COMPREHENSION,
                CompetencyAssessmentMode.WRITING
            )
            else -> listOf(CompetencyAssessmentMode.ACTIVITY_PRACTICAL)
        }
    }
    var selectedMode by remember(modeFamily) { mutableStateOf(modeOptions.first()) }
    var selectedSubType by remember(modeFamily) {
        mutableStateOf(
            when (modeFamily) {
                "ORAL" -> OralAssessmentType.QUESTION_AND_ANSWER.labelHi
                "ACTIVITY" -> ActivityAssessmentType.DEMONSTRATION.labelHi
                else -> "पठन गद्यांश / भाषा गतिविधि"
            }
        )
    }

    var assessmentDateIso by remember { mutableStateOf(todayIso) }
    var assessmentPeriod by remember { mutableStateOf("Monthly") }
    var activityOrPassageTitle by remember { mutableStateOf("") }
    var promptQuestion by remember { mutableStateOf("") }
    var isGroupActivity by remember { mutableStateOf(false) }
    var participationNote by remember { mutableStateOf("") }
    var attachmentReference by remember { mutableStateOf("") }
    var observation by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var selectedRecommendations by remember { mutableStateOf(setOf<String>()) }

    var isBulkMode by remember { mutableStateOf(false) }
    var studentSearch by remember { mutableStateOf("") }
    var pageIndex by remember { mutableIntStateOf(0) }

    val classStudents = remember(allStudents, selectedClass, selectedSection, studentSearch) {
        allStudents
            .filter {
                it.className.trim() == selectedClass &&
                    it.section.trim().equals(selectedSection, ignoreCase = true) &&
                    (studentSearch.isBlank() || it.name.contains(studentSearch.trim(), true) || it.rollNo.contains(studentSearch.trim(), true))
            }
            .sortedWith(compareBy<Student> { it.rollNo.toIntOrNull() ?: 9999 }.thenBy { it.name })
    }
    var selectedStudentId by remember(classStudents) { mutableStateOf(classStudents.firstOrNull()?.id.orEmpty()) }
    val activeStudent = classStudents.firstOrNull { it.id == selectedStudentId } ?: classStudents.firstOrNull()

    val subjectCompetencies = remember(masterItems, selectedClass, selectedSubject) {
        CompetencyAssessmentAnalyticsEngine.filterMasterForClassAndSubject(masterItems, selectedClass, selectedSubject)
    }

    // Per-competency rubric state for individual student mode
    val competencyLevels = remember(selectedStudentId, selectedSubject, selectedMode) {
        mutableStateMapOf<String, CompetencyAchievementLevel>()
    }
    // Language skill sub-metrics state
    val langSubLevels = remember(selectedStudentId, selectedMode) {
        mutableStateMapOf<String, CompetencyAchievementLevel>()
    }
    // Bulk mode: studentId -> level
    val bulkLevels = remember(selectedClass, selectedSection, selectedSubject, selectedMode) {
        mutableStateMapOf<String, CompetencyAchievementLevel>()
    }
    var selectedBulkCompetencyId by remember(subjectCompetencies) { mutableStateOf(subjectCompetencies.firstOrNull()?.id.orEmpty()) }

    val pageSize = 20
    val pagedStudents = classStudents.drop(pageIndex * pageSize).take(pageSize)
    val totalPages = ((classStudents.size - 1).coerceAtLeast(0) / pageSize) + 1

    fun buildAndSaveSingle(status: CompetencyReviewStatus) {
        val stu = activeStudent ?: run {
            onShowMessage("कृपया कक्षा-सेक्शन में विद्यार्थी चुनें।")
            return
        }
        val rubricEntries = subjectCompetencies.mapNotNull { comp ->
            val lvl = competencyLevels[comp.id] ?: return@mapNotNull null
            if (!lvl.isAssessed) return@mapNotNull null
            CompetencyRubricEntry(
                competencyId = comp.id,
                competencyTitle = comp.displayTitle,
                domainColumn = comp.domainColumn,
                level = lvl.name,
                score = lvl.score,
                observation = ""
            )
        }
        val langMap = langSubLevels.filterValues { it.isAssessed }.mapValues { it.value.name }
        val allScoredLevels = rubricEntries.map { it.levelEnum } + langSubLevels.values.filter { it.isAssessed }
        val overall = CompetencyAssessmentAnalyticsEngine.deriveOverallLevelFromRubrics(allScoredLevels)
        if (!overall.isAssessed) {
            onShowMessage("कम से कम एक दक्षता या भाषा कौशल का स्तर (L1–L4) चुनें।")
            return
        }
        val record = StudentCompetencyAssessment(
            academicSession = "2026-27",
            assessmentPeriod = assessmentPeriod.ifBlank { "Monthly" },
            assessmentDateIso = assessmentDateIso.ifBlank { todayIso },
            className = selectedClass,
            section = selectedSection,
            subjectName = selectedSubject,
            studentId = stu.id,
            studentName = stu.name,
            rollNo = stu.rollNo.ifBlank { stu.scholarNo },
            scholarNo = stu.scholarNo,
            teacherUid = actorUid,
            teacherName = actorName,
            assessmentMode = selectedMode.name,
            subType = selectedSubType,
            activityOrPassageTitle = activityOrPassageTitle.trim(),
            promptQuestion = promptQuestion.trim(),
            isGroupActivity = isGroupActivity,
            participationNote = participationNote.trim(),
            attachmentReference = attachmentReference.trim(),
            competencyScores = rubricEntries,
            languageMetricLevels = langMap,
            overallLevel = overall.name,
            obtainedMarks = overall.score.toDouble(),
            maxMarks = 4.0,
            teacherObservation = observation.trim(),
            recommendations = selectedRecommendations.toList(),
            remarks = remarks.trim(),
            reviewStatus = status.name
        )
        onSaveAssessment(record, status == CompetencyReviewStatus.DRAFT)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & Class/Section/Subject/Mode Selection
        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.35f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val heading = when (modeFamily) {
                        "ORAL" -> "मौखिक दक्षता मूल्यांकन (Oral Test)"
                        "LANGUAGE" -> "भाषा कौशल मूल्यांकन (पठन, श्रवण, वाचन, बोध, लेखन)"
                        else -> "गतिविधि एवं प्रयोगात्मक दक्षता मूल्यांकन"
                    }
                    Text(heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !isBulkMode, onClick = { isBulkMode = false }, label = { Text("व्यक्तिगत विद्यार्थी") })
                        FilterChip(selected = isBulkMode, onClick = { isBulkMode = true }, label = { Text("संपूर्ण कक्षा (Bulk)") })
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allowedClasses) { c ->
                            FilterChip(selected = selectedClass == c, onClick = { selectedClass = c; pageIndex = 0 }, label = { Text("कक्षा $c") })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(sections) { s ->
                            FilterChip(selected = selectedSection == s, onClick = { selectedSection = s; pageIndex = 0 }, label = { Text("सेक्शन $s") })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allowedSubjects) { sub ->
                            FilterChip(selected = selectedSubject == sub, onClick = { selectedSubject = sub }, label = { Text(sub) })
                        }
                    }

                    if (modeOptions.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(modeOptions) { m ->
                                FilterChip(selected = selectedMode == m, onClick = { selectedMode = m }, label = { Text(m.labelHi) })
                            }
                        }
                    }

                    // Sub-type selector (12 Oral types or 12 Activity types)
                    if (modeFamily == "ORAL") {
                        Text("मौखिक परीक्षा प्रकार चुनें:", style = MaterialTheme.typography.labelSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(OralAssessmentType.entries) { ot ->
                                FilterChip(selected = selectedSubType == ot.labelHi, onClick = { selectedSubType = ot.labelHi }, label = { Text(ot.labelHi) })
                            }
                        }
                    } else if (modeFamily == "ACTIVITY") {
                        Text("गतिविधि प्रकार चुनें:", style = MaterialTheme.typography.labelSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ActivityAssessmentType.entries) { at ->
                                FilterChip(selected = selectedSubType == at.labelHi, onClick = { selectedSubType = at.labelHi }, label = { Text(at.labelHi) })
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = assessmentDateIso,
                            onValueChange = { assessmentDateIso = it },
                            label = { Text("मूल्यांकन दिनांक") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = assessmentPeriod,
                            onValueChange = { assessmentPeriod = it },
                            label = { Text("अवधि (Monthly/Term)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = activityOrPassageTitle,
                        onValueChange = { activityOrPassageTitle = it },
                        label = {
                            Text(
                                when (modeFamily) {
                                    "LANGUAGE" -> "गद्यांश / पाठ का नाम (Passage Name)"
                                    "ACTIVITY" -> "गतिविधि / प्रयोग का नाम"
                                    else -> "प्रकरण / गतिविधि शीर्षक"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = promptQuestion,
                        onValueChange = { promptQuestion = it },
                        label = { Text("पूछा गया प्रश्न / निर्देश (Predefined या Custom)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (modeFamily == "ACTIVITY") {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("समूह गतिविधि (प्रत्येक विद्यार्थी का व्यक्तिगत मूल्यांकन)", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = isGroupActivity, onCheckedChange = { isGroupActivity = it })
                        }
                        OutlinedTextField(
                            value = participationNote,
                            onValueChange = { participationNote = it },
                            label = { Text("व्यक्तिगत सहभागिता अवलोकन") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = attachmentReference,
                            onValueChange = { attachmentReference = it },
                            label = { Text("सहायक फ़ोटो / फ़ाइल संदर्भ (वैकल्पिक)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Student Search Bar
        item {
            OutlinedTextField(
                value = studentSearch,
                onValueChange = { studentSearch = it; pageIndex = 0 },
                label = { Text("विद्यार्थी खोजें (नाम / रोल नंबर) • कुल: ${classStudents.size}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("comp_entry_student_search")
            )
        }

        if (!isBulkMode) {
            // Individual Student Selector + Multi-Competency Rubric Grid
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(pagedStudents, key = { it.id }) { stu ->
                        FilterChip(
                            selected = activeStudent?.id == stu.id,
                            onClick = { selectedStudentId = stu.id },
                            label = { Text("${stu.rollNo.ifBlank { "•" }} ${stu.name}") }
                        )
                    }
                }
            }

            // Dedicated Language Sub-Metrics (Reading/Listening/Speaking/Comprehension/Writing)
            val subMetrics = LANGUAGE_SUBMETRICS[selectedMode].orEmpty()
            if (subMetrics.isNotEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.4f))) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${selectedMode.labelHi} — विशेष भाषा घटक रूब्रिक (4-स्तरीय)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldPresent)
                            subMetrics.forEach { metric ->
                                val current = langSubLevels[metric] ?: CompetencyAchievementLevel.NOT_ASSESSED
                                RubricSelectorRow(
                                    title = metric,
                                    selected = current,
                                    onSelect = { langSubLevels[metric] = it }
                                )
                            }
                        }
                    }
                }
            }

            // Subject-specific Competencies Multi-Rubric Section
            item {
                Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "$selectedSubject दक्षता रूब्रिक (${subjectCompetencies.size} दक्षताएँ • Not Assessed = शून्य नहीं)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigo
                        )
                        if (subjectCompetencies.isEmpty()) {
                            Text("दक्षता मास्टर टैब से इस विषय की दक्षताएँ लोड करें।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            subjectCompetencies.forEach { comp ->
                                val current = competencyLevels[comp.id] ?: CompetencyAchievementLevel.NOT_ASSESSED
                                RubricSelectorRow(
                                    title = comp.displayTitle,
                                    selected = current,
                                    onSelect = { competencyLevels[comp.id] = it }
                                )
                            }
                        }
                    }
                }
            }

            // Teacher Observation Templates + Recommendations + Save/Draft Buttons
            item {
                Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("शिक्षक अवलोकन एवं अनुशंसाएँ (Quick Templates)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(QUICK_TEACHER_OBSERVATIONS) { tmpl ->
                                FilterChip(
                                    selected = observation.contains(tmpl),
                                    onClick = { observation = if (observation.isBlank()) tmpl else "$observation $tmpl" },
                                    label = { Text(tmpl.take(28) + "…") }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = observation,
                            onValueChange = { observation = it },
                            label = { Text("शिक्षक का विस्तृत अवलोकन") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("comp_entry_observation")
                        )
                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            label = { Text("अतिरिक्त टिप्पणी (Remarks)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("शिक्षक अनुशंसा चुनें:", style = MaterialTheme.typography.labelSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(STANDARD_TEACHER_RECOMMENDATIONS) { rec ->
                                FilterChip(
                                    selected = rec in selectedRecommendations,
                                    onClick = {
                                        selectedRecommendations = if (rec in selectedRecommendations) selectedRecommendations - rec else selectedRecommendations + rec
                                    },
                                    label = { Text(rec.substringBefore(" (")) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { buildAndSaveSingle(CompetencyReviewStatus.DRAFT) },
                                modifier = Modifier.weight(1f).testTag("comp_save_draft_btn")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ड्राफ्ट सहेजें")
                            }
                            Button(
                                onClick = { buildAndSaveSingle(CompetencyReviewStatus.SUBMITTED) },
                                modifier = Modifier.weight(1f).testTag("comp_submit_assessment_btn")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("मूल्यांकन सहेजें")
                            }
                        }
                    }
                }
            }
        } else {
            // BULK CLASS ASSESSMENT MODE
            item {
                Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.4f))) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("संपूर्ण कक्षा बल्क मूल्यांकन — लक्ष्य दक्षता चुनें:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = EmeraldPresent)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(subjectCompetencies) { comp ->
                                FilterChip(
                                    selected = selectedBulkCompetencyId == comp.id,
                                    onClick = { selectedBulkCompetencyId = comp.id },
                                    label = { Text(comp.titleHi.ifBlank { comp.titleEn }.take(28)) }
                                )
                            }
                        }
                    }
                }
            }
            items(pagedStudents, key = { it.id }) { stu ->
                val lvl = bulkLevels[stu.id] ?: CompetencyAchievementLevel.NOT_ASSESSED
                Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${stu.rollNo.ifBlank { "•" }} — ${stu.name}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        RubricLevelChipRow(selected = lvl, onSelect = { bulkLevels[stu.id] = it })
                    }
                }
            }
            item {
                Button(
                    onClick = {
                        val comp = subjectCompetencies.firstOrNull { it.id == selectedBulkCompetencyId }
                        var savedCount = 0
                        classStudents.forEach { stu ->
                            val lvl = bulkLevels[stu.id] ?: CompetencyAchievementLevel.NOT_ASSESSED
                            if (lvl.isAssessed) {
                                val rubric = comp?.let {
                                    listOf(
                                        CompetencyRubricEntry(
                                            competencyId = it.id,
                                            competencyTitle = it.displayTitle,
                                            domainColumn = it.domainColumn,
                                            level = lvl.name,
                                            score = lvl.score
                                        )
                                    )
                                }.orEmpty()
                                onSaveAssessment(
                                    StudentCompetencyAssessment(
                                        academicSession = "2026-27",
                                        assessmentPeriod = assessmentPeriod.ifBlank { "Monthly" },
                                        assessmentDateIso = assessmentDateIso.ifBlank { todayIso },
                                        className = selectedClass,
                                        section = selectedSection,
                                        subjectName = selectedSubject,
                                        studentId = stu.id,
                                        studentName = stu.name,
                                        rollNo = stu.rollNo.ifBlank { stu.scholarNo },
                                        scholarNo = stu.scholarNo,
                                        teacherUid = actorUid,
                                        teacherName = actorName,
                                        assessmentMode = selectedMode.name,
                                        subType = selectedSubType,
                                        activityOrPassageTitle = activityOrPassageTitle.trim(),
                                        promptQuestion = promptQuestion.trim(),
                                        isGroupActivity = isGroupActivity,
                                        competencyScores = rubric,
                                        overallLevel = lvl.name,
                                        obtainedMarks = lvl.score.toDouble(),
                                        maxMarks = 4.0,
                                        teacherObservation = observation.trim(),
                                        reviewStatus = CompetencyReviewStatus.SUBMITTED.name
                                    ),
                                    true
                                )
                                savedCount++
                            }
                        }
                        if (savedCount == 0) onShowMessage("कम से कम एक विद्यार्थी का स्तर चुनें।")
                        else onShowMessage("$savedCount विद्यार्थियों का बल्क मूल्यांकन सफलतापूर्वक सहेजा गया।")
                    },
                    modifier = Modifier.fillMaxWidth().testTag("comp_bulk_save_btn")
                ) {
                    Text("चयनित विद्यार्थियों का बल्क मूल्यांकन सहेजें")
                }
            }
        }

        // Pagination Controls for Large Classes
        if (totalPages > 1) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) { Text("पिछला पृष्ठ") }
                    Text("पृष्ठ ${pageIndex + 1} / $totalPages", style = MaterialTheme.typography.labelMedium)
                    OutlinedButton(onClick = { if (pageIndex < totalPages - 1) pageIndex++ }, enabled = pageIndex < totalPages - 1) { Text("अगला पृष्ठ") }
                }
            }
        }
    }
}

/**
 * Written Test Module (लिखित दक्षता मूल्यांकन):
 * 13 Written Types, Test Configuration Dialog, Question-wise Competency Mapping & Spreadsheet Marks Grid.
 */
@Composable
internal fun WrittenTestAssessmentPanel(
    allowedClasses: List<String>,
    allowedSubjects: List<String>,
    allStudents: List<Student>,
    masterItems: List<CompetencyMasterItem>,
    writtenTests: List<CompetencyWrittenTest>,
    actorUid: String,
    actorName: String,
    onSaveWrittenTest: (CompetencyWrittenTest, Boolean) -> Unit
) {
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var selectedTestId by remember(writtenTests) { mutableStateOf(writtenTests.firstOrNull()?.id.orEmpty()) }
    var showNewTestDialog by remember { mutableStateOf(false) }

    val activeTest = writtenTests.firstOrNull { it.id == selectedTestId } ?: writtenTests.firstOrNull()
    val testStudents = remember(allStudents, activeTest) {
        if (activeTest == null) emptyList()
        else allStudents.filter {
            it.className.trim() == activeTest.className.trim() &&
                it.section.trim().equals(activeTest.section.trim(), ignoreCase = true)
        }.sortedWith(compareBy<Student> { it.rollNo.toIntOrNull() ?: 9999 }.thenBy { it.name })
    }

    val draftMarks = remember(activeTest?.id) {
        mutableStateMapOf<String, MutableMap<String, String>>().apply {
            activeTest?.studentScores?.forEach { (sid, sc) ->
                put(sid, sc.questionMarks.mapValues { it.value.toString() }.toMutableMap())
            }
        }
    }
    val draftAbsent = remember(activeTest?.id) {
        mutableStateMapOf<String, Boolean>().apply {
            activeTest?.studentScores?.forEach { (sid, sc) -> put(sid, sc.absent) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.35f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("लिखित दक्षता मूल्यांकन (Written Test)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                        Button(onClick = { showNewTestDialog = true }, modifier = Modifier.testTag("comp_new_written_test_btn")) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("नया टेस्ट")
                        }
                    }
                    if (writtenTests.isEmpty()) {
                        Text("अभी कोई लिखित परीक्षा निर्मित नहीं है। ऊपर 'नया टेस्ट' बटन से विषयगत लिखित परीक्षा बनाएँ।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(writtenTests, key = { it.id }) { wt ->
                                FilterChip(
                                    selected = activeTest?.id == wt.id,
                                    onClick = { selectedTestId = wt.id },
                                    label = { Text("${wt.testName} (${wt.className}-${wt.section})") }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeTest != null) {
            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = RoyalIndigo.copy(alpha = 0.06f))) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${activeTest.testName} • कक्षा ${activeTest.className}-${activeTest.section} • ${activeTest.subjectName}", fontWeight = FontWeight.Bold)
                        Text("दिनांक: ${activeTest.assessmentDateIso} | पूर्णांक: ${activeTest.maxMarks} | प्रश्न: ${activeTest.questions.size} | समय: ${activeTest.timeAllowedMinutes} मिनट", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            items(testStudents, key = { it.id }) { stu ->
                val isAb = draftAbsent[stu.id] ?: false
                val stuQMap = draftMarks.getOrPut(stu.id) { mutableMapOf() }
                val parsedDoubleMap = stuQMap.mapNotNull { (k, v) -> v.toDoubleOrNull()?.let { k to it } }.toMap()
                val previewScore = CompetencyAssessmentAnalyticsEngine.computeWrittenStudentScore(
                    student = stu,
                    questions = activeTest.questions,
                    questionMarks = parsedDoubleMap,
                    absent = isAb,
                    observation = ""
                )
                Card(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${stu.rollNo.ifBlank { "•" }} — ${stu.name}", fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (isAb) "अनुपस्थित (AB)" else "प्राप्तांक: ${previewScore.totalObtained}/${activeTest.maxMarks} (${String.format(Locale.US, "%.1f", previewScore.percentage)}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LevelPillBadge(previewScore.levelEnum)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = isAb, onCheckedChange = { draftAbsent[stu.id] = it })
                                Text("AB", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (!isAb) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(activeTest.questions) { q ->
                                    val qKey = q.questionNumber.toString()
                                    OutlinedTextField(
                                        value = stuQMap[qKey].orEmpty(),
                                        onValueChange = { txt ->
                                            val updated = stuQMap.toMutableMap()
                                            updated[qKey] = txt
                                            draftMarks[stu.id] = updated
                                        },
                                        label = { Text("Q${q.questionNumber} (${q.maxMarks.toInt()})") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.width(86.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val finalScores = mutableMapOf<String, WrittenTestStudentScore>()
                        testStudents.forEach { stu ->
                            val ab = draftAbsent[stu.id] ?: false
                            val parsed = draftMarks[stu.id].orEmpty().mapNotNull { (k, v) -> v.toDoubleOrNull()?.let { k to it } }.toMap()
                            if (ab || parsed.isNotEmpty()) {
                                finalScores[stu.id] = CompetencyAssessmentAnalyticsEngine.computeWrittenStudentScore(
                                    student = stu,
                                    questions = activeTest.questions,
                                    questionMarks = parsed,
                                    absent = ab,
                                    observation = ""
                                )
                            }
                        }
                        onSaveWrittenTest(
                            activeTest.copy(
                                studentScores = finalScores,
                                reviewStatus = CompetencyReviewStatus.SUBMITTED.name
                            ),
                            false
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("comp_save_written_marks_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("लिखित परीक्षा के अंक सहेजें")
                }
            }
        }
    }

    if (showNewTestDialog) {
        var testName by remember { mutableStateOf("") }
        var cls by remember { mutableStateOf(allowedClasses.firstOrNull() ?: "6") }
        var sec by remember { mutableStateOf("A") }
        var sub by remember { mutableStateOf(allowedSubjects.firstOrNull() ?: "Mathematics") }
        var dateIso by remember { mutableStateOf(todayIso) }
        var writtenType by remember { mutableStateOf(WrittenAssessmentType.SHORT_ANSWER) }
        var qCountText by remember { mutableStateOf("5") }
        var marksPerQText by remember { mutableStateOf("4") }
        var timeText by remember { mutableStateOf("40") }

        AlertDialog(
            onDismissRequest = { showNewTestDialog = false },
            title = { Text("नई लिखित दक्षता परीक्षा बनाएँ", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = testName, onValueChange = { testName = it }, label = { Text("परीक्षा का नाम (जैसे इकाई कार्यपत्रक-1)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = cls, onValueChange = { cls = it }, label = { Text("कक्षा (1-8)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = sec, onValueChange = { sec = it }, label = { Text("सेक्शन") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = sub, onValueChange = { sub = it }, label = { Text("विषय") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("दिनांक (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qCountText, onValueChange = { qCountText = it }, label = { Text("प्रश्न संख्या") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = marksPerQText, onValueChange = { marksPerQText = it }, label = { Text("अंक/प्रश्न") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = timeText, onValueChange = { timeText = it }, label = { Text("समय (मि.)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Text("परीक्षा प्रकार:", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(WrittenAssessmentType.entries) { wt ->
                            FilterChip(selected = writtenType == wt, onClick = { writtenType = wt }, label = { Text(wt.labelHi) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val qCnt = (qCountText.toIntOrNull() ?: 5).coerceIn(1, 30)
                        val mPerQ = (marksPerQText.toDoubleOrNull() ?: 4.0).coerceIn(1.0, 20.0)
                        val subComps = CompetencyAssessmentAnalyticsEngine.filterMasterForClassAndSubject(masterItems, cls, sub)
                        val questions = (1..qCnt).map { idx ->
                            val linked = subComps.getOrNull((idx - 1) % subComps.size.coerceAtLeast(1))
                            WrittenTestQuestionDef(
                                questionNumber = idx,
                                maxMarks = mPerQ,
                                competencyId = linked?.id.orEmpty(),
                                competencyTitle = linked?.displayTitle.orEmpty(),
                                domainColumn = linked?.domainColumn ?: CompetencyDomainColumn.WRITING.name
                            )
                        }
                        if (testName.isNotBlank()) {
                            onSaveWrittenTest(
                                CompetencyWrittenTest(
                                    academicSession = "2026-27",
                                    assessmentPeriod = "Unit Test",
                                    testName = testName.trim(),
                                    writtenType = writtenType.name,
                                    className = cls.trim(),
                                    section = sec.trim().ifBlank { "A" },
                                    subjectName = sub.trim(),
                                    assessmentDateIso = dateIso.trim(),
                                    maxMarks = qCnt * mPerQ,
                                    timeAllowedMinutes = (timeText.toIntOrNull() ?: 40).coerceIn(5, 240),
                                    teacherUid = actorUid,
                                    teacherName = actorName,
                                    questions = questions,
                                    reviewStatus = CompetencyReviewStatus.DRAFT.name
                                ),
                                false
                            )
                            showNewTestDialog = false
                        }
                    }
                ) { Text("बनाएँ") }
            },
            dismissButton = { TextButton(onClick = { showNewTestDialog = false }) { Text("रद्द करें") } }
        )
    }
}

@Composable
private fun RubricSelectorRow(
    title: String,
    selected: CompetencyAchievementLevel,
    onSelect: (CompetencyAchievementLevel) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        RubricLevelChipRow(selected = selected, onSelect = onSelect)
    }
}

@Composable
private fun RubricLevelChipRow(
    selected: CompetencyAchievementLevel,
    onSelect: (CompetencyAchievementLevel) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(CompetencyAchievementLevel.entries) { lvl ->
            FilterChip(
                selected = selected == lvl,
                onClick = { onSelect(lvl) },
                label = {
                    val txt = if (lvl.isAssessed) "${lvl.shortCode} ${lvl.labelHi}" else "मूल्यांकन शेष"
                    Text(txt, style = MaterialTheme.typography.labelSmall)
                }
            )
        }
    }
}
