package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.ExamClassSubjectGroup

data class ExamSectionTabItem(
    val section: String,
    val enteredCount: Int,
    val totalCount: Int,
    val statusLabel: String = "DRAFT", // DRAFT | SUBMITTED | APPROVED | PUBLISHED | LOCKED | RETURNED
    val isLocked: Boolean = false
)

/**
 * Unified Class + Subject (+ Stream) dropdown + horizontal scrollable Section pill tabs
 * with live `entered/total` progress badges and optional `"All My Sections (Combined)"` pill.
 */
@Composable
fun ExamClassSubjectSectionBar(
    groups: List<ExamClassSubjectGroup>,
    selectedGroup: ExamClassSubjectGroup?,
    onSelectGroup: (ExamClassSubjectGroup) -> Unit,
    sectionTabs: List<ExamSectionTabItem>,
    selectedSection: String,
    isCombinedAllSectionsSelected: Boolean = false,
    showCombinedOption: Boolean = false,
    onSelectSection: (String) -> Unit,
    onSelectCombinedAllSections: () -> Unit = {},
    headerTitleHi: String = "विषय व सेक्शन चयन",
    modifier: Modifier = Modifier
) {
    var groupMenuOpen by remember { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = headerTitleHi,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Grouped Class + Subject (+ Stream) Selector
            if (groups.isNotEmpty()) {
                Surface(
                    onClick = { groupMenuOpen = true },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("exam_class_subject_group_selector")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedGroup?.displayTitle ?: "कक्षा व विषय चुनें",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val secCount = selectedGroup?.sections?.size ?: sectionTabs.size
                            Text(
                                text = "$secCount सेक्शन आवंटित (${selectedGroup?.sections?.joinToString(", ") ?: ""})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "कक्षा व विषय सूची खोलें",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    DropdownMenu(
                        expanded = groupMenuOpen,
                        onDismissRequest = { groupMenuOpen = false }
                    ) {
                        groups.forEach { group ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = group.displayTitle,
                                            fontWeight = if (group.groupId == selectedGroup?.groupId) FontWeight.Bold else FontWeight.Medium
                                        )
                                        Text(
                                            text = "सेक्शन: ${group.sections.joinToString(", ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                onClick = {
                                    groupMenuOpen = false
                                    onSelectGroup(group)
                                }
                            )
                        }
                    }
                }
            }

            // Horizontal Scrollable Section Pills with Live Progress Badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showCombinedOption && sectionTabs.size >= 2) {
                    val totalEntered = sectionTabs.sumOf { it.enteredCount }
                    val totalAll = sectionTabs.sumOf { it.totalCount }
                    Surface(
                        onClick = onSelectCombinedAllSections,
                        shape = RoundedCornerShape(22.dp),
                        color = if (isCombinedAllSectionsSelected) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isCombinedAllSectionsSelected) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("section_pill_combined_all")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Group,
                                contentDescription = "सभी मेरे सेक्शन संयुक्त",
                                modifier = Modifier.size(16.dp),
                                tint = if (isCombinedAllSectionsSelected) MaterialTheme.colorScheme.onSecondary
                                else MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "सभी मेरे सेक्शन (${sectionTabs.size}) • $totalEntered/$totalAll",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isCombinedAllSectionsSelected) MaterialTheme.colorScheme.onSecondary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                sectionTabs.forEach { tab ->
                    val isSelected = !isCombinedAllSectionsSelected &&
                        tab.section.equals(selectedSection.trim(), ignoreCase = true)
                    val classPrefix = selectedGroup?.className?.takeIf { it.isNotBlank() }?.let { "$it-" } ?: ""
                    val complete = tab.totalCount > 0 && tab.enteredCount >= tab.totalCount

                    val bgColor = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        complete -> Color(0xFFECFDF5)
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val fgColor = when {
                        isSelected -> MaterialTheme.colorScheme.onPrimary
                        complete -> Color(0xFF065F46)
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    val borderColor = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        complete -> Color(0xFF34D399)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }

                    Surface(
                        onClick = { onSelectSection(tab.section) },
                        shape = RoundedCornerShape(22.dp),
                        color = bgColor,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("section_pill_${tab.section}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    tab.isLocked -> Icons.Default.Lock
                                    complete -> Icons.Default.CheckCircle
                                    else -> Icons.Default.LockOpen
                                },
                                contentDescription = tab.statusLabel,
                                modifier = Modifier.size(15.dp),
                                tint = fgColor
                            )
                            Text(
                                text = "$classPrefix${tab.section}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = fgColor
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) Color.White.copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            ) {
                                Text(
                                    text = "${tab.enteredCount}/${tab.totalCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Unsaved marks / setup guard before switching active Section or Class+Subject.
 */
@Composable
fun UnsavedExamMarksConfirmationDialog(
    visible: Boolean,
    pendingTargetLabel: String,
    onSaveAndSwitch: () -> Unit,
    onDiscardAndSwitch: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "असहेजे गए परिवर्तन",
                tint = Color(0xFFD97706)
            )
        },
        title = {
            Text(
                text = "असहेजे गए अंक / डेटा सहेजें?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "आपने वर्तमान सेक्शन में कुछ अंक या परिवर्तन किए हैं जो अभी सहेजे नहीं गए हैं। \"$pendingTargetLabel\" पर जाने से पहले इन्हें सहेजना चाहते हैं?",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onSaveAndSwitch,
                modifier = Modifier.testTag("unsaved_save_and_switch_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("सहेजें और बदलें")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("unsaved_stay_btn")
                ) {
                    Text("यहीं रुकें")
                }
                OutlinedButton(
                    onClick = onDiscardAndSwitch,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("unsaved_discard_and_switch_btn")
                ) {
                    Text("छोड़कर बदलें")
                }
            }
        }
    )
}

/**
 * Informative empty state shown when a restricted Teacher has 0 Teacher-Class-Subject Allocations mapped.
 */
@Composable
fun TeacherZeroExamAllocationsEmptyCard(
    moduleTitleHi: String,
    teacherName: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("teacher_zero_allocations_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PersonOff,
                contentDescription = "कोई कक्षा-विषय आवंटन नहीं",
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                text = "$moduleTitleHi — कोई कक्षा/विषय आवंटित नहीं",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${teacherName.ifBlank { "आपके खाते" }} के लिए अभी कोई सक्रिय शिक्षक-कक्षा-विषय आवंटन (Teacher Subject Allocation) मैप नहीं है।",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Text(
                    text = "समाधान: कृपया Admin या प्राचार्य से कहें कि वे 'Teacher Subject Allocation' में आपकी कक्षाएँ, सेक्शन व विषय जोड़ें अथवा 'User Permissions Override' में 'All Classes & Subjects' स्कोप सक्षम करें।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
            if (onBack != null) {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("zero_allocations_back_btn")
                ) {
                    Text("वापस जाएँ")
                }
            }
        }
    }
}
