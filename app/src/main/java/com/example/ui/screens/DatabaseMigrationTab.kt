package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.migration.BackupExportProgress
import com.example.data.migration.CANONICAL_BACKUP_SPECS
import com.example.data.migration.DataProviderMode
import com.example.data.migration.DatabaseProviderManager
import com.example.data.migration.FirebaseBackupExporter
import com.example.data.migration.FirebaseBackupResult
import com.example.data.migration.HostingerApiClient
import com.example.data.migration.HostingerSyncManager
import com.example.data.migration.TwoWaySyncOutcome
import com.example.util.ExportManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Super Admin-only tab for Zero-Downtime Firebase -> Hostinger MySQL Migration & Auto-Fallback.
 * Supports:
 * 1. Read-limit-safe chunked JSON backup export (`{ exportedAt, collections }`)
 * 2. Live `/api/health` verification + Firestore `getCountFromServer` parity check (`students`, `exams`, `exam_marks`)
 * 3. Controlled Data Provider Switch (`firebase` default | `mysql`) with mismatch block
 * 4. 1-Click Instant Rollback back to Firebase + volatile in-memory Bearer token management
 */
@Composable
fun DatabaseMigrationTab(
    ownerId: String,
    actorName: String,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val providerState by DatabaseProviderManager.state.collectAsState()
    val syncState by HostingerSyncManager.state.collectAsState()

    LaunchedEffect(context) {
        DatabaseProviderManager.init(context)
        HostingerSyncManager.init(context)
    }

    var apiUrlInput by remember(providerState.configuredApiUrl) {
        mutableStateOf(providerState.configuredApiUrl)
    }
    var bearerTokenInput by remember { mutableStateOf("") }
    var showTokenPlain by remember { mutableStateOf(false) }

    var chunkSize by remember { mutableIntStateOf(100) }
    var exportProgress by remember { mutableStateOf(BackupExportProgress()) }
    var backupResult by remember { mutableStateOf<FirebaseBackupResult?>(null) }
    var backupError by remember { mutableStateOf<String?>(null) }
    var exportJob by remember { mutableStateOf<Job?>(null) }

    var isCheckingHealth by remember { mutableStateOf(false) }
    var showConfirmSwitchDialog by remember { mutableStateOf(false) }
    var showConfirmRollbackDialog by remember { mutableStateOf(false) }

    val activeDb = remember(context) {
        runCatching { FirestoreCacheConfigurator.getDatabase(context) }.getOrNull()
    }
    val databaseId = remember(context) {
        runCatching { context.getString(R.string.firestore_database_id).trim() }.getOrDefault("")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("database_migration_tab_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Active Data Provider Status & 1-Click Rollback Card
        item {
            val isMysql = providerState.activeMode == DataProviderMode.MYSQL
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        providerState.isApiDegraded -> MaterialTheme.colorScheme.errorContainer
                        isMysql -> MaterialTheme.colorScheme.tertiaryContainer
                        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    if (providerState.isApiDegraded) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("db_provider_status_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                providerState.isApiDegraded -> Icons.Filled.CloudOff
                                isMysql -> Icons.Filled.Storage
                                else -> Icons.Filled.CloudDone
                            },
                            contentDescription = "Active Database Provider",
                            tint = if (providerState.isApiDegraded) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "सक्रिय डेटा प्रदाता: ${providerState.activeMode.labelHi}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "मोड: ${providerState.activeMode.wireValue} • Zero-Downtime Switch",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    if (providerState.isApiDegraded) {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(
                                    text = "चेतावनी: ${providerState.degradedReasonHi.ifBlank { "Hostinger API अस्थायी रूप से अनुपलब्ध है।" }} — तुरंत Firebase पर लौटें।",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    if (providerState.lastSwitchedAtIso.isNotBlank()) {
                        Text(
                            text = "अंतिम बदलाव: ${providerState.lastSwitchedAtIso} (${providerState.lastSwitchedBy.ifBlank { "Super Admin" }})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isMysql) {
                        Button(
                            onClick = { showConfirmRollbackDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("db_rollback_firebase_btn")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("तुरंत Firebase पर वापस लौटें (1-Click Rollback)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 1b. Hostinger 2-Way Incremental Sync Toggle & Diagnostics (Firebase default | Hostinger MySQL)
        item {
            HostingerSyncSettingsCard(
                syncState = syncState,
                onSelectBackendMode = { mode ->
                    HostingerSyncManager.setBackendMode(context, mode)
                    onShowMessage("सिंक मोड बदला गया: ${mode.labelHi}")
                },
                onSaveApiUrl = { rawUrl ->
                    HostingerSyncManager.updateApiBaseUrl(context, rawUrl)
                        .onSuccess { onShowMessage("Sync API URL सहेजा गया: $it") }
                        .onFailure { onShowMessage(it.message ?: "अमान्य HTTPS URL।") }
                },
                onSaveSanctumToken = { rawToken ->
                    HostingerSyncManager.saveSanctumToken(context, rawToken)
                    onShowMessage("Sanctum Bearer टोकन सुरक्षित (AES-GCM Keystore) सहेजा गया।")
                },
                onClearSanctumToken = {
                    HostingerSyncManager.clearSanctumToken(context)
                    onShowMessage("Sanctum Bearer टोकन साफ़ किया गया।")
                },
                onRunTwoWaySyncNow = {
                    scope.launch {
                        when (val outcome = HostingerSyncManager.performTwoWaySync(context)) {
                            is TwoWaySyncOutcome.AlreadyInProgress -> Unit
                            is TwoWaySyncOutcome.Success -> onShowMessage(outcome.messageHi)
                            is TwoWaySyncOutcome.Failure -> onShowMessage(outcome.messageHi)
                        }
                    }
                }
            )
        }

        item {
            HostingerSyncDiagnosticsCard(
                syncState = syncState,
                onRefreshStatus = {
                    scope.launch {
                        HostingerSyncManager.fetchSyncStatus(context)
                            .onSuccess { onShowMessage("Sync Status अपडेट हुआ (${it.modules.size} मॉड्यूल)।") }
                            .onFailure { onShowMessage(it.localizedMessage ?: "Sync Status लोड नहीं हुआ।") }
                    }
                }
            )
        }

        // 2. One-Click Chunked Firebase JSON Backup Export Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "चरण 1: पूरा Firebase JSON बैकअप (Read-Limit सुरक्षित)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "यह ${CANONICAL_BACKUP_SPECS.size} मुख्य कलेक्शनों को छोटे-छोटे चंक (batched/chunked) में पढ़कर एक स्वच्छ .json फ़ाइल में स्ट्रीम करता है ताकि दैनिक Firestore Read Limit सुरक्षित रहे।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("चंक आकार:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        listOf(50, 100, 200).forEach { opt ->
                            FilterChip(
                                selected = chunkSize == opt,
                                enabled = !exportProgress.isRunning,
                                onClick = { chunkSize = opt },
                                label = { Text("$opt/बैट्च") },
                                modifier = Modifier.testTag("backup_chunk_chip_$opt")
                            )
                        }
                    }

                    AnimatedVisibility(visible = exportProgress.isRunning || exportProgress.completedCollections > 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { exportProgress.fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .testTag("backup_progress_bar")
                            )
                            Text(
                                text = "${exportProgress.currentCollectionLabelHi} • कलेक्शन ${exportProgress.completedCollections}/${exportProgress.totalCollections} • रिकॉर्ड: ${exportProgress.documentsExportedSoFar}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    backupError?.let { err ->
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "बैकअप त्रुटि: $err",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !exportProgress.isRunning && activeDb != null,
                            onClick = {
                                val db = activeDb ?: return@Button
                                backupError = null
                                backupResult = null
                                exportJob = scope.launch {
                                    try {
                                        val res = FirebaseBackupExporter.exportFullBackupJson(
                                            context = context,
                                            db = db,
                                            databaseId = databaseId,
                                            ownerId = ownerId,
                                            chunkSize = chunkSize,
                                            onProgress = { p -> exportProgress = p }
                                        )
                                        res.onSuccess { done ->
                                            backupResult = done
                                            val exportedSourceCounts = done.collectionResults
                                                .flatMap { it.sourceCounts.entries }
                                                .associate { it.key to it.value }
                                            DatabaseProviderManager.recordLastBackupSourceCounts(exportedSourceCounts)
                                            onShowMessage("बैकअप तैयार: ${done.totalDocuments} रिकॉर्ड (${done.fileSizeBytes / 1024} KB)।")
                                        }.onFailure { err ->
                                            backupError = err.localizedMessage ?: "बैकअप विफल रहा।"
                                            exportProgress = exportProgress.copy(isRunning = false)
                                        }
                                    } catch (_: CancellationException) {
                                        exportProgress = exportProgress.copy(isRunning = false)
                                        onShowMessage("बैकअप रद्द किया गया।")
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_firebase_backup_json_btn")
                        ) {
                            if (exportProgress.isRunning) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("निर्यात जारी है...")
                            } else {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("पूरा Firebase बैकअप डाउनलोड करें (.json)", maxLines = 1)
                            }
                        }

                        if (exportProgress.isRunning) {
                            OutlinedButton(
                                onClick = { exportJob?.cancel() },
                                modifier = Modifier.testTag("cancel_firebase_backup_btn")
                            ) {
                                Text("रोकें")
                            }
                        }
                    }

                    backupResult?.let { done ->
                        HorizontalDivider()
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_result_summary_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "तैयार फ़ाइल: ${done.artifact.displayName} (${done.totalDocuments} रिकॉर्ड)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            FirebaseBackupExporter.saveBackupToDeviceDownloads(context, done.artifact)
                                                .onSuccess { path -> onShowMessage("Downloads में सेव हुआ: $path") }
                                                .onFailure { onShowMessage(it.localizedMessage ?: "सेव विफल।") }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("save_backup_downloads_btn")
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Downloads सेव")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            ExportManager.shareExportedFile(
                                                context = context,
                                                artifact = done.artifact,
                                                shareText = "Sandipani Smart School Firebase JSON Backup (${done.exportedAtIso})"
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("share_backup_json_btn")
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("शेयर करें")
                                    }
                                }
                                done.collectionResults.forEach { cr ->
                                    Text(
                                        text = "• ${cr.exportKey}: ${cr.documentCount} (${cr.status})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Hostinger Laravel 12 API Config & In-Memory Session Bearer Token Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "चरण 2: Hostinger Laravel 12 API व सुरक्षित टोकन",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "कोई भी सीक्रेट की कोड में हार्डकोड नहीं है। HOSTINGER_API_URL एनवायरनमेंट से पढ़ा जाता है और Bearer टोकन केवल सत्र मेमोरी (volatile memory) में रहकर Logout पर स्वतः साफ़ हो जाता है।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = apiUrlInput,
                        onValueChange = { apiUrlInput = it },
                        label = { Text("Hostinger API Base URL (HTTPS)") },
                        placeholder = { Text("https://api.yourdomain.com") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hostinger_api_url_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                DatabaseProviderManager.updateApiUrlOverride(apiUrlInput)
                                    .onSuccess { onShowMessage("API URL अपडेट हुआ। अब /api/health जाँच चलाएँ।") }
                                    .onFailure { onShowMessage(it.message ?: "अमान्य HTTPS URL।") }
                            },
                            modifier = Modifier.testTag("save_hostinger_url_btn")
                        ) {
                            Text("URL सहेजें")
                        }
                    }

                    HorizontalDivider()

                    OutlinedTextField(
                        value = bearerTokenInput,
                        onValueChange = { bearerTokenInput = it },
                        label = { Text("API Bearer Token (केवल इन-मेमोरी सत्र)") },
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
                            .testTag("hostinger_bearer_token_input")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                DatabaseProviderManager.setSessionBearerToken(bearerTokenInput)
                                bearerTokenInput = ""
                                onShowMessage("Bearer टोकन सत्र मेमोरी में सेट हुआ (Logout पर स्वतः साफ़)।")
                            },
                            enabled = bearerTokenInput.isNotBlank(),
                            modifier = Modifier.testTag("set_bearer_token_btn")
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("टोकन लागू करें")
                        }
                        if (providerState.hasSessionToken) {
                            OutlinedButton(
                                onClick = {
                                    DatabaseProviderManager.clearSessionBearerToken()
                                    onShowMessage("Bearer टोकन सत्र मेमोरी से साफ़ किया गया।")
                                },
                                modifier = Modifier.testTag("clear_bearer_token_btn")
                            ) {
                                Text("टोकन साफ़ करें")
                            }
                        }
                    }
                    Text(
                        text = if (providerState.hasSessionToken) {
                            "स्थिति: Bearer टोकन सक्रिय (इन-मेमोरी)"
                        } else {
                            "स्थिति: कोई सत्र टोकन सेट नहीं है"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (providerState.hasSessionToken) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 4. Live Health Check & Switch Card
        item {
            val health = providerState.lastHealthCheck
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.HealthAndSafety, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "चरण 3: लाइव /api/health जाँच व MySQL स्विच",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "पहले GET /api/health से कनेक्टिविटी ({ ok, db_connected }) जाँची जाती है; Admin Bearer टोकन होने पर GET /api/admin/migration-status से counts व logical_counts की तुलना Firebase से की जाती है।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        enabled = !isCheckingHealth,
                        onClick = {
                            val targetUrl = apiUrlInput.trim().ifBlank { providerState.configuredApiUrl }
                            isCheckingHealth = true
                            scope.launch {
                                try {
                                    val fbResult = if (activeDb != null && providerState.hasSessionToken) {
                                        HostingerApiClient.fetchFirestoreLogicalParityCountsWithErrors(activeDb, ownerId)
                                    } else {
                                        HostingerApiClient.FirestoreParityCountsResult(emptyMap())
                                    }
                                    val backupSourceCounts = backupResult?.collectionResults
                                        ?.flatMap { it.sourceCounts.entries }
                                        ?.associate { it.key to it.value }
                                        ?.takeIf { it.isNotEmpty() }
                                        ?: DatabaseProviderManager.getLastBackupSourceCounts()
                                    val res = HostingerApiClient.runLiveHealthCheck(
                                        rawBaseUrl = targetUrl,
                                        firebaseCounts = fbResult.counts,
                                        firebaseErrors = fbResult.errors,
                                        backupSourceCounts = backupSourceCounts
                                    )
                                    when {
                                        res.canSafelySwitchToMysql ->
                                            onShowMessage("लाइव जाँच सफल — सभी 3 मुख्य मॉड्यूल संख्या मेल खाती हैं!")
                                        res.apiReachable && res.databaseConnected && res.tableParities.isEmpty() && !providerState.hasSessionToken ->
                                            onShowMessage(HostingerApiClient.MISSING_TOKEN_HINT_HI)
                                        else ->
                                            onShowMessage(res.errorMessage ?: "Health Check में चेतावनी मिली।")
                                    }
                                } finally {
                                    isCheckingHealth = false
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_hostinger_health_check_btn")
                    ) {
                        if (isCheckingHealth) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("जाँच जारी है...")
                        } else {
                            Icon(Icons.Filled.HealthAndSafety, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("/api/health व डेटा मिलान जाँचें")
                        }
                    }

                    health?.let { h ->
                        val isConnectivityOnlyOk = h.apiReachable &&
                            h.databaseConnected &&
                            h.tableParities.isEmpty() &&
                            h.errorMessage == HostingerApiClient.MISSING_TOKEN_HINT_HI
                        Surface(
                            color = when {
                                h.canSafelySwitchToMysql -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                isConnectivityOnlyOk -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hostinger_health_result_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            h.canSafelySwitchToMysql || isConnectivityOnlyOk -> Icons.Filled.CheckCircle
                                            else -> Icons.Filled.ErrorOutline
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            h.canSafelySwitchToMysql || isConnectivityOnlyOk -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.error
                                        }
                                    )
                                    Text(
                                        text = "API: ${if (h.apiReachable) "OK" else "FAIL"} • MySQL DB: ${if (h.databaseConnected) "Connected" else "Disconnected"} • ${h.latencyMs}ms",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (h.tableParities.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    ParityComparisonTable(
                                        strictRows = h.strictParities,
                                        informationalRows = h.informationalParities
                                    )
                                }
                                h.errorMessage?.let { msg ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isConnectivityOnlyOk) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        },
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // Cutover readiness notice right next to the MySQL switch
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mysql_cutover_notice_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = "Cutover Notice",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "सूचना: पूर्ण लाइव कटओवर (Full Live Cutover) तब तक प्रतीक्षित रहेगा जब तक Hostinger पर Attendance, Timetable, Bus GPS और Counseling API एंडपॉइंट तैनात नहीं हो जाते। तब तक डिफ़ॉल्ट प्रदाता firebase ही सक्रिय रखें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = health?.canSafelySwitchToMysql == true && providerState.activeMode != DataProviderMode.MYSQL,
                            onClick = { showConfirmSwitchDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("switch_to_mysql_btn")
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Hostinger MySQL चालू करें")
                        }
                        if (providerState.activeMode == DataProviderMode.MYSQL) {
                            OutlinedButton(
                                onClick = { showConfirmRollbackDialog = true },
                                modifier = Modifier.testTag("switch_back_firebase_secondary_btn")
                            ) {
                                Text("Firebase")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmSwitchDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmSwitchDialog = false },
            title = { Text("Hostinger MySQL मोड सक्रिय करें?") },
            text = {
                Text(
                    "सभी Health Check और संख्या मिलान सफल हैं। स्विच के बाद भी यदि API अनुपलब्ध होती है, तो ऐप तुरंत चेतावनी दिखाएगा और आप 1-क्लिक में Firebase पर वापस लौट सकते हैं।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmSwitchDialog = false
                        DatabaseProviderManager.switchToMysqlMode(actorName, HostingerApiClient.nowIsoUtc())
                            .onSuccess { onShowMessage("Hostinger MySQL API मोड सक्रिय हुआ।") }
                            .onFailure { onShowMessage(it.message ?: "स्विच अवरुद्ध रहा।") }
                    },
                    modifier = Modifier.testTag("confirm_switch_mysql_btn")
                ) {
                    Text("हाँ, स्विच करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmSwitchDialog = false }) { Text("रद्द करें") }
            }
        )
    }

    if (showConfirmRollbackDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmRollbackDialog = false },
            title = { Text("तुरंत Firebase पर वापस लौटें?") },
            text = {
                Text("यह ऐप को तुरंत डिफ़ॉल्ट Firebase Firestore मोड में वापस ला देगा (Zero-Downtime Rollback)।")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmRollbackDialog = false
                        DatabaseProviderManager.rollbackToFirebase(actorName, HostingerApiClient.nowIsoUtc())
                        onShowMessage("Firebase Firestore डिफ़ॉल्ट मोड पर सफलतापूर्वक वापस लौट आए।")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_rollback_firebase_btn")
                ) {
                    Text("हाँ, Firebase पर लौटें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmRollbackDialog = false }) { Text("रद्द करें") }
            }
        )
    }
}

@Composable
private fun ParityComparisonTable(
    strictRows: List<com.example.data.migration.TableCountParity>,
    informationalRows: List<com.example.data.migration.TableCountParity>
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parity_comparison_table")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Table Header: Module | Firebase | Hostinger MySQL | Status
            Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Module",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1.7f)
                    )
                    Text(
                        text = "Firebase",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.75f)
                    )
                    Text(
                        text = "MySQL",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.75f)
                    )
                    Text(
                        text = "Status",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.95f)
                    )
                }
            }

            if (strictRows.isNotEmpty()) {
                Text(
                    text = "Strict Parity (${strictRows.count { it.isMatch }}/${strictRows.size} Match)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
                strictRows.forEach { row ->
                    ParityTableRow(row)
                }
            }

            if (informationalRows.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(top = 2.dp))
                Text(
                    text = "Informational (स्विच ब्लॉक नहीं करते)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
                informationalRows.forEach { row ->
                    ParityTableRow(row)
                }
            }
        }
    }
}

@Composable
private fun ParityTableRow(row: com.example.data.migration.TableCountParity) {
    val hasFbError = row.firebaseCount < 0L && row.firebaseErrorCode.isNotBlank()
    val fbText = when {
        row.firebaseCount >= 0L -> row.firebaseCount.toString()
        hasFbError -> "Err"
        else -> "—"
    }
    val myText = if (row.mysqlCount >= 0L) row.mysqlCount.toString() else "—"
    val statusText = when {
        row.isInformational && hasFbError -> "Err"
        row.isInformational -> "Info"
        hasFbError -> when (row.firebaseErrorCode) {
            "PERMISSION_DENIED" -> "DENIED"
            "FAILED_PRECONDITION" -> "PRECOND"
            "UNAVAILABLE" -> "OFFLINE"
            else -> row.firebaseErrorCode.take(10)
        }
        row.mysqlCount < 0L || row.firebaseCount < 0L -> "Missing"
        row.isMatch -> "✓ Match"
        else -> "✗ ${if (row.diff > 0) "+${row.diff}" else "${row.diff}"}"
    }
    val statusColor = when {
        hasFbError -> MaterialTheme.colorScheme.error
        row.isInformational -> MaterialTheme.colorScheme.onSurfaceVariant
        row.isMatch -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parity_row_${row.tableKey}")
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = row.labelHi,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (row.isInformational) FontWeight.Normal else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.7f)
            )
            Text(
                text = fbText,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = if (hasFbError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (hasFbError) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.75f)
            )
            Text(
                text = myText,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.75f)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = statusColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(0.95f)
            )
        }
        if (row.note.isNotBlank()) {
            Text(
                text = row.note,
                style = MaterialTheme.typography.bodySmall,
                color = if (hasFbError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 5.dp)
            )
        }
    }
}

