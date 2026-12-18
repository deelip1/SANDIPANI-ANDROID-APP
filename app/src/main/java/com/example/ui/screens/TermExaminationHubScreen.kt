package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.PrimaryScrollableTabRow
import com.example.data.model.AdmitCardEligibilityStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.CcleUmangSessionRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.MpbseSubjectCatalog
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.StudentCoScholasticRecord
import com.example.data.model.StudentExamAdmitCardRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TermExamSchedule
import com.example.ui.components.TermExamScheduleEditorDialog
import com.example.ui.screens.mpbse.AdmitCardQrScannerDialog
import com.example.ui.screens.mpbse.AdmitCardStudioPanel
import com.example.ui.screens.mpbse.CcleUmangActivitiesPanel
import com.example.ui.screens.mpbse.ExamTimetableGeneratorPanel
import com.example.ui.screens.mpbse.MpbseMarksheetStudioPanel
import com.example.ui.screens.mpbse.MpbseStreamsAndPolicyPanel
import com.example.ui.components.ZoomableContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.MpbseResultCalculationEngine
import com.example.util.TermExaminationEngine
import com.example.util.UnifiedTeacherRecord
import java.util.Locale

private data class MarkDraftRow(
    val marksText: String,
    val theoryText: String = "",
    val practicalText: String = "",
    val absent: Boolean = false,
    val remarks: String = ""
)

