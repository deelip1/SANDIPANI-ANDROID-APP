package com.example.ui.screens.dakshata

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.DAKSHATA_CLASSES
import com.example.data.model.DakshataCompetency
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataExam
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.DakshataRemedialPlan
import com.example.data.model.EffectivePermissions
import com.example.data.model.MarksAuditEntry
import com.example.data.model.MarksSheetStatus
import com.example.data.model.RemedialCompletionStatus
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentMarkCell
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.UserPermissionOverrideDoc
import com.example.ui.components.ExamDeleteConfirmationDialog
import com.example.ui.components.TeacherZeroExamAllocationsEmptyCard
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.DakshataCalculationEngine
import com.example.util.ExamDeletePermissionHelper
import com.example.util.ExamTeacherAccessResolver
import com.example.util.ExportedArtifact
import com.example.util.SafeExamDeleteTarget
import com.example.util.SectionCopyDirection
import com.example.util.SectionCopyMode
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot
import kotlinx.coroutines.launch

enum class DakshataSection(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val adminOnly: Boolean = false
) {
    DASHBOARD("डैशबोर्ड", Icons.Default.Dashboard, "dakshata_tab_dashboard"),
    EXAMS("परीक्षा / UT", Icons.Default.EventNote, "dakshata_tab_exams"),
    MARKS("अंक प्रविष्टि", Icons.Default.EditNote, "dakshata_tab_marks"),
    COMPETENCY("दक्षता ट्रैकर", Icons.Default.FactCheck, "dakshata_tab_competency"),
    MARKSHEET("अंकसूची PDF", Icons.Default.Description, "dakshata_tab_marksheet"),
    REPORTS("रिपोर्ट्स", Icons.Default.Analytics, "dakshata_tab_reports"),
    REMEDIAL("उपचारात्मक", Icons.Default.Healing, "dakshata_tab_remedial"),
    SETTINGS("सेटिंग्स", Icons.Default.Settings, "dakshata_tab_settings", adminOnly = true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DakshataHubScreen(
    schoolNameHi: String,
    effectiveRole: StaffRole,
    actorName: String,
    isPrincipalOrAdmin: Boolean,
    teacherAccessScope: TeacherClassAccessScope,
    assignedSubjectsForTeacher: List<String>,
    allStudents: List<Student>,
    examConfig: DakshataExamConfig,
    exams: List<DakshataExam>,
    marksSheets: List<DakshataMarksSheet>,
    allCompetencies: List<DakshataCompetency>,
    competencyRecords: List<DakshataCompetencyRecord>,
    remedialPlans: List<DakshataRemedialPlan>,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit,
    onSaveExamConfig: (DakshataExamConfig) -> Unit,
    onSaveCustomCompetency: (DakshataCompetency) -> Unit,
    onSaveExam: (DakshataExam) -> Unit,
    onDeleteExam: (String) -> Unit,
    onSaveMarksSheet: (
        exam: DakshataExam,
        className: String,
        section: String,
        subjectName: String,
        entries: Map<String, StudentMarkCell>,
        targetStatus: MarksSheetStatus,
        existingSheet: DakshataMarksSheet?,
        auditEntries: List<MarksAuditEntry>,
        reviewRemarks: String?
    ) -> Unit,
    onTransitionSheetStatus: (
        sheet: DakshataMarksSheet,
        newStatus: MarksSheetStatus,
        remarks: String,
        auditReason: String
    ) -> Unit,
    onSaveCompetencyRecord: (DakshataCompetencyRecord) -> Unit,
    onSaveRemedialPlan: (DakshataRemedialPlan) -> Unit,
    onUpdateRemedialProgress: (String, RemedialCompletionStatus, Int, Double, String) -> Unit,
    onSaveArtifact: (ExportedArtifact) -> Unit,
    onShareArtifact: (ExportedArtifact) -> Unit,
    onOpenPratibhaParv: () -> Unit = {},
    onOpenCompetencyAssessment: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actorUid: String = "",
    currentTeacherIdentity: TeacherIdentitySnapshot = TeacherIdentitySnapshot(authUid = actorUid),
    teacherSubjectMappings: List<TeacherSubjectMapping> = emptyList(),
    classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
    ownUserPermissionOverride: UserPermissionOverrideDoc? = null,
    staffProfile: StaffProfile? = null,
    resolvedAcademicDataScope: AcademicDataScopeOverride? = null,
    schoolSettings: SchoolSettings = SchoolSettings(),
    effectivePermissions: EffectivePermissions = EffectivePermissions.from(SchoolSettings(), effectiveRole),
    onCopyExamSetup: (
        activeExam: DakshataExam,
        targetOrSourceSections: List<String>,
        mode: SectionCopyMode,
        direction: SectionCopyDirection,
        allExams: List<DakshataExam>,
        allSheets: List<DakshataMarksSheet>,
        onCompleted: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, done -> done() },
    actorEmail: String = "",
    rawRole: String = "",
    isSuperAdmin: Boolean = false,
    onCountMarksForExam: suspend (String) -> Pair<Int, Boolean> = { 0 to false },
    onArchiveExam: (DakshataExam, String, (Boolean) -> Unit) -> Unit = { ex, _, cb -> onDeleteExam(ex.id); cb(true) },
    onRestoreExam: (DakshataExam, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onPermanentDeleteExam: (DakshataExam, String, (Boolean) -> Unit) -> Unit = { ex, _, cb -> onDeleteExam(ex.id); cb(true) }
) {
    BackHandler(onBack = onBack)

    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    var selectedSection by remember { mutableStateOf(DakshataSection.DASHBOARD) }
    var preselectedMarksSheet by remember { mutableStateOf<DakshataMarksSheet?>(null) }

    val canDeleteDakshataExam = remember(
        effectiveRole, rawRole, actorEmail, effectivePermissions, schoolSettings,
        ownUserPermissionOverride, staffProfile, actorUid
    ) {
        ExamDeletePermissionHelper.canDeleteOrArchiveExam(
            module = AppModuleKey.DAKSHATA,
            effectiveRole = effectiveRole,
            rawRole = rawRole,
            actorEmail = actorEmail,
            permissions = effectivePermissions,
            settings = schoolSettings,
            ownOverride = ownUserPermissionOverride,
            staffProfile = staffProfile,
            userUid = actorUid
        )
    }
    val isSuperAdminActor = remember(isSuperAdmin, effectiveRole, rawRole, actorEmail, effectivePermissions) {
        isSuperAdmin || ExamDeletePermissionHelper.isSuperAdminActor(effectiveRole, rawRole, actorEmail, effectivePermissions)
    }
    var pendingDeleteExamPair by remember { mutableStateOf<Pair<DakshataExam, SafeExamDeleteTarget>?>(null) }
    var isLoadingDeleteMarksCount by remember { mutableStateOf(false) }

    LaunchedEffect(pendingDeleteExamPair?.first?.id) {
        val pair = pendingDeleteExamPair ?: return@LaunchedEffect
        isLoadingDeleteMarksCount = true
        val (cnt, fromServer) = runCatching { onCountMarksForExam(pair.first.id) }.getOrDefault(0 to false)
        if (pendingDeleteExamPair?.first?.id == pair.first.id) {
            pendingDeleteExamPair = pair.first to pair.second.copy(
                marksCount = cnt,
                countLoadedFromServer = fromServer
            )
            isLoadingDeleteMarksCount = false
        }
    }

    LaunchedEffect(statusMessage, errorMessage) {
        val msg = errorMessage ?: statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    val resolvedAccess = remember(
        effectiveRole,
        effectivePermissions,
        schoolSettings,
        currentTeacherIdentity,
        teacherSubjectMappings,
        classTeacherAssignments,
        teacherAccessScope,
        ownUserPermissionOverride,
        staffProfile,
        resolvedAcademicDataScope,
        isPrincipalOrAdmin
    ) {
        ExamTeacherAccessResolver.resolve(
            module = AppModuleKey.DAKSHATA,
            effectiveRole = effectiveRole,
            permissions = effectivePermissions.copy(actingAsPrincipal = effectivePermissions.actingAsPrincipal || isPrincipalOrAdmin),
            settings = schoolSettings,
            identity = currentTeacherIdentity,
            teacherSubjectMappings = teacherSubjectMappings,
            classTeacherAssignments = classTeacherAssignments,
            teacherClassAccessScope = teacherAccessScope,
            ownOverride = ownUserPermissionOverride,
            staffProfile = staffProfile,
            resolvedAcademicDataScope = resolvedAcademicDataScope,
            allowedClassesFilter = DAKSHATA_CLASSES.toSet()
        )
    }

    val hasSchoolWideAcademicAccess = isPrincipalOrAdmin || resolvedAccess.hasSchoolWideAccess

    // Strict RBAC & Class 1–8 scoping: Teachers only see their assigned Class 1–8 students across all mapped sections
    val class1To8Students = remember(allStudents, hasSchoolWideAcademicAccess, resolvedAccess) {
        val primaryMiddle = allStudents.filter { it.className.trim() in DAKSHATA_CLASSES }
        if (hasSchoolWideAcademicAccess) {
            primaryMiddle
        } else {
            primaryMiddle.filter { resolvedAccess.canViewEntry(it.className, it.section) }
        }
    }

    val allowedClassNames = remember(hasSchoolWideAcademicAccess, resolvedAccess, class1To8Students) {
        if (hasSchoolWideAcademicAccess) {
            DAKSHATA_CLASSES
        } else {
            val fromAlloc = resolvedAccess.allowedClassNames.filter { it in DAKSHATA_CLASSES }
            val fromHomeroom = resolvedAccess.homeroomSections.map { it.normalizedClass }.filter { it in DAKSHATA_CLASSES }
            (fromAlloc + fromHomeroom).distinct()
                .sortedBy { it.toIntOrNull() ?: 99 }
                .ifEmpty { class1To8Students.map { it.className.trim() }.distinct().sortedBy { it.toIntOrNull() ?: 99 } }
        }
    }

    val activeExams = remember(exams) { exams.filter { !it.isDeleted } }
    val scopedExams = remember(activeExams, hasSchoolWideAcademicAccess, resolvedAccess) {
        if (hasSchoolWideAcademicAccess) activeExams
        else activeExams.filter { resolvedAccess.canViewEntry(it.className, it.section, it.subjectName) }
    }
    val archivedScopedExams = remember(exams, hasSchoolWideAcademicAccess, resolvedAccess) {
        exams.filter { ex ->
            ex.isDeleted && (hasSchoolWideAcademicAccess || resolvedAccess.canViewEntry(ex.className, ex.section, ex.subjectName))
        }
    }

    val scopedSheets = remember(marksSheets, hasSchoolWideAcademicAccess, resolvedAccess) {
        if (hasSchoolWideAcademicAccess) marksSheets
        else marksSheets.filter { resolvedAccess.canViewEntry(it.className, it.section, it.subjectName) }
    }

    val scopedCompetencyRecords = remember(competencyRecords, hasSchoolWideAcademicAccess, resolvedAccess) {
        if (hasSchoolWideAcademicAccess) competencyRecords
        else competencyRecords.filter { resolvedAccess.canViewEntry(it.className, it.section, it.subjectName) }
    }

    val scopedRemedialPlans = remember(remedialPlans, hasSchoolWideAcademicAccess, resolvedAccess) {
        if (hasSchoolWideAcademicAccess) remedialPlans
        else remedialPlans.filter { resolvedAccess.canViewEntry(it.className, it.section, it.subjectName) }
    }

    val visibleSections = remember(isPrincipalOrAdmin) {
        DakshataSection.entries.filter { !it.adminOnly || isPrincipalOrAdmin }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "दक्षता ट्रैकर एवं परीक्षा प्रबंधन",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Classes 1–8 • सत्र ${examConfig.academicSession} • ${if (isPrincipalOrAdmin) "Principal / Admin" else effectiveRole.hindiLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("dakshata_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (resolvedAccess.hasZeroAllocationsForRestrictedTeacher && !isPrincipalOrAdmin) {
                TeacherZeroExamAllocationsEmptyCard(
                    moduleTitleHi = "दक्षता ट्रैकर एवं परीक्षा",
                    teacherName = actorName,
                    onBack = onBack
                )
                return@Column
            }

            // Horizontal Section Navigation Strip
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleSections) { sec ->
                    FilterChip(
                        selected = selectedSection == sec,
                        onClick = { selectedSection = sec },
                        leadingIcon = { Icon(sec.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(sec.label, fontWeight = if (selectedSection == sec) FontWeight.Bold else FontWeight.Medium) },
                        modifier = Modifier.testTag(sec.testTag)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Section Body — Full remaining mobile viewport for smooth vertical scrolling
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (selectedSection) {
                    DakshataSection.DASHBOARD -> DakshataDashboardContent(
                        schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        students = class1To8Students,
                        exams = scopedExams,
                        sheets = scopedSheets,
                        competencies = allCompetencies,
                        competencyRecords = scopedCompetencyRecords,
                        remedialPlans = scopedRemedialPlans,
                        config = examConfig,
                        onOpenPratibhaParv = onOpenPratibhaParv,
                        onOpenCompetencyAssessment = onOpenCompetencyAssessment,
                        onNavigateSection = { selectedSection = it },
                        onOpenSheetForReview = { sheet ->
                            preselectedMarksSheet = sheet
                            selectedSection = DakshataSection.MARKS
                        }
                    )

                    DakshataSection.EXAMS -> DakshataExamsPanel(
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        hasSchoolWideAccess = hasSchoolWideAcademicAccess,
                        resolvedAccess = resolvedAccess,
                        allowedClasses = allowedClassNames,
                        assignedSubjectsForTeacher = assignedSubjectsForTeacher,
                        students = class1To8Students,
                        examConfig = examConfig,
                        exams = scopedExams,
                        marksSheets = scopedSheets,
                        competencies = allCompetencies,
                        onSaveExam = onSaveExam,
                        onDeleteExam = onDeleteExam,
                        onCopyExamSetup = onCopyExamSetup,
                        onJumpToMarks = { selectedSection = DakshataSection.MARKS },
                        canDeleteExam = canDeleteDakshataExam,
                        isSuperAdmin = isSuperAdminActor,
                        archivedExams = archivedScopedExams,
                        onRequestDeleteExam = { ex ->
                            pendingDeleteExamPair = ex to SafeExamDeleteTarget(
                                id = ex.id,
                                moduleKey = AppModuleKey.DAKSHATA,
                                collectionName = "dakshata_exams",
                                title = ex.examName,
                                subtitle = "${ex.examTypeEnum.englishLabel} • कक्षा ${ex.className} (${ex.section}) • ${ex.subjectName}",
                                isCurrentlyArchived = ex.isDeleted
                            )
                        },
                        onRestoreExam = { ex -> onRestoreExam(ex) {} },
                        onRequestPermanentDeleteExam = { ex ->
                            pendingDeleteExamPair = ex to SafeExamDeleteTarget(
                                id = ex.id,
                                moduleKey = AppModuleKey.DAKSHATA,
                                collectionName = "dakshata_exams",
                                title = ex.examName,
                                subtitle = "${ex.examTypeEnum.englishLabel} • कक्षा ${ex.className} (${ex.section}) • ${ex.subjectName}",
                                isCurrentlyArchived = true
                            )
                        }
                    )

                    DakshataSection.MARKS -> DakshataMarksEntryPanel(
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        hasSchoolWideAccess = hasSchoolWideAcademicAccess,
                        resolvedAccess = resolvedAccess,
                        actorName = actorName,
                        teacherAccessScope = teacherAccessScope,
                        allowedClasses = allowedClassNames,
                        assignedSubjectsForTeacher = assignedSubjectsForTeacher,
                        students = class1To8Students,
                        examConfig = examConfig,
                        exams = scopedExams,
                        marksSheets = scopedSheets,
                        initialSheet = preselectedMarksSheet,
                        onClearInitialSheet = { preselectedMarksSheet = null },
                        onSaveMarksSheet = onSaveMarksSheet,
                        onTransitionSheetStatus = onTransitionSheetStatus,
                        onCopyExamSetup = onCopyExamSetup,
                        canWhatsAppStudent = { stu ->
                            com.example.util.StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                                student = stu,
                                permissions = effectivePermissions,
                                teacherClassAccessScope = teacherAccessScope,
                                examAccess = resolvedAccess,
                                resolvedAcademicDataScope = resolvedAcademicDataScope
                            )
                        },
                        schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                        onShowMessage = { msg -> uiScope.launch { snackbarHostState.showSnackbar(msg) } }
                    )

                    DakshataSection.COMPETENCY -> DakshataCompetencyPanel(
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        hasSchoolWideAccess = hasSchoolWideAcademicAccess,
                        resolvedAccess = resolvedAccess,
                        allowedClasses = allowedClassNames,
                        teacherAccessScope = teacherAccessScope,
                        students = class1To8Students,
                        examConfig = examConfig,
                        allCompetencies = allCompetencies,
                        competencyRecords = scopedCompetencyRecords,
                        onSaveCustomCompetency = onSaveCustomCompetency,
                        onSaveCompetencyRecord = onSaveCompetencyRecord
                    )

                    DakshataSection.MARKSHEET -> DakshataMarksheetPanel(
                        schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                        students = class1To8Students,
                        exams = scopedExams,
                        marksSheets = scopedSheets,
                        competencyRecords = scopedCompetencyRecords,
                        examConfig = examConfig,
                        onSaveArtifact = onSaveArtifact,
                        onShareArtifact = onShareArtifact
                    )

                    DakshataSection.REPORTS -> DakshataReportsPanel(
                        schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        hasSchoolWideAccess = hasSchoolWideAcademicAccess,
                        resolvedAccess = resolvedAccess,
                        allowedClasses = allowedClassNames,
                        students = class1To8Students,
                        exams = scopedExams,
                        marksSheets = scopedSheets,
                        competencyRecords = scopedCompetencyRecords,
                        remedialPlans = scopedRemedialPlans,
                        examConfig = examConfig,
                        onSaveArtifact = onSaveArtifact,
                        onShareArtifact = onShareArtifact
                    )

                    DakshataSection.REMEDIAL -> DakshataRemedialPanel(
                        actorName = actorName,
                        students = class1To8Students,
                        marksSheets = scopedSheets,
                        competencyRecords = scopedCompetencyRecords,
                        remedialPlans = scopedRemedialPlans,
                        examConfig = examConfig,
                        onSaveRemedialPlan = onSaveRemedialPlan,
                        onUpdateRemedialProgress = onUpdateRemedialProgress
                    )

                    DakshataSection.SETTINGS -> DakshataSettingsPanel(
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        examConfig = examConfig,
                        onSaveExamConfig = onSaveExamConfig
                    )
                }
            }
        }
    }

    pendingDeleteExamPair?.let { (exam, target) ->
        ExamDeleteConfirmationDialog(
            target = target,
            isLoadingMarksCount = isLoadingDeleteMarksCount,
            isSuperAdmin = isSuperAdminActor,
            isBusy = isBusy,
            onDismiss = { pendingDeleteExamPair = null },
            onConfirmSoftArchive = { reason ->
                onArchiveExam(exam, reason) { ok ->
                    if (ok) pendingDeleteExamPair = null
                }
            },
            onConfirmPermanentDelete = { reason ->
                onPermanentDeleteExam(exam, reason) { ok ->
                    if (ok) pendingDeleteExamPair = null
                }
            }
        )
    }
}

@Composable
private fun DakshataDashboardContent(
    schoolNameHi: String,
    isPrincipalOrAdmin: Boolean,
    students: List<Student>,
    exams: List<DakshataExam>,
    sheets: List<DakshataMarksSheet>,
    competencies: List<DakshataCompetency>,
    competencyRecords: List<DakshataCompetencyRecord>,
    remedialPlans: List<DakshataRemedialPlan>,
    config: DakshataExamConfig,
    onOpenPratibhaParv: () -> Unit,
    onOpenCompetencyAssessment: () -> Unit,
    onNavigateSection: (DakshataSection) -> Unit,
    onOpenSheetForReview: (DakshataMarksSheet) -> Unit
) {
    val compStats = remember(competencyRecords, competencies, students) {
        DakshataCalculationEngine.computeCompetencyDashboard(competencyRecords, competencies, students)
    }
    val consolidated = remember(students, sheets, config) {
        DakshataCalculationEngine.computeSchoolConsolidatedReport(students, sheets, config)
    }
    val pendingReviewSheets = remember(sheets) {
        sheets.filter { it.statusEnum == MarksSheetStatus.SUBMITTED }
    }
    val remedialCandidates = remember(students, sheets, competencyRecords, config) {
        DakshataCalculationEngine.detectRemedialCandidates(students, sheets, competencyRecords, config)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // School Banner Header
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = RoyalIndigo)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.School, contentDescription = null, tint = Color.White)
                        Text(
                            schoolNameHi,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2
                        )
                    }
                    Text(
                        "दक्षता ट्रैकर एवं कक्षा 1–8 परीक्षा प्रबंधन प्रणाली • सत्र ${config.academicSession}",
                        color = Color(0xFFE0E7FF),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashboardKpiChip("विद्यार्थी (1–8)", "${students.size}", Modifier.weight(1f))
                        DashboardKpiChip("परीक्षाएँ", "${exams.size}", Modifier.weight(1f))
                        DashboardKpiChip("दक्षता प्राप्ति", "${DakshataCalculationEngine.formatNumber(compStats.achievedPercent)}%", Modifier.weight(1f))
                    }
                }
            }
        }

        // Quick Action Buttons
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onNavigateSection(DakshataSection.MARKS) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dakshata_quick_marks_btn")
                ) {
                    Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("अंक प्रविष्टि", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onNavigateSection(DakshataSection.COMPETENCY) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dakshata_quick_comp_btn")
                ) {
                    Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("दक्षता जाँच", maxLines = 1)
                }
            }
        }

        // Dedicated Pratibha Parv 2026 Launcher Card (scrollable inside Dashboard)
        item {
            Card(
                onClick = onOpenPratibhaParv,
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = SaffronContainer),
                border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dakshata_open_pratibha_parv_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.School, contentDescription = null, tint = RoyalIndigo, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "प्रतिभा पर्व 2026 — अर्धवार्षिक परीक्षा (कक्षा 3–8)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigo
                        )
                        Text(
                            "26-प्रश्न (60 पूर्णांक) विद्यार्थीवार–प्रश्नवार विश्लेषण, LO मैपिंग, 3-पृष्ठ PDF व 7-शीट Excel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onOpenPratibhaParv,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 44.dp).testTag("dakshata_open_pratibha_parv_btn")
                    ) {
                        Text("खोलें", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Dedicated Student Competency Assessment Launcher Card (scrollable inside Dashboard)
        item {
            Card(
                onClick = onOpenCompetencyAssessment,
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldPresentContainer),
                border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dakshata_open_competency_assessment_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.FactCheck, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "विद्यार्थी दक्षता मूल्यांकन एवं समग्र प्रगति (कक्षा 1–8)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = OnEmeraldPresentContainer
                        )
                        Text(
                            "मौखिक परीक्षा, लिखित परीक्षा, पठन-श्रवण-वाचन-लेखन, गतिविधि, रिपोर्ट कार्ड PDF व Excel",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnEmeraldPresentContainer.copy(alpha = 0.85f)
                        )
                    }
                    Button(
                        onClick = onOpenCompetencyAssessment,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 44.dp).testTag("dakshata_open_competency_assessment_btn")
                    ) {
                        Text("खोलें", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Principal Approval Queue (when submitted sheets exist)
        if (isPrincipalOrAdmin && pendingReviewSheets.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SaffronContainer),
                    border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.PendingActions, contentDescription = null, tint = SaffronGold)
                            Text(
                                "प्राचार्य अनुमोदन हेतु लंबित अंक शीट (${pendingReviewSheets.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        pendingReviewSheets.take(4).forEach { sheet ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                onClick = { onOpenSheetForReview(sheet) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${sheet.examName} • कक्षा ${sheet.className}-${sheet.section}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text("${sheet.subjectName} • सबमिट: ${sheet.submittedByName.ifBlank { "शिक्षक" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("समीक्षा करें →", color = RoyalIndigo, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dakshata Competency Visual Overview
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("दक्षता स्तर वितरण (Dakshata Levels)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${compStats.uniqueAssessedSlots} मूल्यांकन",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldPresent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    ProgressMetricBar("स्तर 4 – उत्कृष्ट (Advanced)", compStats.level4AdvancedCount, compStats.uniqueAssessedSlots, EmeraldPresent)
                    ProgressMetricBar("स्तर 3 – दक्ष (Proficient)", compStats.level3ProficientCount, compStats.uniqueAssessedSlots, RoyalIndigo)
                    ProgressMetricBar("स्तर 2 – विकासशील (Developing)", compStats.level2DevelopingCount, compStats.uniqueAssessedSlots, SaffronGold)
                    ProgressMetricBar("स्तर 1 – प्रारंभिक (Beginning)", compStats.level1BeginningCount, compStats.uniqueAssessedSlots, CrimsonAbsent)
                }
            }
        }

        // Class-wise Average Bars
        if (consolidated.classAverages.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("कक्षा-वार औसत प्रदर्शन (Classes 1–8)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        consolidated.classAverages.forEach { (cls, avg) ->
                            ProgressPercentRow("कक्षा $cls", avg)
                        }
                    }
                }
            }
        }

        // Remedial Teaching Alert Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldPresentContainer.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AssignmentTurnedIn, contentDescription = null, tint = OnEmeraldPresentContainer, modifier = Modifier.size(18.dp))
                            Text("उपचारात्मक शिक्षण अलर्ट (Remedial)", fontWeight = FontWeight.Bold, color = OnEmeraldPresentContainer)
                        }
                        Text(
                            "चिन्हित विद्यार्थी: ${remedialCandidates.size}  •  सक्रिय योजनाएँ: ${remedialPlans.count { it.statusEnum != RemedialCompletionStatus.COMPLETED }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = OnEmeraldPresentContainer
                        )
                    }
                    OutlinedButton(onClick = { onNavigateSection(DakshataSection.REMEDIAL) }) {
                        Text("देखें")
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardKpiChip(title: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
            Text(title, color = Color(0xFFE0E7FF), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun ProgressMetricBar(label: String, count: Int, total: Int, barColor: Color) {
    val fraction = if (total <= 0) 0f else (count.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("$count (${(fraction * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = barColor)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(RoyalIndigoContainer.copy(alpha = 0.55f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
internal fun ProgressPercentRow(label: String, percent: Double) {
    val color = when {
        percent >= 75.0 -> EmeraldPresent
        percent >= 50.0 -> RoyalIndigo
        percent >= 40.0 -> SaffronGold
        else -> CrimsonAbsent
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            Text("${DakshataCalculationEngine.formatNumber(percent)}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(RoyalIndigoContainer.copy(alpha = 0.5f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((percent.toFloat() / 100f).coerceIn(0f, 1f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}
