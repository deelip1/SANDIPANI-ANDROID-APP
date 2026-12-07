package com.example.ui.screens.lessonplan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.LessonPlanFormatMode
import com.example.data.model.LessonPlanRecord
import com.example.data.model.SyllabusVerificationStatus
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronGold

@Composable
internal fun LessonPlanPreviewAndEditPanel(
    plan: LessonPlanRecord?,
    isBusy: Boolean,
    canEditPlan: Boolean,
    onUpdateDraft: (LessonPlanRecord) -> Unit,
    onSavePlan: (LessonPlanRecord) -> Unit,
    onRegenerate: () -> Unit,
    onPrintPdf: (LessonPlanRecord, LessonPlanFormatMode) -> Unit,
    onDownloadPdf: (LessonPlanRecord, LessonPlanFormatMode) -> Unit,
    onSharePdf: (LessonPlanRecord, LessonPlanFormatMode) -> Unit,
    onDownloadDocx: (LessonPlanRecord, LessonPlanFormatMode) -> Unit,
    onShareDocx: (LessonPlanRecord, LessonPlanFormatMode) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current

    if (plan == null) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "अभी कोई पाठ योजना चयनित नहीं है",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "'1. नया प्लान' टैब से AI पाठ योजना तैयार करें या '3. सहेजे गए प्लान' टैब से अपनी पुरानी पाठ योजना चुनें।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    var viewFormat by remember(plan.id, plan.preferredFormat) { mutableStateOf(plan.preferredFormatEnum) }
    var isEditing by remember(plan.id) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Brief vs Detailed Format Switcher
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            LessonPlanFormatMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = viewFormat == mode,
                    onClick = { viewFormat = mode },
                    shape = SegmentedButtonDefaults.itemShape(index, LessonPlanFormatMode.entries.size),
                    modifier = Modifier.testTag("lp_preview_toggle_${mode.name}")
                ) {
                    Text(mode.labelHi, maxLines = 1)
                }
            }
        }

        // Syllabus Verification Badge / Disclaimer (Section 7)
        val isVerified = plan.verificationEnum != SyllabusVerificationStatus.TEACHER_VERIFY_REQUIRED
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isVerified) EmeraldPresent.copy(alpha = 0.12f) else Color(0xFFFFFBEB),
            border = BorderStroke(1.dp, if (isVerified) EmeraldPresent else SaffronGold),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isVerified) Icons.Default.Verified else Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = if (isVerified) EmeraldPresent else SaffronGold,
                    modifier = Modifier.size(18.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = plan.verificationEnum.badgeHi,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (plan.syllabusVerificationNote.isNotBlank()) {
                        Text(
                            text = plan.syllabusVerificationNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Primary Save / Edit / Regenerate / Copy Action Row
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (canEditPlan) {
                Button(
                    onClick = { onSavePlan(plan.copy(preferredFormat = viewFormat.name)) },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                    modifier = Modifier.weight(1.2f).heightIn(min = 48.dp).testTag("lp_save_plan_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (plan.id.isBlank()) "सेव करें" else "अपडेट करें", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = { isEditing = !isEditing },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("lp_edit_toggle_btn")
                ) {
                    Icon(if (isEditing) Icons.Default.Visibility else Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isEditing) "प्रीव्यू" else "संपादित करें", maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(plan.formatForClipboard(viewFormat)))
                    onShowMessage("पाठ योजना क्लिपबोर्ड पर कॉपी की गई।")
                },
                modifier = Modifier.weight(0.9f).heightIn(min = 48.dp).testTag("lp_copy_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "कॉपी करें", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("कॉपी", maxLines = 1)
            }
        }

        // Print, PDF, Word (.docx) & Regenerate Row
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { onPrintPdf(plan, viewFormat) },
                modifier = Modifier.weight(1f).heightIn(min = 46.dp).testTag("lp_print_btn")
            ) {
                Icon(Icons.Default.Print, contentDescription = "प्रिंट", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("प्रिंट", maxLines = 1)
            }
            OutlinedButton(
                onClick = { onDownloadPdf(plan, viewFormat) },
                modifier = Modifier.weight(1f).heightIn(min = 46.dp).testTag("lp_pdf_download_btn")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF डाउनलोड", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("PDF", maxLines = 1)
            }
            OutlinedButton(
                onClick = { onDownloadDocx(plan, viewFormat) },
                modifier = Modifier.weight(1f).heightIn(min = 46.dp).testTag("lp_docx_download_btn")
            ) {
                Icon(Icons.Default.Description, contentDescription = "Word डाउनलोड", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Word", maxLines = 1)
            }
            if (canEditPlan) {
                OutlinedButton(
                    onClick = onRegenerate,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp).testTag("lp_regenerate_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "पुनः बनाएं", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("पुनः", maxLines = 1)
                }
            }
        }

        // Share PDF / Share Word row
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilledTonalButton(
                onClick = { onSharePdf(plan, viewFormat) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("PDF शेयर करें", maxLines = 1)
            }
            FilledTonalButton(
                onClick = { onShareDocx(plan, viewFormat) },
                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Word (.docx) शेयर", maxLines = 1)
            }
        }

        if (isEditing && canEditPlan) {
            LessonPlanInlineEditor(plan = plan, formatMode = viewFormat, onChange = onUpdateDraft)
        } else if (viewFormat == LessonPlanFormatMode.BRIEF_DIARY) {
            TeacherDiaryPreviewCard(plan = plan)
        } else {
            DetailedLessonPlanPreviewCard(plan = plan)
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun TeacherDiaryPreviewCard(plan: LessonPlanRecord) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFDF5)),
        border = BorderStroke(1.5.dp, Color(0xFFD97706)),
        modifier = Modifier.fillMaxWidth().testTag("lp_brief_diary_preview_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(RoyalIndigo)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "शिक्षक दैनिक डायरी — संक्षिप्त प्रारूप",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFEF08A)
                )
                Text(
                    text = plan.schoolName,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Text(
                    text = "दिनांक: ${plan.teachingDateIso} • कक्षा ${plan.className}-${plan.section} • कालखंड: ${plan.periodNumber.ifBlank { "—" }} • ${plan.durationMinutes} मिनट",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE2E8F0)
                )
            }

            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DiaryFieldRow("1. विषय एवं पाठ", plan.diarySubjectAndLesson.ifBlank { "${plan.subjectName} — ${plan.chapterName} (${plan.topicName})" })
                DiaryFieldRow("2. अधिगम उद्देश्य", plan.diaryLearningObjective.ifBlank { plan.specificLearningOutcomes })
                DiaryFieldRow("3. पूर्व ज्ञान", plan.diaryPreviousKnowledge.ifBlank { plan.previousKnowledge })
                DiaryFieldRow("4. शिक्षण सामग्री (TLM)", plan.diaryTlm.ifBlank { plan.tlmMaterials })
                DiaryFieldRow("5. शिक्षण प्रक्रिया", plan.diaryTeachingProcess.ifBlank { plan.teachingProcessPresentation })
                DiaryFieldRow("6. गतिविधि", plan.diaryActivity.ifBlank { plan.teachingMethodAndActivities })
                DiaryFieldRow("7. मूल्यांकन", plan.diaryEvaluation.ifBlank { plan.oralQuestions.joinToString(" / ") })
                DiaryFieldRow("8. गृहकार्य", plan.diaryHomework.ifBlank { plan.homework }, showDivider = false)
            }
        }
    }
}

