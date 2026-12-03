package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ForwardToInbox
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.BundledTeacherStaffProvisioner
import com.example.util.ExportedArtifact
import com.example.util.TeacherEmailDispatchTracker
import com.example.util.TeacherRegistrationEmailItem
import kotlinx.coroutines.launch
import java.util.Locale

private enum class EmailDispatchFilter(val label: String) {
    ALL("सभी"),
    PENDING("बाकी (Pending)"),
    SENT("भेजे गए (Sent)"),
    TYPO("ईमेल सुधार")
}

@Composable
fun TeacherEmailDispatchDialog(
    items: List<TeacherRegistrationEmailItem>,
    registeredUserIds: Set<String>,
    schoolNameHi: String = SCHOOL_FULL_NAME_HI,
    schoolNameEn: String = SCHOOL_FULL_NAME_EN,
    isProvisioning: Boolean,
    onSyncMissingAccounts: () -> Unit,
    onExportCredentialsCsv: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sentUserIds by remember(context) {
        TeacherEmailDispatchTracker.observeSentUserIds(context)
    }.collectAsStateWithLifecycle(initialValue = emptySet())

    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(EmailDispatchFilter.ALL) }
    var autoFixEmailTypos by remember { mutableStateOf(true) }

    val pendingItems by remember(items, sentUserIds) {
        derivedStateOf {
            items.filter { it.employeeCode.uppercase(Locale.ROOT) !in sentUserIds }
        }
    }
    val typoCount by remember(items) {
        derivedStateOf { items.count { !it.suggestedEmailFix.isNullOrBlank() } }
    }
    val missingLoginCount by remember(items, registeredUserIds) {
        derivedStateOf {
            items.count { it.employeeCode.uppercase(Locale.ROOT) !in registeredUserIds }
        }
    }
    val filteredItems by remember(items, sentUserIds, searchQuery, filter) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            items.filter { item ->
                val isSent = item.employeeCode.uppercase(Locale.ROOT) in sentUserIds
                val matchesFilter = when (filter) {
                    EmailDispatchFilter.ALL -> true
                    EmailDispatchFilter.PENDING -> !isSent
                    EmailDispatchFilter.SENT -> isSent
                    EmailDispatchFilter.TYPO -> !item.suggestedEmailFix.isNullOrBlank()
                }
                val matchesQuery = q.isBlank() ||
                    item.fullName.lowercase(Locale.ROOT).contains(q) ||
                    item.employeeCode.lowercase(Locale.ROOT).contains(q) ||
                    item.email.lowercase(Locale.ROOT).contains(q) ||
                    item.designation.lowercase(Locale.ROOT).contains(q)
                matchesFilter && matchesQuery
            }
        }
    }

    val sentCount = (items.size - pendingItems.size).coerceAtLeast(0)
    val progress = if (items.isEmpty()) 0f else sentCount.toFloat() / items.size.toFloat()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 720.dp)
                .testTag("teacher_email_dispatch_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "शिक्षक पंजीकरण ईमेल केंद्र",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$sentCount / ${items.size} शिक्षकों को User ID व पासवर्ड ईमेल भेजे गए",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("teacher_email_dispatch_close_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "बंद करें")
                    }
                }

                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = EmeraldPresent
                )
                Spacer(Modifier.height(10.dp))

                // Sync missing accounts banner if any not yet registered
                if (missingLoginCount > 0) {
                    Surface(
                        color = SaffronContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, tint = SaffronGold, modifier = Modifier.size(20.dp))
                            Text(
                                text = "$missingLoginCount शिक्षक लॉगिन खाते अभी सिंक होना बाकी हैं।",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = onSyncMissingAccounts,
                                enabled = !isProvisioning,
                                modifier = Modifier.testTag("teacher_email_sync_missing_btn")
                            ) {
                                if (isProvisioning) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Text("सिंक करें")
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                // Quick Bulk Actions
                val nextPending = pendingItems.firstOrNull()
                Button(
                    onClick = {
                        if (nextPending != null) {
                            BundledTeacherStaffProvisioner.openTeacherRegistrationEmail(
                                context = context,
                                item = nextPending,
                                useSuggestedEmailFix = autoFixEmailTypos,
                                schoolNameHi = schoolNameHi,
                                schoolNameEn = schoolNameEn
                            ).onSuccess {
                                scope.launch {
                                    TeacherEmailDispatchTracker.markEmailSent(context, nextPending.employeeCode)
                                }
                            }.onFailure { err ->
                                onShowMessage(err.localizedMessage ?: "ईमेल ऐप खुलने में त्रुटि हुई।")
                            }
                        }
                    },
                    enabled = nextPending != null,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("teacher_email_send_next_btn")
                ) {
                    Icon(Icons.Default.ForwardToInbox, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (nextPending != null) {
                            "अगला ईमेल भेजें: ${nextPending.fullName} (${pendingItems.size} बाकी)"
                        } else {
                            "सभी ${items.size} शिक्षकों को ईमेल भेजे जा चुके हैं"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val batch = pendingItems.ifEmpty { items }.take(45)
                            BundledTeacherStaffProvisioner.openBulkAnnouncementEmailBcc(
                                context = context,
                                items = batch,
                                useSuggestedEmailFix = autoFixEmailTypos,
                                schoolNameHi = schoolNameHi,
                                schoolNameEn = schoolNameEn
                            ).onSuccess {
                                scope.launch {
                                    TeacherEmailDispatchTracker.markEmailsSent(
                                        context,
                                        batch.map { it.employeeCode }
                                    )
                                }
                                onShowMessage("${batch.size} शिक्षकों के लिए BCC पंजीकरण ईमेल तैयार किया गया।")
                            }.onFailure { err ->
                                onShowMessage(err.localizedMessage ?: "BCC ईमेल खोलने में त्रुटि।")
                            }
                        },
                        enabled = items.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("teacher_email_bulk_bcc_btn")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("BCC बैच (45 तक)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            BundledTeacherStaffProvisioner.exportTeacherCredentialsCsv(context, items, sentUserIds)
                                .onSuccess { onExportCredentialsCsv(it) }
                                .onFailure { onShowMessage("क्रेडेंशियल CSV बनाने में त्रुटि।") }
                        },
                        enabled = items.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("teacher_email_export_csv_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("क्रेडेंशियल CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (typoCount > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$typoCount ईमेल डोमेन टाइपो स्वतः सुधारें (@gmai.com -> @gmail.com)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = autoFixEmailTypos,
                            onCheckedChange = { autoFixEmailTypos = it }
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("शिक्षक का नाम, User ID या ईमेल खोजें...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .testTag("teacher_email_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EmailDispatchFilter.entries.forEach { chip ->
                        if (chip == EmailDispatchFilter.TYPO && typoCount == 0) return@forEach
                        FilterChip(
                            selected = filter == chip,
                            onClick = { filter = chip },
                            label = { Text(chip.label, maxLines = 1) }
                        )
                    }
                }

                HorizontalDivider()

                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredItems, key = { it.employeeCode }) { item ->
                        val isSent = item.employeeCode.uppercase(Locale.ROOT) in sentUserIds
                        val isRegistered = item.employeeCode.uppercase(Locale.ROOT) in registeredUserIds
                        TeacherEmailRowCard(
                            item = item,
                            isSent = isSent,
                            isRegistered = isRegistered,
                            useSuggestedFix = autoFixEmailTypos,
                            onSendEmail = {
                                BundledTeacherStaffProvisioner.openTeacherRegistrationEmail(
                                    context = context,
                                    item = item,
                                    useSuggestedEmailFix = autoFixEmailTypos,
                                    schoolNameHi = schoolNameHi,
                                    schoolNameEn = schoolNameEn
                                ).onSuccess {
                                    scope.launch {
                                        TeacherEmailDispatchTracker.markEmailSent(context, item.employeeCode)
                                    }
                                }.onFailure { err ->
                                    onShowMessage(err.localizedMessage ?: "ईमेल खोलने में त्रुटि हुई।")
                                }
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (sentCount > 0) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    TeacherEmailDispatchTracker.resetSentTracking(context)
                                    onShowMessage("ईमेल स्थिति रीसेट की गई।")
                                }
                            }
                        ) {
                            Text("स्टेटस रीसेट करें")
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    TextButton(onClick = onDismiss) {
                        Text("बंद करें")
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherEmailRowCard(
    item: TeacherRegistrationEmailItem,
    isSent: Boolean,
    isRegistered: Boolean,
    useSuggestedFix: Boolean,
    onSendEmail: () -> Unit
) {
    val recipient = item.resolvedRecipientEmail(useSuggestedFix)
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSent) EmeraldPresentContainer.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "ID: ${item.employeeCode}  •  Pass: ${item.initialPassword}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                FilledTonalButton(
                    onClick = onSendEmail,
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("send_teacher_email_${item.employeeCode}")
                ) {
                    Icon(
                        imageVector = if (isSent) Icons.Default.MarkEmailRead else Icons.Default.Email,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isSent) "पुनः भेजें" else "ईमेल भेजें")
                }
            }

            Text(
                text = "ईमेल: $recipient" + if (isRegistered) "  •  खाता सक्रिय" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!item.suggestedEmailFix.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = SaffronGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "CSV ईमेल '${item.email}' में टाइपो मिला → सुधारा हुआ: ${item.suggestedEmailFix}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SaffronGold
                    )
                }
            }

            if (isSent) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldPresent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "पंजीकरण ईमेल भेजा गया",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnEmeraldPresentContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
