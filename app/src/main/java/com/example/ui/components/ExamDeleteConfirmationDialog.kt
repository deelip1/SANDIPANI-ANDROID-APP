package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.util.SafeExamDeleteTarget

/**
 * Confirmation modal shown before deleting or soft-archiving any Exam / Assessment Setup.
 *
 * - Pre-checks marks count using server aggregation (`getCountFromServer`) without reading docs.
 * - Defaults strictly to **Soft Delete / Archive** (`isDeleted = true`) so Admins can restore later.
 * - Restricts **Permanent Hard Delete** strictly to Super Admin with double confirmation
 *   requiring exact typed word `"DELETE"`.
 */
@Composable
fun ExamDeleteConfirmationDialog(
    target: SafeExamDeleteTarget,
    isLoadingMarksCount: Boolean,
    isSuperAdmin: Boolean,
    isBusy: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmSoftArchive: (reason: String) -> Unit,
    onConfirmPermanentDelete: (reason: String) -> Unit
) {
    var reasonText by rememberSaveable(target.id) { mutableStateOf("") }
    var showDangerZone by rememberSaveable(target.id) { mutableStateOf(false) }
    var confirmKeyword by rememberSaveable(target.id) { mutableStateOf("") }

    val canPermanentDelete = isSuperAdmin && confirmKeyword.trim() == "DELETE"

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(
                imageVector = if (target.marksCount > 0) Icons.Default.WarningAmber else Icons.Default.Archive,
                contentDescription = "परीक्षा आर्काइव या हटाएँ",
                tint = if (target.marksCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "परीक्षा रिकॉर्ड हटाएँ / आर्काइव करें",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = target.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (target.subtitle.isNotBlank()) {
                            Text(
                                text = target.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (target.questionOrLoCount > 0) {
                            Text(
                                text = "संरचना: ${target.questionOrLoCount} प्रश्न / दक्षता मैपिंग दर्ज",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (isLoadingMarksCount) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "सर्वर पर छात्र अंकों की जाँच हो रही है...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (target.marksCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_delete_marks_warning")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "चेतावनी",
                                tint = MaterialTheme.colorScheme.error
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "इस परीक्षा में ${target.marksCount} छात्रों के अंक दर्ज हैं",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "सुरक्षा हेतु डिफ़ॉल्ट रूप से केवल सॉफ्ट डिलीट / आर्काइव किया जाएगा ताकि अंक व रिपोर्ट सुरक्षित रहें और Admin बाद में रिस्टोर कर सकें।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "डिफ़ॉल्ट रूप से परीक्षा को आर्काइव (Soft Delete) किया जाएगा। Admin आवश्यकता होने पर इसे 'आर्काइव परीक्षाएँ' से 1-टैप में रिस्टोर कर सकते हैं।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it.take(300) },
                    label = { Text("कारण / टिप्पणी (वैकल्पिक)") },
                    placeholder = { Text("उदा. डुप्लीकेट सेक्शन या सत्र अपडेट") },
                    singleLine = true,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exam_delete_reason_input")
                )

                if (isSuperAdmin && !target.isCurrentlyArchived) {
                    HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isBusy) { showDangerZone = !showDangerZone }
                            .padding(vertical = 4.dp)
                            .testTag("exam_permanent_delete_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Super Admin: स्थायी रूप से हटाएँ (Permanent Delete)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showDangerZone) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "स्थायी हटाने का विकल्प खोलें",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }

                    AnimatedVisibility(visible = showDangerZone) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "सावधानी: स्थायी डिलीट को वापस नहीं लाया जा सकता। पुष्टि के लिए नीचे बड़े अक्षरों में DELETE लिखें:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                OutlinedTextField(
                                    value = confirmKeyword,
                                    onValueChange = { confirmKeyword = it.take(16) },
                                    label = { Text("DELETE टाइप करें") },
                                    singleLine = true,
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("exam_permanent_delete_keyword_input")
                                )
                                Button(
                                    onClick = { onConfirmPermanentDelete(reasonText.trim()) },
                                    enabled = canPermanentDelete && !isBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("exam_confirm_permanent_delete_button")
                                ) {
                                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("स्थायी रूप से हटाएँ (Permanent Delete)")
                                }
                            }
                        }
                    }
                } else if (isSuperAdmin && target.isCurrentlyArchived) {
                    HorizontalDivider(modifier = Modifier.padding(top = 4.dp))
                    Text(
                        text = "स्थायी डिलीट के लिए नीचे ठीक बड़े अक्षरों में DELETE लिखें:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedTextField(
                        value = confirmKeyword,
                        onValueChange = { confirmKeyword = it.take(16) },
                        label = { Text("DELETE टाइप करें") },
                        singleLine = true,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_permanent_delete_keyword_input")
                    )
                }
            }
        },
        confirmButton = {
            if (target.isCurrentlyArchived && isSuperAdmin) {
                Button(
                    onClick = { onConfirmPermanentDelete(reasonText.trim()) },
                    enabled = canPermanentDelete && !isBusy && !isLoadingMarksCount,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("exam_confirm_permanent_delete_button")
                ) {
                    Text("स्थायी रूप से हटाएँ")
                }
            } else {
                Button(
                    onClick = { onConfirmSoftArchive(reasonText.trim()) },
                    enabled = !isBusy && !isLoadingMarksCount,
                    modifier = Modifier.testTag("exam_confirm_soft_archive_button")
                ) {
                    Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("आर्काइव करें (Soft Delete)")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.testTag("exam_delete_cancel_button")
            ) {
                Text("रद्द करें")
            }
        }
    )
}

