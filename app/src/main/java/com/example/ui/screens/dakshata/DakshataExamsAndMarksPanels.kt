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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Undo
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DAKSHATA_DEFAULT_SECTIONS
import com.example.data.model.DakshataCompetency
import com.example.data.model.DakshataExam
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataExamStatus
import com.example.data.model.DakshataExamType
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.MarkEntryStatus
import com.example.data.model.MarksAuditEntry
import com.example.data.model.MarksSheetStatus
import com.example.data.model.Student
import com.example.data.model.StudentMarkCell
import com.example.data.model.todayDdMmYyyyIst
import com.example.ui.components.ArchivedExamDisplayRow
import com.example.ui.components.ArchivedExamsSectionCard
import com.example.ui.components.ExamClassSubjectSectionBar
import com.example.ui.components.ExamSectionTabItem
import com.example.ui.components.SectionSetupCopyDialog
import com.example.ui.components.UnsavedExamMarksConfirmationDialog
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.DakshataCalculationEngine
import com.example.util.ExamClassSubjectGroup
import com.example.util.ExamSectionCopyEngine
import com.example.util.ExamTeacherAccessResolver
import com.example.util.ResolvedExamAccess
import com.example.util.SectionCopyDirection
import com.example.util.SectionCopyMode
import com.example.util.TeacherClassAccessScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun DakshataExamsPanel(
    isPrincipalOrAdmin: Boolean,
    hasSchoolWideAccess: Boolean,
    resolvedAccess: ResolvedExamAccess,
    allowedClasses: List<String>,
    assignedSubjectsForTeacher: List<String>,
    students: List<Student>,
    examConfig: DakshataExamConfig,
    exams: List<DakshataExam>,
    marksSheets: List<DakshataMarksSheet>,
    competencies: List<DakshataCompetency>,
    onSaveExam: (DakshataExam) -> Unit,
    onDeleteExam: (String) -> Unit,
    onCopyExamSetup: (
        activeExam: DakshataExam,
        targetOrSourceSections: List<String>,
        mode: SectionCopyMode,
        direction: SectionCopyDirection,
        allExams: List<DakshataExam>,
        allSheets: List<DakshataMarksSheet>,
        onCompleted: () -> Unit
    ) -> Unit,
    onJumpToMarks: () -> Unit,
    canDeleteExam: Boolean = isPrincipalOrAdmin || resolvedAccess.canDelete,
    isSuperAdmin: Boolean = false,
    archivedExams: List<DakshataExam> = emptyList(),
    onRequestDeleteExam: (DakshataExam) -> Unit = { onDeleteExam(it.id) },
    onRestoreExam: (DakshataExam) -> Unit = {},
    onRequestPermanentDeleteExam: (DakshataExam) -> Unit = {}
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var filterType by remember { mutableStateOf<DakshataExamType?>(null) }
    var copyDialogExam by remember { mutableStateOf<DakshataExam?>(null) }
    var copyDirection by remember { mutableStateOf(SectionCopyDirection.PUSH_COPY_TO_OTHERS) }

    val filteredExams = remember(exams, filterType) {
        if (filterType == null) exams else exams.filter { it.examTypeEnum == filterType }
    }
    val utTrends = remember(exams, marksSheets) {
        DakshataCalculationEngine.computeUnitTestTrends(exams, marksSheets)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("परीक्षा एवं इकाई परीक्षण प्रबंधन", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Unit Tests, Quarterly, Half-Yearly, Annual & Custom", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (resolvedAccess.canCreate || isPrincipalOrAdmin) {
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("dakshata_create_exam_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("नई परीक्षा")
                    }
                }
            }
        }

        // Exam Type Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterType == null,
                        onClick = { filterType = null },
                        label = { Text("सभी (${exams.size})") }
                    )
                }
                items(DakshataExamType.entries) { type ->
                    FilterChip(
                        selected = filterType == type,
                        onClick = { filterType = type },
                        label = { Text(type.englishLabel) }
                    )
                }
            }
        }

        // Unit Test Trend Card
        if (utTrends.testPoints.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = EmeraldPresentContainer.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("इकाई परीक्षण प्रगति विश्लेषण (Unit Test Trends)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "औसत: ${DakshataCalculationEngine.formatNumber(utTrends.averagePercent)}%  •  सुधार: ${if (utTrends.improvementDeltaPercent >= 0) "+" else ""}${DakshataCalculationEngine.formatNumber(utTrends.improvementDeltaPercent)}%",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        utTrends.testPoints.forEach { (label, pct) ->
                            ProgressPercentRow(label, pct)
                        }
                        if (utTrends.topicWeakAreas.isNotEmpty()) {
                            Text(
                                "कमजोर टॉपिक: ${utTrends.topicWeakAreas.take(3).joinToString { "${it.first} (${DakshataCalculationEngine.formatNumber(it.second)}%)" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonAbsent
                            )
                        }
                    }
                }
            }
        }

        if (filteredExams.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("अभी कोई परीक्षा दर्ज नहीं है", fontWeight = FontWeight.Bold)
                        Text("नई यूनिट टेस्ट, त्रैमासिक, अर्धवार्षिक या वार्षिक परीक्षा बनाने के लिए 'नई परीक्षा' बटन दबाएँ।", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            items(filteredExams, key = { it.id.ifBlank { "${it.examName}_${it.className}_${it.section}_${it.subjectName}" } }) { exam ->
                val classKnownSections = remember(exam.className, students, exams, resolvedAccess, hasSchoolWideAccess) {
                    val fromStudents = students.filter { it.className.equals(exam.className, true) }
                        .map { it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
                    val fromExams = exams.filter {
                        it.className.equals(exam.className, true) &&
                            ExamTeacherAccessResolver.subjectsMatch(it.subjectName, exam.subjectName) &&
                            !it.section.equals("ALL", true)
                    }.map { it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
                    val allSecs = (fromStudents + fromExams + DAKSHATA_DEFAULT_SECTIONS).distinct().sorted()
                    if (hasSchoolWideAccess) allSecs
                    else resolvedAccess.sectionsForClassAndSubject(exam.className, exam.subjectName).ifEmpty { allSecs }
                }
                val canEditSetup = hasSchoolWideAccess ||
                    resolvedAccess.canEditMarksOrSetup(exam.className, exam.section, exam.subjectName)
                val showCopyControls = canEditSetup &&
                    !exam.section.equals("ALL", ignoreCase = true) &&
                    classKnownSections.size >= 2

                Card(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exam.examName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${exam.examTypeEnum.englishLabel} • कक्षा ${exam.className} (${exam.section}) • ${exam.subjectName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canDeleteExam) {
                                IconButton(
                                    onClick = { onRequestDeleteExam(exam) },
                                    modifier = Modifier.testTag("dakshata_delete_exam_${exam.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "परीक्षा हटाएँ / आर्काइव करें", tint = CrimsonAbsent)
                                }
                            }
                        }
                        Text(
                            "दिनांक: ${exam.examDateDdMmYyyy} • पूर्णांक: ${DakshataCalculationEngine.formatNumber(exam.maxMarks)} • उत्तीर्णांक: ${DakshataCalculationEngine.formatNumber(exam.passingMarks)}" +
                                if (exam.topicOrChapter.isNotBlank()) " • अध्याय: ${exam.topicOrChapter}" else "",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(8.dp), color = RoyalIndigo.copy(alpha = 0.12f)) {
                                Text(
                                    exam.statusEnum.hindiLabel,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoyalIndigo,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(onClick = onJumpToMarks, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("अंक दर्ज करें →")
                            }
                        }
                        if (showCopyControls) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        copyDirection = SectionCopyDirection.PUSH_COPY_TO_OTHERS
                                        copyDialogExam = exam
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("dakshata_copy_to_sections_${exam.id}")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("अन्य सेक्शन में कॉपी", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        copyDirection = SectionCopyDirection.PULL_IMPORT_FROM_SECTION
                                        copyDialogExam = exam
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("dakshata_import_from_section_${exam.id}")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("सेक्शन से इम्पोर्ट", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (archivedExams.isNotEmpty() && canDeleteExam) {
            item(key = "archived_dakshata_exams_section") {
                val archivedRows = remember(archivedExams) {
                    archivedExams.map { ex ->
                        ArchivedExamDisplayRow(
                            item = ex,
                            id = ex.id,
                            title = ex.examName,
                            subtitle = "${ex.examTypeEnum.englishLabel} • कक्षा ${ex.className} (${ex.section}) • ${ex.subjectName}",
                            deletedByName = ex.deletedByName,
                            deleteReason = ex.deleteReason
                        )
                    }
                }
                ArchivedExamsSectionCard(
                    archivedItems = archivedRows,
                    canRestore = canDeleteExam,
                    isSuperAdmin = isSuperAdmin,
                    onRestore = onRestoreExam,
                    onRequestPermanentDelete = onRequestPermanentDeleteExam
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateExamDialog(
            isPrincipalOrAdmin = isPrincipalOrAdmin,
            hasSchoolWideAccess = hasSchoolWideAccess,
            resolvedAccess = resolvedAccess,
            allowedClasses = allowedClasses,
            assignedSubjectsForTeacher = assignedSubjectsForTeacher,
            students = students,
            examConfig = examConfig,
            competencies = competencies,
            onDismiss = { showCreateDialog = false },
            onSave = { created ->
                onSaveExam(created)
                showCreateDialog = false
            }
        )
    }

    copyDialogExam?.let { activeExam ->
        val classKnownSections = remember(activeExam.className, students, exams) {
            val fromStudents = students.filter { it.className.equals(activeExam.className, true) }
                .map { it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
            (fromStudents + DAKSHATA_DEFAULT_SECTIONS).distinct().sorted()
        }
        val allowedTargets = if (hasSchoolWideAccess) null
        else resolvedAccess.sectionsForClassAndSubject(activeExam.className, activeExam.subjectName).toSet()
        val candidates = remember(activeExam, exams, marksSheets, copyDirection, classKnownSections, allowedTargets) {
            ExamSectionCopyEngine.buildDakshataCopyCandidates(
                sourceExam = activeExam,
                availableSections = classKnownSections,
                allExams = exams,
                allSheets = marksSheets,
                direction = copyDirection,
                allowedTargetSections = allowedTargets
            )
        }
        SectionSetupCopyDialog(
            visible = true,
            direction = copyDirection,
            contextHeaderLabel = "${activeExam.examName} • कक्षा ${activeExam.className} • ${activeExam.subjectName}",
            activeSectionLabel = "कक्षा ${activeExam.className}-${activeExam.section}",
            sourceSetupSummaryText = "पूर्णांक ${activeExam.maxMarks.toInt()} • उत्तीर्ण ${activeExam.passingMarks.toInt()} • ${activeExam.competenciesTested.size} दक्षताएँ",
            candidates = candidates,
            onConfirm = { sections, mode ->
                onCopyExamSetup(activeExam, sections, mode, copyDirection, exams, marksSheets) {
                    copyDialogExam = null
                }
            },
            onDismiss = { copyDialogExam = null }
        )
    }
}

@Composable
private fun CreateExamDialog(
    isPrincipalOrAdmin: Boolean,
    hasSchoolWideAccess: Boolean,
    resolvedAccess: ResolvedExamAccess,
    allowedClasses: List<String>,
    assignedSubjectsForTeacher: List<String>,
    students: List<Student>,
    examConfig: DakshataExamConfig,
    competencies: List<DakshataCompetency>,
    onDismiss: () -> Unit,
    onSave: (DakshataExam) -> Unit
) {
    val allowedTypes = remember(isPrincipalOrAdmin) {
        if (isPrincipalOrAdmin) DakshataExamType.entries else listOf(DakshataExamType.UNIT_TEST)
    }
    var selectedType by remember { mutableStateOf(allowedTypes.first()) }
    var examName by remember { mutableStateOf("Unit Test 1") }
    var utNumber by remember { mutableStateOf("1") }
    var selectedClass by remember { mutableStateOf(allowedClasses.firstOrNull() ?: "1") }
    val classSubjects = remember(selectedClass, examConfig, hasSchoolWideAccess, resolvedAccess, assignedSubjectsForTeacher) {
        val configured = examConfig.subjectsForClass(selectedClass).map { it.name }
        if (!hasSchoolWideAccess) {
            val mapped = resolvedAccess.subjectsForClass(selectedClass, configured)
            if (mapped.isNotEmpty()) mapped
            else if (assignedSubjectsForTeacher.isNotEmpty()) {
                configured.filter { c -> assignedSubjectsForTeacher.any { it.equals(c, true) } }.ifEmpty { configured }
            } else configured
        } else configured
    }
    var selectedSubject by remember(classSubjects) { mutableStateOf(classSubjects.firstOrNull() ?: "Hindi") }
    val availableSectionChoices = remember(selectedClass, selectedSubject, hasSchoolWideAccess, resolvedAccess, students) {
        val fromStudents = students.filter { it.className.equals(selectedClass, true) }
            .map { it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
        val base = (fromStudents + DAKSHATA_DEFAULT_SECTIONS).distinct().sorted()
        if (hasSchoolWideAccess) listOf("ALL") + base
        else {
            val mapped = resolvedAccess.sectionsForClassAndSubject(selectedClass, selectedSubject)
            if (mapped.size >= 2) mapped + listOf("ALL")
            else mapped.ifEmpty { base }
        }
    }
    var selectedSection by remember(availableSectionChoices) { mutableStateOf(availableSectionChoices.firstOrNull() ?: "A") }
    var topic by remember { mutableStateOf("") }
    var examDate by remember { mutableStateOf(todayDdMmYyyyIst()) }
    var maxMarksText by remember(selectedType) { mutableStateOf(DakshataCalculationEngine.formatNumber(selectedType.defaultMaxMarks)) }
    var passingMarksText by remember(selectedType) { mutableStateOf(DakshataCalculationEngine.formatNumber(selectedType.defaultPassingMarks)) }
    var deadlineDate by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("नई परीक्षा / यूनिट टेस्ट जोड़ें", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 440.dp)) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allowedTypes) { t ->
                            FilterChip(
                                selected = selectedType == t,
                                onClick = {
                                    selectedType = t
                                    examName = if (t == DakshataExamType.UNIT_TEST) "Unit Test ${utNumber.ifBlank { "1" }}" else t.englishLabel
                                },
                                label = { Text(t.englishLabel) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = examName,
                        onValueChange = { examName = it },
                        label = { Text("परीक्षा का नाम (Exam Name)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (selectedType == DakshataExamType.UNIT_TEST) {
                    item {
                        OutlinedTextField(
                            value = utNumber,
                            onValueChange = { utNumber = it.filter { ch -> ch.isDigit() } },
                            label = { Text("यूनिट टेस्ट क्रमांक (1, 2, 3, 4...)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                item {
                    Text("कक्षा चुनें (Class 1–8)", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allowedClasses) { cls ->
                            FilterChip(selected = selectedClass == cls, onClick = { selectedClass = cls }, label = { Text("कक्षा $cls") })
                        }
                    }
                }
                item {
                    Text("सेक्शन", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableSectionChoices) { sec ->
                            FilterChip(selected = selectedSection == sec, onClick = { selectedSection = sec }, label = { Text(sec) })
                        }
                    }
                }
                item {
                    Text("विषय", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(classSubjects) { sub ->
                            FilterChip(selected = selectedSubject == sub, onClick = { selectedSubject = sub }, label = { Text(sub) })
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("टॉपिक / अध्याय (Topic / Chapter)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = maxMarksText,
                            onValueChange = { maxMarksText = it },
                            label = { Text("पूर्णांक (Max)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = passingMarksText,
                            onValueChange = { passingMarksText = it },
                            label = { Text("उत्तीर्णांक (Pass)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = examDate,
                            onValueChange = { examDate = it },
                            label = { Text("दिनांक (DD-MM-YYYY)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = deadlineDate,
                            onValueChange = { deadlineDate = it },
                            label = { Text("अंतिम तिथि (Deadline)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val maxM = maxMarksText.toDoubleOrNull() ?: selectedType.defaultMaxMarks
                val passM = passingMarksText.toDoubleOrNull() ?: selectedType.defaultPassingMarks
                val matchingCompIds = competencies
                    .filter { it.subjectName.equals(selectedSubject, true) }
                    .take(3)
                    .map { it.displayTitle }
                onSave(
                    DakshataExam(
                        academicSession = examConfig.academicSession,
                        examName = examName.trim().ifBlank { selectedType.englishLabel },
                        examType = selectedType.name,
                        unitTestNumber = if (selectedType == DakshataExamType.UNIT_TEST) (utNumber.toIntOrNull() ?: 1) else 0,
                        className = selectedClass,
                        section = selectedSection,
                        subjectName = selectedSubject,
                        topicOrChapter = topic.trim(),
                        examDateDdMmYyyy = examDate.trim().ifBlank { todayDdMmYyyyIst() },
                        maxMarks = maxM.coerceAtLeast(1.0),
                        passingMarks = passM.coerceIn(0.0, maxM.coerceAtLeast(1.0)),
                        marksDeadlineDdMmYyyy = deadlineDate.trim(),
                        competenciesTested = matchingCompIds,
                        status = DakshataExamStatus.MARKS_ENTRY.name
                    )
                )
            }) { Text("सहेजें") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("रद्द करें") } }
    )
}

@Composable
internal fun DakshataMarksEntryPanel(
    isPrincipalOrAdmin: Boolean,
    hasSchoolWideAccess: Boolean,
    resolvedAccess: ResolvedExamAccess,
    actorName: String,
    teacherAccessScope: TeacherClassAccessScope,
    allowedClasses: List<String>,
    assignedSubjectsForTeacher: List<String>,
    students: List<Student>,
    examConfig: DakshataExamConfig,
    exams: List<DakshataExam>,
    marksSheets: List<DakshataMarksSheet>,
    initialSheet: DakshataMarksSheet?,
    onClearInitialSheet: () -> Unit,
    onSaveMarksSheet: (
        exam: DakshataExam,
        className: String,
        section: String,
        subjectName: String,
        entries: Map<String, StudentMarkCell>,
        targetStatus: MarksSheetStatus,
        existingSheet: DakshataMarksSheet?,
        auditEntries: List<MarksAuditEntry>,
        reviewRemarks: String?
    ) -> Unit,
    onTransitionSheetStatus: (
        sheet: DakshataMarksSheet,
        newStatus: MarksSheetStatus,
        remarks: String,
        auditReason: String
    ) -> Unit,
    onCopyExamSetup: (
        activeExam: DakshataExam,
        targetOrSourceSections: List<String>,
        mode: SectionCopyMode,
        direction: SectionCopyDirection,
        allExams: List<DakshataExam>,
        allSheets: List<DakshataMarksSheet>,
        onCompleted: () -> Unit
    ) -> Unit,
    canWhatsAppStudent: (Student) -> Boolean = { false },
    schoolNameHi: String = com.example.data.model.SCHOOL_FULL_NAME_HI,
    onShowMessage: (String) -> Unit = {}
) {
    val defaultSubjectsByClass = remember(allowedClasses, examConfig) {
        allowedClasses.associateWith { cls -> examConfig.subjectsForClass(cls).map { it.name } }
    }
    val allKnownSections = remember(students) {
        (students.map { it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) } + DAKSHATA_DEFAULT_SECTIONS)
            .distinct()
            .sorted()
    }
    val groupedClassSubjects = remember(resolvedAccess, defaultSubjectsByClass, allowedClasses, allKnownSections) {
        resolvedAccess.buildGroupedClassSubjects(
            defaultSubjectsByClass = defaultSubjectsByClass,
            availableAllClasses = allowedClasses,
            availableSections = allKnownSections
        )
    }

    var selectedClass by remember { mutableStateOf(initialSheet?.className ?: groupedClassSubjects.firstOrNull()?.className ?: allowedClasses.firstOrNull() ?: "1") }
    var selectedSubject by remember { mutableStateOf(initialSheet?.subjectName ?: groupedClassSubjects.firstOrNull()?.subjectName ?: "Hindi") }

    val selectedGroup = remember(groupedClassSubjects, selectedClass, selectedSubject) {
        groupedClassSubjects.firstOrNull {
            it.className.equals(selectedClass, true) &&
                ExamTeacherAccessResolver.subjectsMatch(it.subjectName, selectedSubject)
        } ?: groupedClassSubjects.firstOrNull()
    }

    val availableSections = remember(selectedClass, selectedSubject, selectedGroup, students, hasSchoolWideAccess, resolvedAccess) {
        val fromStudents = students.filter { it.className.equals(selectedClass, true) }
            .map { it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }.distinct().sorted()
        val base = fromStudents.ifEmpty { DAKSHATA_DEFAULT_SECTIONS }
        if (hasSchoolWideAccess) base
        else {
            val mapped = resolvedAccess.sectionsForClassAndSubject(selectedClass, selectedSubject)
            mapped.ifEmpty {
                selectedGroup?.sections?.ifEmpty { null } ?: base.filter { resolvedAccess.canViewEntry(selectedClass, it, selectedSubject) }.ifEmpty { base }
            }
        }
    }
    var selectedSection by remember(availableSections) {
        mutableStateOf(initialSheet?.section?.takeIf { it in availableSections } ?: availableSections.firstOrNull() ?: "A")
    }
    val classExams = remember(exams, selectedClass, selectedSection, selectedSubject) {
        val exact = exams.filter {
            it.className.equals(selectedClass, true) &&
                (it.section.equals("ALL", true) || it.section.equals(selectedSection, true)) &&
                ExamTeacherAccessResolver.subjectsMatch(it.subjectName, selectedSubject)
        }
        exact.ifEmpty {
            exams.filter {
                it.className.equals(selectedClass, true) &&
                    (it.section.equals("ALL", true) || it.section.equals(selectedSection, true))
            }
        }
    }
    var selectedExamId by remember(classExams) {
        mutableStateOf(initialSheet?.examId?.takeIf { id -> classExams.any { it.id == id } } ?: classExams.firstOrNull()?.id.orEmpty())
    }
    val selectedExam = classExams.firstOrNull { it.id == selectedExamId }

    val availableSubjects = remember(selectedClass, selectedExam, examConfig, hasSchoolWideAccess, resolvedAccess, assignedSubjectsForTeacher) {
        val base = buildList {
            selectedExam?.subjectName?.takeIf { it.isNotBlank() }?.let { add(it) }
            addAll(examConfig.subjectsForClass(selectedClass).map { it.name })
        }.distinct()
        if (!hasSchoolWideAccess) {
            val mapped = resolvedAccess.subjectsForClass(selectedClass, base)
            if (mapped.isNotEmpty()) mapped
            else if (assignedSubjectsForTeacher.isNotEmpty()) {
                base.filter { s -> assignedSubjectsForTeacher.any { it.equals(s, true) } }.ifEmpty { base }
            } else base
        } else base
    }

    LaunchedEffect(initialSheet) {
        if (initialSheet != null) {
            selectedClass = initialSheet.className
            selectedSection = initialSheet.section
            selectedExamId = initialSheet.examId
            selectedSubject = initialSheet.subjectName
            onClearInitialSheet()
        }
    }

    val classStudents = remember(students, selectedClass, selectedSection) {
        students.filter {
            it.className.equals(selectedClass, true) && it.section.equals(selectedSection, true)
        }.sortedWith(compareBy({ it.rollNo.trim().toIntOrNull() ?: Int.MAX_VALUE }, { it.name.lowercase(Locale.ROOT) }))
    }

    val existingSheet = remember(marksSheets, selectedExam, selectedClass, selectedSection, selectedSubject) {
        if (selectedExam == null) null
        else marksSheets.firstOrNull {
            it.examId == selectedExam.id &&
                it.className.equals(selectedClass, true) &&
                it.section.equals(selectedSection, true) &&
                it.subjectName.equals(selectedSubject, true)
        }
    }

    val sheetStatus = existingSheet?.statusEnum ?: MarksSheetStatus.DRAFT
    val canTeacherEditThisSectionSubject = hasSchoolWideAccess ||
        resolvedAccess.canEditMarksOrSetup(selectedClass, selectedSection, selectedSubject)
    val canEdit = (isPrincipalOrAdmin || sheetStatus.isTeacherEditable) && canTeacherEditThisSectionSubject
    val maxMarks = selectedExam?.maxMarks ?: existingSheet?.maxMarks ?: 20.0

    val hydratedCells = remember(existingSheet?.id, existingSheet?.updatedAt, selectedExamId, selectedClass, selectedSection, selectedSubject) {
        existingSheet?.parsedEntries ?: emptyMap()
    }
    var editableCells by remember(existingSheet?.id, selectedExamId, selectedClass, selectedSection, selectedSubject) {
        mutableStateOf(hydratedCells)
    }
    val hasUnsavedChanges = editableCells != hydratedCells

    var pendingSwitchTargetLabel by remember { mutableStateOf("") }
    var pendingSwitchAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun requestContextSwitch(targetLabel: String, applySwitch: () -> Unit) {
        if (hasUnsavedChanges && canEdit) {
            pendingSwitchTargetLabel = targetLabel
            pendingSwitchAction = applySwitch
        } else {
            applySwitch()
        }
    }

    var undoStack by remember(existingSheet?.id, selectedExamId, selectedClass, selectedSection, selectedSubject) {
        mutableStateOf<List<Map<String, StudentMarkCell>>>(emptyList())
    }
    var inputErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showBulkPasteDialog by remember { mutableStateOf(false) }
    var showQuickEntryDialog by remember { mutableStateOf(false) }
    var showAuditDialog by remember { mutableStateOf(false) }
    var showReturnDialog by remember { mutableStateOf(false) }
    var showRejectDialog by remember { mutableStateOf(false) }
    var showUnlockDialog by remember { mutableStateOf(false) }
    var showCopyDialog by remember { mutableStateOf(false) }
    var copyDirection by remember { mutableStateOf(SectionCopyDirection.PUSH_COPY_TO_OTHERS) }
    var bulkPasteText by remember { mutableStateOf("") }
    var returnRemarksText by remember { mutableStateOf("") }
    var rejectRemarksText by remember { mutableStateOf("") }
    var unlockReasonText by remember { mutableStateOf("") }

    fun pushUndoAndUpdate(newMap: Map<String, StudentMarkCell>) {
        undoStack = (undoStack + listOf(editableCells)).takeLast(12)
        editableCells = newMap
    }

    val sectionTabs = remember(availableSections, students, marksSheets, selectedClass, selectedSubject, selectedExamId, selectedSection, editableCells) {
        availableSections.map { sec ->
            val rosterCount = students.count {
                it.className.equals(selectedClass, true) && it.section.equals(sec, true)
            }
            val secSheet = marksSheets.firstOrNull {
                it.className.equals(selectedClass, true) &&
                    it.section.equals(sec, true) &&
                    ExamTeacherAccessResolver.subjectsMatch(it.subjectName, selectedSubject) &&
                    (selectedExamId.isBlank() || it.examId == selectedExamId)
            }
            val cellMap = if (sec.equals(selectedSection, true)) editableCells else secSheet?.parsedEntries.orEmpty()
            val entered = cellMap.values.count { it.status != MarkEntryStatus.PENDING }
            val secStatus = secSheet?.statusEnum ?: MarksSheetStatus.DRAFT
            ExamSectionTabItem(
                section = sec,
                enteredCount = entered,
                totalCount = rosterCount,
                statusLabel = secStatus.name,
                isLocked = !secStatus.isTeacherEditable
            )
        }
    }

    val stats = remember(classStudents, editableCells, maxMarks) {
        DakshataCalculationEngine.computeSheetCompletionStats(classStudents, editableCells, maxMarks)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isPrincipalOrAdmin) {
            val submittedCount = marksSheets.count { it.statusEnum == MarksSheetStatus.SUBMITTED }
            val approvedCount = marksSheets.count { it.statusEnum == MarksSheetStatus.APPROVED }
            val publishedCount = marksSheets.count { it.statusEnum == MarksSheetStatus.PUBLISHED }
            val rejectedCount = marksSheets.count { it.statusEnum == MarksSheetStatus.REJECTED }
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "प्राचार्य परिणाम अनुमोदन एवं प्रकाशन कतार (Approval & Publication Queue)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "लंबित समीक्षा (Submitted): $submittedCount  •  स्वीकृत (Approved): $approvedCount  •  प्रकाशित (Published): $publishedCount  •  अस्वीकृत (Rejected): $rejectedCount",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "विद्यार्थी व अभिभावक केवल 'प्रकाशित (PUBLISHED)' परिणाम ही देख सकते हैं। शिक्षक परिणाम अनुमोदित या प्रकाशित नहीं कर सकते।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
        // Grouped Class + Subject + Horizontal Section Pills Selector
        if (groupedClassSubjects.isNotEmpty()) {
            item {
                ExamClassSubjectSectionBar(
                    groups = groupedClassSubjects,
                    selectedGroup = selectedGroup,
                    onSelectGroup = { grp ->
                        requestContextSwitch(grp.displayTitle) {
                            selectedClass = grp.className
                            selectedSubject = grp.subjectName
                            selectedSection = grp.sections.firstOrNull() ?: "A"
                        }
                    },
                    sectionTabs = sectionTabs,
                    selectedSection = selectedSection,
                    onSelectSection = { targetSec ->
                        if (!targetSec.equals(selectedSection, true)) {
                            requestContextSwitch("कक्षा $selectedClass-$targetSec") {
                                selectedSection = targetSec
                            }
                        }
                    },
                    headerTitleHi = "दक्षता कक्षा • विषय व सेक्शन चयन (Multi-Section)"
                )
            }
        }

        // Exam Selector + Quick Copy/Import Card
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("परीक्षा / विषय चयन (Exam & Subject)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (classExams.isEmpty()) {
                        Text("इस कक्षा के लिए पहले 'परीक्षा / UT' टैब में परीक्षा बनाएँ।", color = CrimsonAbsent, style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(classExams) { ex ->
                                FilterChip(
                                    selected = selectedExamId == ex.id,
                                    onClick = {
                                        if (ex.id != selectedExamId) {
                                            requestContextSwitch(ex.examName) { selectedExamId = ex.id }
                                        }
                                    },
                                    label = { Text("${ex.examName} (Max ${DakshataCalculationEngine.formatNumber(ex.maxMarks)})") }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(availableSubjects) { sub ->
                                FilterChip(
                                    selected = selectedSubject == sub,
                                    onClick = {
                                        if (!sub.equals(selectedSubject, true)) {
                                            requestContextSwitch("कक्षा $selectedClass-$selectedSection ($sub)") {
                                                selectedSubject = sub
                                            }
                                        }
                                    },
                                    label = { Text(sub) }
                                )
                            }
                        }
                        if (selectedExam != null && canTeacherEditThisSectionSubject && availableSections.size >= 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        copyDirection = SectionCopyDirection.PUSH_COPY_TO_OTHERS
                                        showCopyDialog = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("dakshata_marks_copy_to_sections_btn")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("अन्य सेक्शन में कॉपी", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        copyDirection = SectionCopyDirection.PULL_IMPORT_FROM_SECTION
                                        showCopyDialog = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("dakshata_marks_import_from_section_btn")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("सेक्शन से इम्पोर्ट", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedExam != null) {
            // Status + Counters + Quick Tools Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (sheetStatus == MarksSheetStatus.RETURNED) SaffronContainer else MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "स्थिति: ${sheetStatus.hindiLabel} (v${existingSheet?.versionNumber ?: 1})",
                                    fontWeight = FontWeight.Bold,
                                    color = RoyalIndigo
                                )
                                if (existingSheet?.publishedByName?.isNotBlank() == true && sheetStatus == MarksSheetStatus.PUBLISHED) {
                                    Text(
                                        text = "प्रकाशितकर्ता: ${existingSheet.publishedByName} • अभिभावक/विद्यार्थी पोर्टल पर लाइव",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Row {
                                if (undoStack.isNotEmpty() && canEdit) {
                                    IconButton(onClick = {
                                        editableCells = undoStack.last()
                                        undoStack = undoStack.dropLast(1)
                                    }) {
                                        Icon(Icons.Default.Undo, contentDescription = "Undo")
                                    }
                                }
                                if (existingSheet?.parsedAuditHistory?.isNotEmpty() == true) {
                                    IconButton(onClick = { showAuditDialog = true }) {
                                        Icon(Icons.Default.History, contentDescription = "Audit Trail")
                                    }
                                }
                            }
                        }
                        if (existingSheet?.reviewRemarks?.isNotBlank() == true) {
                            Text("प्राचार्य टिप्पणी: ${existingSheet.reviewRemarks}", style = MaterialTheme.typography.bodySmall, color = CrimsonAbsent)
                        }
                        Text(
                            "दर्ज: ${stats.enteredCount}  •  अपूर्ण: ${stats.pendingCount}  •  अनुपस्थित (AB): ${stats.absentCount}  •  छूट (EX): ${stats.exemptCount}  •  औसत: ${DakshataCalculationEngine.formatNumber(stats.averagePercent)}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        if (canEdit) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        bulkPasteText = classStudents.mapIndexed { idx, stu ->
                                            val cur = editableCells[stu.id]
                                            val tok = when (cur?.status) {
                                                MarkEntryStatus.PRESENT -> cur.marks?.let { DakshataCalculationEngine.formatNumber(it) }.orEmpty()
                                                MarkEntryStatus.AB -> "AB"
                                                MarkEntryStatus.EX -> "EX"
                                                else -> ""
                                            }
                                            "Student ${idx + 1} - $tok"
                                        }.joinToString("\n")
                                        showQuickEntryDialog = true
                                    },
                                    modifier = Modifier.weight(1f).testTag("dakshata_quick_entry_btn")
                                ) {
                                    Icon(Icons.Default.FlashOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Quick Entry", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        bulkPasteText = ""
                                        showBulkPasteDialog = true
                                    },
                                    modifier = Modifier.weight(1f).testTag("dakshata_bulk_paste_btn")
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Excel Paste", maxLines = 1)
                                }
                            }
                        } else if (!canTeacherEditThisSectionSubject) {
                            Text(
                                "यह सेक्शन/विषय केवल रीड-ओनली है (कक्षा शिक्षक अवलोकन)। केवल आवंटित विषय शिक्षक या प्राचार्य अंक बदल सकते हैं।",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Student Marks Rows
            itemsIndexed(classStudents, key = { _, stu -> stu.id }) { idx, stu ->
                val cell = editableCells[stu.id] ?: StudentMarkCell()
                val rawDisplay = when (cell.status) {
                    MarkEntryStatus.PRESENT -> cell.marks?.let { DakshataCalculationEngine.formatNumber(it) }.orEmpty()
                    MarkEntryStatus.AB -> "AB"
                    MarkEntryStatus.EX -> "EX"
                    MarkEntryStatus.PENDING -> ""
                }
                var textValue by remember(stu.id, rawDisplay) { mutableStateOf(rawDisplay) }
                val pct = if (cell.status == MarkEntryStatus.PRESENT && cell.marks != null) {
                    DakshataCalculationEngine.calculatePercentage(cell.marks, maxMarks)
                } else null
                val grade = when (cell.status) {
                    MarkEntryStatus.PRESENT -> pct?.let { DakshataCalculationEngine.resolveGradeBand(it, examConfig.resolvedGradeBands).grade } ?: "--"
                    MarkEntryStatus.AB -> "AB"
                    MarkEntryStatus.EX -> "EX"
                    MarkEntryStatus.PENDING -> "--"
                }
                val errMsg = inputErrors[stu.id]

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (cell.status == MarkEntryStatus.PENDING) SaffronContainer.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, if (errMsg != null) CrimsonAbsent else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${stu.rollNo.ifBlank { "${idx + 1}" }}. ${stu.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    pct?.let { "${DakshataCalculationEngine.formatNumber(it)}% • Grade $grade" }
                                        ?: "Grade: $grade • Max ${DakshataCalculationEngine.formatNumber(maxMarks)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (cell.status == MarkEntryStatus.PENDING) SaffronGold else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            com.example.ui.components.StudentWhatsAppIconButton(
                                student = stu,
                                visible = canWhatsAppStudent(stu),
                                schoolNameHi = schoolNameHi,
                                onShowMessage = onShowMessage,
                                compact = true
                            )
                            OutlinedTextField(
                                value = textValue,
                                onValueChange = { typed ->
                                    textValue = typed
                                    val res = DakshataCalculationEngine.parseAndValidateMarkInput(
                                        rawInput = typed,
                                        maxMarks = maxMarks,
                                        allowNegativeMarks = examConfig.allowNegativeMarks,
                                        remark = cell.remark
                                    )
                                    if (res.isValid) {
                                        inputErrors = inputErrors - stu.id
                                        pushUndoAndUpdate(editableCells + (stu.id to res.cell))
                                    } else {
                                        inputErrors = inputErrors + (stu.id to (res.errorMessage ?: "Invalid"))
                                    }
                                },
                                enabled = canEdit,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = if (idx < classStudents.lastIndex) ImeAction.Next else ImeAction.Done
                                ),
                                label = { Text("अंक / Marks") },
                                modifier = Modifier
                                    .width(124.dp)
                                    .testTag("dakshata_marks_input_${stu.id}")
                            )
                        }
                        if (canEdit) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = cell.status == MarkEntryStatus.AB,
                                    onClick = {
                                        val nextVal = if (cell.status == MarkEntryStatus.AB) "" else "AB"
                                        textValue = nextVal
                                        inputErrors = inputErrors - stu.id
                                        val nextCell = if (nextVal == "AB") {
                                            StudentMarkCell(status = MarkEntryStatus.AB, marks = null, remark = cell.remark)
                                        } else {
                                            StudentMarkCell(status = MarkEntryStatus.PENDING, marks = null, remark = cell.remark)
                                        }
                                        pushUndoAndUpdate(editableCells + (stu.id to nextCell))
                                    },
                                    label = { Text("AB (अनुपस्थित)", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("dakshata_mark_ab_${stu.id}")
                                )
                                FilterChip(
                                    selected = cell.status == MarkEntryStatus.EX,
                                    onClick = {
                                        val nextVal = if (cell.status == MarkEntryStatus.EX) "" else "EX"
                                        textValue = nextVal
                                        inputErrors = inputErrors - stu.id
                                        val nextCell = if (nextVal == "EX") {
                                            StudentMarkCell(status = MarkEntryStatus.EX, marks = null, remark = cell.remark)
                                        } else {
                                            StudentMarkCell(status = MarkEntryStatus.PENDING, marks = null, remark = cell.remark)
                                        }
                                        pushUndoAndUpdate(editableCells + (stu.id to nextCell))
                                    },
                                    label = { Text("EX (छूट)", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("dakshata_mark_ex_${stu.id}")
                                )
                            }
                        }
                        if (errMsg != null) {
                            Text(errMsg, color = CrimsonAbsent, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Action Buttons Footer (Teacher Save/Submit & Principal Approve/Return/Publish/Lock/Unlock)
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canEdit) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        if (inputErrors.isEmpty()) {
                                            val target = if (isPrincipalOrAdmin && sheetStatus == MarksSheetStatus.LOCKED) MarksSheetStatus.DRAFT else MarksSheetStatus.DRAFT
                                            onSaveMarksSheet(selectedExam, selectedClass, selectedSection, selectedSubject, editableCells, target, existingSheet, emptyList(), null)
                                        }
                                    },
                                    enabled = inputErrors.isEmpty(),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dakshata_save_draft_btn")
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ड्राफ्ट सहेजें")
                                }
                                Button(
                                    onClick = {
                                        if (inputErrors.isEmpty()) {
                                            onSaveMarksSheet(selectedExam, selectedClass, selectedSection, selectedSubject, editableCells, MarksSheetStatus.SUBMITTED, existingSheet, emptyList(), null)
                                        }
                                    },
                                    enabled = inputErrors.isEmpty(),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dakshata_submit_marks_btn")
                                ) {
                                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("सबमिट करें")
                                }
                            }
                        } else {
                            Text(
                                "यह अंक शीट '${sheetStatus.hindiLabel}' अवस्था में है — केवल प्राचार्य इसे सुधार हेतु वापस या अनलॉक कर सकते हैं।",
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonAbsent
                            )
                        }

                        if (isPrincipalOrAdmin && existingSheet != null) {
                            HorizontalDivider()
                            Text("प्राचार्य / एडमिन अनुमोदन एवं प्रकाशन नियंत्रण", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onTransitionSheetStatus(existingSheet, MarksSheetStatus.APPROVED, "Approved by $actorName", "") },
                                    modifier = Modifier.weight(1f).testTag("dakshata_approve_marks_btn")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("स्वीकृत")
                                }
                                OutlinedButton(
                                    onClick = { showReturnDialog = true },
                                    modifier = Modifier.weight(1f).testTag("dakshata_return_marks_btn")
                                ) {
                                    Text("वापस भेजें")
                                }
                                OutlinedButton(
                                    onClick = { showRejectDialog = true },
                                    modifier = Modifier.weight(1f).testTag("dakshata_reject_marks_btn")
                                ) {
                                    Text("अस्वीकृत", color = CrimsonAbsent)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onTransitionSheetStatus(existingSheet, MarksSheetStatus.PUBLISHED, "Published by $actorName", "Result officially published") },
                                    modifier = Modifier.weight(1f).testTag("dakshata_publish_marks_btn")
                                ) {
                                    Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("प्रकाशित करें")
                                }
                                if (sheetStatus == MarksSheetStatus.LOCKED) {
                                    OutlinedButton(
                                        onClick = { showUnlockDialog = true },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("अनलॉक")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onTransitionSheetStatus(existingSheet, MarksSheetStatus.LOCKED, "Finalized & locked", "Final exam lock") },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("लॉक करें")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickEntryDialog || showBulkPasteDialog) {
        val isQuick = showQuickEntryDialog
        AlertDialog(
            onDismissRequest = {
                showQuickEntryDialog = false
                showBulkPasteDialog = false
            },
            title = { Text(if (isQuick) "मोबाइल क्विक एंट्री (Quick Entry)" else "Excel / CSV से अंक पेस्ट करें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (isQuick) "उदाहरण: Student 1 - 18, Student 2 - AB, Student 3 - 20"
                        else "Excel से Roll, Marks या केवल Marks कॉलम कॉपी कर यहाँ पेस्ट करें:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = bulkPasteText,
                        onValueChange = { bulkPasteText = it },
                        minLines = 7,
                        maxLines = 12,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val outcome = DakshataCalculationEngine.parseBulkOrQuickMarksText(
                        rawText = bulkPasteText,
                        orderedStudents = classStudents,
                        maxMarks = maxMarks,
                        allowNegativeMarks = examConfig.allowNegativeMarks
                    )
                    if (outcome.parsedCellsByStudentId.isNotEmpty()) {
                        pushUndoAndUpdate(editableCells + outcome.parsedCellsByStudentId)
                    }
                    showQuickEntryDialog = false
                    showBulkPasteDialog = false
                }) { Text("लागू करें") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showQuickEntryDialog = false
                    showBulkPasteDialog = false
                }) { Text("रद्द करें") }
            }
        )
    }

    if (showReturnDialog && existingSheet != null) {
        AlertDialog(
            onDismissRequest = { showReturnDialog = false },
            title = { Text("सुधार हेतु वापस भेजें (Return with Remarks)") },
            text = {
                OutlinedTextField(
                    value = returnRemarksText,
                    onValueChange = { returnRemarksText = it },
                    label = { Text("प्राचार्य टिप्पणी (अनिवार्य)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onTransitionSheetStatus(existingSheet, MarksSheetStatus.RETURNED, returnRemarksText.ifBlank { "Please verify and re-submit." }, "Returned for correction")
                        returnRemarksText = ""
                        showReturnDialog = false
                    }
                ) { Text("वापस भेजें") }
            },
            dismissButton = { TextButton(onClick = { showReturnDialog = false }) { Text("रद्द करें") } }
        )
    }

    if (showRejectDialog && existingSheet != null) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            title = { Text("परिणाम शीट अस्वीकृत करें (Reject Marks Sheet)") },
            text = {
                OutlinedTextField(
                    value = rejectRemarksText,
                    onValueChange = { rejectRemarksText = it },
                    label = { Text("अस्वीकृति का कारण (अनिवार्य)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = rejectRemarksText.trim().length >= 3,
                    onClick = {
                        onTransitionSheetStatus(
                            existingSheet,
                            MarksSheetStatus.REJECTED,
                            rejectRemarksText.trim(),
                            "Rejected by Principal/Admin: ${rejectRemarksText.trim()}"
                        )
                        rejectRemarksText = ""
                        showRejectDialog = false
                    }
                ) { Text("अस्वीकृत करें") }
            },
            dismissButton = { TextButton(onClick = { showRejectDialog = false }) { Text("रद्द करें") } }
        )
    }

    if (showUnlockDialog && existingSheet != null) {
        AlertDialog(
            onDismissRequest = { showUnlockDialog = false },
            title = { Text("ऑडिट लॉग सहित अनलॉक करें") },
            text = {
                OutlinedTextField(
                    value = unlockReasonText,
                    onValueChange = { unlockReasonText = it },
                    label = { Text("अनलॉक का कारण (Audit Reason)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = unlockReasonText.isNotBlank(),
                    onClick = {
                        onTransitionSheetStatus(existingSheet, MarksSheetStatus.DRAFT, "Unlocked: $unlockReasonText", unlockReasonText)
                        unlockReasonText = ""
                        showUnlockDialog = false
                    }
                ) { Text("अनलॉक करें") }
            },
            dismissButton = { TextButton(onClick = { showUnlockDialog = false }) { Text("रद्द करें") } }
        )
    }

    if (showAuditDialog && existingSheet != null) {
        val dateFmt = remember { SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.US) }
        AlertDialog(
            onDismissRequest = { showAuditDialog = false },
            title = { Text("अंक संशोधन ऑडिट लॉग (Audit Trail)") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 320.dp)) {
                    items(existingSheet.parsedAuditHistory) { entry ->
                        Column {
                            Text("${entry.studentName}: ${entry.previousMarks} → ${entry.newMarks}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            Text("द्वारा: ${entry.actorName} • ${dateFmt.format(Date(entry.timestampMillis))}", style = MaterialTheme.typography.labelSmall)
                            Text("कारण: ${entry.reason}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAuditDialog = false }) { Text("बंद करें") } }
        )
    }

    UnsavedExamMarksConfirmationDialog(
        visible = pendingSwitchAction != null,
        pendingTargetLabel = pendingSwitchTargetLabel,
        onSaveAndSwitch = {
            if (selectedExam != null && inputErrors.isEmpty()) {
                onSaveMarksSheet(
                    selectedExam,
                    selectedClass,
                    selectedSection,
                    selectedSubject,
                    editableCells,
                    MarksSheetStatus.DRAFT,
                    existingSheet,
                    emptyList(),
                    null
                )
            }
            pendingSwitchAction?.invoke()
            pendingSwitchAction = null
        },
        onDiscardAndSwitch = {
            pendingSwitchAction?.invoke()
            pendingSwitchAction = null
        },
        onDismiss = { pendingSwitchAction = null }
    )

    if (showCopyDialog && selectedExam != null) {
        val activeForSection = remember(selectedExam, selectedSection, selectedSubject) {
            selectedExam.copy(
                section = selectedSection,
                subjectName = selectedSubject
            )
        }
        val allowedTargets = if (hasSchoolWideAccess) null
        else resolvedAccess.sectionsForClassAndSubject(selectedClass, selectedSubject).toSet()
        val candidates = remember(activeForSection, availableSections, exams, marksSheets, copyDirection, allowedTargets) {
            ExamSectionCopyEngine.buildDakshataCopyCandidates(
                sourceExam = activeForSection,
                availableSections = availableSections,
                allExams = exams,
                allSheets = marksSheets,
                direction = copyDirection,
                allowedTargetSections = allowedTargets
            )
        }
        SectionSetupCopyDialog(
            visible = true,
            direction = copyDirection,
            contextHeaderLabel = "${selectedExam.examName} • कक्षा $selectedClass • $selectedSubject",
            activeSectionLabel = "कक्षा $selectedClass-$selectedSection",
            sourceSetupSummaryText = "पूर्णांक ${activeForSection.maxMarks.toInt()} • उत्तीर्ण ${activeForSection.passingMarks.toInt()} • ${activeForSection.competenciesTested.size} दक्षताएँ",
            candidates = candidates,
            onConfirm = { sections, mode ->
                onCopyExamSetup(activeForSection, sections, mode, copyDirection, exams, marksSheets) {
                    showCopyDialog = false
                }
            },
            onDismiss = { showCopyDialog = false }
        )
    }
}
