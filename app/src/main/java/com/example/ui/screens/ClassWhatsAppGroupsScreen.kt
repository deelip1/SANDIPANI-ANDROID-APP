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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClassWhatsAppGroupLink
import com.example.data.model.StaffRole
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.util.CommunicationBroadcastHelper
import com.example.util.TeacherClassAccessScope

/**
 * Full module for Official Class WhatsApp Group Invite Links (stored in Firestore `class_whatsapp_groups`).
 * - Class Teachers (for their assigned classes) & Principal/Admin can add, edit, toggle active, and delete invite links.
 * - Students, Parents, and Staff can browse/filter official groups and join with 1 tap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassWhatsAppGroupsScreen(
    classes: List<String>,
    sections: List<String>,
    groups: List<ClassWhatsAppGroupLink>,
    effectiveRole: StaffRole,
    teacherAccessScope: TeacherClassAccessScope,
    currentUserDisplayName: String,
    currentTeacherUserId: String,
    preferredClass: String?,
    preferredSection: String?,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSaveGroupLink: (
        className: String,
        section: String,
        groupName: String,
        inviteUrl: String,
        description: String,
        active: Boolean,
        existingGroup: ClassWhatsAppGroupLink?,
        onDone: (Boolean) -> Unit
    ) -> Unit,
    onDeleteGroupLink: (ClassWhatsAppGroupLink) -> Unit,
    onOpenGroupLink: (String) -> Unit,
    onShareGroupInvite: (ClassWhatsAppGroupLink) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val clipboardManager = LocalClipboardManager.current
    val isPrincipalOrAdmin = effectiveRole == StaffRole.PRINCIPAL || effectiveRole == StaffRole.ADMIN
    val isTeacher = effectiveRole == StaffRole.TEACHER
    val canCreateAny = isPrincipalOrAdmin || (isTeacher && (!teacherAccessScope.isRestrictedToAssignedClasses || teacherAccessScope.hasAnyAccess))

    val editableClasses = remember(classes, isPrincipalOrAdmin, teacherAccessScope) {
        if (isPrincipalOrAdmin || !teacherAccessScope.isRestrictedToAssignedClasses) {
            classes
        } else {
            val allowed = teacherAccessScope.allowedClasses.map { it.normalizedClass.uppercase() }.toSet()
            classes.filter { it.trim().uppercase() in allowed }.ifEmpty { classes }
        }
    }

    var selectedClass by remember(editableClasses, preferredClass) {
        mutableStateOf(
            preferredClass?.takeIf { pref -> editableClasses.any { it.equals(pref, ignoreCase = true) } }
                ?: editableClasses.firstOrNull()
                ?: "8"
        )
    }
    var selectedSection by remember(sections, preferredSection) {
        mutableStateOf(
            preferredSection?.takeIf { pref -> sections.any { it.equals(pref, ignoreCase = true) } }
                ?: sections.firstOrNull()
                ?: "A"
        )
    }
    var editingGroup by remember { mutableStateOf<ClassWhatsAppGroupLink?>(null) }
    var groupNameInput by remember { mutableStateOf("") }
    var inviteUrlInput by remember { mutableStateOf("") }
    var descriptionInput by remember { mutableStateOf("") }
    var activeToggle by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingDeleteGroup by remember { mutableStateOf<ClassWhatsAppGroupLink?>(null) }

    val canEditSelected = CommunicationBroadcastHelper.canEditClassWhatsAppGroup(
        effectiveRole = effectiveRole,
        teacherScope = teacherAccessScope,
        className = selectedClass,
        section = selectedSection
    )

    val normalizedPreviewUrl = remember(inviteUrlInput) {
        CommunicationBroadcastHelper.normalizeWhatsAppInviteUrl(inviteUrlInput)
    }
    val urlIsValid = remember(normalizedPreviewUrl) {
        CommunicationBroadcastHelper.isValidWhatsAppInviteUrl(normalizedPreviewUrl)
    }

    val filteredGroups = remember(groups, searchQuery, preferredClass, preferredSection, canCreateAny) {
        val base = CommunicationBroadcastHelper.prioritizeWhatsAppGroupsForUser(
            groups = groups,
            preferredClass = preferredClass,
            preferredSection = preferredSection,
            onlyActiveWithValidLink = !canCreateAny
        )
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) base else base.filter { g ->
            g.className.lowercase().contains(q) ||
                g.section.lowercase().contains(q) ||
                g.groupName.lowercase().contains(q) ||
                g.classTeacherName.lowercase().contains(q) ||
                g.description.lowercase().contains(q)
        }
    }

    if (pendingDeleteGroup != null) {
        val target = pendingDeleteGroup!!
        AlertDialog(
            onDismissRequest = { pendingDeleteGroup = null },
            title = { Text("WhatsApp ग्रुप लिंक हटाएँ?", fontWeight = FontWeight.Bold) },
            text = {
                Text("${target.displayClassLabel} (${target.groupName}) का लिंक Firestore से हटा दिया जाएगा। विद्यार्थी और अभिभावक इसे डैशबोर्ड पर नहीं देख पाएंगे।")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteGroup = null
                        onDeleteGroupLink(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_wa_group_button")
                ) {
                    Text("हटाएँ")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteGroup = null }) {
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
                            text = "आधिकारिक कक्षा WhatsApp ग्रुप",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (canCreateAny) "कक्षा शिक्षक लिंक प्रबंधन एवं साझाकरण" else "विद्यार्थी व अभिभावक कक्षा ग्रुप डायरेक्टरी",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("whatsapp_groups_back_button")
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
                .testTag("class_whatsapp_groups_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Class Teacher / Principal Form to Add or Update Official Class WhatsApp Invite Link
            if (canCreateAny) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.4f))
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
                                    imageVector = Icons.Default.AddLink,
                                    contentDescription = null,
                                    tint = EmeraldPresent,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (editingGroup != null) {
                                            "ग्रुप लिंक संपादित करें (${editingGroup!!.displayClassLabel})"
                                        } else {
                                            "कक्षा का आधिकारिक WhatsApp ग्रुप लिंक जोड़ें"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "लिंक सहेजते ही विद्यार्थियों और अभिभावकों के डैशबोर्ड पर तुरंत दिखाई देगा।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (editingGroup != null) {
                                    TextButton(onClick = {
                                        editingGroup = null
                                        groupNameInput = ""
                                        inviteUrlInput = ""
                                        descriptionInput = ""
                                        activeToggle = true
                                    }) {
                                        Text("नया")
                                    }
                                }
                            }

                            Text(
                                text = "कक्षा चुनें:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(editableClasses) { cls ->
                                    FilterChip(
                                        selected = selectedClass.equals(cls, ignoreCase = true),
                                        onClick = {
                                            selectedClass = cls
                                            val existing = groups.firstOrNull {
                                                it.className.equals(cls, ignoreCase = true) &&
                                                    it.section.equals(selectedSection, ignoreCase = true)
                                            }
                                            if (existing != null) {
                                                editingGroup = existing
                                                groupNameInput = existing.groupName
                                                inviteUrlInput = existing.inviteUrl
                                                descriptionInput = existing.description
                                                activeToggle = existing.active
                                            }
                                        },
                                        label = { Text("कक्षा $cls") }
                                    )
                                }
                            }

                            Text(
                                text = "सेक्शन चुनें:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(sections) { sec ->
                                    FilterChip(
                                        selected = selectedSection.equals(sec, ignoreCase = true),
                                        onClick = {
                                            selectedSection = sec
                                            val existing = groups.firstOrNull {
                                                it.className.equals(selectedClass, ignoreCase = true) &&
                                                    it.section.equals(sec, ignoreCase = true)
                                            }
                                            if (existing != null) {
                                                editingGroup = existing
                                                groupNameInput = existing.groupName
                                                inviteUrlInput = existing.inviteUrl
                                                descriptionInput = existing.description
                                                activeToggle = existing.active
                                            }
                                        },
                                        label = { Text("सेक्शन $sec") }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = groupNameInput,
                                onValueChange = { groupNameInput = it },
                                label = { Text("ग्रुप का नाम (उदा. कक्षा $selectedClass-$selectedSection अभिभावक ग्रुप)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wa_group_name_input")
                            )

                            OutlinedTextField(
                                value = inviteUrlInput,
                                onValueChange = { inviteUrlInput = it },
                                label = { Text("आधिकारिक WhatsApp इनवाइट लिंक *") },
                                placeholder = { Text("https://chat.whatsapp.com/AbCdEfGhIjKlMnOpQrStUv") },
                                leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                                isError = inviteUrlInput.isNotBlank() && !urlIsValid,
                                supportingText = {
                                    Text(
                                        text = when {
                                            inviteUrlInput.isBlank() -> "WhatsApp ग्रुप → Invite via link → Copy link से प्राप्त लिंक पेस्ट करें"
                                            urlIsValid -> "✓ मान्य आधिकारिक WhatsApp इनवाइट लिंक"
                                            else -> "लिंक https://chat.whatsapp.com/ से शुरू होना आवश्यक है"
                                        }
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wa_group_invite_url_input")
                            )

                            OutlinedTextField(
                                value = descriptionInput,
                                onValueChange = { descriptionInput = it },
                                label = { Text("ग्रुप विवरण / निर्देश (वैकल्पिक)") },
                                placeholder = { Text("गृहकार्य, परीक्षा समय-सारिणी एवं कक्षा सूचनाओं हेतु आधिकारिक ग्रुप") },
                                minLines = 2,
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wa_group_description_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "विद्यार्थी एवं अभिभावक डैशबोर्ड पर दिखाएँ",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "चालू रखने पर अभिभावक एक क्लिक में ग्रुप से जुड़ सकेंगे",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = activeToggle,
                                    onCheckedChange = { activeToggle = it },
                                    modifier = Modifier.testTag("wa_group_active_switch")
                                )
                            }

                            if (!canEditSelected) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "आप केवल अपनी आवंटित कक्षा का WhatsApp लिंक संपादित कर सकते हैं।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    val existing = groups.firstOrNull {
                                        it.className.equals(selectedClass, ignoreCase = true) &&
                                            it.section.equals(selectedSection, ignoreCase = true)
                                    }
                                    onSaveGroupLink(
                                        selectedClass,
                                        selectedSection,
                                        groupNameInput.ifBlank { "कक्षा $selectedClass-$selectedSection आधिकारिक WhatsApp ग्रुप" },
                                        normalizedPreviewUrl,
                                        descriptionInput,
                                        activeToggle,
                                        existing
                                    ) { ok ->
                                        if (ok) {
                                            editingGroup = null
                                            groupNameInput = ""
                                            inviteUrlInput = ""
                                            descriptionInput = ""
                                            activeToggle = true
                                        }
                                    }
                                },
                                enabled = !isBusy && canEditSelected && urlIsValid,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPresent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("save_wa_group_link_button")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "कक्षा $selectedClass-$selectedSection का लिंक Firestore में सहेजें",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Search bar for finding a class WhatsApp group quickly
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("कक्षा, सेक्शन या कक्षा शिक्षक का नाम खोजें...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "खोजें") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wa_groups_search_input")
                )
            }

            if (filteredGroups.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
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
                                imageVector = Icons.Default.Forum,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "कोई आधिकारिक कक्षा WhatsApp ग्रुप उपलब्ध नहीं है",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (canCreateAny) {
                                    "ऊपर दिए गए फ़ॉर्म से अपनी कक्षा का आधिकारिक WhatsApp ग्रुप इनवाइट लिंक जोड़ें।"
                                } else {
                                    "जैसे ही कक्षा शिक्षक ग्रुप लिंक सहेजेंगे, वह यहाँ और आपके डैशबोर्ड पर दिखने लगेगा।"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredGroups, key = { it.id.ifBlank { it.classSectionKey } }) { group ->
                    val canEditThisGroup = CommunicationBroadcastHelper.canEditClassWhatsAppGroup(
                        effectiveRole = effectiveRole,
                        teacherScope = teacherAccessScope,
                        className = group.className,
                        section = group.section
                    )
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (group.active) EmeraldPresent.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wa_group_card_${group.classSectionKey}")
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
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (group.active) EmeraldPresentContainer else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = group.displayClassLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (group.active) EmeraldPresent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = group.groupName.ifBlank { "${group.displayClassLabel} ग्रुप" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val teacherMeta = group.classTeacherName.ifBlank { group.updatedByName }
                                    if (teacherMeta.isNotBlank()) {
                                        Text(
                                            text = "कक्षा शिक्षक: $teacherMeta",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (!group.active) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Text(
                                            text = "निष्क्रिय",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            if (group.description.isNotBlank()) {
                                Text(
                                    text = group.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text(
                                text = group.inviteUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onOpenGroupLink(group.inviteUrl) },
                                    enabled = group.hasValidInviteLink,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPresent,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("join_wa_group_${group.classSectionKey}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("ग्रुप जॉइन करें")
                                }

                                OutlinedButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(group.inviteUrl))
                                        onShowMessage("${group.displayClassLabel} का लिंक कॉपी किया गया।")
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "कॉपी करें", modifier = Modifier.size(16.dp))
                                }

                                OutlinedButton(
                                    onClick = { onShareGroupInvite(group) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "शेयर करें", modifier = Modifier.size(16.dp))
                                }
                            }

                            if (canEditThisGroup) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            editingGroup = group
                                            selectedClass = group.className
                                            selectedSection = group.section
                                            groupNameInput = group.groupName
                                            inviteUrlInput = group.inviteUrl
                                            descriptionInput = group.description
                                            activeToggle = group.active
                                        },
                                        modifier = Modifier.testTag("edit_wa_group_${group.classSectionKey}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("संपादित करें")
                                    }
                                    TextButton(
                                        onClick = { pendingDeleteGroup = group },
                                        modifier = Modifier.testTag("delete_wa_group_${group.classSectionKey}")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("हटाएँ", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
