package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnSaffronContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.ClassSectionSummaryRow
import com.example.util.StudentSectionEAnalyzer
import com.example.util.StudentVerificationReport

/**
 * Displays the complete Student Data Verification Report after reconciling imported student files:
 * - Explicit Section E assignment confirmation across Classes 1–8
 * - Summary metrics (Corrected, Class/Section fixed, Newly Added, Duplicates, Manual Review)
 * - Auto-created class-sections & recoverable Backup Snapshot info
 * - Full Class 1–8 class-wise & section-wise table (Boys, Girls, Total)
 * - Manual review queue for any ambiguous records
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentVerificationReportCard(
    report: StudentVerificationReport,
    isPreviewOnly: Boolean,
    isBusy: Boolean = false,
    onRestoreBackup: ((String) -> Unit)? = null,
    onShareReport: ((String) -> Unit)? = null,
    schoolName: String = "",
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (isPreviewOnly) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else EmeraldPresent.copy(alpha = 0.55f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isPreviewOnly) "reconciliation_preview_card" else "student_verification_report_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPreviewOnly) {
                            "मिलान प्रीव्यू (Safe Reconciliation Preview)"
                        } else {
                            "विद्यार्थी डेटा सत्यापन रिपोर्ट (Verification Report)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isPreviewOnly) MaterialTheme.colorScheme.primary else EmeraldPresent
                    )
                    Text(
                        text = "स्रोत फ़ाइल: ${report.sourceFileName} • कुल छात्र: ${report.totalDatabaseStudentsAfter}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = null,
                    tint = if (isPreviewOnly) MaterialTheme.colorScheme.primary else EmeraldPresent,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Separate Section E Explicit Confirmation Banner
            val secE = report.sectionEVerification
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (secE.allSectionEVerified) EmeraldPresentContainer else SaffronContainer,
                border = BorderStroke(
                    1.dp,
                    if (secE.allSectionEVerified) EmeraldPresent.copy(alpha = 0.45f) else SaffronGold
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("section_e_verification_banner")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (secE.allSectionEVerified) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = if (secE.allSectionEVerified) EmeraldPresent else OnSaffronContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (secE.allSectionEVerified) {
                                "Section E सत्यापन पुष्टि: सभी Section E विद्यार्थी सही Section E में आवंटित हैं"
                            } else {
                                "Section E समीक्षा आवश्यक: कुछ रिकॉर्ड मैनुअल जाँच के लिए चिह्नित हैं"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (secE.allSectionEVerified) EmeraldPresent else OnSaffronContainer
                        )
                    }
                    Text(
                        text = "Source File Section E: ${secE.totalSectionEStudentsInSource} • Assigned to Section E: ${secE.totalAssignedToSectionE} • Corrected into Section E: ${secE.totalCorrectedToSectionE}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (secE.perClassBreakdown.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            secE.perClassBreakdown.forEach { row ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = "Class ${row.className}-E: ${row.assignedToSectionECount} (B:${row.boysCount}/G:${row.girlsCount})" +
                                            if (row.correctedIntoSectionECount > 0) " [+${row.correctedIntoSectionECount} fixed]" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Key Metrics Grid (2 rows x 3 cols)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportStatPill("सुधारे गए\n(Corrected)", report.studentsCorrectedCount, EmeraldPresent, Modifier.weight(1f))
                ReportStatPill("कक्षा/सेक्शन सही\n(Sec Fixed)", report.classOrSectionCorrectedCount, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                ReportStatPill("नए जुड़े\n(Newly Added)", report.studentsNewlyAddedCount, Color(0xFF00796B), Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportStatPill("अपरिवर्तित\n(Unchanged)", report.studentsUnchangedCount, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                ReportStatPill("डुप्लिकेट\n(Duplicates)", report.duplicateRecordsDetectedCount, SaffronGold, Modifier.weight(1f))
                ReportStatPill("मैनुअल जाँच\n(Review)", report.manualReviewRequiredCount, CrimsonAbsent, Modifier.weight(1f))
            }

            // Data Integrity Verification Banner (Preserved Student IDs, Attendance & Exam Marks)
            if (
                report.preservedStudentIdsCount > 0 ||
                report.preservedAttendanceLinksCount > 0 ||
                report.preservedExamMarksLinksCount > 0 ||
                report.preservedCompetencyLinksCount > 0
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("data_integrity_verification_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "डेटा अखंडता पुष्टि (Data Integrity Preserved 100%)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "Preserved Student IDs: ${report.preservedStudentIdsCount} (0 deleted) • Linked Attendance: ${report.preservedAttendanceLinksCount} • Exam Marks: ${report.preservedExamMarksLinksCount} • Competency/Remedial: ${report.preservedCompetencyLinksCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Auto-created missing sections
            if (report.autoCreatedClassSections.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "स्वतः निर्मित सेक्शन (Auto-Created Class Sections):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = report.autoCreatedClassSections.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Backup Snapshot Confirmation & Restore Option
            if (!isPreviewOnly && report.backupSnapshotFileName.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = "बैकअप सुरक्षित (Recoverable Snapshot Saved)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = report.backupSnapshotFileName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (onRestoreBackup != null) {
                            OutlinedButton(
                                onClick = { onRestoreBackup(report.backupSnapshotFileName) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("restore_student_backup_button")
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Restore")
                            }
                        }
                    }
                }
            }

            // Shareable Text Verification Report Button
            if (!isPreviewOnly && onShareReport != null) {
                OutlinedButton(
                    onClick = {
                        val formatted = StudentSectionEAnalyzer.formatVerificationReportText(
                            report = report,
                            schoolName = schoolName
                        )
                        onShareReport(formatted)
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("share_verification_report_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("सत्यापन रिपोर्ट शेयर / कॉपी करें (Share Class 1–8 Report)")
                }
            }

            // Class 1–8 Class-wise & Section-wise Summary Table
            HorizontalDivider()
            Text(
                text = "कक्षा 1–8 सेक्शन-वार विवरण (Classes 1–8 Verification Summary)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (report.class1To8Summary.isEmpty()) {
                Text(
                    text = "कक्षा 1–8 में कोई विद्यार्थी रिकॉर्ड उपलब्ध नहीं है।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                ClassSectionSummaryTable(rows = report.class1To8Summary)
            }

            if (report.otherClassesSummary.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "अन्य कक्षाएं (Other Classes Summary)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                ClassSectionSummaryTable(rows = report.otherClassesSummary)
            }

            // Manual review records flagged instead of guessing
            if (report.manualReviewRecords.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "मैनुअल सत्यापन आवश्यक (${report.manualReviewRecords.size} Records Flagged for Admin Review)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = CrimsonAbsent
                )
                report.manualReviewRecords.take(8).forEach { review ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Row ${review.rowNumber}: ${review.importedStudent.name} (Class ${review.importedStudent.className}-${review.importedStudent.section})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = review.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStatPill(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.10f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ClassSectionSummaryTable(rows: List<ClassSectionSummaryRow>) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text("Class", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f))
                Text("Sec", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), textAlign = TextAlign.Center)
                Text("Boys", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                Text("Girls", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                Text("Total", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            }
            rows.forEachIndexed { idx, row ->
                val isSectionE = row.section.equals("E", ignoreCase = true)
                val rowBg = when {
                    isSectionE -> EmeraldPresentContainer.copy(alpha = 0.45f)
                    idx % 2 == 1 -> MaterialTheme.colorScheme.surfaceContainerLow
                    else -> MaterialTheme.colorScheme.surface
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Class ${row.className}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isSectionE) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.weight(1.1f)
                    )
                    Text(
                        text = row.section,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSectionE) EmeraldPresent else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(0.8f),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = row.boysCount.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(0.9f),
                        textAlign = TextAlign.End
                    )
                    Text(
                        text = row.girlsCount.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(0.9f),
                        textAlign = TextAlign.End
                    )
                    Text(
                        text = row.totalCount.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.End
                    )
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
            val sumBoys = rows.sumOf { it.boysCount }
            val sumGirls = rows.sumOf { it.girlsCount }
            val sumTotal = rows.sumOf { it.totalCount }
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text("कुल (Total)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.9f))
                Text(sumBoys.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                Text(sumGirls.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                Text(sumTotal.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            }
        }
    }
}
