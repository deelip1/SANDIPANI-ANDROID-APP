package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.EffectivePermissions
import com.example.data.model.Student
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalIndigoDark
import com.example.ui.theme.SaffronGold
import com.example.util.QrAttendanceHelper
import com.example.util.QrScanLogItem
import com.example.util.QrScanOutcome
import com.example.util.ResolvedClassCapabilities
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Live CameraX + ML Kit on-device QR & Barcode Scanner screen for instant Student Attendance.
 * When a student's ID card QR code (or Code-128B barcode) is scanned, the student is resolved
 * against the live school roster, RBAC & lock status are verified, and their daily attendance
 * status is automatically merged into Cloud Firestore (`attendance_records`).
 */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrAttendanceScannerScreen(
    dateIso: String,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    permissions: EffectivePermissions,
    resolveClassCapabilities: ((className: String, section: String) -> ResolvedClassCapabilities)? = null,
    onMarkStudentAttendance: (
        student: Student,
        dateIso: String,
        status: AttendanceStatus,
        onComplete: (Boolean, String?) -> Unit
    ) -> Unit,
    onOpenStudentProfile: ((Student) -> Unit)? = null,
    holidayDatesIso: Set<String> = emptySet(),
    onOpenHolidayCalendar: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var targetStatus by remember { mutableStateOf(AttendanceStatus.PRESENT) }
    var isScanningPaused by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var showManualInputDialog by remember { mutableStateOf(false) }
    var manualCodeInput by remember { mutableStateOf("") }

    var lastScannedRaw by remember { mutableStateOf("") }
    var lastScannedMillis by remember { mutableLongStateOf(0L) }
    var latestFeedback by remember { mutableStateOf<QrScanLogItem?>(null) }
    val sessionLog = remember { mutableStateListOf<QrScanLogItem>() }

    val timeFmt = remember { SimpleDateFormat("hh:mm:ss a", Locale.ENGLISH) }
    val todayMarkedIds = remember(attendanceRecords, dateIso) {
        val map = HashMap<String, AttendanceStatus>()
        attendanceRecords
            .filter { it.dateIso == dateIso }
            .forEach { rec ->
                rec.entries.forEach { (stuId, rawSt) ->
                    map[stuId] = AttendanceStatus.safeValueOf(rawSt)
                }
            }
        map
    }

    fun recordLog(item: QrScanLogItem) {
        latestFeedback = item
        val existingIdx = sessionLog.indexOfFirst { it.id == item.id }
        if (existingIdx >= 0) {
            sessionLog[existingIdx] = item
        } else {
            sessionLog.add(0, item)
            if (sessionLog.size > 40) {
                sessionLog.removeAt(sessionLog.lastIndex)
            }
        }
    }

    val nonWorkingReason = remember(dateIso, holidayDatesIso) {
        com.example.util.SchoolHolidayCalendarHelper.nonWorkingReasonHi(dateIso, holidayDatesIso)
    }
    val isNonWorkingDay = nonWorkingReason != null

    fun handleDetectedCode(rawCode: String, bypassCooldown: Boolean = false) {
        val cleanCode = rawCode.trim()
        if (cleanCode.isBlank()) return

        val now = System.currentTimeMillis()
        if (!bypassCooldown && cleanCode == lastScannedRaw && (now - lastScannedMillis) < 3500L) {
            return
        }
        lastScannedRaw = cleanCode
        lastScannedMillis = now

        val tsLabel = timeFmt.format(Date(now))
        val entryId = "${now}_${cleanCode.hashCode()}"

        if (isNonWorkingDay) {
            val blockedMsg = com.example.util.SchoolHolidayCalendarHelper.validateAttendanceDateAllowed(dateIso, holidayDatesIso)
                ?: "अवकाश दिवस पर उपस्थिति दर्ज नहीं की जा सकती।"
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            recordLog(
                QrScanLogItem(
                    id = entryId,
                    rawCode = cleanCode,
                    student = null,
                    targetStatus = targetStatus,
                    outcome = QrScanOutcome.LOCKED,
                    message = blockedMsg,
                    timestampLabel = tsLabel
                )
            )
            return
        }

        val matchedStudent = QrAttendanceHelper.resolveStudentFromQrCode(cleanCode, students)
        if (matchedStudent == null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            recordLog(
                QrScanLogItem(
                    id = entryId,
                    rawCode = cleanCode,
                    student = null,
                    targetStatus = targetStatus,
                    outcome = QrScanOutcome.NOT_FOUND,
                    message = "अमान्य या अपंजीकृत QR कोड: \"$cleanCode\" किसी विद्यार्थी से मेल नहीं खाता।",
                    timestampLabel = tsLabel
                )
            )
            return
        }

        // Enforce class-level RBAC before attempting Firestore write
        val caps = resolveClassCapabilities?.invoke(matchedStudent.className, matchedStudent.section)
        val canMarkThisClass = when {
            permissions.actingAsPrincipal -> true
            caps != null -> caps.canMarkAttendance &&
                (permissions.canMarkAttendance ||
                    caps.isClassTeacherForThisClass ||
                    caps.isDelegatedSubstituteForThisClass)
            else -> permissions.canMarkAttendance
        }
        if (!canMarkThisClass) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            recordLog(
                QrScanLogItem(
                    id = entryId,
                    rawCode = cleanCode,
                    student = matchedStudent,
                    targetStatus = targetStatus,
                    outcome = QrScanOutcome.PERMISSION_DENIED,
                    message = "अनुमति प्रतिबंधित: आपको कक्षा ${matchedStudent.className}-${matchedStudent.section} की उपस्थिति दर्ज करने का अधिकार नहीं है।",
                    timestampLabel = tsLabel
                )
            )
            return
        }

        // Check if class attendance for this date is already locked
        val existingClassRecord = attendanceRecords.firstOrNull {
            it.dateIso == dateIso &&
                it.className.equals(matchedStudent.className, ignoreCase = true) &&
                it.section.equals(matchedStudent.section, ignoreCase = true)
        }
        if (existingClassRecord?.isLocked == true && !permissions.actingAsPrincipal) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            recordLog(
                QrScanLogItem(
                    id = entryId,
                    rawCode = cleanCode,
                    student = matchedStudent,
                    targetStatus = targetStatus,
                    outcome = QrScanOutcome.LOCKED,
                    message = "कक्षा ${matchedStudent.className}-${matchedStudent.section} ($dateIso) की उपस्थिति लॉक हो चुकी है।",
                    timestampLabel = tsLabel
                )
            )
            return
        }

        // Check if already marked with the exact same status today
        val currentStatus = todayMarkedIds[matchedStudent.id]
        if (currentStatus == targetStatus) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            recordLog(
                QrScanLogItem(
                    id = entryId,
                    rawCode = cleanCode,
                    student = matchedStudent,
                    targetStatus = targetStatus,
                    outcome = QrScanOutcome.ALREADY_MARKED,
                    message = "${matchedStudent.name} पहले से ही ${targetStatus.hindiLabel} दर्ज हैं ($dateIso)।",
                    timestampLabel = tsLabel
                )
            )
            return
        }

        // Optimistically show Saving card and write immediately to Firestore
        val chosenStatus = targetStatus
        recordLog(
            QrScanLogItem(
                id = entryId,
                rawCode = cleanCode,
                student = matchedStudent,
                targetStatus = chosenStatus,
                outcome = QrScanOutcome.SAVING,
                message = "Firestore में ${chosenStatus.hindiLabel} दर्ज किया जा रहा है...",
                timestampLabel = tsLabel
            )
        )

        onMarkStudentAttendance(matchedStudent, dateIso, chosenStatus) { ok, errMsg ->
            if (ok) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                recordLog(
                    QrScanLogItem(
                        id = entryId,
                        rawCode = cleanCode,
                        student = matchedStudent,
                        targetStatus = chosenStatus,
                        outcome = QrScanOutcome.MARKED,
                        message = "${matchedStudent.name} (${matchedStudent.className}-${matchedStudent.section}) — ${chosenStatus.hindiLabel} Firestore में सुरक्षित!",
                        timestampLabel = tsLabel
                    )
                )
            } else {
                recordLog(
                    QrScanLogItem(
                        id = entryId,
                        rawCode = cleanCode,
                        student = matchedStudent,
                        targetStatus = chosenStatus,
                        outcome = QrScanOutcome.ERROR,
                        message = errMsg ?: "Firestore उपस्थिति अपडेट विफल हुआ।",
                        timestampLabel = tsLabel
                    )
                )
            }
        }
    }

    val latestHandleDetectedCode by rememberUpdatedState<(String) -> Unit> { code ->
        handleDetectedCode(code, bypassCooldown = false)
    }

    LaunchedEffect(torchEnabled, boundCamera) {
        runCatching {
            boundCamera?.cameraControl?.enableTorch(torchEnabled)
        }
    }

    val markedSessionCount = sessionLog.count {
        it.outcome == QrScanOutcome.MARKED || it.outcome == QrScanOutcome.ALREADY_MARKED
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "QR उपस्थिति स्कैनर (QR Attendance)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "दिनांक: $dateIso • ID कार्ड QR या बारकोड स्कैन करें",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("qr_scanner_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                actions = {
                    if (hasCameraPermission) {
                        IconButton(
                            onClick = { torchEnabled = !torchEnabled },
                            modifier = Modifier.testTag("qr_scanner_torch_button")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = if (torchEnabled) "फ्लैश बंद करें" else "फ्लैश चालू करें",
                                tint = if (torchEnabled) SaffronGold else Color.White
                            )
                        }
                        IconButton(
                            onClick = { isScanningPaused = !isScanningPaused },
                            modifier = Modifier.testTag("qr_scanner_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isScanningPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = if (isScanningPaused) "स्कैनिंग शुरू करें" else "स्कैनिंग रोकें",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            manualCodeInput = ""
                            showManualInputDialog = true
                        },
                        modifier = Modifier.testTag("qr_scanner_manual_input_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Keyboard,
                            contentDescription = "कोड मैन्युअल दर्ज करें",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = RoyalIndigoDark,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (nonWorkingReason != null) {
                com.example.ui.components.NonWorkingDayAttendanceBanner(
                    reasonHi = nonWorkingReason,
                    onOpenHolidayCalendar = onOpenHolidayCalendar,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            // Target Attendance Status Selector Bar (defaults to PRESENT)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "स्कैन स्थिति:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AttendanceStatus.entries.forEach { st ->
                        val selected = targetStatus == st
                        val chipColor = when (st) {
                            AttendanceStatus.PRESENT -> EmeraldPresent
                            AttendanceStatus.ABSENT -> CrimsonAbsent
                            AttendanceStatus.LEAVE -> AmberLeave
                            AttendanceStatus.APPROVED_LEAVE -> MaterialTheme.colorScheme.tertiary
                            AttendanceStatus.SICK -> Color(0xFF7E22CE)
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { targetStatus = st },
                            label = {
                                Text(
                                    text = st.hindiLabel,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipColor.copy(alpha = 0.16f),
                                selectedLabelColor = chipColor
                            ),
                            modifier = Modifier.testTag("qr_status_chip_${st.name}")
                        )
                    }
                }
            }

            // Camera Preview Viewport OR Camera Permission Request State
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.15f)
                    .background(Color(0xFF0B1120))
            ) {
                if (hasCameraPermission) {
                    CameraQrPreviewSurface(
                        isPaused = isScanningPaused,
                        onCameraBound = { boundCamera = it },
                        onCodeDetected = { raw -> latestHandleDetectedCode(raw) },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("qr_camera_preview")
                    )

                    QrViewfinderOverlay(
                        isPaused = isScanningPaused,
                        lastOutcome = latestFeedback?.outcome,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Top floating hint pill
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = SaffronGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isScanningPaused) {
                                    "स्कैनिंग रुकी हुई है — जारी रखने के लिए Play दबाएं"
                                } else {
                                    "विद्यार्थी ID कार्ड का QR / बारकोड फ्रेम में रखें"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                } else {
                    CameraPermissionPromptCard(
                        permissionRequestedOnce = permissionRequestedOnce,
                        onRequestPermission = {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onOpenSettings = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            runCatching { context.startActivity(intent) }
                        },
                        onOpenManualInput = {
                            manualCodeInput = ""
                            showManualInputDialog = true
                        },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(20.dp)
                            .widthIn(max = 460.dp)
                    )
                }

                // Instant Floating Feedback Card over bottom of camera viewport
                androidx.compose.animation.AnimatedVisibility(
                    visible = latestFeedback != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    latestFeedback?.let { feedback ->
                        QrFeedbackBannerCard(
                            item = feedback,
                            onOpenProfile = if (feedback.student != null && onOpenStudentProfile != null) {
                                { onOpenStudentProfile(feedback.student) }
                            } else null
                        )
                    }
                }
            }

            // Live Session Scan History Panel
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.85f)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "स्कैन इतिहास (Session Scans: $markedSessionCount)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "कुल पंजीकृत विद्यार्थी: ${students.size} • सीधे Firestore सिंक",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (sessionLog.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    sessionLog.clear()
                                    latestFeedback = null
                                },
                                modifier = Modifier.testTag("qr_clear_history_button")
                            ) {
                                Text("साफ़ करें")
                            }
                        }
                    }

                    if (sessionLog.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "अभी कोई QR कार्ड स्कैन नहीं किया गया",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "जैसे ही आप विद्यार्थी के पहचान पत्र का QR कोड या बारकोड स्कैन करेंगे, उनकी दैनिक उपस्थिति स्वतः Cloud Firestore में अपडेट हो जाएगी।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(sessionLog, key = { it.id }) { item ->
                                QrScanHistoryRow(
                                    item = item,
                                    onClick = if (item.student != null && onOpenStudentProfile != null) {
                                        { onOpenStudentProfile(item.student) }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Manual ID / QR Code Fallback Dialog
    if (showManualInputDialog) {
        AlertDialog(
            onDismissRequest = { showManualInputDialog = false },
            icon = { Icon(Icons.Default.Keyboard, contentDescription = null) },
            title = { Text("मैन्युअल ID / QR कोड दर्ज करें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "स्कॉलर नंबर, PEN, समग्र आईडी, बारकोड (उदा. SVPSV-101) या QR टेक्स्ट दर्ज कर तुरंत उपस्थिति अपडेट करें:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = manualCodeInput,
                        onValueChange = { manualCodeInput = it },
                        label = { Text("विद्यार्थी ID / स्कॉलर / QR कोड") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("qr_manual_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val code = manualCodeInput.trim()
                        showManualInputDialog = false
                        if (code.isNotBlank()) {
                            handleDetectedCode(code, bypassCooldown = true)
                        }
                    },
                    enabled = manualCodeInput.isNotBlank(),
                    modifier = Modifier.testTag("qr_manual_code_submit")
                ) {
                    Text("उपस्थिति दर्ज करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualInputDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraQrPreviewSurface(
    isPaused: Boolean,
    onCameraBound: (Camera?) -> Unit,
    onCodeDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pausedState by rememberUpdatedState(isPaused)
    val callbackState by rememberUpdatedState(onCodeDetected)

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_EAN_13
            )
            .build()
        BarcodeScanning.getClient(options)
    }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        val bindRunnable = Runnable {
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (pausedState || mediaImage == null) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val inputImage = InputImage.fromMediaImage(
                        mediaImage,
                        imageProxy.imageInfo.rotationDegrees
                    )
                    barcodeScanner.process(inputImage)
                        .addOnSuccessListener { barcodes ->
                            val value = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf { s -> s.isNotBlank() } }
                            if (value != null) {
                                mainExecutor.execute {
                                    callbackState(value)
                                }
                            }
                        }
                        .addOnFailureListener { err ->
                            Log.w("QrAttendanceScanner", "Barcode analysis frame error", err)
                        }
                        .addOnCompleteListener {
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
                onCameraBound(camera)
            }.onFailure { err ->
                Log.e("QrAttendanceScanner", "Unable to bind CameraX use cases", err)
                onCameraBound(null)
            }
        }

        cameraProviderFuture.addListener(bindRunnable, mainExecutor)

        onDispose {
            runCatching {
                if (cameraProviderFuture.isDone) {
                    cameraProviderFuture.get().unbindAll()
                }
            }
            onCameraBound(null)
            runCatching { barcodeScanner.close() }
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
private fun QrViewfinderOverlay(
    isPaused: Boolean,
    lastOutcome: QrScanOutcome?,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "qr_laser")
    val laserProgress by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_y"
    )

    val frameColor = when (lastOutcome) {
        QrScanOutcome.MARKED, QrScanOutcome.ALREADY_MARKED -> EmeraldPresent
        QrScanOutcome.NOT_FOUND, QrScanOutcome.PERMISSION_DENIED, QrScanOutcome.ERROR -> CrimsonAbsent
        QrScanOutcome.LOCKED -> AmberLeave
        else -> SaffronGold
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
    ) {
        val boxSide = (minOf(size.width, size.height) * 0.62f).coerceIn(180f, 520f)
        val left = (size.width - boxSide) / 2f
        val top = (size.height - boxSide) / 2.2f
        val cornerRadius = 24f

        // Dimmed mask outside viewfinder cutout
        drawRect(color = Color.Black.copy(alpha = 0.52f))
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(boxSide, boxSide),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            blendMode = BlendMode.Clear
        )

        // Subtle outer border
        drawRoundRect(
            color = frameColor.copy(alpha = 0.35f),
            topLeft = Offset(left, top),
            size = Size(boxSide, boxSide),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            style = Stroke(width = 2.5f)
        )

        // Crisp glowing corner brackets
        val bracketLen = boxSide * 0.16f
        val strokeW = 7f
        // Top-left
        drawLine(frameColor, Offset(left, top + bracketLen), Offset(left, top + 6f), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(left + 6f, top), Offset(left + bracketLen, top), strokeW, StrokeCap.Round)
        // Top-right
        drawLine(frameColor, Offset(left + boxSide - bracketLen, top), Offset(left + boxSide - 6f, top), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(left + boxSide, top + 6f), Offset(left + boxSide, top + bracketLen), strokeW, StrokeCap.Round)
        // Bottom-left
        drawLine(frameColor, Offset(left, top + boxSide - bracketLen), Offset(left, top + boxSide - 6f), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(left + 6f, top + boxSide), Offset(left + bracketLen, top + boxSide), strokeW, StrokeCap.Round)
        // Bottom-right
        drawLine(frameColor, Offset(left + boxSide - bracketLen, top + boxSide), Offset(left + boxSide - 6f, top + boxSide), strokeW, StrokeCap.Round)
        drawLine(frameColor, Offset(left + boxSide, top + boxSide - bracketLen), Offset(left + boxSide, top + boxSide - 6f), strokeW, StrokeCap.Round)

        // Animated scanning laser line
        if (!isPaused) {
            val laserY = top + boxSide * laserProgress
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        frameColor,
                        Color.White,
                        frameColor,
                        Color.Transparent
                    ),
                    startX = left + 12f,
                    endX = left + boxSide - 12f
                ),
                start = Offset(left + 12f, laserY),
                end = Offset(left + boxSide - 12f, laserY),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun CameraPermissionPromptCard(
    permissionRequestedOnce: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenManualInput: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.testTag("qr_camera_permission_card")
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = RoyalIndigo.copy(alpha = 0.12f),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "कैमरा अनुमति",
                        tint = RoyalIndigo,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                text = "कैमरा अनुमति आवश्यक है (Camera Access)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "विद्यार्थी पहचान पत्र के QR कोड को स्कैन करके तुरंत उपस्थिति दर्ज करने के लिए कैमरा अनुमति प्रदान करें।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalIndigo),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("qr_grant_camera_permission_button")
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("कैमरा अनुमति दें (Allow Camera)", fontWeight = FontWeight.Bold)
            }
            if (permissionRequestedOnce) {
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("ऐप सेटिंग्स खोलें (Open App Settings)")
                }
            }
            TextButton(
                onClick = onOpenManualInput,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("कैमरा के बिना मैन्युअल कोड दर्ज करें")
            }
        }
    }
}

