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
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.COMPETENCY_CLASSES
import com.example.data.model.COMPETENCY_CORE_SUBJECTS
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.CompetencyAssessmentSchedule
import com.example.data.model.CompetencyMasterItem
import com.example.data.model.CompetencyRemedialPlan
import com.example.data.model.CompetencyReviewStatus
import com.example.data.model.CompetencyWrittenTest
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentCompetencyAssessment
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.UserPermissionOverrideDoc
import com.example.ui.components.ExamDeleteConfirmationDialog
import com.example.ui.components.TeacherZeroExamAllocationsEmptyCard
import com.example.util.ExamDeletePermissionHelper
import com.example.util.ExamTeacherAccessResolver
import com.example.util.ExportedArtifact
import com.example.util.SafeExamDeleteTarget
import com.example.util.SectionCopyDirection
import com.example.util.SectionCopyMode
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot
import kotlinx.coroutines.launch

private sealed interface PendingCompDeleteTarget {
    val deleteTarget: SafeExamDeleteTarget
    data class Written(val test: CompetencyWrittenTest, override val deleteTarget: SafeExamDeleteTarget) : PendingCompDeleteTarget
    data class Master(val item: CompetencyMasterItem, override val deleteTarget: SafeExamDeleteTarget) : PendingCompDeleteTarget
    data class Schedule(val schedule: CompetencyAssessmentSchedule, override val deleteTarget: SafeExamDeleteTarget) : PendingCompDeleteTarget
}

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
    onBack: () -> Unit,
    currentTeacherIdentity: TeacherIdentitySnapshot = TeacherIdentitySnapshot(authUid = actorUid),
    teacherSubjectMappings: List<TeacherSubjectMapping> = emptyList(),
    classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
    ownUserPermissionOverride: UserPermissionOverrideDoc? = null,
    staffProfile: StaffProfile? = null,
    resolvedAcademicDataScope: AcademicDataScopeOverride? = null,
    schoolSettings: SchoolSettings = SchoolSettings(),
    effectivePermissions: EffectivePermissions = EffectivePermissions.from(SchoolSettings(), effectiveRole),
    onCopyWrittenTestSetup: (
        activeTest: CompetencyWrittenTest,
        targetOrSourceSections: List<String>,
        mode: SectionCopyMode,
        direction: SectionCopyDirection,
        allTests: List<CompetencyWrittenTest>,
        onCompleted: () -> Unit
    ) -> Unit = { _, _, _, _, _, done -> done() },
    actorEmail: String = "",
    rawRole: String = "",
    isSuperAdmin: Boolean = false,
    onCountMarksForWrittenTest: suspend (CompetencyWrittenTest) -> Pair<Int, Boolean> = { 0 to false },
    onCountAssessmentsForMasterOrSchedule: suspend () -> Pair<Int, Boolean> = { 0 to false },
    onArchiveMasterItem: (CompetencyMasterItem, String, (Boolean) -> Unit) -> Unit = { it, _, cb -> onDeleteMasterItem(it.id); cb(true) },
    onRestoreMasterItem: (CompetencyMasterItem, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onPermanentDeleteMasterItem: (CompetencyMasterItem, String, (Boolean) -> Unit) -> Unit = { it, _, cb -> onDeleteMasterItem(it.id); cb(true) },
    onArchiveSchedule: (CompetencyAssessmentSchedule, String, (Boolean) -> Unit) -> Unit = { sc, _, cb -> onDeleteSchedule(sc.id); cb(true) },
    onRestoreSchedule: (CompetencyAssessmentSchedule, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onPermanentDeleteSchedule: (CompetencyAssessmentSchedule, String, (Boolean) -> Unit) -> Unit = { sc, _, cb -> onDeleteSchedule(sc.id); cb(true) },
    onArchiveWrittenTest: (CompetencyWrittenTest, String, (Boolean) -> Unit) -> Unit = { _, _, cb -> cb(false) },
    onRestoreWrittenTest: (CompetencyWrittenTest, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onPermanentDeleteWrittenTest: (CompetencyWrittenTest, String, (Boolean) -> Unit) -> Unit = { _, _, cb -> cb(false) }
) {
    BackHandler(onBack = onBack)

    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(CompetencyHubTab.DASHBOARD) }
    var focusedStudentId by remember { mutableStateOf<String?>(null) }

    val canDeleteCompetency = remember(
        effectiveRole, rawRole, actorEmail, effectivePermissions, schoolSettings,
        ownUserPermissionOverride, staffProfile, actorUid
    ) {
        ExamDeletePermissionHelper.canDeleteOrArchiveExam(
            module = AppModuleKey.COMPETENCY,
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
    var pendingDelete by remember { mutableStateOf<PendingCompDeleteTarget?>(null) }
    var isLoadingDeleteCount by remember { mutableStateOf(false) }

    LaunchedEffect(pendingDelete?.deleteTarget?.id) {
        val current = pendingDelete ?: return@LaunchedEffect
        isLoadingDeleteCount = true
        val (cnt, fromServer) = runCatching {
            when (current) {
                is PendingCompDeleteTarget.Written -> onCountMarksForWrittenTest(current.test)
                is PendingCompDeleteTarget.Master -> onCountAssessmentsForMasterOrSchedule()
                is PendingCompDeleteTarget.Schedule -> onCountAssessmentsForMasterOrSchedule()
            }
        }.getOrDefault(0 to false)
        if (pendingDelete?.deleteTarget?.id == current.deleteTarget.id) {
            pendingDelete = when (current) {
                is PendingCompDeleteTarget.Written -> current.copy(deleteTarget = current.deleteTarget.copy(marksCount = cnt, countLoadedFromServer = fromServer))
                is PendingCompDeleteTarget.Master -> current.copy(deleteTarget = current.deleteTarget.copy(marksCount = cnt, countLoadedFromServer = fromServer))
                is PendingCompDeleteTarget.Schedule -> current.copy(deleteTarget = current.deleteTarget.copy(marksCount = cnt, countLoadedFromServer = fromServer))
            }
            isLoadingDeleteCount = false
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
            module = AppModuleKey.COMPETENCY,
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
            allowedClassesFilter = COMPETENCY_CLASSES.toSet()
        )
    }

    val hasSchoolWideAcademicAccess = isPrincipalOrAdmin || resolvedAccess.hasSchoolWideAccess

    // Strict RBAC Scoping: Teachers ONLY see their authorized classes & subjects; Principal/Super Admin/ALL_CLASSES_SUBJECTS see Classes 1–8
    val allowedClasses = remember(hasSchoolWideAcademicAccess, resolvedAccess) {
        if (hasSchoolWideAcademicAccess) {
            COMPETENCY_CLASSES
        } else {
            val fromAlloc = resolvedAccess.allowedClassNames.filter { it in COMPETENCY_CLASSES }
            val fromHomeroom = resolvedAccess.homeroomSections.map { it.normalizedClass }.filter { it in COMPETENCY_CLASSES }
            (fromAlloc + fromHomeroom).distinct().sortedBy { it.toIntOrNull() ?: 99 }
        }
    }

    val activeMasterItems = remember(masterItems) { masterItems.filter { !it.isDeleted } }
    val archivedMasterItems = remember(masterItems) { masterItems.filter { it.isDeleted } }
    val activeSchedules = remember(schedules) { schedules.filter { !it.isDeleted } }
    val archivedSchedules = remember(schedules) { schedules.filter { it.isDeleted } }

    val allowedSubjects = remember(hasSchoolWideAcademicAccess, resolvedAccess, assignedSubjectsForTeacher, activeMasterItems) {
        val allConfigured = (COMPETENCY_CORE_SUBJECTS + activeMasterItems.map { it.subjectName }).distinct()
        if (hasSchoolWideAcademicAccess) {
            allConfigured
        } else {
            val mapped = resolvedAccess.allocations.map { it.subjectName }.distinct()
            mapped.ifEmpty { assignedSubjectsForTeacher.distinct() }
        }
    }

    val scopedStudents = remember(allStudents, hasSchoolWideAcademicAccess, resolvedAccess) {
        allStudents.filter { stu ->
            val cls = stu.className.trim()
            cls in COMPETENCY_CLASSES && (hasSchoolWideAcademicAccess || resolvedAccess.canViewEntry(cls, stu.section.trim()))
        }
    }

    val scopedAssessments = remember(assessments, hasSchoolWideAcademicAccess, resolvedAccess) {
        assessments.filter { a ->
            hasSchoolWideAcademicAccess || resolvedAccess.canViewEntry(a.className, a.section, a.subjectName)
        }
    }

    val scopedWrittenTests = remember(writtenTests, hasSchoolWideAcademicAccess, resolvedAccess) {
        writtenTests.filter { w ->
            !w.isDeleted && (hasSchoolWideAcademicAccess || resolvedAccess.canViewEntry(w.className, w.section, w.subjectName))
        }
    }
    val archivedWrittenTests = remember(writtenTests, hasSchoolWideAcademicAccess, resolvedAccess) {
        writtenTests.filter { w ->
            w.isDeleted && (hasSchoolWideAcademicAccess || resolvedAccess.canViewEntry(w.className, w.section, w.subjectName))
        }
    }

    val scopedRemedialPlans = remember(remedialPlans, hasSchoolWideAcademicAccess, resolvedAccess) {
        remedialPlans.filter { r ->
            hasSchoolWideAcademicAccess || resolvedAccess.canViewEntry(r.className, r.section, r.subjectName)
        }
    }

    fun showSnack(msg: String) {
        uiScope.launch { snackbarHostState.showSnackbar(msg) }
    }
    val canWhatsAppStudent: (Student) -> Boolean = remember(
        effectivePermissions, teacherAccessScope, resolvedAccess, resolvedAcademicDataScope
    ) {
        { stu ->
            com.example.util.StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                student = stu,
                permissions = effectivePermissions,
                teacherClassAccessScope = teacherAccessScope,
                examAccess = resolvedAccess,
                resolvedAcademicDataScope = resolvedAcademicDataScope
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

            if (resolvedAccess.hasZeroAllocationsForRestrictedTeacher && !isPrincipalOrAdmin) {
                TeacherZeroExamAllocationsEmptyCard(
                    moduleTitleHi = "विद्यार्थी दक्षता मूल्यांकन",
                    teacherName = actorName,
                    onBack = onBack
                )
                return@Column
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
                        schedules = activeSchedules,
                        allowedClasses = allowedClasses,
                        allowedSubjects = allowedSubjects,
                        isPrincipalOrAdmin = isPrincipalOrAdmin || hasSchoolWideAcademicAccess,
                        onOpenStudentProfile = { sid ->
                            focusedStudentId = sid
                            activeTab = CompetencyHubTab.REPORT_CARD
                        }
                    )

                    CompetencyHubTab.ORAL -> OralLanguageActivityEntryPanel(
                        modeFamily = "ORAL",
                        hasSchoolWideAccess = hasSchoolWideAcademicAccess,
                        resolvedAccess = resolvedAccess,
                        allowedClasses = allowedClasses,
                        allowedSubjects = allowedSubjects,
                        allStudents = scopedStudents,
                        masterItems = activeMasterItems,
                        existingAssessments = scopedAssessments,
                        actorUid = actorUid,
                        actorName = actorName,
                        onSaveAssessment = onSaveAssessment,
                        onShowMessage = ::showSnack,
                        canWhatsAppStudent = canWhatsAppStudent,
                        schoolNameHi = schoolNameHi
                    )

                    CompetencyHubTab.WRITTEN -> WrittenTestAssessmentPanel(
                        hasSchoolWideAccess = hasSchoolWideAcademicAccess,
                        resolvedAccess = resolvedAccess,
                        allowedClasses = allowedClasses,
                        allowedSubjects = allowedSubjects,
                        allStudents = scopedStudents,
                        masterItems = activeMasterItems,
                        writtenTests = scopedWrittenTests,
                        actorUid = actorUid,
                        actorName = actorName,
                        onSaveWrittenTest = onSaveWrittenTest,
                        onCopyWrittenTestSetup = onCopyWrittenTestSetup,
                        canDeleteExam = canDeleteCompetency,
                        isSuperAdmin = isSuperAdminActor,
                        archivedWrittenTests = archivedWrittenTests,
                        onRequestDeleteWrittenTest = { wt ->
                            pendingDelete = PendingCompDeleteTarget.Written(
                                test = wt,
                                deleteTarget = SafeExamDeleteTarget(
                                    id = wt.id,
                                    moduleKey = AppModuleKey.COMPETENCY,
                                    collectionName = "competency_written_tests",
                                    title = wt.testName,
                                    subtitle = "कक्षा ${wt.className}-${wt.section} • ${wt.subjectName}",
                                    questionOrLoCount = wt.questions.size,
                                    isCurrentlyArchived = wt.isDeleted
                                )
                            )
                        },
                        onRestoreWrittenTest = { wt -> onRestoreWrittenTest(wt) {} },
                        onRequestPermanentDeleteWrittenTest = { wt ->
                            pendingDelete = PendingCompDeleteTarget.Written(
                                test = wt,
                                deleteTarget = SafeExamDeleteTarget(
                                    id = wt.id,
                                    moduleKey = AppModuleKey.COMPETENCY,
                                    collectionName = "competency_written_tests",
                                    title = wt.testName,
                                    subtitle = "कक्षा ${wt.className}-${wt.section} • ${wt.subjectName}",
                                    questionOrLoCount = wt.questions.size,
                                    isCurrentlyArchived = true
                                )
                            )
                        },
                        canWhatsAppStudent = canWhatsAppStudent,
                        schoolNameHi = schoolNameHi,
                        onShowMessage = ::showSnack
                    )

                    CompetencyHubTab.LANGUAGE -> OralLanguageActivityEntryPanel(
                        modeFamily = "LANGUAGE",
                        hasSchoolWideAccess = hasSchoolWideAcademicAccess,
                        resolvedAccess = resolvedAccess,
                        allowedClasses = allowedClasses,
                        allowedSubjects = allowedSubjects.filter {
                            it.equals("English", true) || it.equals("Hindi", true) || it.equals("Sanskrit", true)
                        }.ifEmpty { allowedSubjects },
                        allStudents = scopedStudents,
                        masterItems = activeMasterItems,
                        existingAssessments = scopedAssessments,
                        actorUid = actorUid,
                        actorName = actorName,
                        onSaveAssessment = onSaveAssessment,
                        onShowMessage = ::showSnack,
                        canWhatsAppStudent = canWhatsAppStudent,
                        schoolNameHi = schoolNameHi
                    )

                    CompetencyHubTab.ACTIVITY -> OralLanguageActivityEntryPanel(
                        modeFamily = "ACTIVITY",
                        hasSchoolWideAccess = hasSchoolWideAcademicAccess,
                        resolvedAccess = resolvedAccess,
                        allowedClasses = allowedClasses,
                        allowedSubjects = allowedSubjects,
                        allStudents = scopedStudents,
                        masterItems = activeMasterItems,
                        existingAssessments = scopedAssessments,
                        actorUid = actorUid,
                        actorName = actorName,
                        onSaveAssessment = onSaveAssessment,
                        onShowMessage = ::showSnack,
                        canWhatsAppStudent = canWhatsAppStudent,
                        schoolNameHi = schoolNameHi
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
                        allowedClasses = allowedClasses,
                        allowedSubjects = allowedSubjects,
                        remedialPlans = scopedRemedialPlans,
                        actorUid = actorUid,
                        actorName = actorName,
                        onSaveRemedialPlan = onSaveRemedialPlan
                    )

                    CompetencyHubTab.REPORTS -> CompetencyReportsExportPanel(
                        schoolNameHi = schoolNameHi,
                        hasSchoolWideAccess = hasSchoolWideAcademicAccess,
                        resolvedAccess = resolvedAccess,
                        allowedClasses = allowedClasses,
                        allStudents = scopedStudents,
                        masterItems = activeMasterItems,
                        schedules = activeSchedules,
                        assessments = scopedAssessments,
                        writtenTests = scopedWrittenTests,
                        remedialPlans = scopedRemedialPlans,
                        onSavePdfArtifact = onSavePdfArtifact,
                        onShowMessage = ::showSnack
                    )

                    CompetencyHubTab.MASTER -> CompetencyMasterAndCalendarPanel(
                        masterItems = activeMasterItems,
                        schedules = activeSchedules,
                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                        onSeedDefaultFramework = onSeedDefaultFramework,
                        onSaveMasterItem = onSaveMasterItem,
                        onDeleteMasterItem = onDeleteMasterItem,
                        onSaveSchedule = onSaveSchedule,
                        onDeleteSchedule = onDeleteSchedule,
                        canDeleteMasterOrSchedule = canDeleteCompetency,
                        isSuperAdmin = isSuperAdminActor,
                        archivedMasterItems = archivedMasterItems,
                        archivedSchedules = archivedSchedules,
                        onRequestDeleteMasterItem = { item ->
                            pendingDelete = PendingCompDeleteTarget.Master(
                                item = item,
                                deleteTarget = SafeExamDeleteTarget(
                                    id = item.id,
                                    moduleKey = AppModuleKey.COMPETENCY,
                                    collectionName = "competency_master_items",
                                    title = item.displayTitle,
                                    subtitle = "${item.subjectName} • कक्षाएँ: ${item.classRange.joinToString(",")}",
                                    isCurrentlyArchived = item.isDeleted
                                )
                            )
                        },
                        onRestoreMasterItem = { item -> onRestoreMasterItem(item) {} },
                        onRequestPermanentDeleteMasterItem = { item ->
                            pendingDelete = PendingCompDeleteTarget.Master(
                                item = item,
                                deleteTarget = SafeExamDeleteTarget(
                                    id = item.id,
                                    moduleKey = AppModuleKey.COMPETENCY,
                                    collectionName = "competency_master_items",
                                    title = item.displayTitle,
                                    subtitle = "${item.subjectName} • कक्षाएँ: ${item.classRange.joinToString(",")}",
                                    isCurrentlyArchived = true
                                )
                            )
                        },
                        onRequestDeleteSchedule = { sc ->
                            pendingDelete = PendingCompDeleteTarget.Schedule(
                                schedule = sc,
                                deleteTarget = SafeExamDeleteTarget(
                                    id = sc.id,
                                    moduleKey = AppModuleKey.COMPETENCY,
                                    collectionName = "competency_assessment_schedules",
                                    title = sc.title,
                                    subtitle = "${sc.frequencyEnum.labelHi} • ${sc.subjectName}",
                                    isCurrentlyArchived = sc.isDeleted
                                )
                            )
                        },
                        onRestoreSchedule = { sc -> onRestoreSchedule(sc) {} },
                        onRequestPermanentDeleteSchedule = { sc ->
                            pendingDelete = PendingCompDeleteTarget.Schedule(
                                schedule = sc,
                                deleteTarget = SafeExamDeleteTarget(
                                    id = sc.id,
                                    moduleKey = AppModuleKey.COMPETENCY,
                                    collectionName = "competency_assessment_schedules",
                                    title = sc.title,
                                    subtitle = "${sc.frequencyEnum.labelHi} • ${sc.subjectName}",
                                    isCurrentlyArchived = true
                                )
                            )
                        }
                    )
                }
            }
        }
    }

    pendingDelete?.let { current ->
        ExamDeleteConfirmationDialog(
            target = current.deleteTarget,
            isLoadingMarksCount = isLoadingDeleteCount,
            isSuperAdmin = isSuperAdminActor,
            isBusy = isBusy,
            onDismiss = { pendingDelete = null },
            onConfirmSoftArchive = { reason ->
                val done: (Boolean) -> Unit = { ok -> if (ok) pendingDelete = null }
                when (current) {
                    is PendingCompDeleteTarget.Written -> onArchiveWrittenTest(current.test, reason, done)
                    is PendingCompDeleteTarget.Master -> onArchiveMasterItem(current.item, reason, done)
                    is PendingCompDeleteTarget.Schedule -> onArchiveSchedule(current.schedule, reason, done)
                }
            },
            onConfirmPermanentDelete = { reason ->
                val done: (Boolean) -> Unit = { ok -> if (ok) pendingDelete = null }
                when (current) {
                    is PendingCompDeleteTarget.Written -> onPermanentDeleteWrittenTest(current.test, reason, done)
                    is PendingCompDeleteTarget.Master -> onPermanentDeleteMasterItem(current.item, reason, done)
                    is PendingCompDeleteTarget.Schedule -> onPermanentDeleteSchedule(current.schedule, reason, done)
                }
            }
        )
    }
}
