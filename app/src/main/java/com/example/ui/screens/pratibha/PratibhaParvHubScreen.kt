package com.example.ui.screens.pratibha

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.net.Uri
import com.example.data.model.PRATIBHA_PARV_CLASSES
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvQuestionSupportNote
import com.example.data.model.PratibhaParvRemedialPlan
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetStatus
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.PratibhaParvTopWeakQuestionRow
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherSubjectMapping
import com.example.util.ClassSectionKey
import com.example.util.ExportedArtifact
import com.example.util.PratibhaPaperAiUiState
import com.example.util.PratibhaParvAnalyticsEngine
import com.example.util.TeacherClassAccessScope
import com.example.util.UnifiedTeacherRecord
import com.example.ui.components.ZoomableContainer

enum class PratibhaParvTab(val labelHi: String, val icon: ImageVector, val testTag: String) {
    DASHBOARD("डैशबोर्ड", Icons.Default.Dashboard, "pp_tab_dashboard"),
    CONFIG("परीक्षा एवं प्रश्नपत्र", Icons.Default.Tune, "pp_tab_config"),
    MARKS("अंक पत्रक", Icons.Default.EditNote, "pp_tab_marks"),
    ANALYSIS("प्रश्न एवं LO", Icons.Default.Analytics, "pp_tab_analysis"),
    SUMMARY_SHEET2("सारांश शीट 2", Icons.Default.Assessment, "pp_tab_summary"),
    SCHOOL_GRADE_SUMMARY("ग्रेड सारांश (4–8)", Icons.Default.Assessment, "pp_tab_school_grade_summary"),
    REMEDIAL("उपचारात्मक", Icons.Default.Healing, "pp_tab_remedial"),
    REPORTS("रिपोर्ट्स व PDF", Icons.Default.PictureAsPdf, "pp_tab_reports")
}

