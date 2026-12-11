package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.data.model.ClassSectionSubjectBatchItem
import com.example.ui.components.MultiSubjectAssignmentWizardCard
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Verified
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.NotificationExpiryPreset
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.ui.components.AutoPrepareTimetableFromMappingsCard
import com.example.ui.components.CentralizedTeacherPermissionsTab
import com.example.ui.components.NotificationExpirySelectorCard
import com.example.ui.components.TeacherAllocationDashboardSection
import com.example.ui.components.TeacherAllocationEditorDialog
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnSaffronContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.TeacherActivationStatus
import com.example.util.TeacherAllocationEngine
import com.example.util.UnifiedTeacherRecord
import java.util.Locale

private enum class AssignmentRoleMode(val labelHi: String, val labelEn: String) {
    CLASS_TEACHER("कक्षा शिक्षक", "Class Teacher"),
    SUBJECT_TEACHER("विषय शिक्षक", "Subject Teacher"),
    BOTH("दोनों (कक्षा + विषय)", "Both Class & Subject Teacher")
}

private data class TeacherAssignmentTableRow(
    val id: String,
    val teacherKey: String,
    val teacherName: String,
    val teacherId: String,
    val roleLabel: String,
    val isClassTeacherRow: Boolean,
    val className: String,
    val section: String,
    val subjectsLabel: String,
    val active: Boolean,
    val classTeacherAssignment: ClassTeacherAssignment? = null,
    val subjectMappings: List<TeacherSubjectMapping> = emptyList()
)

private data class PendingClassTeacherReplace(
    val teacher: UnifiedTeacherRecord,
    val ctPairs: List<Pair<String, String>>,
    val subPairs: List<Pair<String, String>>,
    val subjects: List<String>,
    val conflicts: List<ClassTeacherAssignment>
)

private val CLASSES_1_TO_8 = listOf("1", "2", "3", "4", "5", "6", "7", "8")

private fun suggestedSubjectsForClasses(selectedClasses: Set<String>): List<String> {
    val nums = selectedClasses.mapNotNull { it.toIntOrNull() }
    val hasPrimary = nums.any { it in 1..5 } || selectedClasses.any { it in setOf("Nursery", "KG-1", "KG-2") }
    val hasMiddle = nums.any { it in 6..8 }
    val hasSenior = nums.any { it >= 9 }
    return buildList {
        add("Hindi")
        add("English")
        add("Mathematics")
        if (hasPrimary || nums.isEmpty()) add("EVS")
        if (hasMiddle || hasSenior || nums.isEmpty()) {
            add("Science")
            add("Social Science")
            add("Sanskrit")
        }
        add("Computer")
        add("General Knowledge")
        add("Art & Craft")
        add("Physical Education")
        if (hasSenior) {
            add("Physics")
            add("Chemistry")
            add("Biology")
            add("Commerce")
        }
    }.distinct()
}