/**
 * Collapsible card showing Soft-Archived exams/schedules for an examination module,
 * allowing authorized Admin/Principal/Permission holders to restore with 1 tap, and
 * allowing Super Admin to permanently delete after double-confirmation.
 */
data class ArchivedExamDisplayRow<T>(
    val item: T,
    val id: String,
    val title: String,
    val subtitle: String,
    val deletedByName: String,
    val deleteReason: String
)

@Composable
fun <T> ArchivedExamsSectionCard(
    archivedItems: List<ArchivedExamDisplayRow<T>>,
    canRestore: Boolean,
    isSuperAdmin: Boolean,
    onRestore: (T) -> Unit,
    onRequestPermanentDelete: ((T) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (archivedItems.isEmpty() || !canRestore) return
    var expanded by rememberSaveable { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("archived_exams_section_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp)
                    .testTag("archived_exams_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Archive,
                        contentDescription = "आर्काइव परीक्षाएँ",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "आर्काइव की गई परीक्षाएँ (${archivedItems.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "सुरक्षित Soft Delete — आवश्यकतानुसार 1-टैप में रिस्टोर करें",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "बंद करें" else "देखें"
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    archivedItems.forEach { row ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = row.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (row.subtitle.isNotBlank()) {
                                        Text(
                                            text = row.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val byLine = buildString {
                                        if (row.deletedByName.isNotBlank()) append("आर्काइव: ${row.deletedByName}")
                                        if (row.deleteReason.isNotBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append("कारण: ${row.deleteReason}")
                                        }
                                    }
                                    if (byLine.isNotBlank()) {
                                        Text(
                                            text = byLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onRestore(row.item) },
                                    modifier = Modifier.testTag("restore_archived_exam_${row.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RestoreFromTrash,
                                        contentDescription = "रिस्टोर करें",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("रिस्टोर")
                                }
                                if (isSuperAdmin && onRequestPermanentDelete != null) {
                                    IconButton(
                                        onClick = { onRequestPermanentDelete(row.item) },
                                        modifier = Modifier.testTag("permanent_delete_archived_${row.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteForever,
                                            contentDescription = "स्थायी रूप से हटाएँ",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
