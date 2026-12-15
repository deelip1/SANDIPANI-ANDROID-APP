package com.example.ui.screens.counseling

import android.speech.tts.TextToSpeech
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CounselingLanguageMode
import com.example.data.model.PsychometricBatteryType
import com.example.data.model.PsychometricDomain
import com.example.data.model.PsychometricQuestion
import com.example.data.model.PsychometricQuestionType
import com.example.data.model.PsychometricTestTemplate
import com.example.data.model.Student
import com.example.util.PsychometricAssessmentEngine
import java.util.Locale

/**
 * Interactive bilingual Psychometric Questionnaire Runner with:
 * - Hindi / English Text-to-Speech (TTS) Read-Aloud
 * - Live progress indicator & auto-save draft answers
 * - Support for 5-point Likert, Yes/No/Sometimes, and MCQ items
 */
@Composable
fun PsychometricTestRunnerSection(
    student: Student,
    template: PsychometricTestTemplate,
    attemptMode: String,
    languageMode: CounselingLanguageMode,
    initialAnswers: Map<String, Int>,
    isBusy: Boolean,
    onAutoSaveDraft: (Map<String, Int>) -> Unit,
    onSubmitFinal: (Map<String, Int>) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val questions = remember(template) {
        template.parsedQuestions.ifEmpty { PsychometricAssessmentEngine.SEED_30_QUESTIONS }
    }
    val answers = remember(template.id, student.id) {
        mutableStateMapOf<String, Int>().apply { putAll(initialAnswers) }
    }
    var currentIndex by remember(template.id, student.id) { mutableIntStateOf(0) }
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }

    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
        }
        instance
    }

    DisposableEffect(tts) {
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    fun speakQuestion(q: PsychometricQuestion) {
        if (!ttsReady) return
        val locale = when (languageMode) {
            CounselingLanguageMode.ENGLISH -> Locale("en", "IN")
            CounselingLanguageMode.HINDI, CounselingLanguageMode.BILINGUAL -> Locale("hi", "IN")
        }
        val textToSpeak = when (languageMode) {
            CounselingLanguageMode.ENGLISH -> q.textEn.ifBlank { q.textHi }
            CounselingLanguageMode.HINDI -> q.textHi.ifBlank { q.textEn }
            CounselingLanguageMode.BILINGUAL -> q.textHi.ifBlank { q.textEn }
        }
        runCatching {
            tts.language = locale
            tts.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, q.id)
            isSpeaking = true
        }
    }

    fun stopSpeaking() {
        runCatching { tts.stop() }
        isSpeaking = false
    }

    val safeIndex = currentIndex.coerceIn(0, (questions.size - 1).coerceAtLeast(0))
    val activeQuestion = questions.getOrNull(safeIndex)
    val answeredCount = answers.size
    val progressFraction = if (questions.isEmpty()) 0f else (answeredCount.toFloat() / questions.size.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & Auto-Save Progress Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = languageMode.pickInline(template.titleHi, template.titleEn),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${student.name} • Class ${student.className}-${student.section} • ${if (attemptMode == "STUDENT_SELF") "Self-Attempt" else "Counselor Assisted"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            text = "$answeredCount / ${questions.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier.fillMaxWidth().height(8.dp)
                )
                Text(
                    text = languageMode.pickInline(
                        "उत्तर स्वतः सहेजे जा रहे हैं (Auto-save सक्रिय)",
                        "Answers are auto-saved as you progress"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }

        // Active Question Card
        if (activeQuestion != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .testTag("psychometric_question_card_${activeQuestion.id}"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "Q${safeIndex + 1} / ${questions.size} • ${languageMode.pickInline(activeQuestion.domainEnum.labelHi, activeQuestion.domainEnum.labelEn)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                if (isSpeaking) stopSpeaking() else speakQuestion(activeQuestion)
                            },
                            modifier = Modifier.testTag("psychometric_tts_button")
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Filled.StopCircle else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Read question aloud",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSpeaking) "रोकें / Stop" else "सुनें / Read")
                        }
                    }

                    Text(
                        text = languageMode.pick(activeQuestion.textHi, activeQuestion.textEn),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    HorizontalDivider()

                    // Options based on Question Type
                    val optionPairs: List<Pair<Int, String>> = when (activeQuestion.questionTypeEnum) {
                        PsychometricQuestionType.YES_NO_SOMETIMES -> listOf(
                            1 to languageMode.pickInline("नहीं", "No"),
                            3 to languageMode.pickInline("कभी-कभी", "Sometimes"),
                            5 to languageMode.pickInline("हाँ", "Yes")
                        )
                        PsychometricQuestionType.MCQ -> {
                            val maxCount = maxOf(activeQuestion.optionsHi.size, activeQuestion.optionsEn.size).coerceAtLeast(3)
                            (0 until maxCount).map { idx ->
                                val scoreVal = ((idx + 1) * 5 / maxCount).coerceIn(1, 5)
                                val hi = activeQuestion.optionsHi.getOrNull(idx).orEmpty()
                                val en = activeQuestion.optionsEn.getOrNull(idx).orEmpty()
                                scoreVal to languageMode.pickInline(hi.ifBlank { "विकल्प ${idx + 1}" }, en.ifBlank { "Option ${idx + 1}" })
                            }
                        }
                        PsychometricQuestionType.LIKERT_5 -> (1..5).map { score ->
                            score to languageMode.pickInline(
                                PsychometricAssessmentEngine.LIKERT_5_OPTIONS_HI[score - 1],
                                PsychometricAssessmentEngine.LIKERT_5_OPTIONS_EN[score - 1]
                            )
                        }
                    }

                    val selectedVal = answers[activeQuestion.id]
                    optionPairs.forEach { (scoreVal, label) ->
                        val isSelected = selectedVal == scoreVal
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .clickable {
                                    stopSpeaking()
                                    answers[activeQuestion.id] = scoreVal
                                    onAutoSaveDraft(answers.toMap())
                                    if (safeIndex < questions.lastIndex) {
                                        currentIndex = safeIndex + 1
                                    }
                                }
                                .testTag("psychometric_option_${activeQuestion.id}_$scoreVal"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Navigation & Submit Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        stopSpeaking()
                        if (safeIndex > 0) currentIndex = safeIndex - 1 else onCancel()
                    },
                    modifier = Modifier.weight(1f).testTag("psychometric_prev_btn")
                ) {
                    Text(if (safeIndex > 0) "पिछला / Prev" else "रद्द करें / Back")
                }

                if (safeIndex < questions.lastIndex) {
                    Button(
                        onClick = {
                            stopSpeaking()
                            currentIndex = safeIndex + 1
                        },
                        modifier = Modifier.weight(1f).testTag("psychometric_next_btn")
                    ) {
                        Text("अगला / Next")
                    }
                } else {
                    Button(
                        onClick = {
                            stopSpeaking()
                            onSubmitFinal(answers.toMap())
                        },
                        enabled = !isBusy && answers.isNotEmpty(),
                        modifier = Modifier.weight(1.2f).testTag("psychometric_submit_btn")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBusy) "सहेजा जा रहा..." else "सबमिट व रिपोर्ट बनाएँ")
                    }
                }
            }

            if (answers.size >= (questions.size / 2).coerceAtLeast(1) && safeIndex < questions.lastIndex) {
                FilledTonalButton(
                    onClick = {
                        stopSpeaking()
                        onSubmitFinal(answers.toMap())
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().testTag("psychometric_early_submit_btn")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        languageMode.pickInline(
                            "अभी पूर्ण करें व मनोवैज्ञानिक रिपोर्ट बनाएँ ($answeredCount/${questions.size})",
                            "Finish & Generate Psychometric Report ($answeredCount/${questions.size})"
                        )
                    )
                }
            }
        }
    }
}

