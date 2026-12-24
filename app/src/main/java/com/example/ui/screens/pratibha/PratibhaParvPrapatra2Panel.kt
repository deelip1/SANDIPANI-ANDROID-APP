package com.example.ui.screens.pratibha

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableChart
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvSnapshot
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.formatPratibhaNumber
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SaffronGold
import com.example.util.ExportedArtifact
import com.example.util.LowAttendanceExportHelper
import com.example.util.Prapatra2PaperSize
import com.example.util.Prapatra2Report
import com.example.util.Prapatra2ScopeMode
import com.example.util.Prapatra2TableARow
import com.example.util.PratibhaParvPdfExporter
import com.example.util.PratibhaParvPrapatra1Engine
import com.example.util.PratibhaParvPrapatra2Engine
import com.example.util.PratibhaParvPrapatra2Exporter
import com.example.util.ResolvedExamAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

private val P2Border = Color(0xFF000000)
private val P2HeaderBg = Color(0xFFF1F5F9)
private val P2TotalBg = Color(0xFFE2E8F0)
private val P2AbsentRed = Color(0xFFDC2626)

/**
 * Official Printable "शैक्षिक मूल्यांकन प्रपत्र-2" (Consolidated Class-wise & Subject-wise Grade Summary
 * for Classes 6–8), linked live as a single source of truth to [PratibhaParvPrapatra1Engine].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PratibhaParvPrapatra2Panel(
    schoolNameHi: String,
    defaultAcademicSession: String,
    udiseCode: String,
    defaultClusterName: String,
    actorUid: String,
    actorName: String,
    isPrincipalOrAdmin: Boolean,
    settings: SchoolSettings,
    allStudents: List<Student>,
    exams: List<PratibhaParvExam>,
    sheets: List<PratibhaParvSheet>,
    teacherMappings: List<TeacherSubjectMapping>,
    snapshots: List<PratibhaParvSnapshot>,
    resolvedAccess: ResolvedExamAccess,
    onSavePdfArtifact: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    onSaveSnapshot: (PratibhaParvSnapshot) -> Unit,
    onDeleteSnapshot: (String) -> Unit,
    onJumpToPrapatra1: (className: String, sectionName: String) -> Unit,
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
                    Text("प्रपत्र-2 देखने की अनुमति नहीं है", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "आपकी वर्तमान भूमिका या यूज़र अनुमति ओवरराइड में प्रतिभा पर्व (प्रपत्र-2) व्यू अक्षम है।",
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

    val accessibleSectionsByClass = remember(allStudents, settings, exams, sheets, resolvedAccess) {
        PratibhaParvPrapatra1Engine.resolveAccessibleSectionsByClass(
            students = allStudents,
            settings = settings,
            exams = exams,
            sheets = sheets,
            resolvedAccess = resolvedAccess
        )
    }

    if (accessibleSectionsByClass.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("कक्षा 6 से 8 का कोई आवंटन उपलब्ध नहीं", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "शैक्षिक मूल्यांकन प्रपत्र-2 केवल कक्षा 6–8 के लिए है। वर्तमान खाते में कक्षा 6–8 की कोई कक्षा या विषय आवंटित नहीं है।",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    var selectedSession by remember(availableSessions) { mutableStateOf(availableSessions.firstOrNull() ?: "2026-27") }
    var scopeMode by remember(resolvedAccess.hasSchoolWideAccess) {
        mutableStateOf(
            if (resolvedAccess.hasSchoolWideAccess) Prapatra2ScopeMode.ALL_6_TO_8 else Prapatra2ScopeMode.SINGLE_CLASS
        )
    }
    var selectedClassFilter by remember(accessibleSectionsByClass) {
        mutableStateOf(accessibleSectionsByClass.keys.firstOrNull() ?: "ALL")
    }
    var selectedSectionFilter by remember(accessibleSectionsByClass, selectedClassFilter) {
        mutableStateOf(accessibleSectionsByClass[selectedClassFilter]?.firstOrNull() ?: "ALL")
    }
    LaunchedEffect(accessibleSectionsByClass) {
        if (scopeMode != Prapatra2ScopeMode.ALL_6_TO_8 && selectedClassFilter !in accessibleSectionsByClass.keys) {
            selectedClassFilter = accessibleSectionsByClass.keys.firstOrNull() ?: "ALL"
        }
    }
    LaunchedEffect(selectedClassFilter, accessibleSectionsByClass) {
        val secs = accessibleSectionsByClass[selectedClassFilter].orEmpty()
        if (secs.isNotEmpty() && selectedSectionFilter !in secs) {
            selectedSectionFilter = secs.first()
        }
    }

    var tableBClassFilter by remember { mutableStateOf("ALL") }
    var tableBSubjectFilter by remember { mutableStateOf("ALL") }
    var expandSectionsInTableA by remember { mutableStateOf(false) }
    var includeTableB by remember { mutableStateOf(true) }
    var includeTableC by remember { mutableStateOf(false) }
    var showPercentageRow by remember { mutableStateOf(true) }
    var showRemedialColumns by remember { mutableStateOf(true) }
    var provisionalMode by remember { mutableStateOf(false) }
    var blankRegisterMode by remember { mutableStateOf(false) }
    var paperSize by remember { mutableStateOf(Prapatra2PaperSize.A4_LANDSCAPE) }

    var blockName by remember { mutableStateOf("शाजापुर") }
    var districtName by remember { mutableStateOf("शाजापुर") }
    var clusterName by remember(defaultClusterName) { mutableStateOf(defaultClusterName) }

    var showSessionMenu by remember { mutableStateOf(false) }
    var showPrintSettingsDialog by remember { mutableStateOf(false) }
    var showRemedialDrawer by remember { mutableStateOf(false) }
    var showSaveSnapshotDialog by remember { mutableStateOf(false) }
    var snapshotNoteDraft by remember { mutableStateOf("") }
    var showSnapshotsHistoryDialog by remember { mutableStateOf(false) }

    var isExporting by remember { mutableStateOf(false) }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var previewArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }

    val report = remember(
        selectedSession, schoolNameHi, udiseCode, blockName, districtName, clusterName,
        allStudents, exams, sheets, settings, teacherMappings, resolvedAccess,
        scopeMode, selectedClassFilter, selectedSectionFilter,
        tableBClassFilter, tableBSubjectFilter, provisionalMode, blankRegisterMode
    ) {
        PratibhaParvPrapatra2Engine.buildReport(
            academicSession = selectedSession,
            schoolNameHi = schoolNameHi,
            udiseCode = udiseCode,
            blockName = blockName,
            districtName = districtName,
            clusterName = clusterName,
            allStudents = allStudents,
            exams = exams,
            sheets = sheets,
            settings = settings,
            teacherMappings = teacherMappings,
            resolvedAccess = resolvedAccess,
            scopeMode = scopeMode,
            selectedClassFilter = selectedClassFilter,
            selectedSectionFilter = selectedSectionFilter,
            tableBClassFilter = tableBClassFilter,
            tableBSubjectFilter = tableBSubjectFilter,
            provisionalMode = provisionalMode,
            blankRegisterMode = blankRegisterMode
        )
    }

    val prapatra2Snapshots = remember(snapshots) {
        snapshots.filter { it.reportType == "prapatra_2" }
    }
    val canSaveSnapshot = isPrincipalOrAdmin || resolvedAccess.hasSchoolWideAccess
    val exportEnabled = resolvedAccess.canExport && !isExporting

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pratibha_prapatra2_panel"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. LIVE SYNC STATUS BANNER
        item(key = "p2_sync_banner") {
            val isGreen = report.isFullySyncedWithPrapatra1
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isGreen) Color(0xFFECFDF5) else Color(0xFFFFFBEB)
                ),
                border = BorderStroke(1.2.dp, if (isGreen) EmeraldPresent else Color(0xFFF59E0B)),
                modifier = Modifier.testTag("prapatra2_sync_banner")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isGreen) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = if (isGreen) EmeraldPresent else Color(0xFFB45309),
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isGreen) {
                                    "प्रपत्र-1 से पूर्णतः मिलान (Synced) • कुल नामांकित = उपस्थित + अनुपस्थित"
                                } else if (report.pendingItems.isNotEmpty()) {
                                    "${report.pendingSectionCount} सेक्शन / ${report.pendingItems.size} विषय में प्रपत्र-1 अंक प्रविष्टि अपूर्ण है"
                                } else if (!report.isFullyReconciled) {
                                    "समेकित पंक्ति मिलान चेतावनी — कृपया अपूर्ण प्रविष्टि जाँचें"
                                } else {
                                    "प्रपत्र-1 लाइव सिंक सक्रिय (${report.totalEnrolled} विद्यार्थी)"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isGreen) Color(0xFF065F46) else Color(0xFF92400E)
                            )
                            Text(
                                text = "सिंगल-सोर्स-ऑफ-ट्रुथ: प्रपत्र-1 एवं प्रपत्र-2 एक ही शुद्ध गणना नियम का उपयोग करते हैं।",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (report.pendingItems.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(report.pendingItems.take(12)) { item ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onJumpToMarksEntry(item.className, item.sectionName, item.subjectLabelHi, item.linkedExamId)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = {
                                        Text("${item.className}-${item.sectionName} • ${item.subjectLabelHi} (${item.incompleteCount} शेष) ↗")
                                    },
                                    modifier = Modifier.testTag("p2_pending_jump_${item.className}_${item.sectionName}_${item.subjectKey}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. KPI STRIP (only when school/homeroom summary Table A is accessible, else subject KPI)
        if (report.hasTableAAccess) {
            item(key = "p2_kpi_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        P2KpiTile("कुल नामांकित (6–8)", "${report.totalEnrolled}", "अपूर्ण: ${report.totalIncomplete}", RoyalIndigo, Modifier.weight(1f))
                        P2KpiTile("उपस्थित / मूल्यांकित", "${report.totalAppeared}", "${report.appearedPercent}% उपस्थित", EmeraldPresent, Modifier.weight(1f))
                        P2KpiTile("अनुपस्थित", "${report.totalAbsent}", "ग्रेड से पृथक", P2AbsentRed, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        P2KpiTile("उत्कृष्ट (A+ व A)", "${report.topGradesCount}", "${report.topGradesPercent}%", EmeraldPresent, Modifier.weight(1f))
                        Surface(
                            onClick = { showRemedialDrawer = true },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.6f)),
                            modifier = Modifier.weight(1f).testTag("p2_kpi_remedial_btn")
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("निदानात्मक (D व E)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A3412), fontWeight = FontWeight.Bold)
                                Text("${report.remedialFocusCount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = SaffronGold)
                                Text("${report.remedialFocusPercent}% • सूची देखें ↗", style = MaterialTheme.typography.labelSmall, color = RoyalIndigo)
                            }
                        }
                        P2KpiTile("लंबित सेक्शन", "${report.pendingSectionCount}", "${report.pendingItems.size} विषय शेष", if (report.pendingSectionCount == 0) EmeraldPresent else SaffronGold, Modifier.weight(1f))
                    }
                }
            }
        }

        // 3. FILTER, SCOPE, PRINT SETTINGS & EXPORT TOOLBAR
        item(key = "p2_toolbar") {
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
                                "शैक्षिक मूल्यांकन प्रपत्र-2 (कक्षा 6–8 सारांश)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RoyalIndigo
                            )
                            Text(
                                "कक्षावार व विषयवार ग्रेडवार संकलित प्रपत्र • ब्लॉक/जिला/संकुल संपादन एवं स्नैपशॉट",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showPrintSettingsDialog = true },
                                modifier = Modifier.testTag("p2_print_settings_btn")
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = "प्रिंट मेटाडेटा सेटिंग्स")
                            }
                            Box {
                                OutlinedButton(
                                    onClick = { showSessionMenu = true },
                                    modifier = Modifier.testTag("p2_session_btn")
                                ) {
                                    Text("सत्र $selectedSession", style = MaterialTheme.typography.labelMedium)
                                    Icon(Icons.Default.ExpandMore, contentDescription = "सत्र चुनें", modifier = Modifier.size(16.dp))
                                }
                                DropdownMenu(expanded = showSessionMenu, onDismissRequest = { showSessionMenu = false }) {
                                    availableSessions.forEach { sess ->
                                        DropdownMenuItem(
                                            text = { Text("सत्र $sess") },
                                            onClick = {
                                                selectedSession = sess
                                                showSessionMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Scope Chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (resolvedAccess.hasSchoolWideAccess) {
                            item {
                                FilterChip(
                                    selected = scopeMode == Prapatra2ScopeMode.ALL_6_TO_8,
                                    onClick = { scopeMode = Prapatra2ScopeMode.ALL_6_TO_8 },
                                    label = { Text("समस्त शाला (6–8)", fontWeight = FontWeight.Bold) },
                                    modifier = Modifier.testTag("p2_scope_all")
                                )
                            }
                        }
                        items(accessibleSectionsByClass.keys.toList()) { cls ->
                            FilterChip(
                                selected = scopeMode != Prapatra2ScopeMode.ALL_6_TO_8 && selectedClassFilter == cls,
                                onClick = {
                                    selectedClassFilter = cls
                                    if (scopeMode == Prapatra2ScopeMode.ALL_6_TO_8) {
                                        scopeMode = Prapatra2ScopeMode.SINGLE_CLASS
                                    }
                                },
                                label = { Text("कक्षा $cls") },
                                modifier = Modifier.testTag("p2_class_$cls")
                            )
                        }
                        if (scopeMode != Prapatra2ScopeMode.ALL_6_TO_8) {
                            val secs = accessibleSectionsByClass[selectedClassFilter].orEmpty()
                            item {
                                FilterChip(
                                    selected = scopeMode == Prapatra2ScopeMode.SINGLE_CLASS,
                                    onClick = { scopeMode = Prapatra2ScopeMode.SINGLE_CLASS },
                                    label = { Text("सभी सेक्शन") },
                                    modifier = Modifier.testTag("p2_sec_all")
                                )
                            }
                            items(secs) { sec ->
                                FilterChip(
                                    selected = scopeMode == Prapatra2ScopeMode.SINGLE_SECTION && selectedSectionFilter == sec,
                                    onClick = {
                                        selectedSectionFilter = sec
                                        scopeMode = Prapatra2ScopeMode.SINGLE_SECTION
                                    },
                                    label = { Text("से. $sec") },
                                    modifier = Modifier.testTag("p2_sec_$sec")
                                )
                            }
                        }
                    }

                    // Layout & Report Toggles
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (report.hasTableAAccess) {
                            FilterChip(
                                selected = expandSectionsInTableA,
                                onClick = { expandSectionsInTableA = !expandSectionsInTableA },
                                label = { Text("सेक्शनवार उप-पंक्तियाँ") },
                                modifier = Modifier.testTag("p2_toggle_expand_sections")
                            )
                        }
                        FilterChip(
                            selected = includeTableB,
                            onClick = { includeTableB = !includeTableB },
                            label = { Text("तालिका (ब) विषय मैट्रिक्स") },
                            modifier = Modifier.testTag("p2_toggle_table_b")
                        )
                        if (report.hasTableAAccess) {
                            FilterChip(
                                selected = includeTableC,
                                onClick = { includeTableC = !includeTableC },
                                label = { Text("तालिका (स) वर्ग/लिंग") },
                                modifier = Modifier.testTag("p2_toggle_table_c")
                            )
                        }
                        FilterChip(
                            selected = showPercentageRow,
                            onClick = { showPercentageRow = !showPercentageRow },
                            label = { Text("% पंक्ति") },
                            modifier = Modifier.testTag("p2_toggle_pct")
                        )
                        FilterChip(
                            selected = showRemedialColumns,
                            onClick = { showRemedialColumns = !showRemedialColumns },
                            label = { Text("A+/A व D/E स्तंभ") },
                            modifier = Modifier.testTag("p2_toggle_de_col")
                        )
                        FilterChip(
                            selected = provisionalMode,
                            onClick = { provisionalMode = !provisionalMode },
                            label = { Text("Provisional Grade") },
                            modifier = Modifier.testTag("p2_toggle_provisional")
                        )
                        FilterChip(
                            selected = blankRegisterMode,
                            onClick = { blankRegisterMode = !blankRegisterMode },
                            label = { Text("Blank Format") },
                            modifier = Modifier.testTag("p2_toggle_blank")
                        )
                        FilterChip(
                            selected = paperSize == Prapatra2PaperSize.A3_LANDSCAPE,
                            onClick = {
                                paperSize = if (paperSize == Prapatra2PaperSize.A4_LANDSCAPE) {
                                    Prapatra2PaperSize.A3_LANDSCAPE
                                } else {
                                    Prapatra2PaperSize.A4_LANDSCAPE
                                }
                            },
                            label = { Text("Paper: ${paperSize.name.replace('_', ' ')}") },
                            modifier = Modifier.testTag("p2_toggle_paper")
                        )
                    }

                    // Export & Snapshot Buttons
                    if (!resolvedAccess.canExport) {
                        Surface(color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(18.dp))
                                Text(
                                    "प्रिंट / PDF / Excel एक्सपोर्ट के लिए 'Export' अनुमति आवश्यक है।",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                PratibhaParvPrapatra2Exporter.printViaWebView(
                                    context = context,
                                    report = report,
                                    paperSize = paperSize,
                                    expandSections = expandSectionsInTableA,
                                    includeTableB = includeTableB,
                                    includeTableC = includeTableC,
                                    showPercentageRow = showPercentageRow,
                                    showRemedialColumns = showRemedialColumns,
                                    onError = onShowMessage
                                )
                            },
                            enabled = exportEnabled,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalIndigo),
                            modifier = Modifier.testTag("p2_print_btn")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Print (${if (paperSize == Prapatra2PaperSize.A4_LANDSCAPE) "A4" else "A3"})")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isExporting = true
                                    val res = withContext(Dispatchers.Default) {
                                        PratibhaParvPrapatra2Exporter.generatePdf(
                                            context = context,
                                            report = report,
                                            paperSize = paperSize,
                                            expandSections = expandSectionsInTableA,
                                            includeTableB = includeTableB,
                                            includeTableC = includeTableC,
                                            showPercentageRow = showPercentageRow,
                                            showRemedialColumns = showRemedialColumns
                                        )
                                    }
                                    isExporting = false
                                    res.onSuccess { art ->
                                        onSavePdfArtifact(art)
                                        onShowMessage("प्रपत्र-2 PDF तैयार: ${art.displayName}")
                                    }.onFailure { onShowMessage("PDF त्रुटि: ${it.localizedMessage}") }
                                }
                            },
                            enabled = exportEnabled,
                            modifier = Modifier.testTag("p2_download_pdf_btn")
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
                                        PratibhaParvPrapatra2Exporter.generatePdf(
                                            context = context,
                                            report = report,
                                            paperSize = paperSize,
                                            expandSections = expandSectionsInTableA,
                                            includeTableB = includeTableB,
                                            includeTableC = includeTableC,
                                            showPercentageRow = showPercentageRow,
                                            showRemedialColumns = showRemedialColumns
                                        )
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
                            modifier = Modifier.testTag("p2_preview_pdf_btn")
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
                                        PratibhaParvPrapatra2Exporter.generateExcelWorkbook(context, report)
                                    }
                                    isExporting = false
                                    res.onSuccess { art ->
                                        LowAttendanceExportHelper.shareArtifact(context, art, art.displayName)
                                        onShowMessage("प्रपत्र-2 4-शीट Excel (.xlsx) तैयार: ${art.displayName}")
                                    }.onFailure { onShowMessage("Excel त्रुटि: ${it.localizedMessage}") }
                                }
                            },
                            enabled = exportEnabled,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                            modifier = Modifier.testTag("p2_export_excel_btn")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Export Excel (.xlsx)")
                        }
                        if (canSaveSnapshot) {
                            OutlinedButton(
                                onClick = {
                                    snapshotNoteDraft = ""
                                    showSaveSnapshotDialog = true
                                },
                                modifier = Modifier.testTag("p2_save_snapshot_btn")
                            ) {
                                Icon(Icons.Default.BookmarkAdded, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Save Submission Snapshot")
                            }
                        }
                        OutlinedButton(
                            onClick = { showSnapshotsHistoryDialog = true },
                            modifier = Modifier.testTag("p2_snapshot_history_btn")
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("स्नैपशॉट (${prapatra2Snapshots.size})")
                        }
                    }
                }
            }
        }

        // 4. OFFICIAL PRINT-STYLE SHEET PREVIEW ("शैक्षिक मूल्यांकन प्रपत्र-2")
        item(key = "p2_official_sheet") {
            val hScroll = rememberScrollState()
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                border = BorderStroke(1.2.dp, P2Border),
                modifier = Modifier.fillMaxWidth().testTag("p2_official_sheet_surface")
            ) {
                Column(modifier = Modifier.horizontalScroll(hScroll).padding(12.dp)) {
                    Column(modifier = Modifier.width(1240.dp)) {
                        // Top Header
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Spacer(modifier = Modifier.weight(0.22f))
                            Text(
                                text = "प्रतिभा पर्व सत्र ${report.academicSession}",
                                fontFamily = devanagariFont,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = Color.Black,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.56f)
                            )
                            Text(
                                text = "शैक्षिक मूल्यांकन प्रपत्र-2",
                                fontFamily = devanagariFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.Black,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.22f)
                            )
                        }
                        Text(
                            text = "शाला स्तर पर संकलित कक्षावार एवं विषयवार ग्रेडवार जानकारी (कक्षा-6 से 8 — प्रपत्र-1 से स्वतः संकलित)",
                            fontFamily = devanagariFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.Black,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp)
                        )

                        // Metadata Box
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(P2HeaderBg)
                                .border(1.dp, P2Border)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("शाला का नाम: ${report.metadata.schoolNameHi}", fontFamily = devanagariFont, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = Color.Black)
                                Text("डाइस कोड: ${report.metadata.udiseCode}", fontFamily = devanagariFont, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = Color.Black)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("विकासखंड: ${report.metadata.blockName}  |  जिला: ${report.metadata.districtName}  |  संकुल: ${report.metadata.clusterName.ifBlank { "—" }}", fontFamily = devanagariFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Black)
                                Text("रिपोर्ट स्तर: ${report.metadata.scopeLabelHi}", fontFamily = devanagariFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Black)
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // TABLE A: Class-wise Consolidated Summary
                        if (!report.hasTableAAccess) {
                            Surface(
                                color = Color(0xFFEFF6FF),
                                border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                            ) {
                                Text(
                                    "विषय शिक्षक स्कोप: कक्षा 6–8 समग्र शाला सारांश (तालिका अ) केवल प्राचार्य, एडमिन या कक्षा शिक्षक के लिए उपलब्ध है। नीचे तालिका (ब) में आपके आवंटित विषयों का ग्रेडवार विवरण देखें।",
                                    fontFamily = devanagariFont,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RoyalIndigo,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            P2SectionBanner("तालिका (अ) — कक्षावार समेकित ग्रेडवार सारांश (मुख्य प्रपत्र-2)", devanagariFont)
                            P2TableAView(
                                report = report,
                                fontFamily = devanagariFont,
                                expandSections = expandSectionsInTableA,
                                showPercentageRow = showPercentageRow,
                                showRemedialColumns = showRemedialColumns,
                                onClickClassOrSection = { cls, sec ->
                                    onJumpToPrapatra1(cls, sec.ifBlank { accessibleSectionsByClass[cls]?.firstOrNull() ?: "A" })
                                },
                                onClickRemedial = { showRemedialDrawer = true }
                            )
                            Spacer(Modifier.height(8.dp))
                        }

                        // TABLE B: Subject-wise Matrix
                        if (includeTableB) {
                            P2SectionBanner("तालिका (ब) — कक्षा एवं विषयवार ग्रेड वितरण मैट्रिक्स (Class × Subject)", devanagariFont)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = tableBClassFilter == "ALL",
                                    onClick = { tableBClassFilter = "ALL" },
                                    label = { Text("सभी कक्षा (6–8)") }
                                )
                                accessibleSectionsByClass.keys.forEach { cls ->
                                    FilterChip(
                                        selected = tableBClassFilter == cls,
                                        onClick = { tableBClassFilter = if (tableBClassFilter == cls) "ALL" else cls },
                                        label = { Text("कक्षा $cls") }
                                    )
                                }
                                listOf("ALL" to "सभी विषय", "hindi" to "हिन्दी", "english" to "अंग्रेजी", "third_lang" to "संस्कृत/तृतीय", "mathematics" to "गणित", "science" to "विज्ञान", "social science" to "सा. विज्ञान").forEach { (key, lbl) ->
                                    FilterChip(
                                        selected = tableBSubjectFilter == key,
                                        onClick = { tableBSubjectFilter = key },
                                        label = { Text(lbl) }
                                    )
                                }
                            }
                            if (report.tableBSubjectRows.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().border(1.dp, P2Border).padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("चयनित फ़िल्टर के लिए कोई विषय-सेक्शन आवंटन उपलब्ध नहीं है।", fontFamily = devanagariFont, color = Color.Black)
                                }
                            } else {
                                P2TableBView(
                                    report = report,
                                    fontFamily = devanagariFont,
                                    onClickSubjectRow = { row ->
                                        val sec = row.sectionName.ifBlank { accessibleSectionsByClass[row.className]?.firstOrNull() ?: "A" }
                                        onJumpToMarksEntry(row.className, sec, row.subjectLabelHi, row.linkedExamId)
                                    }
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        // TABLE C: Demographic Breakup (optional)
                        if (includeTableC && report.hasTableAAccess && report.tableCDemographicRows.isNotEmpty()) {
                            P2SectionBanner("तालिका (स) — लिंग एवं सामाजिक वर्गवार सारांश (बालक/बालिका एवं SC/ST/OBC/GEN/Minority)", devanagariFont)
                            P2TableCView(report = report, fontFamily = devanagariFont)
                            Spacer(Modifier.height(8.dp))
                        }

                        // Footer Note + 3-Column Signatures
                        Text(
                            text = "नोट: अनुपस्थित विद्यार्थी किसी भी ग्रेड संख्या में शामिल नहीं किए गए हैं। सभी आंकड़े शैक्षिक मूल्यांकन प्रपत्र-1 से स्वतः संकलित हैं।",
                            fontFamily = devanagariFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.Black
                        )
                        Spacer(Modifier.height(26.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            listOf(
                                "सत्यापनकर्ता अधिकारी के हस्ताक्षर",
                                "प्रधानाध्यापक के हस्ताक्षर एवं शाला सील",
                                "प्रभारी / संकलक शिक्षक के हस्ताक्षर"
                            ).forEach { sig ->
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

    // D & E Remedial Focus Students Drawer
    if (showRemedialDrawer) {
        AlertDialog(
            onDismissRequest = { showRemedialDrawer = false },
            title = {
                Text(
                    "निदानात्मक शिक्षण (D एवं E ग्रेड विद्यार्थी सूची) • ${report.dAndERemedialStudents.size}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (report.dAndERemedialStudents.isEmpty()) {
                    Text(
                        "चयनित स्तर पर वर्तमान में कोई विद्यार्थी D या E ग्रेड में नहीं है।",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(report.dAndERemedialStudents) { stu ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, P2AbsentRed.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    showRemedialDrawer = false
                                    if (stu.isOverallSummary) {
                                        onJumpToPrapatra1(stu.className, stu.sectionName)
                                    } else {
                                        onJumpToMarksEntry(stu.className, stu.sectionName, stu.subjectLabelHi, null)
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${stu.studentName} (${stu.className}-${stu.sectionName})",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "स्कॉलर: ${stu.scholarNo.ifBlank { "—" }} • ${stu.subjectLabelHi} • अंक: ${formatPratibhaNumber(stu.obtainedMarks)}/${formatPratibhaNumber(stu.maxMarks)} (${stu.roundedPercent}%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(color = Color(0xFFFEE2E2), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            stu.grade,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = P2AbsentRed,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRemedialDrawer = false }) { Text("बंद करें") }
            }
        )
    }

    // Print Metadata Settings Popover Dialog
    if (showPrintSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showPrintSettingsDialog = false },
            title = { Text("प्रिंट हेडर मेटाडेटा (प्रपत्र-2)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = blockName,
                        onValueChange = { blockName = it },
                        label = { Text("विकासखंड (Block)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("p2_block_input")
                    )
                    OutlinedTextField(
                        value = districtName,
                        onValueChange = { districtName = it },
                        label = { Text("जिला (District)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("p2_district_input")
                    )
                    OutlinedTextField(
                        value = clusterName,
                        onValueChange = { clusterName = it },
                        label = { Text("जन शिक्षा केन्द्र / संकुल (Cluster)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("p2_cluster_input")
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showPrintSettingsDialog = false }) { Text("लागू करें") }
            }
        )
    }

    // Save Submission Snapshot Confirmation Dialog
    if (showSaveSnapshotDialog) {
        AlertDialog(
            onDismissRequest = { showSaveSnapshotDialog = false },
            title = { Text("प्रपत्र-2 सबमिशन स्नैपशॉट सुरक्षित करें", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "यह क्रिया वर्तमान संकलित सारणी (${report.metadata.scopeLabelHi}, नामांकित: ${report.totalEnrolled}, उपस्थित: ${report.totalAppeared}, अनुपस्थित: ${report.totalAbsent}) का स्थायी ऑडिट रिकॉर्ड सहेजेगी।",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = snapshotNoteDraft,
                        onValueChange = { snapshotNoteDraft = it },
                        label = { Text("वैकल्पिक टिप्पणी (जैसे जन शिक्षा केन्द्र जमा प्रति)") },
                        modifier = Modifier.fillMaxWidth().testTag("p2_snapshot_note_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val snap = PratibhaParvPrapatra2Engine.buildSnapshotRecord(
                            report = report,
                            savedByUid = actorUid,
                            savedByName = actorName,
                            note = snapshotNoteDraft.trim()
                        )
                        onSaveSnapshot(snap)
                        showSaveSnapshotDialog = false
                    },
                    modifier = Modifier.testTag("p2_confirm_save_snapshot_btn")
                ) {
                    Text("स्नैपशॉट सहेजें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveSnapshotDialog = false }) { Text("रद्द करें") }
            }
        )
    }

    // Snapshot History Modal
    if (showSnapshotsHistoryDialog) {
        val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
        AlertDialog(
            onDismissRequest = { showSnapshotsHistoryDialog = false },
            title = { Text("प्रपत्र-2 सहेजे गए स्नैपशॉट (${prapatra2Snapshots.size})", fontWeight = FontWeight.Bold) },
            text = {
                if (prapatra2Snapshots.isEmpty()) {
                    Text("अभी तक कोई सबमिशन स्नैपशॉट सहेजा नहीं गया है।")
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(prapatra2Snapshots, key = { it.id }) { snap ->
                            Card(shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${snap.scopeLabel} • सत्र ${snap.academicSession}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                        Text(snap.reconciliationSummary, style = MaterialTheme.typography.labelSmall)
                                        val timeTxt = snap.savedAt?.toDate()?.let { fmt.format(it) } ?: "सिंक जारी"
                                        Text("द्वारा: ${snap.savedByName.ifBlank { snap.savedByUid }} • $timeTxt", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (snap.note.isNotBlank()) {
                                            Text("टिप्पणी: ${snap.note}", style = MaterialTheme.typography.labelSmall, color = RoyalIndigo)
                                        }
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
            confirmButton = {
                TextButton(onClick = { showSnapshotsHistoryDialog = false }) { Text("बंद करें") }
            }
        )
    }

    // Native PDF Preview Dialog
    if (previewPages.isNotEmpty() && previewArtifact != null) {
        AlertDialog(
            onDismissRequest = { previewPages = emptyList(); previewArtifact = null },
            title = { Text("प्रपत्र-2 PDF प्रीव्यू (${previewPages.size} पृष्ठ)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(previewPages.size) { index ->
                        val bmp = previewPages[index]
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "प्रपत्र-2 पृष्ठ ${index + 1}",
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
private fun P2KpiTile(title: String, value: String, subtitle: String, accent: Color, modifier: Modifier = Modifier) {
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
private fun P2SectionBanner(title: String, fontFamily: FontFamily) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFEEF2FF))
            .border(1.dp, P2Border)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(title, fontFamily = fontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, color = Color(0xFF1E355E))
    }
}

@Composable
private fun P2TableAView(
    report: Prapatra2Report,
    fontFamily: FontFamily,
    expandSections: Boolean,
    showPercentageRow: Boolean,
    showRemedialColumns: Boolean,
    onClickClassOrSection: (String, String) -> Unit,
    onClickRemedial: () -> Unit
) {
    val bands = PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS
    val showInc = report.showIncompleteColumnInPrint || report.blankRegisterMode
    val clsW = 148.dp; val numW = 68.dp; val gW = 52.dp; val sumW = 78.dp; val pctColW = 86.dp

    Column(modifier = Modifier.border(1.dp, P2Border)) {
        // Header
        Row(modifier = Modifier.height(IntrinsicSize.Min).background(P2HeaderBg)) {
            P2GridCell(if (expandSections) "कक्षा / सेक्शन" else "कक्षा", clsW, fontFamily, bold = true)
            P2GridCell("नामांकित", numW, fontFamily, bold = true)
            P2GridCell("उपस्थित\n(पूर्ण)", numW, fontFamily, bold = true)
            P2GridCell("अनुपस्थित", numW, fontFamily, bold = true, color = P2AbsentRed)
            if (showInc) P2GridCell("अपूर्ण", numW, fontFamily, bold = true)
            bands.forEach { P2GridCell(it.grade, gW, fontFamily, bold = true) }
            P2GridCell("ग्रेड योग\n(जांच)", sumW, fontFamily, bold = true)
            if (showRemedialColumns) {
                P2GridCell("A+ व A\n(%)", pctColW, fontFamily, bold = true)
                P2GridCell("D व E\n(निदाना.)", pctColW, fontFamily, bold = true)
            }
        }

        @Composable
        fun RenderRow(row: Prapatra2TableARow, bg: Color, isSub: Boolean = false) {
            val blank = report.blankRegisterMode
            Row(modifier = Modifier.height(IntrinsicSize.Min).background(bg)) {
                Box(
                    modifier = Modifier
                        .width(clsW)
                        .fillMaxHeight()
                        .border(0.7.dp, P2Border)
                        .then(
                            if (!row.isGrandTotal) {
                                Modifier.minimumInteractiveComponentSize().clickable {
                                    onClickClassOrSection(row.className, row.sectionName)
                                }
                            } else Modifier
                        )
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = if (isSub) "  ↳ ${row.labelHi}" else row.labelHi,
                        fontFamily = fontFamily,
                        fontWeight = if (row.isGrandTotal || !isSub) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 11.sp,
                        color = if (!row.isGrandTotal) RoyalIndigo else Color.Black
                    )
                }
                P2GridCell(if (blank && row.enrolledCount == 0) "" else "${row.enrolledCount}", numW, fontFamily)
                P2GridCell(if (blank) "" else "${row.appearedCount}", numW, fontFamily)
                P2GridCell(if (blank) "" else "${row.absentCount}", numW, fontFamily, bold = true, color = P2AbsentRed)
                if (showInc) P2GridCell(if (blank) "" else "${row.incompleteCount}", numW, fontFamily)
                bands.forEach { b -> P2GridCell(if (blank) "" else "${row.gradeCounts[b.grade] ?: 0}", gW, fontFamily) }
                val recMark = if (blank) "" else "${row.gradeSum} ${if (row.isRowReconciled) "✓" else "!"}"
                P2GridCell(recMark, sumW, fontFamily, bold = true, color = if (row.isRowReconciled) Color(0xFF166534) else P2AbsentRed)
                if (showRemedialColumns) {
                    P2GridCell(if (blank) "" else "${row.aPlusAndACount} (${row.aPlusAndAPercent}%)", pctColW, fontFamily)
                    Box(
                        modifier = Modifier
                            .width(pctColW)
                            .fillMaxHeight()
                            .border(0.7.dp, P2Border)
                            .minimumInteractiveComponentSize()
                            .clickable { onClickRemedial() }
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (blank) "" else "${row.dAndECount} (${row.dAndEPercent}%)",
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (row.dAndECount > 0) P2AbsentRed else Color.Black,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        report.tableAClassRows.forEach { clsRow ->
            RenderRow(clsRow, Color.White)
            if (expandSections) {
                clsRow.sectionRows.forEach { secRow ->
                    RenderRow(secRow, Color(0xFFFAFAFA), isSub = true)
                }
            }
        }
        RenderRow(report.tableAGrandTotal, P2TotalBg)

        if (showPercentageRow && !report.blankRegisterMode) {
            val gt = report.tableAGrandTotal
            val enr = gt.enrolledCount.coerceAtLeast(1)
            val app = gt.appearedCount.coerceAtLeast(1)
            Row(modifier = Modifier.height(IntrinsicSize.Min).background(P2HeaderBg)) {
                P2GridCell("प्रतिशत (%)", clsW, fontFamily, bold = true, align = TextAlign.Start)
                P2GridCell("100%", numW, fontFamily, bold = true)
                P2GridCell("${((gt.appearedCount * 100.0) / enr).toInt()}%", numW, fontFamily, bold = true)
                P2GridCell("${((gt.absentCount * 100.0) / enr).toInt()}%", numW, fontFamily, bold = true, color = P2AbsentRed)
                if (showInc) P2GridCell("${((gt.incompleteCount * 100.0) / enr).toInt()}%", numW, fontFamily, bold = true)
                bands.forEach { b -> P2GridCell("${(((gt.gradeCounts[b.grade] ?: 0) * 100.0) / app).toInt()}%", gW, fontFamily, bold = true) }
                P2GridCell("100%", sumW, fontFamily, bold = true)
                if (showRemedialColumns) {
                    P2GridCell("${gt.aPlusAndAPercent}%", pctColW, fontFamily, bold = true)
                    P2GridCell("${gt.dAndEPercent}%", pctColW, fontFamily, bold = true)
                }
            }
        }
    }
}

@Composable
private fun P2TableBView(
    report: Prapatra2Report,
    fontFamily: FontFamily,
    onClickSubjectRow: (com.example.util.Prapatra2SubjectMatrixRow) -> Unit
) {
    val bands = PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS
    val clsW = 86.dp; val subW = 166.dp; val numW = 64.dp; val gW = 50.dp; val sumW = 68.dp
    val blank = report.blankRegisterMode

    Column(modifier = Modifier.border(1.dp, P2Border)) {
        Row(modifier = Modifier.height(IntrinsicSize.Min).background(P2HeaderBg)) {
            P2GridCell("कक्षा", clsW, fontFamily, bold = true)
            P2GridCell("विषय", subW, fontFamily, bold = true)
            P2GridCell("नामांकित", numW, fontFamily, bold = true)
            P2GridCell("उपस्थित", numW, fontFamily, bold = true)
            P2GridCell("अनुपस्थित", numW, fontFamily, bold = true, color = P2AbsentRed)
            bands.forEach { P2GridCell(it.grade, gW, fontFamily, bold = true) }
            P2GridCell("ग्रेड योग", sumW, fontFamily, bold = true)
            P2GridCell("अपूर्ण", numW, fontFamily, bold = true)
        }
        (report.tableBSubjectRows + report.tableBSubjectTotals).forEach { row ->
            val bg = if (row.isSubjectGrandTotal) P2TotalBg else Color.White
            val clsLabel = if (row.isSubjectGrandTotal) "कुल योग" else "कक्षा ${row.className}${if (row.sectionName.isNotBlank()) "-${row.sectionName}" else ""}"
            Row(modifier = Modifier.height(IntrinsicSize.Min).background(bg)) {
                P2GridCell(clsLabel, clsW, fontFamily, bold = true)
                Box(
                    modifier = Modifier
                        .width(subW)
                        .fillMaxHeight()
                        .border(0.7.dp, P2Border)
                        .then(
                            if (!row.isSubjectGrandTotal) {
                                Modifier.minimumInteractiveComponentSize().clickable { onClickSubjectRow(row) }
                            } else Modifier
                        )
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(row.subjectLabelHi, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = if (!row.isSubjectGrandTotal) RoyalIndigo else Color.Black)
                }
                P2GridCell("${row.enrolledCount}", numW, fontFamily)
                P2GridCell(if (blank) "" else "${row.appearedCount}", numW, fontFamily)
                P2GridCell(if (blank) "" else "${row.absentCount}", numW, fontFamily, bold = true, color = P2AbsentRed)
                bands.forEach { b -> P2GridCell(if (blank) "" else "${row.gradeCounts[b.grade] ?: 0}", gW, fontFamily) }
                P2GridCell(if (blank) "" else "${row.gradeSum}", sumW, fontFamily, bold = true)
                P2GridCell(if (blank) "" else "${row.incompleteCount}", numW, fontFamily)
            }
        }
    }
}

@Composable
private fun P2TableCView(report: Prapatra2Report, fontFamily: FontFamily) {
    val lblW = 240.dp; val nW = 90.dp
    Column(modifier = Modifier.border(1.dp, P2Border)) {
        Row(modifier = Modifier.height(IntrinsicSize.Min).background(P2HeaderBg)) {
            P2GridCell("वर्ग / श्रेणी", lblW, fontFamily, bold = true)
            P2GridCell("नामांकित", nW, fontFamily, bold = true)
            P2GridCell("उपस्थित", nW, fontFamily, bold = true)
            P2GridCell("अनुपस्थित", nW, fontFamily, bold = true, color = P2AbsentRed)
            P2GridCell("अपूर्ण", nW, fontFamily, bold = true)
            P2GridCell("A+ / A", nW, fontFamily, bold = true)
            P2GridCell("B+ / B", nW, fontFamily, bold = true)
            P2GridCell("C+ / C", nW, fontFamily, bold = true)
            P2GridCell("D / E", nW, fontFamily, bold = true)
        }
        report.tableCDemographicRows.forEach { d ->
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                P2GridCell(d.labelHi, lblW, fontFamily, bold = true, align = TextAlign.Start)
                P2GridCell("${d.enrolledCount}", nW, fontFamily)
                P2GridCell("${d.appearedCount}", nW, fontFamily)
                P2GridCell("${d.absentCount}", nW, fontFamily, bold = true, color = P2AbsentRed)
                P2GridCell("${d.incompleteCount}", nW, fontFamily)
                P2GridCell("${d.aPlusACount}", nW, fontFamily)
                P2GridCell("${d.bPlusBCount}", nW, fontFamily)
                P2GridCell("${d.cPlusCCount}", nW, fontFamily)
                P2GridCell("${d.dECount}", nW, fontFamily)
            }
        }
    }
}

@Composable
private fun P2GridCell(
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
            .border(0.7.dp, P2Border)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = fontFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontSize = 11.sp,
            color = color,
            textAlign = align,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
