package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassSectionSubjectBatchItem
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.OnSaffronContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.TeacherAllocationEngine
import com.example.util.UnifiedTeacherRecord
import java.util.Locale

/**
 * Dynamic class-appropriate subject catalogue:
 * - Primary (Nursery–5): Hindi, English, Mathematics, EVS, Art & Craft, GK, Computer, PT
 * - Middle (6–8): Hindi, English, Mathematics, Science, Social Science, Sanskrit, Computer, GK, Art & Craft, Physical Education
 * - High School (9–10): Hindi, English, Mathematics, Science, Social Science, Sanskrit, IT/Computer, Vocational
 * - Higher Secondary (11–12): Hindi, English, Physics, Chemistry, Mathematics, Biology, Accountancy, Business Studies, Economics, History, Geography, Political Science, Computer Science
 */
fun classAppropriateSubjectsFor(className: String): List<String> {
    val clean = className.trim().uppercase(Locale.ROOT)
    val num = clean.toIntOrNull()
    return when {
        num == null || num <= 5 -> listOf(
            "Hindi", "English", "Mathematics", "EVS", "General Knowledge",
            "Computer", "Art & Craft", "Physical Education"
        )
        num in 6..8 -> listOf(
            "Hindi", "English", "Mathematics", "Science", "Social Science",
            "Sanskrit", "Computer", "General Knowledge", "Art & Craft", "Physical Education"
        )
        num in 9..10 -> listOf(
            "Hindi", "English", "Mathematics", "Science", "Social Science",
            "Sanskrit", "IT / Computer", "Physical Education"
        )
        else -> listOf(
            "Hindi", "English", "Physics", "Chemistry", "Mathematics", "Biology",
            "Accountancy", "Business Studies", "Economics",
            "History", "Geography", "Political Science", "Computer Science"
        )
    }
}

