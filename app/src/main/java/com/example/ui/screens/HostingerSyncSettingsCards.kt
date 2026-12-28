package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.migration.DEFAULT_HOSTINGER_SYNC_BASE_URL
import com.example.data.migration.HostingerSyncUiState
import com.example.data.migration.SyncBackendMode

private val DIAGNOSTIC_MODULE_ORDER = listOf(
    "students" to "students",
    "bus_routes" to "bus_routes",
    "bus_student_assignments" to "bus_student_assignments",
    "timetable_slots" to "timetable_slots",
    "attendance_sessions" to "attendance_sessions",
    "exams" to "exams"
)

/**
 * Super Admin Governance Console card for toggling the header "सिंक / रिफ्रेश" backend
 * between Firebase (default) and Hostinger Laravel 12 MySQL two-way incremental sync,
 * with Android Keystore AES-256-GCM Sanctum Bearer token storage and `last_sync_at` display.
 */
@Composable
fun HostingerSyncSettingsCard(
    syncState: HostingerSyncUiState,
    onSelectBackendMode: (SyncBackendMode) -> Unit,
    onSaveApiUrl: (String) -> Unit,
    onSaveSanctumToken: (String) -> Unit,
    onClearSanctumToken: () -> Unit,
    onRunTwoWaySyncNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    var apiUrlDraft by remember(syncState.apiBaseUrl) { mutableStateOf(syncState.apiBaseUrl) }
    var tokenDraft by remember { mutableStateOf("") }
    var showTokenPlain by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hostinger_two_way_sync_settings_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudSync,
                    contentDescription = "Two-Way Sync Settings",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "हेडर 'सिंक / रिफ्रेश' बैकएंड मोड (2-Way Sync)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "डिफ़ॉल्ट: Firebase • Hostinger MySQL पर स्विच करने पर Push/Pull इंक्रीमेंटल सिंक चलेगा।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Toggleable Backend Mode: Firebase (default) | Hostinger MySQL
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SyncBackendMode.entries.forEach { mode ->
                    FilterChip(
                        selected = syncState.backendMode == mode,
                        onClick = { onSelectBackendMode(mode) },
                        label = {
                            Text(
                                text = mode.labelHi,
                                fontWeight = if (syncState.backendMode == mode) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.testTag("sync_backend_mode_chip_${mode.wireValue}")
                    )
                }
            }

            OutlinedTextField(
                value = apiUrlDraft,
                onValueChange = { apiUrlDraft = it },
                label = { Text("Hostinger Sync Base URL (HTTPS)") },
                placeholder = { Text(DEFAULT_HOSTINGER_SYNC_BASE_URL) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sync_api_base_url_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSaveApiUrl(apiUrlDraft) },
                    modifier = Modifier.testTag("save_sync_api_url_btn")
                ) {
                    Text("Sync URL सहेजें")
                }
            }

            HorizontalDivider()

            OutlinedTextField(
                value = tokenDraft,
                onValueChange = { tokenDraft = it },
                label = { Text("Sanctum Bearer Token (Encrypted Keystore)") },
                singleLine = true,
                visualTransformation = if (showTokenPlain) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showTokenPlain = !showTokenPlain }) {
                        Icon(
                            imageVector = if (showTokenPlain) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showTokenPlain) "टोकन छुपाएँ" else "टोकन देखें"
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sync_sanctum_token_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        onSaveSanctumToken(tokenDraft)
                        tokenDraft = ""
                    },
                    enabled = tokenDraft.isNotBlank(),
                    modifier = Modifier.testTag("save_sync_sanctum_token_btn")
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("सुरक्षित सेव करें")
                }
                if (syncState.hasToken) {
                    OutlinedButton(
                        onClick = onClearSanctumToken,
                        modifier = Modifier.testTag("clear_sync_sanctum_token_btn")
                    ) {
                        Text("टोकन साफ़ करें")
                    }
                }
            }

            Text(
                text = buildString {
                    append(if (syncState.hasToken) "टोकन स्थिति: सुरक्षित रूप से सहेजा गया (AES-GCM Keystore)" else "टोकन स्थिति: सेट नहीं है")
                    if (syncState.lastSyncAt.isNotBlank()) {
                        append("\nअंतिम सिंक (last_sync_at): ${syncState.lastSyncAt}")
                    }
                    append("\nलंबित लोकल बदलाव (Push Queue): ${syncState.pendingPushCount}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (syncState.pendingPushCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (syncState.pendingPushCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.testTag("sync_pending_push_count_text")
            )

            if (syncState.lastPushSummary.isNotBlank() || syncState.lastPullSummary.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (syncState.lastPushSummary.isNotBlank()) {
                            Text(
                                text = syncState.lastPushSummary,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        if (syncState.lastPullSummary.isNotBlank()) {
                            Text(
                                text = syncState.lastPullSummary,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            if (!syncState.statusBannerMessage.isNullOrBlank()) {
                Surface(
                    color = if (syncState.statusBannerIsError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (syncState.statusBannerIsError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sync_settings_inline_status_banner")
                ) {
                    Text(
                        text = syncState.statusBannerMessage,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Button(
                enabled = !syncState.isSyncing,
                onClick = onRunTwoWaySyncNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_two_way_sync_now_btn")
            ) {
                if (syncState.isSyncing) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("2-Way सिंक जारी…")
                } else {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (syncState.pendingPushCount > 0) {
                            "अभी 2-Way MySQL सिंक चलाएँ (${syncState.pendingPushCount} लंबित)"
                        } else {
                            "अभी 2-Way MySQL सिंक चलाएँ (Push + Pull)"
                        }
                    )
                }
            }
        }
    }
}

/**
 * Compact Super Admin diagnostics card calling `GET /api/sync/status` to show live server row counts
 * for `students`, `bus_routes`, `bus_student_assignments`, `timetable_slots`, `attendance_sessions`,
 * `exams`, and local `last_sync_at`.
 */
@Composable
fun HostingerSyncDiagnosticsCard(
    syncState: HostingerSyncUiState,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hostinger_sync_diagnostics_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Sync Status Diagnostics",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sync Status (लाइव MySQL सर्वर गणना)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "GET /api/sync/status • last_sync_at: ${syncState.lastSyncAt.ifBlank { "अभी तक नहीं" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefreshStatus,
                    enabled = !syncState.isLoadingDiagnostics,
                    modifier = Modifier.testTag("refresh_sync_diagnostics_btn")
                ) {
                    if (syncState.isLoadingDiagnostics) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Sync Status रिफ्रेश करें"
                        )
                    }
                }
            }

            syncState.diagnosticsError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            val diag = syncState.syncStatusDiagnostics
            if (diag != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Module",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1.5f)
                            )
                            Text(
                                text = "Server",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.6f)
                            )
                            Text(
                                text = "Updated",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.1f)
                            )
                        }
                        DIAGNOSTIC_MODULE_ORDER.forEach { (key, label) ->
                            val info = diag.modules[key]
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1.5f)
                                )
                                Text(
                                    text = info?.count?.toString() ?: "—",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.6f)
                                )
                                Text(
                                    text = info?.lastUpdated?.take(16)?.ifBlank { "—" } ?: "—",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1.1f)
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "server_time: ${diag.serverTime.ifBlank { "—" }}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                OutlinedButton(
                    onClick = onRefreshStatus,
                    enabled = !syncState.isLoadingDiagnostics,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("load_sync_diagnostics_btn")
                ) {
                    Text("लाइव Sync Status लोड करें (/api/sync/status)")
                }
            }
        }
    }
}

/**
 * Non-blocking Hindi/English banner rendered beneath the main header when Hostinger MySQL sync
 * hits 401/403/500 or offline/timeout conditions. Cached local data remains visible at all times.
 */
@Composable
fun HostingerSyncErrorBanner(
    message: String?,
    isError: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (message.isNullOrBlank()) return
    Surface(
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            (if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary).copy(alpha = 0.45f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hostinger_sync_error_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Filled.CloudOff else Icons.Filled.CloudSync,
                contentDescription = "Hostinger MySQL Sync Notice",
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onRetry,
                modifier = Modifier.testTag("hostinger_sync_banner_retry_btn")
            ) {
                Text("पुनः प्रयास")
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("hostinger_sync_banner_dismiss_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "सूचना बंद करें"
                )
            }
        }
    }
}
