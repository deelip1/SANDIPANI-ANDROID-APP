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
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.graphics.Color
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
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.EffectivePermissions
import com.example.data.model.PRATIBHA_PARV_CLASSES
import com.example.data.model.PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvGradeBand
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvQuestionSupportNote
import com.example.data.model.PratibhaParvRemedialPlan
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSheetStatus
import com.example.data.model.PratibhaParvSnapshot
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.PratibhaParvTopWeakQuestionRow
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.UserPermissionOverrideDoc
import com.example.ui.components.ExamClassSubjectSectionBar
import com.example.ui.components.ExamDeleteConfirmationDialog
import com.example.ui.components.ExamSectionTabItem
import com.example.ui.components.TeacherZeroExamAllocationsEmptyCard
import com.example.ui.components.UnsavedExamMarksConfirmationDialog
import com.example.ui.components.ZoomableContainer
import com.example.util.ExamClassSubjectGroup
import com.example.util.ExamDeletePermissionHelper
import com.example.util.ExamSectionCopyEngine
import com.example.util.ExamTeacherAccessResolver
import com.example.util.ExportedArtifact
import com.example.util.PratibhaPaperAiUiState
import com.example.util.PratibhaParvAnalyticsEngine
import com.example.util.SafeExamDeleteTarget
import com.example.util.SectionCopyDirection
import com.example.util.SectionCopyMode
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot
import com.example.util.UnifiedTeacherRecord
import java.util.Locale

enum class PratibhaParvTab(val labelHi: String, val icon: ImageVector, val testTag: String) {
    DASHBOARD("डैशबोर्ड", Icons.Default.Dashboard, "pp_tab_dashboard"),
    CONFIG("परीक्षा एवं प्रश्नपत्र", Icons.Default.Tune, "pp_tab_config"),
    MARKS("अंक पत्रक", Icons.Default.EditNote, "pp_tab_marks"),
    ANALYSIS("प्रश्न एवं LO", Icons.Default.Analytics, "pp_tab_analysis"),
    SUMMARY_SHEET2("सारांश शीट 2", Icons.Default.Assessment, "pp_tab_summary"),
    PRAPATRA_1("प्रपत्र-1 (6–8)", Icons.Default.TableChart, "pp_tab_prapatra1"),
    PRAPATRA_2("प्रपत्र-2 (सारांश)", Icons.Default.Assessment, "pp_tab_prapatra2"),
    PRAPATRA_3("प्रपत्र-3 (प्रश्न/LO)", Icons.Default.Analytics, "pp_tab_prapatra3"),
    SCHOOL_GRADE_SUMMARY("ग्रेड सारांश (4–8)", Icons.Default.Assessment, "pp_tab_school_grade_summary"),
    REMEDIAL("उपचारात्मक", Icons.Default.Healing, "pp_tab_remedial"),
    REPORTS("रिपोर्ट्स व PDF", Icons.Default.PictureAsPdf, "pp_tab_reports")
}

