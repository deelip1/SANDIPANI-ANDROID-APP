package com.example.ui.screens.mpbse

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import kotlinx.coroutines.delay
import com.example.data.model.EffectivePermissions
import com.example.data.model.ExamShift
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.MpbseStreamGroup
import com.example.data.model.MpbseSubjectBlueprint
import com.example.data.model.MpbseSubjectCatalog
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamSchedule
import com.example.data.model.TimetablePageOrientation
import com.example.util.DpiPreBoard2026Preset
import com.example.util.DynamicRbacEngine
import com.example.util.ExamTimetableAndAdmitCardEngine
import com.example.util.ExamTimetableAndAdmitCardPdfGenerator
import com.example.util.IstDateTimeHelper
import com.example.util.REPORT_EXPORT_DENIED_MESSAGE
import com.example.util.ReportOutputAction
import com.example.ui.components.ZoomableContainer
import java.util.Locale

/**
 * Notice-Board Ready Local & Annual Examination Time Table Generator across all 5 wings
 * and Class 11–12 MPBSE Streams, with Sunday/Holiday & Student Subject-Combination Clash checks,
 * Quick Auto-Schedule with Gap Days, A4 Portrait/Landscape PDF Export, and Excel/CSV Export.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamTimetableGeneratorPanel(
    settings: SchoolSettings,
    mpbsePolicy: MpbseExamPolicyConfig,
    students: List<Student>,
    schedules: List<TermExamSchedule>,
    studentStreams: List<StudentStreamAssignment>,
    permissions: EffectivePermissions,
    actorName: String,
    isBusy: Boolean,
    onSaveSchedulesBatch: (List<TermExamSchedule>, (Boolean, String) -> Unit) -> Unit,
    onAddManualSchedule: () -> Unit,
    onOpenPreBoardMarksEntry: () -> Unit = {},
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val holidaySet = remember(settings.holidayDatesIso) {
        settings.holidayDatesIso.map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }
    val canManage = permissions.canManageExamTimetable || permissions.actingAsPrincipal

    var selectedTerm by remember { mutableStateOf(ExamTermType.PRE_BOARD) }
    var selectedWing by remember { mutableStateOf<SchoolWing?>(null) } // null = All Wings
    var selectedClass by remember { mutableStateOf("ALL") }
    var selectedStream by remember { mutableStateOf<MpbseStreamGroup?>(null) }
    var showAutoScheduleDialog by remember { mutableStateOf(false) }
    var showLocalHolidayRescheduleDialog by remember { mutableStateOf(false) }

    val preBoard10And12Schedules = remember(schedules) {
        schedules.filter { it.termEnum == ExamTermType.PRE_BOARD && it.className.trim() in setOf("10", "12") }
    }

    val availableClasses = remember(selectedWing) {
        selectedWing?.classes ?: SchoolWing.entries.flatMap { it.classes }
    }

    val noticeRows = remember(schedules, selectedTerm, selectedWing, selectedClass, selectedStream) {
        ExamTimetableAndAdmitCardEngine.buildNoticeBoardRows(
            schedules = schedules,
            termType = selectedTerm,
            wingFilter = selectedWing,
            classFilter = selectedClass.takeIf { it != "ALL" },
            streamFilter = selectedStream
        )
    }

    // Live Audit: Detect any existing schedule on Sunday/Holiday or student combination clash
    val detectedWarnings = remember(schedules, selectedTerm, holidaySet, studentStreams, students) {
        val termList = schedules.filter { it.termEnum == selectedTerm }
        val warnings = mutableListOf<String>()
        termList.forEach { sc ->
            ExamTimetableAndAdmitCardEngine.validateSundayOrHoliday(sc.examDateIso, holidaySet)?.let { w ->
                warnings += "${sc.classSectionLabel} (${sc.subjectName}): $w"
            }
        }
        warnings.distinct().take(4)
    }

    val filterSubtitle = remember(selectedWing, selectedClass, selectedStream) {
        listOfNotNull(
            selectedWing?.hindiLabel,
            selectedClass.takeIf { it != "ALL" }?.let { "कक्षा $it" },
            selectedStream?.hindiLabel
        ).joinToString(" • ").ifBlank { "सभी विंग (All Wings)" }
    }

    ZoomableContainer(
        testTagPrefix = "exam_timetable_gen_zoom",
        pillBottomPadding = 76.dp,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("exam_timetable_generator_panel"),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        // 1. Official Banner & Action Bar
        item(key = "tt_gen_header") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "स्थानीय एवं वार्षिक परीक्षा समय-सारिणी जनरेटर",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "SVBP SANDIPANI HSS SHAJAPUR • Notice-Board Date Sheet, Clash Check & A4 PDF",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }

                    if (canManage) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { showAutoScheduleDialog = true },
                                enabled = !isBusy,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("tt_auto_schedule_btn")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("गैप-डेज़ ऑटो शेड्यूल (Auto-Schedule)")
                            }
                            OutlinedButton(
                                onClick = onAddManualSchedule,
                                enabled = !isBusy,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("tt_manual_add_btn")
                            ) {
                                Text("+ एकल विषय जोड़ें")
                            }
                            OutlinedButton(
                                onClick = {
                                    val sample = ExamTimetableAndAdmitCardEngine.generateSampleLocalAnnualTimetable(
                                        ownerId = settings.ownerId,
                                        academicSession = settings.academicSession.ifBlank { "2026-27" },
                                        startDateIso = IstDateTimeHelper.todayIsoIst(),
                                        holidayDatesIso = holidaySet,
                                        actorName = actorName
                                    )
                                    onSaveSchedulesBatch(sample) { ok, msg ->
                                        onFeedback(if (ok) "कक्षा 6–12 (PCM/PCB/Commerce/Arts) की ${sample.size} परीक्षा तिथियाँ तैयार की गईं।" else msg)
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("tt_generate_sample_btn")
                            ) {
                                Text("नमूना 6–12 वार्षिक शेड्यूल")
                            }
                        }
                    }
                }
            }
        }

        // 1B. Official DPI Madhya Pradesh Pre-Board 2026–27 Preset Card (Class 10th & Class 12th)
        item(key = "dpi_preboard_2026_card") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("dpi_preboard_2026_card")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DPI म.प्र. प्रीबोर्ड परीक्षा 2026–27 (कक्षा 10वीं व 12वीं परिशिष्ट-2)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "${DpiPreBoard2026Preset.CIRCULAR_REF_NO} • ${DpiPreBoard2026Preset.FILE_REF_NO}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlowingShiftTimingBadge(
                            icon = Icons.Default.Schedule,
                            label = "पाली / समय: ${DpiPreBoard2026Preset.EXAM_TIME_HI}",
                            accentColor = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            modifier = Modifier.testTag("dpi_header_active_shift_badge")
                        )
                        GlowingShiftTimingBadge(
                            icon = Icons.Default.AccessTime,
                            label = "रिपोर्टिंग: ${DpiPreBoard2026Preset.REPORTING_TIME}",
                            accentColor = EmeraldPresent,
                            containerColor = EmeraldPresentContainer.copy(alpha = 0.85f),
                            modifier = Modifier.testTag("dpi_header_reporting_time_badge")
                        )
                    }

                    Text(
                        text = "कक्षा 10वीं: 11.01.2027 – 21.01.2027 (7 तिथियाँ, Basic/Standard गणित + NSQF/AI)  •  कक्षा 12वीं: 09.01.2027 – 23.01.2027 (10 तिथियाँ, सभी संकाय)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (canManage) {
                            Button(
                                onClick = {
                                    val sec10 = (settings.classSectionsMap["10"].orEmpty() +
                                        students.filter { it.className.trim() == "10" }.map { it.section })
                                        .map { it.trim().uppercase(Locale.ROOT) }.filter { it.isNotBlank() }.distinct().ifEmpty { listOf("A") }
                                    val sec12 = (settings.classSectionsMap["12"].orEmpty() +
                                        students.filter { it.className.trim() == "12" }.map { it.section })
                                        .map { it.trim().uppercase(Locale.ROOT) }.filter { it.isNotBlank() }.distinct().ifEmpty { listOf("A") }
                                    val officialList = DpiPreBoard2026Preset.buildOfficialPreBoardSchedules(
                                        ownerId = settings.ownerId,
                                        academicSession = "2026-27",
                                        sectionsFor10 = sec10,
                                        sectionsFor12 = sec12,
                                        actorName = actorName
                                    )
                                    onSaveSchedulesBatch(officialList) { ok, msg ->
                                        if (ok) {
                                            selectedTerm = ExamTermType.PRE_BOARD
                                            selectedWing = null
                                            selectedClass = "ALL"
                                            onFeedback("आधिकारिक DPI म.प्र. प्रीबोर्ड 2026–27 (कक्षा 10 व 12 की ${officialList.size} विषय प्रविष्टियाँ) सफलतापूर्वक लोड हुईं।")
                                        } else {
                                            onFeedback(msg)
                                        }
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("dpi_preboard_load_btn")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (preBoard10And12Schedules.isEmpty()) "DPI प्रीबोर्ड 2026–27 लोड करें" else "DPI प्रीबोर्ड रिफ्रेश / सिंक करें")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val auth = DynamicRbacEngine.authorizeAdmitCardOutput(permissions, ReportOutputAction.EXPORT_PDF)
                                if (auth.isFailure) {
                                    onFeedback(auth.exceptionOrNull()?.message ?: REPORT_EXPORT_DENIED_MESSAGE)
                                    return@OutlinedButton
                                }
                                ExamTimetableAndAdmitCardPdfGenerator.generateOfficialDpiPreBoardNoticePdf(
                                    context = context,
                                    mpbsePolicy = mpbsePolicy,
                                    classMode = "BOTH",
                                    customSchedules = schedules
                                ).onSuccess { file ->
                                    ExamTimetableAndAdmitCardPdfGenerator.shareFile(
                                        context,
                                        file,
                                        "application/pdf",
                                        "DPI म.प्र. प्रीबोर्ड 2026–27 आधिकारिक A4 नोटिस-बोर्ड PDF"
                                    )
                                    onFeedback("आधिकारिक DPI प्रीबोर्ड 2026–27 A4 नोटिस-बोर्ड PDF (कक्षा 10वीं व 12वीं) तैयार है।")
                                }.onFailure { err ->
                                    onFeedback(err.localizedMessage ?: "PDF बनाने में त्रुटि हुई।")
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("dpi_preboard_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("DPI A4 नोटिस PDF (10वीं व 12वीं)")
                        }

                        if (canManage && preBoard10And12Schedules.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { showLocalHolidayRescheduleDialog = true },
                                enabled = !isBusy,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("dpi_preboard_reschedule_btn")
                            ) {
                                Icon(Icons.Default.EventRepeat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("स्थानीय अवकाश पुनर्निर्धारण")
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenPreBoardMarksEntry,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("dpi_open_preboard_marks_btn")
                        ) {
                            Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("प्री-बोर्ड अंक प्रविष्टि खोलें")
                        }
                    }
                }
            }
        }

        // 2. Exam Category Selector (All 7 official categories)
        item(key = "tt_term_selector") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("1. परीक्षा श्रेणी चुनें (Exam Category)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExamTermType.entries) { term ->
                        FilterChip(
                            selected = selectedTerm == term,
                            onClick = { selectedTerm = term },
                            label = { Text(term.hindiLabel, maxLines = 1) },
                            modifier = Modifier.testTag("tt_term_chip_${term.name.lowercase(Locale.ROOT)}")
                        )
                    }
                }
            }
        }

        // 3. Wing, Class & Stream Filters
        item(key = "tt_wing_class_filters") {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("2. विंग, कक्षा व संकाय फ़िल्टर (Wing / Class / Stream)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedWing == null,
                                onClick = {
                                    selectedWing = null
                                    selectedClass = "ALL"
                                    selectedStream = null
                                },
                                label = { Text("सभी 5 विंग") }
                            )
                        }
                        items(SchoolWing.entries) { wing ->
                            FilterChip(
                                selected = selectedWing == wing,
                                onClick = {
                                    selectedWing = wing
                                    selectedClass = "ALL"
                                    if (wing != SchoolWing.HIGHER_SECONDARY) selectedStream = null
                                },
                                label = { Text(wing.hindiLabel, maxLines = 1) }
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedClass == "ALL",
                                onClick = { selectedClass = "ALL" },
                                label = { Text("सभी कक्षाएँ") }
                            )
                        }
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = {
                                    selectedClass = cls
                                    if (cls !in setOf("11", "12")) selectedStream = null
                                },
                                label = { Text("कक्षा $cls") }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = selectedWing == SchoolWing.HIGHER_SECONDARY || selectedClass in setOf("11", "12"),
                        enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedStream == null,
                                    onClick = { selectedStream = null },
                                    label = { Text("सभी संकाय (All Streams)") }
                                )
                            }
                            items(MpbseStreamGroup.forClass("11")) { st ->
                                FilterChip(
                                    selected = selectedStream == st,
                                    onClick = { selectedStream = st },
                                    label = { Text(ExamTimetableAndAdmitCardEngine.shortStreamTag(st.code)) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Holiday / Clash Alert Banner (if any)
        if (detectedWarnings.isNotEmpty()) {
            item(key = "tt_warnings") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(
                                "अवकाश / रविवार चेतावनी (Holiday / Sunday Alert)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        detectedWarnings.forEach { w ->
                            Text("• $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
        }

        // 5. Export Buttons (A4 Landscape PDF, A4 Portrait PDF, Excel/CSV)
        item(key = "tt_export_bar") {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "सूचना पटल प्रिंट एवं एक्सपोर्ट (${noticeRows.size} तिथियाँ • $filterSubtitle)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                val auth = DynamicRbacEngine.authorizeAdmitCardOutput(permissions, ReportOutputAction.EXPORT_PDF)
                                if (auth.isFailure) {
                                    onFeedback(auth.exceptionOrNull()?.message ?: REPORT_EXPORT_DENIED_MESSAGE)
                                    return@Button
                                }
                                ExamTimetableAndAdmitCardPdfGenerator.generateNoticeBoardTimetablePdf(
                                    context = context,
                                    rows = noticeRows,
                                    termType = selectedTerm,
                                    mpbsePolicy = mpbsePolicy,
                                    orientation = TimetablePageOrientation.LANDSCAPE,
                                    filterSubtitle = filterSubtitle
                                ).onSuccess { file ->
                                    ExamTimetableAndAdmitCardPdfGenerator.shareFile(context, file, "application/pdf", "परीक्षा समय-सारिणी (A4 Landscape PDF)")
                                    onFeedback("A4 लैंडस्केप समय-सारिणी PDF तैयार है।")
                                }.onFailure { err ->
                                    onFeedback(err.localizedMessage ?: "PDF बनाने में त्रुटि हुई।")
                                }
                            },
                            enabled = noticeRows.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("exam_timetable_export_landscape_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("A4 लैंडस्केप PDF")
                        }

                        OutlinedButton(
                            onClick = {
                                val auth = DynamicRbacEngine.authorizeAdmitCardOutput(permissions, ReportOutputAction.EXPORT_PDF)
                                if (auth.isFailure) {
                                    onFeedback(auth.exceptionOrNull()?.message ?: REPORT_EXPORT_DENIED_MESSAGE)
                                    return@OutlinedButton
                                }
                                ExamTimetableAndAdmitCardPdfGenerator.generateNoticeBoardTimetablePdf(
                                    context = context,
                                    rows = noticeRows,
                                    termType = selectedTerm,
                                    mpbsePolicy = mpbsePolicy,
                                    orientation = TimetablePageOrientation.PORTRAIT,
                                    filterSubtitle = filterSubtitle
                                ).onSuccess { file ->
                                    ExamTimetableAndAdmitCardPdfGenerator.shareFile(context, file, "application/pdf", "परीक्षा समय-सारिणी (A4 Portrait PDF)")
                                    onFeedback("A4 पोर्ट्रेट समय-सारिणी PDF तैयार है।")
                                }.onFailure { err ->
                                    onFeedback(err.localizedMessage ?: "PDF बनाने में त्रुटि हुई।")
                                }
                            },
                            enabled = noticeRows.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("exam_timetable_export_portrait_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("A4 पोर्ट्रेट PDF")
                        }

                        OutlinedButton(
                            onClick = {
                                val auth = DynamicRbacEngine.authorizeAdmitCardOutput(permissions, ReportOutputAction.EXPORT_EXCEL)
                                if (auth.isFailure) {
                                    onFeedback(auth.exceptionOrNull()?.message ?: REPORT_EXPORT_DENIED_MESSAGE)
                                    return@OutlinedButton
                                }
                                val csv = ExamTimetableAndAdmitCardEngine.buildNoticeBoardCsv(
                                    rows = noticeRows,
                                    termType = selectedTerm,
                                    academicSession = mpbsePolicy.academicSession
                                )
                                ExamTimetableAndAdmitCardPdfGenerator.saveCsvFile(
                                    context = context,
                                    csvContent = csv,
                                    fileNamePrefix = "SVBP_TimeTable_${selectedTerm.name}"
                                ).onSuccess { file ->
                                    ExamTimetableAndAdmitCardPdfGenerator.shareFile(context, file, "text/csv", "समय-सारिणी Excel/CSV शेयर करें")
                                    onFeedback("समय-सारिणी Excel/CSV एक्सपोर्ट तैयार है।")
                                }.onFailure { err ->
                                    onFeedback(err.localizedMessage ?: "CSV एक्सपोर्ट में त्रुटि हुई।")
                                }
                            },
                            enabled = noticeRows.isNotEmpty(),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("exam_timetable_export_csv_btn")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Excel / CSV")
                        }
                    }
                }
            }
        }

        // 6. Animated Notice-Board Preview List
        if (noticeRows.isEmpty()) {
            item(key = "tt_empty") {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "${selectedTerm.hindiLabel} ($filterSubtitle) हेतु कोई समय-सारिणी नहीं मिली।",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "ऊपर 'गैप-डेज़ ऑटो शेड्यूल' या 'नमूना 6–12 वार्षिक शेड्यूल' बटन से तुरंत समय-सारिणी तैयार करें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item(key = "tt_notice_header_preview") {
                AnimatedContent(
                    targetState = Triple(selectedTerm, filterSubtitle, noticeRows.size),
                    transitionSpec = {
                        (fadeIn(tween(260)) + slideInVertically(initialOffsetY = { it / 4 }))
                            .togetherWith(fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { -it / 4 }))
                    },
                    label = "exam_tt_header_transition"
                ) { (termState, subtitleState, rowCountState) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val activeShiftText = remember(noticeRows, termState) {
                            noticeRows.map { it.shiftLabel }.filter { it.isNotBlank() }.distinct().joinToString(" / ")
                                .ifBlank { if (termState == ExamTermType.PRE_BOARD) "प्री-बोर्ड पाली" else "प्रातः पाली (Morning)" }
                        }
                        val activeTimingText = remember(noticeRows, termState) {
                            noticeRows.map { it.timeWindow }.filter { it.isNotBlank() }.distinct().joinToString(" | ")
                                .ifBlank { DpiPreBoard2026Preset.EXAM_TIME_HI }
                        }
                        val activeReportingText = remember(noticeRows) {
                            noticeRows.map { it.reportingTime }.filter { it.isNotBlank() }.distinct().firstOrNull()
                                ?: DpiPreBoard2026Preset.REPORTING_TIME
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "स्कूल शिक्षा विभाग, मध्यप्रदेश शासन",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "SVBP SANDIPANI HSS SHAJAPUR – परीक्षा समय-सारिणी",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                "${termState.bilingualLabel} • $subtitleState • $rowCountState तिथियाँ • सत्र: ${mpbsePolicy.academicSession}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            FlowRow(
                                modifier = Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GlowingShiftTimingBadge(
                                    icon = Icons.Default.Schedule,
                                    label = activeShiftText,
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                    modifier = Modifier.testTag("exam_tt_active_shift_badge")
                                )
                                GlowingShiftTimingBadge(
                                    icon = Icons.Default.AccessTime,
                                    label = "समय: $activeTimingText",
                                    accentColor = EmeraldPresent,
                                    containerColor = EmeraldPresentContainer.copy(alpha = 0.88f),
                                    modifier = Modifier.testTag("exam_tt_active_timing_badge")
                                )
                                GlowingShiftTimingBadge(
                                    icon = Icons.Default.Verified,
                                    label = "रिपोर्टिंग: $activeReportingText",
                                    accentColor = SaffronGold,
                                    containerColor = SaffronContainer.copy(alpha = 0.90f),
                                    modifier = Modifier.testTag("exam_tt_reporting_time_badge")
                                )
                            }
                        }
                    }
                }
            }

            val todayIso = IstDateTimeHelper.todayIsoIst()
            val filterSignature = "${selectedTerm.name}_${selectedWing?.name}_${selectedClass}_${selectedStream?.code}"

            itemsIndexed(
                items = noticeRows,
                key = { _, row -> "${selectedTerm.name}_${row.examDateIso}_${row.shiftLabel}_${row.timeWindow}" }
            ) { idx, row ->
                AnimatedNoticeBoardDateCard(
                    row = row,
                    index = idx,
                    todayIso = todayIso,
                    animationKey = "${filterSignature}_${row.examDateIso}",
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(260),
                        fadeOutSpec = tween(180),
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                )
            }

            if (selectedTerm == ExamTermType.PRE_BOARD) {
                item(key = "dpi_official_6_instructions") {
                    AnimatedDpiInstructionsCard(modifier = Modifier.animateItem())
                }
            }
        }
        }
    }

    if (showAutoScheduleDialog) {
        AutoScheduleGapDaysDialog(
            ownerId = settings.ownerId,
            academicSession = settings.academicSession.ifBlank { "2026-27" },
            defaultTerm = selectedTerm,
            holidayDatesIso = holidaySet,
            existingSchedules = schedules,
            studentStreams = studentStreams,
            students = students,
            actorName = actorName,
            isBusy = isBusy,
            onConfirm = { generated ->
                onSaveSchedulesBatch(generated) { ok, msg ->
                    onFeedback(msg)
                    if (ok) showAutoScheduleDialog = false
                }
            },
            onDismiss = { showAutoScheduleDialog = false }
        )
    }

    if (showLocalHolidayRescheduleDialog) {
        PrincipalLocalHolidayRescheduleDialog(
            preBoardSchedules = preBoard10And12Schedules,
            isBusy = isBusy,
            onConfirm = { updatedList ->
                onSaveSchedulesBatch(updatedList) { ok, msg ->
                    onFeedback(if (ok) "DPI निर्देश #1/#2 के अनुसार परीक्षा तिथि सफलतापूर्वक पुनर्निर्धारित की गई।" else msg)
                    if (ok) showLocalHolidayRescheduleDialog = false
                }
            },
            onDismiss = { showLocalHolidayRescheduleDialog = false }
        )
    }
}

/**
 * Tactile pill badge with a subtle breathing halo glow and pulsing live dot for active
 * exam shift, exam time window, and reporting time indicators in the timetable header.
 */
