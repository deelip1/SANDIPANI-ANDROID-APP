package com.example.ui.screens.fln

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.FlnAiAssessmentMaterial
import com.example.data.model.FlnDateClock
import com.example.data.model.FlnFormTemplate
import com.example.data.model.FlnRemedialPlanDetail
import com.example.data.model.FlnSubject
import com.example.data.model.FlnSupportRecord
import com.example.data.model.FlnSupportRecordType
import com.example.util.FlnAiGenerator
import com.example.util.FlnAiUiState
import com.example.util.FlnLearningGapItem
import com.example.util.FlnMaterialRequest
import com.example.util.FlnRemedialPlanRequest

/**
 * Module 7: AI-Assisted FLN Assessment Material Generator (Hindi & Mathematics).
 * Strictly assists teachers — never auto-awards student competency levels.
 */
@Composable
fun FlnAiMaterialPanel(
    template: FlnFormTemplate,
    aiState: FlnAiUiState<FlnAiAssessmentMaterial>,
    savedMaterials: List<FlnSupportRecord>,
    onGenerate: (FlnMaterialRequest) -> Unit,
    onSaveMaterial: (FlnAiAssessmentMaterial) -> Unit,
    onExportMaterialPdf: (FlnAiAssessmentMaterial) -> Unit,
    onDeleteMaterial: (String) -> Unit
) {
    val categories = if (template.subject == FlnSubject.HINDI) {
        FlnAiGenerator.hindiMaterialCategories
    } else {
        FlnAiGenerator.mathMaterialCategories
    }
    var selectedLevel by remember(template.formCode) { mutableIntStateOf(template.columns.getOrNull(1)?.level ?: 0) }
    var selectedCategory by remember(template.subject) { mutableStateOf(categories.first()) }
    var questionCount by remember { mutableStateOf("10") }

    // Inline editable state once generated
    var editableItemsText by remember { mutableStateOf("") }
    var editablePassage by remember { mutableStateOf("") }
    var activeMaterial by remember { mutableStateOf<FlnAiAssessmentMaterial?>(null) }

    if (aiState is FlnAiUiState.Success && activeMaterial != aiState.data) {
        activeMaterial = aiState.data
        editableItemsText = aiState.data.items.joinToString("\n")
        editablePassage = aiState.data.readingPassageHi
    }

    val selectedComp = template.columnForLevel(selectedLevel) ?: template.columns.first()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Text(
                "AI आकलन सामग्री सहायक: AI केवल आयु-उपयुक्त अभ्यास व मूल्यांकन पत्रक तैयार करता है। विद्यार्थी का अंतिम दक्षता स्तर केवल शिक्षक द्वारा व्यक्तिगत जाँच के बाद दर्ज किया जाएगा।",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. दक्षता स्तर चुनें (${template.formCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    template.columns.forEach { col ->
                        FilterChip(
                            selected = selectedLevel == col.level,
                            onClick = { selectedLevel = col.level },
                            label = { Text("स्तर ${col.level}: ${col.titleHi}") }
                        )
                    }
                }

                Text("2. सामग्री का प्रकार चुनें (${template.subject.labelHi})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                OutlinedTextField(
                    value = questionCount,
                    onValueChange = { questionCount = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("प्रश्नों / मदों की संख्या (4–25)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        activeMaterial = null
                        onGenerate(
                            FlnMaterialRequest(
                                className = template.className,
                                subject = template.subject,
                                competency = selectedComp,
                                materialCategoryHi = selectedCategory,
                                questionCount = questionCount.toIntOrNull()?.coerceIn(4, 25) ?: 10
                            )
                        )
                    },
                    enabled = aiState !is FlnAiUiState.Loading,
                    modifier = Modifier.fillMaxWidth().testTag("fln_generate_material_btn")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("AI से आकलन सामग्री तैयार करें")
                }
            }
        }

        when (aiState) {
            is FlnAiUiState.Loading -> {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(aiState.statusHi, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is FlnAiUiState.Error -> {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(aiState.messageHi, modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            is FlnAiUiState.Success -> {
                val base = activeMaterial ?: aiState.data
                val editedMaterial = base.copy(
                    items = editableItemsText.lines().map { it.trim() }.filter { it.isNotBlank() },
                    readingPassageHi = editablePassage.trim()
                )
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(editedMaterial.titleHi, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("शिक्षक निर्देश: ${editedMaterial.teacherInstructionsHi}", style = MaterialTheme.typography.bodySmall)
                        Text("मानदंड: ${editedMaterial.scoringCriteriaHi}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)

                        if (editablePassage.isNotBlank()) {
                            OutlinedTextField(
                                value = editablePassage,
                                onValueChange = { editablePassage = it },
                                label = { Text("पठन अनुच्छेद (संपादन योग्य)") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        OutlinedTextField(
                            value = editableItemsText,
                            onValueChange = { editableItemsText = it },
                            label = { Text("आकलन प्रश्न / मदें (प्रत्येक पंक्ति एक प्रश्न — संपादन योग्य)") },
                            minLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (editedMaterial.comprehensionQuestionsHi.isNotEmpty()) {
                            Text("समझ / मौखिक प्रश्न:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                            editedMaterial.comprehensionQuestionsHi.forEachIndexed { idx, q ->
                                Text("${idx + 1}. $q", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onSaveMaterial(editedMaterial) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("सहेजें")
                            }
                            OutlinedButton(
                                onClick = { onExportMaterialPdf(editedMaterial) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("PDF / प्रिंट")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                activeMaterial = null
                                onGenerate(
                                    FlnMaterialRequest(
                                        className = template.className,
                                        subject = template.subject,
                                        competency = selectedComp,
                                        materialCategoryHi = selectedCategory,
                                        questionCount = questionCount.toIntOrNull()?.coerceIn(4, 25) ?: 10
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("नए प्रश्न पुनः तैयार करें (Regenerate)")
                        }
                    }
                }
            }
            FlnAiUiState.Idle -> Unit
        }

        // Saved Reusable Assessment Materials
        if (savedMaterials.isNotEmpty()) {
            Text("सहेजी गई पुनः उपयोग योग्य सामग्री (${savedMaterials.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            savedMaterials.forEach { rec ->
                val parsed = remember(rec.payloadJson) { FlnAiGenerator.materialFromJson(rec.payloadJson) }
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("कक्षा ${rec.className} • ${rec.groupOrLevelTag} • दिनांक ${rec.dueDateDdMmYyyy}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (parsed != null) {
                            IconButton(onClick = { onExportMaterialPdf(parsed) }) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF डाउनलोड")
                            }
                        }
                        IconButton(onClick = { onDeleteMaterial(rec.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "हटाएँ")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Module 10: AI-Generated Remedial Teaching Plans in Hindi
 * (Individual, Group, Weekly & Monthly FLN improvement plans).
 */
@Composable
fun FlnRemedialPlanPanel(
    template: FlnFormTemplate,
    section: String,
    gaps: List<FlnLearningGapItem>,
    preselectedGap: FlnLearningGapItem?,
    aiState: FlnAiUiState<FlnRemedialPlanDetail>,
    savedPlans: List<FlnSupportRecord>,
    onGeneratePlan: (FlnRemedialPlanRequest) -> Unit,
    onSavePlan: (studentId: String, targetLevel: Int, plan: FlnRemedialPlanDetail) -> Unit,
    onExportPlanPdf: (FlnRemedialPlanDetail) -> Unit,
    onDeletePlan: (String) -> Unit
) {
    val scopes = listOf(
        "INDIVIDUAL" to "व्यक्तिगत योजना",
        "GROUP" to "समूह योजना",
        "WEEKLY" to "साप्ताहिक सुधार",
        "MONTHLY" to "मासिक सुधार"
    )
    var selectedScope by remember { mutableStateOf("INDIVIDUAL") }
    var selectedGap by remember(preselectedGap, gaps) { mutableStateOf(preselectedGap ?: gaps.firstOrNull()) }
    var reassessmentDate by remember { mutableStateOf("25-${FlnDateClock.todayDdMmYyyy().substring(3)}") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("योजना का प्रकार चुनें", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    scopes.forEach { (key, label) ->
                        FilterChip(
                            selected = selectedScope == key,
                            onClick = { selectedScope = key },
                            label = { Text(label) }
                        )
                    }
                }

                if (selectedScope == "INDIVIDUAL") {
                    Text("उपचार हेतु विद्यार्थी चुनें (वास्तविक आकलन से):", style = MaterialTheme.typography.labelLarge)
                    if (gaps.isEmpty()) {
                        Text("वर्तमान कक्षा में कोई सीखने की कमी दर्ज नहीं है। पहले आकलन रजिस्टर भरें।", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            gaps.forEach { g ->
                                FilterChip(
                                    selected = selectedGap?.student?.id == g.student.id,
                                    onClick = { selectedGap = g },
                                    label = { Text("${g.student.name} (स्तर ${g.currentLevel})") }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = reassessmentDate,
                    onValueChange = { reassessmentDate = it },
                    label = { Text("प्रस्तावित पुनर्मूल्यांकन दिनांक (DD-MM-YYYY)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val gap = selectedGap
                        val req = if (selectedScope == "INDIVIDUAL" && gap != null) {
                            FlnRemedialPlanRequest(
                                planScope = "INDIVIDUAL",
                                studentOrGroupName = gap.student.name,
                                className = template.className,
                                section = gap.student.section.ifBlank { section.ifBlank { "A" } },
                                subject = template.subject,
                                currentLevel = gap.currentLevel,
                                currentLevelTitleHi = gap.currentLevelTitleHi,
                                targetLevel = gap.targetLevel,
                                targetLevelTitleHi = gap.targetLevelTitleHi,
                                identifiedGapHi = gap.gapSummaryHi,
                                reassessmentDateDdMmYyyy = reassessmentDate
                            )
                        } else {
                            val avgCur = gaps.minOfOrNull { it.currentLevel } ?: 0
                            val targetLvl = (avgCur + 1).coerceAtMost(template.maxLevel)
                            FlnRemedialPlanRequest(
                                planScope = selectedScope,
                                studentOrGroupName = "कक्षा ${template.className} ${template.subject.labelHi} उपचारात्मक समूह (${gaps.size} विद्यार्थी)",
                                className = template.className,
                                section = section.ifBlank { "A" },
                                subject = template.subject,
                                currentLevel = avgCur,
                                currentLevelTitleHi = template.columnForLevel(avgCur)?.titleHi ?: "प्रारंभिक स्तर",
                                targetLevel = targetLvl,
                                targetLevelTitleHi = template.columnForLevel(targetLvl)?.titleHi ?: "अगला स्तर",
                                identifiedGapHi = gaps.firstOrNull()?.gapSummaryHi ?: "बुनियादी साक्षरता एवं संख्या ज्ञान सुदृढ़ीकरण",
                                reassessmentDateDdMmYyyy = reassessmentDate
                            )
                        }
                        onGeneratePlan(req)
                    },
                    enabled = aiState !is FlnAiUiState.Loading && (selectedScope != "INDIVIDUAL" || selectedGap != null),
                    modifier = Modifier.fillMaxWidth().testTag("fln_generate_remedial_btn")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("AI हिंदी उपचारात्मक शिक्षण योजना बनाएँ")
                }
            }
        }

        when (aiState) {
            is FlnAiUiState.Loading -> {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator()
                        Text(aiState.statusHi)
                    }
                }
            }
            is FlnAiUiState.Error -> {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(aiState.messageHi, modifier = Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
            is FlnAiUiState.Success -> {
                val p = aiState.data
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("AI उपचारात्मक शिक्षण योजना", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        HorizontalDivider()
                        Text("• विद्यार्थी / समूह: ${p.studentName} (${p.classAndSection} • ${p.subjectLabelHi})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text("• वर्तमान दक्षता स्तर: ${p.currentLevelLabel}", style = MaterialTheme.typography.bodySmall)
                        Text("• लक्ष्य दक्षता स्तर: ${p.targetLevelLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        Text("• सीखने में कठिनाई: ${p.learningDifficultyHi}", style = MaterialTheme.typography.bodySmall)
                        Text("• दैनिक शिक्षण गतिविधि: ${p.dailyTeachingActivityHi}", style = MaterialTheme.typography.bodySmall)
                        Text("• शिक्षण-अधिगम सामग्री (TLM): ${p.tlmMaterialsHi}", style = MaterialTheme.typography.bodySmall)
                        if (p.practiceQuestionsHi.isNotEmpty()) {
                            Text("• अभ्यास प्रश्न:", style = MaterialTheme.typography.labelLarge)
                            p.practiceQuestionsHi.forEachIndexed { idx, q -> Text("   ${idx + 1}. $q", style = MaterialTheme.typography.bodySmall) }
                        }
                        if (p.weeklyScheduleHi.isNotEmpty()) {
                            Text("• साप्ताहिक कार्ययोजना:", style = MaterialTheme.typography.labelLarge)
                            p.weeklyScheduleHi.forEachIndexed { idx, step -> Text("   दिवस ${idx + 1}: $step", style = MaterialTheme.typography.bodySmall) }
                        }
                        Text("• सुझाई गई अवधि: ${p.suggestedDurationHi}  |  पुनर्मूल्यांकन: ${p.reassessmentDateDdMmYyyy}", style = MaterialTheme.typography.bodySmall)
                        Text("• शिक्षक की टिप्पणी: ${p.teacherRemarkHi}", style = MaterialTheme.typography.bodySmall)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onSavePlan(
                                        selectedGap?.student?.id.orEmpty(),
                                        selectedGap?.targetLevel ?: 1,
                                        p
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("योजना सहेजें")
                            }
                            OutlinedButton(
                                onClick = { onExportPlanPdf(p) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("PDF प्रिंट")
                            }
                        }
                    }
                }
            }
            FlnAiUiState.Idle -> Unit
        }

        if (savedPlans.isNotEmpty()) {
            Text("सहेजी गई उपचारात्मक योजनाएँ (${savedPlans.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            savedPlans.filter { it.recordTypeEnum == FlnSupportRecordType.REMEDIAL_PLAN }.forEach { rec ->
                val parsed = remember(rec.payloadJson) { FlnAiGenerator.remedialPlanFromJson(rec.payloadJson) }
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("स्थिति: ${rec.statusEnum.labelHi} • पुनर्मूल्यांकन: ${rec.dueDateDdMmYyyy}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (parsed != null) {
                            IconButton(onClick = { onExportPlanPdf(parsed) }) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF")
                            }
                        }
                        IconButton(onClick = { onDeletePlan(rec.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "हटाएँ")
                        }
                    }
                }
            }
        }
    }
}
