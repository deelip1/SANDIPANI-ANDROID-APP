package com.example.ui.screens.fln

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.FlnFormTemplate
import com.example.data.model.FlnSubject
import com.example.data.model.Student
import com.example.util.FlnDashboardSummary
import com.example.util.FlnGroupMemberEntry
import com.example.util.FlnLearningGapItem
import com.example.util.FlnStudentGroupBucket
import java.util.Locale

@Composable
fun FlnDashboardPanel(
    summary: FlnDashboardSummary,
    template: FlnFormTemplate,
    selectedSubject: FlnSubject,
    onJumpToRegister: () -> Unit,
    onJumpToOriginalPdf: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // KPI Cards Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FlnKpiTile("कुल नामांकन", summary.totalEnrolled.toString(), MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
            FlnKpiTile("आकलित (Assessed)", summary.assessedCount.toString(), MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
            FlnKpiTile("लंबित (Not Assessed)", summary.notAssessedCount.toString(), MaterialTheme.colorScheme.surfaceVariant, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FlnKpiTile("स्तर 0 (प्रारंभिक)", summary.level0Count.toString(), MaterialTheme.colorScheme.errorContainer, Modifier.weight(1f))
            FlnKpiTile("उपचार आवश्यक", summary.remedialNeededCount.toString(), MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f))
            FlnKpiTile("प्रगति हुई (+)", summary.improvedCount.toString(), MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
        }

        // Assessment Completion Progress Card
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "आकलन पूर्णता प्रतिशत (${selectedSubject.labelHi})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        String.format(Locale.US, "%.1f%%", summary.completionPercent),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { (summary.completionPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                Text(
                    "नोट: 'आकलन लंबित (Not Assessed)' को कभी भी स्तर 0 नहीं माना जाता। स्तर 0 केवल वास्तविक आकलन के बाद ही दर्ज होता है।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onJumpToRegister,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fln_dash_open_register")
                    ) {
                        Text("आकलन रजिस्टर खोलें")
                    }
                    OutlinedButton(
                        onClick = onJumpToOriginalPdf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fln_dash_open_pdf")
                    ) {
                        Text("मूल PDF प्रपत्र")
                    }
                }
            }
        }

        // Competency Distribution Chart (Level 0..N)
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "दक्षता-वार विद्यार्थी वितरण (${template.formCode} • कक्षा ${template.className} ${template.subject.labelHi})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                val maxBucket = (summary.columnDistribution.values.maxOrNull() ?: 1).coerceAtLeast(1)
                template.columns.forEach { col ->
                    val count = summary.columnDistribution[col.level] ?: 0
                    val ratio = count.toFloat() / maxBucket.toFloat()
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "स्तर ${col.level}: ${col.titleHi}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "$count विद्यार्थी",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio.coerceIn(0f, 1f))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (col.level == 0) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.primary
                                    )
                            )
                        }
                    }
                }
            }
        }

        // School Class 1–5 Consolidated Table
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "कक्षा-वार समेकित FLN स्थिति (कक्षा 1 से 5)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                HorizontalDivider()
                summary.classWiseRows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.2f)) {
                            Text("कक्षा ${row.className}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("नामांकन: ${row.enrolled}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(modifier = Modifier.weight(1.4f)) {
                            Text("हिंदी आकलित: ${row.hindiAssessed} (उपचार: ${row.hindiRemedial})", style = MaterialTheme.typography.bodySmall)
                            Text("गणित आकलित: ${row.mathAssessed} (उपचार: ${row.mathRemedial})", style = MaterialTheme.typography.bodySmall)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                String.format(Locale.US, "%.0f%%", row.completionPercent),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun FlnKpiTile(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 2)
        }
    }
}

