package com.example.ui.screens.rubric

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AttendanceRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.ui.viewmodel.RubricAssessmentViewModel
import com.example.util.ExportedArtifact

/**
 * Unified MP Board / RSKMP Rubric Assessment, Learning Level & Learning Outcome (LO) Hub.
 * - Tab 0: Evaluate (Teacher Fast Rubric Grid + Live Class Analytics)
 * - Tab 1: Principal Analytics (Donut Chart, Grade Distribution, LO Gap Analysis, Review Workflow)
 * - Tab 2: Reports (Holistic Progress Card A4 Portrait, Class LO Matrix A4 Landscape + Excel CSV, Remedial List)
 * - Tab 3: LO & Rubric Builder (Bilingual LO Library, Rubric Builder, Super Admin Grading Bands)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RubricAndLoHubScreen(
    initialTab: Int = 0,
    ownerId: String,
    currentUserId: String,
    currentUserName: String,
    settings: SchoolSettings,
    permissions: EffectivePermissions,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    rubricViewModel: RubricAssessmentViewModel,
    onSharePdfArtifact: (ExportedArtifact) -> Unit,
    onShareCsvArtifact: (ExportedArtifact) -> Unit,
    onLogDeniedExport: (actionLabel: String, reportTitle: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(ownerId) {
        if (ownerId.isNotBlank()) {
            rubricViewModel.bindCentralOwnerId(ownerId)
        }
    }

    val learningOutcomes by rubricViewModel.learningOutcomes.collectAsStateWithLifecycle()
    val rubrics by rubricViewModel.assessmentRubrics.collectAsStateWithLifecycle()
    val evaluationSheets by rubricViewModel.evaluationSheets.collectAsStateWithLifecycle()
    val isBusy by rubricViewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by rubricViewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by rubricViewModel.errorMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(statusMessage, errorMessage) {
        val msg = errorMessage ?: statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            rubricViewModel.clearMessages()
        }
    }

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    val tabTitles = listOf(
        "मूल्यांकन (Evaluate)",
        "प्राचार्य विश्लेषण (Analytics)",
        "रिपोर्ट्स (Reports)",
        "LO व रुब्रिक (Builder)"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "MP Board / RSKMP रुब्रिक व LO मॉड्यूल",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "SVBP SANDIPANI HSS SHAJAPUR · ${settings.academicSession}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("rubric_hub_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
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
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal) },
                        modifier = Modifier.testTag("rubric_hub_tab_$index")
                    )
                }
            }

            when (selectedTab) {
                0 -> RubricEvaluationTab(
                    settings = settings,
                    permissions = permissions,
                    students = students,
                    learningOutcomes = learningOutcomes,
                    rubrics = rubrics,
                    evaluationSheets = evaluationSheets,
                    isBusy = isBusy,
                    onSaveOrSubmitSheet = { sheet, rows, submit ->
                        rubricViewModel.saveOrSubmitEvaluationSheet(
                            ownerId = ownerId,
                            authorizedUids = settings.authorizedUids,
                            actorName = currentUserName,
                            sheet = sheet,
                            rows = rows,
                            submitToPrincipal = submit
                        )
                    }
                )

                1 -> PrincipalLoAnalyticsTab(
                    currentUserId = currentUserId,
                    permissions = permissions,
                    learningOutcomes = learningOutcomes,
                    evaluationSheets = evaluationSheets,
                    isBusy = isBusy,
                    onReviewSheet = { sheet, approve, remark ->
                        rubricViewModel.reviewEvaluationSheet(
                            ownerId = ownerId,
                            sheet = sheet,
                            approve = approve,
                            remark = remark,
                            reviewerName = currentUserName,
                            reviewerCanApprove = permissions.canApproveRubrics,
                            isSuperAdmin = permissions.isSuperAdminOwner
                        )
                    }
                )

                2 -> RubricReportsTab(
                    settings = settings,
                    permissions = permissions,
                    students = students,
                    attendanceRecords = attendanceRecords,
                    learningOutcomes = learningOutcomes,
                    evaluationSheets = evaluationSheets,
                    onSharePdfArtifact = onSharePdfArtifact,
                    onShareCsvArtifact = onShareCsvArtifact,
                    onShowMessage = { msg ->
                        if (msg.isNotBlank()) {
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    onLogDeniedExport = onLogDeniedExport
                )

                else -> RubricBuilderAndLoLibraryTab(
                    settings = settings,
                    permissions = permissions,
                    learningOutcomes = learningOutcomes,
                    rubrics = rubrics,
                    isBusy = isBusy,
                    onSaveLo = { lo ->
                        rubricViewModel.saveLearningOutcome(ownerId, settings.authorizedUids, lo)
                    },
                    onDeleteLo = { docId ->
                        rubricViewModel.deleteLearningOutcome(docId)
                    },
                    onSaveRubric = { rubric ->
                        rubricViewModel.saveAssessmentRubric(ownerId, settings.authorizedUids, currentUserName, rubric)
                    },
                    onSaveGradingBands = { bands ->
                        rubricViewModel.saveMpBoardGradingBands(ownerId, bands, permissions.isSuperAdminOwner)
                    }
                )
            }
        }
    }
}
