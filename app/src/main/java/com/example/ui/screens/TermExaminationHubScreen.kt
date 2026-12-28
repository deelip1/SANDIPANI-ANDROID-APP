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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.PrimaryScrollableTabRow
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AdmitCardEligibilityStatus
import com.example.data.model.AppModuleKey
import com.example.data.model.AttendanceRecord
import com.example.data.model.CcleUmangSessionRecord
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.EffectivePermissions
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.MpbseSubjectCatalog
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentCoScholasticRecord
import com.example.data.model.StudentExamAdmitCardRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TermExamSchedule
import com.example.data.model.UserPermissionOverrideDoc
import com.example.ui.components.ArchivedExamDisplayRow
import com.example.ui.components.ArchivedExamsSectionCard
import com.example.ui.components.ExamClassSubjectSectionBar
import com.example.ui.components.ExamDeleteConfirmationDialog
import com.example.ui.components.ExamSectionTabItem
import com.example.ui.components.SectionSetupCopyDialog
import com.example.ui.components.TeacherZeroExamAllocationsEmptyCard
import com.example.ui.components.TermExamScheduleEditorDialog
import com.example.ui.components.UnsavedExamMarksConfirmationDialog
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
import com.example.util.ExamClassSubjectGroup
import com.example.util.ExamDeletePermissionHelper
import com.example.util.ExamSectionCopyEngine
import com.example.util.ExamTeacherAccessResolver
import com.example.util.MpbseResultCalculationEngine
import com.example.util.SafeExamDeleteTarget
import com.example.util.SectionCopyDirection
import com.example.util.SectionCopyMode
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot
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
    onBack: () -> Unit,
    effectiveRole: StaffRole = StaffRole.PRINCIPAL,
    actorUid: String = "",
    currentTeacherIdentity: TeacherIdentitySnapshot = TeacherIdentitySnapshot(
        authUid = actorUid
    ),
    teacherSubjectMappings: List<TeacherSubjectMapping> = emptyList(),
    classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
    teacherAccessScope: TeacherClassAccessScope = TeacherClassAccessScope.UNRESTRICTED,
    ownUserPermissionOverride: UserPermissionOverrideDoc? = null,
    staffProfile: StaffProfile? = null,
    resolvedAcademicDataScope: AcademicDataScopeOverride? = null,
    onCopyScheduleSetup: (
        activeSchedule: TermExamSchedule,
        targetOrSourceSections: List<String>,
        mode: SectionCopyMode,
        direction: SectionCopyDirection,
        allSchedules: List<TermExamSchedule>,
        onDone: (Boolean, String) -> Unit
    ) -> Unit = { _, _, _, _, _, cb -> cb(true, "") },
    actorEmail: String = "",
    rawRole: String = "",
    isSuperAdmin: Boolean = false,
    onCountMarksForSchedule: suspend (String) -> Pair<Int, Boolean> = { 0 to false },
    onArchiveSchedule: (TermExamSchedule, String, (Boolean) -> Unit) -> Unit = { sc, _, cb -> onDeleteSchedule(sc); cb(true) },
    onRestoreSchedule: (TermExamSchedule, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    onPermanentDeleteSchedule: (TermExamSchedule, String, (Boolean) -> Unit) -> Unit = { sc, _, cb -> onDeleteSchedule(sc); cb(true) }
) {
    val resolvedAccess = remember(
        effectiveRole, permissions, settings, currentTeacherIdentity,
        teacherSubjectMappings, classTeacherAssignments, teacherAccessScope,
        ownUserPermissionOverride, staffProfile, resolvedAcademicDataScope
    ) {
        ExamTeacherAccessResolver.resolve(
            module = AppModuleKey.TERM_EXAMS,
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

    // 0=Scheduler, 1=Marks Entry, 2=Results & Grades, 3=9-12 Streams/Policy, 4=CCLE & UMANG, 5=MPBSE Marksheet, 6=Date Sheet Generator, 7=Admit Card Studio
    var activeTab by remember(isStudentOrParentSelfView, resolvedAccess.hasSchoolWideAccess) {
        mutableIntStateOf(
            when {
                isStudentOrParentSelfView -> 7
                !resolvedAccess.hasSchoolWideAccess && !canManageSchedules -> 1
                else -> 0
            }
        )
    }
    var selectedWing by remember { mutableStateOf(SchoolWing.MIDDLE) }
    var selectedTerm by remember { mutableStateOf(ExamTermType.QUARTERLY) }
    var selectedClassFilter by remember { mutableStateOf("ALL") }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<TermExamSchedule?>(null) }
    var selectedScheduleId by remember { mutableStateOf("") }
    var isCombinedAllSections by remember { mutableStateOf(false) }
    var studentSearch by remember { mutableStateOf("") }
    var draftByStudentId by remember(selectedScheduleId) { mutableStateOf<Map<String, MarkDraftRow>>(emptyMap()) }
    var hydratedDraftByStudentId by remember(selectedScheduleId) { mutableStateOf<Map<String, MarkDraftRow>>(emptyMap()) }
    var showFiltersOnMarks by remember { mutableStateOf(true) }
    var showEntryQrScanner by remember { mutableStateOf(false) }
    var copyScheduleDialogState by remember { mutableStateOf<Pair<TermExamSchedule, SectionCopyDirection>?>(null) }
    var pendingSwitchLabel by remember { mutableStateOf("") }
    var pendingSwitchAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var localFeedback by remember { mutableStateOf<String?>(null) }

    val isSuperAdminActor = remember(isSuperAdmin, effectiveRole, rawRole, actorEmail, permissions) {
        isSuperAdmin || ExamDeletePermissionHelper.isSuperAdminActor(effectiveRole, rawRole, actorEmail, permissions)
    }
    var pendingDeleteSchedulePair by remember { mutableStateOf<Pair<TermExamSchedule, SafeExamDeleteTarget>?>(null) }
    var isLoadingDeleteMarksCount by remember { mutableStateOf(false) }

    LaunchedEffect(pendingDeleteSchedulePair?.first?.id) {
        val pair = pendingDeleteSchedulePair ?: return@LaunchedEffect
        isLoadingDeleteMarksCount = true
        val (cnt, fromServer) = runCatching { onCountMarksForSchedule(pair.first.id) }.getOrDefault(0 to false)
        if (pendingDeleteSchedulePair?.first?.id == pair.first.id) {
            pendingDeleteSchedulePair = pair.first to pair.second.copy(
                marksCount = cnt,
                countLoadedFromServer = fromServer
            )
            isLoadingDeleteMarksCount = false
        }
    }

    // Default Wing to the first class taught by a restricted teacher if Middle has none
    LaunchedEffect(resolvedAccess.allocations, resolvedAccess.hasSchoolWideAccess) {
        if (!resolvedAccess.hasSchoolWideAccess && resolvedAccess.allocations.isNotEmpty()) {
            val taughtClasses = resolvedAccess.allowedClassNames.toSet()
            if (taughtClasses.none { it in selectedWing.classes }) {
                val matchingWing = SchoolWing.entries.firstOrNull { w -> taughtClasses.any { it in w.classes } }
                if (matchingWing != null) selectedWing = matchingWing
            }
        }
    }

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

    val activeSchedules = remember(schedules) { schedules.filter { !it.isDeleted } }
    val archivedSchedules = remember(schedules, selectedWing, selectedTerm, selectedClassFilter, resolvedAccess) {
        schedules.filter { sc ->
            sc.isDeleted &&
                sc.wingEnum == selectedWing &&
                sc.termEnum == selectedTerm &&
                (selectedClassFilter == "ALL" || sc.className.equals(selectedClassFilter, ignoreCase = true)) &&
                (resolvedAccess.hasSchoolWideAccess ||
                    resolvedAccess.canViewEntry(sc.className, sc.section, sc.subjectName, sc.streamCode))
        }
    }

    // Merge persisted active schedules with virtual draft schedules for any allocated (Class, Section, Subject, Stream)
    val effectiveSchedulePool = remember(activeSchedules, schedules, resolvedAccess, selectedTerm, settings.academicSession) {
        val base = activeSchedules.toMutableList()
        if (!resolvedAccess.hasSchoolWideAccess && resolvedAccess.allocations.isNotEmpty()) {
            val cleanSess = settings.academicSession.ifBlank { "2026-27" }
            val cleanOwner = settings.ownerId
            resolvedAccess.allocations.forEach { alloc ->
                val alreadyExists = schedules.any { sc ->
                    sc.termEnum == selectedTerm &&
                        sc.className.trim().equals(alloc.className, ignoreCase = true) &&
                        sc.section.trim().ifBlank { "A" }.equals(alloc.section, ignoreCase = true) &&
                        ExamTeacherAccessResolver.subjectsMatch(sc.subjectName, alloc.subjectName) &&
                        (alloc.streamCode.isBlank() || sc.streamCode.isBlank() || sc.streamCode.equals(alloc.streamCode, ignoreCase = true))
                }
                if (!alreadyExists) {
                    val sibling = base.firstOrNull { sc ->
                        sc.termEnum == selectedTerm &&
                            sc.className.trim().equals(alloc.className, ignoreCase = true) &&
                            ExamTeacherAccessResolver.subjectsMatch(sc.subjectName, alloc.subjectName)
                    }
                    val bp = MpbseSubjectCatalog.findBlueprint(alloc.subjectName, alloc.className)
                    val targetWing = SchoolWing.entries.firstOrNull { alloc.className in it.classes } ?: SchoolWing.HIGH_SCHOOL
                    val detId = ExamSectionCopyEngine.buildDeterministicTermScheduleId(
                        ownerId = cleanOwner,
                        termType = selectedTerm.name,
                        className = alloc.className,
                        section = alloc.section,
                        subjectName = alloc.subjectName,
                        streamCode = alloc.streamCode
                    )
                    base += TermExamSchedule(
                        id = detId,
                        ownerId = cleanOwner,
                        academicSession = cleanSess,
                        wing = targetWing.name,
                        termType = selectedTerm.name,
                        className = alloc.className,
                        section = alloc.section,
                        subjectName = alloc.subjectName,
                        subjectCode = sibling?.subjectCode?.ifBlank { bp?.subjectCode.orEmpty() } ?: bp?.subjectCode.orEmpty(),
                        streamCode = sibling?.streamCode?.ifBlank { alloc.streamCode } ?: alloc.streamCode,
                        maxMarks = sibling?.maxMarks ?: 100.0,
                        passingMarks = sibling?.passingMarks ?: 33.0,
                        theoryMaxMarks = sibling?.theoryMaxMarks ?: (bp?.theoryMax ?: 0.0),
                        practicalMaxMarks = sibling?.practicalMaxMarks ?: (bp?.practicalMax ?: 0.0),
                        hasPractical = sibling?.hasPractical ?: ((bp?.practicalMax ?: 0.0) > 0.0),
                        examDateIso = sibling?.examDateIso.orEmpty(),
                        instructions = sibling?.instructions.orEmpty()
                    )
                }
            }
        }
        base
    }

    val filteredSchedules = remember(effectiveSchedulePool, selectedWing, selectedTerm, selectedClassFilter, resolvedAccess) {
        effectiveSchedulePool.filter { sc ->
            sc.wingEnum == selectedWing &&
                sc.termEnum == selectedTerm &&
                (selectedClassFilter == "ALL" || sc.className.equals(selectedClassFilter, ignoreCase = true)) &&
                (resolvedAccess.hasSchoolWideAccess ||
                    resolvedAccess.canViewEntry(sc.className, sc.section, sc.subjectName, sc.streamCode))
        }.sortedWith(
            compareBy<TermExamSchedule>(
                { it.className.filter(Char::isDigit).toIntOrNull() ?: 99 },
                { it.subjectName.lowercase(Locale.ROOT) },
                { it.streamCode },
                { it.section }
            )
        )
    }

    LaunchedEffect(filteredSchedules) {
        if (selectedScheduleId.isBlank() || filteredSchedules.none { it.id == selectedScheduleId }) {
            selectedScheduleId = filteredSchedules.firstOrNull()?.id.orEmpty()
        }
    }

    val activeSchedule = remember(effectiveSchedulePool, selectedScheduleId, filteredSchedules) {
        filteredSchedules.firstOrNull { it.id == selectedScheduleId }
            ?: effectiveSchedulePool.firstOrNull { it.id == selectedScheduleId }
            ?: filteredSchedules.firstOrNull()
    }

    val marksForActiveSchedule = remember(marks, activeSchedule) {
        val sc = activeSchedule ?: return@remember emptyList()
        marks.filter {
            it.scheduleId == sc.id || (
                it.termEnum == sc.termEnum &&
                    it.className.trim().equals(sc.className.trim(), ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(sc.section.trim().ifBlank { "A" }, ignoreCase = true) &&
                    ExamTeacherAccessResolver.subjectsMatch(it.subjectName, sc.subjectName)
                )
        }
    }

    // Strict Class 11–12 stream filtering when loading student rosters
    val studentsForActiveSchedule = remember(students, activeSchedule, studentStreams, settings.academicSession) {
        val sc = activeSchedule ?: return@remember emptyList()
        ExamTeacherAccessResolver.filterRosterWithStream(
            students = students,
            className = sc.className,
            section = sc.section,
            streamCode = sc.streamCode,
            studentStreams = studentStreams,
            academicSession = sc.academicSession.ifBlank { settings.academicSession }
        ).sortedWith(compareBy({ it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }, { it.name.lowercase(Locale.ROOT) }))
    }

    // Hydrate local mark drafts whenever activeSchedule or Firestore marks change
    LaunchedEffect(activeSchedule?.id, marksForActiveSchedule, studentsForActiveSchedule) {
        val byStu = marksForActiveSchedule.associateBy { it.studentId }
        val hydrated = studentsForActiveSchedule.associate { st ->
            val m = byStu[st.id]
            st.id to MarkDraftRow(
                marksText = if (m == null || m.absent) "" else TermExaminationEngine.formatMarkNumber(m.obtainedMarks),
                theoryText = if (m == null || m.absent) "" else if (m.theoryMarks > 0.0 || m.practicalMaxMarks > 0.0) TermExaminationEngine.formatMarkNumber(m.theoryMarks) else TermExaminationEngine.formatMarkNumber(m.obtainedMarks),
                practicalText = if (m == null || m.absent) "" else if (m.practicalMarks > 0.0 || m.practicalMaxMarks > 0.0) TermExaminationEngine.formatMarkNumber(m.practicalMarks) else "",
                absent = m?.absent == true,
                remarks = m?.remarks.orEmpty()
            )
        }
        hydratedDraftByStudentId = hydrated
        draftByStudentId = hydrated
    }

    val canEditActiveMarksFlag = remember(activeSchedule, canEnterMarks, permissions, resolvedAccess) {
        val sc = activeSchedule ?: return@remember false
        val mappingOrAdmin = resolvedAccess.hasSchoolWideAccess ||
            canManageSchedules ||
            resolvedAccess.canEditMarksOrSetup(sc.className, sc.section, sc.subjectName, sc.streamCode)
        if (sc.isHighOrHigherSecondary) {
            mappingOrAdmin && (canEnterMarks || permissions.canEnterMarks9To12 || permissions.isSuperAdminOwner || resolvedAccess.canEditMarksOrSetup(sc.className, sc.section, sc.subjectName, sc.streamCode))
        } else {
            mappingOrAdmin && (canEnterMarks || resolvedAccess.canEditMarksOrSetup(sc.className, sc.section, sc.subjectName, sc.streamCode))
        }
    }

    val hasUnsavedMarksChanges = remember(activeTab, canEditActiveMarksFlag, draftByStudentId, hydratedDraftByStudentId) {
        activeTab == 1 && canEditActiveMarksFlag && draftByStudentId != hydratedDraftByStudentId
    }

    fun requestSafeSwitch(targetLabel: String, action: () -> Unit) {
        if (hasUnsavedMarksChanges) {
            pendingSwitchLabel = targetLabel
            pendingSwitchAction = action
        } else {
            action()
        }
    }

    fun saveCurrentMarksDraft(onDone: (Boolean) -> Unit = {}) {
        val sc = activeSchedule ?: run { onDone(false); return }
        val bp = if (sc.isHighOrHigherSecondary) {
            MpbseSubjectCatalog.findBlueprint(sc.subjectCode.ifBlank { sc.subjectName }, sc.className)
        } else null
        val pMax = when {
            sc.effectivePracticalMax > 0.0 -> sc.effectivePracticalMax
            bp != null && sc.maxMarks >= 99.0 -> bp.practicalMax
            else -> 0.0
        }
        val tMax = if (pMax > 0.0) (sc.maxMarks - pMax).coerceAtLeast(0.0) else sc.maxMarks
        val splitMode = pMax > 0.0
        val toSave = studentsForActiveSchedule.mapNotNull { st ->
            val d = draftByStudentId[st.id] ?: return@mapNotNull null
            if (splitMode) {
                if (!d.absent && d.theoryText.isBlank() && d.practicalText.isBlank()) return@mapNotNull null
                val tVal = d.theoryText.toDoubleOrNull() ?: 0.0
                val pVal = d.practicalText.toDoubleOrNull() ?: 0.0
                TermExamMarkRecord(
                    studentId = st.id,
                    studentName = st.name,
                    rollNo = st.rollNo,
                    subjectCode = sc.subjectCode.ifBlank { bp?.subjectCode.orEmpty() },
                    theoryMarks = if (d.absent) 0.0 else tVal.coerceIn(0.0, tMax),
                    practicalMarks = if (d.absent) 0.0 else pVal.coerceIn(0.0, pMax),
                    theoryMaxMarks = tMax,
                    practicalMaxMarks = pMax,
                    obtainedMarks = if (d.absent) 0.0 else (tVal + pVal).coerceIn(0.0, sc.maxMarks),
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
                    subjectCode = sc.subjectCode,
                    theoryMarks = if (d.absent) 0.0 else obt,
                    practicalMarks = 0.0,
                    theoryMaxMarks = sc.maxMarks,
                    practicalMaxMarks = 0.0,
                    obtainedMarks = obt,
                    absent = d.absent,
                    remarks = d.remarks
                )
            }
        }
        if (toSave.isEmpty()) {
            onDone(true)
            return
        }
        val normalizedSchedule = sc.copy(
            theoryMaxMarks = tMax,
            practicalMaxMarks = pMax,
            hasPractical = splitMode
        )
        onSaveMarksBatch(normalizedSchedule, toSave) { ok, _ ->
            if (ok) hydratedDraftByStudentId = draftByStudentId
            onDone(ok)
        }
    }

    // Group filtered schedules by (Class, Subject, Stream) for ExamClassSubjectSectionBar
    val groupedSubjectOptions = remember(filteredSchedules) {
        val map = LinkedHashMap<String, MutableList<TermExamSchedule>>()
        filteredSchedules.forEach { sc ->
            val canon = ExamTeacherAccessResolver.canonicalSubjectKey(sc.subjectName)
            val key = "${sc.className.trim()}|$canon|${sc.streamCode.trim()}"
            map.getOrPut(key) { mutableListOf() }.add(sc)
        }
        map.values.map { list ->
            val first = list.first()
            ExamClassSubjectGroup(
                className = first.className.trim(),
                subjectName = first.subjectName,
                canonicalSubjectKey = ExamTeacherAccessResolver.canonicalSubjectKey(first.subjectName),
                streamCode = first.streamCode.trim(),
                sections = list.map { it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) }.distinct().sorted(),
                isAssignedViaMapping = true
            )
        }
    }

    val selectedSubjectGroup = remember(groupedSubjectOptions, activeSchedule) {
        val sc = activeSchedule ?: return@remember groupedSubjectOptions.firstOrNull()
        val canon = ExamTeacherAccessResolver.canonicalSubjectKey(sc.subjectName)
        groupedSubjectOptions.firstOrNull {
            it.className.equals(sc.className.trim(), ignoreCase = true) &&
                it.canonicalSubjectKey.equals(canon, ignoreCase = true) &&
                it.streamCode.equals(sc.streamCode.trim(), ignoreCase = true)
        } ?: groupedSubjectOptions.firstOrNull()
    }

    val sectionTabsForSelectedGroup = remember(
        selectedSubjectGroup, filteredSchedules, marks, students, studentStreams, settings.academicSession
    ) {
        val grp = selectedSubjectGroup ?: return@remember emptyList()
        grp.sections.map { sec ->
            val secSchedule = filteredSchedules.firstOrNull {
                it.className.trim().equals(grp.className, ignoreCase = true) &&
                    it.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true) &&
                    ExamTeacherAccessResolver.subjectsMatch(it.subjectName, grp.subjectName) &&
                    it.streamCode.trim().equals(grp.streamCode, ignoreCase = true)
            }
            val rosterCount = ExamTeacherAccessResolver.filterRosterWithStream(
                students = students,
                className = grp.className,
                section = sec,
                streamCode = grp.streamCode,
                studentStreams = studentStreams,
                academicSession = secSchedule?.academicSession?.ifBlank { settings.academicSession } ?: settings.academicSession
            ).size
            val entered = if (secSchedule == null) 0 else marks.count {
                it.scheduleId == secSchedule.id || (
                    it.termEnum == secSchedule.termEnum &&
                        it.className.trim().equals(grp.className, ignoreCase = true) &&
                        it.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true) &&
                        ExamTeacherAccessResolver.subjectsMatch(it.subjectName, grp.subjectName)
                    )
            }
            val approved = secSchedule != null && marks.any {
                it.scheduleId == secSchedule.id &&
                    it.approvalStatus in listOf("APPROVED", "PUBLISHED")
            }
            ExamSectionTabItem(
                section = sec,
                enteredCount = entered,
                totalCount = rosterCount,
                statusLabel = if (approved) "PUBLISHED" else "DRAFT",
                isLocked = approved
            )
        }
    }

    BackHandler {
        requestSafeSwitch("मुख्य स्क्रीन") { onBack() }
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
                    IconButton(
                        onClick = { requestSafeSwitch("मुख्य स्क्रीन") { onBack() } },
                        modifier = Modifier.testTag("term_exam_back_btn")
                    ) {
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
            if (activeTab == 0 && (canManageSchedules || resolvedAccess.hasSchoolWideAccess)) {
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

            if (!isStudentOrParentSelfView && resolvedAccess.hasZeroAllocationsForRestrictedTeacher && !canManageSchedules) {
                TeacherZeroExamAllocationsEmptyCard(
                    moduleTitleHi = "टर्म व बोर्ड परीक्षा प्रणाली",
                    teacherName = actorName,
                    onBack = onBack
                )
                return@Column
            }

            // Collapse Wing/Term strips during mobile Marks Entry and while keyboard is open
            if (!isStudentOrParentSelfView && (activeTab != 1 || showFiltersOnMarks) && !isKeyboardOpen) {
                PrimaryScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 8.dp) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { requestSafeSwitch("समय-सारिणी") { isCombinedAllSections = false; activeTab = 0 } },
                        text = { Text("समय-सारिणी", maxLines = 1) },
                        icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_scheduler")
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = {
                            requestSafeSwitch("अंक प्रविष्टि") {
                                isCombinedAllSections = false
                                activeTab = 1
                                showFiltersOnMarks = false
                            }
                        },
                        text = { Text("अंक प्रविष्टि", maxLines = 1) },
                        icon = { Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_marks")
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { requestSafeSwitch("परिणाम व ग्रेड") { activeTab = 2 } },
                        text = { Text("परिणाम व ग्रेड", maxLines = 1) },
                        icon = { Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_results")
                    )
                    Tab(
                        selected = activeTab == 3,
                        onClick = { requestSafeSwitch("संकाय 9–12") { isCombinedAllSections = false; activeTab = 3 } },
                        text = { Text("संकाय 9–12", maxLines = 1) },
                        icon = { Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_mpbse_streams")
                    )
                    Tab(
                        selected = activeTab == 4,
                        onClick = { requestSafeSwitch("CCLE व उमंग") { isCombinedAllSections = false; activeTab = 4 } },
                        text = { Text("CCLE व उमंग", maxLines = 1) },
                        icon = { Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_ccle_umang")
                    )
                    Tab(
                        selected = activeTab == 5,
                        onClick = { requestSafeSwitch("MPBSE अंकसूची") { isCombinedAllSections = false; activeTab = 5 } },
                        text = { Text("MPBSE अंकसूची", maxLines = 1) },
                        icon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_mpbse_marksheet")
                    )
                    Tab(
                        selected = activeTab == 6,
                        onClick = { requestSafeSwitch("डेटशीट जनरेटर") { isCombinedAllSections = false; activeTab = 6 } },
                        text = { Text("डेटशीट जनरेटर", maxLines = 1) },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("term_tab_timetable_generator")
                    )
                    Tab(
                        selected = activeTab == 7,
                        onClick = { requestSafeSwitch("प्रवेश पत्र") { isCombinedAllSections = false; activeTab = 7 } },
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
                                    requestSafeSwitch(wing.hindiLabel) {
                                        isCombinedAllSections = false
                                        selectedWing = wing
                                        selectedClassFilter = "ALL"
                                    }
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
                                onClick = {
                                    requestSafeSwitch(term.hindiLabel) {
                                        isCombinedAllSections = false
                                        selectedTerm = term
                                    }
                                },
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
                                            if (canManageSchedules || resolvedAccess.canEditMarksOrSetup(sc.className, sc.section, sc.subjectName, sc.streamCode)) {
                                                IconButton(onClick = {
                                                    editingSchedule = sc
                                                    showScheduleDialog = true
                                                }) {
                                                    Icon(Icons.Default.Edit, contentDescription = "संपादित करें")
                                                }
                                            }
                                            val scheduleModule = remember(sc.termType, sc.wing, sc.className) {
                                                ExamDeletePermissionHelper.resolveTermScheduleModule(sc.termEnum, sc.wingEnum, sc.className)
                                            }
                                            val canDeleteThisSchedule = remember(
                                                scheduleModule, effectiveRole, rawRole, actorEmail,
                                                permissions, settings, ownUserPermissionOverride, staffProfile, actorUid
                                            ) {
                                                ExamDeletePermissionHelper.canDeleteOrArchiveExam(
                                                    module = scheduleModule,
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
                                            if (canDeleteThisSchedule) {
                                                IconButton(
                                                    onClick = {
                                                        pendingDeleteSchedulePair = sc to SafeExamDeleteTarget(
                                                            id = sc.id,
                                                            moduleKey = scheduleModule,
                                                            collectionName = "term_exam_schedules",
                                                            title = "${sc.classSectionLabel} • ${sc.subjectName}",
                                                            subtitle = "${sc.termEnum.hindiLabel} • ${sc.wingEnum.hindiLabel} • ${sc.examDateIso}",
                                                            isCurrentlyArchived = sc.isDeleted
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("term_delete_schedule_${sc.id}")
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "परीक्षा हटाएँ / आर्काइव करें", tint = CrimsonAbsent)
                                                }
                                            }
                                        }
                                        val canCopyThisSchedule = canManageSchedules ||
                                            resolvedAccess.canEditMarksOrSetup(sc.className, sc.section, sc.subjectName, sc.streamCode)
                                        val multiSecPool = if (resolvedAccess.hasSchoolWideAccess) {
                                            sectionsByClass[sc.className.trim()].orEmpty()
                                        } else {
                                            resolvedAccess.sectionsForClassAndSubject(sc.className, sc.subjectName, sc.streamCode)
                                        }
                                        if (canCopyThisSchedule && multiSecPool.size >= 2) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { copyScheduleDialogState = sc to SectionCopyDirection.PUSH_COPY_TO_OTHERS },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("term_copy_sections_btn_${sc.className}_${sc.section}"),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Default.ContentCopy, contentDescription = "अन्य सेक्शनों में कॉपी करें", modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("अन्य सेक्शन में कॉपी", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                                }
                                                OutlinedButton(
                                                    onClick = { copyScheduleDialogState = sc to SectionCopyDirection.PULL_IMPORT_FROM_SECTION },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("term_import_section_btn_${sc.className}_${sc.section}"),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Default.Download, contentDescription = "अन्य सेक्शन से इम्पोर्ट करें", modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("अन्य सेक्शन से इम्पोर्ट", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (archivedSchedules.isNotEmpty()) {
                            item(key = "archived_term_schedules_section") {
                                val restorableRows = remember(
                                    archivedSchedules, effectiveRole, rawRole, actorEmail,
                                    permissions, settings, ownUserPermissionOverride, staffProfile, actorUid
                                ) {
                                    archivedSchedules.filter { sc ->
                                        val mod = ExamDeletePermissionHelper.resolveTermScheduleModule(sc.termEnum, sc.wingEnum, sc.className)
                                        ExamDeletePermissionHelper.canRestoreArchivedExam(
                                            module = mod,
                                            effectiveRole = effectiveRole,
                                            rawRole = rawRole,
                                            actorEmail = actorEmail,
                                            permissions = permissions,
                                            settings = settings,
                                            ownOverride = ownUserPermissionOverride,
                                            staffProfile = staffProfile,
                                            userUid = actorUid
                                        )
                                    }.map { sc ->
                                        ArchivedExamDisplayRow(
                                            item = sc,
                                            id = sc.id,
                                            title = "${sc.classSectionLabel} • ${sc.subjectName}",
                                            subtitle = "${sc.termEnum.hindiLabel} • पूर्णांक ${TermExaminationEngine.formatMarkNumber(sc.maxMarks)}",
                                            deletedByName = sc.deletedByName,
                                            deleteReason = sc.deleteReason
                                        )
                                    }
                                }
                                if (restorableRows.isNotEmpty()) {
                                    ArchivedExamsSectionCard(
                                        archivedItems = restorableRows,
                                        canRestore = true,
                                        isSuperAdmin = isSuperAdminActor,
                                        onRestore = { sc -> onRestoreSchedule(sc) {} },
                                        onRequestPermanentDelete = { sc ->
                                            val mod = ExamDeletePermissionHelper.resolveTermScheduleModule(sc.termEnum, sc.wingEnum, sc.className)
                                            pendingDeleteSchedulePair = sc to SafeExamDeleteTarget(
                                                id = sc.id,
                                                moduleKey = mod,
                                                collectionName = "term_exam_schedules",
                                                title = "${sc.classSectionLabel} • ${sc.subjectName}",
                                                subtitle = "${sc.termEnum.hindiLabel} • ${sc.wingEnum.hindiLabel}",
                                                isCurrentlyArchived = true
                                            )
                                        }
                                    )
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
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (groupedSubjectOptions.isNotEmpty()) {
                                    ExamClassSubjectSectionBar(
                                        groups = groupedSubjectOptions,
                                        selectedGroup = selectedSubjectGroup,
                                        onSelectGroup = { newGroup ->
                                            requestSafeSwitch(newGroup.displayTitle) {
                                                isCombinedAllSections = false
                                                val match = filteredSchedules.firstOrNull {
                                                    it.className.trim().equals(newGroup.className, ignoreCase = true) &&
                                                        ExamTeacherAccessResolver.subjectsMatch(it.subjectName, newGroup.subjectName) &&
                                                        it.streamCode.trim().equals(newGroup.streamCode, ignoreCase = true)
                                                }
                                                if (match != null) selectedScheduleId = match.id
                                            }
                                        },
                                        sectionTabs = sectionTabsForSelectedGroup,
                                        selectedSection = activeSchedule?.section.orEmpty(),
                                        showCombinedOption = false,
                                        onSelectSection = { sec ->
                                            val grp = selectedSubjectGroup ?: return@ExamClassSubjectSectionBar
                                            requestSafeSwitch("कक्षा ${grp.className}-$sec") {
                                                isCombinedAllSections = false
                                                val match = filteredSchedules.firstOrNull {
                                                    it.className.trim().equals(grp.className, ignoreCase = true) &&
                                                        it.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true) &&
                                                        ExamTeacherAccessResolver.subjectsMatch(it.subjectName, grp.subjectName) &&
                                                        it.streamCode.trim().equals(grp.streamCode, ignoreCase = true)
                                                }
                                                if (match != null) selectedScheduleId = match.id
                                            }
                                        },
                                        headerTitleHi = "${selectedTerm.hindiLabel} • कक्षा, विषय व सेक्शन चयन"
                                    )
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
                                    val canEditActiveMarks = canEditActiveMarksFlag
                                    val canCopyActiveSchedule = canManageSchedules ||
                                        resolvedAccess.canEditMarksOrSetup(activeSchedule.className, activeSchedule.section, activeSchedule.subjectName, activeSchedule.streamCode)
                                    val multiSecCount = if (resolvedAccess.hasSchoolWideAccess) {
                                        sectionsByClass[activeSchedule.className.trim()].orEmpty().size
                                    } else {
                                        resolvedAccess.sectionsForClassAndSubject(activeSchedule.className, activeSchedule.subjectName, activeSchedule.streamCode).size
                                    }

                                    Card(
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(containerColor = RoyalIndigoContainer.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "${activeSchedule.classSectionLabel} • ${activeSchedule.subjectName}" +
                                                            (activeSchedule.streamCode.takeIf { it.isNotBlank() && it != MpbseStreamGroup.HIGH_SCHOOL_GENERAL.code }?.let { " ($it)" } ?: ""),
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
                                                        onClick = { saveCurrentMarksDraft() },
                                                        enabled = !isBusy,
                                                        modifier = Modifier.heightIn(min = 48.dp).testTag("term_exam_save_marks_btn")
                                                    ) {
                                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("सेव", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            if (canCopyActiveSchedule && multiSecCount >= 2) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = { copyScheduleDialogState = activeSchedule to SectionCopyDirection.PUSH_COPY_TO_OTHERS },
                                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("term_marks_copy_sections_btn")
                                                    ) {
                                                        Icon(Icons.Default.ContentCopy, contentDescription = "अन्य सेक्शनों में कॉपी करें", modifier = Modifier.size(14.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("सेटअप कॉपी करें", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                                    }
                                                    OutlinedButton(
                                                        onClick = { copyScheduleDialogState = activeSchedule to SectionCopyDirection.PULL_IMPORT_FROM_SECTION },
                                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("term_marks_import_section_btn")
                                                    ) {
                                                        Icon(Icons.Default.Download, contentDescription = "अन्य सेक्शन से इम्पोर्ट करें", modifier = Modifier.size(14.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("सेटअप इम्पोर्ट करें", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                                    }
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
                            val canEditThisClass = canEditActiveMarksFlag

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
                                            com.example.ui.components.StudentWhatsAppIconButton(
                                                student = st,
                                                visible = com.example.util.StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                                                    student = st,
                                                    permissions = permissions,
                                                    teacherClassAccessScope = teacherAccessScope,
                                                    examAccess = resolvedAccess,
                                                    resolvedAcademicDataScope = resolvedAcademicDataScope
                                                ),
                                                schoolNameHi = settings.schoolName.ifBlank { com.example.data.model.SCHOOL_FULL_NAME_HI },
                                                onShowMessage = { localFeedback = it },
                                                compact = true
                                            )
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
                        if (groupedSubjectOptions.isNotEmpty()) {
                            item(key = "results_multi_section_selector") {
                                ExamClassSubjectSectionBar(
                                    groups = groupedSubjectOptions,
                                    selectedGroup = selectedSubjectGroup,
                                    onSelectGroup = { newGroup ->
                                        isCombinedAllSections = false
                                        val match = filteredSchedules.firstOrNull {
                                            it.className.trim().equals(newGroup.className, ignoreCase = true) &&
                                                ExamTeacherAccessResolver.subjectsMatch(it.subjectName, newGroup.subjectName) &&
                                                it.streamCode.trim().equals(newGroup.streamCode, ignoreCase = true)
                                        }
                                        if (match != null) selectedScheduleId = match.id
                                    },
                                    sectionTabs = sectionTabsForSelectedGroup,
                                    selectedSection = activeSchedule?.section.orEmpty(),
                                    isCombinedAllSectionsSelected = isCombinedAllSections && sectionTabsForSelectedGroup.size >= 2,
                                    showCombinedOption = sectionTabsForSelectedGroup.size >= 2,
                                    onSelectSection = { sec ->
                                        isCombinedAllSections = false
                                        val grp = selectedSubjectGroup ?: return@ExamClassSubjectSectionBar
                                        val match = filteredSchedules.firstOrNull {
                                            it.className.trim().equals(grp.className, ignoreCase = true) &&
                                                it.section.trim().ifBlank { "A" }.equals(sec, ignoreCase = true) &&
                                                ExamTeacherAccessResolver.subjectsMatch(it.subjectName, grp.subjectName) &&
                                                it.streamCode.trim().equals(grp.streamCode, ignoreCase = true)
                                        }
                                        if (match != null) selectedScheduleId = match.id
                                    },
                                    onSelectCombinedAllSections = {
                                        isCombinedAllSections = true
                                    },
                                    headerTitleHi = "परिणाम व विश्लेषण • सेक्शन चयन"
                                )
                            }
                        }

                        if (isCombinedAllSections && selectedSubjectGroup != null && sectionTabsForSelectedGroup.size >= 2) {
                            item(key = "combined_multi_section_term_summary") {
                                val grp = selectedSubjectGroup
                                val combinedSchedules = remember(grp, filteredSchedules) {
                                    filteredSchedules.filter {
                                        it.className.trim().equals(grp.className, ignoreCase = true) &&
                                            ExamTeacherAccessResolver.subjectsMatch(it.subjectName, grp.subjectName) &&
                                            it.streamCode.trim().equals(grp.streamCode, ignoreCase = true) &&
                                            it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT) in grp.sections.toSet()
                                    }
                                }
                                val sectionBreakdowns = remember(combinedSchedules, marks, students, studentStreams, settings.academicSession) {
                                    combinedSchedules.map { sc ->
                                        val roster = ExamTeacherAccessResolver.filterRosterWithStream(
                                            students = students,
                                            className = sc.className,
                                            section = sc.section,
                                            streamCode = sc.streamCode,
                                            studentStreams = studentStreams,
                                            academicSession = sc.academicSession.ifBlank { settings.academicSession }
                                        )
                                        val scMarks = marks.filter { it.scheduleId == sc.id }
                                        sc to TermExaminationEngine.computeScheduleSummary(sc, scMarks, roster)
                                    }
                                }
                                val totalStudentsAll = sectionBreakdowns.sumOf { it.second.totalStudents }
                                val totalEnteredAll = sectionBreakdowns.sumOf { it.second.enteredCount }
                                val totalPassedAll = sectionBreakdowns.sumOf { it.second.passedCount }
                                val combinedPassPct = if (totalEnteredAll > 0) ((totalPassedAll * 1000.0) / totalEnteredAll).toInt() / 10.0 else 0.0
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                                    modifier = Modifier.fillMaxWidth().testTag("term_combined_sections_summary_card")
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "सभी मेरे सेक्शन संयुक्त • ${grp.displayTitle} (${grp.sections.joinToString(", ")})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = "कुल दर्ज: $totalEnteredAll/$totalStudentsAll • उत्तीर्ण: $totalPassedAll ($combinedPassPct%)",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        sectionBreakdowns.forEach { (sc, sum) ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    "कक्षा ${sc.className}-${sc.section}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    "दर्ज ${sum.enteredCount}/${sum.totalStudents} • उत्तीर्ण ${sum.passedCount} (${sum.passPercent}%) • औसत ${sum.averagePercent}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val csvRows = buildString {
                                                    sectionBreakdowns.forEachIndexed { idx, (sc, _) ->
                                                        val roster = ExamTeacherAccessResolver.filterRosterWithStream(
                                                            students = students,
                                                            className = sc.className,
                                                            section = sc.section,
                                                            streamCode = sc.streamCode,
                                                            studentStreams = studentStreams,
                                                            academicSession = sc.academicSession.ifBlank { settings.academicSession }
                                                        )
                                                        val scMarks = marks.filter { it.scheduleId == sc.id }
                                                        val partCsv = TermExaminationEngine.buildScheduleMarksCsv(sc, scMarks, roster)
                                                        if (idx == 0) append(partCsv)
                                                        else {
                                                            appendLine()
                                                            append(partCsv.lineSequence().drop(1).joinToString("\n"))
                                                        }
                                                    }
                                                }
                                                val safeName = "Combined_${selectedTerm.name}_${grp.className}_${grp.subjectName}.csv"
                                                    .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                                onExportCsv(safeName, csvRows)
                                            },
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("term_combined_export_csv_btn")
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("संयुक्त CSV डाउनलोड करें (${grp.sections.size} सेक्शन)")
                                        }
                                    }
                                }
                            }
                        }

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
                        onFeedback = { localFeedback = it },
                        holidayDatesIso = settings.holidayDatesIso.map { it.trim() }.filter { it.isNotBlank() }.toSet()
                    )
                }

                6 -> {
                    // TAB 7: LOCAL & ANNUAL EXAMINATION TIME TABLE GENERATOR (NOTICE-BOARD & CLASH CHECK)
                    ExamTimetableGeneratorPanel(
                        settings = settings,
                        mpbsePolicy = mpbsePolicy,
                        students = students,
                        schedules = activeSchedules,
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
                        schedules = activeSchedules,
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

    UnsavedExamMarksConfirmationDialog(
        visible = pendingSwitchAction != null,
        pendingTargetLabel = pendingSwitchLabel,
        onSaveAndSwitch = {
            val action = pendingSwitchAction
            saveCurrentMarksDraft {
                pendingSwitchAction = null
                action?.invoke()
            }
        },
        onDiscardAndSwitch = {
            val action = pendingSwitchAction
            draftByStudentId = hydratedDraftByStudentId
            pendingSwitchAction = null
            action?.invoke()
        },
        onDismiss = {
            pendingSwitchAction = null
        }
    )

    copyScheduleDialogState?.let { (sourceSchedule, direction) ->
        val classSecs = if (resolvedAccess.hasSchoolWideAccess) {
            sectionsByClass[sourceSchedule.className.trim()].orEmpty()
        } else {
            resolvedAccess.sectionsForClassAndSubject(
                sourceSchedule.className,
                sourceSchedule.subjectName,
                sourceSchedule.streamCode
            )
        }
        val allowedSet = if (resolvedAccess.hasSchoolWideAccess) null else classSecs.toSet()
        val candidates = remember(sourceSchedule, classSecs, effectiveSchedulePool, marks, direction, allowedSet) {
            ExamSectionCopyEngine.buildTermScheduleCopyCandidates(
                sourceSchedule = sourceSchedule,
                availableSections = classSecs,
                allSchedules = effectiveSchedulePool,
                allMarks = marks,
                direction = direction,
                allowedTargetSections = allowedSet
            )
        }
        val splitInfo = if (sourceSchedule.usesSplitMarks) {
            "Theory ${TermExaminationEngine.formatMarkNumber(sourceSchedule.effectiveTheoryMax)} + Prac ${TermExaminationEngine.formatMarkNumber(sourceSchedule.effectivePracticalMax)} = ${TermExaminationEngine.formatMarkNumber(sourceSchedule.maxMarks)}"
        } else {
            "पूर्णांक ${TermExaminationEngine.formatMarkNumber(sourceSchedule.maxMarks)} • उत्तीर्ण ${TermExaminationEngine.formatMarkNumber(sourceSchedule.passingMarks)}"
        }
        SectionSetupCopyDialog(
            visible = true,
            direction = direction,
            contextHeaderLabel = "${sourceSchedule.termEnum.hindiLabel} • कक्षा ${sourceSchedule.className} • ${sourceSchedule.subjectName}",
            activeSectionLabel = "कक्षा ${sourceSchedule.className}-${sourceSchedule.section}",
            sourceSetupSummaryText = splitInfo,
            candidates = candidates,
            onConfirm = { chosenSections, mode ->
                onCopyScheduleSetup(sourceSchedule, chosenSections, mode, direction, effectiveSchedulePool) { ok, _ ->
                    if (ok) copyScheduleDialogState = null
                }
            },
            onDismiss = { copyScheduleDialogState = null }
        )
    }

    if (showEntryQrScanner && !isStudentOrParentSelfView) {
        AdmitCardQrScannerDialog(
            initialTerm = selectedTerm,
            academicSession = mpbsePolicy.academicSession.ifBlank { settings.academicSession.ifBlank { "2026-27" } },
            students = students,
            admitCards = admitCards,
            studentStreams = studentStreams,
            schedules = activeSchedules,
            attendanceRecords = attendanceRecords,
            admitPolicy = admitCardPolicy,
            onDismiss = { showEntryQrScanner = false }
        )
    }

    pendingDeleteSchedulePair?.let { (sc, target) ->
        ExamDeleteConfirmationDialog(
            target = target,
            isLoadingMarksCount = isLoadingDeleteMarksCount,
            isSuperAdmin = isSuperAdminActor,
            isBusy = isBusy,
            onDismiss = { pendingDeleteSchedulePair = null },
            onConfirmSoftArchive = { reason ->
                onArchiveSchedule(sc, reason) { ok ->
                    if (ok) pendingDeleteSchedulePair = null
                }
            },
            onConfirmPermanentDelete = { reason ->
                onPermanentDeleteSchedule(sc, reason) { ok ->
                    if (ok) pendingDeleteSchedulePair = null
                }
            }
        )
    }
}
