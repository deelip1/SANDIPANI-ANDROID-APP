package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.example.data.model.DEFAULT_PERIOD_TIMINGS
import com.example.data.model.DEFAULT_SCHOOL_SUBJECTS
import com.example.data.model.NotificationExpiryPreset
import com.example.data.model.PeriodTiming
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.TeacherArrangement
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableEntry
import com.example.ui.components.AutoPrepareTimetableFromMappingsCard
import com.example.ui.components.DailyTeacherArrangementTab
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ZoomableContainer
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.viewmodel.SchoolViewModel
import com.example.util.ClassAccessAndTimetableHelper
import com.example.util.UnifiedTeacherRecord

/**
 * Admin/Principal Timetable & Teacher-Subject-Class Mapping module.
 * Teachers can also open this screen in read-only mode to inspect their mapped subjects
 * and weekly teaching timetable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableAndSubjectMappingScreen(
    classes: List<String>,
    sections: List<String>,
    staffDirectory: List<StaffProfile>,
    mappings: List<TeacherSubjectMapping>,
    timetableEntries: List<TimetableEntry>,
    currentTeacherUniqueId: String,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSaveMapping: (
        teacher: StaffProfile,
        subjectName: String,
        className: String,
        section: String,
        periodsPerWeek: Int,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onDeleteMapping: (TeacherSubjectMapping) -> Unit,
    onSaveTimetableSlot: (
        className: String,
        section: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        startTime: String,
        endTime: String,
        subjectName: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        roomNo: String,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onDeleteTimetableSlot: (TimetableEntry) -> Unit,
    approvedTeachers: List<UnifiedTeacherRecord> = emptyList(),
    teacherArrangements: List<TeacherArrangement> = emptyList(),
    selectedDateIso: String = SchoolViewModel.todayIso(),
    onGenerateTimetableFromMappings: (
        preserveExisting: Boolean,
        notificationExpiry: NotificationExpiryPreset,
        onDone: (Boolean, String) -> Unit
    ) -> Unit = { _, _, _ -> },
    onSaveDailyArrangement: (
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        startTime: String,
        endTime: String,
        className: String,
        section: String,
        subjectName: String,
        absentTeacher: UnifiedTeacherRecord,
        substituteTeacher: UnifiedTeacherRecord,
        reason: String,
        absentTeachersForDate: List<UnifiedTeacherRecord>,
        notificationExpiry: NotificationExpiryPreset,
        onDone: (Boolean, String) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteDailyArrangement: (TeacherArrangement) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    // Teachers default to Timetable view (Tab 1); Admin defaults to Subject Mapping (Tab 0)
    var selectedTab by remember(isPrincipalOrAdmin) { mutableIntStateOf(if (isPrincipalOrAdmin) 0 else 1) }
    val effectiveClasses = remember(classes) { classes.ifEmpty { SCHOOL_CLASSES } }
    val effectiveSections = remember(sections) { sections.ifEmpty { SCHOOL_SECTIONS } }
    val teacherCandidates = remember(staffDirectory) {
        staffDirectory.filter {
            val r = StaffRole.safeValueOf(it.role)
            r == StaffRole.TEACHER || r == StaffRole.PRINCIPAL || r == StaffRole.ADMIN
        }.sortedBy { it.displayName.lowercase() }
    }
    val todayArrangementsCount = remember(teacherArrangements, selectedDateIso) {
        teacherArrangements.count { it.active && it.dateIso.equals(selectedDateIso.trim(), ignoreCase = true) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "समय सारिणी एवं दैनिक अरेंजमेंट",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isPrincipalOrAdmin) "आवंटन सूची • टाइम-टेबल • खाली शिक्षक अरेंजमेंट"
                            else "मेरी समय सारिणी एवं दैनिक अरेंजमेंट (Read-Only)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("timetable_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("आवंटन (${mappings.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
                    modifier = Modifier.testTag("tab_subject_mapping")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("सारिणी (${timetableEntries.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                    modifier = Modifier.testTag("tab_school_timetable")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("अरेंजमेंट ($todayArrangementsCount)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Default.SwapHoriz, contentDescription = null) },
                    modifier = Modifier.testTag("tab_daily_arrangements")
                )
            }

            when (selectedTab) {
                0 -> TeacherSubjectMappingTab(
                    classes = effectiveClasses,
                    sections = effectiveSections,
                    teacherCandidates = teacherCandidates,
                    mappings = mappings,
                    timetableEntries = timetableEntries,
                    isPrincipalOrAdmin = isPrincipalOrAdmin,
                    isBusy = isBusy,
                    onSaveMapping = onSaveMapping,
                    onDeleteMapping = onDeleteMapping,
                    onGenerateTimetableFromMappings = onGenerateTimetableFromMappings,
                    onOpenArrangementsTab = { selectedTab = 2 }
                )
                1 -> ZoomableContainer(
                    testTagPrefix = "mapping_timetable_zoom",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    SchoolTimetableTab(
                        classes = effectiveClasses,
                        sections = effectiveSections,
                        teacherCandidates = teacherCandidates,
                        mappings = mappings,
                        timetableEntries = timetableEntries,
                        currentTeacherUniqueId = currentTeacherUniqueId,
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        isBusy = isBusy,
                        onSaveSlot = onSaveTimetableSlot,
                        onDeleteSlot = onDeleteTimetableSlot
                    )
                }
                else -> DailyTeacherArrangementTab(
                    initialDateIso = selectedDateIso,
                    approvedTeachers = approvedTeachers,
                    timetableEntries = timetableEntries,
                    arrangements = teacherArrangements,
                    isPrincipalOrAdmin = isPrincipalOrAdmin,
                    isBusy = isBusy,
                    onSaveDailyArrangement = onSaveDailyArrangement,
                    onDeleteDailyArrangement = onDeleteDailyArrangement
                )
            }
        }
    }
}

@Composable
private fun TeacherSubjectMappingTab(
    classes: List<String>,
    sections: List<String>,
    teacherCandidates: List<StaffProfile>,
    mappings: List<TeacherSubjectMapping>,
    timetableEntries: List<TimetableEntry>,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    onSaveMapping: (StaffProfile, String, String, String, Int, (Boolean) -> Unit) -> Unit,
    onDeleteMapping: (TeacherSubjectMapping) -> Unit,
    onGenerateTimetableFromMappings: (Boolean, NotificationExpiryPreset, (Boolean, String) -> Unit) -> Unit,
    onOpenArrangementsTab: () -> Unit
) {
    var selectedTeacherId by remember(teacherCandidates) {
        mutableStateOf(teacherCandidates.firstOrNull()?.resolvedUniqueId.orEmpty())
    }
    var subjectText by remember { mutableStateOf(DEFAULT_SCHOOL_SUBJECTS.first()) }
    var selectedClass by remember(classes) { mutableStateOf(classes.firstOrNull() ?: "1") }
    var selectedSection by remember(sections) { mutableStateOf(sections.firstOrNull() ?: "A") }
    var periodsPerWeek by remember { mutableIntStateOf(6) }
    var filterClass by remember { mutableStateOf("ALL") }

    val selectedTeacher = teacherCandidates.firstOrNull {
        it.resolvedUniqueId.equals(selectedTeacherId, ignoreCase = true)
    } ?: teacherCandidates.firstOrNull()

    val filteredMappings = remember(mappings, filterClass) {
        if (filterClass == "ALL") mappings
        else mappings.filter { it.className.equals(filterClass, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isPrincipalOrAdmin) {
            item {
                AutoPrepareTimetableFromMappingsCard(
                    mappingsCount = mappings.size,
                    timetableEntriesCount = timetableEntries.size,
                    isBusy = isBusy,
                    selectedExpiry = NotificationExpiryPreset.SEVEN_DAYS,
                    onPrepareTimetableFromMappings = { preserveExisting ->
                        onGenerateTimetableFromMappings(preserveExisting, NotificationExpiryPreset.SEVEN_DAYS) { _, _ -> }
                    },
                    onOpenTimetableAndArrangements = onOpenArrangementsTab
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "शिक्षक – विषय – कक्षा मैपिंग जोड़ें (Map Teacher to Subject & Class)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Text("1. शिक्षक चुनें", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        if (teacherCandidates.isEmpty()) {
                            Text(
                                text = "पहले 'यूज़र पंजीकरण' से शिक्षक जोड़ें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonAbsent
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(teacherCandidates, key = { it.resolvedUniqueId + "_" + it.id }) { teacher ->
                                    FilterChip(
                                        selected = selectedTeacher?.resolvedUniqueId == teacher.resolvedUniqueId,
                                        onClick = { selectedTeacherId = teacher.resolvedUniqueId },
                                        label = { Text("${teacher.displayName} (${teacher.resolvedUniqueId})") },
                                        modifier = Modifier.testTag("map_teacher_${teacher.resolvedUniqueId}")
                                    )
                                }
                            }
                        }

                        Text("2. विषय चुनें या लिखें (Subject)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(DEFAULT_SCHOOL_SUBJECTS) { subj ->
                                FilterChip(
                                    selected = subjectText.equals(subj, ignoreCase = true),
                                    onClick = { subjectText = subj },
                                    label = { Text(subj) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = subjectText,
                            onValueChange = { subjectText = it },
                            label = { Text("विषय का नाम (Subject Name)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mapping_subject_input")
                        )

                        Text("3. कक्षा व सेक्शन चुनें", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(classes) { cls ->
                                FilterChip(
                                    selected = selectedClass == cls,
                                    onClick = { selectedClass = cls },
                                    label = { Text("कक्षा $cls") }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(sections) { sec ->
                                FilterChip(
                                    selected = selectedSection == sec,
                                    onClick = { selectedSection = sec },
                                    label = { Text("सेक्शन $sec") }
                                )
                            }
                        }

                        Text("4. प्रति सप्ताह पीरियड (Periods / Week): $periodsPerWeek", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(2, 3, 4, 5, 6, 8, 10, 12)) { count ->
                                FilterChip(
                                    selected = periodsPerWeek == count,
                                    onClick = { periodsPerWeek = count },
                                    label = { Text("$count / सप्ताह") }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val teacher = selectedTeacher ?: return@Button
                                onSaveMapping(teacher, subjectText, selectedClass, selectedSection, periodsPerWeek) {}
                            },
                            enabled = !isBusy && selectedTeacher != null && subjectText.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_subject_mapping_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("शिक्षक–विषय मैपिंग सेव करें", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "पंजीकृत शिक्षक–विषय मैपिंग (${filteredMappings.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = filterClass == "ALL",
                            onClick = { filterClass = "ALL" },
                            label = { Text("सभी कक्षाएं") }
                        )
                    }
                    items(classes) { cls ->
                        FilterChip(
                            selected = filterClass == cls,
                            onClick = { filterClass = cls },
                            label = { Text("कक्षा $cls") }
                        )
                    }
                }
            }
        }

        if (filteredMappings.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.MenuBook,
                    title = "कोई शिक्षक–विषय मैपिंग नहीं मिली",
                    description = "समय सारिणी तैयार करने हेतु पहले शिक्षकों को उनके विषय और कक्षा से मैप करें।"
                )
            }
        } else {
            items(filteredMappings, key = { it.id }) { mapping ->
                val scheduled = ClassAccessAndTimetableHelper.countScheduledPeriodsForMapping(
                    entries = timetableEntries,
                    mapping = mapping
                )
                val complete = scheduled >= mapping.periodsPerWeek
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mapping_card_${mapping.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "कक्षा ${mapping.classSectionKey}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    color = if (complete) EmeraldPresentContainer else AmberLeaveContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "शेड्यूल: $scheduled / ${mapping.periodsPerWeek} पीरियड",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (complete) OnEmeraldPresentContainer else AmberLeave,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = mapping.subjectName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "शिक्षक: ${mapping.teacherName} (${mapping.teacherUserId})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isPrincipalOrAdmin) {
                            IconButton(
                                onClick = { onDeleteMapping(mapping) },
                                enabled = !isBusy
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "मैपिंग हटाएं", tint = CrimsonAbsent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SchoolTimetableTab(
    classes: List<String>,
    sections: List<String>,
    teacherCandidates: List<StaffProfile>,
    mappings: List<TeacherSubjectMapping>,
    timetableEntries: List<TimetableEntry>,
    currentTeacherUniqueId: String,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    onSaveSlot: (
        className: String,
        section: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        startTime: String,
        endTime: String,
        subjectName: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        roomNo: String,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onDeleteSlot: (TimetableEntry) -> Unit
) {
    var viewModeTeacher by remember(isPrincipalOrAdmin) { mutableStateOf(!isPrincipalOrAdmin) }
    var selectedClass by remember(classes) { mutableStateOf(classes.firstOrNull() ?: "1") }
    var selectedSection by remember(sections) { mutableStateOf(sections.firstOrNull() ?: "A") }
    var selectedDay by remember { mutableStateOf(SchoolDayOfWeek.MONDAY) }
    var selectedTeacherId by remember(teacherCandidates, currentTeacherUniqueId) {
        val defaultId = currentTeacherUniqueId.takeIf { it.isNotBlank() }
            ?: teacherCandidates.firstOrNull()?.resolvedUniqueId.orEmpty()
        mutableStateOf(defaultId)
    }

    var editingPeriod by remember { mutableStateOf<PeriodTiming?>(null) }

    val classGrid = remember(timetableEntries, selectedClass, selectedSection) {
        ClassAccessAndTimetableHelper.buildClassWeeklyTimetable(timetableEntries, selectedClass, selectedSection)
    }
    val daySlots = classGrid[selectedDay].orEmpty()
    val classMappings = remember(mappings, selectedClass, selectedSection) {
        ClassAccessAndTimetableHelper.mappingsForClass(mappings, selectedClass, selectedSection)
    }

    val selectedTeacherProfile = teacherCandidates.firstOrNull {
        it.resolvedUniqueId.equals(selectedTeacherId, ignoreCase = true)
    }
    val teacherGrid = remember(timetableEntries, selectedTeacherId, selectedTeacherProfile?.userId) {
        ClassAccessAndTimetableHelper.buildTeacherWeeklyTimetable(
            entries = timetableEntries,
            teacherUserId = selectedTeacherId,
            teacherAuthUid = selectedTeacherProfile?.userId.orEmpty()
        )
    }

    editingPeriod?.let { period ->
        val existingEntry = daySlots[period.periodNumber]
        TimetableSlotEditorDialog(
            className = selectedClass,
            section = selectedSection,
            day = selectedDay,
            period = period,
            existingEntry = existingEntry,
            classMappings = classMappings,
            allTeachers = teacherCandidates,
            allTimetableEntries = timetableEntries,
            isBusy = isBusy,
            onDismiss = { editingPeriod = null },
            onSave = { start, end, subject, tId, tUid, tName, room ->
                onSaveSlot(
                    selectedClass,
                    selectedSection,
                    selectedDay,
                    period.periodNumber,
                    start,
                    end,
                    subject,
                    tId,
                    tUid,
                    tName,
                    room
                ) { ok ->
                    if (ok) editingPeriod = null
                }
            },
            onDelete = if (existingEntry != null) {
                {
                    onDeleteSlot(existingEntry)
                    editingPeriod = null
                }
            } else null
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // View mode switcher: Class Timetable vs Teacher Timetable
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !viewModeTeacher,
                    onClick = { viewModeTeacher = false },
                    label = { Text("कक्षा वार समय सारिणी") },
                    leadingIcon = { Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timetable_mode_class")
                )
                FilterChip(
                    selected = viewModeTeacher,
                    onClick = { viewModeTeacher = true },
                    label = { Text("शिक्षक वार समय सारिणी") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timetable_mode_teacher")
                )
            }
        }

        // Day selector chips (Mon–Sat)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(SchoolDayOfWeek.entries) { day ->
                    FilterChip(
                        selected = selectedDay == day,
                        onClick = { selectedDay = day },
                        label = { Text("${day.shortHindi} (${day.shortEnglish})") },
                        modifier = Modifier.testTag("tt_day_${day.name}")
                    )
                }
            }
        }

        if (!viewModeTeacher) {
            // Class & Section selectors
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(classes) { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = { selectedClass = cls },
                                label = { Text("कक्षा $cls") }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(sections) { sec ->
                            FilterChip(
                                selected = selectedSection == sec,
                                onClick = { selectedSection = sec },
                                label = { Text("सेक्शन $sec") }
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "कक्षा $selectedClass-$selectedSection • ${selectedDay.hindiLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isPrincipalOrAdmin) "स्लॉट पर टैप कर असाइन करें" else "केवल देखने हेतु",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(DEFAULT_PERIOD_TIMINGS, key = { it.periodNumber }) { period ->
                val slot = daySlots[period.periodNumber]
                TimetablePeriodCard(
                    period = period,
                    entry = slot,
                    canEdit = isPrincipalOrAdmin,
                    showClassInsteadOfTeacher = false,
                    onClick = {
                        if (isPrincipalOrAdmin) editingPeriod = period
                    }
                )
            }
        } else {
            // Teacher selector
            if (isPrincipalOrAdmin && teacherCandidates.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(teacherCandidates, key = { it.resolvedUniqueId + "_" + it.id }) { teacher ->
                            FilterChip(
                                selected = selectedTeacherId.equals(teacher.resolvedUniqueId, ignoreCase = true),
                                onClick = { selectedTeacherId = teacher.resolvedUniqueId },
                                label = { Text("${teacher.displayName} (${teacher.resolvedUniqueId})") }
                            )
                        }
                    }
                }
            }

            val teacherDaySlots = teacherGrid[selectedDay].orEmpty()
            item {
                val teacherTitle = selectedTeacherProfile?.let { "${it.displayName} (${it.resolvedUniqueId})" }
                    ?: selectedTeacherId.ifBlank { "शिक्षक" }
                Text(
                    text = "$teacherTitle • ${selectedDay.hindiLabel} (${teacherDaySlots.size} पीरियड)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (teacherDaySlots.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CalendarMonth,
                        title = "${selectedDay.hindiLabel} को कोई पीरियड निर्धारित नहीं",
                        description = "इस दिन के लिए अभी कोई कक्षा समय सारिणी में नहीं जोड़ी गई है।"
                    )
                }
            } else {
                items(DEFAULT_PERIOD_TIMINGS, key = { "t_${it.periodNumber}" }) { period ->
                    val slot = teacherDaySlots[period.periodNumber]
                    if (slot != null) {
                        TimetablePeriodCard(
                            period = period,
                            entry = slot,
                            canEdit = false,
                            showClassInsteadOfTeacher = true,
                            onClick = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetablePeriodCard(
    period: PeriodTiming,
    entry: TimetableEntry?,
    canEdit: Boolean,
    showClassInsteadOfTeacher: Boolean,
    onClick: () -> Unit
) {
    val isAssigned = entry != null
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = canEdit, onClick = onClick)
            .testTag("tt_period_card_${period.periodNumber}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isAssigned) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        border = BorderStroke(
            1.dp,
            if (isAssigned) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = if (isAssigned) EmeraldPresentContainer else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "P${period.periodNumber}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isAssigned) OnEmeraldPresentContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = entry?.startTime?.ifBlank { period.startTime } ?: period.startTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAssigned) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (entry != null) {
                    Text(
                        text = entry.subjectName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (showClassInsteadOfTeacher) {
                            "कक्षा ${entry.classSectionKey}" + (if (entry.roomNo.isNotBlank()) " • कक्ष ${entry.roomNo}" else "")
                        } else {
                            "${entry.teacherName} (${entry.teacherUserId})" + (if (entry.roomNo.isNotBlank()) " • कक्ष ${entry.roomNo}" else "")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${entry.startTime.ifBlank { period.startTime }} – ${entry.endTime.ifBlank { period.endTime }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Text(
                        text = "खाली पीरियड (Unassigned)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${period.startTime} – ${period.endTime}" + if (canEdit) " • असाइन करने हेतु टैप करें" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (canEdit) {
                Icon(
                    imageVector = if (isAssigned) Icons.Default.Edit else Icons.Default.Add,
                    contentDescription = "पीरियड संपादित करें",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun TimetableSlotEditorDialog(
    className: String,
    section: String,
    day: SchoolDayOfWeek,
    period: PeriodTiming,
    existingEntry: TimetableEntry?,
    classMappings: List<TeacherSubjectMapping>,
    allTeachers: List<StaffProfile>,
    allTimetableEntries: List<TimetableEntry>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        startTime: String,
        endTime: String,
        subjectName: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        roomNo: String
    ) -> Unit,
    onDelete: (() -> Unit)?
) {
    var subjectName by remember {
        mutableStateOf(existingEntry?.subjectName ?: classMappings.firstOrNull()?.subjectName ?: DEFAULT_SCHOOL_SUBJECTS.first())
    }
    var teacherUserId by remember {
        mutableStateOf(
            existingEntry?.teacherUserId
                ?: classMappings.firstOrNull()?.teacherUserId
                ?: allTeachers.firstOrNull()?.resolvedUniqueId.orEmpty()
        )
    }
    var teacherAuthUid by remember {
        mutableStateOf(
            existingEntry?.teacherAuthUid
                ?: classMappings.firstOrNull()?.teacherAuthUid
                ?: allTeachers.firstOrNull()?.userId.orEmpty()
        )
    }
    var teacherName by remember {
        mutableStateOf(
            existingEntry?.teacherName
                ?: classMappings.firstOrNull()?.teacherName
                ?: allTeachers.firstOrNull()?.displayName.orEmpty()
        )
    }
    var startTime by remember { mutableStateOf(existingEntry?.startTime?.ifBlank { period.startTime } ?: period.startTime) }
    var endTime by remember { mutableStateOf(existingEntry?.endTime?.ifBlank { period.endTime } ?: period.endTime) }
    var roomNo by remember { mutableStateOf(existingEntry?.roomNo.orEmpty()) }

    val conflictEntry = remember(allTimetableEntries, day, period.periodNumber, teacherUserId, teacherAuthUid, className, section) {
        ClassAccessAndTimetableHelper.findTeacherTimetableConflict(
            entries = allTimetableEntries,
            dayOfWeek = day,
            periodNumber = period.periodNumber,
            teacherUserId = teacherUserId,
            teacherAuthUid = teacherAuthUid,
            targetClassName = className,
            targetSection = section
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("पीरियड ${period.periodNumber} • ${day.hindiLabel}", fontWeight = FontWeight.Bold)
                Text(
                    "कक्षा $className-$section",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (classMappings.isNotEmpty()) {
                    Text(
                        text = "इस कक्षा के मैप किए गए विषय–शिक्षक चुनें:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(classMappings, key = { it.id }) { m ->
                            val selected = m.subjectName == subjectName && m.teacherUserId == teacherUserId
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    subjectName = m.subjectName
                                    teacherUserId = m.teacherUserId
                                    teacherAuthUid = m.teacherAuthUid
                                    teacherName = m.teacherName
                                },
                                label = { Text("${m.subjectName} (${m.teacherName})") }
                            )
                        }
                    }
                }

                if (allTeachers.isNotEmpty()) {
                    Text(
                        text = "अथवा शिक्षक चुनें:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(allTeachers, key = { it.resolvedUniqueId + "_" + it.id }) { t ->
                            FilterChip(
                                selected = teacherUserId.equals(t.resolvedUniqueId, ignoreCase = true),
                                onClick = {
                                    teacherUserId = t.resolvedUniqueId
                                    teacherAuthUid = t.userId
                                    teacherName = t.displayName
                                },
                                label = { Text("${t.displayName} (${t.resolvedUniqueId})") }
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("प्रारंभ") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("समाप्ति") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = roomNo,
                    onValueChange = { roomNo = it },
                    label = { Text("कक्ष संख्या (Room No - वैकल्पिक)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (conflictEntry != null) {
                    Surface(
                        color = CrimsonAbsentContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = CrimsonAbsent)
                            Text(
                                text = "टकराव (Conflict): $teacherName इस समय कक्षा ${conflictEntry.classSectionKey} (${conflictEntry.subjectName}) में व्यस्त हैं!",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonAbsent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(startTime, endTime, subjectName, teacherUserId, teacherAuthUid, teacherName, roomNo)
                },
                enabled = !isBusy && conflictEntry == null && subjectName.isNotBlank() && teacherUserId.isNotBlank(),
                modifier = Modifier.testTag("save_timetable_slot_button")
            ) {
                Text("सेव करें")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onDelete != null) {
                    OutlinedButton(onClick = onDelete, enabled = !isBusy) {
                        Text("हटाएं", color = CrimsonAbsent)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("रद्द करें")
                }
            }
        }
    )
}
