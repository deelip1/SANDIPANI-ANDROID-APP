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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.model.CcleActivityCategory
import com.example.data.model.CcleUmangSessionRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.Student
import com.example.data.model.StudentCoScholasticRecord
import com.example.data.model.UmangModuleTopic
import com.example.util.DynamicRbacEngine
import com.example.util.MpbseMarksheetPdfGenerator
import com.example.util.ReportOutputAction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CcleUmangActivitiesPanel(
    students: List<Student>,
    policy: MpbseExamPolicyConfig,
    sessions: List<CcleUmangSessionRecord>,
    coScholasticRecords: List<StudentCoScholasticRecord>,
    permissions: EffectivePermissions,
    currentActorName: String,
    onSaveSession: (CcleUmangSessionRecord) -> Unit,
    onDeleteSession: (CcleUmangSessionRecord) -> Unit,
    onSaveCoScholastic: (StudentCoScholasticRecord) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val canManage = permissions.canManageCcleUmang || permissions.isSuperAdminOwner
    var subMode by remember { mutableStateOf("CCLE") } // CCLE | UMANG | STUDENTS
    var showAddSessionDialog by remember { mutableStateOf<String?>(null) } // "CCLE" | "UMANG"
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var selectedClass by remember { mutableStateOf("10") }
    var selectedSection by remember { mutableStateOf("A") }

    val coByStudent = remember(coScholasticRecords) { coScholasticRecords.associateBy { it.studentId } }
    val housePointsMap = remember(policy, sessions, coScholasticRecords) {
        val map = linkedMapOf<String, Int>()
        policy.effectiveHouses.forEach { map[it] = 0 }
        sessions.filter { it.programType == "CCLE" && it.houseName.isNotBlank() }.forEach { s ->
            map[s.houseName] = (map[s.houseName] ?: 0) + s.housePointsAwarded
        }
        coScholasticRecords.filter { it.houseName.isNotBlank() }.forEach { rec ->
            map[rec.houseName] = (map[rec.houseName] ?: 0) + rec.housePoints
        }
        map.entries.sortedByDescending { it.value }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Sub-mode switcher
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = subMode == "CCLE",
                onClick = { subMode = "CCLE" },
                label = { Text("CCLE बालसभा व सदन") },
                modifier = Modifier.testTag("ccle_subtab_chip")
            )
            FilterChip(
                selected = subMode == "UMANG",
                onClick = { subMode = "UMANG" },
                label = { Text("उमंग (UMANG 9–12)") },
                modifier = Modifier.testTag("umang_subtab_chip")
            )
            FilterChip(
                selected = subMode == "STUDENTS",
                onClick = { subMode = "STUDENTS" },
                label = { Text("विद्यार्थी ग्रेड व क्लब/PTM") },
                modifier = Modifier.testTag("coscholastic_students_subtab_chip")
            )
        }

        when (subMode) {
            "CCLE" -> {
                // House Leaderboard Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("सदन अंक तालिका (CCLE House Leaderboard)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        housePointsMap.forEachIndexed { idx, (house, pts) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("#${idx + 1}  $house", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("$pts अंक (pts)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                if (canManage) {
                    Button(
                        onClick = { showAddSessionDialog = "CCLE" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("add_ccle_session_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("नई शनिवार / मासिक CCLE बालसभा गतिविधि दर्ज करें")
                    }
                }

                val ccleSessions = sessions.filter { it.programType == "CCLE" }
                Text("दर्ज CCLE सत्र (${ccleSessions.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (ccleSessions.isEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "अभी कोई CCLE बालसभा सत्र दर्ज नहीं है। ऊपर दिए बटन से साहित्यिक, विज्ञान/नवाचार, कला, योग या स्वच्छता गतिविधि जोड़ें।",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    ccleSessions.forEach { s ->
                        SessionCard(session = s, canDelete = canManage, onDelete = { onDeleteSession(s) })
                    }
                }
            }

            "UMANG" -> {
                // UMANG Header + Sankul/DEO Export
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Column {
                                Text("उमंग किशोर स्वास्थ्य एवं जीवन कौशल (UMANG 9–12)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("साप्ताहिक / मासिक सत्र पंजिका एवं संकुल / DEO प्रतिवेदन", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    DynamicRbacEngine.authorizeReportOutput(permissions, ReportOutputAction.EXPORT_PDF)
                                        .onFailure { onFeedback(it.message ?: "PDF अनुमति प्रतिबंधित है।") }
                                        .onSuccess {
                                            MpbseMarksheetPdfGenerator.generateUmangCcleSankulReportPdf(
                                                context = context,
                                                sessions = sessions,
                                                policy = policy
                                            ).onSuccess { file ->
                                                MpbseMarksheetPdfGenerator.shareGeneratedFile(context, file, "application/pdf", "उमंग / CCLE संकुल PDF रिपोर्ट")
                                                onFeedback("उमंग व CCLE संकुल/DEO PDF रिपोर्ट तैयार है।")
                                            }.onFailure { onFeedback(it.localizedMessage ?: "PDF त्रुटि") }
                                        }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("export_umang_pdf_button")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("संकुल PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    DynamicRbacEngine.authorizeReportOutput(permissions, ReportOutputAction.EXPORT_EXCEL)
                                        .onFailure { onFeedback(it.message ?: "Excel/CSV अनुमति प्रतिबंधित है।") }
                                        .onSuccess {
                                            MpbseMarksheetPdfGenerator.exportUmangCcleReportCsv(
                                                context = context,
                                                sessions = sessions,
                                                policy = policy,
                                                programFilter = "UMANG"
                                            ).onSuccess { file ->
                                                MpbseMarksheetPdfGenerator.shareGeneratedFile(context, file, "text/csv", "उमंग संकुल/DEO CSV रिपोर्ट")
                                                onFeedback("उमंग संकुल/DEO CSV तैयार है।")
                                            }.onFailure { onFeedback(it.localizedMessage ?: "CSV त्रुटि") }
                                        }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("export_umang_csv_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("DEO CSV")
                            }
                        }
                    }
                }

                if (canManage) {
                    Button(
                        onClick = { showAddSessionDialog = "UMANG" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("add_umang_session_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("नया उमंग (UMANG) सत्र पंजिका में दर्ज करें")
                    }
                }

                val umangSessions = sessions.filter { it.programType == "UMANG" }
                Text("उमंग सत्र पंजिका (${umangSessions.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (umangSessions.isEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "अभी कोई उमंग सत्र दर्ज नहीं है। कक्षा 9–12 के लिए किशोर स्वास्थ्य, तनाव प्रबंधन, डिजिटल सुरक्षा आदि मॉड्यूल सत्र दर्ज करें।",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    umangSessions.forEach { s ->
                        SessionCard(session = s, canDelete = canManage, onDelete = { onDeleteSession(s) })
                    }
                }
            }

            else -> {
                // Per-Student Co-Scholastic, CCLE/UMANG Grade, Career Guidance (पंख), Self-Defence, NCC/NSS/Scout, Eco Club, PTM
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("9", "10", "11", "12", "6", "7", "8").forEach { cls ->
                        FilterChip(selected = selectedClass == cls, onClick = { selectedClass = cls }, label = { Text("कक्षा $cls") })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("A", "B", "C", "D").forEach { sec ->
                        FilterChip(selected = selectedSection == sec, onClick = { selectedSection = sec }, label = { Text("वर्ग $sec") })
                    }
                }
                val filteredStudents = remember(students, selectedClass, selectedSection) {
                    students.filter {
                        it.className.trim().equals(selectedClass, ignoreCase = true) &&
                            it.section.trim().equals(selectedSection, ignoreCase = true)
                    }.sortedWith(compareBy<Student> { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }.thenBy { it.name })
                }
                if (filteredStudents.isEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text("कक्षा $selectedClass-$selectedSection में कोई विद्यार्थी नहीं है।", modifier = Modifier.padding(16.dp))
                    }
                } else {
                    filteredStudents.forEach { stu ->
                        val rec = coByStudent[stu.id]
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("${stu.rollNo.ifBlank { "-" }}. ${stu.name}", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "CCLE: ${rec?.ccleGrade ?: "A"}  •  UMANG: ${rec?.umangGrade ?: "A"}  •  योग/खेल: ${rec?.sportsYogaGrade ?: "A"}  •  अनुशासन: ${rec?.disciplineCleanlinessGrade ?: "A"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "सदन: ${rec?.houseName?.ifBlank { "-" } ?: "-"} • क्लब: ${rec?.nccNssScoutClub?.ifBlank { "Eco Club" } ?: "Eco Club"} • PTM: ${rec?.ptmAttendanceCount ?: 0}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (canManage) {
                                    IconButton(
                                        onClick = { editingStudent = stu },
                                        modifier = Modifier.testTag("edit_coscholastic_${stu.id}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit co-scholastic grades")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    showAddSessionDialog?.let { programType ->
        AddCcleUmangSessionDialog(
            programType = programType,
            policy = policy,
            defaultTeacher = currentActorName,
            onDismiss = { showAddSessionDialog = null },
            onSave = { rec ->
                onSaveSession(rec)
                showAddSessionDialog = null
            }
        )
    }

    editingStudent?.let { stu ->
        EditStudentCoScholasticDialog(
            student = stu,
            existing = coByStudent[stu.id],
            policy = policy,
            onDismiss = { editingStudent = null },
            onSave = { rec ->
                onSaveCoScholastic(rec)
                editingStudent = null
            }
        )
    }
}

@Composable
private fun SessionCard(
    session: CcleUmangSessionRecord,
    canDelete: Boolean,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(session.activityTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "${session.sessionDateIso}  •  कक्षा ${session.className}-${session.section}  •  प्रतिभागी: ${session.participantCount}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(session.categoryOrTopic, style = MaterialTheme.typography.labelMedium)
                if (session.houseName.isNotBlank()) {
                    Text(
                        "सदन: ${session.houseName} (+${session.housePointsAwarded} अंक)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (session.nodalTeacherName.isNotBlank()) {
                    Text(
                        "नोडल शिक्षक / Health Ambassador: ${session.nodalTeacherName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (session.remarks.isNotBlank()) {
                    Text(session.remarks, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete session", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCcleUmangSessionDialog(
    programType: String,
    policy: MpbseExamPolicyConfig,
    defaultTeacher: String,
    onDismiss: () -> Unit,
    onSave: (CcleUmangSessionRecord) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var dateIso by remember { mutableStateOf(today) }
    var className by remember { mutableStateOf("10") }
    var section by remember { mutableStateOf("A") }
    var category by remember {
        mutableStateOf(
            if (programType == "UMANG") UmangModuleTopic.GROWING_UP_HEALTH.bilingualLabel
            else CcleActivityCategory.LITERARY_CULTURAL.bilingualLabel
        )
    }
    var title by remember { mutableStateOf("") }
    var house by remember { mutableStateOf(policy.effectiveHouses.first()) }
    var points by remember { mutableStateOf("10") }
    var teacher by remember { mutableStateOf(defaultTeacher) }
    var participants by remember { mutableStateOf("35") }
    var remarks by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (programType == "UMANG") "नया उमंग (UMANG) सत्र" else "नई CCLE बालसभा गतिविधि")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("दिनांक (YYYY-MM-DD)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = className, onValueChange = { className = it }, label = { Text("कक्षा") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = section, onValueChange = { section = it }, label = { Text("वर्ग") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Text(if (programType == "UMANG") "उमंग मॉड्यूल विषय चुनें:" else "CCLE गतिविधि श्रेणी चुनें:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (programType == "UMANG") {
                        UmangModuleTopic.entries.forEach { t ->
                            FilterChip(
                                selected = category == t.bilingualLabel,
                                onClick = { category = t.bilingualLabel },
                                label = { Text(t.hindiLabel) }
                            )
                        }
                    } else {
                        CcleActivityCategory.entries.forEach { c ->
                            FilterChip(
                                selected = category == c.bilingualLabel,
                                onClick = { category = c.bilingualLabel },
                                label = { Text(c.hindiLabel) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("गतिविधि शीर्षक (Activity Title)") },
                    singleLine = true
                )
                if (programType == "CCLE") {
                    Text("सदन (House):", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        policy.effectiveHouses.forEach { h ->
                            FilterChip(selected = house == h, onClick = { house = h }, label = { Text(h.substringBefore("(").trim()) })
                        }
                    }
                    OutlinedTextField(
                        value = points,
                        onValueChange = { points = it.filter(Char::isDigit).take(3) },
                        label = { Text("सदन अंक (House Points)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text(if (programType == "UMANG") "नोडल शिक्षक / Health Ambassador" else "प्रभारी शिक्षक") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = participants,
                    onValueChange = { participants = it.filter(Char::isDigit).take(4) },
                    label = { Text("प्रतिभागी विद्यार्थियों की संख्या") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("टिप्पणी / सारांश (Remarks)") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CcleUmangSessionRecord(
                            academicSession = policy.academicSession,
                            programType = programType,
                            sessionDateIso = dateIso.ifBlank { today },
                            className = className.ifBlank { "10" },
                            section = section.ifBlank { "ALL" },
                            categoryOrTopic = category,
                            activityTitle = title.ifBlank { category },
                            houseName = if (programType == "CCLE") house else "",
                            housePointsAwarded = if (programType == "CCLE") (points.toIntOrNull() ?: 0) else 0,
                            nodalTeacherName = teacher,
                            participantCount = participants.toIntOrNull() ?: 0,
                            remarks = remarks
                        )
                    )
                }
            ) { Text("सहेजें") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("रद्द करें") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditStudentCoScholasticDialog(
    student: Student,
    existing: StudentCoScholasticRecord?,
    policy: MpbseExamPolicyConfig,
    onDismiss: () -> Unit,
    onSave: (StudentCoScholasticRecord) -> Unit
) {
    var house by remember { mutableStateOf(existing?.houseName?.ifBlank { policy.effectiveHouses.first() } ?: policy.effectiveHouses.first()) }
    var housePts by remember { mutableStateOf((existing?.housePoints ?: 0).toString()) }
    var ccleGrade by remember { mutableStateOf(existing?.ccleGrade ?: "A") }
    var umangGrade by remember { mutableStateOf(existing?.umangGrade ?: "A") }
    var sportsGrade by remember { mutableStateOf(existing?.sportsYogaGrade ?: "A") }
    var disciplineGrade by remember { mutableStateOf(existing?.disciplineCleanlinessGrade ?: "A") }
    var career by remember { mutableStateOf(existing?.careerGuidanceStatus ?: "Participated (पंख पोर्टल)") }
    var selfDefence by remember { mutableStateOf(existing?.selfDefenceGirlsStatus ?: "N/A") }
    var club by remember { mutableStateOf(existing?.nccNssScoutClub ?: "Eco Club") }
    var ecoClub by remember { mutableStateOf(existing?.ecoYouthClubStatus ?: "Active Member") }
    var ptmCount by remember { mutableStateOf((existing?.ptmAttendanceCount ?: 2).toString()) }
    var ptmRemarks by remember { mutableStateOf(existing?.ptmRemarks.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${student.name} • CCLE / उमंग व सह-शैक्षिक") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GradeSelectorRow("CCLE ग्रेड (बालसभा):", listOf("A", "B", "C", "D"), ccleGrade) { ccleGrade = it }
                GradeSelectorRow("उमंग जीवन कौशल ग्रेड:", listOf("A", "B", "C"), umangGrade) { umangGrade = it }
                GradeSelectorRow("खेलकूद व योग ग्रेड:", listOf("A", "B", "C", "D"), sportsGrade) { sportsGrade = it }
                GradeSelectorRow("अनुशासन व स्वच्छता:", listOf("A", "B", "C", "D"), disciplineGrade) { disciplineGrade = it }

                Text("सदन (House):", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    policy.effectiveHouses.forEach { h ->
                        FilterChip(selected = house == h, onClick = { house = h }, label = { Text(h.substringBefore("(").trim()) })
                    }
                }
                OutlinedTextField(
                    value = housePts,
                    onValueChange = { housePts = it.filter(Char::isDigit).take(4) },
                    label = { Text("व्यक्तिगत सदन अंक (House Points)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Text("NCC / NSS / स्काउट व गाइड / Red Cross:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("None", "NCC", "NSS", "Scout & Guide", "Junior Red Cross", "Eco Club").forEach { c ->
                        FilterChip(selected = club == c, onClick = { club = c }, label = { Text(c) })
                    }
                }
                OutlinedTextField(value = career, onValueChange = { career = it }, label = { Text("करियर मार्गदर्शन (पंख पोर्टल)") }, singleLine = true)
                OutlinedTextField(value = selfDefence, onValueChange = { selfDefence = it }, label = { Text("रानी लक्ष्मीबाई आत्मरक्षा प्रशिक्षण (बालिका)") }, singleLine = true)
                OutlinedTextField(value = ecoClub, onValueChange = { ecoClub = it }, label = { Text("इको क्लब एवं यूथ क्लब") }, singleLine = true)
                OutlinedTextField(
                    value = ptmCount,
                    onValueChange = { ptmCount = it.filter(Char::isDigit).take(2) },
                    label = { Text("PTM उपस्थिति संख्या") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = ptmRemarks, onValueChange = { ptmRemarks = it }, label = { Text("PTM / अभिभावक टिप्पणी") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        StudentCoScholasticRecord(
                            id = existing?.id.orEmpty(),
                            academicSession = policy.academicSession,
                            studentId = student.id,
                            studentName = student.name,
                            className = student.className,
                            section = student.section,
                            houseName = house,
                            housePoints = housePts.toIntOrNull() ?: 0,
                            ccleGrade = ccleGrade,
                            umangGrade = umangGrade,
                            sportsYogaGrade = sportsGrade,
                            disciplineCleanlinessGrade = disciplineGrade,
                            careerGuidanceStatus = career,
                            selfDefenceGirlsStatus = selfDefence,
                            nccNssScoutClub = club,
                            ecoYouthClubStatus = ecoClub,
                            ptmAttendanceCount = ptmCount.toIntOrNull() ?: 0,
                            ptmRemarks = ptmRemarks
                        )
                    )
                }
            ) { Text("सहेजें") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("रद्द करें") } }
    )
}

@Composable
private fun GradeSelectorRow(
    label: String,
    grades: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            grades.forEach { g ->
                FilterChip(selected = selected == g, onClick = { onSelect(g) }, label = { Text(g) })
            }
        }
    }
}
