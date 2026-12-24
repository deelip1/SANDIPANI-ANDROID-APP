package com.example.ui.screens.fln

import android.content.Context
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.EffectivePermissions
import com.example.data.model.FLN_CLASSES
import com.example.data.model.FlnAiAssessmentMaterial
import com.example.data.model.FlnAssessmentPeriod
import com.example.data.model.FlnAssessmentRecord
import com.example.data.model.FlnCompetencyColumn
import com.example.data.model.FlnDateClock
import com.example.data.model.FlnFrameworkConfig
import com.example.data.model.FlnOriginalFormsCatalog
import com.example.data.model.FlnRemedialPlanDetail
import com.example.data.model.FlnSubject
import com.example.data.model.FlnSupportRecord
import com.example.data.model.FlnSupportRecordType
import com.example.data.model.FlnSupportStatus
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.UserPermissionOverrideDoc
import com.example.ui.components.ExamClassSubjectSectionBar
import com.example.ui.components.ExamSectionTabItem
import com.example.ui.components.TeacherZeroExamAllocationsEmptyCard
import com.example.ui.components.UnsavedExamMarksConfirmationDialog
import com.example.util.ExamClassSubjectGroup
import com.example.util.ExamTeacherAccessResolver
import com.example.util.ExportedArtifact
import com.example.util.FlnAiUiState
import com.example.util.FlnAnalyticsEngine
import com.example.util.FlnLearningGapItem
import com.example.util.FlnMaterialRequest
import com.example.util.FlnOriginalHeaderMetadata
import com.example.util.FlnPdfAndExcelExporter
import com.example.util.FlnRemedialPlanRequest
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot

