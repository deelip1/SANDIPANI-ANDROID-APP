package com.example.ui.screens.counseling

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CounselingCaseCategory
import com.example.data.model.CounselingCaseNote
import com.example.data.model.CounselingFollowUpStatus
import com.example.data.model.CounselingLanguageMode
import com.example.data.model.PtmAttendanceType
import com.example.data.model.PtmCounselingRecord
import com.example.data.model.PtmStreamConsentStatus
import com.example.data.model.Student
import com.example.data.model.StudentPsychometricResult
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.util.PsychometricAssessmentEngine
import com.example.ui.components.ZoomableContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val WhatsAppGreen = Color(0xFF16A34A)

/**
 * Interactive Bilingual Psychometric Report Card Viewer with 1-click A4 PDF Export
 * (1-Page Summary & Multi-Page Detailed) and prominent green WhatsApp Share button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PsychometricReportDetailDialog(
    result: StudentPsychometricResult,
    student: Student?,
    languageMode: CounselingLanguageMode,
    canPrintSharePdf: Boolean,
    onToggleLanguage: () -> Unit,
    onExportSummaryPdf: () -> Unit,
    onExportDetailedPdf: () -> Unit,
    onSharePdfWhatsApp: () -> Unit,
    onShareMessageWhatsApp: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val parentPhone = remember(student) {
        student?.mobileNumber?.ifBlank { student.alternateMobile }.orEmpty()
    }
    var editablePhone by remember(parentPhone) { mutableStateOf(parentPhone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = languageMode.pickInline("मनोवैज्ञानिक एवं करियर रिपोर्ट", "Psychometric & Career Report"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${result.studentName} • Class ${result.className}-${result.section} • ${result.attemptDateIso}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilterChip(
                    selected = true,
                    onClick = onToggleLanguage,
                    label = { Text(languageMode.chipLabel) }
                )
            }
        },
        text = {
            ZoomableContainer(
                testTagPrefix = "psychometric_detail_zoom",
                pillBottomPadding = 6.dp,
                pillEndPadding = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 44.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                // Holland Code & Recommended MP Board Stream Banner
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "🎯 Holland Code (RIASEC): ${result.top3RiasecCode}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${languageMode.pickInline("अनुशंसित MP बोर्ड संकाय", "Recommended MP Board Stream")}: ${result.recommendedStreams.joinToString(" / ")}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${languageMode.pickInline("प्रमुख विषय", "Subjects")}: ${result.recommendedSubjects.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }

                // RIASEC Bars
                Text(
                    languageMode.pickInline("करियर अभिरुचि स्कोर (RIASEC)", "Career Interest Scores (RIASEC)"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                listOf("R", "I", "A", "S", "E", "C").forEach { code ->
                    val score = result.riasecScores[code] ?: 50
                    ScoreProgressRow(
                        label = PsychometricAssessmentEngine.riasecCodeLabelHi(code),
                        score = score,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                HorizontalDivider()

                // Personality (OCEAN) + EQ + Peer Harmony
                Text(
                    languageMode.pickInline("व्यक्तित्व (OCEAN), EQ व सहपाठी समायोजन", "Personality (OCEAN), EQ & Peer Harmony"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricChip("EQ", "${result.eqScore}%", result.eqScore >= 60)
                    MetricChip("Self-Esteem", "${result.selfEsteemScore}%", result.selfEsteemScore >= 60)
                    MetricChip("Peer Harmony", "${result.peerHarmonyScore}%", result.peerHarmonyScore >= 60)
                    MetricChip("Motivation", "${result.academicMotivationScore}%", result.academicMotivationScore >= 60)
                    MetricChip("VARK", result.dominantVark, true)
                }

                // Multiple Intelligences & Co-curriculars
                Text(
                    text = "💡 ${languageMode.pickInline("शीर्ष बहु-बुद्धिमत्ता", "Top Multiple Intelligences")}: ${result.topIntelligences.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "🏅 ${languageMode.pickInline("सह-शैक्षणिक क्लब", "Co-Curricular Clubs")}: ${result.recommendedActivities.joinToString(" • ")}",
                    style = MaterialTheme.typography.bodySmall
                )

                // Early-Warning Flags
                if (result.earlyWarningFlags.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CrimsonAbsent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, CrimsonAbsent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    languageMode.pickInline("प्रारंभिक सहायता अलर्ट (Early-Warning Flags)", "Early-Warning Support Flags"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CrimsonAbsent
                                )
                            }
                            Text(
                                text = result.earlyWarningFlags.joinToString(" • ") {
                                    languageMode.pickInline(
                                        PsychometricAssessmentEngine.flagLabelHi(it),
                                        PsychometricAssessmentEngine.flagLabelEn(it)
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Study Plan & Roadmap
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            languageMode.pickInline("अध्ययन व करियर कार्य-योजना", "Study & Career Action Plan"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = languageMode.pick(result.studyActionPlanHi, result.studyActionPlanEn),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = languageMode.pick(result.careerRoadmapHi, result.careerRoadmapEn),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // Official Educational Disclaimer
                Text(
                    text = "ℹ️ ${PsychometricAssessmentEngine.OFFICIAL_DISCLAIMER_HI}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // PDF Export & WhatsApp Sharing Section
                if (canPrintSharePdf) {
                    HorizontalDivider()
                    OutlinedTextField(
                        value = editablePhone,
                        onValueChange = { editablePhone = it },
                        label = { Text("अभिभावक व्हाट्सएप नंबर (Parent WhatsApp)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("report_whatsapp_phone_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportSummaryPdf,
                            modifier = Modifier.weight(1f).testTag("export_1page_summary_pdf_btn")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("1-Page PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onExportDetailedPdf,
                            modifier = Modifier.weight(1f).testTag("export_detailed_pdf_btn")
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Detailed PDF", maxLines = 1)
                        }
                    }
                    Button(
                        onClick = { onShareMessageWhatsApp(editablePhone) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WhatsAppGreen,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("share_whatsapp_summary_btn")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("व्हाट्सएप पर भेजें (Share on WhatsApp)", fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = onSharePdfWhatsApp,
                        modifier = Modifier.fillMaxWidth().testTag("share_whatsapp_pdf_file_btn")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("A4 PDF फ़ाइल सीधे शेयर करें (Share PDF File)")
                    }
                }
            }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("बंद करें / Close")
            }
        }
    )
}

@Composable
private fun ScoreProgressRow(label: String, score: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("$score%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            color = color,
            modifier = Modifier.fillMaxWidth().height(6.dp)
        )
    }
}

@Composable
private fun MetricChip(label: String, value: String, positive: Boolean) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (positive) EmeraldPresent.copy(alpha = 0.14f) else CrimsonAbsent.copy(alpha = 0.14f)
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (positive) EmeraldPresent else CrimsonAbsent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Confidential Counseling Case Note Editor Dialog — strictly accessible only to
 * School Counselor/Mentor, Principal, Admin, and Super Admin.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConfidentialCaseNoteEditorDialog(
    students: List<Student>,
    preselectedStudent: Student?,
    existingNote: CounselingCaseNote?,
    counselorName: String,
    languageMode: CounselingLanguageMode,
    onSave: (CounselingCaseNote) -> Unit,
    onDismiss: () -> Unit
) {
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var selectedStudent by remember {
        mutableStateOf(
            preselectedStudent ?: students.firstOrNull { it.id == existingNote?.studentId } ?: students.firstOrNull()
        )
    }
    var studentSearch by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(existingNote?.categoryEnum ?: CounselingCaseCategory.INDIVIDUAL_COUNSELING) }
    var summaryNotes by remember { mutableStateOf(existingNote?.summaryNotes.orEmpty()) }
    var peerInvolved by remember { mutableStateOf(existingNote?.peerInvolvedNames.orEmpty()) }
    var triggerIdentified by remember { mutableStateOf(existingNote?.triggerIdentified.orEmpty()) }
    var interventionPlan by remember { mutableStateOf(existingNote?.interventionPlan.orEmpty()) }
    var remedialLinked by remember { mutableStateOf(existingNote?.remedialLinked ?: false) }
    var followUpDate by remember { mutableStateOf(existingNote?.followUpDateIso.orEmpty()) }
    var status by remember { mutableStateOf(existingNote?.followUpStatusEnum ?: CounselingFollowUpStatus.OPEN) }

    val matchingStudents = remember(students, studentSearch) {
        if (studentSearch.isBlank()) students.take(8)
        else students.filter {
            it.name.contains(studentSearch, ignoreCase = true) ||
                it.scholarNo.contains(studentSearch, ignoreCase = true) ||
                it.className.contains(studentSearch, ignoreCase = true)
        }.take(8)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(
                languageMode.pickInline("गोपनीय काउंसलिंग केस लॉग", "Confidential Counseling Case Log"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Text(
                        text = "🔒 केवल अधिकृत परामर्शदाता / प्राचार्य / सुपर एडमिन हेतु गोपनीय (Strictly Private)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                if (existingNote == null && preselectedStudent == null) {
                    OutlinedTextField(
                        value = studentSearch,
                        onValueChange = { studentSearch = it },
                        label = { Text("विद्यार्थी खोजें (Search Student)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        matchingStudents.forEach { st ->
                            FilterChip(
                                selected = selectedStudent?.id == st.id,
                                onClick = { selectedStudent = st },
                                label = { Text("${st.name} (${st.className}-${st.section})", maxLines = 1) }
                            )
                        }
                    }
                } else if (selectedStudent != null) {
                    Text(
                        "विद्यार्थी: ${selectedStudent?.name} (कक्षा ${selectedStudent?.className}-${selectedStudent?.section})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text("केस श्रेणी / Category", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CounselingCaseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.labelEn.take(22)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = summaryNotes,
                    onValueChange = { summaryNotes = it },
                    label = { Text("गोपनीय सत्र नोट्स / Confidential Session Notes *") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("case_note_summary_input")
                )

                if (category == CounselingCaseCategory.PEER_CONFLICT_MEDIATION) {
                    OutlinedTextField(
                        value = peerInvolved,
                        onValueChange = { peerInvolved = it },
                        label = { Text("संबंधित सहपाठी (Peers Involved)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = triggerIdentified,
                    onValueChange = { triggerIdentified = it },
                    label = { Text("पहचाना गया कारण / Trigger Identified") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = interventionPlan,
                    onValueChange = { interventionPlan = it },
                    label = { Text("हस्तक्षेप / सुधार योजना (Intervention Plan)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("दक्षता / उपचारात्मक (Remedial) से जोड़ें", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = remedialLinked, onCheckedChange = { remedialLinked = it })
                }

                OutlinedTextField(
                    value = followUpDate,
                    onValueChange = { followUpDate = it },
                    label = { Text("अगली फॉलो-अप तिथि (YYYY-MM-DD)") },
                    placeholder = { Text("2027-01-25") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CounselingFollowUpStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.labelEn) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val st = selectedStudent ?: return@Button
                    onSave(
                        CounselingCaseNote(
                            id = existingNote?.id.orEmpty(),
                            studentId = st.id,
                            studentName = st.name,
                            scholarNo = st.scholarNo.ifBlank { st.rollNo },
                            className = st.className,
                            section = st.section,
                            sessionDateIso = existingNote?.sessionDateIso?.ifBlank { todayIso } ?: todayIso,
                            category = category.name,
                            summaryNotes = summaryNotes.trim(),
                            peerInvolvedNames = peerInvolved.trim(),
                            triggerIdentified = triggerIdentified.trim(),
                            interventionPlan = interventionPlan.trim(),
                            remedialLinked = remedialLinked,
                            followUpDateIso = followUpDate.trim(),
                            followUpStatus = status.name,
                            counselorName = counselorName
                        )
                    )
                },
                enabled = selectedStudent != null && summaryNotes.trim().length >= 3,
                modifier = Modifier.testTag("save_private_case_note_btn")
            ) {
                Text("सुरक्षित सहेजें / Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें / Cancel") }
        }
    )
}

/**
 * Side-by-Side PTM Counseling Presentation & Parent Feedback Dialog.
 * Displays Academic Marks %, Attendance %, and Psychometric Summary on one clean screen for parents,
 * then records Parent Attendance, Feedback, Class 9-12 Stream Consent, Joint Action Plan & Follow-up.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PtmSideBySideCounselingDialog(
    student: Student,
    ptmDateIso: String,
    academicPercent: Double,
    attendancePercent: Double,
    latestResult: StudentPsychometricResult?,
    existingPtm: PtmCounselingRecord?,
    conductedByName: String,
    languageMode: CounselingLanguageMode,
    onSave: (PtmCounselingRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val gradeNum = student.className.filter { it.isDigit() }.toIntOrNull() ?: 10
    var attendedBy by remember { mutableStateOf(existingPtm?.attendedByEnum ?: PtmAttendanceType.FATHER) }
    var guardianName by remember {
        mutableStateOf(existingPtm?.guardianName?.ifBlank { student.fatherName.ifBlank { student.motherName } } ?: student.fatherName)
    }
    var parentFeedback by remember { mutableStateOf(existingPtm?.parentFeedback.orEmpty()) }
    var streamConsent by remember {
        mutableStateOf(
            existingPtm?.streamConsentEnum
                ?: if (gradeNum >= 9) PtmStreamConsentStatus.PENDING else PtmStreamConsentStatus.NOT_APPLICABLE
        )
    }
    var preferredStream by remember {
        mutableStateOf(existingPtm?.preferredStreamByParent?.ifBlank { latestResult?.recommendedStreams?.firstOrNull().orEmpty() } ?: latestResult?.recommendedStreams?.firstOrNull().orEmpty())
    }
    val selectedActions = remember {
        mutableStateListOf<String>().apply {
            if (existingPtm != null) addAll(existingPtm.jointActionPlanItems)
        }
    }
    var customAction by remember { mutableStateOf(existingPtm?.customActionPlan.orEmpty()) }
    var parentAcknowledged by remember { mutableStateOf(existingPtm?.parentAcknowledged ?: false) }
    var followUpDate by remember { mutableStateOf(existingPtm?.followUpDateIso.orEmpty()) }
    var followUpCompleted by remember { mutableStateOf(existingPtm?.followUpCompleted ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    languageMode.pickInline("PTM काउंसलिंग कार्ड एवं अभिभावक संवाद", "PTM Counseling Card & Parent Feedback"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${student.name} • Class ${student.className}-${student.section} • PTM: $ptmDateIso",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 510.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // SIDE-BY-SIDE PRESENTATION VIEW: Academic + Attendance (Left) | Psychometric Summary (Right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("शैक्षणिक व उपस्थिति", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("अंक (Marks): ${"%.1f".format(academicPercent)}%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("उपस्थिति (Att.): ${"%.1f".format(attendancePercent)}%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("Scholar: ${student.scholarNo.ifBlank { "—" }}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Card(
                        modifier = Modifier.weight(1.25f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("मनोवैज्ञानिक सारांश", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            if (latestResult != null) {
                                Text("संकाय: ${latestResult.recommendedStreams.firstOrNull().orEmpty()}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                Text("VARK: ${latestResult.dominantVark} | EQ: ${latestResult.eqScore}%", style = MaterialTheme.typography.labelSmall)
                                Text("Peer Harmony: ${latestResult.peerHarmonyScore}%", style = MaterialTheme.typography.labelSmall)
                            } else {
                                Text("परीक्षण अभी शेष है (Test Pending)", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Parent Attendance
                Text("उपस्थित अभिभावक (Parent Attended)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PtmAttendanceType.entries.forEach { att ->
                        FilterChip(
                            selected = attendedBy == att,
                            onClick = { attendedBy = att },
                            label = { Text(languageMode.pickInline(att.labelHi.substringBefore(" ("), att.labelEn)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = guardianName,
                    onValueChange = { guardianName = it },
                    label = { Text("अभिभावक का नाम (Parent/Guardian Name)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = parentFeedback,
                    onValueChange = { parentFeedback = it },
                    label = { Text("अभिभावक फीडबैक व अवलोकन (Parent Feedback — Hindi/English)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("ptm_parent_feedback_input")
                )

                if (gradeNum >= 9) {
                    Text("कक्षा 9–12 संकाय चयन सहमति (Stream Consent)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            PtmStreamConsentStatus.AGREED,
                            PtmStreamConsentStatus.NEEDS_DISCUSSION,
                            PtmStreamConsentStatus.PENDING
                        ).forEach { st ->
                            FilterChip(
                                selected = streamConsent == st,
                                onClick = { streamConsent = st },
                                label = { Text(st.labelEn) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = preferredStream,
                        onValueChange = { preferredStream = it },
                        label = { Text("अभिभावक / विद्यार्थी संकाय पसंद (Preferred Stream)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Joint Home-School Action Plan Checkboxes
                Text("संयुक्त गृह-विद्यालय कार्य-योजना (Joint Action Plan)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                PsychometricAssessmentEngine.JOINT_PTM_ACTION_PRESETS.forEach { (hi, en) ->
                    val label = languageMode.pickInline(hi, en)
                    val checked = hi in selectedActions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                if (isChecked && hi !in selectedActions) selectedActions.add(hi)
                                else if (!isChecked) selectedActions.remove(hi)
                            }
                        )
                        Text(label, style = MaterialTheme.typography.bodySmall)
                    }
                }

                OutlinedTextField(
                    value = customAction,
                    onValueChange = { customAction = it },
                    label = { Text("अतिरिक्त कार्य-योजना / Additional Action Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("अभिभावक हस्ताक्षर / स्वीकृति (Parent Acknowledged)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = parentAcknowledged,
                        onCheckedChange = { parentAcknowledged = it },
                        modifier = Modifier.testTag("ptm_parent_ack_switch")
                    )
                }

                OutlinedTextField(
                    value = followUpDate,
                    onValueChange = { followUpDate = it },
                    label = { Text("अगली फॉलो-अप तिथि (Next Follow-Up YYYY-MM-DD)") },
                    placeholder = { Text("2027-02-05") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (followUpDate.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("फॉलो-अप पूर्ण हुआ (Follow-Up Completed)", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = followUpCompleted, onCheckedChange = { followUpCompleted = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        PtmCounselingRecord(
                            id = existingPtm?.id.orEmpty(),
                            ptmDateIso = ptmDateIso,
                            wing = PsychometricAssessmentEngine.wingForClass(student.className),
                            className = student.className,
                            section = student.section,
                            studentId = student.id,
                            studentName = student.name,
                            scholarNo = student.scholarNo.ifBlank { student.rollNo },
                            parentMobile = student.mobileNumber.ifBlank { student.alternateMobile },
                            attendedBy = attendedBy.name,
                            guardianName = guardianName.trim(),
                            academicPercentSnapshot = academicPercent,
                            attendancePercentSnapshot = attendancePercent,
                            linkedPsychometricResultId = latestResult?.id.orEmpty(),
                            recommendedStreamSnapshot = latestResult?.recommendedStreams?.firstOrNull().orEmpty(),
                            dominantVarkSnapshot = latestResult?.dominantVark.orEmpty(),
                            peerAdjustmentSummary = latestResult?.let { "EQ ${it.eqScore}% | Peer ${it.peerHarmonyScore}%" }.orEmpty(),
                            parentFeedback = parentFeedback.trim(),
                            streamConsentStatus = streamConsent.name,
                            preferredStreamByParent = preferredStream.trim(),
                            jointActionPlanItems = selectedActions.toList(),
                            customActionPlan = customAction.trim(),
                            parentAcknowledged = parentAcknowledged,
                            followUpDateIso = followUpDate.trim(),
                            followUpCompleted = followUpCompleted,
                            conductedByName = conductedByName
                        )
                    )
                },
                modifier = Modifier.testTag("save_ptm_record_btn")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("PTM सहेजें / Save PTM")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें / Cancel") }
        }
    )
}
