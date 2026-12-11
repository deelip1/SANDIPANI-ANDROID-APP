package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BusCrossRouteRequest
import com.example.data.model.CrossRouteRequestStatus
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.AmberLeaveContainer
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.util.IstDateTimeHelper

/**
 * Principal/Admin screen to assign verified `linkedStudentIds` to Parent accounts
 * (supporting multiple officially linked children) and Student accounts (single self link).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParentStudentLinkingScreen(
    staffProfiles: List<StaffProfile>,
    allStudents: List<Student>,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit,
    onSaveLinks: (
        targetUid: String,
        targetName: String,
        targetEmail: String,
        targetRole: StaffRole,
        newLinkedIds: List<String>,
        previousLinkedIds: List<String>
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val familyAccounts = remember(staffProfiles) {
        staffProfiles.filter {
            val r = StaffRole.safeValueOf(it.role)
            r == StaffRole.PARENT || r == StaffRole.STUDENT
        }.sortedBy { it.displayName.lowercase() }
    }
    val studentById = remember(allStudents) { allStudents.associateBy { it.id } }

    var editingAccount by remember { mutableStateOf<StaffProfile?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var studentSearch by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("अभिभावक / विद्यार्थी सत्यापित लिंकिंग", fontWeight = FontWeight.Bold)
                        Text(
                            text = "Verified Parent & Student Privacy Linking",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("parent_linking_back_btn")) {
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isBusy) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                if (!statusMessage.isNullOrBlank()) {
                    item {
                        Surface(color = EmeraldPresentContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(statusMessage, color = OnEmeraldPresentContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = onClearFeedback) { Text("ठीक") }
                            }
                        }
                    }
                }
                if (!errorMessage.isNullOrBlank()) {
                    item {
                        Surface(color = CrimsonAbsentContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(errorMessage, color = CrimsonAbsent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = onClearFeedback) { Text("बंद करें") }
                            }
                        }
                    }
                }

                if (familyAccounts.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Text(
                                text = "अभी कोई Parent या Student खाता स्वीकृत नहीं है। पहले User Approvals / Staff Roles में भूमिका 'Parent' या 'Student' सेट करें।",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(familyAccounts, key = { it.userId.ifBlank { it.id.ifBlank { it.email } } }) { acct ->
                        val acctUid = acct.userId.ifBlank { acct.id }
                        val r = StaffRole.safeValueOf(acct.role)
                        val linkedNames = acct.linkedStudentIds.mapNotNull { sid ->
                            studentById[sid]?.let { "${it.name} (${it.className}-${it.section})" }
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("family_link_card_$acctUid"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = acct.displayName.ifBlank { acct.email },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${r.hindiLabel} • ${acct.email}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            editingAccount = acct
                                            selectedIds = acct.linkedStudentIds.toSet()
                                            studentSearch = ""
                                        },
                                        modifier = Modifier.testTag("edit_links_btn_$acctUid")
                                    ) {
                                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("लिंक करें (${acct.linkedStudentIds.size})")
                                    }
                                }
                                Text(
                                    text = if (linkedNames.isEmpty()) {
                                        "कोई विद्यार्थी लिंक नहीं है"
                                    } else {
                                        "लिंक्ड विद्यार्थी: ${linkedNames.joinToString(", ")}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (linkedNames.isEmpty()) CrimsonAbsent else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    editingAccount?.let { acct ->
        val r = StaffRole.safeValueOf(acct.role)
        val isSingleOnly = r == StaffRole.STUDENT
        val filteredStudents = remember(allStudents, studentSearch) {
            val q = studentSearch.trim().lowercase()
            if (q.isEmpty()) allStudents.take(80)
            else allStudents.filter {
                it.name.lowercase().contains(q) ||
                    it.scholarNo.lowercase().contains(q) ||
                    it.className.lowercase().contains(q) ||
                    it.fatherName.lowercase().contains(q) ||
                    it.mobileNumber.contains(q)
            }.take(80)
        }

        AlertDialog(
            onDismissRequest = { editingAccount = null },
            title = {
                Text("${acct.displayName.ifBlank { acct.email }} • ${if (isSingleOnly) "1 विद्यार्थी चुनें" else "बच्चे चुनें"}")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = studentSearch,
                        onValueChange = { studentSearch = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        label = { Text("नाम, कक्षा, पिता का नाम या मोबाइल खोजें") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredStudents, key = { it.id }) { stu ->
                            val checked = stu.id in selectedIds
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { nowChecked ->
                                        selectedIds = if (isSingleOnly) {
                                            if (nowChecked) setOf(stu.id) else emptySet()
                                        } else {
                                            if (nowChecked) selectedIds + stu.id else selectedIds - stu.id
                                        }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${stu.name} (${stu.className}-${stu.section})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "पिता: ${stu.fatherName.ifBlank { "-" }} • प्रवेश क्र.: ${stu.scholarNo.ifBlank { "-" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveLinks(
                            acct.userId.ifBlank { acct.id },
                            acct.displayName,
                            acct.email,
                            r,
                            selectedIds.toList(),
                            acct.linkedStudentIds
                        )
                        editingAccount = null
                    }
                ) { Text("सत्यापित लिंक सहेजें (${selectedIds.size})") }
            },
            dismissButton = {
                TextButton(onClick = { editingAccount = null }) { Text("रद्द करें") }
            }
        )
    }
}

/**
 * Principal/Admin screen to review, approve, or reject Special Cross-Route Bus Attendance Requests.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusCrossRouteApprovalScreen(
    requests: List<BusCrossRouteRequest>,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit,
    onReviewRequest: (BusCrossRouteRequest, Boolean, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val todayIst = remember { IstDateTimeHelper.todayIsoIst() }
    var filter by remember { mutableStateOf("PENDING") }
    var reviewDialog by remember { mutableStateOf<Pair<BusCrossRouteRequest, Boolean>?>(null) }
    var remarks by remember { mutableStateOf("") }

    val filtered = remember(requests, filter, todayIst) {
        when (filter) {
            "PENDING" -> requests.filter { it.effectiveStatusForDate(todayIst) == CrossRouteRequestStatus.PENDING }
            "APPROVED" -> requests.filter { it.effectiveStatusForDate(todayIst) == CrossRouteRequestStatus.APPROVED }
            "USED" -> requests.filter { it.statusEnum == CrossRouteRequestStatus.USED }
            else -> requests
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("अन्य-रूट विशेष बस अनुमतियाँ", fontWeight = FontWeight.Bold)
                        Text(
                            text = "Cross-Route Bus Attendance Approvals (Single Trip)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("cross_route_admin_back_btn")) {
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isBusy) item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                if (!statusMessage.isNullOrBlank()) {
                    item {
                        Surface(color = EmeraldPresentContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(statusMessage, color = OnEmeraldPresentContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = onClearFeedback) { Text("ठीक") }
                            }
                        }
                    }
                }
                if (!errorMessage.isNullOrBlank()) {
                    item {
                        Surface(color = CrimsonAbsentContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(errorMessage, color = CrimsonAbsent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = onClearFeedback) { Text("बंद करें") }
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "PENDING" to "लंबित",
                            "APPROVED" to "स्वीकृत",
                            "USED" to "उपयोग पूर्ण",
                            "ALL" to "सभी (${requests.size})"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = filter == key,
                                onClick = { filter = key },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Text(
                                text = "चयनित श्रेणी में कोई अन्य-रूट बस अनुरोध नहीं है।",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { req ->
                        val effStatus = req.effectiveStatusForDate(todayIst)
                        val (bg, fg) = when (effStatus) {
                            CrossRouteRequestStatus.APPROVED -> EmeraldPresentContainer to OnEmeraldPresentContainer
                            CrossRouteRequestStatus.REJECTED -> CrimsonAbsentContainer to CrimsonAbsent
                            CrossRouteRequestStatus.USED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            CrossRouteRequestStatus.EXPIRED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                            CrossRouteRequestStatus.PENDING -> AmberLeaveContainer to AmberLeave
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cross_route_req_card_${req.id}"),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.DirectionsBus, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = "${req.studentName} (${req.className}-${req.section})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = effStatus.hindiLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = fg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "आवंटित रूट: ${req.assignedBusRouteNo.ifBlank { "कोई नहीं" }} → अनुरोधित बस: ${req.requestedBusNumber} (${req.requestedBusRouteNo})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "तिथि: ${IstDateTimeHelper.formatDateDdMmYyyyIst(req.dateIso)} • यात्रा: ${req.tripTypeEnum.hindiLabel}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "अनुरोधकर्ता: ${req.requestedByName} (${StaffRole.safeValueOf(req.requestedByRole).hindiLabel}) • कारण: ${req.reason}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (req.reviewedByName.isNotBlank()) {
                                    Text(
                                        text = "निर्णय: ${req.reviewedByName}${if (req.reviewerRemarks.isNotBlank()) " — ${req.reviewerRemarks}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (effStatus == CrossRouteRequestStatus.PENDING) {
                                    HorizontalDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                remarks = ""
                                                reviewDialog = req to true
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("approve_cross_route_btn_${req.id}")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("एकल यात्रा स्वीकृत")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                remarks = ""
                                                reviewDialog = req to false
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAbsent),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("reject_cross_route_btn_${req.id}")
                                        ) {
                                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("अस्वीकृत करें")
                                        }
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

    reviewDialog?.let { (req, approve) ->
        AlertDialog(
            onDismissRequest = { reviewDialog = null },
            title = { Text(if (approve) "विशेष एकल-यात्रा स्वीकृत करें" else "विशेष बस अनुरोध अस्वीकृत करें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${req.studentName} → बस ${req.requestedBusNumber} (${req.requestedBusRouteNo}) • ${req.dateIso}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (approve) {
                        Text(
                            text = "यह अनुमति केवल इसी विद्यार्थी, इसी बस रूट और इसी एकल यात्रा के लिए मान्य होगी तथा उपस्थिति दर्ज होते ही स्वतः समाप्त हो जाएगी।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text(if (approve) "टिप्पणी (वैकल्पिक)" else "अस्वीकृति का कारण (अनिवार्य)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewRequest(req, approve, remarks)
                        reviewDialog = null
                    },
                    enabled = approve || remarks.trim().length >= 3
                ) { Text(if (approve) "स्वीकृत करें" else "अस्वीकृत करें") }
            },
            dismissButton = {
                TextButton(onClick = { reviewDialog = null }) { Text("रद्द करें") }
            }
        )
    }
}
