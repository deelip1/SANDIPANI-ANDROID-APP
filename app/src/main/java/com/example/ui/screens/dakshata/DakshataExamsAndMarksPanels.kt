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
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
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
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.DakshataCalculationEngine
import com.example.util.TeacherClassAccessScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun DakshataExamsPanel(
    isPrincipalOrAdmin: Boolean,
    allowedClasses: List<String>,
    assignedSubjectsForTeacher: List<String>,
    examConfig: DakshataExamConfig,
    exams: List<DakshataExam>,
    marksSheets: List<DakshataMarksSheet>,
    competencies: List<DakshataCompetency>,
    onSaveExam: (DakshataExam) -> Unit,
    onDeleteExam: (String) -> Unit,
    onJumpToMarks: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var filterType by remember { mutableStateOf<DakshataExamType?>(null) }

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
            items(filteredExams, key = { it.id.ifBlank { it.examName } }) { exam ->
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
                            if (isPrincipalOrAdmin) {
                                IconButton(onClick = { onDeleteExam(exam.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "हटाएँ", tint = CrimsonAbsent)
                                }
                            }
                        }
                        Text(
                            "दिनांक: ${exam.examDateDdMmYyyy} • पूर्णांक: ${DakshataCalculationEngine.formatNumber(exam.maxMarks)} • उत्तीर्णांक: ${DakshataCalculationEngine.formatNumber(exam.passingMarks)}" +
                                if (exam.topicOrChapter.isNotBlank()) " • अध्याय: ${exam.topicOrChapter}" else "",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = RoundedCornerShape(8.dp), color = RoyalIndigo.copy(alpha = 0.12f)) {
                                Text(
                                    exam.statusEnum.hindiLabel,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoyalIndigo,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(onClick = onJumpToMarks) {
                                Text("अंक दर्ज करें →")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateExamDialog(
            isPrincipalOrAdmin = isPrincipalOrAdmin,
            allowedClasses = allowedClasses,
            assignedSubjectsForTeacher = assignedSubjectsForTeacher,
            examConfig = examConfig,
            competencies = competencies,
            onDismiss = { showCreateDialog = false },
            onSave = { created ->
                onSaveExam(created)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun CreateExamDialog(
    isPrincipalOrAdmin: Boolean,
    allowedClasses: List<String>,
    assignedSubjectsForTeacher: List<String>,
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
    var selectedSection by remember { mutableStateOf("ALL") }
    val classSubjects = remember(selectedClass, examConfig, isPrincipalOrAdmin, assignedSubjectsForTeacher) {
        val configured = examConfig.subjectsForClass(selectedClass).map { it.name }
        if (!isPrincipalOrAdmin && assignedSubjectsForTeacher.isNotEmpty()) {
            val matched = configured.filter { c -> assignedSubjectsForTeacher.any { it.equals(c, true) } }
            matched.ifEmpty { configured }
        } else configured
    }
    var selectedSubject by remember(classSubjects) { mutableStateOf(classSubjects.firstOrNull() ?: "Hindi") }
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
                        items(listOf("ALL") + DAKSHATA_DEFAULT_SECTIONS) { sec ->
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
    ) -> Unit
) {
    var selectedClass by remember { mutableStateOf(initialSheet?.className ?: allowedClasses.firstOrNull() ?: "1") }
    val availableSections = remember(selectedClass, students, isPrincipalOrAdmin, teacherAccessScope) {
        val fromStudents = students.filter { it.className.equals(selectedClass, true) }.map { it.section.ifBlank { "A" } }.distinct().sorted()
        val base = fromStudents.ifEmpty { DAKSHATA_DEFAULT_SECTIONS }
        if (isPrincipalOrAdmin || !teacherAccessScope.isRestrictedToAssignedClasses) base
        else base.filter { teacherAccessScope.canAccessClass(selectedClass, it) }.ifEmpty { base }
    }
    var selectedSection by remember(availableSections) {
        mutableStateOf(initialSheet?.section?.takeIf { it in availableSections } ?: availableSections.firstOrNull() ?: "A")
    }
    val classExams = remember(exams, selectedClass, selectedSection) {
        exams.filter {
            it.className.equals(selectedClass, true) &&
                (it.section.equals("ALL", true) || it.section.equals(selectedSection, true))
        }
    }
    var selectedExamId by remember(classExams) {
        mutableStateOf(initialSheet?.examId?.takeIf { id -> classExams.any { it.id == id } } ?: classExams.firstOrNull()?.id.orEmpty())
    }
    val selectedExam = classExams.firstOrNull { it.id == selectedExamId }

    val availableSubjects = remember(selectedClass, selectedExam, examConfig, isPrincipalOrAdmin, assignedSubjectsForTeacher) {
        val base = buildList {
            selectedExam?.subjectName?.takeIf { it.isNotBlank() }?.let { add(it) }
            addAll(examConfig.subjectsForClass(selectedClass).map { it.name })
        }.distinct()
        if (!isPrincipalOrAdmin && assignedSubjectsForTeacher.isNotEmpty()) {
            base.filter { s -> assignedSubjectsForTeacher.any { it.equals(s, true) } }.ifEmpty { base }
        } else base
    }
    var selectedSubject by remember(availableSubjects, selectedExamId) {
        mutableStateOf(
            initialSheet?.subjectName?.takeIf { it in availableSubjects }
                ?: selectedExam?.subjectName?.takeIf { it in availableSubjects }
                ?: availableSubjects.firstOrNull() ?: "Hindi"
        )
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
    val canEdit = isPrincipalOrAdmin || sheetStatus.isTeacherEditable
    val maxMarks = selectedExam?.maxMarks ?: existingSheet?.maxMarks ?: 20.0

    var editableCells by remember(existingSheet?.id, selectedExamId, selectedClass, selectedSection, selectedSubject) {
        mutableStateOf(existingSheet?.parsedEntries ?: emptyMap())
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
    var bulkPasteText by remember { mutableStateOf("") }
    var returnRemarksText by remember { mutableStateOf("") }
    var rejectRemarksText by remember { mutableStateOf("") }
    var unlockReasonText by remember { mutableStateOf("") }

    fun pushUndoAndUpdate(newMap: Map<String, StudentMarkCell>) {
        undoStack = (undoStack + listOf(editableCells)).takeLast(12)
        editableCells = newMap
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
        // Selectors Card
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("अंक प्रविष्टि चयन (Marks Entry)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allowedClasses) { cls ->
                            FilterChip(selected = selectedClass == cls, onClick = { selectedClass = cls }, label = { Text("कक्षा $cls") })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableSections) { sec ->
                            FilterChip(selected = selectedSection == sec, onClick = { selectedSection = sec }, label = { Text("Sec $sec") })
                        }
                    }
                    if (classExams.isEmpty()) {
                        Text("इस कक्षा के लिए पहले 'परीक्षा / UT' टैब में परीक्षा बनाएँ।", color = CrimsonAbsent, style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(classExams) { ex ->
                                FilterChip(
                                    selected = selectedExamId == ex.id,
                                    onClick = { selectedExamId = ex.id },
                                    label = { Text("${ex.examName} (Max ${DakshataCalculationEngine.formatNumber(ex.maxMarks)})") }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(availableSubjects) { sub ->
                                FilterChip(selected = selectedSubject == sub, onClick = { selectedSubject = sub }, label = { Text(sub) })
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
}
