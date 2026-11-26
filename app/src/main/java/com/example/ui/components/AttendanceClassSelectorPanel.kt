package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.ClassMarkingChipInfo
import com.example.util.DailyMarkingProgress
import com.example.util.SectionMarkingChipInfo

/**
 * Displays today's school-wide class attendance completion progress plus interactive
 * Class & Section picker chips showing live student counts and green checkmarks for
 * classes already saved to Cloud Firestore for the selected date.
 */
@Composable
fun AttendanceClassSelectorPanel(
    dateIso: String,
    isToday: Boolean,
    progress: DailyMarkingProgress,
    classChips: List<ClassMarkingChipInfo>,
    sectionChips: List<SectionMarkingChipInfo>,
    selectedClass: String,
    selectedSection: String,
    onSelectClass: (String) -> Unit,
    onSelectSection: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("attendance_class_selector_panel"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (progress.totalActiveClassSections > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (progress.pendingClassSections == 0) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.PendingActions
                            },
                            contentDescription = null,
                            tint = if (progress.pendingClassSections == 0) EmeraldPresent else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isToday) "आज की उपस्थिति प्रगति ($dateIso)" else "दिनांक $dateIso प्रगति",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (progress.pendingClassSections == 0) EmeraldPresentContainer else SaffronContainer
                    ) {
                        Text(
                            text = "${progress.markedClassSections}/${progress.totalActiveClassSections} कक्षाएं दर्ज",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (progress.pendingClassSections == 0) OnEmeraldPresentContainer else SaffronGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { progress.completionPercent / 100f },
                    color = EmeraldPresent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "कक्षा चुनें (Select Class)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(classChips, key = { it.className }) { chip ->
                        val labelText = if (chip.studentCount > 0) {
                            "कक्षा ${chip.className} (${chip.studentCount})"
                        } else {
                            "कक्षा ${chip.className}"
                        }
                        FilterChip(
                            selected = selectedClass.equals(chip.className, ignoreCase = true),
                            onClick = { onSelectClass(chip.className) },
                            leadingIcon = if (chip.isFullyMarked) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "उपस्थिति दर्ज",
                                        tint = EmeraldPresent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = { Text(labelText) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("attendance_class_${chip.className}")
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "सेक्शन चुनें (Select Section)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sectionChips, key = { it.section }) { secChip ->
                        val labelText = if (secChip.studentCount > 0) {
                            "सेक्शन ${secChip.section} (${secChip.studentCount})"
                        } else {
                            "सेक्शन ${secChip.section}"
                        }
                        FilterChip(
                            selected = selectedSection.equals(secChip.section, ignoreCase = true),
                            onClick = { onSelectSection(secChip.section) },
                            leadingIcon = if (secChip.isMarked) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "उपस्थिति दर्ज",
                                        tint = EmeraldPresent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = { Text(labelText) },
                            modifier = Modifier.testTag("attendance_section_${secChip.section}")
                        )
                    }
                }
            }
        }
    }
}
