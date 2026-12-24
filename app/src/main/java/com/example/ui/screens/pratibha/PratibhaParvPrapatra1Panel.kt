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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.formatPratibhaNumber
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.util.ExportedArtifact
import com.example.util.LowAttendanceExportHelper
import com.example.util.Prapatra1PaperSize
import com.example.util.Prapatra1SectionReport
import com.example.util.Prapatra1StudentRow
import com.example.util.Prapatra1SubjectCellState
import com.example.util.PratibhaParvPdfExporter
import com.example.util.PratibhaParvPrapatra1Engine
import com.example.util.PratibhaParvPrapatra1Exporter
import com.example.util.ResolvedExamAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val PaperBorderColor = Color(0xFF000000)
private val PaperHeaderBg = Color(0xFFF1F5F9)
private val PaperAbsentRed = Color(0xFFDC2626)

/**
 * Official printable "शैक्षिक मूल्यांकन प्रपत्र-1" (Student-wise Consolidated Marks & Grade Report
 * for Classes 6–8) inside the Pratibha Parv module.
 *
 * Reuses live `PratibhaParvSheet` / `PratibhaParvExam` / `Student` / `SchoolSettings` / `udiseCode`
 * data and enforces RBAC + Teacher Allocations + Per-User Overrides via [resolvedAccess].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PratibhaParvPrapatra1Panel(
    schoolNameHi: String,
    defaultAcademicSession: String,
    udiseCode: String,
    settings: SchoolSettings,
    allStudents: List<Student>,
    exams: List<PratibhaParvExam>,
    sheets: List<PratibhaParvSheet>,
    teacherMappings: List<TeacherSubjectMapping>,
    resolvedAccess: ResolvedExamAccess,
    onSavePdfArtifact: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    onJumpToMarksEntry: (className: String, sectionName: String, subjectKeyOrLabel: String, examId: String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val devanagariFont = remember { FontFamily(Font(R.font.noto_sans_devanagari)) }

    if (!resolvedAccess.canView) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, CrimsonAbsent.copy(alpha = 0.4f))) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(32.dp))
                    Text(
                        "प्रपत्र-1 देखने की अनुमति नहीं है",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "आपकी वर्तमान भूमिका या यूज़र अनुमति ओवरराइड में प्रतिभा पर्व (प्रपत्र-1) व्यू अक्षम है।",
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

    val availableClasses = remember(accessibleSectionsByClass) {
        accessibleSectionsByClass.keys.toList()
    }

    var selectedSession by remember(availableSessions) {
        mutableStateOf(availableSessions.firstOrNull() ?: "2026-27")
    }
    var selectedClass by remember(availableClasses) {
        mutableStateOf(availableClasses.firstOrNull() ?: "6")
    }
    LaunchedEffect(availableClasses) {
        if (availableClasses.isNotEmpty() && selectedClass !in availableClasses) {
            selectedClass = availableClasses.first()
        }
    }

    val sectionsForClass = remember(accessibleSectionsByClass, selectedClass) {
        accessibleSectionsByClass[selectedClass].orEmpty()
    }
    var selectedSection by remember(selectedClass, sectionsForClass) {
        mutableStateOf(sectionsForClass.firstOrNull() ?: "A")
    }
    LaunchedEffect(sectionsForClass) {
        if (sectionsForClass.isNotEmpty() && selectedSection !in sectionsForClass) {
            selectedSection = sectionsForClass.first()
        }
    }

    var printBatchAllSections by remember { mutableStateOf(false) }
    var blankRegisterFormat by remember { mutableStateOf(false) }
    var showScholarNo by remember { mutableStateOf(true) }
    var padTo30 by remember { mutableStateOf(false) }
    var provisionalMode by remember { mutableStateOf(false) }
    var paperSize by remember { mutableStateOf(Prapatra1PaperSize.A3_LANDSCAPE) }
    var thirdLanguageOverride by remember { mutableStateOf("") } // "" = auto-detect (संस्कृत/उर्दू/मराठी)
    var showPrapatra2Helper by remember { mutableStateOf(false) }
    var showSessionMenu by remember { mutableStateOf(false) }
    var showThirdLangMenu by remember { mutableStateOf(false) }

    var isExporting by remember { mutableStateOf(false) }
    var previewPages by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var previewArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }

    if (availableClasses.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "कक्षा 6 से 8 का कोई आवंटन नहीं मिला",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "शैक्षिक मूल्यांकन प्रपत्र-1 केवल कक्षा 6 से 8 के लिए है। वर्तमान खाते में कक्षा 6–8 का कोई कक्षा-सेक्शन आवंटित नहीं है।",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    val activeReport = remember(
        selectedSession, selectedClass, selectedSection, schoolNameHi, udiseCode,
        allStudents, exams, sheets, settings, teacherMappings, resolvedAccess,
        showScholarNo, padTo30, provisionalMode, blankRegisterFormat, thirdLanguageOverride
    ) {
        PratibhaParvPrapatra1Engine.buildSectionReport(
            academicSession = selectedSession,
            className = selectedClass,
            sectionName = selectedSection,
            schoolNameHi = schoolNameHi,
            udiseCode = udiseCode,
            allStudents = allStudents,
            exams = exams,
            sheets = sheets,
            settings = settings,
            teacherMappings = teacherMappings,
            resolvedAccess = resolvedAccess,
            showScholarNo = showScholarNo,
            padTo30 = padTo30,
            provisionalMode = provisionalMode,
            blankRegisterFormat = blankRegisterFormat,
            customThirdLanguage = thirdLanguageOverride
        )
    }

    val batchReports = remember(
        printBatchAllSections, accessibleSectionsByClass, selectedSession, schoolNameHi, udiseCode,
        allStudents, exams, sheets, settings, teacherMappings, resolvedAccess,
        showScholarNo, padTo30, provisionalMode, blankRegisterFormat, thirdLanguageOverride, activeReport
    ) {
        if (!printBatchAllSections || !resolvedAccess.hasSchoolWideAccess) {
            listOf(activeReport)
        } else {
            val out = mutableListOf<Prapatra1SectionReport>()
            accessibleSectionsByClass.forEach { (cls, secs) ->
                secs.forEach { sec ->
                    out += PratibhaParvPrapatra1Engine.buildSectionReport(
                        academicSession = selectedSession,
                        className = cls,
                        sectionName = sec,
                        schoolNameHi = schoolNameHi,
                        udiseCode = udiseCode,
                        allStudents = allStudents,
                        exams = exams,
                        sheets = sheets,
                        settings = settings,
                        teacherMappings = teacherMappings,
                        resolvedAccess = resolvedAccess,
                        showScholarNo = showScholarNo,
                        padTo30 = padTo30,
                        provisionalMode = provisionalMode,
                        blankRegisterFormat = blankRegisterFormat,
                        customThirdLanguage = thirdLanguageOverride
                    )
                }
            }
            out.ifEmpty { listOf(activeReport) }
        }
    }

    val exportEnabled = resolvedAccess.canExport && !isExporting

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("pratibha_prapatra1_panel"),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. FILTER & EXPORT TOOLBAR (Screen-only; print engine hides UI chrome cleanly)
        item(key = "prapatra1_toolbar") {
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
                                "शैक्षिक मूल्यांकन प्रपत्र-1 (कक्षा 6–8)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RoyalIndigo
                            )
                            Text(
                                "सत्रवार–कक्षावार–सेक्शनवार समेकित अंक एवं ग्रेड पंजिका (A3 Landscape प्रिंट एवं Excel फ़ॉर्मूला)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        // Academic Session Dropdown
                        Box {
                            OutlinedButton(
                                onClick = { showSessionMenu = true },
                                modifier = Modifier.testTag("prapatra1_session_btn")
                            ) {
                                Text("सत्र $selectedSession", style = MaterialTheme.typography.labelMedium)
                                Icon(Icons.Default.ExpandMore, contentDescription = "सत्र बदलें", modifier = Modifier.size(16.dp))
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

                    // Class (6, 7, 8) + Section Picker + Batch Toggle
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = !printBatchAllSections && selectedClass == cls,
                                onClick = {
                                    printBatchAllSections = false
                                    selectedClass = cls
                                },
                                label = { Text("कक्षा $cls", fontWeight = FontWeight.Bold) },
                                modifier = Modifier.testTag("prapatra1_class_$cls")
                            )
                        }
                        items(sectionsForClass) { sec ->
                            FilterChip(
                                selected = !printBatchAllSections && selectedSection == sec,
                                onClick = {
                                    printBatchAllSections = false
                                    selectedSection = sec
                                },
                                label = { Text("सेक्शन $sec") },
                                modifier = Modifier.testTag("prapatra1_section_$sec")
                            )
                        }
                        if (resolvedAccess.hasSchoolWideAccess) {
                            item {
                                FilterChip(
                                    selected = printBatchAllSections,
                                    onClick = { printBatchAllSections = !printBatchAllSections },
                                    label = {
                                        Text(
                                            "सभी सेक्शन (Print Batch)",
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    modifier = Modifier.testTag("prapatra1_batch_chip")
                                )
                            }
                        }
                    }

                    // Mode & Formatting Toggles
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = !blankRegisterFormat,
                            onClick = { blankRegisterFormat = false },
                            label = { Text("Filled Report (भरा हुआ)") },
                            modifier = Modifier.testTag("prapatra1_mode_filled")
                        )
                        FilterChip(
                            selected = blankRegisterFormat,
                            onClick = { blankRegisterFormat = true },
                            label = { Text("Blank Register Format") },
                            modifier = Modifier.testTag("prapatra1_mode_blank")
                        )
                        FilterChip(
                            selected = showScholarNo,
                            onClick = { showScholarNo = !showScholarNo },
                            label = { Text("Show Scholar No.") },
                            modifier = Modifier.testTag("prapatra1_toggle_scholar")
                        )
                        FilterChip(
                            selected = padTo30,
                            onClick = { padTo30 = !padTo30 },
                            label = { Text("Pad to min 30 rows") },
                            modifier = Modifier.testTag("prapatra1_toggle_pad30")
                        )
                        FilterChip(
                            selected = provisionalMode,
                            onClick = { provisionalMode = !provisionalMode },
                            label = { Text("Provisional Grade (Partial)") },
                            modifier = Modifier.testTag("prapatra1_toggle_provisional")
                        )
                        FilterChip(
                            selected = paperSize == Prapatra1PaperSize.A3_LANDSCAPE,
                            onClick = {
                                paperSize = if (paperSize == Prapatra1PaperSize.A3_LANDSCAPE) {
                                    Prapatra1PaperSize.A4_LANDSCAPE_FIT
                                } else {
                                    Prapatra1PaperSize.A3_LANDSCAPE
                                }
                            },
                            label = { Text("Paper: ${paperSize.labelEn}") },
                            modifier = Modifier.testTag("prapatra1_toggle_papersize")
                        )
                        Box {
                            FilterChip(
                                selected = thirdLanguageOverride.isNotBlank(),
                                onClick = { showThirdLangMenu = true },
                                label = {
                                    Text("तृतीय भाषा: ${activeReport.thirdLanguageLabel}")
                                },
                                modifier = Modifier.testTag("prapatra1_third_lang_chip")
                            )
                            DropdownMenu(expanded = showThirdLangMenu, onDismissRequest = { showThirdLangMenu = false }) {
                                listOf("" to "स्वतः (Auto)", "संस्कृत" to "संस्कृत", "उर्दू" to "उर्दू", "मराठी" to "मराठी").forEach { (value, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        onClick = {
                                            thirdLanguageOverride = value
                                            showThirdLangMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Action Buttons (Print, Download PDF + Preview, Export Excel .xlsx) gated by RBAC export
                    if (!resolvedAccess.canExport) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(18.dp))
                                Text(
                                    "प्रिंट / PDF / Excel एक्सपोर्ट के लिए 'Export' अनुमति आवश्यक है (User Permissions या Role Matrix से सक्षम करें)।",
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
                                val title = if (printBatchAllSections) {
                                    "PratibhaParv_Prapatra1_Batch_${selectedSession}"
                                } else {
                                    "PratibhaParv_Prapatra1_${activeReport.className}_${activeReport.sectionName}"
                                }
                                PratibhaParvPrapatra1Exporter.printViaWebView(
                                    context = context,
                                    reports = batchReports,
                                    paperSize = paperSize,
                                    jobTitle = title,
                                    onError = onShowMessage
                                )
                            },
                            enabled = exportEnabled,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalIndigo),
                            modifier = Modifier.testTag("prapatra1_print_btn")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (printBatchAllSections) "Print Batch (${batchReports.size})" else "Print (${paperSize.labelEn.substringBefore(' ')})")
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isExporting = true
                                    val res = withContext(Dispatchers.Default) {
                                        PratibhaParvPrapatra1Exporter.generatePdf(context, batchReports, paperSize)
                                    }
                                    isExporting = false
                                    res.onSuccess { art ->
                                        onSavePdfArtifact(art)
                                        onShowMessage("प्रपत्र-1 PDF तैयार: ${art.displayName}")
                                    }.onFailure {
                                        onShowMessage("PDF बनाने में त्रुटि: ${it.localizedMessage}")
                                    }
                                }
                            },
                            enabled = exportEnabled,
                            modifier = Modifier.testTag("prapatra1_download_pdf_btn")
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
                                        PratibhaParvPrapatra1Exporter.generatePdf(context, batchReports, paperSize)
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
                            modifier = Modifier.testTag("prapatra1_preview_pdf_btn")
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
                                        PratibhaParvPrapatra1Exporter.generateExcelWorkbook(context, batchReports)
                                    }
                                    isExporting = false
                                    res.onSuccess { art ->
                                        LowAttendanceExportHelper.shareArtifact(context, art, art.displayName)
                                        onShowMessage("प्रपत्र-1 Excel (.xlsx) फ़ॉर्मूला सहित तैयार: ${art.displayName}")
                                    }.onFailure {
                                        onShowMessage("Excel बनाने में त्रुटि: ${it.localizedMessage}")
                                    }
                                }
                            },
                            enabled = exportEnabled,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                            modifier = Modifier.testTag("prapatra1_export_excel_btn")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Export Excel (.xlsx)")
                        }
                    }

                    if (printBatchAllSections && batchReports.size > 1) {
                        Text(
                            "बैच मोड सक्रिय: कुल ${batchReports.size} सेक्शन (${batchReports.joinToString(", ") { "${it.className}-${it.sectionName}" }}) प्रिंट / PDF / Excel में शामिल होंगे। नीचे वर्तमान सक्रिय पूर्वावलोकन कक्षा ${activeReport.className}-${activeReport.sectionName} का है।",
                            style = MaterialTheme.typography.labelSmall,
                            color = RoyalIndigo,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // 2. ON-SCREEN MISSING MARKS QUICK HINT (only for subjects the current user can edit)
        val editableMissingSubjects = activeReport.subjects.filter { sub ->
            sub.canEditMarks && activeReport.rows.any { row ->
                !row.isPaddingRow && row.subjectCells.getOrNull(sub.index)?.canClickToEnterMarks == true
            }
        }
        if (!blankRegisterFormat && editableMissingSubjects.isNotEmpty()) {
            item(key = "prapatra1_missing_marks_hints") {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7ED)),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "अपूर्व / शेष अंक प्रविष्टि — सीधे अंक पत्रक खोलने के लिए किसी विषय या रिक्त प्रकोष्ठ पर टैप करें:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF9A3412)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(editableMissingSubjects) { sub ->
                                val pendingCount = activeReport.rows.count { row ->
                                    !row.isPaddingRow && row.subjectCells.getOrNull(sub.index)?.canClickToEnterMarks == true
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onJumpToMarksEntry(
                                            activeReport.className,
                                            activeReport.sectionName,
                                            sub.displayLabelHi,
                                            sub.linkedExamId
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("${sub.displayLabelHi} ($pendingCount शेष) ↗") },
                                    modifier = Modifier.testTag("prapatra1_jump_marks_${sub.canonicalKey}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. OFFICIAL PRINT-STYLE SHEET PREVIEW ("शैक्षिक मूल्यांकन प्रपत्र-1")
        item(key = "prapatra1_official_sheet") {
            val hScroll = rememberScrollState()
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                border = BorderStroke(1.2.dp, PaperBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prapatra1_sheet_surface")
            ) {
                Column(
                    modifier = Modifier
                        .horizontalScroll(hScroll)
                        .padding(12.dp)
                ) {
                    val sheetWidth = if (activeReport.showScholarNo) 1360.dp else 1280.dp
                    Column(modifier = Modifier.width(sheetWidth)) {
                        // Top Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Spacer(modifier = Modifier.weight(0.22f))
                            Text(
                                text = "प्रतिभा पर्व सत्र ${activeReport.academicSession}",
                                fontFamily = devanagariFont,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = Color.Black,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(0.56f)
                            )
                            Text(
                                text = "शैक्षिक मूल्यांकन प्रपत्र-1",
                                fontFamily = devanagariFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.Black,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.22f)
                            )
                        }
                        Text(
                            text = "विद्यार्थीवार जानकारी (कक्षा-6 से 8 के लिए शाला स्तर पर भरकर रखा जाने वाला प्रपत्र)*",
                            fontFamily = devanagariFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.Black,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp, bottom = 6.dp)
                        )

                        // Metadata Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PaperHeaderBg)
                                .border(1.dp, PaperBorderColor)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "कक्षा- ${activeReport.className} ${activeReport.sectionName}",
                                fontFamily = devanagariFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.Black
                            )
                            Text(
                                text = "शाला का नाम- ${activeReport.schoolNameHi}",
                                fontFamily = devanagariFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.Black
                            )
                            Text(
                                text = "डाइस कोड- ${activeReport.udiseCode}",
                                fontFamily = devanagariFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.Black
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        // Main Table Header
                        Prapatra1TableHeader(
                            report = activeReport,
                            fontFamily = devanagariFont
                        )

                        // Main Table Data Rows
                        if (activeReport.rows.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, PaperBorderColor)
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "इस कक्षा व सेक्शन में कोई विद्यार्थी दर्ज नहीं है।",
                                    fontFamily = devanagariFont,
                                    color = Color.Black,
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            activeReport.rows.forEach { row ->
                                Prapatra1StudentTableRow(
                                    report = activeReport,
                                    row = row,
                                    fontFamily = devanagariFont,
                                    onTapMissingCell = { subjectLabel, examId ->
                                        onJumpToMarksEntry(
                                            activeReport.className,
                                            activeReport.sectionName,
                                            subjectLabel,
                                            examId
                                        )
                                    }
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // On-screen verification pill (hidden on print)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color(0xFFEFF6FF),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.35f)),
                                modifier = Modifier.testTag("prapatra1_verification_pill")
                            ) {
                                Text(
                                    text = "Graded: ${activeReport.gradedCount}  |  Absent: ${activeReport.absentCount}  |  Incomplete: ${activeReport.incompleteCount}  |  Total: ${activeReport.actualStudentCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = RoyalIndigo,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                            if (activeReport.provisionalMode) {
                                Text(
                                    "*अस्थायी योग/ग्रेड सक्रिय (केवल दर्ज विषयों के पूर्णांक पर आधारित)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF9A3412),
                                    fontStyle = FontStyle.Italic
                                )
                            }
                        }

                        // Bottom Summary Box (ग्रेडवार बच्चों की संख्या)
                        Prapatra1BottomSummaryTable(
                            report = activeReport,
                            fontFamily = devanagariFont
                        )

                        Spacer(Modifier.height(8.dp))

                        // Official Notes
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "नोट:-",
                                fontFamily = devanagariFont,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp,
                                color = Color.Black
                            )
                            PratibhaParvPrapatra1Engine.OFFICIAL_NOTES.forEach { note ->
                                Text(
                                    text = note,
                                    fontFamily = devanagariFont,
                                    fontSize = 11.sp,
                                    color = Color.Black
                                )
                            }
                            Text(
                                text = PratibhaParvPrapatra1Engine.OFFICIAL_FOOTNOTE_A3,
                                fontFamily = devanagariFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = Color.Black,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }

                        Spacer(Modifier.height(28.dp))

                        // 3-Column Signature Footer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            listOf(
                                "सत्यापनकर्ता अधिकारी के हस्ताक्षर",
                                "प्रधानाध्यापक के हस्ताक्षर",
                                "कक्षा शिक्षक के हस्ताक्षर"
                            ).forEach { sigLabel ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(260.dp)
                                ) {
                                    HorizontalDivider(color = Color.Black, thickness = 1.dp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = sigLabel,
                                        fontFamily = devanagariFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = Color.Black,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. COLLAPSIBLE ON-SCREEN-ONLY "Prapatra-2 Helper (Subject-wise Counts)" DRAWER
        item(key = "prapatra2_helper_drawer") {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { showPrapatra2Helper = !showPrapatra2Helper }
                            .testTag("prapatra2_helper_toggle"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Prapatra-2 Helper (Subject-wise Counts) • प्रपत्र-2 सहायक",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPresent
                            )
                            Text(
                                "प्रत्येक विषय की ग्रेडवार छात्र संख्या (A+ से E + Absent) ताकि 'शैक्षिक मूल्यांकन प्रपत्र-2' बिना हाथ से गिने भरा जा सके।",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (showPrapatra2Helper) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showPrapatra2Helper) "समेकित करें" else "खोलें"
                        )
                    }

                    AnimatedVisibility(visible = showPrapatra2Helper) {
                        val hScrollP2 = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .horizontalScroll(hScrollP2)
                                .border(1.dp, PaperBorderColor)
                                .background(Color.White)
                        ) {
                            // Header
                            Row(modifier = Modifier.background(PaperHeaderBg)) {
                                P2Cell("विषय (कक्षा ${activeReport.className}-${activeReport.sectionName})", 180.dp, bold = true, align = TextAlign.Start)
                                P2Cell("पू.अ.", 52.dp, bold = true)
                                PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.forEach { b ->
                                    P2Cell(b.grade, 48.dp, bold = true)
                                }
                                P2Cell("Absent", 64.dp, bold = true, color = PaperAbsentRed)
                                P2Cell("अपूर्ण", 58.dp, bold = true)
                                P2Cell("कुल", 52.dp, bold = true)
                            }
                            activeReport.prapatra2SubjectCounts.forEach { sRow ->
                                Row {
                                    P2Cell(sRow.subjectLabelHi, 180.dp, bold = true, align = TextAlign.Start)
                                    P2Cell(formatPratibhaNumber(sRow.maxMarks), 52.dp)
                                    PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.forEach { b ->
                                        P2Cell("${sRow.gradeCounts[b.grade] ?: 0}", 48.dp)
                                    }
                                    P2Cell("${sRow.absentCount}", 64.dp, bold = true, color = PaperAbsentRed)
                                    P2Cell("${sRow.incompleteCount}", 58.dp)
                                    P2Cell("${sRow.totalCount}", 52.dp, bold = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Native PDF Preview Dialog
    if (previewPages.isNotEmpty() && previewArtifact != null) {
        AlertDialog(
            onDismissRequest = {
                previewPages = emptyList()
                previewArtifact = null
            },
            title = {
                Text(
                    "प्रपत्र-1 PDF प्रीव्यू (${previewPages.size} पृष्ठ)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(previewPages.size) { index ->
                        val bmp = previewPages[index]
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "प्रपत्र-1 पृष्ठ ${index + 1}",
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
                    previewPages = emptyList()
                    previewArtifact = null
                    art?.let { onSavePdfArtifact(it) }
                }) {
                    Text("डाउनलोड / शेयर")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        previewArtifact?.let {
                            LowAttendanceExportHelper.printPdfArtifact(context, it, it.displayName)
                        }
                    }) {
                        Text("प्रिंट")
                    }
                    TextButton(onClick = {
                        previewPages = emptyList()
                        previewArtifact = null
                    }) {
                        Text("बंद करें")
                    }
                }
            }
        )
    }
}

private val ScholarColW = 78.dp
private val SerialColW = 46.dp
private val NameColW = 164.dp
private val FatherColW = 152.dp
private val SubjectMarksW = 62.dp
private val SubjectGradeW = 48.dp
private val GrandTotalW = 96.dp
private val AnnualGradeW = 84.dp

@Composable
private fun Prapatra1TableHeader(
    report: Prapatra1SectionReport,
    fontFamily: FontFamily
) {
    Row(
        modifier = Modifier
            .height(IntrinsicSize.Min)
            .background(PaperHeaderBg)
    ) {
        if (report.showScholarNo) {
            HeaderBox("स्कॉलर\nनं.", ScholarColW, fontFamily, Modifier.fillMaxHeight())
        }
        HeaderBox("क्र.", SerialColW, fontFamily, Modifier.fillMaxHeight())
        HeaderBox("विद्यार्थी का नाम", NameColW, fontFamily, Modifier.fillMaxHeight())
        HeaderBox("पिता का नाम", FatherColW, fontFamily, Modifier.fillMaxHeight())

        report.subjects.forEach { sub ->
            Column(modifier = Modifier.width(SubjectMarksW + SubjectGradeW)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.8.dp, PaperBorderColor)
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${sub.displayLabelHi}\n(अ.अं.-${formatPratibhaNumber(sub.maxMarks)})",
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = Color.Black,
                        textAlign = TextAlign.Center
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    HeaderBox("प्राप्तांक", SubjectMarksW, fontFamily)
                    HeaderBox("ग्रेड", SubjectGradeW, fontFamily)
                }
            }
        }

        Column(modifier = Modifier.width(GrandTotalW)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.8.dp, PaperBorderColor)
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "महायोग\n(अ.अं.-${formatPratibhaNumber(report.configuredGrandMaxMarks)})",
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )
            }
            HeaderBox("कुल प्राप्तांक", GrandTotalW, fontFamily)
        }

        HeaderBox("समेकित\nग्रेड", AnnualGradeW, fontFamily, Modifier.fillMaxHeight())
    }
}

@Composable
private fun Prapatra1StudentTableRow(
    report: Prapatra1SectionReport,
    row: Prapatra1StudentRow,
    fontFamily: FontFamily,
    onTapMissingCell: (subjectLabel: String, examId: String?) -> Unit
) {
    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
        if (report.showScholarNo) {
            DataCell(row.scholarNo, ScholarColW, fontFamily)
        }
        DataCell("${row.serialNumber}", SerialColW, fontFamily)
        DataCell(row.studentName, NameColW, fontFamily, align = TextAlign.Start)
        DataCell(row.fatherName, FatherColW, fontFamily, align = TextAlign.Start)

        row.subjectCells.forEach { cell ->
            val canJump = !row.isPaddingRow && cell.canClickToEnterMarks
            val marksColor = if (cell.state == Prapatra1SubjectCellState.ABSENT) PaperAbsentRed else Color.Black
            val marksWeight = if (cell.state == Prapatra1SubjectCellState.ABSENT) FontWeight.Bold else FontWeight.Normal

            Box(
                modifier = Modifier
                    .width(SubjectMarksW)
                    .fillMaxHeight()
                    .border(0.8.dp, PaperBorderColor)
                    .then(
                        if (canJump) {
                            Modifier
                                .background(Color(0xFFFFFBEB))
                                .minimumInteractiveComponentSize()
                                .clickable { onTapMissingCell(cell.subjectLabelHi, cell.linkedExamId) }
                        } else Modifier
                    )
                    .padding(horizontal = 3.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                if (canJump && cell.marksDisplay.isBlank()) {
                    Text(
                        text = "+अंक",
                        fontFamily = fontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = RoyalIndigo,
                        textDecoration = TextDecoration.Underline,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        text = cell.marksDisplay,
                        fontFamily = fontFamily,
                        fontSize = 11.sp,
                        fontWeight = marksWeight,
                        color = marksColor,
                        textAlign = TextAlign.Center
                    )
                }
            }

            DataCell(cell.gradeDisplay, SubjectGradeW, fontFamily)
        }

        val totColor = if (row.isOverallAbsent) PaperAbsentRed else Color.Black
        val totText = if (row.isProvisionalTotal) "${row.totalDisplay}*" else row.totalDisplay
        DataCell(totText, GrandTotalW, fontFamily, bold = true, color = totColor)
        DataCell(row.overallGrade, AnnualGradeW, fontFamily, bold = true)
    }
}

@Composable
private fun Prapatra1BottomSummaryTable(
    report: Prapatra1SectionReport,
    fontFamily: FontFamily
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .border(1.dp, PaperBorderColor)
    ) {
        // Left merged header cell with bold right arrow
        Box(
            modifier = Modifier
                .weight(0.24f)
                .fillMaxHeight()
                .background(PaperHeaderBg)
                .border(0.8.dp, PaperBorderColor)
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "ग्रेडवार बच्चों की संख्या",
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp,
                    color = Color.Black,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "तीर",
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(0.76f)) {
            // Row 1: ग्रेड
            Row(modifier = Modifier.fillMaxWidth().background(PaperHeaderBg)) {
                SummaryLabelCell("ग्रेड", fontFamily, Modifier.weight(0.20f))
                PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.forEach { b ->
                    SummaryValCell(b.grade, fontFamily, bold = true, Modifier.weight(0.10f))
                }
            }
            // Row 2: प्राप्तांक (प्रतिशत)
            Row(modifier = Modifier.fillMaxWidth()) {
                SummaryLabelCell("प्राप्तांक (प्रतिशत)", fontFamily, Modifier.weight(0.20f))
                PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.forEach { b ->
                    SummaryValCell(b.rangeLabelHi, fontFamily, bold = false, Modifier.weight(0.10f))
                }
            }
            // Row 3: ग्रेडवार छात्रों की संख्या
            Row(modifier = Modifier.fillMaxWidth()) {
                SummaryLabelCell("ग्रेडवार छात्रों की संख्या", fontFamily, Modifier.weight(0.20f))
                PratibhaParvPrapatra1Engine.OFFICIAL_GRADE_BANDS.forEach { b ->
                    val txt = if (report.blankRegisterFormat) "" else "${report.gradeCounts[b.grade] ?: 0}"
                    SummaryValCell(txt, fontFamily, bold = true, Modifier.weight(0.10f))
                }
            }
        }
    }
}

@Composable
private fun HeaderBox(
    text: String,
    width: Dp,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(width)
            .border(0.8.dp, PaperBorderColor)
            .padding(horizontal = 2.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            color = Color.Black,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DataCell(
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
            .border(0.8.dp, PaperBorderColor)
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

@Composable
private fun SummaryLabelCell(text: String, fontFamily: FontFamily, modifier: Modifier) {
    Box(
        modifier = modifier
            .background(PaperHeaderBg)
            .border(0.8.dp, PaperBorderColor)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = Color.Black,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SummaryValCell(text: String, fontFamily: FontFamily, bold: Boolean, modifier: Modifier) {
    Box(
        modifier = modifier
            .border(0.8.dp, PaperBorderColor)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontFamily = fontFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontSize = 11.sp,
            color = Color.Black,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun P2Cell(
    text: String,
    width: Dp,
    bold: Boolean = false,
    color: Color = Color.Black,
    align: TextAlign = TextAlign.Center
) {
    Box(
        modifier = Modifier
            .width(width)
            .border(0.8.dp, PaperBorderColor)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            fontSize = 11.sp,
            color = color,
            textAlign = align,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
