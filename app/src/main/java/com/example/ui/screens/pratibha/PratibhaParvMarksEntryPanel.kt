package com.example.ui.screens.pratibha

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetStatus
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.Student
import com.example.data.model.formatPratibhaNumber
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronGold
import com.example.util.PratibhaParvAnalyticsEngine
import kotlinx.coroutines.delay

private enum class PratibhaEntryMode { MOBILE_CARD, SHEET_TABLE }

/**
 * Tab 3: "विद्यार्थीवार–प्रश्नवार विश्लेषण पत्रक"
 * Mobile-first, keyboard-friendly marks entry (default) with zero sticky headers blocking the mobile keyboard:
 * - Single vertically scrolling LazyColumn with `imePadding()`
 * - Focused 1-student card view with Previous/Next stepper, Student Picker dialog, Absent switch,
 *   large numeric inputs, and 1-tap Full / 0 / — quick-fill buttons per question
 * - Debounced Auto-Save, Save Draft, Bulk Paste, and Submit for Principal Approval
 * - Optional Sheet/Table toggle for large screens / side-by-side review.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    onShowMessage: (String) -> Unit,
    onDirtyStateChanged: (Boolean, () -> Unit) -> Unit = { _, _ -> },
    canWhatsAppStudent: (Student) -> Boolean = { false },
    schoolNameHi: String = com.example.data.model.SCHOOL_FULL_NAME_HI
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
    var entryMode by remember { mutableStateOf(PratibhaEntryMode.MOBILE_CARD) }
    var activeStudentIndex by remember(exam.id) { mutableIntStateOf(0) }
    var showStudentPickerDialog by remember { mutableStateOf(false) }
    var showOverviewDetails by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSheetPage by remember { mutableIntStateOf(0) }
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

    val analytics = remember(workingSheet, rosterStudents) {
        PratibhaParvAnalyticsEngine.analyzeSheet(workingSheet, rosterStudents)
    }

    val allStudentsOrdered = analytics.studentRows
    val safeIndex = activeStudentIndex.coerceIn(0, (allStudentsOrdered.size - 1).coerceAtLeast(0))
    LaunchedEffect(allStudentsOrdered.size) {
        if (activeStudentIndex != safeIndex) activeStudentIndex = safeIndex
    }

    val sheetPages = remember(analytics.studentRows) {
        analytics.studentRows.chunked(25)
    }

    val displayedStudents = remember(analytics.studentRows, selectedSheetPage, searchQuery, sheetPages) {
        val base = if (selectedSheetPage == 0) {
            analytics.studentRows
        } else {
            sheetPages.getOrNull(selectedSheetPage - 1) ?: analytics.studentRows
        }
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) base else base.filter {
            it.studentName.lowercase().contains(q) ||
                it.rollNo.lowercase().contains(q)
        }
    }

    // Debounced auto-save (2.4s after last edit)
    LaunchedEffect(localEntries, dirtyForAutoSave, canEditSheet) {
        if (!dirtyForAutoSave || !canEditSheet) return@LaunchedEffect
        delay(2400L)
        val currentStatus = sheet?.statusEnum ?: PratibhaParvSheetStatus.DRAFT
        val targetStatus = if (currentStatus == PratibhaParvSheetStatus.RETURNED) {
            PratibhaParvSheetStatus.DRAFT
        } else {
            currentStatus
        }
        onSaveSheet(
            localEntries,
            targetStatus,
            "स्वतः सेव (Auto-Save) • ${analytics.totalPresentAssessed} उपस्थित",
            true
        )
        dirtyForAutoSave = false
        lastAutoSavedLabel = "ऑटो-सेव पूर्ण ✓"
    }

    val isLocked = sheet?.statusEnum == PratibhaParvSheetStatus.APPROVED
    val editableNow = canEditSheet && !isLocked

    fun updateStudentCell(student: Student, qNo: Int, maxM: Double, rawText: String) {
        if (!editableNow) return
        val existing = localEntries[student.id] ?: PratibhaParvStudentEntry(
            studentId = student.id,
            rollNo = student.rollNo,
            studentName = student.name
        )
        val trimmed = rawText.trim()
        val key = qNo.toString()
        val updatedMarks = existing.questionMarks.toMutableMap()

        when {
            trimmed.isEmpty() -> {
                updatedMarks.remove(key)
                validationBanner = null
            }
            trimmed.equals("AB", ignoreCase = true) -> {
                localEntries = localEntries + (student.id to existing.copy(absent = true, questionMarks = emptyMap()))
                dirtyForAutoSave = true
                validationBanner = null
                return
            }
            trimmed == PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN || trimmed == "-" || trimmed == "--" -> {
                updatedMarks[key] = PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN
                validationBanner = null
            }
            else -> {
                val parsed = trimmed.toDoubleOrNull()
                if (parsed == null) {
                    validationBanner = "प्र.$qNo (${student.name}): केवल संख्या, '0', '—' या खाली मान दर्ज करें।"
                    return
                }
                if (parsed < 0.0 || parsed > maxM + 1e-6) {
                    validationBanner = "प्र.$qNo (${student.name}): अंक 0 से ${formatPratibhaNumber(maxM)} के बीच होने चाहिए।"
                    return
                }
                if (!exam.allowDecimalMarks && parsed % 1.0 != 0.0) {
                    validationBanner = "प्र.$qNo: दशमलव अंक इस परीक्षा में बंद हैं (पूर्णांक दर्ज करें)।"
                    return
                }
                updatedMarks[key] = formatPratibhaNumber(parsed)
                validationBanner = null
            }
        }
        localEntries = localEntries + (
            student.id to existing.copy(
                absent = false,
                questionMarks = updatedMarks
            )
            )
        dirtyForAutoSave = true
    }

    fun toggleStudentAbsent(student: Student, absent: Boolean) {
        if (!editableNow) return
        val existing = localEntries[student.id] ?: PratibhaParvStudentEntry(
            studentId = student.id,
            rollNo = student.rollNo,
            studentName = student.name
        )
        localEntries = localEntries + (
            student.id to existing.copy(
                absent = absent,
                questionMarks = if (absent) emptyMap() else existing.questionMarks
            )
            )
        dirtyForAutoSave = true
    }

    fun triggerSaveDraft(silent: Boolean = false) {
        onSaveSheet(
            localEntries,
            PratibhaParvSheetStatus.DRAFT,
            "ड्राफ्ट सहेजा गया ($actorName • $actorRole)",
            silent
        )
        dirtyForAutoSave = false
        lastAutoSavedLabel = "सहेजा गया ✓"
    }

    LaunchedEffect(exam.id, dirtyForAutoSave, editableNow, localEntries) {
        onDirtyStateChanged(dirtyForAutoSave && editableNow) {
            triggerSaveDraft(silent = false)
        }
    }

    val focusManager = LocalFocusManager.current
    val isKeyboardOpen = WindowInsets.isImeVisible
    val sheetHorizontalScroll = rememberScrollState()

    // Single vertically scrolling LazyColumn — parent Scaffold(WindowInsets.safeDrawing) + consumeWindowInsets
    // already handles IME once, preventing any duplicate extending blank layer above the mobile keyboard.
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pratibha_marks_entry_panel"),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 6.dp,
            bottom = if (isKeyboardOpen) 12.dp else 72.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (entryMode == PratibhaEntryMode.SHEET_TABLE) 0.dp else 10.dp)
    ) {
        // 1. Compact, collapsible exam summary + Mode Switcher (scrolls freely out of the way when typing!)
        item(key = "header_controls") {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "कक्षा ${exam.className}-${exam.section} • ${exam.subjectName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RoyalIndigo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "पूर्णांक: ${formatPratibhaNumber(analytics.maxMarks)} • ${questions.size} प्रश्न • ${analytics.entryCompletionPercent.toInt()}% पूर्ण" +
                                    (lastAutoSavedLabel?.let { " • $it" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { showOverviewDetails = !showOverviewDetails },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(if (showOverviewDetails) "कम दिखाएँ" else "विवरण", style = MaterialTheme.typography.labelSmall)
                            Icon(
                                if (showOverviewDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (analytics.entryCompletionPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(5.dp),
                        color = if (analytics.entryCompletionPercent >= 99.9) EmeraldPresent else RoyalIndigo
                    )

                    // Mode Switcher: Mobile Card Entry (Default) vs Classic Sheet/Table View
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = entryMode == PratibhaEntryMode.MOBILE_CARD,
                            onClick = { entryMode = PratibhaEntryMode.MOBILE_CARD },
                            label = { Text("मोबाइल कार्ड (आसान)", maxLines = 1) },
                            leadingIcon = { Icon(Icons.Default.Smartphone, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f).testTag("pratibha_mode_mobile_card")
                        )
                        FilterChip(
                            selected = entryMode == PratibhaEntryMode.SHEET_TABLE,
                            onClick = { entryMode = PratibhaEntryMode.SHEET_TABLE },
                            label = { Text("शीट व्यू (Table)", maxLines = 1) },
                            leadingIcon = { Icon(Icons.Default.GridView, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f).testTag("pratibha_mode_sheet_table")
                        )
                    }

                    if (showOverviewDetails) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("दर्ज: ${analytics.totalEnrolled} • उपस्थित: ${analytics.totalPresentAssessed} • अनु.: ${analytics.totalAbsent}", style = MaterialTheme.typography.labelSmall)
                            Text("स्थिति: ${(sheet?.statusEnum ?: PratibhaParvSheetStatus.DRAFT).labelHi}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showBulkPasteDialog = true },
                                enabled = editableNow,
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("pratibha_bulk_paste_btn")
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("बल्क पेस्ट", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { triggerSaveDraft(silent = false) },
                                enabled = editableNow && !isBusy,
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag("pratibha_save_draft_btn")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ड्राफ्ट सेव", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (editableNow) {
                            Button(
                                onClick = {
                                    onSaveSheet(
                                        localEntries,
                                        PratibhaParvSheetStatus.SUBMITTED,
                                        "प्राचार्य अनुमोदन हेतु सबमिट ($actorName • ${analytics.entryCompletionPercent.toInt()}% पूर्ण)",
                                        false
                                    )
                                    dirtyForAutoSave = false
                                },
                                enabled = !isBusy && analytics.totalEnrolled > 0,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp).testTag("pratibha_submit_approval_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("प्राचार्य अनुमोदन हेतु सबमिट करें", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (!validationBanner.isNullOrBlank()) {
                        Surface(
                            color = CrimsonAbsent.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                validationBanner.orEmpty(),
                                modifier = Modifier.padding(8.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonAbsent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (isLocked) {
                        Surface(
                            color = EmeraldPresentContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "यह पत्रक प्राचार्य द्वारा अनुमोदित एवं लॉक है (Approved & Locked)।",
                                modifier = Modifier.padding(8.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPresent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        if (allStudentsOrdered.isEmpty()) {
            item(key = "empty_students") {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "कक्षा ${exam.className}-${exam.section} में कोई विद्यार्थी नहीं मिला।",
                        modifier = Modifier.padding(24.dp),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (entryMode == PratibhaEntryMode.MOBILE_CARD) {
            // =========================================================================
            // MOBILE-FIRST SINGLE-STUDENT FOCUSED CARD ENTRY (DEFAULT)
            // =========================================================================
            val currentRow = allStudentsOrdered[safeIndex]
            val currentStudent = rosterStudents.firstOrNull { it.id == currentRow.studentId }
                ?: Student(
                    id = currentRow.studentId,
                    name = currentRow.studentName,
                    rollNo = currentRow.rollNo,
                    className = exam.className,
                    section = exam.section
                )
            val currentEntry = localEntries[currentRow.studentId]

            // 2. Student Stepper & Live Total Card
            item(key = "mobile_student_nav_${currentRow.studentId}") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = RoyalIndigoContainer.copy(alpha = 0.55f)),
                    border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = RoyalIndigo
                            ) {
                                Text(
                                    text = "विद्यार्थी ${safeIndex + 1} / ${allStudentsOrdered.size}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = { showStudentPickerDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 40.dp).testTag("pratibha_pick_student_btn")
                            ) {
                                Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("विद्यार्थी चुनें", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentRow.studentName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "रोल नं.: ${currentRow.rollNo.ifBlank { "${safeIndex + 1}" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            com.example.ui.components.StudentWhatsAppIconButton(
                                student = currentStudent,
                                visible = canWhatsAppStudent(currentStudent),
                                schoolNameHi = schoolNameHi,
                                onShowMessage = onShowMessage,
                                compact = true
                            )
                            Spacer(Modifier.width(4.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (currentRow.isAbsent) CrimsonAbsent.copy(alpha = 0.14f) else EmeraldPresentContainer
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (currentRow.isAbsent) "AB" else "${formatPratibhaNumber(currentRow.totalObtained)} / ${formatPratibhaNumber(analytics.maxMarks)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (currentRow.isAbsent) CrimsonAbsent else EmeraldPresent
                                    )
                                    Text(
                                        text = if (currentRow.isAbsent) "अनुपस्थित" else "ग्रेड ${currentRow.grade} (${currentRow.percentage.toInt()}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (currentRow.isAbsent) CrimsonAbsent else EmeraldPresent
                                    )
                                }
                            }
                        }

                        // Absent Toggle + Quick Fill All Full / Clear
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Switch(
                                    checked = currentRow.isAbsent,
                                    onCheckedChange = { toggleStudentAbsent(currentStudent, it) },
                                    enabled = editableNow,
                                    modifier = Modifier.testTag("pratibha_student_absent_switch")
                                )
                                Text(
                                    text = if (currentRow.isAbsent) "अनुपस्थित (AB) चिह्नित" else "उपस्थित (अंक दर्ज करें)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (currentRow.isAbsent) CrimsonAbsent else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (editableNow && !currentRow.isAbsent) {
                                Text(
                                    text = "${currentRow.enteredQuestionsCount}/${questions.size} पूर्ण",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!currentRow.isComplete) SaffronGold else EmeraldPresent
                                )
                            }
                        }

                        // Previous / Next Student Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { if (safeIndex > 0) activeStudentIndex = safeIndex - 1 },
                                enabled = safeIndex > 0,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pratibha_prev_student_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("पिछला", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    if (dirtyForAutoSave && editableNow) triggerSaveDraft(silent = true)
                                    if (safeIndex < allStudentsOrdered.lastIndex) activeStudentIndex = safeIndex + 1
                                },
                                enabled = safeIndex < allStudentsOrdered.lastIndex,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pratibha_next_student_btn")
                            ) {
                                Text("अगला विद्यार्थी", fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // 3. Mobile Question Cards (1 per question, spacious numeric input + 1-tap Full / 0 / — buttons!)
            if (currentRow.isAbsent) {
                item(key = "student_absent_card") {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = CrimsonAbsent.copy(alpha = 0.08f)),
                        border = BorderStroke(1.dp, CrimsonAbsent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "${currentRow.studentName} अनुपस्थित (AB) चिह्नित हैं।",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = CrimsonAbsent
                            )
                            Text(
                                "अंक दर्ज करने के लिए ऊपर अनुपस्थित स्विच बंद करें या 'अगला विद्यार्थी' चुनें।",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(questions, key = { _, q -> "mq_${currentRow.studentId}_${q.questionNumber}" }) { qIdx, q ->
                    val rawVal = currentEntry?.questionMarks?.get(q.questionNumber.toString()).orEmpty()
                    MobileQuestionMarkCard(
                        question = q,
                        rawValue = rawVal,
                        allowDecimal = exam.allowDecimalMarks,
                        enabled = editableNow,
                        isLast = qIdx == questions.lastIndex,
                        onValueChange = { updated ->
                            updateStudentCell(currentStudent, q.questionNumber, q.maxMarks, updated)
                        },
                        onNextFocus = { focusManager.moveFocus(FocusDirection.Down) }
                    )
                }
            }

            // 4. Bottom Save & Next Student Bar (scrolls naturally at the bottom of the questions!)
            item(key = "mobile_bottom_actions") {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { triggerSaveDraft(silent = false) },
                                enabled = editableNow && !isBusy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("सेव करें", fontWeight = FontWeight.Bold)
                            }
                            if (safeIndex < allStudentsOrdered.lastIndex) {
                                Button(
                                    onClick = {
                                        if (editableNow) triggerSaveDraft(silent = true)
                                        activeStudentIndex = safeIndex + 1
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                                    modifier = Modifier.weight(1.2f).heightIn(min = 48.dp).testTag("pratibha_save_and_next_btn")
                                ) {
                                    Text("सेव व अगला विद्यार्थी", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            } else if (editableNow) {
                                Button(
                                    onClick = {
                                        onSaveSheet(
                                            localEntries,
                                            PratibhaParvSheetStatus.SUBMITTED,
                                            "प्राचार्य अनुमोदन हेतु सबमिट ($actorName • ${analytics.entryCompletionPercent.toInt()}% पूर्ण)",
                                            false
                                        )
                                        dirtyForAutoSave = false
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("अनुमोदन हेतु सबमिट", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // =========================================================================
            // OPTIONAL CLASSIC SHEET / TABLE VIEW (FOR TABLET / SIDE-BY-SIDE REVIEW)
            // =========================================================================
            item(key = "sheet_search_and_pages") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("विद्यार्थी नाम / रोल नं. खोजें...", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (sheetPages.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedSheetPage == 0,
                                    onClick = { selectedSheetPage = 0 },
                                    label = { Text("सभी (${analytics.totalEnrolled})") }
                                )
                            }
                            itemsIndexed(sheetPages) { pgIdx, _ ->
                                val startNum = pgIdx * 25 + 1
                                val endNum = minOf((pgIdx + 1) * 25, analytics.totalEnrolled)
                                FilterChip(
                                    selected = selectedSheetPage == pgIdx + 1,
                                    onClick = { selectedSheetPage = pgIdx + 1 },
                                    label = { Text("शीट ${pgIdx + 1} ($startNum–$endNum)") }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "sheet_table_header") {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RoyalIndigo)
                        .horizontalScroll(sheetHorizontalScroll)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderCell("क्र.", 34.dp)
                    HeaderCell("विद्यार्थी का नाम", 172.dp)
                    HeaderCell("AB", 36.dp)
                    questions.forEach { q ->
                        HeaderCell("प्र.${q.questionNumber}\n(${formatPratibhaNumber(q.maxMarks)})", 48.dp)
                    }
                    HeaderCell("कुल", 52.dp)
                    HeaderCell("ग्रेड", 42.dp)
                }
            }

            items(displayedStudents, key = { "sheet_row_${it.studentId}" }) { row ->
                val studentObj = rosterStudents.firstOrNull { it.id == row.studentId }
                    ?: Student(
                        id = row.studentId,
                        name = row.studentName,
                        rollNo = row.rollNo,
                        className = exam.className,
                        section = exam.section
                    )
                val rowBg = when {
                    row.isAbsent -> CrimsonAbsent.copy(alpha = 0.08f)
                    !row.isComplete -> SaffronGold.copy(alpha = 0.09f)
                    row.serialNumber % 2 == 0 -> MaterialTheme.colorScheme.surfaceContainerLowest
                    else -> MaterialTheme.colorScheme.surface
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                        .horizontalScroll(sheetHorizontalScroll)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${row.serialNumber}", modifier = Modifier.width(34.dp), textAlign = TextAlign.Center, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.width(172.dp).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.studentName, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(row.rollNo.ifBlank { "—" }, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        com.example.ui.components.StudentWhatsAppIconButton(
                            student = studentObj,
                            visible = canWhatsAppStudent(studentObj),
                            schoolNameHi = schoolNameHi,
                            onShowMessage = onShowMessage,
                            compact = true,
                            testTagOverride = "pratibha_table_whatsapp_${studentObj.id}"
                        )
                    }
                    Box(modifier = Modifier.width(36.dp), contentAlignment = Alignment.Center) {
                        Checkbox(
                            checked = row.isAbsent,
                            onCheckedChange = { toggleStudentAbsent(studentObj, it) },
                            enabled = editableNow,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    val entry = localEntries[row.studentId]
                    questions.forEach { q ->
                        val rawVal = if (row.isAbsent) "AB" else entry?.questionMarks?.get(q.questionNumber.toString()).orEmpty()
                        val isFullCell = !row.isAbsent && rawVal.toDoubleOrNull()?.let { it + 1e-6 >= q.maxMarks } == true
                        val cellBg = when {
                            row.isAbsent -> CrimsonAbsent.copy(alpha = 0.10f)
                            rawVal.isBlank() -> SaffronGold.copy(alpha = 0.15f)
                            isFullCell -> EmeraldPresent.copy(alpha = 0.14f)
                            else -> Color.Transparent
                        }
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(34.dp)
                                .padding(horizontal = 2.dp)
                                .background(cellBg, RoundedCornerShape(6.dp))
                                .border(0.6.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (row.isAbsent) {
                                Text("AB", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CrimsonAbsent)
                            } else {
                                BasicTextField(
                                    value = rawVal,
                                    onValueChange = { updated -> updateStudentCell(studentObj, q.questionNumber, q.maxMarks, updated) },
                                    enabled = editableNow,
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (exam.allowDecimalMarks) KeyboardType.Decimal else KeyboardType.Number,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Right) }),
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        if (row.isAbsent) "AB" else formatPratibhaNumber(row.totalObtained),
                        modifier = Modifier.width(52.dp),
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (row.isAbsent) CrimsonAbsent else RoyalIndigo
                    )
                    Text(
                        row.grade,
                        modifier = Modifier.width(42.dp),
                        textAlign = TextAlign.Center,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (row.grade == "E" || row.grade == "AB") CrimsonAbsent else EmeraldPresent
                    )
                }
            }
        }
    }

    // Student Jump / Picker Dialog
    if (showStudentPickerDialog) {
        var pickerQuery by remember { mutableStateOf("") }
        val pickerList = remember(allStudentsOrdered, pickerQuery) {
            val q = pickerQuery.trim().lowercase()
            if (q.isBlank()) allStudentsOrdered else allStudentsOrdered.filter {
                it.studentName.lowercase().contains(q) ||
                    it.rollNo.lowercase().contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { showStudentPickerDialog = false },
            title = { Text("विद्यार्थी चुनें (${allStudentsOrdered.size})", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        placeholder = { Text("नाम या रोल नं. खोजें...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(pickerList, key = { it.studentId }) { stRow ->
                            val idxInAll = allStudentsOrdered.indexOfFirst { it.studentId == stRow.studentId }
                            val isSelected = idxInAll == safeIndex
                            Surface(
                                onClick = {
                                    if (idxInAll >= 0) activeStudentIndex = idxInAll
                                    showStudentPickerDialog = false
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) RoyalIndigoContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) RoyalIndigo else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${stRow.serialNumber}. ${stRow.studentName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "रोल: ${stRow.rollNo.ifBlank { "-" }} • ${if (stRow.isAbsent) "AB" else "${formatPratibhaNumber(stRow.totalObtained)} अंक (${stRow.grade})"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val pickerStu = rosterStudents.firstOrNull { it.id == stRow.studentId }
                                        ?: Student(
                                            id = stRow.studentId,
                                            name = stRow.studentName,
                                            rollNo = stRow.rollNo,
                                            className = exam.className,
                                            section = exam.section
                                        )
                                    com.example.ui.components.StudentWhatsAppIconButton(
                                        student = pickerStu,
                                        visible = canWhatsAppStudent(pickerStu),
                                        schoolNameHi = schoolNameHi,
                                        onShowMessage = onShowMessage,
                                        compact = true,
                                        testTagOverride = "pratibha_picker_whatsapp_${stRow.studentId}"
                                    )
                                    if (stRow.isComplete) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStudentPickerDialog = false }) { Text("बंद करें") }
            }
        )
    }

    if (showBulkPasteDialog) {
        BulkPasteMarksDialog(
            questionCount = questions.size,
            onDismiss = { showBulkPasteDialog = false },
            onApplyPaste = { rawText ->
                val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
                val updated = localEntries.toMutableMap()
                var appliedRows = 0
                val studentsOrdered = analytics.studentRows
                lines.forEachIndexed { idx, line ->
                    val cols = line.split('\t', ',').map { it.trim() }
                    val targetRow = studentsOrdered.firstOrNull { row ->
                        cols.firstOrNull()?.let { first ->
                            row.rollNo.equals(first, ignoreCase = true) ||
                                row.studentName.equals(first, ignoreCase = true)
                        } == true
                    } ?: studentsOrdered.getOrNull(idx) ?: return@forEachIndexed
                    val startCol = if (cols.size > questions.size) 1 else 0
                    val firstMark = cols.getOrNull(startCol).orEmpty()
                    if (firstMark.equals("AB", ignoreCase = true)) {
                        updated[targetRow.studentId] = PratibhaParvStudentEntry(
                            studentId = targetRow.studentId,
                            rollNo = targetRow.rollNo,
                            studentName = targetRow.studentName,
                            absent = true,
                            questionMarks = emptyMap()
                        )
                        appliedRows++
                    } else {
                        val qMap = mutableMapOf<String, String>()
                        questions.forEachIndexed { qIdx, q ->
                            val token = cols.getOrNull(startCol + qIdx).orEmpty().trim()
                            if (token == PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN || token == "-") {
                                qMap[q.questionNumber.toString()] = PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN
                            } else {
                                val num = token.toDoubleOrNull()
                                if (num != null && num >= 0.0 && num <= q.maxMarks + 1e-6) {
                                    qMap[q.questionNumber.toString()] = formatPratibhaNumber(num)
                                }
                            }
                        }
                        updated[targetRow.studentId] = PratibhaParvStudentEntry(
                            studentId = targetRow.studentId,
                            rollNo = targetRow.rollNo,
                            studentName = targetRow.studentName,
                            absent = false,
                            questionMarks = qMap
                        )
                        appliedRows++
                    }
                }
                localEntries = updated
                dirtyForAutoSave = true
                showBulkPasteDialog = false
                onShowMessage("$appliedRows विद्यार्थियों के अंक बल्क पेस्ट किए गए।")
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MobileQuestionMarkCard(
    question: PratibhaParvQuestionItem,
    rawValue: String,
    allowDecimal: Boolean,
    enabled: Boolean,
    isLast: Boolean,
    onValueChange: (String) -> Unit,
    onNextFocus: () -> Unit
) {
    val maxStr = formatPratibhaNumber(question.maxMarks)
    val isFull = rawValue.toDoubleOrNull()?.let { it >= question.maxMarks - 1e-6 } == true
    val isZero = rawValue == "0"
    val isNotAttempted = rawValue == PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN || rawValue == "-"

    val borderColor = when {
        rawValue.isBlank() -> MaterialTheme.colorScheme.outlineVariant
        isFull -> EmeraldPresent.copy(alpha = 0.65f)
        isNotAttempted -> SaffronGold.copy(alpha = 0.65f)
        else -> RoyalIndigo.copy(alpha = 0.55f)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isFull) EmeraldPresentContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pratibha_mobile_q_${question.questionNumber}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = RoyalIndigoContainer
                    ) {
                        Text(
                            text = "प्र.${question.questionNumber}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = RoyalIndigo,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "अधिकतम अंक: $maxStr",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (question.loCode.isNotBlank()) {
                            Text(
                                text = "LO: ${question.loCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Big, thumb-friendly numeric input box
                OutlinedTextField(
                    value = rawValue,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = true,
                    placeholder = { Text("0-$maxStr", fontSize = 13.sp) },
                    textStyle = TextStyle(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number,
                        imeAction = if (isLast) ImeAction.Done else ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { onNextFocus() }),
                    modifier = Modifier
                        .width(104.dp)
                        .testTag("pratibha_q_input_${question.questionNumber}")
                )
            }

            // 1-tap Quick Entry Chips (saves tons of typing on mobile!)
            if (enabled) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = isFull,
                        onClick = { onValueChange(maxStr) },
                        label = { Text("पूर्ण ($maxStr)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                    )
                    if (question.maxMarks >= 2.0) {
                        val half = formatPratibhaNumber(kotlin.math.floor(question.maxMarks / 2.0))
                        if (half != "0" && half != maxStr) {
                            FilterChip(
                                selected = rawValue == half,
                                onClick = { onValueChange(half) },
                                label = { Text(half, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    FilterChip(
                        selected = isZero,
                        onClick = { onValueChange("0") },
                        label = { Text("0 (गलत)", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = isNotAttempted,
                        onClick = { onValueChange(PRATIBHA_PARV_NOT_ATTEMPTED_TOKEN) },
                        label = { Text("— (अनुत्तरित)", style = MaterialTheme.typography.labelSmall) }
                    )
                    if (rawValue.isNotBlank()) {
                        TextButton(
                            onClick = { onValueChange("") },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text("साफ़", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        lineHeight = 12.sp,
        modifier = Modifier.width(width).padding(horizontal = 2.dp)
    )
}

@Composable
private fun BulkPasteMarksDialog(
    questionCount: Int,
    onDismiss: () -> Unit,
    onApplyPaste: (String) -> Unit
) {
    var pasteText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("बल्क पेस्ट (Excel / CSV अंक)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "प्रत्येक पंक्ति में 1 विद्यार्थी के $questionCount प्रश्नों के अंक कॉमा या टैब से अलग कर पेस्ट करें। अनुपस्थित हेतु 'AB' और अनुत्तरित हेतु '—' लिखें।",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    placeholder = { Text("उदा.: 1, 1, 0, 2, —, 3, ...\nAB") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onApplyPaste(pasteText) },
                enabled = pasteText.isNotBlank()
            ) {
                Text("लागू करें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}
