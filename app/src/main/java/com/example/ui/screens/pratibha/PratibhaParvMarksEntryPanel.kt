package com.example.ui.screens.pratibha

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetStatus
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.Student
import com.example.data.model.formatPratibhaNumber
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronGold
import com.example.util.PratibhaParvAnalyticsEngine
import kotlinx.coroutines.delay

/**
 * Tab 3: "विद्यार्थीवार–प्रश्नवार विश्लेषण पत्रक"
 * Spreadsheet-like 26-question marks entry with:
 * - Sheet 1(क) 1–25, Sheet 1(ख) 26–50, and automatic 51+ pagination
 * - Strict blank vs — (not attempted) vs 0 (wrong) vs partial vs full vs AB (absent)
 * - Live completion %, incomplete highlights, keyboard navigation, bulk Excel paste,
 *   debounced Auto-Save, Save Draft, and Submit for Principal Approval.
 */
@Composable
fun PratibhaParvMarksEntryPanel(
    exam: PratibhaParvExam?,
    sheet: PratibhaParvSheet?,
    rosterStudents: List<Student>,
    canEditSheet: Boolean,
    actorName: String,
    actorRole: String,
    isBusy: Boolean,
    onSaveSheet: (
        entries: Map<String, PratibhaParvStudentEntry>,
        status: PratibhaParvSheetStatus,
        summary: String,
        silentAutoSave: Boolean
    ) -> Unit,
    onShowMessage: (String) -> Unit
) {
    if (exam == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "कृपया पहले 'परीक्षा एवं प्रश्नपत्र' टैब से कक्षा 3–8 की कोई प्रतिभा पर्व परीक्षा चुनें या बनाएँ।",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val questions = remember(exam, sheet) {
        sheet?.effectiveQuestions ?: exam.effectiveQuestions
    }
    var localEntries by remember(exam.id, sheet?.id, sheet?.updatedAt?.seconds) {
        mutableStateOf(sheet?.studentEntries.orEmpty())
    }
    var dirtyForAutoSave by remember(exam.id) { mutableStateOf(false) }
    var lastAutoSavedLabel by remember(exam.id) { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSheetPage by remember { mutableStateOf(0) } // 0=All, 1=Sheet 1(क) 1-25, 2=Sheet 1(ख) 26-50, ...
    var showBulkPasteDialog by remember { mutableStateOf(false) }
    var validationBanner by remember { mutableStateOf<String?>(null) }

    val workingSheet = remember(exam, sheet, localEntries) {
        (sheet ?: PratibhaParvSheet(
            examId = exam.id,
            academicSession = exam.academicSession,
            examYear = exam.examYear,
            examName = exam.examName,
            className = exam.className,
            section = exam.section,
            subjectName = exam.subjectName,
            examDateIso = exam.examDateIso,
            teacherUid = exam.teacherUid,
            teacherName = exam.teacherName,
            allowDecimalMarks = exam.allowDecimalMarks,
            totalMaxMarks = exam.computedMaxMarks,
            questionsSnapshot = exam.effectiveQuestions,
            gradeBandsSnapshot = exam.effectiveGradeBands
        )).copy(studentEntries = localEntries)
    }

    val analysis = remember(workingSheet, rosterStudents) {
        PratibhaParvAnalyticsEngine.analyzeSheet(workingSheet, rosterStudents)
    }

    // Debounced Auto-Save for drafts when teacher edits marks
    LaunchedEffect(dirtyForAutoSave, localEntries) {
        if (dirtyForAutoSave && canEditSheet) {
            delay(2800L)
            onSaveSheet(
                localEntries,
                sheet?.statusEnum?.takeIf { it == PratibhaParvSheetStatus.RETURNED } ?: PratibhaParvSheetStatus.DRAFT,
                "ऑटो-सेव ड्राफ्ट (${analysis.totalPresentAssessed} पूर्ण, ${analysis.totalAbsent} अनुपस्थित)",
                true
            )
            dirtyForAutoSave = false
            lastAutoSavedLabel = "ऑटो-सेव पूर्ण ✓"
        }
    }

    val totalPagesCount = remember(analysis.studentRows.size) {
        maxOf(2, (analysis.studentRows.size + 24) / 25)
    }
    val filteredStudentRows = remember(analysis.studentRows, searchQuery, selectedSheetPage) {
        val pageScoped = if (selectedSheetPage == 0) {
            analysis.studentRows
        } else {
            val startIdx = (selectedSheetPage - 1) * 25
            analysis.studentRows.drop(startIdx).take(25)
        }
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) pageScoped
        else pageScoped.filter {
            it.studentName.lowercase().contains(q) || it.rollNo.lowercase().contains(q)
        }
    }

    val hScroll = rememberScrollState()
    val focusManager = LocalFocusManager.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Top header bar with progress, search, bulk paste, and save/submit controls
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = RoyalIndigoContainer.copy(alpha = 0.4f))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "विद्यार्थीवार–प्रश्नवार विश्लेषण पत्रक (${exam.className}-${exam.section} • ${exam.subjectName})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "दर्ज: ${analysis.totalEnrolled} | पूर्ण: ${analysis.totalPresentAssessed} | अनुपस्थित: ${analysis.totalAbsent} | अपूर्ण: ${analysis.totalIncomplete} | स्थिति: ${workingSheet.statusEnum.labelHi}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    lastAutoSavedLabel?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = EmeraldPresent, fontWeight = FontWeight.Bold)
                    }
                }

                // Entry completion percentage bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { (analysis.entryCompletionPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.weight(1f).height(7.dp),
                        color = if (analysis.entryCompletionPercent >= 99.9) EmeraldPresent else RoyalIndigo
                    )
                    Text(
                        "${analysis.entryCompletionPercent.toInt()}% पूर्ण",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Instruction reminder matching PDF template
                Text(
                    "नियम: पूर्ण सही = पूर्णांक | आंशिक सही = आंशिक अंक | गलत = 0 | प्रयास नहीं = — (डैश) | अनुपस्थित = AB चेकबॉक्स | खाली सेल 0 नहीं माना जाएगा",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                validationBanner?.let { warn ->
                    Text(warn, style = MaterialTheme.typography.labelSmall, color = CrimsonAbsent, fontWeight = FontWeight.SemiBold)
                }

                // Search + Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("नाम / रोल खोजें", style = MaterialTheme.typography.labelSmall) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).height(48.dp)
                    )
                    if (canEditSheet) {
                        OutlinedButton(
                            onClick = { showBulkPasteDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("pratibha_bulk_paste_btn")
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Excel पेस्ट", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                onSaveSheet(
                                    localEntries,
                                    PratibhaParvSheetStatus.DRAFT,
                                    "ड्राफ्ट सुरक्षित ($actorName)",
                                    false
                                )
                                dirtyForAutoSave = false
                            },
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("pratibha_save_draft_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("ड्राफ्ट", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = {
                                onSaveSheet(
                                    localEntries,
                                    PratibhaParvSheetStatus.SUBMITTED,
                                    "प्राचार्य अनुमोदन हेतु प्रस्तुत ($actorName)",
                                    false
                                )
                                dirtyForAutoSave = false
                            },
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("pratibha_submit_approval_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("प्रस्तुत करें", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Sheet 1(क) 1-25 / Sheet 1(ख) 26-50 / 51+ selector chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSheetPage == 0,
                            onClick = { selectedSheetPage = 0 },
                            label = { Text("सभी (${analysis.studentRows.size})") }
                        )
                    }
                    items((1..totalPagesCount).toList()) { pg ->
                        val start = (pg - 1) * 25 + 1
                        val end = pg * 25
                        val letter = listOf("क", "ख", "ग", "घ", "ङ").getOrElse(pg - 1) { "$pg" }
                        FilterChip(
                            selected = selectedSheetPage == pg,
                            onClick = { selectedSheetPage = pg },
                            label = { Text("शीट 1 ($letter) $start–$end") }
                        )
                    }
                }
            }
        }

        // Spreadsheet Header (synchronized horizontal scroll)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(hScroll)
                .background(Color(0xFF1E2B58))
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeaderCell("क्र.", 34.dp)
            HeaderCell("रोल", 48.dp)
            HeaderCell("विद्यार्थी का नाम", 136.dp)
            HeaderCell("AB", 38.dp)
            questions.forEach { q ->
                Column(
                    modifier = Modifier.width(46.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Q${q.questionNumber}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("(${formatPratibhaNumber(q.maxMarks)})", color = Color(0xFFBAE6FD), fontSize = 9.sp)
                }
            }
            HeaderCell("कुल/${formatPratibhaNumber(analysis.maxMarks)}", 56.dp)
            HeaderCell("ग्रेड", 48.dp)
        }

        // Student rows + live question-wise 5-row summary footer
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(filteredStudentRows, key = { it.studentId }) { row ->
                val isIncompleteHighlight = !row.isAbsent && !row.isComplete
                val rowBg = when {
                    row.isAbsent -> CrimsonAbsent.copy(alpha = 0.08f)
                    isIncompleteHighlight -> SaffronGold.copy(alpha = 0.12f)
                    row.serialNumber % 2 == 0 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                    else -> MaterialTheme.colorScheme.surface
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(hScroll)
                        .background(rowBg)
                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${row.serialNumber}", modifier = Modifier.width(34.dp), textAlign = TextAlign.Center, fontSize = 11.sp)
                    Text(row.rollNo.ifBlank { "—" }, modifier = Modifier.width(48.dp), textAlign = TextAlign.Center, fontSize = 11.sp)
                    Column(modifier = Modifier.width(136.dp).padding(horizontal = 4.dp)) {
                        Text(row.studentName, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (isIncompleteHighlight) {
                            Text(
                                "${row.enteredQuestionsCount}/${row.totalQuestionsCount} प्रविष्ट",
                                fontSize = 9.sp,
                                color = Color(0xFFB45309)
                            )
                        }
                    }
                    Box(modifier = Modifier.width(38.dp), contentAlignment = Alignment.Center) {
                        Checkbox(
                            checked = row.isAbsent,
                            enabled = canEditSheet,
                            onCheckedChange = { checked ->
                                val next = localEntries.toMutableMap()
                                val existing = next[row.studentId] ?: PratibhaParvStudentEntry(
                                    studentId = row.studentId,
                                    rollNo = row.rollNo,
                                    studentName = row.studentName
                                )
                                next[row.studentId] = existing.copy(
                                    absent = checked,
                                    questionMarks = if (checked) emptyMap() else existing.questionMarks
                                )
                                localEntries = next
                                dirtyForAutoSave = true
                            },
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    questions.forEach { q ->
                        val qKey = q.questionNumber.toString()
                        val cellVal = if (row.isAbsent) "AB" else row.questionMarks[qKey].orEmpty()
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .padding(horizontal = 2.dp)
                                .height(34.dp)
                                .background(
                                    when {
                                        row.isAbsent -> CrimsonAbsent.copy(alpha = 0.10f)
                                        cellVal.isBlank() -> SaffronGold.copy(alpha = 0.10f)
                                        else -> MaterialTheme.colorScheme.surface
                                    },
                                    RoundedCornerShape(6.dp)
                                )
                                .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (row.isAbsent) {
                                Text("AB", color = CrimsonAbsent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            } else {
                                BasicTextField(
                                    value = cellVal,
                                    enabled = canEditSheet,
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontSize = 11.5.sp,
                                        textAlign = TextAlign.Center,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { focusManager.moveFocus(FocusDirection.Right) }
                                    ),
                                    onValueChange = { raw ->
                                        val trimmed = raw.trim()
                                        if (trimmed.isEmpty()) {
                                            validationBanner = null
                                            val next = localEntries.toMutableMap()
                                            val cur = next[row.studentId] ?: PratibhaParvStudentEntry(row.studentId, row.rollNo, row.studentName)
                                            val m = cur.questionMarks.toMutableMap().apply { remove(qKey) }
                                            next[row.studentId] = cur.copy(absent = false, questionMarks = m)
                                            localEntries = next
                                            dirtyForAutoSave = true
                                        } else if (trimmed == "-" || trimmed == PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN) {
                                            validationBanner = null
                                            val next = localEntries.toMutableMap()
                                            val cur = next[row.studentId] ?: PratibhaParvStudentEntry(row.studentId, row.rollNo, row.studentName)
                                            val m = cur.questionMarks.toMutableMap().apply { put(qKey, PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN) }
                                            next[row.studentId] = cur.copy(absent = false, questionMarks = m)
                                            localEntries = next
                                            dirtyForAutoSave = true
                                        } else {
                                            val (ok, err) = PratibhaParvAnalyticsEngine.validateCellInput(
                                                trimmed, q.maxMarks, exam.allowDecimalMarks
                                            )
                                            if (!ok) {
                                                validationBanner = "प्र. ${q.questionNumber} (${row.studentName}): $err"
                                            } else {
                                                validationBanner = null
                                                val next = localEntries.toMutableMap()
                                                val cur = next[row.studentId] ?: PratibhaParvStudentEntry(row.studentId, row.rollNo, row.studentName)
                                                val m = cur.questionMarks.toMutableMap().apply { put(qKey, trimmed) }
                                                next[row.studentId] = cur.copy(absent = false, questionMarks = m)
                                                localEntries = next
                                                dirtyForAutoSave = true
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        if (row.isAbsent) "AB" else formatPratibhaNumber(row.totalObtained),
                        modifier = Modifier.width(56.dp),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = if (row.isAbsent) CrimsonAbsent else RoyalIndigo
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            row.isAbsent -> CrimsonAbsent.copy(alpha = 0.14f)
                            !row.isComplete -> SaffronGold.copy(alpha = 0.18f)
                            row.grade == "A+" || row.grade == "A" -> EmeraldPresent.copy(alpha = 0.16f)
                            else -> RoyalIndigoContainer
                        },
                        modifier = Modifier.width(44.dp).padding(horizontal = 2.dp)
                    ) {
                        Text(
                            if (row.isAbsent) "AB" else if (row.isComplete) row.grade else "अपूर्ण",
                            textAlign = TextAlign.Center,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                }
            }

            // Live 5-Row Question-Wise Footer Summary (matching Page 2 of template!)
            item {
                Spacer(Modifier.height(6.dp))
                val footerDefs = listOf(
                    Triple("पूर्ण सही", EmeraldPresent) { q: com.example.data.model.PratibhaParvQuestionAnalysis -> if (q.assessedCount > 0) "${q.fullCorrectCount}" else "—" },
                    Triple("आंशिक सही", Color(0xFF0D9488)) { q -> if (q.assessedCount > 0) "${q.partialCorrectCount}" else "—" },
                    Triple("गलत उत्तर", Color(0xFFB45309)) { q -> if (q.assessedCount > 0) "${q.wrongCount}" else "—" },
                    Triple("प्रयास नहीं", Color(0xFF64748B)) { q -> if (q.assessedCount > 0) "${q.notAttemptedCount}" else "—" },
                    Triple("% पूर्ण सही", RoyalIndigo) { q -> if (q.assessedCount > 0) "${q.fullCorrectPercent.toInt()}%" else "—" }
                )
                footerDefs.forEach { (label, accent, valFn) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(hScroll)
                            .background(accent.copy(alpha = 0.08f))
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            label,
                            modifier = Modifier.width(256.dp).padding(end = 10.dp),
                            textAlign = TextAlign.End,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = accent
                        )
                        analysis.questionRows.forEach { qa ->
                            Text(
                                valFn(qa),
                                modifier = Modifier.width(46.dp),
                                textAlign = TextAlign.Center,
                                fontSize = 11.sp,
                                fontWeight = if (label == "% पूर्ण सही") FontWeight.Bold else FontWeight.Medium,
                                color = accent
                            )
                        }
                        Spacer(Modifier.width(104.dp))
                    }
                }
            }
        }
    }

    if (showBulkPasteDialog) {
        var pasteText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBulkPasteDialog = false },
            title = { Text("Excel से बल्क अंक पेस्ट करें", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Excel से कॉपी की गई पंक्तियाँ (Tab या Comma से अलग) यहाँ पेस्ट करें:\nप्रारूप: RollNo  StudentName  Q1  Q2 ... Q${questions.size} (या सीधे Q1..Q${questions.size}। अनुपस्थित के लिए AB और प्रयास नहीं के लिए - लिखें।)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        placeholder = { Text("1\tAarav\t1\t1\t0\t— ...") },
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val (merged, appliedCount, warnings) = PratibhaParvAnalyticsEngine.parseExcelBulkPaste(
                            pastedText = pasteText,
                            roster = rosterStudents,
                            questions = questions,
                            existingEntries = localEntries,
                            allowDecimalMarks = exam.allowDecimalMarks
                        )
                        localEntries = merged
                        dirtyForAutoSave = true
                        showBulkPasteDialog = false
                        val warnMsg = if (warnings.isNotEmpty()) " (${warnings.size} चेतावनी: ${warnings.first()})" else ""
                        onShowMessage("$appliedCount विद्यार्थियों के अंक सफलतापूर्वक पेस्ट किए गए$warnMsg")
                    },
                    enabled = pasteText.isNotBlank()
                ) { Text("अंक लागू करें") }
            },
            dismissButton = {
                TextButton(onClick = { showBulkPasteDialog = false }) { Text("रद्द करें") }
            }
        )
    }
}

@Composable
private fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.width(width).padding(horizontal = 2.dp)
    )
}
