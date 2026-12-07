package com.example.ui.screens.pratibha

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PRATIBHA_PARV_POSSIBLE_CAUSES
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvQuestionSupportNote
import com.example.data.model.PratibhaParvRemedialPlan
import com.example.data.model.PratibhaParvRemedialStatus
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetAnalysis
import com.example.data.model.PratibhaParvSheetStatus
import com.example.data.model.PratibhaParvTopWeakQuestionRow
import com.example.data.model.formatPratibhaNumber
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronGold
import java.util.Locale

private fun gradeColorForUi(grade: String): Color = when (grade.uppercase(Locale.ROOT)) {
    "A+" -> Color(0xFF166534)
    "A" -> Color(0xFF227D4A)
    "B+" -> Color(0xFF0F766E)
    "B" -> Color(0xFF0E7490)
    "C+" -> Color(0xFF1D4ED8)
    "C" -> Color(0xFF3B5BDB)
    "D" -> Color(0xFFA16207)
    "E" -> Color(0xFFB91C1C)
    else -> Color(0xFF475569)
}

/**
 * Tab 5: "सारांश : ग्रेडवार परिणाम एवं सुधार की योजना" (Sheet 2 — exact mirror of PDF Page 3)
 * plus Principal Approve / Return / Publish workflow bar.
 */