@Composable
fun FlnLearningGapsAndGroupsPanel(
    gaps: List<FlnLearningGapItem>,
    groups: List<FlnStudentGroupBucket>,
    selectedSubject: FlnSubject,
    canEdit: Boolean,
    onCreateRemedialForGap: (FlnLearningGapItem) -> Unit,
    onAdjustStudentGroup: (Student, String, String) -> Unit
) {
    var activeSubMode by remember { mutableStateOf(0) } // 0 = Gaps, 1 = Groups
    var movingMember by remember { mutableStateOf<FlnGroupMemberEntry?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { activeSubMode = 0 },
                modifier = Modifier.weight(1f).testTag("fln_tab_gaps")
            ) {
                Icon(Icons.Default.Warning, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("सीखने की कमी (${gaps.size})")
            }
            FilledTonalButton(
                onClick = { activeSubMode = 1 },
                modifier = Modifier.weight(1f).testTag("fln_tab_groups")
            ) {
                Icon(Icons.Default.Groups, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("विद्यार्थी समूह (${groups.sumOf { it.members.size }})")
            }
        }

        if (activeSubMode == 0) {
            if (gaps.isEmpty()) {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("कोई सीखने की कमी लंबित नहीं", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "वास्तविक सहेजे गए आकलन रिकॉर्ड के आधार पर कोई विद्यार्थी उपचारात्मक श्रेणी में नहीं है, या अभी आकलन दर्ज किया जाना शेष है।",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                gaps.forEach { gap ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${gap.student.name} (कक्षा ${gap.student.className}-${gap.student.section})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = if (gap.priorityHigh) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        if (gap.priorityHigh) "उच्च प्राथमिकता" else "अभ्यास आवश्यक",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text("वर्तमान: ${gap.currentLevelTitleHi}  →  लक्ष्य: ${gap.targetLevelTitleHi}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text("कमी विश्लेषण: ${gap.gapSummaryHi}", style = MaterialTheme.typography.bodySmall)
                            Text("सुझाई गतिविधि: ${gap.recommendedActivityHi}", style = MaterialTheme.typography.bodySmall)
                            Text("अभ्यास कार्य: ${gap.practiceExerciseHi}", style = MaterialTheme.typography.bodySmall)
                            Text("TLM: ${gap.suggestedTlmHi}  •  अवधि: ${gap.suggestedDurationHi}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("पुनर्मूल्यांकन गतिविधि: ${gap.reassessmentActivityHi}", style = MaterialTheme.typography.bodySmall)
                            if (canEdit) {
                                Button(
                                    onClick = { onCreateRemedialForGap(gap) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("AI उपचारात्मक योजना तैयार करें")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Text(
                "${selectedSubject.labelHi} के लिए लचीले विद्यार्थी समूह (किसी विद्यार्थी पर कोई नकारात्मक लेबल नहीं; विषय के अनुसार अलग समूह संभव)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            groups.forEach { bucket ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bucket.groupNameHi, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(bucket.levelRangeLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp)) {
                                Text(
                                    "${bucket.members.size} विद्यार्थी",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (bucket.members.isEmpty()) {
                            Text("इस समूह में वर्तमान में कोई विद्यार्थी नहीं है।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            bucket.members.forEach { member ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${member.student.name}${if (member.manuallyAdjusted) " (समायोजित)" else ""}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(member.currentLevelLabelHi, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (canEdit) {
                                        TextButton(onClick = { movingMember = member }) {
                                            Icon(Icons.Default.Edit, contentDescription = "समूह बदलें")
                                            Spacer(Modifier.width(4.dp))
                                            Text("बदलें")
                                        }
                                    }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    movingMember?.let { target ->
        AlertDialog(
            onDismissRequest = { movingMember = null },
            title = { Text("${target.student.name} — समूह समायोजन") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("नया लचीला शिक्षण समूह चुनें (${selectedSubject.labelHi}):", style = MaterialTheme.typography.bodySmall)
                    groups.forEach { bucket ->
                        OutlinedButton(
                            onClick = {
                                onAdjustStudentGroup(target.student, bucket.groupKey, bucket.groupNameHi)
                                movingMember = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(bucket.groupNameHi)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { movingMember = null }) { Text("बंद करें") }
            }
        )
    }
}
