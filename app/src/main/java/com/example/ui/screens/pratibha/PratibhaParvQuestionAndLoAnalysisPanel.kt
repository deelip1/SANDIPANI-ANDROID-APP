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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.OutlinedButton
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetAnalysis
import com.example.data.model.QuestionAchievementLevel
import com.example.data.model.formatPratibhaNumber
import com.example.ui.components.SectionSetupCopyDialog
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronGold
import com.example.util.ExamSectionCopyEngine
import com.example.util.SectionCopyDirection
import com.example.util.SectionCopyMode
import java.util.Locale

/**
 * Tab 4: Question-Wise Performance Analysis Table + Color-Coded Bar Chart (Red / Orange / Green)
 * + AI Exam Paper Photo Scanner (MP Board / NCERT Class 6–8 & 3–8)
 * + Learning Outcome (LO) Master Management & LO-Wise Achievement Report.
 */
@Composable
fun PratibhaParvQuestionAndLoAnalysisPanel(
    exam: PratibhaParvExam?,
    analysis: PratibhaParvSheetAnalysis?,
    learningOutcomes: List<PratibhaParvLearningOutcome>,
    canManageLo: Boolean,
    isPrincipalOrAdmin: Boolean,
    onOpenAiPaperScanner: () -> Unit,
    onSaveLo: (PratibhaParvLearningOutcome) -> Unit,
    onDeleteLo: (String) -> Unit,
    availableSectionsForClassSubject: List<String> = emptyList(),
    allExams: List<PratibhaParvExam> = emptyList(),
    allSheets: List<PratibhaParvSheet> = emptyList(),
    allowedTargetSections: Set<String>? = null,
    onCopySetupAcrossSections: (
        sourceExam: PratibhaParvExam,
        targetOrSourceSections: List<String>,
        mode: SectionCopyMode,
        direction: SectionCopyDirection,
        onCompleted: () -> Unit
    ) -> Unit = { _, _, _, _, _ -> }
) {
    var subMode by remember { mutableStateOf(0) } // 0 = Question-wise Analysis, 1 = LO Analysis & Master
    var showAddLoDialog by remember { mutableStateOf(false) }
    var copyDirection by remember { mutableStateOf<SectionCopyDirection?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Prominent AI Exam Paper Photo Scanner Banner inside प्रश्न एवं LO
        if (exam != null && canManageLo) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = RoyalIndigoContainer.copy(alpha = 0.6f)),
                border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = RoyalIndigo,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "AI प्रश्नपत्र फोटो स्कैनर (MP Board / NCERT)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigo
                        )
                        Text(
                            "परीक्षा पेपर की फोटो खींचें — AI प्रश्न, अंक और NCERT LO विवरण स्वतः भरेगा",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onOpenAiPaperScanner,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("pratibha_open_ai_scanner_btn")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("स्कैन करें", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (availableSectionsForClassSubject.size >= 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { copyDirection = SectionCopyDirection.PUSH_COPY_TO_OTHERS },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pratibha_lo_copy_sections_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "अन्य सेक्शनों में कॉपी करें", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("अन्य सेक्शन में कॉपी", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { copyDirection = SectionCopyDirection.PULL_IMPORT_FROM_SECTION },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pratibha_lo_import_section_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = "अन्य सेक्शन से इम्पोर्ट करें", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("अन्य सेक्शन से इम्पोर्ट", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = subMode == 0,
                onClick = { subMode = 0 },
                label = { Text("प्रश्नवार विश्लेषण (${analysis?.questionRows?.size ?: 0})") }
            )
            FilterChip(
                selected = subMode == 1,
                onClick = { subMode = 1 },
                label = { Text("अधिगम प्रतिफल (LO) मास्टर व रिपोर्ट") }
            )
        }

        if (subMode == 0) {
            if (exam == null || analysis == null) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("प्रश्नवार विश्लेषण देखने के लिए पहले कोई प्रतिभा पर्व परीक्षा चुनें।", textAlign = TextAlign.Center)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = RoyalIndigoContainer.copy(alpha = 0.45f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "प्रश्नवार प्रदर्शन ग्राफ (${exam.className}-${exam.section} • ${exam.subjectName})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = RoyalIndigo
                                )
                                Text(
                                    "मूल्यांकित उपस्थित विद्यार्थी: ${analysis.totalPresentAssessed} (अनुपस्थित व अपूर्ण प्रविष्टि को हर से बाहर रखा गया है)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    LegendDot("कम (<50%)", CrimsonAbsent)
                                    LegendDot("मध्यम (50–74%)", SaffronGold)
                                    LegendDot("उच्च (75%+)", EmeraldPresent)
                                }
                            }
                        }
                    }

                    items(analysis.questionRows, key = { it.questionNumber }) { q ->
                        val indicatorColor = when (q.achievementLevel) {
                            QuestionAchievementLevel.LOW -> CrimsonAbsent
                            QuestionAchievementLevel.MODERATE -> SaffronGold
                            QuestionAchievementLevel.HIGH -> EmeraldPresent
                            QuestionAchievementLevel.NO_DATA -> Color(0xFF94A3B8)
                        }
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, indicatorColor.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = indicatorColor) {
                                            Text(
                                                "प्र. ${q.questionNumber}",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            "पूर्णांक: ${formatPratibhaNumber(q.maxMarks)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (q.questionType.isNotBlank()) {
                                            Text(
                                                "• ${q.questionType}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        if (q.assessedCount > 0) "${String.format(Locale.US, "%.1f", q.fullCorrectPercent)}% पूर्ण सही"
                                        else "डेटा उपलब्ध नहीं",
                                        fontWeight = FontWeight.Bold,
                                        color = indicatorColor,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                if (q.questionText.isNotBlank()) {
                                    Text(
                                        q.questionText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                if (q.chapterOrTopic.isNotBlank()) {
                                    Text(
                                        "अध्याय/टॉपिक: ${q.chapterOrTopic}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoyalIndigo
                                    )
                                }

                                if (q.loDescription != "—") {
                                    Text(
                                        "LO: ${q.loDescription}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { (q.fullCorrectPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                    color = indicatorColor,
                                    trackColor = indicatorColor.copy(alpha = 0.14f)
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    MiniStat("पूर्ण सही", "${q.fullCorrectCount}", EmeraldPresent)
                                    MiniStat("आंशिक", "${q.partialCorrectCount}", Color(0xFF0D9488))
                                    MiniStat("गलत", "${q.wrongCount}", CrimsonAbsent)
                                    MiniStat("प्रयास नहीं", "${q.notAttemptedCount}", Color(0xFF64748B))
                                    MiniStat("प्रयास %", "${q.attemptedPercent.toInt()}%", RoyalIndigo)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // LO-wise performance + LO Master list
            val classSubjectLos = remember(learningOutcomes, exam) {
                if (exam == null) learningOutcomes
                else learningOutcomes.filter { it.className.trim() == exam.className.trim() }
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
                            Text("अधिगम प्रतिफल (LO) विश्लेषण एवं मास्टर", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "केवल अधिकृत / शिक्षक द्वारा दर्ज अथवा पेपर स्कैन से सत्यापित LO उपयोग किए जाते हैं।",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canManageLo && exam != null) {
                            Button(onClick = { showAddLoDialog = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("नया LO जोड़ें", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                if (analysis != null && analysis.loRows.isNotEmpty()) {
                    item {
                        Text("वर्तमान विषय का LO-वार प्रदर्शन", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                    }
                    items(analysis.loRows, key = { it.loKey }) { lo ->
                        val c = if (lo.requiresSupport) CrimsonAbsent else EmeraldPresent
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, c.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(lo.loDescription, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text("${String.format(Locale.US, "%.1f", lo.fullAchievementPercent)}%", fontWeight = FontWeight.Bold, color = c)
                                }
                                Text(
                                    "संबद्ध प्रश्न: ${lo.mappedQuestionNumbers.joinToString(", ") { "प्र.$it" }} (${lo.mappedQuestionNumbers.size} प्रश्न) • पूर्ण उपलब्धि: ${lo.fullAchievementResponses}/${lo.totalAssessedResponses}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (lo.requiresSupport) {
                                    Text("अतिरिक्त सहयोग आवश्यक (उपचारात्मक योजना में शामिल करें)", style = MaterialTheme.typography.labelSmall, color = CrimsonAbsent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Text("पंजीकृत LO मास्टर (${classSubjectLos.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = RoyalIndigo)
                }
                if (classSubjectLos.isEmpty()) {
                    item {
                        Text(
                            "इस कक्षा के लिए अभी कोई LO दर्ज नहीं है। 'नया LO जोड़ें' बटन से वास्तविक LO कोड व विवरण जोड़ें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(classSubjectLos, key = { it.id }) { lo ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${lo.loCode} • कक्षा ${lo.className} • ${lo.subjectName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = RoyalIndigo
                                    )
                                    if (lo.descriptionHi.isNotBlank()) Text(lo.descriptionHi, style = MaterialTheme.typography.bodySmall)
                                    if (lo.descriptionEn.isNotBlank()) Text(lo.descriptionEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (isPrincipalOrAdmin) {
                                    IconButton(onClick = { onDeleteLo(lo.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "LO हटाएँ", tint = CrimsonAbsent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddLoDialog && exam != null) {
        var loCode by remember { mutableStateOf("") }
        var descHi by remember { mutableStateOf("") }
        var descEn by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddLoDialog = false },
            title = { Text("नया अधिगम प्रतिफल (LO) जोड़ें", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("कक्षा ${exam.className} • ${exam.subjectName}", style = MaterialTheme.typography.labelMedium, color = RoyalIndigo)
                    OutlinedTextField(
                        value = loCode,
                        onValueChange = { loCode = it },
                        label = { Text("आधिकारिक LO कोड (जैसे M601 / H502)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = descHi,
                        onValueChange = { descHi = it },
                        label = { Text("अधिगम प्रतिफल विवरण (हिंदी)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = descEn,
                        onValueChange = { descEn = it },
                        label = { Text("Learning Outcome Description (English)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveLo(
                            PratibhaParvLearningOutcome(
                                className = exam.className,
                                subjectName = exam.subjectName,
                                loCode = loCode.trim(),
                                descriptionHi = descHi.trim(),
                                descriptionEn = descEn.trim(),
                                active = true
                            )
                        )
                        showAddLoDialog = false
                    },
                    enabled = loCode.isNotBlank() && (descHi.isNotBlank() || descEn.isNotBlank())
                ) { Text("सहेजें") }
            },
            dismissButton = { TextButton(onClick = { showAddLoDialog = false }) { Text("रद्द करें") } }
        )
    }

    val activeCopyDir = copyDirection
    if (activeCopyDir != null && exam != null) {
        val candidates = remember(exam, availableSectionsForClassSubject, allExams, allSheets, activeCopyDir, allowedTargetSections) {
            ExamSectionCopyEngine.buildPratibhaCopyCandidates(
                sourceExam = exam,
                availableSections = availableSectionsForClassSubject,
                allExams = allExams,
                allSheets = allSheets,
                direction = activeCopyDir,
                allowedTargetSections = if (activeCopyDir == SectionCopyDirection.PULL_IMPORT_FROM_SECTION) null else allowedTargetSections
            )
        }
        SectionSetupCopyDialog(
            visible = true,
            direction = activeCopyDir,
            contextHeaderLabel = "प्रतिभा पर्व (${exam.academicSession}) • कक्षा ${exam.className} • ${exam.subjectName}",
            activeSectionLabel = "कक्षा ${exam.className}-${exam.section}",
            sourceSetupSummaryText = "${exam.effectiveQuestions.size} प्रश्न • ${exam.effectiveQuestions.count { it.hasMappedLo }} LO मैप • पूर्णांक ${formatPratibhaNumber(exam.computedMaxMarks)}",
            candidates = candidates,
            onConfirm = { chosenSections, mode ->
                onCopySetupAcrossSections(exam, chosenSections, mode, activeCopyDir) {
                    copyDirection = null
                }
            },
            onDismiss = { copyDirection = null }
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(9.dp).clip(RoundedCornerShape(50)).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = color)
        Text(label, fontSize = 9.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
