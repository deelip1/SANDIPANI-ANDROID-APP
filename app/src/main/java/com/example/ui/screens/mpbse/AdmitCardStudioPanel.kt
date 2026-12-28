package com.example.ui.screens.mpbse

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.AdmitCardEligibilityStatus
import com.example.data.model.AdmitCardPrintLayout
import com.example.data.model.AttendanceRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.ExamAdmitCardPolicy
import com.example.data.model.ExamTermType
import com.example.data.model.MpbseExamPolicyConfig
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.StudentExamAdmitCardRecord
import com.example.data.model.StudentStreamAssignment
import com.example.data.model.TermExamSchedule
import com.example.util.DpiPreBoard2026Preset
import com.example.util.DynamicRbacEngine
import com.example.util.ExamTimetableAndAdmitCardEngine
import com.example.util.ExamTimetableAndAdmitCardPdfGenerator
import com.example.util.REPORT_EXPORT_DENIED_MESSAGE
import com.example.util.ReportOutputAction
import com.example.ui.components.ZoomableContainer
import java.util.Locale

/**
 * Complete Student Admit Card (प्रवेश पत्र) Studio:
 * - Auto Roll Number & Room/Seat Allocation + Room-wise Seating Chart / Invigilator Attendance Sheet PDF & CSV
 * - Personalized Student Admit Cards linked strictly to each student's enrolled Subjects/Stream
 * - Attendance % Eligibility Flag (<75% highlight) with Principal / Super Admin Allow or Hold controls
 * - Editable Hindi/English Important Instructions & Verification QR Code
 * - 2-per-A4 (with cutting line) & 1-Full-Page-A4 Bulk & Single PDF Export
 * - Dedicated Student/Parent Self-View Mode (`student.view_own_admit_card`)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdmitCardStudioPanel(
    settings: SchoolSettings,
    mpbsePolicy: MpbseExamPolicyConfig,
    admitPolicy: ExamAdmitCardPolicy,
    students: List<Student>,
    schedules: List<TermExamSchedule>,
    attendanceRecords: List<AttendanceRecord>,
    studentStreams: List<StudentStreamAssignment>,
    admitCards: List<StudentExamAdmitCardRecord>,
    permissions: EffectivePermissions,
    isStudentOrParentSelfView: Boolean,
    actorName: String,
    isBusy: Boolean,
    onSaveAdmitCardPolicy: (ExamAdmitCardPolicy) -> Unit,
    onSaveAdmitCardsBatch: (List<StudentExamAdmitCardRecord>, (Boolean, String) -> Unit) -> Unit,
    onUpdateEligibility: (StudentExamAdmitCardRecord, AdmitCardEligibilityStatus, String) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTerm by remember { mutableStateOf(ExamTermType.PRE_BOARD) }
    var selectedLayout by remember(admitPolicy.defaultLayoutMode) { mutableStateOf(admitPolicy.layoutEnum) }
    var previewCard by remember { mutableStateOf<ExamTimetableAndAdmitCardEngine.PersonalizedAdmitCardData?>(null) }

    val streamByStudentId = remember(studentStreams) { studentStreams.associateBy { it.studentId } }
    val recordsByStudentId = remember(admitCards, selectedTerm) {
        admitCards.filter { it.termEnum == selectedTerm }.associateBy { it.studentId }
    }

    // --- STUDENT / PARENT SELF-VIEW MODE ---
    if (isStudentOrParentSelfView) {
        if (!permissions.canViewOwnAdmitCard) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "प्रवेश पत्र देखने की अनुमति वर्तमान में सक्रिय नहीं है। कृपया विद्यालय कार्यालय से संपर्क करें।",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
            return
        }
        val admitHolidaySet = remember(settings.holidayDatesIso) {
            settings.holidayDatesIso.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        }
        val ownCards = remember(students, recordsByStudentId, streamByStudentId, schedules, attendanceRecords, selectedTerm, admitPolicy, admitHolidaySet) {
            students.map { stu ->
                ExamTimetableAndAdmitCardEngine.buildPersonalizedAdmitCardData(
                    student = stu,
                    record = recordsByStudentId[stu.id],
                    streamAssignment = streamByStudentId[stu.id],
                    allSchedules = schedules,
                    attendanceRecords = attendanceRecords,
                    termType = selectedTerm,
                    policy = admitPolicy,
                    academicSession = mpbsePolicy.academicSession,
                    holidayDatesIso = admitHolidaySet
                )
            }
        }
        ZoomableContainer(
            testTagPrefix = "student_admit_card_zoom",
            modifier = Modifier.fillMaxSize()
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("student_self_admit_card_view"),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("मेरा परीक्षा प्रवेश पत्र (My Admit Card)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExamTermType.entries) { term ->
                        FilterChip(
                            selected = selectedTerm == term,
                            onClick = { selectedTerm = term },
                            label = { Text(term.hindiLabel, maxLines = 1) }
                        )
                    }
                }
            }
            if (ownCards.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "आपका छात्र प्रोफ़ाइल लिंक नहीं है या इस परीक्षा का प्रवेश पत्र अभी जारी नहीं हुआ है।",
                            modifier = Modifier.padding(18.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                items(ownCards, key = { it.student.id }) { card ->
                    if (!card.record.eligibilityEnum.isIssuable) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "${card.student.name} — प्रवेश पत्र अस्थायी रूप से रोका गया (On Hold)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    card.record.holdReason.ifBlank { "उपस्थिति ${admitPolicy.minAttendancePercent.toInt()}% से कम होने के कारण प्रवेश पत्र रोका गया है। कृपया प्राचार्य से मिलें।" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    } else {
                        AdmitCardWhitePaperPreview(card = card, mpbsePolicy = mpbsePolicy, admitPolicy = admitPolicy)
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = {
                                ExamTimetableAndAdmitCardPdfGenerator.generateAdmitCardsPdf(
                                    context = context,
                                    cards = listOf(card),
                                    layout = AdmitCardPrintLayout.ONE_PER_A4,
                                    mpbsePolicy = mpbsePolicy,
                                    admitPolicy = admitPolicy,
                                    fileNamePrefix = "AdmitCard_${card.record.examRollNo}"
                                ).onSuccess { file ->
                                    ExamTimetableAndAdmitCardPdfGenerator.shareFile(context, file, "application/pdf", "प्रवेश पत्र PDF डाउनलोड / शेयर करें")
                                }.onFailure { err ->
                                    onFeedback(err.localizedMessage ?: "PDF बनाने में त्रुटि हुई।")
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("student_download_own_admit_pdf")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("प्रवेश पत्र PDF डाउनलोड करें (Download Admit Card PDF)")
                        }
                    }
                }
            }
        }
        }
        return
    }

    // --- STAFF / EXAM IN-CHARGE / PRINCIPAL / SUPER ADMIN STUDIO ---
    val canGenerate = permissions.canGenerateAdmitCard || permissions.actingAsPrincipal
    val canOverrideHold = permissions.actingAsPrincipal || permissions.canApproveExamResults

    // Sub-section: 0 = Admit Cards & 75% Eligibility, 1 = Roll No., Room Allotment & Seating Chart
    var subMode by remember { mutableIntStateOf(0) }
    var selectedWing by remember { mutableStateOf<SchoolWing?>(null) }
    var selectedClass by remember { mutableStateOf("ALL") }
    var selectedSection by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var showInstructionsDialog by remember { mutableStateOf(false) }
    var showQrGateScanner by remember { mutableStateOf(false) }

    // Roll & Room Allocation Controls
    var preserveExistingRoll by remember { mutableStateOf(false) }
    var rollPrefix by remember(admitPolicy.defaultRollPrefix) { mutableStateOf(admitPolicy.defaultRollPrefix) }
    var rollStartText by remember(admitPolicy.defaultRollStart) { mutableStateOf(admitPolicy.defaultRollStart.toString()) }
    var roomStartText by remember(admitPolicy.defaultRoomStart) { mutableStateOf(admitPolicy.defaultRoomStart.toString()) }
    var roomCapText by remember(admitPolicy.defaultRoomCapacity) { mutableStateOf(admitPolicy.defaultRoomCapacity.toString()) }

    val availableClasses = remember(selectedWing, students) {
        val base = selectedWing?.classes ?: SchoolWing.entries.flatMap { it.classes }
        val present = students.map { it.className.trim() }.filter { it.isNotBlank() }.toSet()
        base.filter { it in present }.ifEmpty { base }
    }

    val filteredStudents = remember(students, selectedWing, selectedClass, selectedSection, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        students.filter { stu ->
            val wingMatch = selectedWing == null || SchoolWing.wingForClass(stu.className) == selectedWing
            val classMatch = selectedClass == "ALL" || stu.className.trim().equals(selectedClass, ignoreCase = true)
            val secMatch = selectedSection == "ALL" || stu.section.trim().equals(selectedSection, ignoreCase = true)
            val searchMatch = q.isBlank() ||
                stu.name.lowercase(Locale.ROOT).contains(q) ||
                stu.rollNo.lowercase(Locale.ROOT).contains(q) ||
                stu.fatherName.lowercase(Locale.ROOT).contains(q) ||
                stu.samagraId.lowercase(Locale.ROOT).contains(q)
            wingMatch && classMatch && secMatch && searchMatch
        }.sortedWith(
            compareBy<Student> { it.className.toIntOrNull() ?: 99 }
                .thenBy { it.section }
                .thenBy { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )
    }

    val holidaySet = remember(settings.holidayDatesIso) {
        settings.holidayDatesIso.map { it.trim() }.filter { it.isNotBlank() }.toSet()
    }
    val admitCardDataList = remember(
        filteredStudents, recordsByStudentId, streamByStudentId, schedules, attendanceRecords, selectedTerm, admitPolicy, mpbsePolicy.academicSession, holidaySet
    ) {
        filteredStudents.map { stu ->
            ExamTimetableAndAdmitCardEngine.buildPersonalizedAdmitCardData(
                student = stu,
                record = recordsByStudentId[stu.id],
                streamAssignment = streamByStudentId[stu.id],
                allSchedules = schedules,
                attendanceRecords = attendanceRecords,
                termType = selectedTerm,
                policy = admitPolicy,
                academicSession = mpbsePolicy.academicSession,
                holidayDatesIso = holidaySet
            )
        }
    }

    val issuableCards = remember(admitCardDataList) { admitCardDataList.filter { it.record.eligibilityEnum.isIssuable } }
    val below75Count = remember(admitCardDataList) { admitCardDataList.count { it.isBelowMinAttendance } }
    val onHoldCount = remember(admitCardDataList) { admitCardDataList.count { it.record.eligibilityEnum == AdmitCardEligibilityStatus.ON_HOLD } }

    val studentsById = remember(students) { students.associateBy { it.id } }
    val roomSheets = remember(admitCards, studentsById, selectedTerm) {
        ExamTimetableAndAdmitCardEngine.buildRoomSeatingSheets(admitCards, studentsById, selectedTerm)
    }
    val dateWiseDemand = remember(schedules, students, streamByStudentId, selectedTerm, roomCapText, selectedClass) {
        ExamTimetableAndAdmitCardEngine.computeDateWiseExamDemand(
            schedules = schedules,
            students = students,
            streamByStudentId = streamByStudentId,
            termType = selectedTerm,
            roomCapacity = roomCapText.toIntOrNull() ?: admitPolicy.defaultRoomCapacity,
            classFilter = selectedClass.takeIf { it != "ALL" }
        )
    }

    ZoomableContainer(
        testTagPrefix = "admit_card_studio_zoom",
        modifier = Modifier.fillMaxSize()
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admit_card_studio_panel"),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Header & Mode Switcher
        item(key = "admit_header") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "प्रवेश पत्र (ADMIT CARD) एवं बैठक व्यवस्था स्टूडियो",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "SVBP SANDIPANI HSS SHAJAPUR • Photo, QR, Stream-Linked Subjects & 75% Attendance Check",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }

                    Button(
                        onClick = { showQrGateScanner = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admit_open_qr_scanner_btn")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "कक्ष प्रवेश QR स्कैनर (Verify Admit Card at Exam Room Entry)",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = subMode == 0,
                                onClick = { subMode = 0 },
                                label = { Text("1. प्रवेश पत्र (${admitCardDataList.size})") },
                                modifier = Modifier.testTag("admit_submode_cards")
                            )
                        }
                        item {
                            FilterChip(
                                selected = subMode == 1,
                                onClick = { subMode = 1 },
                                label = { Text("2. रोल नं. व कक्ष (${roomSheets.size})") },
                                modifier = Modifier.testTag("admit_submode_rooms")
                            )
                        }
                        item {
                            FilterChip(
                                selected = subMode == 2,
                                onClick = { subMode = 2 },
                                label = { Text("3. तिथि-वार कक्ष व ड्यूटी (${dateWiseDemand.size} तिथियाँ)") },
                                modifier = Modifier.testTag("admit_submode_datewise")
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ExamTermType.entries) { term ->
                            FilterChip(
                                selected = selectedTerm == term,
                                onClick = { selectedTerm = term },
                                label = { Text(term.hindiLabel, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        }

        // 2. Wing / Class / Search Filters
        item(key = "admit_filters") {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(selected = selectedWing == null, onClick = { selectedWing = null; selectedClass = "ALL" }, label = { Text("सभी विंग") })
                        }
                        items(SchoolWing.entries) { w ->
                            FilterChip(selected = selectedWing == w, onClick = { selectedWing = w; selectedClass = "ALL" }, label = { Text(w.hindiLabel) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(selected = selectedClass == "ALL", onClick = { selectedClass = "ALL" }, label = { Text("सभी कक्षाएँ") })
                        }
                        items(availableClasses) { cls ->
                            FilterChip(selected = selectedClass == cls, onClick = { selectedClass = cls }, label = { Text("कक्षा $cls") })
                        }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("विद्यार्थी का नाम, रोल नंबर या समग्र ID खोजें...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (subMode == 2) {
            // --- SUB-MODE 3: DATE-WISE EXAM ROOM SEATING & INVIGILATOR DUTY PLAN ---
            item(key = "datewise_duty_summary") {
                val peak = dateWiseDemand.maxByOrNull { it.totalAppearingStudents }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "तिथि-वार परीक्षा कक्ष एवं पर्यवेक्षक ड्यूटी गणना (Date-Wise Room & Invigilator Demand)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "प्रत्येक परीक्षा तिथि (जैसे 11.01.2027 पर कक्षा 10 अंग्रेजी + कक्षा 12 भौतिक/अर्थशास्त्र) के कुल परीक्षार्थियों के अनुसार आवश्यक कक्ष एवं पर्यवेक्षक (रिलीवर सहित)।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${peak?.totalAppearingStudents ?: 0}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text("अधिकतम छात्र/दिन", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${peak?.roomsRequired ?: 0}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text("अधिकतम कक्ष", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${peak?.invigilatorsRequired ?: 0}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text("अधिकतम पर्यवेक्षक", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = roomCapText,
                            onValueChange = { roomCapText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("प्रति कक्ष बैठक क्षमता (Room Capacity — Default 24)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = {
                                    val auth = DynamicRbacEngine.authorizeAdmitCardOutput(permissions, ReportOutputAction.EXPORT_PDF)
                                    if (auth.isFailure) {
                                        onFeedback(auth.exceptionOrNull()?.message ?: REPORT_EXPORT_DENIED_MESSAGE); return@Button
                                    }
                                    ExamTimetableAndAdmitCardPdfGenerator.generateDateWiseDutyChartPdf(
                                        context = context,
                                        demandRows = dateWiseDemand,
                                        termType = selectedTerm,
                                        mpbsePolicy = mpbsePolicy
                                    ).onSuccess { file ->
                                        ExamTimetableAndAdmitCardPdfGenerator.shareFile(context, file, "application/pdf", "तिथि-वार कक्ष एवं पर्यवेक्षक ड्यूटी चार्ट PDF")
                                        onFeedback("तिथि-वार कक्ष व पर्यवेक्षक ड्यूटी चार्ट PDF तैयार है।")
                                    }.onFailure { err -> onFeedback(err.localizedMessage ?: "PDF त्रुटि।") }
                                },
                                enabled = dateWiseDemand.isNotEmpty(),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("admit_datewise_pdf_btn")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("तिथि-वार ड्यूटी चार्ट PDF")
                            }

                            OutlinedButton(
                                onClick = {
                                    val auth = DynamicRbacEngine.authorizeAdmitCardOutput(permissions, ReportOutputAction.EXPORT_EXCEL)
                                    if (auth.isFailure) {
                                        onFeedback(auth.exceptionOrNull()?.message ?: REPORT_EXPORT_DENIED_MESSAGE); return@OutlinedButton
                                    }
                                    val csv = ExamTimetableAndAdmitCardEngine.buildDateWiseDemandCsv(dateWiseDemand, selectedTerm, mpbsePolicy.academicSession)
                                    ExamTimetableAndAdmitCardPdfGenerator.saveCsvFile(context, csv, "SVBP_DateWiseDuty_${selectedTerm.name}")
                                        .onSuccess { file ->
                                            ExamTimetableAndAdmitCardPdfGenerator.shareFile(context, file, "text/csv", "तिथि-वार ड्यूटी प्लान CSV शेयर करें")
                                            onFeedback("तिथि-वार ड्यूटी प्लान CSV तैयार है।")
                                        }.onFailure { err -> onFeedback(err.localizedMessage ?: "CSV त्रुटि।") }
                                },
                                enabled = dateWiseDemand.isNotEmpty(),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("admit_datewise_csv_btn")
                            ) {
                                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Duty Plan CSV")
                            }
                        }
                    }
                }
            }

            if (dateWiseDemand.isEmpty()) {
                item(key = "datewise_empty") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "${selectedTerm.hindiLabel} के लिए अभी कोई परीक्षा तिथि निर्धारित नहीं है। पहले 'डेटशीट जनरेटर' टैब से DPI प्रीबोर्ड या वार्षिक समय-सारिणी लोड करें।",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                items(dateWiseDemand, key = { "${it.examDateIso}_${it.shift.name}" }) { dRow ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${dRow.dateDisplay} • ${dRow.dayBilingual.substringBefore(" /")}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${dRow.timeWindow} • रिपोर्टिंग: ${dRow.reportingTime}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${dRow.totalAppearingStudents} छात्र • ${dRow.roomsRequired} कक्ष • ${dRow.invigilatorsRequired} ड्यूटी",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            HorizontalDivider()
                            Text(
                                text = dRow.breakdownSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "निर्धारित विषय: ${dRow.scheduledSubjects.joinToString(" • ").take(140)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else if (subMode == 1) {
            // --- SUB-MODE 2: ROLL NUMBER, ROOM ALLOTMENT & SEATING CHART ---
            item(key = "roll_room_allocator_card") {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "ऑटो रोल नंबर एवं परीक्षा कक्ष आवंटन (Roll No. & Room Allotment)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("मौजूदा स्कूल/बोर्ड रोल नं. रखें (Preserve Existing Roll No.)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(checked = preserveExistingRoll, onCheckedChange = { preserveExistingRoll = it })
                        }
                        if (!preserveExistingRoll) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = rollPrefix,
                                    onValueChange = { rollPrefix = it.take(18) },
                                    label = { Text("रोल नं. Prefix") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = rollStartText,
                                    onValueChange = { rollStartText = it.filter { ch -> ch.isDigit() }.take(6) },
                                    label = { Text("प्रारंभिक संख्या") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = roomStartText,
                                onValueChange = { roomStartText = it.filter { ch -> ch.isDigit() }.take(3) },
                                label = { Text("प्रारंभ कक्ष क्र. (Room Start)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = roomCapText,
                                onValueChange = { roomCapText = it.filter { ch -> ch.isDigit() }.take(3) },
                                label = { Text("कक्ष क्षमता (Seats/Room)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = {
                                    if (!canGenerate) {
                                        onFeedback("आपको रोल नंबर व प्रवेश पत्र जनरेट करने की अनुमति नहीं है।")
                                        return@Button
                                    }
                                    val allocated = ExamTimetableAndAdmitCardEngine.autoAllocateRollNumbersAndRooms(
                                        ownerId = settings.ownerId,
                                        academicSession = mpbsePolicy.academicSession,
                                        termType = selectedTerm,
                                        students = filteredStudents,
                                        streamByStudentId = streamByStudentId,
                                        attendanceRecords = attendanceRecords,
                                        existingRecordsByStudentId = recordsByStudentId,
                                        preserveExistingRollNo = preserveExistingRoll,
                                        rollPrefix = rollPrefix,
                                        startingRollNumber = rollStartText.toIntOrNull() ?: 1001,
                                        startingRoomNumber = roomStartText.toIntOrNull() ?: 1,
                                        roomCapacity = roomCapText.toIntOrNull() ?: 24,
                                        minAttendancePercent = admitPolicy.minAttendancePercent,
                                        enforceAttendanceFlag = admitPolicy.enforceAttendance75Flag,
                                        actorName = actorName,
                                        holidayDatesIso = holidaySet
                                    )
                                    onSaveAdmitCardsBatch(allocated) { _, msg -> onFeedback(msg) }
                                },
                                enabled = canGenerate && filteredStudents.isNotEmpty() && !isBusy,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("admit_auto_allocate_btn")
                            ) {
                                Icon(Icons.Default.MeetingRoom, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("${filteredStudents.size} विद्यार्थियों को आवंटित करें")
                            }

                            OutlinedButton(
                                onClick = {
                                    val auth = DynamicRbacEngine.authorizeAdmitCardOutput(permissions, ReportOutputAction.EXPORT_PDF)
                                    if (auth.isFailure) {
                                        onFeedback(auth.exceptionOrNull()?.message ?: REPORT_EXPORT_DENIED_MESSAGE); return@OutlinedButton
                                    }
                                    ExamTimetableAndAdmitCardPdfGenerator.generateRoomSeatingAttendancePdf(
                                        context = context,
                                        roomSheets = roomSheets,
                                        mpbsePolicy = mpbsePolicy
                                    ).onSuccess { file ->
                                        ExamTimetableAndAdmitCardPdfGenerator.shareFile(context, file, "application/pdf", "कक्ष बैठक व्यवस्था एवं उपस्थिति पत्रक PDF")
                                        onFeedback("कक्ष-वार बैठक व्यवस्था PDF तैयार है।")
                                    }.onFailure { err -> onFeedback(err.localizedMessage ?: "PDF बनाने में त्रुटि हुई।") }
                                },
                                enabled = roomSheets.isNotEmpty(),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("admit_seating_pdf_btn")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("उपस्थिति पत्रक PDF")
                            }

                            OutlinedButton(
                                onClick = {
                                    val auth = DynamicRbacEngine.authorizeAdmitCardOutput(permissions, ReportOutputAction.EXPORT_EXCEL)
                                    if (auth.isFailure) {
                                        onFeedback(auth.exceptionOrNull()?.message ?: REPORT_EXPORT_DENIED_MESSAGE); return@OutlinedButton
                                    }
                                    val csv = ExamTimetableAndAdmitCardEngine.buildRoomSeatingCsv(roomSheets, mpbsePolicy.academicSession)
                                    ExamTimetableAndAdmitCardPdfGenerator.saveCsvFile(context, csv, "SVBP_SeatingChart_${selectedTerm.name}")
                                        .onSuccess { file ->
                                            ExamTimetableAndAdmitCardPdfGenerator.shareFile(context, file, "text/csv", "बैठक व्यवस्था CSV शेयर करें")
                                            onFeedback("बैठक व्यवस्था Excel/CSV तैयार है।")
                                        }.onFailure { err -> onFeedback(err.localizedMessage ?: "CSV त्रुटि।") }
                                },
                                enabled = roomSheets.isNotEmpty(),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("admit_seating_csv_btn")
                            ) {
                                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Seating CSV")
                            }
                        }
                    }
                }
            }

            items(roomSheets, key = { it.roomNo }) { sheet ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${sheet.roomNo} • उपस्थिति पत्रक", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text("${sheet.rows.size} विद्यार्थी", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        HorizontalDivider()
                        sheet.rows.take(8).forEach { r ->
                            Text(
                                text = "सीट ${r.seatNo} | ${r.examRollNo} • ${r.studentName} (कक्षा ${r.classSection}${if (r.streamTag.isNotBlank()) " ${r.streamTag}" else ""})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (sheet.rows.size > 8) {
                            Text("+ ${sheet.rows.size - 8} अन्य विद्यार्थी (पूर्ण सूची हेतु PDF डाउनलोड करें)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            // --- SUB-MODE 1: STUDENT ADMIT CARDS, 75% ATTENDANCE ELIGIBILITY & BULK A4 PRINT ---
            item(key = "admit_print_controls") {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Attendance Eligibility Summary
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${issuableCards.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text("प्रिंट हेतु पात्र", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (below75Count > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$below75Count", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text("<${admitPolicy.minAttendancePercent.toInt()}% उपस्थिति", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$onHoldCount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text("होल्ड (On Hold)", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        // Layout Mode Selector: 2-per-A4 vs 1-per-A4
                        Text("A4 प्रिंट लेआउट (Print Layout Mode)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdmitCardPrintLayout.entries.forEach { layout ->
                                FilterChip(
                                    selected = selectedLayout == layout,
                                    onClick = { selectedLayout = layout },
                                    label = { Text(if (layout == AdmitCardPrintLayout.TWO_PER_A4) "2 कार्ड / A4 (कटिंग लाइन)" else "1 पूर्ण A4 पृष्ठ") },
                                    modifier = Modifier.weight(1f).testTag("admit_layout_${layout.name.lowercase(Locale.ROOT)}")
                                )
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = {
                                    val auth = DynamicRbacEngine.authorizeAdmitCardOutput(permissions, ReportOutputAction.PRINT)
                                    if (auth.isFailure) {
                                        onFeedback(auth.exceptionOrNull()?.message ?: REPORT_EXPORT_DENIED_MESSAGE); return@Button
                                    }
                                    if (issuableCards.isEmpty()) {
                                        onFeedback("प्रिंट करने हेतु कोई पात्र प्रवेश पत्र नहीं है।"); return@Button
                                    }
                                    ExamTimetableAndAdmitCardPdfGenerator.generateAdmitCardsPdf(
                                        context = context,
                                        cards = issuableCards,
                                        layout = selectedLayout,
                                        mpbsePolicy = mpbsePolicy,
                                        admitPolicy = admitPolicy,
                                        fileNamePrefix = "SVBP_BulkAdmit_${selectedTerm.name}_Cls$selectedClass"
                                    ).onSuccess { file ->
                                        ExamTimetableAndAdmitCardPdfGenerator.shareFile(context, file, "application/pdf", "बल्क प्रवेश पत्र A4 PDF प्रिंट / शेयर करें")
                                        onFeedback("${issuableCards.size} विद्यार्थियों के प्रवेश पत्र (${selectedLayout.hindiLabel}) तैयार हैं।")
                                    }.onFailure { err ->
                                        onFeedback(err.localizedMessage ?: "PDF बनाने में त्रुटि हुई।")
                                    }
                                },
                                enabled = issuableCards.isNotEmpty() && !isBusy,
                                modifier = Modifier.heightIn(min = 48.dp).testTag("admit_bulk_pdf_btn")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("बल्क A4 PDF (${issuableCards.size})")
                            }

                            if (canGenerate) {
                                OutlinedButton(
                                    onClick = { showInstructionsDialog = true },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("admit_edit_instructions_btn")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("निर्देश संपादित करें")
                                }
                            }
                        }
                    }
                }
            }

            items(admitCardDataList, key = { it.student.id }) { card ->
                val isHold = card.record.eligibilityEnum == AdmitCardEligibilityStatus.ON_HOLD
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (card.isBelowMinAttendance) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isHold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(card.student.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "रोल: ${card.record.examRollNo} • कक्षा ${card.student.className}-${card.student.section} • ${card.streamDisplay}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "कक्ष: ${card.record.roomNo.ifBlank { "आवंटित नहीं" }}${if (card.record.seatNo > 0) " (सीट ${card.record.seatNo})" else ""} • ${card.entries.size} विषय",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when {
                                    isHold -> MaterialTheme.colorScheme.errorContainer
                                    card.isBelowMinAttendance -> MaterialTheme.colorScheme.tertiaryContainer
                                    else -> MaterialTheme.colorScheme.primaryContainer
                                }
                            ) {
                                Text(
                                    text = "उप. ${card.attendance.percentage}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isHold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (card.isBelowMinAttendance) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "उपस्थिति ${admitPolicy.minAttendancePercent.toInt()}% से कम (${card.attendance.displayRatio}) • स्थिति: ${card.record.eligibilityEnum.hindiLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = { previewCard = card },
                                modifier = Modifier.heightIn(min = 40.dp).testTag("admit_preview_btn_${card.student.id}")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("प्रीव्यू")
                            }

                            Button(
                                onClick = {
                                    val auth = DynamicRbacEngine.authorizeAdmitCardOutput(permissions, ReportOutputAction.EXPORT_PDF)
                                    if (auth.isFailure) {
                                        onFeedback(auth.exceptionOrNull()?.message ?: REPORT_EXPORT_DENIED_MESSAGE); return@Button
                                    }
                                    if (isHold) {
                                        onFeedback("यह प्रवेश पत्र 'होल्ड' पर है। प्रिंट हेतु पहले प्राचार्य अनुमति दें।"); return@Button
                                    }
                                    ExamTimetableAndAdmitCardPdfGenerator.generateAdmitCardsPdf(
                                        context = context,
                                        cards = listOf(card),
                                        layout = selectedLayout,
                                        mpbsePolicy = mpbsePolicy,
                                        admitPolicy = admitPolicy,
                                        fileNamePrefix = "Admit_${card.record.examRollNo}"
                                    ).onSuccess { file ->
                                        ExamTimetableAndAdmitCardPdfGenerator.shareFile(context, file, "application/pdf", "${card.student.name} प्रवेश पत्र PDF")
                                    }.onFailure { err -> onFeedback(err.localizedMessage ?: "PDF त्रुटि।") }
                                },
                                enabled = !isHold,
                                modifier = Modifier.heightIn(min = 40.dp).testTag("admit_single_pdf_btn_${card.student.id}")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF")
                            }

                            if (canOverrideHold) {
                                if (isHold) {
                                    OutlinedButton(
                                        onClick = {
                                            onUpdateEligibility(card.record, AdmitCardEligibilityStatus.ALLOWED_OVERRIDE, "प्राचार्य द्वारा अनुमति दी गई")
                                        },
                                        modifier = Modifier.heightIn(min = 40.dp).testTag("admit_allow_btn_${card.student.id}")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("अनुमति दें (Allow)")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            onUpdateEligibility(card.record, AdmitCardEligibilityStatus.ON_HOLD, "उपस्थिति / प्रशासनिक होल्ड")
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.heightIn(min = 40.dp).testTag("admit_hold_btn_${card.student.id}")
                                    ) {
                                        Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("होल्ड (Hold)")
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

    // --- OFFICIAL WHITE-PAPER ADMIT CARD PREVIEW DIALOG ---
    previewCard?.let { card ->
        AlertDialog(
            onDismissRequest = { previewCard = null },
            modifier = Modifier.testTag("admit_card_preview_dialog"),
            title = { Text("प्रवेश पत्र पूर्वावलोकन (Admit Card Preview)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
            text = {
                ZoomableContainer(
                    testTagPrefix = "admit_preview_dialog_zoom",
                    pillBottomPadding = 6.dp,
                    pillEndPadding = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 44.dp)
                    ) {
                        AdmitCardWhitePaperPreview(card = card, mpbsePolicy = mpbsePolicy, admitPolicy = admitPolicy)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val auth = DynamicRbacEngine.authorizeAdmitCardOutput(permissions, ReportOutputAction.EXPORT_PDF)
                        if (auth.isFailure) {
                            onFeedback(auth.exceptionOrNull()?.message ?: REPORT_EXPORT_DENIED_MESSAGE); return@Button
                        }
                        ExamTimetableAndAdmitCardPdfGenerator.generateAdmitCardsPdf(
                            context = context,
                            cards = listOf(card),
                            layout = selectedLayout,
                            mpbsePolicy = mpbsePolicy,
                            admitPolicy = admitPolicy,
                            fileNamePrefix = "Admit_${card.record.examRollNo}"
                        ).onSuccess { file ->
                            ExamTimetableAndAdmitCardPdfGenerator.shareFile(context, file, "application/pdf", "${card.student.name} प्रवेश पत्र")
                        }.onFailure { err -> onFeedback(err.localizedMessage ?: "PDF त्रुटि।") }
                    },
                    enabled = card.record.eligibilityEnum.isIssuable
                ) {
                    Text("PDF प्रिंट / शेयर")
                }
            },
            dismissButton = {
                TextButton(onClick = { previewCard = null }) { Text("बंद करें") }
            }
        )
    }

    // --- EDITABLE INSTRUCTIONS & 75% ATTENDANCE THRESHOLD DIALOG ---
    if (showInstructionsDialog) {
        EditAdmitCardInstructionsDialog(
            policy = admitPolicy,
            isBusy = isBusy,
            onSave = { updated ->
                onSaveAdmitCardPolicy(updated)
                showInstructionsDialog = false
            },
            onDismiss = { showInstructionsDialog = false }
        )
    }

    // --- LIVE EXAM ROOM ENTRY ADMIT CARD QR SCANNER ---
    if (showQrGateScanner) {
        AdmitCardQrScannerDialog(
            initialTerm = selectedTerm,
            academicSession = mpbsePolicy.academicSession,
            students = students,
            admitCards = admitCards,
            studentStreams = studentStreams,
            schedules = schedules,
            attendanceRecords = attendanceRecords,
            admitPolicy = admitPolicy,
            holidayDatesIso = holidaySet,
            onDismiss = { showQrGateScanner = false }
        )
    }
}

/**
 * Pure-white ink-friendly official Admit Card visual preview card (matching the A4 PDF layout).
 */
