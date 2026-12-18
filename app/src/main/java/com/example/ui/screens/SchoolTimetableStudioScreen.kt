package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.DailyTeacherAttendanceRecord
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.TeacherArrangement
import com.example.data.model.TeacherDailyAttendanceStatus
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.data.model.lessonPlanClassSortOrder
import com.example.ui.components.FixedMasterTimetableGridSection
import com.example.ui.components.LiveTeacherAttendanceAndProxyPanel
import com.example.ui.components.RosterTeacherItem
import com.example.ui.components.TeacherProxyAdvisor
import com.example.ui.components.TimetablePdfPreviewDialog
import com.example.ui.components.WingTimetableSelectorCard
import com.example.ui.components.ZoomableContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.SaffronGold
import com.example.util.ClassSectionKey
import com.example.util.ExportedArtifact
import com.example.util.LowAttendanceExportHelper
import com.example.util.SandipaniMasterTimetableSeed
import com.example.util.TimetableAutoGenerator
import com.example.util.TimetableExportHelper
import com.example.util.UnifiedTeacherRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Dedicated Automatic Timetable Generation, Schedule Configuration, Tap-to-Swap Manual Adjustment,
 * Multi-View (Class / Section / Teacher / Subject) & Printable PDF/Excel Export Studio.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SchoolTimetableStudioScreen(
    settings: SchoolSettings,
    students: List<Student>,
    approvedTeachers: List<UnifiedTeacherRecord>,
    mappings: List<TeacherSubjectMapping>,
    timetableEntries: List<TimetableEntry>,
    timetableConfig: TimetableConfig,
    isPrincipalOrAdmin: Boolean,
    currentUserUid: String,
    currentTeacherKey: String,
    isBusy: Boolean,
    statusMessage: String?,
    onClearStatusMessage: () -> Unit,
    onSaveConfig: (TimetableConfig, (Boolean, String) -> Unit) -> Unit,
    onAutoGenerateAndSave: (TimetableConfig, Boolean, (Boolean, String) -> Unit) -> Unit,
    onSwapOrMovePeriod: (
        sourceEntry: TimetableEntry,
        targetDay: SchoolDayOfWeek,
        targetPeriod: Int,
        config: TimetableConfig,
        onDone: (Boolean, String) -> Unit
    ) -> Unit,
    onSaveManualSlot: (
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
    onDeleteSlot: (TimetableEntry) -> Unit,
    onOpenTeacherAllocation: () -> Unit = {},
    onAutoGenerateScopedAndSave: ((
        config: TimetableConfig,
        preserveExisting: Boolean,
        targetClassName: String?,
        targetSection: String?,
        onDone: (Boolean, String) -> Unit
    ) -> Unit)? = null,
    classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
    onDownloadPdf: ((ExportedArtifact) -> Unit)? = null,
    onDownloadCsv: ((ExportedArtifact) -> Unit)? = null,
    initialTab: Int = 0,
    selectedDateIso: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
    dailyTeacherAttendance: List<DailyTeacherAttendanceRecord> = emptyList(),
    teacherArrangements: List<TeacherArrangement> = emptyList(),
    lastAttendanceSyncMillis: Long = System.currentTimeMillis(),
    onLoadSvbpMasterSeed: (((Boolean, String) -> Unit) -> Unit)? = null,
    onImportMasterCsv: ((String, TimetableConfig, (Boolean, String) -> Unit) -> Unit)? = null,
    onLockSchoolWidePeriod: ((TimetableConfig, List<Pair<String, String>>, (Boolean, String) -> Unit) -> Unit)? = null,
    onSaveFixedMasterCell: ((
        config: TimetableConfig,
        className: String,
        section: String,
        periodNumber: Int,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        subjectName: String,
        activityTags: String,
        onDone: (Boolean, String) -> Unit
    ) -> Unit)? = null,
    onSwapFixedMasterPeriods: ((
        config: TimetableConfig,
        className: String,
        section: String,
        periodA: Int,
        periodB: Int,
        onDone: (Boolean, String) -> Unit
    ) -> Unit)? = null,
    onMarkTeacherDailyAttendance: ((
        dateIso: String,
        teacherKey: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String,
        status: TeacherDailyAttendanceStatus
    ) -> Unit)? = null,
    onMarkAllTeachersPresent: ((String, List<RosterTeacherItem>) -> Unit)? = null,
    onSaveProxyArrangement: ((
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        startTime: String,
        endTime: String,
        className: String,
        section: String,
        subjectName: String,
        absentTeacherUserId: String,
        absentTeacherAuthUid: String,
        absentTeacherName: String,
        substituteTeacherUserId: String,
        substituteTeacherAuthUid: String,
        substituteTeacherName: String,
        substituteTeacherEmail: String
    ) -> Unit)? = null,
    onDeleteProxyArrangement: ((TeacherArrangement) -> Unit)? = null,
    permissionNotice: String? = null,
    onDismissPermissionNotice: () -> Unit = {},
    initialTeacherKey: String? = null,
    onAutoGenerateForWing: ((
        config: TimetableConfig,
        preserveExisting: Boolean,
        targetWing: SchoolWing?,
        onDone: (Boolean, String) -> Unit
    ) -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearStatusMessage()
        }
    }

    // Tabs: 0 = Master/Class/Teacher/Subject Grid, 1 = Fixed 6-Day Setup & Auto-Generate, 2 = Live Staff Attendance & Proxy
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var viewMode by remember(initialTeacherKey) {
        mutableStateOf(if (!initialTeacherKey.isNullOrBlank()) "TEACHER" else "MASTER_GRID")
    } // MASTER_GRID | CLASS | TEACHER | SUBJECT
    var selectedWing by remember { mutableStateOf<SchoolWing?>(null) } // null = All 5 Wings
    var teacherViewSearchQuery by remember { mutableStateOf("") }
    var showLoadSeedConfirmDialog by remember { mutableStateOf(false) }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && onImportMasterCsv != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                }
                if (text.isNullOrBlank()) {
                    snackbarHostState.showSnackbar("चयनित CSV फ़ाइल पढ़ी नहीं जा सकी।")
                } else {
                    onImportMasterCsv(text, timetableConfig) { ok, msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                        if (ok) {
                            viewMode = "MASTER_GRID"
                            selectedTab = 0
                        }
                    }
                }
            }
        }
    }

    val unifiedRosterForViews = remember(approvedTeachers, timetableEntries) {
        TeacherProxyAdvisor.buildUnifiedRoster(approvedTeachers, timetableEntries)
    }
    val todayDayOfWeek = remember(selectedDateIso) {
        val cal = Calendar.getInstance()
        runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(selectedDateIso)
            if (parsed != null) cal.time = parsed
        }
        when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> SchoolDayOfWeek.MONDAY
            Calendar.TUESDAY -> SchoolDayOfWeek.TUESDAY
            Calendar.WEDNESDAY -> SchoolDayOfWeek.WEDNESDAY
            Calendar.THURSDAY -> SchoolDayOfWeek.THURSDAY
            Calendar.FRIDAY -> SchoolDayOfWeek.FRIDAY
            Calendar.SATURDAY -> SchoolDayOfWeek.SATURDAY
            else -> SchoolDayOfWeek.MONDAY
        }
    }

    val availableClasses = remember(settings, students, mappings, timetableEntries, classTeacherAssignments) {
        (SCHOOL_CLASSES +
            settings.customClasses +
            students.map { it.className } +
            mappings.map { it.className } +
            classTeacherAssignments.filter { it.active }.map { it.className } +
            timetableEntries.map { it.className })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedWith(compareBy<String> { lessonPlanClassSortOrder(it) }.thenBy { it })
    }

    var selectedClass by remember(availableClasses) {
        mutableStateOf(
            timetableEntries.firstOrNull()?.className
                ?: mappings.firstOrNull()?.className
                ?: availableClasses.firstOrNull()
                ?: "6"
        )
    }
    val availableSections = remember(selectedClass, settings, students, mappings, timetableEntries) {
        (settings.effectiveSectionsForClass(selectedClass, students) +
            mappings.filter { it.className.equals(selectedClass, ignoreCase = true) }.map { it.section } +
            timetableEntries.filter { it.className.equals(selectedClass, ignoreCase = true) }.map { it.section })
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    var selectedSection by remember(selectedClass, availableSections) {
        mutableStateOf(
            availableSections.firstOrNull() ?: "A"
        )
    }
    var selectedTeacherFilterKey by remember(approvedTeachers, currentTeacherKey, initialTeacherKey) {
        mutableStateOf(
            initialTeacherKey?.takeIf { key ->
                approvedTeachers.any { it.canonicalKey == key } ||
                    unifiedRosterForViews.any { it.canonicalKey == key }
            }
                ?: approvedTeachers.firstOrNull {
                    it.authUid == currentUserUid || it.canonicalKey == currentTeacherKey
                }?.canonicalKey
                ?: approvedTeachers.firstOrNull()?.canonicalKey.orEmpty()
        )
    }
    val allSubjects = remember(mappings, timetableEntries) {
        (mappings.map { it.subjectName } + timetableEntries.map { it.subjectName })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    var selectedSubjectFilter by remember(allSubjects) {
        mutableStateOf(allSubjects.firstOrNull().orEmpty())
    }

    // Tap-to-swap state
    var swapSourceEntry by remember { mutableStateOf<TimetableEntry?>(null) }
    var manualEditCell by remember { mutableStateOf<Pair<SchoolDayOfWeek, Int>?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var previewPdfArtifact by remember { mutableStateOf<Pair<ExportedArtifact, String>?>(null) }

    val allScheduledClassSections = remember(timetableEntries, mappings, classTeacherAssignments, students, settings) {
        val fromData = timetableEntries.map { ClassSectionKey(it.className, it.section.ifBlank { "A" }) } +
            mappings.filter { it.active }.map { ClassSectionKey(it.className, it.section.ifBlank { "A" }) } +
            classTeacherAssignments.filter { it.active }.map { ClassSectionKey(it.className, it.section.ifBlank { "A" }) } +
            students.map { ClassSectionKey(it.className, it.section.ifBlank { "A" }) }
        val wingFallbacks = SchoolWing.entries.flatMap { wing ->
            wing.classes.flatMap { cls ->
                val secs = settings.effectiveSectionsForClass(cls, students).ifEmpty { listOf("A") }
                secs.map { sec -> ClassSectionKey(cls, sec) }
            }
        }
        (fromData + wingFallbacks)
            .filter { it.normalizedClass.isNotBlank() }
            .distinct()
            .sortedWith(
                compareBy<ClassSectionKey> { lessonPlanClassSortOrder(it.normalizedClass) }
                    .thenBy { it.normalizedClass }
                    .thenBy { it.normalizedSection }
            )
    }

    val wingFilteredClasses = remember(availableClasses, selectedWing) {
        if (selectedWing == null) availableClasses
        else availableClasses.filter { selectedWing!!.containsClass(it) }.ifEmpty { selectedWing!!.classes }
    }
    LaunchedEffect(selectedWing, wingFilteredClasses) {
        if (wingFilteredClasses.isNotEmpty() && selectedClass !in wingFilteredClasses) {
            selectedClass = wingFilteredClasses.first()
        }
    }

    // Live conflict check across the entire 5-wing timetable
    val liveConflicts = remember(timetableEntries, mappings, timetableConfig) {
        TimetableAutoGenerator.validateTimetableConflicts(timetableEntries, mappings, timetableConfig)
    }
    val masterClashSummary = remember(timetableEntries, timetableConfig) {
        TimetableAutoGenerator.validateFixedMasterGridClashes(timetableEntries, timetableConfig)
    }
    val wingFilteredMasterEntries = remember(timetableEntries, selectedWing) {
        if (selectedWing == null) timetableEntries
        else timetableEntries.filter { selectedWing!!.containsClass(it.className) }
    }
    val wingFilteredScheduledClassSections = remember(allScheduledClassSections, selectedWing) {
        if (selectedWing == null) allScheduledClassSections
        else allScheduledClassSections.filter { selectedWing!!.containsClass(it.normalizedClass) }
    }
    val periodSlots = remember(timetableConfig) {
        TimetableAutoGenerator.computePeriodTimeSlots(timetableConfig)
    }

    val filteredEntries = remember(
        viewMode, timetableEntries, wingFilteredMasterEntries, selectedClass, selectedSection,
        selectedTeacherFilterKey, approvedTeachers, unifiedRosterForViews, selectedSubjectFilter
    ) {
        when (viewMode) {
            "MASTER_GRID" -> wingFilteredMasterEntries
            "CLASS" -> timetableEntries.filter {
                it.className.equals(selectedClass, ignoreCase = true) &&
                    it.section.equals(selectedSection, ignoreCase = true)
            }
            "TEACHER" -> {
                val t = unifiedRosterForViews.firstOrNull { it.canonicalKey == selectedTeacherFilterKey }
                    ?: unifiedRosterForViews.firstOrNull()
                if (t == null) emptyList()
                else timetableEntries.filter { e ->
                    TeacherProxyAdvisor.matchesTeacher(e, t.canonicalKey, t.teacherUserId, t.teacherAuthUid, t.teacherName)
                }
            }
            else -> timetableEntries.filter {
                it.subjectName.equals(selectedSubjectFilter, ignoreCase = true)
            }
        }
    }

    val currentViewSubtitle = when (viewMode) {
        "MASTER_GRID" -> selectedWing?.let { "Master_6Day_${it.englishLabel.replace(' ', '_')}" } ?: "Master_6Day_All_5_Wings"
        "CLASS" -> "Class_${selectedClass}_${selectedSection}"
        "TEACHER" -> unifiedRosterForViews.firstOrNull { it.canonicalKey == selectedTeacherFilterKey }?.teacherName ?: "Teacher"
        else -> selectedSubjectFilter.ifBlank { "Subject" }
    }

    // Editable Config state
    var cfgSession by remember(timetableConfig) { mutableStateOf(timetableConfig.academicSession) }
    var cfgWorkingDays by remember(timetableConfig) { mutableStateOf(timetableConfig.activeDayEnums.toSet()) }
    var cfgStartTime by remember(timetableConfig) { mutableStateOf(timetableConfig.schoolStartTime) }
    var cfgEndTime by remember(timetableConfig) { mutableStateOf(timetableConfig.schoolEndTime) }
    var cfgPeriodsPerDay by remember(timetableConfig) { mutableIntStateOf(timetableConfig.periodsPerDay) }
    var cfgPeriodDuration by remember(timetableConfig) { mutableIntStateOf(timetableConfig.periodDurationMinutes) }
    var cfgAssemblyMins by remember(timetableConfig) { mutableIntStateOf(timetableConfig.assemblyMinutes) }
    var cfgShortBreakAfter by remember(timetableConfig) { mutableIntStateOf(timetableConfig.shortBreakAfterPeriod) }
    var cfgShortBreakMins by remember(timetableConfig) { mutableIntStateOf(timetableConfig.shortBreakMinutes) }
    var cfgLunchBreakAfter by remember(timetableConfig) { mutableIntStateOf(timetableConfig.lunchBreakAfterPeriod) }
    var cfgLunchBreakMins by remember(timetableConfig) { mutableIntStateOf(timetableConfig.lunchBreakMinutes) }
    var cfgAllowTeamTeaching by remember(timetableConfig) { mutableStateOf(timetableConfig.allowTeamTeaching) }
    var cfgPublished by remember(timetableConfig) { mutableStateOf(timetableConfig.published) }
    var cfgMaxTeacherWeekly by remember(timetableConfig) { mutableIntStateOf(timetableConfig.maxTeacherPeriodsPerWeek) }
    var cfgMaxTeacherDaily by remember(timetableConfig) { mutableIntStateOf(timetableConfig.maxTeacherPeriodsPerDay) }
    var cfgFixedSixDayMode by remember(timetableConfig) { mutableStateOf(timetableConfig.fixedSixDayMode) }
    var cfgHeaderTitle by remember(timetableConfig) { mutableStateOf(timetableConfig.headerTitle) }
    var cfgEffectiveDate by remember(timetableConfig) { mutableStateOf(timetableConfig.effectiveDate) }
    var cfgPrayerStart by remember(timetableConfig) { mutableStateOf(timetableConfig.prayerStartTime) }
    var cfgPrayerEnd by remember(timetableConfig) { mutableStateOf(timetableConfig.prayerEndTime) }
    var cfgLunchStart by remember(timetableConfig) { mutableStateOf(timetableConfig.lunchStartTime) }
    var cfgLunchEnd by remember(timetableConfig) { mutableStateOf(timetableConfig.lunchEndTime) }
    var cfgFixedPeriod by remember(timetableConfig) { mutableIntStateOf(timetableConfig.fixedSchoolWidePeriod) }
    var cfgFixedLabel by remember(timetableConfig) { mutableStateOf(timetableConfig.fixedSchoolWideLabel) }
    var cfgPreventActivityClash by remember(timetableConfig) { mutableStateOf(timetableConfig.preventActivityTagClash) }
    var preserveExistingOnAutoGen by remember { mutableStateOf(false) }
    var autoGenSingleClassOnly by remember { mutableStateOf(false) }

    val reviewRequiredEntries = remember(timetableEntries) {
        timetableEntries.filter { it.needsSyncReview }
    }
    val classSubjectQuotas = remember(selectedClass, selectedSection, mappings, timetableEntries) {
        com.example.util.TeacherAllocationEngine.computeSubjectQuotasForSection(
            className = selectedClass,
            section = selectedSection,
            mappings = mappings,
            entries = timetableEntries
        )
    }

    fun buildEditedConfig(): TimetableConfig = timetableConfig.copy(
        academicSession = cfgSession.trim().ifBlank { settings.academicSession },
        workingDays = if (cfgFixedSixDayMode) {
            SchoolDayOfWeek.entries.map { it.name }
        } else {
            SchoolDayOfWeek.entries.filter { it in cfgWorkingDays }.map { it.name }
                .ifEmpty { listOf(SchoolDayOfWeek.MONDAY.name) }
        },
        schoolStartTime = cfgStartTime.trim().ifBlank { "10:30" },
        schoolEndTime = cfgEndTime.trim().ifBlank { "16:35" },
        periodsPerDay = cfgPeriodsPerDay.coerceIn(1, 12),
        periodDurationMinutes = cfgPeriodDuration.coerceIn(15, 120),
        assemblyMinutes = cfgAssemblyMins.coerceIn(0, 60),
        shortBreakAfterPeriod = cfgShortBreakAfter.coerceIn(0, 12),
        shortBreakMinutes = cfgShortBreakMins.coerceIn(0, 60),
        lunchBreakAfterPeriod = cfgLunchBreakAfter.coerceIn(0, 12),
        lunchBreakMinutes = cfgLunchBreakMins.coerceIn(0, 90),
        maxTeacherPeriodsPerWeek = cfgMaxTeacherWeekly.coerceIn(1, 60),
        maxTeacherPeriodsPerDay = cfgMaxTeacherDaily.coerceIn(1, 12),
        allowTeamTeaching = cfgAllowTeamTeaching,
        published = cfgPublished,
        fixedSixDayMode = cfgFixedSixDayMode,
        headerTitle = cfgHeaderTitle.trim().ifBlank { SandipaniMasterTimetableSeed.DEFAULT_HEADER_TITLE },
        effectiveDate = cfgEffectiveDate.trim().ifBlank { SandipaniMasterTimetableSeed.DEFAULT_EFFECTIVE_DATE },
        prayerStartTime = cfgPrayerStart.trim().ifBlank { "10:30" },
        prayerEndTime = cfgPrayerEnd.trim().ifBlank { "11:00" },
        lunchStartTime = cfgLunchStart.trim().ifBlank { "01:20" },
        lunchEndTime = cfgLunchEnd.trim().ifBlank { "01:50" },
        fixedSchoolWidePeriod = cfgFixedPeriod.coerceIn(0, 12),
        fixedSchoolWideLabel = cfgFixedLabel.trim().ifBlank { SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_SUBJECT },
        preventActivityTagClash = cfgPreventActivityClash
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "स्वचालित समय-सारिणी स्टूडियो",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Conflict-Free Auto Timetable & Config",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("timetable_studio_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isPrincipalOrAdmin) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("मास्टर ग्रिड", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(Icons.Rounded.GridOn, contentDescription = null) },
                        modifier = Modifier.testTag("tt_tab_grid")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("सेटिंग्स", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        modifier = Modifier.testTag("tt_tab_config")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("स्टाफ व प्रॉक्सी", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(Icons.Rounded.Groups, contentDescription = null) },
                        modifier = Modifier.testTag("tt_tab_proxy")
                    )
                }
            }

            if (!permissionNotice.isNullOrBlank()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("firestore_permission_notice_card"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Firestore अनुमति सूचना",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = permissionNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismissPermissionNotice,
                            modifier = Modifier.testTag("dismiss_firestore_permission_notice")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "सूचना बंद करें",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            if (!isPrincipalOrAdmin && !timetableConfig.published && timetableEntries.isEmpty()) {
                // Clean unpublished state for Teachers
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "समय-सारिणी अभी प्रकाशित नहीं हुई है",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Timetable not published yet. Please check back once the Principal or Super Admin publishes the weekly timetable.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (selectedTab == 0 || !isPrincipalOrAdmin) {
                ZoomableContainer(
                    testTagPrefix = "tt_studio_grid_zoom",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Conflict health banner + Export buttons
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (liveConflicts.isEmpty()) {
                                    EmeraldPresent.copy(alpha = 0.12f)
                                } else {
                                    CrimsonAbsent.copy(alpha = 0.12f)
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (liveConflicts.isEmpty()) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = if (liveConflicts.isEmpty()) EmeraldPresent else CrimsonAbsent
                                    )
                                    Text(
                                        text = when {
                                            liveConflicts.isNotEmpty() ->
                                                "${liveConflicts.size} टकराव मिले (Conflicts Detected — Auto-Generate या Swap से सुधारें)"
                                            reviewRequiredEntries.isNotEmpty() ->
                                                "${reviewRequiredEntries.size} स्लॉट समीक्षा आवश्यक (Allocation Updated — Tap slot to Reassign)"
                                            else ->
                                                "टकराव-मुक्त समय-सारिणी (0 Conflicts • ${timetableEntries.size} पीरियड सक्रिय)"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            liveConflicts.isNotEmpty() -> CrimsonAbsent
                                            reviewRequiredEntries.isNotEmpty() -> SaffronGold
                                            else -> EmeraldPresent
                                        }
                                    )
                                }
                                liveConflicts.take(3).forEach { c ->
                                    Text("• ${c.message}", style = MaterialTheme.typography.bodySmall, color = CrimsonAbsent)
                                }
                                reviewRequiredEntries.take(2).forEach { r ->
                                    Text(
                                        text = "• Review: Class ${r.classSectionKey} (${r.dayEnum.shortEnglish} P${r.periodNumber}) — ${r.syncNote.ifBlank { "Teacher allocation changed" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SaffronGold
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                isExporting = true
                                                val res = withContext(Dispatchers.IO) {
                                                    if (viewMode == "MASTER_GRID") {
                                                        val exportConfig = if (selectedWing != null) {
                                                            val baseHeader = timetableConfig.headerTitle.ifBlank { SandipaniMasterTimetableSeed.DEFAULT_HEADER_TITLE }
                                                            timetableConfig.copy(headerTitle = "$baseHeader — ${selectedWing!!.englishLabel.uppercase()}")
                                                        } else timetableConfig
                                                        TimetableExportHelper.generateMasterGridLandscapePdf(
                                                            context = context,
                                                            config = exportConfig,
                                                            entries = wingFilteredMasterEntries
                                                        )
                                                    } else {
                                                        TimetableExportHelper.generateTimetablePdf(
                                                            context = context,
                                                            schoolName = settings.schoolName,
                                                            titleSubtitle = currentViewSubtitle,
                                                            config = timetableConfig,
                                                            entries = filteredEntries,
                                                            showClassInCell = viewMode != "CLASS"
                                                        )
                                                    }
                                                }
                                                isExporting = false
                                                res.onSuccess { artifact ->
                                                    val label = if (viewMode == "MASTER_GRID") {
                                                        selectedWing?.let { "मास्टर टाइमटेबल — ${it.hindiLabel} (A4)" }
                                                            ?: "SVBP मास्टर टाइमटेबल (A4 Landscape)"
                                                    } else {
                                                        "समय-सारिणी — $currentViewSubtitle"
                                                    }
                                                    previewPdfArtifact = artifact to label
                                                }.onFailure {
                                                    snackbarHostState.showSnackbar("PDF प्रीव्यू विफल: ${it.localizedMessage}")
                                                }
                                            }
                                        },
                                        enabled = !isExporting && filteredEntries.isNotEmpty(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tt_view_pdf_btn")
                                    ) {
                                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (viewMode == "MASTER_GRID") "A4 मास्टर PDF" else "PDF देखें")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                isExporting = true
                                                val res = withContext(Dispatchers.IO) {
                                                    TimetableExportHelper.generateTimetablePdf(
                                                        context = context,
                                                        schoolName = settings.schoolName,
                                                        titleSubtitle = currentViewSubtitle,
                                                        config = timetableConfig,
                                                        entries = filteredEntries,
                                                        showClassInCell = viewMode != "CLASS"
                                                    )
                                                }
                                                isExporting = false
                                                res.onSuccess { artifact ->
                                                    if (onDownloadPdf != null) {
                                                        onDownloadPdf(artifact)
                                                    } else {
                                                        LowAttendanceExportHelper.shareArtifact(context, artifact, "Timetable $currentViewSubtitle")
                                                    }
                                                }.onFailure {
                                                    snackbarHostState.showSnackbar("PDF डाउनलोड विफल: ${it.localizedMessage}")
                                                }
                                            }
                                        },
                                        enabled = !isExporting && filteredEntries.isNotEmpty(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tt_export_pdf_btn")
                                    ) {
                                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("डाउनलोड PDF")
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                isExporting = true
                                                val res = withContext(Dispatchers.IO) {
                                                    TimetableExportHelper.generateMultiClassTimetablePdf(
                                                        context = context,
                                                        schoolName = settings.schoolName,
                                                        config = timetableConfig,
                                                        allEntries = wingFilteredMasterEntries,
                                                        classSections = wingFilteredScheduledClassSections,
                                                        titlePrefix = selectedWing?.englishLabel?.replace(' ', '_') ?: "All_Assigned_Classes"
                                                    )
                                                }
                                                isExporting = false
                                                res.onSuccess { artifact ->
                                                    previewPdfArtifact = artifact to "सभी कक्षाएँ समय-सारिणी (${wingFilteredScheduledClassSections.size} कक्षाएँ)"
                                                }.onFailure {
                                                    snackbarHostState.showSnackbar("सभी कक्षाओं का PDF विफल: ${it.localizedMessage}")
                                                }
                                            }
                                        },
                                        enabled = !isExporting && wingFilteredMasterEntries.isNotEmpty(),
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .testTag("tt_all_classes_pdf_btn")
                                    ) {
                                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = selectedWing?.let { "विंग PDF (${wingFilteredScheduledClassSections.size})" }
                                                ?: "सभी कक्षाएँ PDF (${wingFilteredScheduledClassSections.size})",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                isExporting = true
                                                val res = withContext(Dispatchers.IO) {
                                                    TimetableExportHelper.generateTimetablePdf(
                                                        context = context,
                                                        schoolName = settings.schoolName,
                                                        titleSubtitle = currentViewSubtitle,
                                                        config = timetableConfig,
                                                        entries = filteredEntries,
                                                        showClassInCell = viewMode != "CLASS"
                                                    )
                                                }
                                                isExporting = false
                                                res.onSuccess { artifact ->
                                                    LowAttendanceExportHelper.printPdfArtifact(context, artifact, "Timetable_$currentViewSubtitle")
                                                }.onFailure {
                                                    snackbarHostState.showSnackbar("Print विफल: ${it.localizedMessage}")
                                                }
                                            }
                                        },
                                        enabled = !isExporting && filteredEntries.isNotEmpty(),
                                        modifier = Modifier
                                            .weight(0.85f)
                                            .testTag("tt_print_btn")
                                    ) {
                                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("प्रिंट")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                isExporting = true
                                                val res = withContext(Dispatchers.IO) {
                                                    if (viewMode == "MASTER_GRID") {
                                                        TimetableExportHelper.exportMasterGridCsvFile(
                                                            context = context,
                                                            config = timetableConfig,
                                                            entries = wingFilteredMasterEntries
                                                        )
                                                    } else {
                                                        TimetableExportHelper.generateTimetableExcel(
                                                            context = context,
                                                            titleSubtitle = currentViewSubtitle,
                                                            config = timetableConfig,
                                                            entries = filteredEntries
                                                        )
                                                    }
                                                }
                                                isExporting = false
                                                res.onSuccess { artifact ->
                                                    if (viewMode == "MASTER_GRID" && onDownloadCsv != null) {
                                                        onDownloadCsv(artifact)
                                                    } else {
                                                        LowAttendanceExportHelper.shareArtifact(context, artifact, "Timetable $currentViewSubtitle")
                                                    }
                                                }.onFailure {
                                                    snackbarHostState.showSnackbar("Export विफल: ${it.localizedMessage}")
                                                }
                                            }
                                        },
                                        enabled = !isExporting && filteredEntries.isNotEmpty(),
                                        modifier = Modifier
                                            .weight(0.85f)
                                            .testTag("tt_export_excel_btn")
                                    ) {
                                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (viewMode == "MASTER_GRID") "CSV" else "Excel")
                                    }
                                }
                            }
                        }
                    }

                    // Prominent 5-Wing Master Timetable Selector + Live Cross-Wing 0-Clash Guard + 1-Tap Auto-Arrange
                    item {
                        WingTimetableSelectorCard(
                            selectedWing = selectedWing,
                            onSelectWing = { selectedWing = it },
                            timetableEntries = timetableEntries,
                            timetableConfig = timetableConfig,
                            mappings = mappings,
                            activeTeacherCount = approvedTeachers.size,
                            clashSummary = masterClashSummary,
                            canEditTimetable = isPrincipalOrAdmin,
                            isBusy = isBusy,
                            onAutoArrangeSelectedWing = {
                                val cfg = buildEditedConfig()
                                if (onAutoGenerateForWing != null) {
                                    onAutoGenerateForWing(cfg, false, selectedWing) { ok, msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                        if (ok) viewMode = "MASTER_GRID"
                                    }
                                } else {
                                    onAutoGenerateAndSave(cfg, false) { ok, msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                        if (ok) viewMode = "MASTER_GRID"
                                    }
                                }
                            }
                        )
                    }

                    // View Mode Switcher: Fixed 6-Day Master Grid | Class-Section | Teacher | Subject
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = viewMode == "MASTER_GRID",
                                    onClick = { viewMode = "MASTER_GRID"; swapSourceEntry = null },
                                    label = { Text("मास्टर ग्रिड (6-Day)") },
                                    leadingIcon = { Icon(Icons.Rounded.GridOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    modifier = Modifier.testTag("tt_view_master_grid")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = viewMode == "CLASS",
                                    onClick = { viewMode = "CLASS"; swapSourceEntry = null },
                                    label = { Text("कक्षा-सेक्शन वार") },
                                    modifier = Modifier.testTag("tt_view_class")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = viewMode == "TEACHER",
                                    onClick = { viewMode = "TEACHER"; swapSourceEntry = null },
                                    label = { Text("शिक्षक वार") },
                                    modifier = Modifier.testTag("tt_view_teacher")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = viewMode == "SUBJECT",
                                    onClick = { viewMode = "SUBJECT"; swapSourceEntry = null },
                                    label = { Text("विषय वार") },
                                    modifier = Modifier.testTag("tt_view_subject")
                                )
                            }
                        }
                    }

                    // Selector chips for active view mode (skipped for MASTER_GRID which shows selected wing/all classes)
                    if (viewMode != "MASTER_GRID") {
                        item {
                            when (viewMode) {
                                "CLASS" -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(wingFilteredClasses) { cls ->
                                                FilterChip(
                                                    selected = selectedClass == cls,
                                                    onClick = { selectedClass = cls; swapSourceEntry = null },
                                                    label = { Text("कक्षा $cls") }
                                                )
                                            }
                                        }
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(availableSections) { sec ->
                                                FilterChip(
                                                    selected = selectedSection == sec,
                                                    onClick = { selectedSection = sec; swapSourceEntry = null },
                                                    label = { Text("Section $sec") }
                                                )
                                            }
                                        }
                                    }
                                }
                                "TEACHER" -> {
                                    val filteredRoster = remember(unifiedRosterForViews, teacherViewSearchQuery) {
                                        val q = teacherViewSearchQuery.trim().lowercase(Locale.ROOT)
                                        if (q.isBlank()) unifiedRosterForViews
                                        else unifiedRosterForViews.filter { t ->
                                            t.teacherName.lowercase(Locale.ROOT).contains(q) ||
                                                t.teacherUserId.lowercase(Locale.ROOT).contains(q)
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = teacherViewSearchQuery,
                                            onValueChange = { teacherViewSearchQuery = it },
                                            placeholder = { Text("शिक्षक का नाम या ID खोजें (${unifiedRosterForViews.size} शिक्षक)...") },
                                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth().testTag("tt_teacher_view_search")
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(filteredRoster, key = { it.canonicalKey }) { t ->
                                                FilterChip(
                                                    selected = selectedTeacherFilterKey == t.canonicalKey,
                                                    onClick = { selectedTeacherFilterKey = t.canonicalKey },
                                                    label = { Text(t.teacherName) }
                                                )
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(allSubjects) { subj ->
                                            FilterChip(
                                                selected = selectedSubjectFilter == subj,
                                                onClick = { selectedSubjectFilter = subj },
                                                label = { Text(subj) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Subject Weekly Quota Tracker (CLASS view) OR Teacher Workload Summary (TEACHER view)
                    if (viewMode == "CLASS" && classSubjectQuotas.isNotEmpty()) {
                        item {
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
                                        text = "कक्षा $selectedClass-$selectedSection साप्ताहिक विषय कोटा (Weekly Quota Tracker)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        classSubjectQuotas.forEach { q ->
                                            val chipAccent = when {
                                                q.isOver -> CrimsonAbsent
                                                q.isMet -> EmeraldPresent
                                                else -> SaffronGold
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = chipAccent.copy(alpha = 0.12f),
                                                border = BorderStroke(1.dp, chipAccent.copy(alpha = 0.35f))
                                            ) {
                                                Text(
                                                    text = "${q.subjectName}: ${q.scheduledPerWeek}/${q.requiredPerWeek}p" +
                                                        when {
                                                            q.remainingPerWeek > 0 -> " (${q.remainingPerWeek} शेष)"
                                                            q.extraPerWeek > 0 -> " (+${q.extraPerWeek} अधिक)"
                                                            else -> " ✓"
                                                        },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = chipAccent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (viewMode == "TEACHER") {
                        item {
                            val selectedT = approvedTeachers.firstOrNull { it.canonicalKey == selectedTeacherFilterKey }
                            if (selectedT != null) {
                                val totalSlotsInWeek = timetableConfig.activeDayEnums.size * periodSlots.size
                                val taught = filteredEntries.size
                                val freeCount = (totalSlotsInWeek - taught).coerceAtLeast(0)
                                val assignedSubjects = mappings
                                    .filter { it.active && com.example.util.TeacherAllocationEngine.matchesMappingTeacher(it, selectedT) }
                                    .map { it.subjectName.trim() }.distinct()
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${selectedT.fullName} • कार्यभार: $taught / ${timetableConfig.maxTeacherPeriodsPerWeek} पीरियड/सप्ताह • Free: $freeCount पीरियड",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (assignedSubjects.isNotEmpty()) {
                                            Text(
                                                text = "आवंटित विषय: ${assignedSubjects.joinToString(", ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Active Tap-to-Swap banner
                    if (isPrincipalOrAdmin && viewMode == "CLASS" && swapSourceEntry != null) {
                        item {
                            val src = swapSourceEntry!!
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SaffronGold.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, SaffronGold)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = SaffronGold)
                                        Text(
                                            text = "Swap मोड सक्रिय: ${src.subjectName} (${src.dayEnum.hindiLabel} P${src.periodNumber}) को बदलने के लिए किसी अन्य सेल पर टैप करें।",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    TextButton(onClick = { swapSourceEntry = null }) {
                                        Text("रद्द करें")
                                    }
                                }
                            }
                        }
                    }

                    // Master 6-Day Grid OR Standard Day×Period Timetable Grid
                    if (viewMode == "MASTER_GRID") {
                        item {
                            val wingClassPairs = remember(allScheduledClassSections, selectedWing) {
                                allScheduledClassSections
                                    .filter { selectedWing == null || selectedWing!!.containsClass(it.normalizedClass) }
                                    .map { it.normalizedClass to it.normalizedSection }
                            }
                            FixedMasterTimetableGridSection(
                                config = timetableConfig,
                                entries = timetableEntries,
                                approvedTeachers = approvedTeachers,
                                isPrincipalOrAdmin = isPrincipalOrAdmin,
                                isBusy = isBusy,
                                selectedWing = selectedWing,
                                availableWingClassSections = wingClassPairs,
                                mappings = mappings,
                                onAutoArrangeFromMappings = {
                                    val cfg = buildEditedConfig()
                                    if (onAutoGenerateForWing != null) {
                                        onAutoGenerateForWing(cfg, false, selectedWing) { _, msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    } else {
                                        onAutoGenerateAndSave(cfg, false) { _, msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    }
                                },
                                onSaveCellAcrossSixDays = { cls, sec, periodNum, tId, tUid, tName, subj, tags ->
                                    onSaveFixedMasterCell?.invoke(
                                        timetableConfig, cls, sec, periodNum, tId, tUid, tName, subj, tags
                                    ) { _, msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                },
                                onExecuteSwapAcrossSixDays = { cls, sec, pA, pB ->
                                    onSwapFixedMasterPeriods?.invoke(timetableConfig, cls, sec, pA, pB) { _, msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                },
                                onLoadSeedRequested = { showLoadSeedConfirmDialog = true }
                            )
                        }
                    } else {
                    // Timetable Grid (horizontally scrollable table)
                    item {
                        val hScroll = rememberScrollState()
                        val days = timetableConfig.activeDayEnums
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(hScroll)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Header row
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .width(86.dp)
                                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                                            .padding(8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "दिन / Day",
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    periodSlots.forEach { slot ->
                                        Box(
                                            modifier = Modifier
                                                .width(126.dp)
                                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                                                .padding(vertical = 6.dp, horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = "पीरियड ${slot.periodNumber}",
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${slot.startTime}–${slot.endTime}",
                                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                }

                                // Day rows
                                days.forEach { day ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .width(86.dp)
                                                .height(74.dp)
                                                .background(
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .padding(6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = day.hindiLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = day.shortEnglish,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        periodSlots.forEach { slot ->
                                            val entry = filteredEntries.firstOrNull {
                                                it.dayEnum == day && it.periodNumber == slot.periodNumber
                                            }
                                            val isSwapSource = swapSourceEntry?.id != null && swapSourceEntry?.id == entry?.id
                                            Surface(
                                                modifier = Modifier
                                                    .width(126.dp)
                                                    .height(74.dp)
                                                    .clickable(enabled = isPrincipalOrAdmin && viewMode == "CLASS") {
                                                        val src = swapSourceEntry
                                                        if (src != null) {
                                                            if (src.id == entry?.id) {
                                                                swapSourceEntry = null
                                                            } else {
                                                                onSwapOrMovePeriod(src, day, slot.periodNumber, timetableConfig) { ok, msg ->
                                                                    swapSourceEntry = null
                                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                                }
                                                            }
                                                        } else if (entry != null) {
                                                            swapSourceEntry = entry
                                                        } else {
                                                            manualEditCell = day to slot.periodNumber
                                                        }
                                                    },
                                                shape = RoundedCornerShape(8.dp),
                                                color = when {
                                                    isSwapSource -> SaffronGold.copy(alpha = 0.24f)
                                                    entry?.needsSyncReview == true -> SaffronGold.copy(alpha = 0.20f)
                                                    entry != null -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                                    viewMode == "TEACHER" -> EmeraldPresent.copy(alpha = 0.08f)
                                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                                },
                                                border = BorderStroke(
                                                    width = if (isSwapSource || entry?.needsSyncReview == true) 2.dp else 1.dp,
                                                    color = when {
                                                        isSwapSource -> SaffronGold
                                                        entry?.needsSyncReview == true -> SaffronGold
                                                        else -> MaterialTheme.colorScheme.outlineVariant
                                                    }
                                                )
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(6.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (entry == null) {
                                                        Text(
                                                            text = when {
                                                                isPrincipalOrAdmin && viewMode == "CLASS" -> "+ जोड़ें"
                                                                viewMode == "TEACHER" -> "Free"
                                                                else -> "—"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = if (viewMode == "TEACHER") FontWeight.SemiBold else FontWeight.Normal,
                                                            color = if (viewMode == "TEACHER") EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    } else {
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            Text(
                                                                text = if (viewMode == "CLASS") entry.subjectName else "Cls ${entry.className}-${entry.section}",
                                                                style = MaterialTheme.typography.labelMedium,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = if (viewMode == "CLASS") entry.teacherName else entry.subjectName,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (entry.needsSyncReview) {
                                                                Text(
                                                                    text = "समीक्षा (Review)",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = SaffronGold
                                                                )
                                                            } else if (isPrincipalOrAdmin && viewMode == "CLASS") {
                                                                Text(
                                                                    text = if (isSwapSource) "चयनित (Swap)" else "टैप कर Swap",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = if (isSwapSource) SaffronGold else MaterialTheme.colorScheme.primary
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
                        }
                    }

                    // Quick Edit / Reassign & Delete triggers for currently selected swapSourceEntry
                    if (isPrincipalOrAdmin && swapSourceEntry != null) {
                        item {
                            val src = swapSourceEntry!!
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        manualEditCell = src.dayEnum to src.periodNumber
                                        swapSourceEntry = null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tt_edit_selected_slot_btn")
                                ) {
                                    Text("स्लॉट बदलें (Edit)")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onDeleteSlot(src)
                                        swapSourceEntry = null
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAbsent),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("हटाएं (P${src.periodNumber})")
                                }
                            }
                        }
                    }
                    } // end else (non-MASTER_GRID)
                }
                }
            } else if (selectedTab == 2) {
                // TAB 2: Live Teacher Attendance & Auto-Flagged 0-Clash Proxy Arrangements
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        LiveTeacherAttendanceAndProxyPanel(
                            dateIso = selectedDateIso,
                            dayOfWeek = todayDayOfWeek,
                            lastSyncMillis = lastAttendanceSyncMillis,
                            config = timetableConfig,
                            approvedTeachers = approvedTeachers,
                            timetableEntries = timetableEntries,
                            dailyTeacherAttendance = dailyTeacherAttendance,
                            teacherArrangements = teacherArrangements,
                            isPrincipalOrAdmin = isPrincipalOrAdmin,
                            isBusy = isBusy,
                            onMarkTeacherStatus = { item, status ->
                                onMarkTeacherDailyAttendance?.invoke(
                                    selectedDateIso,
                                    item.canonicalKey,
                                    item.teacherUserId,
                                    item.teacherAuthUid,
                                    item.teacherName,
                                    status
                                )
                            },
                            onMarkAllPresent = { roster ->
                                onMarkAllTeachersPresent?.invoke(selectedDateIso, roster)
                            },
                            onAssignProxy = { flagged, substitute ->
                                onSaveProxyArrangement?.invoke(
                                    selectedDateIso,
                                    todayDayOfWeek,
                                    flagged.entry.periodNumber,
                                    flagged.entry.startTime,
                                    flagged.entry.endTime,
                                    flagged.entry.className,
                                    flagged.entry.section,
                                    flagged.entry.subjectName,
                                    flagged.absentRecord.teacherUserId,
                                    flagged.absentRecord.teacherAuthUid,
                                    flagged.absentRecord.teacherName,
                                    substitute.teacherUserId,
                                    substitute.teacherAuthUid,
                                    substitute.teacherName,
                                    substitute.teacherEmail
                                )
                            },
                            onDeleteProxy = { arr -> onDeleteProxyArrangement?.invoke(arr) },
                            onPrintArrangementSlip = { absentList, arrList ->
                                scope.launch {
                                    isExporting = true
                                    val res = withContext(Dispatchers.IO) {
                                        TimetableExportHelper.generateDailyArrangementSlipPdf(
                                            context = context,
                                            schoolName = timetableConfig.headerTitle.ifBlank { settings.schoolName },
                                            dateIso = selectedDateIso,
                                            dayOfWeek = todayDayOfWeek,
                                            absentTeachers = absentList,
                                            arrangements = arrList
                                        )
                                    }
                                    isExporting = false
                                    res.onSuccess { artifact ->
                                        previewPdfArtifact = artifact to "दैनिक अरेंजमेंट स्लिप — $selectedDateIso"
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar("अरेंजमेंट स्लिप PDF विफल: ${err.localizedMessage}")
                                    }
                                }
                            }
                        )
                    }
                }
            } else {
                // TAB 1: Configurable Timetable Setup & 1-Tap Conflict-Free Auto-Generator (Admin/Principal/Super Admin)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Fixed 6-Day Master Timetable Quick Controls (Seed, CSV Import/Export, P7 दक्षता Lock)
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = EmeraldPresent.copy(alpha = 0.08f)),
                            border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.35f))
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
                                            text = "Select All 6 Working Days (Mon–Sat) — Fixed Mode",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldPresent
                                        )
                                        Text(
                                            text = "एक ही मास्टर समय-सारिणी सोम–शनि सभी 6 कार्यदिवसों में लागू (कक्षा-वार व शिक्षक-वार स्वतः सिंक)।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = cfgFixedSixDayMode,
                                        onCheckedChange = { checked ->
                                            cfgFixedSixDayMode = checked
                                            if (checked) cfgWorkingDays = SchoolDayOfWeek.entries.toSet()
                                        },
                                        modifier = Modifier.testTag("tt_fixed_six_day_toggle")
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showLoadSeedConfirmDialog = true },
                                        enabled = !isBusy && onLoadSvbpMasterSeed != null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tt_load_svbp_seed_btn")
                                    ) {
                                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("SVBP Seed (6A–8D)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val activeClasses = allScheduledClassSections.map { it.normalizedClass to it.normalizedSection }
                                            onLockSchoolWidePeriod?.invoke(buildEditedConfig(), activeClasses) { _, msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        },
                                        enabled = !isBusy && onLockSchoolWidePeriod != null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tt_lock_p7_dakshata_btn")
                                    ) {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Lock P$cfgFixedPeriod ($cfgFixedLabel)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { csvImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                                        enabled = !isBusy && onImportMasterCsv != null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tt_import_master_csv_btn")
                                    ) {
                                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("CSV इम्पोर्ट")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                isExporting = true
                                                val res = withContext(Dispatchers.IO) {
                                                    TimetableExportHelper.exportMasterGridCsvFile(context, timetableConfig, timetableEntries)
                                                }
                                                isExporting = false
                                                res.onSuccess { artifact ->
                                                    if (onDownloadCsv != null) onDownloadCsv(artifact)
                                                    else LowAttendanceExportHelper.shareArtifact(context, artifact, "SVBP Master Timetable CSV")
                                                }.onFailure { err ->
                                                    snackbarHostState.showSnackbar("CSV Export विफल: ${err.localizedMessage}")
                                                }
                                            }
                                        },
                                        enabled = !isExporting && timetableEntries.isNotEmpty(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tt_export_master_csv_btn")
                                    ) {
                                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("CSV एक्सपोर्ट")
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "स्वचालित टकराव-मुक्त समय-सारिणी जनरेटर (Auto-Generate Timetable)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "सक्रिय विषय-शिक्षक मैपिंग: ${mappings.size} • सख्त नियम लागू (कोई शिक्षक/कक्षा टकराव नहीं, केवल आवंटित शिक्षक, दैनिक/साप्ताहिक भार सीमा)।",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = !autoGenSingleClassOnly,
                                        onClick = { autoGenSingleClassOnly = false },
                                        label = { Text("संपूर्ण विद्यालय (All Classes)") },
                                        modifier = Modifier.testTag("tt_autogen_scope_all")
                                    )
                                    FilterChip(
                                        selected = autoGenSingleClassOnly,
                                        onClick = { autoGenSingleClassOnly = true },
                                        label = { Text("केवल कक्षा $selectedClass-$selectedSection") },
                                        modifier = Modifier.testTag("tt_autogen_scope_single")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "मौजूदा पीरियड सुरक्षित रखें (Preserve Existing)",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = preserveExistingOnAutoGen,
                                        onCheckedChange = { preserveExistingOnAutoGen = it }
                                    )
                                }
                                Button(
                                    onClick = {
                                        val cfg = buildEditedConfig()
                                        if (!autoGenSingleClassOnly && onAutoGenerateForWing != null) {
                                            onAutoGenerateForWing(cfg, preserveExistingOnAutoGen, selectedWing) { ok, msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                                if (ok) selectedTab = 0
                                            }
                                        } else if (onAutoGenerateScopedAndSave != null) {
                                            onAutoGenerateScopedAndSave(
                                                cfg,
                                                preserveExistingOnAutoGen,
                                                if (autoGenSingleClassOnly) selectedClass else null,
                                                if (autoGenSingleClassOnly) selectedSection else null
                                            ) { ok, msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                                if (ok) selectedTab = 0
                                            }
                                        } else {
                                            onAutoGenerateAndSave(cfg, preserveExistingOnAutoGen) { ok, msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                                if (ok) selectedTab = 0
                                            }
                                        }
                                    },
                                    enabled = !isBusy && mappings.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tt_auto_generate_btn")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(Modifier.width(8.dp))
                                    } else {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text(
                                        if (autoGenSingleClassOnly) {
                                            "कक्षा $selectedClass-$selectedSection ऑटो-जेनरेट करें"
                                        } else {
                                            "ऑटो-जेनरेट व सेव करें (Auto-Generate Conflict-Free)"
                                        }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "विद्यालय समय-सारिणी कॉन्फ़िगरेशन (Timetable Settings)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                OutlinedTextField(
                                    value = cfgHeaderTitle,
                                    onValueChange = { cfgHeaderTitle = it },
                                    label = { Text("प्रिंट हेडर शीर्षक (Editable School Header)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = cfgSession,
                                        onValueChange = { cfgSession = it },
                                        label = { Text("शैक्षणिक सत्र") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = cfgEffectiveDate,
                                        onValueChange = { cfgEffectiveDate = it },
                                        label = { Text("Effective Date") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = cfgPrayerStart,
                                        onValueChange = { cfgPrayerStart = it },
                                        label = { Text("Prayer Start") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = cfgPrayerEnd,
                                        onValueChange = { cfgPrayerEnd = it },
                                        label = { Text("Prayer End") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = cfgLunchStart,
                                        onValueChange = { cfgLunchStart = it },
                                        label = { Text("Lunch Start") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = cfgLunchEnd,
                                        onValueChange = { cfgLunchEnd = it },
                                        label = { Text("Lunch End") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = cfgFixedLabel,
                                        onValueChange = { cfgFixedLabel = it },
                                        label = { Text("Fixed P$cfgFixedPeriod लेबल (उदा. दक्षता)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    OutlinedTextField(
                                        value = cfgFixedPeriod.toString(),
                                        onValueChange = { v -> cfgFixedPeriod = v.filter { it.isDigit() }.toIntOrNull()?.coerceIn(0, 12) ?: 0 },
                                        label = { Text("Period #") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.6f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("गतिविधि टैग टकराव रोकें (Zero Activity/Room Tag Clash)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Switch(checked = cfgPreventActivityClash, onCheckedChange = { cfgPreventActivityClash = it })
                                }

                                Text("कार्य दिवस (Working Days):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    SchoolDayOfWeek.entries.forEach { d ->
                                        val isSel = d in cfgWorkingDays
                                        FilterChip(
                                            selected = isSel,
                                            onClick = {
                                                cfgWorkingDays = if (isSel && cfgWorkingDays.size > 1) cfgWorkingDays - d else cfgWorkingDays + d
                                            },
                                            label = { Text(d.hindiLabel) }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = cfgStartTime,
                                        onValueChange = { cfgStartTime = it },
                                        label = { Text("प्रारंभ समय (HH:mm)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = cfgEndTime,
                                        onValueChange = { cfgEndTime = it },
                                        label = { Text("समाप्ति समय (HH:mm)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Text("प्रतिदिन पीरियड (Periods/Day): $cfgPeriodsPerDay", style = MaterialTheme.typography.labelMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(6, 7, 8, 9, 10).forEach { n ->
                                        FilterChip(
                                            selected = cfgPeriodsPerDay == n,
                                            onClick = { cfgPeriodsPerDay = n },
                                            label = { Text("$n") }
                                        )
                                    }
                                }

                                Text("पीरियड अवधि (Minutes): $cfgPeriodDuration", style = MaterialTheme.typography.labelMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(30, 35, 40, 45, 50).forEach { m ->
                                        FilterChip(
                                            selected = cfgPeriodDuration == m,
                                            onClick = { cfgPeriodDuration = m },
                                            label = { Text("${m}m") }
                                        )
                                    }
                                }

                                Text("प्रार्थना सभा (Assembly): ${cfgAssemblyMins}m | लंच ब्रेक: ${cfgLunchBreakMins}m (पीरियड $cfgLunchBreakAfter के बाद)", style = MaterialTheme.typography.labelMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0, 15, 20, 30).forEach { a ->
                                        FilterChip(
                                            selected = cfgAssemblyMins == a,
                                            onClick = { cfgAssemblyMins = a },
                                            label = { Text("सभा ${a}m") }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(3, 4, 5).forEach { afterP ->
                                        FilterChip(
                                            selected = cfgLunchBreakAfter == afterP,
                                            onClick = { cfgLunchBreakAfter = afterP },
                                            label = { Text("लंच P$afterP बाद") }
                                        )
                                    }
                                    listOf(20, 30, 40).forEach { lm ->
                                        FilterChip(
                                            selected = cfgLunchBreakMins == lm,
                                            onClick = { cfgLunchBreakMins = lm },
                                            label = { Text("${lm}m") }
                                        )
                                    }
                                }

                                Text(
                                    text = "शिक्षक कार्यभार सीमा: अधिकतम $cfgMaxTeacherDaily पीरियड/दिन • अधिकतम $cfgMaxTeacherWeekly पीरियड/सप्ताह",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(5, 6, 7, 8).forEach { dCap ->
                                        FilterChip(
                                            selected = cfgMaxTeacherDaily == dCap,
                                            onClick = { cfgMaxTeacherDaily = dCap },
                                            label = { Text("$dCap/दिन") }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(24, 30, 32, 36, 40).forEach { wCap ->
                                        FilterChip(
                                            selected = cfgMaxTeacherWeekly == wCap,
                                            onClick = { cfgMaxTeacherWeekly = wCap },
                                            label = { Text("$wCap/सप्ताह") }
                                        )
                                    }
                                }

                                HorizontalDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("टीम टीचिंग की अनुमति (Allow Team Teaching)", modifier = Modifier.weight(1f))
                                    Switch(checked = cfgAllowTeamTeaching, onCheckedChange = { cfgAllowTeamTeaching = it })
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("शिक्षकों के लिए प्रकाशित करें (Published)", modifier = Modifier.weight(1f))
                                    Switch(checked = cfgPublished, onCheckedChange = { cfgPublished = it })
                                }

                                Button(
                                    onClick = {
                                        onSaveConfig(buildEditedConfig()) { _, msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tt_save_config_btn")
                                ) {
                                    Icon(Icons.Rounded.Save, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("कॉन्फ़िगरेशन सेव करें (Save Timetable Config)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Strict Allocation-Backed Manual Slot Dialog with Live Conflict Check & Free Slot Suggestions
    val cellToAdd = manualEditCell
    if (cellToAdd != null) {
        val (targetDay, targetPeriod) = cellToAdd
        val slotTiming = periodSlots.firstOrNull { it.periodNumber == targetPeriod }
        val allocatedSubjects = remember(mappings, selectedClass, selectedSection) {
            com.example.util.TeacherAllocationEngine.allocatedSubjectsForSection(selectedClass, selectedSection, mappings)
        }
        val dialogSubjects = remember(allocatedSubjects, selectedClass) {
            (allocatedSubjects + com.example.ui.components.classAppropriateSubjectsFor(selectedClass))
                .distinctBy { it.lowercase() }
        }
        var pickedSubject by remember(cellToAdd, dialogSubjects) {
            mutableStateOf(allocatedSubjects.firstOrNull() ?: dialogSubjects.firstOrNull().orEmpty())
        }
        val eligibleTeachers = remember(mappings, selectedClass, selectedSection, pickedSubject) {
            com.example.util.TeacherAllocationEngine.eligibleMappingsFor(
                className = selectedClass,
                section = selectedSection,
                subjectName = pickedSubject,
                mappings = mappings
            )
        }
        var pickedMappingId by remember(eligibleTeachers) {
            mutableStateOf(eligibleTeachers.firstOrNull()?.id.orEmpty())
        }
        val pickedMapping = eligibleTeachers.firstOrNull { it.id == pickedMappingId } ?: eligibleTeachers.firstOrNull()

        val liveValidation = remember(
            pickedMapping, selectedClass, selectedSection, targetDay, targetPeriod,
            pickedSubject, timetableEntries, mappings, timetableConfig
        ) {
            if (pickedMapping == null) {
                com.example.util.SlotValidationResult(
                    isValid = false,
                    errorType = com.example.util.SlotValidationErrorType.UNALLOCATED_TEACHER,
                    errorMessage = com.example.util.TeacherAllocationEngine.NO_ALLOCATED_TEACHER_MESSAGE
                )
            } else {
                com.example.util.TeacherAllocationEngine.validateSlotPlacement(
                    targetClassName = selectedClass,
                    targetSection = selectedSection,
                    dayOfWeek = targetDay,
                    periodNumber = targetPeriod,
                    subjectName = pickedMapping.subjectName,
                    teacherUserId = pickedMapping.teacherUserId,
                    teacherAuthUid = pickedMapping.teacherAuthUid,
                    teacherName = pickedMapping.teacherName,
                    existingEntries = timetableEntries,
                    mappings = mappings,
                    config = timetableConfig,
                    allowReplaceSameSectionSlot = true
                )
            }
        }

        AlertDialog(
            onDismissRequest = { manualEditCell = null },
            title = { Text("पीरियड आवंटन: कक्षा $selectedClass-$selectedSection (${targetDay.hindiLabel} P$targetPeriod)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. विषय चुनें (Select Subject):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        dialogSubjects.forEach { subj ->
                            val isAllocated = allocatedSubjects.any { it.equals(subj, ignoreCase = true) }
                            FilterChip(
                                selected = pickedSubject.equals(subj, ignoreCase = true),
                                onClick = { pickedSubject = subj },
                                label = { Text(if (isAllocated) "$subj ✓" else subj) }
                            )
                        }
                    }

                    HorizontalDivider()
                    Text("2. आवंटित शिक्षक चुनें (Allocated Teacher Only):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    if (eligibleTeachers.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonAbsent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, CrimsonAbsent.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = com.example.util.TeacherAllocationEngine.NO_ALLOCATED_TEACHER_MESSAGE,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonAbsent,
                                    fontWeight = FontWeight.SemiBold
                                )
                                OutlinedButton(
                                    onClick = {
                                        manualEditCell = null
                                        onOpenTeacherAllocation()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("tt_open_allocation_from_dialog_btn")
                                ) {
                                    Text("शिक्षक आवंटन खोलें (Open Teacher Allocation)")
                                }
                            }
                        }
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            eligibleTeachers.forEach { m ->
                                FilterChip(
                                    selected = pickedMapping?.id == m.id,
                                    onClick = { pickedMappingId = m.id },
                                    label = { Text("${m.teacherName} (${m.periodsPerWeek}p/w)") }
                                )
                            }
                        }

                        if (!liveValidation.isValid) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CrimsonAbsent.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, CrimsonAbsent.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = liveValidation.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CrimsonAbsent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (liveValidation.suggestedFreeSlots.isNotEmpty()) {
                                        Text(
                                            text = "सुझाए गए फ्री स्लॉट (Tap to switch):",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            liveValidation.suggestedFreeSlots.forEach { suggestion ->
                                                FilterChip(
                                                    selected = false,
                                                    onClick = {
                                                        manualEditCell = suggestion.dayOfWeek to suggestion.periodNumber
                                                    },
                                                    label = { Text(suggestion.label) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (liveValidation.warningMessage.isNotBlank()) {
                            Text(
                                text = liveValidation.warningMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = SaffronGold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val m = pickedMapping ?: return@Button
                        onSaveManualSlot(
                            selectedClass,
                            selectedSection,
                            targetDay,
                            targetPeriod,
                            slotTiming?.startTime ?: "10:30 AM",
                            slotTiming?.endTime ?: "11:10 AM",
                            m.subjectName,
                            m.teacherUserId,
                            m.teacherAuthUid,
                            m.teacherName,
                            "R-$selectedClass$selectedSection"
                        ) { ok ->
                            if (ok) manualEditCell = null
                        }
                    },
                    enabled = pickedMapping != null && liveValidation.isValid && !isBusy,
                    modifier = Modifier.testTag("tt_dialog_save_slot_btn")
                ) {
                    Text("सेव करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { manualEditCell = null }) { Text("बंद करें") }
            }
        )
    }

    val activePreview = previewPdfArtifact
    if (activePreview != null) {
        TimetablePdfPreviewDialog(
            artifact = activePreview.first,
            title = activePreview.second,
            onDownloadPdf = onDownloadPdf,
            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
            onDismiss = { previewPdfArtifact = null }
        )
    }

    if (showLoadSeedConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLoadSeedConfirmDialog = false },
            title = { Text("SVBP सान्दीपनि मास्टर टाइमटेबल लोड करें?") },
            text = {
                Text(
                    "इससे SVBP SANDIPANI HSS SHAJAPUR की आधिकारिक 6-दिवसीय (सोम–शनि) 0-Clash मास्टर समय-सारिणी (कक्षा 6A–8D, 25 शिक्षक, Prayer 10:30–11:00, Lunch 01:20–01:50, P7 दक्षता व सभी गतिविधि टैग) लोड हो जाएगी। आप बाद में किसी भी सेल को संपादित कर सकते हैं।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLoadSeedConfirmDialog = false
                        onLoadSvbpMasterSeed?.invoke { ok, msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                            if (ok) {
                                viewMode = "MASTER_GRID"
                                selectedTab = 0
                            }
                        }
                    }
                ) {
                    Text("हाँ, लोड करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLoadSeedConfirmDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }
}
