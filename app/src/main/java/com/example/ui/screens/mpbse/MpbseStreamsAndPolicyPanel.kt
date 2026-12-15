package com.example.ui.screens.mpbse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AnnualWeightageMode
import com.example.data.model.Class10MathLevel
import com.example.data.model.EffectivePermissions
import com.example.data.model.ExamShift
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.MpbseSubjectCatalog
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamSchedule
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MpbseStreamsAndPolicyPanel(
    students: List<Student>,
    policy: MpbseExamPolicyConfig,
    streamAssignments: List<StudentStreamAssignment>,
    permissions: EffectivePermissions,
    isBusy: Boolean,
    onSavePolicy: (MpbseExamPolicyConfig) -> Unit,
    onSaveStudentStream: (StudentStreamAssignment) -> Unit,
    onBulkAssignStream: (
        targetStudents: List<Student>,
        stream: MpbseStreamGroup,
        mainSubjects: List<String>,
        additionalSubject: String,
        medium: String,
        mathLevel: String
    ) -> Unit,
    onQuickGenerateSchedules: (List<TermExamSchedule>) -> Unit
) {
    val canManage = permissions.canManageStreamsSubjects || permissions.isSuperAdminOwner
    var selectedClass by remember { mutableStateOf("10") }
    var selectedSection by remember { mutableStateOf("A") }
    val availableStreams = remember(selectedClass) { MpbseStreamGroup.forClass(selectedClass) }
    var selectedStream by remember(selectedClass) {
        mutableStateOf(availableStreams.firstOrNull() ?: MpbseStreamGroup.HIGH_SCHOOL_GENERAL)
    }
    var selectedAdditional by remember(selectedClass, selectedStream) { mutableStateOf("") }
    var selectedMathLevel by remember(selectedClass) { mutableStateOf(Class10MathLevel.STANDARD) }
    var selectedMedium by remember(policy.defaultMedium) { mutableStateOf(policy.defaultMedium) }
    var quickScheduleTerm by remember { mutableStateOf(ExamTermType.ANNUAL) }
    var showPolicyEditor by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }

    val classStudents = remember(students, selectedClass, selectedSection) {
        students.filter {
            it.className.trim().equals(selectedClass, ignoreCase = true) &&
                it.section.trim().equals(selectedSection, ignoreCase = true)
        }.sortedWith(compareBy<Student> { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }.thenBy { it.name })
    }
    val assignmentByStudent = remember(streamAssignments) {
        streamAssignments.associateBy { it.studentId }
    }
    val defaultBlueprints = remember(selectedClass, selectedStream) {
        MpbseSubjectCatalog.defaultSubjectsForStream(selectedClass, selectedStream)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. MPBSE Policy Summary & Controls Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                "MPBSE कक्षा 9–12 परीक्षा नीति एवं संकाय",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "UDISE: ${policy.udiseCode} • Board: ${policy.boardCode} • सत्र ${policy.academicSession}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (canManage) {
                        OutlinedButton(
                            onClick = { showPolicyEditor = true },
                            modifier = Modifier.testTag("mpbse_edit_policy_button")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = "Edit MPBSE Policy")
                            Spacer(Modifier.width(4.dp))
                            Text("नीति संपादन")
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(
                        onClick = { if (canManage) showPolicyEditor = true },
                        label = { Text(if (policy.bestOfFiveEnabled) "Best of 5 (9–10): चालू" else "Best of 5: बंद") }
                    )
                    AssistChip(
                        onClick = { if (canManage) showPolicyEditor = true },
                        label = {
                            Text(
                                if (policy.graceMarksEnabled) "कृपांक (Grace): अधिकतम ${policy.maxGraceMarks} (*)"
                                else "कृपांक: बंद"
                            )
                        }
                    )
                    AssistChip(
                        onClick = { if (canManage) showPolicyEditor = true },
                        label = {
                            Text(
                                if (policy.weightageModeEnum == AnnualWeightageMode.DPI_WEIGHTED)
                                    "वार्षिक सूत्र: DPI (${policy.quarterlyWeightPct}/${policy.halfYearlyWeightPct}/${policy.annualWeightPct}%)"
                                else "वार्षिक सूत्र: 100% वार्षिक"
                            )
                        }
                    )
                }
            }
        }

        // 2. Class & Section Selector (9, 10, 11, 12)
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("कक्षा व संकाय चयन (Class 9–12 Stream Setup)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("9", "10", "11", "12").forEach { cls ->
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = { selectedClass = cls },
                            label = { Text("कक्षा $cls") },
                            modifier = Modifier.testTag("mpbse_class_chip_$cls")
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("A", "B", "C", "D").forEach { sec ->
                        FilterChip(
                            selected = selectedSection == sec,
                            onClick = { selectedSection = sec },
                            label = { Text("वर्ग $sec") },
                            modifier = Modifier.testTag("mpbse_section_chip_$sec")
                        )
                    }
                }

                Text("संकाय / विषय समूह (MPBSE Stream Group):", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableStreams.forEach { st ->
                        FilterChip(
                            selected = selectedStream == st,
                            onClick = { selectedStream = st },
                            label = { Text(st.hindiLabel) },
                            modifier = Modifier.testTag("mpbse_stream_chip_${st.code}")
                        )
                    }
                }

                // Blueprint display showing exact Theory + Practical/Project splits
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "निर्धारित MPBSE विषय व अंक विभाजन (${selectedStream.englishLabel})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        defaultBlueprints.forEach { bp ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${bp.subjectCode} • ${bp.bilingualName}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    bp.splitBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                // Class 10th Basic vs Standard Mathematics Tagging (DPI MP Pre-Board / Board norm)
                if (selectedClass == "10") {
                    Text(
                        "कक्षा 10वीं गणित स्तर (Mathematics Tier — DPI MP Pre-Board / Board):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Class10MathLevel.entries.forEach { tier ->
                            FilterChip(
                                selected = selectedMathLevel == tier,
                                onClick = { selectedMathLevel = tier },
                                label = { Text(tier.bilingualLabel) },
                                modifier = Modifier.testTag("mpbse_class10_math_${tier.code.lowercase(Locale.ROOT)}")
                            )
                        }
                    }
                }

                // Optional / Additional NSQF Vocational / AI Subject
                Text("वैकल्पिक / अतिरिक्त NSQF व्यावसायिक / AI विषय (Optional 6th/Vocational/AI):", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedAdditional.isBlank(),
                        onClick = { selectedAdditional = "" },
                        label = { Text("कोई नहीं (None)") }
                    )
                    MpbseSubjectCatalog.NSQF_VOCATIONAL.forEach { voc ->
                        FilterChip(
                            selected = selectedAdditional == voc.bilingualName,
                            onClick = { selectedAdditional = voc.bilingualName },
                            label = { Text(voc.nameEn) }
                        )
                    }
                }

                if (canManage) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val mainNames = defaultBlueprints.map { it.bilingualName }
                                onBulkAssignStream(
                                    classStudents,
                                    selectedStream,
                                    mainNames,
                                    selectedAdditional,
                                    selectedMedium,
                                    selectedMathLevel.code
                                )
                            },
                            enabled = !isBusy && classStudents.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("mpbse_bulk_assign_stream_button")
                        ) {
                            Icon(Icons.Default.GroupAdd, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("पूरी कक्षा को आवंटित करें (${classStudents.size})")
                        }
                    }

                    // One-tap Generate Split-Marks Schedules for Class 9–12 Stream
                    Text("त्वरित परीक्षा समय-सारिणी निर्माण (Auto-Create Split-Mark Schedules):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            ExamTermType.QUARTERLY,
                            ExamTermType.HALF_YEARLY,
                            ExamTermType.PRE_BOARD,
                            ExamTermType.ANNUAL,
                            ExamTermType.SUPPLEMENTARY
                        ).forEach { term ->
                            FilterChip(
                                selected = quickScheduleTerm == term,
                                onClick = { quickScheduleTerm = term },
                                label = { Text(term.hindiLabel) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            val allToCreate = defaultBlueprints.toMutableList()
                            if (selectedAdditional.isNotBlank()) {
                                MpbseSubjectCatalog.findBlueprint(selectedAdditional, selectedClass)?.let { allToCreate.add(it) }
                            }
                            val wing = if (selectedClass in setOf("11", "12")) SchoolWing.HIGHER_SECONDARY else SchoolWing.HIGH_SCHOOL
                            val schedulesToSave = allToCreate.mapIndexed { idx, bp ->
                                TermExamSchedule(
                                    academicSession = policy.academicSession,
                                    termType = quickScheduleTerm.name,
                                    wing = wing.name,
                                    className = selectedClass,
                                    section = selectedSection,
                                    subjectName = bp.bilingualName,
                                    subjectCode = bp.subjectCode,
                                    streamCode = selectedStream.code,
                                    examDateIso = today,
                                    shift = ExamShift.MORNING.name,
                                    startTime = "09:00 AM",
                                    endTime = "12:00 PM",
                                    maxMarks = bp.totalMax,
                                    theoryMaxMarks = bp.theoryMax,
                                    practicalMaxMarks = bp.practicalMax,
                                    hasPractical = bp.practicalMax > 0.0,
                                    isNsqfVocational = bp.isNsqfVocational,
                                    isAdditionalSubject = bp.bilingualName == selectedAdditional,
                                    passingMarks = bp.passingMarks,
                                    roomNo = "Hall-${selectedClass}${selectedSection}-${idx + 1}"
                                )
                            }
                            onQuickGenerateSchedules(schedulesToSave)
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("mpbse_generate_schedules_button")
                    ) {
                        Icon(Icons.Default.AddTask, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("${quickScheduleTerm.hindiLabel} के लिए MPBSE विषय शेड्यूल जोड़ें")
                    }
                } else {
                    Text(
                        "संकाय व विषय नीति परिवर्तन के लिए Super Admin से `exam.manage_streams_subjects` अनुमति आवश्यक है।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. Individual Student Stream Assignment Directory
        Text(
            "विद्यार्थीवार संकाय एवं विषय आवंटन (कक्षा $selectedClass-$selectedSection • ${classStudents.size} विद्यार्थी)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        if (classStudents.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "कक्षा $selectedClass-$selectedSection में कोई विद्यार्थी पंजीकृत नहीं है।",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            classStudents.forEach { stu ->
                val assigned = assignmentByStudent[stu.id]
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${stu.rollNo.ifBlank { "-" }}. ${stu.name}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            val mathBadge = if (stu.className.trim() == "10") {
                                " • ${assigned?.mathLevelEnum?.hindiLabel ?: Class10MathLevel.STANDARD.hindiLabel}"
                            } else ""
                            Text(
                                (assigned?.streamEnum?.bilingualLabel ?: "डिफ़ॉल्ट: ${MpbseStreamGroup.safeValueOf(null, stu.className).hindiLabel}") + mathBadge,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (assigned != null && assigned.mainSubjects.isNotEmpty()) {
                                Text(
                                    "विषय (${assigned.mainSubjects.size}): ${assigned.mainSubjects.joinToString(", ").take(90)}" +
                                        if (assigned.additionalSubject.isNotBlank()) " + [NSQF/अतिरिक्त: ${assigned.additionalSubject}]" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (canManage) {
                            IconButton(
                                onClick = { editingStudent = stu },
                                modifier = Modifier.testTag("mpbse_edit_student_stream_${stu.id}")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit student stream")
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showPolicyEditor) {
        MpbsePolicyEditorDialog(
            initial = policy,
            onDismiss = { showPolicyEditor = false },
            onSave = { updated ->
                onSavePolicy(updated)
                showPolicyEditor = false
            }
        )
    }

    editingStudent?.let { stu ->
        StudentStreamAssignmentDialog(
            student = stu,
            existing = assignmentByStudent[stu.id],
            policy = policy,
            onDismiss = { editingStudent = null },
            onSave = { updated ->
                onSaveStudentStream(updated)
                editingStudent = null
            }
        )
    }
}

@Composable
private fun MpbsePolicyEditorDialog(
    initial: MpbseExamPolicyConfig,
    onDismiss: () -> Unit,
    onSave: (MpbseExamPolicyConfig) -> Unit
) {
    var udise by remember { mutableStateOf(initial.udiseCode) }
    var schoolCode by remember { mutableStateOf(initial.schoolCode) }
    var boardCode by remember { mutableStateOf(initial.boardCode) }
    var sankul by remember { mutableStateOf(initial.sankulName) }
    var medium by remember { mutableStateOf(initial.defaultMedium) }
    var bestOfFive by remember { mutableStateOf(initial.bestOfFiveEnabled) }
    var graceEnabled by remember { mutableStateOf(initial.graceMarksEnabled) }
    var maxGrace by remember { mutableStateOf(initial.maxGraceMarks.toString()) }
    var weightMode by remember { mutableStateOf(initial.weightageModeEnum) }
    var qPct by remember { mutableStateOf(initial.quarterlyWeightPct.toString()) }
    var hyPct by remember { mutableStateOf(initial.halfYearlyWeightPct.toString()) }
    var anPct by remember { mutableStateOf(initial.annualWeightPct.toString()) }
    var housesText by remember { mutableStateOf(initial.effectiveHouses.joinToString("\n")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("MPBSE कक्षा 9–12 नीति एवं बोर्ड कोड") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = udise, onValueChange = { udise = it }, label = { Text("UDISE Code") }, singleLine = true)
                OutlinedTextField(value = schoolCode, onValueChange = { schoolCode = it }, label = { Text("School Code") }, singleLine = true)
                OutlinedTextField(value = boardCode, onValueChange = { boardCode = it }, label = { Text("MPBSE Board Code") }, singleLine = true)
                OutlinedTextField(value = sankul, onValueChange = { sankul = it }, label = { Text("संकुल केन्द्र (Sankul Name)") })
                OutlinedTextField(value = medium, onValueChange = { medium = it }, label = { Text("डिफ़ॉल्ट माध्यम (Medium)") }, singleLine = true)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("कक्षा 9–10 'Best of 5' नियम", modifier = Modifier.weight(1f))
                    Switch(checked = bestOfFive, onCheckedChange = { bestOfFive = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("MPBSE कृपांक (Grace Marks *)", modifier = Modifier.weight(1f))
                    Switch(checked = graceEnabled, onCheckedChange = { graceEnabled = it })
                }
                if (graceEnabled) {
                    OutlinedTextField(
                        value = maxGrace,
                        onValueChange = { maxGrace = it.filter(Char::isDigit).take(2) },
                        label = { Text("अधिकतम कृपांक (Default 5)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }

                Text("वार्षिक परिणाम सूत्र (Annual Formula):", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = weightMode == AnnualWeightageMode.DIRECT_ANNUAL,
                        onClick = { weightMode = AnnualWeightageMode.DIRECT_ANNUAL },
                        label = { Text("100% वार्षिक") }
                    )
                    FilterChip(
                        selected = weightMode == AnnualWeightageMode.DPI_WEIGHTED,
                        onClick = { weightMode = AnnualWeightageMode.DPI_WEIGHTED },
                        label = { Text("DPI भारित") }
                    )
                }
                if (weightMode == AnnualWeightageMode.DPI_WEIGHTED) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = qPct,
                            onValueChange = { qPct = it.filter(Char::isDigit).take(3) },
                            label = { Text("त्रैमासिक %") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = hyPct,
                            onValueChange = { hyPct = it.filter(Char::isDigit).take(3) },
                            label = { Text("अर्धवार्षिक %") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = anPct,
                            onValueChange = { anPct = it.filter(Char::isDigit).take(3) },
                            label = { Text("वार्षिक %") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                    }
                }
                OutlinedTextField(
                    value = housesText,
                    onValueChange = { housesText = it },
                    label = { Text("सदन सूची (प्रति पंक्ति एक सदन)") },
                    minLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedHouses = housesText.lines().map { it.trim() }.filter { it.isNotBlank() }
                    onSave(
                        initial.copy(
                            udiseCode = udise.trim(),
                            schoolCode = schoolCode.trim(),
                            boardCode = boardCode.trim(),
                            sankulName = sankul.trim(),
                            defaultMedium = medium.trim(),
                            bestOfFiveEnabled = bestOfFive,
                            graceMarksEnabled = graceEnabled,
                            maxGraceMarks = (maxGrace.toIntOrNull() ?: 5).coerceIn(0, 10),
                            annualWeightageMode = weightMode.name,
                            quarterlyWeightPct = (qPct.toIntOrNull() ?: 10).coerceIn(0, 100),
                            halfYearlyWeightPct = (hyPct.toIntOrNull() ?: 20).coerceIn(0, 100),
                            annualWeightPct = (anPct.toIntOrNull() ?: 70).coerceIn(0, 100),
                            houses = parsedHouses.ifEmpty { MpbseExamPolicyConfig.DEFAULT_HOUSES }
                        )
                    )
                },
                modifier = Modifier.testTag("mpbse_save_policy_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("सहेजें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentStreamAssignmentDialog(
    student: Student,
    existing: StudentStreamAssignment?,
    policy: MpbseExamPolicyConfig,
    onDismiss: () -> Unit,
    onSave: (StudentStreamAssignment) -> Unit
) {
    val allowedStreams = remember(student.className) { MpbseStreamGroup.forClass(student.className) }
    var stream by remember {
        mutableStateOf(existing?.streamEnum ?: allowedStreams.firstOrNull() ?: MpbseStreamGroup.HIGH_SCHOOL_GENERAL)
    }
    val selectedSubjects = remember(stream) {
        mutableStateListOf<String>().apply {
            val base = existing?.takeIf { it.streamEnum == stream }?.mainSubjects?.takeIf { it.isNotEmpty() }
                ?: MpbseSubjectCatalog.defaultSubjectsForStream(student.className, stream).map { it.bilingualName }
            addAll(base)
        }
    }
    var additionalSub by remember { mutableStateOf(existing?.additionalSubject.orEmpty()) }
    var mathLevel by remember { mutableStateOf(existing?.mathLevelEnum ?: Class10MathLevel.STANDARD) }
    var medium by remember { mutableStateOf(existing?.medium?.ifBlank { policy.defaultMedium } ?: policy.defaultMedium) }
    var house by remember { mutableStateOf(existing?.houseName?.ifBlank { policy.effectiveHouses.first() } ?: policy.effectiveHouses.first()) }
    val candidates = remember(student.className, stream) {
        MpbseSubjectCatalog.availableSubjectsForClassAndStream(student.className, stream)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${student.name} (कक्षा ${student.className}-${student.section})") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("संकाय चुनें:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allowedStreams.forEach { st ->
                        FilterChip(
                            selected = stream == st,
                            onClick = { stream = st },
                            label = { Text(st.hindiLabel) }
                        )
                    }
                }
                if (student.className.trim() == "10") {
                    Text("कक्षा 10वीं गणित स्तर (Basic / Standard):", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Class10MathLevel.entries.forEach { tier ->
                            FilterChip(
                                selected = mathLevel == tier,
                                onClick = { mathLevel = tier },
                                label = { Text(tier.hindiLabel) }
                            )
                        }
                    }
                }
                Text("मुख्य विषय चुनें (${selectedSubjects.size} चयनित):", style = MaterialTheme.typography.labelLarge)
                candidates.filter { !it.isNsqfVocational }.forEach { bp ->
                    val checked = bp.bilingualName in selectedSubjects
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                if (isChecked && bp.bilingualName !in selectedSubjects) selectedSubjects.add(bp.bilingualName)
                                else if (!isChecked) selectedSubjects.remove(bp.bilingualName)
                            }
                        )
                        Text("${bp.subjectCode} • ${bp.bilingualName} (${bp.splitBadge})", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("NSQF / AI व्यावसायिक विषय चुनें (त्वरित चयन):", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = additionalSub.isBlank(),
                        onClick = { additionalSub = "" },
                        label = { Text("कोई नहीं") }
                    )
                    MpbseSubjectCatalog.NSQF_VOCATIONAL.forEach { voc ->
                        FilterChip(
                            selected = additionalSub.equals(voc.bilingualName, ignoreCase = true) || additionalSub.equals(voc.subjectCode, ignoreCase = true),
                            onClick = { additionalSub = voc.bilingualName },
                            label = { Text(voc.nameEn.substringBefore(" (")) }
                        )
                    }
                }
                OutlinedTextField(
                    value = additionalSub,
                    onValueChange = { additionalSub = it },
                    label = { Text("अतिरिक्त / NSQF / AI विषय (Optional 6th)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = medium,
                    onValueChange = { medium = it },
                    label = { Text("माध्यम (Medium)") },
                    singleLine = true
                )
                Text("सदन (House):", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    policy.effectiveHouses.forEach { h ->
                        FilterChip(
                            selected = house == h,
                            onClick = { house = h },
                            label = { Text(h.substringBefore("(").trim()) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        StudentStreamAssignment(
                            id = existing?.id.orEmpty(),
                            academicSession = policy.academicSession,
                            studentId = student.id,
                            studentName = student.name,
                            className = student.className,
                            section = student.section,
                            streamCode = stream.code,
                            mainSubjects = selectedSubjects.toList(),
                            additionalSubject = additionalSub.trim(),
                            mathLevel = mathLevel.code,
                            medium = medium.trim(),
                            houseName = house
                        )
                    )
                }
            ) {
                Text("सहेजें")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("रद्द करें") } }
    )
}