/**
 * Complete Pratibha Parv 2026 Hub Screen:
 * "प्रतिभा पर्व – अर्धवार्षिक परीक्षा एवं विद्यार्थीवार प्रश्नवार विश्लेषण"
 *
 * Strictly enforces RBAC:
 * - Super Admin & Principal: full access across Classes 3–8, all subjects, approvals & consolidated reporting.
 * - Subject Teacher: accesses and enters marks only for their assigned classes, sections & subjects;
 *   cannot edit another teacher's submitted/approved sheet.
 * - Class Teacher: views their assigned class reports per existing permission scope.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PratibhaParvHubScreen(
    schoolNameHi: String,
    academicSession: String,
    effectiveRole: StaffRole,
    actorUid: String,
    actorName: String,
    isPrincipalOrAdmin: Boolean,
    isSuperAdmin: Boolean,
    sections: List<String>,
    allStudents: List<Student>,
    teachers: List<UnifiedTeacherRecord>,
    teacherAccessScope: TeacherClassAccessScope,
    teacherSubjectMappings: List<TeacherSubjectMapping>,
    exams: List<PratibhaParvExam>,
    learningOutcomes: List<PratibhaParvLearningOutcome>,
    sheets: List<PratibhaParvSheet>,
    remedialPlans: List<PratibhaParvRemedialPlan>,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    aiScanState: PratibhaPaperAiUiState,
    onAnalyzePaperPhotos: (imageUris: List<Uri>, expectedClass: String, expectedSubject: String) -> Unit,
    onApplyAiPaperAnalysis: (
        exam: PratibhaParvExam,
        existingSheet: PratibhaParvSheet?,
        selectedQuestions: List<PratibhaParvQuestionItem>,
        saveLosToMaster: Boolean,
        applyQuestionsToPaper: Boolean,
        onCompleted: () -> Unit
    ) -> Unit,
    onClearAiScanState: () -> Unit,
    onClearFeedback: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSaveExam: (PratibhaParvExam) -> Unit,
    onDeleteExam: (String) -> Unit,
    onSaveLo: (PratibhaParvLearningOutcome) -> Unit,
    onDeleteLo: (String) -> Unit,
    onSaveMarksSheet: (
        exam: PratibhaParvExam,
        existingSheet: PratibhaParvSheet?,
        entries: Map<String, PratibhaParvStudentEntry>,
        top10Notes: Map<String, PratibhaParvQuestionSupportNote>,
        targetStatus: PratibhaParvSheetStatus,
        auditSummary: String,
        reviewRemarks: String?,
        silentAutoSave: Boolean
    ) -> Unit,
    onSaveRemedialPlan: (PratibhaParvRemedialPlan) -> Unit,
    onDeleteRemedialPlan: (String) -> Unit,
    onSavePdfArtifact: (ExportedArtifact) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by remember { mutableStateOf(if (isPrincipalOrAdmin) PratibhaParvTab.DASHBOARD else PratibhaParvTab.MARKS) }
    var selectedExamId by remember { mutableStateOf<String?>(null) }
    var prefillRemedialRow by remember { mutableStateOf<PratibhaParvTopWeakQuestionRow?>(null) }
    var showAiScannerDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage, errorMessage) {
        val msg = errorMessage ?: statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    // Strict RBAC scoping for Classes 3–8
    val class3To8Students = remember(allStudents) {
        allStudents.filter { it.className.trim() in PRATIBHA_PARV_CLASSES }
    }

    val scopedExams = remember(exams, isPrincipalOrAdmin, isSuperAdmin, teacherAccessScope, actorUid, teacherSubjectMappings) {
        if (isPrincipalOrAdmin || isSuperAdmin) {
            exams
        } else {
            exams.filter { ex ->
                val classMatch = teacherAccessScope.allowedClasses.any {
                    it == ClassSectionKey(ex.className, ex.section)
                }
                val directTeacher = ex.teacherUid.isNotBlank() && ex.teacherUid == actorUid
                val mappedSubject = teacherSubjectMappings.any { m ->
                    m.active &&
                        m.teacherAuthUid == actorUid &&
                        m.className.trim().equals(ex.className.trim(), ignoreCase = true) &&
                        m.section.trim().equals(ex.section.trim(), ignoreCase = true)
                }
                classMatch || directTeacher || mappedSubject
            }
        }
    }

    val scopedSheets = remember(sheets, scopedExams, isPrincipalOrAdmin, isSuperAdmin) {
        if (isPrincipalOrAdmin || isSuperAdmin) sheets
        else {
            val allowedIds = scopedExams.map { it.id }.toSet()
            sheets.filter { it.examId in allowedIds }
        }
    }

    LaunchedEffect(scopedExams) {
        if (selectedExamId == null || scopedExams.none { it.id == selectedExamId }) {
            selectedExamId = scopedExams.firstOrNull()?.id
        }
    }

    val selectedExam = remember(scopedExams, selectedExamId) {
        scopedExams.firstOrNull { it.id == selectedExamId }
    }
    val selectedSheet = remember(scopedSheets, selectedExam) {
        if (selectedExam == null) null
        else scopedSheets.firstOrNull { it.examId == selectedExam.id }
    }
    val selectedRoster = remember(class3To8Students, selectedExam) {
        if (selectedExam == null) emptyList()
        else class3To8Students.filter {
            it.className.trim().equals(selectedExam.className.trim(), ignoreCase = true) &&
                it.section.trim().equals(selectedExam.section.trim(), ignoreCase = true)
        }
    }
    val selectedAnalysis = remember(selectedExam, selectedSheet, selectedRoster) {
        if (selectedExam == null) null
        else {
            val effectiveSheet = selectedSheet ?: PratibhaParvSheet(
                examId = selectedExam.id,
                academicSession = selectedExam.academicSession,
                examYear = selectedExam.examYear,
                examName = selectedExam.examName,
                className = selectedExam.className,
                section = selectedExam.section,
                subjectName = selectedExam.subjectName,
                examDateIso = selectedExam.examDateIso,
                teacherUid = selectedExam.teacherUid,
                teacherName = selectedExam.teacherName,
                allowDecimalMarks = selectedExam.allowDecimalMarks,
                totalMaxMarks = selectedExam.computedMaxMarks,
                questionsSnapshot = selectedExam.effectiveQuestions,
                gradeBandsSnapshot = selectedExam.effectiveGradeBands
            )
            PratibhaParvAnalyticsEngine.analyzeSheet(effectiveSheet, selectedRoster)
        }
    }

    // Determine whether current user can edit marks on selectedSheet
    val canEditSelectedSheet = remember(selectedExam, selectedSheet, isPrincipalOrAdmin, isSuperAdmin, actorUid) {
        if (selectedExam == null) false
        else if (isPrincipalOrAdmin || isSuperAdmin) true
        else {
            val statusEditable = selectedSheet == null || selectedSheet.isEditableByTeacher
            val notAnotherTeachersSheet = (selectedSheet?.teacherUid.isNullOrBlank() || selectedSheet?.teacherUid == actorUid) &&
                (selectedExam.teacherUid.isBlank() || selectedExam.teacherUid == actorUid)
            statusEditable && notAnotherTeachersSheet
        }
    }

    var showTopMenuOnMarks by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "प्रतिभा पर्व – अर्धवार्षिक परीक्षा",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "कक्षा 3–8 • विद्यार्थीवार–प्रश्नवार एवं LO विश्लेषण",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("pratibha_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                },
                actions = {
                    if (activeTab == PratibhaParvTab.MARKS) {
                        TextButton(
                            onClick = { showTopMenuOnMarks = !showTopMenuOnMarks },
                            modifier = Modifier.testTag("pratibha_toggle_top_menu_btn")
                        ) {
                            Text(
                                text = if (showTopMenuOnMarks) "मेनू छुपाएँ" else "टैब/विषय बदलें",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val isKeyboardOpen = WindowInsets.isImeVisible
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // On Marks Entry tab, collapse the sticky 2-row header by default and whenever the keyboard is open
            // so the mobile keyboard never eats vertical room or pushes a layer over student rows.
            val showHeaderStrips = (activeTab != PratibhaParvTab.MARKS || showTopMenuOnMarks) && !isKeyboardOpen
            if (showHeaderStrips) {
                // 7-Tab Module Switcher
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(PratibhaParvTab.entries) { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = {
                                activeTab = tab
                                if (tab == PratibhaParvTab.MARKS) {
                                    showTopMenuOnMarks = false
                                }
                            },
                            label = { Text(tab.labelHi, maxLines = 1) },
                            leadingIcon = {
                                Icon(tab.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }

                // Active Exam Selector Strip (shown on Marks, Analysis, Summary, Remedial, Reports tabs)
                if (activeTab != PratibhaParvTab.DASHBOARD && activeTab != PratibhaParvTab.CONFIG && scopedExams.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(scopedExams, key = { it.id }) { ex ->
                            FilterChip(
                                selected = ex.id == selectedExamId,
                                onClick = {
                                    selectedExamId = ex.id
                                    if (activeTab == PratibhaParvTab.MARKS) {
                                        showTopMenuOnMarks = false
                                    }
                                },
                                label = { Text("${ex.className}-${ex.section} • ${ex.subjectName}", maxLines = 1) }
                            )
                        }
                    }
                }

                HorizontalDivider()
            }

            when (activeTab) {
                PratibhaParvTab.DASHBOARD -> {
                    ZoomableContainer(
                        testTagPrefix = "pratibha_dashboard_zoom",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        PratibhaParvConsolidatedDashboardPanel(
                            schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                            academicSession = academicSession,
                            sheets = scopedSheets,
                            allStudents = class3To8Students,
                            remedialPlans = remedialPlans,
                            onOpenSheetExam = { examId ->
                                selectedExamId = examId
                                activeTab = PratibhaParvTab.SUMMARY_SHEET2
                            },
                            onExportConsolidatedPdf = onSavePdfArtifact,
                            onShowMessage = onShowMessage
                        )
                    }
                }

                PratibhaParvTab.CONFIG -> {
                    PratibhaParvExamAndQuestionPaperPanel(
                        academicSession = academicSession,
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        isSuperAdmin = isSuperAdmin,
                        sections = sections,
                        allStudents = class3To8Students,
                        teachers = teachers,
                        exams = scopedExams,
                        learningOutcomes = learningOutcomes,
                        selectedExamId = selectedExamId,
                        onSelectExam = { selectedExamId = it },
                        onSaveExam = onSaveExam,
                        onDeleteExam = onDeleteExam,
                        onOpenMarksForExam = { examId ->
                            selectedExamId = examId
                            activeTab = PratibhaParvTab.MARKS
                        },
                        onOpenAiPaperScannerForExam = { examId ->
                            selectedExamId = examId
                            onClearAiScanState()
                            showAiScannerDialog = true
                        }
                    )
                }

                PratibhaParvTab.MARKS -> {
                    PratibhaParvMarksEntryPanel(
                        exam = selectedExam,
                        sheet = selectedSheet,
                        rosterStudents = selectedRoster,
                        canEditSheet = canEditSelectedSheet,
                        actorName = actorName,
                        actorRole = effectiveRole.name,
                        isBusy = isBusy,
                        onSaveSheet = { entries, targetStatus, summary, silentAutoSave ->
                            selectedExam?.let { ex ->
                                onSaveMarksSheet(
                                    ex,
                                    selectedSheet,
                                    entries,
                                    selectedSheet?.top10Notes.orEmpty(),
                                    targetStatus,
                                    summary,
                                    null,
                                    silentAutoSave
                                )
                            }
                        },
                        onShowMessage = onShowMessage
                    )
                }

                PratibhaParvTab.ANALYSIS -> {
                    PratibhaParvQuestionAndLoAnalysisPanel(
                        exam = selectedExam,
                        analysis = selectedAnalysis,
                        learningOutcomes = learningOutcomes,
                        canManageLo = isPrincipalOrAdmin || canEditSelectedSheet,
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        onOpenAiPaperScanner = {
                            onClearAiScanState()
                            showAiScannerDialog = true
                        },
                        onSaveLo = onSaveLo,
                        onDeleteLo = onDeleteLo
                    )
                }

                PratibhaParvTab.SUMMARY_SHEET2 -> {
                    ZoomableContainer(
                        testTagPrefix = "pratibha_summary2_zoom",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        PratibhaParvSummarySheet2Panel(
                            exam = selectedExam,
                            sheet = selectedSheet,
                            analysis = selectedAnalysis,
                            canEditNotes = canEditSelectedSheet || isPrincipalOrAdmin,
                            isPrincipalOrAdmin = isPrincipalOrAdmin,
                            actorName = actorName,
                            isBusy = isBusy,
                            onSaveTop10Notes = { updatedNotes ->
                                selectedExam?.let { ex ->
                                    onSaveMarksSheet(
                                        ex,
                                        selectedSheet,
                                        selectedSheet?.studentEntries.orEmpty(),
                                        updatedNotes,
                                        selectedSheet?.statusEnum ?: PratibhaParvSheetStatus.DRAFT,
                                        "शीर्ष 10 प्रश्न कारण व सुधार योजना अपडेट",
                                        null,
                                        false
                                    )
                                }
                            },
                            onTransitionStatus = { newStatus, remarks ->
                                selectedExam?.let { ex ->
                                    onSaveMarksSheet(
                                        ex,
                                        selectedSheet,
                                        selectedSheet?.studentEntries.orEmpty(),
                                        selectedSheet?.top10Notes.orEmpty(),
                                        newStatus,
                                        "स्थिति परिवर्तन -> ${newStatus.labelHi} ($actorName)",
                                        remarks,
                                        false
                                    )
                                }
                            },
                            onCreateRemedialFromQuestion = { weakRow ->
                                prefillRemedialRow = weakRow
                                activeTab = PratibhaParvTab.REMEDIAL
                            }
                        )
                    }
                }

                PratibhaParvTab.SCHOOL_GRADE_SUMMARY -> {
                    ZoomableContainer(
                        testTagPrefix = "pratibha_grade_summary_zoom",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        PratibhaParvSchoolGradeSummaryPanel(
                            schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                            defaultHeadmasterName = if (isPrincipalOrAdmin) actorName else "",
                            allStudents = allStudents,
                            sheets = scopedSheets,
                            onSavePdfArtifact = onSavePdfArtifact,
                            onShowMessage = onShowMessage
                        )
                    }
                }

                PratibhaParvTab.REMEDIAL -> {
                    PratibhaParvRemedialPanel(
                        exam = selectedExam,
                        sheet = selectedSheet,
                        plans = remedialPlans,
                        prefillQuestion = prefillRemedialRow,
                        onClearPrefill = { prefillRemedialRow = null },
                        actorName = actorName,
                        actorUid = actorUid,
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        canEditRemedial = isPrincipalOrAdmin || canEditSelectedSheet,
                        onSavePlan = onSaveRemedialPlan,
                        onDeletePlan = onDeleteRemedialPlan
                    )
                }

                PratibhaParvTab.REPORTS -> {
                    ZoomableContainer(
                        testTagPrefix = "pratibha_reports_zoom",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        PratibhaParvReportsAndExportsPanel(
                            schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                            exam = selectedExam,
                            sheet = selectedSheet,
                            analysis = selectedAnalysis,
                            remedialPlans = remedialPlans,
                            onSavePdfArtifact = onSavePdfArtifact,
                            onShowMessage = onShowMessage,
                            allStudents = allStudents,
                            allSheets = scopedSheets,
                            defaultHeadmasterName = if (isPrincipalOrAdmin) actorName else ""
                        )
                    }
                }
            }
        }
    }

    if (showAiScannerDialog && selectedExam != null) {
        PratibhaParvAiPaperScannerDialog(
            exam = selectedExam,
            isPrincipalOrAdmin = isPrincipalOrAdmin,
            isBusy = isBusy,
            aiScanState = aiScanState,
            onAnalyzePhotos = { uris ->
                onAnalyzePaperPhotos(uris, selectedExam.className, selectedExam.subjectName)
            },
            onApplyAnalysis = { selectedQs, saveLos, applyQs ->
                onApplyAiPaperAnalysis(
                    selectedExam,
                    selectedSheet,
                    selectedQs,
                    saveLos,
                    applyQs
                ) {
                    showAiScannerDialog = false
                }
            },
            onResetScan = onClearAiScanState,
            onDismiss = {
                onClearAiScanState()
                showAiScannerDialog = false
            }
        )
    }
}
