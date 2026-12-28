package com.example.ui.screens.mpbse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.data.model.StudentCoScholasticRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamMarkRecord
import com.example.util.DynamicRbacEngine
import com.example.util.MpbseMarksheetPdfGenerator
import com.example.util.MpbseResultCalculationEngine
import com.example.util.ReportOutputAction
import com.example.ui.components.ZoomableContainer
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MpbseMarksheetStudioPanel(
    students: List<Student>,
    allMarks: List<TermExamMarkRecord>,
    attendanceRecords: List<AttendanceRecord>,
    policy: MpbseExamPolicyConfig,
    streamAssignments: List<StudentStreamAssignment>,
    coScholasticRecords: List<StudentCoScholasticRecord>,
    permissions: EffectivePermissions,
    isBusy: Boolean,
    onApproveClassMarks: (List<TermExamMarkRecord>) -> Unit,
    onFeedback: (String) -> Unit,
    holidayDatesIso: Set<String> = emptySet()
) {
    val context = LocalContext.current
    var selectedClass by remember { mutableStateOf("10") }
    var selectedSection by remember { mutableStateOf("A") }
    var selectedTerm by remember { mutableStateOf(ExamTermType.ANNUAL) }
    var previewCard by remember { mutableStateOf<MpbseResultCalculationEngine.StudentMpbseReportCard?>(null) }

    val classStudents = remember(students, selectedClass, selectedSection) {
        students.filter {
            it.className.trim().equals(selectedClass, ignoreCase = true) &&
                it.section.trim().equals(selectedSection, ignoreCase = true)
        }
    }
    val streamByStudent = remember(streamAssignments) { streamAssignments.associateBy { it.studentId } }
    val coByStudent = remember(coScholasticRecords) { coScholasticRecords.associateBy { it.studentId } }

    val reportCards = remember(
        classStudents, allMarks, selectedTerm, policy, streamByStudent, coByStudent, attendanceRecords, holidayDatesIso
    ) {
        MpbseResultCalculationEngine.buildRankedClassReportCards(
            students = classStudents,
            allMarks = allMarks,
            examTerm = selectedTerm,
            policy = policy,
            streamAssignmentsByStudent = streamByStudent,
            coScholasticByStudent = coByStudent,
            attendanceRecords = attendanceRecords,
            holidayDatesIso = holidayDatesIso
        )
    }

    val classTermMarks = remember(allMarks, selectedClass, selectedSection, selectedTerm) {
        allMarks.filter {
            it.className.trim().equals(selectedClass, ignoreCase = true) &&
                it.section.trim().equals(selectedSection, ignoreCase = true) &&
                it.termEnum == selectedTerm
        }
    }

    val passCount = reportCards.count { it.resultStatus == "PASS" }
    val suppCount = reportCards.count { it.resultStatus == "SUPPLEMENTARY" }
    val firstDivCount = reportCards.count { it.resultStatus == "PASS" && it.percentage >= 60.0 }
    val canApprove = permissions.canApproveExamResults || permissions.isSuperAdminOwner
    val canPrintPdf = DynamicRbacEngine.authorizeMpbseMarksheetOutput(permissions, ReportOutputAction.EXPORT_PDF).isSuccess

    ZoomableContainer(
        testTagPrefix = "mpbse_marksheet_studio_zoom",
        modifier = Modifier.fillMaxWidth()
    ) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 52.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Filter Card
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "MP Board पैटर्न अंकसूची एवं परिणाम अनुमोदन (Class 9–12)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("9", "10", "11", "12").forEach { cls ->
                        FilterChip(selected = selectedClass == cls, onClick = { selectedClass = cls }, label = { Text("कक्षा $cls") })
                    }
                    listOf("A", "B", "C", "D").forEach { sec ->
                        FilterChip(selected = selectedSection == sec, onClick = { selectedSection = sec }, label = { Text("वर्ग $sec") })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        ExamTermType.ANNUAL,
                        ExamTermType.HALF_YEARLY,
                        ExamTermType.QUARTERLY,
                        ExamTermType.PRE_BOARD,
                        ExamTermType.SUPPLEMENTARY
                    ).forEach { term ->
                        FilterChip(
                            selected = selectedTerm == term,
                            onClick = { selectedTerm = term },
                            label = { Text(term.hindiLabel) }
                        )
                    }
                }

                // Class Result Summary Strip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        KpiTiny("विद्यार्थी", "${reportCards.size}")
                        KpiTiny("उत्तीर्ण (PASS)", "$passCount")
                        KpiTiny("प्रथम श्रेणी", "$firstDivCount")
                        KpiTiny("पूरक (SUPP)", "$suppCount")
                    }
                }

                // Action Row: Approve Results + Bulk Class A4 PDF
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canApprove) {
                        OutlinedButton(
                            onClick = { onApproveClassMarks(classTermMarks) },
                            enabled = !isBusy && classTermMarks.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("mpbse_approve_results_button")
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("परिणाम अनुमोदन")
                        }
                    }
                    Button(
                        onClick = {
                            DynamicRbacEngine.authorizeMpbseMarksheetOutput(permissions, ReportOutputAction.EXPORT_PDF)
                                .onFailure { onFeedback(it.message ?: "अंकसूची प्रिंट/PDF अनुमति प्रतिबंधित है।") }
                                .onSuccess {
                                    MpbseMarksheetPdfGenerator.generateMarksheetPdf(
                                        context = context,
                                        reportCards = reportCards,
                                        policy = policy,
                                        fileNamePrefix = "SVBP_Class${selectedClass}${selectedSection}_${selectedTerm.name}_All"
                                    ).onSuccess { file ->
                                        MpbseMarksheetPdfGenerator.shareGeneratedFile(
                                            context = context,
                                            file = file,
                                            mimeType = "application/pdf",
                                            chooserTitle = "कक्षा $selectedClass-$selectedSection संपूर्ण अंकसूची PDF"
                                        )
                                        onFeedback("${reportCards.size} विद्यार्थियों की A4 अंकसूची PDF तैयार है।")
                                    }.onFailure { err ->
                                        onFeedback(err.localizedMessage ?: "PDF बनाने में त्रुटि हुई।")
                                    }
                                }
                        },
                        enabled = !isBusy && reportCards.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("mpbse_bulk_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("पूरी कक्षा PDF (${reportCards.size})")
                    }
                }
                if (!canPrintPdf) {
                    Text(
                        "नोट: अंकसूची प्रिंट/PDF के लिए Super Admin से `exam.print_marksheet_9_12` व `reports.export_pdf` अनुमति आवश्यक है।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Student Marksheet Cards
        if (reportCards.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "कक्षा $selectedClass-$selectedSection में कोई विद्यार्थी उपलब्ध नहीं है।",
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            reportCards.forEach { card ->
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${card.student.rollNo.ifBlank { "-" }}. ${card.student.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${card.stream.hindiLabel} • उपस्थिति: ${card.attendance.displayRatio}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when (card.resultStatus) {
                                    "PASS" -> MaterialTheme.colorScheme.primaryContainer
                                    "SUPPLEMENTARY" -> MaterialTheme.colorScheme.tertiaryContainer
                                    else -> MaterialTheme.colorScheme.errorContainer
                                }
                            ) {
                                Text(
                                    "${card.resultStatus} • ${String.format(Locale.US, "%.1f", card.percentage)}%",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            "कुल: ${MpbseResultCalculationEngine.formatMarkNumber(card.grandObtained)}/${MpbseResultCalculationEngine.formatMarkNumber(card.grandMax)}  •  ${card.divisionHi}  •  ग्रेड: ${card.overallGrade}" +
                                (if (card.classRank > 0) "  •  रैंक #${card.classRank}" else "") +
                                (if (card.totalGraceUsed > 0.0) "  •  कृपांक *(${MpbseResultCalculationEngine.formatMarkNumber(card.totalGraceUsed)})" else ""),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "CCLE: ${card.coScholastic?.ccleGrade ?: "A"}  •  उमंग: ${card.coScholastic?.umangGrade ?: "A"}  •  स्थिति: ${card.approvalStatus}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { previewCard = card },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("preview_marksheet_${card.student.id}")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("पूर्वावलोकन")
                            }
                            Button(
                                onClick = {
                                    DynamicRbacEngine.authorizeMpbseMarksheetOutput(permissions, ReportOutputAction.EXPORT_PDF)
                                        .onFailure { onFeedback(it.message ?: "अंकसूची PDF अनुमति प्रतिबंधित है।") }
                                        .onSuccess {
                                            MpbseMarksheetPdfGenerator.generateMarksheetPdf(
                                                context = context,
                                                reportCards = listOf(card),
                                                policy = policy,
                                                fileNamePrefix = "SVBP_${card.student.className}${card.student.section}_${card.student.rollNo}_${card.student.name}"
                                            ).onSuccess { file ->
                                                MpbseMarksheetPdfGenerator.shareGeneratedFile(
                                                    context = context,
                                                    file = file,
                                                    mimeType = "application/pdf",
                                                    chooserTitle = "${card.student.name} अंकसूची PDF"
                                                )
                                                onFeedback("${card.student.name} की आधिकारिक MP Board A4 अंकसूची PDF तैयार है।")
                                            }.onFailure { err ->
                                                onFeedback(err.localizedMessage ?: "PDF त्रुटि")
                                            }
                                        }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .testTag("export_single_marksheet_${card.student.id}")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("A4 PDF / प्रिंट")
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
    }

    previewCard?.let { card ->
        MarksheetPreviewDialog(
            card = card,
            policy = policy,
            onDismiss = { previewCard = null }
        )
    }
}

@Composable
private fun KpiTiny(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun MarksheetPreviewDialog(
    card: MpbseResultCalculationEngine.StudentMpbseReportCard,
    policy: MpbseExamPolicyConfig,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("MP Board अंकसूची पूर्वावलोकन") },
        text = {
            // Pure white print-preview surface for crisp ink-friendly verification (zoomable)
            ZoomableContainer(
                testTagPrefix = "mpbse_marksheet_preview_zoom",
                pillBottomPadding = 6.dp,
                pillEndPadding = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(8.dp))
                        .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 44.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                Text(
                    "स्कूल शिक्षा विभाग, मध्यप्रदेश शासन",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB45309),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    SCHOOL_FULL_NAME_HI,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFF1E3A8A),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "UDISE: ${policy.udiseCode} | Board: ${policy.boardCode} | सत्र ${policy.academicSession}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF334155)
                )
                HorizontalDivider()
                Text("नाम: ${card.student.name} | कक्षा ${card.student.className}-${card.student.section} | रोल: ${card.student.rollNo}", style = MaterialTheme.typography.bodySmall, color = Color.Black, fontWeight = FontWeight.SemiBold)
                Text("पिता: ${card.student.fatherName.ifBlank { "-" }} | माता: ${card.student.motherName.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF334155))
                Text("संकाय: ${card.stream.bilingualLabel} | समग्र/PEN: ${card.student.samagraId.ifBlank { card.student.penNumber.ifBlank { "-" } }}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF334155))
                HorizontalDivider()
                card.subjects.forEach { sub ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${sub.subjectCode} ${sub.subjectName}", style = MaterialTheme.typography.labelSmall, color = Color.Black, modifier = Modifier.weight(1f))
                        Text(
                            if (sub.absent) "AB" else "${MpbseResultCalculationEngine.formatMarkNumber(sub.theoryObtained)}+${MpbseResultCalculationEngine.formatMarkNumber(sub.practicalObtained)}=${MpbseResultCalculationEngine.formatMarkNumber(sub.finalTotalObtained)} (${sub.grade}/${sub.remarkBadge})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (sub.passed) Color(0xFF15803D) else Color(0xFFB91C1C),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                HorizontalDivider()
                Text(
                    "महायोग: ${MpbseResultCalculationEngine.formatMarkNumber(card.grandObtained)}/${MpbseResultCalculationEngine.formatMarkNumber(card.grandMax)} (${String.format(Locale.US, "%.1f", card.percentage)}%) • ${card.divisionHi} • ${card.resultStatusHi}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF1E3A8A),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "CCLE: ${card.coScholastic?.ccleGrade ?: "A"} | UMANG: ${card.coScholastic?.umangGrade ?: "A"} | उपस्थिति: ${card.attendance.displayRatio}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF334155)
                )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("बंद करें") }
        }
    )
}
