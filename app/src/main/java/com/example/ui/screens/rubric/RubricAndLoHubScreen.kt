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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.AttendanceRecord
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.AssessmentRubricDoc
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.UserPermissionOverrideDoc
import com.example.ui.components.ExamDeleteConfirmationDialog
import com.example.ui.components.TeacherZeroExamAllocationsEmptyCard
import com.example.ui.viewmodel.RubricAssessmentViewModel
import com.example.util.ExamDeletePermissionHelper
import com.example.util.ExamTeacherAccessResolver
import com.example.util.ExportedArtifact
import com.example.util.SafeExamDeleteTarget
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot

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
    onBack: () -> Unit,
    effectiveRole: StaffRole = if (permissions.actingAsPrincipal) StaffRole.PRINCIPAL else StaffRole.TEACHER,
    currentTeacherIdentity: TeacherIdentitySnapshot = TeacherIdentitySnapshot(
        authUid = currentUserId
    ),
    teacherSubjectMappings: List<TeacherSubjectMapping> = emptyList(),
    classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
    teacherAccessScope: TeacherClassAccessScope = TeacherClassAccessScope.UNRESTRICTED,
    ownUserPermissionOverride: UserPermissionOverrideDoc? = null,
    staffProfile: StaffProfile? = null,
    resolvedAcademicDataScope: AcademicDataScopeOverride? = null,
    actorEmail: String = "",
    rawRole: String = "",
    isSuperAdmin: Boolean = false
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(ownerId) {
        if (ownerId.isNotBlank()) {
            rubricViewModel.bindCentralOwnerId(ownerId)
        }
    }

    val learningOutcomes by rubricViewModel.learningOutcomes.collectAsStateWithLifecycle()
    val allRubrics by rubricViewModel.assessmentRubrics.collectAsStateWithLifecycle()
    val rubrics = remember(allRubrics) { allRubrics.filter { !it.isDeleted } }
    val archivedRubrics = remember(allRubrics) { allRubrics.filter { it.isDeleted } }
    val evaluationSheets by rubricViewModel.evaluationSheets.collectAsStateWithLifecycle()
    val isBusy by rubricViewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by rubricViewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by rubricViewModel.errorMessage.collectAsStateWithLifecycle()

    val canDeleteRubrics = remember(
        effectiveRole, rawRole, actorEmail, permissions, settings,
        ownUserPermissionOverride, staffProfile, currentUserId
    ) {
        ExamDeletePermissionHelper.canDeleteOrArchiveExam(
            module = AppModuleKey.RUBRICS,
            effectiveRole = effectiveRole,
            rawRole = rawRole,
            actorEmail = actorEmail,
            permissions = permissions,
            settings = settings,
            ownOverride = ownUserPermissionOverride,
            staffProfile = staffProfile,
            userUid = currentUserId
        )
    }
    val isSuperAdminActor = remember(isSuperAdmin, effectiveRole, rawRole, actorEmail, permissions) {
        isSuperAdmin || ExamDeletePermissionHelper.isSuperAdminActor(effectiveRole, rawRole, actorEmail, permissions)
    }
    var pendingDeleteRubricPair by remember { mutableStateOf<Pair<AssessmentRubricDoc, SafeExamDeleteTarget>?>(null) }
    var isLoadingDeleteCount by remember { mutableStateOf(false) }

    LaunchedEffect(pendingDeleteRubricPair?.first?.id) {
        val pair = pendingDeleteRubricPair ?: return@LaunchedEffect
        isLoadingDeleteCount = true
        val (cnt, fromServer) = runCatching {
            rubricViewModel.countEvaluationsForRubric(pair.first.id)
        }.getOrDefault(0 to false)
        if (pendingDeleteRubricPair?.first?.id == pair.first.id) {
            pendingDeleteRubricPair = pair.first to pair.second.copy(
                marksCount = cnt,
                countLoadedFromServer = fromServer
            )
            isLoadingDeleteCount = false
        }
    }

    val resolvedAccess = remember(
        effectiveRole, permissions, settings, currentTeacherIdentity,
        teacherSubjectMappings, classTeacherAssignments, teacherAccessScope,
        ownUserPermissionOverride, staffProfile, resolvedAcademicDataScope
    ) {
        ExamTeacherAccessResolver.resolve(
            module = AppModuleKey.RUBRICS,
            effectiveRole = effectiveRole,
            permissions = permissions,
            settings = settings,
            identity = currentTeacherIdentity,
            teacherSubjectMappings = teacherSubjectMappings,
            classTeacherAssignments = classTeacherAssignments,
            teacherClassAccessScope = teacherAccessScope,
            ownOverride = ownUserPermissionOverride,
            staffProfile = staffProfile,
            resolvedAcademicDataScope = resolvedAcademicDataScope
        )
    }

    val visibleStudents = remember(students, resolvedAccess) {
        if (resolvedAccess.hasSchoolWideAccess) students
        else students.filter { stu ->
            resolvedAccess.canViewEntry(
                className = stu.className,
                section = stu.section.ifBlank { "A" }
            )
        }
    }
    val visibleSheets = remember(evaluationSheets, resolvedAccess) {
        if (resolvedAccess.hasSchoolWideAccess) evaluationSheets
        else evaluationSheets.filter { sheet ->
            resolvedAccess.canViewEntry(
                className = sheet.className,
                section = sheet.section.ifBlank { "A" },
                subjectName = sheet.subject
            )
        }
    }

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
            if (!resolvedAccess.hasSchoolWideAccess && resolvedAccess.hasZeroAllocationsForRestrictedTeacher) {
                TeacherZeroExamAllocationsEmptyCard(
                    moduleTitleHi = "MP Board / RSKMP रुब्रिक व LO मॉड्यूल",
                    teacherName = currentUserName,
                    onBack = onBack
                )
                return@Scaffold
            }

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
                    students = visibleStudents,
                    learningOutcomes = learningOutcomes,
                    rubrics = rubrics,
                    evaluationSheets = visibleSheets,
                    isBusy = isBusy,
                    resolvedAccess = resolvedAccess,
                    onSaveOrSubmitSheet = { sheet, rows, submit ->
                        rubricViewModel.saveOrSubmitEvaluationSheet(
                            ownerId = ownerId,
                            authorizedUids = settings.authorizedUids,
                            actorName = currentUserName,
                            sheet = sheet,
                            rows = rows,
                            submitToPrincipal = submit
                        )
                    },
                    onCopyRubricSetup = { activeSheet, targetOrSourceSections, mode, direction, allSheets, onCompleted ->
                        rubricViewModel.copyRubricSetupToSections(
                            ownerId = ownerId,
                            authorizedUids = settings.authorizedUids,
                            activeSheet = activeSheet,
                            targetOrSourceSections = targetOrSourceSections,
                            mode = mode,
                            direction = direction,
                            allSheets = allSheets,
                            actorName = currentUserName,
                            onCompleted = onCompleted
                        )
                    }
                )

                1 -> PrincipalLoAnalyticsTab(
                    currentUserId = currentUserId,
                    permissions = permissions,
                    learningOutcomes = learningOutcomes,
                    evaluationSheets = visibleSheets,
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
                    students = visibleStudents,
                    attendanceRecords = attendanceRecords,
                    learningOutcomes = learningOutcomes,
                    evaluationSheets = visibleSheets,
                    onSharePdfArtifact = onSharePdfArtifact,
                    onShareCsvArtifact = onShareCsvArtifact,
                    onShowMessage = { msg ->
                        if (msg.isNotBlank()) {
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    onLogDeniedExport = onLogDeniedExport,
                    resolvedAccess = resolvedAccess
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
                    },
                    canDeleteRubrics = canDeleteRubrics,
                    isSuperAdmin = isSuperAdminActor,
                    archivedRubrics = archivedRubrics,
                    onRequestDeleteRubric = { r ->
                        pendingDeleteRubricPair = r to SafeExamDeleteTarget(
                            id = r.id,
                            moduleKey = AppModuleKey.RUBRICS,
                            collectionName = "assessment_rubrics",
                            title = r.titleHi.ifBlank { r.titleEn },
                            subtitle = "कक्षा ${r.className} · ${r.subject} · पूर्णांक ${r.maxTotalMarks}",
                            questionOrLoCount = r.mappedLoCodes.size,
                            isCurrentlyArchived = r.isDeleted
                        )
                    },
                    onRestoreRubric = { r ->
                        rubricViewModel.restoreRubric(r, currentUserName, effectiveRole.name) {}
                    },
                    onRequestPermanentDeleteRubric = { r ->
                        pendingDeleteRubricPair = r to SafeExamDeleteTarget(
                            id = r.id,
                            moduleKey = AppModuleKey.RUBRICS,
                            collectionName = "assessment_rubrics",
                            title = r.titleHi.ifBlank { r.titleEn },
                            subtitle = "कक्षा ${r.className} · ${r.subject} · पूर्णांक ${r.maxTotalMarks}",
                            questionOrLoCount = r.mappedLoCodes.size,
                            isCurrentlyArchived = true
                        )
                    }
                )
            }
        }
    }

    pendingDeleteRubricPair?.let { (rubric, target) ->
        ExamDeleteConfirmationDialog(
            target = target,
            isLoadingMarksCount = isLoadingDeleteCount,
            isSuperAdmin = isSuperAdminActor,
            isBusy = isBusy,
            onDismiss = { pendingDeleteRubricPair = null },
            onConfirmSoftArchive = { reason ->
                rubricViewModel.archiveRubric(rubric, currentUserName, effectiveRole.name, reason) { ok ->
                    if (ok) pendingDeleteRubricPair = null
                }
            },
            onConfirmPermanentDelete = { reason ->
                rubricViewModel.permanentDeleteRubric(rubric, currentUserName, effectiveRole.name, reason) { ok ->
                    if (ok) pendingDeleteRubricPair = null
                }
            }
        )
    }
}