/**
 * Complete 5-Wing Term-Wise Examination Scheduler, MPBSE Class 9–12 Streams & Split Marks Entry,
 * CCLE / UMANG Co-Curricular Activities & Official MP Board A4 Portrait Marksheet Hub.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TermExaminationHubScreen(
    settings: SchoolSettings,
    students: List<Student>,
    teachers: List<UnifiedTeacherRecord>,
    schedules: List<TermExamSchedule>,
    marks: List<TermExamMarkRecord>,
    attendanceRecords: List<AttendanceRecord> = emptyList(),
    mpbsePolicy: MpbseExamPolicyConfig = MpbseExamPolicyConfig(),
    studentStreams: List<StudentStreamAssignment> = emptyList(),
    ccleUmangSessions: List<CcleUmangSessionRecord> = emptyList(),
    coScholasticRecords: List<StudentCoScholasticRecord> = emptyList(),
    admitCardPolicy: ExamAdmitCardPolicy = ExamAdmitCardPolicy(),
    admitCards: List<StudentExamAdmitCardRecord> = emptyList(),
    isStudentOrParentSelfView: Boolean = false,
    permissions: EffectivePermissions = EffectivePermissions.from(settings, true),
    canManageSchedules: Boolean,
    canEnterMarks: Boolean,
    actorName: String,
    isBusy: Boolean,
    statusMessage: String?,
    snackbarHostState: SnackbarHostState,
    onSaveSchedule: (TermExamSchedule, (Boolean, String) -> Unit) -> Unit,
    onSaveSchedulesBatch: (List<TermExamSchedule>, (Boolean, String) -> Unit) -> Unit = { list, cb ->
        list.forEach { sc -> onSaveSchedule(sc) { _, _ -> } }
        cb(true, "${list.size} समय-सारिणी सहेजी गईं।")
    },
    onDeleteSchedule: (TermExamSchedule) -> Unit,
    onSaveMarksBatch: (TermExamSchedule, List<TermExamMarkRecord>, (Boolean, String) -> Unit) -> Unit,
    onApproveClassMarks: (List<TermExamMarkRecord>) -> Unit = {},
    onSaveMpbsePolicy: (MpbseExamPolicyConfig) -> Unit = {},
    onSaveStudentStream: (StudentStreamAssignment) -> Unit = {},
    onBulkAssignStream: (List<Student>, MpbseStreamGroup, List<String>, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onSaveCcleUmangSession: (CcleUmangSessionRecord) -> Unit = {},
    onDeleteCcleUmangSession: (CcleUmangSessionRecord) -> Unit = {},
    onSaveCoScholastic: (StudentCoScholasticRecord) -> Unit = {},
    onSaveAdmitCardPolicy: (ExamAdmitCardPolicy) -> Unit = {},
    onSaveAdmitCardsBatch: (List<StudentExamAdmitCardRecord>, (Boolean, String) -> Unit) -> Unit = { _, cb -> cb(true, "") },
    onUpdateAdmitCardEligibility: (StudentExamAdmitCardRecord, AdmitCardEligibilityStatus, String) -> Unit = { _, _, _ -> },
    onExportCsv: (fileName: String, csvContent: String) -> Unit,
    onClearMessage: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    // 0=Scheduler, 1=Marks Entry, 2=Results & Grades, 3=9-12 Streams/Policy, 4=CCLE & UMANG, 5=MPBSE Marksheet, 6=Date Sheet Generator, 7=Admit Card Studio
    var activeTab by remember(isStudentOrParentSelfView) { mutableIntStateOf(if (isStudentOrParentSelfView) 7 else 0) }
    var selectedWing by remember { mutableStateOf(SchoolWing.MIDDLE) }
    var selectedTerm by remember { mutableStateOf(ExamTermType.QUARTERLY) }
    var selectedClassFilter by remember { mutableStateOf("ALL") }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<TermExamSchedule?>(null) }
    var selectedScheduleId by remember { mutableStateOf("") }
    var studentSearch by remember { mutableStateOf("") }
    var draftByStudentId by remember(selectedScheduleId) { mutableStateOf<Map<String, MarkDraftRow>>(emptyMap()) }
    var showFiltersOnMarks by remember { mutableStateOf(false) }
    var showEntryQrScanner by remember { mutableStateOf(false) }
    var localFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(localFeedback) {
        val msg = localFeedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            localFeedback = null
        }
    }

    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearMessage()
        }
    }

    // Pre-index sections per class ONCE in O(S)
    val sectionsByClass = remember(settings, students) {
        val byClass = mutableMapOf<String, MutableSet<String>>()
        for (st in students) {
            val c = st.className.trim()
            val s = st.section.trim().uppercase(Locale.ROOT)
            if (c.isNotBlank() && s.isNotBlank()) byClass.getOrPut(c) { linkedSetOf() }.add(s)
        }
        val fallback = settings.effectiveSections.ifEmpty { listOf("A", "B", "C", "D") }
        (SchoolWing.entries.flatMap { it.classes } + settings.customClasses + byClass.keys).distinct()
            .associateWith { cls ->
                val fromSettings = settings.classSectionsMap[cls].orEmpty().map { it.trim().uppercase(Locale.ROOT) }
                (fromSettings + byClass[cls].orEmpty()).filter { it.isNotBlank() }.distinct().sorted().ifEmpty { fallback }
            }
    }

    val filteredSchedules = remember(schedules, selectedWing, selectedTerm, selectedClassFilter) {
        schedules.filter { sc ->
            sc.wingEnum == selectedWing &&
                sc.termEnum == selectedTerm &&
                (selectedClassFilter == "ALL" || sc.className.equals(selectedClassFilter, ignoreCase = true))
        }
    }

    LaunchedEffect(filteredSchedules) {
        if (selectedScheduleId.isBlank() || filteredSchedules.none { it.id == selectedScheduleId }) {
            selectedScheduleId = filteredSchedules.firstOrNull()?.id.orEmpty()
        }
    }

    val activeSchedule = remember(schedules, selectedScheduleId, filteredSchedules) {
        schedules.firstOrNull { it.id == selectedScheduleId } ?: filteredSchedules.firstOrNull()
    }

    val marksForActiveSchedule = remember(marks, activeSchedule?.id) {
        val id = activeSchedule?.id ?: return@remember emptyList()
        marks.filter { it.scheduleId == id }
    }

    val studentsForActiveSchedule = remember(students, activeSchedule) {
        val sc = activeSchedule ?: return@remember emptyList()
        students.filter {
            it.className.trim().equals(sc.className.trim(), ignoreCase = true) &&
                it.section.trim().equals(sc.section.trim(), ignoreCase = true)
        }.sortedWith(compareBy({ it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }, { it.name.lowercase(Locale.ROOT) }))
    }

    // Hydrate local mark drafts whenever activeSchedule or Firestore marks change
    LaunchedEffect(activeSchedule?.id, marksForActiveSchedule) {
        val byStu = marksForActiveSchedule.associateBy { it.studentId }
        draftByStudentId = studentsForActiveSchedule.associate { st ->
            val m = byStu[st.id]
            st.id to MarkDraftRow(
                marksText = if (m == null || m.absent) "" else TermExaminationEngine.formatMarkNumber(m.obtainedMarks),
                theoryText = if (m == null || m.absent) "" else if (m.theoryMarks > 0.0 || m.practicalMaxMarks > 0.0) TermExaminationEngine.formatMarkNumber(m.theoryMarks) else TermExaminationEngine.formatMarkNumber(m.obtainedMarks),
                practicalText = if (m == null || m.absent) "" else if (m.practicalMarks > 0.0 || m.practicalMaxMarks > 0.0) TermExaminationEngine.formatMarkNumber(m.practicalMarks) else "",
                absent = m?.absent == true,
                remarks = m?.remarks.orEmpty()
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "टर्म-वार परीक्षा एवं अंक प्रणाली",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "सभी 5 विंग • ${selectedTerm.hindiLabel} • ऑटो MP बोर्ड ग्रेड",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("term_exam_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                },
                actions = {
                    if (!isStudentOrParentSelfView) {
                        IconButton(
                            onClick = { showEntryQrScanner = true },
                            modifier = Modifier.testTag("term_exam_qr_verify_btn")
                        ) {
                            Icon(
                                Icons.Default.QrCodeScanner,
                                contentDescription = "प्रवेश पत्र QR स्कैनर (Verify Admit Card)",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    if (activeTab == 1) {
                        TextButton(onClick = { showFiltersOnMarks = !showFiltersOnMarks }) {
                            Text(
                                text = if (showFiltersOnMarks) "फ़िल्टर छुपाएँ" else "विंग/टर्म बदलें",
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        floatingActionButton = {
            if (activeTab == 0 && canManageSchedules) {
                FloatingActionButton(
                    onClick = {
                        editingSchedule = null
                        showScheduleDialog = true
                    },
                    modifier = Modifier.testTag("term_exam_add_schedule_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "नई परीक्षा समय-सारिणी जोड़ें")
                }
            }
        }
    ) { innerPadding ->
        val isKeyboardOpen = WindowInsets.isImeVisible
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .testTag("term_examination_hub_screen")
        ) {
            if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            // Collapse Wing/Term strips during mobile Marks Entry and while keyboard is open
            if (!isStudentOrParentSelfView && (activeTab != 1 || showFiltersOnMarks) && !isKeyboardOpen) {
                PrimaryScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 8.dp) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("समय-सारिणी", maxLines = 1) },
                        icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_scheduler")
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = {
                            activeTab = 1
                            showFiltersOnMarks = false
                        },
                        text = { Text("अंक प्रविष्टि", maxLines = 1) },
                        icon = { Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_marks")
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        text = { Text("परिणाम व ग्रेड", maxLines = 1) },
                        icon = { Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_results")
                    )
                    Tab(
                        selected = activeTab == 3,
                        onClick = { activeTab = 3 },
                        text = { Text("संकाय 9–12", maxLines = 1) },
                        icon = { Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_mpbse_streams")
                    )
                    Tab(
                        selected = activeTab == 4,
                        onClick = { activeTab = 4 },
                        text = { Text("CCLE व उमंग", maxLines = 1) },
                        icon = { Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_ccle_umang")
                    )
                    Tab(
                        selected = activeTab == 5,
                        onClick = { activeTab = 5 },
                        text = { Text("MPBSE अंकसूची", maxLines = 1) },
                        icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_mpbse_marksheet")
                    )
                    Tab(
                        selected = activeTab == 6,
                        onClick = { activeTab = 6 },
                        text = { Text("डेटशीट जनरेटर", maxLines = 1) },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_timetable_generator")
                    )
                    Tab(
                        selected = activeTab == 7,
                        onClick = { activeTab = 7 },
                        text = { Text("प्रवेश पत्र", maxLines = 1) },
                        icon = { Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_admit_cards")
                    )
                }

                if (activeTab in 0..2) {
                    // 5-Wing Selector Strip
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(SchoolWing.entries) { wing ->
                            FilterChip(
                                selected = selectedWing == wing,
                                onClick = {
                                    selectedWing = wing
                                    selectedClassFilter = "ALL"
                                },
                                label = { Text(wing.hindiLabel, maxLines = 1) },
                                modifier = Modifier.testTag("term_wing_${wing.name.lowercase()}")
                            )
                        }
                    }

                    // Term Selector Strip
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(ExamTermType.entries) { term ->
                            FilterChip(
                                selected = selectedTerm == term,
                                onClick = { selectedTerm = term },
                                label = { Text(term.hindiLabel, maxLines = 1) },
                                modifier = Modifier.testTag("term_type_${term.name.lowercase()}")
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }

            when (activeTab) {
                0 -> {
                    // TAB 1: EXAM SCHEDULER FOR ALL 5 WINGS
                    ZoomableContainer(
                        testTagPrefix = "exam_scheduler_zoom",
                        pillBottomPadding = 76.dp,
                        modifier = Modifier.fillMaxSize()
                    ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "class_filter_row") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedClassFilter == "ALL",
                                        onClick = { selectedClassFilter = "ALL" },
                                        label = { Text("सभी कक्षाएँ (${selectedWing.classes.joinToString(",")})") }
                                    )
                                }
                                items(selectedWing.classes) { cls ->
                                    FilterChip(
                                        selected = selectedClassFilter == cls,
                                        onClick = { selectedClassFilter = cls },
                                        label = { Text("कक्षा $cls") }
                                    )
                                }
                            }
                        }

                        if (filteredSchedules.isEmpty()) {
                            item(key = "empty_schedules") {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "${selectedWing.hindiLabel} — ${selectedTerm.hindiLabel} की कोई समय-सारिणी नहीं है।",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (canManageSchedules) {
                                            Button(
                                                onClick = {
                                                    editingSchedule = null
                                                    showScheduleDialog = true
                                                }
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null)
                                                Spacer(Modifier.width(6.dp))
                                                Text("पहली परीक्षा जोड़ें")
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            items(filteredSchedules, key = { it.id }) { sc ->
                                val enteredForSc = remember(marks, sc.id) { marks.count { it.scheduleId == sc.id } }
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth().testTag("term_schedule_card_${sc.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${sc.classSectionLabel} • ${sc.subjectName}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = RoyalIndigo
                                                )
                                                Text(
                                                    text = "${sc.examDateIso} • ${sc.shiftEnum.hindiLabel} (${sc.startTime}–${sc.endTime})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = EmeraldPresentContainer
                                            ) {
                                                Text(
                                                    text = "पूर्णांक ${TermExaminationEngine.formatMarkNumber(sc.maxMarks)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = EmeraldPresent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = buildString {
                                                append("उत्तीर्णांक: ${TermExaminationEngine.formatMarkNumber(sc.passingMarks)}")
                                                if (sc.roomNo.isNotBlank()) append(" • कक्ष: ${sc.roomNo}")
                                                if (sc.invigilatorName.isNotBlank()) append(" • पर्यवेक्षक: ${sc.invigilatorName}")
                                                append(" • दर्ज अंक: $enteredForSc")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(
                                                onClick = {
                                                    selectedScheduleId = sc.id
                                                    activeTab = 1
                                                    showFiltersOnMarks = false
                                                },
                                                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                                            ) {
                                                Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("अंक दर्ज करें", fontWeight = FontWeight.Bold)
                                            }
                                            if (canManageSchedules) {
                                                IconButton(onClick = {
                                                    editingSchedule = sc
                                                    showScheduleDialog = true
                                                }) {
                                                    Icon(Icons.Default.Edit, contentDescription = "संपादित करें")
                                                }
                                                IconButton(onClick = { onDeleteSchedule(sc) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "हटाएँ", tint = CrimsonAbsent)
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

                1 -> {
                    // TAB 2: MOBILE-FRIENDLY MARKS ENTRY WITH LIVE AUTO-GRADE CALCULATION (1x IME via Scaffold)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 6.dp,
                            bottom = if (isKeyboardOpen) 12.dp else 72.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "marks_schedule_picker") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (filteredSchedules.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(filteredSchedules, key = { it.id }) { sc ->
                                            FilterChip(
                                                selected = activeSchedule?.id == sc.id,
                                                onClick = { selectedScheduleId = sc.id },
                                                label = { Text("${sc.className}-${sc.section} • ${sc.subjectName}") }
                                            )
                                        }
                                    }
                                }
                                if (activeSchedule != null) {
                                    val resolvedBlueprint = remember(activeSchedule.id, activeSchedule.subjectName, activeSchedule.className) {
                                        if (activeSchedule.isHighOrHigherSecondary) {
                                            MpbseSubjectCatalog.findBlueprint(
                                                activeSchedule.subjectCode.ifBlank { activeSchedule.subjectName },
                                                activeSchedule.className
                                            )
                                        } else null
                                    }
                                    val effectivePracticalMax = when {
                                        activeSchedule.effectivePracticalMax > 0.0 -> activeSchedule.effectivePracticalMax
                                        resolvedBlueprint != null && activeSchedule.maxMarks >= 99.0 -> resolvedBlueprint.practicalMax
                                        else -> 0.0
                                    }
                                    val effectiveTheoryMax = if (effectivePracticalMax > 0.0) {
                                        (activeSchedule.maxMarks - effectivePracticalMax).coerceAtLeast(0.0)
                                    } else activeSchedule.maxMarks
                                    val isSplitMode = effectivePracticalMax > 0.0
                                    val canEditActiveMarks = if (activeSchedule.isHighOrHigherSecondary) {
                                        canEnterMarks && (permissions.canEnterMarks9To12 || permissions.isSuperAdminOwner)
                                    } else canEnterMarks

                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = RoyalIndigoContainer.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "${activeSchedule.classSectionLabel} • ${activeSchedule.subjectName}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = RoyalIndigo
                                                )
                                                val splitSummary = if (isSplitMode) {
                                                    " • Theory ${TermExaminationEngine.formatMarkNumber(effectiveTheoryMax)} + Prac ${TermExaminationEngine.formatMarkNumber(effectivePracticalMax)}"
                                                } else ""
                                                Text(
                                                    "${activeSchedule.termEnum.hindiLabel} • पूर्णांक ${TermExaminationEngine.formatMarkNumber(activeSchedule.maxMarks)}$splitSummary • उत्तीर्णांक ${TermExaminationEngine.formatMarkNumber(activeSchedule.passingMarks)}",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                            if (canEditActiveMarks && studentsForActiveSchedule.isNotEmpty()) {
                                                Button(
                                                    onClick = {
                                                        val toSave = studentsForActiveSchedule.mapNotNull { st ->
                                                            val d = draftByStudentId[st.id] ?: return@mapNotNull null
                                                            if (isSplitMode) {
                                                                if (!d.absent && d.theoryText.isBlank() && d.practicalText.isBlank()) return@mapNotNull null
                                                                val tVal = d.theoryText.toDoubleOrNull() ?: 0.0
                                                                val pVal = d.practicalText.toDoubleOrNull() ?: 0.0
                                                                TermExamMarkRecord(
                                                                    studentId = st.id,
                                                                    studentName = st.name,
                                                                    rollNo = st.rollNo,
                                                                    subjectCode = activeSchedule.subjectCode.ifBlank { resolvedBlueprint?.subjectCode.orEmpty() },
                                                                    theoryMarks = if (d.absent) 0.0 else tVal.coerceIn(0.0, effectiveTheoryMax),
                                                                    practicalMarks = if (d.absent) 0.0 else pVal.coerceIn(0.0, effectivePracticalMax),
                                                                    theoryMaxMarks = effectiveTheoryMax,
                                                                    practicalMaxMarks = effectivePracticalMax,
                                                                    obtainedMarks = if (d.absent) 0.0 else (tVal + pVal).coerceIn(0.0, activeSchedule.maxMarks),
                                                                    absent = d.absent,
                                                                    remarks = d.remarks
                                                                )
                                                            } else {
                                                                if (!d.absent && d.marksText.isBlank()) return@mapNotNull null
                                                                val obt = d.marksText.toDoubleOrNull() ?: 0.0
                                                                TermExamMarkRecord(
                                                                    studentId = st.id,
                                                                    studentName = st.name,
                                                                    rollNo = st.rollNo,
                                                                    subjectCode = activeSchedule.subjectCode,
                                                                    theoryMarks = if (d.absent) 0.0 else obt,
                                                                    practicalMarks = 0.0,
                                                                    theoryMaxMarks = activeSchedule.maxMarks,
                                                                    practicalMaxMarks = 0.0,
                                                                    obtainedMarks = obt,
                                                                    absent = d.absent,
                                                                    remarks = d.remarks
                                                                )
                                                            }
                                                        }
                                                        if (toSave.isNotEmpty()) {
                                                            val normalizedSchedule = activeSchedule.copy(
                                                                theoryMaxMarks = effectiveTheoryMax,
                                                                practicalMaxMarks = effectivePracticalMax,
                                                                hasPractical = isSplitMode
                                                            )
                                                            onSaveMarksBatch(normalizedSchedule, toSave) { _, _ -> }
                                                        }
                                                    },
                                                    enabled = !isBusy,
                                                    modifier = Modifier.heightIn(min = 44.dp).testTag("term_exam_save_marks_btn")
                                                ) {
                                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("सेव", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = studentSearch,
                                        onValueChange = { studentSearch = it },
                                        placeholder = { Text("विद्यार्थी का नाम या रोल नं. खोजें...") },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        if (activeSchedule == null) {
                            item(key = "no_schedule_for_marks") {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "कृपया पहले 'समय-सारिणी' या 'संकाय 9–12' टैब में ${selectedWing.hindiLabel} (${selectedTerm.hindiLabel}) के लिए परीक्षा जोड़ें।",
                                        modifier = Modifier.padding(20.dp),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        } else {
                            val bp = if (activeSchedule.isHighOrHigherSecondary) {
                                MpbseSubjectCatalog.findBlueprint(
                                    activeSchedule.subjectCode.ifBlank { activeSchedule.subjectName },
                                    activeSchedule.className
                                )
                            } else null
                            val pracMax = when {
                                activeSchedule.effectivePracticalMax > 0.0 -> activeSchedule.effectivePracticalMax
                                bp != null && activeSchedule.maxMarks >= 99.0 -> bp.practicalMax
                                else -> 0.0
                            }
                            val theoMax = if (pracMax > 0.0) (activeSchedule.maxMarks - pracMax).coerceAtLeast(0.0) else activeSchedule.maxMarks
                            val isSplit = pracMax > 0.0
                            val canEditThisClass = if (activeSchedule.isHighOrHigherSecondary) {
                                canEnterMarks && (permissions.canEnterMarks9To12 || permissions.isSuperAdminOwner)
                            } else canEnterMarks

                            val visibleStudents = studentsForActiveSchedule.filter { st ->
                                val q = studentSearch.trim().lowercase(Locale.ROOT)
                                q.isBlank() || st.name.lowercase(Locale.ROOT).contains(q) || st.rollNo.lowercase(Locale.ROOT).contains(q)
                            }
                            items(visibleStudents, key = { it.id }) { st ->
                                val draft = draftByStudentId[st.id] ?: MarkDraftRow("")
                                val tVal = draft.theoryText.toDoubleOrNull()
                                val pVal = draft.practicalText.toDoubleOrNull()
                                val numericVal = if (isSplit) {
                                    if (tVal != null || pVal != null) ((tVal ?: 0.0) + (pVal ?: 0.0)) else null
                                } else {
                                    draft.marksText.toDoubleOrNull()
                                }
                                val hasScore = draft.absent || numericVal != null
                                val outcome = if (hasScore) {
                                    TermExaminationEngine.calculateGradeAndStatus(
                                        obtainedMarks = numericVal ?: 0.0,
                                        maxMarks = activeSchedule.maxMarks,
                                        passingMarks = activeSchedule.passingMarks,
                                        absent = draft.absent
                                    )
                                } else null
                                val isDist = !draft.absent && outcome != null && outcome.percentage >= 75.0

                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            outcome == null -> MaterialTheme.colorScheme.outlineVariant
                                            draft.absent -> CrimsonAbsent.copy(alpha = 0.5f)
                                            outcome.passed -> EmeraldPresent.copy(alpha = 0.55f)
                                            else -> SaffronGold.copy(alpha = 0.65f)
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("term_mark_student_${st.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(st.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "रोल नं.: ${st.rollNo.ifBlank { "-" }} • कक्षा ${st.className}-${st.section}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (outcome != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = when {
                                                        draft.absent -> CrimsonAbsent.copy(alpha = 0.14f)
                                                        outcome.passed -> EmeraldPresentContainer
                                                        else -> SaffronContainer
                                                    }
                                                ) {
                                                    val tagStr = when {
                                                        draft.absent -> "AB"
                                                        isDist -> "${outcome.grade} • DIST (${outcome.percentage}%)"
                                                        outcome.passed -> "${outcome.grade} (${outcome.percentage}%)"
                                                        else -> "${outcome.grade} • SUPP (${outcome.percentage}%)"
                                                    }
                                                    Text(
                                                        text = tagStr,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = when {
                                                            draft.absent -> CrimsonAbsent
                                                            outcome.passed -> EmeraldPresent
                                                            else -> Color(0xFF92400E)
                                                        },
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (isSplit) {
                                                OutlinedTextField(
                                                    value = if (draft.absent) "AB" else draft.theoryText,
                                                    onValueChange = { raw ->
                                                        if (!draft.absent && canEditThisClass) {
                                                            val clean = raw.trim()
                                                            val parsed = clean.toDoubleOrNull()
                                                            if (clean.isEmpty() || (parsed != null && parsed >= 0.0 && parsed <= theoMax)) {
                                                                val sumStr = if (clean.isEmpty() && draft.practicalText.isEmpty()) "" else TermExaminationEngine.formatMarkNumber((parsed ?: 0.0) + (draft.practicalText.toDoubleOrNull() ?: 0.0))
                                                                draftByStudentId = draftByStudentId + (st.id to draft.copy(theoryText = clean, marksText = sumStr))
                                                            }
                                                        }
                                                    },
                                                    enabled = canEditThisClass && !draft.absent,
                                                    label = { Text("Theory /${theoMax.toInt()}") },
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f).testTag("split_theory_${st.id}")
                                                )
                                                OutlinedTextField(
                                                    value = if (draft.absent) "AB" else draft.practicalText,
                                                    onValueChange = { raw ->
                                                        if (!draft.absent && canEditThisClass) {
                                                            val clean = raw.trim()
                                                            val parsed = clean.toDoubleOrNull()
                                                            if (clean.isEmpty() || (parsed != null && parsed >= 0.0 && parsed <= pracMax)) {
                                                                val sumStr = if (clean.isEmpty() && draft.theoryText.isEmpty()) "" else TermExaminationEngine.formatMarkNumber((draft.theoryText.toDoubleOrNull() ?: 0.0) + (parsed ?: 0.0))
                                                                draftByStudentId = draftByStudentId + (st.id to draft.copy(practicalText = clean, marksText = sumStr))
                                                            }
                                                        }
                                                    },
                                                    enabled = canEditThisClass && !draft.absent,
                                                    label = { Text("Prac /${pracMax.toInt()}") },
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f).testTag("split_practical_${st.id}")
                                                )
                                            } else {
                                                OutlinedTextField(
                                                    value = if (draft.absent) "AB" else draft.marksText,
                                                    onValueChange = { raw ->
                                                        if (!draft.absent && canEditThisClass) {
                                                            val clean = raw.trim()
                                                            val parsed = clean.toDoubleOrNull()
                                                            if (clean.isEmpty() || (parsed != null && parsed >= 0.0 && parsed <= activeSchedule.maxMarks)) {
                                                                draftByStudentId = draftByStudentId + (st.id to draft.copy(marksText = clean))
                                                            }
                                                        }
                                                    },
                                                    enabled = canEditThisClass && !draft.absent,
                                                    label = { Text("अंक / ${TermExaminationEngine.formatMarkNumber(activeSchedule.maxMarks)}") },
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("AB", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CrimsonAbsent)
                                                Switch(
                                                    checked = draft.absent,
                                                    onCheckedChange = { ab ->
                                                        if (canEditThisClass) {
                                                            draftByStudentId = draftByStudentId + (
                                                                st.id to draft.copy(
                                                                    absent = ab,
                                                                    marksText = if (ab) "" else draft.marksText,
                                                                    theoryText = if (ab) "" else draft.theoryText,
                                                                    practicalText = if (ab) "" else draft.practicalText
                                                                )
                                                                )
                                                        }
                                                    },
                                                    enabled = canEditThisClass
                                                )
                                            }
                                        }

                                        if (canEditThisClass && !draft.absent && !isSplit) {
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                val maxStr = TermExaminationEngine.formatMarkNumber(activeSchedule.maxMarks)
                                                val passStr = TermExaminationEngine.formatMarkNumber(activeSchedule.passingMarks)
                                                FilterChip(
                                                    selected = draft.marksText == maxStr,
                                                    onClick = { draftByStudentId = draftByStudentId + (st.id to draft.copy(marksText = maxStr)) },
                                                    label = { Text("पूर्ण ($maxStr)", style = MaterialTheme.typography.labelSmall) }
                                                )
                                                FilterChip(
                                                    selected = draft.marksText == passStr,
                                                    onClick = { draftByStudentId = draftByStudentId + (st.id to draft.copy(marksText = passStr)) },
                                                    label = { Text("उत्तीर्ण ($passStr)", style = MaterialTheme.typography.labelSmall) }
                                                )
                                                FilterChip(
                                                    selected = draft.marksText == "0",
                                                    onClick = { draftByStudentId = draftByStudentId + (st.id to draft.copy(marksText = "0")) },
                                                    label = { Text("0", style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // TAB 3: RESULTS, AUTO GRADE ANALYTICS & CSV EXPORT
                    val summary = activeSchedule?.let {
                        TermExaminationEngine.computeScheduleSummary(it, marksForActiveSchedule, studentsForActiveSchedule)
                    }
                    val reportRows = activeSchedule?.let { sc ->
                        TermExaminationEngine.buildStudentTermReportCards(
                            termType = selectedTerm,
                            wing = selectedWing,
                            className = sc.className,
                            section = sc.section,
                            schedules = schedules,
                            marks = marks,
                            students = students
                        )
                    }.orEmpty()

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (activeSchedule == null || summary == null) {
                            item {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "परिणाम देखने के लिए पहले कोई परीक्षा समय-सारिणी चुनें व अंक दर्ज करें।",
                                        modifier = Modifier.padding(20.dp)
                                    )
                                }
                            }
                        } else {
                            item {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "${activeSchedule.classSectionLabel} • ${activeSchedule.subjectName} (${selectedTerm.hindiLabel})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = RoyalIndigo
                                        )
                                        Text(
                                            text = "दर्ज: ${summary.enteredCount}/${summary.totalStudents} • उत्तीर्ण: ${summary.passedCount} (${summary.passPercent}%) • औसत: ${summary.averagePercent}% • उच्चतम: ${TermExaminationEngine.formatMarkNumber(summary.highestMarks)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            TermExaminationEngine.GRADE_ORDER.forEach { g ->
                                                val c = summary.gradeDistribution[g] ?: 0
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (c > 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                                ) {
                                                    Text(
                                                        text = "$g: $c",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val csv = TermExaminationEngine.buildScheduleMarksCsv(
                                                    schedule = activeSchedule,
                                                    marks = marksForActiveSchedule,
                                                    students = studentsForActiveSchedule
                                                )
                                                val safeName = "TermExam_${selectedTerm.name}_${activeSchedule.className}_${activeSchedule.section}_${activeSchedule.subjectName}.csv"
                                                    .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                                onExportCsv(safeName, csv)
                                            },
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("CSV परिणाम डाउनलोड करें", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            item {
                                Text(
                                    text = "समग्र टर्म परिणाम एवं रैंक (${activeSchedule.classSectionLabel})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            items(reportRows, key = { it.studentId }) { r ->
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = (if (r.rank > 0) "#${r.rank} " else "") + r.studentName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "रोल: ${r.rollNo.ifBlank { "-" }} • ${r.subjectsAppeared} विषय • ${TermExaminationEngine.formatMarkNumber(r.totalObtained)} / ${TermExaminationEngine.formatMarkNumber(r.totalMax)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (r.overallPassed) EmeraldPresentContainer else SaffronContainer
                                        ) {
                                            Text(
                                                text = "${r.overallGrade} • ${r.overallPercent}%",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (r.overallPassed) EmeraldPresent else CrimsonAbsent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // TAB 4: MPBSE CLASS 9-12 STREAMS, SUBJECT BLUEPRINTS & POLICY
                    MpbseStreamsAndPolicyPanel(
                        students = students,
                        policy = mpbsePolicy,
                        streamAssignments = studentStreams,
                        permissions = permissions,
                        isBusy = isBusy,
                        onSavePolicy = onSaveMpbsePolicy,
                        onSaveStudentStream = onSaveStudentStream,
                        onBulkAssignStream = onBulkAssignStream,
                        onQuickGenerateSchedules = { schedulesList ->
                            schedulesList.forEach { sc ->
                                onSaveSchedule(sc) { _, _ -> }
                            }
                            localFeedback = "${schedulesList.size} MPBSE विषय शेड्यूल तैयार किए गए।"
                        }
                    )
                }

                4 -> {
                    // TAB 5: CCLE, UMANG & MP GOVT SCHOOL CO-CURRICULAR ACTIVITIES
                    CcleUmangActivitiesPanel(
                        students = students,
                        policy = mpbsePolicy,
                        sessions = ccleUmangSessions,
                        coScholasticRecords = coScholasticRecords,
                        permissions = permissions,
                        currentActorName = actorName,
                        onSaveSession = onSaveCcleUmangSession,
                        onDeleteSession = onDeleteCcleUmangSession,
                        onSaveCoScholastic = onSaveCoScholastic,
                        onFeedback = { localFeedback = it }
                    )
                }

                5 -> {
                    // TAB 6: OFFICIAL MP BOARD PATTERN A4 MARKSHEET & RESULT APPROVAL
                    MpbseMarksheetStudioPanel(
                        students = students,
                        allMarks = marks,
                        attendanceRecords = attendanceRecords,
                        policy = mpbsePolicy,
                        streamAssignments = studentStreams,
                        coScholasticRecords = coScholasticRecords,
                        permissions = permissions,
                        isBusy = isBusy,
                        onApproveClassMarks = onApproveClassMarks,
                        onFeedback = { localFeedback = it }
                    )
                }

                6 -> {
                    // TAB 7: LOCAL & ANNUAL EXAMINATION TIME TABLE GENERATOR (NOTICE-BOARD & CLASH CHECK)
                    ExamTimetableGeneratorPanel(
                        settings = settings,
                        mpbsePolicy = mpbsePolicy,
                        students = students,
                        schedules = schedules,
                        studentStreams = studentStreams,
                        permissions = permissions,
                        actorName = actorName,
                        isBusy = isBusy,
                        onSaveSchedulesBatch = onSaveSchedulesBatch,
                        onAddManualSchedule = {
                            editingSchedule = null
                            showScheduleDialog = true
                        },
                        onOpenPreBoardMarksEntry = {
                            selectedTerm = ExamTermType.PRE_BOARD
                            selectedWing = SchoolWing.HIGH_SCHOOL
                            selectedClassFilter = "10"
                            activeTab = 1
                            showFiltersOnMarks = false
                        },
                        onFeedback = { localFeedback = it }
                    )
                }

                7 -> {
                    // TAB 8: STUDENT ADMIT CARD (प्रवेश पत्र), ROLL NO., ROOM SEATING & 75% ATTENDANCE STUDIO
                    AdmitCardStudioPanel(
                        settings = settings,
                        mpbsePolicy = mpbsePolicy,
                        admitPolicy = admitCardPolicy,
                        students = students,
                        schedules = schedules,
                        attendanceRecords = attendanceRecords,
                        studentStreams = studentStreams,
                        admitCards = admitCards,
                        permissions = permissions,
                        isStudentOrParentSelfView = isStudentOrParentSelfView,
                        actorName = actorName,
                        isBusy = isBusy,
                        onSaveAdmitCardPolicy = onSaveAdmitCardPolicy,
                        onSaveAdmitCardsBatch = onSaveAdmitCardsBatch,
                        onUpdateEligibility = onUpdateAdmitCardEligibility,
                        onFeedback = { localFeedback = it }
                    )
                }
            }
        }
    }

    if (showScheduleDialog) {
        TermExamScheduleEditorDialog(
            initialSchedule = editingSchedule,
            defaultWing = selectedWing,
            defaultTerm = selectedTerm,
            academicSession = settings.academicSession.ifBlank { "2026-27" },
            sectionsByClass = sectionsByClass,
            teachers = teachers,
            holidayDatesIso = settings.holidayDatesIso.map { it.trim() }.filter { it.isNotBlank() }.toSet(),
            isBusy = isBusy,
            onSave = { updated ->
                onSaveSchedule(updated) { ok, _ ->
                    if (ok) {
                        showScheduleDialog = false
                        editingSchedule = null
                    }
                }
            },
            onDismiss = {
                showScheduleDialog = false
                editingSchedule = null
            }
        )
    }

    if (showEntryQrScanner && !isStudentOrParentSelfView) {
        AdmitCardQrScannerDialog(
            initialTerm = selectedTerm,
            academicSession = mpbsePolicy.academicSession.ifBlank { settings.academicSession.ifBlank { "2026-27" } },
            students = students,
            admitCards = admitCards,
            studentStreams = studentStreams,
            schedules = schedules,
            attendanceRecords = attendanceRecords,
            admitPolicy = admitCardPolicy,
            onDismiss = { showEntryQrScanner = false }
        )
    }
}
