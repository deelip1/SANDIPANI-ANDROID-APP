package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.unit.dp
import com.example.util.SectionCopyDirection
import com.example.util.SectionCopyMode
import com.example.util.SectionSetupCandidate

/**
 * Reusable dialog for copying/importing Questions, LO Codes, Max Marks, Weightage, and Rubric Setup
 * across sections of the EXACT SAME Session, Exam Type, Class, Subject, and Stream.
 * NEVER copies student marks, attendance, grades, or response rows.
 */
@Composable
fun SectionSetupCopyDialog(
    visible: Boolean,
    direction: SectionCopyDirection,
    contextHeaderLabel: String,
    activeSectionLabel: String,
    sourceSetupSummaryText: String,
    candidates: List<SectionSetupCandidate>,
    onConfirm: (selectedSections: List<String>, mode: SectionCopyMode) -> Unit,
    onDismiss: () -> Unit,
    preferredSection: String? = null
) {
    if (!visible) return

    var selectedSections by remember(visible, direction, activeSectionLabel, candidates, preferredSection) {
        mutableStateOf(
            if (direction == SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                val pref = preferredSection?.trim()?.uppercase()?.takeIf { p ->
                    candidates.any { it.section.equals(p, ignoreCase = true) }
                }
                if (pref != null) setOf(pref)
                else candidates.filter { !it.hasExistingSetup }.map { it.section }.toSet()
                    .ifEmpty { candidates.take(1).map { it.section }.toSet() }
            } else {
                val pref = preferredSection?.trim()?.uppercase()?.takeIf { p ->
                    candidates.any { it.section.equals(p, ignoreCase = true) }
                }
                if (pref != null) setOf(pref)
                else candidates.firstOrNull { it.hasExistingSetup }?.let { setOf(it.section) }
                    ?: candidates.take(1).map { it.section }.toSet()
            }
        )
    }
    var copyMode by remember(visible, direction) {
        mutableStateOf(SectionCopyMode.FILL_EMPTY_ONLY)
    }
    var acknowledgedMarksWarning by remember(visible, direction, copyMode, selectedSections) {
        mutableStateOf(false)
    }

    val selectedCandidateObjs = remember(candidates, selectedSections) {
        candidates.filter { it.section in selectedSections }
    }
    val affectedMarksTargetsCount = selectedCandidateObjs.count { it.hasExistingStudentMarks }
    val totalAffectedMarksCount = selectedCandidateObjs.sumOf { it.existingMarksCount }
    val requiresExplicitWarningConfirm =
        copyMode == SectionCopyMode.REPLACE_EXISTING && affectedMarksTargetsCount > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (direction == SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                    Icons.Default.ContentCopy
                } else {
                    Icons.Default.Download
                },
                contentDescription = direction.labelEn,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column {
                Text(
                    text = direction.labelHi,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = contextHeaderLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = if (direction == SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                                "स्रोत सेक्शन (Source): $activeSectionLabel"
                            } else {
                                "गंतव्य सेक्शन (Active Target): $activeSectionLabel"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = sourceSetupSummaryText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (candidates.isEmpty()) {
                    Text(
                        text = if (direction == SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                            "इस कक्षा-विषय (एवं संकाय) के लिए कोई अन्य सेक्शन उपलब्ध नहीं है।"
                        } else {
                            "इम्पोर्ट करने के लिए इस कक्षा-विषय के किसी अन्य सेक्शन में अभी सेटअप उपलब्ध नहीं है।"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    if (direction == SectionCopyDirection.PUSH_COPY_TO_OTHERS && candidates.size > 1) {
                        val allSelected = selectedSections.size == candidates.size
                        OutlinedButton(
                            onClick = {
                                selectedSections = if (allSelected) emptySet()
                                else candidates.map { it.section }.toSet()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("copy_select_all_sections_btn")
                        ) {
                            Text(
                                if (allSelected) "सभी चयन हटाएँ (Deselect All)"
                                else "सभी अन्य सेक्शन चुनें (${candidates.size}) • Select All"
                            )
                        }
                    }

                    Text(
                        text = if (direction == SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                            "लक्ष्य सेक्शन चुनें (Target Sections):"
                        } else {
                            "स्रोत सेक्शन चुनें (Import From):"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )

                    candidates.forEach { cand ->
                        val isChecked = cand.section in selectedSections
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isChecked) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            color = if (isChecked) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    selectedSections = if (direction == SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                                        if (isChecked) selectedSections - cand.section else selectedSections + cand.section
                                    } else {
                                        setOf(cand.section)
                                    }
                                }
                                .testTag("copy_candidate_section_${cand.section}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (direction == SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            selectedSections = if (checked) selectedSections + cand.section else selectedSections - cand.section
                                        }
                                    )
                                } else {
                                    RadioButton(
                                        selected = isChecked,
                                        onClick = { selectedSections = setOf(cand.section) }
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cand.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = cand.setupSummaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (cand.hasExistingStudentMarks) {
                                        Text(
                                            text = "⚠ ${cand.existingMarksCount} विद्यार्थी अंक/प्रविष्टियाँ दर्ज हैं",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFB45309),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "कॉपी मोड (Copy Behavior):",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    SectionCopyMode.entries.forEach { mode ->
                        val active = copyMode == mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { copyMode = mode }
                                .testTag("copy_mode_${mode.wireValue}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                RadioButton(
                                    selected = active,
                                    onClick = { copyMode = mode }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.labelHi,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = mode.descriptionHi,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Live Preview Summary Banner
                    if (selectedCandidateObjs.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ) {
                            val targetNames = selectedCandidateObjs.joinToString(", ") { it.section }
                            val previewText = if (direction == SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                                "पूर्वावलोकन: $sourceSetupSummaryText • $activeSectionLabel से सेक्शन [$targetNames] में कॉपी होगा (केवल संरचना/LO — कोई विद्यार्थी अंक कॉपी नहीं होंगे)।"
                            } else {
                                "पूर्वावलोकन: सेक्शन [$targetNames] से सेटअप $activeSectionLabel में इम्पोर्ट होगा (केवल संरचना/LO — कोई विद्यार्थी अंक कॉपी नहीं होंगे)।"
                            }
                            Text(
                                text = previewText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    // Existing student marks safety warning when replacing setup
                    if (requiresExplicitWarningConfirm) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFEF3C7),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B))
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "चेतावनी",
                                        tint = Color(0xFFB45309),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "चेतावनी: $affectedMarksTargetsCount लक्ष्य सेक्शन में $totalAffectedMarksCount विद्यार्थी अंक पहले से दर्ज हैं!",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF92400E)
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { acknowledgedMarksWarning = !acknowledgedMarksWarning }
                                ) {
                                    Checkbox(
                                        checked = acknowledgedMarksWarning,
                                        onCheckedChange = { acknowledgedMarksWarning = it }
                                    )
                                    Text(
                                        text = "मैं समझता/समझती हूँ — विद्यार्थियों के अंक सुरक्षित रखते हुए केवल परीक्षा सेटअप अपडेट करें।",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF78350F)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val canProceed = candidates.isNotEmpty() &&
                selectedSections.isNotEmpty() &&
                (!requiresExplicitWarningConfirm || acknowledgedMarksWarning)
            Button(
                onClick = { onConfirm(selectedSections.toList(), copyMode) },
                enabled = canProceed,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_section_copy_btn")
            ) {
                Text(
                    if (direction == SectionCopyDirection.PUSH_COPY_TO_OTHERS) {
                        "कॉपी लागू करें (${selectedSections.size})"
                    } else {
                        "इम्पोर्ट लागू करें"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("cancel_section_copy_btn")
            ) {
                Text("रद्द करें")
            }
        }
    )
}
