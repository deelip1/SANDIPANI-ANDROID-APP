package com.example.ui.screens.pratibha

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.auth.AiDiagnosticCode
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvLearningOutcome
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.formatPratibhaNumber
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronGold
import com.example.util.ExternalUrlGuard
import com.example.util.PratibhaPaperAiUiState
import com.example.util.PratibhaParvBlueprintImporter
import com.example.util.PratibhaParvLoCatalog
import com.example.util.PratibhaParvPaperAiAnalyzer
import java.io.File

/**
 * 4-Mode Zero-Cost Question & LO Pipeline Scanner Dialog for Pratibha Parv (MP Board / NCERT):
 * - Mode A (Default): Free On-Device ML Kit OCR (Devanagari + Latin) — zero API credits, images stay local.
 * - Mode B: Local NCERT / MP Board LO Master Library + Offline Auto-Match + Admin CSV/JSON Import.
 * - Mode C: Free Gemini Chat JSON/CSV Paste or File Upload with copyable extraction prompt.
 * - Mode D: Optional Firebase AI Logic Cloud Photo Scan (graceful non-looping fallback on quota/credit/App Check).
 */
@Composable
fun PratibhaParvAiPaperScannerDialog(
    exam: PratibhaParvExam,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    aiScanState: PratibhaPaperAiUiState,
    schoolLos: List<PratibhaParvLearningOutcome> = emptyList(),
    onRunOnDeviceOcr: (List<Uri>) -> Unit = {},
    onAnalyzePhotos: (List<Uri>) -> Unit,
    onApplyAnalysis: (
        selectedQuestions: List<PratibhaParvQuestionItem>,
        saveLosToMaster: Boolean,
        applyQuestionsToPaper: Boolean
    ) -> Unit,
    onResetScan: () -> Unit,
    onDismiss: () -> Unit,
    onOpenImportFromSection: () -> Unit = {},
    onOpenManualEditor: () -> Unit = {},
    onImportBlueprintFile: (rawContent: String, expectedClass: String, expectedSubject: String, fileName: String) -> Unit = { _, _, _, _ -> },
    onImportLoMasterFile: (rawContent: String, defaultClass: String, defaultSubject: String) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    var selectedMode by remember { mutableStateOf(ScannerPipelineMode.OCR_LOCAL) }
    val capturedUris = remember { mutableStateListOf<Uri>() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var cameraPermissionMessage by remember { mutableStateOf<String?>(null) }
    var showAdminBillingDetails by remember { mutableStateOf(false) }

    val blueprintFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val label = uri.lastPathSegment?.substringAfterLast('/')?.take(48) ?: "Blueprint"
                onImportBlueprintFile(text, exam.className, exam.subjectName, label)
            }.onFailure {
                cameraPermissionMessage = "फ़ाइल पढ़ने में समस्या आई। कृपया मान्य CSV या JSON फ़ाइल चुनें।"
            }
        }
    }

    val loMasterFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                onImportLoMasterFile(text, exam.className, exam.subjectName)
            }.onFailure {
                cameraPermissionMessage = "LO मास्टर फ़ाइल पढ़ने में समस्या आई। कृपया मान्य CSV या JSON फ़ाइल चुनें।"
            }
        }
    }

    var editableQuestions by remember { mutableStateOf<List<PratibhaParvQuestionItem>>(emptyList()) }
    var excludedQuestionNumbers by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var applyQuestionsToPaper by remember { mutableStateOf(true) }
    var saveLosToMaster by remember { mutableStateOf(true) }
    var editingQuestion by remember { mutableStateOf<PratibhaParvQuestionItem?>(null) }

    LaunchedEffect(aiScanState) {
        if (aiScanState is PratibhaPaperAiUiState.Success) {
            editableQuestions = aiScanState.result.questions
            excludedQuestionNumbers = emptySet()
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (captured && uri != null && capturedUris.size < PratibhaParvPaperAiAnalyzer.MAX_SCAN_PAGES) {
            capturedUris.add(uri)
            cameraPermissionMessage = null
        }
    }

    fun launchCameraCapture() {
        if (capturedUris.size >= PratibhaParvPaperAiAnalyzer.MAX_SCAN_PAGES) {
            cameraPermissionMessage = "अधिकतम ${PratibhaParvPaperAiAnalyzer.MAX_SCAN_PAGES} पृष्ठ ही एक बार में स्कैन किए जा सकते हैं।"
            return
        }
        val uri = createTempPaperScanUri(context)
        if (uri != null) {
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionMessage = "कैमरा फ़ाइल तैयार करने में समस्या आई। कृपया पुनः प्रयास करें।"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraPermissionMessage = null
            launchCameraCapture()
        } else {
            cameraPermissionMessage = "कैमरा अनुमति अस्वीकृत है। आप नीचे 'गैलरी से चुनें' बटन से प्रश्नपत्र की फोटो चुन सकते हैं।"
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(PratibhaParvPaperAiAnalyzer.MAX_SCAN_PAGES)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val remaining = PratibhaParvPaperAiAnalyzer.MAX_SCAN_PAGES - capturedUris.size
            if (remaining > 0) {
                capturedUris.addAll(uris.take(remaining))
                cameraPermissionMessage = null
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (aiScanState !is PratibhaPaperAiUiState.Analyzing && !isBusy) {
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 620.dp)
                .heightIn(max = 780.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RoyalIndigoContainer.copy(alpha = 0.65f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(shape = CircleShape, color = RoyalIndigo) {
                            Icon(
                                if (selectedMode == ScannerPipelineMode.OCR_LOCAL) Icons.Default.DocumentScanner
                                else Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.padding(8.dp).size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                "प्रश्नपत्र स्कैनर एवं LO मैपर (MP Board / NCERT)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RoyalIndigo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "कक्षा ${exam.className}-${exam.section} • ${exam.subjectName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            onResetScan()
                            onDismiss()
                        },
                        enabled = aiScanState !is PratibhaPaperAiUiState.Analyzing && !isBusy,
                        modifier = Modifier.testTag("pratibha_ai_close_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "बंद करें")
                    }
                }

                if (isBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                when (aiScanState) {
                    is PratibhaPaperAiUiState.Analyzing -> {
                        val isLocalOcr = selectedMode == ScannerPipelineMode.OCR_LOCAL ||
                            aiScanState.statusHint.contains("OCR", ignoreCase = true)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = if (isLocalOcr) EmeraldPresent else RoyalIndigo,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                if (isLocalOcr) "ऑन-डिवाइस OCR चल रहा है (निःशुल्क / Local)..."
                                else "MP Board / NCERT पेपर का AI विश्लेषण चल रहा है...",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isLocalOcr) EmeraldPresent else RoyalIndigo
                            )
                            Text(
                                aiScanState.statusHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                if (isLocalOcr) {
                                    "कोई फोटो आपके मोबाइल से बाहर नहीं भेजी जा रही — 0 API क्रेडिट उपयोग।"
                                } else {
                                    "कृपया प्रतीक्षा करें — प्रश्न, अंक और NCERT Learning Outcome निकाले जा रहे हैं।"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = onResetScan,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("विश्लेषण रद्द करें")
                            }
                        }
                    }

                    is PratibhaPaperAiUiState.Success -> {
                        val result = aiScanState.result
                        val selectedList = editableQuestions.filterNot { it.questionNumber in excludedQuestionNumbers }
                        val validation = remember(selectedList) {
                            PratibhaParvBlueprintImporter.validateBlueprintSummary(selectedList, 60.0)
                        }
                        val distinctLoCount = remember(selectedList, exam.className, exam.subjectName) {
                            PratibhaParvPaperAiAnalyzer.extractDistinctLearningOutcomes(
                                questions = selectedList,
                                className = exam.className,
                                subjectName = exam.subjectName
                            ).size
                        }

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = EmeraldPresent.copy(alpha = 0.10f)),
                                    border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.35f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(18.dp))
                                            Text(
                                                "प्रीव्यू तैयार: ${editableQuestions.size} प्रश्न • ${formatPratibhaNumber(validation.totalMarks)} अंक • $distinctLoCount LO",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldPresent
                                            )
                                        }
                                        Text(
                                            "स्रोत: ${result.modelUsed} | कक्षा ${result.detectedClass} • ${result.detectedSubject}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (result.analysisSummaryHi.isNotBlank()) {
                                            Text(
                                                result.analysisSummaryHi,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            if (validation.hasMarksMismatch || validation.missingLoCount > 0) {
                                item {
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = SaffronGold.copy(alpha = 0.14f)),
                                        border = BorderStroke(1.dp, SaffronGold.copy(alpha = 0.45f))
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = SaffronGold, modifier = Modifier.size(18.dp))
                                                Text(
                                                    "सेव करने से पहले जाँचें:",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (validation.hasMarksMismatch) {
                                                Text(
                                                    "• कुल पूर्णांक ${formatPratibhaNumber(validation.totalMarks)} है (प्रतिभा पर्व मानक: 60 अंक)। आवश्यकता हो तो प्रश्न के अंक संपादित करें।",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                            if (validation.missingLoCount > 0) {
                                                Text(
                                                    "• ${validation.missingLoCount} प्रश्नों में अभी LO कोड खाली है।",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                                OutlinedButton(
                                                    onClick = {
                                                        editableQuestions = PratibhaParvLoCatalog.autoSuggestLosForQuestions(
                                                            questions = editableQuestions,
                                                            className = exam.className,
                                                            subjectName = exam.subjectName,
                                                            schoolLos = schoolLos
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .testTag("pp_auto_suggest_los_offline_btn")
                                                ) {
                                                    Icon(Icons.Default.TipsAndUpdates, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("LO स्वतः सुझाएँ (Offline / 0 क्रेडिट)")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    if (isPrincipalOrAdmin) "परीक्षा प्रश्नपत्र व LO स्वतः भरें"
                                                    else "मेरे ड्राफ्ट पत्रक में प्रश्न व LO स्वतः भरें",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    "मौजूदा दर्ज विद्यार्थी अंक सुरक्षित रहेंगे।",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Switch(checked = applyQuestionsToPaper, onCheckedChange = { applyQuestionsToPaper = it })
                                        }
                                        HorizontalDivider()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "अधिगम प्रतिफल (LO) मास्टर में सहेजें",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    "$distinctLoCount अद्वितीय LO (pratibha_parv_los में बैच सेव)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Switch(checked = saveLosToMaster, onCheckedChange = { saveLosToMaster = it })
                                        }
                                    }
                                }
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "चयनित प्रश्न: ${selectedList.size}/${editableQuestions.size}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = RoyalIndigo
                                    )
                                    TextButton(onClick = {
                                        excludedQuestionNumbers = if (excludedQuestionNumbers.isEmpty()) {
                                            editableQuestions.map { it.questionNumber }.toSet()
                                        } else {
                                            emptySet()
                                        }
                                    }) {
                                        Text(if (excludedQuestionNumbers.isEmpty()) "सभी हटाएँ" else "सभी चुनें")
                                    }
                                }
                            }

                            itemsIndexed(editableQuestions, key = { _, q -> q.questionNumber }) { _, q ->
                                val included = q.questionNumber !in excludedQuestionNumbers
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (included) RoyalIndigo.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    color = if (included) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Checkbox(
                                            checked = included,
                                            onCheckedChange = { checked ->
                                                excludedQuestionNumbers = if (checked) {
                                                    excludedQuestionNumbers - q.questionNumber
                                                } else {
                                                    excludedQuestionNumbers + q.questionNumber
                                                }
                                            }
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f).padding(top = 4.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = RoyalIndigo) {
                                                    Text(
                                                        "प्र. ${q.questionNumber}",
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.sp,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Text(
                                                    "${formatPratibhaNumber(q.maxMarks)} अंक",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SaffronGold
                                                )
                                                if (q.questionType.isNotBlank()) {
                                                    Text(
                                                        "• ${q.questionType}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            if (q.questionText.isNotBlank()) {
                                                Text(q.questionText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                            }
                                            if (q.chapterOrTopic.isNotBlank()) {
                                                Text("अध्याय/विषय: ${q.chapterOrTopic}", style = MaterialTheme.typography.labelSmall, color = RoyalIndigo)
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (q.loCode.isBlank()) SaffronGold.copy(alpha = 0.12f)
                                                else EmeraldPresent.copy(alpha = 0.09f)
                                            ) {
                                                Column(modifier = Modifier.fillMaxWidth().padding(6.dp)) {
                                                    Text(
                                                        "LO: ${q.loCode.ifBlank { "चयन बाकी (संपादित करें)" }}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (q.loCode.isBlank()) SaffronGold else EmeraldPresent
                                                    )
                                                    if (q.loDescriptionHi.isNotBlank()) {
                                                        Text(q.loDescriptionHi, style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    if (q.loDescriptionEn.isNotBlank()) {
                                                        Text(
                                                            q.loDescriptionEn,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        IconButton(onClick = { editingQuestion = q }) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "प्रश्न व LO संपादित करें",
                                                tint = RoyalIndigo,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onResetScan,
                                enabled = !isBusy,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("पुनः स्कैन")
                            }
                            Button(
                                onClick = { onApplyAnalysis(selectedList, saveLosToMaster, applyQuestionsToPaper) },
                                enabled = !isBusy && selectedList.isNotEmpty() && (applyQuestionsToPaper || saveLosToMaster),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("pratibha_ai_apply_btn")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("प्रश्न एवं LO सहेजें (${selectedList.size})")
                            }
                        }
                    }

                    else -> {
                        // 4-mode selector bar
                        ScannerModeSelectorRow(
                            selectedMode = selectedMode,
                            onSelectMode = { mode ->
                                selectedMode = mode
                                if (aiScanState is PratibhaPaperAiUiState.Error) {
                                    onResetScan()
                                }
                            }
                        )
                        HorizontalDivider()

                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Persistent Privacy Shield banner
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldPresent.copy(alpha = 0.09f),
                                border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Security, contentDescription = "Privacy Shield Active", tint = EmeraldPresent, modifier = Modifier.size(18.dp))
                                    Text(
                                        if (selectedMode == ScannerPipelineMode.OCR_LOCAL) {
                                            "Privacy Shield Active • ऑन-डिवाइस OCR आपकी फोटो को केवल मोबाइल पर ही प्रोसेस करता है — कोई फोटो बाहर नहीं भेजी जाती।"
                                        } else {
                                            "Privacy Shield Active • कृपया केवल प्रश्नपत्र की फोटो चुनें — छात्र का नाम, रोल नं. या उत्तर पुस्तिका अपलोड न करें।"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = EmeraldPresent
                                    )
                                }
                            }

                            if (aiScanState is PratibhaPaperAiUiState.Error) {
                                val diagCode = aiScanState.diagnosticCode
                                val isCreditsDepleted = diagCode == AiDiagnosticCode.ERR_AI_CREDITS_DEPLETED
                                val isRateLimit = diagCode == AiDiagnosticCode.ERR_AI_RATE_LIMIT
                                val isAppCheckErr = diagCode == AiDiagnosticCode.ERR_APPCHECK_CLOCK_SKEW ||
                                    diagCode == AiDiagnosticCode.ERR_APPCHECK_TOKEN_EXPIRED ||
                                    diagCode == AiDiagnosticCode.ERR_APPCHECK_UNREGISTERED_APK
                                val isQuotaCreditOrAppCheck = isCreditsDepleted || isRateLimit || isAppCheckErr
                                val errorAccent = if (isQuotaCreditOrAppCheck) SaffronGold else CrimsonAbsent
                                val errorTextColor = if (isQuotaCreditOrAppCheck) MaterialTheme.colorScheme.onSurface else CrimsonAbsent

                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = errorAccent.copy(alpha = 0.12f)),
                                    border = BorderStroke(1.dp, errorAccent.copy(alpha = 0.45f))
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = errorAccent, modifier = Modifier.size(20.dp))
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    when {
                                                        isCreditsDepleted -> "AI क्रेडिट समाप्त • निःशुल्क विकल्प चुनें"
                                                        isRateLimit -> "AI उपयोग सीमा (Rate Limit) • निःशुल्क विकल्प चुनें"
                                                        isAppCheckErr -> "सुरक्षा सत्यापन त्रुटि • निःशुल्क विकल्प चुनें"
                                                        else -> "स्कैन त्रुटि"
                                                    },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = errorTextColor
                                                )
                                                Text(
                                                    if (isCreditsDepleted || isRateLimit) diagCode.userGuidanceHi else aiScanState.message,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = errorTextColor
                                                )
                                                if (diagCode != null && (isPrincipalOrAdmin || (!isCreditsDepleted && !isRateLimit))) {
                                                    Text(
                                                        "कोड: ${diagCode.code}" + if (!aiScanState.autoTimeEnabled) " • Automatic Date & Time बंद है" else "",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }

                                        // Admin-only collapsible billing details (hidden from regular teachers)
                                        if ((isCreditsDepleted || isRateLimit) && isPrincipalOrAdmin) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                            ) {
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    TextButton(
                                                        onClick = { showAdminBillingDetails = !showAdminBillingDetails },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 48.dp)
                                                            .testTag("pratibha_ai_admin_billing_toggle")
                                                    ) {
                                                        Text(
                                                            "Admin Billing Details (${diagCode.code})",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Icon(
                                                            if (showAdminBillingDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                            contentDescription = "विवरण दिखाएँ या छुपाएँ"
                                                        )
                                                    }
                                                    if (showAdminBillingDetails) {
                                                        Column(
                                                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Text(
                                                                "App Check सत्यापन सफल रहा। क्लाउड AI प्रीपेड क्रेडिट समाप्त होने से अनुरोध रोका गया है। नीचे से तुरंत निःशुल्क मोड उपयोग करें या बिलिंग देखें:",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                                val projectsUrl = "https://aistudio.google.com/projects"
                                                                val billingUrl = "https://aistudio.google.com/billing"
                                                                OutlinedButton(
                                                                    onClick = {
                                                                        if (ExternalUrlGuard.isSafeHttpsUrl(projectsUrl)) {
                                                                            runCatching {
                                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(projectsUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                                                            }
                                                                        }
                                                                    },
                                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                                ) {
                                                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                                                    Spacer(Modifier.width(4.dp))
                                                                    Text("Projects", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                                                }
                                                                Button(
                                                                    onClick = {
                                                                        if (ExternalUrlGuard.isSafeHttpsUrl(billingUrl)) {
                                                                            runCatching {
                                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(billingUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                                                            }
                                                                        }
                                                                    },
                                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                                                ) {
                                                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                                                    Spacer(Modifier.width(4.dp))
                                                                    Text("Billing", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // 4 One-Tap Free Fallbacks preserving selected photos
                                        if (isQuotaCreditOrAppCheck) {
                                            Button(
                                                onClick = {
                                                    selectedMode = ScannerPipelineMode.OCR_LOCAL
                                                    if (capturedUris.isNotEmpty()) {
                                                        onRunOnDeviceOcr(capturedUris.toList())
                                                    } else {
                                                        onResetScan()
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("pratibha_fallback_ocr_btn")
                                            ) {
                                                Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    if (capturedUris.isNotEmpty()) "ऑन-डिवाइस OCR से स्कैन करें (${capturedUris.size} पृष्ठ)"
                                                    else "ऑन-डिवाइस OCR से स्कैन करें (निःशुल्क)",
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    onResetScan()
                                                    onOpenImportFromSection()
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("pratibha_ai_fallback_copy_section_btn")
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("अन्य सेक्शन से प्रश्न/LO कॉपी करें", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        onResetScan()
                                                        selectedMode = ScannerPipelineMode.PASTE_IMPORT
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("pratibha_fallback_paste_btn"),
                                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                                ) {
                                                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("JSON/CSV पेस्ट", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        onResetScan()
                                                        onOpenManualEditor()
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("pratibha_ai_manual_fallback_btn"),
                                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("मैन्युअल जोड़ें", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        } else if (capturedUris.isNotEmpty() && !isCreditsDepleted) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (selectedMode == ScannerPipelineMode.OCR_LOCAL) {
                                                        onRunOnDeviceOcr(capturedUris.toList())
                                                    } else {
                                                        onAnalyzePhotos(capturedUris.toList())
                                                    }
                                                },
                                                enabled = !isBusy,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("pratibha_ai_retry_btn")
                                            ) {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("पुनः प्रयास करें (${capturedUris.size} पृष्ठ सुरक्षित)")
                                            }
                                        }
                                    }
                                }
                            }

                            if (!cameraPermissionMessage.isNullOrBlank()) {
                                Text(cameraPermissionMessage!!, style = MaterialTheme.typography.labelSmall, color = CrimsonAbsent)
                            }

                            when (selectedMode) {
                                ScannerPipelineMode.OCR_LOCAL, ScannerPipelineMode.CLOUD_AI -> {
                                    val isOcrMode = selectedMode == ScannerPipelineMode.OCR_LOCAL
                                    Text(
                                        if (isOcrMode) {
                                            "ऑन-डिवाइस OCR मुद्रित (printed) प्रश्नपत्र पर सबसे अच्छा काम करता है — सेव करने से पहले प्रश्नों की जांच करें। यह 100% निःशुल्क है (0 API क्रेडिट) और हिंदी + अंग्रेज़ी दोनों पढ़ता है।"
                                        } else {
                                            "वैकल्पिक क्लाउड AI स्कैन (Firebase AI Logic)। यदि क्रेडिट समाप्त हों तो ऊपर 'ऑन-डिवाइस OCR' या 'JSON/CSV पेस्ट' मोड निःशुल्क उपयोग करें।"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = {
                                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                                if (granted) launchCameraCapture()
                                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pratibha_ai_camera_btn")
                                        ) {
                                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("फोटो खींचें")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pratibha_ai_gallery_btn")
                                        ) {
                                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("गैलरी से चुनें")
                                        }
                                    }

                                    if (capturedUris.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "चयनित प्रश्नपत्र पृष्ठ (${capturedUris.size}/${PratibhaParvPaperAiAnalyzer.MAX_SCAN_PAGES})",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = RoyalIndigo
                                            )
                                            TextButton(onClick = { capturedUris.clear() }) {
                                                Text("सभी हटाएँ", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            itemsIndexed(capturedUris) { idx, uri ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 92.dp, height = 122.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                                ) {
                                                    AsyncImage(
                                                        model = uri,
                                                        contentDescription = "प्रश्नपत्र पृष्ठ ${idx + 1}",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(bottomEnd = 8.dp),
                                                        color = Color.Black.copy(alpha = 0.65f),
                                                        modifier = Modifier.align(Alignment.TopStart)
                                                    ) {
                                                        Text(
                                                            "पृष्ठ ${idx + 1}",
                                                            color = Color.White,
                                                            fontSize = 10.sp,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { capturedUris.removeAt(idx) },
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(2.dp)
                                                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Close,
                                                            contentDescription = "पृष्ठ हटाएँ",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            if (isOcrMode) onRunOnDeviceOcr(capturedUris.toList())
                                            else onAnalyzePhotos(capturedUris.toList())
                                        },
                                        enabled = capturedUris.isNotEmpty() && !isBusy,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag(if (isOcrMode) "pratibha_run_ocr_btn" else "pratibha_ai_analyze_btn")
                                    ) {
                                        Icon(
                                            if (isOcrMode) Icons.Default.DocumentScanner else Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (isOcrMode) "ऑन-डिवाइस OCR से स्कैन करें (निःशुल्क)"
                                            else "वैकल्पिक क्लाउड AI से स्कैन करें"
                                        )
                                    }

                                    // Quick link to copy from another section right below
                                    OutlinedButton(
                                        onClick = {
                                            onResetScan()
                                            onOpenImportFromSection()
                                        },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("अन्य सेक्शन से प्रश्न/LO कॉपी करें (तुरंत)")
                                    }
                                }

                                ScannerPipelineMode.LO_LIBRARY -> {
                                    ScannerLoLibraryPanel(
                                        className = exam.className,
                                        subjectName = exam.subjectName,
                                        schoolLos = schoolLos,
                                        isPrincipalOrAdmin = isPrincipalOrAdmin,
                                        isBusy = isBusy,
                                        onRequestImportLoMaster = {
                                            loMasterFileLauncher.launch(
                                                arrayOf("text/csv", "text/comma-separated-values", "application/json", "text/plain")
                                            )
                                        },
                                        onOpenManualEditor = {
                                            onResetScan()
                                            onOpenManualEditor()
                                        }
                                    )
                                }

                                ScannerPipelineMode.PASTE_IMPORT -> {
                                    ScannerPasteImportPanel(
                                        className = exam.className,
                                        subjectName = exam.subjectName,
                                        isBusy = isBusy,
                                        onParsePastedContent = { pasted ->
                                            onImportBlueprintFile(pasted, exam.className, exam.subjectName, "Gemini Chat Paste")
                                        },
                                        onUploadFileClick = {
                                            blueprintFileLauncher.launch(
                                                arrayOf("text/csv", "text/comma-separated-values", "application/json", "text/plain")
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingQuestion?.let { currentQ ->
        var marksTxt by remember(currentQ) { mutableStateOf(formatPratibhaNumber(currentQ.maxMarks)) }
        var qText by remember(currentQ) { mutableStateOf(currentQ.questionText) }
        var chapterTxt by remember(currentQ) { mutableStateOf(currentQ.chapterOrTopic) }
        var loCodeTxt by remember(currentQ) { mutableStateOf(currentQ.loCode) }
        var loHiTxt by remember(currentQ) { mutableStateOf(currentQ.loDescriptionHi) }
        var loEnTxt by remember(currentQ) { mutableStateOf(currentQ.loDescriptionEn) }

        AlertDialog(
            onDismissRequest = { editingQuestion = null },
            title = { Text("प्रश्न ${currentQ.questionNumber} एवं LO संपादन", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = marksTxt,
                            onValueChange = { marksTxt = it },
                            label = { Text("अंक") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(0.4f)
                        )
                        OutlinedTextField(
                            value = loCodeTxt,
                            onValueChange = { loCodeTxt = it },
                            label = { Text("NCERT LO कोड") },
                            singleLine = true,
                            modifier = Modifier.weight(0.6f)
                        )
                    }
                    ScannerLoPickerDropdown(
                        className = exam.className,
                        subjectName = exam.subjectName,
                        schoolLos = schoolLos,
                        onPick = { picked ->
                            loCodeTxt = picked.loCode
                            loHiTxt = picked.descriptionHi
                            loEnTxt = picked.descriptionEn
                        }
                    )
                    OutlinedTextField(
                        value = qText,
                        onValueChange = { qText = it },
                        label = { Text("प्रश्न विवरण") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = chapterTxt,
                        onValueChange = { chapterTxt = it },
                        label = { Text("NCERT अध्याय / विषय") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = loHiTxt,
                        onValueChange = { loHiTxt = it },
                        label = { Text("LO विवरण (हिंदी)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = loEnTxt,
                        onValueChange = { loEnTxt = it },
                        label = { Text("LO Description (English)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updated = currentQ.copy(
                        maxMarks = marksTxt.toDoubleOrNull()?.coerceIn(0.5, 50.0) ?: currentQ.maxMarks,
                        questionText = qText.trim(),
                        chapterOrTopic = chapterTxt.trim(),
                        loCode = PratibhaParvPaperAiAnalyzer.normalizeLoCode(loCodeTxt),
                        loDescriptionHi = loHiTxt.trim(),
                        loDescriptionEn = loEnTxt.trim()
                    )
                    editableQuestions = editableQuestions.map {
                        if (it.questionNumber == currentQ.questionNumber) updated else it
                    }
                    editingQuestion = null
                }) { Text("अपडेट करें") }
            },
            dismissButton = {
                TextButton(onClick = { editingQuestion = null }) { Text("रद्द करें") }
            }
        )
    }
}

private fun createTempPaperScanUri(context: Context): Uri? {
    return runCatching {
        val dir = File(context.cacheDir, "camera_scans").apply { mkdirs() }
        val file = File(dir, "pratibha_paper_${System.currentTimeMillis()}.jpg")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}
