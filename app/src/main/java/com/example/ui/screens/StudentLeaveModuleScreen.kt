package com.example.ui.screens

import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Send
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.LeaveApplicationStatus
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentLeaveApplication
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.util.IstDateTimeHelper
import com.example.util.LeaveAttendanceIntegrationEngine
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentLeaveModuleScreen(
    role: StaffRole,
    actorName: String,
    linkedStudents: List<Student>,
    leaveApplications: List<StudentLeaveApplication>,
    classTeacherAssignments: List<ClassTeacherAssignment>,
    holidayDatesIso: List<String>,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit,
    onSubmitLeave: (
        student: Student,
        startDateIso: String,
        endDateIso: String,
        reason: String,
        assignedTeacherUid: String,
        assignedTeacherName: String,
        attachmentName: String,
        attachmentMime: String,
        attachmentBase64: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onApproveLeave: (StudentLeaveApplication, String) -> Unit,
    onRejectLeave: (StudentLeaveApplication, String) -> Unit,
    onResolveConflictDate: (StudentLeaveApplication, String, Boolean, String) -> Unit,
    onCancelApprovedLeave: (StudentLeaveApplication, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val isFamilyUser = role.isStudentOrParent
    val canReviewLeaves = !role.isStudentOrParent && !role.isTransportStaff

    var selectedChildIdx by remember { mutableIntStateOf(0) }
    val todayIst = remember { IstDateTimeHelper.todayIsoIst() }
    var startDateIso by remember { mutableStateOf(todayIst) }
    var endDateIso by remember { mutableStateOf(todayIst) }
    var reasonText by remember { mutableStateOf("") }
    var attachmentName by remember { mutableStateOf("") }
    var attachmentMime by remember { mutableStateOf("") }
    var attachmentBase64 by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }

    // Reviewer dialogs
    var reviewTarget by remember { mutableStateOf<Pair<StudentLeaveApplication, Boolean>?>(null) }
    var reviewRemarks by remember { mutableStateOf("") }
    var cancelTarget by remember { mutableStateOf<StudentLeaveApplication?>(null) }
    var cancelReason by remember { mutableStateOf("") }
    var conflictTarget by remember { mutableStateOf<Triple<StudentLeaveApplication, String, Boolean>?>(null) }
    var conflictReason by remember { mutableStateOf("") }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                if (bytes.size <= 200_000) {
                    attachmentName = uri.lastPathSegment?.substringAfterLast('/')?.take(80) ?: "document"
                    attachmentMime = mime
                    attachmentBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                } else {
                    attachmentName = "फ़ाइल 200KB से बड़ी है (छोटी फ़ाइल चुनें)"
                    attachmentBase64 = ""
                }
            }
        }
    }

    val durationBreakdown = remember(startDateIso, endDateIso, holidayDatesIso) {
        LeaveAttendanceIntegrationEngine.computeWorkingDays(
            startDateIso = startDateIso,
            endDateIso = endDateIso,
            holidayDatesIso = holidayDatesIso
        )
    }

    val filteredLeaves = remember(leaveApplications, statusFilter) {
        when (statusFilter) {
            "PENDING" -> leaveApplications.filter { it.statusEnum == LeaveApplicationStatus.PENDING }
            "APPROVED" -> leaveApplications.filter { it.statusEnum == LeaveApplicationStatus.APPROVED }
            "CONFLICTS" -> leaveApplications.filter { it.hasAttendanceConflicts }
            "REJECTED" -> leaveApplications.filter { it.statusEnum == LeaveApplicationStatus.REJECTED }
            "CANCELLED" -> leaveApplications.filter { it.statusEnum == LeaveApplicationStatus.CANCELLED }
            else -> leaveApplications
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("विद्यार्थी अवकाश प्रबंधन", fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isFamilyUser) "Student Leave Application & Status" else "Leave Approvals & Attendance Sync",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("leave_module_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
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
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isBusy) {
                    item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                }
                if (!statusMessage.isNullOrBlank()) {
                    item {
                        Surface(
                            color = EmeraldPresentContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = statusMessage,
                                    color = OnEmeraldPresentContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onClearFeedback) { Text("ठीक") }
                            }
                        }
                    }
                }
                if (!errorMessage.isNullOrBlank()) {
                    item {
                        Surface(
                            color = CrimsonAbsentContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = errorMessage,
                                    color = CrimsonAbsent,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onClearFeedback) { Text("बंद करें") }
                            }
                        }
                    }
                }

                // A. APPLY LEAVE FORM (For Parent & Student with verified linked student)
                if (isFamilyUser) {
                    item {
                        val selectedStudent = linkedStudents.getOrNull(selectedChildIdx)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("leave_apply_form_card"),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.EventNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "नया अवकाश आवेदन (Apply for Leave)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (selectedStudent == null) {
                                    Text(
                                        text = "आपका खाता अभी किसी सत्यापित विद्यार्थी से लिंक नहीं है। कृपया प्राचार्य/एडमिन से संपर्क करें।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CrimsonAbsent
                                    )
                                } else {
                                    if (linkedStudents.size > 1) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            linkedStudents.forEachIndexed { idx, stu ->
                                                FilterChip(
                                                    selected = idx == selectedChildIdx,
                                                    onClick = { selectedChildIdx = idx },
                                                    label = { Text("${stu.name} (${stu.className}-${stu.section})") }
                                                )
                                            }
                                        }
                                    }

                                    // Auto-filled student metadata
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "विद्यार्थी: ${selectedStudent.name}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "कक्षा: ${selectedStudent.className}-${selectedStudent.section} • प्रवेश क्रमांक: ${selectedStudent.scholarNo.ifBlank { "-" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    // Date inputs (YYYY-MM-DD) + Quick preset chips
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = startDateIso,
                                            onValueChange = { startDateIso = it },
                                            label = { Text("प्रारंभ दिनांक (YYYY-MM-DD)") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("leave_start_date_input")
                                        )
                                        OutlinedTextField(
                                            value = endDateIso,
                                            onValueChange = { endDateIso = it },
                                            label = { Text("अंतिम दिनांक (YYYY-MM-DD)") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("leave_end_date_input")
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val tomorrowIso = remember(todayIst) { addDaysIst(todayIst, 1) }
                                        val plus2Iso = remember(todayIst) { addDaysIst(todayIst, 2) }
                                        FilterChip(
                                            selected = startDateIso == todayIst && endDateIso == todayIst,
                                            onClick = { startDateIso = todayIst; endDateIso = todayIst },
                                            label = { Text("आज (1 दिन)") }
                                        )
                                        FilterChip(
                                            selected = startDateIso == tomorrowIso && endDateIso == tomorrowIso,
                                            onClick = { startDateIso = tomorrowIso; endDateIso = tomorrowIso },
                                            label = { Text("कल (1 दिन)") }
                                        )
                                        FilterChip(
                                            selected = startDateIso == todayIst && endDateIso == plus2Iso,
                                            onClick = { startDateIso = todayIst; endDateIso = plus2Iso },
                                            label = { Text("3 दिन") }
                                        )
                                    }

                                    // Auto-calculated Working Days Breakdown
                                    Surface(
                                        color = if (durationBreakdown.isValid) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else CrimsonAbsentContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            if (durationBreakdown.isValid) {
                                                Text(
                                                    text = "कुल दिन: ${durationBreakdown.totalCalendarDays} • लागू विद्यालय कार्यदिवस: ${durationBreakdown.totalWorkingDays} दिन",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (durationBreakdown.excludedSundays.isNotEmpty() || durationBreakdown.excludedHolidays.isNotEmpty()) {
                                                    Text(
                                                        text = "रविवार (${durationBreakdown.excludedSundays.size}) व घोषित अवकाश (${durationBreakdown.excludedHolidays.size}) स्वतः बाहर रखे गए।",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            } else {
                                                Text(
                                                    text = durationBreakdown.errorMessage,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = CrimsonAbsent
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = reasonText,
                                        onValueChange = { reasonText = it },
                                        label = { Text("अवकाश का कारण (अनिवार्य / Mandatory Reason)") },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("leave_reason_input")
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = { docPicker.launch(arrayOf("image/*", "application/pdf")) },
                                            modifier = Modifier.testTag("leave_attach_doc_btn")
                                        ) {
                                            Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (attachmentName.isBlank()) "दस्तावेज़ संलग्न करें (वैकल्पिक)" else attachmentName.take(24))
                                        }
                                    }

                                    val matchedClassTeacher = classTeacherAssignments.firstOrNull {
                                        it.active &&
                                            it.className.equals(selectedStudent.className, ignoreCase = true) &&
                                            it.section.equals(selectedStudent.section, ignoreCase = true)
                                    }

                                    Button(
                                        onClick = {
                                            onSubmitLeave(
                                                selectedStudent,
                                                startDateIso.trim(),
                                                endDateIso.trim(),
                                                reasonText.trim(),
                                                matchedClassTeacher?.teacherAuthUid.orEmpty(),
                                                matchedClassTeacher?.teacherName.orEmpty(),
                                                attachmentName,
                                                attachmentMime,
                                                attachmentBase64
                                            ) {
                                                reasonText = ""
                                                attachmentName = ""
                                                attachmentMime = ""
                                                attachmentBase64 = ""
                                            }
                                        },
                                        enabled = !isBusy && durationBreakdown.isValid && reasonText.trim().length >= 5,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("submit_leave_application_btn")
                                    ) {
                                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("अवकाश आवेदन सबमिट करें (Submit Application)")
                                    }
                                }
                            }
                        }
                    }
                }

                // B. FILTER CHIPS
                item {
                    val pendingCount = leaveApplications.count { it.statusEnum == LeaveApplicationStatus.PENDING }
                    val conflictCount = leaveApplications.count { it.hasAttendanceConflicts }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "ALL" to "सभी (${leaveApplications.size})",
                            "PENDING" to "लंबित ($pendingCount)",
                            "APPROVED" to "स्वीकृत",
                            "CONFLICTS" to "संघर्ष ($conflictCount)",
                            "REJECTED" to "अस्वीकृत",
                            "CANCELLED" to "रद्द"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = statusFilter == key,
                                onClick = { statusFilter = key },
                                label = { Text(label) },
                                modifier = Modifier.testTag("leave_filter_${key.lowercase()}")
                            )
                        }
                    }
                }

                // C. LEAVE APPLICATIONS LIST
                if (filteredLeaves.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "चयनित फ़िल्टर में कोई अवकाश आवेदन नहीं मिला।",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(filteredLeaves, key = { it.id }) { leave ->
                        val st = leave.statusEnum
                        val (badgeBg, badgeFg) = when (st) {
                            LeaveApplicationStatus.APPROVED -> EmeraldPresentContainer to OnEmeraldPresentContainer
                            LeaveApplicationStatus.REJECTED -> CrimsonAbsentContainer to CrimsonAbsent
                            LeaveApplicationStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                            LeaveApplicationStatus.PENDING -> AmberLeaveContainer to AmberLeave
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("leave_item_card_${leave.id}"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${leave.studentName} • कक्षा ${leave.className}-${leave.section}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "प्रवेश क्र.: ${leave.admissionNo.ifBlank { "-" }} • आवेदक: ${leave.applicantName} (${StaffRole.safeValueOf(leave.applicantRole).hindiLabel})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = st.hindiLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "तिथि: ${IstDateTimeHelper.formatDateDdMmYyyyIst(leave.startDateIso)} से ${IstDateTimeHelper.formatDateDdMmYyyyIst(leave.endDateIso)} (${leave.totalWorkingDays} कार्यदिवस / कुल ${leave.totalCalendarDays} दिन)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "कारण: ${leave.reason}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (leave.submittedDateTimeIst.isNotBlank()) {
                                    Text(
                                        text = "आवेदन समय: ${leave.submittedDateTimeIst}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (leave.reviewedByName.isNotBlank()) {
                                    Text(
                                        text = "समीक्षा: ${leave.reviewedByName}${if (leave.reviewerRemarks.isNotBlank()) " — ${leave.reviewerRemarks}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                // Attendance Conflicts Box (NEVER silently overwrites!)
                                if (leave.hasAttendanceConflicts) {
                                    Surface(
                                        color = AmberLeaveContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(Icons.Default.Warning, contentDescription = null, tint = AmberLeave, modifier = Modifier.size(18.dp))
                                                Text(
                                                    text = "उपस्थिति संघर्ष समीक्षा आवश्यक (${leave.conflictDates.size} तिथि)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AmberLeave
                                                )
                                            }
                                            leave.conflictDates.forEach { cDate ->
                                                val detail = leave.conflictDetails[cDate].orEmpty()
                                                Text(
                                                    text = "• ${IstDateTimeHelper.formatDateDdMmYyyyIst(cDate)}: $detail",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                                if (canReviewLeaves) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                conflictReason = ""
                                                                conflictTarget = Triple(leave, cDate, false)
                                                            }
                                                        ) { Text("पूर्व उपस्थिति रखें") }
                                                        Button(
                                                            onClick = {
                                                                conflictReason = ""
                                                                conflictTarget = Triple(leave, cDate, true)
                                                            }
                                                        ) { Text("स्वीकृत अवकाश करें") }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Reviewer Action Buttons (Class Teacher / Substitute / Principal / Admin ONLY)
                                if (canReviewLeaves && st == LeaveApplicationStatus.PENDING) {
                                    HorizontalDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                reviewRemarks = ""
                                                reviewTarget = leave to true
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("approve_leave_btn_${leave.id}")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("स्वीकृत करें")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                reviewRemarks = ""
                                                reviewTarget = leave to false
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAbsent),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("reject_leave_btn_${leave.id}")
                                        ) {
                                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("अस्वीकृत करें")
                                        }
                                    }
                                }

                                if (canReviewLeaves && st == LeaveApplicationStatus.APPROVED) {
                                    OutlinedButton(
                                        onClick = {
                                            cancelReason = ""
                                            cancelTarget = leave
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAbsent),
                                        modifier = Modifier.testTag("cancel_approved_leave_btn_${leave.id}")
                                    ) {
                                        Text("स्वीकृत अवकाश रद्द करें (Cancel & Revert)")
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    // Approve / Reject Dialog
    reviewTarget?.let { (targetLeave, isApprove) ->
        AlertDialog(
            onDismissRequest = { reviewTarget = null },
            title = {
                Text(if (isApprove) "अवकाश स्वीकृत करें (Approve Leave)" else "अवकाश अस्वीकृत करें (Reject Leave)")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${targetLeave.studentName} (${targetLeave.className}-${targetLeave.section}) • ${targetLeave.totalWorkingDays} कार्यदिवस",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (isApprove) {
                        Text(
                            text = "स्वीकृत करने पर सभी कार्यदिवसों में 'स्वीकृत अवकाश (Approved Leave)' स्वतः दर्ज होगा। पहले से दर्ज उपस्थिति को ओवरराइट नहीं किया जाएगा — संघर्ष चिह्नित होगा।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = reviewRemarks,
                        onValueChange = { reviewRemarks = it },
                        label = { Text(if (isApprove) "टिप्पणी (वैकल्पिक)" else "अस्वीकृति का कारण (अनिवार्य)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isApprove) onApproveLeave(targetLeave, reviewRemarks)
                        else onRejectLeave(targetLeave, reviewRemarks)
                        reviewTarget = null
                    },
                    enabled = isApprove || reviewRemarks.trim().length >= 3
                ) { Text(if (isApprove) "स्वीकृत करें" else "अस्वीकृत करें") }
            },
            dismissButton = {
                TextButton(onClick = { reviewTarget = null }) { Text("रद्द करें") }
            }
        )
    }

    // Cancel Approved Leave Dialog
    cancelTarget?.let { targetLeave ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("स्वीकृत अवकाश रद्द करें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "इस अवकाश से जुड़ी 'स्वीकृत अवकाश' प्रविष्टियाँ सुरक्षित रूप से हटा दी जाएंगी और ऑडिट लॉग दर्ज होगा।",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text("रद्द करने का कारण (अनिवार्य)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelApprovedLeave(targetLeave, cancelReason)
                        cancelTarget = null
                    },
                    enabled = cancelReason.trim().length >= 3
                ) { Text("पुष्टि करें") }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("बंद करें") }
            }
        )
    }

    // Conflict Resolution Dialog
    conflictTarget?.let { (targetLeave, dateIso, replaceWithApproved) ->
        AlertDialog(
            onDismissRequest = { conflictTarget = null },
            title = {
                Text(if (replaceWithApproved) "स्वीकृत अवकाश से बदलें ($dateIso)" else "पूर्व उपस्थिति सुरक्षित रखें ($dateIso)")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = targetLeave.conflictDetails[dateIso].orEmpty(),
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = conflictReason,
                        onValueChange = { conflictReason = it },
                        label = { Text("समाधान टिप्पणी (ऑडिट इतिहास हेतु)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResolveConflictDate(targetLeave, dateIso, replaceWithApproved, conflictReason)
                        conflictTarget = null
                    }
                ) { Text("पुष्टि करें") }
            },
            dismissButton = {
                TextButton(onClick = { conflictTarget = null }) { Text("बंद करें") }
            }
        )
    }
}

private fun addDaysIst(baseIso: String, deltaDays: Int): String {
    val cal = IstDateTimeHelper.parseCalendarIst(baseIso) ?: return baseIso
    cal.add(Calendar.DAY_OF_MONTH, deltaDays)
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = IstDateTimeHelper.istTimeZone
    }
    return fmt.format(cal.time)
}
