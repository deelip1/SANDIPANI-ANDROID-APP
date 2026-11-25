package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.PhoneMissed
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MissingFieldFilter
import com.example.data.model.MissingInfoScanReport
import com.example.data.model.StudentMissingInfoItem
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MissingInfoScanHeroCard(
    report: MissingInfoScanReport,
    isScanning: Boolean,
    onScanFirestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val completenessRatio by animateFloatAsState(
        targetValue = if (report.totalScanned > 0) {
            report.completeStudentsCount.toFloat() / report.totalScanned.toFloat()
        } else {
            1f
        },
        label = "missing_info_completeness"
    )
    val scannedLabel = if (report.scannedAtMillis > 0L) {
        val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
        "अंतिम Firestore स्कैन: ${fmt.format(Date(report.scannedAtMillis))}"
    } else {
        "लाइव Firestore डेटाबेस से सिंक"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "अपूर्ण जानकारी स्कैन रिपोर्ट",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = scannedLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = onScanFirestore,
                    enabled = !isScanning,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalIndigo),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("scan_firestore_button")
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("स्कैन...", style = MaterialTheme.typography.labelMedium)
                    } else {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Firestore स्कैन करें",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("स्कैन करें", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Completeness Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "डेटा पूर्णता (Profile Completeness)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${report.overallCompletenessPercent}% पूर्ण",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (report.overallCompletenessPercent >= 80) EmeraldPresent else CrimsonAbsent
                    )
                }
                LinearProgressIndicator(
                    progress = { completenessRatio },
                    color = if (report.overallCompletenessPercent >= 80) EmeraldPresent else AmberLeave,
                    trackColor = CrimsonAbsentContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }

            // 3 Top Summary Counters
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScanMetricTile(
                    label = "कुल स्कैन",
                    value = "${report.totalScanned}",
                    bg = RoyalIndigoContainer,
                    fg = RoyalIndigo,
                    modifier = Modifier.weight(1f)
                )
                ScanMetricTile(
                    label = "ज़रूरी अपूर्ण",
                    value = "${report.studentsWithCriticalMissing}",
                    bg = CrimsonAbsentContainer,
                    fg = CrimsonAbsent,
                    modifier = Modifier.weight(1f)
                )
                ScanMetricTile(
                    label = "पूर्ण रिकॉर्ड",
                    value = "${report.completeStudentsCount}",
                    bg = EmeraldPresentContainer,
                    fg = EmeraldPresent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ScanMetricTile(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Three prominent interactive cards spotlighting the highest-priority missing fields:
 * Aadhaar Number, Mobile Number, and Samagra ID.
 */
@Composable
fun PrimaryCriticalMissingGrid(
    fieldCounts: Map<MissingFieldFilter, Int>,
    selectedFilter: MissingFieldFilter?,
    onSelectFilter: (MissingFieldFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PrimaryCriticalCard(
            filter = MissingFieldFilter.MISSING_AADHAAR,
            title = "आधार नहीं",
            subtitle = "Aadhaar",
            count = fieldCounts[MissingFieldFilter.MISSING_AADHAAR] ?: 0,
            icon = Icons.Default.Fingerprint,
            selected = selectedFilter == MissingFieldFilter.MISSING_AADHAAR,
            onClick = { onSelectFilter(MissingFieldFilter.MISSING_AADHAAR) },
            modifier = Modifier.weight(1f)
        )
        PrimaryCriticalCard(
            filter = MissingFieldFilter.MISSING_MOBILE,
            title = "मोबाइल नहीं",
            subtitle = "Mobile",
            count = fieldCounts[MissingFieldFilter.MISSING_MOBILE] ?: 0,
            icon = Icons.Default.PhoneMissed,
            selected = selectedFilter == MissingFieldFilter.MISSING_MOBILE,
            onClick = { onSelectFilter(MissingFieldFilter.MISSING_MOBILE) },
            modifier = Modifier.weight(1f)
        )
        PrimaryCriticalCard(
            filter = MissingFieldFilter.MISSING_SAMAGRA,
            title = "समग्र ID नहीं",
            subtitle = "Samagra ID",
            count = fieldCounts[MissingFieldFilter.MISSING_SAMAGRA] ?: 0,
            icon = Icons.Default.Badge,
            selected = selectedFilter == MissingFieldFilter.MISSING_SAMAGRA,
            onClick = { onSelectFilter(MissingFieldFilter.MISSING_SAMAGRA) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PrimaryCriticalCard(
    filter: MissingFieldFilter,
    title: String,
    subtitle: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isClear = count == 0
    val accent = if (isClear) EmeraldPresent else CrimsonAbsent
    val container = when {
        selected -> accent.copy(alpha = 0.16f)
        isClear -> EmeraldPresentContainer.copy(alpha = 0.7f)
        else -> CrimsonAbsentContainer.copy(alpha = 0.65f)
    }

    Card(
        modifier = modifier
            .heightIn(min = 84.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("missing_critical_card_${filter.name}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else accent.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MissingReportExportBar(
    title: String,
    subtitle: String,
    affectedCount: Int,
    canExport: Boolean,
    onExportExcel: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isClear = affectedCount == 0
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isClear) EmeraldPresentContainer else CrimsonAbsentContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = if (isClear) EmeraldPresent else CrimsonAbsent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isClear) EmeraldPresent else CrimsonAbsent
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (!isClear && canExport) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportExcel,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("missing_export_excel")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Excel", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onExportPdf,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("missing_export_pdf")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onExportCsv,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("missing_export_csv")
                    ) {
                        Icon(Icons.Default.TableRows, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentMissingInfoCard(
    item: StudentMissingInfoItem,
    canEdit: Boolean,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val student = item.student
    val accent = if (item.missingCriticalFields.isNotEmpty()) CrimsonAbsent else AmberLeave

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = canEdit, onClick = onEditClick)
            .testTag("missing_student_card_${student.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 0.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(64.dp)
                    .background(accent, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
            )

            Spacer(Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudentAvatar(name = student.name, photoBase64 = student.photoBase64, size = 44.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = buildString {
                                if (student.rollNo.isNotBlank()) append("#${student.rollNo} • ")
                                append(student.name)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "कक्षा ${student.className}-${student.section} • पिता: ${student.fatherName.ifBlank { "-" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (canEdit) {
                        OutlinedButton(
                            onClick = onEditClick,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("missing_fix_button_${student.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "${student.name} जानकारी पूर्ण करें",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("पूरा करें", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Explicit Missing Field Badges
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val prioritized = item.missingCriticalFields +
                        item.missingFields.filterNot { it.isCritical }
                    prioritized.take(6).forEach { missingField ->
                        val isCrit = missingField.isCritical
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isCrit) CrimsonAbsentContainer else AmberLeaveContainer
                        ) {
                            Text(
                                text = missingField.shortBadgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isCrit) FontWeight.Bold else FontWeight.Medium,
                                color = if (isCrit) CrimsonAbsent else AmberLeave,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (prioritized.size > 6) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "+${prioritized.size - 6} अन्य",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
