package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceNoticeStatus
import com.example.data.model.NoticeLanguage
import com.example.data.model.StudentAttendanceNotice
import com.example.util.LowAttendanceAnalyticsEngine
import com.example.util.LowAttendanceExportHelper
import java.util.Locale

/**
 * Dedicated Module: Student Attendance Notice Management.
 * Manages formal 70% low-attendance notices through review, approval, issuing, PDF/Print/WhatsApp/SMS
 * sharing (without false delivery claims), parent acknowledgement, and resolution.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentAttendanceNoticeScreen(
    schoolName: String,
    notices: List<StudentAttendanceNotice>,
    initialStudentIdFilter: String? = null,
    canManageNotices: Boolean,
    isBusy: Boolean,
    statusMessage: String?,
    onBack: () -> Unit,
    onUpdateNotice: (
        notice: StudentAttendanceNotice,
        newStatus: AttendanceNoticeStatus,
        newTitleHi: String,
        newTitleEn: String,
        newBodyHi: String,
        newBodyEn: String,
        newLanguage: NoticeLanguage,
        communicationMethod: String,
        parentAcknowledgement: String,
        followUpDateIso: String,
        remarks: String
    ) -> Unit,
    onDeleteNotice: (String) -> Unit,
    onShowToast: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var statusFilter by remember { mutableStateOf<AttendanceNoticeStatus?>(null) }
    var studentFilterId by remember(initialStudentIdFilter) { mutableStateOf(initialStudentIdFilter.orEmpty()) }
    var editingNotice by remember { mutableStateOf<StudentAttendanceNotice?>(null) }
    var whatsappConfirmNotice by remember { mutableStateOf<StudentAttendanceNotice?>(null) }

    val visibleNotices = remember(notices, statusFilter, studentFilterId) {
        notices.filter { n ->
            (statusFilter == null || n.statusEnum == statusFilter) &&
                (studentFilterId.isBlank() || n.studentId == studentFilterId)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "उपस्थिति सूचना प्रबंधन (Attendance Notices)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "कुल ${visibleNotices.size} सूचनाएं",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notice_mgmt_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                actions = {
                    if (visibleNotices.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                LowAttendanceExportHelper.generateNoticesPdf(
                                    context = context,
                                    schoolName = schoolName,
                                    notices = visibleNotices
                                ).onSuccess { art ->
                                    LowAttendanceExportHelper.shareArtifact(context, art, "Bulk Attendance Notices PDF")
                                    onShowToast("${visibleNotices.size} सूचनाओं की संयुक्त PDF तैयार: ${art.displayName}")
                                }.onFailure {
                                    onShowToast(it.localizedMessage ?: "PDF निर्माण विफल।")
                                }
                            },
                            modifier = Modifier.testTag("notice_mgmt_bulk_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "सभी सूचनाएं PDF डाउनलोड")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .testTag("student_attendance_notice_screen"),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isBusy) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }
            if (!statusMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (studentFilterId.isNotBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("केवल चयनित विद्यार्थी का सूचना इतिहास दिख रहा है।", style = MaterialTheme.typography.labelMedium)
                            TextButton(onClick = { studentFilterId = "" }) { Text("सभी देखें") }
                        }
                    }
                }
            }

            // Status filter chips
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("सभी (${notices.size})") }
                    )
                    AttendanceNoticeStatus.entries.filter { it != AttendanceNoticeStatus.NOTICE_REQUIRED }.forEach { st ->
                        val count = notices.count { it.statusEnum == st }
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = st },
                            label = { Text("${st.labelHi} ($count)", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            if (visibleNotices.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("अभी कोई उपस्थिति सूचना उपलब्ध नहीं है।", fontWeight = FontWeight.SemiBold)
                            Text(
                                "न्यून उपस्थिति विश्लेषण (<70%) स्क्रीन से व्यक्तिगत या बल्क सूचना तैयार करें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(visibleNotices, key = { it.id }) { notice ->
                    NoticeManagementCard(
                        notice = notice,
                        canManage = canManageNotices,
                        onEdit = { editingNotice = notice },
                        onApprove = {
                            onUpdateNotice(
                                notice, AttendanceNoticeStatus.APPROVED,
                                notice.noticeTitleHi, notice.noticeTitleEn,
                                notice.noticeBodyHi, notice.noticeBodyEn,
                                notice.languageEnum, notice.communicationMethod,
                                notice.parentAcknowledgement, notice.followUpDateIso, notice.remarks
                            )
                        },
                        onIssue = {
                            onUpdateNotice(
                                notice, AttendanceNoticeStatus.ISSUED,
                                notice.noticeTitleHi, notice.noticeTitleEn,
                                notice.noticeBodyHi, notice.noticeBodyEn,
                                notice.languageEnum, notice.communicationMethod,
                                notice.parentAcknowledgement, notice.followUpDateIso, notice.remarks
                            )
                        },
                        onDownloadPdf = {
                            LowAttendanceExportHelper.generateNoticesPdf(context, schoolName, listOf(notice))
                                .onSuccess { art ->
                                    LowAttendanceExportHelper.shareArtifact(context, art, "Notice ${notice.noticeNumber}")
                                    onShowToast("सूचना PDF तैयार: ${art.displayName}")
                                }
                                .onFailure { onShowToast(it.localizedMessage ?: "PDF विफल।") }
                        },
                        onPrint = {
                            LowAttendanceExportHelper.generateNoticesPdf(context, schoolName, listOf(notice))
                                .onSuccess { art ->
                                    LowAttendanceExportHelper.printPdfArtifact(context, art, "Attendance Notice ${notice.noticeNumber}")
                                }
                                .onFailure { onShowToast(it.localizedMessage ?: "प्रिंट विफल।") }
                        },
                        onWhatsApp = {
                            val txt = LowAttendanceAnalyticsEngine.buildShareableNoticeText(notice, schoolName)
                            LowAttendanceExportHelper.openWhatsAppForNotice(context, notice.guardianMobile, txt)
                                .onSuccess {
                                    // Honest delivery flow: never claim delivered just because WhatsApp opened!
                                    whatsappConfirmNotice = notice
                                }
                                .onFailure { onShowToast(it.localizedMessage ?: "WhatsApp खोलने में त्रुटि।") }
                        },
                        onSms = {
                            val txt = LowAttendanceAnalyticsEngine.buildShareableNoticeText(notice, schoolName)
                            LowAttendanceExportHelper.openSmsForNotice(context, notice.guardianMobile, txt)
                                .onFailure { onShowToast(it.localizedMessage ?: "SMS ऐप खोलने में त्रुटि।") }
                        },
                        onCopyText = {
                            val txt = LowAttendanceAnalyticsEngine.buildShareableNoticeText(notice, schoolName)
                            clipboard.setText(AnnotatedString(txt))
                            onShowToast("सूचना पाठ कॉपी किया गया।")
                        },
                        onDelete = { onDeleteNotice(notice.id) }
                    )
                }
            }
        }
    }

    // Honest WhatsApp Share Confirmation Dialog (does NOT falsely claim delivered!)
    whatsappConfirmNotice?.let { notice ->
        AlertDialog(
            onDismissRequest = { whatsappConfirmNotice = null },
            title = { Text("WhatsApp प्रेषण पुष्टि (Confirm Sharing)") },
            text = {
                Text(
                    "WhatsApp खोला गया था। WhatsApp खोलने मात्र से संदेश की डिलीवरी सुनिश्चित नहीं होती। " +
                        "क्या आपने वास्तव में अभिभावक (${notice.guardianMobile.ifBlank { "—" }}) को सूचना भेज दी है?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateNotice(
                            notice,
                            AttendanceNoticeStatus.SHARED_WITH_PARENT,
                            notice.noticeTitleHi, notice.noticeTitleEn,
                            notice.noticeBodyHi, notice.noticeBodyEn,
                            notice.languageEnum,
                            "WhatsApp",
                            notice.parentAcknowledgement,
                            notice.followUpDateIso,
                            notice.remarks
                        )
                        whatsappConfirmNotice = null
                    }
                ) {
                    Text("हाँ, प्रेषित चिह्नित करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { whatsappConfirmNotice = null }) {
                    Text("अभी नहीं भेजा")
                }
            }
        )
    }

    // Editable Hindi/English Notice Composer & Status Workflow Dialog
    editingNotice?.let { notice ->
        EditNoticeDialog(
            notice = notice,
            onDismiss = { editingNotice = null },
            onSave = { status, titleHi, titleEn, bodyHi, bodyEn, lang, comm, ack, followUp, remarks ->
                onUpdateNotice(notice, status, titleHi, titleEn, bodyHi, bodyEn, lang, comm, ack, followUp, remarks)
                editingNotice = null
            }
        )
    }
}

@Composable
private fun NoticeManagementCard(
    notice: StudentAttendanceNotice,
    canManage: Boolean,
    onEdit: () -> Unit,
    onApprove: () -> Unit,
    onIssue: () -> Unit,
    onDownloadPdf: () -> Unit,
    onPrint: () -> Unit,
    onWhatsApp: () -> Unit,
    onSms: () -> Unit,
    onCopyText: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = when (notice.statusEnum) {
        AttendanceNoticeStatus.RESOLVED, AttendanceNoticeStatus.ACKNOWLEDGED -> Color(0xFF15803D)
        AttendanceNoticeStatus.ISSUED, AttendanceNoticeStatus.SHARED_WITH_PARENT -> Color(0xFF0369A1)
        AttendanceNoticeStatus.APPROVED -> Color(0xFF4F46E5)
        else -> Color(0xFFB91C1C)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                        text = "${notice.studentName} (${notice.className}-${notice.section})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${notice.noticeNumber} • दिनांक: ${notice.noticeDateIso} • उपस्थिति: ${String.format(Locale.US, "%.1f%%", notice.attendancePercentage)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(color = badgeColor, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = notice.statusEnum.labelHi,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "अभिभावक: ${notice.guardianName.ifBlank { "—" }} • मोबाइल: ${notice.guardianMobile.ifBlank { "—" }} • कार्य दिवस: ${notice.workingDays}, उपस्थित: ${notice.presentDays}, अनुपस्थित: ${notice.absentDays}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (notice.parentAcknowledgement.isNotBlank() || notice.remarks.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = buildString {
                            if (notice.parentAcknowledgement.isNotBlank()) append("पावती: ${notice.parentAcknowledgement}")
                            if (notice.remarks.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append("टिप्पणी: ${notice.remarks}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            // Workflow action row for Authorized Admin/Principal
            if (canManage) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (notice.statusEnum in setOf(AttendanceNoticeStatus.DRAFT, AttendanceNoticeStatus.GENERATED)) {
                        Button(
                            onClick = onApprove,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("स्वीकृत करें (Approve)", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (notice.statusEnum == AttendanceNoticeStatus.APPROVED) {
                        Button(
                            onClick = onIssue,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0369A1)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("जारी करें (Issue)", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("संपादित / स्थिति", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "सूचना हटाएं", tint = Color(0xFFB91C1C), modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Share & Print actions
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(onClick = onDownloadPdf, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onPrint, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("प्रिंट", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onWhatsApp, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFF15803D))
                    Spacer(Modifier.width(4.dp))
                    Text("WhatsApp", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onSms, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SMS", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onCopyText, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("कॉपी", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun EditNoticeDialog(
    notice: StudentAttendanceNotice,
    onDismiss: () -> Unit,
    onSave: (
        AttendanceNoticeStatus, String, String, String, String,
        NoticeLanguage, String, String, String, String
    ) -> Unit
) {
    var status by remember { mutableStateOf(notice.statusEnum) }
    var language by remember { mutableStateOf(notice.languageEnum) }
    var titleHi by remember { mutableStateOf(notice.noticeTitleHi) }
    var titleEn by remember { mutableStateOf(notice.noticeTitleEn) }
    var bodyHi by remember { mutableStateOf(notice.noticeBodyHi) }
    var bodyEn by remember { mutableStateOf(notice.noticeBodyEn) }
    var commMethod by remember { mutableStateOf(notice.communicationMethod) }
    var ack by remember { mutableStateOf(notice.parentAcknowledgement) }
    var followUp by remember { mutableStateOf(notice.followUpDateIso) }
    var remarks by remember { mutableStateOf(notice.remarks) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("सूचना संपादित करें (${notice.noticeNumber})", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text("स्थिति (Status):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AttendanceNoticeStatus.entries.filter { it != AttendanceNoticeStatus.NOTICE_REQUIRED }.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.labelHi, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                item {
                    Text("भाषा (Language):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NoticeLanguage.entries.forEach { l ->
                            FilterChip(
                                selected = language == l,
                                onClick = { language = l },
                                label = { Text(l.labelHi, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = titleHi,
                        onValueChange = { titleHi = it },
                        label = { Text("हिन्दी शीर्षक") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = bodyHi,
                        onValueChange = { bodyHi = it },
                        label = { Text("हिन्दी संदेश (संपादन योग्य)") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = titleEn,
                        onValueChange = { titleEn = it },
                        label = { Text("English Heading") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = bodyEn,
                        onValueChange = { bodyEn = it },
                        label = { Text("English Message (Editable)") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = commMethod,
                        onValueChange = { commMethod = it },
                        label = { Text("संपर्क माध्यम (WhatsApp / Print / SMS / Call)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = ack,
                        onValueChange = { ack = it },
                        label = { Text("अभिभावक पावती / उत्तर (Parent Acknowledgement)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = followUp,
                        onValueChange = { followUp = it },
                        label = { Text("फॉलो-अप दिनांक (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = remarks,
                        onValueChange = { remarks = it },
                        label = { Text("टिप्पणी (Remarks)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(status, titleHi, titleEn, bodyHi, bodyEn, language, commMethod, ack, followUp, remarks) }
            ) {
                Text("सहेजें")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("रद्द करें") }
        }
    )
}
