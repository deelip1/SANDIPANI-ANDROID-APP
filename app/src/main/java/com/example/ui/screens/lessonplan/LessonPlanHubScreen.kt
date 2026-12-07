package com.example.ui.screens.lessonplan

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.LessonPlanFormatMode
import com.example.data.model.LessonPlanRecord
import com.example.data.model.SyllabusChapterEntry
import com.example.data.model.TeacherPermissionGrant
import com.example.util.AttendancePrintManager
import com.example.util.ExportManager
import com.example.util.ExportedArtifact
import com.example.util.LessonPlanAiUiState
import com.example.util.LessonPlanExportManager
import com.example.util.LessonPlanGenerationRequest
import com.example.util.TeacherClassAccessScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonPlanHubScreen(
    schoolName: String,
    academicSession: String,
    todayDateIso: String,
    isPrincipalOrAdmin: Boolean,
    currentUid: String,
    teacherName: String,
    teacherUniqueId: String,
    availableSections: List<String>,
    teacherAccessScope: TeacherClassAccessScope,
    assignedSubjectsForTeacher: List<String>,
    ownPermissionGrant: TeacherPermissionGrant?,
    lessonPlans: List<LessonPlanRecord>,
    customSyllabusChapters: List<SyllabusChapterEntry>,
    activePlan: LessonPlanRecord?,
    aiState: LessonPlanAiUiState,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit,
    onGeneratePlan: (LessonPlanGenerationRequest, List<Uri>, Uri?, () -> Unit) -> Unit,
    onRegeneratePlan: (() -> Unit) -> Unit,
    onSelectExistingPlan: (LessonPlanRecord) -> Unit,
    onUpdateDraft: (LessonPlanRecord) -> Unit,
    onSavePlan: (LessonPlanRecord) -> Unit,
    onDuplicatePlan: (LessonPlanRecord, String) -> Unit,
    onDeletePlan: (String) -> Unit,
    onSaveSyllabusChapter: (SyllabusChapterEntry) -> Unit,
    onDeleteSyllabusChapter: (String) -> Unit,
    onSaveArtifactPdf: (ExportedArtifact) -> Unit,
    onSaveArtifactDocx: (ExportedArtifact) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }

    val tabs = remember(isPrincipalOrAdmin) {
        listOf(
            "1. नया प्लान",
            "2. डायरी व प्रीव्यू",
            "3. सहेजे गए (${lessonPlans.size})",
            if (isPrincipalOrAdmin) "4. मॉनिटरिंग व पाठ्यक्रम" else "4. MP बोर्ड पाठ्यक्रम"
        )
    }

    LaunchedEffect(statusMessage, errorMessage) {
        val msg = errorMessage ?: statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    var localToastMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(localToastMessage) {
        val msg = localToastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            localToastMessage = null
        }
    }

    fun exportPdfAndAct(plan: LessonPlanRecord, mode: LessonPlanFormatMode, action: String) {
        LessonPlanExportManager.generateLessonPlanPdf(context, plan, mode)
            .onSuccess { artifact ->
                when (action) {
                    "PRINT" -> {
                        AttendancePrintManager.printPdfArtifact(context, artifact, artifact.displayName)
                            .onSuccess { localToastMessage = "प्रिंट डायलॉग खुल गया।" }
                            .onFailure { localToastMessage = it.localizedMessage ?: "प्रिंट प्रारंभ नहीं हो सका।" }
                    }
                    "DOWNLOAD" -> onSaveArtifactPdf(artifact)
                    "SHARE" -> {
                        ExportManager.shareExportedFile(
                            context,
                            artifact,
                            "दैनिक पाठ योजना — कक्षा ${plan.className}-${plan.section} (${plan.subjectName}: ${plan.chapterName})"
                        )
                    }
                }
            }
            .onFailure { localToastMessage = "PDF बनाने में त्रुटि: ${it.localizedMessage ?: "अज्ञात"}" }
    }

    fun exportDocxAndAct(plan: LessonPlanRecord, mode: LessonPlanFormatMode, download: Boolean) {
        LessonPlanExportManager.generateLessonPlanDocx(context, plan, mode)
            .onSuccess { artifact ->
                if (download) {
                    onSaveArtifactDocx(artifact)
                } else {
                    ExportManager.shareExportedFile(
                        context,
                        artifact,
                        "दैनिक पाठ योजना Word (.docx) — कक्षा ${plan.className}-${plan.section} (${plan.subjectName})"
                    )
                }
            }
            .onFailure { localToastMessage = "Word (.docx) बनाने में त्रुटि: ${it.localizedMessage ?: "अज्ञात"}" }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AI दैनिक पाठ योजना",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "सभी कक्षाएँ (Pre-Primary से 12) • MP बोर्ड / NCERT शिक्षक डायरी",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("lp_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium) },
                        modifier = Modifier.testTag("lp_tab_$index")
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp)) {
                    when (selectedTab) {
                        0 -> LessonPlanInputPanel(
                            schoolName = schoolName,
                            academicSession = academicSession,
                            todayDateIso = todayDateIso,
                            isPrincipalOrAdmin = isPrincipalOrAdmin,
                            teacherUid = currentUid,
                            teacherName = teacherName,
                            teacherUniqueId = teacherUniqueId,
                            availableSections = availableSections,
                            teacherAccessScope = teacherAccessScope,
                            assignedSubjectsForTeacher = assignedSubjectsForTeacher,
                            ownPermissionGrant = ownPermissionGrant,
                            customSyllabusChapters = customSyllabusChapters,
                            aiState = aiState,
                            onGenerate = { req, imgs, pdf ->
                                onGeneratePlan(req, imgs, pdf) {
                                    selectedTab = 1
                                }
                            },
                            onOpenPreviewTab = { selectedTab = 1 },
                            onShowMessage = { localToastMessage = it }
                        )

                        1 -> {
                            val canEdit = isPrincipalOrAdmin || activePlan == null || activePlan.teacherUid.isBlank() || activePlan.teacherUid == currentUid
                            LessonPlanPreviewAndEditPanel(
                                plan = activePlan,
                                isBusy = isBusy,
                                canEditPlan = canEdit,
                                onUpdateDraft = onUpdateDraft,
                                onSavePlan = onSavePlan,
                                onRegenerate = { onRegeneratePlan { selectedTab = 1 } },
                                onPrintPdf = { p, mode -> exportPdfAndAct(p, mode, "PRINT") },
                                onDownloadPdf = { p, mode -> exportPdfAndAct(p, mode, "DOWNLOAD") },
                                onSharePdf = { p, mode -> exportPdfAndAct(p, mode, "SHARE") },
                                onDownloadDocx = { p, mode -> exportDocxAndAct(p, mode, download = true) },
                                onShareDocx = { p, mode -> exportDocxAndAct(p, mode, download = false) },
                                onShowMessage = { localToastMessage = it }
                            )
                        }

                        2 -> LessonPlanHistoryPanel(
                            plans = lessonPlans,
                            todayDateIso = todayDateIso,
                            isPrincipalOrAdmin = isPrincipalOrAdmin,
                            currentUid = currentUid,
                            onOpenPlan = { plan ->
                                onSelectExistingPlan(plan)
                                selectedTab = 1
                            },
                            onDuplicateForToday = { plan, date ->
                                onDuplicatePlan(plan, date)
                                selectedTab = 1
                            },
                            onExportPdf = { plan, mode -> exportPdfAndAct(plan, mode, "DOWNLOAD") },
                            onDeletePlan = onDeletePlan
                        )

                        else -> LessonPlanMonitoringAndSyllabusPanel(
                            allPlans = lessonPlans,
                            customSyllabusChapters = customSyllabusChapters,
                            isPrincipalOrAdmin = isPrincipalOrAdmin,
                            isBusy = isBusy,
                            onSaveSyllabusChapter = onSaveSyllabusChapter,
                            onDeleteSyllabusChapter = onDeleteSyllabusChapter
                        )
                    }
                }
            }
        }
    }
}
