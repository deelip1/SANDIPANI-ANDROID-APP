package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Student
import com.example.util.AttendanceApprovalDecision
import com.example.util.AttendanceApprovalEngine
import com.example.util.AttendanceApprovalFilter
import com.example.util.AttendanceApprovalStatus
import com.example.util.AttendanceApprovalTab
import com.example.util.AttendanceSubmissionDisplaySummary
import com.example.util.AttendanceSyncStatus
import com.example.util.TransportWingFilter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceApprovalScreen(
    attendanceRecords: List<AttendanceRecord>,
    students: List<Student>,
    currentUserId: String,
    canApproveAttendance: Boolean,
    academicSession: String,
    isBusy: Boolean,
    onReviewDecision: (
        record: AttendanceRecord,
        decision: AttendanceApprovalDecision,
        remark: String
    ) -> Unit,
    onBack: () -> Unit,
    onRepairStuckAdminRecords: ((List<AttendanceRecord>, (Int, String?) -> Unit) -> Unit)? = null
) {
    BackHandler { onBack() }

    var filter by remember { mutableStateOf(AttendanceApprovalFilter(tab = AttendanceApprovalTab.PENDING)) }
    var showFilterPanel by remember { mutableStateOf(false) }
    var selectedSummary by remember { mutableStateOf<AttendanceSubmissionDisplaySummary?>(null) }
    var pendingReasonDialog by remember {
        mutableStateOf<Pair<AttendanceSubmissionDisplaySummary, AttendanceApprovalDecision>?>(null)
    }
    var reasonInput by remember { mutableStateOf("") }
    var repairFeedback by remember { mutableStateOf<String?>(null) }

    val syncedRecords = remember(attendanceRecords) {
        attendanceRecords.filter { AttendanceSyncStatus.safeValueOf(it.syncStatus) != AttendanceSyncStatus.LOCAL_OFFLINE }
    }
    val stuckAdminRecords = remember(syncedRecords) {
        syncedRecords.filter { AttendanceApprovalEngine.isStuckAdminPendingRecord(it) }
    }
    val tabCounts = remember(syncedRecords) {
        mapOf(
            AttendanceApprovalTab.PENDING to syncedRecords.count {
                AttendanceApprovalEngine.resolveApprovalStatus(it) == AttendanceApprovalStatus.PENDING_APPROVAL
            },
            AttendanceApprovalTab.APPROVED to syncedRecords.count {
                AttendanceApprovalEngine.resolveApprovalStatus(it) == AttendanceApprovalStatus.APPROVED
            },
            AttendanceApprovalTab.RETURNED to syncedRecords.count {
                AttendanceApprovalEngine.resolveApprovalStatus(it) == AttendanceApprovalStatus.RETURNED_FOR_CORRECTION
            },
            AttendanceApprovalTab.REJECTED to syncedRecords.count {
                AttendanceApprovalEngine.resolveApprovalStatus(it) == AttendanceApprovalStatus.REJECTED
            },
            AttendanceApprovalTab.ALL to syncedRecords.size
        )
    }
    val filteredList = remember(attendanceRecords, filter, students) {
        AttendanceApprovalEngine.filterSubmissions(
            records = attendanceRecords,
            filter = filter,
            allStudents = students
        )
    }
    val availableClasses = remember(syncedRecords) {
        syncedRecords.map { it.className.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "उपस्थिति अनुमोदन (Attendance Approval)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "लंबित: ${tabCounts[AttendanceApprovalTab.PENDING] ?: 0} • सत्र $academicSession",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("attendance_approval_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showFilterPanel = !showFilterPanel },
                        modifier = Modifier.testTag("toggle_approval_filters_btn")
                    ) {
                        Icon(Icons.Filled.FilterList, contentDescription = "Toggle Filters")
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
        ) {
            if (!canApproveAttendance) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            "केवल पढ़ने की अनुमति (Read-only): आपके खाते में attendance.approve अनुमति सक्रिय नहीं है।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (canApproveAttendance && stuckAdminRecords.isNotEmpty() && onRepairStuckAdminRecords != null) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repair_stuck_admin_attendance_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "एडमिन / प्राचार्य द्वारा दर्ज ${stuckAdminRecords.size} पुराने उपस्थिति रिकॉर्ड लंबित (Pending) स्थिति में अटके हैं।",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Button(
                            onClick = {
                                onRepairStuckAdminRecords(stuckAdminRecords) { repaired, err ->
                                    repairFeedback = if (err != null) {
                                        "त्रुटि: $err"
                                    } else {
                                        "$repaired एडमिन उपस्थिति रिकॉर्ड तुरंत APPROVED व LOCKED किए गए।"
                                    }
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("repair_stuck_admin_attendance_btn")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("स्टक एडमिन उपस्थिति सुधारें (${stuckAdminRecords.size} Auto-Approve)")
                        }
                    }
                }
            }

            repairFeedback?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { repairFeedback = null }) { Text("ठीक है") }
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = filter.tab.ordinal,
                edgePadding = 12.dp
            ) {
                AttendanceApprovalTab.entries.forEach { tab ->
                    val count = tabCounts[tab] ?: 0
                    Tab(
                        selected = filter.tab == tab,
                        onClick = { filter = filter.copy(tab = tab) },
                        modifier = Modifier.testTag("approval_tab_${tab.name.lowercase()}"),
                        text = {
                            Text("${tab.labelEn} ($count)", maxLines = 1)
                        }
                    )
                }
            }

            if (showFilterPanel) {
                AttendanceApprovalFilterCard(
                    filter = filter,
                    availableClasses = availableClasses,
                    onFilterChange = { filter = it },
                    onClearFilters = {
                        filter = AttendanceApprovalFilter(tab = filter.tab)
                    }
                )
            }

            if (filteredList.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Filled.FactCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "इस श्रेणी में कोई उपस्थिति सबमिशन उपलब्ध नहीं है।",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "केवल सर्वर पर सिंक की गई उपस्थिति ही अनुमोदन कतार में दिखाई देती है।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredList, key = { it.record.id.ifBlank { "${it.record.dateIso}_${it.record.className}_${it.record.section}" } }) { summary ->
                        AttendanceSubmissionApprovalCard(
                            summary = summary,
                            isOwnSubmission = currentUserId.isNotBlank() &&
                                summary.record.resolvedMarkedByUid.equals(currentUserId, ignoreCase = true),
                            canApproveAttendance = canApproveAttendance,
                            isBusy = isBusy,
                            onInspect = { selectedSummary = summary },
                            onApprove = {
                                onReviewDecision(summary.record, AttendanceApprovalDecision.APPROVE, "Approved")
                            },
                            onReturn = {
                                reasonInput = ""
                                pendingReasonDialog = summary to AttendanceApprovalDecision.RETURN_FOR_CORRECTION
                            },
                            onReject = {
                                reasonInput = ""
                                pendingReasonDialog = summary to AttendanceApprovalDecision.REJECT
                            }
                        )
                    }
                }
            }
        }
    }

    // Complete Student-Wise Detail Modal
    selectedSummary?.let { summary ->
        val classStudents = remember(summary, students) {
            students.filter {
                it.className.trim().equals(summary.record.className.trim(), ignoreCase = true) &&
                    it.section.trim().equals(summary.record.section.trim(), ignoreCase = true)
            }.sortedBy { it.rollNo.toIntOrNull() ?: Int.MAX_VALUE }
        }
        val isOwnSubmission = currentUserId.isNotBlank() &&
            summary.record.resolvedMarkedByUid.equals(currentUserId, ignoreCase = true)

        AttendanceSubmissionDetailDialog(
            summary = summary,
            classStudents = classStudents,
            isOwnSubmission = isOwnSubmission,
            canApproveAttendance = canApproveAttendance,
            isBusy = isBusy,
            onDismiss = { selectedSummary = null },
            onApprove = {
                onReviewDecision(summary.record, AttendanceApprovalDecision.APPROVE, "Approved after student-wise verification")
                selectedSummary = null
            },
            onReturn = {
                selectedSummary = null
                reasonInput = ""
                pendingReasonDialog = summary to AttendanceApprovalDecision.RETURN_FOR_CORRECTION
            },
            onReject = {
                selectedSummary = null
                reasonInput = ""
                pendingReasonDialog = summary to AttendanceApprovalDecision.REJECT
            }
        )
    }

    // Mandatory Reason Dialog for Return for Correction / Reject
    pendingReasonDialog?.let { (summary, decision) ->
        val isReturn = decision == AttendanceApprovalDecision.RETURN_FOR_CORRECTION
        AlertDialog(
            onDismissRequest = { pendingReasonDialog = null },
            icon = {
                Icon(
                    if (isReturn) Icons.AutoMirrored.Filled.Undo else Icons.Filled.Cancel,
                    contentDescription = null,
                    tint = if (isReturn) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(if (isReturn) "सुधार हेतु वापस भेजें (Return)" else "उपस्थिति अस्वीकृत करें (Reject)")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "कक्षा ${summary.record.className}-${summary.record.section} • दिनांक ${summary.record.dateIso}",
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (isReturn) {
                            "रिकॉर्ड शिक्षक के लिए पुनः संपादन हेतु अनलॉक हो जाएगा और उन्हें कारण सहित सूचना भेजी जाएगी।"
                        } else {
                            "रिकॉर्ड और अनुमोदन इतिहास सुरक्षित रहेगा (हटाया नहीं जाएगा) तथा शिक्षक को अस्वीकृति का कारण भेजा जाएगा।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { reasonInput = it },
                        label = { Text("अनिवार्य कारण / टिप्पणी (कम से कम 3 अक्षर)") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("approval_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewDecision(summary.record, decision, reasonInput.trim())
                        pendingReasonDialog = null
                    },
                    enabled = reasonInput.trim().length >= 3 && !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isReturn) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_approval_reason_btn")
                ) {
                    Text(if (isReturn) "वापस भेजें" else "अस्वीकृत करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingReasonDialog = null }) { Text("रद्द करें") }
            }
        )
    }
}

@Composable
private fun AttendanceApprovalFilterCard(
    filter: AttendanceApprovalFilter,
    availableClasses: List<String>,
    onFilterChange: (AttendanceApprovalFilter) -> Unit,
    onClearFilters: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("फ़िल्टर (Filters)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                TextButton(onClick = onClearFilters) { Text("साफ़ करें") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filter.dateFromIso,
                    onValueChange = { onFilterChange(filter.copy(dateFromIso = it)) },
                    label = { Text("From (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = filter.dateToIso,
                    onValueChange = { onFilterChange(filter.copy(dateToIso = it)) },
                    label = { Text("To (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filter.teacherQuery,
                    onValueChange = { onFilterChange(filter.copy(teacherQuery = it)) },
                    label = { Text("कक्षा शिक्षक खोजें") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = filter.section,
                    onValueChange = { onFilterChange(filter.copy(section = it.uppercase())) },
                    label = { Text("सेक्शन") },
                    singleLine = true,
                    modifier = Modifier.width(100.dp)
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TransportWingFilter.entries, key = { it.name }) { wing ->
                    FilterChip(
                        selected = filter.wing == wing,
                        onClick = { onFilterChange(filter.copy(wing = wing)) },
                        label = { Text(wing.labelHi) }
                    )
                }
            }
            if (availableClasses.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = filter.className.isBlank(),
                            onClick = { onFilterChange(filter.copy(className = "")) },
                            label = { Text("सभी कक्षाएँ") }
                        )
                    }
                    items(availableClasses, key = { it }) { cls ->
                        FilterChip(
                            selected = filter.className.equals(cls, ignoreCase = true),
                            onClick = { onFilterChange(filter.copy(className = cls)) },
                            label = { Text("कक्षा $cls") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceSubmissionApprovalCard(
    summary: AttendanceSubmissionDisplaySummary,
    isOwnSubmission: Boolean,
    canApproveAttendance: Boolean,
    isBusy: Boolean,
    onInspect: () -> Unit,
    onApprove: () -> Unit,
    onReturn: () -> Unit,
    onReject: () -> Unit
) {
    val rec = summary.record
    val tsFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    val submittedAt = rec.submittedAtMillis.takeIf { it > 0L } ?: rec.updatedAt?.toDate()?.time ?: 0L
    val isConflict = summary.syncStatus == AttendanceSyncStatus.CONFLICT_FLAGGED
    val canAct = canApproveAttendance && !isOwnSubmission && !isBusy &&
        summary.approvalStatus != AttendanceApprovalStatus.APPROVED

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onInspect() }
            .testTag("approval_card_${rec.className}_${rec.section}_${rec.dateIso}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = if (isConflict) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null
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
                        "कक्षा ${rec.className}-${rec.section} • ${rec.dateIso}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "शिक्षक: ${rec.markedByName.ifBlank { "Class Teacher" }} • ${summary.wing.labelHi}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AssistChip(
                    onClick = onInspect,
                    label = { Text(summary.approvalStatus.labelHi) }
                )
            }

            if (isConflict) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Text(
                            "Sync Conflict Flagged — कृपया विद्यार्थी-वार सूची जाँच कर निर्णय लें।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Attendance Metrics Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricMiniBox("कुल", "${summary.enrolledCount}")
                MetricMiniBox("उपस्थित", "${summary.presentCount}")
                MetricMiniBox("अनुपस्थित", "${summary.absentCount}")
                MetricMiniBox("अवकाश", "${summary.approvedLeaveCount + summary.sickCount}")
                MetricMiniBox("प्रतिशत", String.format(Locale.US, "%.1f%%", summary.attendancePercent))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "सिंक: ${summary.syncStatus.labelEn}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (submittedAt > 0L) {
                    Text(
                        "सबमिट: ${tsFmt.format(Date(submittedAt))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (rec.approvalRemark.isNotBlank()) {
                Text(
                    "टिप्पणी (${rec.approvedByName.ifBlank { "Approver" }}): ${rec.approvalRemark}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (isOwnSubmission && canApproveAttendance && summary.approvalStatus == AttendanceApprovalStatus.PENDING_APPROVAL) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.GppMaybe, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Text(
                        "सुरक्षा नियम: स्वयं की दर्ज उपस्थिति आप अनुमोदित नहीं कर सकते।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onInspect,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("विवरण देखें", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (canAct) {
                    Button(
                        onClick = onApprove,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("approve_btn_${rec.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Approve", maxLines = 1)
                    }
                }
            }
            if (canAct) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onReturn,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("return_btn_${rec.id}")
                    ) {
                        Text("Return (सुधार हेतु)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onReject,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reject_btn_${rec.id}")
                    ) {
                        Text("Reject (अस्वीकृत)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniBox(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AttendanceSubmissionDetailDialog(
    summary: AttendanceSubmissionDisplaySummary,
    classStudents: List<Student>,
    isOwnSubmission: Boolean,
    canApproveAttendance: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onApprove: () -> Unit,
    onReturn: () -> Unit,
    onReject: () -> Unit
) {
    val rec = summary.record
    val studentById = remember(classStudents) { classStudents.associateBy { it.id } }
    val rows = remember(rec.entries, classStudents) {
        val known = classStudents.map { st ->
            Triple(
                st.rollNo.ifBlank { "-" },
                st.name,
                AttendanceStatus.safeValueOf(rec.entries[st.id] ?: AttendanceStatus.PRESENT.name)
            )
        }
        val extra = rec.entries.keys
            .filter { !studentById.containsKey(it) }
            .map { id -> Triple("-", id, AttendanceStatus.safeValueOf(rec.entries[id])) }
        known + extra
    }
    var showHistory by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("कक्षा ${rec.className}-${rec.section} • ${rec.dateIso}", fontWeight = FontWeight.Bold)
                Text(
                    "शिक्षक: ${rec.markedByName} • स्थिति: ${summary.approvalStatus.labelHi}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricMiniBox("कुल", "${summary.enrolledCount}")
                    MetricMiniBox("उपस्थित", "${summary.presentCount}")
                    MetricMiniBox("अनुपस्थित", "${summary.absentCount}")
                    MetricMiniBox("अवकाश", "${summary.approvedLeaveCount + summary.sickCount}")
                    MetricMiniBox("%", String.format(Locale.US, "%.1f%%", summary.attendancePercent))
                }
                HorizontalDivider()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(rows) { (roll, name, status) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "$roll. $name",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                status.hindiLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = when (status) {
                                    AttendanceStatus.PRESENT -> MaterialTheme.colorScheme.primary
                                    AttendanceStatus.ABSENT -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.tertiary
                                }
                            )
                        }
                    }
                }
                if (rec.parsedApprovalHistory.isNotEmpty()) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showHistory = !showHistory },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "अनुमोदन इतिहास (${rec.parsedApprovalHistory.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            if (showHistory) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null
                        )
                    }
                    if (showHistory) {
                        rec.parsedApprovalHistory.takeLast(5).forEach { entry ->
                            Text(
                                "• ${entry.action} — ${entry.actorName} (${entry.actorRole}): ${entry.remark.ifBlank { "-" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (isOwnSubmission && canApproveAttendance) {
                    Text(
                        "सुरक्षा प्रतिबंध: आप अपनी स्वयं की सबमिट की गई उपस्थिति को अनुमोदित नहीं कर सकते।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            if (canApproveAttendance && !isOwnSubmission && summary.approvalStatus != AttendanceApprovalStatus.APPROVED) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onReturn, enabled = !isBusy) { Text("Return") }
                    TextButton(onClick = onReject, enabled = !isBusy) {
                        Text("Reject", color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = onApprove, enabled = !isBusy) { Text("Approve") }
                }
            } else {
                TextButton(onClick = onDismiss) { Text("बंद करें") }
            }
        },
        dismissButton = {
            if (canApproveAttendance && !isOwnSubmission && summary.approvalStatus != AttendanceApprovalStatus.APPROVED) {
                TextButton(onClick = onDismiss) { Text("बंद करें") }
            }
        }
    )
}
