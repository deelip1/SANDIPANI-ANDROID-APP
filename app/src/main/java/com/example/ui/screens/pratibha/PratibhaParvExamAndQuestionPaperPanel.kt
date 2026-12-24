package com.example.ui.screens.pratibha

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import com.example.data.model.PRATIBHA_PARV_CLASSES
import com.example.data.model.PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvExamStatus
import com.example.data.model.PratibhaParvGradeBand
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.Student
import com.example.data.model.formatPratibhaNumber
import com.example.ui.components.ArchivedExamDisplayRow
import com.example.ui.components.ArchivedExamsSectionCard
import com.example.ui.components.SectionSetupCopyDialog
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.util.ExamSectionCopyEngine
import com.example.util.ResolvedExamAccess
import com.example.util.SectionCopyDirection
import com.example.util.SectionCopyMode
import com.example.util.UnifiedTeacherRecord

/**
 * Tab 2: Pratibha Parv Exam Configuration & Subject-Wise 26-Question Paper + Grade Bands Setup.
 */
@Composable
fun PratibhaParvExamAndQuestionPaperPanel(
    academicSession: String,
    isPrincipalOrAdmin: Boolean,
    isSuperAdmin: Boolean,
    sections: List<String>,
    allStudents: List<Student>,
    teachers: List<UnifiedTeacherRecord>,
    exams: List<PratibhaParvExam>,
    learningOutcomes: List<PratibhaParvLearningOutcome>,
    selectedExamId: String?,
    onSelectExam: (String) -> Unit,
    onSaveExam: (PratibhaParvExam) -> Unit,
    onDeleteExam: (String) -> Unit,
    onOpenMarksForExam: (String) -> Unit,
    onOpenAiPaperScannerForExam: (String) -> Unit,
    resolvedAccess: ResolvedExamAccess? = null,
    allSheets: List<PratibhaParvSheet> = emptyList(),
    onCopyExamSetup: (
        activeExam: PratibhaParvExam,
        targetOrSourceSections: List<String>,
        mode: SectionCopyMode,
        direction: SectionCopyDirection,
        onCompleted: () -> Unit
    ) -> Unit = { _, _, _, _, _ -> },
    pendingImportExamId: String? = null,
    onConsumePendingImport: () -> Unit = {},
    pendingEditExamId: String? = null,
    onConsumePendingEdit: () -> Unit = {},
    canDeleteExam: Boolean = isPrincipalOrAdmin,
    archivedExams: List<PratibhaParvExam> = emptyList(),
    onRequestDeleteExam: (PratibhaParvExam) -> Unit = { onDeleteExam(it.id) },
    onRestoreExam: (PratibhaParvExam) -> Unit = {},
    onRequestPermanentDeleteExam: (PratibhaParvExam) -> Unit = {}
) {
    var editingExam by remember { mutableStateOf<PratibhaParvExam?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var copyDialogState by remember { mutableStateOf<Triple<PratibhaParvExam, SectionCopyDirection, String?>?>(null) }

    androidx.compose.runtime.LaunchedEffect(pendingImportExamId, exams) {
        if (!pendingImportExamId.isNullOrBlank()) {
            exams.firstOrNull { it.id == pendingImportExamId }?.let { target ->
                copyDialogState = Triple(target, SectionCopyDirection.PULL_IMPORT_FROM_SECTION, null)
            }
            onConsumePendingImport()
        }
    }
    androidx.compose.runtime.LaunchedEffect(pendingEditExamId, exams) {
        if (!pendingEditExamId.isNullOrBlank()) {
            exams.firstOrNull { it.id == pendingEditExamId }?.let { target ->
                editingExam = target
            }
            onConsumePendingEdit()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = RoyalIndigoContainer.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "प्रतिभा पर्व (अर्धवार्षिक परीक्षा) — कक्षा 3 से 8",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = RoyalIndigo
                    )
                    Text(
                        "डिफ़ॉल्ट प्रारूप: 26 प्रश्न, कुल 60 पूर्णांक (प्र. 1–10: 1 अंक, प्र. 11–16: 2 अंक, प्र. 17–22: 3 अंक, प्र. 23–26: 5 अंक)। हर कक्षा व विषय का प्रश्नपत्र, LO मैपिंग व ग्रेड सीमा पृथक रूप से कॉन्फ़िगर की जा सकती है।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isPrincipalOrAdmin) {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("pratibha_create_exam_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("नई प्रतिभा पर्व विषय परीक्षा बनाएं")
                        }
                    }
                }
            }
        }

        if (exams.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = RoyalIndigo, modifier = Modifier.size(36.dp))
                        Text("अभी कोई प्रतिभा पर्व परीक्षा कॉन्फ़िगर नहीं है", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (isPrincipalOrAdmin) "ऊपर दिए बटन से कक्षा 3–8 के लिए विषयवार प्रतिभा पर्व प्रश्नपत्र बनाएँ।"
                            else "कृपया प्राचार्य / एडमिन से कक्षा 3–8 के विषय प्रश्नपत्र कॉन्फ़िगर करने का अनुरोध करें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(exams, key = { it.id }) { exam ->
                val isSelected = exam.id == selectedExamId
                val enrolled = allStudents.count {
                    it.className.trim().equals(exam.className.trim(), ignoreCase = true) &&
                        it.section.trim().equals(exam.section.trim(), ignoreCase = true)
                }
                val mappedLoCount = exam.effectiveQuestions.count { it.hasMappedLo }

                Card(
                    onClick = { onSelectExam(exam.id) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) RoyalIndigo else MaterialTheme.colorScheme.outlineVariant
                    ),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) RoyalIndigoContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "कक्षा ${exam.className}-${exam.section} • ${exam.subjectName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${exam.examName} (${exam.examYear}) • सत्र ${exam.academicSession}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (exam.statusEnum == PratibhaParvExamStatus.LOCKED) CrimsonAbsent.copy(alpha = 0.14f)
                                else EmeraldPresent.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (exam.statusEnum == PratibhaParvExamStatus.LOCKED) {
                                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = CrimsonAbsent)
                                    }
                                    Text(
                                        exam.statusEnum.labelHi,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (exam.statusEnum == PratibhaParvExamStatus.LOCKED) CrimsonAbsent else EmeraldPresent
                                    )
                                }
                            }
                        }

                        Text(
                            "विषय शिक्षक: ${exam.teacherName.ifBlank { "अनिर्दिष्ट" }} | दर्ज विद्यार्थी: $enrolled | प्रश्न: ${exam.effectiveQuestions.size} | पूर्णांक: ${formatPratibhaNumber(exam.computedMaxMarks)} | LO मैप्ड: $mappedLoCount/${exam.effectiveQuestions.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val canEditThisExamSetup = isPrincipalOrAdmin ||
                            (resolvedAccess?.canEditMarksOrSetup(exam.className, exam.section, exam.subjectName) == true)
                        val normalizedAllSections = remember(sections, allStudents, exam.className) {
                            (sections + allStudents.filter {
                                it.className.trim().equals(exam.className.trim(), ignoreCase = true)
                            }.map { it.section.ifBlank { "A" } })
                                .map { it.trim().ifBlank { "A" }.uppercase() }
                                .distinct()
                                .sorted()
                        }
                        val teacherAllowedSecsForSub = remember(resolvedAccess, exam, normalizedAllSections) {
                            if (resolvedAccess == null || resolvedAccess.hasSchoolWideAccess) {
                                normalizedAllSections
                            } else {
                                resolvedAccess.sectionsForClassAndSubject(exam.className, exam.subjectName)
                            }
                        }

                        // Subtle one-click hint chip when this section has 0 mapped LOs while another
                        // section of the same Class + Subject already has mapped LOs (e.g. 7-A -> 7-D).
                        val donorExamWithLos = remember(exam, exams, mappedLoCount) {
                            if (mappedLoCount > 0) null
                            else exams.filter { other ->
                                other.id != exam.id &&
                                    other.examYear == exam.examYear &&
                                    ExamSectionCopyEngine.academicSessionsMatch(other.academicSession, exam.academicSession) &&
                                    other.className.trim().equals(exam.className.trim(), ignoreCase = true) &&
                                    !other.section.trim().equals(exam.section.trim(), ignoreCase = true) &&
                                    com.example.util.ExamTeacherAccessResolver.subjectsMatch(other.subjectName, exam.subjectName) &&
                                    other.effectiveQuestions.any { it.hasMappedLo }
                            }.maxByOrNull { donor ->
                                donor.effectiveQuestions.count { it.hasMappedLo }
                            }
                        }
                        if (donorExamWithLos != null && canEditThisExamSetup &&
                            (exam.statusEnum != PratibhaParvExamStatus.LOCKED || isSuperAdmin)
                        ) {
                            val donorLoCount = donorExamWithLos.effectiveQuestions.count { it.hasMappedLo }
                            Surface(
                                onClick = {
                                    copyDialogState = Triple(
                                        exam,
                                        SectionCopyDirection.PULL_IMPORT_FROM_SECTION,
                                        donorExamWithLos.section.trim().uppercase()
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = RoyalIndigoContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("pratibha_lo_hint_chip_${exam.className}_${exam.section}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = null,
                                        tint = RoyalIndigo,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        "${donorExamWithLos.className}-${donorExamWithLos.section} से LO उपलब्ध ($donorLoCount/${donorExamWithLos.effectiveQuestions.size}) — कॉपी करें",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = RoyalIndigo
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    onSelectExam(exam.id)
                                    onOpenMarksForExam(exam.id)
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("अंक पत्रक खोलें", style = MaterialTheme.typography.labelMedium)
                            }
                            if (canEditThisExamSetup && (exam.statusEnum != PratibhaParvExamStatus.LOCKED || isSuperAdmin)) {
                                OutlinedButton(
                                    onClick = { editingExam = exam },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("प्रश्नपत्र / LO", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (canEditThisExamSetup && (exam.statusEnum != PratibhaParvExamStatus.LOCKED || isSuperAdmin)) {
                                OutlinedButton(
                                    onClick = {
                                        onSelectExam(exam.id)
                                        onOpenAiPaperScannerForExam(exam.id)
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp), tint = RoyalIndigo)
                                    Spacer(Modifier.width(4.dp))
                                    Text("AI स्कैन", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (canDeleteExam && (exam.statusEnum != PratibhaParvExamStatus.LOCKED || isSuperAdmin)) {
                                IconButton(
                                    onClick = { onRequestDeleteExam(exam) },
                                    modifier = Modifier.testTag("pratibha_delete_exam_${exam.id}")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "परीक्षा हटाएँ / आर्काइव करें", tint = CrimsonAbsent)
                                }
                            }
                        }

                        if (canEditThisExamSetup && teacherAllowedSecsForSub.size >= 2 &&
                            (exam.statusEnum != PratibhaParvExamStatus.LOCKED || isSuperAdmin)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { copyDialogState = Triple(exam, SectionCopyDirection.PUSH_COPY_TO_OTHERS, null) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("pratibha_copy_sections_btn_${exam.className}_${exam.section}"),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "अन्य सेक्शनों में कॉपी करें", modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("अन्य सेक्शन में कॉपी", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { copyDialogState = Triple(exam, SectionCopyDirection.PULL_IMPORT_FROM_SECTION, null) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("pratibha_import_section_btn_${exam.className}_${exam.section}"),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = "अन्य सेक्शन से इम्पोर्ट करें", modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("अन्य सेक्शन से इम्पोर्ट", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (archivedExams.isNotEmpty() && canDeleteExam) {
            item(key = "archived_pratibha_exams_section") {
                val archivedRows = remember(archivedExams) {
                    archivedExams.map { ex ->
                        ArchivedExamDisplayRow(
                            item = ex,
                            id = ex.id,
                            title = "कक्षा ${ex.className}-${ex.section} • ${ex.subjectName}",
                            subtitle = "${ex.examName} (${ex.examYear}) • प्रश्न ${ex.effectiveQuestions.size}",
                            deletedByName = ex.deletedByName,
                            deleteReason = ex.deleteReason
                        )
                    }
                }
                ArchivedExamsSectionCard(
                    archivedItems = archivedRows,
                    canRestore = canDeleteExam,
                    isSuperAdmin = isSuperAdmin,
                    onRestore = onRestoreExam,
                    onRequestPermanentDelete = onRequestPermanentDeleteExam
                )
            }
        }
    }

    if (showCreateDialog) {
        PratibhaParvExamEditorDialog(
            initialExam = PratibhaParvExam(
                academicSession = academicSession.ifBlank { "2026-27" },
                examYear = 2026,
                examName = "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)",
                className = "6",
                section = sections.firstOrNull() ?: "A",
                subjectName = PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS["6"]?.firstOrNull() ?: "गणित (Mathematics)",
                questions = PratibhaParvQuestionItem.default26Questions(),
                gradeBands = PratibhaParvGradeBand.default60MarkBands()
            ),
            sections = sections.ifEmpty { listOf("A", "B", "C", "D", "E") },
            allStudents = allStudents,
            teachers = teachers,
            learningOutcomes = learningOutcomes,
            onDismiss = { showCreateDialog = false },
            onSave = {
                onSaveExam(it)
                showCreateDialog = false
            }
        )
    }

    editingExam?.let { current ->
        PratibhaParvExamEditorDialog(
            initialExam = current,
            sections = sections.ifEmpty { listOf("A", "B", "C", "D", "E") },
            allStudents = allStudents,
            teachers = teachers,
            learningOutcomes = learningOutcomes,
            onDismiss = { editingExam = null },
            onSave = {
                onSaveExam(it)
                editingExam = null
            }
        )
    }

    copyDialogState?.let { (sourceExam, direction, preferredSec) ->
        val classSections = remember(sections, allStudents, sourceExam) {
            (sections + allStudents.filter {
                it.className.trim().equals(sourceExam.className.trim(), ignoreCase = true)
            }.map { it.section.ifBlank { "A" } })
                .map { it.trim().ifBlank { "A" }.uppercase() }
                .distinct()
                .sorted()
        }
        val allowedSet = remember(resolvedAccess, sourceExam, direction) {
            if (direction == SectionCopyDirection.PULL_IMPORT_FROM_SECTION ||
                resolvedAccess == null ||
                resolvedAccess.hasSchoolWideAccess
            ) {
                null
            } else {
                resolvedAccess.sectionsForClassAndSubject(sourceExam.className, sourceExam.subjectName).toSet()
            }
        }
        val candidates = remember(sourceExam, classSections, exams, allSheets, direction, allowedSet) {
            ExamSectionCopyEngine.buildPratibhaCopyCandidates(
                sourceExam = sourceExam,
                availableSections = classSections,
                allExams = exams,
                allSheets = allSheets,
                direction = direction,
                allowedTargetSections = allowedSet
            )
        }
        SectionSetupCopyDialog(
            visible = true,
            direction = direction,
            contextHeaderLabel = "प्रतिभा पर्व (${sourceExam.academicSession}) • कक्षा ${sourceExam.className} • ${sourceExam.subjectName}",
            activeSectionLabel = "कक्षा ${sourceExam.className}-${sourceExam.section}",
            sourceSetupSummaryText = "${sourceExam.effectiveQuestions.size} प्रश्न • ${sourceExam.effectiveQuestions.count { it.hasMappedLo }} LO मैप • पूर्णांक ${formatPratibhaNumber(sourceExam.computedMaxMarks)}",
            candidates = candidates,
            preferredSection = preferredSec,
            onConfirm = { chosenSections, mode ->
                onCopyExamSetup(sourceExam, chosenSections, mode, direction) {
                    copyDialogState = null
                }
            },
            onDismiss = { copyDialogState = null }
        )
    }
}

@Composable
private fun PratibhaParvExamEditorDialog(
    initialExam: PratibhaParvExam,
    sections: List<String>,
    allStudents: List<Student>,
    teachers: List<UnifiedTeacherRecord>,
    learningOutcomes: List<PratibhaParvLearningOutcome>,
    onDismiss: () -> Unit,
    onSave: (PratibhaParvExam) -> Unit
) {
    var sessionText by remember { mutableStateOf(initialExam.academicSession) }
    var examYearText by remember { mutableStateOf(initialExam.examYear.toString()) }
    var examName by remember { mutableStateOf(initialExam.examName) }
    var selectedClass by remember { mutableStateOf(initialExam.className.takeIf { it in PRATIBHA_PARV_CLASSES } ?: "6") }
    var selectedSection by remember { mutableStateOf(initialExam.section.ifBlank { sections.firstOrNull() ?: "A" }) }
    var subjectName by remember { mutableStateOf(initialExam.subjectName) }
    var examDateIso by remember { mutableStateOf(initialExam.examDateIso) }
    var teacherUid by remember { mutableStateOf(initialExam.teacherUid) }
    var teacherName by remember { mutableStateOf(initialExam.teacherName) }
    var allowDecimals by remember { mutableStateOf(initialExam.allowDecimalMarks) }
    var questions by remember { mutableStateOf(initialExam.effectiveQuestions) }
    var gradeBands by remember { mutableStateOf(initialExam.effectiveGradeBands) }
    var showTeacherMenu by remember { mutableStateOf(false) }
    var activeEditorTab by remember { mutableStateOf(0) } // 0=Exam Info, 1=Questions & LO, 2=Grade Bands

    val enrolledForSelection = remember(allStudents, selectedClass, selectedSection) {
        allStudents.count {
            it.className.trim().equals(selectedClass, ignoreCase = true) &&
                it.section.trim().equals(selectedSection, ignoreCase = true)
        }
    }
    val classLos = remember(learningOutcomes, selectedClass, subjectName) {
        learningOutcomes.filter {
            it.className.trim() == selectedClass &&
                (subjectName.isBlank() || it.subjectName.equals(subjectName, ignoreCase = true) ||
                    it.subjectName.contains(subjectName.substringBefore("(").trim(), ignoreCase = true))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialExam.id.isBlank()) "नई प्रतिभा पर्व परीक्षा व प्रश्नपत्र" else "प्रतिभा पर्व प्रश्नपत्र संपादन",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = activeEditorTab == 0, onClick = { activeEditorTab = 0 }, label = { Text("1. परीक्षा विवरण") })
                    }
                    item {
                        FilterChip(
                            selected = activeEditorTab == 1,
                            onClick = { activeEditorTab = 1 },
                            label = { Text("2. प्रश्न (${questions.size}) • ${formatPratibhaNumber(questions.sumOf { it.maxMarks })} अंक") }
                        )
                    }
                    item {
                        FilterChip(selected = activeEditorTab == 2, onClick = { activeEditorTab = 2 }, label = { Text("3. ग्रेड सीमा") })
                    }
                }
                HorizontalDivider()

                when (activeEditorTab) {
                    0 -> {
                        LazyColumn(
                            modifier = Modifier.height(340.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = sessionText,
                                        onValueChange = { sessionText = it },
                                        label = { Text("शैक्षणिक सत्र") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = examYearText,
                                        onValueChange = { examYearText = it.filter(Char::isDigit).take(4) },
                                        label = { Text("परीक्षा वर्ष") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(0.8f)
                                    )
                                }
                            }
                            item {
                                OutlinedTextField(
                                    value = examName,
                                    onValueChange = { examName = it },
                                    label = { Text("परीक्षा का नाम") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            item {
                                Text("कक्षा चुनें (कक्षा 3 से 8)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(PRATIBHA_PARV_CLASSES) { cls ->
                                        FilterChip(
                                            selected = selectedClass == cls,
                                            onClick = {
                                                selectedClass = cls
                                                val defaultSubs = PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS[cls].orEmpty()
                                                if (subjectName.isBlank() || subjectName !in defaultSubs) {
                                                    subjectName = defaultSubs.firstOrNull().orEmpty()
                                                }
                                            },
                                            label = { Text("कक्षा $cls") }
                                        )
                                    }
                                }
                            }
                            item {
                                Text("सेक्शन चुनें (दर्ज विद्यार्थी: $enrolledForSelection)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(sections) { sec ->
                                        FilterChip(
                                            selected = selectedSection.equals(sec, ignoreCase = true),
                                            onClick = { selectedSection = sec },
                                            label = { Text("सेक्शन $sec") }
                                        )
                                    }
                                }
                            }
                            item {
                                Text("विषय चुनें", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                val subChoices = PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS[selectedClass].orEmpty()
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(subChoices) { sub ->
                                        FilterChip(
                                            selected = subjectName.equals(sub, ignoreCase = true),
                                            onClick = { subjectName = sub },
                                            label = { Text(sub) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = subjectName,
                                    onValueChange = { subjectName = it },
                                    label = { Text("विषय नाम (कस्टम संभव)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = teacherName,
                                        onValueChange = { teacherName = it },
                                        label = { Text("विषय शिक्षक") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(onClick = { showTeacherMenu = true }) {
                                        Text("चुनें")
                                        DropdownMenu(expanded = showTeacherMenu, onDismissRequest = { showTeacherMenu = false }) {
                                            teachers.forEach { t ->
                                                DropdownMenuItem(
                                                    text = { Text("${t.fullName} (${t.role.hindiLabel})") },
                                                    onClick = {
                                                        teacherName = t.fullName
                                                        teacherUid = t.authUid.ifBlank { t.staffId }
                                                        showTeacherMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                OutlinedTextField(
                                    value = examDateIso,
                                    onValueChange = { examDateIso = it },
                                    label = { Text("परीक्षा दिनांक (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("दशमलव अंक (जैसे 1.5) अनुमत करें", style = MaterialTheme.typography.bodySmall)
                                    Switch(checked = allowDecimals, onCheckedChange = { allowDecimals = it })
                                }
                            }
                        }
                    }

                    1 -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "कुल प्रश्न: ${questions.size} | पूर्णांक: ${formatPratibhaNumber(questions.sumOf { it.maxMarks })}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = RoyalIndigo
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { questions = PratibhaParvQuestionItem.default26Questions() }) {
                                        Text("26/60 रीसेट", style = MaterialTheme.typography.labelSmall)
                                    }
                                    TextButton(onClick = {
                                        val nextNo = (questions.maxOfOrNull { it.questionNumber } ?: 0) + 1
                                        if (questions.size < 60) {
                                            questions = questions + PratibhaParvQuestionItem(questionNumber = nextNo, maxMarks = 1.0)
                                        }
                                    }) {
                                        Text("+ प्रश्न", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            LazyColumn(
                                modifier = Modifier.height(310.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(questions, key = { it.questionNumber }) { qItem ->
                                    var loMenuExpanded by remember { mutableStateOf(false) }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    "प्र. ${qItem.questionNumber}",
                                                    fontWeight = FontWeight.Bold,
                                                    color = RoyalIndigo,
                                                    modifier = Modifier.width(42.dp)
                                                )
                                                OutlinedTextField(
                                                    value = formatPratibhaNumber(qItem.maxMarks),
                                                    onValueChange = { txt ->
                                                        val v = txt.toDoubleOrNull()?.coerceIn(0.5, 50.0)
                                                        if (v != null) {
                                                            questions = questions.map {
                                                                if (it.questionNumber == qItem.questionNumber) it.copy(maxMarks = v) else it
                                                            }
                                                        }
                                                    },
                                                    label = { Text("अंक") },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    modifier = Modifier.width(72.dp)
                                                )
                                                OutlinedTextField(
                                                    value = qItem.loCode,
                                                    onValueChange = { txt ->
                                                        questions = questions.map {
                                                            if (it.questionNumber == qItem.questionNumber) it.copy(loCode = txt) else it
                                                        }
                                                    },
                                                    label = { Text("LO कोड") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (classLos.isNotEmpty()) {
                                                    TextButton(onClick = { loMenuExpanded = true }) {
                                                        Text("LO चुनें", style = MaterialTheme.typography.labelSmall)
                                                        DropdownMenu(expanded = loMenuExpanded, onDismissRequest = { loMenuExpanded = false }) {
                                                            classLos.forEach { lo ->
                                                                DropdownMenuItem(
                                                                    text = { Text(lo.displayTitle, maxLines = 2) },
                                                                    onClick = {
                                                                        questions = questions.map {
                                                                            if (it.questionNumber == qItem.questionNumber) {
                                                                                it.copy(
                                                                                    loId = lo.id,
                                                                                    loCode = lo.loCode,
                                                                                    loDescriptionHi = lo.descriptionHi,
                                                                                    loDescriptionEn = lo.descriptionEn
                                                                                )
                                                                            } else it
                                                                        }
                                                                        loMenuExpanded = false
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                if (questions.size > 1) {
                                                    IconButton(
                                                        onClick = {
                                                            questions = questions
                                                                .filterNot { it.questionNumber == qItem.questionNumber }
                                                                .mapIndexed { idx, item -> item.copy(questionNumber = idx + 1) }
                                                        },
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Icon(Icons.Default.Delete, contentDescription = "प्रश्न हटाएँ", tint = CrimsonAbsent, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                            OutlinedTextField(
                                                value = qItem.questionText,
                                                onValueChange = { txt ->
                                                    questions = questions.map {
                                                        if (it.questionNumber == qItem.questionNumber) it.copy(questionText = txt) else it
                                                    }
                                                },
                                                label = { Text("प्रश्न पाठ / विवरण (वैकल्पिक)") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            OutlinedTextField(
                                                value = qItem.loDescriptionHi,
                                                onValueChange = { txt ->
                                                    questions = questions.map {
                                                        if (it.questionNumber == qItem.questionNumber) it.copy(loDescriptionHi = txt) else it
                                                    }
                                                },
                                                label = { Text("अधिगम प्रतिफल विवरण (हिंदी / English)") },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.height(340.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("प्राप्तांक आधारित ग्रेड सीमाएँ", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    TextButton(onClick = { gradeBands = PratibhaParvGradeBand.default60MarkBands() }) {
                                        Text("मूल 60-अंक रीसेट")
                                    }
                                }
                            }
                            items(gradeBands.indices.toList()) { idx ->
                                val band = gradeBands[idx]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(band.grade, fontWeight = FontWeight.Bold, modifier = Modifier.width(30.dp), color = RoyalIndigo)
                                    OutlinedTextField(
                                        value = band.percentLabelHi,
                                        onValueChange = { txt ->
                                            gradeBands = gradeBands.toMutableList().apply { this[idx] = band.copy(percentLabelHi = txt) }
                                        },
                                        label = { Text("प्रतिशत लेबल") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.2f)
                                    )
                                    OutlinedTextField(
                                        value = formatPratibhaNumber(band.minMarks),
                                        onValueChange = { txt ->
                                            txt.toDoubleOrNull()?.let { v ->
                                                gradeBands = gradeBands.toMutableList().apply { this[idx] = band.copy(minMarks = v) }
                                            }
                                        },
                                        label = { Text("न्यून.") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(0.7f)
                                    )
                                    OutlinedTextField(
                                        value = formatPratibhaNumber(band.maxMarks),
                                        onValueChange = { txt ->
                                            txt.toDoubleOrNull()?.let { v ->
                                                gradeBands = gradeBands.toMutableList().apply { this[idx] = band.copy(maxMarks = v) }
                                            }
                                        },
                                        label = { Text("अधिक.") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(0.7f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanSub = subjectName.trim().ifBlank { "गणित (Mathematics)" }
                    val year = examYearText.toIntOrNull()?.coerceIn(2020, 2100) ?: 2026
                    onSave(
                        initialExam.copy(
                            academicSession = sessionText.trim().ifBlank { "2026-27" },
                            examYear = year,
                            examName = examName.trim().ifBlank { "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)" },
                            className = selectedClass,
                            section = selectedSection.trim().uppercase(),
                            subjectName = cleanSub,
                            examDateIso = examDateIso.trim(),
                            teacherUid = teacherUid.trim(),
                            teacherName = teacherName.trim(),
                            allowDecimalMarks = allowDecimals,
                            totalEnrolledCount = enrolledForSelection,
                            totalMaxMarks = questions.sumOf { it.maxMarks },
                            questions = questions,
                            gradeBands = gradeBands
                        )
                    )
                },
                modifier = Modifier.testTag("pratibha_save_exam_confirm_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("सहेजें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}
