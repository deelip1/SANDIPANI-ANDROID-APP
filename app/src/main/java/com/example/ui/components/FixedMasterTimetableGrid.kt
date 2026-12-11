package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FixedMasterClashSummary
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.SchoolWing
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.data.model.TimetableSwapSuggestion
import com.example.data.model.lessonPlanClassSortOrder
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.SaffronGold
import com.example.util.SandipaniMasterTimetableSeed
import com.example.util.TimetableAutoGenerator
import com.example.util.UnifiedTeacherRecord
import java.util.Locale

private fun Modifier.verticalRotated90(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.height, placeable.width) {
        placeable.place(
            x = -(placeable.width / 2 - placeable.height / 2),
            y = -(placeable.height / 2 - placeable.width / 2)
        )
    }
}

/**
 * Exact Fixed 6-Day Master Timetable Grid matching SVBP SANDIPANI HSS SHAJAPUR layout:
 * - Editable Header + Effective Date
 * - Real-time 0-Clash Status Bar (Teacher | Class | Activity clashes)
 * - Vertical Rotated PRAYER (10:30–11:00) and LUNCH TIME (01:20–01:50) columns
 * - Rows = Classes (6A–8D), Columns = P1..P6 + P7 (दक्षता locked school-wide)
 * - Cell format: "Teacher Name (Subject)" + weekly activity overlay tags (SAT-C, DM-MON, LIB-TUE)
 * - Red highlight on conflicts + 1-tap "Suggest Clash-Free Swap" dialog & manual cell editor
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FixedMasterTimetableGridSection(
    config: TimetableConfig,
    entries: List<TimetableEntry>,
    approvedTeachers: List<UnifiedTeacherRecord>,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    onSaveCellAcrossSixDays: (
        className: String,
        section: String,
        periodNumber: Int,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        subjectName: String,
        activityTags: String
    ) -> Unit,
    onExecuteSwapAcrossSixDays: (
        className: String,
        section: String,
        periodA: Int,
        periodB: Int
    ) -> Unit,
    onLoadSeedRequested: () -> Unit,
    selectedWing: SchoolWing? = null,
    availableWingClassSections: List<Pair<String, String>> = emptyList(),
    mappings: List<TeacherSubjectMapping> = emptyList(),
    onAutoArrangeFromMappings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val masterDay = remember(config) { config.activeDayEnums.firstOrNull() ?: SchoolDayOfWeek.MONDAY }
    val dayEntries = remember(entries, masterDay) {
        entries.filter { it.dayEnum == masterDay }.ifEmpty { entries }
    }
    val periodSlots = remember(config) { TimetableAutoGenerator.computePeriodTimeSlots(config) }
    // Global clash check across ALL 5 wings!
    val clashSummary: FixedMasterClashSummary = remember(entries, config) {
        TimetableAutoGenerator.validateFixedMasterGridClashes(entries, config)
    }
    val classRows = remember(dayEntries, availableWingClassSections, selectedWing) {
        val fromEntries = dayEntries.map {
            it.className.trim() to it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        }
        val fromWing = availableWingClassSections.map { (c, s) ->
            c.trim() to s.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
        }
        (fromEntries + fromWing)
            .filter { (cls, _) ->
                cls.isNotBlank() && (selectedWing == null || selectedWing.containsClass(cls))
            }
            .distinct()
            .sortedWith(
                compareBy<Pair<String, String>> { lessonPlanClassSortOrder(it.first) }
                    .thenBy { it.first }
                    .thenBy { it.second }
            )
    }

    var editingTarget by remember { mutableStateOf<Triple<String, String, Int>?>(null) }
    var swapDialogTarget by remember { mutableStateOf<Triple<String, String, Int>?>(null) }
    var showConflictDetails by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Real-Time Clash Status Bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("master_timetable_clash_status_bar")
                .clickable(enabled = !clashSummary.isZeroClash) { showConflictDetails = !showConflictDetails },
            shape = RoundedCornerShape(14.dp),
            color = if (clashSummary.isZeroClash) EmeraldPresent.copy(alpha = 0.12f) else CrimsonAbsent.copy(alpha = 0.12f),
            border = BorderStroke(
                1.dp,
                if (clashSummary.isZeroClash) EmeraldPresent.copy(alpha = 0.45f) else CrimsonAbsent.copy(alpha = 0.55f)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (clashSummary.isZeroClash) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = if (clashSummary.isZeroClash) EmeraldPresent else CrimsonAbsent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = clashSummary.statusBarText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (clashSummary.isZeroClash) EmeraldPresent else CrimsonAbsent
                        )
                        Text(
                            text = if (config.fixedSixDayMode) {
                                "All 6 Working Days (Mon–Sat Fixed Master) • ${classRows.size} Classes • ${periodSlots.size} Periods"
                            } else {
                                "Master Snapshot (${masterDay.hindiLabel}) • ${classRows.size} Classes"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!clashSummary.isZeroClash) {
                        Text(
                            text = if (showConflictDetails) "छिपाएँ" else "विवरण देखें",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = CrimsonAbsent
                        )
                    }
                }
                if (showConflictDetails && clashSummary.conflicts.isNotEmpty()) {
                    HorizontalDivider(color = CrimsonAbsent.copy(alpha = 0.25f))
                    clashSummary.conflicts.take(6).forEach { c ->
                        Text(
                            text = "• ${c.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAbsent
                        )
                    }
                }
            }
        }

        // 2. Empty state CTA to Auto-Arrange from Allocations OR 1-click load SVBP Sandipani Official Seed
        if (classRows.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = selectedWing?.let { "${it.hindiLabel} समय-सारिणी अभी खाली है" }
                            ?: "मास्टर समय-सारिणी अभी खाली है",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "मौजूदा शिक्षक-कक्षा-विषय आवंटन से एक क्लिक में 0-Clash ऑटो-अरेंज करें या SVBP मास्टर टाइमटेबल लोड करें।",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isPrincipalOrAdmin) {
                        if (onAutoArrangeFromMappings != null && mappings.isNotEmpty()) {
                            Button(
                                onClick = onAutoArrangeFromMappings,
                                enabled = !isBusy,
                                modifier = Modifier.testTag("empty_auto_arrange_from_allocations_btn")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("आवंटन से ऑटो-अरेंज करें (Auto-Arrange)")
                            }
                        }
                        OutlinedButton(
                            onClick = onLoadSeedRequested,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("empty_load_svbp_seed_button")
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SVBP मास्टर टाइमटेबल लोड करें (6A–8D)")
                        }
                    }
                }
            }
            return
        }

        // 3. Official School Header Banner (matches print header)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = selectedWing?.let {
                        "${config.headerTitle.ifBlank { SandipaniMasterTimetableSeed.DEFAULT_HEADER_TITLE }} • ${it.englishLabel.uppercase()}"
                    } ?: config.headerTitle.ifBlank { SandipaniMasterTimetableSeed.DEFAULT_HEADER_TITLE },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Effective Date: ${config.effectiveDate.ifBlank { SandipaniMasterTimetableSeed.DEFAULT_EFFECTIVE_DATE }} • Session: ${config.academicSession} • ${selectedWing?.hindiLabel ?: "सभी 5 विंग"} • ${if (isPrincipalOrAdmin) "सेल पर टैप कर संपादित करें" else "Read-Only"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // 4. Horizontally Scrollable Exact Landscape Master Grid
        val scrollState = rememberScrollState()
        val lunchAfter = config.lunchBreakAfterPeriod.coerceIn(1, (periodSlots.size - 1).coerceAtLeast(1))
        val showLunch = config.lunchBreakMinutes > 0 || config.lunchLabel.isNotBlank()
        val fixedPeriod = config.fixedSchoolWidePeriod
        val rowHeight = 72.dp
        val headerHeight = 46.dp
        val classColWidth = 54.dp
        val breakColWidth = 34.dp
        val periodColWidth = 136.dp
        val fixedColWidth = 96.dp
        val totalGridHeight = headerHeight + rowHeight * classRows.size

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fixed_master_timetable_grid_surface"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            ) {
                // Column A: Class Labels
                Column(modifier = Modifier.width(classColWidth)) {
                    GridHeaderBox(
                        title = "Class",
                        subtitle = "कक्षा",
                        width = classColWidth,
                        height = headerHeight
                    )
                    classRows.forEachIndexed { idx, (cls, sec) ->
                        Box(
                            modifier = Modifier
                                .width(classColWidth)
                                .height(rowHeight)
                                .background(
                                    if (idx % 2 == 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                )
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$cls$sec",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Column B: Vertical Rotated PRAYER Column
                VerticalBreakColumn(
                    label = "${config.prayerLabel.ifBlank { "PRAYER" }} (${config.prayerStartTime} – ${config.prayerEndTime})",
                    width = breakColWidth,
                    totalHeight = totalGridHeight
                )

                // Period Columns (with Vertical Rotated LUNCH TIME inserted after lunchAfter)
                periodSlots.forEach { slot ->
                    val isFixedP = fixedPeriod > 0 && slot.periodNumber == fixedPeriod
                    val colW = if (isFixedP) fixedColWidth else periodColWidth

                    Column(modifier = Modifier.width(colW)) {
                        GridHeaderBox(
                            title = if (isFixedP) "P${slot.periodNumber} • ${config.fixedSchoolWideLabel}" else "P${slot.periodNumber}",
                            subtitle = "${slot.startTime}–${slot.endTime}",
                            width = colW,
                            height = headerHeight,
                            isLocked = isFixedP
                        )
                        classRows.forEachIndexed { rIdx, (cls, sec) ->
                            val csKey = TimetableAutoGenerator.classSectionKeyOf(cls, sec)
                            val cellKey = "$csKey|${slot.periodNumber}"
                            val isConflicting = cellKey in clashSummary.conflictingCellKeys
                            val cell = dayEntries.firstOrNull {
                                it.className.trim().equals(cls, true) &&
                                    it.section.trim().ifBlank { "A" }.equals(sec, true) &&
                                    it.periodNumber == slot.periodNumber
                            }
                            val bgColor = when {
                                isConflicting -> CrimsonAbsent.copy(alpha = 0.14f)
                                isFixedP -> EmeraldPresent.copy(alpha = 0.10f)
                                rIdx % 2 == 1 -> MaterialTheme.colorScheme.surfaceContainerLowest
                                else -> MaterialTheme.colorScheme.surface
                            }
                            val borderColor = if (isConflicting) CrimsonAbsent else MaterialTheme.colorScheme.outlineVariant
                            val borderWidth = if (isConflicting) 1.5.dp else 0.5.dp

                            Box(
                                modifier = Modifier
                                    .width(colW)
                                    .height(rowHeight)
                                    .background(bgColor)
                                    .border(borderWidth, borderColor)
                                    .testTag("master_cell_${cls}${sec}_p${slot.periodNumber}")
                                    .clickable(enabled = isPrincipalOrAdmin && !isBusy) {
                                        if (isConflicting) {
                                            swapDialogTarget = Triple(cls, sec, slot.periodNumber)
                                        } else {
                                            editingTarget = Triple(cls, sec, slot.periodNumber)
                                        }
                                    }
                                    .padding(horizontal = 5.dp, vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isFixedP) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = EmeraldPresent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = cell?.subjectName?.ifBlank { config.fixedSchoolWideLabel } ?: config.fixedSchoolWideLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldPresent,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else if (cell != null) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = cell.teacherName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isConflicting) CrimsonAbsent else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "(${cell.subjectName})",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (cell.activityTags.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = SaffronGold.copy(alpha = 0.22f)
                                            ) {
                                                Text(
                                                    text = cell.activityTags,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF92400E),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (isConflicting) {
                                            Text(
                                                text = "⚠ Swap सुझाएँ",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                fontWeight = FontWeight.ExtraBold,
                                                color = CrimsonAbsent
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = if (isPrincipalOrAdmin) "+ जोड़ें" else "—",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }

                    if (showLunch && slot.periodNumber == lunchAfter) {
                        VerticalBreakColumn(
                            label = "${config.lunchLabel.ifBlank { "LUNCH TIME" }} (${config.lunchStartTime} – ${config.lunchEndTime})",
                            width = breakColWidth,
                            totalHeight = totalGridHeight
                        )
                    }
                }
            }
        }

        // 5. Principal Signature Print Footer Preview
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "स्वतः सिंक: कक्षा-वार व शिक्षक-वार व्यू",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "प्राचार्य हस्ताक्षर / Principal Signature",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    // Manual Cell Edit Dialog — ALL 166+ Active Teachers (Cross-Wing) + Live Search + Global 0-Clash Guard
    editingTarget?.let { (cls, sec, periodNum) ->
        val existing = dayEntries.firstOrNull {
            it.className.trim().equals(cls, true) &&
                it.section.trim().ifBlank { "A" }.equals(sec, true) &&
                it.periodNumber == periodNum
        }
        val mappedForThisCell = remember(mappings, cls, sec) {
            mappings.filter { m ->
                m.active &&
                    m.className.trim().equals(cls, ignoreCase = true) &&
                    m.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true)
            }
        }
        data class PickerTeacherOption(
            val teacherId: String,
            val authUid: String,
            val name: String,
            val subjectsLabel: String,
            val isMappedToThisClass: Boolean,
            val mappedSubjectForThisClass: String
        )
        val teacherChoices = remember(approvedTeachers, dayEntries, mappings, cls, sec) {
            val mappedByTeacherIdOrName = mappedForThisCell.associateBy { m ->
                m.teacherUserId.trim().uppercase(Locale.ROOT).ifBlank { m.teacherName.trim().lowercase(Locale.ROOT) }
            }
            val subjectsByTeacher = mappings.filter { it.active }.groupBy { m ->
                m.teacherUserId.trim().uppercase(Locale.ROOT).ifBlank { m.teacherName.trim().lowercase(Locale.ROOT) }
            }.mapValues { (_, list) -> list.map { it.subjectName.trim() }.distinct().joinToString(", ") }

            val seen = mutableSetOf<String>()
            val out = mutableListOf<PickerTeacherOption>()
            fun addOpt(id: String, uid: String, name: String, extraSubjects: List<String> = emptyList()) {
                val cleanName = name.trim()
                if (cleanName.isBlank()) return
                val dedupKey = id.trim().uppercase(Locale.ROOT).ifBlank { cleanName.lowercase(Locale.ROOT) }
                if (!seen.add(dedupKey)) return
                val matchMapped = mappedForThisCell.firstOrNull { m ->
                    (id.isNotBlank() && m.teacherUserId.equals(id, ignoreCase = true)) ||
                        (uid.isNotBlank() && m.teacherAuthUid == uid) ||
                        m.teacherName.trim().equals(cleanName, ignoreCase = true)
                }
                val subjList = (extraSubjects + listOfNotNull(subjectsByTeacher[id.trim().uppercase(Locale.ROOT)], subjectsByTeacher[cleanName.lowercase(Locale.ROOT)]))
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(", ")
                out += PickerTeacherOption(
                    teacherId = id.trim(),
                    authUid = uid.trim(),
                    name = cleanName,
                    subjectsLabel = subjList,
                    isMappedToThisClass = matchMapped != null || mappedByTeacherIdOrName.containsKey(dedupKey),
                    mappedSubjectForThisClass = matchMapped?.subjectName.orEmpty()
                )
            }
            // 1. ALL active school teachers across all 5 wings (all 166+ — zero cap!)
            approvedTeachers.forEach { t ->
                addOpt(t.displayTeacherId, t.authUid, t.fullName, t.assignedSubjects)
            }
            // 2. Any existing timetable grid teachers not already included
            dayEntries
                .filterNot { it.teacherUserId == SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_CODE }
                .forEach { e -> addOpt(e.teacherUserId, e.teacherAuthUid, e.teacherName, listOf(e.subjectName)) }
            // 3. Official seed teachers
            SandipaniMasterTimetableSeed.UNIQUE_TEACHERS.forEach { st ->
                addOpt(st.teacherCode, "", st.displayName)
            }
            out.sortedWith(compareByDescending<PickerTeacherOption> { it.isMappedToThisClass }.thenBy { it.name.lowercase(Locale.ROOT) })
        }

        var teacherSearch by remember(cls, sec, periodNum) { mutableStateOf("") }
        var teacherName by remember(cls, sec, periodNum) { mutableStateOf(existing?.teacherName.orEmpty()) }
        var teacherId by remember(cls, sec, periodNum) { mutableStateOf(existing?.teacherUserId.orEmpty()) }
        var teacherUid by remember(cls, sec, periodNum) { mutableStateOf(existing?.teacherAuthUid.orEmpty()) }
        var subjectName by remember(cls, sec, periodNum) { mutableStateOf(existing?.subjectName.orEmpty()) }
        var activityTags by remember(cls, sec, periodNum) { mutableStateOf(existing?.activityTags.orEmpty()) }

        val filteredTeachers = remember(teacherChoices, teacherSearch) {
            val q = teacherSearch.trim().lowercase(Locale.ROOT)
            if (q.isBlank()) teacherChoices
            else teacherChoices.filter { opt ->
                opt.name.lowercase(Locale.ROOT).contains(q) ||
                    opt.teacherId.lowercase(Locale.ROOT).contains(q) ||
                    opt.subjectsLabel.lowercase(Locale.ROOT).contains(q)
            }
        }

        // Live GLOBAL Cross-Wing 0-Clash check across all 5 wings!
        val globalClashWarning = remember(entries, config, cls, sec, periodNum, teacherUid, teacherId, teacherName) {
            if (teacherName.isBlank()) null
            else TimetableAutoGenerator.validateGlobalCrossWingCellAssignment(
                allEntries = entries,
                config = config,
                targetClassName = cls,
                targetSection = sec,
                periodNumber = periodNum,
                teacherAuthUid = teacherUid,
                teacherUserId = teacherId,
                teacherName = teacherName
            )
        }

        AlertDialog(
            onDismissRequest = { editingTarget = null },
            title = {
                val wLabel = SchoolWing.wingForClass(cls)?.englishLabel?.let { " • $it" }.orEmpty()
                Text(
                    text = "कक्षा $cls$sec — P$periodNum$wLabel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = teacherSearch,
                        onValueChange = { teacherSearch = it },
                        placeholder = { Text("शिक्षक नाम, ID (TR...) या विषय खोजें (${teacherChoices.size} शिक्षक)") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("master_cell_teacher_search_input")
                    )
                    Text(
                        text = "सक्रिय शिक्षक (Cross-Wing): ${filteredTeachers.size} / ${teacherChoices.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 90.dp, max = 180.dp)
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(filteredTeachers, key = { "${it.teacherId}_${it.name}" }) { opt ->
                                val isSel = teacherName.equals(opt.name, ignoreCase = true) &&
                                    (opt.teacherId.isBlank() || teacherId.isBlank() || teacherId.equals(opt.teacherId, ignoreCase = true))
                                val busyConflict = TimetableAutoGenerator.validateGlobalCrossWingCellAssignment(
                                    allEntries = entries,
                                    config = config,
                                    targetClassName = cls,
                                    targetSection = sec,
                                    periodNumber = periodNum,
                                    teacherAuthUid = opt.authUid,
                                    teacherUserId = opt.teacherId,
                                    teacherName = opt.name
                                )
                                Surface(
                                    onClick = {
                                        teacherName = opt.name
                                        teacherId = opt.teacherId
                                        teacherUid = opt.authUid
                                        if (opt.mappedSubjectForThisClass.isNotBlank() && subjectName.isBlank()) {
                                            subjectName = opt.mappedSubjectForThisClass
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        isSel -> MaterialTheme.colorScheme.primaryContainer
                                        busyConflict != null -> CrimsonAbsent.copy(alpha = 0.08f)
                                        opt.isMappedToThisClass -> EmeraldPresent.copy(alpha = 0.10f)
                                        else -> MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val taughtWings = TimetableAutoGenerator.wingsTaughtByTeacher(
                                            entries = entries,
                                            config = config,
                                            teacherAuthUid = opt.authUid,
                                            teacherUserId = opt.teacherId,
                                            teacherName = opt.name
                                        )
                                        val otherWingTag = taughtWings
                                            .filter { it != SchoolWing.wingForClass(cls) }
                                            .joinToString(", ") { it.englishLabel.removeSuffix(" Wing") }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = opt.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = listOfNotNull(
                                                    opt.teacherId.takeIf { it.isNotBlank() },
                                                    opt.subjectsLabel.takeIf { it.isNotBlank() },
                                                    otherWingTag.takeIf { it.isNotBlank() }?.let { "Cross-Wing: $it" }
                                                ).joinToString(" • ").ifBlank { "Active Teacher" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (busyConflict != null) {
                                            Text(
                                                text = if (busyConflict.startsWith("Cross-Wing")) "Cross-Wing व्यस्त" else "व्यस्त",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = CrimsonAbsent
                                            )
                                        } else if (opt.isMappedToThisClass) {
                                            Text(
                                                text = "आवंटित ✓",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldPresent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (globalClashWarning != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonAbsent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, CrimsonAbsent.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(18.dp))
                                Text(
                                    text = globalClashWarning,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = CrimsonAbsent
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = subjectName,
                        onValueChange = { subjectName = it },
                        label = { Text("विषय (Subject)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = activityTags,
                        onValueChange = { activityTags = it },
                        label = { Text("गतिविधि टैग (उदा. SAT-C, DM-MON, LIB-TUE)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            editingTarget = null
                            swapDialogTarget = Triple(cls, sec, periodNum)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("टकराव-मुक्त Swap सुझाव देखें")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (teacherName.isNotBlank() && subjectName.isNotBlank() && globalClashWarning == null) {
                            onSaveCellAcrossSixDays(
                                cls,
                                sec,
                                periodNum,
                                teacherId.ifBlank { "TCH-${teacherName.trim().hashCode()}" },
                                teacherUid,
                                teacherName.trim(),
                                subjectName.trim(),
                                activityTags.trim()
                            )
                            editingTarget = null
                        }
                    },
                    enabled = teacherName.isNotBlank() && subjectName.isNotBlank() && globalClashWarning == null,
                    modifier = Modifier.testTag("master_cell_save_btn")
                ) {
                    Text("सभी 6 दिन सेव करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTarget = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    // Clash-Free Swap Suggestion Dialog
    swapDialogTarget?.let { (cls, sec, periodNum) ->
        val suggestions: List<TimetableSwapSuggestion> = remember(entries, cls, sec, periodNum, config) {
            TimetableAutoGenerator.suggestClashFreeSwaps(entries, cls, sec, periodNum, config)
        }
        AlertDialog(
            onDismissRequest = { swapDialogTarget = null },
            title = {
                Text(
                    text = "टकराव-मुक्त Swap सुझाव (कक्षा $cls$sec • P$periodNum)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (suggestions.isEmpty()) {
                        Text(
                            text = "इस सेल के लिए स्वतः कोई अतिरिक्त टकराव-घटाने वाला Swap नहीं मिला। आप सेल को सीधे संपादित कर सकते हैं।",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        suggestions.forEach { sug ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldPresent.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onExecuteSwapAcrossSixDays(cls, sec, sug.sourcePeriod, sug.targetPeriod)
                                        swapDialogTarget = null
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = sug.explanation,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPresent
                                    )
                                    Text(
                                        text = "P${sug.sourcePeriod}: ${sug.sourceSubjectTeacher}  ↔  P${sug.targetPeriod}: ${sug.targetSubjectTeacher}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        swapDialogTarget = null
                        editingTarget = Triple(cls, sec, periodNum)
                    }
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("मैनुअल संपादित करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { swapDialogTarget = null }) {
                    Text("बंद करें")
                }
            }
        )
    }
}

@Composable
private fun GridHeaderBox(
    title: String,
    subtitle: String,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    isLocked: Boolean = false
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .background(if (isLocked) EmeraldPresent else MaterialTheme.colorScheme.primary)
            .border(0.5.dp, Color.White.copy(alpha = 0.35f))
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VerticalBreakColumn(
    label: String,
    width: androidx.compose.ui.unit.Dp,
    totalHeight: androidx.compose.ui.unit.Dp
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(totalHeight)
            .background(SaffronGold.copy(alpha = 0.20f))
            .border(0.75.dp, SaffronGold.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            modifier = Modifier
                .verticalRotated90()
                .rotate(-90f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF92400E),
            maxLines = 1,
            softWrap = false
        )
    }
}
