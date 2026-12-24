package com.example.ui.screens.pratibha

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.PRATIBHA_PARV_CLASSES
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSnapshot
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.model.formatPratibhaNumber
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronGold
import com.example.util.ExportedArtifact
import com.example.util.LowAttendanceExportHelper
import com.example.util.Prapatra3DifficultyLevel
import com.example.util.Prapatra3EmptyState
import com.example.util.Prapatra3PaperSize
import com.example.util.Prapatra3Report
import com.example.util.Prapatra3SyncTarget
import com.example.util.Prapatra3ViewMode
import com.example.util.Prapatra3WeakStudentItem
import com.example.util.PratibhaParvPdfExporter
import com.example.util.PratibhaParvPrapatra1Engine
import com.example.util.PratibhaParvPrapatra3Engine
import com.example.util.PratibhaParvPrapatra3Exporter
import com.example.util.ResolvedExamAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

private val P3Border = Color(0xFF000000)
private val P3HeaderBg = Color(0xFFF1F5F9)
private val P3TotalBg = Color(0xFFE2E8F0)
private val P3AbsentRed = Color(0xFFDC2626)

/**
 * Official Printable "शैक्षिक मूल्यांकन प्रपत्र-3" (Question-wise & Learning Outcome [LO] Analysis),
 * with Hard Spots (<threshold%), Multi-Section Combined View with LO aggregation fallback,
 * interactive charts, clickable weak-student drawer + remedial group print sheet,
 * 5-sheet dynamic-formula Excel, PDF, Print, and Firestore Analysis Snapshot.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PratibhaParvPrapatra3Panel(
    schoolNameHi: String,
    defaultAcademicSession: String,
    udiseCode: String,
    actorUid: String,
    actorName: String,
    isPrincipalOrAdmin: Boolean,
    settings: SchoolSettings,
    allStudents: List<Student>,
    exams: List<PratibhaParvExam>,
    learningOutcomes: List<PratibhaParvLearningOutcome>,
    sheets: List<PratibhaParvSheet>,
    snapshots: List<PratibhaParvSnapshot>,
    resolvedAccess: ResolvedExamAccess,
    onSavePdfArtifact: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    onSaveSnapshot: (PratibhaParvSnapshot) -> Unit,
    onDeleteSnapshot: (String) -> Unit,
    onJumpToPrapatra1: (className: String, sectionName: String) -> Unit,
    onJumpToPrapatra2: () -> Unit,
    onJumpToConfigSetup: (className: String, sectionName: String, subjectLabel: String, examId: String?) -> Unit,
    onJumpToMarksEntry: (className: String, sectionName: String, subjectLabel: String, examId: String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val devanagariFont = remember { FontFamily(Font(R.font.noto_sans_devanagari)) }

    if (!resolvedAccess.canView) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, CrimsonAbsent.copy(alpha = 0.4f))) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(32.dp))
                    Text("प्रपत्र-3 देखने की अनुमति नहीं है", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "आपकी वर्तमान भूमिका या यूज़र अनुमति ओवरराइड में प्रतिभा पर्व (प्रपत्र-3) व्यू अक्षम है।",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    val availableSessions = remember(defaultAcademicSession, exams, sheets) {
        (listOf(defaultAcademicSession.ifBlank { "2026-27" }) +
            exams.map { it.academicSession } +
            sheets.map { it.academicSession })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedDescending()
    }

    val availableClasses = remember(resolvedAccess, exams, sheets, allStudents) {
        if (resolvedAccess.hasSchoolWideAccess || resolvedAccess.canManage) {
            PratibhaParvPrapatra1Engine.CLASSES_6_TO_8 + PRATIBHA_PARV_CLASSES.filter { it !in PratibhaParvPrapatra1Engine.CLASSES_6_TO_8 }
        } else {
            val fromAlloc = resolvedAccess.allowedClassNames.filter { it in PRATIBHA_PARV_CLASSES }
            val fromHome = resolvedAccess.homeroomSections.map { it.normalizedClass }.filter { it in PRATIBHA_PARV_CLASSES }
            (fromAlloc + fromHome).distinct().sortedBy { it.toIntOrNull() ?: 99 }
        }
    }

    if (availableClasses.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("कोई आवंटन उपलब्ध नहीं", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("आपके खाते में अभी प्रपत्र-3 विश्लेषण के लिए कोई कक्षा/विषय आवंटित नहीं है।", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                }
            }
        }
        return
    }

    var selectedSession by remember(availableSessions) { mutableStateOf(availableSessions.firstOrNull() ?: "2026-27") }
    var selectedClass by remember(availableClasses) { mutableStateOf(availableClasses.firstOrNull() ?: "6") }
    LaunchedEffect(availableClasses) {
        if (selectedClass !in availableClasses) selectedClass = availableClasses.first()
    }

    val availableSubjects = remember(selectedClass, exams, sheets, resolvedAccess) {
        PratibhaParvPrapatra3Engine.buildAvailableSubjectsForClass(selectedClass, exams, sheets, resolvedAccess)
    }
    var selectedSubject by remember(selectedClass, availableSubjects) {
        mutableStateOf(availableSubjects.firstOrNull().orEmpty())
    }
    LaunchedEffect(availableSubjects) {
        if (availableSubjects.isNotEmpty() && selectedSubject !in availableSubjects) {
            selectedSubject = availableSubjects.first()
        }
    }

    val availableSections = remember(selectedClass, selectedSubject, allStudents, settings, exams, sheets, resolvedAccess) {
        PratibhaParvPrapatra3Engine.resolveSectionsForClassSubject(
            className = selectedClass,
            subjectName = selectedSubject,
            students = allStudents,
            settings = settings,
            exams = exams,
            sheets = sheets,
            resolvedAccess = resolvedAccess
        ).ifEmpty { listOf("A") }
    }
    var selectedSection by remember(selectedClass, selectedSubject, availableSections) {
        mutableStateOf(availableSections.firstOrNull() ?: "A")
    }
    var combineAllSections by remember(selectedClass, selectedSubject) { mutableStateOf(false) }
    LaunchedEffect(availableSections) {
        if (selectedSection !in availableSections) selectedSection = availableSections.first()
        if (availableSections.size < 2) combineAllSections = false
    }

    var viewMode by remember { mutableStateOf(Prapatra3ViewMode.COMBINED_FULL) }
    var paperSize by remember { mutableStateOf(Prapatra3PaperSize.A4_LANDSCAPE) }
    var hardThresholdPct by remember { mutableIntStateOf(50) }
    var masteredThresholdPct by remember { mutableIntStateOf(75) }
    var sortByLowestMastery by remember { mutableStateOf(false) }
    var showQuestionText by remember { mutableStateOf(false) }
    var showPartialAndBlank by remember { mutableStateOf(true) }
    var hardSpotsOnly by remember { mutableStateOf(false) }
    var showCopiedBadge by remember { mutableStateOf(true) }
    var showChartsOnPrint by remember { mutableStateOf(true) }
    var blankRegisterMode by remember { mutableStateOf(false) }

    var showSessionMenu by remember { mutableStateOf(false) }
    var showThresholdDialog by remember { mutableStateOf(false) }
    var weakDrawerTitle by remember { mutableStateOf("") }
    var weakDrawerStudents by remember { mutableStateOf<List<Prapatra3WeakStudentItem>>(emptyList()) }
    var showSaveSnapshotDialog by remember { mutableStateOf(false) }
    var snapshotNoteDraft by remember { mutableStateOf("") }
    var showSnapshotsHistoryDialog by remember { mutableStateOf(false) }

    var isExporting by remember { mutableStateOf(false) }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var previewArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }

    val targetSections = remember(combineAllSections, availableSections, selectedSection) {
        if (combineAllSections && availableSections.size >= 2) availableSections else listOf(selectedSection)
    }

    val report = remember(
        selectedSession, schoolNameHi, udiseCode, selectedClass, targetSections, selectedSubject,
        allStudents, exams, sheets, learningOutcomes, settings, resolvedAccess,
        hardThresholdPct, masteredThresholdPct, sortByLowestMastery, blankRegisterMode
    ) {
        PratibhaParvPrapatra3Engine.calculatePrapatra3Dataset(
            academicSession = selectedSession,
            schoolNameHi = schoolNameHi,
            udiseCode = udiseCode,
            className = selectedClass,
            sectionIds = targetSections,
            subjectName = selectedSubject,
            allStudents = allStudents,
            exams = exams,
            sheets = sheets,
            learningOutcomes = learningOutcomes,
            settings = settings,
            resolvedAccess = resolvedAccess,
            hardThresholdPct = hardThresholdPct,
            masteredThresholdPct = masteredThresholdPct,
            sortByLowestMastery = sortByLowestMastery,
            blankRegisterMode = blankRegisterMode
        )
    }

    val prapatra3Snapshots = remember(snapshots) {
        snapshots.filter { it.reportType == "prapatra_3" }
    }
    val canSaveSnapshot = isPrincipalOrAdmin || resolvedAccess.hasSchoolWideAccess
    val exportEnabled = resolvedAccess.canExport && !isExporting && report.emptyState == Prapatra3EmptyState.READY

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pratibha_prapatra3_panel"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. FILTER & EXPORT TOOLBAR
        item(key = "p3_toolbar") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "शैक्षिक मूल्यांकन प्रपत्र-3 (प्रश्नवार एवं LO विश्लेषण)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RoyalIndigo
                            )
                            Text(
                                "ब्लूप्रिंट, आइटमवार उत्तर, कठिन क्षेत्र (<$hardThresholdPct%), LO मैट्रिक्स एवं प्रपत्र-1 मिलान",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showThresholdDialog = true },
                                modifier = Modifier.testTag("p3_thresholds_btn")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = "कठिनाई सीमा समायोजित करें")
                            }
                            Box {
                                OutlinedButton(
                                    onClick = { showSessionMenu = true },
                                    modifier = Modifier.testTag("p3_session_btn")
                                ) {
                                    Text("सत्र $selectedSession", style = MaterialTheme.typography.labelMedium)
                                    Icon(Icons.Default.ExpandMore, contentDescription = "सत्र चुनें", modifier = Modifier.size(16.dp))
                                }
                                DropdownMenu(expanded = showSessionMenu, onDismissRequest = { showSessionMenu = false }) {
                                    availableSessions.forEach { sess ->
                                        DropdownMenuItem(text = { Text("सत्र $sess") }, onClick = { selectedSession = sess; showSessionMenu = false })
                                    }
                                }
                            }
                        }
                    }

                    // Class & Section Picker
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = { selectedClass = cls },
                                label = { Text("कक्षा $cls", fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("p3_class_$cls")
                            )
                        }
                        if (availableSections.size >= 2) {
                            item {
                                FilterChip(
                                    selected = combineAllSections,
                                    onClick = { combineAllSections = true },
                                    label = { Text("सभी सेक्शन (Combined)") },
                                    modifier = Modifier.testTag("p3_sec_combined")
                                )
                            }
                        }
                        items(availableSections) { sec ->
                            FilterChip(
                                selected = !combineAllSections && selectedSection == sec,
                                onClick = { combineAllSections = false; selectedSection = sec },
                                label = { Text("से. $sec") },
                                modifier = Modifier.testTag("p3_sec_$sec")
                            )
                        }
                    }

                    // Subject Picker
                    if (availableSubjects.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(availableSubjects) { sub ->
                                FilterChip(
                                    selected = selectedSubject == sub,
                                    onClick = { selectedSubject = sub },
                                    label = { Text(sub) },
                                    modifier = Modifier.testTag("p3_subject_${sub.take(12)}")
                                )
                            }
                        }
                    }

                    // View Tabs
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(Prapatra3ViewMode.entries) { mode ->
                            FilterChip(
                                selected = viewMode == mode,
                                onClick = { viewMode = mode },
                                label = { Text(mode.labelHi, fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("p3_view_${mode.name}")
                            )
                        }
                    }

                    // Formatting & Analysis Toggles
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = hardSpotsOnly,
                            onClick = { hardSpotsOnly = !hardSpotsOnly },
                            label = { Text("केवल कठिन क्षेत्र (<$hardThresholdPct%)") },
                            modifier = Modifier.testTag("p3_toggle_hard_only")
                        )
                        FilterChip(
                            selected = sortByLowestMastery,
                            onClick = { sortByLowestMastery = !sortByLowestMastery },
                            label = { Text("कमजोर क्षेत्र पहले") },
                            modifier = Modifier.testTag("p3_toggle_sort")
                        )
                        FilterChip(
                            selected = showQuestionText,
                            onClick = { showQuestionText = !showQuestionText },
                            label = { Text("प्रश्न पाठ दिखाएँ") },
                            modifier = Modifier.testTag("p3_toggle_qtext")
                        )
                        FilterChip(
                            selected = showPartialAndBlank,
                            onClick = { showPartialAndBlank = !showPartialAndBlank },
                            label = { Text("आंशिक / अप्रयासित") },
                            modifier = Modifier.testTag("p3_toggle_partial")
                        )
                        FilterChip(
                            selected = showChartsOnPrint,
                            onClick = { showChartsOnPrint = !showChartsOnPrint },
                            label = { Text("प्रिंट में चार्ट") },
                            modifier = Modifier.testTag("p3_toggle_charts")
                        )
                        FilterChip(
                            selected = showCopiedBadge,
                            onClick = { showCopiedBadge = !showCopiedBadge },
                            label = { Text("कॉपी-स्रोत बैज") },
                            modifier = Modifier.testTag("p3_toggle_copied_badge")
                        )
                        FilterChip(
                            selected = blankRegisterMode,
                            onClick = { blankRegisterMode = !blankRegisterMode },
                            label = { Text("Blank Register") },
                            modifier = Modifier.testTag("p3_toggle_blank")
                        )
                        FilterChip(
                            selected = paperSize == Prapatra3PaperSize.A3_LANDSCAPE,
                            onClick = {
                                paperSize = if (paperSize == Prapatra3PaperSize.A4_LANDSCAPE) {
                                    Prapatra3PaperSize.A3_LANDSCAPE
                                } else {
                                    Prapatra3PaperSize.A4_LANDSCAPE
                                }
                            },
                            label = { Text("Paper: ${paperSize.name.replace('_', ' ')}") },
                            modifier = Modifier.testTag("p3_toggle_paper")
                        )
                    }

                    // Cross-links row
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            OutlinedButton(onClick = { onJumpToMarksEntry(selectedClass, selectedSection, selectedSubject, report.primaryExamId) }) {
                                Text("अंक पत्रक खोलें ↗", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        item {
                            OutlinedButton(onClick = { onJumpToConfigSetup(selectedClass, selectedSection, selectedSubject, report.primaryExamId) }) {
                                Text("प्रश्न एवं LO सेटअप ↗", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        item {
                            OutlinedButton(onClick = { onJumpToPrapatra1(selectedClass, selectedSection) }) {
                                Text("प्रपत्र-1 देखें ↗", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        item {
                            OutlinedButton(onClick = onJumpToPrapatra2) {
                                Text("प्रपत्र-2 देखें ↗", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    // Export & Snapshot Buttons
                    if (!resolvedAccess.canExport) {
                        Surface(color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(18.dp))
                                Text("प्रिंट / PDF / Excel एक्सपोर्ट के लिए 'Export' अनुमति आवश्यक है।", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                PratibhaParvPrapatra3Exporter.printViaWebView(
                                    context = context,
                                    report = report,
                                    viewMode = viewMode,
                                    paperSize = paperSize,
                                    showQuestionText = showQuestionText,
                                    showPartialAndBlank = showPartialAndBlank,
                                    hardSpotsOnly = hardSpotsOnly,
                                    showCopiedBadge = showCopiedBadge,
                                    showChartsOnPrint = showChartsOnPrint,
                                    onError = onShowMessage
                                )
                            },
                            enabled = exportEnabled,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalIndigo),
                            modifier = Modifier.testTag("p3_print_btn")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Print (${if (paperSize == Prapatra3PaperSize.A4_LANDSCAPE) "A4" else "A3"})")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isExporting = true
                                    val res = withContext(Dispatchers.Default) {
                                        PratibhaParvPrapatra3Exporter.generatePdf(context, report, viewMode, paperSize, hardSpotsOnly)
                                    }
                                    isExporting = false
                                    res.onSuccess { onSavePdfArtifact(it); onShowMessage("प्रपत्र-3 PDF तैयार: ${it.displayName}") }
                                        .onFailure { onShowMessage("PDF त्रुटि: ${it.localizedMessage}") }
                                }
                            },
                            enabled = exportEnabled,
                            modifier = Modifier.testTag("p3_download_pdf_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Download PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isExporting = true
                                    val res = withContext(Dispatchers.Default) {
                                        PratibhaParvPrapatra3Exporter.generatePdf(context, report, viewMode, paperSize, hardSpotsOnly)
                                    }
                                    if (res.isSuccess) {
                                        val art = res.getOrThrow()
                                        val pages = withContext(Dispatchers.IO) {
                                            PratibhaParvPdfExporter.renderPdfPreviewPages(art.file).getOrDefault(emptyList())
                                        }
                                        previewArtifact = art
                                        previewPages = pages
                                    } else {
                                        onShowMessage("PDF प्रीव्यू त्रुटि: ${res.exceptionOrNull()?.localizedMessage}")
                                    }
                                    isExporting = false
                                }
                            },
                            enabled = exportEnabled,
                            modifier = Modifier.testTag("p3_preview_pdf_btn")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("PDF प्रीव्यू")
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    isExporting = true
                                    val res = withContext(Dispatchers.Default) {
                                        PratibhaParvPrapatra3Exporter.generateExcelWorkbook(context, report)
                                    }
                                    isExporting = false
                                    res.onSuccess { art ->
                                        LowAttendanceExportHelper.shareArtifact(context, art, art.displayName)
                                        onShowMessage("प्रपत्र-3 5-शीट Excel (.xlsx) तैयार: ${art.displayName}")
                                    }.onFailure { onShowMessage("Excel त्रुटि: ${it.localizedMessage}") }
                                }
                            },
                            enabled = exportEnabled,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                            modifier = Modifier.testTag("p3_export_excel_btn")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Export Excel (.xlsx)")
                        }
                        if (canSaveSnapshot && report.emptyState == Prapatra3EmptyState.READY) {
                            OutlinedButton(
                                onClick = { snapshotNoteDraft = ""; showSaveSnapshotDialog = true },
                                modifier = Modifier.testTag("p3_save_snapshot_btn")
                            ) {
                                Icon(Icons.Default.BookmarkAdded, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Save Analysis Snapshot")
                            }
                        }
                        OutlinedButton(
                            onClick = { showSnapshotsHistoryDialog = true },
                            modifier = Modifier.testTag("p3_snapshot_history_btn")
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("स्नैपशॉट (${prapatra3Snapshots.size})")
                        }
                    }
                }
            }
        }

        // 2. EMPTY STATES (No Blueprint / No Marks Entered)
        if (report.emptyState != Prapatra3EmptyState.READY) {
            item(key = "p3_empty_state") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                    border = BorderStroke(1.2.dp, Color(0xFFF59E0B)),
                    modifier = Modifier.testTag("p3_empty_state_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(36.dp))
                        when (report.emptyState) {
                            Prapatra3EmptyState.NO_ALLOCATIONS -> {
                                Text("इस कक्षा/विषय का आवंटन उपलब्ध नहीं", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("आपके खाते में इस विषय का प्रवेश/देखने का अधिकार नहीं है।", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                            }
                            Prapatra3EmptyState.NO_BLUEPRINT -> {
                                Text("प्रश्नपत्र ब्लूप्रिंट व LO मैपिंग अभी सेट नहीं है", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "प्रपत्र-3 विश्लेषण के लिए पहले कक्षा $selectedClass ($selectedSection) • $selectedSubject का प्रश्नपत्र एवं अधिगम प्रतिफल (LO) कॉन्फ़िगर करें या अन्य सेक्शन से कॉपी करें।",
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                                Button(onClick = { onJumpToConfigSetup(selectedClass, selectedSection, selectedSubject, report.primaryExamId) }) {
                                    Text("परीक्षा एवं प्रश्नपत्र सेटअप खोलें")
                                }
                            }
                            Prapatra3EmptyState.NO_MARKS_ENTERED -> {
                                Text("अभी तक इस विषय के प्रश्नवार अंक दर्ज नहीं हुए हैं", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "ब्लूप्रिंट (${report.questionCount} प्रश्न, ${formatPratibhaNumber(report.totalMaxMarks)} अंक) तैयार है। कृपया अंक पत्रक में आइटमवार अंक प्रविष्ट करें या रिक्त प्रारूप प्रिंट करें।",
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onJumpToMarksEntry(selectedClass, selectedSection, selectedSubject, report.primaryExamId) }) {
                                        Text("अंक प्रविष्टि खोलें")
                                    }
                                    OutlinedButton(onClick = { blankRegisterMode = true }) {
                                        Text("Blank Register देखें")
                                    }
                                }
                            }
                            Prapatra3EmptyState.READY -> Unit
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // 3. SYNC STATUS BANNER
        item(key = "p3_sync_banner") {
            val isGreen = report.isFullySynced && !report.hasBlueprintMismatch
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = if (isGreen) Color(0xFFECFDF5) else Color(0xFFFFFBEB)),
                border = BorderStroke(1.2.dp, if (isGreen) EmeraldPresent else Color(0xFFF59E0B)),
                modifier = Modifier.testTag("p3_sync_banner")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            if (isGreen) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = if (isGreen) EmeraldPresent else Color(0xFFB45309)
                        )
                        Text(
                            text = if (isGreen) {
                                "प्रपत्र-1 विषय योग एवं प्रश्नवार योग पूर्णतः मिलान (Synced) • सभी प्रश्न LO से टैग हैं"
                            } else {
                                "विश्लेषण मिलान सूचना (${report.syncIssues.size} बिंदु)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isGreen) Color(0xFF065F46) else Color(0xFF92400E)
                        )
                    }
                    if (report.hasBlueprintMismatch) {
                        Text(report.blueprintMismatchDetails, style = MaterialTheme.typography.labelSmall, color = Color(0xFF92400E), fontWeight = FontWeight.Bold)
                    }
                    if (report.syncIssues.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(report.syncIssues) { issue ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        if (issue.target == Prapatra3SyncTarget.MARKS_ENTRY) {
                                            onJumpToMarksEntry(issue.className, issue.sectionName, issue.subjectLabelHi, issue.examId)
                                        } else {
                                            onJumpToConfigSetup(issue.className, issue.sectionName, issue.subjectLabelHi, issue.examId)
                                        }
                                    },
                                    leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("${issue.messageHi} ↗") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. KPI STRIP
        item(key = "p3_kpi_strip") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    P3KpiCard("प्रश्न / पूर्णांक", "${report.questionCount} प्र.", "${formatPratibhaNumber(report.totalMaxMarks)} अंक", RoyalIndigo, Modifier.weight(1f))
                    P3KpiCard("उपस्थित / अनुपस्थित", "${report.presentCount} / ${report.enrolledCount}", "अनुपस्थित: ${report.absentCount}", P3AbsentRed, Modifier.weight(1f))
                    P3KpiCard("समग्र दक्षता", "${report.overallMasteryPct}%", "दक्ष LO: ${report.masteredLoCount}/${report.loRows.size}", EmeraldPresent, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    P3KpiCard("कठिन क्षेत्र (Hard)", "${report.hardQuestionCount}", "< $hardThresholdPct% दक्षता", P3AbsentRed, Modifier.weight(1f))
                    P3KpiCard("मध्यम (Moderate)", "${report.moderateQuestionCount}", "$hardThresholdPct–$masteredThresholdPct%", SaffronGold, Modifier.weight(1f))
                    P3KpiCard("दक्ष प्रश्न (Mastered)", "${report.easyQuestionCount}", "> $masteredThresholdPct% दक्षता", EmeraldPresent, Modifier.weight(1f))
                }
            }
        }

        // 5. VISUAL CHARTS (LO Mastery Horizontal Bar + Question Stacked Full/Partial/Zero Bar)
        if (!blankRegisterMode && (report.loRows.isNotEmpty() || report.questionRows.isNotEmpty())) {
            item(key = "p3_charts") {
                Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "LO दक्षता चार्ट (कमजोर LO सबसे ऊपर — टैप करके कमजोर विद्यार्थी देखें)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigo
                        )
                        report.loRows.sortedBy { it.loMasteryPct }.take(12).forEach { lo ->
                            val barColor = when (lo.difficultyLevel) {
                                Prapatra3DifficultyLevel.HARD -> P3AbsentRed
                                Prapatra3DifficultyLevel.MODERATE -> SaffronGold
                                Prapatra3DifficultyLevel.EASY -> EmeraldPresent
                                Prapatra3DifficultyLevel.NO_DATA -> Color.Gray
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        weakDrawerTitle = "${lo.loCode} (${lo.questionNumbersLabel})"
                                        weakDrawerStudents = lo.weakStudents
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(lo.loCode, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(86.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFE2E8F0))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth((lo.loMasteryPct / 100f).coerceIn(0.02f, 1f))
                                            .background(barColor)
                                    )
                                }
                                Text("${lo.loMasteryPct}%", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = barColor, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
                            }
                        }

                        HorizontalDivider()
                        Text(
                            "प्रश्नवार प्रतिक्रिया विभाजन (हरा = पूर्ण, पीला = आंशिक, लाल = शून्य)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = RoyalIndigo
                        )
                        report.questionRows.take(15).forEach { q ->
                            val tot = (q.fullCount + q.partialCount + q.zeroCount).coerceAtLeast(1)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        weakDrawerTitle = "प्रश्न ${q.questionNo} (${q.loCode}) — कठिनाई सूची"
                                        weakDrawerStudents = q.weakStudentsList
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Q${q.questionNo}", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(11.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color(0xFFE2E8F0))
                                ) {
                                    if (q.fullCount > 0) {
                                        Box(modifier = Modifier.fillMaxHeight().weight(q.fullCount.toFloat() / tot).background(EmeraldPresent))
                                    }
                                    if (q.partialCount > 0) {
                                        Box(modifier = Modifier.fillMaxHeight().weight(q.partialCount.toFloat() / tot).background(SaffronGold))
                                    }
                                    if (q.zeroCount > 0) {
                                        Box(modifier = Modifier.fillMaxHeight().weight(q.zeroCount.toFloat() / tot).background(P3AbsentRed))
                                    }
                                }
                                Text("${q.masteryPct}%", fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
                            }
                        }
                    }
                }
            }
        }

        // 6. OFFICIAL PRINTABLE REGISTER PREVIEW ("शैक्षिक मूल्यांकन प्रपत्र-3")
        item(key = "p3_official_sheet") {
            val hScroll = rememberScrollState()
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                border = BorderStroke(1.2.dp, P3Border),
                modifier = Modifier.fillMaxWidth().testTag("p3_official_sheet_surface")
            ) {
                Column(modifier = Modifier.horizontalScroll(hScroll).padding(12.dp)) {
                    val sheetWidth = if (viewMode == Prapatra3ViewMode.COMBINED_FULL || viewMode == Prapatra3ViewMode.TABLE_C_MATRIX) {
                        maxOf(1280, 460 + report.questionCount * 42).dp
                    } else 1240.dp
                    Column(modifier = Modifier.width(sheetWidth)) {
                        // Top Header
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Text(
                                text = if (showCopiedBadge && report.copiedFromSourceLabel.isNotBlank()) {
                                    "कॉपी स्रोत: ${report.copiedFromSourceLabel}"
                                } else "",
                                fontFamily = devanagariFont,
                                fontSize = 10.5.sp,
                                color = Color(0xFF334155),
                                modifier = Modifier.weight(0.24f)
                            )
                            Text(
                                text = "प्रतिभा पर्व सत्र ${report.academicSession}",
                                fontFamily = devanagariFont,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = Color.Black,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.52f)
                            )
                            Text(
                                text = "शैक्षिक मूल्यांकन प्रपत्र-3",
                                fontFamily = devanagariFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.Black,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.24f)
                            )
                        }
                        Text(
                            text = "प्रश्नवार एवं अधिगम प्रतिफल (Learning Outcome) आधारित विश्लेषण पत्रक",
                            fontFamily = devanagariFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.Black,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp)
                        )

                        // Metadata Box
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(P3HeaderBg)
                                .border(1.dp, P3Border)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("शाला: ${report.schoolNameHi} (${report.udiseCode})", fontFamily = devanagariFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Black)
                            Text("कक्षा ${report.className} (${report.sectionLabel}) • ${report.subjectName}", fontFamily = devanagariFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Black)
                            Text("उपस्थित: ${report.presentCount}/${report.enrolledCount} | अनुपस्थित: ${report.absentCount}", fontFamily = devanagariFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Black)
                        }

                        Spacer(Modifier.height(8.dp))

                        // Table A
                        if (viewMode == Prapatra3ViewMode.COMBINED_FULL || viewMode == Prapatra3ViewMode.TABLE_A_QUESTIONS) {
                            P3SectionBanner("तालिका (अ) — प्रश्नवार विश्लेषण (कमजोर संख्या पर टैप करके विद्यार्थी सूची देखें)", devanagariFont)
                            P3TableAView(
                                report = report,
                                fontFamily = devanagariFont,
                                showQuestionText = showQuestionText,
                                showPartialAndBlank = showPartialAndBlank,
                                hardSpotsOnly = hardSpotsOnly,
                                onOpenWeakDrawer = { title, list ->
                                    weakDrawerTitle = title
                                    weakDrawerStudents = list
                                }
                            )
                            Spacer(Modifier.height(10.dp))
                        }

                        // Table B
                        if (viewMode == Prapatra3ViewMode.COMBINED_FULL || viewMode == Prapatra3ViewMode.TABLE_B_LOS) {
                            P3SectionBanner("तालिका (ब) — अधिगम प्रतिफल (LO) आधारित विश्लेषण", devanagariFont)
                            P3TableBView(
                                report = report,
                                fontFamily = devanagariFont,
                                hardSpotsOnly = hardSpotsOnly,
                                onOpenWeakDrawer = { title, list ->
                                    weakDrawerTitle = title
                                    weakDrawerStudents = list
                                }
                            )
                            Spacer(Modifier.height(10.dp))
                        }

                        // Table C
                        if (viewMode == Prapatra3ViewMode.COMBINED_FULL || viewMode == Prapatra3ViewMode.TABLE_C_MATRIX) {
                            P3SectionBanner("तालिका (स) — विद्यार्थीवार × प्रश्नवार अंक ग्रिड (Student × Question Matrix)", devanagariFont)
                            P3TableCView(
                                report = report,
                                fontFamily = devanagariFont,
                                onJumpStudentMarks = { stu ->
                                    onJumpToMarksEntry(stu.className, stu.sectionName, selectedSubject, report.primaryExamId)
                                }
                            )
                            Spacer(Modifier.height(10.dp))
                        }

                        Text(
                            text = "नोट: अनुपस्थित विद्यार्थियों को किसी भी प्रश्न या LO प्रतिशत गणना में शामिल नहीं किया गया है। रिक्त (—) प्रविष्टि को शून्य (0) नहीं माना गया है।",
                            fontFamily = devanagariFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.Black
                        )
                        Spacer(Modifier.height(24.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            listOf("विषय शिक्षक के हस्ताक्षर", "प्रधानाध्यापक के हस्ताक्षर एवं शाला सील", "जन शिक्षक / सत्यापनकर्ता के हस्ताक्षर").forEach { sig ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(260.dp)) {
                                    HorizontalDivider(color = Color.Black, thickness = 1.dp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(sig, fontFamily = devanagariFont, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = Color.Black, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Weak / Remedial Students Drawer + Print Remedial Group Sheet
    if (weakDrawerTitle.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { weakDrawerTitle = "" },
            title = { Text("$weakDrawerTitle (${weakDrawerStudents.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
            text = {
                if (weakDrawerStudents.isEmpty()) {
                    Text("इस प्रश्न / LO में कोई कमजोर विद्यार्थी चिन्हित नहीं हुआ है।")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(weakDrawerStudents) { w ->
                            Card(shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, P3AbsentRed.copy(alpha = 0.35f))) {
                                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${w.studentName} (${w.className}-${w.sectionName})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            "स्कॉलर: ${w.scholarNo.ifBlank { w.rollNo }} • पिता: ${w.fatherName.ifBlank { "—" }} • Q${w.questionNo}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "${formatPratibhaNumber(w.obtainedMarks ?: 0.0)}/${formatPratibhaNumber(w.maxMarks)}",
                                        fontWeight = FontWeight.ExtraBold,
                                        color = P3AbsentRed
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (weakDrawerStudents.isNotEmpty() && resolvedAccess.canExport) {
                    Button(
                        onClick = {
                            PratibhaParvPrapatra3Exporter.printRemedialGroupSheet(
                                context = context,
                                report = report,
                                focusTitleHi = weakDrawerTitle,
                                weakStudents = weakDrawerStudents,
                                onError = onShowMessage
                            )
                        },
                        modifier = Modifier.testTag("p3_print_remedial_group_btn")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Print Remedial Group Sheet")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { weakDrawerTitle = "" }) { Text("बंद करें") }
            }
        )
    }

    // Editable Thresholds Dialog
    if (showThresholdDialog) {
        var hardInput by remember { mutableStateOf(hardThresholdPct.toString()) }
        var masteredInput by remember { mutableStateOf(masteredThresholdPct.toString()) }
        AlertDialog(
            onDismissRequest = { showThresholdDialog = false },
            title = { Text("दक्षता एवं कठिनाई सीमा (%)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = hardInput,
                        onValueChange = { hardInput = it.filter(Char::isDigit).take(2) },
                        label = { Text("कठिन क्षेत्र (Hard Spot < %)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("p3_hard_threshold_input")
                    )
                    OutlinedTextField(
                        value = masteredInput,
                        onValueChange = { masteredInput = it.filter(Char::isDigit).take(3) },
                        label = { Text("दक्ष (Mastered > %)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("p3_mastered_threshold_input")
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val h = (hardInput.toIntOrNull() ?: 50).coerceIn(10, 85)
                    val m = (masteredInput.toIntOrNull() ?: 75).coerceIn(h + 5, 99)
                    hardThresholdPct = h
                    masteredThresholdPct = m
                    showThresholdDialog = false
                }) { Text("लागू करें") }
            }
        )
    }

    // Save Analysis Snapshot Dialog
    if (showSaveSnapshotDialog) {
        AlertDialog(
            onDismissRequest = { showSaveSnapshotDialog = false },
            title = { Text("प्रपत्र-3 विश्लेषण स्नैपशॉट सहेजें", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "कक्षा ${report.className} (${report.sectionLabel}) • ${report.subjectName} • समग्र दक्षता ${report.overallMasteryPct}% • कठिन प्रश्न: ${report.hardQuestionCount}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = snapshotNoteDraft,
                        onValueChange = { snapshotNoteDraft = it },
                        label = { Text("वैकल्पिक टिप्पणी") },
                        modifier = Modifier.fillMaxWidth().testTag("p3_snapshot_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val snap = PratibhaParvPrapatra3Engine.buildSnapshotRecord(
                            report = report,
                            savedByUid = actorUid,
                            savedByName = actorName,
                            note = snapshotNoteDraft.trim()
                        )
                        onSaveSnapshot(snap)
                        showSaveSnapshotDialog = false
                    },
                    modifier = Modifier.testTag("p3_confirm_save_snapshot_btn")
                ) { Text("स्नैपशॉट सहेजें") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveSnapshotDialog = false }) { Text("रद्द करें") }
            }
        )
    }

    // Snapshot History Dialog
    if (showSnapshotsHistoryDialog) {
        val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
        AlertDialog(
            onDismissRequest = { showSnapshotsHistoryDialog = false },
            title = { Text("प्रपत्र-3 सहेजे गए स्नैपशॉट (${prapatra3Snapshots.size})", fontWeight = FontWeight.Bold) },
            text = {
                if (prapatra3Snapshots.isEmpty()) {
                    Text("अभी तक कोई विश्लेषण स्नैपशॉट सहेजा नहीं गया है।")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(prapatra3Snapshots, key = { it.id }) { snap ->
                            Card(shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(snap.scopeLabel, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                        Text(snap.reconciliationSummary, style = MaterialTheme.typography.labelSmall)
                                        val timeTxt = snap.savedAt?.toDate()?.let { fmt.format(it) } ?: "सिंक जारी"
                                        Text("द्वारा: ${snap.savedByName.ifBlank { snap.savedByUid }} • $timeTxt", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (canSaveSnapshot) {
                                        IconButton(onClick = { onDeleteSnapshot(snap.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "स्नैपशॉट हटाएँ", tint = CrimsonAbsent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSnapshotsHistoryDialog = false }) { Text("बंद करें") } }
        )
    }

    // Native PDF Preview Dialog
    if (previewPages.isNotEmpty() && previewArtifact != null) {
        AlertDialog(
            onDismissRequest = { previewPages = emptyList(); previewArtifact = null },
            title = { Text("प्रपत्र-3 PDF प्रीव्यू (${previewPages.size} पृष्ठ)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(previewPages.size) { index ->
                        val bmp = previewPages[index]
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "प्रपत्र-3 पृष्ठ ${index + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val art = previewArtifact
                    previewPages = emptyList(); previewArtifact = null
                    art?.let { onSavePdfArtifact(it) }
                }) { Text("डाउनलोड / शेयर") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        previewArtifact?.let { LowAttendanceExportHelper.printPdfArtifact(context, it, it.displayName) }
                    }) { Text("प्रिंट") }
                    TextButton(onClick = { previewPages = emptyList(); previewArtifact = null }) { Text("बंद करें") }
                }
            }
        )
    }
}

@Composable
private fun P3KpiCard(title: String, value: String, subtitle: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun P3SectionBanner(title: String, fontFamily: FontFamily) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFEEF2FF))
            .border(1.dp, P3Border)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(title, fontFamily = fontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = Color(0xFF1E355E))
    }
}

@Composable
private fun P3TableAView(
    report: Prapatra3Report,
    fontFamily: FontFamily,
    showQuestionText: Boolean,
    showPartialAndBlank: Boolean,
    hardSpotsOnly: Boolean,
    onOpenWeakDrawer: (String, List<Prapatra3WeakStudentItem>) -> Unit
) {
    val rows = if (hardSpotsOnly) report.questionRows.filter { it.isHardSpot } else report.questionRows
    val showPartCol = showPartialAndBlank && report.hasAnyMultiMarkQuestions
    val blank = report.blankRegisterMode

    Column(modifier = Modifier.border(1.dp, P3Border)) {
        Row(modifier = Modifier.height(IntrinsicSize.Min).background(P3HeaderBg)) {
            P3Cell("प्र.क्र.", 54.dp, fontFamily, bold = true)
            if (showQuestionText) P3Cell("प्रश्न / प्रकार", 180.dp, fontFamily, bold = true)
            P3Cell("LO कोड व विवरण", 250.dp, fontFamily, bold = true)
            P3Cell("पू.अ.", 52.dp, fontFamily, bold = true)
            P3Cell("उप.", 56.dp, fontFamily, bold = true)
            P3Cell("पूर्ण सही", 82.dp, fontFamily, bold = true)
            if (showPartCol) P3Cell("आंशिक", 74.dp, fontFamily, bold = true)
            P3Cell("शून्य (0)", 82.dp, fontFamily, bold = true)
            if (showPartialAndBlank) P3Cell("अप्रयासित", 72.dp, fontFamily, bold = true)
            P3Cell("औसत", 60.dp, fontFamily, bold = true)
            P3Cell("दक्षता %", 70.dp, fontFamily, bold = true)
            P3Cell("स्तर", 148.dp, fontFamily, bold = true)
        }
        rows.forEach { q ->
            val bg = when (q.difficultyLevel) {
                Prapatra3DifficultyLevel.HARD -> Color(0xFFFEF2F2)
                Prapatra3DifficultyLevel.EASY -> Color(0xFFF0FDF4)
                else -> Color.White
            }
            val lvlCol = when (q.difficultyLevel) {
                Prapatra3DifficultyLevel.HARD -> P3AbsentRed
                Prapatra3DifficultyLevel.MODERATE -> Color(0xFF92400E)
                Prapatra3DifficultyLevel.EASY -> Color(0xFF166534)
                Prapatra3DifficultyLevel.NO_DATA -> Color.Gray
            }
            Row(modifier = Modifier.height(IntrinsicSize.Min).background(bg)) {
                P3Cell("Q${q.questionNo}", 54.dp, fontFamily, bold = true)
                if (showQuestionText) P3Cell(q.questionText.ifBlank { q.questionType }, 180.dp, fontFamily, align = TextAlign.Start)
                P3Cell("${q.loCode} — ${q.loDescription}", 250.dp, fontFamily, align = TextAlign.Start)
                P3Cell(formatPratibhaNumber(q.maxMarks), 52.dp, fontFamily)
                P3Cell(if (blank) "" else "${q.presentWithEntryCount}", 56.dp, fontFamily)
                P3Cell(if (blank) "" else "${q.fullCount} (${q.fullPct}%)", 82.dp, fontFamily)
                if (showPartCol) P3Cell(if (blank) "" else "${q.partialCount} (${q.partialPct}%)", 74.dp, fontFamily)
                Box(
                    modifier = Modifier
                        .width(82.dp)
                        .fillMaxHeight()
                        .border(0.7.dp, P3Border)
                        .minimumInteractiveComponentSize()
                        .clickable(enabled = q.weakStudentsList.isNotEmpty()) {
                            onOpenWeakDrawer("प्रश्न Q${q.questionNo} (${q.loCode})", q.weakStudentsList)
                        }
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (blank) "" else "${q.zeroCount} (${q.zeroPct}%)",
                        fontFamily = fontFamily,
                        fontWeight = if (q.weakStudentsList.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 11.sp,
                        color = if (q.weakStudentsList.isNotEmpty()) RoyalIndigo else Color.Black,
                        textAlign = TextAlign.Center
                    )
                }
                if (showPartialAndBlank) P3Cell(if (blank) "" else "${q.unattemptedCount}", 72.dp, fontFamily)
                P3Cell(if (blank) "" else formatPratibhaNumber(q.avgMarks), 60.dp, fontFamily)
                P3Cell(if (blank) "" else "${q.masteryPct}%", 70.dp, fontFamily, bold = true, color = lvlCol)
                P3Cell(if (blank) "" else q.difficultyLevel.labelHi, 148.dp, fontFamily, bold = true, color = lvlCol)
            }
        }
        if (!blank) {
            Row(modifier = Modifier.height(IntrinsicSize.Min).background(P3TotalBg)) {
                P3Cell("कुल", 54.dp, fontFamily, bold = true)
                if (showQuestionText) P3Cell("${rows.size} प्रश्न", 180.dp, fontFamily, bold = true)
                P3Cell("कठिन: ${report.hardQuestionCount} | मध्यम: ${report.moderateQuestionCount} | दक्ष: ${report.easyQuestionCount}", 250.dp, fontFamily, bold = true, align = TextAlign.Start)
                P3Cell(formatPratibhaNumber(report.totalMaxMarks), 52.dp, fontFamily, bold = true)
                P3Cell("${report.presentCount}", 56.dp, fontFamily, bold = true)
                P3Cell("${rows.sumOf { it.fullCount }}", 82.dp, fontFamily, bold = true)
                if (showPartCol) P3Cell("${rows.sumOf { it.partialCount }}", 74.dp, fontFamily, bold = true)
                P3Cell("${rows.sumOf { it.zeroCount }}", 82.dp, fontFamily, bold = true)
                if (showPartialAndBlank) P3Cell("${rows.sumOf { it.unattemptedCount }}", 72.dp, fontFamily, bold = true)
                P3Cell("—", 60.dp, fontFamily, bold = true)
                P3Cell("${report.overallMasteryPct}%", 70.dp, fontFamily, bold = true)
                P3Cell("समेकित", 148.dp, fontFamily, bold = true)
            }
        }
    }
}

@Composable
private fun P3TableBView(
    report: Prapatra3Report,
    fontFamily: FontFamily,
    hardSpotsOnly: Boolean,
    onOpenWeakDrawer: (String, List<Prapatra3WeakStudentItem>) -> Unit
) {
    val rows = if (hardSpotsOnly) report.loRows.filter { it.difficultyLevel == Prapatra3DifficultyLevel.HARD } else report.loRows
    val blank = report.blankRegisterMode
    Column(modifier = Modifier.border(1.dp, P3Border)) {
        Row(modifier = Modifier.height(IntrinsicSize.Min).background(P3HeaderBg)) {
            P3Cell("LO कोड", 112.dp, fontFamily, bold = true)
            P3Cell("अधिगम प्रतिफल (LO विवरण)", 340.dp, fontFamily, bold = true)
            P3Cell("संबद्ध प्रश्न", 136.dp, fontFamily, bold = true)
            P3Cell("अंक", 64.dp, fontFamily, bold = true)
            P3Cell("प्रतिक्रिया", 76.dp, fontFamily, bold = true)
            P3Cell("प्राप्त / संभाव्य", 118.dp, fontFamily, bold = true)
            P3Cell("LO दक्षता %", 86.dp, fontFamily, bold = true)
            P3Cell("कमजोर छात्र", 92.dp, fontFamily, bold = true)
            P3Cell("प्राथमिकता", 156.dp, fontFamily, bold = true)
        }
        rows.forEach { lo ->
            val bg = when (lo.difficultyLevel) {
                Prapatra3DifficultyLevel.HARD -> Color(0xFFFEF2F2)
                Prapatra3DifficultyLevel.EASY -> Color(0xFFF0FDF4)
                else -> Color.White
            }
            val lvlCol = when (lo.difficultyLevel) {
                Prapatra3DifficultyLevel.HARD -> P3AbsentRed
                Prapatra3DifficultyLevel.MODERATE -> Color(0xFF92400E)
                Prapatra3DifficultyLevel.EASY -> Color(0xFF166534)
                Prapatra3DifficultyLevel.NO_DATA -> Color.Gray
            }
            Row(modifier = Modifier.height(IntrinsicSize.Min).background(bg)) {
                P3Cell(lo.loCode, 112.dp, fontFamily, bold = true)
                P3Cell(lo.loDescription, 340.dp, fontFamily, align = TextAlign.Start)
                P3Cell(lo.questionNumbersLabel, 136.dp, fontFamily)
                P3Cell(formatPratibhaNumber(lo.totalMaxMarks), 64.dp, fontFamily)
                P3Cell(if (blank) "" else "${lo.presentDenominatorResponses}", 76.dp, fontFamily)
                P3Cell(if (blank) "" else "${formatPratibhaNumber(lo.totalObtainedMarks)} / ${formatPratibhaNumber(lo.totalPossibleMarks)}", 118.dp, fontFamily)
                P3Cell(if (blank) "" else "${lo.loMasteryPct}%", 86.dp, fontFamily, bold = true, color = lvlCol)
                Box(
                    modifier = Modifier
                        .width(92.dp)
                        .fillMaxHeight()
                        .border(0.7.dp, P3Border)
                        .minimumInteractiveComponentSize()
                        .clickable(enabled = lo.weakStudents.isNotEmpty()) {
                            onOpenWeakDrawer("${lo.loCode} (${lo.questionNumbersLabel})", lo.weakStudents)
                        }
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (blank) "" else "${lo.weakStudentCount} छात्र ↗",
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (lo.weakStudentCount > 0) RoyalIndigo else Color.Black,
                        textAlign = TextAlign.Center
                    )
                }
                P3Cell(if (blank) "" else lo.difficultyLevel.priorityHi, 156.dp, fontFamily, bold = true, color = lvlCol)
            }
        }
    }
}

@Composable
private fun P3TableCView(
    report: Prapatra3Report,
    fontFamily: FontFamily,
    onJumpStudentMarks: (com.example.util.Prapatra3StudentMatrixRow) -> Unit
) {
    val qCols = report.questionRows.sortedBy { it.questionNo }
    val showSec = report.sectionIds.size > 1
    Column(modifier = Modifier.border(1.dp, P3Border)) {
        Row(modifier = Modifier.height(IntrinsicSize.Min).background(P3HeaderBg)) {
            P3Cell("क्र.", 44.dp, fontFamily, bold = true)
            P3Cell("स्कॉलर", 72.dp, fontFamily, bold = true)
            P3Cell("विद्यार्थी का नाम", 168.dp, fontFamily, bold = true)
            if (showSec) P3Cell("से.", 44.dp, fontFamily, bold = true)
            qCols.forEach { q ->
                P3Cell("Q${q.questionNo}\n(${formatPratibhaNumber(q.maxMarks)})", 42.dp, fontFamily, bold = true)
            }
            P3Cell("योग", 64.dp, fontFamily, bold = true)
            P3Cell("ग्रेड", 54.dp, fontFamily, bold = true)
            P3Cell("प्र.1", 50.dp, fontFamily, bold = true)
        }
        report.studentMatrixRows.forEach { stu ->
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                P3Cell("${stu.serialNo}", 44.dp, fontFamily)
                P3Cell(stu.scholarNo.ifBlank { stu.rollNo }, 72.dp, fontFamily)
                Box(
                    modifier = Modifier
                        .width(168.dp)
                        .fillMaxHeight()
                        .border(0.7.dp, P3Border)
                        .minimumInteractiveComponentSize()
                        .clickable { onJumpStudentMarks(stu) }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(stu.studentName, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = RoyalIndigo, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (showSec) P3Cell(stu.sectionName, 44.dp, fontFamily)
                if (stu.isAbsent) {
                    Box(
                        modifier = Modifier
                            .width((qCols.size * 42).dp)
                            .fillMaxHeight()
                            .border(0.7.dp, P3Border)
                            .background(Color(0xFFFEF2F2)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("अनुपस्थित (Absent)", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = P3AbsentRed)
                    }
                    P3Cell("Absent", 64.dp, fontFamily, bold = true, color = P3AbsentRed)
                    P3Cell("—", 54.dp, fontFamily, bold = true)
                    P3Cell("✓", 50.dp, fontFamily)
                } else {
                    qCols.forEach { q ->
                        val disp = stu.cellDisplays[q.questionNo].orEmpty()
                        val lvl = stu.cellLevels[q.questionNo] ?: -1
                        val bg = when (lvl) {
                            2 -> Color(0xFFF0FDF4)
                            1 -> Color(0xFFFFFBEB)
                            0 -> Color(0xFFFEF2F2)
                            else -> Color.White
                        }
                        val col = if (lvl == 0) P3AbsentRed else Color.Black
                        Box(
                            modifier = Modifier.width(42.dp).fillMaxHeight().background(bg).border(0.7.dp, P3Border).padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(disp, fontFamily = fontFamily, fontSize = 10.5.sp, color = col, textAlign = TextAlign.Center)
                        }
                    }
                    P3Cell(stu.totalDisplay, 64.dp, fontFamily, bold = true)
                    P3Cell(stu.overallGrade, 54.dp, fontFamily, bold = true)
                    P3Cell(if (stu.prapatra1Reconciled) "✓" else "!", 50.dp, fontFamily, bold = true, color = if (stu.prapatra1Reconciled) EmeraldPresent else P3AbsentRed)
                }
            }
        }
    }
}

@Composable
private fun P3Cell(
    text: String,
    width: Dp,
    fontFamily: FontFamily,
    bold: Boolean = false,
    color: Color = Color.Black,
    align: TextAlign = TextAlign.Center
) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .border(0.7.dp, P3Border)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = fontFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontSize = 10.8.sp,
            color = color,
            textAlign = align,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
