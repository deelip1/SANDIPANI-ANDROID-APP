package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnSaffronContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.AllocationDashboardMetrics
import com.example.util.TeacherAllocationEngine
import com.example.util.TeacherAllocationStatus
import com.example.util.TeacherAllocationSummary
import com.example.util.UnifiedTeacherRecord
import java.util.Locale

private enum class DirectoryFilter(val label: String) {
    ALL("सभी"),
    ASSIGNED("आवंटित"),
    UNASSIGNED("अनावंटित"),
    MULTI_SUBJECT("बहु-विषय"),
    CLASS_TEACHER("कक्षा शिक्षक"),
    ALERTS("टकराव/समीक्षा")
}

/**
 * Interactive Teacher Allocation Dashboard KPI summary + searchable/filterable Teacher Directory.
 * Displays Class Teacher vs Subject Teacher roles distinctly, weekly workload bars, and 1-tap
 * "Edit Allocation" & "Timetable" actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeacherAllocationDashboardSection(
    approvedTeachers: List<UnifiedTeacherRecord>,
    mappings: List<TeacherSubjectMapping>,
    classTeacherAssignments: List<ClassTeacherAssignment>,
    timetableEntries: List<TimetableEntry>,
    timetableConfig: TimetableConfig,
    onEditTeacherAllocation: (UnifiedTeacherRecord) -> Unit,
    onOpenTeacherTimetable: (UnifiedTeacherRecord) -> Unit,
    precomputedMetrics: AllocationDashboardMetrics? = null,
    modifier: Modifier = Modifier
) {
    val metrics = precomputedMetrics ?: remember(approvedTeachers, mappings, classTeacherAssignments, timetableEntries, timetableConfig) {
        TeacherAllocationEngine.computeDashboardMetrics(
            teachers = approvedTeachers,
            mappings = mappings,
            classTeacherAssignments = classTeacherAssignments,
            timetableEntries = timetableEntries,
            config = timetableConfig
        )
    }

    var directoryExpanded by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(DirectoryFilter.ALL) }

    val filteredSummaries = remember(metrics.teacherSummaries, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        metrics.teacherSummaries.filter { s ->
            val matchesFilter = when (activeFilter) {
                DirectoryFilter.ALL -> true
                DirectoryFilter.ASSIGNED -> s.subjectMappings.isNotEmpty() || s.classTeacherAssignments.isNotEmpty()
                DirectoryFilter.UNASSIGNED -> s.subjectMappings.isEmpty() && s.classTeacherAssignments.isEmpty()
                DirectoryFilter.MULTI_SUBJECT -> s.isMultiSubject
                DirectoryFilter.CLASS_TEACHER -> s.isClassTeacher
                DirectoryFilter.ALERTS -> s.status == TeacherAllocationStatus.CONFLICT || s.status == TeacherAllocationStatus.OVERLOAD
            }
            val matchesQuery = q.isBlank() ||
                s.teacher.fullName.lowercase(Locale.ROOT).contains(q) ||
                s.teacher.displayTeacherId.lowercase(Locale.ROOT).contains(q) ||
                s.teacher.normalizedEmail.lowercase(Locale.ROOT).contains(q) ||
                s.teacher.assignedSubjects.any { it.lowercase(Locale.ROOT).contains(q) } ||
                s.distinctSubjects.any { it.lowercase(Locale.ROOT).contains(q) } ||
                s.distinctClassSections.any { it.lowercase(Locale.ROOT).contains(q) }
            matchesFilter && matchesQuery
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("allocation_dashboard_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "शिक्षक आवंटन डैशबोर्ड (Allocation Dashboard)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "संपूर्ण स्टाफ विषय भार, कक्षा शिक्षक स्थिति व समय-सारिणी सिंक निगरानी",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = { directoryExpanded = !directoryExpanded },
                    modifier = Modifier.testTag("toggle_allocation_directory_btn")
                ) {
                    Text(if (directoryExpanded) "संक्षिप्त" else "सूची खोलें")
                    Icon(
                        imageVector = if (directoryExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // KPI Metric Strip
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AllocationKpiChip("कुल शिक्षक", "${metrics.totalTeachers}", MaterialTheme.colorScheme.primary)
                AllocationKpiChip("आवंटित", "${metrics.assignedTeachers}", EmeraldPresent)
                AllocationKpiChip("अनावंटित", "${metrics.unassignedTeachers}", if (metrics.unassignedTeachers > 0) SaffronGold else EmeraldPresent)
                AllocationKpiChip("बहु-विषय", "${metrics.multiSubjectTeachers}", MaterialTheme.colorScheme.tertiary)
                AllocationKpiChip("बहु-कक्षा", "${metrics.multiClassTeachers}", MaterialTheme.colorScheme.secondary)
                AllocationKpiChip("शेष पीरियड", "${metrics.totalUnallocatedPeriods}", if (metrics.totalUnallocatedPeriods > 0) SaffronGold else EmeraldPresent)
                val overloadTeachersCount = metrics.teacherSummaries.count { it.status == TeacherAllocationStatus.OVERLOAD }
                val realAlertsCount = metrics.timetableConflictsCount + overloadTeachersCount
                AllocationKpiChip(
                    "टकराव/समीक्षा",
                    "$realAlertsCount",
                    if (realAlertsCount > 0) CrimsonAbsent else EmeraldPresent
                )
            }

            val overloadTeachersCount = metrics.teacherSummaries.count { it.status == TeacherAllocationStatus.OVERLOAD }
            if (metrics.timetableConflictsCount > 0 || overloadTeachersCount > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SaffronContainer,
                    border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = OnSaffronContainer, modifier = Modifier.size(20.dp))
                        Text(
                            text = "${metrics.timetableConflictsCount} वास्तविक समय टकराव और $overloadTeachersCount शिक्षक अतिभार (Overload) में हैं। टाइमटेबल स्टूडियो में जाँचें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnSaffronContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (directoryExpanded) {
                HorizontalDivider()
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("शिक्षक नाम, Employee ID (TR...), विषय या कक्षा खोजें...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("allocation_directory_search")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DirectoryFilter.entries.forEach { f ->
                        FilterChip(
                            selected = activeFilter == f,
                            onClick = { activeFilter = f },
                            label = { Text(f.label) },
                            modifier = Modifier.testTag("alloc_filter_${f.name.lowercase()}")
                        )
                    }
                }

                Text(
                    text = "कुल ${filteredSummaries.size} / ${metrics.totalTeachers} सक्रिय शिक्षक प्रदर्शित (सभी स्क्रॉल करने योग्य)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (filteredSummaries.isEmpty()) {
                    Text(
                        text = "चयनित फ़िल्टर के लिए कोई शिक्षक नहीं मिला।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredSummaries, key = { it.teacher.canonicalKey }) { summary ->
                            TeacherAllocationDirectoryCard(
                                summary = summary,
                                onEdit = { onEditTeacherAllocation(summary.teacher) },
                                onOpenTimetable = { onOpenTeacherTimetable(summary.teacher) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AllocationKpiChip(label: String, value: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeacherAllocationDirectoryCard(
    summary: TeacherAllocationSummary,
    onEdit: () -> Unit,
    onOpenTimetable: () -> Unit
) {
    val statusColor = when (summary.status) {
        TeacherAllocationStatus.COMPLETE -> EmeraldPresent
        TeacherAllocationStatus.INCOMPLETE -> MaterialTheme.colorScheme.primary
        TeacherAllocationStatus.UNASSIGNED -> MaterialTheme.colorScheme.outline
        TeacherAllocationStatus.OVERLOAD -> SaffronGold
        TeacherAllocationStatus.CONFLICT -> CrimsonAbsent
    }
    val loadFraction = (summary.allocatedPeriodsPerWeek.toFloat() / summary.maxPeriodsPerWeek.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.teacher.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val uniqueSubjectLabel = when {
                        summary.distinctSubjects.isEmpty() -> "0 विषय"
                        summary.distinctSubjects.size == 1 -> "1 विषय: ${summary.distinctSubjects.first()}"
                        else -> "${summary.distinctSubjects.size} विषय"
                    }
                    Text(
                        text = "${summary.teacher.displayTeacherId} • $uniqueSubjectLabel • ${summary.distinctClassSections.size} कक्षा-सेक्शन",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = summary.status.englishLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Distinct Class Teacher Badge (strictly separated from Subject Teacher list)
            if (summary.classTeacherAssignments.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EmeraldPresentContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Class Teacher: ${summary.classTeacherAssignments.joinToString(", ") { it.classSectionKey }}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPresent
                        )
                    }
                }
            }

            // Subject-Class breakdown pills
            if (summary.subjectMappings.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    summary.subjectMappings.groupBy { it.classSectionKey }.forEach { (csKey, list) ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "Cls $csKey: ${list.joinToString(", ") { "${it.subjectName} (${it.periodsPerWeek}p)" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "अभी कोई विषय-कक्षा आवंटित नहीं है।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Weekly workload progress bar (clean spacing, zero collision on narrow phones)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "साप्ताहिक भार: ${summary.allocatedPeriodsPerWeek} आवंटित / ${summary.maxPeriodsPerWeek} अधिकतम",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "|",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Text(
                        text = "शेड्यूल्ड: ${summary.scheduledPeriodsPerWeek}p",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { loadFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp),
                    color = if (summary.allocatedPeriodsPerWeek > summary.maxPeriodsPerWeek) CrimsonAbsent else statusColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1.18f)
                        .heightIn(min = 44.dp)
                        .testTag("edit_alloc_${summary.teacher.canonicalKey}")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Edit Allocation",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                OutlinedButton(
                    onClick = onOpenTimetable,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(0.82f)
                        .heightIn(min = 44.dp)
                        .testTag("open_timetable_${summary.teacher.canonicalKey}")
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Timetable",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
