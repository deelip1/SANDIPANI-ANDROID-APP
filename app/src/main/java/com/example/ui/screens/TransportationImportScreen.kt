package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLog
import com.example.data.model.AuditLogAction
import com.example.data.model.BusRoute
import com.example.data.model.StaffRecord
import com.example.data.model.Student
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.ExportedArtifact
import com.example.util.IstDateTimeHelper
import com.example.util.TransportImportDatasetType
import com.example.util.TransportImportField
import com.example.util.TransportImportMode
import com.example.util.TransportImportPlan
import com.example.util.TransportPreviewAction
import com.example.util.TransportRawSpreadsheet
import com.example.util.TransportationImportHelper
import com.example.util.TransportationTemplateExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TransportImportExecutionSummary(
    val datasetType: TransportImportDatasetType,
    val sourceFileName: String = "",
    val routesCreated: Int,
    val routesUpdated: Int,
    val staffCreated: Int,
    val staffUpdated: Int,
    val studentsMapped: Int,
    val skippedCount: Int = 0,
    val warnings: List<String> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransportationImportScreen(
    existingRoutes: List<BusRoute>,
    existingStudents: List<Student>,
    existingStaff: List<StaffRecord>,
    canManageRoutes: Boolean,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenBusRoutesMaster: () -> Unit,
    onSaveTemplateExcel: (ExportedArtifact) -> Unit,
    onSaveTemplateCsv: (ExportedArtifact) -> Unit,
    onExecuteImport: suspend (TransportImportPlan, String) -> Result<TransportImportExecutionSummary>,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    importHistoryLogs: List<AuditLog> = emptyList(),
    actorName: String = "Admin"
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedDataset by remember { mutableStateOf(TransportImportDatasetType.BUS_ROUTE_STAFF_MAPPING) }
    var importMode by remember { mutableStateOf(TransportImportMode.ADD_AND_UPDATE_EXISTING) }
    var rawSpreadsheet by remember { mutableStateOf<TransportRawSpreadsheet?>(null) }
    var selectedSheetIndex by remember { mutableIntStateOf(0) }
    var columnMapping by remember { mutableStateOf<Map<Int, TransportImportField>>(emptyMap()) }
    var showPasteBox by remember { mutableStateOf(false) }
    var pastedText by remember { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }
    var isParsing by remember { mutableStateOf(false) }
    var showConfirmUpdateDialog by remember { mutableStateOf(false) }
    var importOutcome by remember { mutableStateOf<TransportImportExecutionSummary?>(null) }

    val activeSheet = remember(rawSpreadsheet, selectedSheetIndex) {
        rawSpreadsheet?.sheets?.getOrNull(selectedSheetIndex)
            ?: rawSpreadsheet?.sheets?.firstOrNull()
    }

    LaunchedEffect(activeSheet, selectedDataset) {
        if (activeSheet != null) {
            columnMapping = TransportationImportHelper.autoMapHeaders(activeSheet.headers, selectedDataset)
        }
    }

    val importPlan = remember(activeSheet, selectedDataset, columnMapping, existingRoutes, existingStudents, existingStaff, importMode) {
        activeSheet?.let { sheet ->
            TransportationImportHelper.buildImportPlan(
                sheet = sheet,
                datasetType = selectedDataset,
                columnMapping = columnMapping,
                existingRoutes = existingRoutes,
                existingStudents = existingStudents,
                existingStaff = existingStaff,
                importMode = importMode
            )
        }
    }

    val transportAuditHistory = remember(importHistoryLogs) {
        importHistoryLogs.filter {
            it.action == AuditLogAction.TRANSPORT_DATA_IMPORT.name ||
                it.action == AuditLogAction.TRANSPORT_MAPPING_UPDATED.name
        }.sortedByDescending { it.timestampMillis }.take(15)
    }

    fun runImportNow(plan: TransportImportPlan) {
        val srcFile = rawSpreadsheet?.fileName.orEmpty().ifBlank { "${plan.datasetType.name}.csv" }
        scope.launch {
            isImporting = true
            val res = onExecuteImport(plan, srcFile)
            isImporting = false
            res.onSuccess { summary ->
                importOutcome = summary.copy(
                    sourceFileName = summary.sourceFileName.ifBlank { srcFile },
                    skippedCount = plan.skippedRowCount,
                    warnings = plan.warnings
                )
            }.onFailure { err ->
                onShowMessage("इम्पोर्ट विफल: ${err.localizedMessage ?: "त्रुटि"}")
            }
        }
    }

    if (showConfirmUpdateDialog && importPlan != null) {
        AlertDialog(
            onDismissRequest = { showConfirmUpdateDialog = false },
            title = { Text("मौजूदा मैपिंग अपडेट की पुष्टि करें", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "इस इम्पोर्ट में ${importPlan.routesToCreate.size} नए रिकॉर्ड जोड़े जाएँगे और " +
                        "${importPlan.existingUpdateCount} मौजूदा परिवहन/विद्यार्थी रिकॉर्ड अपडेट होंगे। " +
                        "पुराना इतिहास Audit Log में सुरक्षित रहेगा। क्या आप आगे बढ़ना चाहते हैं?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmUpdateDialog = false
                        runImportNow(importPlan)
                    },
                    modifier = Modifier.testTag("transport_confirm_update_dialog_ok")
                ) {
                    Text("हाँ, इम्पोर्ट करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmUpdateDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isParsing = true
            importOutcome = null
            val parsed = withContext(Dispatchers.IO) {
                TransportationImportHelper.readSpreadsheetFromUri(context, uri)
            }
            isParsing = false
            parsed.onSuccess { sheetData ->
                rawSpreadsheet = sheetData
                selectedSheetIndex = 0
                showPasteBox = false
                onShowMessage("फ़ाइल '${sheetData.fileName}' पढ़ी गई (${sheetData.sheets.firstOrNull()?.dataRows?.size ?: 0} पंक्तियाँ)।")
            }.onFailure { err ->
                onShowMessage("फ़ाइल पढ़ने में त्रुटि: ${err.localizedMessage ?: "अमान्य Excel/CSV फ़ाइल"}")
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "परिवहन डेटा इम्पोर्ट (Excel / CSV)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Import Transportation Data • Bus, Route, Stops & Staff",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("transport_import_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 960.dp)
                    .testTag("transport_import_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!canManageRoutes) {
                    item {
                        PermissionLockedBanner(
                            "परिवहन डेटा (Excel / CSV) बल्क इम्पोर्ट केवल Admin / Principal के लिए उपलब्ध है।"
                        )
                    }
                    return@LazyColumn
                }

                // Hero Overview Card
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.linearGradient(listOf(RoyalIndigoDark, RoyalIndigo)))
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SaffronGold,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.DirectionsBus,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Import Transportation Data (Excel / CSV)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "मौजूदा डेटा सुरक्षित रखते हुए बस मास्टर, रूट, स्टॉप, चालक, कंडक्टर व विद्यार्थी मैपिंग अपलोड करें।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                                Text(
                                    text = "वर्तमान डेटाबेस: ${existingRoutes.size} रूट • ${existingStudents.count { it.busRouteNo.isNotBlank() }} बस विद्यार्थी",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SaffronContainer
                                )
                            }
                        }
                    }
                }

                // Post-Import Success Banner
                importOutcome?.let { summary ->
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = EmeraldPresentContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transport_import_success_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPresent)
                                    Text(
                                        text = "${summary.datasetType.hindiLabel} इम्पोर्ट पूर्ण!",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPresent
                                    )
                                }
                                Text(
                                    text = buildString {
                                        val parts = mutableListOf<String>()
                                        if (summary.routesCreated > 0) parts.add("${summary.routesCreated} नए बस/रूट जोड़े गए")
                                        if (summary.routesUpdated > 0) parts.add("${summary.routesUpdated} बस/रूट अपडेट हुए")
                                        if (summary.staffCreated > 0) parts.add("${summary.staffCreated} नए चालक/कंडक्टर जोड़े गए")
                                        if (summary.staffUpdated > 0) parts.add("${summary.staffUpdated} चालक/कंडक्टर अपडेट हुए")
                                        if (summary.studentsMapped > 0) parts.add("${summary.studentsMapped} विद्यार्थी बस रूट में मैप हुए")
                                        append(parts.joinToString(" • ").ifBlank { "सभी रिकॉर्ड सफलतापूर्वक सिंक हो गए।" })
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onOpenBusRoutesMaster,
                                        modifier = Modifier.testTag("transport_import_view_routes_button")
                                    ) {
                                        Text("बस रूट मास्टर देखें")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            TransportationTemplateExporter.generateImportSummaryCsv(
                                                context = context,
                                                fileNameImported = summary.sourceFileName.ifBlank { summary.datasetType.name },
                                                dataset = summary.datasetType,
                                                actorName = actorName,
                                                timestampIst = IstDateTimeHelper.formatTimestampIst(System.currentTimeMillis()),
                                                routesCreated = summary.routesCreated,
                                                routesUpdated = summary.routesUpdated,
                                                staffCreated = summary.staffCreated,
                                                staffUpdated = summary.staffUpdated,
                                                studentsMapped = summary.studentsMapped,
                                                skippedCount = summary.skippedCount,
                                                warnings = summary.warnings
                                            ).onSuccess { onSaveTemplateCsv(it) }
                                                .onFailure { onShowMessage("सारांश रिपोर्ट नहीं बन सकी।") }
                                        },
                                        modifier = Modifier.testTag("transport_download_summary_csv_button")
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("सारांश CSV")
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        rawSpreadsheet = null
                                        importOutcome = null
                                        pastedText = ""
                                    }
                                ) {
                                    Text("अन्य फ़ाइल इम्पोर्ट करें")
                                }
                            }
                        }
                    }
                }

                // Step 1: Select Dataset & Download Template
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "1. परिवहन डेटासेट चुनें (Select Dataset Type)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(TransportImportDatasetType.entries) { ds ->
                                    FilterChip(
                                        selected = selectedDataset == ds,
                                        onClick = {
                                            selectedDataset = ds
                                            importOutcome = null
                                        },
                                        label = { Text("${ds.hindiLabel} (${ds.shortBadge})") },
                                        modifier = Modifier.testTag("transport_dataset_chip_${ds.name.lowercase()}")
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${selectedDataset.hindiLabel} — ${selectedDataset.englishLabel}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = selectedDataset.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        TransportationTemplateExporter.generateTemplateXlsx(context, selectedDataset)
                                            .onSuccess { onSaveTemplateExcel(it) }
                                            .onFailure { onShowMessage("Excel टेम्पलेट बनाने में त्रुटि: ${it.localizedMessage}") }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("transport_download_xlsx_template_button")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Excel टेम्पलेट (.xlsx)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = {
                                        TransportationTemplateExporter.generateTemplateCsv(context, selectedDataset)
                                            .onSuccess { onSaveTemplateCsv(it) }
                                            .onFailure { onShowMessage("CSV टेम्पलेट बनाने में त्रुटि: ${it.localizedMessage}") }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("transport_download_csv_template_button")
                                ) {
                                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("CSV टेम्पलेट", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                // Step 2: Upload Excel/CSV or Paste
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "2. Excel (.xlsx) या CSV फ़ाइल चुनें",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Button(
                                onClick = {
                                    filePickerLauncher.launch(
                                        arrayOf(
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "application/vnd.ms-excel",
                                            "text/csv",
                                            "text/comma-separated-values",
                                            "text/plain",
                                            "application/octet-stream"
                                        )
                                    )
                                },
                                enabled = !isParsing && !isImporting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("transport_pick_file_button")
                            ) {
                                if (isParsing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                Text("Excel / CSV फ़ाइल अपलोड करें (Select File)")
                            }

                            OutlinedButton(
                                onClick = { showPasteBox = !showPasteBox },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("transport_toggle_paste_button")
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (showPasteBox) "पेस्ट बॉक्स छुपाएँ" else "या सीधे CSV / Excel टेक्स्ट पेस्ट करें")
                            }

                            if (showPasteBox) {
                                OutlinedTextField(
                                    value = pastedText,
                                    onValueChange = { pastedText = it },
                                    label = { Text("हेडर सहित CSV या Tab-separated डेटा पेस्ट करें") },
                                    minLines = 4,
                                    maxLines = 8,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("transport_paste_text_input")
                                )
                                Button(
                                    onClick = {
                                        TransportationImportHelper.parsePastedText(pastedText)
                                            .onSuccess { parsed ->
                                                rawSpreadsheet = parsed
                                                selectedSheetIndex = 0
                                                importOutcome = null
                                                onShowMessage("${parsed.sheets.first().dataRows.size} पंक्तियाँ सफलतापूर्वक पार्स हुईं।")
                                            }
                                            .onFailure { onShowMessage(it.localizedMessage ?: "डेटा पार्स नहीं हो सका।") }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("transport_parse_pasted_button")
                                ) {
                                    Text("पेस्ट किया गया डेटा सत्यापित करें (Parse)")
                                }
                            }

                            rawSpreadsheet?.let { sheetBook ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "चयनित फ़ाइल: ${sheetBook.fileName} (${activeSheet?.dataRows?.size ?: 0} पंक्तियाँ)",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (sheetBook.sheets.size > 1) {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                itemsIndexed(sheetBook.sheets) { idx, sh ->
                                                    FilterChip(
                                                        selected = selectedSheetIndex == idx,
                                                        onClick = { selectedSheetIndex = idx },
                                                        label = { Text("${sh.sheetName} (${sh.dataRows.size})") }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Step 3: Column Mapping Editor
                if (activeSheet != null) {
                    item {
                        TransportColumnMappingCard(
                            headers = activeSheet.headers,
                            datasetType = selectedDataset,
                            columnMapping = columnMapping,
                            onChangeMapping = { colIdx, newField ->
                                val mutable = columnMapping.toMutableMap()
                                if (newField == null) {
                                    mutable.remove(colIdx)
                                } else {
                                    mutable.entries.removeAll { it.value == newField }
                                    mutable[colIdx] = newField
                                }
                                columnMapping = mutable
                            }
                        )
                    }
                }

                // Step 4: Import Mode Choice, Validation Summary, Warnings, Preview & Confirm Import
                if (importPlan != null) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "इम्पोर्ट विकल्प चुनें (Import Mode)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(TransportImportMode.entries) { m ->
                                        FilterChip(
                                            selected = importMode == m,
                                            onClick = { importMode = m },
                                            label = { Text(m.hindiLabel) },
                                            modifier = Modifier.testTag("transport_mode_${m.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        TransportPlanSummaryAndActionCard(
                            plan = importPlan,
                            isImporting = isImporting || isBusy,
                            onDownloadWarningsCsv = {
                                TransportationTemplateExporter.generateWarningsReportCsv(
                                    context,
                                    importPlan.datasetType,
                                    importPlan.warnings
                                ).onSuccess { onSaveTemplateCsv(it) }
                                    .onFailure { onShowMessage("चेतावनी रिपोर्ट नहीं बन सकी।") }
                            },
                            onConfirmImport = {
                                if (importPlan.existingUpdateCount > 0) {
                                    showConfirmUpdateDialog = true
                                } else {
                                    runImportNow(importPlan)
                                }
                            }
                        )
                    }

                    if (importPlan.previewRows.isNotEmpty()) {
                        item {
                            Text(
                                text = "डेटा प्रीव्यू (प्रथम ${importPlan.previewRows.size.coerceAtMost(25)} / कुल ${importPlan.previewRows.size} पंक्तियाँ)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(importPlan.previewRows.take(25)) { row ->
                            val (badgeBg, badgeFg, badgeText) = when (row.action) {
                                TransportPreviewAction.CREATE -> Triple(EmeraldPresentContainer, EmeraldPresent, "नया")
                                TransportPreviewAction.UPDATE -> Triple(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.primary,
                                    "अपडेट"
                                )
                                TransportPreviewAction.SKIP -> Triple(CrimsonAbsentContainer, CrimsonAbsent, "छोड़ा")
                            }
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "Row ${row.rowNumber}: ${row.title}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = row.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (row.diffs.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    row.diffs.forEach { d ->
                                                        Text(
                                                            text = "${d.fieldLabel}: ${d.oldValue} → ${d.newValue}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (row.note.isNotBlank()) {
                                            Text(
                                                text = row.note,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeFg
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Persistent Import & Mapping Change History (Immutable Audit Trail)
                if (transportAuditHistory.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transport_import_history_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "इम्पोर्ट एवं मैपिंग इतिहास (${transportAuditHistory.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                transportAuditHistory.forEachIndexed { idx, log ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${AuditLogAction.safeValueOf(log.action).hindiLabel} • ${log.targetName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = log.details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${log.actorName} • ${IstDateTimeHelper.formatTimestampIst(log.timestampMillis)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (idx < transportAuditHistory.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransportColumnMappingCard(
    headers: List<String>,
    datasetType: TransportImportDatasetType,
    columnMapping: Map<Int, TransportImportField>,
    onChangeMapping: (Int, TransportImportField?) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "3. कॉलम मैपिंग जाँचें (${columnMapping.size}/${headers.size} मैप्ड)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            headers.forEachIndexed { idx, header ->
                var expanded by remember(idx, datasetType) { mutableStateOf(false) }
                val mappedField = columnMapping[idx]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = header,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    Box {
                        OutlinedButton(
                            onClick = { expanded = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = mappedField?.englishLabel ?: "Skip / अनदेखा",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Skip / अनदेखा करें") },
                                onClick = {
                                    onChangeMapping(idx, null)
                                    expanded = false
                                }
                            )
                            datasetType.fields.forEach { field ->
                                DropdownMenuItem(
                                    text = { Text(field.displayLabel) },
                                    onClick = {
                                        onChangeMapping(idx, field)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                if (idx < headers.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
            }
        }
    }
}

@Composable
private fun TransportPlanSummaryAndActionCard(
    plan: TransportImportPlan,
    isImporting: Boolean,
    onDownloadWarningsCsv: () -> Unit,
    onConfirmImport: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("transport_import_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "4. सत्यापन सारांश व सुरक्षित इम्पोर्ट (Validation & Sync)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryMiniStat("नए रूट", "${plan.routesToCreate.size}", EmeraldPresent, Modifier.weight(1f))
                SummaryMiniStat("अपडेट रूट", "${plan.routesToUpdate.size}", RoyalIndigo, Modifier.weight(1f))
                SummaryMiniStat("स्टाफ", "${plan.staffToUpsert.size}", SaffronGold, Modifier.weight(1f))
                SummaryMiniStat("विद्यार्थी", "${plan.studentAllocations.size}", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
            }

            if (plan.warnings.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SaffronContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = SaffronGold, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${plan.warnings.size} चेतावनियाँ / छोड़ी गई पंक्तियाँ (${plan.skippedRowCount} skipped)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = SaffronGold
                            )
                        }
                        plan.warnings.take(5).forEach { w ->
                            Text(text = "• $w", style = MaterialTheme.typography.bodySmall)
                        }
                        if (plan.warnings.size > 5) {
                            Text(
                                text = "+ ${plan.warnings.size - 5} और चेतावनियाँ...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = onDownloadWarningsCsv,
                            modifier = Modifier.testTag("transport_download_warnings_csv_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("त्रुटि / चेतावनी CSV डाउनलोड करें")
                        }
                    }
                }
            }

            Button(
                onClick = onConfirmImport,
                enabled = !isImporting && plan.totalActionableCount > 0,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("transport_confirm_import_button")
            ) {
                if (isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Firestore में सेव हो रहा है...")
                } else {
                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Firestore में इम्पोर्ट करें (${plan.totalActionableCount} रिकॉर्ड)")
                }
            }
        }
    }
}

@Composable
private fun SummaryMiniStat(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