@Composable
private fun QrFeedbackBannerCard(
    item: QrScanLogItem,
    onOpenProfile: (() -> Unit)?
) {
    val (bgColor, accentColor, icon) = when (item.outcome) {
        QrScanOutcome.SAVING -> Triple(Color(0xFFEEF2FF), RoyalIndigo, Icons.Default.QrCodeScanner)
        QrScanOutcome.MARKED -> Triple(EmeraldPresentContainer, EmeraldPresent, Icons.Default.CheckCircle)
        QrScanOutcome.ALREADY_MARKED -> Triple(AmberLeaveContainer, AmberLeave, Icons.Default.CheckCircle)
        QrScanOutcome.LOCKED -> Triple(AmberLeaveContainer, AmberLeave, Icons.Default.Lock)
        QrScanOutcome.PERMISSION_DENIED -> Triple(CrimsonAbsentContainer, CrimsonAbsent, Icons.Default.Warning)
        QrScanOutcome.NOT_FOUND, QrScanOutcome.ERROR -> Triple(CrimsonAbsentContainer, CrimsonAbsent, Icons.Default.Error)
    }

    Card(
        onClick = { onOpenProfile?.invoke() },
        enabled = onOpenProfile != null,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, accentColor.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .testTag("qr_scan_feedback_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (item.student != null) {
                StudentAvatar(
                    name = item.student.name,
                    photoBase64 = item.student.photoBase64,
                    size = 44.dp
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.16f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = accentColor)
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.student?.let {
                        "${it.name} • कक्षा ${it.className}-${it.section}"
                    } ?: "स्कैन परिणाम",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF1E293B),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.outcome == QrScanOutcome.SAVING) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = accentColor
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun QrScanHistoryRow(
    item: QrScanLogItem,
    onClick: (() -> Unit)?
) {
    val badgeColor = when (item.outcome) {
        QrScanOutcome.MARKED -> EmeraldPresent
        QrScanOutcome.ALREADY_MARKED, QrScanOutcome.LOCKED -> AmberLeave
        QrScanOutcome.SAVING -> RoyalIndigo
        else -> CrimsonAbsent
    }
    val badgeLabel = when (item.outcome) {
        QrScanOutcome.SAVING -> "सेव हो रहा..."
        QrScanOutcome.MARKED -> item.targetStatus.hindiLabel
        QrScanOutcome.ALREADY_MARKED -> "पहले से दर्ज"
        QrScanOutcome.LOCKED -> "लॉक्ड"
        QrScanOutcome.PERMISSION_DENIED -> "अनाधिकृत"
        QrScanOutcome.NOT_FOUND -> "अमान्य QR"
        QrScanOutcome.ERROR -> "त्रुटि"
    }

    Card(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (item.student != null) {
                StudentAvatar(
                    name = item.student.name,
                    photoBase64 = item.student.photoBase64,
                    size = 38.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.student?.name ?: item.rawCode,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.student?.let {
                        "कक्षा ${it.className}-${it.section} • रोल ${it.rollNo.ifBlank { "—" }} • ${item.timestampLabel}"
                    } ?: "${item.message} • ${item.timestampLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