/**
 * Complete Pratibha Parv 2026 Hub Screen:
 * "प्रतिभा पर्व – अर्धवार्षिक परीक्षा एवं विद्यार्थीवार प्रश्नवार विश्लेषण"
 *
 * Enforces unified multi-section RBAC via ExamTeacherAccessResolver:
 * - Super Admin, Principal, Vice Principal & ALL_CLASSES_SUBJECTS overrides: school-wide Classes 3–8 access.
 * - Multi-section Subject Teacher: accesses, enters/edits marks, and copies/imports setup across ALL unique
 *   (Class, Section, Subject) allocations—not just their homeroom Class Teacher section.
 * - Class Teacher: consolidated homeroom report read access preserved, while editing stays mapped to taught subjects.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PratibhaParvHubScreen(
    schoolNameHi: String,
    academicSession: String,
    udiseCode: String = "23220413604",
    clusterName: String = "",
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
    onBack: () -> Unit,
    permissions: EffectivePermissions = EffectivePermissions.from(SchoolSettings(), effectiveRole),
    settings: SchoolSettings = SchoolSettings(),
    currentTeacherIdentity: TeacherIdentitySnapshot = TeacherIdentitySnapshot(
        authUid = actorUid
    ),
    classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
    ownUserPermissionOverride: UserPermissionOverrideDoc? = null,
    staffProfile: StaffProfile? = null,
    resolvedAcademicDataScope: AcademicDataScopeOverride? = null,
    onCopyExamSetup: (
        activeExam: PratibhaParvExam,
        targetOrSourceSections: List<String>,
        mode: SectionCopyMode,
        direction: SectionCopyDirection,
        allExams: List<PratibhaParvExam>,
        allSheets: List<PratibhaParvSheet>,
        onCompleted: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    snapshots: List<PratibhaParvSnapshot> = emptyList(),
    onSaveSnapshot: (PratibhaParvSnapshot) -> Unit = {},
    onDeleteSnapshot: (String) -> Unit = {},
    onImportBlueprintFile: (rawContent: String, expectedClass: String, expectedSubject: String, fileName: String) -> Unit = { _, _, _, _ -> },
    onRunOnDeviceOcr: (imageUris: List<Uri>, expectedClass: String, expectedSubject: String) -> Unit = { _, _, _ -> },
    onImportLoMasterFile: (rawContent: String, defaultClass: String, defaultSubject: String) -> Unit = { _, _, _ -> },
    warningMessage: String? = null,
    actorEmail: String = "",
    rawRole: String = "",
    onCountMarksForExam: suspend (String) -> Pair<Int, Boolean> = { 0 to false },
    onArchiveExam: (PratibhaParvExam, String, (Boolean) -> Unit) -> Unit = { ex, _, cb -> onDeleteExam(ex.id); cb(true) },
    onRestoreExam: (PratibhaParvExam, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onPermanentDeleteExam: (PratibhaParvExam, String, (Boolean) -> Unit) -> Unit = { ex, _, cb -> onDeleteExam(ex.id); cb(true) }
) {
    val resolvedAccess = remember(
        effectiveRole, permissions, settings, currentTeacherIdentity,
        teacherSubjectMappings, classTeacherAssignments, teacherAccessScope,
        ownUserPermissionOverride, staffProfile, resolvedAcademicDataScope
    ) {
        ExamTeacherAccessResolver.resolve(
            module = AppModuleKey.PRATIBHA_PARV,
            effectiveRole = effectiveRole,
            permissions = permissions,
            settings = settings,
            identity = currentTeacherIdentity,
            teacherSubjectMappings = teacherSubjectMappings,
            classTeacherAssignments = classTeacherAssignments,
            teacherClassAccessScope = teacherAccessScope,
            ownOverride = ownUserPermissionOverride,
            staffProfile = staffProfile,
            resolvedAcademicDataScope = resolvedAcademicDataScope,
            allowedClassesFilter = PRATIBHA_PARV_CLASSES.toSet()
        )
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val schoolWideMode = resolvedAccess.hasSchoolWideAccess
    var activeTab by remember(schoolWideMode) {
        mutableStateOf(if (schoolWideMode || isPrincipalOrAdmin) PratibhaParvTab.DASHBOARD else PratibhaParvTab.MARKS)
    }
    var selectedExamId by remember { mutableStateOf<String?>(null) }
    var isCombinedAllSections by remember { mutableStateOf(false) }
    var prefillRemedialRow by remember { mutableStateOf<PratibhaParvTopWeakQuestionRow?>(null) }
    var showAiScannerDialog by remember { mutableStateOf(false) }
    var pendingImportExamId by remember { mutableStateOf<String?>(null) }
    var pendingEditExamId by remember { mutableStateOf<String?>(null) }
    var localCreatedDraftExams by remember { mutableStateOf<List<PratibhaParvExam>>(emptyList()) }

    val canDeletePratibhaExam = remember(
        effectiveRole, rawRole, actorEmail, permissions, settings,
        ownUserPermissionOverride, staffProfile, actorUid
    ) {
        ExamDeletePermissionHelper.canDeleteOrArchiveExam(
            module = AppModuleKey.PRATIBHA_PARV,
            effectiveRole = effectiveRole,
            rawRole = rawRole,
            actorEmail = actorEmail,
            permissions = permissions,
            settings = settings,
            ownOverride = ownUserPermissionOverride,
            staffProfile = staffProfile,
            userUid = actorUid
        )
    }
    val isSuperAdminActor = remember(isSuperAdmin, effectiveRole, rawRole, actorEmail, permissions) {
        isSuperAdmin || ExamDeletePermissionHelper.isSuperAdminActor(effectiveRole, rawRole, actorEmail, permissions)
    }
    var pendingDeleteExamPair by remember { mutableStateOf<Pair<PratibhaParvExam, SafeExamDeleteTarget>?>(null) }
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

    // Unsaved changes guard state
    var hasUnsavedMarks by remember { mutableStateOf(false) }
    var flushUnsavedMarksLambda by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingSwitchLabel by remember { mutableStateOf("") }
    var pendingSwitchAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun requestSafeSwitch(targetLabel: String, action: () -> Unit) {
        if (activeTab == PratibhaParvTab.MARKS && hasUnsavedMarks) {
            pendingSwitchLabel = targetLabel
            pendingSwitchAction = action
        } else {
            action()
        }
    }

    BackHandler {
        requestSafeSwitch("मुख्य स्क्रीन") { onBack() }
    }

    var activeSnackbarTone by remember { mutableStateOf(0) } // 0=info/success, 1=warning, 2=error
    LaunchedEffect(statusMessage, warningMessage, errorMessage) {
        val msg = when {
            !errorMessage.isNullOrBlank() -> {
                activeSnackbarTone = 2
                errorMessage
            }
            !warningMessage.isNullOrBlank() -> {
                activeSnackbarTone = 1
                warningMessage
            }
            !statusMessage.isNullOrBlank() -> {
                activeSnackbarTone = 0
                statusMessage
            }
            else -> null
        }
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(
                message = msg,
                duration = if (activeSnackbarTone > 0) SnackbarDuration.Long else SnackbarDuration.Short
            )
            onClearFeedback()
        }
    }

    val class3To8Students = remember(allStudents) {
        allStudents.filter { it.className.trim() in PRATIBHA_PARV_CLASSES }
    }

    val activeExams = remember(exams) { exams.filter { !it.isDeleted } }
    val archivedScopedExams = remember(exams, resolvedAccess) {
        exams.filter { ex ->
            ex.isDeleted && (resolvedAccess.hasSchoolWideAccess ||
                resolvedAccess.canViewEntry(ex.className, ex.section, ex.subjectName))
        }
    }

    // Merge persisted active exams with virtual draft entries for any allocated Class-Section-Subject so multi-section teachers
    // immediately see ALL their assigned sections even before an exam master doc is initialized for every section.
    val consolidatedExamPool = remember(activeExams, exams, localCreatedDraftExams, resolvedAccess, academicSession, actorUid, actorName) {
        val base = activeExams.toMutableList()
        localCreatedDraftExams.forEach { localEx ->
            val alreadyExists = base.any { ex ->
                ex.id == localEx.id || (
                    ex.examYear == localEx.examYear &&
                        ex.className.trim().equals(localEx.className.trim(), ignoreCase = true) &&
                        ex.section.trim().ifBlank { "A" }.equals(localEx.section.trim().ifBlank { "A" }, ignoreCase = true) &&
                        ExamTeacherAccessResolver.subjectsMatch(ex.subjectName, localEx.subjectName)
                    )
            }
            if (!alreadyExists) {
                base += localEx
            }
        }
        if (!resolvedAccess.hasSchoolWideAccess) {
            val defaultYear = activeExams.firstOrNull()?.examYear ?: exams.firstOrNull()?.examYear ?: 2026
            val defaultSession = academicSession.ifBlank { "2026-27" }
            resolvedAccess.allocations.forEach { alloc ->
                val exists = exams.any { ex ->
                    ex.className.trim().equals(alloc.className, ignoreCase = true) &&
                        ex.section.trim().ifBlank { "A" }.equals(alloc.section, ignoreCase = true) &&
                        ExamTeacherAccessResolver.subjectsMatch(ex.subjectName, alloc.subjectName)
                }
                if (!exists) {
                    val draftId = ExamSectionCopyEngine.buildCopiedPratibhaExamId(
                        examYear = defaultYear,
                        className = alloc.className,
                        targetSection = alloc.section,
                        subjectName = alloc.subjectName
                    )
                    base += PratibhaParvExam(
                        id = draftId,
                        academicSession = defaultSession,
                        examYear = defaultYear,
                        examName = "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)",
                        className = alloc.className,
                        section = alloc.section,
                        subjectName = alloc.subjectName,
                        teacherUid = actorUid,
                        teacherName = actorName,
                        questions = PratibhaParvQuestionItem.default26Questions(),
                        gradeBands = PratibhaParvGradeBand.default60MarkBands(),
                        createdByUid = actorUid
                    )
                }
            }
        }
        base.sortedWith(
            compareByDescending<PratibhaParvExam> { it.examYear }
                .thenBy { it.className.filter(Char::isDigit).toIntOrNull() ?: 99 }
                .thenBy { it.subjectName.lowercase(Locale.ROOT) }
                .thenBy { it.section }
        )
    }

    val scopedExams = remember(consolidatedExamPool, resolvedAccess) {
        if (resolvedAccess.hasSchoolWideAccess) {
            consolidatedExamPool
        } else {
            consolidatedExamPool.filter { ex ->
                resolvedAccess.canViewEntry(ex.className, ex.section, ex.subjectName)
            }
        }
    }

    val scopedSheets = remember(sheets, scopedExams, resolvedAccess) {
        if (resolvedAccess.hasSchoolWideAccess) sheets
        else {
            sheets.filter { sh ->
                resolvedAccess.canViewEntry(sh.className, sh.section, sh.subjectName) ||
                    scopedExams.any { it.id == sh.examId }
            }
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
        else scopedSheets.firstOrNull {
            it.examId == selectedExam.id || (
                it.className.trim().equals(selectedExam.className.trim(), ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(selectedExam.section.trim().ifBlank { "A" }, ignoreCase = true) &&
                    ExamTeacherAccessResolver.subjectsMatch(it.subjectName, selectedExam.subjectName) &&
                    it.examYear == selectedExam.examYear
                )
        }
    }
    val selectedRoster = remember(class3To8Students, selectedExam) {
        if (selectedExam == null) emptyList()
        else class3To8Students.filter {
            it.className.trim().equals(selectedExam.className.trim(), ignoreCase = true) &&
                it.section.trim().ifBlank { "A" }.equals(selectedExam.section.trim().ifBlank { "A" }, ignoreCase = true)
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

    // Build Class + Subject groups & horizontal section pills with live entered/total progress badges
    val normalizedSections = remember(sections, class3To8Students, scopedExams) {
        (sections + class3To8Students.map { it.section.ifBlank { "A" } } + scopedExams.map { it.section })
            .map { it.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }
            .distinct()
            .sorted()
            .ifEmpty { listOf("A", "B", "C") }
    }

    val examGroups = remember(resolvedAccess, scopedExams, normalizedSections) {
        val baseGroups = resolvedAccess.buildGroupedClassSubjects(
            defaultSubjectsByClass = PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS,
            availableAllClasses = PRATIBHA_PARV_CLASSES,
            availableSections = normalizedSections
        ).toMutableList()
        // Add any existing scoped exam class+subject pairs not covered above (e.g., homeroom reports or custom subjects)
        scopedExams.forEach { ex ->
            val canon = ExamTeacherAccessResolver.canonicalSubjectKey(ex.subjectName)
            val idx = baseGroups.indexOfFirst {
                it.className.equals(ex.className.trim(), ignoreCase = true) &&
                    it.canonicalSubjectKey.equals(canon, ignoreCase = true)
            }
            val cleanSec = ex.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)
            if (idx < 0) {
                baseGroups += ExamClassSubjectGroup(
                    className = ex.className.trim(),
                    subjectName = ex.subjectName,
                    canonicalSubjectKey = canon,
                    sections = listOf(cleanSec),
                    isAssignedViaMapping = resolvedAccess.canEditMarksOrSetup(ex.className, cleanSec, ex.subjectName)
                )
            } else if (cleanSec !in baseGroups[idx].sections) {
                baseGroups[idx] = baseGroups[idx].copy(
                    sections = (baseGroups[idx].sections + cleanSec).distinct().sorted()
                )
            }
        }
        baseGroups.sortedWith(
            compareBy<ExamClassSubjectGroup>(
                { it.className.filter(Char::isDigit).toIntOrNull() ?: 99 },
                { it.subjectName.lowercase(Locale.ROOT) }
            )
        )
    }

    val selectedGroup = remember(examGroups, selectedExam) {
        val ex = selectedExam ?: return@remember examGroups.firstOrNull()
        val canon = ExamTeacherAccessResolver.canonicalSubjectKey(ex.subjectName)
        examGroups.firstOrNull {
            it.className.equals(ex.className.trim(), ignoreCase = true) &&
                it.canonicalSubjectKey.equals(canon, ignoreCase = true)
        } ?: examGroups.firstOrNull()
    }

    val sectionTabsForSelectedGroup = remember(selectedGroup, scopedExams, scopedSheets, class3To8Students) {
        val grp = selectedGroup ?: return@remember emptyList()
        grp.sections.map { sec ->
            val secExam = scopedExams.firstOrNull {
                it.className.trim().equals(grp.className, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true) &&
                    ExamTeacherAccessResolver.subjectsMatch(it.subjectName, grp.subjectName)
            }
            val secSheet = scopedSheets.firstOrNull {
                it.examId == secExam?.id || (
                    it.className.trim().equals(grp.className, ignoreCase = true) &&
                        it.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true) &&
                        ExamTeacherAccessResolver.subjectsMatch(it.subjectName, grp.subjectName)
                    )
            }
            val totalStudents = class3To8Students.count {
                it.className.trim().equals(grp.className, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true)
            }
            val enteredCount = secSheet?.studentEntries?.count { (_, e) ->
                e.absent || e.questionMarks.values.any { v -> v.isNotBlank() }
            } ?: 0
            val statusStr = secSheet?.statusEnum?.name ?: "DRAFT"
            val locked = secSheet?.isEditableByTeacher == false || secExam?.statusEnum == com.example.data.model.PratibhaParvExamStatus.LOCKED
            ExamSectionTabItem(
                section = sec,
                enteredCount = enteredCount,
                totalCount = totalStudents,
                statusLabel = statusStr,
                isLocked = locked
            )
        }
    }

    // Multi-section teachers can edit ALL sections they teach regardless of who initialized the exam doc,
    // subject only to sheet draft/returned status (unless school-wide admin).
    val canEditSelectedSheet = remember(selectedExam, selectedSheet, resolvedAccess, isSuperAdmin) {
        if (selectedExam == null) false
        else if (resolvedAccess.hasSchoolWideAccess || isSuperAdmin) {
            selectedSheet == null || selectedSheet.isEditableByTeacher || resolvedAccess.canManage || isSuperAdmin
        } else {
            val statusEditable = selectedSheet == null || selectedSheet.isEditableByTeacher
            statusEditable && resolvedAccess.canEditMarksOrSetup(
                className = selectedExam.className,
                section = selectedExam.section,
                subjectName = selectedExam.subjectName
            )
        }
    }

    var showTopMenuOnMarks by remember { mutableStateOf(true) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                val container = when (activeSnackbarTone) {
                    2 -> MaterialTheme.colorScheme.error
                    1 -> Color(0xFFB45309)
                    else -> Color(0xFF166534)
                }
                Snackbar(
                    snackbarData = data,
                    containerColor = container,
                    contentColor = Color.White
                )
            }
        },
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
                    IconButton(
                        onClick = { requestSafeSwitch("मुख्य स्क्रीन") { onBack() } },
                        modifier = Modifier.testTag("pratibha_back_btn")
                    ) {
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
                                text = if (showTopMenuOnMarks) "मेनू छुपाएँ" else "टैब/सेक्शन चुनें",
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

            if (resolvedAccess.hasZeroAllocationsForRestrictedTeacher) {
                TeacherZeroExamAllocationsEmptyCard(
                    moduleTitleHi = "प्रतिभा पर्व (कक्षा 3–8)",
                    teacherName = actorName,
                    onBack = onBack
                )
                return@Column
            }

            val showHeaderStrips = (activeTab != PratibhaParvTab.MARKS || showTopMenuOnMarks) && !isKeyboardOpen
            if (showHeaderStrips) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(PratibhaParvTab.entries) { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = {
                                requestSafeSwitch(tab.labelHi) {
                                    activeTab = tab
                                    if (tab != PratibhaParvTab.REPORTS && tab != PratibhaParvTab.DASHBOARD) {
                                        isCombinedAllSections = false
                                    }
                                    if (tab == PratibhaParvTab.MARKS) {
                                        showTopMenuOnMarks = false
                                    }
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

                // Multi-Section Grouped Class+Subject Dropdown + Section Tab Pills with Live entered/total counts
                if (activeTab != PratibhaParvTab.CONFIG &&
                    activeTab != PratibhaParvTab.PRAPATRA_1 &&
                    activeTab != PratibhaParvTab.PRAPATRA_2 &&
                    activeTab != PratibhaParvTab.PRAPATRA_3 &&
                    examGroups.isNotEmpty()
                ) {
                    val supportsCombinedHere = (activeTab == PratibhaParvTab.REPORTS || activeTab == PratibhaParvTab.DASHBOARD) &&
                        sectionTabsForSelectedGroup.size >= 2
                    ExamClassSubjectSectionBar(
                        groups = examGroups,
                        selectedGroup = selectedGroup,
                        onSelectGroup = { newGroup ->
                            requestSafeSwitch(newGroup.displayTitle) {
                                isCombinedAllSections = false
                                val targetExam = scopedExams.firstOrNull {
                                    it.className.trim().equals(newGroup.className, ignoreCase = true) &&
                                        ExamTeacherAccessResolver.subjectsMatch(it.subjectName, newGroup.subjectName)
                                }
                                if (targetExam != null) {
                                    selectedExamId = targetExam.id
                                }
                            }
                        },
                        sectionTabs = sectionTabsForSelectedGroup,
                        selectedSection = selectedExam?.section.orEmpty(),
                        isCombinedAllSectionsSelected = isCombinedAllSections && supportsCombinedHere,
                        showCombinedOption = supportsCombinedHere,
                        onSelectSection = { targetSec ->
                            val grp = selectedGroup ?: return@ExamClassSubjectSectionBar
                            requestSafeSwitch("कक्षा ${grp.className}-$targetSec") {
                                isCombinedAllSections = false
                                val targetExam = scopedExams.firstOrNull {
                                    it.className.trim().equals(grp.className, ignoreCase = true) &&
                                        it.section.trim().ifBlank { "A" }.equals(targetSec, ignoreCase = true) &&
                                        ExamTeacherAccessResolver.subjectsMatch(it.subjectName, grp.subjectName)
                                }
                                if (targetExam != null) {
                                    selectedExamId = targetExam.id
                                    if (activeTab == PratibhaParvTab.MARKS) {
                                        showTopMenuOnMarks = false
                                    }
                                }
                            }
                        },
                        onSelectCombinedAllSections = {
                            isCombinedAllSections = true
                        },
                        headerTitleHi = "प्रतिभा पर्व • कक्षा, विषय व सेक्शन चयन",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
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
                            onShowMessage = onShowMessage,
                            multiSectionHighlightClass = selectedGroup?.className.orEmpty(),
                            multiSectionHighlightSubject = selectedGroup?.subjectName.orEmpty(),
                            multiSectionCombinedSections = selectedGroup?.sections.orEmpty()
                        )
                    }
                }

                PratibhaParvTab.CONFIG -> {
                    PratibhaParvExamAndQuestionPaperPanel(
                        academicSession = academicSession,
                        isPrincipalOrAdmin = schoolWideMode || isPrincipalOrAdmin,
                        isSuperAdmin = isSuperAdminActor,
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
                        },
                        resolvedAccess = resolvedAccess,
                        allSheets = scopedSheets,
                        onCopyExamSetup = { activeEx, chosenSecs, mode, dir, onDone ->
                            onCopyExamSetup(activeEx, chosenSecs, mode, dir, activeExams, sheets, onDone)
                        },
                        pendingImportExamId = pendingImportExamId,
                        onConsumePendingImport = { pendingImportExamId = null },
                        pendingEditExamId = pendingEditExamId,
                        onConsumePendingEdit = { pendingEditExamId = null },
                        canDeleteExam = canDeletePratibhaExam,
                        archivedExams = archivedScopedExams,
                        onRequestDeleteExam = { exam ->
                            pendingDeleteExamPair = exam to SafeExamDeleteTarget(
                                id = exam.id,
                                moduleKey = AppModuleKey.PRATIBHA_PARV,
                                collectionName = "pratibha_parv_exams",
                                title = "कक्षा ${exam.className}-${exam.section} • ${exam.subjectName}",
                                subtitle = "${exam.examName} (${exam.examYear})",
                                questionOrLoCount = exam.effectiveQuestions.count { it.hasMappedLo },
                                isCurrentlyArchived = exam.isDeleted
                            )
                        },
                        onRestoreExam = { exam ->
                            onRestoreExam(exam) {}
                        },
                        onRequestPermanentDeleteExam = { exam ->
                            pendingDeleteExamPair = exam to SafeExamDeleteTarget(
                                id = exam.id,
                                moduleKey = AppModuleKey.PRATIBHA_PARV,
                                collectionName = "pratibha_parv_exams",
                                title = "कक्षा ${exam.className}-${exam.section} • ${exam.subjectName}",
                                subtitle = "${exam.examName} (${exam.examYear})",
                                questionOrLoCount = exam.effectiveQuestions.count { it.hasMappedLo },
                                isCurrentlyArchived = true
                            )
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
                        onShowMessage = onShowMessage,
                        onDirtyStateChanged = { dirty, saveLambda ->
                            hasUnsavedMarks = dirty
                            flushUnsavedMarksLambda = saveLambda
                        },
                        canWhatsAppStudent = { stu ->
                            com.example.util.StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                                student = stu,
                                permissions = permissions,
                                teacherClassAccessScope = teacherAccessScope,
                                examAccess = resolvedAccess,
                                resolvedAcademicDataScope = resolvedAcademicDataScope
                            )
                        },
                        schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI }
                    )
                }

                PratibhaParvTab.ANALYSIS -> {
                    val canManageSelectedLo = selectedExam != null &&
                        (schoolWideMode || resolvedAccess.canEditMarksOrSetup(
                            selectedExam.className,
                            selectedExam.section,
                            selectedExam.subjectName
                        ))
                    val availSecsForCopy = remember(selectedExam, resolvedAccess, normalizedSections) {
                        if (selectedExam == null) emptyList()
                        else if (resolvedAccess.hasSchoolWideAccess) normalizedSections
                        else resolvedAccess.sectionsForClassAndSubject(selectedExam.className, selectedExam.subjectName)
                    }
                    PratibhaParvQuestionAndLoAnalysisPanel(
                        exam = selectedExam,
                        analysis = selectedAnalysis,
                        learningOutcomes = learningOutcomes,
                        canManageLo = canManageSelectedLo,
                        isPrincipalOrAdmin = schoolWideMode || isPrincipalOrAdmin,
                        onOpenAiPaperScanner = {
                            onClearAiScanState()
                            showAiScannerDialog = true
                        },
                        onSaveLo = onSaveLo,
                        onDeleteLo = onDeleteLo,
                        availableSectionsForClassSubject = availSecsForCopy,
                        allExams = activeExams,
                        allSheets = sheets,
                        allowedTargetSections = if (resolvedAccess.hasSchoolWideAccess) null else availSecsForCopy.toSet(),
                        onCopySetupAcrossSections = { srcEx, chosenSecs, mode, dir, onDone ->
                            onCopyExamSetup(srcEx, chosenSecs, mode, dir, activeExams, sheets, onDone)
                        }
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
                            canEditNotes = canEditSelectedSheet || schoolWideMode || isPrincipalOrAdmin,
                            isPrincipalOrAdmin = schoolWideMode || isPrincipalOrAdmin,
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

                PratibhaParvTab.PRAPATRA_1 -> {
                    ZoomableContainer(
                        testTagPrefix = "pratibha_prapatra1_zoom",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        PratibhaParvPrapatra1Panel(
                            schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                            defaultAcademicSession = academicSession.ifBlank { "2026-27" },
                            udiseCode = udiseCode.ifBlank { "23220413604" },
                            settings = settings,
                            allStudents = allStudents,
                            exams = scopedExams,
                            sheets = scopedSheets,
                            teacherMappings = teacherSubjectMappings,
                            resolvedAccess = resolvedAccess,
                            onSavePdfArtifact = onSavePdfArtifact,
                            onShowMessage = onShowMessage,
                            onJumpToMarksEntry = { targetCls, targetSec, subjectLabel, explicitExamId ->
                                val cleanSec = targetSec.trim().ifBlank { "A" }
                                val matched = scopedExams.firstOrNull { ex ->
                                    (explicitExamId != null && ex.id == explicitExamId) || (
                                        ex.className.trim().equals(targetCls.trim(), ignoreCase = true) &&
                                            ex.section.trim().ifBlank { "A" }.equals(cleanSec, ignoreCase = true) &&
                                            ExamTeacherAccessResolver.subjectsMatch(ex.subjectName, subjectLabel)
                                        )
                                }
                                if (matched != null) {
                                    selectedExamId = matched.id
                                    activeTab = PratibhaParvTab.MARKS
                                    showTopMenuOnMarks = false
                                } else if (resolvedAccess.hasSchoolWideAccess ||
                                    resolvedAccess.canEditMarksOrSetup(targetCls, cleanSec, subjectLabel)
                                ) {
                                    val defaultYear = exams.firstOrNull()?.examYear ?: 2026
                                    val defaultSubjectFull = PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS[targetCls.trim()]
                                        ?.firstOrNull { ExamTeacherAccessResolver.subjectsMatch(it, subjectLabel) }
                                        ?: subjectLabel
                                    val draftId = ExamSectionCopyEngine.buildCopiedPratibhaExamId(
                                        examYear = defaultYear,
                                        className = targetCls.trim(),
                                        targetSection = cleanSec,
                                        subjectName = defaultSubjectFull
                                    )
                                    val newDraftExam = PratibhaParvExam(
                                        id = draftId,
                                        academicSession = academicSession.ifBlank { "2026-27" },
                                        examYear = defaultYear,
                                        examName = "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)",
                                        className = targetCls.trim(),
                                        section = cleanSec,
                                        subjectName = defaultSubjectFull,
                                        teacherUid = actorUid,
                                        teacherName = actorName,
                                        questions = PratibhaParvQuestionItem.default26Questions(),
                                        gradeBands = PratibhaParvGradeBand.default60MarkBands(),
                                        createdByUid = actorUid
                                    )
                                    localCreatedDraftExams = localCreatedDraftExams + newDraftExam
                                    onSaveExam(newDraftExam)
                                    selectedExamId = newDraftExam.id
                                    activeTab = PratibhaParvTab.MARKS
                                    showTopMenuOnMarks = false
                                    onShowMessage("कक्षा $targetCls-$cleanSec ($defaultSubjectFull) का नया अंक पत्रक खोला गया।")
                                } else {
                                    onShowMessage("कक्षा $targetCls-$cleanSec ($subjectLabel) का अंक पत्रक खोलने की अनुमति नहीं है।")
                                }
                            }
                        )
                    }
                }

                PratibhaParvTab.PRAPATRA_2 -> {
                    ZoomableContainer(
                        testTagPrefix = "pratibha_prapatra2_zoom",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        PratibhaParvPrapatra2Panel(
                            schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                            defaultAcademicSession = academicSession.ifBlank { "2026-27" },
                            udiseCode = udiseCode.ifBlank { "23220413604" },
                            defaultClusterName = clusterName,
                            actorUid = actorUid,
                            actorName = actorName,
                            isPrincipalOrAdmin = isPrincipalOrAdmin,
                            settings = settings,
                            allStudents = allStudents,
                            exams = scopedExams,
                            sheets = scopedSheets,
                            teacherMappings = teacherSubjectMappings,
                            snapshots = snapshots,
                            resolvedAccess = resolvedAccess,
                            onSavePdfArtifact = onSavePdfArtifact,
                            onShowMessage = onShowMessage,
                            onSaveSnapshot = onSaveSnapshot,
                            onDeleteSnapshot = onDeleteSnapshot,
                            onJumpToPrapatra1 = { _, _ ->
                                activeTab = PratibhaParvTab.PRAPATRA_1
                            },
                            onJumpToMarksEntry = { targetCls, targetSec, subjectLabel, explicitExamId ->
                                val cleanSec = targetSec.trim().ifBlank { "A" }
                                val matched = scopedExams.firstOrNull { ex ->
                                    (explicitExamId != null && ex.id == explicitExamId) || (
                                        ex.className.trim().equals(targetCls.trim(), ignoreCase = true) &&
                                            ex.section.trim().ifBlank { "A" }.equals(cleanSec, ignoreCase = true) &&
                                            ExamTeacherAccessResolver.subjectsMatch(ex.subjectName, subjectLabel)
                                        )
                                }
                                if (matched != null) {
                                    selectedExamId = matched.id
                                    activeTab = PratibhaParvTab.MARKS
                                    showTopMenuOnMarks = false
                                } else if (resolvedAccess.hasSchoolWideAccess ||
                                    resolvedAccess.canEditMarksOrSetup(targetCls, cleanSec, subjectLabel)
                                ) {
                                    val defaultYear = exams.firstOrNull()?.examYear ?: 2026
                                    val defaultSubjectFull = PRATIBHA_PARV_DEFAULT_SUBJECTS_BY_CLASS[targetCls.trim()]
                                        ?.firstOrNull { ExamTeacherAccessResolver.subjectsMatch(it, subjectLabel) }
                                        ?: subjectLabel
                                    val draftId = ExamSectionCopyEngine.buildCopiedPratibhaExamId(
                                        examYear = defaultYear,
                                        className = targetCls.trim(),
                                        targetSection = cleanSec,
                                        subjectName = defaultSubjectFull
                                    )
                                    val newDraftExam = PratibhaParvExam(
                                        id = draftId,
                                        academicSession = academicSession.ifBlank { "2026-27" },
                                        examYear = defaultYear,
                                        examName = "प्रतिभा पर्व (अर्धवार्षिक परीक्षा)",
                                        className = targetCls.trim(),
                                        section = cleanSec,
                                        subjectName = defaultSubjectFull,
                                        teacherUid = actorUid,
                                        teacherName = actorName,
                                        questions = PratibhaParvQuestionItem.default26Questions(),
                                        gradeBands = PratibhaParvGradeBand.default60MarkBands(),
                                        createdByUid = actorUid
                                    )
                                    localCreatedDraftExams = localCreatedDraftExams + newDraftExam
                                    onSaveExam(newDraftExam)
                                    selectedExamId = newDraftExam.id
                                    activeTab = PratibhaParvTab.MARKS
                                    showTopMenuOnMarks = false
                                } else {
                                    onShowMessage("कक्षा $targetCls-$cleanSec ($subjectLabel) का अंक पत्रक खोलने की अनुमति नहीं है।")
                                }
                            }
                        )
                    }
                }

                PratibhaParvTab.PRAPATRA_3 -> {
                    ZoomableContainer(
                        testTagPrefix = "pratibha_prapatra3_zoom",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        PratibhaParvPrapatra3Panel(
                            schoolNameHi = schoolNameHi.ifBlank { SCHOOL_FULL_NAME_HI },
                            defaultAcademicSession = academicSession.ifBlank { "2026-27" },
                            udiseCode = udiseCode.ifBlank { "23220413604" },
                            actorUid = actorUid,
                            actorName = actorName,
                            isPrincipalOrAdmin = isPrincipalOrAdmin,
                            settings = settings,
                            allStudents = allStudents,
                            exams = scopedExams,
                            learningOutcomes = learningOutcomes,
                            sheets = scopedSheets,
                            snapshots = snapshots,
                            resolvedAccess = resolvedAccess,
                            onSavePdfArtifact = onSavePdfArtifact,
                            onShowMessage = onShowMessage,
                            onSaveSnapshot = onSaveSnapshot,
                            onDeleteSnapshot = onDeleteSnapshot,
                            onJumpToPrapatra1 = { _, _ ->
                                activeTab = PratibhaParvTab.PRAPATRA_1
                            },
                            onJumpToPrapatra2 = {
                                activeTab = PratibhaParvTab.PRAPATRA_2
                            },
                            onJumpToConfigSetup = { targetCls, targetSec, subjectLabel, explicitExamId ->
                                val cleanSec = targetSec.trim().ifBlank { "A" }
                                val matched = scopedExams.firstOrNull { ex ->
                                    (explicitExamId != null && ex.id == explicitExamId) || (
                                        ex.className.trim().equals(targetCls.trim(), ignoreCase = true) &&
                                            ex.section.trim().ifBlank { "A" }.equals(cleanSec, ignoreCase = true) &&
                                            ExamTeacherAccessResolver.subjectsMatch(ex.subjectName, subjectLabel)
                                        )
                                }
                                if (matched != null) {
                                    selectedExamId = matched.id
                                }
                                activeTab = PratibhaParvTab.CONFIG
                            },
                            onJumpToMarksEntry = { targetCls, targetSec, subjectLabel, explicitExamId ->
                                val cleanSec = targetSec.trim().ifBlank { "A" }
                                val matched = scopedExams.firstOrNull { ex ->
                                    (explicitExamId != null && ex.id == explicitExamId) || (
                                        ex.className.trim().equals(targetCls.trim(), ignoreCase = true) &&
                                            ex.section.trim().ifBlank { "A" }.equals(cleanSec, ignoreCase = true) &&
                                            ExamTeacherAccessResolver.subjectsMatch(ex.subjectName, subjectLabel)
                                        )
                                }
                                if (matched != null) {
                                    selectedExamId = matched.id
                                    activeTab = PratibhaParvTab.MARKS
                                    showTopMenuOnMarks = false
                                } else {
                                    onShowMessage("कक्षा $targetCls-$cleanSec ($subjectLabel) का अंक पत्रक खोलने के लिए पहले परीक्षा सेटअप करें।")
                                }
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
                            defaultHeadmasterName = if (isPrincipalOrAdmin || schoolWideMode) actorName else "",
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
                        isPrincipalOrAdmin = schoolWideMode || isPrincipalOrAdmin,
                        canEditRemedial = schoolWideMode || isPrincipalOrAdmin || canEditSelectedSheet,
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
                            defaultHeadmasterName = if (isPrincipalOrAdmin || schoolWideMode) actorName else "",
                            combinedMultiSectionMode = isCombinedAllSections && (selectedGroup?.sections?.size ?: 0) >= 2,
                            combinedSections = selectedGroup?.sections.orEmpty(),
                            onOpenPrapatra1 = {
                                requestSafeSwitch("प्रपत्र-1 (6–8)") {
                                    isCombinedAllSections = false
                                    activeTab = PratibhaParvTab.PRAPATRA_1
                                }
                            },
                            onOpenPrapatra2 = {
                                requestSafeSwitch("प्रपत्र-2 (सारांश)") {
                                    isCombinedAllSections = false
                                    activeTab = PratibhaParvTab.PRAPATRA_2
                                }
                            },
                            onOpenPrapatra3 = {
                                requestSafeSwitch("प्रपत्र-3 (प्रश्न/LO)") {
                                    isCombinedAllSections = false
                                    activeTab = PratibhaParvTab.PRAPATRA_3
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    UnsavedExamMarksConfirmationDialog(
        visible = pendingSwitchAction != null,
        pendingTargetLabel = pendingSwitchLabel,
        onSaveAndSwitch = {
            val action = pendingSwitchAction
            flushUnsavedMarksLambda?.invoke()
            hasUnsavedMarks = false
            pendingSwitchAction = null
            action?.invoke()
        },
        onDiscardAndSwitch = {
            val action = pendingSwitchAction
            hasUnsavedMarks = false
            pendingSwitchAction = null
            action?.invoke()
        },
        onDismiss = {
            pendingSwitchAction = null
        }
    )

    if (showAiScannerDialog && selectedExam != null) {
        PratibhaParvAiPaperScannerDialog(
            exam = selectedExam,
            isPrincipalOrAdmin = schoolWideMode || isPrincipalOrAdmin,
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
            },
            onOpenImportFromSection = {
                showAiScannerDialog = false
                activeTab = PratibhaParvTab.CONFIG
                pendingImportExamId = selectedExam.id
            },
            onOpenManualEditor = {
                showAiScannerDialog = false
                activeTab = PratibhaParvTab.CONFIG
                pendingEditExamId = selectedExam.id
            },
            onImportBlueprintFile = onImportBlueprintFile,
            schoolLos = learningOutcomes,
            onRunOnDeviceOcr = { uris ->
                onRunOnDeviceOcr(uris, selectedExam.className, selectedExam.subjectName)
            },
            onImportLoMasterFile = onImportLoMasterFile
        )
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
