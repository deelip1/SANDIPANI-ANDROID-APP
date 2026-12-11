package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.util.DuplicateStaffCandidate
import com.example.util.DuplicateStaffCluster
import com.example.util.DuplicateStaffMergeReport

/**
 * Super Admin / Principal dialog to inspect all detected duplicate Staff/Teacher profiles
 * (e.g., same teacher registered under 2 different Unique IDs across Staff Directory / Mapping)
 * and safely merge duplicates into a chosen Primary ID with zero data loss.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DuplicateStaffMergeDialog(
    clusters: List<DuplicateStaffCluster>,
    isBusy: Boolean,
    onMergeCluster: (
        primary: DuplicateStaffCandidate,
        duplicates: List<DuplicateStaffCandidate>,
        onDone: (DuplicateStaffMergeReport?) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedPrimaryByCluster = remember(clusters) {
        mutableStateMapOf<String, String>().apply {
            clusters.forEach { cluster ->
                put(cluster.clusterKey, cluster.recommendedPrimaryKey)
            }
        }
    }
    var pendingConfirmCluster by remember { mutableStateOf<DuplicateStaffCluster?>(null) }
    var lastMergeReport by remember { mutableStateOf<DuplicateStaffMergeReport?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .testTag("duplicate_staff_merge_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MergeType,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "डुप्लिकेट स्टाफ/शिक्षक स्कैन व मर्ज",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Scan & Merge Duplicate Staff/Teachers (${clusters.size} समूह)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_duplicate_merge_dialog_btn")) {
                        Icon(Icons.Default.Close, contentDescription = "बंद करें")
                    }
                }

                lastMergeReport?.let { report ->
                    Surface(
                        color = EmeraldPresentContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPresent)
                            Text(
                                text = "'${report.primaryName}' (${report.primaryId}) में ${report.mergedDuplicateIds.size} डुप्लिकेट आईडी मर्ज हुईं • " +
                                    "मैपिंग: ${report.relinkedMappings}, क्लास टीचर: ${report.relinkedClassTeachers}, " +
                                    "टाइमटेबल: ${report.relinkedTimetablePeriods}, उपस्थिति: ${report.relinkedAttendance} री-लिंक।",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (clusters.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = EmeraldPresentContainer.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldPresent,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "कोई डुप्लिकेट स्टाफ या शिक्षक आईडी नहीं मिली!",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "सभी शिक्षक और स्टाफ सदस्य यूनिक आईडी के साथ एकीकृत डायरेक्टरी में सिंक हैं।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Text(
                        text = "प्रत्येक समूह के लिए Primary (मुख्य) आईडी चुनें। मर्ज करने पर सभी विषय-मैपिंग, टाइमटेबल, कक्षा-शिक्षक व उपस्थिति रिकॉर्ड सुरक्षित रूप से Primary ID में स्थानांतरित हो जाएंगे और डुप्लिकेट आईडी निष्क्रिय/आर्काइव हो जाएगी।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(clusters, key = { it.clusterKey }) { cluster ->
                            val chosenKey = selectedPrimaryByCluster[cluster.clusterKey] ?: cluster.recommendedPrimaryKey
                            val primaryCandidate = cluster.candidates.firstOrNull { it.candidateKey == chosenKey }
                                ?: cluster.candidates.first()
                            val duplicateCandidates = cluster.candidates.filter { it.candidateKey != primaryCandidate.candidateKey }

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("duplicate_cluster_card_${cluster.clusterKey}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.WarningAmber,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "${cluster.displayName} (${cluster.candidates.size} आईडी)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        AssistChip(
                                            onClick = {},
                                            label = { Text(cluster.matchReasonHi) }
                                        )
                                    }

                                    cluster.candidates.forEach { candidate ->
                                        val isSelected = candidate.candidateKey == primaryCandidate.candidateKey
                                        val isRecommended = candidate.candidateKey == cluster.recommendedPrimaryKey
                                        val displayId = candidate.employeeCode.ifBlank { candidate.primaryId }
                                        val sourceText = candidate.sources.joinToString(", ") { it.labelHi }.ifBlank { "डायरेक्टरी" }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            border = if (isSelected) {
                                                BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                                            } else null,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedPrimaryByCluster[cluster.clusterKey] = candidate.candidateKey
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                RadioButton(
                                                    selected = isSelected,
                                                    onClick = {
                                                        selectedPrimaryByCluster[cluster.clusterKey] = candidate.candidateKey
                                                    }
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = buildString {
                                                            append(candidate.fullName)
                                                            if (displayId.isNotBlank()) append(" • $displayId")
                                                            if (isRecommended) append(" (अनुशंसित Primary)")
                                                        },
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        text = "${candidate.role.hindiLabel} • $sourceText" +
                                                            (if (candidate.email.isNotBlank()) " • ${candidate.email}" else "") +
                                                            (if (candidate.mobileNumber.isNotBlank()) " • ${candidate.mobileNumber}" else ""),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                                        modifier = Modifier.padding(top = 4.dp)
                                                    ) {
                                                        Text(
                                                            text = "मैपिंग: ${candidate.linkedMappingsCount} • कक्षा-शिक्षक: ${candidate.linkedClassTeacherCount} • टाइमटेबल: ${candidate.linkedTimetablePeriodsCount} • उपस्थिति: ${candidate.linkedAttendanceCount}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider()
                                    val chosenDisplayId = primaryCandidate.employeeCode.ifBlank { primaryCandidate.primaryId }
                                    Button(
                                        onClick = { pendingConfirmCluster = cluster },
                                        enabled = !isBusy && duplicateCandidates.isNotEmpty(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("merge_cluster_btn_${cluster.clusterKey}")
                                    ) {
                                        if (isBusy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text("सुरक्षित मर्ज जारी है...")
                                        } else {
                                            Icon(Icons.Default.MergeType, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Primary (${chosenDisplayId.ifBlank { primaryCandidate.fullName }}) में मर्ज करें")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("बंद करें")
                    }
                }
            }
        }
    }

    pendingConfirmCluster?.let { cluster ->
        val chosenKey = selectedPrimaryByCluster[cluster.clusterKey] ?: cluster.recommendedPrimaryKey
        val primaryCandidate = cluster.candidates.firstOrNull { it.candidateKey == chosenKey }
            ?: cluster.candidates.first()
        val duplicates = cluster.candidates.filter { it.candidateKey != primaryCandidate.candidateKey }
        AlertDialog(
            onDismissRequest = { pendingConfirmCluster = null },
            title = { Text("सुरक्षित मर्ज की पुष्टि (Confirm Safe Merge)") },
            text = {
                val primaryIdLabel = primaryCandidate.employeeCode.ifBlank { primaryCandidate.primaryId }
                Text(
                    "क्या आप ${duplicates.size} डुप्लिकेट आईडी (${duplicates.joinToString { it.employeeCode.ifBlank { it.primaryId.ifBlank { it.fullName } } }}) को " +
                        "मुख्य आईडी '${primaryCandidate.fullName}' (${primaryIdLabel.ifBlank { primaryCandidate.candidateKey }}) में मर्ज करना चाहते हैं?\n\n" +
                        "सभी विषय-मैपिंग, कक्षा-शिक्षक असाइनमेंट, टाइमटेबल और उपस्थिति रिकॉर्ड सुरक्षित रूप से Primary ID में री-लिंक होंगे (Zero Data Loss)।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmCluster = null
                        onMergeCluster(primaryCandidate, duplicates) { report ->
                            if (report != null) {
                                lastMergeReport = report
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_safe_merge_btn")
                ) {
                    Text("हाँ, सुरक्षित मर्ज करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmCluster = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }
}