@Composable
fun PratibhaParvSummarySheet2Panel(
    exam: PratibhaParvExam?,
    sheet: PratibhaParvSheet?,
    analysis: PratibhaParvSheetAnalysis?,
    canEditNotes: Boolean,
    isPrincipalOrAdmin: Boolean,
    actorName: String,
    isBusy: Boolean,
    onSaveTop10Notes: (Map<String, PratibhaParvQuestionSupportNote>) -> Unit,
    onTransitionStatus: (PratibhaParvSheetStatus, String) -> Unit,
    onCreateRemedialFromQuestion: (PratibhaParvTopWeakQuestionRow) -> Unit
) {
    if (exam == null || analysis == null) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("सारांश शीट 2 देखने के लिए पहले कोई प्रतिभा पर्व परीक्षा चुनें।", textAlign = TextAlign.Center)
        }
        return
    }

    var editingRow by remember { mutableStateOf<PratibhaParvTopWeakQuestionRow?>(null) }
    var showReturnDialog by remember { mutableStateOf(false) }
    var returnRemarks by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Principal Approval & Workflow Control Card
        item {
            val statusEnum = sheet?.statusEnum ?: PratibhaParvSheetStatus.DRAFT
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = RoyalIndigoContainer.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "सारांश : ग्रेडवार परिणाम एवं सुधार की योजना (शीट 2)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = RoyalIndigo
                    )
                    Text(
                        "कक्षा ${exam.className}-${exam.section} • ${exam.subjectName} • स्थिति: ${statusEnum.labelHi}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!sheet?.reviewRemarks.isNullOrBlank()) {
                        Text(
                            "प्राचार्य टिप्पणी: ${sheet?.reviewRemarks}",
                            style = MaterialTheme.typography.labelMedium,
                            color = CrimsonAbsent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (isPrincipalOrAdmin && sheet != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showReturnDialog = true },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f).testTag("pratibha_return_sheet_btn")
                            ) {
                                Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("वापस करें", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = { onTransitionStatus(PratibhaParvSheetStatus.APPROVED, "प्राचार्य द्वारा सत्यापित एवं अनुमोदित") },
                                enabled = !isBusy && statusEnum != PratibhaParvSheetStatus.APPROVED && statusEnum != PratibhaParvSheetStatus.PUBLISHED,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                                modifier = Modifier.weight(1f).testTag("pratibha_approve_sheet_btn")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("अनुमोदित करें", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = { onTransitionStatus(PratibhaParvSheetStatus.PUBLISHED, "आधिकारिक प्रतिभा पर्व रिपोर्ट प्रकाशित") },
                                enabled = !isBusy && statusEnum != PratibhaParvSheetStatus.PUBLISHED,
                                modifier = Modifier.weight(1f).testTag("pratibha_publish_sheet_btn")
                            ) {
                                Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("प्रकाशित करें", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // SECTION B: Grade-wise Student Distribution (exact Page 3 table)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "ख. ग्रेडवार विद्यार्थी संख्या (कुल पूर्णांक ${formatPratibhaNumber(analysis.maxMarks)})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = RoyalIndigo
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().background(RoyalIndigoContainer.copy(alpha = 0.6f)).padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("ग्रेड", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(44.dp))
                        Text("प्रतिशत", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        Text("प्राप्तांक", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(66.dp), textAlign = TextAlign.Center)
                        Text("संख्या", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(48.dp), textAlign = TextAlign.End)
                    }
                    analysis.gradeDistribution.forEach { g ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = gradeColorForUi(g.grade),
                                modifier = Modifier.width(40.dp)
                            ) {
                                Text(
                                    g.grade,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 3.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(g.percentLabelHi, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text(g.marksRangeLabel, fontSize = 12.sp, modifier = Modifier.width(66.dp), textAlign = TextAlign.Center)
                            Text(
                                "${g.studentCount}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(48.dp),
                                textAlign = TextAlign.End
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("अनुपस्थित (AB)", fontWeight = FontWeight.SemiBold, color = CrimsonAbsent, fontSize = 12.sp)
                        Text("${analysis.totalAbsent}", fontWeight = FontWeight.Bold, color = CrimsonAbsent, fontSize = 13.sp)
                    }
                    if (analysis.totalIncomplete > 0) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("अपूर्ण प्रविष्टि (ग्रेड रहित)", fontWeight = FontWeight.SemiBold, color = SaffronGold, fontSize = 12.sp)
                            Text("${analysis.totalIncomplete}", fontWeight = FontWeight.Bold, color = SaffronGold, fontSize = 13.sp)
                        }
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("कुल (= दर्ज संख्या) • ग्रेड प्राप्तांक योग: ${analysis.totalGradedCount}", fontWeight = FontWeight.Bold, color = RoyalIndigo, fontSize = 12.sp)
                        Text("${analysis.totalEnrolled}", fontWeight = FontWeight.Bold, color = RoyalIndigo, fontSize = 14.sp)
                    }
                }
            }
        }

        // SECTION A: Top 10 Lowest-Performing Questions Requiring Support
        item {
            Text(
                "क. वे 10 प्रश्न जिनमें विद्यार्थियों का प्रदर्शन कम रहा और सहयोग की आवश्यकता है",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = RoyalIndigo
            )
        }

        items(analysis.top10WeakQuestions, key = { it.rank }) { row ->
            Card(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (row.isAvailable) CrimsonAbsent.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (row.isAvailable) "${row.rank}. प्रश्न क्रमांक ${row.questionNumber}" else "${row.rank}. डेटा उपलब्ध नहीं",
                            fontWeight = FontWeight.Bold,
                            color = if (row.isAvailable) CrimsonAbsent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        row.fullCorrectPercent?.let { pct ->
                            Surface(shape = RoundedCornerShape(8.dp), color = CrimsonAbsent.copy(alpha = 0.14f)) {
                                Text(
                                    "${String.format(Locale.US, "%.1f", pct)}% पूर्ण सही",
                                    color = CrimsonAbsent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    if (row.isAvailable) {
                        Text("अधिगम प्रतिफल (LO): ${row.loLabel}", style = MaterialTheme.typography.bodySmall)
                        val causeCombined = listOf(row.possibleCauseCategory, row.customCauseDetail)
                            .filter { it.isNotBlank() }
                            .joinToString(" — ")
                        Text(
                            "संभावित कारण: ${causeCombined.ifBlank { "शिक्षक द्वारा दर्ज किया जाना शेष" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "सुधार की योजना: ${row.improvementPlan.ifBlank { "शिक्षक द्वारा दर्ज किया जाना शेष" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (canEditNotes) {
                                OutlinedButton(
                                    onClick = { editingRow = row },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("कारण / योजना लिखें", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            TextButton(
                                onClick = { onCreateRemedialFromQuestion(row) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Healing, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("उपचारात्मक योजना बनाएँ", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    editingRow?.let { target ->
        val qNum = target.questionNumber ?: return@let
        var selectedCause by remember(qNum) { mutableStateOf(target.possibleCauseCategory) }
        var customCause by remember(qNum) { mutableStateOf(target.customCauseDetail) }
        var planText by remember(qNum) { mutableStateOf(target.improvementPlan) }
        var causeMenuOpen by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { editingRow = null },
            title = { Text("प्र. $qNum — कारण एवं सुधार की योजना", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("LO: ${target.loLabel}", style = MaterialTheme.typography.labelSmall, color = RoyalIndigo)
                    OutlinedButton(onClick = { causeMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedCause.ifBlank { "संभावित कारण श्रेणी चुनें ▼" })
                        DropdownMenu(expanded = causeMenuOpen, onDismissRequest = { causeMenuOpen = false }) {
                            PRATIBHA_PARV_POSSIBLE_CAUSES.forEach { cause ->
                                DropdownMenuItem(
                                    text = { Text(cause) },
                                    onClick = {
                                        selectedCause = cause
                                        causeMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customCause,
                        onValueChange = { customCause = it },
                        label = { Text("कक्षीय अवलोकन / विस्तृत कारण") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = planText,
                        onValueChange = { planText = it },
                        label = { Text("सुधार की योजना / उपचारात्मक गतिविधि") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updatedNotes = (sheet?.top10Notes ?: emptyMap()).toMutableMap()
                    updatedNotes[qNum.toString()] = PratibhaParvQuestionSupportNote(
                        questionNumber = qNum,
                        possibleCauseCategory = selectedCause,
                        customCauseDetail = customCause.trim(),
                        improvementPlan = planText.trim(),
                        updatedByName = actorName,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    onSaveTop10Notes(updatedNotes)
                    editingRow = null
                }) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("सहेजें")
                }
            },
            dismissButton = { TextButton(onClick = { editingRow = null }) { Text("रद्द करें") } }
        )
    }

    if (showReturnDialog) {
        AlertDialog(
            onDismissRequest = { showReturnDialog = false },
            title = { Text("पत्रक सुधार हेतु वापस करें", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = returnRemarks,
                    onValueChange = { returnRemarks = it },
                    label = { Text("सुधार का कारण / टिप्पणी लिखें") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onTransitionStatus(PratibhaParvSheetStatus.RETURNED, returnRemarks.trim().ifBlank { "कृपया अपूर्ण प्रविष्टि व सुधार योजना पूर्ण करें।" })
                        showReturnDialog = false
                        returnRemarks = ""
                    }
                ) { Text("वापस भेजें") }
            },
            dismissButton = { TextButton(onClick = { showReturnDialog = false }) { Text("रद्द करें") } }
        )
    }
}

/**
 * Tab 6: Remedial Teaching & Improvement Plan Management (with Reassessment Tracking).
 */
@Composable
fun PratibhaParvRemedialPanel(
    exam: PratibhaParvExam?,
    sheet: PratibhaParvSheet?,
    plans: List<PratibhaParvRemedialPlan>,
    prefillQuestion: PratibhaParvTopWeakQuestionRow?,
    onClearPrefill: () -> Unit,
    actorName: String,
    actorUid: String,
    isPrincipalOrAdmin: Boolean,
    canEditRemedial: Boolean,
    onSavePlan: (PratibhaParvRemedialPlan) -> Unit,
    onDeletePlan: (String) -> Unit
) {
    var editingPlan by remember { mutableStateOf<PratibhaParvRemedialPlan?>(null) }
    var showCreate by remember(prefillQuestion) { mutableStateOf(prefillQuestion != null) }

    val scopedPlans = remember(plans, exam) {
        if (exam == null) plans
        else plans.filter {
            it.className.equals(exam.className, ignoreCase = true) &&
                it.section.equals(exam.section, ignoreCase = true) &&
                it.subjectName.equals(exam.subjectName, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("उपचारात्मक शिक्षण एवं सुधार योजना", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                    Text("कम प्रदर्शन वाले प्रश्नों व LO के लिए रणनीति, वर्कशीट और पुनर्मूल्यांकन प्रगति ट्रैक करें।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (canEditRemedial && exam != null) {
                    Button(onClick = { showCreate = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("नई योजना", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        if (scopedPlans.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Healing, contentDescription = null, tint = RoyalIndigo, modifier = Modifier.size(34.dp))
                        Text("अभी कोई उपचारात्मक शिक्षण योजना दर्ज नहीं है", fontWeight = FontWeight.SemiBold)
                        Text("सारांश शीट 2 के शीर्ष 10 कमजोर प्रश्नों से या ऊपर 'नई योजना' से उपचारात्मक योजना जोड़ें।", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            items(scopedPlans, key = { it.id }) { plan ->
                val stColor = when (plan.statusEnum) {
                    PratibhaParvRemedialStatus.PENDING -> CrimsonAbsent
                    PratibhaParvRemedialStatus.IN_PROGRESS -> SaffronGold
                    PratibhaParvRemedialStatus.COMPLETED -> RoyalIndigo
                    PratibhaParvRemedialStatus.REASSESSMENT_DONE -> EmeraldPresent
                }
                Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, stColor.copy(alpha = 0.45f))) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "प्र. ${plan.questionNumber} • ${plan.loCode.ifBlank { "LO" }} • कक्षा ${plan.className}-${plan.section}",
                                fontWeight = FontWeight.Bold,
                                color = RoyalIndigo
                            )
                            Surface(shape = RoundedCornerShape(8.dp), color = stColor.copy(alpha = 0.14f)) {
                                Text(plan.statusEnum.labelHi, color = stColor, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        Text("कठिनाई: ${plan.identifiedDifficulty}", style = MaterialTheme.typography.bodySmall)
                        Text("रणनीति: ${plan.remedialStrategy}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        if (plan.worksheetActivity.isNotBlank()) {
                            Text("वर्कशीट / गतिविधि: ${plan.worksheetActivity}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "जिम्मेदार: ${plan.responsibleTeacherName.ifBlank { "—" }} | लक्ष्य: ${plan.targetDateIso.ifBlank { "—" }} | पुनर्मूल्यांकन: ${plan.reassessmentDateIso.ifBlank { "—" }} (${plan.reassessmentPct.toInt()}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (canEditRemedial) {
                                OutlinedButton(onClick = { editingPlan = plan }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("अपडेट / पुनर्मूल्यांकन", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (isPrincipalOrAdmin) {
                                IconButton(onClick = { onDeletePlan(plan.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "हटाएँ", tint = CrimsonAbsent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activeDialogPlan = editingPlan ?: if (showCreate && exam != null) {
        PratibhaParvRemedialPlan(
            examId = exam.id,
            sheetId = sheet?.id?.ifBlank { "sheet_${exam.id}" } ?: "sheet_${exam.id}",
            academicSession = exam.academicSession,
            className = exam.className,
            section = exam.section,
            subjectName = exam.subjectName,
            questionNumber = prefillQuestion?.questionNumber ?: 1,
            loCode = prefillQuestion?.loLabel?.substringBefore(":")?.trim().orEmpty(),
            loDescription = prefillQuestion?.loLabel.orEmpty(),
            possibleCauseCategory = prefillQuestion?.possibleCauseCategory.orEmpty(),
            possibleReason = prefillQuestion?.customCauseDetail.orEmpty(),
            remedialStrategy = prefillQuestion?.improvementPlan.orEmpty(),
            responsibleTeacherUid = actorUid,
            responsibleTeacherName = actorName,
            baselineFullCorrectPct = prefillQuestion?.fullCorrectPercent ?: 0.0
        )
    } else null

    activeDialogPlan?.let { initial ->
        RemedialPlanEditorDialog(
            initial = initial,
            onDismiss = {
                editingPlan = null
                showCreate = false
                onClearPrefill()
            },
            onSave = { saved ->
                onSavePlan(saved)
                editingPlan = null
                showCreate = false
                onClearPrefill()
            }
        )
    }
}

@Composable
private fun RemedialPlanEditorDialog(
    initial: PratibhaParvRemedialPlan,
    onDismiss: () -> Unit,
    onSave: (PratibhaParvRemedialPlan) -> Unit
) {
    var qNo by remember { mutableStateOf(initial.questionNumber.toString()) }
    var loCode by remember { mutableStateOf(initial.loCode) }
    var difficulty by remember { mutableStateOf(initial.identifiedDifficulty) }
    var causeCat by remember { mutableStateOf(initial.possibleCauseCategory.ifBlank { PRATIBHA_PARV_POSSIBLE_CAUSES.first() }) }
    var reason by remember { mutableStateOf(initial.possibleReason) }
    var strategy by remember { mutableStateOf(initial.remedialStrategy) }
    var worksheet by remember { mutableStateOf(initial.worksheetActivity) }
    var method by remember { mutableStateOf(initial.teachingMethod) }
    var targetDate by remember { mutableStateOf(initial.targetDateIso) }
    var reassessDate by remember { mutableStateOf(initial.reassessmentDateIso) }
    var reassessPct by remember { mutableStateOf(formatPratibhaNumber(initial.reassessmentPct)) }
    var improvement by remember { mutableStateOf(initial.improvementNotes) }
    var status by remember { mutableStateOf(initial.statusEnum) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("उपचारात्मक शिक्षण योजना", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.height(360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qNo,
                            onValueChange = { qNo = it.filter(Char::isDigit).take(2) },
                            label = { Text("प्र. क्र.") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(80.dp)
                        )
                        OutlinedTextField(
                            value = loCode,
                            onValueChange = { loCode = it },
                            label = { Text("LO कोड") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = difficulty,
                        onValueChange = { difficulty = it },
                        label = { Text("पहचानी गई अधिगम कठिनाई *") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("संभावित कारण श्रेणी", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PRATIBHA_PARV_POSSIBLE_CAUSES) { c ->
                            FilterChip(selected = causeCat == c, onClick = { causeCat = c }, label = { Text(c, fontSize = 11.sp) })
                        }
                    }
                }
                item {
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("संभावित कारण विवरण") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = strategy, onValueChange = { strategy = it }, label = { Text("उपचारात्मक शिक्षण रणनीति *") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = worksheet, onValueChange = { worksheet = it }, label = { Text("वर्कशीट / अभ्यास गतिविधि") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = method, onValueChange = { method = it }, label = { Text("शिक्षण विधि (TLM / समूह कार्य आदि)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = targetDate, onValueChange = { targetDate = it }, label = { Text("लक्ष्य तिथि") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = reassessDate, onValueChange = { reassessDate = it }, label = { Text("पुनर्मूल्यांकन तिथि") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = reassessPct,
                            onValueChange = { reassessPct = it },
                            label = { Text("पुनर्मूल्यांकन %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = improvement,
                            onValueChange = { improvement = it },
                            label = { Text("सुधार टिप्पणी") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                }
                item {
                    Text("स्थिति चुनें", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PratibhaParvRemedialStatus.entries) { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.labelHi, fontSize = 11.sp) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            questionNumber = qNo.toIntOrNull() ?: initial.questionNumber,
                            loCode = loCode.trim(),
                            identifiedDifficulty = difficulty.trim(),
                            possibleCauseCategory = causeCat,
                            possibleReason = reason.trim(),
                            remedialStrategy = strategy.trim(),
                            worksheetActivity = worksheet.trim(),
                            teachingMethod = method.trim(),
                            targetDateIso = targetDate.trim(),
                            reassessmentDateIso = reassessDate.trim(),
                            reassessmentPct = reassessPct.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0,
                            improvementNotes = improvement.trim(),
                            status = status.name
                        )
                    )
                },
                enabled = difficulty.isNotBlank() && strategy.isNotBlank()
            ) { Text("सहेजें") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("रद्द करें") } }
    )
}
