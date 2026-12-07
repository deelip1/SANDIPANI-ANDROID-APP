package com.example.ui.screens.pratibha

import android.Manifest
import android.content.Context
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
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
import com.example.data.model.PratibhaParvExam
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.formatPratibhaNumber
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoContainer
import com.example.ui.theme.SaffronGold
import com.example.util.PratibhaPaperAiUiState
import com.example.util.PratibhaParvPaperAiAnalyzer
import java.io.File

/**
 * Interactive Camera & Photo Picker AI Scanner Dialog for Pratibha Parv Exam Papers.
 *
 * Allows teachers/principals to capture multi-page photos of Government MP Board / RSK MP / NCERT
 * Class 6–8 (and 3–8) examination papers, run Gemini Vision structured analysis via Firebase AI Logic,
 * review/edit every extracted question & Learning Outcome (Hindi + English), and auto-fill the
 * Pratibha Parv paper and LO Master in one tap.
 */
@Composable
fun PratibhaParvAiPaperScannerDialog(
    exam: PratibhaParvExam,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    aiScanState: PratibhaPaperAiUiState,
    onAnalyzePhotos: (List<Uri>) -> Unit,
    onApplyAnalysis: (
        selectedQuestions: List<PratibhaParvQuestionItem>,
        saveLosToMaster: Boolean,
        applyQuestionsToPaper: Boolean
    ) -> Unit,
    onResetScan: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val capturedUris = remember { mutableStateListOf<Uri>() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var cameraPermissionMessage by remember { mutableStateOf<String?>(null) }

    // Editable review state synced whenever AI returns Success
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
                .heightIn(max = 760.dp),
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
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.padding(8.dp).size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                "AI प्रश्नपत्र स्कैनर (MP Board / NCERT)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RoyalIndigo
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = RoyalIndigo,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                "MP Board / NCERT पेपर का AI विश्लेषण चल रहा है...",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RoyalIndigo
                            )
                            Text(
                                aiScanState.statusHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "कृपया प्रतीक्षा करें — AI हर प्रश्न, अंक और आधिकारिक NCERT Learning Outcome (हिंदी व English विवरण) निकाल रहा है।",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(onClick = onResetScan) {
                                Text("विश्लेषण रद्द करें")
                            }
                        }
                    }

                    is PratibhaPaperAiUiState.Success -> {
                        val result = aiScanState.result
                        val selectedList = editableQuestions.filterNot { it.questionNumber in excludedQuestionNumbers }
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
                                                "विश्लेषण सफल: ${editableQuestions.size} प्रश्न • ${formatPratibhaNumber(selectedList.sumOf { it.maxMarks })} अंक • $distinctLoCount अद्वितीय LO",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldPresent
                                            )
                                        }
                                        Text(
                                            "पहचाना गया पेपर: कक्षा ${result.detectedClass} • ${result.detectedSubject}",
                                            style = MaterialTheme.typography.labelMedium,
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
                                                    "$distinctLoCount अद्वितीय NCERT LO (हिंदी + English विवरण सहित)",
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
                                                Text(
                                                    q.questionText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                            if (q.chapterOrTopic.isNotBlank()) {
                                                Text(
                                                    "अध्याय/विषय: ${q.chapterOrTopic}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = RoyalIndigo
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = EmeraldPresent.copy(alpha = 0.09f)
                                            ) {
                                                Column(modifier = Modifier.fillMaxWidth().padding(6.dp)) {
                                                    Text(
                                                        "LO: ${q.loCode.ifBlank { "—" }}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = EmeraldPresent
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
                                enabled = !isBusy
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("पुनः स्कैन")
                            }
                            Button(
                                onClick = {
                                    onApplyAnalysis(selectedList, saveLosToMaster, applyQuestionsToPaper)
                                },
                                enabled = !isBusy && selectedList.isNotEmpty() && (applyQuestionsToPaper || saveLosToMaster),
                                modifier = Modifier.weight(1f).testTag("pratibha_ai_apply_btn")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("स्वतः भरें एवं सहेजें (${selectedList.size})")
                            }
                        }
                    }

                    else -> {
                        // Idle or Error state: Capture / Pick photos and start AI analysis
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                "MP Board / NCERT (कक्षा 6–8 व 3–8) परीक्षा प्रश्नपत्र की स्पष्ट फोटो खींचें या गैलरी से चुनें। Gemini AI सभी प्रश्न, उनके पूर्णांक, अध्याय और आधिकारिक NCERT Learning Outcomes (हिंदी व English विवरण) स्वतः भर देगा।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (aiScanState is PratibhaPaperAiUiState.Error) {
                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = CrimsonAbsent.copy(alpha = 0.10f)),
                                    border = BorderStroke(1.dp, CrimsonAbsent.copy(alpha = 0.4f))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(20.dp))
                                        Text(
                                            aiScanState.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CrimsonAbsent
                                        )
                                    }
                                }
                            }

                            if (!cameraPermissionMessage.isNullOrBlank()) {
                                Text(
                                    cameraPermissionMessage!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonAbsent
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) launchCameraCapture()
                                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    },
                                    modifier = Modifier.weight(1f).testTag("pratibha_ai_camera_btn")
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
                                    modifier = Modifier.weight(1f).testTag("pratibha_ai_gallery_btn")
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
                                                    .size(28.dp)
                                                    .padding(2.dp)
                                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "पृष्ठ हटाएँ",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = RoyalIndigoContainer.copy(alpha = 0.30f),
                                    border = BorderStroke(1.dp, RoyalIndigo.copy(alpha = 0.25f))
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            "सुझाव (बेहतर AI परिणाम के लिए):",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = RoyalIndigo
                                        )
                                        Text(
                                            "• एक से अधिक पेज वाले प्रश्नपत्र के सभी पृष्ठ क्रम से खींचें (अधिकतम 8 पृष्ठ)।\n• पेपर को समतल रखकर अच्छी रोशनी में सीधी फोटो लें।",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = { onAnalyzePhotos(capturedUris.toList()) },
                                enabled = capturedUris.isNotEmpty() && !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("pratibha_ai_analyze_btn")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("AI से प्रश्न व LO का स्वतः विश्लेषण करें")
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