/**
 * Guided 6-Step Multi-Subject Teacher Allocation & Transactional Edit Wizard:
 * Step 1: Select Teacher (auto-hydrates all existing assignments so editing never duplicates!)
 * Step 2: Multi-Select Classes
 * Step 3: Per-Class Multi-Select Sections
 * Step 4: Per-(Class, Section) Multi-Select Subjects (supports multiple subjects in the SAME section!)
 * Step 5: Per-Assignment Weekly Periods & Max Periods/Day configuration
 * Step 6: Transactional Diff Review (+Added / ~Updated / -Removed + Timetable Sync Impact) & Save
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MultiSubjectAssignmentWizardCard(
    approvedTeachers: List<UnifiedTeacherRecord>,
    settings: SchoolSettings,
    students: List<Student>,
    existingMappings: List<TeacherSubjectMapping>,
    isBusy: Boolean,
    onSaveMultiSubjectBatch: (
        teacher: UnifiedTeacherRecord,
        items: List<ClassSectionSubjectBatchItem>,
        onDone: (Boolean, String) -> Unit
    ) -> Unit,
    preselectedTeacherKey: String? = null,
    externalJumpStepToken: Int = 0,
    timetableEntries: List<TimetableEntry> = emptyList(),
    onReconcileTeacherAllocations: ((
        teacher: UnifiedTeacherRecord,
        desiredItems: List<ClassSectionSubjectBatchItem>,
        onDone: (Boolean, String) -> Unit
    ) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var currentStep by remember { mutableIntStateOf(1) }
    var teacherQuery by remember { mutableStateOf("") }
    var selectedTeacherKey by remember(approvedTeachers) {
        mutableStateOf(
            preselectedTeacherKey?.takeIf { key -> approvedTeachers.any { it.canonicalKey == key } }
                ?: approvedTeachers.firstOrNull()?.canonicalKey.orEmpty()
        )
    }

    // Respond to "Edit Allocation" tapped from the Dashboard Directory
    LaunchedEffect(preselectedTeacherKey, externalJumpStepToken) {
        if (!preselectedTeacherKey.isNullOrBlank() &&
            approvedTeachers.any { it.canonicalKey == preselectedTeacherKey }
        ) {
            selectedTeacherKey = preselectedTeacherKey
            if (externalJumpStepToken > 0) {
                currentStep = 4
            }
        }
    }

    var selectedClasses by remember { mutableStateOf<Set<String>>(emptySet()) }
    var sectionsByClass by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    // Key: "Class|Section" -> Set of subject names
    var subjectsByClassSection by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    // Key: "Class|Section|subjectLower" -> periodsPerWeek
    var periodsByItemKey by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    // Key: "Class|Section|subjectLower" -> maxPeriodsPerDay
    var maxPerDayByItemKey by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var defaultPeriodsPerWeek by remember { mutableIntStateOf(6) }
    var customSubjectInput by remember { mutableStateOf("") }
    var customSubjectsExtra by remember { mutableStateOf<List<String>>(emptyList()) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }

    val selectedTeacher = remember(approvedTeachers, selectedTeacherKey) {
        approvedTeachers.firstOrNull { it.canonicalKey == selectedTeacherKey }
    }

    val existingForSelectedTeacher = remember(selectedTeacher, existingMappings) {
        val t = selectedTeacher ?: return@remember emptyList()
        existingMappings.filter { it.active && TeacherAllocationEngine.matchesMappingTeacher(it, t) }
    }

    // Hydrate wizard state from live Firestore allocations whenever teacher changes (seamless Edit without duplicates!)
    LaunchedEffect(selectedTeacherKey, existingForSelectedTeacher) {
        if (selectedTeacher == null) return@LaunchedEffect
        val clsSet = existingForSelectedTeacher.map { it.className.trim() }.filter { it.isNotBlank() }.toSet()
        val secMap = existingForSelectedTeacher
            .groupBy({ it.className.trim() }, { it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) })
            .mapValues { (_, list) -> list.toSet() }
        val subjMap = existingForSelectedTeacher
            .groupBy({ "${it.className.trim()}|${it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)}" }, { it.subjectName.trim() })
            .mapValues { (_, list) -> list.filter { it.isNotBlank() }.toSet() }
        val pMap = existingForSelectedTeacher.associate { m ->
            TeacherAllocationEngine.mappingIdentityKey(m.className, m.section, m.subjectName) to m.periodsPerWeek.coerceIn(1, 42)
        }
        val dMap = existingForSelectedTeacher.associate { m ->
            TeacherAllocationEngine.mappingIdentityKey(m.className, m.section, m.subjectName) to m.maxPeriodsPerDay.coerceIn(1, 8)
        }
        val extraSubjs = existingForSelectedTeacher
            .filter { m -> m.subjectName.trim() !in classAppropriateSubjectsFor(m.className) }
            .map { it.subjectName.trim() }
            .distinct()

        selectedClasses = clsSet
        sectionsByClass = secMap
        subjectsByClassSection = subjMap
        periodsByItemKey = pMap
        maxPerDayByItemKey = dMap
        if (extraSubjs.isNotEmpty()) {
            customSubjectsExtra = (customSubjectsExtra + extraSubjs).distinct()
        }
    }

    // Pre-index all class -> sections in ONE O(S) pass (eliminates repeated 1500+ student scans on every tap!)
    val sectionsByClassCache = remember(settings, students) {
        val studentSectionsByClass = mutableMapOf<String, MutableSet<String>>()
        for (st in students) {
            val c = st.className.trim()
            val s = st.section.trim().uppercase(Locale.ROOT)
            if (c.isNotBlank() && s.isNotBlank()) {
                studentSectionsByClass.getOrPut(c) { linkedSetOf() }.add(s)
            }
        }
        val baseClasses = listOf("Nursery", "LKG", "UKG", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12")
        val allCls = (baseClasses + settings.customClasses + studentSectionsByClass.keys)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        allCls.associateWith { cls ->
            val fromSettings = settings.classSectionsMap[cls].orEmpty()
                .map { it.trim().uppercase(Locale.ROOT) }
                .filter { it.isNotBlank() }
            val fromStudents = studentSectionsByClass[cls].orEmpty()
            val merged = (fromSettings + fromStudents).distinct().sorted()
            merged.ifEmpty { settings.effectiveSections.ifEmpty { listOf("A", "B", "C", "D") } }
        }
    }

    val allClasses = remember(sectionsByClassCache) {
        sectionsByClassCache.keys.toList()
    }

    // Pre-compute saved active mapping count per teacher ONCE (eliminates O(T*M) inside LazyColumn items!)
    val savedMappingCountByTeacherKey = remember(approvedTeachers, existingMappings) {
        val activeMaps = existingMappings.filter { it.active }
        if (activeMaps.isEmpty()) return@remember emptyMap<String, Int>()
        val byUid = activeMaps.filter { it.teacherAuthUid.isNotBlank() }.groupingBy { it.teacherAuthUid.trim() }.eachCount()
        val byUserId = activeMaps.filter { it.teacherUserId.isNotBlank() }.groupingBy { it.teacherUserId.trim().lowercase(Locale.ROOT) }.eachCount()
        val byEmail = activeMaps.filter { it.teacherEmail.isNotBlank() }.groupingBy { it.teacherEmail.trim().lowercase(Locale.ROOT) }.eachCount()
        approvedTeachers.associate { t ->
            val count = maxOf(
                if (t.authUid.isNotBlank()) byUid[t.authUid.trim()] ?: 0 else 0,
                if (t.displayTeacherId.isNotBlank()) byUserId[t.displayTeacherId.trim().lowercase(Locale.ROOT)] ?: 0 else 0,
                if (t.normalizedEmail.isNotBlank()) byEmail[t.normalizedEmail.trim().lowercase(Locale.ROOT)] ?: 0 else 0
            )
            t.canonicalKey to count
        }
    }

    val filteredTeachers = remember(approvedTeachers, teacherQuery) {
        val q = teacherQuery.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) approvedTeachers
        else approvedTeachers.filter { t ->
            t.fullName.lowercase(Locale.ROOT).contains(q) ||
                t.displayTeacherId.lowercase(Locale.ROOT).contains(q) ||
                t.normalizedEmail.contains(q) ||
                t.assignedSubjects.any { it.lowercase(Locale.ROOT).contains(q) } ||
                t.designation.lowercase(Locale.ROOT).contains(q)
        }
    }

    val selectedClassSectionPairs = remember(selectedClasses, sectionsByClass) {
        selectedClasses.sortedWith(compareBy<String> { it.toIntOrNull() ?: 99 }.thenBy { it })
            .flatMap { cls ->
                val secs = sectionsByClass[cls].orEmpty().sorted()
                secs.map { sec -> cls to sec }
            }
    }

    val desiredItems = remember(
        selectedClassSectionPairs,
        subjectsByClassSection,
        periodsByItemKey,
        maxPerDayByItemKey,
        defaultPeriodsPerWeek
    ) {
        selectedClassSectionPairs.flatMap { (cls, sec) ->
            val pairKey = "$cls|$sec"
            subjectsByClassSection[pairKey].orEmpty().sorted().map { subj ->
                val idKey = TeacherAllocationEngine.mappingIdentityKey(cls, sec, subj)
                ClassSectionSubjectBatchItem(
                    className = cls,
                    section = sec,
                    subjectName = subj,
                    periodsPerWeek = (periodsByItemKey[idKey] ?: defaultPeriodsPerWeek).coerceIn(1, 42),
                    maxPeriodsPerDay = (maxPerDayByItemKey[idKey] ?: 2).coerceIn(1, 8)
                )
            }
        }
    }

    val reconcilePlan = remember(selectedTeacher, existingForSelectedTeacher, desiredItems, timetableEntries) {
        val t = selectedTeacher ?: return@remember null
        TeacherAllocationEngine.planReconciliation(
            teacher = t,
            existingMappingsForTeacher = existingForSelectedTeacher,
            desiredItems = desiredItems,
            allTimetableEntries = timetableEntries
        )
    }

    val totalDesiredWeeklyPeriods = remember(desiredItems) {
        desiredItems.sumOf { it.periodsPerWeek }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("multi_subject_wizard_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "बहु-विषय शिक्षक आवंटन व संपादन विज़ार्ड (6-Step Allocation Editor)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "एक ही कक्षा में अनेक विषय + अनेक कक्षाएँ — बिना डुप्लीकेट किए सुरक्षित अपडेट",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Step $currentStep / 6",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // 6-Step Indicator Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val labels = listOf("1.शिक्षक", "2.कक्षा", "3.सेक्शन", "4.विषय", "5.पीरियड", "6.सेव")
                labels.forEachIndexed { idx, label ->
                    val stepNum = idx + 1
                    val isCurrent = currentStep == stepNum
                    val isDone = currentStep > stepNum
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = when {
                            isCurrent -> MaterialTheme.colorScheme.primary
                            isDone -> EmeraldPresent.copy(alpha = 0.16f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        onClick = {
                            if (selectedTeacher != null && (stepNum <= currentStep || (stepNum <= 4 && selectedClassSectionPairs.isNotEmpty()))) {
                                currentStep = stepNum
                            }
                        }
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isCurrent -> MaterialTheme.colorScheme.onPrimary
                                isDone -> EmeraldPresent
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider()

            when (currentStep) {
                1 -> {
                    Text(
                        text = "चरण 1: शिक्षक चुनें (Select Teacher — Existing Assignments Auto-Loaded)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = teacherQuery,
                        onValueChange = { teacherQuery = it },
                        label = { Text("शिक्षक का नाम / Employee ID / विषय खोजें") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wizard_teacher_search")
                    )
                    Text(
                        text = "कुल ${filteredTeachers.size} / ${approvedTeachers.size} सक्रिय शिक्षक उपलब्ध (सभी विंग)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredTeachers, key = { it.canonicalKey }) { teacher ->
                            val isSel = teacher.canonicalKey == selectedTeacherKey
                            val savedCount = savedMappingCountByTeacherKey[teacher.canonicalKey] ?: 0
                            Surface(
                                onClick = { selectedTeacherKey = teacher.canonicalKey },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wizard_teacher_${teacher.canonicalKey}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (isSel) Icons.Rounded.CheckCircle else Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = teacher.fullName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append(teacher.displayTeacherId)
                                                    if (teacher.assignedSubjects.isNotEmpty()) {
                                                        append(" • ")
                                                        append(teacher.assignedSubjects.take(2).joinToString(", "))
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (savedCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = EmeraldPresent.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "$savedCount विषय",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldPresent,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (selectedTeacher != null && existingForSelectedTeacher.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EmeraldPresent.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "पहले से सेव आवंटन लोड किए गए: ${existingForSelectedTeacher.size} विषय-कक्षा मैपिंग (${existingForSelectedTeacher.sumOf { it.periodsPerWeek }} पीरियड/सप्ताह)। अगले चरणों में आप सीधे जोड़ या संशोधित कर सकते हैं।",
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldPresent
                            )
                        }
                    }
                }

                2 -> {
                    Text(
                        text = "चरण 2: एक या अधिक कक्षाएँ चुनें (${selectedTeacher?.fullName.orEmpty()})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "प्रत्येक चुनी कक्षा के अनुसार विषय स्वतः लोड होंगे (Primary / Middle / High / Higher Secondary)।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allClasses.forEach { cls ->
                            val isSel = cls in selectedClasses
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedClasses = if (isSel) selectedClasses - cls else selectedClasses + cls
                                    if (!isSel && sectionsByClass[cls].isNullOrEmpty()) {
                                        val defaultSecs = sectionsByClassCache[cls] ?: listOf("A")
                                        sectionsByClass = sectionsByClass + (cls to setOf(defaultSecs.firstOrNull() ?: "A"))
                                    } else if (isSel) {
                                        sectionsByClass = sectionsByClass - cls
                                        subjectsByClassSection = subjectsByClassSection.filterKeys { !it.startsWith("$cls|") }
                                    }
                                },
                                label = { Text("कक्षा $cls") },
                                modifier = Modifier.testTag("wizard_class_$cls")
                            )
                        }
                    }
                }

                3 -> {
                    Text(
                        text = "चरण 3: प्रत्येक चुनी कक्षा के सेक्शन चुनें (Select Sections)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    selectedClasses.sortedWith(compareBy<String> { it.toIntOrNull() ?: 99 }.thenBy { it }).forEach { cls ->
                        val availSecs = sectionsByClassCache[cls] ?: listOf("A", "B", "C", "D")
                        val chosenSecs = sectionsByClass[cls].orEmpty()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "कक्षा $cls के सेक्शन:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                availSecs.forEach { sec ->
                                    val isSel = sec in chosenSecs
                                    FilterChip(
                                        selected = isSel,
                                        onClick = {
                                            val updated = if (isSel) chosenSecs - sec else chosenSecs + sec
                                            sectionsByClass = sectionsByClass + (cls to updated)
                                            if (isSel) {
                                                subjectsByClassSection = subjectsByClassSection - "$cls|$sec"
                                            }
                                        },
                                        label = { Text("Section $sec") },
                                        modifier = Modifier.testTag("wizard_sec_${cls}_$sec")
                                    )
                                }
                            }
                        }
                    }
                }

                4 -> {
                    Text(
                        text = "चरण 4: प्रत्येक कक्षा-सेक्शन के विषय चुनें (Multi-Subject per Section)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "एक ही कक्षा-सेक्शन में एक से अधिक विषय चुन सकते हैं (जैसे कक्षा 6-A में English + Science)।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customSubjectInput,
                            onValueChange = { customSubjectInput = it },
                            label = { Text("अतिरिक्त विषय जोड़ें (Custom Subject)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val clean = customSubjectInput.trim()
                                if (clean.isNotBlank() && clean !in customSubjectsExtra) {
                                    customSubjectsExtra = customSubjectsExtra + clean
                                    customSubjectInput = ""
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("जोड़ें")
                        }
                    }

                    selectedClassSectionPairs.forEach { (cls, sec) ->
                        val pairKey = "$cls|$sec"
                        val chosenSubjs = subjectsByClassSection[pairKey].orEmpty()
                        val classSubjects = (classAppropriateSubjectsFor(cls) + customSubjectsExtra).distinct()
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.School,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "कक्षा $cls - सेक्शन $sec (${chosenSubjs.size} विषय चयनित)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    classSubjects.forEach { subj ->
                                        val isSel = subj in chosenSubjs
                                        FilterChip(
                                            selected = isSel,
                                            onClick = {
                                                val updated = if (isSel) chosenSubjs - subj else chosenSubjs + subj
                                                subjectsByClassSection = subjectsByClassSection + (pairKey to updated)
                                            },
                                            label = { Text(subj) },
                                            modifier = Modifier.testTag("wizard_subj_${cls}_${sec}_$subj")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                5 -> {
                    Text(
                        text = "चरण 5: विषयवार साप्ताहिक पीरियड व दैनिक सीमा (Weekly & Daily Limits)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("सभी पर डिफ़ॉल्ट:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        listOf(4, 5, 6).forEach { count ->
                            FilterChip(
                                selected = defaultPeriodsPerWeek == count,
                                onClick = {
                                    defaultPeriodsPerWeek = count
                                    val updated = periodsByItemKey.toMutableMap()
                                    desiredItems.forEach { item ->
                                        updated[TeacherAllocationEngine.mappingIdentityKey(item.className, item.section, item.subjectName)] = count
                                    }
                                    periodsByItemKey = updated
                                },
                                label = { Text("$count/सप्ताह") }
                            )
                        }
                    }

                    Text(
                        text = "कुल साप्ताहिक शिक्षण भार: $totalDesiredWeeklyPeriods पीरियड (${desiredItems.size} विषय-कक्षा आवंटन)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (totalDesiredWeeklyPeriods > 36) CrimsonAbsent else MaterialTheme.colorScheme.primary
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        desiredItems.forEach { item ->
                            val idKey = TeacherAllocationEngine.mappingIdentityKey(item.className, item.section, item.subjectName)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "कक्षा ${item.className}-${item.section} • ${item.subjectName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "अधिकतम ${item.maxPeriodsPerDay} पीरियड/दिन",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                val next = (item.periodsPerWeek - 1).coerceAtLeast(1)
                                                periodsByItemKey = periodsByItemKey + (idKey to next)
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "कम करें")
                                        }
                                        Text(
                                            text = "${item.periodsPerWeek}p/w",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        IconButton(
                                            onClick = {
                                                val next = (item.periodsPerWeek + 1).coerceAtMost(18)
                                                periodsByItemKey = periodsByItemKey + (idKey to next)
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "बढ़ाएं")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                6 -> {
                    Text(
                        text = "चरण 6: समीक्षा व सुरक्षित सेव (Transactional Review & Save)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "शिक्षक: ${selectedTeacher?.fullName.orEmpty()} (${selectedTeacher?.displayTeacherId.orEmpty()}) • कुल $totalDesiredWeeklyPeriods पीरियड/सप्ताह",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (reconcilePlan != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(shape = RoundedCornerShape(8.dp), color = EmeraldPresent.copy(alpha = 0.14f)) {
                                Text(
                                    "+${reconcilePlan.toCreate.size} नए",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPresent
                                )
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                Text(
                                    "~${reconcilePlan.toUpdate.size} अपडेट (0 डुप्लीकेट)",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (reconcilePlan.toRemove.isNotEmpty()) {
                                Surface(shape = RoundedCornerShape(8.dp), color = CrimsonAbsent.copy(alpha = 0.14f)) {
                                    Text(
                                        "-${reconcilePlan.toRemove.size} हटाए जाएंगे",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = CrimsonAbsent
                                    )
                                }
                            }
                        }

                        if (reconcilePlan.affectedTimetableEntries.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SaffronContainer,
                                border = BorderStroke(1.dp, SaffronGold)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = OnSaffronContainer)
                                    Text(
                                        text = "${reconcilePlan.affectedTimetableEntries.size} मौजूदा टाइमटेबल स्लॉट डिलीट नहीं होंगे — उन्हें 'समीक्षा आवश्यक (REVIEW_REQUIRED)' चिह्नित किया जाएगा। कक्षा शिक्षक आवंटन पूर्णतः सुरक्षित रहेगा।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnSaffronContainer
                                    )
                                }
                            }
                        }
                    }

                    desiredItems.groupBy { "${it.className}-${it.section}" }.forEach { (csKey, items) ->
                        Text(
                            text = "• कक्षा $csKey: ${items.joinToString(", ") { "${it.subjectName} (${it.periodsPerWeek}p/w, max ${it.maxPeriodsPerDay}/d)" }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (reconcilePlan != null && !reconcilePlan.hasChanges) {
                        Text(
                            text = "सभी आवंटन पहले से अद्यतन हैं (कोई नया परिवर्तन नहीं)।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!feedbackMsg.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldPresent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = feedbackMsg.orEmpty(),
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldPresent
                    )
                }
            }

            // Navigation footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { if (currentStep > 1) currentStep-- },
                    enabled = currentStep > 1 && !isBusy,
                    modifier = Modifier.testTag("wizard_prev_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("पिछला")
                }

                if (currentStep < 6) {
                    val canProceed = when (currentStep) {
                        1 -> selectedTeacher != null
                        2 -> selectedClasses.isNotEmpty() || existingForSelectedTeacher.isNotEmpty()
                        3 -> selectedClassSectionPairs.isNotEmpty() || existingForSelectedTeacher.isNotEmpty()
                        4 -> desiredItems.isNotEmpty() || existingForSelectedTeacher.isNotEmpty()
                        5 -> desiredItems.isNotEmpty() || existingForSelectedTeacher.isNotEmpty()
                        else -> false
                    }
                    Button(
                        onClick = { currentStep++ },
                        enabled = canProceed && !isBusy,
                        modifier = Modifier.testTag("wizard_next_btn")
                    ) {
                        Text("अगला चरण")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                } else {
                    val hasChanges = reconcilePlan?.hasChanges == true
                    Button(
                        onClick = {
                            val teacher = selectedTeacher ?: return@Button
                            if (onReconcileTeacherAllocations != null) {
                                onReconcileTeacherAllocations(teacher, desiredItems) { ok, msg ->
                                    feedbackMsg = msg
                                    if (ok) currentStep = 1
                                }
                            } else {
                                onSaveMultiSubjectBatch(teacher, desiredItems) { ok, msg ->
                                    feedbackMsg = msg
                                    if (ok) currentStep = 1
                                }
                            }
                        },
                        enabled = selectedTeacher != null && hasChanges && !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                        modifier = Modifier.testTag("wizard_save_all_btn")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("आवंटन सेव करें (${desiredItems.size} विषय)")
                    }
                }
            }
        }
    }
}
