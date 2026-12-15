package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AnnouncementAudience
import com.example.data.model.AnnouncementExpiryPreset
import com.example.data.model.AnnouncementPriority
import com.example.data.model.SchoolAnnouncement
import com.example.data.model.StaffRole
import com.example.ui.components.resolveAlertBannerPalette
import com.example.ui.theme.LocalAppThemeOption
import com.example.util.CommunicationBroadcastHelper
import kotlinx.coroutines.delay

/**
 * Real-Time School-Wide Urgent Announcements & Emergency Alerts Center.
 * - Principal/Admin: Compose and instantly broadcast Emergency/Urgent/Info alerts to all registered user dashboards
 *   via Firestore real-time snapshot listeners + Android high-priority system notifications.
 * - All Users (Teachers, Staff, Students, Parents, Drivers/Conductors): View live announcements filtered by priority.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchoolAnnouncementsScreen(
    schoolName: String,
    announcements: List<SchoolAnnouncement>,
    effectiveRole: StaffRole,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onBroadcastAnnouncement: (
        title: String,
        message: String,
        priority: AnnouncementPriority,
        audience: AnnouncementAudience,
        pinned: Boolean,
        expiresAtMillis: Long,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onToggleActive: (SchoolAnnouncement, Boolean) -> Unit,
    onTogglePinned: (SchoolAnnouncement, Boolean) -> Unit,
    onUpdateExpiry: (SchoolAnnouncement, Long) -> Unit = { _, _ -> },
    onDeleteAnnouncement: (SchoolAnnouncement) -> Unit,
    onShareToWhatsApp: (String) -> Unit,
    currentUserUid: String = ""
) {
    BackHandler(onBack = onBack)

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(announcements) {
        nowMillis = System.currentTimeMillis()
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val canPostNotices = isPrincipalOrAdmin || effectiveRole == StaffRole.TEACHER
    val quickTemplates = remember(isPrincipalOrAdmin) {
        if (isPrincipalOrAdmin) {
            CommunicationBroadcastHelper.PRINCIPAL_QUICK_TEMPLATES
        } else {
            CommunicationBroadcastHelper.TEACHER_QUICK_TEMPLATES
        }
    }

    var titleInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }
    var selectedPriority by remember { mutableStateOf(if (isPrincipalOrAdmin) AnnouncementPriority.URGENT else AnnouncementPriority.INFO) }
    var selectedAudience by remember { mutableStateOf(AnnouncementAudience.ALL) }
    var pinToTop by remember { mutableStateOf(isPrincipalOrAdmin) }
    var selectedExpiryPreset by remember { mutableStateOf(AnnouncementExpiryPreset.DAYS_3) }
    var customExpiryDate by remember { mutableStateOf(CommunicationBroadcastHelper.defaultCustomExpiryDateIso()) }
    var customExpiryTime by remember { mutableStateOf("23:59") }
    var filterPriority by remember { mutableStateOf<AnnouncementPriority?>(null) }
    var pendingDelete by remember { mutableStateOf<SchoolAnnouncement?>(null) }
    var editingExpiryNotice by remember { mutableStateOf<SchoolAnnouncement?>(null) }

    val resolvedExpiryMillis = remember(selectedExpiryPreset, customExpiryDate, customExpiryTime, nowMillis) {
        CommunicationBroadcastHelper.computeExpiryMillis(
            preset = selectedExpiryPreset,
            customDateIso = customExpiryDate,
            customTimeHm = customExpiryTime,
            nowMillis = nowMillis
        )
    }

    val roleScopedList = remember(announcements, effectiveRole, isPrincipalOrAdmin, currentUserUid, nowMillis) {
        CommunicationBroadcastHelper.filterAndSortAnnouncementsForRole(
            announcements = announcements,
            role = effectiveRole,
            includeInactiveForAdmin = isPrincipalOrAdmin,
            nowMillis = nowMillis
        )
    }

    val displayedList = remember(roleScopedList, filterPriority) {
        if (filterPriority == null) roleScopedList
        else roleScopedList.filter { it.priorityEnum == filterPriority }
    }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("प्रसारण सूचना हटाएँ?", fontWeight = FontWeight.Bold) },
            text = {
                Text("\"${target.title}\" को Firestore से स्थायी रूप से हटा दिया जाएगा। यह सभी उपयोगकर्ताओं के डैशबोर्ड से हट जाएगी।")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDelete = null
                        onDeleteAnnouncement(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_announcement_button")
                ) {
                    Text("हटाएँ")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    if (editingExpiryNotice != null) {
        val target = editingExpiryNotice!!
        var editPreset by remember(target.id) { mutableStateOf(AnnouncementExpiryPreset.DAYS_3) }
        var editDate by remember(target.id) { mutableStateOf(CommunicationBroadcastHelper.defaultCustomExpiryDateIso()) }
        var editTime by remember(target.id) { mutableStateOf("23:59") }
        val editResolvedMillis = CommunicationBroadcastHelper.computeExpiryMillis(
            preset = editPreset,
            customDateIso = editDate,
            customTimeHm = editTime,
            nowMillis = System.currentTimeMillis()
        )
        AlertDialog(
            onDismissRequest = { editingExpiryNotice = null },
            title = { Text("स्वतः समाप्ति दिनांक व समय बदलें", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = target.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AnnouncementExpiryPreset.entries) { preset ->
                            FilterChip(
                                selected = editPreset == preset,
                                onClick = { editPreset = preset },
                                label = { Text(preset.hindiLabel) }
                            )
                        }
                    }
                    if (editPreset == AnnouncementExpiryPreset.CUSTOM) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = editDate,
                                onValueChange = { editDate = it },
                                label = { Text("दिनांक (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                            OutlinedTextField(
                                value = editTime,
                                onValueChange = { editTime = it },
                                label = { Text("समय (HH:mm)") },
                                singleLine = true,
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                    }
                    Text(
                        text = if (editResolvedMillis != null) {
                            CommunicationBroadcastHelper.formatExpiryLabel(editResolvedMillis)
                        } else {
                            "कृपया भविष्य की मान्य दिनांक (YYYY-MM-DD) व समय (HH:mm) दर्ज करें।"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (editResolvedMillis != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editResolvedMillis != null) {
                            editingExpiryNotice = null
                            onUpdateExpiry(target, editResolvedMillis)
                        }
                    },
                    enabled = editResolvedMillis != null
                ) {
                    Text("समाप्ति सहेजें")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingExpiryNotice = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "नोटिस एवं सूचना पट्ट (Notices & Announcements)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (canPostNotices) {
                                "प्राचार्य व शिक्षक सभी होम स्क्रीन पर रियल-टाइम नोटिस पोस्ट करें"
                            } else {
                                "प्राचार्य एवं शिक्षकों द्वारा पोस्ट की गई नवीनतम विद्यालय सूचनाएँ"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("announcements_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("school_announcements_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Principal/Admin & Teacher Real-Time Notice / Announcement Composer
            if (canPostNotices) {
                item {
                    val isEmergencySelected = selectedPriority == AnnouncementPriority.EMERGENCY
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isEmergencySelected) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            if (isEmergencySelected) 1.5.dp else 1.dp,
                            if (isEmergencySelected) MaterialTheme.colorScheme.error.copy(alpha = 0.60f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("principal_broadcast_composer_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isEmergencySelected) Icons.Default.WarningAmber else Icons.Default.Campaign,
                                    contentDescription = null,
                                    tint = if (isEmergencySelected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isPrincipalOrAdmin) {
                                            "नया नोटिस / रियल-टाइम ब्रॉडकास्ट पोस्ट करें"
                                        } else {
                                            "शिक्षक नोटिस / कक्षा सूचना पोस्ट करें (Post Notice)"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "पोस्ट होते ही सभी उपयोगकर्ताओं के होम स्क्रीन पर लाइव दिखाई देगा",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = "त्वरित टेम्पलेट (Quick Templates):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(quickTemplates) { tpl ->
                                    FilterChip(
                                        selected = titleInput == tpl.title,
                                        onClick = {
                                            titleInput = tpl.title
                                            messageInput = tpl.message
                                            selectedPriority = tpl.priority
                                            selectedAudience = tpl.audience
                                            pinToTop = tpl.priority != AnnouncementPriority.INFO
                                        },
                                        label = { Text(tpl.label) }
                                    )
                                }
                            }

                            Text(
                                text = "प्राथमिकता स्तर (Priority):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AnnouncementPriority.entries) { prio ->
                                    FilterChip(
                                        selected = selectedPriority == prio,
                                        onClick = { selectedPriority = prio },
                                        label = { Text(prio.hindiLabel) },
                                        modifier = Modifier.testTag("broadcast_priority_${prio.name}")
                                    )
                                }
                            }

                            Text(
                                text = "लक्षित उपयोगकर्ता (Target Audience):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AnnouncementAudience.entries) { aud ->
                                    FilterChip(
                                        selected = selectedAudience == aud,
                                        onClick = { selectedAudience = aud },
                                        label = { Text(aud.hindiLabel) },
                                        modifier = Modifier.testTag("broadcast_audience_${aud.name}")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = titleInput,
                                onValueChange = { titleInput = it },
                                label = { Text("सूचना / अलर्ट का शीर्षक *") },
                                placeholder = { Text("उदा. आपातकालीन अवकाश सूचना / बस समय परिवर्तन") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("broadcast_title_input")
                            )

                            OutlinedTextField(
                                value = messageInput,
                                onValueChange = { messageInput = it },
                                label = { Text("विस्तृत संदेश *") },
                                placeholder = { Text("सभी विद्यार्थियों, शिक्षकों और अभिभावकों हेतु आवश्यक संदेश लिखें...") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("broadcast_message_input")
                            )

                            // Required Auto-Disappear Expiry Date & Time selector
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "स्वतः समाप्ति दिनांक व समय (Auto-Disappear Expiry) *:",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(AnnouncementExpiryPreset.entries) { preset ->
                                        FilterChip(
                                            selected = selectedExpiryPreset == preset,
                                            onClick = { selectedExpiryPreset = preset },
                                            label = { Text("${preset.hindiLabel} (${preset.englishLabel})") },
                                            modifier = Modifier.testTag("broadcast_expiry_preset_${preset.name}")
                                        )
                                    }
                                }
                                if (selectedExpiryPreset == AnnouncementExpiryPreset.CUSTOM) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = customExpiryDate,
                                            onValueChange = { customExpiryDate = it },
                                            label = { Text("समाप्ति दिनांक (YYYY-MM-DD)") },
                                            placeholder = { Text("2027-01-25") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1.25f)
                                                .testTag("broadcast_custom_expiry_date")
                                        )
                                        OutlinedTextField(
                                            value = customExpiryTime,
                                            onValueChange = { customExpiryTime = it },
                                            label = { Text("समय (HH:mm)") },
                                            placeholder = { Text("18:00") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(0.75f)
                                                .testTag("broadcast_custom_expiry_time")
                                        )
                                    }
                                }
                                Text(
                                    text = if (resolvedExpiryMillis != null) {
                                        "शीर्ष बैनर से स्वतः हटेगा: ${CommunicationBroadcastHelper.formatBroadcastTime(resolvedExpiryMillis)} (नोटिस केंद्र में इतिहास सुरक्षित रहेगा)"
                                    } else {
                                        "कृपया भविष्य की मान्य दिनांक (YYYY-MM-DD) और समय (HH:mm) दर्ज करें।"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (resolvedExpiryMillis != null) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "डैशबोर्ड के शीर्ष पर पिन करें (Pin to Top)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "सभी उपयोगकर्ताओं के होम स्क्रीन के ऊपर प्रमुखता से दिखेगा",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = pinToTop,
                                    onCheckedChange = { pinToTop = it },
                                    modifier = Modifier.testTag("broadcast_pin_switch")
                                )
                            }

                            Button(
                                onClick = {
                                    val expiryToSave = resolvedExpiryMillis ?: return@Button
                                    onBroadcastAnnouncement(
                                        titleInput,
                                        messageInput,
                                        selectedPriority,
                                        selectedAudience,
                                        pinToTop,
                                        expiryToSave
                                    ) { ok ->
                                        if (ok) {
                                            titleInput = ""
                                            messageInput = ""
                                            selectedPriority = AnnouncementPriority.URGENT
                                            selectedAudience = AnnouncementAudience.ALL
                                            selectedExpiryPreset = AnnouncementExpiryPreset.DAYS_3
                                            pinToTop = true
                                        }
                                    }
                                },
                                enabled = !isBusy && titleInput.isNotBlank() && messageInput.isNotBlank() && resolvedExpiryMillis != null,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isEmergencySelected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    contentColor = if (isEmergencySelected) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("send_urgent_broadcast_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isEmergencySelected) {
                                        "आपातकालीन अलर्ट तुरंत ब्रॉडकास्ट करें"
                                    } else {
                                        "सभी डैशबोर्ड पर तुरंत प्रसारित करें (Broadcast)"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Priority filter chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filterPriority == null,
                            onClick = { filterPriority = null },
                            label = { Text("सभी (${roleScopedList.size})") }
                        )
                    }
                    items(AnnouncementPriority.entries) { prio ->
                        val count = roleScopedList.count { it.priorityEnum == prio }
                        FilterChip(
                            selected = filterPriority == prio,
                            onClick = { filterPriority = if (filterPriority == prio) null else prio },
                            label = { Text("${prio.hindiLabel} ($count)") }
                        )
                    }
                }
            }

            if (displayedList.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "अभी कोई सक्रिय विद्यालय सूचना नहीं है",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (canPostNotices) {
                                    "ऊपर दिए गए फ़ॉर्म से तुरंत कोई नोटिस, परीक्षा अपडेट या आवश्यक सूचना पोस्ट करें।"
                                } else {
                                    "प्राचार्य या शिक्षकों द्वारा कोई भी नोटिस या सूचना पोस्ट करते ही यहाँ रियल-टाइम में दिखाई देगी।"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(displayedList, key = { it.id }) { ann ->
                    val canManageThisNotice = isPrincipalOrAdmin ||
                        (effectiveRole == StaffRole.TEACHER && currentUserUid.isNotBlank() && ann.createdByUid == currentUserUid)
                    AnnouncementFeedCard(
                        schoolName = schoolName,
                        announcement = ann,
                        nowMillis = nowMillis,
                        canManage = canManageThisNotice,
                        onTogglePinned = { onTogglePinned(ann, !ann.pinned) },
                        onToggleActive = { onToggleActive(ann, !ann.active) },
                        onEditExpiry = { editingExpiryNotice = ann },
                        onDelete = { pendingDelete = ann },
                        onShareToWhatsApp = {
                            val roleBadge = CommunicationBroadcastHelper.formatAuthorRoleBadge(ann.createdByRole)
                            val shareText = buildString {
                                append("📢 *${ann.priorityEnum.hindiLabel}* — $schoolName\n\n")
                                append("*${ann.title}*\n")
                                append("${ann.message}\n\n")
                                append("— ${ann.createdByName.ifBlank { roleBadge }} ($roleBadge) • ${CommunicationBroadcastHelper.formatBroadcastTime(ann.createdAtMillis)}")
                            }
                            onShareToWhatsApp(shareText)
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun AnnouncementFeedCard(
    schoolName: String,
    announcement: SchoolAnnouncement,
    nowMillis: Long,
    canManage: Boolean,
    onTogglePinned: () -> Unit,
    onToggleActive: () -> Unit,
    onEditExpiry: () -> Unit,
    onDelete: () -> Unit,
    onShareToWhatsApp: () -> Unit
) {
    val isEmergency = announcement.priorityEnum == AnnouncementPriority.EMERGENCY
    val isExpired = announcement.isExpiredAt(nowMillis)
    val isArchived = !announcement.active || isExpired
    val authorRoleLabel = CommunicationBroadcastHelper.formatAuthorRoleBadge(announcement.createdByRole)
    val themeOption = LocalAppThemeOption.current
    val colorScheme = MaterialTheme.colorScheme
    val palette = resolveAlertBannerPalette(
        priority = announcement.priorityEnum,
        themeOption = themeOption,
        colorScheme = colorScheme
    )

    val cardContainer = if (isArchived) {
        colorScheme.surfaceVariant.copy(alpha = 0.55f)
    } else {
        palette.containerColor
    }
    val cardBorder = if (isArchived) {
        colorScheme.outline.copy(alpha = 0.45f)
    } else {
        palette.borderColor
    }
    val badgeBg = if (isArchived) colorScheme.outline else palette.badgeContainerColor
    val badgeFg = if (isArchived) colorScheme.surface else palette.badgeContentColor
    val titleColor = if (isArchived) colorScheme.onSurface else palette.titleColor
    val bodyColor = if (isArchived) colorScheme.onSurfaceVariant else palette.bodyColor
    val metaColor = if (isArchived) colorScheme.onSurfaceVariant else palette.metaColor

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainer),
        border = BorderStroke(if (isEmergency && !isArchived) 1.5.dp else 1.dp, cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("announcement_card_${announcement.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isEmergency) Icons.Default.WarningAmber else Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = announcement.priorityEnum.hindiLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colorScheme.surface.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = announcement.audienceEnum.hindiLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                Spacer(Modifier.weight(1f))

                if (announcement.pinned && !isArchived) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = "पिन की गई",
                        tint = titleColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (isArchived) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colorScheme.errorContainer
                    ) {
                        Text(
                            text = if (isExpired) "स्वतः समाप्त (Expired)" else "समाप्त",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Text(
                text = announcement.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = titleColor
            )

            Text(
                text = announcement.message,
                style = MaterialTheme.typography.bodyMedium,
                color = bodyColor
            )

            if (announcement.expiresAtMillis > 0L) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = metaColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = CommunicationBroadcastHelper.formatExpiryLabel(announcement.expiresAtMillis, nowMillis),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = metaColor
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "प्रेषक: ${announcement.createdByName.ifBlank { authorRoleLabel }} • $authorRoleLabel",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = CommunicationBroadcastHelper.formatBroadcastTime(announcement.createdAtMillis),
                        style = MaterialTheme.typography.labelSmall,
                        color = metaColor
                    )
                }

                TextButton(
                    onClick = onShareToWhatsApp,
                    colors = ButtonDefaults.textButtonColors(contentColor = titleColor),
                    modifier = Modifier.testTag("share_announcement_wa_${announcement.id}")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("शेयर")
                }
            }

            if (canManage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onEditExpiry,
                        colors = ButtonDefaults.textButtonColors(contentColor = titleColor)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("समाप्ति")
                    }
                    TextButton(
                        onClick = onTogglePinned,
                        colors = ButtonDefaults.textButtonColors(contentColor = titleColor)
                    ) {
                        Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (announcement.pinned) "अनपिन" else "पिन")
                    }
                    TextButton(
                        onClick = onToggleActive,
                        colors = ButtonDefaults.textButtonColors(contentColor = titleColor)
                    ) {
                        Icon(
                            imageVector = if (announcement.active) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (announcement.active) "बंद" else "सक्रिय")
                    }
                    TextButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            tint = colorScheme.error,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("हटाएँ", color = colorScheme.error)
                    }
                }
            }
        }
    }
}
