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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.TeacherSubjectMapping
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.util.TeacherAllocationEngine
import com.example.util.UnifiedTeacherRecord
import java.util.Locale

private data class EditableAllocationRow(
    val className: String,
    val section: String,
    val subjectName: String,
    val periodsPerWeek: Int,
    val maxPeriodsPerDay: Int = 2,
    val existingMappingId: String = ""
)

/**
 * Dedicated Teacher Allocation Editor Modal opened directly when "Edit Allocation" is tapped
 * on any teacher card. Pre-fills that exact teacher's Wing, Class-Section(s), Subject(s),
 * Class Teacher status, and weekly period load, and saves immediately to Firestore.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeacherAllocationEditorDialog(
    teacher: UnifiedTeacherRecord,
    settings: SchoolSettings,
    students: List<Student>,
    existingMappings: List<TeacherSubjectMapping>,
    existingClassTeacherAssignments: List<ClassTeacherAssignment>,
    maxPeriodsPerWeek: Int = 36,
    isBusy: Boolean,
    onSaveAllocation: (
        teacher: UnifiedTeacherRecord,
        desiredSubjectItems: List<ClassSectionSubjectBatchItem>,
        desiredClassTeacherPair: Pair<String, String>?,
        removedClassTeacherAssignments: List<ClassTeacherAssignment>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val teacherMappings = remember(teacher, existingMappings) {
        existingMappings.filter { it.active && TeacherAllocationEngine.matchesMappingTeacher(it, teacher) }
    }
    val teacherCtAssignments = remember(teacher, existingClassTeacherAssignments) {
        existingClassTeacherAssignments.filter { ct ->
            ct.active && teacher.matchesTeacherReference(ct.teacherUserId, ct.teacherAuthUid, ct.teacherEmail)
        }
    }

    val initialWing = remember(teacherMappings, teacherCtAssignments) {
        val firstClass = teacherMappings.firstOrNull()?.className
            ?: teacherCtAssignments.firstOrNull()?.className
            ?: "6"
        SchoolWing.wingForClass(firstClass) ?: SchoolWing.MIDDLE
    }

    // Pre-index all class -> sections ONCE in O(S) so tapping Wing/Class chips is 0ms instant!
    val sectionsByClassCache = remember(settings, students) {
        val byClass = mutableMapOf<String, MutableSet<String>>()
        for (st in students) {
            val c = st.className.trim()
            val s = st.section.trim().uppercase(Locale.ROOT)
            if (c.isNotBlank() && s.isNotBlank()) {
                byClass.getOrPut(c) { linkedSetOf() }.add(s)
            }
        }
        val fallback = settings.effectiveSections.ifEmpty { listOf("A", "B", "C", "D") }
        val allClasses = (SchoolWing.entries.flatMap { it.classes } + settings.customClasses + byClass.keys).distinct()
        allClasses.associateWith { cls ->
            val fromSettings = settings.classSectionsMap[cls].orEmpty()
                .map { it.trim().uppercase(Locale.ROOT) }
                .filter { it.isNotBlank() }
            val merged = (fromSettings + byClass[cls].orEmpty()).distinct().sorted()
            merged.ifEmpty { fallback }
        }
    }
    fun fastSectionsFor(cls: String): List<String> =
        sectionsByClassCache[cls.trim()] ?: settings.effectiveSections.ifEmpty { listOf("A", "B", "C", "D") }

    var selectedWing by remember(teacher.canonicalKey) { mutableStateOf(initialWing) }
    var draftClass by remember(teacher.canonicalKey) {
        mutableStateOf(
            teacherMappings.firstOrNull()?.className
                ?: teacherCtAssignments.firstOrNull()?.className
                ?: initialWing.classes.firstOrNull().orEmpty()
        )
    }
    val availableSectionsForDraft = remember(draftClass, sectionsByClassCache) {
        fastSectionsFor(draftClass)
    }
    var draftSection by remember(teacher.canonicalKey) {
        mutableStateOf(
            teacherMappings.firstOrNull()?.section?.ifBlank { "A" }?.uppercase(Locale.ROOT)
                ?: teacherCtAssignments.firstOrNull()?.section?.ifBlank { "A" }?.uppercase(Locale.ROOT)
                ?: availableSectionsForDraft.firstOrNull().orEmpty().ifBlank { "A" }
        )
    }
    var draftSubject by remember(teacher.canonicalKey) {
        mutableStateOf(
            teacherMappings.firstOrNull()?.subjectName
                ?: classAppropriateSubjectsFor(draftClass).firstOrNull()
                ?: "Hindi"
        )
    }
    var customSubjectInput by remember(teacher.canonicalKey) { mutableStateOf("") }
    var draftPeriods by remember(teacher.canonicalKey) { mutableIntStateOf(6) }

    var rows by remember(teacher.canonicalKey, teacherMappings) {
        mutableStateOf(
            teacherMappings.map { m ->
                EditableAllocationRow(
                    className = m.className.trim(),
                    section = m.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT),
                    subjectName = m.subjectName.trim(),
                    periodsPerWeek = m.periodsPerWeek.coerceIn(1, 42),
                    maxPeriodsPerDay = m.maxPeriodsPerDay.coerceIn(1, 8),
                    existingMappingId = m.id
                )
            }
        )
    }

    var isClassTeacher by remember(teacher.canonicalKey, teacherCtAssignments) {
        mutableStateOf(teacherCtAssignments.isNotEmpty())
    }
    var ctClass by remember(teacher.canonicalKey, teacherCtAssignments) {
        mutableStateOf(
            teacherCtAssignments.firstOrNull()?.className?.ifBlank { draftClass } ?: draftClass
        )
    }
    val availableCtSections = remember(ctClass, sectionsByClassCache) {
        fastSectionsFor(ctClass)
    }
    var ctSection by remember(teacher.canonicalKey, teacherCtAssignments) {
        mutableStateOf(
            teacherCtAssignments.firstOrNull()?.section?.ifBlank { "A" }?.uppercase(Locale.ROOT)
                ?: availableCtSections.firstOrNull().orEmpty().ifBlank { "A" }
        )
    }

    val totalWeeklyLoad = rows.sumOf { it.periodsPerWeek }
    val isOverloaded = totalWeeklyLoad > maxPeriodsPerWeek

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        modifier = Modifier.testTag("teacher_allocation_editor_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "शिक्षक आवंटन संपादित करें",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${teacher.fullName} (${teacher.displayTeacherId})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { if (!isBusy) onDismiss() }) {
                    Icon(Icons.Rounded.Close, contentDescription = "बंद करें")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Weekly load status bar
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isOverloaded) CrimsonAbsent.copy(alpha = 0.12f) else EmeraldPresentContainer,
                    border = BorderStroke(1.dp, if (isOverloaded) CrimsonAbsent else EmeraldPresent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "कुल साप्ताहिक भार (Weekly Load)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isOverloaded) CrimsonAbsent else EmeraldPresent
                        )
                        Text(
                            text = "$totalWeeklyLoad / $maxPeriodsPerWeek पीरियड",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isOverloaded) CrimsonAbsent else EmeraldPresent
                        )
                    }
                }

                // Class Teacher toggle section
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "कक्षा शिक्षक (Class Teacher)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Switch(
                                checked = isClassTeacher,
                                onCheckedChange = { checked ->
                                    isClassTeacher = checked
                                    if (checked && ctClass.isBlank()) {
                                        ctClass = draftClass.ifBlank { "6" }
                                        ctSection = draftSection.ifBlank { "A" }
                                    }
                                },
                                modifier = Modifier.testTag("editor_class_teacher_switch")
                            )
                        }
                        if (isClassTeacher) {
                            Text(
                                text = "कक्षा-सेक्शन चुनें (वर्तमान: Class $ctClass-$ctSection)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                selectedWing.classes.forEach { cls ->
                                    FilterChip(
                                        selected = ctClass.equals(cls, ignoreCase = true),
                                        onClick = {
                                            ctClass = cls
                                            val secs = fastSectionsFor(cls)
                                            if (ctSection !in secs && secs.isNotEmpty()) ctSection = secs.first()
                                        },
                                        label = { Text(cls) }
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                availableCtSections.forEach { sec ->
                                    FilterChip(
                                        selected = ctSection.equals(sec, ignoreCase = true),
                                        onClick = { ctSection = sec },
                                        label = { Text("Sec $sec") }
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // 5-Wing Selector (supports Cross-Wing assignment!)
                Text(
                    text = "1. विंग चुनें (5 Wings — Cross-Wing Allowed)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SchoolWing.entries.forEach { wing ->
                        FilterChip(
                            selected = selectedWing == wing,
                            onClick = {
                                selectedWing = wing
                                if (draftClass !in wing.classes) {
                                    draftClass = wing.classes.firstOrNull().orEmpty()
                                    val secs = fastSectionsFor(draftClass)
                                    draftSection = secs.firstOrNull() ?: "A"
                                    val subjs = classAppropriateSubjectsFor(draftClass)
                                    if (draftSubject !in subjs && subjs.isNotEmpty()) draftSubject = subjs.first()
                                }
                            },
                            label = { Text(wing.englishLabel.replace(" Wing", ""), maxLines = 1) },
                            modifier = Modifier.testTag("editor_wing_${wing.name.lowercase()}")
                        )
                    }
                }

                // Class & Section in chosen Wing
                Text(
                    text = "2. कक्षा व सेक्शन चुनें (${selectedWing.hindiLabel})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    selectedWing.classes.forEach { cls ->
                        FilterChip(
                            selected = draftClass.equals(cls, ignoreCase = true),
                            onClick = {
                                draftClass = cls
                                val secs = fastSectionsFor(cls)
                                if (draftSection !in secs && secs.isNotEmpty()) draftSection = secs.first()
                            },
                            label = { Text("Class $cls") }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableSectionsForDraft.forEach { sec ->
                        FilterChip(
                            selected = draftSection.equals(sec, ignoreCase = true),
                            onClick = { draftSection = sec },
                            label = { Text("Sec $sec") }
                        )
                    }
                }

                // Subject & Weekly Periods
                Text(
                    text = "3. विषय व साप्ताहिक पीरियड जोड़ें",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                val subjectChoices = remember(draftClass) { classAppropriateSubjectsFor(draftClass) }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    subjectChoices.forEach { subj ->
                        FilterChip(
                            selected = draftSubject.equals(subj, ignoreCase = true),
                            onClick = {
                                draftSubject = subj
                                customSubjectInput = ""
                            },
                            label = { Text(subj) }
                        )
                    }
                }
                OutlinedTextField(
                    value = customSubjectInput,
                    onValueChange = {
                        customSubjectInput = it
                        if (it.isNotBlank()) draftSubject = it.trim()
                    },
                    label = { Text("अन्य विषय लिखें (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("पीरियड/सप्ताह:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = { if (draftPeriods > 1) draftPeriods-- }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "कम करें")
                        }
                        Text(
                            text = "$draftPeriods",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { if (draftPeriods < 36) draftPeriods++ }) {
                            Icon(Icons.Rounded.Add, contentDescription = "बढ़ाएँ")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val cleanSubj = (customSubjectInput.trim().ifBlank { draftSubject.trim() })
                            if (draftClass.isNotBlank() && draftSection.isNotBlank() && cleanSubj.isNotBlank()) {
                                val existsIdx = rows.indexOfFirst {
                                    it.className.equals(draftClass, ignoreCase = true) &&
                                        it.section.equals(draftSection, ignoreCase = true) &&
                                        it.subjectName.equals(cleanSubj, ignoreCase = true)
                                }
                                rows = if (existsIdx >= 0) {
                                    rows.toMutableList().apply {
                                        this[existsIdx] = this[existsIdx].copy(periodsPerWeek = draftPeriods)
                                    }
                                } else {
                                    rows + EditableAllocationRow(
                                        className = draftClass.trim(),
                                        section = draftSection.trim().uppercase(Locale.ROOT),
                                        subjectName = cleanSubj,
                                        periodsPerWeek = draftPeriods
                                    )
                                }
                                customSubjectInput = ""
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("editor_add_subject_row_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("जोड़ें (Add)")
                    }
                }

                HorizontalDivider()

                // Current Assigned Subject-Class-Period rows with inline +/- and delete
                Text(
                    text = "वर्तमान विषय-कक्षा आवंटन (${rows.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                if (rows.isEmpty()) {
                    Text(
                        text = "अभी कोई विषय-कक्षा पंक्ति नहीं जुड़ी है। ऊपर कक्षा व विषय चुनकर 'जोड़ें' दबाएँ।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        rows.forEachIndexed { idx, r ->
                            val rowWing = SchoolWing.wingForClass(r.className)?.englishLabel?.replace(" Wing", "").orEmpty()
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Class ${r.className}-${r.section} • ${r.subjectName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (rowWing.isNotBlank()) {
                                            Text(
                                                text = "$rowWing Wing • ${r.periodsPerWeek}p / week",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                if (r.periodsPerWeek > 1) {
                                                    rows = rows.toMutableList().apply {
                                                        this[idx] = r.copy(periodsPerWeek = r.periodsPerWeek - 1)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "कम", modifier = Modifier.size(16.dp))
                                        }
                                        Text(
                                            text = "${r.periodsPerWeek}p",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        IconButton(
                                            onClick = {
                                                if (r.periodsPerWeek < 36) {
                                                    rows = rows.toMutableList().apply {
                                                        this[idx] = r.copy(periodsPerWeek = r.periodsPerWeek + 1)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "बढ़ाएँ", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                rows = rows.toMutableList().apply { removeAt(idx) }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "हटाएँ",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val desiredItems = rows.map { r ->
                        ClassSectionSubjectBatchItem(
                            className = r.className,
                            section = r.section,
                            subjectName = r.subjectName,
                            periodsPerWeek = r.periodsPerWeek,
                            maxPeriodsPerDay = r.maxPeriodsPerDay,
                            existingMappingId = r.existingMappingId
                        )
                    }
                    val desiredCtPair = if (isClassTeacher && ctClass.isNotBlank() && ctSection.isNotBlank()) {
                        ctClass.trim() to ctSection.trim().uppercase(Locale.ROOT)
                    } else null
                    val removedCt = if (desiredCtPair == null) {
                        teacherCtAssignments
                    } else {
                        teacherCtAssignments.filterNot {
                            it.className.equals(desiredCtPair.first, ignoreCase = true) &&
                                it.section.equals(desiredCtPair.second, ignoreCase = true)
                        }
                    }
                    onSaveAllocation(teacher, desiredItems, desiredCtPair, removedCt)
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("editor_save_allocation_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                } else {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text("सेव करें (Save)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("रद्द करें")
            }
        }
    )
}