/**
 * Custom Questionnaire Builder Dialog allowing Counselors / Admins to create bilingual
 * Likert (1-5), Yes/No/Sometimes, or MCQ questionnaires.
 */
@Composable
fun CustomQuestionnaireBuilderDialog(
    ownerId: String,
    actorName: String,
    languageMode: CounselingLanguageMode,
    onSave: (PsychometricTestTemplate) -> Unit,
    onDismiss: () -> Unit
) {
    var titleHi by remember { mutableStateOf("") }
    var titleEn by remember { mutableStateOf("") }
    var descHi by remember { mutableStateOf("") }
    var wingTarget by remember { mutableStateOf("ALL") }
    val draftQuestions = remember {
        mutableStateListOf(
            PsychometricQuestion(
                id = "CQ1",
                questionNo = 1,
                domain = PsychometricDomain.PERSONALITY_EQ.name,
                textHi = "मुझे विद्यालय की गतिविधियों में भाग लेकर आत्मविश्वास महसूस होता है।",
                textEn = "Participating in school activities boosts my confidence.",
                questionType = PsychometricQuestionType.LIKERT_5.name
            )
        )
    }

    var newQHi by remember { mutableStateOf("") }
    var newQEn by remember { mutableStateOf("") }
    var newDomain by remember { mutableStateOf(PsychometricDomain.PERSONALITY_EQ) }
    var newType by remember { mutableStateOf(PsychometricQuestionType.LIKERT_5) }
    var newReverse by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Psychology, contentDescription = null) },
        title = {
            Text(
                languageMode.pickInline("कस्टम प्रश्नावली निर्माता", "Custom Questionnaire Builder"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = titleHi,
                    onValueChange = { titleHi = it },
                    label = { Text("शीर्षक (हिन्दी)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_test_title_hi")
                )
                OutlinedTextField(
                    value = titleEn,
                    onValueChange = { titleEn = it },
                    label = { Text("Title (English)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_test_title_en")
                )
                OutlinedTextField(
                    value = descHi,
                    onValueChange = { descHi = it },
                    label = { Text("विवरण / Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL" to "All 6-12", "MIDDLE_6_8" to "6-8", "SECONDARY_9_12" to "9-12").forEach { (code, lbl) ->
                        FilterChip(
                            selected = wingTarget == code,
                            onClick = { wingTarget = code },
                            label = { Text(lbl) }
                        )
                    }
                }

                HorizontalDivider()
                Text(
                    "नया प्रश्न जोड़ें (${draftQuestions.size} प्रश्न जुड़े)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = newQHi,
                    onValueChange = { newQHi = it },
                    label = { Text("प्रश्न (हिन्दी)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newQEn,
                    onValueChange = { newQEn = it },
                    label = { Text("Question (English)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PsychometricQuestionType.entries.forEach { qType ->
                        FilterChip(
                            selected = newType == qType,
                            onClick = { newType = qType },
                            label = { Text(qType.name.replace("_", " ")) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = newReverse, onCheckedChange = { newReverse = it })
                    Text("Reverse Scored (विपरीत अंकन)", style = MaterialTheme.typography.bodySmall)
                }
                FilledTonalButton(
                    onClick = {
                        if (newQHi.isNotBlank() || newQEn.isNotBlank()) {
                            val nextNo = draftQuestions.size + 1
                            draftQuestions.add(
                                PsychometricQuestion(
                                    id = "CQ$nextNo",
                                    questionNo = nextNo,
                                    domain = newDomain.name,
                                    textHi = newQHi.trim().ifBlank { newQEn.trim() },
                                    textEn = newQEn.trim().ifBlank { newQHi.trim() },
                                    reverseScored = newReverse,
                                    questionType = newType.name,
                                    wingTarget = wingTarget
                                )
                            )
                            newQHi = ""
                            newQEn = ""
                            newReverse = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("प्रश्न सूची में जोड़ें (Add Question)")
                }

                draftQuestions.forEachIndexed { idx, q ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${idx + 1}. ${q.textHi.ifBlank { q.textEn }}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { draftQuestions.removeAt(idx) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove question", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val template = PsychometricTestTemplate(
                        id = "custom_${System.currentTimeMillis()}",
                        ownerId = ownerId,
                        titleHi = titleHi.trim().ifBlank { titleEn.trim().ifBlank { "कस्टम मनोवैज्ञानिक प्रश्नावली" } },
                        titleEn = titleEn.trim().ifBlank { titleHi.trim().ifBlank { "Custom Psychometric Questionnaire" } },
                        batteryType = PsychometricBatteryType.CUSTOM.name,
                        wingTarget = wingTarget,
                        descriptionHi = descHi.trim(),
                        descriptionEn = descHi.trim(),
                        builtIn = false,
                        active = true,
                        questions = draftQuestions.mapIndexed { idx, q -> q.copy(questionNo = idx + 1, id = "CQ${idx + 1}").toMap() },
                        createdByName = actorName
                    )
                    onSave(template)
                },
                enabled = draftQuestions.isNotEmpty() && (titleHi.isNotBlank() || titleEn.isNotBlank()),
                modifier = Modifier.testTag("save_custom_test_btn")
            ) {
                Text("सहेजें / Save Test")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("रद्द करें / Cancel")
            }
        }
    )
}
