package com.example.ui.screens.counseling

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.components.ZoomableContainer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.CounselingCaseNote
import com.example.data.model.CounselingLanguageMode
import com.example.data.model.EffectivePermissions
import com.example.data.model.PsychometricTestTemplate
import com.example.data.model.PtmAttendanceType
import com.example.data.model.PtmCounselingRecord
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentPsychometricResult
import com.example.data.model.TermExamMarkRecord
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.util.DynamicRbacEngine
import com.example.util.ExportManager
import com.example.util.ExportedArtifact
import com.example.util.PsychometricAssessmentEngine
import com.example.util.PsychometricPdfAndShareHelper
import com.example.util.WhatsAppShareOutcome
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CounselingHubTab(val titleHi: String, val titleEn: String) {
    ANALYTICS("डैशबोर्ड व अलर्ट", "Analytics"),
    TESTS("मनोवैज्ञानिक परीक्षण", "Tests"),
    REPORTS("रिपोर्ट व PDF", "Reports"),
    PRIVATE_CASES("गोपनीय केस", "Private Cases"),
    PTM_TRACKER("PTM ट्रैकर", "PTM Tracker")
}

private val WhatsAppGreen = Color(0xFF16A34A)

/**
 * Complete bilingual Student Psychological Assessment, Career Counseling, Confidential Case Log
 * & PTM Counseling Tracker Hub for SVBP Sandipani HSS Shajapur.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PsychometricCounselingHubScreen(
    ownerId: String,
    schoolNameHi: String,
    effectiveRole: StaffRole,
    actorUid: String,
    actorName: String,
    permissions: EffectivePermissions,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    termExamMarks: List<TermExamMarkRecord>,
    testTemplates: List<PsychometricTestTemplate>,
    results: List<StudentPsychometricResult>,
    privateCaseNotes: List<CounselingCaseNote>,
    ptmRecords: List<PtmCounselingRecord>,
    isBusy: Boolean,
    statusMessage: String?,
    onClearStatusMessage: () -> Unit,
    onSaveCustomTest: (PsychometricTestTemplate, (Boolean) -> Unit) -> Unit,
    onDeleteCustomTest: (String) -> Unit,
    onSaveOrSubmitAssessment: (
        student: Student,
        template: PsychometricTestTemplate,
        rawAnswers: Map<String, Int>,
        attemptMode: String,
        languageMode: CounselingLanguageMode,
        isFinalSubmit: Boolean,
        existingResultId: String,
        onSaved: (StudentPsychometricResult?) -> Unit
    ) -> Unit,
    onSavePrivateCaseNote: (CounselingCaseNote, (Boolean) -> Unit) -> Unit,
    onDeletePrivateCaseNote: (String) -> Unit,
    onSavePtmRecord: (PtmCounselingRecord, (Boolean) -> Unit) -> Unit,
    onSavePdfArtifact: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    initialTab: Int = 0,
    preselectedStudentId: String? = null,
    teacherAccessScope: com.example.util.TeacherClassAccessScope = com.example.util.TeacherClassAccessScope.UNRESTRICTED,
    resolvedAcademicDataScope: com.example.data.model.AcademicDataScopeOverride? = null
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var languageMode by remember { mutableStateOf(CounselingLanguageMode.BILINGUAL) }

    val isSuperAdminAccess = com.example.util.DynamicRbacEngine.isSuperAdminOrOwner(
        role = effectiveRole,
        isSuperAdminOwnerFlag = permissions.isSuperAdminOwner
    )
    val isFamilyUser = !isSuperAdminAccess && effectiveRole.isStudentOrParent
    val canConductTest = isSuperAdminAccess || permissions.canConductPsychometricTest ||
        (isFamilyUser && permissions.canStudentTakePsychometricTest)
    val canManagePrivateNotes = isSuperAdminAccess || (!isFamilyUser && permissions.canManagePrivateCounselingNotes)
    val canManagePtm = isSuperAdminAccess || (!isFamilyUser && permissions.canManagePtmTracker)
    val canPrintSharePdf = isSuperAdminAccess || permissions.canPrintShareCounselingPdf
    val canWhatsAppStudent: (Student) -> Boolean = remember(
        permissions,
        teacherAccessScope,
        resolvedAcademicDataScope
    ) {
        { stu ->
            com.example.util.StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                student = stu,
                permissions = permissions,
                teacherClassAccessScope = teacherAccessScope,
                resolvedAcademicDataScope = resolvedAcademicDataScope
            )
        }
    }

    val availableTabs = remember(isFamilyUser, canManagePrivateNotes, canManagePtm) {
        buildList {
            if (!isFamilyUser) add(CounselingHubTab.ANALYTICS)
            add(CounselingHubTab.TESTS)
            add(CounselingHubTab.REPORTS)
            if (canManagePrivateNotes) add(CounselingHubTab.PRIVATE_CASES)
            if (canManagePtm) add(CounselingHubTab.PTM_TRACKER)
        }
    }

    var selectedTabIndex by rememberSaveable {
        mutableIntStateOf(initialTab.coerceIn(0, (availableTabs.size - 1).coerceAtLeast(0)))
    }
    val activeTab = availableTabs.getOrElse(selectedTabIndex) { availableTabs.first() }

    // Shared dialog / active session states
    var runningTemplate by remember { mutableStateOf<PsychometricTestTemplate?>(null) }
    var activeStudentForTest by remember(students, preselectedStudentId) {
        mutableStateOf(
            students.firstOrNull { it.id == preselectedStudentId }
                ?: students.firstOrNull { (it.className.filter { c -> c.isDigit() }.toIntOrNull() ?: 0) >= 6 }
                ?: students.firstOrNull()
        )
    }
    var activeDraftResultId by remember { mutableStateOf("") }
    var selectedAttemptMode by remember {
        mutableStateOf(if (isFamilyUser) "STUDENT_SELF" else "COUNSELOR_ASSISTED")
    }
    var selectedWingFilter by remember { mutableStateOf("ALL") } // ALL, MIDDLE_6_8, SECONDARY_9_12

    var showCustomTestDialog by remember { mutableStateOf(false) }
    var viewingReport by remember { mutableStateOf<StudentPsychometricResult?>(null) }
    var editingCaseNote by remember { mutableStateOf<Pair<CounselingCaseNote?, Student?>?>(null) }
    var ptmDialogStudent by remember { mutableStateOf<Student?>(null) }
    var ptmDateIso by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
    var classFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearStatusMessage()
        }
    }

    val studentsById = remember(students) { students.associateBy { it.id } }
    val latestResultByStudentId = remember(results) {
        results.filter { it.attemptStatus == "COMPLETED" }
            .groupBy { it.studentId }
            .mapValues { (_, list) -> list.maxByOrNull { it.attemptDateIso } }
    }

    // Real Attendance % & Academic Marks % calculators for Side-by-Side PTM View
    fun computeAttendancePercent(studentId: String): Double {
        var present = 0
        var total = 0
        attendanceRecords.forEach { rec ->
            val st = rec.entries[studentId]
            if (st != null) {
                total++
                if (st.equals(AttendanceStatus.PRESENT.name, ignoreCase = true)) {
                    present++
                }
            }
        }
        return if (total == 0) 0.0 else (present * 100.0 / total)
    }

    fun computeAcademicPercent(studentId: String): Double {
        val marks = termExamMarks.filter { it.studentId == studentId && !it.absent && it.maxMarks > 0.0 }
        if (marks.isEmpty()) return 0.0
        val obtained = marks.sumOf { it.obtainedMarks }
        val maxTotal = marks.sumOf { it.maxMarks }
        return if (maxTotal <= 0.0) 0.0 else (obtained * 100.0 / maxTotal)
    }

    val cycleLanguage: () -> Unit = {
        languageMode = when (languageMode) {
            CounselingLanguageMode.BILINGUAL -> CounselingLanguageMode.HINDI
            CounselingLanguageMode.HINDI -> CounselingLanguageMode.ENGLISH
            CounselingLanguageMode.ENGLISH -> CounselingLanguageMode.BILINGUAL
        }
    }

    val distinctClasses = remember(students) {
        listOf("ALL") + students.map { it.className.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedBy { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 99 }
    }

    val analytics = remember(results, ptmRecords, classFilter) {
        PsychometricAssessmentEngine.computeAnalyticsSummary(
            results = results,
            ptmRecords = ptmRecords,
            classFilter = classFilter
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = languageMode.pickInline(
                                "मनोवैज्ञानिक परीक्षण एवं काउंसलिंग",
                                "Psychometric & Counseling Hub"
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${effectiveRole.hindiLabel} • ${schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (runningTemplate != null) {
                            runningTemplate = null
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    FilterChip(
                        selected = true,
                        onClick = cycleLanguage,
                        leadingIcon = { Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(languageMode.chipLabel) },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("counseling_lang_toggle_btn")
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            if (runningTemplate == null) {
                when (activeTab) {
                    CounselingHubTab.PRIVATE_CASES -> if (canManagePrivateNotes) {
                        FloatingActionButton(
                            onClick = { editingCaseNote = null to null },
                            modifier = Modifier.testTag("fab_new_private_case")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add Private Counseling Case")
                        }
                    }
                    CounselingHubTab.TESTS -> if (!isFamilyUser && canConductTest) {
                        FloatingActionButton(
                            onClick = { showCustomTestDialog = true },
                            modifier = Modifier.testTag("fab_new_custom_test")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Create Custom Questionnaire")
                        }
                    }
                    else -> Unit
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (runningTemplate != null && activeStudentForTest != null) {
                val activeStudent = activeStudentForTest!!
                val activeTemplate = runningTemplate!!
                val existingDraft = results.firstOrNull {
                    it.studentId == activeStudent.id &&
                        it.testId == activeTemplate.id &&
                        it.attemptStatus == "IN_PROGRESS"
                }
                PsychometricTestRunnerSection(
                    student = activeStudent,
                    template = activeTemplate,
                    attemptMode = selectedAttemptMode,
                    languageMode = languageMode,
                    initialAnswers = existingDraft?.answersMap.orEmpty(),
                    isBusy = isBusy,
                    onAutoSaveDraft = { map ->
                        onSaveOrSubmitAssessment(
                            activeStudent,
                            activeTemplate,
                            map,
                            selectedAttemptMode,
                            languageMode,
                            false,
                            activeDraftResultId.ifBlank { existingDraft?.id.orEmpty() }
                        ) { saved ->
                            if (saved != null) activeDraftResultId = saved.id
                        }
                    },
                    onSubmitFinal = { map ->
                        onSaveOrSubmitAssessment(
                            activeStudent,
                            activeTemplate,
                            map,
                            selectedAttemptMode,
                            languageMode,
                            true,
                            activeDraftResultId.ifBlank { existingDraft?.id.orEmpty() }
                        ) { saved ->
                            runningTemplate = null
                            activeDraftResultId = ""
                            if (saved != null) {
                                viewingReport = saved
                            }
                        }
                    },
                    onCancel = {
                        runningTemplate = null
                        activeDraftResultId = ""
                    }
                )
            } else {
                // Scrollable Role-Aware Tab Row
                ScrollableTabRow(
                    selectedTabIndex = selectedTabIndex.coerceIn(0, (availableTabs.size - 1).coerceAtLeast(0)),
                    edgePadding = 12.dp
                ) {
                    availableTabs.forEachIndexed { idx, tab ->
                        Tab(
                            selected = idx == selectedTabIndex,
                            onClick = { selectedTabIndex = idx },
                            text = {
                                Text(
                                    text = languageMode.pickInline(tab.titleHi, tab.titleEn),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("counseling_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                // Class Filter Strip (for staff views)
                if (!isFamilyUser && activeTab != CounselingHubTab.TESTS) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(distinctClasses) { cls ->
                            FilterChip(
                                selected = classFilter == cls,
                                onClick = { classFilter = cls },
                                label = { Text(if (cls == "ALL") "सभी कक्षाएँ / All" else "Class $cls") }
                            )
                        }
                    }
                }

                when (activeTab) {
                    CounselingHubTab.ANALYTICS -> ZoomableContainer(
                        testTagPrefix = "psychometric_analytics_zoom",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        AnalyticsAndEarlyWarningTab(
                            analytics = analytics,
                            languageMode = languageMode,
                            canManagePrivateNotes = canManagePrivateNotes,
                            canManagePtm = canManagePtm,
                            onOpenReport = { viewingReport = it },
                            onLogPrivateCase = { res ->
                                editingCaseNote = null to studentsById[res.studentId]
                            },
                            onOpenPtm = { res ->
                                studentsById[res.studentId]?.let { ptmDialogStudent = it }
                            }
                        )
                    }

                    CounselingHubTab.TESTS -> PsychometricTestsSelectionTab(
                        students = students,
                        selectedStudent = activeStudentForTest,
                        isFamilyUser = isFamilyUser,
                        canConductTest = canConductTest,
                        attemptMode = selectedAttemptMode,
                        wingFilter = selectedWingFilter,
                        templates = testTemplates,
                        languageMode = languageMode,
                        onSelectStudent = { activeStudentForTest = it },
                        onSelectAttemptMode = { selectedAttemptMode = it },
                        onSelectWingFilter = { selectedWingFilter = it },
                        onStartTest = { tmpl ->
                            if (activeStudentForTest == null) {
                                onShowMessage("कृपया पहले विद्यार्थी चुनें। (Please select a student first.)")
                            } else {
                                activeDraftResultId = ""
                                runningTemplate = tmpl
                            }
                        },
                        onDeleteCustomTest = onDeleteCustomTest,
                        onOpenBuilder = { showCustomTestDialog = true }
                    )

                    CounselingHubTab.REPORTS -> ZoomableContainer(
                        testTagPrefix = "psychometric_reports_zoom",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        ReportsAndSharingTab(
                            results = results.filter {
                                it.attemptStatus == "COMPLETED" &&
                                    (classFilter == "ALL" || it.className.equals(classFilter, ignoreCase = true)) &&
                                    (searchQuery.isBlank() ||
                                        it.studentName.contains(searchQuery, ignoreCase = true) ||
                                        it.top3RiasecCode.contains(searchQuery, ignoreCase = true) ||
                                        it.recommendedStreams.any { s -> s.contains(searchQuery, ignoreCase = true) })
                            },
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            languageMode = languageMode,
                            canPrintSharePdf = canPrintSharePdf,
                            onOpenReport = { viewingReport = it },
                            onQuickWhatsApp = { res ->
                                val st = studentsById[res.studentId]
                                val phone = st?.let { com.example.util.StudentWhatsAppHelper.resolveNormalizedStudentWhatsAppPhone(it) }
                                    ?: st?.mobileNumber?.ifBlank { st.alternateMobile }
                                val outcome = PsychometricPdfAndShareHelper.shareFormattedSummaryToParentWhatsApp(
                                    context = context,
                                    parentPhone = phone,
                                    result = res,
                                    languageMode = languageMode
                                )
                                handleWhatsAppOutcome(outcome, onShowMessage)
                            }
                        )
                    }

                    CounselingHubTab.PRIVATE_CASES -> PrivateCaseNotesTab(
                        notes = privateCaseNotes.filter {
                            (classFilter == "ALL" || it.className.equals(classFilter, ignoreCase = true)) &&
                                (searchQuery.isBlank() ||
                                    it.studentName.contains(searchQuery, ignoreCase = true) ||
                                    it.summaryNotes.contains(searchQuery, ignoreCase = true))
                        },
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it },
                        languageMode = languageMode,
                        onEditNote = { note ->
                            editingCaseNote = note to studentsById[note.studentId]
                        },
                        onDeleteNote = onDeletePrivateCaseNote
                    )

                    CounselingHubTab.PTM_TRACKER -> PtmCounselingTrackerTab(
                        ptmDateIso = ptmDateIso,
                        onPtmDateChange = { ptmDateIso = it },
                        students = students.filter {
                            (classFilter == "ALL" || it.className.equals(classFilter, ignoreCase = true)) &&
                                (searchQuery.isBlank() ||
                                    it.name.contains(searchQuery, ignoreCase = true) ||
                                    it.scholarNo.contains(searchQuery, ignoreCase = true))
                        },
                        ptmRecords = ptmRecords,
                        latestResultByStudentId = latestResultByStudentId,
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it },
                        languageMode = languageMode,
                        onOpenPtmForStudent = { ptmDialogStudent = it },
                        canWhatsAppStudent = canWhatsAppStudent,
                        schoolNameHi = schoolNameHi,
                        onShowMessage = onShowMessage
                    )
                }
            }
        }
    }

    // --- DIALOGS ---
    if (showCustomTestDialog) {
        CustomQuestionnaireBuilderDialog(
            ownerId = ownerId,
            actorName = actorName,
            languageMode = languageMode,
            onSave = { tmpl ->
                onSaveCustomTest(tmpl) { ok ->
                    if (ok) showCustomTestDialog = false
                }
            },
            onDismiss = { showCustomTestDialog = false }
        )
    }

    viewingReport?.let { rep ->
        val st = studentsById[rep.studentId]
        PsychometricReportDetailDialog(
            result = rep,
            student = st,
            languageMode = languageMode,
            canPrintSharePdf = canPrintSharePdf,
            onToggleLanguage = cycleLanguage,
            onExportSummaryPdf = {
                DynamicRbacEngine.authorizeCounselingPdfOutput(permissions)
                    .onFailure { onShowMessage(it.localizedMessage ?: "PDF अनुमति प्रतिबंधित है।") }
                    .onSuccess {
                        PsychometricPdfAndShareHelper.generateSummaryReportCardPdf(
                            context = context,
                            result = rep,
                            student = st,
                            languageMode = languageMode,
                            schoolName = schoolNameHi
                        ).onSuccess { artifact ->
                            onSavePdfArtifact(artifact)
                            ExportManager.openPdfPreview(context, artifact)
                        }.onFailure { onShowMessage(it.localizedMessage ?: "PDF निर्माण विफल।") }
                    }
            },
            onExportDetailedPdf = {
                DynamicRbacEngine.authorizeCounselingPdfOutput(permissions)
                    .onFailure { onShowMessage(it.localizedMessage ?: "PDF अनुमति प्रतिबंधित है।") }
                    .onSuccess {
                        PsychometricPdfAndShareHelper.generateDetailedCounselingReportPdf(
                            context = context,
                            result = rep,
                            student = st,
                            languageMode = languageMode,
                            schoolName = schoolNameHi
                        ).onSuccess { artifact ->
                            onSavePdfArtifact(artifact)
                            ExportManager.openPdfPreview(context, artifact)
                        }.onFailure { onShowMessage(it.localizedMessage ?: "विस्तृत PDF निर्माण विफल।") }
                    }
            },
            onSharePdfWhatsApp = {
                DynamicRbacEngine.authorizeCounselingPdfOutput(permissions)
                    .onFailure { onShowMessage(it.localizedMessage ?: "PDF शेयर अनुमति प्रतिबंधित है।") }
                    .onSuccess {
                        PsychometricPdfAndShareHelper.generateSummaryReportCardPdf(
                            context = context,
                            result = rep,
                            student = st,
                            languageMode = languageMode,
                            schoolName = schoolNameHi
                        ).onSuccess { artifact ->
                            val caption = PsychometricAssessmentEngine.buildWhatsAppSummaryMessage(rep, languageMode)
                            PsychometricPdfAndShareHelper.sharePdfToWhatsAppOrSheet(context, artifact, caption)
                                .onFailure { onShowMessage(it.localizedMessage ?: "PDF शेयर विफल।") }
                        }.onFailure { onShowMessage(it.localizedMessage ?: "PDF निर्माण विफल।") }
                    }
            },
            onShareMessageWhatsApp = { phoneInput ->
                val outcome = PsychometricPdfAndShareHelper.shareFormattedSummaryToParentWhatsApp(
                    context = context,
                    parentPhone = phoneInput.ifBlank { null },
                    result = rep,
                    languageMode = languageMode
                )
                handleWhatsAppOutcome(outcome, onShowMessage)
            },
            onDismiss = { viewingReport = null }
        )
    }

    editingCaseNote?.let { (existing, preStudent) ->
        ConfidentialCaseNoteEditorDialog(
            students = students,
            preselectedStudent = preStudent,
            existingNote = existing,
            counselorName = actorName,
            languageMode = languageMode,
            onSave = { note ->
                onSavePrivateCaseNote(note) { ok ->
                    if (ok) editingCaseNote = null
                }
            },
            onDismiss = { editingCaseNote = null }
        )
    }

    ptmDialogStudent?.let { st ->
        val existingPtm = ptmRecords.firstOrNull {
            it.studentId == st.id && it.ptmDateIso == ptmDateIso
        }
        PtmSideBySideCounselingDialog(
            student = st,
            ptmDateIso = ptmDateIso,
            academicPercent = computeAcademicPercent(st.id),
            attendancePercent = computeAttendancePercent(st.id),
            latestResult = latestResultByStudentId[st.id],
            existingPtm = existingPtm,
            conductedByName = actorName,
            languageMode = languageMode,
            onSave = { rec ->
                onSavePtmRecord(rec) { ok ->
                    if (ok) ptmDialogStudent = null
                }
            },
            onDismiss = { ptmDialogStudent = null }
        )
    }
}

private fun handleWhatsAppOutcome(
    outcome: WhatsAppShareOutcome,
    onShowMessage: (String) -> Unit
) {
    when (outcome) {
        is WhatsAppShareOutcome.OpenedWhatsApp -> onShowMessage("WhatsApp खोला गया — संदेश तैयार है।")
        is WhatsAppShareOutcome.OpenedBrowserClickToChat -> onShowMessage("WhatsApp Click-to-Chat खोला गया।")
        WhatsAppShareOutcome.OpenedSystemShareSheet -> onShowMessage("शेयर शीट खोली गई।")
        is WhatsAppShareOutcome.InvalidPhoneNumber -> onShowMessage(outcome.message)
        is WhatsAppShareOutcome.EmptyMessage -> onShowMessage(outcome.message)
        is WhatsAppShareOutcome.Failed -> onShowMessage(outcome.message)
    }
}

@Composable
private fun AnalyticsAndEarlyWarningTab(
    analytics: PsychometricAssessmentEngine.ClassCounselingAnalyticsSummary,
    languageMode: CounselingLanguageMode,
    canManagePrivateNotes: Boolean,
    canManagePtm: Boolean,
    onOpenReport: (StudentPsychometricResult) -> Unit,
    onLogPrivateCase: (StudentPsychometricResult) -> Unit,
    onOpenPtm: (StudentPsychometricResult) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // KPI Strip
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiMiniCard("मूल्यांकित / Assessed", "${analytics.totalAssessed}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f))
                KpiMiniCard("अलर्ट / Early Warn", "${analytics.earlyWarningCount}", CrimsonAbsent.copy(alpha = 0.14f), CrimsonAbsent, Modifier.weight(1f))
                KpiMiniCard("उपचारात्मक / Remedial", "${analytics.remedialFlaggedCount}", AmberLeave.copy(alpha = 0.16f), AmberLeave, Modifier.weight(1f))
                KpiMiniCard("PTM पूर्ण / Logged", "${analytics.ptmParentsAttendedCount}/${analytics.ptmTotalLogged}", EmeraldPresent.copy(alpha = 0.14f), EmeraldPresent, Modifier.weight(1f))
            }
        }

        // Stream & Career Interest Distribution Chart
        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        languageMode.pickInline("संकाय एवं करियर रुचि वितरण (Stream Interest)", "Stream & Career Interest Distribution"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (analytics.streamDistribution.isEmpty()) {
                        Text(
                            languageMode.pickInline("अभी कोई मूल्यांकन डेटा नहीं है। 'मनोवैज्ञानिक परीक्षण' टैब से प्रारंभ करें।", "No assessments completed yet. Start from the Tests tab."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val maxCount = (analytics.streamDistribution.values.maxOrNull() ?: 1).coerceAtLeast(1)
                        analytics.streamDistribution.forEach { (stream, count) ->
                            DistributionBar(stream, count, maxCount, MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Dominant VARK Learning Styles Chart
        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        languageMode.pickInline("सीखने की प्रमुख शैली (VARK Distribution)", "Dominant Learning Styles (VARK)"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    val maxVark = (analytics.varkDistribution.values.maxOrNull() ?: 1).coerceAtLeast(1)
                    analytics.varkDistribution.forEach { (style, count) ->
                        DistributionBar(PsychometricAssessmentEngine.varkLabelHi(style), count, maxVark, MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }

        // Automated Early-Warning Support List
        item {
            Text(
                text = "⚠️ ${languageMode.pickInline("स्वचालित प्रारंभिक सहायता सूची (Early-Warning Support List)", "Automated Early-Warning Support List")} (${analytics.earlyWarningResults.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = CrimsonAbsent
            )
        }

        if (analytics.earlyWarningResults.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldPresent.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = languageMode.pickInline(
                            "वर्तमान फ़िल्टर में कोई उच्च-जोखिम अलर्ट नहीं मिला।",
                            "No high-risk early-warning flags in the current filter."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldPresent,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(analytics.earlyWarningResults, key = { it.id }) { res ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, CrimsonAbsent.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${res.studentName} (Class ${res.className}-${res.section})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Holland: ${res.top3RiasecCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = res.earlyWarningFlags.joinToString(" • ") {
                                languageMode.pickInline(
                                    PsychometricAssessmentEngine.flagLabelHi(it),
                                    PsychometricAssessmentEngine.flagLabelEn(it)
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAbsent,
                            fontWeight = FontWeight.Medium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onOpenReport(res) }) { Text("Report") }
                            if (canManagePrivateNotes) {
                                FilledTonalButton(onClick = { onLogPrivateCase(res) }) { Text("Private Case") }
                            }
                            if (canManagePtm) {
                                FilledTonalButton(onClick = { onOpenPtm(res) }) { Text("PTM") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PsychometricTestsSelectionTab(
    students: List<Student>,
    selectedStudent: Student?,
    isFamilyUser: Boolean,
    canConductTest: Boolean,
    attemptMode: String,
    wingFilter: String,
    templates: List<PsychometricTestTemplate>,
    languageMode: CounselingLanguageMode,
    onSelectStudent: (Student) -> Unit,
    onSelectAttemptMode: (String) -> Unit,
    onSelectWingFilter: (String) -> Unit,
    onStartTest: (PsychometricTestTemplate) -> Unit,
    onDeleteCustomTest: (String) -> Unit,
    onOpenBuilder: () -> Unit
) {
    var studentQuery by remember { mutableStateOf("") }
    val filteredStudents = remember(students, studentQuery, wingFilter) {
        students.filter { st ->
            val g = st.className.filter { it.isDigit() }.toIntOrNull() ?: 8
            val wingOk = when (wingFilter) {
                "MIDDLE_6_8" -> g in 6..8
                "SECONDARY_9_12" -> g in 9..12
                else -> true
            }
            val queryOk = studentQuery.isBlank() ||
                st.name.contains(studentQuery, ignoreCase = true) ||
                st.scholarNo.contains(studentQuery, ignoreCase = true) ||
                st.className.contains(studentQuery, ignoreCase = true)
            wingOk && queryOk
        }.take(12)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Student & Mode Picker Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        languageMode.pickInline("1. विद्यार्थी व परीक्षण मोड चुनें", "1. Select Student & Assessment Mode"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (!isFamilyUser) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ALL" to "All Wings", "MIDDLE_6_8" to "Middle (6–8)", "SECONDARY_9_12" to "High/HS (9–12)").forEach { (code, lbl) ->
                                FilterChip(
                                    selected = wingFilter == code,
                                    onClick = { onSelectWingFilter(code) },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = attemptMode == "COUNSELOR_ASSISTED",
                                onClick = { onSelectAttemptMode("COUNSELOR_ASSISTED") },
                                label = { Text("Counselor Assisted") }
                            )
                            FilterChip(
                                selected = attemptMode == "STUDENT_SELF",
                                onClick = { onSelectAttemptMode("STUDENT_SELF") },
                                label = { Text("Student Self-Attempt") }
                            )
                        }
                        OutlinedTextField(
                            value = studentQuery,
                            onValueChange = { studentQuery = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            label = { Text("विद्यार्थी खोजें (नाम / कक्षा / स्कॉलर नं.)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("counseling_student_search")
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            filteredStudents.forEach { st ->
                                FilterChip(
                                    selected = selectedStudent?.id == st.id,
                                    onClick = { onSelectStudent(st) },
                                    label = { Text("${st.name} (${st.className}-${st.section})", maxLines = 1) }
                                )
                            }
                        }
                    } else if (selectedStudent != null) {
                        Text(
                            "👤 ${selectedStudent.name} • Class ${selectedStudent.className}-${selectedStudent.section} (Self-Attempt Mode)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Batteries Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    languageMode.pickInline("2. उपलब्ध मनोवैज्ञानिक बैटरी (Pre-loaded 30Q & Custom)", "2. Available Psychometric Batteries"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (!isFamilyUser && canConductTest) {
                    OutlinedButton(onClick = onOpenBuilder) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Custom")
                    }
                }
            }
        }

        items(templates, key = { it.id }) { tmpl ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${tmpl.batteryTypeEnum.shortBadge} • ${tmpl.questions.size} Qs",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (!tmpl.builtIn && !isFamilyUser && canConductTest) {
                            IconButton(onClick = { onDeleteCustomTest(tmpl.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete custom test", tint = CrimsonAbsent)
                            }
                        }
                    }
                    Text(
                        text = languageMode.pickInline(tmpl.titleHi, tmpl.titleEn),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = languageMode.pick(tmpl.descriptionHi, tmpl.descriptionEn),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { onStartTest(tmpl) },
                        enabled = canConductTest && selectedStudent != null,
                        modifier = Modifier.fillMaxWidth().testTag("start_test_${tmpl.id}")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(languageMode.pickInline("परीक्षण प्रारंभ करें (Start Assessment)", "Start Assessment"))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportsAndSharingTab(
    results: List<StudentPsychometricResult>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    languageMode: CounselingLanguageMode,
    canPrintSharePdf: Boolean,
    onOpenReport: (StudentPsychometricResult) -> Unit,
    onQuickWhatsApp: (StudentPsychometricResult) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                label = { Text("रिपोर्ट खोजें (विद्यार्थी, RIASEC कोड, संकाय)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (results.isEmpty()) {
            item {
                EmptyCounselingCard(
                    icon = Icons.Filled.Assessment,
                    title = languageMode.pickInline("कोई पूर्ण रिपोर्ट उपलब्ध नहीं", "No Completed Reports Yet"),
                    subtitle = languageMode.pickInline(
                        "'मनोवैज्ञानिक परीक्षण' टैब से 30-प्रश्न मूल्यांकन पूरा करें।",
                        "Complete a psychometric assessment from the Tests tab to generate bilingual A4 reports."
                    )
                )
            }
        } else {
            items(results, key = { it.id }) { res ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenReport(res) }
                        .testTag("report_card_${res.id}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${res.studentName} (Class ${res.className}-${res.section})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Date: ${res.attemptDateIso} • VARK: ${res.dominantVark} • EQ: ${res.eqScore}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = res.top3RiasecCode,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "📚 ${res.recommendedStreams.firstOrNull().orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = EmeraldPresent
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { onOpenReport(res) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("रिपोर्ट व PDF")
                            }
                            if (canPrintSharePdf) {
                                Button(
                                    onClick = { onQuickWhatsApp(res) },
                                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("WhatsApp")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivateCaseNotesTab(
    notes: List<CounselingCaseNote>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    languageMode: CounselingLanguageMode,
    onEditNote: (CounselingCaseNote) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = languageMode.pickInline(
                            "सख्त गोपनीयता सक्रिय: ये केस नोट्स केवल अधिकृत परामर्शदाता, प्राचार्य व सुपर एडमिन को दिखते हैं।",
                            "Strict Privacy Enforced: Confidential notes are visible ONLY to Counselor, Principal & Super Admin."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                label = { Text("केस खोजें (Search Confidential Cases)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (notes.isEmpty()) {
            item {
                EmptyCounselingCard(
                    icon = Icons.Filled.Lock,
                    title = languageMode.pickInline("कोई गोपनीय केस लॉग नहीं है", "No Confidential Cases Logged"),
                    subtitle = languageMode.pickInline(
                        "व्यक्तिगत परामर्श, सहपाठी विवाद मध्यस्थता या हस्तक्षेप योजना दर्ज करने हेतु '+' बटन दबाएँ।",
                        "Tap '+' to log confidential counseling sessions, peer-conflict mediation, or intervention plans."
                    )
                )
            }
        } else {
            items(notes, key = { it.id }) { note ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onEditNote(note) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${note.studentName} (Class ${note.className}-${note.section})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete case", tint = CrimsonAbsent, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            "${note.categoryEnum.labelHi} • ${note.sessionDateIso} • ${note.followUpStatusEnum.labelEn}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(note.summaryNotes, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        if (note.followUpDateIso.isNotBlank()) {
                            Text(
                                "📅 Follow-up: ${note.followUpDateIso}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberLeave,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PtmCounselingTrackerTab(
    ptmDateIso: String,
    onPtmDateChange: (String) -> Unit,
    students: List<Student>,
    ptmRecords: List<PtmCounselingRecord>,
    latestResultByStudentId: Map<String, StudentPsychometricResult?>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    languageMode: CounselingLanguageMode,
    onOpenPtmForStudent: (Student) -> Unit,
    canWhatsAppStudent: (Student) -> Boolean = { false },
    schoolNameHi: String = com.example.data.model.SCHOOL_FULL_NAME_HI,
    onShowMessage: (String) -> Unit = {}
) {
    val recordsForDate = remember(ptmRecords, ptmDateIso) {
        ptmRecords.filter { it.ptmDateIso == ptmDateIso }.associateBy { it.studentId }
    }
    val attendedCount = recordsForDate.values.count { it.attendedByEnum != PtmAttendanceType.ABSENT }
    val pendingFollowUps = ptmRecords.count { it.followUpDateIso.isNotBlank() && !it.followUpCompleted }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        languageMode.pickInline("PTM काउंसलिंग कवरेज एवं फॉलो-अप ट्रैकर", "PTM Counseling Coverage & Follow-Up Tracker"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    OutlinedTextField(
                        value = ptmDateIso,
                        onValueChange = onPtmDateChange,
                        label = { Text("PTM दिनांक (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("अभिभावक उपस्थित: $attendedCount / ${students.size}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text("लंबित फॉलो-अप: $pendingFollowUps", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = CrimsonAbsent)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                label = { Text("PTM विद्यार्थी खोजें (Search Student for PTM Card)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(students.take(40), key = { it.id }) { st ->
            val ptm = recordsForDate[st.id]
            val psy = latestResultByStudentId[st.id]
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenPtmForStudent(st) }
                    .testTag("ptm_student_row_${st.id}"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, if (ptm != null) EmeraldPresent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("${st.name} (Class ${st.className}-${st.section})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (psy != null) {
                                "🎯 ${psy.top3RiasecCode} • ${psy.recommendedStreams.firstOrNull().orEmpty()} • VARK: ${psy.dominantVark}"
                            } else {
                                "मनोवैज्ञानिक रिपोर्ट अभी शेष (Assessment Pending)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (ptm != null) {
                            Text(
                                text = "✅ PTM: ${ptm.attendedByEnum.labelEn} • Consent: ${ptm.streamConsentEnum.labelEn}" +
                                    if (ptm.followUpDateIso.isNotBlank()) " • Follow-Up: ${ptm.followUpDateIso}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPresent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        com.example.ui.components.StudentWhatsAppIconButton(
                            student = st,
                            visible = canWhatsAppStudent(st),
                            schoolNameHi = schoolNameHi,
                            onShowMessage = onShowMessage,
                            compact = true
                        )
                        FilledTonalButton(onClick = { onOpenPtmForStudent(st) }) {
                            Text(if (ptm != null) "Update" else "PTM Card")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiMiniCard(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = containerColor
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = contentColor)
            Text(label, style = MaterialTheme.typography.labelSmall, color = contentColor.copy(alpha = 0.9f), maxLines = 2)
        }
    }
}

@Composable
private fun DistributionBar(label: String, count: Int, maxCount: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text("$count", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f) },
            color = color,
            modifier = Modifier.fillMaxWidth().height(7.dp)
        )
    }
}

@Composable
private fun EmptyCounselingCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
