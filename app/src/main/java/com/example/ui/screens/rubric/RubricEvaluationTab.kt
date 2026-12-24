package com.example.ui.screens.rubric

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import com.example.data.model.AssessmentRubricDoc
import com.example.data.model.EffectivePermissions
import com.example.data.model.LearningLevel
import com.example.data.model.LearningOutcomeDoc
import com.example.data.model.MpBoardAssessmentType
import com.example.data.model.MpBoardGradeBand
import com.example.data.model.RubricEvaluationStatus
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.model.StudentCriterionScore
import com.example.data.model.StudentRubricEvaluationDoc
import com.example.data.model.StudentRubricRow
import com.example.ui.components.ExamClassSubjectSectionBar
import com.example.ui.components.ExamSectionTabItem
import com.example.ui.components.SectionSetupCopyDialog
import com.example.ui.components.UnsavedExamMarksConfirmationDialog
import com.example.util.ExamSectionCopyEngine
import com.example.util.MpBoardRubricEngine
import com.example.util.ResolvedExamAccess
import com.example.util.SectionCopyDirection
import com.example.util.SectionCopyMode

/**
 * Tab 0 (Teacher Login primary workflow):
 * - Class / Section / Subject / Assessment Type / Rubric selectors
 * - Fast mobile-friendly Rubric Evaluation Grid with clickable 4-Level Chips (L4–L1) + Numeric Marks toggle
 * - Instant auto-calculation of Total Score, %, MP Board Grade (A+–E), Learning Level, Achieved vs Non-Achieved LOs, & Remedial Tag
 * - Save Draft & Submit for Principal Review (locks sheet unless returned)
 * - Live Teacher Class Analytics card
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RubricEvaluationTab(
    settings: SchoolSettings,
    permissions: EffectivePermissions,
    students: List<Student>,
    learningOutcomes: List<LearningOutcomeDoc>,
    rubrics: List<AssessmentRubricDoc>,
    evaluationSheets: List<StudentRubricEvaluationDoc>,
    isBusy: Boolean,
    onSaveOrSubmitSheet: (
        sheet: StudentRubricEvaluationDoc,
        rows: List<StudentRubricRow>,
        submitToPrincipal: Boolean
    ) -> Unit,
    resolvedAccess: ResolvedExamAccess? = null,
    onCopyRubricSetup: (
        activeSheet: StudentRubricEvaluationDoc,
        targetOrSourceSections: List<String>,
        mode: SectionCopyMode,
        direction: SectionCopyDirection,
        allSheets: List<StudentRubricEvaluationDoc>,
        onCompleted: () -> Unit
    ) -> Unit = { _, _, _, _, _, done -> done() }
) {
    val schoolWideAccess = resolvedAccess?.hasSchoolWideAccess ?: true

    val availableClasses = remember(students, settings, resolvedAccess, schoolWideAccess) {
        if (!schoolWideAccess && resolvedAccess != null) {
            (resolvedAccess.allowedClassNames + resolvedAccess.homeroomSections.map { it.normalizedClass })
                .filter { it.isNotBlank() }
                .distinct()
                .sortedBy { it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 99 }
        } else {
            val fromStudents = students.map { it.className.trim() }.filter { it.isNotBlank() }
            (fromStudents + settings.effectiveClasses + listOf("6", "7", "8"))
                .distinct()
                .sortedBy { it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 99 }
        }
    }

    var selectedClass by remember(availableClasses) {
        mutableStateOf(availableClasses.firstOrNull { it == "6" } ?: availableClasses.firstOrNull() ?: "6")
    }
    val subjectsForClass = remember(selectedClass, resolvedAccess, schoolWideAccess) {
        if (schoolWideAccess || resolvedAccess == null) {
            MpBoardRubricEngine.SUPPORTED_SUBJECTS
        } else {
            val mapped = resolvedAccess.subjectsForClass(selectedClass)
            if (mapped.isNotEmpty()) mapped
            else if (resolvedAccess.homeroomSections.any { it.normalizedClass.equals(selectedClass, ignoreCase = true) }) {
                MpBoardRubricEngine.SUPPORTED_SUBJECTS
            } else emptyList()
        }
    }
    var selectedSubject by remember(subjectsForClass) {
        mutableStateOf(subjectsForClass.firstOrNull() ?: MpBoardRubricEngine.SUPPORTED_SUBJECTS.first())
    }
    val sectionsForClass = remember(selectedClass, selectedSubject, students, settings, resolvedAccess, schoolWideAccess) {
        val schoolSecs = settings.effectiveSectionsForClass(selectedClass, students).ifEmpty { listOf("A") }
        if (schoolWideAccess || resolvedAccess == null) {
            schoolSecs
        } else {
            val bySubject = resolvedAccess.sectionsForClassAndSubject(selectedClass, selectedSubject)
            val byClass = resolvedAccess.sectionsForClass(selectedClass)
            (bySubject + byClass).distinct().sorted().ifEmpty { listOf("A") }
        }
    }
    var selectedSection by remember(selectedClass, sectionsForClass) {
        mutableStateOf(sectionsForClass.firstOrNull() ?: "A")
    }
    var selectedType by remember { mutableStateOf(MpBoardAssessmentType.PRATIBHA_PARV) }
    var numericMarksMode by remember { mutableStateOf(false) }
    var copyDirection by remember { mutableStateOf<SectionCopyDirection?>(null) }

    val groupedClassSubjects = remember(resolvedAccess, availableClasses, sectionsForClass, schoolWideAccess) {
        resolvedAccess?.buildGroupedClassSubjects(
            defaultSubjectsByClass = availableClasses.associateWith { MpBoardRubricEngine.SUPPORTED_SUBJECTS },
            availableAllClasses = availableClasses,
            availableSections = sectionsForClass
        ).orEmpty()
    }
    val selectedGroup = remember(groupedClassSubjects, selectedClass, selectedSubject, sectionsForClass, schoolWideAccess) {
        groupedClassSubjects.firstOrNull {
            it.className.equals(selectedClass, ignoreCase = true) &&
                com.example.util.ExamTeacherAccessResolver.subjectsMatch(it.subjectName, selectedSubject)
        } ?: com.example.util.ExamClassSubjectGroup(
            className = selectedClass,
            subjectName = selectedSubject,
            canonicalSubjectKey = com.example.util.ExamTeacherAccessResolver.canonicalSubjectKey(selectedSubject),
            sections = sectionsForClass,
            isAssignedViaMapping = !schoolWideAccess
        )
    }

    val matchingRubrics = remember(rubrics, selectedClass, selectedSubject) {
        val exact = rubrics.filter {
            it.active &&
                it.className.equals(selectedClass, ignoreCase = true) &&
                com.example.util.ExamTeacherAccessResolver.subjectsMatch(it.subject, selectedSubject)
        }
        exact.ifEmpty {
            rubrics.filter { it.active && com.example.util.ExamTeacherAccessResolver.subjectsMatch(it.subject, selectedSubject) }
        }.ifEmpty { rubrics.filter { it.active } }
    }

    var selectedRubricId by remember(matchingRubrics) {
        mutableStateOf(matchingRubrics.firstOrNull()?.id.orEmpty())
    }
    val activeRubric = remember(matchingRubrics, selectedRubricId) {
        matchingRubrics.firstOrNull { it.id == selectedRubricId } ?: matchingRubrics.firstOrNull()
    }
    val criteria = remember(activeRubric) { activeRubric?.parsedCriteria.orEmpty() }
    val gradingBands: List<MpBoardGradeBand> = remember(settings) { settings.parsedMpBoardGradingBands }

    val classStudents = remember(students, selectedClass, selectedSection) {
        students.filter {
            it.className.trim().equals(selectedClass.trim(), ignoreCase = true) &&
                it.section.trim().equals(selectedSection.trim(), ignoreCase = true)
        }.sortedWith(compareBy<Student>({ it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }, { it.name.lowercase() }))
    }

    val existingSheet = remember(
        evaluationSheets,
        selectedClass,
        selectedSection,
        selectedSubject,
        selectedType,
        activeRubric
    ) {
        evaluationSheets.firstOrNull {
            it.className.equals(selectedClass, ignoreCase = true) &&
                it.section.equals(selectedSection, ignoreCase = true) &&
                com.example.util.ExamTeacherAccessResolver.subjectsMatch(it.subject, selectedSubject) &&
                it.assessmentType.equals(selectedType.name, ignoreCase = true) &&
                (activeRubric == null || it.rubricId == activeRubric.id)
        }
    }

    val sheetStatus = existingSheet?.statusEnum ?: RubricEvaluationStatus.DRAFT
    val isLocked = existingSheet != null && !sheetStatus.isEditableByTeacher
    val teacherCanEditSectionSubject = if (resolvedAccess == null || schoolWideAccess) {
        permissions.canEvaluateRubrics
    } else {
        resolvedAccess.canEditMarksOrSetup(selectedClass, selectedSection, selectedSubject)
    }
    val canEditScores = teacherCanEditSectionSubject && !isLocked

    val draftScores = remember { mutableStateMapOf<String, Map<String, StudentCriterionScore>>() }
    val draftRemarks = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(existingSheet?.id, existingSheet?.updatedAt, selectedClass, selectedSection, selectedSubject, selectedType, activeRubric?.id) {
        draftScores.clear()
        draftRemarks.clear()
        existingSheet?.parsedStudentRows?.forEach { row ->
            draftScores[row.studentId] = row.criterionScores.associateBy { it.criterionId }
            if (row.teacherRemark.isNotBlank()) {
                draftRemarks[row.studentId] = row.teacherRemark
            }
        }
    }

    val hasUnsavedChanges = remember(
        draftScores.toMap(),
        draftRemarks.toMap(),
        existingSheet,
        canEditScores
    ) {
        if (!canEditScores) false
        else {
            val savedRowsById = existingSheet?.parsedStudentRows?.associateBy { it.studentId }.orEmpty()
            val anyScoreChanged = draftScores.any { (stuId, curMap) ->
                val savedMap = savedRowsById[stuId]?.criterionScores?.associateBy { it.criterionId }.orEmpty()
                curMap.size != savedMap.size || curMap.any { (cId, sc) ->
                    val prev = savedMap[cId]
                    prev == null || prev.level != sc.level || prev.marksObtained != sc.marksObtained
                }
            }
            val anyRemarkChanged = draftRemarks.any { (stuId, rem) ->
                rem != (savedRowsById[stuId]?.teacherRemark.orEmpty())
            }
            anyScoreChanged || anyRemarkChanged
        }
    }

    var pendingSwitchLabel by remember { mutableStateOf("") }
    var pendingSwitchAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun requestSafeSwitch(targetLabel: String, action: () -> Unit) {
        if (hasUnsavedChanges) {
            pendingSwitchLabel = targetLabel
            pendingSwitchAction = action
        } else {
            action()
        }
    }

    val sectionTabs = remember(sectionsForClass, students, evaluationSheets, selectedClass, selectedSubject, selectedType, activeRubric) {
        sectionsForClass.map { sec ->
            val secTotal = students.count {
                it.className.trim().equals(selectedClass, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true)
            }
            val secSheet = evaluationSheets.firstOrNull {
                it.className.equals(selectedClass, ignoreCase = true) &&
                    it.section.equals(sec, ignoreCase = true) &&
                    com.example.util.ExamTeacherAccessResolver.subjectsMatch(it.subject, selectedSubject) &&
                    it.assessmentType.equals(selectedType.name, ignoreCase = true) &&
                    (activeRubric == null || it.rubricId == activeRubric.id)
            }
            val evalCount = secSheet?.evaluatedCount ?: secSheet?.parsedStudentRows?.count { it.evaluated } ?: 0
            ExamSectionTabItem(
                section = sec,
                enteredCount = evalCount,
                totalCount = secTotal,
                statusLabel = secSheet?.status ?: "DRAFT",
                isLocked = secSheet != null && !secSheet.statusEnum.isEditableByTeacher
            )
        }
    }

    val allSectionsInSchoolForClass = remember(selectedClass, students, settings, sectionsForClass) {
        (settings.effectiveSectionsForClass(selectedClass, students) + sectionsForClass)
            .map { it.trim().ifBlank { "A" }.uppercase() }
            .distinct()
            .sorted()
    }
    val allowedCopySections = remember(schoolWideAccess, resolvedAccess, selectedClass, selectedSubject, allSectionsInSchoolForClass) {
        if (schoolWideAccess || resolvedAccess == null) {
            allSectionsInSchoolForClass.toSet()
        } else {
            resolvedAccess.sectionsForClassAndSubject(selectedClass, selectedSubject).map { it.uppercase() }.toSet()
        }
    }

    val computedRows: List<StudentRubricRow> = classStudents.map { student ->
        val scoreMap = draftScores[student.id].orEmpty()
        MpBoardRubricEngine.evaluateStudentRow(
            student = student,
            criteria = criteria,
            existingScoresByCriterionId = scoreMap,
            teacherRemark = draftRemarks[student.id].orEmpty(),
            gradingBands = gradingBands
        )
    }

    val evaluatedRows = computedRows.filter { it.evaluated }
    val liveAvgPct = if (evaluatedRows.isNotEmpty()) {
        ((evaluatedRows.map { it.percentage }.average()) * 10.0).toInt() / 10.0
    } else 0.0
    val liveRemedialCount = evaluatedRows.count { it.remedialFlagged }
    val liveL4 = evaluatedRows.count { it.overallLevelEnum == LearningLevel.LEVEL_4 }
    val liveL3 = evaluatedRows.count { it.overallLevelEnum == LearningLevel.LEVEL_3 }
    val liveL2 = evaluatedRows.count { it.overallLevelEnum == LearningLevel.LEVEL_2 }
    val liveL1 = evaluatedRows.count { it.overallLevelEnum == LearningLevel.LEVEL_1 }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Selector Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(16.dp)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "विद्यार्थी रुब्रिक मूल्यांकन (Student Rubric Grid)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "कक्षा, सेक्शन, विषय व परीक्षा चुनकर 1–4 स्तर या अंक दर्ज करें",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        RubricStatusPill(sheetStatus)
                    }

                    // Multi-Section Class + Subject + Progress Pills Bar
                    if (sectionTabs.isNotEmpty()) {
                        ExamClassSubjectSectionBar(
                            groups = groupedClassSubjects,
                            selectedGroup = selectedGroup,
                            onSelectGroup = { grp ->
                                requestSafeSwitch(grp.displayTitle) {
                                    selectedClass = grp.className
                                    selectedSubject = grp.subjectName
                                    if (grp.sections.isNotEmpty() && selectedSection !in grp.sections) {
                                        selectedSection = grp.sections.first()
                                    }
                                }
                            },
                            sectionTabs = sectionTabs,
                            selectedSection = selectedSection,
                            isCombinedAllSectionsSelected = false,
                            showCombinedOption = false,
                            onSelectSection = { sec ->
                                requestSafeSwitch("कक्षा $selectedClass-$sec") {
                                    selectedSection = sec
                                }
                            },
                            headerTitleHi = "कक्षा • विषय • सेक्शन प्रगति (अवधि: ${selectedType.labelHi})"
                        )
                    }

                    // Class Picker (when School-Wide or changing across classes)
                    Text("कक्षा (Class)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = {
                                    requestSafeSwitch("कक्षा $cls") { selectedClass = cls }
                                },
                                label = { Text("कक्षा $cls") }
                            )
                        }
                    }

                    // Subject Picker
                    Text("विषय (Subject)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjectsForClass) { subj ->
                            FilterChip(
                                selected = com.example.util.ExamTeacherAccessResolver.subjectsMatch(selectedSubject, subj),
                                onClick = {
                                    requestSafeSwitch(subj) { selectedSubject = subj }
                                },
                                label = { Text(MpBoardRubricEngine.SUBJECT_LABELS_HI[subj] ?: subj) }
                            )
                        }
                    }

                    // Assessment Type Picker
                    Text("मूल्यांकन प्रकार (Assessment Type)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MpBoardAssessmentType.entries) { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = {
                                    requestSafeSwitch(type.labelHi) { selectedType = type }
                                },
                                label = { Text(type.labelHi) }
                            )
                        }
                    }

                    // Rubric Picker + Numeric Mode Toggle
                    if (matchingRubrics.size > 1) {
                        Text("रुब्रिक टेम्पलेट (Rubric)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(matchingRubrics) { r ->
                                FilterChip(
                                    selected = activeRubric?.id == r.id,
                                    onClick = {
                                        requestSafeSwitch(r.titleHi.ifBlank { r.titleEn }) { selectedRubricId = r.id }
                                    },
                                    label = { Text(r.titleHi.ifBlank { r.titleEn }, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeRubric?.titleHi?.ifBlank { activeRubric.titleEn } ?: "कोई रुब्रिक उपलब्ध नहीं",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "मानदंड: ${criteria.size} · पूर्णांक: ${criteria.sumOf { it.maxMarks }} · मैप्ड LO: ${activeRubric?.mappedLoCodes?.joinToString(", ").orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("अंक मोड", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.width(6.dp))
                            Switch(
                                checked = numericMarksMode,
                                onCheckedChange = { numericMarksMode = it },
                                modifier = Modifier.testTag("rubric_numeric_mode_switch")
                            )
                        }
                    }

                    // Copy / Import Rubric Setup across Sections (when 2+ sections exist for same Class + Subject)
                    if (activeRubric != null && teacherCanEditSectionSubject && allowedCopySections.size >= 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { copyDirection = SectionCopyDirection.PUSH_COPY_TO_OTHERS },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("rubric_copy_to_sections_btn")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "अन्य सेक्शन में कॉपी", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("अन्य सेक्शन में कॉपी", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { copyDirection = SectionCopyDirection.PULL_IMPORT_FROM_SECTION },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("rubric_import_from_section_btn")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = "अन्य सेक्शन से इम्पोर्ट", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("सेक्शन से इम्पोर्ट", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Returned remark / Locked banner
        if (sheetStatus == RubricEvaluationStatus.RETURNED && !existingSheet?.reviewRemark.isNullOrBlank()) {
            item {
                Surface(
                    color = Color(0xFFFFF3CD),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFD97706)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = Color(0xFFB45309))
                        Column {
                            Text("प्राचार्य द्वारा सुधार हेतु वापस (Returned)", fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                            Text("टिप्पणी: ${existingSheet?.reviewRemark.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF78350F))
                        }
                    }
                }
            }
        } else if (isLocked) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(
                            text = "यह मूल्यांकन शीट '${sheetStatus.labelHi}' स्थिति में लॉक है। केवल प्राचार्य/सुपर एडमिन द्वारा सुधार हेतु वापस करने पर ही संपादन संभव है।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // 2. Live Teacher Class Analytics Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "लाइव कक्षा विश्लेषण · कक्षा $selectedClass-$selectedSection ($selectedSubject)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniMetricTile("मूल्यांकित", "${evaluatedRows.size}/${classStudents.size}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MiniMetricTile("औसत %", "$liveAvgPct%", Color(0xFF1D4ED8), Modifier.weight(1f))
                        MiniMetricTile("उपचारात्मक", "$liveRemedialCount", Color(0xFFDC2626), Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LevelCountPill("L4 दक्ष: $liveL4", Color(0xFF15803D), Modifier.weight(1f))
                        LevelCountPill("L3 प्रग.: $liveL3", Color(0xFF1D4ED8), Modifier.weight(1f))
                        LevelCountPill("L2 औसत: $liveL2", Color(0xFFD97706), Modifier.weight(1f))
                        LevelCountPill("L1 उपचा.: $liveL1", Color(0xFFDC2626), Modifier.weight(1f))
                    }
                    if (classStudents.isNotEmpty()) {
                        LinearProgressIndicator(
                            progress = { (evaluatedRows.size.toFloat() / classStudents.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }

        // 3. Action Buttons (Save Draft + Submit for Principal Review)
        if (permissions.canEvaluateRubrics && activeRubric != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val baseSheet = (existingSheet ?: StudentRubricEvaluationDoc()).copy(
                                academicYear = settings.academicSession.ifBlank { "2026-27" },
                                wing = MpBoardRubricEngine.wingForClass(selectedClass),
                                className = selectedClass,
                                section = selectedSection,
                                subject = selectedSubject,
                                assessmentType = selectedType.name,
                                rubricId = activeRubric.id,
                                rubricTitle = activeRubric.titleHi.ifBlank { activeRubric.titleEn },
                                maxTotalMarks = criteria.sumOf { it.maxMarks }
                            )
                            onSaveOrSubmitSheet(baseSheet, computedRows, false)
                        },
                        enabled = !isBusy && canEditScores && classStudents.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("rubric_save_draft_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ड्राफ्ट सेव करें")
                    }

                    Button(
                        onClick = {
                            val baseSheet = (existingSheet ?: StudentRubricEvaluationDoc()).copy(
                                academicYear = settings.academicSession.ifBlank { "2026-27" },
                                wing = MpBoardRubricEngine.wingForClass(selectedClass),
                                className = selectedClass,
                                section = selectedSection,
                                subject = selectedSubject,
                                assessmentType = selectedType.name,
                                rubricId = activeRubric.id,
                                rubricTitle = activeRubric.titleHi.ifBlank { activeRubric.titleEn },
                                maxTotalMarks = criteria.sumOf { it.maxMarks }
                            )
                            onSaveOrSubmitSheet(baseSheet, computedRows, true)
                        },
                        enabled = !isBusy && canEditScores && evaluatedRows.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("rubric_submit_review_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("प्राचार्य को सबमिट")
                    }
                }
            }
        }

        // 4. Student Evaluation Cards
        if (classStudents.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "कक्षा $selectedClass-$selectedSection में कोई विद्यार्थी रिकॉर्ड नहीं मिला। कृपया अन्य कक्षा/सेक्शन चुनें।",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(computedRows, key = { it.studentId }) { row ->
                StudentRubricEvalCard(
                    row = row,
                    criteria = criteria,
                    numericMarksMode = numericMarksMode,
                    enabled = canEditScores,
                    onUpdateCriterion = { criterion, newLevel, newMarks ->
                        val current = draftScores[row.studentId].orEmpty().toMutableMap()
                        current[criterion.criterionId] = StudentCriterionScore(
                            criterionId = criterion.criterionId,
                            level = newLevel,
                            marksObtained = newMarks,
                            maxMarks = criterion.maxMarks,
                            mappedLoCodes = criterion.mappedLoCodes
                        )
                        draftScores[row.studentId] = current
                    },
                    onUpdateRemark = { remark ->
                        draftRemarks[row.studentId] = remark
                    }
                )
            }
        }
    }

    val activeCopyDir = copyDirection
    if (activeCopyDir != null && activeRubric != null) {
        val sourceSheet = (existingSheet ?: StudentRubricEvaluationDoc()).copy(
            academicYear = settings.academicSession.ifBlank { "2026-27" },
            wing = MpBoardRubricEngine.wingForClass(selectedClass),
            className = selectedClass,
            section = selectedSection,
            subject = selectedSubject,
            assessmentType = selectedType.name,
            rubricId = activeRubric.id,
            rubricTitle = activeRubric.titleHi.ifBlank { activeRubric.titleEn },
            maxTotalMarks = criteria.sumOf { it.maxMarks }
        )
        val candidates = remember(activeCopyDir, sourceSheet, allSectionsInSchoolForClass, evaluationSheets, allowedCopySections) {
            ExamSectionCopyEngine.buildRubricCopyCandidates(
                sourceSheet = sourceSheet,
                availableSections = allSectionsInSchoolForClass,
                allSheets = evaluationSheets,
                direction = activeCopyDir,
                allowedTargetSections = allowedCopySections
            )
        }
        SectionSetupCopyDialog(
            visible = true,
            direction = activeCopyDir,
            contextHeaderLabel = "कक्षा $selectedClass • $selectedSubject (${selectedType.labelHi})",
            activeSectionLabel = "कक्षा $selectedClass-$selectedSection",
            sourceSetupSummaryText = "रुब्रिक: ${sourceSheet.rubricTitle} (${sourceSheet.maxTotalMarks} अंक)",
            candidates = candidates,
            onConfirm = { pickedSections, mode ->
                onCopyRubricSetup(
                    sourceSheet,
                    pickedSections,
                    mode,
                    activeCopyDir,
                    evaluationSheets
                ) {
                    copyDirection = null
                }
            },
            onDismiss = { copyDirection = null }
        )
    }

    UnsavedExamMarksConfirmationDialog(
        visible = pendingSwitchAction != null,
        pendingTargetLabel = pendingSwitchLabel,
        onSaveAndSwitch = {
            if (activeRubric != null) {
                val baseSheet = (existingSheet ?: StudentRubricEvaluationDoc()).copy(
                    academicYear = settings.academicSession.ifBlank { "2026-27" },
                    wing = MpBoardRubricEngine.wingForClass(selectedClass),
                    className = selectedClass,
                    section = selectedSection,
                    subject = selectedSubject,
                    assessmentType = selectedType.name,
                    rubricId = activeRubric.id,
                    rubricTitle = activeRubric.titleHi.ifBlank { activeRubric.titleEn },
                    maxTotalMarks = criteria.sumOf { it.maxMarks }
                )
                onSaveOrSubmitSheet(baseSheet, computedRows, false)
            }
            val action = pendingSwitchAction
            pendingSwitchAction = null
            action?.invoke()
        },
        onDiscardAndSwitch = {
            draftScores.clear()
            draftRemarks.clear()
            val action = pendingSwitchAction
            pendingSwitchAction = null
            action?.invoke()
        },
        onDismiss = { pendingSwitchAction = null }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentRubricEvalCard(
    row: StudentRubricRow,
    criteria: List<com.example.data.model.RubricCriterion>,
    numericMarksMode: Boolean,
    enabled: Boolean,
    onUpdateCriterion: (com.example.data.model.RubricCriterion, Int, Double) -> Unit,
    onUpdateRemark: (String) -> Unit
) {
    val levelColor = Color(row.overallLevelEnum.colorHex)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (row.remedialFlagged) 1.5.dp else 1.dp,
            color = if (row.remedialFlagged) Color(0xFFDC2626) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_rubric_card_${row.studentId}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header row: student identity + live grade/level badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${row.rollNo.ifBlank { "-" }}. ${row.studentName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "स्कॉलर: ${row.scholarNo.ifBlank { "-" }} · कुल: ${row.totalScore}/${row.maxTotalScore.toInt()} (${row.percentage}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (row.evaluated) {
                    Surface(
                        color = levelColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, levelColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Grade ${row.mpBoardGrade}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = levelColor
                            )
                            Text(
                                text = row.overallLevelEnum.shortBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = levelColor
                            )
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "लंबित (Pending)",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            if (row.remedialFlagged) {
                Surface(
                    color = Color(0xFFFEE2E2),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = Color(0xFFB91C1C), modifier = Modifier.size(16.dp))
                        Text(
                            text = "उपचारात्मक शिक्षण आवश्यक (Remedial Support Auto-Tagged · ${row.mpBoardGrade} / ${row.overallLevelEnum.shortBadge})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF991B1B)
                        )
                    }
                }
            }

            HorizontalDivider()

            // Criterion rows (4-level chips or numeric marks input)
            criteria.forEach { criterion ->
                val currentScore = row.criterionScores.firstOrNull { it.criterionId == criterion.criterionId }
                val selectedLvl = currentScore?.level ?: 0
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${criterion.titleHi.ifBlank { criterion.titleEn }} (${criterion.mappedLoCodes.joinToString(",")})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "अधिकतम ${criterion.maxMarks}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!numericMarksMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                LearningLevel.LEVEL_4,
                                LearningLevel.LEVEL_3,
                                LearningLevel.LEVEL_2,
                                LearningLevel.LEVEL_1
                            ).forEach { lvl ->
                                val isSel = selectedLvl == lvl.levelNumber
                                val chipColor = Color(lvl.colorHex)
                                Surface(
                                    color = if (isSel) chipColor else chipColor.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (isSel) chipColor else chipColor.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = enabled) {
                                            val marks = MpBoardRubricEngine.levelToMarks(lvl.levelNumber, criterion.maxMarks)
                                            onUpdateCriterion(criterion, lvl.levelNumber, marks)
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                        Text(
                                            text = "L${lvl.levelNumber}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSel) Color.White else chipColor
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        var textVal by remember(row.studentId, criterion.criterionId, currentScore?.marksObtained) {
                            mutableStateOf(
                                if ((currentScore?.level ?: 0) > 0) currentScore?.marksObtained?.toString().orEmpty() else ""
                            )
                        }
                        OutlinedTextField(
                            value = textVal,
                            onValueChange = { raw ->
                                textVal = raw
                                val parsed = raw.toDoubleOrNull()
                                if (parsed != null) {
                                    val clamped = parsed.coerceIn(0.0, criterion.maxMarks.toDouble())
                                    val autoLvl = MpBoardRubricEngine.marksToLevel(clamped, criterion.maxMarks)
                                    onUpdateCriterion(criterion, autoLvl, clamped)
                                }
                            },
                            enabled = enabled,
                            singleLine = true,
                            label = { Text("प्राप्तांक (0 – ${criterion.maxMarks})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Achieved vs Pending LO Chips
            if (row.evaluated) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.achievedLoCodes.forEach { code ->
                        Surface(
                            color = Color(0xFFDCFCE7),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF15803D), modifier = Modifier.size(14.dp))
                                Text(code, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF166534))
                            }
                        }
                    }
                    row.nonAchievedLoCodes.forEach { code ->
                        Surface(
                            color = Color(0xFFFEE2E2),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "✗ $code (उपचारात्मक)",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF991B1B)
                            )
                        }
                    }
                }
            }

            // Bilingual teacher remark / remedial note
            OutlinedTextField(
                value = row.teacherRemark,
                onValueChange = onUpdateRemark,
                enabled = enabled,
                singleLine = true,
                label = { Text("शिक्षक टिप्पणी / उपचारात्मक कार्ययोजना (Hindi/English)") },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun RubricStatusPill(status: RubricEvaluationStatus) {
    val (bg, fg) = when (status) {
        RubricEvaluationStatus.APPROVED -> Color(0xFFDCFCE7) to Color(0xFF166534)
        RubricEvaluationStatus.SUBMITTED -> Color(0xFFDBEAFE) to Color(0xFF1E40AF)
        RubricEvaluationStatus.RETURNED -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        RubricEvaluationStatus.DRAFT -> Color(0xFFF1F5F9) to Color(0xFF334155)
    }
    Surface(color = bg, shape = RoundedCornerShape(999.dp)) {
        Text(
            text = status.labelHi,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
internal fun MiniMetricTile(title: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
internal fun LevelCountPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
            .padding(vertical = 5.dp, horizontal = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
