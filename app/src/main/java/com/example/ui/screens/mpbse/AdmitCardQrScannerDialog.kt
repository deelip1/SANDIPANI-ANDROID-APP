package com.example.ui.screens.mpbse

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Base64
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.AttendanceRecord
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.ExamTermType
import com.example.data.model.Student
import com.example.data.model.StudentExamAdmitCardRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamSchedule
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.AdmitCardQrVerificationEngine
import com.example.util.AdmitCardQrVerificationEngine.AdmitCardVerificationResult
import com.example.util.AdmitCardQrVerificationEngine.AdmitCardVerificationStatus
import com.example.util.IstDateTimeHelper
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

private data class GateCheckInEntry(
    val studentId: String,
    val studentName: String,
    val examRollNo: String,
    val classSection: String,
    val roomSeat: String,
    val subjectPaper: String,
    val scannedAt: String,
    val status: AdmitCardVerificationStatus
)

/**
 * Full-screen Teacher / Invigilator Exam Room Entry QR Scanner Dialog.
 *
 * Uses on-device CameraX + ML Kit Barcode Scanning to instantly verify Student Admit Card
 * QR codes (`SVBP-ADMIT|...`), check 75% attendance / Principal hold status, validate assigned
 * exam room & seat, confirm the student's scheduled subject on the exam date, and track
 * real-time room gate check-ins.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdmitCardQrScannerDialog(
    initialTerm: ExamTermType,
    academicSession: String,
    students: List<Student>,
    admitCards: List<StudentExamAdmitCardRecord>,
    studentStreams: List<StudentStreamAssignment>,
    schedules: List<TermExamSchedule>,
    attendanceRecords: List<AttendanceRecord>,
    admitPolicy: ExamAdmitCardPolicy,
    holidayDatesIso: Set<String> = emptySet(),
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var selectedTerm by remember { mutableStateOf(initialTerm) }
    var selectedRoomGate by remember { mutableStateOf("ALL") }
    var selectedExamDateIso by remember { mutableStateOf("ALL") }
    var torchEnabled by remember { mutableStateOf(false) }
    var isScanningPaused by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var showCheckInLog by remember { mutableStateOf(false) }
    var manualQuery by remember { mutableStateOf("") }

    var latestResult by remember { mutableStateOf<AdmitCardVerificationResult?>(null) }
    var lastScannedRaw by remember { mutableStateOf("") }
    var lastScannedAtMs by remember { mutableLongStateOf(0L) }
    var sessionLog by remember { mutableStateOf<List<GateCheckInEntry>>(emptyList()) }
    var checkedInStudentIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { toneGenerator?.release() }
        }
    }

    val availableRooms = remember(admitCards, selectedTerm) {
        admitCards
            .filter { it.termEnum == selectedTerm && it.roomNo.isNotBlank() }
            .map { it.roomNo.trim() }
            .distinct()
            .sorted()
    }

    val availableDates = remember(schedules, selectedTerm) {
        schedules
            .filter { it.termEnum == selectedTerm && it.examDateIso.isNotBlank() }
            .map { it.examDateIso.trim() }
            .distinct()
            .sorted()
    }

    // Auto-select today's date if it matches one of the active exam dates
    LaunchedEffect(availableDates) {
        val todayIso = IstDateTimeHelper.todayIsoIst()
        if (selectedExamDateIso != "ALL" && selectedExamDateIso !in availableDates) {
            selectedExamDateIso = "ALL"
        } else if (selectedExamDateIso == "ALL" && todayIso in availableDates) {
            selectedExamDateIso = todayIso
        }
    }

    fun processScannedPayload(raw: String, fromManual: Boolean = false) {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return
        val nowMs = System.currentTimeMillis()
        if (!fromManual && cleaned == lastScannedRaw && (nowMs - lastScannedAtMs) < 1800L) {
            return
        }
        lastScannedRaw = cleaned
        lastScannedAtMs = nowMs

        val timeDisplay = IstDateTimeHelper.formatTime12HrIst(nowMs)
        val result = AdmitCardQrVerificationEngine.verifyScannedAdmitCard(
            rawPayload = cleaned,
            selectedTerm = selectedTerm,
            expectedRoomNo = selectedRoomGate,
            examDateIso = selectedExamDateIso,
            students = students,
            admitCards = admitCards,
            studentStreams = studentStreams,
            schedules = schedules,
            attendanceRecords = attendanceRecords,
            admitPolicy = admitPolicy,
            academicSession = academicSession,
            alreadyCheckedInStudentIds = checkedInStudentIds,
            scannedAtDisplay = timeDisplay,
            holidayDatesIso = holidayDatesIso
        )

        latestResult = result
        isScanningPaused = true

        // Instant sensory feedback for invigilators at busy room doors
        if (result.status.isEntryAllowed) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 160) }
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_NACK, 260) }
        }

        val card = result.cardData
        if (card != null) {
            val roomSeat = buildString {
                append(card.record.roomNo.ifBlank { "कक्ष -" })
                if (card.record.seatNo > 0) append(" / S${card.record.seatNo}")
            }
            val entry = GateCheckInEntry(
                studentId = card.student.id,
                studentName = card.student.name,
                examRollNo = card.record.examRollNo.ifBlank { card.student.rollNo },
                classSection = "${card.student.className}-${card.student.section}",
                roomSeat = roomSeat,
                subjectPaper = result.matchingDatePaper?.subjectName ?: card.streamDisplay,
                scannedAt = timeDisplay,
                status = result.status
            )
            sessionLog = (listOf(entry) + sessionLog).take(60)
            if (result.status == AdmitCardVerificationStatus.VERIFIED_ENTRY_ALLOWED) {
                checkedInStudentIds = checkedInStudentIds + card.student.id
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("admit_card_qr_scanner_screen"),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                "प्रवेश पत्र QR सत्यापन (Exam Gate)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${selectedTerm.hindiLabel} • सत्यापित: ${checkedInStudentIds.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("admit_qr_scanner_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "बंद करें")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showManualDialog = true },
                            modifier = Modifier.testTag("admit_qr_manual_lookup_btn")
                        ) {
                            Icon(Icons.Default.Keyboard, contentDescription = "मैनुअल रोल नंबर जांच")
                        }
                        IconButton(
                            onClick = { showCheckInLog = !showCheckInLog },
                            modifier = Modifier.testTag("admit_qr_log_toggle_btn")
                        ) {
                            Icon(Icons.Default.History, contentDescription = "चेक-इन लॉग")
                        }
                        if (hasCameraPermission) {
                            IconButton(
                                onClick = { torchEnabled = !torchEnabled },
                                modifier = Modifier.testTag("admit_qr_torch_btn")
                            ) {
                                Icon(
                                    if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                    contentDescription = if (torchEnabled) "टॉर्च बंद करें" else "टॉर्च चालू करें"
                                )
                            }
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
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // 1. Compact Gate Configuration Strip (Term, Room Gate, Exam Date)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ExamTermType.entries) { term ->
                                FilterChip(
                                    selected = selectedTerm == term,
                                    onClick = { selectedTerm = term },
                                    label = { Text(term.hindiLabel, maxLines = 1) }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedRoomGate == "ALL",
                                    onClick = { selectedRoomGate = "ALL" },
                                    leadingIcon = {
                                        Icon(Icons.Default.MeetingRoom, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("सभी कक्ष (All Rooms)") }
                                )
                            }
                            items(availableRooms) { room ->
                                FilterChip(
                                    selected = selectedRoomGate == room,
                                    onClick = { selectedRoomGate = room },
                                    label = { Text(room) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = selectedExamDateIso == "ALL",
                                    onClick = { selectedExamDateIso = "ALL" },
                                    label = { Text("सभी तिथियाँ") }
                                )
                            }
                            items(availableDates) { dateIso ->
                                FilterChip(
                                    selected = selectedExamDateIso == dateIso,
                                    onClick = { selectedExamDateIso = dateIso },
                                    label = { Text(IstDateTimeHelper.formatDateDdMmYyyyIst(dateIso)) }
                                )
                            }
                        }
                    }
                }

                // 2. Live Camera Preview + Animated Viewfinder Overlay OR Check-in Log
                if (showCheckInLog) {
                    GateCheckInLogPanel(
                        entries = sessionLog,
                        verifiedCount = checkedInStudentIds.size,
                        onClearLog = {
                            sessionLog = emptyList()
                            checkedInStudentIds = emptySet()
                        },
                        onBackToCamera = { showCheckInLog = false },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(Color(0xFF0A101D))
                    ) {
                        if (hasCameraPermission) {
                            AdmitCardCameraPreviewSurface(
                                torchEnabled = torchEnabled,
                                isScanningActive = !isScanningPaused,
                                onQrScanned = { rawCode -> processScannedPayload(rawCode, fromManual = false) },
                                modifier = Modifier.fillMaxSize()
                            )

                            AdmitCardAnimatedViewfinderOverlay(
                                status = latestResult?.status,
                                isScanningActive = !isScanningPaused,
                                modifier = Modifier.fillMaxSize()
                            )

                            // Live Scanning Pill at top of camera viewport
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = Color(0xB80B1324),
                                border = BorderStroke(1.dp, Color(0x55FFFFFF)),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        if (isScanningPaused) Icons.Default.PauseCircle else Icons.Default.QrCodeScanner,
                                        contentDescription = null,
                                        tint = if (isScanningPaused) SaffronGold else EmeraldPresent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isScanningPaused) {
                                            "परिणाम जांचें • अगला स्कैन करने हेतु नीचे टैप करें"
                                        } else {
                                            "प्रवेश पत्र का QR कोड फ्रेम के भीतर रखें"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            // Pause / Resume Floating Action Pill
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        isScanningPaused = !isScanningPaused
                                        if (!isScanningPaused) {
                                            lastScannedRaw = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("admit_qr_pause_resume_btn"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isScanningPaused) EmeraldPresent else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (isScanningPaused) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                ) {
                                    Icon(
                                        if (isScanningPaused) Icons.Default.PlayCircle else Icons.Default.PauseCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isScanningPaused) "अगला छात्र स्कैन करें" else "स्कैन रोकें")
                                }
                                OutlinedButton(
                                    onClick = { showManualDialog = true },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xC00D1729),
                                        contentColor = Color.White
                                    ),
                                    border = BorderStroke(1.dp, Color(0x88FFFFFF))
                                ) {
                                    Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("रोल नं.")
                                }
                            }
                        } else {
                            // Camera permission rationale & manual fallback
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "प्रवेश पत्र QR स्कैन करने हेतु कैमरा अनुमति आवश्यक है",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Camera permission is required to verify student admit card QR codes at the exam room entrance.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD0D9EA),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = Modifier.testTag("admit_qr_grant_camera_btn")
                                ) {
                                    Text("कैमरा अनुमति दें (Grant Camera)")
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { showManualDialog = true },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    border = BorderStroke(1.dp, Color(0x99FFFFFF))
                                ) {
                                    Text("रोल नंबर / समग्र ID से जांचें")
                                }
                            }
                        }
                    }

                    // 3. Instant Animated Verification Result Sheet
                    AnimatedVisibility(
                        visible = latestResult != null,
                        enter = slideInVertically(
                            initialOffsetY = { it },
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) + fadeIn(tween(220)) + expandVertically(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(180)) + shrinkVertically()
                    ) {
                        val res = latestResult
                        if (res != null) {
                            AdmitCardVerificationResultSheet(
                                result = res,
                                onNextScan = {
                                    latestResult = null
                                    lastScannedRaw = ""
                                    isScanningPaused = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("मैनुअल प्रवेश पत्र जांच (Roll No. / Samagra ID)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "यदि मुद्रित QR कोड स्पष्ट न हो, तो विद्यार्थी का परीक्षा रोल नंबर, समग्र ID या प्रवेश पत्र कोड दर्ज करें:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = manualQuery,
                        onValueChange = { manualQuery = it },
                        label = { Text("Exam Roll No. / Samagra ID / QR Text") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admit_qr_manual_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val q = manualQuery.trim()
                        showManualDialog = false
                        manualQuery = ""
                        if (q.isNotBlank()) {
                            showCheckInLog = false
                            processScannedPayload(q, fromManual = true)
                        }
                    },
                    modifier = Modifier.testTag("admit_qr_manual_verify_confirm_btn")
                ) {
                    Text("सत्यापित करें (Verify)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) { Text("रद्द करें") }
            }
        )
    }
}

@Composable
private fun AdmitCardCameraPreviewSurface(
    torchEnabled: Boolean,
    isScanningActive: Boolean,
    onQrScanned: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    val activeScanRef = remember { mutableStateOf(isScanningActive) }
    activeScanRef.value = isScanningActive

    val onQrScannedRef = remember { mutableStateOf(onQrScanned) }
    onQrScannedRef.value = onQrScanned

    LaunchedEffect(torchEnabled, boundCamera) {
        runCatching {
            boundCamera?.cameraControl?.enableTorch(torchEnabled)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraExecutor.shutdown() }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val scannerOptions = BarcodeScannerOptions.Builder()
                        .setBarcodeFormats(
                            Barcode.FORMAT_QR_CODE,
                            Barcode.FORMAT_CODE_128,
                            Barcode.FORMAT_CODE_39,
                            Barcode.FORMAT_EAN_13
                        )
                        .build()
                    val barcodeScanner = BarcodeScanning.getClient(scannerOptions)

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                        if (!activeScanRef.value) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
                        val mediaImage = imageProxy.image
                        if (mediaImage != null) {
                            val inputImage = InputImage.fromMediaImage(
                                mediaImage,
                                imageProxy.imageInfo.rotationDegrees
                            )
                            barcodeScanner.process(inputImage)
                                .addOnSuccessListener { barcodes ->
                                    val rawValue = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                    if (!rawValue.isNullOrBlank() && activeScanRef.value) {
                                        ContextCompat.getMainExecutor(ctx).execute {
                                            onQrScannedRef.value(rawValue)
                                        }
                                    }
                                }
                                .addOnCompleteListener {
                                    imageProxy.close()
                                }
                        } else {
                            imageProxy.close()
                        }
                    }

                    cameraProvider.unbindAll()
                    val camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageAnalysis
                    )
                    boundCamera = camera
                    runCatching { camera.cameraControl.enableTorch(torchEnabled) }
                } catch (e: Exception) {
                    Log.e("AdmitCardQrScanner", "Failed to bind CameraX", e)
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}

@Composable
private fun AdmitCardAnimatedViewfinderOverlay(
    status: AdmitCardVerificationStatus?,
    isScanningActive: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "qr_viewfinder_anim")
    val laserProgress by infiniteTransition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.94f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "qr_laser_progress"
    )
    val bracketPulse by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "qr_bracket_pulse"
    )

    val targetColor = when {
        isScanningActive -> Color(0xFF38BDF8)
        status == AdmitCardVerificationStatus.VERIFIED_ENTRY_ALLOWED -> EmeraldPresent
        status == AdmitCardVerificationStatus.WRONG_ROOM_WARNING ||
            status == AdmitCardVerificationStatus.NO_PAPER_ON_SELECTED_DATE -> SaffronGold
        status != null -> CrimsonAbsent
        else -> Color(0xFF38BDF8)
    }
    val frameColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(260),
        label = "qr_frame_color"
    )

    Canvas(modifier = modifier) {
        val boxSide = (minOf(size.width, size.height) * 0.62f).coerceAtMost(320.dp.toPx())
        val left = (size.width - boxSide) / 2f
        val top = (size.height - boxSide) / 2f
        val right = left + boxSide
        val bottom = top + boxSide

        // Subtle dark scrim outside scan square
        val scrim = Color(0x70070D19)
        drawRect(color = scrim, topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(size.width, top))
        drawRect(color = scrim, topLeft = Offset(0f, bottom), size = androidx.compose.ui.geometry.Size(size.width, size.height - bottom))
        drawRect(color = scrim, topLeft = Offset(0f, top), size = androidx.compose.ui.geometry.Size(left, boxSide))
        drawRect(color = scrim, topLeft = Offset(right, top), size = androidx.compose.ui.geometry.Size(size.width - right, boxSide))

        // Corner brackets
        val cornerLen = boxSide * 0.16f
        val strokeW = 4.5.dp.toPx()
        val animatedBracketColor = frameColor.copy(alpha = if (isScanningActive) bracketPulse else 1f)

        // Top-Left
        drawLine(animatedBracketColor, Offset(left, top), Offset(left + cornerLen, top), strokeW, StrokeCap.Round)
        drawLine(animatedBracketColor, Offset(left, top), Offset(left, top + cornerLen), strokeW, StrokeCap.Round)
        // Top-Right
        drawLine(animatedBracketColor, Offset(right, top), Offset(right - cornerLen, top), strokeW, StrokeCap.Round)
        drawLine(animatedBracketColor, Offset(right, top), Offset(right, top + cornerLen), strokeW, StrokeCap.Round)
        // Bottom-Left
        drawLine(animatedBracketColor, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeW, StrokeCap.Round)
        drawLine(animatedBracketColor, Offset(left, bottom), Offset(left, bottom - cornerLen), strokeW, StrokeCap.Round)
        // Bottom-Right
        drawLine(animatedBracketColor, Offset(right, bottom), Offset(right - cornerLen, bottom), strokeW, StrokeCap.Round)
        drawLine(animatedBracketColor, Offset(right, bottom), Offset(right, bottom - cornerLen), strokeW, StrokeCap.Round)

        // Sweeping glowing laser bar while scanning
        if (isScanningActive) {
            val laserY = top + (boxSide * laserProgress)
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, frameColor, Color.White, frameColor, Color.Transparent),
                    startX = left + 8f,
                    endX = right - 8f
                ),
                start = Offset(left + 8f, laserY),
                end = Offset(right - 8f, laserY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdmitCardVerificationResultSheet(
    result: AdmitCardVerificationResult,
    onNextScan: () -> Unit
) {
    val bannerContainer = when (result.status) {
        AdmitCardVerificationStatus.VERIFIED_ENTRY_ALLOWED -> EmeraldPresentContainer
        AdmitCardVerificationStatus.WRONG_ROOM_WARNING,
        AdmitCardVerificationStatus.NO_PAPER_ON_SELECTED_DATE -> SaffronContainer
        AdmitCardVerificationStatus.DENIED_ON_HOLD,
        AdmitCardVerificationStatus.INVALID_OR_UNRECOGNIZED -> CrimsonAbsentContainer
    }
    val bannerAccent = when (result.status) {
        AdmitCardVerificationStatus.VERIFIED_ENTRY_ALLOWED -> EmeraldPresent
        AdmitCardVerificationStatus.WRONG_ROOM_WARNING,
        AdmitCardVerificationStatus.NO_PAPER_ON_SELECTED_DATE -> SaffronGold
        AdmitCardVerificationStatus.DENIED_ON_HOLD,
        AdmitCardVerificationStatus.INVALID_OR_UNRECOGNIZED -> CrimsonAbsent
    }
    val statusIcon = when (result.status) {
        AdmitCardVerificationStatus.VERIFIED_ENTRY_ALLOWED -> Icons.Default.CheckCircle
        AdmitCardVerificationStatus.WRONG_ROOM_WARNING,
        AdmitCardVerificationStatus.NO_PAPER_ON_SELECTED_DATE -> Icons.Default.Warning
        AdmitCardVerificationStatus.DENIED_ON_HOLD -> Icons.Default.Block
        AdmitCardVerificationStatus.INVALID_OR_UNRECOGNIZED -> Icons.Default.Error
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .testTag("admit_qr_verification_result_card"),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        border = BorderStroke(1.5.dp, bannerAccent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Animated Status Header Banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = bannerContainer,
                border = BorderStroke(1.dp, bannerAccent.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        statusIcon,
                        contentDescription = result.status.englishTitle,
                        tint = bannerAccent,
                        modifier = Modifier.size(32.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            result.headlineHi,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = bannerAccent
                        )
                        Text(
                            result.detailMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Student Identity & Room Details
            val card = result.cardData
            if (card != null) {
                val studentBitmap = remember(card.student.photoBase64) {
                    if (card.student.photoBase64.isNotBlank()) {
                        runCatching {
                            val bytes = Base64.decode(card.student.photoBase64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        }.getOrNull()
                    } else null
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (studentBitmap != null) {
                        Image(
                            bitmap = studentBitmap.asImageBitmap(),
                            contentDescription = card.student.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.5.dp, bannerAccent, RoundedCornerShape(12.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .border(1.5.dp, bannerAccent, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                card.student.name.take(2).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            card.student.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (card.student.fatherName.isNotBlank()) {
                            Text(
                                "पिता: ${card.student.fatherName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Text(
                            "कक्षा ${card.student.className}-${card.student.section} • ${card.streamDisplay}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VerifyMetaBadge("रोल नं.: ${card.record.examRollNo.ifBlank { card.student.rollNo }}")
                    VerifyMetaBadge(
                        "कक्ष: ${card.record.roomNo.ifBlank { "आवंटन शेष" }}" +
                            if (card.record.seatNo > 0) " • सीट #${card.record.seatNo}" else ""
                    )
                    VerifyMetaBadge("उपस्थिति: ${card.attendance.percentage}%")
                    if (result.matchingDatePaper != null) {
                        VerifyMetaBadge("पेपर: ${result.matchingDatePaper.subjectName}")
                    }
                    if (result.alreadyCheckedIn) {
                        VerifyMetaBadge("पहले प्रवेश दर्ज (${result.scannedAtDisplay})")
                    }
                }
            }

            Button(
                onClick = onNextScan,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("admit_qr_next_student_btn")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("अगला छात्र स्कैन करें (Scan Next Student)", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun VerifyMetaBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

@Composable
private fun GateCheckInLogPanel(
    entries: List<GateCheckInEntry>,
    verifiedCount: Int,
    onClearLog: () -> Unit,
    onBackToCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    "कक्ष प्रवेश सत्र लॉग (Gate Check-In Log)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "कुल सत्यापित प्रवेश: $verifiedCount • कुल स्कैन: ${entries.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (entries.isNotEmpty()) {
                    TextButton(onClick = onClearLog) { Text("साफ़ करें") }
                }
                Button(onClick = onBackToCamera) { Text("कैमरा") }
            }
        }

        HorizontalDivider()

        if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "इस सत्र में अभी कोई प्रवेश पत्र स्कैन नहीं किया गया है।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(entries) { entry ->
                    val badgeColor = when (entry.status) {
                        AdmitCardVerificationStatus.VERIFIED_ENTRY_ALLOWED -> EmeraldPresent
                        AdmitCardVerificationStatus.WRONG_ROOM_WARNING,
                        AdmitCardVerificationStatus.NO_PAPER_ON_SELECTED_DATE -> SaffronGold
                        else -> CrimsonAbsent
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${entry.studentName} (${entry.classSection})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "रोल: ${entry.examRollNo} • ${entry.roomSeat} • ${entry.subjectPaper}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    entry.status.englishTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
                                )
                                Text(
                                    entry.scannedAt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