@Composable
private fun GlowingShiftTimingBadge(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "shift_timing_glow_pulse")
    val glowProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shift_timing_glow_progress"
    )

    val haloAlpha = 0.08f + (0.20f * glowProgress)
    val borderAlpha = 0.42f + (0.52f * glowProgress)
    val dotAlpha = 0.48f + (0.52f * glowProgress)
    val haloSpreadPx = 2f + (4f * glowProgress)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = borderAlpha)),
        modifier = modifier.drawBehind {
            val spread = haloSpreadPx.dp.toPx()
            drawRoundRect(
                color = accentColor.copy(alpha = haloAlpha),
                topLeft = Offset(-spread, -spread),
                size = Size(size.width + spread * 2f, size.height + spread * 2f),
                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
            )
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = dotAlpha))
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }
    }
}

@Composable
private fun AnimatedNoticeBoardDateCard(
    row: ExamTimetableAndAdmitCardEngine.NoticeBoardRow,
    index: Int,
    todayIso: String,
    animationKey: String,
    modifier: Modifier = Modifier
) {
    val entranceProgress = remember(animationKey) { Animatable(0f) }
    LaunchedEffect(animationKey) {
        delay((index.coerceAtMost(8) * 45L))
        entranceProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    var expanded by remember(animationKey) { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "notice_card_chevron"
    )

    val isTodayExam = row.examDateIso.trim() == todayIso
    val isCompletedExam = row.examDateIso.isNotBlank() && row.examDateIso.trim() < todayIso

    val pulseAlpha = if (isTodayExam) {
        val infiniteTransition = rememberInfiniteTransition(label = "exam_today_pulse")
        val p by infiniteTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "exam_today_dot_alpha"
        )
        p
    } else 1f

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isTodayExam) {
                EmeraldPresentContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isTodayExam) 1.5.dp else 1.dp,
            color = if (isTodayExam) EmeraldPresent else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entranceProgress.value
                translationY = (1f - entranceProgress.value) * 34f
                scaleX = 0.97f + (0.03f * entranceProgress.value)
                scaleY = 0.97f + (0.03f * entranceProgress.value)
            }
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .clickable { expanded = !expanded }
            .testTag("exam_tt_animated_date_card_${row.examDateIso}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isTodayExam) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldPresent.copy(alpha = pulseAlpha))
                            )
                        }
                        Text(
                            text = "${row.dateDisplay} • ${row.dayBilingual}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isTodayExam) EmeraldPresent else MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "${row.shiftLabel} • ${row.timeWindow} (रिपोर्टिंग: ${row.reportingTime})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when {
                            isTodayExam -> EmeraldPresent
                            isCompletedExam -> MaterialTheme.colorScheme.surfaceVariant
                            else -> SaffronContainer
                        }
                    ) {
                        Text(
                            text = when {
                                isTodayExam -> "आज परीक्षा"
                                isCompletedExam -> "पूर्ण"
                                else -> "${row.classSubjectSummaries.size} पेपर"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isTodayExam -> MaterialTheme.colorScheme.onPrimary
                                isCompletedExam -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> SaffronGold
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "संक्षिप्त करें" else "विस्तृत देखें",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(200)),
                exit = shrinkVertically() + fadeOut(tween(150))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    HorizontalDivider()
                    row.classSubjectSummaries.forEach { cell ->
                        Text(
                            text = "• ${cell.displayLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedDpiInstructionsCard(modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "dpi_instr_chevron"
    )
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .clickable { expanded = !expanded }
            .testTag("dpi_instructions_animated_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "लोक शिक्षण संचालनालय म.प्र. के आधिकारिक 6 निर्देश (DPI Pre-Board Instructions)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "निर्देश छुपाएँ" else "निर्देश देखें",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DpiPreBoard2026Preset.OFFICIAL_DPI_INSTRUCTIONS_HI.forEachIndexed { idx, line ->
                        Text(
                            text = "${idx + 1}. $line",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (idx == 5) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrincipalLocalHolidayRescheduleDialog(
    preBoardSchedules: List<TermExamSchedule>,
    isBusy: Boolean,
    onConfirm: (List<TermExamSchedule>) -> Unit,
    onDismiss: () -> Unit
) {
    var targetClass by remember { mutableStateOf("10") }
    val classUniquePapers = remember(preBoardSchedules, targetClass) {
        preBoardSchedules
            .filter { it.className.trim() == targetClass }
            .distinctBy { "${it.subjectCode}_${it.subjectName}" }
            .sortedBy { it.examDateIso }
    }
    var selectedPaper by remember(targetClass, classUniquePapers) { mutableStateOf(classUniquePapers.firstOrNull()) }
    var newDateIso by remember(selectedPaper?.id) { mutableStateOf(selectedPaper?.examDateIso.orEmpty()) }
    var reason by remember { mutableStateOf("जिला स्थानीय अवकाश (District Local Holiday)") }

    val validationError = remember(targetClass, newDateIso) {
        if (newDateIso.isBlank()) "नई दिनांक (YYYY-MM-DD) दर्ज करें।"
        else DpiPreBoard2026Preset.validateWithinDpiWindow(targetClass, newDateIso)
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        modifier = Modifier.testTag("dpi_local_holiday_reschedule_dialog"),
        title = {
            Text(
                "प्राचार्य स्तर पुनर्निर्धारण (DPI निर्देश #1/#2)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (targetClass == "10") "कक्षा 10वीं आधिकारिक अवधि: 11.01.2027 – 21.01.2027"
                    else "कक्षा 12वीं आधिकारिक अवधि: 09.01.2027 – 23.01.2027",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("10", "12").forEach { cls ->
                        FilterChip(
                            selected = targetClass == cls,
                            onClick = { targetClass = cls },
                            label = { Text("कक्षा $cls") }
                        )
                    }
                }
                Text("पुनर्निर्धारित करने हेतु प्रश्नपत्र चुनें:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    classUniquePapers.forEach { paper ->
                        FilterChip(
                            selected = selectedPaper?.id == paper.id,
                            onClick = { selectedPaper = paper },
                            label = {
                                Text(
                                    "${IstDateTimeHelper.formatDateDdMmYyyyIst(paper.examDateIso)} • ${paper.subjectName.substringBefore(" (").take(18)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = newDateIso,
                    onValueChange = { newDateIso = it.trim() },
                    label = { Text("नई परीक्षा दिनांक (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("कारण (जैसे: स्थानीय अवकाश / शेष विषय)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (validationError != null) {
                    Text(
                        text = validationError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = selectedPaper ?: return@Button
                    val matchingAllSections = preBoardSchedules.filter {
                        it.className.trim() == chosen.className.trim() &&
                            it.subjectCode.equals(chosen.subjectCode, ignoreCase = true)
                    }
                    val updated = matchingAllSections.mapNotNull { sc ->
                        DpiPreBoard2026Preset.rescheduleForLocalHoliday(sc, newDateIso, reason).getOrNull()
                    }
                    if (updated.isNotEmpty()) onConfirm(updated)
                },
                enabled = selectedPaper != null && validationError == null && !isBusy,
                modifier = Modifier.testTag("dpi_reschedule_confirm_btn")
            ) {
                Text("तिथि अपडेट करें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("रद्द करें") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoScheduleGapDaysDialog(
    ownerId: String,
    academicSession: String,
    defaultTerm: ExamTermType,
    holidayDatesIso: Set<String>,
    existingSchedules: List<TermExamSchedule>,
    studentStreams: List<StudentStreamAssignment>,
    students: List<Student>,
    actorName: String,
    isBusy: Boolean,
    onConfirm: (List<TermExamSchedule>) -> Unit,
    onDismiss: () -> Unit
) {
    var term by remember { mutableStateOf(defaultTerm) }
    var targetClass by remember { mutableStateOf("11") }
    var targetSection by remember { mutableStateOf("A") }
    var selectedStream by remember { mutableStateOf(MpbseStreamGroup.SCIENCE_PCB) }
    var selectedNsqf by remember { mutableStateOf<MpbseSubjectBlueprint?>(null) }
    var startDateIso by remember { mutableStateOf(IstDateTimeHelper.todayIsoIst()) }
    var gapDays by remember { mutableIntStateOf(1) }
    var shift by remember { mutableStateOf(ExamShift.MORNING) }
    var reportingTime by remember { mutableStateOf("08:30 AM") }
    var startTime by remember { mutableStateOf("09:00 AM") }
    var endTime by remember { mutableStateOf("12:00 PM") }

    val isHigherSec = targetClass in setOf("11", "12")
    val isHighOrHigher = targetClass in setOf("9", "10", "11", "12")

    val previewSchedules = remember(
        term, targetClass, targetSection, selectedStream, selectedNsqf,
        startDateIso, gapDays, shift, reportingTime, startTime, endTime, holidayDatesIso
    ) {
        val effStream = when {
            isHigherSec -> selectedStream
            targetClass in setOf("9", "10") -> MpbseStreamGroup.HIGH_SCHOOL_GENERAL
            else -> null
        }
        val subjects = ExamTimetableAndAdmitCardEngine.defaultSubjectsForClassAndStream(
            className = targetClass,
            stream = effStream,
            termType = term,
            includeNsqfSubject = if (isHighOrHigher) selectedNsqf else null
        )
        ExamTimetableAndAdmitCardEngine.autoScheduleWithGapDays(
            ownerId = ownerId,
            academicSession = academicSession,
            termType = term,
            className = targetClass,
            section = targetSection,
            stream = effStream,
            subjects = subjects,
            startDateIso = startDateIso,
            gapDays = gapDays,
            shift = shift,
            reportingTime = reportingTime,
            startTime = startTime,
            endTime = endTime,
            holidayDatesIso = holidayDatesIso,
            existingSchedules = existingSchedules,
            studentStreams = studentStreams,
            students = students,
            actorName = actorName
        )
    }

    val startDateWarn = remember(startDateIso, holidayDatesIso) {
        ExamTimetableAndAdmitCardEngine.validateSundayOrHoliday(startDateIso, holidayDatesIso)
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        modifier = Modifier.testTag("auto_schedule_gap_days_dialog"),
        title = {
            Text("गैप-डेज़ ऑटो परीक्षा शेड्यूलर", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("1. परीक्षा श्रेणी", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ExamTermType.entries.forEach { t ->
                        FilterChip(
                            selected = term == t,
                            onClick = { term = t },
                            label = { Text(t.hindiLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("2. कक्षा एवं वर्ग", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12").forEach { cls ->
                        FilterChip(
                            selected = targetClass == cls,
                            onClick = { targetClass = cls },
                            label = { Text("कक्षा $cls", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                if (isHigherSec) {
                    Text("3. संकाय (Class 11–12 Stream)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        MpbseStreamGroup.forClass(targetClass).forEach { st ->
                            FilterChip(
                                selected = selectedStream == st,
                                onClick = { selectedStream = st },
                                label = { Text(ExamTimetableAndAdmitCardEngine.shortStreamTag(st.code), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                if (isHighOrHigher) {
                    Text("व्यावसायिक / NSQF विषय (वैकल्पिक)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = selectedNsqf == null,
                            onClick = { selectedNsqf = null },
                            label = { Text("कोई नहीं", style = MaterialTheme.typography.labelSmall) }
                        )
                        MpbseSubjectCatalog.NSQF_VOCATIONAL.take(4).forEach { voc ->
                            FilterChip(
                                selected = selectedNsqf?.subjectCode == voc.subjectCode,
                                onClick = { selectedNsqf = voc },
                                label = { Text(voc.nameEn.substringBefore(" ("), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startDateIso,
                        onValueChange = { startDateIso = it },
                        label = { Text("प्रारंभ दिनांक (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = targetSection,
                        onValueChange = { targetSection = it.uppercase(Locale.ROOT).take(3) },
                        label = { Text("वर्ग (Sec)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.6f)
                    )
                }

                if (startDateWarn != null) {
                    Text(
                        text = "$startDateWarn (ऑटो-शेड्यूलर स्वतः अगले कार्यदिवस पर आगे बढ़ेगा)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Text("तैयारी अंतराल (Gap Days — रविवार/अवकाश स्वतः छूटेंगे)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 1, 2, 3).forEach { g ->
                        FilterChip(
                            selected = gapDays == g,
                            onClick = { gapDays = g },
                            label = { Text(if (g == 0) "लगातार (0)" else "$g दिन गैप") }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExamShift.entries.forEach { s ->
                        FilterChip(
                            selected = shift == s,
                            onClick = {
                                shift = s
                                reportingTime = if (s == ExamShift.MORNING) "08:30 AM" else "12:30 PM"
                                startTime = s.defaultStart
                                endTime = s.defaultEnd
                            },
                            label = { Text(s.hindiLabel) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = reportingTime,
                        onValueChange = { reportingTime = it },
                        label = { Text("रिपोर्टिंग") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("प्रारंभ") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("समाप्ति") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider()
                Text(
                    "पूर्वावलोकन (${previewSchedules.size} विषय — Sunday/Holiday सुरक्षित):",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                previewSchedules.forEach { sc ->
                    Text(
                        text = "• ${IstDateTimeHelper.formatDateDdMmYyyyIst(sc.examDateIso)} (${ExamTimetableAndAdmitCardEngine.dayOfWeekBilingual(sc.examDateIso).substringBefore(" /")}) — (${sc.subjectCode}) ${sc.subjectName}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(previewSchedules) },
                enabled = previewSchedules.isNotEmpty() && !isBusy,
                modifier = Modifier.testTag("auto_schedule_confirm_btn")
            ) {
                Text("${previewSchedules.size} परीक्षाएँ सेव करें", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("रद्द करें") }
        }
    )
}