@Composable
private fun AdmitCardWhitePaperPreview(
    card: ExamTimetableAndAdmitCardEngine.PersonalizedAdmitCardData,
    mpbsePolicy: MpbseExamPolicyConfig,
    admitPolicy: ExamAdmitCardPolicy
) {
    val photoBitmap = remember(card.student.photoBase64, card.student.photoThumbnailBase64) {
        val raw = card.student.photoBase64.ifBlank { card.student.photoThumbnailBase64 }.trim()
        if (raw.isBlank()) null else runCatching {
            val bytes = Base64.decode(raw.substringAfter("base64,", raw), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, Color(0xFF1E3A8A)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("स्कूल शिक्षा विभाग, मध्यप्रदेश शासन", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                Text(SCHOOL_FULL_NAME_HI, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1E3A8A), textAlign = TextAlign.Center)
                Text("SVBP SANDIPANI HSS SHAJAPUR • UDISE: ${mpbsePolicy.udiseCode}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .background(Color(0xFF1E3A8A), RoundedCornerShape(4.dp))
                        .padding(horizontal = 14.dp, vertical = 3.dp)
                ) {
                    Text("प्रवेश पत्र / ADMIT CARD • ${card.termType.hindiLabel}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }

            HorizontalDivider(color = Color(0xFFCBD5E1))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("रोल नं.: ${card.record.examRollNo}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                    Text("नाम: ${card.student.name}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                    Text("पिता: ${card.student.fatherName.ifBlank { "-" }} | माता: ${card.student.motherName.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF334155))
                    Text("कक्षा: ${card.student.className}-${card.student.section} • ${card.streamDisplay}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF0F172A))
                    Text("जन्म तिथि: ${card.student.dateOfBirth.ifBlank { "-" }} • माध्यम: ${card.mediumDisplay}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF334155))
                    Text("समग्र/PEN: ${listOf(card.student.samagraId, card.student.penNumber).filter { it.isNotBlank() }.joinToString("/").ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF334155))
                    Text("कक्ष/सीट: ${card.record.roomNo.ifBlank { "विद्यालय अनुसार" }}${if (card.record.seatNo > 0) " • सीट ${card.record.seatNo}" else ""}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF1E3A8A))
                }
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 78.dp)
                        .border(1.dp, Color(0xFF1E3A8A))
                        .background(Color(0xFFF8FAFC)),
                    contentAlignment = Alignment.Center
                ) {
                    if (photoBitmap != null) {
                        Image(bitmap = photoBitmap, contentDescription = "विद्यार्थी फोटो", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Text("छात्र\nफोटो", style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B), textAlign = TextAlign.Center)
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFCBD5E1))
            Text("व्यक्तिगत विषय समय-सारिणी (${card.entries.size} पंजीकृत विषय):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1E3A8A))
            if (card.entries.isEmpty()) {
                Text("इस परीक्षा हेतु अभी विषय तिथियाँ निर्धारित नहीं हैं।", style = MaterialTheme.typography.labelSmall, color = Color(0xFF64748B))
            } else {
                card.entries.forEach { e ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (e.serialNo % 2 == 0) Color(0xFFF8FAFC) else Color.White)
                            .padding(vertical = 3.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${e.serialNo}. (${e.subjectCode}) ${e.subjectName}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = Color(0xFF0F172A), modifier = Modifier.weight(1.3f))
                        Text("${e.dateDisplay}\n${e.examTimeWindow}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF334155), textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFCBD5E1))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    val previewInst = if (card.termType == ExamTermType.PRE_BOARD) {
                        DpiPreBoard2026Preset.OFFICIAL_DPI_INSTRUCTIONS_HI
                    } else {
                        admitPolicy.effectiveInstructionsHi
                    }
                    Text(
                        if (card.termType == ExamTermType.PRE_BOARD) "DPI म.प्र. प्रीबोर्ड निर्देश (रिपोर्टिंग 10:30 AM):" else "आवश्यक निर्देश:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E3A8A)
                    )
                    previewInst.forEachIndexed { idx, line ->
                        Text("${idx + 1}. $line", style = MaterialTheme.typography.labelSmall, color = Color(0xFF334155))
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(start = 6.dp)) {
                    Icon(Icons.Default.QrCode2, contentDescription = "Verification QR", tint = Color(0xFF0F172A), modifier = Modifier.size(34.dp))
                    Text("QR Verify", style = MaterialTheme.typography.labelSmall, color = Color(0xFF475569))
                }
            }
        }
    }
}

@Composable
private fun EditAdmitCardInstructionsDialog(
    policy: ExamAdmitCardPolicy,
    isBusy: Boolean,
    onSave: (ExamAdmitCardPolicy) -> Unit,
    onDismiss: () -> Unit
) {
    var hiText by remember { mutableStateOf(policy.effectiveInstructionsHi.joinToString("\n")) }
    var enText by remember { mutableStateOf(policy.effectiveInstructionsEn.joinToString("\n")) }
    var enforce75 by remember { mutableStateOf(policy.enforceAttendance75Flag) }
    var minPctText by remember { mutableStateOf(policy.minAttendancePercent.toInt().toString()) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        modifier = Modifier.testTag("edit_admit_instructions_dialog"),
        title = { Text("प्रवेश पत्र निर्देश एवं 75% नियम", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("75% उपस्थिति पात्रता जांच सक्रिय करें", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = enforce75, onCheckedChange = { enforce75 = it })
                }
                OutlinedTextField(
                    value = minPctText,
                    onValueChange = { minPctText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("न्यूनतम उपस्थिति % (Default 75)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hiText,
                    onValueChange = { hiText = it },
                    label = { Text("हिन्दी निर्देश (प्रति पंक्ति एक निर्देश)") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = enText,
                    onValueChange = { enText = it },
                    label = { Text("English Instructions (One per line)") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val hiList = hiText.lines().map { it.trim() }.filter { it.isNotBlank() }
                    val enList = enText.lines().map { it.trim() }.filter { it.isNotBlank() }
                    val pct = (minPctText.toDoubleOrNull() ?: 75.0).coerceIn(0.0, 100.0)
                    onSave(
                        policy.copy(
                            instructionsHi = hiList.ifEmpty { ExamAdmitCardPolicy.DEFAULT_INSTRUCTIONS_HI },
                            instructionsEn = enList.ifEmpty { ExamAdmitCardPolicy.DEFAULT_INSTRUCTIONS_EN },
                            enforceAttendance75Flag = enforce75,
                            minAttendancePercent = pct
                        )
                    )
                },
                enabled = !isBusy
            ) { Text("सहेजें") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("रद्द करें") }
        }
    )
}
