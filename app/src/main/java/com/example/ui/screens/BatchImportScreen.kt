package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.ui.components.ClassWiseImportFilterCard
import com.example.ui.components.ColumnMappingSectionCard
import com.example.ui.components.DefaultFallbackClassCard
import com.example.ui.components.ImportFileUploadCard
import com.example.ui.components.ImportPreviewSectionCard
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.components.StudentVerificationReportCard
import com.example.ui.theme.SandipaniSchoolTheme
import com.example.util.RawSpreadsheetData
import com.example.util.StudentImportField
import com.example.util.StudentImportFilterCriteria
import com.example.util.StudentImportHelper
import com.example.util.StudentReconciliationEngine
import com.example.util.StudentVerificationReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchImportScreen(
    permissions: EffectivePermissions,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onConfirmImport: (List<Student>) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    initialSpreadsheet: RawSpreadsheetData? = null,
    existingStudents: List<Student> = emptyList(),
    existingClassSectionsMap: Map<String, List<String>> = emptyMap(),
    lastVerificationReport: StudentVerificationReport? = null,
    onReconcileStudents: (List<Student>, String) -> Unit = { _, _ -> },
    onRestoreBackup: (String) -> Unit = {},
    onSyncBundledMasterStudents: (() -> Unit)? = null,
    lastIdCardSyncResult: com.example.util.StudentIdCardSyncResult? = null,
    onSyncBundledStudentIdCards: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rawSpreadsheet by remember { mutableStateOf(initialSpreadsheet) }
    var selectedSheetIndex by remember { mutableStateOf(-1) }
    var columnMapping by remember {
        mutableStateOf(initialSpreadsheet?.autoMapping ?: emptyMap())
    }
    var defaultClassName by remember { mutableStateOf("1") }
    var defaultSection by remember { mutableStateOf("A") }
    var isParsingFile by remember { mutableStateOf(false) }
    var filterCriteria by remember { mutableStateOf(StudentImportFilterCriteria()) }
    var excludedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var reconcileMode by remember(existingStudents.isNotEmpty()) {
        mutableStateOf(existingStudents.isNotEmpty())
    }

    val activeSheetData = remember(rawSpreadsheet, selectedSheetIndex) {
        val raw = rawSpreadsheet ?: return@remember null
        if (selectedSheetIndex in raw.sheets.indices) {
            val s = raw.sheets[selectedSheetIndex]
            raw.copy(headers = s.headers, dataRows = s.dataRows, autoMapping = s.autoMapping)
        } else {
            raw
        }
    }

    val parseResult by remember(rawSpreadsheet, selectedSheetIndex, columnMapping, defaultClassName, defaultSection) {
        derivedStateOf {
            rawSpreadsheet?.let { raw ->
                StudentImportHelper.buildStudentsAcrossSheets(
                    raw = raw,
                    selectedSheetIndex = selectedSheetIndex,
                    activeColumnMapping = columnMapping,
                    defaultClassName = defaultClassName,
                    defaultSection = defaultSection
                )
            }
        }
    }

    val allValidStudents = parseResult?.validStudents.orEmpty()
    val classCounts by remember(allValidStudents) {
        derivedStateOf { StudentImportHelper.computeClassCounts(allValidStudents) }
    }
    val duplicateIndices by remember(allValidStudents, existingStudents) {
        derivedStateOf { StudentImportHelper.findDuplicateIndices(allValidStudents, existingStudents) }
    }
    val filteredStudents by remember(allValidStudents, existingStudents, filterCriteria) {
        derivedStateOf {
            StudentImportHelper.filterImportStudents(
                students = allValidStudents,
                existingStudents = existingStudents,
                criteria = filterCriteria
            )
        }
    }
    val selectedStudentsToImport by remember(filteredStudents, excludedIndices) {
        derivedStateOf {
            filteredStudents
                .filter { it.index !in excludedIndices }
                .map { it.student }
        }
    }
    val reconciliationPreview by remember(
        reconcileMode,
        existingStudents,
        selectedStudentsToImport,
        existingClassSectionsMap,
        rawSpreadsheet
    ) {
        derivedStateOf {
            if (!reconcileMode || selectedStudentsToImport.isEmpty()) null
            else StudentReconciliationEngine.reconcile(
                existingStudents = existingStudents,
                importedStudents = selectedStudentsToImport,
                existingClassSectionsMap = existingClassSectionsMap,
                sourceFileName = rawSpreadsheet?.fileName.orEmpty(),
                authoritativeMaster = true
            )
        }
    }

    val openSpreadsheetLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isParsingFile = true
                val result = withContext(Dispatchers.IO) {
                    StudentImportHelper.readSpreadsheetFromUri(context, uri)
                }
                isParsingFile = false
                result.onSuccess { data ->
                    rawSpreadsheet = data
                    selectedSheetIndex = if (data.sheets.size > 1) -1 else 0
                    columnMapping = data.autoMapping
                    filterCriteria = StudentImportFilterCriteria()
                    excludedIndices = emptySet()
                    val totalRows = if (data.sheets.isNotEmpty()) data.sheets.sumOf { it.dataRows.size } else data.dataRows.size
                    val sheetsNote = if (data.sheets.size > 1) " (${data.sheets.size} शीट कक्षा-वार लोड)" else ""
                    onShowMessage("$totalRows पंक्तियाँ लोड हुईं$sheetsNote। कृपया कक्षा-वार फ़िल्टर व कॉलम मैपिंग जाँचें।")
                }.onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "फ़ाइल पढ़ने में त्रुटि हुई।")
                }
            }
        }
    }

    val saveTemplateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val writeResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val csv = StudentImportHelper.generateSampleTemplateCsv()
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                            out.flush()
                        } ?: error("फ़ाइल सेव करने के लिए आउटपुट स्ट्रीम नहीं खुली।")
                    }
                }
                writeResult.onSuccess {
                    onShowMessage("सैंपल CSV टेम्पलेट (सभी 27 फ़ील्ड सहित) सफलतापूर्वक सेव किया गया।")
                }.onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "टेम्पलेट सेव करने में त्रुटि हुई।")
                }
            }
        }
    }

    val saveExcelTemplateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val writeResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val xlsxBytes = StudentImportHelper.generateSampleTemplateXlsx()
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(xlsxBytes)
                            out.flush()
                        } ?: error("फ़ाइल सेव करने के लिए आउटपुट स्ट्रीम नहीं खुली।")
                    }
                }
                writeResult.onSuccess {
                    onShowMessage("सैंपल Excel (.xlsx) टेम्पलेट (सभी 27 फ़ील्ड सहित) सफलतापूर्वक सेव किया गया।")
                }.onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "Excel टेम्पलेट सेव करने में त्रुटि हुई।")
                }
            }
        }
    }

    val validCount = allValidStudents.size
    val selectedImportCount = selectedStudentsToImport.size
    val skippedCount = parseResult?.skippedRowsCount ?: 0

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "कक्षा-वार बैच इम्पोर्ट (CSV / Excel)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "फ़ाइल अपलोड करें, कक्षा-वार फ़िल्टर करें एवं Firestore में जोड़ें",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("batch_import_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "वापस जाएं"
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (rawSpreadsheet != null) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "चयनित: $selectedImportCount / $validCount मान्य • $skippedCount छोड़े गए",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${classCounts.size} कक्षाएं",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            onClick = {
                                if (selectedStudentsToImport.isNotEmpty()) {
                                    if (reconcileMode) {
                                        onReconcileStudents(
                                            selectedStudentsToImport,
                                            rawSpreadsheet?.fileName.orEmpty().ifBlank { "student_import.csv" }
                                        )
                                    } else {
                                        onConfirmImport(selectedStudentsToImport)
                                    }
                                }
                            },
                            enabled = (permissions.canAddStudent || (reconcileMode && permissions.actingAsPrincipal)) &&
                                !isBusy && !isParsingFile && selectedImportCount > 0,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag(
                                    if (reconcileMode) "reconcile_students_apply_button"
                                    else "confirm_batch_import_button"
                                )
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Firestore में सेव हो रहा है...")
                            } else {
                                Icon(
                                    imageVector = if (reconcileMode) Icons.Default.Verified else Icons.Default.CloudUpload,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (reconcileMode) {
                                        "बैकअप लेकर मिलान व सुधार लागू करें ($selectedImportCount विद्यार्थी • Fix Section E)"
                                    } else {
                                        "चयनित $selectedImportCount विद्यार्थी डेटाबेस में जोड़ें"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("batch_import_lazy_column"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!permissions.canAddStudent) {
                item {
                    PermissionLockedBanner(
                        message = "नए विद्यार्थी जोड़ने / बैच इम्पोर्ट की अनुमति प्रिंसिपल द्वारा बंद है।"
                    )
                }
            }

            if (permissions.actingAsPrincipal && onSyncBundledMasterStudents != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        )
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
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "आधिकारिक मास्टर छात्र सूची सिंक (2,399 विद्यार्थी)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "सत्यापित मास्टर CSV (LKG से कक्षा 12 • सेक्शन A–F • 1,168 बालक, 1,231 बालिका) से सभी छात्रों का लिंग, सेक्शन, जन्मतिथि, श्रेणी, रक्त समूह, माता-पिता, पता, समग्र व UDISE अपडेट करें और छूटे हुए नए छात्र जोड़ें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Button(
                                onClick = onSyncBundledMasterStudents,
                                enabled = !isBusy && !isParsingFile,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("sync_bundled_master_students_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("सिंक जारी है...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("2,399 सत्यापित विद्यार्थी अपडेट व सिंक करें")
                                }
                            }
                        }
                    }
                }
            }

            if (permissions.actingAsPrincipal && onSyncBundledStudentIdCards != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                        )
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
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    text = "छात्र ID कार्ड डेटा व पासपोर्ट फोटो सिंक (170 कार्ड)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "पहले से मौजूद छात्र रिकॉर्ड में सत्यापित ID कार्ड की पासपोर्ट फोटो, पूरा 10-अंकीय मोबाइल नंबर, जन्मतिथि व ग्राम/पता सुरक्षित रूप से अपडेट करें (बिना किसी मौजूदा कक्षा/सेक्शन या रिकॉर्ड को हटाए)।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            if (lastIdCardSyncResult != null) {
                                Text(
                                    text = "अंतिम सिंक: ${lastIdCardSyncResult.matchedExistingStudents}/${lastIdCardSyncResult.totalCards} मौजूदा छात्रों से मिलान • ${lastIdCardSyncResult.photosAttachedCount} फोटो • ${lastIdCardSyncResult.mobilesUpdatedCount} मोबाइल अपडेट",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Button(
                                onClick = onSyncBundledStudentIdCards,
                                enabled = !isBusy && !isParsingFile,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("sync_bundled_student_id_cards_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("फोटो व डेटा सिंक जारी है...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("मौजूदा छात्रों में ID कार्ड डेटा व फोटो अपडेट करें")
                                }
                            }
                        }
                    }
                }
            }

            item {
                ImportFileUploadCard(
                    rawSpreadsheet = rawSpreadsheet,
                    isParsingFile = isParsingFile,
                    canImport = permissions.canAddStudent,
                    onPickFile = {
                        openSpreadsheetLauncher.launch(
                            arrayOf(
                                "text/csv",
                                "text/comma-separated-values",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/csv",
                                "text/plain",
                                "*/*"
                            )
                        )
                    },
                    onDownloadTemplate = {
                        saveTemplateLauncher.launch("sandipani_students_template.csv")
                    },
                    onDownloadExcelTemplate = {
                        saveExcelTemplateLauncher.launch("sandipani_students_template.xlsx")
                    }
                )
            }

            if (lastVerificationReport != null) {
                item {
                    StudentVerificationReportCard(
                        report = lastVerificationReport,
                        isPreviewOnly = false,
                        isBusy = isBusy,
                        onRestoreBackup = onRestoreBackup
                    )
                }
            }

            if (rawSpreadsheet == null) {
                item {
                    ImportGuideCard()
                }
            } else {
                val loaded = activeSheetData ?: rawSpreadsheet!!
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "इम्पोर्ट मोड चुनें (Import Mode)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "यदि पहले से इम्पोर्ट किए गए विद्यार्थियों (विशेषतः Section E) की कक्षा/सेक्शन सुधारना है, तो 'सुधार एवं मिलान (Reconcile)' मोड चुनें — यह बैकअप बनाता है, IDs सुरक्षित रखता है व डुप्लिकेट नहीं बनाता।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = reconcileMode,
                                    onClick = { reconcileMode = true },
                                    label = { Text("सुधार व मिलान (Fix Section E)", fontWeight = FontWeight.SemiBold) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("import_mode_reconcile_chip")
                                )
                                FilterChip(
                                    selected = !reconcileMode,
                                    onClick = { reconcileMode = false },
                                    label = { Text("केवल नए जोड़ें (Add Only)") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("import_mode_add_only_chip")
                                )
                            }
                        }
                    }
                }

                reconciliationPreview?.let { plan ->
                    item {
                        StudentVerificationReportCard(
                            report = plan.report,
                            isPreviewOnly = true,
                            isBusy = isBusy
                        )
                    }
                }
                item {
                    ClassWiseImportFilterCard(
                        sheets = rawSpreadsheet!!.sheets,
                        selectedSheetIndex = selectedSheetIndex,
                        onSelectSheetIndex = { newIdx ->
                            selectedSheetIndex = newIdx
                            val sheet = rawSpreadsheet?.sheets?.getOrNull(newIdx)
                            if (sheet != null) {
                                columnMapping = sheet.autoMapping
                            } else {
                                columnMapping = rawSpreadsheet?.autoMapping ?: emptyMap()
                            }
                            excludedIndices = emptySet()
                        },
                        classCounts = classCounts,
                        totalParsedCount = allValidStudents.size,
                        duplicateCount = duplicateIndices.size,
                        filteredStudents = filteredStudents,
                        excludedIndices = excludedIndices,
                        criteria = filterCriteria,
                        onUpdateCriteria = { filterCriteria = it },
                        onToggleRowSelection = { rowIdx ->
                            excludedIndices = if (rowIdx in excludedIndices) {
                                excludedIndices - rowIdx
                            } else {
                                excludedIndices + rowIdx
                            }
                        },
                        onSelectAllFiltered = {
                            val filteredIdxSet = filteredStudents.map { it.index }.toSet()
                            excludedIndices = excludedIndices - filteredIdxSet
                        },
                        onDeselectAllFiltered = {
                            val filteredIdxSet = filteredStudents.map { it.index }.toSet()
                            excludedIndices = excludedIndices + filteredIdxSet
                        }
                    )
                }

                item {
                    ColumnMappingSectionCard(
                        rawSpreadsheet = loaded,
                        columnMapping = columnMapping,
                        onMapColumn = { colIdx, newField ->
                            val updated = columnMapping.toMutableMap()
                            if (newField == null) {
                                updated.remove(colIdx)
                            } else {
                                // Ensure unique target field assignment across columns
                                updated.entries.removeAll { it.value == newField }
                                updated[colIdx] = newField
                            }
                            columnMapping = updated
                        },
                        onResetAutoMapping = {
                            columnMapping = loaded.autoMapping
                            onShowMessage("ऑटो-मैपिंग रीसेट की गई।")
                        }
                    )
                }

                item {
                    DefaultFallbackClassCard(
                        defaultClassName = defaultClassName,
                        defaultSection = defaultSection,
                        onSelectClass = { defaultClassName = it },
                        onSelectSection = { defaultSection = it }
                    )
                }

                parseResult?.let { currentPreview ->
                    item {
                        ImportPreviewSectionCard(
                            parseResult = currentPreview,
                            mappedColumnCount = columnMapping.size
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportGuideCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "बैच इम्पोर्ट निर्देश (How It Works)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "1. ऊपर से अपनी .csv या .xlsx (Excel) फ़ाइल चुनें, या शुरुआत के लिए सभी 27 फ़ील्ड वाला सैंपल CSV / Excel (.xlsx) टेम्पलेट सेव करें।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "2. ऐप आपके हिंदी/अंग्रेज़ी कॉलम हेडर — नाम, रोल नं, स्कॉलर नं, कक्षा, सेक्शन, लिंग (Gender), जन्म तिथि (DOB), वर्ग (Category), ब्लड ग्रुप, पिता, माता, मोबाइल, वैकल्पिक मोबाइल, ईमेल, गाँव, पता, परिवहन माध्यम (Transport Mode), बस रूट, आधार, समग्र, APAAR, PEN, पूर्व विद्यालय, UDISE व Education Portal 3.0 — को स्वतः मैप कर देगा।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "3. आप किसी भी कॉलम को मैन्युअली बदल सकते हैं या 'छोड़ें (Skip)' चुन सकते हैं।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "4. प्रीव्यू की जांच के बाद 'डेटाबेस में जोड़ें / मिलान व सुधार लागू करें' दबाएं — सभी रिकॉर्ड सुरक्षित रूप से क्लाउड डेटाबेस में जुड़ जाएंगे।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BatchImportScreenPreview() {
    val sampleData = RawSpreadsheetData(
        fileName = "class_8_students.xlsx",
        isExcel = true,
        headers = listOf("Roll No", "Student Name", "Class", "Section", "Father Name", "Mobile"),
        dataRows = listOf(
            listOf("1", "आरव शर्मा", "8", "A", "राजेश शर्मा", "9876543210"),
            listOf("2", "प्रिया वर्मा", "8", "A", "सुरेश वर्मा", "9988776655")
        ),
        autoMapping = mapOf(
            0 to StudentImportField.ROLL_NO,
            1 to StudentImportField.NAME,
            2 to StudentImportField.CLASS_NAME,
            3 to StudentImportField.SECTION,
            4 to StudentImportField.FATHER_NAME,
            5 to StudentImportField.MOBILE_NUMBER
        )
    )
    SandipaniSchoolTheme {
        BatchImportScreen(
            permissions = EffectivePermissions.from(SchoolSettings(), actingAsPrincipal = true),
            isBusy = false,
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onConfirmImport = {},
            onShowMessage = {},
            initialSpreadsheet = sampleData
        )
    }
}
