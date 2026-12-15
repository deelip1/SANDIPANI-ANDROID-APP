package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamShift
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.SchoolWing
import com.example.data.model.TermExamSchedule
import com.example.util.ExamTimetableAndAdmitCardEngine
import com.example.util.TermExaminationEngine
import com.example.util.UnifiedTeacherRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TermExamScheduleEditorDialog(
    initialSchedule: TermExamSchedule?,
    defaultWing: SchoolWing,
    defaultTerm: ExamTermType,
    academicSession: String,
    sectionsByClass: Map<String, List<String>>,
    teachers: List<UnifiedTeacherRecord>,
    holidayDatesIso: Set<String> = emptySet(),
    isBusy: Boolean,
    onSave: (TermExamSchedule) -> Unit,
    onDismiss: () -> Unit
) {
    val todayIso = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
    var wing by remember { mutableStateOf(initialSchedule?.wingEnum ?: defaultWing) }
    var term by remember { mutableStateOf(initialSchedule?.termEnum ?: defaultTerm) }
    var className by remember {
        mutableStateOf(initialSchedule?.className?.ifBlank { wing.classes.firstOrNull().orEmpty() } ?: wing.classes.firstOrNull().orEmpty())
    }
    val availableSections = remember(className, sectionsByClass) {
        sectionsByClass[className.trim()] ?: listOf("A", "B", "C", "D")
    }
    var section by remember {
        mutableStateOf(initialSchedule?.section?.ifBlank { availableSections.firstOrNull() ?: "A" } ?: (availableSections.firstOrNull() ?: "A"))
    }
    val subjectSuggestions = remember(className) { classAppropriateSubjectsFor(className) }
    var subjectName by remember {
        mutableStateOf(initialSchedule?.subjectName?.ifBlank { subjectSuggestions.firstOrNull() ?: "Hindi" } ?: (subjectSuggestions.firstOrNull() ?: "Hindi"))
    }
    var examDateIso by remember { mutableStateOf(initialSchedule?.examDateIso?.ifBlank { todayIso } ?: todayIso) }
    var shift by remember { mutableStateOf(initialSchedule?.shiftEnum ?: ExamShift.MORNING) }
    var reportingTime by remember {
        mutableStateOf(
            initialSchedule?.reportingTime?.ifBlank { if (shift == ExamShift.MORNING) "08:30 AM" else "12:30 PM" }
                ?: if (shift == ExamShift.MORNING) "08:30 AM" else "12:30 PM"
        )
    }
    var startTime by remember { mutableStateOf(initialSchedule?.startTime?.ifBlank { shift.defaultStart } ?: shift.defaultStart) }
    var endTime by remember { mutableStateOf(initialSchedule?.endTime?.ifBlank { shift.defaultEnd } ?: shift.defaultEnd) }
    var streamCode by remember { mutableStateOf(initialSchedule?.streamCode.orEmpty()) }
    var maxMarksText by remember {
        mutableStateOf(
            TermExaminationEngine.formatMarkNumber(initialSchedule?.maxMarks ?: term.defaultMaxMarks)
        )
    }
    var theoryMaxText by remember {
        mutableStateOf(
            if (initialSchedule != null && initialSchedule.theoryMaxMarks > 0.0)
                TermExaminationEngine.formatMarkNumber(initialSchedule.theoryMaxMarks)
            else ""
        )
    }
    var practicalMaxText by remember {
        mutableStateOf(
            if (initialSchedule != null && initialSchedule.practicalMaxMarks > 0.0)
                TermExaminationEngine.formatMarkNumber(initialSchedule.practicalMaxMarks)
            else ""
        )
    }
    var subjectCode by remember { mutableStateOf(initialSchedule?.subjectCode.orEmpty()) }
    var passingMarksText by remember {
        mutableStateOf(
            TermExaminationEngine.formatMarkNumber(initialSchedule?.passingMarks ?: term.defaultPassingMarks)
        )
    }
    var roomNo by remember { mutableStateOf(initialSchedule?.roomNo.orEmpty()) }
    var invigilatorQuery by remember { mutableStateOf("") }
    var selectedInvigilatorUid by remember { mutableStateOf(initialSchedule?.invigilatorUid.orEmpty()) }
    var selectedInvigilatorName by remember { mutableStateOf(initialSchedule?.invigilatorName.orEmpty()) }

    val matchingTeachers = remember(teachers, invigilatorQuery) {
        val q = invigilatorQuery.trim().lowercase(Locale.ROOT)
        val base = if (q.isBlank()) teachers else teachers.filter {
            it.fullName.lowercase(Locale.ROOT).contains(q) ||
                it.displayTeacherId.lowercase(Locale.ROOT).contains(q)
        }
        base.take(10)
    }

    val maxM = maxMarksText.toDoubleOrNull() ?: 0.0
    val passM = passingMarksText.toDoubleOrNull() ?: 0.0
    val isValid = className.isNotBlank() &&
        section.isNotBlank() &&
        subjectName.isNotBlank() &&
        examDateIso.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) &&
        maxM >= 1.0 &&
        passM in 0.0..maxM

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        modifier = Modifier.testTag("term_exam_schedule_dialog"),
        title = {
            Text(
                text = if (initialSchedule == null) "नई टर्म परीक्षा समय-सारिणी जोड़ें" else "परीक्षा समय-सारिणी संपादित करें",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 490.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("1. परीक्षा सत्र (Exam Term)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ExamTermType.entries.forEach { t ->
                        FilterChip(
                            selected = term == t,
                            onClick = {
                                term = t
                                if (initialSchedule == null) {
                                    maxMarksText = TermExaminationEngine.formatMarkNumber(t.defaultMaxMarks)
                                    passingMarksText = TermExaminationEngine.formatMarkNumber(t.defaultPassingMarks)
                                }
                            },
                            label = { Text(t.hindiLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("2. विंग (5 Wings)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SchoolWing.entries.forEach { w ->
                        FilterChip(
                            selected = wing == w,
                            onClick = {
                                wing = w
                                if (className !in w.classes) {
                                    className = w.classes.firstOrNull().orEmpty()
                                    val secs = sectionsByClass[className] ?: listOf("A")
                                    section = secs.firstOrNull() ?: "A"
                                    val subjs = classAppropriateSubjectsFor(className)
                                    if (subjectName !in subjs && subjs.isNotEmpty()) subjectName = subjs.first()
                                }
                            },
                            label = { Text(w.englishLabel.replace(" Wing", ""), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("3. कक्षा व सेक्शन (${wing.hindiLabel})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    wing.classes.forEach { cls ->
                        FilterChip(
                            selected = className.equals(cls, ignoreCase = true),
                            onClick = {
                                className = cls
                                val secs = sectionsByClass[cls] ?: listOf("A")
                                if (section !in secs) section = secs.firstOrNull() ?: "A"
                            },
                            label = { Text("कक्षा $cls") }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    availableSections.forEach { sec ->
                        FilterChip(
                            selected = section.equals(sec, ignoreCase = true),
                            onClick = { section = sec },
                            label = { Text("Sec $sec") }
                        )
                    }
                }

                Text("4. विषय (Subject)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    subjectSuggestions.forEach { sub ->
                        FilterChip(
                            selected = subjectName.equals(sub, ignoreCase = true),
                            onClick = {
                                subjectName = sub
                                if (className.trim() in setOf("9", "10", "11", "12")) {
                                    com.example.data.model.MpbseSubjectCatalog.findBlueprint(sub, className)?.let { bp ->
                                        subjectCode = bp.subjectCode
                                        maxMarksText = TermExaminationEngine.formatMarkNumber(bp.totalMax)
                                        theoryMaxText = TermExaminationEngine.formatMarkNumber(bp.theoryMax)
                                        practicalMaxText = TermExaminationEngine.formatMarkNumber(bp.practicalMax)
                                        passingMarksText = TermExaminationEngine.formatMarkNumber(bp.passingMarks)
                                    }
                                }
                            },
                            label = { Text(sub, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subjectName,
                        onValueChange = { subjectName = it },
                        label = { Text("विषय का नाम *") },
                        singleLine = true,
                        modifier = Modifier.weight(1.7f).testTag("term_exam_subject_input")
                    )
                    if (className.trim() in setOf("9", "10", "11", "12")) {
                        OutlinedTextField(
                            value = subjectCode,
                            onValueChange = { subjectCode = it.take(12) },
                            label = { Text("MPBSE कोड") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }

                Text("5. दिनांक, पाली एवं समय (Date & Shift)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = examDateIso,
                    onValueChange = { examDateIso = it },
                    label = { Text("परीक्षा दिनांक (YYYY-MM-DD) *") },
                    placeholder = { Text("2026-10-15") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("term_exam_date_input")
                )
                val dateWarning = remember(examDateIso, holidayDatesIso) {
                    ExamTimetableAndAdmitCardEngine.validateSundayOrHoliday(examDateIso, holidayDatesIso)
                }
                if (dateWarning != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = dateWarning,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                if (className.trim() in setOf("11", "12")) {
                    Text("संकाय (Stream — Optional)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = streamCode.isBlank(), onClick = { streamCode = "" }, label = { Text("सभी / कॉमन", style = MaterialTheme.typography.labelSmall) })
                        MpbseStreamGroup.forClass(className).forEach { st ->
                            FilterChip(
                                selected = streamCode.equals(st.code, ignoreCase = true),
                                onClick = { streamCode = st.code },
                                label = { Text(ExamTimetableAndAdmitCardEngine.shortStreamTag(st.code), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExamShift.entries.forEach { s ->
                        FilterChip(
                            selected = shift == s,
                            onClick = {
                                shift = s
                                reportingTime = if (s == ExamShift.MORNING) "08:30 AM" else "12:30 PM"
                                startTime = s.defaultStart
                                endTime = s.defaultEnd
                            },
                            label = { Text(s.hindiLabel) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = reportingTime,
                        onValueChange = { reportingTime = it },
                        label = { Text("रिपोर्टिंग") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("प्रारंभ समय") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("समाप्ति समय") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxMarksText,
                        onValueChange = { maxMarksText = it },
                        label = { Text("पूर्णांक (Max) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("term_exam_max_marks_input")
                    )
                    OutlinedTextField(
                        value = passingMarksText,
                        onValueChange = { passingMarksText = it },
                        label = { Text("उत्तीर्णांक (Pass) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("term_exam_pass_marks_input")
                    )
                }

                if (className.trim() in setOf("9", "10", "11", "12")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = theoryMaxText,
                            onValueChange = {
                                theoryMaxText = it
                                val t = it.toDoubleOrNull() ?: 0.0
                                val p = practicalMaxText.toDoubleOrNull() ?: 0.0
                                if (t + p > 0.0) maxMarksText = TermExaminationEngine.formatMarkNumber(t + p)
                            },
                            label = { Text("सैद्धांतिक (Theory Max)") },
                            placeholder = { Text("70 / 75 / 80") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = practicalMaxText,
                            onValueChange = {
                                practicalMaxText = it
                                val t = theoryMaxText.toDoubleOrNull() ?: 0.0
                                val p = it.toDoubleOrNull() ?: 0.0
                                if (t + p > 0.0) maxMarksText = TermExaminationEngine.formatMarkNumber(t + p)
                            },
                            label = { Text("प्रायोगिक/प्रोजेक्ट (Prac)") },
                            placeholder = { Text("30 / 25 / 20") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = roomNo,
                    onValueChange = { roomNo = it },
                    label = { Text("कक्ष संख्या (Room No. — Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("6. पर्यवेक्षक / Invigilator (Optional — 0-Clash Checked)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (selectedInvigilatorName.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("चयनित: $selectedInvigilatorName", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            TextButton(onClick = {
                                selectedInvigilatorName = ""
                                selectedInvigilatorUid = ""
                            }) { Text("हटाएँ") }
                        }
                    }
                }
                OutlinedTextField(
                    value = invigilatorQuery,
                    onValueChange = { invigilatorQuery = it },
                    placeholder = { Text("शिक्षक का नाम खोजें...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    matchingTeachers.forEach { t ->
                        val tUid = t.authUid.ifBlank { t.canonicalKey }
                        FilterChip(
                            selected = selectedInvigilatorUid == tUid,
                            onClick = {
                                selectedInvigilatorUid = tUid
                                selectedInvigilatorName = t.fullName
                            },
                            label = { Text(t.fullName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                        val parsedTheory = theoryMaxText.toDoubleOrNull() ?: 0.0
                        val parsedPrac = practicalMaxText.toDoubleOrNull() ?: 0.0
                        onSave(
                            (initialSchedule ?: TermExamSchedule()).copy(
                                academicSession = academicSession.ifBlank { "2026-27" },
                                termType = term.name,
                                wing = wing.name,
                                className = className.trim(),
                                section = section.trim().uppercase(Locale.ROOT),
                                subjectName = subjectName.trim(),
                                subjectCode = subjectCode.trim(),
                                streamCode = streamCode.trim(),
                                examDateIso = examDateIso.trim(),
                                shift = shift.name,
                                reportingTime = reportingTime.trim().ifBlank { if (shift == ExamShift.MORNING) "08:30 AM" else "12:30 PM" },
                                startTime = startTime.trim(),
                                endTime = endTime.trim(),
                                maxMarks = maxM,
                                theoryMaxMarks = if (parsedTheory > 0.0) parsedTheory else (maxM - parsedPrac).coerceAtLeast(0.0),
                                practicalMaxMarks = parsedPrac.coerceIn(0.0, maxM),
                                hasPractical = parsedPrac > 0.0,
                                passingMarks = passM,
                                roomNo = roomNo.trim(),
                                invigilatorName = selectedInvigilatorName.trim(),
                                invigilatorUid = selectedInvigilatorUid.trim()
                            )
                        )
                },
                enabled = isValid && !isBusy,
                modifier = Modifier.testTag("term_exam_save_schedule_btn")
            ) {
                Text("समय-सारिणी सेव करें", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("रद्द करें") }
        }
    )
}