@Composable
private fun DetailedLessonPlanPreviewCard(plan: LessonPlanRecord) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, RoyalIndigo.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().testTag("lp_detailed_preview_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(RoyalIndigo)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "विस्तृत दैनिक पाठ योजना (19 बिंदु प्रारूप)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFEF08A)
                )
                Text(
                    text = "1. विद्यालय: ${plan.schoolName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White
                )
                Text(
                    text = "2. दिनांक: ${plan.teachingDateIso} | 3. कक्षा: ${plan.className}-${plan.section} | 4. विषय: ${plan.subjectName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE2E8F0)
                )
                Text(
                    text = "5. पाठ: ${plan.chapterName} | 6. शिक्षण विषय: ${plan.topicName} | 7. अवधि: ${plan.durationMinutes} मिनट",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE2E8F0)
                )
            }

            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DiaryFieldRow("8. सामान्य उद्देश्य", plan.generalObjectives)
                DiaryFieldRow("9. विशिष्ट अधिगम उद्देश्य (Learning Outcomes)", plan.specificLearningOutcomes)
                DiaryFieldRow("10. पूर्व ज्ञान की जाँच", plan.previousKnowledge)
                DiaryFieldRow("11. शिक्षण-अधिगम सामग्री (TLM)", plan.tlmMaterials)
                DiaryFieldRow("12. शिक्षण विधि एवं गतिविधियाँ", plan.teachingMethodAndActivities)
                DiaryFieldRow("13. शिक्षक की भूमिका", plan.teacherRole)
                DiaryFieldRow("14. विद्यार्थियों की सहभागिता", plan.studentParticipation)
                DiaryFieldRow(
                    "15. शिक्षण प्रक्रिया (प्रस्तावना, प्रस्तुतीकरण, व्याख्या, अभ्यास)",
                    buildString {
                        appendLine("• प्रस्तावना: ${plan.teachingProcessIntro}")
                        appendLine("• प्रस्तुतीकरण: ${plan.teachingProcessPresentation}")
                        appendLine("• व्याख्या: ${plan.teachingProcessExplanation}")
                        append("• अभ्यास: ${plan.teachingProcessPractice}")
                    }
                )
                DiaryFieldRow("16. श्यामपट्ट कार्य (Blackboard Work)", plan.blackboardWork)
                DiaryFieldRow(
                    "17. मौखिक एवं लिखित मूल्यांकन प्रश्न",
                    buildString {
                        if (plan.oralQuestions.isNotEmpty()) {
                            appendLine("मौखिक प्रश्न:")
                            plan.oralQuestions.forEachIndexed { idx, q -> appendLine("  ${idx + 1}. $q") }
                        }
                        if (plan.writtenQuestions.isNotEmpty()) {
                            appendLine("लिखित प्रश्न:")
                            plan.writtenQuestions.forEachIndexed { idx, q -> appendLine("  ${idx + 1}. $q") }
                        }
                        if (plan.applicationActivityQuestion.isNotBlank()) {
                            append("अनुप्रयोग / गतिविधि आधारित प्रश्न: ${plan.applicationActivityQuestion}")
                        }
                    }.trim()
                )
                DiaryFieldRow("18. गृहकार्य (Homework)", plan.homework)
                DiaryFieldRow("19. अपेक्षित अधिगम निष्पत्ति", plan.expectedLearningOutcome)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "विभेदित शिक्षण एवं उपचारात्मक सहयोग (Differentiated & Remedial Support)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigo
                        )
                        Text("• शीघ्र सीखने वाले विद्यार्थी: ${plan.fastLearnersTask.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                        Text("• अतिरिक्त सहयोग / उपचारात्मक कार्य: ${plan.remedialSupportTask.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                        Text("• विभिन्न अधिगम स्तर सुझाव: ${plan.multiLevelSupportNote.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryFieldRow(
    label: String,
    value: String,
    showDivider: Boolean = true
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = RoyalIndigo
        )
        Text(
            text = value.ifBlank { "—" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (showDivider) {
            Spacer(Modifier.height(4.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun LessonPlanInlineEditor(
    plan: LessonPlanRecord,
    formatMode: LessonPlanFormatMode,
    onChange: (LessonPlanRecord) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, SaffronGold),
        modifier = Modifier.fillMaxWidth().testTag("lp_inline_editor")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "पाठ योजना संपादन (Edit Mode)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = SaffronGold
            )
            OutlinedTextField(
                value = plan.chapterName,
                onValueChange = { onChange(plan.copy(chapterName = it)) },
                label = { Text("पाठ/अध्याय का नाम") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = plan.topicName,
                onValueChange = { onChange(plan.copy(topicName = it)) },
                label = { Text("आज का शिक्षण विषय") },
                modifier = Modifier.fillMaxWidth()
            )

            if (formatMode == LessonPlanFormatMode.BRIEF_DIARY) {
                EditField("1. विषय एवं पाठ", plan.diarySubjectAndLesson) { onChange(plan.copy(diarySubjectAndLesson = it)) }
                EditField("2. अधिगम उद्देश्य", plan.diaryLearningObjective) { onChange(plan.copy(diaryLearningObjective = it)) }
                EditField("3. पूर्व ज्ञान", plan.diaryPreviousKnowledge) { onChange(plan.copy(diaryPreviousKnowledge = it)) }
                EditField("4. शिक्षण सामग्री (TLM)", plan.diaryTlm) { onChange(plan.copy(diaryTlm = it)) }
                EditField("5. शिक्षण प्रक्रिया", plan.diaryTeachingProcess) { onChange(plan.copy(diaryTeachingProcess = it)) }
                EditField("6. गतिविधि", plan.diaryActivity) { onChange(plan.copy(diaryActivity = it)) }
                EditField("7. मूल्यांकन", plan.diaryEvaluation) { onChange(plan.copy(diaryEvaluation = it)) }
                EditField("8. गृहकार्य", plan.diaryHomework) { onChange(plan.copy(diaryHomework = it)) }
            } else {
                EditField("8. सामान्य उद्देश्य", plan.generalObjectives) { onChange(plan.copy(generalObjectives = it)) }
                EditField("9. विशिष्ट अधिगम उद्देश्य", plan.specificLearningOutcomes) { onChange(plan.copy(specificLearningOutcomes = it)) }
                EditField("10. पूर्व ज्ञान की जाँच", plan.previousKnowledge) { onChange(plan.copy(previousKnowledge = it)) }
                EditField("11. शिक्षण-अधिगम सामग्री (TLM)", plan.tlmMaterials) { onChange(plan.copy(tlmMaterials = it)) }
                EditField("12. शिक्षण विधि एवं गतिविधियाँ", plan.teachingMethodAndActivities) { onChange(plan.copy(teachingMethodAndActivities = it)) }
                EditField("13. शिक्षक की भूमिका", plan.teacherRole) { onChange(plan.copy(teacherRole = it)) }
                EditField("14. विद्यार्थियों की सहभागिता", plan.studentParticipation) { onChange(plan.copy(studentParticipation = it)) }
                EditField("15a. प्रस्तावना", plan.teachingProcessIntro) { onChange(plan.copy(teachingProcessIntro = it)) }
                EditField("15b. प्रस्तुतीकरण", plan.teachingProcessPresentation) { onChange(plan.copy(teachingProcessPresentation = it)) }
                EditField("15c. व्याख्या", plan.teachingProcessExplanation) { onChange(plan.copy(teachingProcessExplanation = it)) }
                EditField("15d. अभ्यास", plan.teachingProcessPractice) { onChange(plan.copy(teachingProcessPractice = it)) }
                EditField("16. श्यामपट्ट कार्य", plan.blackboardWork) { onChange(plan.copy(blackboardWork = it)) }
                EditField("17a. मौखिक प्रश्न (प्रति पंक्ति एक)", plan.oralQuestions.joinToString("\n")) { txt ->
                    onChange(plan.copy(oralQuestions = txt.lines().map { it.trim() }.filter { it.isNotBlank() }))
                }
                EditField("17b. लिखित प्रश्न (प्रति पंक्ति एक)", plan.writtenQuestions.joinToString("\n")) { txt ->
                    onChange(plan.copy(writtenQuestions = txt.lines().map { it.trim() }.filter { it.isNotBlank() }))
                }
                EditField("17c. अनुप्रयोग / गतिविधि प्रश्न", plan.applicationActivityQuestion) { onChange(plan.copy(applicationActivityQuestion = it)) }
                EditField("18. गृहकार्य", plan.homework) { onChange(plan.copy(homework = it)) }
                EditField("19. अपेक्षित अधिगम निष्पत्ति", plan.expectedLearningOutcome) { onChange(plan.copy(expectedLearningOutcome = it)) }
                EditField("शीघ्र सीखने वाले विद्यार्थी", plan.fastLearnersTask) { onChange(plan.copy(fastLearnersTask = it)) }
                EditField("उपचारात्मक सहयोग", plan.remedialSupportTask) { onChange(plan.copy(remedialSupportTask = it)) }
                EditField("बहु-स्तरीय कक्षा सुझाव", plan.multiLevelSupportNote) { onChange(plan.copy(multiLevelSupportNote = it)) }
            }
        }
    }
}

@Composable
private fun EditField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth()
    )
}