/**
 * Main Menu: "FLN – बुनियादी साक्षरता एवं संख्यात्मक ज्ञान" (Classes 1–5)
 * Unifies all 16 FLN capabilities with strict teacher RBAC, real Firestore persistence,
 * exact 6-page original PDF register printing (H1, M1, H2, M2, H3, M3), Excel export,
 * Firebase AI Logic material & remedial planning, and Student FLN Report Cards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlnHubScreen(
    schoolName: String,
    academicSession: String,
    ownerId: String,
    currentUid: String,
    currentUserName: String,
    isPrincipalOrAdmin: Boolean,
    teacherAccessScope: TeacherClassAccessScope,
    assignedSubjectsForTeacher: List<String>,
    ownPermissionGrant: TeacherPermissionGrant?,
    allStudents: List<Student>,
    frameworks: List<FlnFrameworkConfig>,
    assessments: List<FlnAssessmentRecord>,
    supportRecords: List<FlnSupportRecord>,
    materialAiState: FlnAiUiState<FlnAiAssessmentMaterial>,
    remedialAiState: FlnAiUiState<FlnRemedialPlanDetail>,
    savingStudentId: String?,
    statusMessage: String?,
    onClearStatusMessage: () -> Unit,
    onRecordStudentCompetency: (
        period: String,
        dateDdMmYyyy: String,
        weekLabel: String,
        dayLabel: String,
        monthLabel: String,
        student: Student,
        subject: FlnSubject,
        highestLevel: Int,
        evidenceNote: String,
        teacherRemarks: String,
        parentGuidance: String,
        nextAssessmentDate: String,
        existing: FlnAssessmentRecord?
    ) -> Unit,
    onGenerateMaterial: (FlnMaterialRequest) -> Unit,
    onSaveMaterial: (FlnAiAssessmentMaterial) -> Unit,
    onGenerateRemedial: (FlnRemedialPlanRequest) -> Unit,
    onSaveRemedial: (className: String, section: String, subject: FlnSubject, studentId: String, targetLevel: Int, plan: FlnRemedialPlanDetail) -> Unit,
    onSaveGroupOverride: (Student, FlnSubject, String, String) -> Unit,
    onSaveReminder: (className: String, section: String, subject: String, title: String, category: String, dueDate: String, notes: String) -> Unit,
    onUpdateSupportStatus: (FlnSupportRecord, FlnSupportStatus) -> Unit,
    onDeleteSupportRecord: (String) -> Unit,
    onSaveSchoolMeta: (jsk: String, janShikshak: String, week: String, day: String) -> Unit,
    onSaveClass45Framework: (className: String, subject: FlnSubject, titleHi: String, cols: List<FlnCompetencyColumn>) -> Unit,
    onSaveArtifactPdf: (ExportedArtifact) -> Unit,
    onSaveArtifactExcel: (ExportedArtifact) -> Unit,
    onBack: () -> Unit,
    effectiveRole: StaffRole = if (isPrincipalOrAdmin) StaffRole.PRINCIPAL else StaffRole.TEACHER,
    currentTeacherIdentity: TeacherIdentitySnapshot = TeacherIdentitySnapshot(authUid = currentUid),
    teacherSubjectMappings: List<TeacherSubjectMapping> = emptyList(),
    classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
    ownUserPermissionOverride: UserPermissionOverrideDoc? = null,
    staffProfile: StaffProfile? = null,
    resolvedAcademicDataScope: AcademicDataScopeOverride? = null,
    schoolSettings: SchoolSettings = SchoolSettings(),
    effectivePermissions: EffectivePermissions = EffectivePermissions.from(SchoolSettings(), effectiveRole)
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearStatusMessage()
        }
    }

    val resolvedAccess = remember(
        effectiveRole, effectivePermissions, schoolSettings, currentTeacherIdentity,
        teacherSubjectMappings, classTeacherAssignments, teacherAccessScope,
        ownUserPermissionOverride, staffProfile, resolvedAcademicDataScope, isPrincipalOrAdmin
    ) {
        ExamTeacherAccessResolver.resolve(
            module = AppModuleKey.FLN,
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
            allowedClassesFilter = FLN_CLASSES.toSet()
        )
    }
    val hasSchoolWideFlnAccess = resolvedAccess.hasSchoolWideAccess || ownPermissionGrant?.globalMarkAttendance == true

    val allowedClasses = remember(hasSchoolWideFlnAccess, resolvedAccess) {
        if (hasSchoolWideFlnAccess) {
            FLN_CLASSES
        } else {
            val fromAlloc = resolvedAccess.allocations.map { it.className.filter { ch -> ch.isDigit() } }
            val fromHomeroom = resolvedAccess.homeroomSections.map { it.normalizedClass.filter { ch -> ch.isDigit() } }
            (fromAlloc + fromHomeroom)
                .filter { it in FLN_CLASSES }
                .distinct()
                .sortedBy { it.toIntOrNull() ?: 99 }
        }
    }

    var selectedClass by remember(allowedClasses) {
        mutableStateOf(allowedClasses.firstOrNull() ?: "1")
    }
    var selectedSubject by remember { mutableStateOf(FlnSubject.HINDI) }
    var selectedPeriod by remember { mutableStateOf(FlnAssessmentPeriod.BASELINE.name) }
    var activeTab by remember { mutableIntStateOf(0) }
    var pendingRemedialGap by remember { mutableStateOf<FlnLearningGapItem?>(null) }

    val classStudentsAll = remember(allStudents, selectedClass) {
        FlnAnalyticsEngine.filterFlnStudents(allStudents, selectedClass)
    }
    val availableSections = remember(classStudentsAll) {
        classStudentsAll.map { it.section.ifBlank { "A" } }.distinct().sorted().ifEmpty { listOf("A") }
    }
    val allowedSections = remember(hasSchoolWideFlnAccess, selectedClass, selectedSubject, availableSections, resolvedAccess) {
        if (hasSchoolWideFlnAccess) {
            availableSections
        } else {
            val bySubj = resolvedAccess.sectionsForClassAndSubject(selectedClass, selectedSubject.name)
            val byClass = resolvedAccess.sectionsForClass(selectedClass)
            (bySubj + byClass).distinct().sorted().ifEmpty { emptyList() }
        }
    }
    var selectedSection by remember(selectedClass, allowedSections, hasSchoolWideFlnAccess) {
        mutableStateOf(
            if (hasSchoolWideFlnAccess && allowedSections.size > 1) "ALL"
            else allowedSections.firstOrNull() ?: "A"
        )
    }

    // Dirty/unsaved state guard for Individual Editor switching
    var hasUnsavedIndividualChanges by remember { mutableStateOf(false) }
    var flushUnsavedIndividualLambda by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingSwitchLabel by remember { mutableStateOf("") }
    var pendingSwitchAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun requestSafeSwitch(targetLabel: String, action: () -> Unit) {
        if (activeTab == 1 && hasUnsavedIndividualChanges) {
            pendingSwitchLabel = targetLabel
            pendingSwitchAction = action
        } else {
            action()
        }
    }

    val schoolMeta = remember(frameworks) { frameworks.firstOrNull { it.className == "SCHOOL_META" } }
    val activeDateDdMmYyyy = remember { FlnDateClock.todayDdMmYyyy() }
    val activeMonthHi = remember { FlnDateClock.currentHindiMonth() }
    val activeWeek = schoolMeta?.defaultWeek.orEmpty()
    val activeDay = schoolMeta?.defaultDay.orEmpty()

    val scopedStudents = remember(allStudents, selectedClass, selectedSection, allowedSections, hasSchoolWideFlnAccess) {
        val base = FlnAnalyticsEngine.filterFlnStudents(allStudents, selectedClass, selectedSection)
        if (hasSchoolWideFlnAccess || selectedSection != "ALL") base
        else base.filter { it.section.trim().ifBlank { "A" }.uppercase() in allowedSections.map { s -> s.uppercase() } }
    }
    val allFlnStudents = remember(allStudents, allowedClasses, hasSchoolWideFlnAccess, resolvedAccess) {
        val base = FlnAnalyticsEngine.filterFlnStudents(allStudents)
        if (hasSchoolWideFlnAccess) base
        else base.filter { stu ->
            val cls = FlnAnalyticsEngine.normalizeClassDigit(stu.className)
            val sec = stu.section.trim().ifBlank { "A" }
            cls in allowedClasses && resolvedAccess.canViewEntry(cls, sec)
        }
    }

    val activeTemplate = remember(selectedClass, selectedSubject, frameworks) {
        FlnOriginalFormsCatalog.resolveTemplate(selectedClass, selectedSubject, frameworks)
    }
    val registerRows = remember(scopedStudents, assessments, activeTemplate, selectedPeriod) {
        FlnAnalyticsEngine.buildRegisterRows(scopedStudents, assessments, activeTemplate, selectedPeriod)
    }
    val canEditActiveClass = remember(hasSchoolWideFlnAccess, selectedClass, selectedSection, selectedSubject, allowedSections, resolvedAccess) {
        if (hasSchoolWideFlnAccess) true
        else if (selectedSection == "ALL") {
            allowedSections.any { sec ->
                resolvedAccess.canEditMarksOrSetup(selectedClass, sec, selectedSubject.name) ||
                    resolvedAccess.isHomeroomClassTeacher(selectedClass, sec)
            }
        } else {
            resolvedAccess.canEditMarksOrSetup(selectedClass, selectedSection, selectedSubject.name) ||
                resolvedAccess.isHomeroomClassTeacher(selectedClass, selectedSection)
        }
    }

    // Build section tab pills with live assessed/total progress counts
    val sectionTabItems = remember(allowedSections, allStudents, assessments, selectedClass, selectedSubject, selectedPeriod) {
        allowedSections.map { sec ->
            val secStudents = FlnAnalyticsEngine.filterFlnStudents(allStudents, selectedClass, sec)
            val secIds = secStudents.map { it.id }.toSet()
            val assessedCount = assessments.count { rec ->
                rec.studentId in secIds &&
                    rec.assessmentPeriod.equals(selectedPeriod, ignoreCase = true) &&
                    rec.subjectEnum == selectedSubject &&
                    rec.assessed
            }
            ExamSectionTabItem(
                section = sec,
                enteredCount = assessedCount,
                totalCount = secStudents.size,
                statusLabel = if (secStudents.isNotEmpty() && assessedCount >= secStudents.size) "COMPLETED" else "DRAFT",
                isLocked = false
            )
        }
    }
    val activeGroupForBar = remember(selectedClass, selectedSubject, allowedSections) {
        ExamClassSubjectGroup(
            className = selectedClass,
            subjectName = selectedSubject.labelHi,
            canonicalSubjectKey = selectedSubject.name,
            sections = allowedSections,
            isAssignedViaMapping = !hasSchoolWideFlnAccess
        )
    }

    val dashboardSummary = remember(allFlnStudents, assessments, selectedClass, selectedSubject, selectedPeriod, frameworks) {
        FlnAnalyticsEngine.computeDashboardSummary(
            students = allFlnStudents,
            assessments = assessments,
            selectedClass = selectedClass,
            selectedSubject = selectedSubject,
            selectedPeriod = selectedPeriod,
            savedFrameworks = frameworks
        )
    }
    val learningGaps = remember(scopedStudents, assessments, selectedSubject, frameworks, selectedPeriod) {
        FlnAnalyticsEngine.analyzeLearningGaps(scopedStudents, assessments, selectedSubject, frameworks, selectedPeriod)
    }
    val learningGroups = remember(scopedStudents, assessments, selectedSubject, supportRecords, frameworks) {
        FlnAnalyticsEngine.buildLearningGroups(scopedStudents, assessments, selectedSubject, supportRecords, frameworks)
    }

    val headerMeta = FlnOriginalHeaderMetadata(
        schoolName = schoolName,
        janShikshaKendra = schoolMeta?.janShikshaKendra.orEmpty(),
        janShikshakName = schoolMeta?.janShikshakName.orEmpty(),
        weekLabel = activeWeek,
        dayLabel = activeDay,
        monthLabel = activeMonthHi,
        dateDdMmYyyy = activeDateDdMmYyyy,
        sectionLabel = if (selectedSection == "ALL") "" else selectedSection,
        academicSession = academicSession
    )
    val periodLabel = FlnAssessmentPeriod.safeValueOf(selectedPeriod).labelHi

    val tabs = listOf(
        "डैशबोर्ड",
        "आकलन रजिस्टर",
        "मूल PDF / Excel",
        "कमी व समूह",
        "AI सामग्री",
        "उपचारात्मक योजना",
        "प्रगति व रिपोर्ट कार्ड",
        "रिमाइंडर",
        "सेटिंग्स"
    )

    fun printPdfArtifact(artifact: ExportedArtifact) {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(artifact.displayName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    artifact.file.inputStream().use { input ->
                        java.io.FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage ?: "PDF print failed")
                }
            }
        }
        pm.print(artifact.displayName, adapter, null)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("FLN – बुनियादी साक्षरता एवं संख्यात्मक ज्ञान", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "कक्षा 1–5 • MP बोर्ड / NCERT • ${activeTemplate.formCode} ($periodLabel)",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("fln_back_btn")) {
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
        ) {
            if (!hasSchoolWideFlnAccess && allowedClasses.isEmpty()) {
                TeacherZeroExamAllocationsEmptyCard(
                    moduleTitleHi = "FLN (कक्षा 1–5) आकलन",
                    teacherName = currentUserName,
                    onBack = onBack
                )
                return@Scaffold
            }

            // Global Compact Filter Bar (Class 1–5, Subject Hindi/Math, Period, + Multi-Section Progress Pills)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allowedClasses.forEach { cls ->
                        FilterChip(
                            selected = selectedClass == cls,
                            onClick = { requestSafeSwitch("कक्षा $cls") { selectedClass = cls } },
                            label = { Text("कक्षा $cls") },
                            modifier = Modifier.testTag("fln_class_$cls")
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlnSubject.entries.forEach { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { requestSafeSwitch(subj.labelHi) { selectedSubject = subj } },
                            label = { Text("${subj.labelHi} (${subj.codePrefix}$selectedClass)") },
                            modifier = Modifier.testTag("fln_subject_${subj.name}")
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    FlnAssessmentPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = selectedPeriod == p.name,
                            onClick = { requestSafeSwitch(p.labelHi) { selectedPeriod = p.name } },
                            label = { Text(p.labelHi.substringBefore(" (")) }
                        )
                    }
                }

                if (sectionTabItems.isNotEmpty()) {
                    ExamClassSubjectSectionBar(
                        groups = emptyList(),
                        selectedGroup = activeGroupForBar,
                        onSelectGroup = {},
                        sectionTabs = sectionTabItems,
                        selectedSection = selectedSection,
                        isCombinedAllSectionsSelected = selectedSection == "ALL",
                        showCombinedOption = allowedSections.size >= 2,
                        onSelectSection = { sec ->
                            requestSafeSwitch("कक्षा $selectedClass-$sec") { selectedSection = sec }
                        },
                        onSelectCombinedAllSections = {
                            requestSafeSwitch("सभी मेरे सेक्शन") { selectedSection = "ALL" }
                        },
                        headerTitleHi = "कक्षा $selectedClass • ${selectedSubject.labelHi} • अनुभाग प्रगति"
                    )
                }
            }

            ScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 8.dp) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        text = { Text(title, fontWeight = if (activeTab == idx) FontWeight.Bold else FontWeight.Normal) },
                        modifier = Modifier.testTag("fln_tab_$idx")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    when (activeTab) {
                        0 -> FlnDashboardPanel(
                            summary = dashboardSummary,
                            template = activeTemplate,
                            selectedSubject = selectedSubject,
                            onJumpToRegister = { activeTab = 1 },
                            onJumpToOriginalPdf = { activeTab = 2 }
                        )
                        1 -> FlnAssessmentRegisterPanel(
                            template = activeTemplate,
                            rows = registerRows,
                            allAssessmentsForClass = assessments.filter {
                                FlnAnalyticsEngine.normalizeClassDigit(it.className) == selectedClass &&
                                    it.subjectEnum == selectedSubject
                            },
                            periodLabel = periodLabel,
                            canEdit = canEditActiveClass,
                            savingStudentId = savingStudentId,
                            onQuickTickStudent = { row, newLevel ->
                                onRecordStudentCompetency(
                                    selectedPeriod, activeDateDdMmYyyy, activeWeek, activeDay, activeMonthHi,
                                    row.student, selectedSubject, newLevel, "", "", "", "", row.assessment
                                )
                            },
                            onSaveDetailedStudent = { row, lvl, ev, rem, guide, nextDt ->
                                onRecordStudentCompetency(
                                    selectedPeriod, activeDateDdMmYyyy, activeWeek, activeDay, activeMonthHi,
                                    row.student, selectedSubject, lvl, ev, rem, guide, nextDt, row.assessment
                                )
                            },
                            canEditStudentRow = { stu ->
                                if (hasSchoolWideFlnAccess) true
                                else {
                                    val stuCls = FlnAnalyticsEngine.normalizeClassDigit(stu.className).ifBlank { selectedClass }
                                    val stuSec = stu.section.trim().ifBlank { "A" }
                                    resolvedAccess.canEditMarksOrSetup(stuCls, stuSec, selectedSubject.name) ||
                                        resolvedAccess.isHomeroomClassTeacher(stuCls, stuSec)
                                }
                            },
                            onDirtyStateChanged = { dirty, flush ->
                                hasUnsavedIndividualChanges = dirty
                                flushUnsavedIndividualLambda = flush
                            }
                        )
                        2 -> FlnOriginalReportsAndPreviewPanel(
                            template = activeTemplate,
                            rows = registerRows,
                            headerMeta = headerMeta,
                            periodLabel = periodLabel,
                            allowedClasses = allowedClasses,
                            scopeSummaryLabel = if (selectedSection == "ALL") {
                                "संयुक्त अनुभाग दृश्य: कक्षा $selectedClass (${allowedSections.joinToString(", ")}) • ${registerRows.size} विद्यार्थी"
                            } else {
                                "चयनित अनुभाग: कक्षा $selectedClass-$selectedSection • ${registerRows.size} विद्यार्थी"
                            },
                            onSelectQuickTemplate = { cls, subj ->
                                if (cls in allowedClasses) {
                                    selectedClass = cls
                                    selectedSubject = subj
                                }
                            },
                            onExportOriginalPdf = { printDirectly ->
                                FlnPdfAndExcelExporter.generateOriginalRegisterPdf(
                                    context = context,
                                    template = activeTemplate,
                                    rows = registerRows,
                                    meta = headerMeta,
                                    periodLabel = periodLabel
                                ).onSuccess { artifact ->
                                    if (printDirectly) printPdfArtifact(artifact) else onSaveArtifactPdf(artifact)
                                }
                            },
                            onExportExcelXlsx = {
                                FlnPdfAndExcelExporter.generateRegisterExcelXlsx(
                                    context = context,
                                    template = activeTemplate,
                                    rows = registerRows,
                                    meta = headerMeta,
                                    periodLabel = periodLabel
                                ).onSuccess { onSaveArtifactExcel(it) }
                            },
                            onExportSchoolConsolidatedPdf = {
                                val sections = dashboardSummary.classWiseRows.map { r ->
                                    "कक्षा ${r.className} (नामांकन: ${r.enrolled})" to
                                        "हिंदी आकलित: ${r.hindiAssessed} (उपचार आवश्यक: ${r.hindiRemedial})  |  गणित आकलित: ${r.mathAssessed} (उपचार आवश्यक: ${r.mathRemedial})  |  पूर्णता: ${"%.1f".format(r.completionPercent)}%"
                                }
                                FlnPdfAndExcelExporter.generateHindiDocumentPdf(
                                    context = context,
                                    schoolName = schoolName,
                                    headingHi = "स्कूल समेकित FLN प्रगति रिपोर्ट (कक्षा 1 से 5)",
                                    subHeadingHi = "सत्र $academicSession • अवधि: $periodLabel",
                                    sections = sections,
                                    filePrefix = "FLN_School_Consolidated"
                                ).onSuccess { onSaveArtifactPdf(it) }
                            }
                        )
                        3 -> FlnLearningGapsAndGroupsPanel(
                            gaps = learningGaps,
                            groups = learningGroups,
                            selectedSubject = selectedSubject,
                            canEdit = canEditActiveClass,
                            onCreateRemedialForGap = { gap ->
                                pendingRemedialGap = gap
                                activeTab = 5
                            },
                            onAdjustStudentGroup = { stu, groupKey, groupName ->
                                onSaveGroupOverride(stu, selectedSubject, groupKey, groupName)
                            }
                        )
                        4 -> FlnAiMaterialPanel(
                            template = activeTemplate,
                            aiState = materialAiState,
                            savedMaterials = supportRecords.filter { it.recordTypeEnum == FlnSupportRecordType.AI_MATERIAL },
                            onGenerate = onGenerateMaterial,
                            onSaveMaterial = onSaveMaterial,
                            onExportMaterialPdf = { mat ->
                                FlnPdfAndExcelExporter.generateAssessmentMaterialPdf(context, schoolName, mat)
                                    .onSuccess { onSaveArtifactPdf(it) }
                            },
                            onDeleteMaterial = onDeleteSupportRecord
                        )
                        5 -> FlnRemedialPlanPanel(
                            template = activeTemplate,
                            section = if (selectedSection == "ALL") "A" else selectedSection,
                            gaps = learningGaps,
                            preselectedGap = pendingRemedialGap,
                            aiState = remedialAiState,
                            savedPlans = supportRecords.filter { it.recordTypeEnum == FlnSupportRecordType.REMEDIAL_PLAN },
                            onGeneratePlan = onGenerateRemedial,
                            onSavePlan = { stuId, tgtLvl, plan ->
                                onSaveRemedial(
                                    selectedClass,
                                    if (selectedSection == "ALL") "A" else selectedSection,
                                    selectedSubject,
                                    stuId,
                                    tgtLvl,
                                    plan
                                )
                            },
                            onExportPlanPdf = { plan ->
                                FlnPdfAndExcelExporter.generateRemedialPlanPdf(context, schoolName, plan)
                                    .onSuccess { onSaveArtifactPdf(it) }
                            },
                            onDeletePlan = onDeleteSupportRecord
                        )
                        6 -> FlnProgressAndReportCardPanel(
                            students = scopedStudents,
                            allAssessments = assessments,
                            selectedSubject = selectedSubject,
                            savedFrameworks = frameworks,
                            onExportStudentReportCardPdf = { stu ->
                                val cleanCls = FlnAnalyticsEngine.normalizeClassDigit(stu.className).ifBlank { "1" }
                                val hiTpl = FlnOriginalFormsCatalog.resolveTemplate(cleanCls, FlnSubject.HINDI, frameworks)
                                val maTpl = FlnOriginalFormsCatalog.resolveTemplate(cleanCls, FlnSubject.MATH, frameworks)
                                val hiFiveQ = FlnAnalyticsEngine.buildFiveQuestionsForStudent(stu, assessments, FlnSubject.HINDI, frameworks)
                                val maFiveQ = FlnAnalyticsEngine.buildFiveQuestionsForStudent(stu, assessments, FlnSubject.MATH, frameworks)
                                val hiProg = FlnAnalyticsEngine.compareProgress(listOf(stu), assessments, FlnSubject.HINDI, frameworks).first()
                                val maProg = FlnAnalyticsEngine.compareProgress(listOf(stu), assessments, FlnSubject.MATH, frameworks).first()
                                val latestHi = FlnAnalyticsEngine.latestAssessedMap(assessments, FlnSubject.HINDI)[stu.id]
                                val latestMa = FlnAnalyticsEngine.latestAssessedMap(assessments, FlnSubject.MATH)[stu.id]
                                FlnPdfAndExcelExporter.generateStudentReportCardPdf(
                                    context = context,
                                    schoolName = schoolName,
                                    academicSession = academicSession,
                                    student = stu,
                                    hindiFiveQ = hiFiveQ,
                                    mathFiveQ = maFiveQ,
                                    hindiProgress = hiProg,
                                    mathProgress = maProg,
                                    latestHindi = latestHi,
                                    latestMath = latestMa,
                                    hindiMaxLevel = hiTpl.maxLevel,
                                    mathMaxLevel = maTpl.maxLevel
                                ).onSuccess { onSaveArtifactPdf(it) }
                            }
                        )
                        7 -> FlnRemindersPanel(
                            reminders = supportRecords.filter { it.recordTypeEnum == FlnSupportRecordType.REMINDER },
                            pendingAssessmentCount = dashboardSummary.notAssessedCount,
                            remedialNeededCount = dashboardSummary.remedialNeededCount,
                            selectedClass = selectedClass,
                            selectedSection = if (selectedSection == "ALL") "A" else selectedSection,
                            selectedSubject = selectedSubject,
                            onCreateReminder = { title, cat, due, notes ->
                                onSaveReminder(
                                    selectedClass,
                                    if (selectedSection == "ALL") "A" else selectedSection,
                                    selectedSubject.name,
                                    title,
                                    cat,
                                    due,
                                    notes
                                )
                            },
                            onUpdateStatus = onUpdateSupportStatus,
                            onDeleteReminder = onDeleteSupportRecord
                        )
                        8 -> FlnSettingsAndFrameworkPanel(
                            isPrincipalOrAdmin = hasSchoolWideFlnAccess,
                            savedFrameworks = frameworks,
                            onSaveSchoolMeta = onSaveSchoolMeta,
                            onSaveClass45Framework = onSaveClass45Framework
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    UnsavedExamMarksConfirmationDialog(
        visible = pendingSwitchAction != null,
        pendingTargetLabel = pendingSwitchLabel,
        onSaveAndSwitch = {
            flushUnsavedIndividualLambda?.invoke()
            hasUnsavedIndividualChanges = false
            val action = pendingSwitchAction
            pendingSwitchAction = null
            action?.invoke()
        },
        onDiscardAndSwitch = {
            hasUnsavedIndividualChanges = false
            val action = pendingSwitchAction
            pendingSwitchAction = null
            action?.invoke()
        },
        onDismiss = { pendingSwitchAction = null }
    )
}
