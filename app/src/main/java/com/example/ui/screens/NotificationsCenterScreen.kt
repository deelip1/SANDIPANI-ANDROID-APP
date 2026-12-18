package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountStatus
import com.example.data.model.AppNotification
import com.example.data.model.AppNotificationType
import com.example.data.model.NotificationExpiryPreset
import com.example.data.model.TeacherRegistration
import com.example.ui.components.NotificationExpirySelectorCard
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.OnSaffronContainer
import com.example.ui.theme.SaffronContainer
import com.example.util.TestLabRegistrationDetector
import com.example.util.UnifiedTeacherRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotificationsCenterScreen(
    notifications: List<AppNotification>,
    registrations: List<TeacherRegistration>,
    currentUserUid: String,
    isAdminOrPrincipal: Boolean,
    adminNotificationEmails: List<String>,
    onMarkRead: (AppNotification) -> Unit,
    onMarkAllRead: () -> Unit,
    onOpenTeacherApproval: () -> Unit,
    onQuickApproveRegistration: (TeacherRegistration) -> Unit,
    onQuickRejectRegistration: (TeacherRegistration) -> Unit,
    onQuickDeleteRegistration: (TeacherRegistration) -> Unit,
    onDeleteNotification: (AppNotification) -> Unit = {},
    onOpenAnnouncements: () -> Unit,
    approvedTeachers: List<UnifiedTeacherRecord> = emptyList(),
    onSendAdminNotification: (
        targetAudience: String,
        targetUid: String,
        title: String,
        message: String,
        isInfinite: Boolean,
        expiresAtMillis: Long,
        expiryLabel: String,
        onDone: (Boolean) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onBack: () -> Unit,
    currentZoomLabel: String? = null,
    onOpenZoomDialog: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val dateFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    val regByUid = registrations.associateBy { it.resolvedUid }
    val regByEmail = registrations
        .filter { it.email.isNotBlank() }
        .associateBy { it.email.trim().lowercase(Locale.ROOT) }
    var showComposeDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "सूचना केंद्र (Notifications)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val unreadCount = notifications.count { !it.isReadBy(currentUserUid) }
                        Text(
                            text = if (unreadCount > 0) "$unreadCount अपठित (Unread)" else "सभी सूचनाएँ पढ़ी जा चुकी हैं (All Read)",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                actions = {
                    if (onOpenZoomDialog != null) {
                        IconButton(
                            onClick = onOpenZoomDialog,
                            modifier = Modifier.testTag("notifications_zoom_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FormatSize,
                                contentDescription = "ऐप ज़ूम स्तर (${currentZoomLabel ?: "100%"}) / App Zoom",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    if (notifications.any { !it.isReadBy(currentUserUid) }) {
                        TextButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier.testTag("notifications_mark_all_read")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "सभी पढ़े",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onOpenAnnouncements,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("स्कूल सूचनाएं / अलर्ट", maxLines = 1)
                        }
                        if (isAdminOrPrincipal) {
                            Button(
                                onClick = onOpenTeacherApproval,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("शिक्षक अनुमोदन पैनल", maxLines = 1)
                            }
                        }
                    }
                    if (isAdminOrPrincipal) {
                        Button(
                            onClick = { showComposeDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("admin_compose_notification_button")
                        ) {
                            Icon(Icons.Default.AddAlert, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("नई सूचना भेजें (Send Expiring / Infinite Notification)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (notifications.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsNone,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "कोई नया नोटिफिकेशन नहीं है (No Notifications Yet)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "नए शिक्षक पंजीयन, स्वीकृति और खाता अपडेट यहाँ स्वतः दिखाई देंगे।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(notifications, key = { it.id }) { notif ->
                    val isUnread = !notif.isReadBy(currentUserUid)
                    val matchedReg = regByUid[notif.relatedRegistrationUid]
                        ?: notif.applicantEmail.trim().lowercase(Locale.ROOT)
                            .takeIf { it.isNotBlank() }
                            ?.let { regByEmail[it] }
                    val statusEnum = matchedReg?.statusEnum ?: AccountStatus.safeValueOf(notif.approvalStatus)
                    val badgeColor = when (statusEnum) {
                        AccountStatus.PENDING_APPROVAL -> Color(0xFFD97706)
                        AccountStatus.APPROVED -> Color(0xFF15803D)
                        AccountStatus.REJECTED -> MaterialTheme.colorScheme.error
                        AccountStatus.INACTIVE -> Color(0xFF64748B)
                    }
                    val isTestLabBot = remember(notif, matchedReg) {
                        TestLabRegistrationDetector.isAutomatedTestLabNotification(notif, matchedReg)
                    }

                    Card(
                        onClick = { onMarkRead(notif) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUnread) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notification_card_${notif.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Top metadata row: notification icon + status badge (+ Test Lab Bot tag) + delete button
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("notification_metadata_row_${notif.id}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = if (isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .align(Alignment.CenterVertically)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = badgeColor.copy(alpha = 0.14f),
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    ) {
                                        Text(
                                            text = statusEnum.englishLabel.uppercase(),
                                            color = badgeColor,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (isTestLabBot) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            modifier = Modifier
                                                .align(Alignment.CenterVertically)
                                                .testTag("notification_test_lab_bot_badge_${notif.id}")
                                        ) {
                                            Text(
                                                text = TestLabRegistrationDetector.TEST_LAB_BOT_TAG,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                if (notif.id.isNotBlank()) {
                                    IconButton(
                                        onClick = { onDeleteNotification(notif) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("delete_notification_${notif.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "नोटिफिकेशन हटाएं",
                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = notif.title.ifBlank { notif.typeEnum.englishLabel },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("notification_title_${notif.id}")
                            )

                            if (notif.applicantName.isNotBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Name: ${notif.applicantName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    if (notif.applicantEmail.isNotBlank()) {
                                        Text("Email: ${notif.applicantEmail}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (notif.applicantMobile.isNotBlank()) {
                                        Text("Mobile: ${notif.applicantMobile}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (notif.applicantDesignation.isNotBlank()) {
                                        Text("Designation: ${notif.applicantDesignation}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (notif.requestedSubject.isNotBlank()) {
                                        Text("Subject: ${notif.requestedSubject}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }

                            if (notif.message.isNotBlank()) {
                                Text(
                                    text = notif.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val timeLabel = if (notif.createdAtMillis > 0L) {
                                dateFmt.format(Date(notif.createdAtMillis))
                            } else "Just now"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "दिनांक व समय: $timeLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (notif.isInfinite) EmeraldPresentContainer else SaffronContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (notif.isInfinite) Icons.Default.AllInclusive else Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = if (notif.isInfinite) OnEmeraldPresentContainer else OnSaffronContainer,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = if (notif.isInfinite) {
                                                "स्थायी (Infinite)"
                                            } else {
                                                notif.expiryLabel.ifBlank {
                                                    "समाप्ति: ${SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(notif.expiresAtMillis))}"
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (notif.isInfinite) OnEmeraldPresentContainer else OnSaffronContainer
                                        )
                                    }
                                }
                            }

                            // Quick Admin/Principal actions right inside the registration notification card
                            if (isAdminOrPrincipal && notif.typeEnum == AppNotificationType.NEW_TEACHER_REGISTRATION) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            onMarkRead(notif)
                                            onOpenTeacherApproval()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("VIEW PROFILE", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (matchedReg != null && matchedReg.statusEnum == AccountStatus.PENDING_APPROVAL) {
                                        Button(
                                            onClick = {
                                                onMarkRead(notif)
                                                onQuickApproveRegistration(matchedReg)
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("APPROVE", style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onMarkRead(notif)
                                                onQuickRejectRegistration(matchedReg)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                            Spacer(Modifier.width(4.dp))
                                            Text("REJECT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    if (matchedReg != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onMarkRead(notif)
                                                onQuickDeleteRegistration(matchedReg)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("DELETE", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    if (adminNotificationEmails.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = {
                                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                                    data = Uri.parse("mailto:${adminNotificationEmails.joinToString(",")}")
                                                    putExtra(Intent.EXTRA_SUBJECT, "New Teacher Registration Pending Approval: ${notif.applicantName}")
                                                    putExtra(
                                                        Intent.EXTRA_TEXT,
                                                        "New Teacher Registration Pending Approval\n\n" +
                                                            "Name: ${notif.applicantName}\n" +
                                                            "Email: ${notif.applicantEmail}\n" +
                                                            "Mobile: ${notif.applicantMobile}\n" +
                                                            "Designation: ${notif.applicantDesignation}\n" +
                                                            "Subject: ${notif.requestedSubject}\n" +
                                                            "Date: $timeLabel\n" +
                                                            "Status: ${statusEnum.englishLabel}"
                                                    )
                                                }
                                                runCatching { context.startActivity(intent) }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("EMAIL", style = MaterialTheme.typography.labelSmall)
                                        }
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

    if (showComposeDialog) {
        var title by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var sendToAllStaff by remember { mutableStateOf(true) }
        var pickedTeacherUid by remember { mutableStateOf("") }
        var expiryPreset by remember { mutableStateOf(NotificationExpiryPreset.INFINITE) }
        var customExpiryDateIso by remember { mutableStateOf("") }
        val activeUidTeachers = remember(approvedTeachers) {
            approvedTeachers.filter { it.authUid.isNotBlank() }
        }

        AlertDialog(
            onDismissRequest = { showComposeDialog = false },
            title = { Text("नई सूचना भेजें (Send Notification)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = sendToAllStaff,
                            onClick = { sendToAllStaff = true; pickedTeacherUid = "" },
                            label = { Text("सभी स्टाफ") }
                        )
                        FilterChip(
                            selected = !sendToAllStaff,
                            onClick = {
                                sendToAllStaff = false
                                if (pickedTeacherUid.isBlank()) {
                                    pickedTeacherUid = activeUidTeachers.firstOrNull()?.authUid.orEmpty()
                                }
                            },
                            label = { Text("चयनित शिक्षक") }
                        )
                    }
                    if (!sendToAllStaff && activeUidTeachers.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(activeUidTeachers.take(25), key = { it.canonicalKey }) { t ->
                                FilterChip(
                                    selected = pickedTeacherUid == t.authUid,
                                    onClick = { pickedTeacherUid = t.authUid },
                                    label = { Text(t.fullName) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("शीर्षक (Title)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("compose_notif_title_input")
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("संदेश (Message)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("compose_notif_message_input")
                    )
                    NotificationExpirySelectorCard(
                        selectedPreset = expiryPreset,
                        onSelectPreset = {
                            expiryPreset = it
                            customExpiryDateIso = ""
                        },
                        title = "सूचना समाप्ति / स्थायी समय"
                    )
                    OutlinedTextField(
                        value = customExpiryDateIso,
                        onValueChange = { customExpiryDateIso = it },
                        label = { Text("या कस्टम समाप्ति दिनांक (YYYY-MM-DD, वैकल्पिक)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("compose_notif_custom_expiry_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        val customMillis = customExpiryDateIso.trim().takeIf { it.length == 10 }?.let { raw ->
                            runCatching {
                                val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(raw)
                                Calendar.getInstance().apply {
                                    time = parsed ?: return@runCatching null
                                    set(Calendar.HOUR_OF_DAY, 23)
                                    set(Calendar.MINUTE, 59)
                                    set(Calendar.SECOND, 59)
                                }.timeInMillis
                            }.getOrNull()
                        }
                        val isInf = customMillis == null && expiryPreset == NotificationExpiryPreset.INFINITE
                        val expMillis = customMillis ?: expiryPreset.computeExpiresAtMillis(now)
                        val expLabel = if (customMillis != null) {
                            "समाप्ति: ${customExpiryDateIso.trim()}"
                        } else {
                            expiryPreset.hindiLabel
                        }
                        onSendAdminNotification(
                            if (sendToAllStaff) "APPROVED_STAFF" else "USER",
                            if (sendToAllStaff) "" else pickedTeacherUid,
                            title.trim(),
                            message.trim(),
                            isInf,
                            expMillis,
                            expLabel
                        ) { ok ->
                            if (ok) showComposeDialog = false
                        }
                    },
                    enabled = title.isNotBlank() && message.isNotBlank() && (sendToAllStaff || pickedTeacherUid.isNotBlank()),
                    modifier = Modifier.testTag("confirm_send_admin_notification_button")
                ) {
                    Text("भेजें (Send)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showComposeDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }
}