/**
 * User-friendly Teacher-Class-Subject Mapping & Class Teacher Assignment module accessible from
 * BOTH the Admin Dashboard and Principal Dashboard (and directly from Approved Teacher cards).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TeacherClassSubjectMappingScreen(
    approvedTeachers: List<UnifiedTeacherRecord>,
    settings: SchoolSettings,
    students: List<Student>,
    classTeacherAssignments: List<ClassTeacherAssignment>,
    teacherSubjectMappings: List<TeacherSubjectMapping>,
    preselectedTeacherKey: String? = null,
    isBusy: Boolean,
    statusMessage: String?,
    onAddSectionToClass: (className: String, sectionName: String, onDone: (Boolean) -> Unit) -> Unit,
    onSaveBatchAssignments: (
        teacher: UnifiedTeacherRecord,
        classTeacherPairs: List<Pair<String, String>>,
        subjectPairs: List<Pair<String, String>>,
        subjects: List<String>,
        notificationExpiry: NotificationExpiryPreset,
        onDone: (Boolean, String) -> Unit
    ) -> Unit,
    onRemoveClassTeacherAssignment: (ClassTeacherAssignment) -> Unit,
    onDeleteSubjectMapping: (TeacherSubjectMapping) -> Unit,
    allTeacherGrants: List<TeacherPermissionGrant> = emptyList(),
    timetableEntriesCount: Int = 0,
    onSavePermissionGrant: (TeacherPermissionGrant, NotificationExpiryPreset) -> Unit = { _, _ -> },
    onOpenFullPermissionMatrix: () -> Unit = {},
    onPrepareTimetableFromMappings: (
        preserveExisting: Boolean,
        notificationExpiry: NotificationExpiryPreset,
        onDone: (Boolean, String) -> Unit
    ) -> Unit = { _, _, _ -> },
    onOpenTimetableAndArrangements: () -> Unit = {},
    onOpenTeacherPersonalTimetable: (UnifiedTeacherRecord) -> Unit = { onOpenTimetableAndArrangements() },
    onSaveMultiSubjectBatch: (
        teacher: UnifiedTeacherRecord,
        items: List<ClassSectionSubjectBatchItem>,
        onDone: (Boolean, String) -> Unit
    ) -> Unit = { _, _, onDone -> onDone(false, "Multi-subject batch handler not wired") },
    timetableEntries: List<TimetableEntry> = emptyList(),
    timetableConfig: TimetableConfig = TimetableConfig(),
    onReconcileTeacherAllocations: ((
        teacher: UnifiedTeacherRecord,
        desiredItems: List<ClassSectionSubjectBatchItem>,
        onDone: (Boolean, String) -> Unit
    ) -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    // Mobile-friendly sub-mode inside Tab 0 so only ONE lightweight tool composes at a time (0 = Quick Directory, 1 = 6-Step Wizard, 2 = Batch Form)
    var assignSubMode by remember { mutableIntStateOf(0) }

    // Guided 6-step form state
    var teacherSearchQuery by remember { mutableStateOf("") }
    var teacherPickerExpanded by remember { mutableStateOf(false) }
    var selectedTeacherKey by remember(preselectedTeacherKey, approvedTeachers) {
        mutableStateOf(
            preselectedTeacherKey?.takeIf { key -> approvedTeachers.any { it.canonicalKey == key } }
                ?: approvedTeachers.firstOrNull()?.canonicalKey.orEmpty()
        )
    }
    val selectedTeacher = remember(selectedTeacherKey, approvedTeachers) {
        approvedTeachers.firstOrNull { it.canonicalKey == selectedTeacherKey }
    }

    var roleMode by remember { mutableStateOf(AssignmentRoleMode.BOTH) }
    var showAllSchoolClasses by remember { mutableStateOf(false) }
    var selectedClasses by remember { mutableStateOf<Set<String>>(emptySet()) }
    // Independent class -> selected sections map (e.g. "6" -> {"A", "E"}, "7" -> {"E"})
    var selectedSectionsByClass by remember { mutableStateOf<Map<String, Set<String>>>(emptyMap()) }
    // For "Both" mode: specific class-section pairs designated as Class Teacher (defaults to first or chosen)
    var designatedClassTeacherPairs by remember { mutableStateOf<Set<Pair<String, String>>>(emptySet()) }
    var selectedSubjects by remember { mutableStateOf<Set<String>>(emptySet()) }
    var customSubjectInput by remember { mutableStateOf("") }
    var customSubjectsAdded by remember { mutableStateOf<List<String>>(emptyList()) }

    // Confirmation / add-section dialogs
    var addSectionTargetClass by remember { mutableStateOf<String?>(null) }
    var newSectionInput by remember { mutableStateOf("") }
    var pendingSaveConflictDialog by remember {
        mutableStateOf<PendingClassTeacherReplace?>(null)
    }
    var localFeedbackBanner by remember { mutableStateOf<String?>(null) }
    var selectedNotificationExpiry by remember { mutableStateOf(NotificationExpiryPreset.INFINITE) }
    var wizardJumpToken by remember { mutableIntStateOf(0) }
    var editorModalTeacher by remember { mutableStateOf<UnifiedTeacherRecord?>(null) }

    // Tab 2: Quick "Set as Class Teacher" card + Complete Active Staff Directory filter state
    var quickCtClass by remember { mutableStateOf("6") }
    var quickCtSection by remember { mutableStateOf("E") }
    var tableSearch by remember { mutableStateOf("") }
    var tableRoleFilter by remember { mutableStateOf("ALL") } // ALL | ASSIGNED | UNASSIGNED | CT | ST
    var tableClassFilter by remember { mutableStateOf("ALL") }
    var tableWingFilter by remember { mutableStateOf<SchoolWing?>(null) }

    // Authoritative saved assignments for the currently selected teacher (single source of truth)
    val selectedTeacherActiveCtAssignments = remember(selectedTeacher, classTeacherAssignments) {
        val teacher = selectedTeacher ?: return@remember emptyList()
        classTeacherAssignments.filter { ct ->
            ct.active && teacher.matchesTeacherReference(
                teacherUserId = ct.teacherUserId,
                teacherAuthUid = ct.teacherAuthUid,
                teacherEmail = ct.teacherEmail
            )
        }
    }
    val selectedTeacherActiveSubjectMappings = remember(selectedTeacher, teacherSubjectMappings) {
        val teacher = selectedTeacher ?: return@remember emptyList()
        teacherSubjectMappings.filter { sm ->
            sm.active && teacher.matchesTeacherReference(
                teacherUserId = sm.teacherUserId,
                teacherAuthUid = sm.teacherAuthUid,
                teacherEmail = sm.teacherEmail
            )
        }
    }

    // Automatically hydrate the Edit/Assign form with the teacher's latest live saved assignments
    LaunchedEffect(selectedTeacherKey, selectedTeacherActiveCtAssignments, selectedTeacherActiveSubjectMappings) {
        val teacher = selectedTeacher ?: return@LaunchedEffect
        val ctPairs = selectedTeacherActiveCtAssignments
            .map { it.className.trim() to it.section.trim().uppercase(Locale.ROOT) }
            .distinct()
        val subPairs = selectedTeacherActiveSubjectMappings
            .map { it.className.trim() to it.section.trim().uppercase(Locale.ROOT) }
            .distinct()
        val combinedPairs = (ctPairs + subPairs).distinct()
        val savedSubjects = selectedTeacherActiveSubjectMappings
            .map { it.subjectName.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        selectedClasses = combinedPairs.map { it.first }.toSet()
        selectedSectionsByClass = combinedPairs
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, secs) -> secs.toSet() }
        designatedClassTeacherPairs = ctPairs.toSet()
        selectedSubjects = savedSubjects.toSet()

        if (combinedPairs.any { it.first !in CLASSES_1_TO_8 }) {
            showAllSchoolClasses = true
        }
        val extraSubjects = savedSubjects.filter { s ->
            s !in suggestedSubjectsForClasses(selectedClasses)
        }
        if (extraSubjects.isNotEmpty()) {
            customSubjectsAdded = (customSubjectsAdded + extraSubjects).distinct()
        }
        roleMode = when {
            ctPairs.isNotEmpty() && subPairs.isNotEmpty() -> AssignmentRoleMode.BOTH
            ctPairs.isNotEmpty() -> AssignmentRoleMode.CLASS_TEACHER
            subPairs.isNotEmpty() -> AssignmentRoleMode.SUBJECT_TEACHER
            else -> AssignmentRoleMode.BOTH
        }
        // Sync Quick Class Teacher picker to teacher's active CT class-section so status is immediately visible
        ctPairs.firstOrNull()?.let { (cls, sec) ->
            quickCtClass = cls
            quickCtSection = sec
        }
        // Preserve teacher reference (no-op lint guard)
        if (teacher.canonicalKey.isBlank()) return@LaunchedEffect
    }

    // Pre-index class -> sections ONCE in O(S) so opening/tapping class & section menus is 0ms instant!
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
        val allCls = (SchoolWing.entries.flatMap { it.classes } + settings.effectiveClasses + byClass.keys).distinct()
        allCls.associateWith { cls ->
            val fromSettings = settings.classSectionsMap[cls].orEmpty()
                .map { it.trim().uppercase(Locale.ROOT) }
                .filter { it.isNotBlank() }
            val merged = (fromSettings + byClass[cls].orEmpty()).distinct().sorted()
            merged.ifEmpty { fallback }
        }
    }
    val activeCtByClassSection = remember(classTeacherAssignments) {
        classTeacherAssignments
            .filter { it.active }
            .associateBy { "${it.className.trim().uppercase(Locale.ROOT)}|${it.section.trim().uppercase(Locale.ROOT)}" }
    }

    // Ensure quickCtSection stays valid when quickCtClass changes
    val quickCtAvailableSections = remember(quickCtClass, sectionsByClassCache) {
        sectionsByClassCache[quickCtClass.trim()] ?: settings.effectiveSections.ifEmpty { listOf("A", "B", "C", "D") }
    }
    LaunchedEffect(quickCtClass, quickCtAvailableSections) {
        if (quickCtSection !in quickCtAvailableSections && quickCtAvailableSections.isNotEmpty()) {
            quickCtSection = quickCtAvailableSections.first()
        }
    }

    val filteredTeachers = remember(approvedTeachers, teacherSearchQuery) {
        val q = teacherSearchQuery.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) approvedTeachers
        else approvedTeachers.filter { t ->
            t.fullName.lowercase(Locale.ROOT).contains(q) ||
                t.normalizedEmail.contains(q) ||
                t.displayTeacherId.lowercase(Locale.ROOT).contains(q) ||
                t.assignedSubjects.any { it.lowercase(Locale.ROOT).contains(q) } ||
                t.designation.lowercase(Locale.ROOT).contains(q)
        }
    }

    // Complete metrics across ALL 166+ active teachers (used by Tab 1 "सूची" so no teacher is ever hidden!)
    val allStaffAllocationMetrics = remember(
        approvedTeachers,
        teacherSubjectMappings,
        classTeacherAssignments,
        timetableEntries,
        timetableConfig
    ) {
        TeacherAllocationEngine.computeDashboardMetrics(
            teachers = approvedTeachers,
            mappings = teacherSubjectMappings,
            classTeacherAssignments = classTeacherAssignments,
            timetableEntries = timetableEntries,
            config = timetableConfig
        )
    }

    val filteredAllTeacherSummaries = remember(
        allStaffAllocationMetrics.teacherSummaries,
        tableSearch,
        tableRoleFilter,
        tableClassFilter,
        tableWingFilter
    ) {
        val q = tableSearch.trim().lowercase(Locale.ROOT)
        allStaffAllocationMetrics.teacherSummaries.filter { s ->
            val hasAnyAlloc = s.subjectMappings.isNotEmpty() || s.classTeacherAssignments.isNotEmpty()
            val matchesRole = when (tableRoleFilter) {
                "ASSIGNED" -> hasAnyAlloc
                "UNASSIGNED" -> !hasAnyAlloc
                "CT" -> s.classTeacherAssignments.isNotEmpty()
                "ST" -> s.subjectMappings.isNotEmpty()
                else -> true
            }
            val matchesWing = tableWingFilter == null ||
                s.subjectMappings.any { tableWingFilter!!.containsClass(it.className) } ||
                s.classTeacherAssignments.any { tableWingFilter!!.containsClass(it.className) }
            val matchesClass = tableClassFilter == "ALL" ||
                s.subjectMappings.any { it.className.equals(tableClassFilter, ignoreCase = true) } ||
                s.classTeacherAssignments.any { it.className.equals(tableClassFilter, ignoreCase = true) }
            val matchesQuery = q.isBlank() ||
                s.teacher.fullName.lowercase(Locale.ROOT).contains(q) ||
                s.teacher.displayTeacherId.lowercase(Locale.ROOT).contains(q) ||
                s.teacher.normalizedEmail.lowercase(Locale.ROOT).contains(q) ||
                s.teacher.assignedSubjects.any { it.lowercase(Locale.ROOT).contains(q) } ||
                s.distinctSubjects.any { it.lowercase(Locale.ROOT).contains(q) } ||
                s.distinctClassSections.any { it.lowercase(Locale.ROOT).contains(q) }
            matchesRole && matchesWing && matchesClass && matchesQuery
        }
    }

    val allSelectedPairs: List<Pair<String, String>> = remember(selectedClasses, selectedSectionsByClass) {
        selectedClasses.sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it })).flatMap { cls ->
            selectedSectionsByClass[cls].orEmpty().sorted().map { sec -> cls to sec }
        }
    }

    // Build unified assignment management table rows
    val tableRows = remember(classTeacherAssignments, teacherSubjectMappings, approvedTeachers) {
        val rows = mutableListOf<TeacherAssignmentTableRow>()
        // Group active class teacher assignments
        classTeacherAssignments.forEach { ct ->
            val teacher = approvedTeachers.firstOrNull {
                it.matchesTeacherReference(ct.teacherUserId, ct.teacherAuthUid, ct.teacherEmail)
            }
            val matchingSubjects = teacherSubjectMappings.filter { sm ->
                sm.className.equals(ct.className, ignoreCase = true) &&
                    sm.section.equals(ct.section, ignoreCase = true) &&
                    (sm.teacherEmail.equals(ct.teacherEmail, ignoreCase = true) ||
                        sm.teacherUserId.equals(ct.teacherUserId, ignoreCase = true))
            }
            rows.add(
                TeacherAssignmentTableRow(
                    id = "CT_${ct.id}",
                    teacherKey = teacher?.canonicalKey.orEmpty(),
                    teacherName = ct.teacherName,
                    teacherId = ct.teacherUserId,
                    roleLabel = if (matchingSubjects.isNotEmpty()) "Class + Subject Teacher" else "Class Teacher",
                    isClassTeacherRow = true,
                    className = ct.className,
                    section = ct.section,
                    subjectsLabel = matchingSubjects.map { it.subjectName }.distinct().joinToString(", ").ifBlank { "Class In-Charge" },
                    active = ct.active,
                    classTeacherAssignment = ct,
                    subjectMappings = matchingSubjects
                )
            )
        }
        // Group subject teacher mappings by (teacher, class, section)
        val groupedSubs = teacherSubjectMappings.groupBy {
            Triple(
                it.teacherUserId.ifBlank { it.teacherEmail },
                it.className.trim(),
                it.section.trim().uppercase()
            )
        }
        groupedSubs.values.forEach { group ->
            val first = group.first()
            val alreadyInCt = classTeacherAssignments.any { ct ->
                ct.className.equals(first.className, ignoreCase = true) &&
                    ct.section.equals(first.section, ignoreCase = true) &&
                    (ct.teacherEmail.equals(first.teacherEmail, ignoreCase = true) ||
                        ct.teacherUserId.equals(first.teacherUserId, ignoreCase = true))
            }
            if (!alreadyInCt) {
                val teacher = approvedTeachers.firstOrNull {
                    it.matchesTeacherReference(first.teacherUserId, first.teacherAuthUid, first.teacherEmail)
                }
                rows.add(
                    TeacherAssignmentTableRow(
                        id = "ST_${first.id}",
                        teacherKey = teacher?.canonicalKey.orEmpty(),
                        teacherName = first.teacherName,
                        teacherId = first.teacherUserId,
                        roleLabel = "Subject Teacher",
                        isClassTeacherRow = false,
                        className = first.className,
                        section = first.section,
                        subjectsLabel = group.map { it.subjectName }.distinct().joinToString(", "),
                        active = group.any { it.active },
                        subjectMappings = group
                    )
                )
            }
        }
        rows.sortedWith(
            compareBy<TeacherAssignmentTableRow> { it.className.toIntOrNull() ?: 99 }
                .thenBy { it.className }
                .thenBy { it.section }
                .thenByDescending { it.isClassTeacherRow }
                .thenBy { it.teacherName.lowercase(Locale.ROOT) }
        )
    }

    val filteredTableRows = remember(tableRows, tableSearch, tableRoleFilter, tableClassFilter) {
        val q = tableSearch.trim().lowercase(Locale.ROOT)
        tableRows.filter { row ->
            val matchesRole = when (tableRoleFilter) {
                "CT" -> row.isClassTeacherRow
                "ST" -> !row.isClassTeacherRow || row.subjectMappings.isNotEmpty()
                else -> true
            }
            val matchesClass = tableClassFilter == "ALL" || row.className.equals(tableClassFilter, ignoreCase = true)
            val matchesQuery = q.isBlank() ||
                row.teacherName.lowercase(Locale.ROOT).contains(q) ||
                row.teacherId.lowercase(Locale.ROOT).contains(q) ||
                row.className.lowercase(Locale.ROOT).contains(q) ||
                row.section.lowercase(Locale.ROOT).contains(q) ||
                row.subjectsLabel.lowercase(Locale.ROOT).contains(q)
            matchesRole && matchesClass && matchesQuery
        }
    }

    fun triggerSaveAssignments(
        teacher: UnifiedTeacherRecord,
        ctPairs: List<Pair<String, String>>,
        subPairs: List<Pair<String, String>>,
        subjects: List<String>,
        skipConflictCheck: Boolean = false
    ) {
        if (!skipConflictCheck && ctPairs.isNotEmpty()) {
            val conflicts = ctPairs.mapNotNull { (cls, sec) ->
                classTeacherAssignments.firstOrNull { existing ->
                    existing.active &&
                        existing.className.equals(cls, ignoreCase = true) &&
                        existing.section.equals(sec, ignoreCase = true) &&
                        !teacher.matchesTeacherReference(
                            existing.teacherUserId,
                            existing.teacherAuthUid,
                            existing.teacherEmail
                        )
                }
            }
            if (conflicts.isNotEmpty()) {
                pendingSaveConflictDialog = PendingClassTeacherReplace(
                    teacher = teacher,
                    ctPairs = ctPairs,
                    subPairs = subPairs,
                    subjects = subjects,
                    conflicts = conflicts
                )
                return
            }
        }
        onSaveBatchAssignments(teacher, ctPairs, subPairs, subjects, selectedNotificationExpiry) { _, msg ->
            localFeedbackBanner = msg
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "शिक्षक–कक्षा–विषय आवंटन",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${approvedTeachers.size} सक्रिय शिक्षक • कक्षा, विषय, कक्षा शिक्षक व अनुमतियाँ",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("teacher_mapping_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("teacher_class_subject_mapping_screen")
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("आवंटन", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("tab_assign_teacher_flow")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("सूची (${approvedTeachers.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("tab_teacher_assignments_table")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("अनुमतियाँ", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("tab_centralized_permissions")
                )
            }

            val bannerMsg = localFeedbackBanner ?: statusMessage
            if (!bannerMsg.isNullOrBlank()) {
                Surface(
                    color = EmeraldPresentContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bannerMsg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = EmeraldPresent,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { localFeedbackBanner = null },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "बंद करें", tint = EmeraldPresent)
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Mobile-friendly 3-mode quick switcher so Tab 0 stays blazing fast & uncluttered!
                    item(key = "assign_mode_switcher") {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "आवंटन मोड चुनें (Fast Mobile Allocation Mode)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = assignSubMode == 0,
                                        onClick = { assignSubMode = 0 },
                                        label = { Text("त्वरित सूची", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.weight(1f).testTag("assign_mode_quick_directory")
                                    )
                                    FilterChip(
                                        selected = assignSubMode == 1,
                                        onClick = { assignSubMode = 1 },
                                        label = { Text("बहु-विषय विज़ार्ड", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.weight(1f).testTag("assign_mode_wizard")
                                    )
                                    FilterChip(
                                        selected = assignSubMode == 2,
                                        onClick = { assignSubMode = 2 },
                                        label = { Text("बैच फॉर्म", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.weight(1f).testTag("assign_mode_batch_form")
                                    )
                                }
                            }
                        }
                    }

                    if (assignSubMode == 0) {
                        // FAST MODE 0: TEACHER ALLOCATION DASHBOARD + 1-TAP EDIT MODAL (Reuses precomputedMetrics!)
                        item(key = "allocation_dashboard_section") {
                            TeacherAllocationDashboardSection(
                                approvedTeachers = approvedTeachers,
                                mappings = teacherSubjectMappings,
                                classTeacherAssignments = classTeacherAssignments,
                                timetableEntries = timetableEntries,
                                timetableConfig = timetableConfig,
                                precomputedMetrics = allStaffAllocationMetrics,
                                onEditTeacherAllocation = { teacher ->
                                    selectedTeacherKey = teacher.canonicalKey
                                    editorModalTeacher = teacher
                                },
                                onOpenTeacherTimetable = { teacher ->
                                    onOpenTeacherPersonalTimetable(teacher)
                                }
                            )
                        }
                    } else if (assignSubMode == 1) {
                        // MODE 1: 6-STEP MULTI-SUBJECT TEACHER ALLOCATION & TRANSACTIONAL EDIT WIZARD
                        item(key = "multi_subject_wizard_section") {
                            MultiSubjectAssignmentWizardCard(
                                approvedTeachers = approvedTeachers,
                                settings = settings,
                                students = students,
                                existingMappings = teacherSubjectMappings,
                                isBusy = isBusy,
                                preselectedTeacherKey = selectedTeacherKey,
                                externalJumpStepToken = wizardJumpToken,
                                timetableEntries = timetableEntries,
                                onSaveMultiSubjectBatch = { teacher, items, onDone ->
                                    onSaveMultiSubjectBatch(teacher, items) { ok, msg ->
                                        localFeedbackBanner = msg
                                        onDone(ok, msg)
                                    }
                                },
                                onReconcileTeacherAllocations = onReconcileTeacherAllocations?.let { handler ->
                                    { teacher, desiredItems, onDone ->
                                        handler(teacher, desiredItems) { ok, msg ->
                                            localFeedbackBanner = msg
                                            onDone(ok, msg)
                                        }
                                    }
                                }
                            )
                        }
                    } else {
                    // MODE 2: CLASSIC STEP 1-6 BATCH FORM
                    // STEP 1: SELECT APPROVED TEACHER (Searchable Dropdown)
                    item {
                        StepCard(stepNumber = 1, title = "शिक्षक चुनें (Select Approved Teacher)") {
                            Surface(
                                onClick = { teacherPickerExpanded = !teacherPickerExpanded },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("select_teacher_dropdown_trigger")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Column {
                                            Text(
                                                text = selectedTeacher?.fullName ?: "कृपया स्वीकृत शिक्षक चुनें",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = selectedTeacher?.let {
                                                    "${it.displayTeacherId} • ${it.normalizedEmail.ifBlank { it.designation }}"
                                                } ?: "${approvedTeachers.size} स्वीकृत शिक्षक उपलब्ध",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = if (teacherPickerExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null
                                    )
                                }
                            }

                            if (teacherPickerExpanded) {
                                OutlinedTextField(
                                    value = teacherSearchQuery,
                                    onValueChange = { teacherSearchQuery = it },
                                    placeholder = { Text("शिक्षक नाम, Employee ID (TR...), विषय या ईमेल खोजें...") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("teacher_dropdown_search_input")
                                )
                                Text(
                                    text = "कुल ${filteredTeachers.size} / ${approvedTeachers.size} सक्रिय शिक्षक (सभी विंग • स्क्रॉल करें)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 260.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(filteredTeachers, key = { it.canonicalKey }) { teacher ->
                                        val isPicked = teacher.canonicalKey == selectedTeacherKey
                                        Surface(
                                            onClick = {
                                                selectedTeacherKey = teacher.canonicalKey
                                                teacherPickerExpanded = false
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isPicked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isPicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = teacher.fullName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        text = "${teacher.displayTeacherId} • ${teacher.assignedSubjects.take(2).joinToString(", ").ifBlank { teacher.normalizedEmail.ifBlank { teacher.mobileNumber } }}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (teacher.activationStatus == TeacherActivationStatus.ACTIVATED) {
                                                        EmeraldPresentContainer
                                                    } else SaffronContainer
                                                ) {
                                                    Text(
                                                        text = if (teacher.activationStatus == TeacherActivationStatus.ACTIVATED) "Active" else "Imported",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (teacher.activationStatus == TeacherActivationStatus.ACTIVATED) EmeraldPresent else OnSaffronContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Live Authoritative Class Teacher Status Indicator for the selected teacher
                            if (selectedTeacher != null && selectedTeacherActiveCtAssignments.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = EmeraldPresentContainer,
                                    border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("selected_teacher_ct_status_banner")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = EmeraldPresent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Currently Assigned as Class Teacher (वर्तमान कक्षा शिक्षक)",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldPresent
                                            )
                                        }
                                        selectedTeacherActiveCtAssignments.forEach { ct ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "• Class ${ct.className} - Section ${ct.section}" +
                                                        if (ct.academicSession.isNotBlank()) " (${ct.academicSession})" else "",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = EmeraldPresent,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = {
                                                        onRemoveClassTeacherAssignment(ct)
                                                        localFeedbackBanner = "Class ${ct.className}-${ct.section} से कक्षा शिक्षक आवंटन हटाया गया।"
                                                    },
                                                    enabled = !isBusy,
                                                    colors = ButtonDefaults.textButtonColors(
                                                        contentColor = MaterialTheme.colorScheme.error
                                                    ),
                                                    modifier = Modifier.testTag("remove_ct_${ct.className}_${ct.section}")
                                                ) {
                                                    Text("Remove CT", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                        if (selectedTeacherActiveSubjectMappings.isNotEmpty()) {
                                            val subjSummary = selectedTeacherActiveSubjectMappings
                                                .groupBy { "${it.className}-${it.section}" }
                                                .entries
                                                .joinToString(" • ") { (k, list) ->
                                                    "$k: ${list.map { it.subjectName }.distinct().joinToString("/")}"
                                                }
                                            Text(
                                                text = "विषय आवंटन (Preserved): $subjSummary",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // STEP 2: SELECT TEACHER ROLE
                    item {
                        StepCard(stepNumber = 2, title = "भूमिका चुनें (Select Teacher Role)") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AssignmentRoleMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = roleMode == mode,
                                        onClick = { roleMode = mode },
                                        label = { Text("${mode.labelHi} (${mode.labelEn})") },
                                        leadingIcon = if (roleMode == mode) {
                                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        modifier = Modifier.testTag("role_mode_${mode.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }

                    // STEP 3: SELECT CLASSES (Multi-select Classes 1–8 + optional others)
                    item {
                        StepCard(stepNumber = 3, title = "कक्षाएं चुनें (Select Classes 1–8)") {
                            val displayedClasses = if (showAllSchoolClasses) {
                                settings.effectiveClasses
                            } else {
                                CLASSES_1_TO_8
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                displayedClasses.forEach { cls ->
                                    val isSelected = cls in selectedClasses
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedClasses = if (isSelected) selectedClasses - cls else selectedClasses + cls
                                            if (isSelected) {
                                                selectedSectionsByClass = selectedSectionsByClass - cls
                                                designatedClassTeacherPairs = designatedClassTeacherPairs.filterNot { it.first == cls }.toSet()
                                            }
                                        },
                                        label = { Text("Class $cls", fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                        modifier = Modifier.testTag("select_class_chip_$cls")
                                    )
                                }
                            }
                            TextButton(
                                onClick = { showAllSchoolClasses = !showAllSchoolClasses },
                                modifier = Modifier.testTag("toggle_all_classes_button")
                            ) {
                                Text(
                                    if (showAllSchoolClasses) "केवल कक्षा 1–8 दिखाएं" else "अन्य कक्षाएं भी दिखाएं (Nursery, KG, 9–12)"
                                )
                            }
                        }
                    }

                    // STEP 4: SELECT DYNAMIC CLASS-SPECIFIC SECTIONS (+ Add Missing Section inline)
                    item {
                        StepCard(stepNumber = 4, title = "सेक्शन चुनें (Dynamic Class-Specific Sections)") {
                            if (selectedClasses.isEmpty()) {
                                Text(
                                    text = "पहले ऊपर से कम से कम एक कक्षा चुनें — प्रत्येक कक्षा के वास्तविक उपलब्ध सेक्शन यहाँ दिखाई देंगे।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    selectedClasses.sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it })).forEach { cls ->
                                        val availableSecs = sectionsByClassCache[cls] ?: settings.effectiveSections
                                        val pickedSecs = selectedSectionsByClass[cls].orEmpty()
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                                                    Text(
                                                        text = "Class $cls (उपलब्ध सेक्शन: ${availableSecs.joinToString(", ")})",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    TextButton(
                                                        onClick = {
                                                            addSectionTargetClass = cls
                                                            newSectionInput = ""
                                                        },
                                                        modifier = Modifier.testTag("add_section_for_class_$cls")
                                                    ) {
                                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Add Section")
                                                    }
                                                }

                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    availableSecs.forEach { sec ->
                                                        val secSelected = sec in pickedSecs
                                                        val existingCt = activeCtByClassSection["${cls.trim().uppercase(Locale.ROOT)}|${sec.trim().uppercase(Locale.ROOT)}"]
                                                        FilterChip(
                                                            selected = secSelected,
                                                            onClick = {
                                                                val updated = if (secSelected) pickedSecs - sec else pickedSecs + sec
                                                                selectedSectionsByClass = selectedSectionsByClass + (cls to updated)
                                                                if (secSelected) {
                                                                    designatedClassTeacherPairs = designatedClassTeacherPairs - (cls to sec)
                                                                } else if (roleMode == AssignmentRoleMode.CLASS_TEACHER) {
                                                                    designatedClassTeacherPairs = designatedClassTeacherPairs + (cls to sec)
                                                                }
                                                            },
                                                            label = {
                                                                Text(
                                                                    text = "Sec $sec" + if (existingCt != null && roleMode != AssignmentRoleMode.SUBJECT_TEACHER) " (CT: ${existingCt.teacherName.substringBefore(" ")})" else "",
                                                                    maxLines = 1
                                                                )
                                                            },
                                                            modifier = Modifier.testTag("select_section_${cls}_$sec")
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // In BOTH mode, allow choosing which of the selected class-sections the teacher is Class Teacher for
                                    if (roleMode == AssignmentRoleMode.BOTH && allSelectedPairs.isNotEmpty()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = SaffronContainer.copy(alpha = 0.55f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "किस कक्षा-सेक्शन के कक्षा शिक्षक (Class Teacher) बनाएं?",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = OnSaffronContainer
                                                )
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    allSelectedPairs.forEach { pair ->
                                                        val isCt = pair in designatedClassTeacherPairs
                                                        FilterChip(
                                                            selected = isCt,
                                                            onClick = {
                                                                designatedClassTeacherPairs = if (isCt) {
                                                                    designatedClassTeacherPairs - pair
                                                                } else {
                                                                    designatedClassTeacherPairs + pair
                                                                }
                                                            },
                                                            label = { Text("Class ${pair.first}-${pair.second} (CT)") }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // STEP 5: SELECT SUBJECTS (shown for Subject Teacher & Both modes)
                    if (roleMode != AssignmentRoleMode.CLASS_TEACHER) {
                        item {
                            StepCard(stepNumber = 5, title = "विषय चुनें (Select Subjects)") {
                                val availableSubjects = remember(selectedClasses, customSubjectsAdded) {
                                    (suggestedSubjectsForClasses(selectedClasses) + customSubjectsAdded).distinct()
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    availableSubjects.forEach { subj ->
                                        val isPicked = subj in selectedSubjects
                                        FilterChip(
                                            selected = isPicked,
                                            onClick = {
                                                selectedSubjects = if (isPicked) selectedSubjects - subj else selectedSubjects + subj
                                            },
                                            label = { Text(subj) },
                                            modifier = Modifier.testTag("select_subject_${subj.lowercase().replace(" ", "_")}")
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = customSubjectInput,
                                        onValueChange = { customSubjectInput = it },
                                        placeholder = { Text("अन्य विषय जोड़ें (Add custom subject)...") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val clean = customSubjectInput.trim()
                                            if (clean.isNotBlank()) {
                                                customSubjectsAdded = (customSubjectsAdded + clean).distinct()
                                                selectedSubjects = selectedSubjects + clean
                                                customSubjectInput = ""
                                            }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Text("Add")
                                    }
                                }
                            }
                        }
                    }

                    // STEP 6: SAVE ASSIGNMENT
                    item {
                        val effectiveCtPairs = when (roleMode) {
                            AssignmentRoleMode.CLASS_TEACHER -> allSelectedPairs
                            AssignmentRoleMode.SUBJECT_TEACHER -> emptyList()
                            AssignmentRoleMode.BOTH -> designatedClassTeacherPairs.toList().ifEmpty { allSelectedPairs.take(1) }
                        }
                        val effectiveSubPairs = when (roleMode) {
                            AssignmentRoleMode.CLASS_TEACHER -> emptyList()
                            AssignmentRoleMode.SUBJECT_TEACHER, AssignmentRoleMode.BOTH -> allSelectedPairs
                        }
                        val canSave = selectedTeacher != null &&
                            allSelectedPairs.isNotEmpty() &&
                            (roleMode == AssignmentRoleMode.CLASS_TEACHER || selectedSubjects.isNotEmpty())

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Step 6 • सारांश एवं सेव (Save Assignment)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = buildString {
                                        append("शिक्षक: ${selectedTeacher?.fullName ?: "चयनित नहीं"}\n")
                                        append("कक्षा-सेक्शन: ${allSelectedPairs.joinToString(", ") { "${it.first}-${it.second}" }.ifBlank { "चयनित नहीं" }}")
                                        if (effectiveCtPairs.isNotEmpty()) {
                                            append("\nकक्षा शिक्षक: ${effectiveCtPairs.joinToString(", ") { "Class ${it.first}-${it.second}" }}")
                                        }
                                        if (selectedSubjects.isNotEmpty() && roleMode != AssignmentRoleMode.CLASS_TEACHER) {
                                            append("\nविषय: ${selectedSubjects.joinToString(", ")}")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                                NotificationExpirySelectorCard(
                                    selectedPreset = selectedNotificationExpiry,
                                    onSelectPreset = { selectedNotificationExpiry = it }
                                )
                                Button(
                                    onClick = {
                                        val teacher = selectedTeacher ?: return@Button
                                        triggerSaveAssignments(
                                            teacher = teacher,
                                            ctPairs = effectiveCtPairs,
                                            subPairs = effectiveSubPairs,
                                            subjects = selectedSubjects.toList()
                                        )
                                    },
                                    enabled = canSave && !isBusy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("save_teacher_assignment_button")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("सेव हो रहा है...")
                                    } else {
                                        Icon(Icons.Default.Save, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Save Assignment (आवंटन सेव करें)", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            } else if (selectedTab == 1) {
                // TAB 2: AUTO TIMETABLE PREP + SET AS CLASS TEACHER + TEACHER ASSIGNMENT MANAGEMENT TABLE
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        AutoPrepareTimetableFromMappingsCard(
                            mappingsCount = teacherSubjectMappings.size,
                            timetableEntriesCount = timetableEntriesCount,
                            isBusy = isBusy,
                            selectedExpiry = selectedNotificationExpiry,
                            onPrepareTimetableFromMappings = { preserveExisting ->
                                onPrepareTimetableFromMappings(preserveExisting, selectedNotificationExpiry) { _, msg ->
                                    localFeedbackBanner = msg
                                }
                            },
                            onOpenTimetableAndArrangements = onOpenTimetableAndArrangements
                        )
                    }

                    // Dedicated Quick "Set as Class Teacher" Card
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("set_as_class_teacher_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(
                                            text = "Set as Class Teacher (कक्षा शिक्षक नियुक्त करें)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "प्रत्येक कक्षा-सेक्शन में 1 सक्रिय कक्षा शिक्षक • बदलने पर पुराने शिक्षक के विषय आवंटन सुरक्षित रहेंगे",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Text(
                                    text = "चयनित शिक्षक: ${selectedTeacher?.fullName ?: "ऊपर Assign टैब से चुनें"} (${selectedTeacher?.displayTeacherId.orEmpty()})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Text("कक्षा चुनें (Class):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    CLASSES_1_TO_8.forEach { cls ->
                                        FilterChip(
                                            selected = quickCtClass == cls,
                                            onClick = { quickCtClass = cls },
                                            label = { Text("Class $cls") }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("सेक्शन चुनें (Class $quickCtClass Sections):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    TextButton(onClick = {
                                        addSectionTargetClass = quickCtClass
                                        newSectionInput = ""
                                    }) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text("Add Section")
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    quickCtAvailableSections.forEach { sec ->
                                        FilterChip(
                                            selected = quickCtSection == sec,
                                            onClick = { quickCtSection = sec },
                                            label = { Text("Section $sec") }
                                        )
                                    }
                                }

                                val existingCt = classTeacherAssignments.firstOrNull {
                                    it.active && it.className.equals(quickCtClass, ignoreCase = true) &&
                                        it.section.equals(quickCtSection, ignoreCase = true)
                                }
                                val isSelectedTeacherAlreadyCt = existingCt != null &&
                                    selectedTeacher != null &&
                                    selectedTeacher.matchesTeacherReference(
                                        teacherUserId = existingCt.teacherUserId,
                                        teacherAuthUid = existingCt.teacherAuthUid,
                                        teacherEmail = existingCt.teacherEmail
                                    )

                                if (isSelectedTeacherAlreadyCt && existingCt != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = EmeraldPresentContainer,
                                        border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("currently_assigned_ct_banner")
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
                                                    Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = EmeraldPresent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Currently Assigned as Class Teacher (Class $quickCtClass-$quickCtSection)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = EmeraldPresent,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                text = "${existingCt.teacherName} (${existingCt.teacherUserId}) पहले से इस कक्षा-सेक्शन के सक्रिय कक्षा शिक्षक हैं।",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldPresent
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                localFeedbackBanner = "वर्तमान कक्षा शिक्षक आवंटन (Class $quickCtClass-$quickCtSection) सुरक्षित रखा गया है।"
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("keep_existing_ct_button")
                                        ) {
                                            Text("Keep Existing", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onRemoveClassTeacherAssignment(existingCt)
                                                localFeedbackBanner = "Class $quickCtClass-$quickCtSection से कक्षा शिक्षक आवंटन हटाया गया।"
                                            },
                                            enabled = !isBusy,
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("remove_existing_ct_button")
                                        ) {
                                            Text("Remove CT", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                } else {
                                    if (existingCt != null) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = SaffronContainer,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "वर्तमान कक्षा शिक्षक (Class $quickCtClass-$quickCtSection): ${existingCt.teacherName} (${existingCt.teacherUserId}) — बदलने हेतु नीचे पुष्टि आवश्यक होगी।",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnSaffronContainer,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            val teacher = selectedTeacher ?: return@Button
                                            triggerSaveAssignments(
                                                teacher = teacher,
                                                ctPairs = listOf(quickCtClass to quickCtSection),
                                                subPairs = emptyList(),
                                                subjects = emptyList()
                                            )
                                        },
                                        enabled = selectedTeacher != null && !isBusy,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("quick_set_class_teacher_button")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (existingCt != null) {
                                                "Change Class Teacher (Class $quickCtClass-$quickCtSection)"
                                            } else {
                                                "Set as Class Teacher (Class $quickCtClass-$quickCtSection)"
                                            },
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Search & Filters for ALL Active Teachers (166+ staff, zero 50-item cap!)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "संपूर्ण शिक्षक आवंटन सूची (${filteredAllTeacherSummaries.size} / ${approvedTeachers.size} सक्रिय शिक्षक)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = tableSearch,
                                onValueChange = { tableSearch = it },
                                placeholder = { Text("शिक्षक नाम, Employee ID (TR53149861), विषय या कक्षा खोजें...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("assignment_table_search_input")
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = tableRoleFilter == "ALL",
                                    onClick = { tableRoleFilter = "ALL" },
                                    label = { Text("सभी (${approvedTeachers.size})") }
                                )
                                FilterChip(
                                    selected = tableRoleFilter == "ASSIGNED",
                                    onClick = { tableRoleFilter = "ASSIGNED" },
                                    label = { Text("आवंटित (${allStaffAllocationMetrics.assignedTeachers})") }
                                )
                                FilterChip(
                                    selected = tableRoleFilter == "UNASSIGNED",
                                    onClick = { tableRoleFilter = "UNASSIGNED" },
                                    label = { Text("अनावंटित (${allStaffAllocationMetrics.unassignedTeachers})") }
                                )
                                FilterChip(
                                    selected = tableRoleFilter == "CT",
                                    onClick = { tableRoleFilter = "CT" },
                                    label = { Text("Class Teachers") }
                                )
                                FilterChip(
                                    selected = tableRoleFilter == "ST",
                                    onClick = { tableRoleFilter = "ST" },
                                    label = { Text("Subject Teachers") }
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = tableWingFilter == null,
                                    onClick = { tableWingFilter = null },
                                    label = { Text("सभी 5 विंग") }
                                )
                                SchoolWing.entries.forEach { wing ->
                                    FilterChip(
                                        selected = tableWingFilter == wing,
                                        onClick = { tableWingFilter = if (tableWingFilter == wing) null else wing },
                                        label = { Text(wing.englishLabel.replace(" Wing", "")) }
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = tableClassFilter == "ALL",
                                    onClick = { tableClassFilter = "ALL" },
                                    label = { Text("All Classes") }
                                )
                                listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12").forEach { cls ->
                                    FilterChip(
                                        selected = tableClassFilter == cls,
                                        onClick = { tableClassFilter = if (tableClassFilter == cls) "ALL" else cls },
                                        label = { Text("Cls $cls") }
                                    )
                                }
                            }
                        }
                    }

                    if (filteredAllTeacherSummaries.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "चयनित खोज या फ़िल्टर के लिए कोई शिक्षक नहीं मिला।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredAllTeacherSummaries, key = { it.teacher.canonicalKey }) { summary ->
                            val teacher = summary.teacher
                            val wingsLabel = remember(summary.subjectMappings, summary.classTeacherAssignments) {
                                (summary.subjectMappings.map { it.className } + summary.classTeacherAssignments.map { it.className })
                                    .mapNotNull { SchoolWing.wingForClass(it)?.englishLabel?.replace(" Wing", "") }
                                    .distinct()
                                    .joinToString(", ")
                            }
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                                text = teacher.fullName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append(teacher.displayTeacherId)
                                                    if (wingsLabel.isNotBlank()) append(" • $wingsLabel")
                                                    else if (teacher.designation.isNotBlank()) append(" • ${teacher.designation}")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (summary.subjectMappings.isNotEmpty() || summary.classTeacherAssignments.isNotEmpty()) {
                                                EmeraldPresentContainer
                                            } else SaffronContainer
                                        ) {
                                            Text(
                                                text = summary.status.englishLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (summary.subjectMappings.isNotEmpty() || summary.classTeacherAssignments.isNotEmpty()) {
                                                    EmeraldPresent
                                                } else OnSaffronContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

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
                                            text = "अभी कोई विषय-कक्षा आवंटित नहीं है — 'Edit Allocation' से तुरंत आवंटन करें।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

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
                                            color = if (summary.allocatedPeriodsPerWeek > summary.maxPeriodsPerWeek) CrimsonAbsent else MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    HorizontalDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                selectedTeacherKey = teacher.canonicalKey
                                                editorModalTeacher = teacher
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1.18f)
                                                .heightIn(min = 44.dp)
                                                .testTag("list_edit_alloc_${teacher.canonicalKey}")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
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
                                            onClick = { onOpenTeacherPersonalTimetable(teacher) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(0.82f)
                                                .heightIn(min = 44.dp)
                                                .testTag("list_timetable_${teacher.canonicalKey}")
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
                                    if (summary.classTeacherAssignments.isNotEmpty() || summary.subjectMappings.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            if (summary.classTeacherAssignments.isNotEmpty()) {
                                                TextButton(
                                                    onClick = {
                                                        summary.classTeacherAssignments.forEach(onRemoveClassTeacherAssignment)
                                                        localFeedbackBanner = "${teacher.fullName} से कक्षा शिक्षक दायित्व हटाया गया।"
                                                    },
                                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Remove CT", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                            if (summary.subjectMappings.isNotEmpty()) {
                                                TextButton(
                                                    onClick = {
                                                        summary.subjectMappings.forEach(onDeleteSubjectMapping)
                                                        localFeedbackBanner = "${teacher.fullName} के विषय आवंटन हटाए गए।"
                                                    },
                                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Clear Subjects", style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            } else {
                CentralizedTeacherPermissionsTab(
                    ownerId = settings.ownerId,
                    selectedTeacher = selectedTeacher,
                    allTeacherGrants = allTeacherGrants,
                    classTeacherAssignments = classTeacherAssignments,
                    availableClasses = settings.effectiveClasses,
                    availableSections = settings.effectiveSections,
                    isBusy = isBusy,
                    notificationExpiry = selectedNotificationExpiry,
                    onSelectExpiry = { selectedNotificationExpiry = it },
                    onSavePermissionGrant = { grant, expiry ->
                        onSavePermissionGrant(grant, expiry)
                        localFeedbackBanner = "${grant.teacherName} की अनुमतियाँ सेव की गईं एवं सूचना (${expiry.hindiLabel}) भेजी गई।"
                    },
                    onOpenFullPermissionMatrix = onOpenFullPermissionMatrix
                )
            }
        }
    }

    // Inline "+ Add Section" Dialog for a specific class
    addSectionTargetClass?.let { targetClass ->
        AlertDialog(
            onDismissRequest = { addSectionTargetClass = null },
            title = { Text("Class $targetClass में नया सेक्शन जोड़ें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "उदाहरण: E, F, G (यह सेक्शन केवल Class $targetClass के लिए जुड़ेगा।)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newSectionInput,
                        onValueChange = { newSectionInput = it.uppercase(Locale.ROOT).take(10) },
                        label = { Text("Section Name (e.g. E)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_section_dialog_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sec = newSectionInput.trim()
                        if (sec.isNotBlank()) {
                            onAddSectionToClass(targetClass, sec) { ok ->
                                if (ok) {
                                    val updated = selectedSectionsByClass[targetClass].orEmpty() + sec
                                    selectedSectionsByClass = selectedSectionsByClass + (targetClass to updated)
                                    addSectionTargetClass = null
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_add_section_button")
                ) {
                    Text("जोड़ें (Add)")
                }
            },
            dismissButton = {
                TextButton(onClick = { addSectionTargetClass = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    // Replace Existing Class Teacher Warning Dialog
    pendingSaveConflictDialog?.let { pending ->
        AlertDialog(
            onDismissRequest = { pendingSaveConflictDialog = null },
            icon = { Icon(Icons.Default.WarningAmber, contentDescription = null, tint = SaffronGold) },
            title = { Text("कक्षा शिक्षक बदलने की पुष्टि (Replace Class Teacher?)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "निम्नलिखित कक्षा-सेक्शन में पहले से कक्षा शिक्षक नियुक्त हैं:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    pending.conflicts.forEach { c ->
                        Text(
                            text = "• Class ${c.className}-${c.section}: वर्तमान में ${c.teacherName} (${c.teacherUserId})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "बदलने पर पुराना रिकॉर्ड ऑडिट इतिहास में सुरक्षित रहेगा और पुराने शिक्षक के अन्य विषय (Subject Teacher) आवंटन नहीं हटाए जाएंगे।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingSaveConflictDialog = null
                        triggerSaveAssignments(
                            teacher = pending.teacher,
                            ctPairs = pending.ctPairs,
                            subPairs = pending.subPairs,
                            subjects = pending.subjects,
                            skipConflictCheck = true
                        )
                    },
                    modifier = Modifier.testTag("confirm_replace_class_teacher_button")
                ) {
                    Text("हाँ, बदलें (Replace)")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSaveConflictDialog = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    // Dedicated Teacher Allocation Editor Modal (opened directly by "Edit Allocation" on any card)
    editorModalTeacher?.let { modalTeacher ->
        TeacherAllocationEditorDialog(
            teacher = modalTeacher,
            settings = settings,
            students = students,
            existingMappings = teacherSubjectMappings,
            existingClassTeacherAssignments = classTeacherAssignments,
            maxPeriodsPerWeek = timetableConfig.maxTeacherPeriodsPerWeek.coerceAtLeast(36),
            isBusy = isBusy,
            onSaveAllocation = { teacher, desiredSubjectItems, desiredCtPair, removedCt ->
                // 1. Remove any unchecked Class Teacher assignments
                removedCt.forEach(onRemoveClassTeacherAssignment)

                // 2. Save desired Class Teacher assignment if toggled ON and not already assigned
                if (desiredCtPair != null) {
                    val alreadyAssigned = classTeacherAssignments.any { ct ->
                        ct.active &&
                            ct.className.equals(desiredCtPair.first, ignoreCase = true) &&
                            ct.section.equals(desiredCtPair.second, ignoreCase = true) &&
                            teacher.matchesTeacherReference(ct.teacherUserId, ct.teacherAuthUid, ct.teacherEmail)
                    }
                    if (!alreadyAssigned) {
                        triggerSaveAssignments(
                            teacher = teacher,
                            ctPairs = listOf(desiredCtPair),
                            subPairs = emptyList(),
                            subjects = emptyList()
                        )
                    }
                }

                // 3. Transactionally reconcile subject mappings & weekly period loads in Firestore
                val reconcileHandler = onReconcileTeacherAllocations
                if (reconcileHandler != null) {
                    reconcileHandler(teacher, desiredSubjectItems) { ok, msg ->
                        localFeedbackBanner = msg
                        if (ok) editorModalTeacher = null
                    }
                } else {
                    onSaveMultiSubjectBatch(teacher, desiredSubjectItems) { ok, msg ->
                        localFeedbackBanner = msg
                        if (ok) editorModalTeacher = null
                    }
                }
            },
            onDismiss = { editorModalTeacher = null }
        )
    }
}

@Composable
private fun StepCard(
    stepNumber: Int,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "Step $stepNumber",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}
