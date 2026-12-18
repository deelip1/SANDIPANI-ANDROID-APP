package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.StaffRole
import com.example.data.model.TeacherArrangement
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.data.model.lessonPlanClassSortOrder
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TimetablePdfPreviewDialog
import com.example.ui.components.ZoomableContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.OnSaffronContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.viewmodel.SchoolViewModel
import com.example.util.ClassSectionKey
import com.example.util.DailyScheduleSnapshot
import com.example.util.EffectivePeriodSlot
import com.example.util.ExportedArtifact
import com.example.util.LowAttendanceExportHelper
import com.example.util.PeriodLiveStatus
import com.example.util.ResolvedTimetableSlot
import com.example.util.TeacherClassAccessScope
import com.example.util.TeacherIdentitySnapshot
import com.example.util.TimetableArrangementEngine
import com.example.util.TimetableExportHelper
import com.example.util.TimetableScheduleHelper
import com.example.util.TimetableViewPerspective
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-featured Daily Timetable section where Students, Parents, Teachers, and Administrators
 * view their live daily class schedule fetched from Firestore (`timetable_entries`),
 * automatically personalized to their assigned Grade or Subject with Mon–Sat switching and
 * real-time "Live Now" / "Up Next" period highlights.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimetableScreen(
    effectiveRole: StaffRole,
    userDisplayName: String,
    classes: List<String>,
    sections: List<String>,
    timetableEntries: List<TimetableEntry>,
    teacherSubjectMappings: List<TeacherSubjectMapping>,
    teacherIdentity: TeacherIdentitySnapshot,
    teacherAccessScope: TeacherClassAccessScope,
    assignedGradeForUser: ClassSectionKey?,
    assignedSubjectsForTeacher: List<String>,
    isPrincipalOrAdmin: Boolean,
    initialClass: String? = null,
    initialSection: String? = null,
    initialSubject: String? = null,
    onBack: (() -> Unit)? = null,
    onOpenAdminTimetableEditor: (() -> Unit)? = null,
    teacherArrangements: List<TeacherArrangement> = emptyList(),
    selectedDateIso: String = SchoolViewModel.todayIso(),
    schoolName: String = SCHOOL_FULL_NAME_HI,
    timetableConfig: TimetableConfig = TimetableConfig(),
    onDownloadPdf: ((ExportedArtifact) -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var previewPdfArtifact by remember { mutableStateOf<Pair<ExportedArtifact, String>?>(null) }
    var isExportingPdf by remember { mutableStateOf(false) }

    val allAssignedClassSections = remember(
        teacherAccessScope, teacherSubjectMappings, timetableEntries,
        teacherIdentity, userDisplayName, assignedGradeForUser
    ) {
        TimetableScheduleHelper.resolveAllAssignedClassSections(
            teacherAccessScope = teacherAccessScope,
            mappings = teacherSubjectMappings,
            timetableEntries = timetableEntries,
            teacherIdentity = teacherIdentity,
            teacherDisplayName = userDisplayName,
            assignedGradeForUser = assignedGradeForUser
        )
    }

    val effectiveClasses = remember(classes, timetableEntries, allAssignedClassSections, teacherSubjectMappings) {
        val fromEntries = timetableEntries.map { it.className.trim() }.filter { it.isNotBlank() }
        val fromAssigned = allAssignedClassSections.map { it.normalizedClass }
        val fromMappings = teacherSubjectMappings.filter { it.active }.map { it.className.trim() }.filter { it.isNotBlank() }
        (classes.ifEmpty { SCHOOL_CLASSES } + SCHOOL_CLASSES + fromAssigned + fromMappings + fromEntries)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedWith(compareBy({ lessonPlanClassSortOrder(it) }, { it }))
    }
    val effectiveSections = remember(sections, timetableEntries, allAssignedClassSections) {
        val fromEntries = timetableEntries.map { it.section.trim() }.filter { it.isNotBlank() }
        val fromAssigned = allAssignedClassSections.map { it.normalizedSection }
        (sections.ifEmpty { SCHOOL_SECTIONS } + fromAssigned + fromEntries)
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    val availableSubjects = remember(assignedSubjectsForTeacher, timetableEntries, teacherSubjectMappings) {
        TimetableScheduleHelper.collectAvailableSubjects(
            assignedSubjects = assignedSubjectsForTeacher,
            timetableEntries = timetableEntries,
            mappings = teacherSubjectMappings
        )
    }

    val (todayDay, isTodaySunday) = remember { TimetableScheduleHelper.resolveTodaySchoolDay() }
    val nowMinutes = remember { TimetableScheduleHelper.currentMinutesOfDay() }

    val defaultPerspective = remember(initialClass, initialSubject, effectiveRole) {
        when {
            !initialSubject.isNullOrBlank() -> TimetableViewPerspective.BY_SUBJECT
            !initialClass.isNullOrBlank() -> TimetableViewPerspective.BY_GRADE
            effectiveRole == StaffRole.STUDENT || effectiveRole == StaffRole.PARENT || effectiveRole == StaffRole.TEACHER ->
                TimetableViewPerspective.MY_SCHEDULE
            else -> TimetableViewPerspective.BY_GRADE
        }
    }

    var perspective by remember(defaultPerspective) { mutableStateOf(defaultPerspective) }
    var selectedDay by remember { mutableStateOf(todayDay) }
    var selectedClass by remember(initialClass, assignedGradeForUser, allAssignedClassSections, effectiveClasses) {
        mutableStateOf(
            initialClass?.takeIf { it.isNotBlank() }
                ?: assignedGradeForUser?.normalizedClass?.takeIf { it.isNotBlank() }
                ?: allAssignedClassSections.firstOrNull()?.normalizedClass
                ?: effectiveClasses.firstOrNull()
                ?: "1"
        )
    }
    var selectedSection by remember(initialSection, assignedGradeForUser, allAssignedClassSections, effectiveSections) {
        mutableStateOf(
            initialSection?.takeIf { it.isNotBlank() }
                ?: assignedGradeForUser?.normalizedSection?.takeIf { it.isNotBlank() }
                ?: allAssignedClassSections.firstOrNull()?.normalizedSection
                ?: effectiveSections.firstOrNull()
                ?: "A"
        )
    }
    var selectedSubject by remember(initialSubject, assignedSubjectsForTeacher, availableSubjects) {
        mutableStateOf(
            initialSubject?.takeIf { it.isNotBlank() }
                ?: assignedSubjectsForTeacher.firstOrNull()
                ?: availableSubjects.firstOrNull()
                ?: ""
        )
    }
    var subjectGradeFilter by remember { mutableStateOf("ALL") }
    var teacherMySubjectFilter by remember { mutableStateOf("ALL") }
    var teacherAssignedClassFilter by remember { mutableStateOf<ClassSectionKey?>(null) }

    val filteredWeekEntries = remember(
        timetableEntries,
        perspective,
        effectiveRole,
        selectedClass,
        selectedSection,
        selectedSubject,
        subjectGradeFilter,
        teacherIdentity,
        userDisplayName,
        assignedSubjectsForTeacher,
        teacherAccessScope,
        assignedGradeForUser,
        teacherMySubjectFilter,
        teacherAssignedClassFilter
    ) {
        val pickedAssignedClass = teacherAssignedClassFilter
        val base = if (perspective == TimetableViewPerspective.MY_SCHEDULE &&
            effectiveRole == StaffRole.TEACHER &&
            pickedAssignedClass != null
        ) {
            // Show complete class timetable for the chosen assigned class-section
            timetableEntries.filter { pickedAssignedClass.matches(it.className, it.section) }
        } else {
            TimetableScheduleHelper.filterEntriesForPerspective(
                entries = timetableEntries,
                perspective = perspective,
                effectiveRole = effectiveRole,
                selectedClass = if (perspective == TimetableViewPerspective.BY_SUBJECT) subjectGradeFilter else selectedClass,
                selectedSection = selectedSection,
                selectedSubject = selectedSubject,
                teacherIdentity = teacherIdentity,
                teacherDisplayName = userDisplayName,
                teacherAssignedSubjects = assignedSubjectsForTeacher,
                teacherAccessScope = teacherAccessScope,
                assignedGradeForUser = assignedGradeForUser
            )
        }
        if (perspective == TimetableViewPerspective.MY_SCHEDULE && teacherMySubjectFilter != "ALL") {
            base.filter { TimetableScheduleHelper.subjectMatches(it.subjectName, teacherMySubjectFilter) }
        } else {
            base
        }
    }

    val pdfSubtitle = remember(
        perspective, effectiveRole, userDisplayName, selectedClass, selectedSection,
        selectedSubject, teacherAssignedClassFilter
    ) {
        when (perspective) {
            TimetableViewPerspective.MY_SCHEDULE -> when {
                teacherAssignedClassFilter != null -> "Class_${teacherAssignedClassFilter!!.displayKey}"
                effectiveRole == StaffRole.TEACHER -> userDisplayName.ifBlank { "My_Schedule" }
                else -> "Class_${selectedClass}_${selectedSection}"
            }
            TimetableViewPerspective.BY_GRADE -> "Class_${selectedClass}_${selectedSection}"
            TimetableViewPerspective.BY_SUBJECT -> selectedSubject.ifBlank { "Subject" }
        }
    }

    val pdfTargetClassSections = remember(allAssignedClassSections, timetableEntries, isPrincipalOrAdmin) {
        if (!isPrincipalOrAdmin && allAssignedClassSections.isNotEmpty()) {
            allAssignedClassSections
        } else {
            timetableEntries
                .filter { it.className.isNotBlank() }
                .map { ClassSectionKey(it.className, it.section.ifBlank { "A" }) }
                .distinct()
                .sortedWith(
                    compareBy<ClassSectionKey> { lessonPlanClassSortOrder(it.normalizedClass) }
                        .thenBy { it.normalizedClass }
                        .thenBy { it.normalizedSection }
                )
        }
    }

    val dayCounts = remember(filteredWeekEntries) {
        TimetableScheduleHelper.countWeeklyPeriodsByDay(filteredWeekEntries)
    }

    val includeEmptySlots = remember(perspective, effectiveRole, selectedSection) {
        val viewingSingleGrade = perspective == TimetableViewPerspective.BY_GRADE &&
            selectedSection.isNotBlank() && !selectedSection.equals("ALL", ignoreCase = true)
        val studentOwnGrade = perspective == TimetableViewPerspective.MY_SCHEDULE &&
            (effectiveRole == StaffRole.STUDENT || effectiveRole == StaffRole.PARENT)
        viewingSingleGrade || studentOwnGrade
    }

    val snapshot = remember(filteredWeekEntries, selectedDay, todayDay, isTodaySunday, includeEmptySlots, nowMinutes) {
        TimetableScheduleHelper.buildDailySchedule(
            filteredWeekEntries = filteredWeekEntries,
            selectedDay = selectedDay,
            isToday = selectedDay == todayDay,
            isSundayHoliday = isTodaySunday && selectedDay == todayDay,
            includeEmptyGradePeriods = includeEmptySlots,
            nowMinutes = nowMinutes
        )
    }

    val selectedDateDay = remember(selectedDateIso) {
        TimetableArrangementEngine.dayOfWeekFromIsoDate(selectedDateIso)
    }
    val viewingArrangementDate = selectedDay == selectedDateDay

    val myTodayArrangementDuties = remember(
        viewingArrangementDate,
        selectedDateIso,
        selectedDay,
        teacherIdentity,
        userDisplayName,
        timetableEntries,
        teacherArrangements
    ) {
        if (!viewingArrangementDate) emptyList()
        else TimetableArrangementEngine.buildEffectiveTeacherDaySchedule(
            dateIso = selectedDateIso,
            dayOfWeek = selectedDay,
            teacherUserId = teacherIdentity.uniqueUserId,
            teacherAuthUid = teacherIdentity.authUid,
            teacherName = userDisplayName,
            timetableEntries = timetableEntries,
            arrangements = teacherArrangements
        ).filter { it.isArrangement }
    }

    val activeClassArrangementsByPeriod = remember(
        viewingArrangementDate,
        perspective,
        effectiveRole,
        selectedDateIso,
        selectedDay,
        selectedClass,
        selectedSection,
        assignedGradeForUser,
        timetableEntries,
        teacherArrangements
    ) {
        if (!viewingArrangementDate) emptyMap()
        else {
            val targetCls = when {
                perspective == TimetableViewPerspective.BY_GRADE -> selectedClass
                (effectiveRole == StaffRole.STUDENT || effectiveRole == StaffRole.PARENT) && assignedGradeForUser != null ->
                    assignedGradeForUser.normalizedClass
                else -> ""
            }
            val targetSec = when {
                perspective == TimetableViewPerspective.BY_GRADE -> selectedSection
                (effectiveRole == StaffRole.STUDENT || effectiveRole == StaffRole.PARENT) && assignedGradeForUser != null ->
                    assignedGradeForUser.normalizedSection
                else -> ""
            }
            if (targetCls.isBlank() || targetSec.isBlank() || targetSec.equals("ALL", ignoreCase = true)) {
                emptyMap()
            } else {
                TimetableArrangementEngine.buildEffectiveClassDaySchedule(
                    dateIso = selectedDateIso,
                    dayOfWeek = selectedDay,
                    className = targetCls,
                    section = targetSec,
                    timetableEntries = timetableEntries,
                    arrangements = teacherArrangements
                ).filterValues { it.isArrangement }
            }
        }
    }

    val contentBody: @Composable (PaddingValues) -> Unit = { innerPadding ->
        ZoomableContainer(
            testTagPrefix = "timetable_zoom",
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("timetable_screen_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // 1. Gradient Hero Schedule Header with Live Period Pill
            item {
                TimetableHeroBanner(
                    effectiveRole = effectiveRole,
                    perspective = perspective,
                    snapshot = snapshot,
                    assignedGrade = assignedGradeForUser,
                    selectedClass = selectedClass,
                    selectedSection = selectedSection,
                    selectedSubject = selectedSubject,
                    assignedSubjects = assignedSubjectsForTeacher,
                    isPrincipalOrAdmin = isPrincipalOrAdmin,
                    onJumpToToday = { selectedDay = todayDay },
                    onOpenAdminEditor = onOpenAdminTimetableEditor
                )
            }

            // 1.5 PDF View & Download Bar (Current View + All Assigned Classes Multi-Page PDF)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "समय-सारिणी PDF देखें व डाउनलोड करें (Timetable PDF View & Download)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        isExportingPdf = true
                                        val res = withContext(Dispatchers.IO) {
                                            TimetableExportHelper.generateTimetablePdf(
                                                context = context,
                                                schoolName = schoolName,
                                                titleSubtitle = pdfSubtitle,
                                                config = timetableConfig,
                                                entries = filteredWeekEntries,
                                                showClassInCell = perspective != TimetableViewPerspective.BY_GRADE &&
                                                    teacherAssignedClassFilter == null
                                            )
                                        }
                                        isExportingPdf = false
                                        res.onSuccess { artifact ->
                                            previewPdfArtifact = artifact to "समय-सारिणी — $pdfSubtitle"
                                        }.onFailure { err ->
                                            onShowMessage?.invoke("PDF तैयार नहीं हो सका: ${err.localizedMessage}")
                                        }
                                    }
                                },
                                enabled = !isExportingPdf && filteredWeekEntries.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tt_view_pdf_btn")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PDF देखें", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        isExportingPdf = true
                                        val res = withContext(Dispatchers.IO) {
                                            TimetableExportHelper.generateTimetablePdf(
                                                context = context,
                                                schoolName = schoolName,
                                                titleSubtitle = pdfSubtitle,
                                                config = timetableConfig,
                                                entries = filteredWeekEntries,
                                                showClassInCell = perspective != TimetableViewPerspective.BY_GRADE &&
                                                    teacherAssignedClassFilter == null
                                            )
                                        }
                                        isExportingPdf = false
                                        res.onSuccess { artifact ->
                                            if (onDownloadPdf != null) {
                                                onDownloadPdf(artifact)
                                            } else {
                                                LowAttendanceExportHelper.shareArtifact(context, artifact, "Timetable $pdfSubtitle")
                                            }
                                        }.onFailure { err ->
                                            onShowMessage?.invoke("PDF डाउनलोड विफल: ${err.localizedMessage}")
                                        }
                                    }
                                },
                                enabled = !isExportingPdf && filteredWeekEntries.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tt_download_pdf_btn")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("डाउनलोड PDF", maxLines = 1)
                            }
                        }
                        if (pdfTargetClassSections.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        isExportingPdf = true
                                        val teacherMaster = if (effectiveRole == StaffRole.TEACHER) {
                                            TimetableScheduleHelper.filterEntriesForPerspective(
                                                entries = timetableEntries,
                                                perspective = TimetableViewPerspective.MY_SCHEDULE,
                                                effectiveRole = effectiveRole,
                                                selectedClass = "",
                                                selectedSection = "",
                                                selectedSubject = "",
                                                teacherIdentity = teacherIdentity,
                                                teacherDisplayName = userDisplayName,
                                                teacherAssignedSubjects = assignedSubjectsForTeacher,
                                                teacherAccessScope = teacherAccessScope,
                                                assignedGradeForUser = assignedGradeForUser
                                            )
                                        } else emptyList()
                                        val res = withContext(Dispatchers.IO) {
                                            TimetableExportHelper.generateMultiClassTimetablePdf(
                                                context = context,
                                                schoolName = schoolName,
                                                config = timetableConfig,
                                                allEntries = timetableEntries,
                                                classSections = pdfTargetClassSections,
                                                titlePrefix = if (isPrincipalOrAdmin) "All_School_Classes" else "All_Assigned_Classes",
                                                teacherMasterEntries = teacherMaster,
                                                teacherMasterTitle = userDisplayName.takeIf { effectiveRole == StaffRole.TEACHER }
                                            )
                                        }
                                        isExportingPdf = false
                                        res.onSuccess { artifact ->
                                            val label = if (isPrincipalOrAdmin) {
                                                "सभी कक्षाएँ समय-सारिणी (${pdfTargetClassSections.size} कक्षाएँ)"
                                            } else {
                                                "सभी आवंटित कक्षाएँ समय-सारिणी (${pdfTargetClassSections.size} कक्षाएँ)"
                                            }
                                            previewPdfArtifact = artifact to label
                                        }.onFailure { err ->
                                            onShowMessage?.invoke("सभी कक्षाओं का PDF नहीं बन सका: ${err.localizedMessage}")
                                        }
                                    }
                                },
                                enabled = !isExportingPdf && timetableEntries.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tt_all_assigned_classes_pdf_btn")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isPrincipalOrAdmin) {
                                        "सभी कक्षाओं का PDF देखें / डाउनलोड (${pdfTargetClassSections.size} कक्षाएँ)"
                                    } else {
                                        "मेरी सभी आवंटित कक्षाओं का PDF देखें / डाउनलोड (${pdfTargetClassSections.size} कक्षाएँ)"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 2. Sunday Holiday Banner (if today is Sunday)
            if (isTodaySunday && selectedDay == SchoolDayOfWeek.MONDAY) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SaffronContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Today,
                                contentDescription = null,
                                tint = SaffronGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "आज रविवार अवकाश है — नीचे सोमवार की समय सारिणी प्रीव्यू के रूप में दिखाई जा रही है।",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = SaffronGold
                            )
                        }
                    }
                }
            }

            // 3. Perspective Segmented Switcher (My Schedule | By Grade | By Subject)
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TimetableViewPerspective.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = perspective == mode,
                            onClick = { perspective = mode },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = TimetableViewPerspective.entries.size
                            ),
                            icon = {
                                SegmentedButtonDefaults.Icon(active = perspective == mode) {
                                    val ic = when (mode) {
                                        TimetableViewPerspective.MY_SCHEDULE -> Icons.Default.Schedule
                                        TimetableViewPerspective.BY_GRADE -> Icons.Default.School
                                        TimetableViewPerspective.BY_SUBJECT -> Icons.Default.MenuBook
                                    }
                                    Icon(ic, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            },
                            modifier = Modifier.testTag(mode.testTag)
                        ) {
                            Text(
                                text = mode.hindiLabel,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 4. Interactive Mon–Sat Day Selector with Live Period Count Badges
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SchoolDayOfWeek.entries, key = { it.name }) { day ->
                        val isSelected = selectedDay == day
                        val isTodayChip = day == todayDay && !isTodaySunday
                        val count = dayCounts[day] ?: 0
                        DayPillCard(
                            day = day,
                            periodCount = count,
                            isSelected = isSelected,
                            isToday = isTodayChip,
                            onClick = { selectedDay = day }
                        )
                    }
                }
            }

            // 5. Perspective-Specific Contextual Filter Controls
            when (perspective) {
                TimetableViewPerspective.MY_SCHEDULE -> {
                    if (effectiveRole == StaffRole.TEACHER && allAssignedClassSections.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "मेरी सभी आवंटित कक्षाएँ (All Assigned Classes — ${allAssignedClassSections.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        FilterChip(
                                            selected = teacherAssignedClassFilter == null,
                                            onClick = { teacherAssignedClassFilter = null },
                                            label = { Text("मेरा पूरा शेड्यूल (सभी ${allAssignedClassSections.size} कक्षाएँ)") },
                                            modifier = Modifier.testTag("tt_my_assigned_all")
                                        )
                                    }
                                    items(allAssignedClassSections, key = { it.displayKey }) { clsKey ->
                                        FilterChip(
                                            selected = teacherAssignedClassFilter == clsKey,
                                            onClick = { teacherAssignedClassFilter = clsKey },
                                            label = { Text("कक्षा ${clsKey.displayKey}") },
                                            modifier = Modifier.testTag("tt_my_assigned_${clsKey.displayKey}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (effectiveRole == StaffRole.TEACHER && assignedSubjectsForTeacher.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "मेरे आवंटित विषय (Filter by My Subject)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        FilterChip(
                                            selected = teacherMySubjectFilter == "ALL",
                                            onClick = { teacherMySubjectFilter = "ALL" },
                                            label = { Text("सभी विषय") },
                                            modifier = Modifier.testTag("tt_my_subj_all")
                                        )
                                    }
                                    items(assignedSubjectsForTeacher) { subj ->
                                        FilterChip(
                                            selected = teacherMySubjectFilter.equals(subj, ignoreCase = true),
                                            onClick = { teacherMySubjectFilter = subj },
                                            label = { Text(subj) },
                                            modifier = Modifier.testTag("tt_my_subj_$subj")
                                        )
                                    }
                                }
                            }
                        }
                    } else if (effectiveRole != StaffRole.TEACHER && effectiveRole != StaffRole.STUDENT && effectiveRole != StaffRole.PARENT) {
                        // Principal/Admin quick class selector inside My Schedule too
                        item {
                            GradeSectionFilterBar(
                                classes = effectiveClasses,
                                sections = effectiveSections,
                                selectedClass = selectedClass,
                                selectedSection = selectedSection,
                                onSelectClass = { selectedClass = it },
                                onSelectSection = { selectedSection = it }
                            )
                        }
                    }
                }

                TimetableViewPerspective.BY_GRADE -> {
                    item {
                        GradeSectionFilterBar(
                            classes = effectiveClasses,
                            sections = effectiveSections,
                            selectedClass = selectedClass,
                            selectedSection = selectedSection,
                            onSelectClass = { selectedClass = it },
                            onSelectSection = { selectedSection = it }
                        )
                    }
                }

                TimetableViewPerspective.BY_SUBJECT -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "विषय चुनें (Select Subject)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(availableSubjects) { subj ->
                                    val isAssignedToMe = assignedSubjectsForTeacher.any {
                                        it.equals(subj, ignoreCase = true)
                                    }
                                    FilterChip(
                                        selected = selectedSubject.equals(subj, ignoreCase = true),
                                        onClick = { selectedSubject = subj },
                                        label = {
                                            Text(if (isAssignedToMe) "★ $subj" else subj)
                                        },
                                        modifier = Modifier.testTag("tt_filter_subject_$subj")
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = subjectGradeFilter == "ALL",
                                        onClick = { subjectGradeFilter = "ALL" },
                                        label = { Text("सभी कक्षाएं") }
                                    )
                                }
                                items(effectiveClasses) { cls ->
                                    FilterChip(
                                        selected = subjectGradeFilter == cls,
                                        onClick = { subjectGradeFilter = cls },
                                        label = { Text("कक्षा $cls") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Animated Schedule Summary Header Line
            item(key = "tt_summary_header") {
                AnimatedContent(
                    targetState = Triple(selectedDay, perspective, snapshot.scheduledCount),
                    transitionSpec = {
                        val movingForward = targetState.first.ordinal >= initialState.first.ordinal
                        val enterSlide = slideInHorizontally(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            initialOffsetX = { if (movingForward) it / 4 else -it / 4 }
                        )
                        val exitSlide = slideOutHorizontally(
                            animationSpec = tween(160),
                            targetOffsetX = { if (movingForward) -it / 4 else it / 4 }
                        )
                        (enterSlide + fadeIn(tween(220))).togetherWith(exitSlide + fadeOut(tween(150)))
                    },
                    label = "tt_summary_day_transition"
                ) { (dayState, _, countState) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${dayState.hindiLabel} (${dayState.shortEnglish}) • $countState पीरियड",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (snapshot.distinctSubjects.isNotEmpty()) {
                            Text(
                                text = "${snapshot.distinctSubjects.size} विषय",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 6b. Teacher's Today Arrangement Duties (when viewing My Schedule on selectedDateIso's weekday)
            if (perspective == TimetableViewPerspective.MY_SCHEDULE && myTodayArrangementDuties.isNotEmpty()) {
                item(key = "my_today_arrangement_duties") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = SaffronContainer),
                        border = BorderStroke(1.dp, SaffronGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .testTag("my_today_arrangement_duties_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = OnSaffronContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "आज के अरेंजमेंट पीरियड ($selectedDateIso • ${myTodayArrangementDuties.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSaffronContainer
                                )
                            }
                            myTodayArrangementDuties.forEach { duty ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "P${duty.periodNumber} • ${duty.subjectName} • कक्षा ${duty.classSectionKey}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${duty.arrangedForTeacherName} के स्थान पर (${duty.startTime}–${duty.endTime})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnSaffronContainer,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = SaffronGold
                                        ) {
                                            Text(
                                                text = "अरेंजमेंट",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 7. Animated Daily Period Timeline Cards (directional day/perspective transition + staggered spring reveal)
            if (snapshot.scheduledCount == 0 && !includeEmptySlots) {
                item(key = "empty_${selectedDay.name}_${perspective.name}") {
                    EmptyStateCard(
                        icon = Icons.Default.CalendarMonth,
                        title = "${selectedDay.hindiLabel} को कोई कक्षा निर्धारित नहीं है",
                        description = when {
                            isPrincipalOrAdmin -> "इस दिन या चयनित कक्षा/विषय के लिए अभी Firestore में कोई समय सारिणी स्लॉट नहीं जोड़ा गया है। ऊपर 'प्रबंधन' बटन से पीरियड जोड़ें।"
                            perspective == TimetableViewPerspective.MY_SCHEDULE && effectiveRole == StaffRole.TEACHER ->
                                "इस दिन आपके नाम या आवंटित विषय पर कोई पीरियड दर्ज नहीं है। आप 'कक्षा अनुसार' या 'विषय अनुसार' टैब से अन्य कक्षाओं का शेड्यूल देख सकते हैं।"
                            else -> "इस दिन या चयनित फ़िल्टर के लिए अभी समय सारिणी उपलब्ध नहीं है। अन्य दिन या कक्षा चुनें।"
                        },
                        modifier = Modifier.animateItem()
                    )
                }
            } else if (snapshot.slots.isEmpty()) {
                item(key = "empty_slots_${selectedDay.name}") {
                    EmptyStateCard(
                        icon = Icons.Default.CalendarMonth,
                        title = "${selectedDay.hindiLabel} के लिए कोई स्लॉट उपलब्ध नहीं",
                        description = "प्रिंसिपल / एडमिन द्वारा समय सारिणी अपडेट होते ही यहाँ लाइव पीरियड दिखाई देंगे।",
                        modifier = Modifier.animateItem()
                    )
                }
            } else {
                val showClassBadge = perspective != TimetableViewPerspective.BY_GRADE ||
                    selectedSection.equals("ALL", ignoreCase = true)
                val transitionSignature = "${selectedDay.name}_${perspective.name}_${selectedClass}_${selectedSection}_${selectedSubject}"
                snapshot.slots.forEachIndexed { index, slot ->
                    // Insert Recess / Lunch Break indicator between Period 4 and Period 5
                    if (index > 0 && snapshot.slots[index - 1].periodNumber <= 4 && slot.periodNumber >= 5) {
                        item(key = "recess_${selectedDay.name}") {
                            RecessBreakStrip(modifier = Modifier.animateItem())
                        }
                    }
                    val periodArrangement = activeClassArrangementsByPeriod[slot.periodNumber]
                    item(key = "slot_${selectedDay.name}_${slot.periodNumber}_${slot.entry?.id ?: index}") {
                        DailyPeriodTimelineCard(
                            slot = slot,
                            showClassBadge = showClassBadge || effectiveRole == StaffRole.TEACHER,
                            arrangementOverlay = periodArrangement,
                            staggerIndex = index,
                            animationSignature = transitionSignature,
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(240),
                                fadeOutSpec = tween(160),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        )
                    }
                }
            }

            // 8. Admin Quick Manage CTA Footer
            if (isPrincipalOrAdmin && onOpenAdminTimetableEditor != null) {
                item {
                    FilledTonalButton(
                        onClick = onOpenAdminTimetableEditor,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("timetable_open_admin_editor_footer_btn")
                    ) {
                        Icon(Icons.Default.EditCalendar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("समय सारिणी एवं शिक्षक–विषय मैपिंग संपादित करें (Manage Timetable)")
                    }
                }
            }

            item { Spacer(Modifier.height(52.dp)) }
        }
        }
    }

    if (onBack != null) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "दैनिक समय सारिणी (Timetable)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Firestore लाइव कक्षा व विषय शेड्यूल",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("daily_timetable_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                        }
                    },
                    actions = {
                        if (isPrincipalOrAdmin && onOpenAdminTimetableEditor != null) {
                            IconButton(
                                onClick = onOpenAdminTimetableEditor,
                                modifier = Modifier.testTag("daily_timetable_manage_action")
                            ) {
                                Icon(Icons.Default.EditCalendar, contentDescription = "समय सारिणी संपादित करें")
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            contentBody(innerPadding)
        }
    } else {
        contentBody(PaddingValues(0.dp))
    }

    val activePreview = previewPdfArtifact
    if (activePreview != null) {
        TimetablePdfPreviewDialog(
            artifact = activePreview.first,
            title = activePreview.second,
            onDownloadPdf = onDownloadPdf,
            onShowMessage = onShowMessage,
            onDismiss = { previewPdfArtifact = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimetableHeroBanner(
    effectiveRole: StaffRole,
    perspective: TimetableViewPerspective,
    snapshot: DailyScheduleSnapshot,
    assignedGrade: ClassSectionKey?,
    selectedClass: String,
    selectedSection: String,
    selectedSubject: String,
    assignedSubjects: List<String>,
    isPrincipalOrAdmin: Boolean,
    onJumpToToday: () -> Unit,
    onOpenAdminEditor: (() -> Unit)?
) {
    val headline = when (perspective) {
        TimetableViewPerspective.MY_SCHEDULE -> when (effectiveRole) {
            StaffRole.STUDENT, StaffRole.PARENT ->
                "मेरी कक्षा समय सारिणी (${assignedGrade?.displayKey ?: "$selectedClass-$selectedSection"})"
            StaffRole.CLASS_TEACHER, StaffRole.TEACHER -> "मेरा दैनिक शिक्षण शेड्यूल (My Classes)"
            else -> "दैनिक विद्यालय समय सारिणी"
        }
        TimetableViewPerspective.BY_GRADE -> "कक्षा $selectedClass-$selectedSection समय सारिणी"
        TimetableViewPerspective.BY_SUBJECT -> "${selectedSubject.ifBlank { "विषय" }} • दैनिक कक्षाएं"
    }

    val liveHighlight = snapshot.activeSlot ?: snapshot.nextSlot

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("timetable_hero_banner"),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(RoyalIndigo, Color(0xFF1E40AF), Color(0xFF0F766E))
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "${snapshot.dayOfWeek.hindiLabel} (${snapshot.dayOfWeek.shortEnglish}) • ${snapshot.scheduledCount} पीरियड निर्धारित",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!snapshot.isToday) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.22f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onJumpToToday)
                                    .testTag("timetable_jump_today_chip")
                            ) {
                                Text(
                                    text = "आज",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        if (isPrincipalOrAdmin && onOpenAdminEditor != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenAdminEditor)
                                    .testTag("timetable_hero_manage_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.EditCalendar,
                                        contentDescription = "प्रबंधन",
                                        tint = RoyalIndigo,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "प्रबंधन",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = RoyalIndigo
                                    )
                                }
                            }
                        }
                    }
                }

                // Assigned subjects pills for Teacher
                if (effectiveRole == StaffRole.TEACHER && assignedSubjects.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        assignedSubjects.take(5).forEach { subj ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = subj,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // Live Now / Up Next Highlight Pill with subtle glowing pulse
                if (liveHighlight?.entry != null) {
                    val isLive = liveHighlight.liveStatus == PeriodLiveStatus.ONGOING
                    val pulseTransition = rememberInfiniteTransition(label = "hero_timing_glow")
                    val glowProgress by pulseTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "hero_timing_glow_progress"
                    )
                    val glowColor = if (isLive) Color(0xFF6EE7B7) else Color(0xFFBAE6FD)
                    val haloAlpha = 0.08f + (0.20f * glowProgress)
                    val borderAlpha = 0.35f + (0.55f * glowProgress)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isLive) EmeraldPresent.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.2.dp, glowColor.copy(alpha = borderAlpha)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                val spread = (2f + 4f * glowProgress).dp.toPx()
                                drawRoundRect(
                                    color = glowColor.copy(alpha = haloAlpha),
                                    topLeft = Offset(-spread, -spread),
                                    size = Size(size.width + spread * 2f, size.height + spread * 2f),
                                    cornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx())
                                )
                            }
                            .testTag("timetable_hero_active_timing_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(glowColor.copy(alpha = 0.45f + 0.55f * glowProgress))
                            )
                            Icon(
                                imageVector = Icons.Default.AccessTime,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isLive) "अभी चल रहा पीरियड (Live Now)" else "अगला पीरियड (Up Next)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.92f)
                                )
                                Text(
                                    text = "P${liveHighlight.periodNumber} • ${liveHighlight.entry.subjectName} • कक्षा ${liveHighlight.entry.classSectionKey} (${liveHighlight.startTime}–${liveHighlight.endTime})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayPillCard(
    day: SchoolDayOfWeek,
    periodCount: Int,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit
) {
    val pillScale by animateFloatAsState(
        targetValue = if (isSelected) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "day_pill_scale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        animationSpec = tween(220),
        label = "day_pill_bg"
    )
    val todayPulse = if (isToday) {
        val inf = rememberInfiniteTransition(label = "today_dot_pulse")
        val a by inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "today_dot_alpha"
        )
        a
    } else 1f

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(
            width = if (isSelected) 0.dp else 1.dp,
            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (isSelected) 4.dp else 1.dp,
        modifier = Modifier
            .graphicsLayer {
                scaleX = pillScale
                scaleY = pillScale
            }
            .heightIn(min = 62.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("timetable_day_pill_${day.name}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = day.shortHindi,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
                if (isToday) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(
                                (if (isSelected) Color(0xFFFDE68A) else EmeraldPresent).copy(alpha = todayPulse),
                                CircleShape
                            )
                    )
                }
            }
            Text(
                text = "${day.shortEnglish} • $periodCount",
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun GradeSectionFilterBar(
    classes: List<String>,
    sections: List<String>,
    selectedClass: String,
    selectedSection: String,
    onSelectClass: (String) -> Unit,
    onSelectSection: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(classes) { cls ->
                FilterChip(
                    selected = selectedClass.equals(cls, ignoreCase = true),
                    onClick = { onSelectClass(cls) },
                    label = { Text("कक्षा $cls") },
                    modifier = Modifier.testTag("tt_grade_chip_$cls")
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(sections) { sec ->
                FilterChip(
                    selected = selectedSection.equals(sec, ignoreCase = true),
                    onClick = { onSelectSection(sec) },
                    label = { Text("सेक्शन $sec") },
                    modifier = Modifier.testTag("tt_section_chip_$sec")
                )
            }
        }
    }
}

@Composable
private fun RecessBreakStrip(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SaffronContainer.copy(alpha = 0.7f),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Coffee,
                contentDescription = null,
                tint = SaffronGold,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "मध्यान्ह अवकाश / Lunch Recess (10:40 – 11:05)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = SaffronGold
            )
        }
    }
}

@Composable
private fun DailyPeriodTimelineCard(
    slot: ResolvedTimetableSlot,
    showClassBadge: Boolean,
    arrangementOverlay: EffectivePeriodSlot? = null,
    staggerIndex: Int = 0,
    animationSignature: String = "",
    modifier: Modifier = Modifier
) {
    val entry = slot.entry
    val isLive = slot.liveStatus == PeriodLiveStatus.ONGOING
    val isNext = slot.isNextUp
    val isDone = slot.liveStatus == PeriodLiveStatus.COMPLETED

    val entranceAnim = remember(animationSignature, slot.periodNumber) { Animatable(0f) }
    LaunchedEffect(animationSignature, slot.periodNumber) {
        delay((staggerIndex.coerceAtMost(8) * 38L))
        entranceAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    var expanded by remember(animationSignature, slot.periodNumber) { mutableStateOf(false) }

    val livePulse = if (isLive) {
        val infiniteTransition = rememberInfiniteTransition(label = "live_period_beacon")
        val p by infiniteTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(820, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "live_period_dot_alpha"
        )
        p
    } else 1f

    val accentColor = when {
        isLive -> EmeraldPresent
        isNext -> RoyalIndigo
        entry == null -> MaterialTheme.colorScheme.outlineVariant
        isDone -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entranceAnim.value
                translationY = (1f - entranceAnim.value) * 28f
                scaleX = 0.97f + (0.03f * entranceAnim.value)
                scaleY = 0.97f + (0.03f * entranceAnim.value)
            }
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .clickable(enabled = entry != null) { expanded = !expanded }
            .testTag("daily_tt_period_${slot.periodNumber}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isLive -> EmeraldPresentContainer.copy(alpha = 0.55f)
                entry == null -> MaterialTheme.colorScheme.surfaceContainerLowest
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isLive || isNext) 1.5.dp else 1.dp,
            color = when {
                isLive -> EmeraldPresent
                isNext -> RoyalIndigo.copy(alpha = 0.6f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isLive || isNext) 3.dp else 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left Period & Time Pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isLive -> EmeraldPresent
                        entry != null -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "P${slot.periodNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isLive) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = slot.startTime.ifBlank { "--:--" },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLive) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.primary
                        )
                        if (slot.endTime.isNotBlank()) {
                            Text(
                                text = slot.endTime,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLive) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Right Period Details
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (entry != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.subjectName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isLive || isNext) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isLive) EmeraldPresent else RoyalIndigo
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (isLive) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = livePulse))
                                            )
                                        }
                                        Text(
                                            text = if (isLive) "LIVE" else "NEXT",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showClassBadge) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "कक्षा ${entry.classSectionKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (entry.teacherName.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = entry.teacherName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (entry.roomNo.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MeetingRoom,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "कक्ष / Room: ${entry.roomNo}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (arrangementOverlay != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SaffronContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "अरेंजमेंट: ${arrangementOverlay.teacherName} (${arrangementOverlay.arrangedForTeacherName} के स्थान पर)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = OnSaffronContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = "खाली पीरियड / Free Period",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${slot.startTime} – ${slot.endTime} • कोई विषय निर्धारित नहीं",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            }

            AnimatedVisibility(
                visible = expanded && entry != null,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                exit = shrinkVertically() + fadeOut(tween(140))
            ) {
                if (entry != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "समय: ${slot.startTime} – ${slot.endTime} • कक्षा ${entry.classSectionKey}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = when {
                                    isLive -> "● अभी जारी (Live)"
                                    isNext -> "आगामी पीरियड"
                                    isDone -> "संपन्न"
                                    else -> "निर्धारित"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact Dashboard card showing Today's live Firestore Timetable periods for the active user
 * (Student, Teacher, or Principal/Admin) with a 1-tap button to open the full Timetable section.
 */
@Composable
fun TodayTimetableDashboardCard(
    title: String,
    subtitle: String,
    snapshot: DailyScheduleSnapshot,
    onOpenFullTimetable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewSlots = remember(snapshot) {
        snapshot.slots.filter { it.entry != null }.take(3)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_today_timetable_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = "समय सारिणी",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$subtitle • ${snapshot.dayOfWeek.hindiLabel} (${snapshot.scheduledCount} पीरियड)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onOpenFullTimetable,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dashboard_open_timetable_button")
                ) {
                    Text("खोलें", fontWeight = FontWeight.Bold)
                }
            }

            if (previewSlots.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "आज (${snapshot.dayOfWeek.hindiLabel}) के लिए कोई पीरियड दर्ज नहीं है — पूरा साप्ताहिक शेड्यूल देखने या जोड़ने के लिए 'खोलें' पर टैप करें।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    previewSlots.forEach { slot ->
                        val e = slot.entry ?: return@forEach
                        val isLive = slot.liveStatus == PeriodLiveStatus.ONGOING
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isLive) EmeraldPresentContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "P${slot.periodNumber}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isLive) OnEmeraldPresentContainer else MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = e.subjectName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "कक्षा ${e.classSectionKey} • ${e.teacherName.ifBlank { "शिक्षक" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = "${slot.startTime}–${slot.endTime}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isLive) EmeraldPresent else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
