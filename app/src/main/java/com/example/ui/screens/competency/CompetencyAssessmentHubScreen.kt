package com.example.ui.screens.competency

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.COMPETENCY_CLASSES
import com.example.data.model.COMPETENCY_CORE_SUBJECTS
import com.example.data.model.CompetencyAssessmentSchedule
import com.example.data.model.CompetencyMasterItem
import com.example.data.model.CompetencyRemedialPlan
import com.example.data.model.CompetencyReviewStatus
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentCompetencyAssessment
import com.example.util.ExportedArtifact
import com.example.util.TeacherClassAccessScope
import kotlinx.coroutines.launch

enum class CompetencyHubTab(val labelHi: String, val icon: ImageVector, val testTag: String) {
    DASHBOARD("डैशबोर्ड", Icons.Default.Dashboard, "comp_tab_dashboard"),
    ORAL("मौखिक", Icons.Default.RecordVoiceOver, "comp_tab_oral"),
    WRITTEN("लिखित", Icons.Default.EditNote, "comp_tab_written"),
    LANGUAGE("भाषा कौशल", Icons.Default.LibraryBooks, "comp_tab_language"),
    ACTIVITY("गतिविधि", Icons.Default.Science, "comp_tab_activity"),
    REPORT_CARD("रिपोर्ट कार्ड", Icons.Default.Badge, "comp_tab_reportcard"),
    REMEDIAL("उपचारात्मक", Icons.Default.Healing, "comp_tab_remedial"),
    REPORTS("रिपोर्ट्स PDF", Icons.Default.PictureAsPdf, "comp_tab_reports"),
    MASTER("मास्टर & कैलेंडर", Icons.Default.Assignment, "comp_tab_master")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompetencyAssessmentHubScreen(
    schoolNameHi: String,
    effectiveRole: StaffRole,
    actorUid: String,
    actorName: String,
    isPrincipalOrAdmin: Boolean,
    teacherAccessScope: TeacherClassAccessScope,
    assignedSubjectsForTeacher: List<String>,
    allStudents: List<Student>,
    masterItems: List<CompetencyMasterItem>,
    schedules: List<CompetencyAssessmentSchedule>,
    assessments: List<StudentCompetencyAssessment>,
    writtenTests: List<CompetencyWrittenTest>,
    remedialPlans: List<CompetencyRemedialPlan>,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit,
    onSeedDefaultFramework: () -> Unit,
    onSaveMasterItem: (CompetencyMasterItem) -> Unit,
    onDeleteMasterItem: (String) -> Unit,
    onSaveSchedule: (CompetencyAssessmentSchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onSaveAssessment: (StudentCompetencyAssessment, Boolean) -> Unit,
    onReviewAssessment: (StudentCompetencyAssessment, CompetencyReviewStatus, String) -> Unit,
    onSaveWrittenTest: (CompetencyWrittenTest, Boolean) -> Unit,
    onSaveRemedialPlan: (CompetencyRemedialPlan) -> Unit,
    onSavePdfArtifact: (ExportedArtifact) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(CompetencyHubTab.DASHBOARD) }
    var focusedStudentId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(statusMessage, errorMessage) {
        val msg = errorMessage ?: statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    // Strict RBAC Scoping: Teachers ONLY see their authorized classes & subjects; Principal/Super Admin see Classes 1–8
    val allowedClasses = remember(isPrincipalOrAdmin, teacherAccessScope) {
        if (isPrincipalOrAdmin || !teacherAccessScope.isRestrictedToAssignedClasses) {
            COMPETENCY_CLASSES
        } else {
            val fromScope = teacherAccessScope.allowedClasses.map { it.className.trim() }
                .filter { it in COMPETENCY_CLASSES }
                .distinct()
            fromScope.ifEmpty { emptyList() }
        }
    }

    val allowedSubjects = remember(isPrincipalOrAdmin, assignedSubjectsForTeacher, masterItems) {
        val allConfigured = (COMPETENCY_CORE_SUBJECTS + masterItems.map { it.subjectName }).distinct()
        if (isPrincipalOrAdmin || assignedSubjectsForTeacher.isEmpty()) {
            allConfigured
        } else {
            assignedSubjectsForTeacher.distinct()
        }
    }

    val scopedStudents = remember(allStudents, isPrincipalOrAdmin, teacherAccessScope) {
        allStudents.filter { stu ->
            val cls = stu.className.trim()
            cls in COMPETENCY_CLASSES && (isPrincipalOrAdmin || !teacherAccessScope.isRestrictedToAssignedClasses || teacherAccessScope.canAccessClass(cls, stu.section.trim()))
        }
    }

    val scopedAssessments = remember(assessments, isPrincipalOrAdmin, teacherAccessScope) {
        assessments.filter { a ->
            isPrincipalOrAdmin || !teacherAccessScope.isRestrictedToAssignedClasses || teacherAccessScope.canAccessClass(a.className, a.section)
        }
    }

    val scopedWrittenTests = remember(writtenTests, isPrincipalOrAdmin, teacherAccessScope) {
        writtenTests.filter { w ->
            isPrincipalOrAdmin || !teacherAccessScope.isRestrictedToAssignedClasses || teacherAccessScope.canAccessClass(w.className, w.section)
        }
    }

    val scopedRemedialPlans = remember(remedialPlans, isPrincipalOrAdmin, teacherAccessScope) {
        remedialPlans.filter { r ->
            isPrincipalOrAdmin || !teacherAccessScope.isRestrictedToAssignedClasses || teacherAccessScope.canAccessClass(r.className, r.section)
        }
    }

    fun showSnack(msg: String) {
        uiScope.launch { snackbarHostState.showSnackbar(msg) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "विद्यार्थी दक्षता मूल्यांकन एवं समग्र प्रगति",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "कक्षा 1–8 • ${effectiveRole.hindiLabel} • मौखिक, लिखित, भाषा, गतिविधि & रिपोर्ट कार्ड",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("comp_hub_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(CompetencyHubTab.entries) { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        leadingIcon = { Icon(tab.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(tab.labelHi) },
                        modifier = Modifier.testTag(tab.testTag)
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (activeTab) {
                    CompetencyHubTab.DASHBOARD -> CompetencyDashboardPanel(
                        allStudents = scopedStudents,
                        assessments = scopedAssessments,
                        writtenTests = scopedWrittenTests,
                        remedialPlans = scopedRemedialPlans,
                        schedules = schedules,
                        allowedClasses = allowedClasses.ifEmpty { COMPETENCY_CLASSES },
                        allowedSubjects = allowedSubjects,
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        onOpenStudentProfile = { sid ->
                            focusedStudentId = sid
                            activeTab = CompetencyHubTab.REPORT_CARD
                        }
                    )

                    CompetencyHubTab.ORAL -> OralLanguageActivityEntryPanel(
                        modeFamily = "ORAL",
                        allowedClasses = allowedClasses.ifEmpty { COMPETENCY_CLASSES },
                        allowedSubjects = allowedSubjects,
                        allStudents = scopedStudents,
                        masterItems = masterItems,
                        actorUid = actorUid,
                        actorName = actorName,
                        onSaveAssessment = onSaveAssessment,
                        onShowMessage = ::showSnack
                    )

                    CompetencyHubTab.WRITTEN -> WrittenTestAssessmentPanel(
                        allowedClasses = allowedClasses.ifEmpty { COMPETENCY_CLASSES },
                        allowedSubjects = allowedSubjects,
                        allStudents = scopedStudents,
                        masterItems = masterItems,
                        writtenTests = scopedWrittenTests,
                        actorUid = actorUid,
                        actorName = actorName,
                        onSaveWrittenTest = onSaveWrittenTest
                    )

                    CompetencyHubTab.LANGUAGE -> OralLanguageActivityEntryPanel(
                        modeFamily = "LANGUAGE",
                        allowedClasses = allowedClasses.ifEmpty { COMPETENCY_CLASSES },
                        allowedSubjects = allowedSubjects.filter {
                            it.equals("English", true) || it.equals("Hindi", true) || it.equals("Sanskrit", true)
                        }.ifEmpty { listOf("English", "Hindi") },
                        allStudents = scopedStudents,
                        masterItems = masterItems,
                        actorUid = actorUid,
                        actorName = actorName,
                        onSaveAssessment = onSaveAssessment,
                        onShowMessage = ::showSnack
                    )

                    CompetencyHubTab.ACTIVITY -> OralLanguageActivityEntryPanel(
                        modeFamily = "ACTIVITY",
                        allowedClasses = allowedClasses.ifEmpty { COMPETENCY_CLASSES },
                        allowedSubjects = allowedSubjects,
                        allStudents = scopedStudents,
                        masterItems = masterItems,
                        actorUid = actorUid,
                        actorName = actorName,
                        onSaveAssessment = onSaveAssessment,
                        onShowMessage = ::showSnack
                    )

                    CompetencyHubTab.REPORT_CARD -> StudentHolisticProfileAndReportCardPanel(
                        schoolNameHi = schoolNameHi,
                        allStudents = scopedStudents,
                        assessments = scopedAssessments,
                        writtenTests = scopedWrittenTests,
                        remedialPlans = scopedRemedialPlans,
                        initialStudentId = focusedStudentId,
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        onReviewAssessment = onReviewAssessment,
                        onSavePdfArtifact = onSavePdfArtifact,
                        onShowMessage = ::showSnack
                    )

                    CompetencyHubTab.REMEDIAL -> CompetencyRemedialPanel(
                        allStudents = scopedStudents,
                        allowedClasses = allowedClasses.ifEmpty { COMPETENCY_CLASSES },
                        allowedSubjects = allowedSubjects,
                        remedialPlans = scopedRemedialPlans,
                        actorUid = actorUid,
                        actorName = actorName,
                        onSaveRemedialPlan = onSaveRemedialPlan
                    )

                    CompetencyHubTab.REPORTS -> CompetencyReportsExportPanel(
                        schoolNameHi = schoolNameHi,
                        allStudents = scopedStudents,
                        masterItems = masterItems,
                        schedules = schedules,
                        assessments = scopedAssessments,
                        writtenTests = scopedWrittenTests,
                        remedialPlans = scopedRemedialPlans,
                        onSavePdfArtifact = onSavePdfArtifact,
                        onShowMessage = ::showSnack
                    )

                    CompetencyHubTab.MASTER -> CompetencyMasterAndCalendarPanel(
                        masterItems = masterItems,
                        schedules = schedules,
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        onSeedDefaultFramework = onSeedDefaultFramework,
                        onSaveMasterItem = onSaveMasterItem,
                        onDeleteMasterItem = onDeleteMasterItem,
                        onSaveSchedule = onSaveSchedule,
                        onDeleteSchedule = onDeleteSchedule
                    )
                }
            }
        }
    }
}
