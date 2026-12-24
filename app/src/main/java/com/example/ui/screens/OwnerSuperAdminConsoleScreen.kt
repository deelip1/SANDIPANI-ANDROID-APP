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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLog
import com.example.data.model.AuditLogAction
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.util.DynamicPermissionKey
import com.example.util.DynamicRbacEngine
import com.example.util.OWNER_ROLE_DISPLAY
import com.example.util.PrincipalAppointmentRecord
import com.example.util.PrincipalAppointmentStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val OWNER_CONSOLE_DATABASE_TAB_INDEX = 4

private enum class OwnerConsoleTab(val labelHi: String, val labelEn: String) {
    PRINCIPAL_MGMT("प्राचार्य नियुक्ति", "Principal Management"),
    VICE_PRINCIPAL_MGMT("उप-प्राचार्य नियुक्ति", "Vice Principal"),
    ROLE_MATRIX("रोल अनुमति मैट्रिक्स", "Role Matrix"),
    USER_OVERRIDES("यूज़र ओवरराइड", "User Overrides"),
    DATABASE_MIGRATION("डेटाबेस बैकअप व MySQL स्विच", "Backup & MySQL Switch"),
    AUDIT_TRAIL("ऑडिट लॉग", "Audit Trail")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerSuperAdminConsoleScreen(
    isVerifiedSuperAdminOwner: Boolean,
    settings: SchoolSettings,
    staffProfiles: List<StaffProfile>,
    auditLogs: List<AuditLog>,
    isBusy: Boolean,
    onSaveDynamicPermissionMatrix: (
        roleMatrix: Map<String, Map<String, Boolean>>,
        userOverrides: Map<String, Map<String, Boolean>>,
        summary: String
    ) -> Unit,
    onAppointPrincipal: (
        targetUid: String,
        targetName: String,
        targetEmail: String,
        employeeId: String,
        designation: String,
        effectiveFromDate: String,
        effectiveToDate: String,
        remarks: String
    ) -> Unit,
    onUpdatePrincipalStatus: (
        appointmentId: String,
        targetUid: String,
        newStatus: PrincipalAppointmentStatus,
        remarks: String
    ) -> Unit,
    onBack: () -> Unit,
    onSaveDynamicPermissionMatrixWithResult: ((
        roleMatrix: Map<String, Map<String, Boolean>>,
        userOverrides: Map<String, Map<String, Boolean>>,
        summary: String,
        notifyUsers: Boolean,
        broadcastToAll: Boolean,
        affectedUids: List<String>,
        onResult: (Boolean, String?) -> Unit
    ) -> Unit)? = null,
    onToggleSuperAdminNotifications: ((Boolean) -> Unit)? = null,
    onSetSchoolDefaultTheme: ((com.example.util.AppThemeOption, Boolean) -> Unit)? = null,
    onAppointPrincipalWithNotify: ((
        targetUid: String,
        targetName: String,
        targetEmail: String,
        employeeId: String,
        designation: String,
        effectiveFromDate: String,
        effectiveToDate: String,
        remarks: String,
        notifyUsers: Boolean
    ) -> Unit)? = null,
    onUpdatePrincipalStatusWithNotify: ((
        appointmentId: String,
        targetUid: String,
        newStatus: PrincipalAppointmentStatus,
        remarks: String,
        notifyUsers: Boolean
    ) -> Unit)? = null,
    onOpenLiveRolePreview: (() -> Unit)? = null,
    onOpenAppPresentation: (() -> Unit)? = null,
    onAppointVicePrincipal: ((
        targetUid: String,
        targetName: String,
        targetEmail: String,
        employeeId: String,
        designation: String,
        wingScope: com.example.util.VicePrincipalWingScope,
        effectiveFromDate: String,
        effectiveToDate: String,
        remarks: String,
        notifyUsers: Boolean
    ) -> Unit)? = null,
    onUpdateVicePrincipalStatus: ((
        appointmentId: String,
        targetUid: String,
        newStatus: PrincipalAppointmentStatus,
        remarks: String,
        notifyUsers: Boolean
    ) -> Unit)? = null,
    currentZoomLabel: String? = null,
    onOpenZoomDialog: (() -> Unit)? = null,
    actorName: String = OWNER_ROLE_DISPLAY,
    initialTabIndex: Int = 0
) {
    BackHandler { onBack() }

    if (!isVerifiedSuperAdminOwner) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Owner / Super Admin Console") },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("owner_console_back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { inner ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = "Locked",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            "Access Restricted — Owner / Super Admin Only",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            "केवल सत्यापित Owner / Super Admin ($OWNER_ROLE_DISPLAY) ही प्राचार्य नियुक्ति तथा डायनामिक भूमिका-अनुमति मैट्रिक्स का प्रबंधन कर सकते हैं।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(onClick = onBack) { Text("वापस जाएँ") }
                    }
                }
            }
        }
        return
    }

    var selectedTabIndex by remember(initialTabIndex) {
        mutableIntStateOf(initialTabIndex.coerceIn(0, OwnerConsoleTab.entries.lastIndex))
    }
    var focusedMatrixRole by remember { mutableStateOf(StaffRole.PRINCIPAL) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val consoleContext = LocalContext.current
    val dataProviderState by com.example.data.migration.DatabaseProviderManager.state.collectAsState()
    androidx.compose.runtime.LaunchedEffect(consoleContext) {
        com.example.data.migration.DatabaseProviderManager.init(consoleContext)
    }
    var isSavingMatrix by remember { mutableStateOf(false) }
    var matrixErrorBanner by remember { mutableStateOf<String?>(null) }

    // Hydrate sensible defaults (including Wing In-charge) without overwriting saved Super Admin edits
    var draftRoleMatrix by remember(settings.rolePermissionsMatrix) {
        mutableStateOf(
            DynamicRbacEngine.hydrateMissingRoleDefaults(settings.rolePermissionsMatrix)
        )
    }
    var draftUserOverrides by remember(settings.userPermissionOverrides) {
        mutableStateOf(
            settings.userPermissionOverrides.mapValues { (_, perms) -> perms.toMap() }
        )
    }

    var masterNotifyEnabled by remember(settings.superAdminNotificationsEnabled) {
        mutableStateOf(settings.superAdminNotificationsEnabled)
    }
    var matrixNotifyUsers by remember(settings.superAdminNotificationsEnabled) {
        mutableStateOf(settings.superAdminNotificationsEnabled)
    }
    var matrixBroadcastAll by remember { mutableStateOf(false) }
    var userOverrideNotifyTarget by remember(settings.superAdminNotificationsEnabled) {
        mutableStateOf(settings.superAdminNotificationsEnabled)
    }
    var showPrivacyCharter by remember { mutableStateOf(false) }

    if (showPrivacyCharter) {
        com.example.ui.components.PrivacyCharterDialog(
            onDismiss = { showPrivacyCharter = false }
        )
    }

    val performFastMatrixSave: (String, Boolean, Boolean, List<String>) -> Unit = { summary, notifyUsers, broadcastAll, affectedUids ->
        matrixErrorBanner = null
        if (onSaveDynamicPermissionMatrixWithResult != null) {
            isSavingMatrix = true
            onSaveDynamicPermissionMatrixWithResult(
                draftRoleMatrix,
                draftUserOverrides,
                summary,
                notifyUsers,
                broadcastAll,
                affectedUids
            ) { success, errMsg ->
                isSavingMatrix = false
                if (success) {
                    matrixErrorBanner = null
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (notifyUsers) {
                                "अनुमतियाँ सेव की गईं व प्रभावित यूज़र्स को सूचित किया गया।"
                            } else {
                                "अनुमतियाँ साइलेंट सेव की गईं (यूज़र नोटिफिकेशन OFF)।"
                            }
                        )
                    }
                } else {
                    matrixErrorBanner = errMsg ?: "Firestore में अनुमतियाँ सेव करने में त्रुटि हुई।"
                }
            }
        } else {
            onSaveDynamicPermissionMatrix(draftRoleMatrix, draftUserOverrides, summary)
            scope.launch {
                snackbarHostState.showSnackbar("अनुमतियाँ सेव करने का अनुरोध भेजा गया।")
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Super Admin Governance Console",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            OWNER_ROLE_DISPLAY,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("owner_console_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { selectedTabIndex = OWNER_CONSOLE_DATABASE_TAB_INDEX },
                        modifier = Modifier.testTag("owner_console_open_db_top_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storage,
                            contentDescription = "डेटाबेस बैकअप व MySQL स्विच",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    IconButton(
                        onClick = { showPrivacyCharter = true },
                        modifier = Modifier.testTag("owner_console_privacy_charter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "डेटा गोपनीयता चार्टर / Privacy Charter",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    if (onOpenZoomDialog != null) {
                        IconButton(
                            onClick = onOpenZoomDialog,
                            modifier = Modifier.testTag("owner_console_zoom_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FormatSize,
                                contentDescription = "ऐप ज़ूम स्तर (${currentZoomLabel ?: "100%"}) / App Zoom",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    if (onOpenAppPresentation != null) {
                        IconButton(
                            onClick = onOpenAppPresentation,
                            modifier = Modifier.testTag("owner_console_open_ppt_top_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Slideshow,
                                contentDescription = "Super Admin PPT एवं PDF प्रस्तुति खोलें",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    if (onOpenLiveRolePreview != null) {
                        TextButton(
                            onClick = onOpenLiveRolePreview,
                            modifier = Modifier.testTag("owner_console_live_preview_btn")
                        ) {
                            Text(
                                text = "लाइव प्रीव्यू",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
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
            // Visible Firestore Save Error Banner (never hangs silently)
            matrixErrorBanner?.let { errText ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("role_matrix_error_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "सेव त्रुटि: $errText",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { matrixErrorBanner = null }) {
                            Text("बंद करें", color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
            // Active MySQL / Degraded API Warning Banner with permanent 1-Click Rollback to Firebase
            if (dataProviderState.activeMode == com.example.data.migration.DataProviderMode.MYSQL || dataProviderState.isApiDegraded) {
                Surface(
                    color = if (dataProviderState.isApiDegraded) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_mysql_banner_with_rollback")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (dataProviderState.isApiDegraded) {
                                "Hostinger MySQL API अनुपलब्ध: ${dataProviderState.degradedReasonHi.ifBlank { "नेटवर्क / 5xx त्रुटि" }}"
                            } else {
                                "सक्रिय डेटाबेस: Hostinger MySQL API (Zero-Downtime Rollback उपलब्ध)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (dataProviderState.isApiDegraded) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                com.example.data.migration.DatabaseProviderManager.rollbackToFirebase(
                                    actorName = actorName,
                                    nowIso = com.example.data.migration.HostingerApiClient.nowIsoUtc()
                                )
                                scope.launch {
                                    snackbarHostState.showSnackbar("Firebase Firestore पर सफलतापूर्वक Rollback किया गया।")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("owner_header_rollback_firebase_btn")
                        ) {
                            Text("Rollback", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            // Verified Owner Identity Strip + Master Super Admin Notification Toggle + School Default Theme
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.GppGood,
                            contentDescription = "Verified Owner",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                OWNER_ROLE_DISPLAY,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                "सत्यापित ओनर खाता (Protected) • सभी अनुमतियाँ लाइव लागू होती हैं",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }

                    // PART 3: Master Toggle — Send Notifications for Super Admin Actions (ON / OFF)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        border = BorderStroke(
                            1.dp,
                            if (masterNotifyEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (masterNotifyEnabled) {
                                        "Super Admin कार्य नोटिफिकेशन: ON"
                                    } else {
                                        "Super Admin कार्य नोटिफिकेशन: OFF (Silent Mode)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (masterNotifyEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (masterNotifyEnabled) {
                                        "ON: अनुमति/रोल बदलाव पर प्रभावित यूज़र्स को नोटिफिकेशन व बेल बैज मिलेगा।"
                                    } else {
                                        "OFF: बदलाव चुपचाप सेव होंगे (कोई यूज़र अलर्ट नहीं, केवल निजी ऑडिट लॉग)।"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = masterNotifyEnabled,
                                onCheckedChange = { enabled ->
                                    masterNotifyEnabled = enabled
                                    matrixNotifyUsers = enabled
                                    userOverrideNotifyTarget = enabled
                                    onToggleSuperAdminNotifications?.invoke(enabled)
                                },
                                modifier = Modifier.testTag("super_admin_master_notification_switch")
                            )
                        }
                    }

                    // PART 1: School-Wide Default Theme Quick Strip
                    if (onSetSchoolDefaultTheme != null) {
                        val currentDefaultTheme = remember(settings.defaultSchoolTheme) {
                            com.example.util.AppThemeOption.fromName(settings.defaultSchoolTheme)
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                Text(
                                    text = "डिफ़ॉल्ट थीम:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            items(com.example.util.AppThemeOption.entries, key = { it.name }) { themeOpt ->
                                FilterChip(
                                    selected = themeOpt == currentDefaultTheme,
                                    onClick = {
                                        onSetSchoolDefaultTheme(themeOpt, masterNotifyEnabled)
                                    },
                                    label = { Text(themeOpt.titleEn.substringBefore(" (")) },
                                    modifier = Modifier.testTag("school_default_theme_chip_${themeOpt.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // Super Admin Exclusive Official 27-Slide PPTX & PDF Studio
                    if (onOpenAppPresentation != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_console_ppt_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Slideshow,
                                    contentDescription = "Super Admin PPT Studio",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "आधिकारिक ऐप प्रस्तुति PPTX / PDF (केवल Super Admin)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "33 स्लाइड्स • 22 मॉड्यूल: एंटी-फ्रॉड व सुरक्षा ऑडिट, DPDP 2023 गोपनीयता, MPBSE 9–12, DPI Pre-Board, QR Admit Card, App Zoom (85–150%) व Offline Sync",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = onOpenAppPresentation,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("owner_console_open_ppt_card_btn")
                                ) {
                                    Text(
                                        text = "PPT खोलें",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // 1-Tap Direct Jump to Database Backup (.json) & Hostinger MySQL Switch
                    if (selectedTabIndex != OWNER_CONSOLE_DATABASE_TAB_INDEX) {
                        FilledTonalButton(
                            onClick = { selectedTabIndex = OWNER_CONSOLE_DATABASE_TAB_INDEX },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("owner_console_open_db_header_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Storage,
                                contentDescription = "डेटाबेस बैकअप व MySQL स्विच",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "डेटाबेस बैकअप (.json) व MySQL स्विच खोलें",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                edgePadding = 12.dp
            ) {
                OwnerConsoleTab.entries.forEachIndexed { idx, tab ->
                    Tab(
                        selected = selectedTabIndex == idx,
                        onClick = { selectedTabIndex = idx },
                        modifier = Modifier.testTag("owner_tab_${tab.name.lowercase()}"),
                        text = {
                            Text(
                                "${tab.labelHi}\n${tab.labelEn}",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2
                            )
                        }
                    )
                }
            }

            when (OwnerConsoleTab.entries[selectedTabIndex]) {
                OwnerConsoleTab.PRINCIPAL_MGMT -> PrincipalManagementTab(
                    settings = settings,
                    staffProfiles = staffProfiles,
                    isBusy = isBusy,
                    defaultNotifyUsers = masterNotifyEnabled,
                    onAppointPrincipal = { uid, name, email, empId, desig, fromDate, toDate, rem, notify ->
                        if (onAppointPrincipalWithNotify != null) {
                            onAppointPrincipalWithNotify(uid, name, email, empId, desig, fromDate, toDate, rem, notify)
                        } else {
                            onAppointPrincipal(uid, name, email, empId, desig, fromDate, toDate, rem)
                        }
                    },
                    onUpdatePrincipalStatus = { apptId, targetUid, newStatus, rem, notify ->
                        if (onUpdatePrincipalStatusWithNotify != null) {
                            onUpdatePrincipalStatusWithNotify(apptId, targetUid, newStatus, rem, notify)
                        } else {
                            onUpdatePrincipalStatus(apptId, targetUid, newStatus, rem)
                        }
                    },
                    onJumpToPrincipalPermissions = {
                        focusedMatrixRole = StaffRole.PRINCIPAL
                        selectedTabIndex = OwnerConsoleTab.ROLE_MATRIX.ordinal
                    }
                )

                OwnerConsoleTab.VICE_PRINCIPAL_MGMT -> VicePrincipalManagementTab(
                    settings = settings,
                    staffProfiles = staffProfiles,
                    isBusy = isBusy,
                    defaultNotifyUsers = masterNotifyEnabled,
                    onAppointVicePrincipal = { uid, name, email, empId, desig, wingScope, fromDate, toDate, rem, notify ->
                        onAppointVicePrincipal?.invoke(uid, name, email, empId, desig, wingScope, fromDate, toDate, rem, notify)
                    },
                    onUpdateVicePrincipalStatus = { apptId, targetUid, newStatus, rem, notify ->
                        onUpdateVicePrincipalStatus?.invoke(apptId, targetUid, newStatus, rem, notify)
                    },
                    onJumpToVicePrincipalPermissions = {
                        focusedMatrixRole = StaffRole.VICE_PRINCIPAL
                        selectedTabIndex = OwnerConsoleTab.ROLE_MATRIX.ordinal
                    }
                )

                OwnerConsoleTab.ROLE_MATRIX -> RolePermissionMatrixTab(
                    selectedRole = focusedMatrixRole,
                    onSelectRole = { focusedMatrixRole = it },
                    draftRoleMatrix = draftRoleMatrix,
                    onTogglePermission = { role, perm, enabled ->
                        val updatedRoleMap = (draftRoleMatrix[role.name].orEmpty() + (perm.key to enabled))
                        draftRoleMatrix = draftRoleMatrix + (role.name to updatedRoleMap)
                    },
                    onToggleGroupPermissions = { role, perms, enabled ->
                        val existing = draftRoleMatrix[role.name].orEmpty().toMutableMap()
                        perms.forEach { perm ->
                            val blockedForStudentParent = enabled &&
                                (role == StaffRole.STUDENT || role == StaffRole.PARENT) &&
                                (perm == DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES ||
                                    perm == DynamicPermissionKey.COUNSELING_PTM_TRACKER)
                            if (!blockedForStudentParent) {
                                existing[perm.key] = enabled
                            }
                        }
                        draftRoleMatrix = draftRoleMatrix + (role.name to existing)
                    },
                    onResetRoleDefaults = { role ->
                        val defaults = DynamicRbacEngine.defaultPermissionsForRole(role)
                            .mapKeys { it.key.key }
                        draftRoleMatrix = draftRoleMatrix + (role.name to defaults)
                    },
                    notifyUsers = matrixNotifyUsers,
                    onToggleNotifyUsers = { matrixNotifyUsers = it },
                    broadcastToAll = matrixBroadcastAll,
                    onToggleBroadcastToAll = { matrixBroadcastAll = it },
                    isBusy = isBusy || isSavingMatrix,
                    onSaveMatrix = {
                        val affectedRoleUids = staffProfiles
                            .filter {
                                val u = it.userId.ifBlank { it.id }
                                u.isNotBlank() && settings.roleForUser(u, it.email) == focusedMatrixRole
                            }
                            .map { it.userId.ifBlank { it.id } }
                        performFastMatrixSave(
                            "Super Admin updated live Role Permission Matrix (focused role: ${focusedMatrixRole.hindiLabel})",
                            matrixNotifyUsers,
                            matrixBroadcastAll,
                            affectedRoleUids
                        )
                    }
                )

                OwnerConsoleTab.USER_OVERRIDES -> UserPermissionOverridesTab(
                    settings = settings,
                    staffProfiles = staffProfiles,
                    draftRoleMatrix = draftRoleMatrix,
                    draftUserOverrides = draftUserOverrides,
                    onSetUserOverride = { uid, permKey, value ->
                        val current = draftUserOverrides[uid].orEmpty().toMutableMap()
                        if (value == null) {
                            current.remove(permKey)
                        } else {
                            current[permKey] = value
                        }
                        draftUserOverrides = if (current.isEmpty()) {
                            draftUserOverrides - uid
                        } else {
                            draftUserOverrides + (uid to current)
                        }
                    },
                    notifyAffectedUser = userOverrideNotifyTarget,
                    onToggleNotifyAffectedUser = { userOverrideNotifyTarget = it },
                    isBusy = isBusy || isSavingMatrix,
                    onSaveOverrides = { targetLabel, targetUid ->
                        performFastMatrixSave(
                            "Super Admin updated individual permission overrides ($targetLabel)",
                            userOverrideNotifyTarget,
                            false,
                            listOfNotNull(targetUid.takeIf { it.isNotBlank() })
                        )
                    }
                )

                OwnerConsoleTab.DATABASE_MIGRATION -> DatabaseMigrationTab(
                    ownerId = settings.ownerId,
                    actorName = actorName,
                    onShowMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )

                OwnerConsoleTab.AUDIT_TRAIL -> GovernanceAuditTrailTab(auditLogs = auditLogs)
            }
        }
    }
}

@Composable
private fun PrincipalManagementTab(
    settings: SchoolSettings,
    staffProfiles: List<StaffProfile>,
    isBusy: Boolean,
    defaultNotifyUsers: Boolean,
    onAppointPrincipal: (String, String, String, String, String, String, String, String, Boolean) -> Unit,
    onUpdatePrincipalStatus: (String, String, PrincipalAppointmentStatus, String, Boolean) -> Unit,
    onJumpToPrincipalPermissions: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCandidate by remember { mutableStateOf<StaffProfile?>(null) }
    var effectiveFrom by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }
    var effectiveTo by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var showConfirmAppointDialog by remember { mutableStateOf(false) }
    var dialogNotifyUsers by remember(defaultNotifyUsers) { mutableStateOf(defaultNotifyUsers) }
    var statusActionTarget by remember { mutableStateOf<Pair<PrincipalAppointmentRecord, PrincipalAppointmentStatus>?>(null) }
    var statusActionRemark by remember { mutableStateOf("") }

    val eligibleCandidates = remember(staffProfiles, searchQuery, settings.ownerId) {
        val q = searchQuery.trim().lowercase()
        staffProfiles
            .filter { profile ->
                val uid = profile.userId.ifBlank { profile.id }
                uid.isNotBlank() &&
                    uid != settings.ownerId &&
                    !DynamicRbacEngine.isVerifiedOwnerEmail(profile.email)
            }
            .filter { profile ->
                if (q.isBlank()) true
                else profile.displayName.lowercase().contains(q) ||
                    profile.email.lowercase().contains(q) ||
                    profile.employeeId.lowercase().contains(q) ||
                    profile.resolvedUniqueId.lowercase().contains(q) ||
                    profile.designation.lowercase().contains(q)
            }
            .sortedBy { it.displayName.lowercase() }
    }

    val appointments = remember(settings.principalAppointments) {
        settings.parsedPrincipalAppointments.sortedByDescending { it.appointedAtMillis }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "नया प्राचार्य नियुक्त करें (Appoint Principal)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        "केवल Owner / Super Admin ही किसी सत्यापित स्टाफ सदस्य को प्राचार्य भूमिका सौंप सकते हैं। Admin या Principal इस भूमिका को बना या बदल नहीं सकते।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = onJumpToPrincipalPermissions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("jump_principal_permissions_btn")
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Principal की लाइव अनुमतियाँ (Print/PDF/Excel/Approval) सेट करें")
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("स्टाफ खोजें (नाम / Employee ID / ईमेल / पदनाम)") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("principal_candidate_search")
                    )

                    if (eligibleCandidates.isEmpty()) {
                        Text(
                            "कोई सत्यापित स्टाफ प्रोफ़ाइल नहीं मिली।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(eligibleCandidates.take(20), key = { it.userId.ifBlank { it.id } }) { prof ->
                                val isSelected = selectedCandidate?.id == prof.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedCandidate = prof },
                                    label = {
                                        val emp = prof.employeeId.ifBlank { prof.resolvedUniqueId }
                                        Text("${prof.displayName.ifBlank { prof.email }} ($emp)")
                                    }
                                )
                            }
                        }
                    }

                    selectedCandidate?.let { cand ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    cand.displayName.ifBlank { cand.email },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Employee ID: ${cand.employeeId.ifBlank { cand.resolvedUniqueId }} • पदनाम: ${cand.designation.ifBlank { "Staff" }}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "Email: ${cand.email.ifBlank { "-" }} • वर्तमान भूमिका: ${StaffRole.safeValueOf(cand.role).hindiLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = effectiveFrom,
                                onValueChange = { effectiveFrom = it },
                                label = { Text("प्रभावी दिनांक (From)") },
                                placeholder = { Text("YYYY-MM-DD") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = effectiveTo,
                                onValueChange = { effectiveTo = it },
                                label = { Text("समाप्ति दिनांक (Optional)") },
                                placeholder = { Text("YYYY-MM-DD") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = remarks,
                            onValueChange = { remarks = it },
                            label = { Text("नियुक्ति टिप्पणी / आदेश संख्या (Remarks)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { showConfirmAppointDialog = true },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("appoint_principal_btn")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("प्राचार्य (Principal) के रूप में नियुक्त करें")
                        }
                    }
                }
            }
        }

        item {
            Text(
                "प्राचार्य नियुक्ति इतिहास एवं प्रबंधन (${appointments.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (appointments.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Text(
                        "अभी तक कोई औपचारिक प्राचार्य नियुक्ति दर्ज नहीं की गई है। ऊपर से किसी सत्यापित स्टाफ सदस्य का चयन कर नियुक्ति करें।",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(appointments, key = { it.id.ifBlank { "${it.userUid}_${it.appointedAtMillis}" } }) { appt ->
                val isActive = appt.statusEnum == PrincipalAppointmentStatus.ACTIVE
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    )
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
                            Text(
                                appt.userName.ifBlank { appt.userEmail },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            AssistChip(
                                onClick = {},
                                label = { Text(appt.statusEnum.labelHi) }
                            )
                        }
                        Text(
                            "Emp ID: ${appt.employeeId.ifBlank { "-" }} • ${appt.designation.ifBlank { "Principal" }} • ${appt.userEmail}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "अवधि: ${appt.effectiveFromDate.ifBlank { "तत्काल" }} → ${appt.effectiveToDate.ifBlank { "निरंतर" }} • नियुक्तकर्ता: ${appt.appointedByName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (appt.remarks.isNotBlank()) {
                            Text(
                                "टिप्पणी: ${appt.remarks}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isActive) {
                                Button(
                                    onClick = {
                                        statusActionRemark = ""
                                        statusActionTarget = appt to PrincipalAppointmentStatus.ACTIVE
                                    },
                                    enabled = !isBusy
                                ) { Text("सक्रिय करें") }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        statusActionRemark = ""
                                        statusActionTarget = appt to PrincipalAppointmentStatus.INACTIVE
                                    },
                                    enabled = !isBusy
                                ) { Text("निष्क्रिय करें") }
                                Button(
                                    onClick = {
                                        statusActionRemark = ""
                                        statusActionTarget = appt to PrincipalAppointmentStatus.REVOKED
                                    },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                ) { Text("निरस्त (Revoke)") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmAppointDialog && selectedCandidate != null) {
        val cand = selectedCandidate!!
        AlertDialog(
            onDismissRequest = { showConfirmAppointDialog = false },
            icon = { Icon(Icons.Filled.Security, contentDescription = null) },
            title = { Text("प्राचार्य नियुक्ति की पुष्टि करें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "क्या आप '${cand.displayName.ifBlank { cand.email }}' (${cand.employeeId.ifBlank { cand.resolvedUniqueId }}) को Principal के रूप में नियुक्त करना चाहते हैं?\n\nप्रभावी दिनांक: ${effectiveFrom.ifBlank { "आज से" }}\nयह क्रिया ऑडिट लॉग में स्थायी रूप से दर्ज होगी।"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "प्रभावित यूज़र को सूचित करें (Notify user)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = dialogNotifyUsers,
                            onCheckedChange = { dialogNotifyUsers = it },
                            modifier = Modifier.testTag("appoint_principal_notify_switch")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmAppointDialog = false
                        onAppointPrincipal(
                            cand.userId.ifBlank { cand.id },
                            cand.displayName.ifBlank { cand.email },
                            cand.email,
                            cand.employeeId.ifBlank { cand.resolvedUniqueId },
                            cand.designation.ifBlank { "Principal" },
                            effectiveFrom,
                            effectiveTo,
                            remarks,
                            dialogNotifyUsers
                        )
                        selectedCandidate = null
                        remarks = ""
                    }
                ) { Text("हाँ, नियुक्त करें") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmAppointDialog = false }) { Text("रद्द करें") }
            }
        )
    }

    statusActionTarget?.let { (appt, targetStatus) ->
        AlertDialog(
            onDismissRequest = { statusActionTarget = null },
            title = { Text("प्राचार्य स्थिति बदलें: ${targetStatus.labelHi}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${appt.userName} की प्राचार्य नियुक्ति स्थिति '${targetStatus.labelEn}' की जाएगी।")
                    OutlinedTextField(
                        value = statusActionRemark,
                        onValueChange = { statusActionRemark = it },
                        label = { Text("कारण / टिप्पणी (Remark)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "प्रभावित यूज़र को सूचित करें (Notify user)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = dialogNotifyUsers,
                            onCheckedChange = { dialogNotifyUsers = it },
                            modifier = Modifier.testTag("principal_status_notify_switch")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdatePrincipalStatus(appt.id, appt.userUid, targetStatus, statusActionRemark, dialogNotifyUsers)
                        statusActionTarget = null
                    }
                ) { Text("पुष्टि करें") }
            },
            dismissButton = {
                TextButton(onClick = { statusActionTarget = null }) { Text("रद्द करें") }
            }
        )
    }
}

@Composable
private fun RolePermissionMatrixTab(
    selectedRole: StaffRole,
    onSelectRole: (StaffRole) -> Unit,
    draftRoleMatrix: Map<String, Map<String, Boolean>>,
    onTogglePermission: (StaffRole, DynamicPermissionKey, Boolean) -> Unit,
    onToggleGroupPermissions: (StaffRole, List<DynamicPermissionKey>, Boolean) -> Unit,
    onResetRoleDefaults: (StaffRole) -> Unit,
    notifyUsers: Boolean,
    onToggleNotifyUsers: (Boolean) -> Unit,
    broadcastToAll: Boolean,
    onToggleBroadcastToAll: (Boolean) -> Unit,
    isBusy: Boolean,
    onSaveMatrix: () -> Unit
) {
    val currentMap = draftRoleMatrix[selectedRole.name].orEmpty()
    val groupedPerms = remember { DynamicPermissionKey.entries.groupBy { it.group } }
    val groupNames = remember(groupedPerms) { groupedPerms.keys.toList() }
    var selectedGroupFilter by remember { mutableStateOf("ALL") }
    val totalEnabledCount = remember(currentMap) {
        DynamicPermissionKey.entries.count { currentMap[it.key] == true }
    }
    val visibleGroups = remember(groupedPerms, selectedGroupFilter) {
        if (selectedGroupFilter == "ALL") groupedPerms
        else groupedPerms.filterKeys { it == selectedGroupFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "भूमिका चुनें (Select Role — ${DynamicRbacEngine.MATRIX_ROLES.size} Roles)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DynamicRbacEngine.MATRIX_ROLES, key = { it.name }) { role ->
                    FilterChip(
                        selected = role == selectedRole,
                        onClick = { onSelectRole(role) },
                        modifier = Modifier.testTag("matrix_role_chip_${role.name.lowercase()}"),
                        label = { Text(role.hindiLabel) }
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "${selectedRole.hindiLabel} (${selectedRole.name})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    "$totalEnabledCount/${DynamicPermissionKey.entries.size} ON",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            when (selectedRole) {
                                StaffRole.PRINCIPAL ->
                                    "डिफ़ॉल्ट: View Reports व Counseling & PTM (Private Notes सहित) = ON, Print / PDF / Excel = OFF — आप नीचे से कभी भी ON/OFF कर सकते हैं।"
                                StaffRole.WING_INCHARGE ->
                                    "डिफ़ॉल्ट (विंग प्रभारी): Wing Dashboard, Master Timetable, Attendance/Rubric View, Counseling Reports व PTM Tracker = ON • Private Notes/Approve/Print/PDF = OFF।"
                                StaffRole.COUNSELOR ->
                                    "डिफ़ॉल्ट (परामर्शदाता / मेंटर): Psychometric Testing, Counseling Reports, Strictly Confidential Private Notes, PTM Tracker व Counseling PDF Export = ON।"
                                StaffRole.TEACHER ->
                                    "डिफ़ॉल्ट (शिक्षक): Attendance, Rubrics, MPBSE Marks Entry, Counseling Reports व PTM Tracker = ON • Confidential Private Notes = OFF (Super Admin द्वारा नियंत्रित)।"
                                StaffRole.STUDENT, StaffRole.PARENT ->
                                    "डिफ़ॉल्ट: Own Admit Card, Counseling Report View, Self-Attempt Psychometric Test = ON • Confidential Private Notes व PTM Admin Tracker हमेशा सुरक्षित रूप से प्रतिबंधित।"
                                else ->
                                    "नीचे किसी भी अनुमति को ON/OFF करें और Save दबाते ही यह लाइव लागू हो जाएगी।"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(
                        onClick = { onResetRoleDefaults(selectedRole) },
                        modifier = Modifier.testTag("reset_role_defaults_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reset Role Defaults")
                    }
                }
            }
        }

        // Category / Module Quick-Filter Chips (including Counseling & PTM)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "अनुमति श्रेणी फ़िल्टर (Filter Permission Category)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "cat_ALL") {
                        FilterChip(
                            selected = selectedGroupFilter == "ALL",
                            onClick = { selectedGroupFilter = "ALL" },
                            modifier = Modifier.testTag("matrix_group_filter_all"),
                            label = { Text("सभी (${DynamicPermissionKey.entries.size})") }
                        )
                    }
                    items(groupNames, key = { "cat_$it" }) { group ->
                        val groupKeys = groupedPerms[group].orEmpty()
                        val enabledInGroup = groupKeys.count { currentMap[it.key] == true }
                        val chipTag = "matrix_group_filter_${group.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                        FilterChip(
                            selected = selectedGroupFilter == group,
                            onClick = { selectedGroupFilter = group },
                            modifier = Modifier.testTag(chipTag),
                            label = { Text("$group ($enabledInGroup/${groupKeys.size})") }
                        )
                    }
                }
            }
        }

        visibleGroups.forEach { (groupName, keys) ->
            val enabledInGroup = keys.count { currentMap[it.key] == true }
            val isCounselingGroup = groupName == "Counseling & PTM"
            item(key = "group_$groupName") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCounselingGroup) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.28f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ),
                    border = if (isCounselingGroup) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
                    } else null
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    groupName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCounselingGroup) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        "$enabledInGroup/${keys.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                TextButton(
                                    onClick = { onToggleGroupPermissions(selectedRole, keys, true) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("group_all_on_${groupName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                                ) {
                                    Text("All ON", style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(
                                    onClick = { onToggleGroupPermissions(selectedRole, keys, false) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("group_all_off_${groupName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                                ) {
                                    Text("All OFF", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        if (isCounselingGroup) {
                            Text(
                                "मनोवैज्ञानिक परीक्षण, करियर व व्यक्तिगत काउंसलिंग तथा PTM ट्रैकर अधिकार (Firestore Rules सिंक्ड)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        keys.forEachIndexed { index, perm ->
                            val checked = currentMap[perm.key] == true
                            val isConfidentialPerm = perm == DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES
                            val isStudentSelfTest = perm == DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST
                            val isRestrictedForStudentParent =
                                (selectedRole == StaffRole.STUDENT || selectedRole == StaffRole.PARENT) &&
                                    (isConfidentialPerm || perm == DynamicPermissionKey.COUNSELING_PTM_TRACKER)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        "${perm.labelHi} (${perm.labelEn})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            perm.key,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isConfidentialPerm) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.errorContainer
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Lock,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                    Text(
                                                        "Confidential",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onErrorContainer
                                                    )
                                                }
                                            }
                                        } else if (isStudentSelfTest) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    "Self-Attempt",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (isRestrictedForStudentParent) {
                                        Text(
                                            "छात्र/अभिभावक के लिए सुरक्षा नियम द्वारा प्रतिबंधित (Server-Enforced)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                Switch(
                                    checked = if (isRestrictedForStudentParent) false else checked,
                                    enabled = !isRestrictedForStudentParent,
                                    onCheckedChange = { onTogglePermission(selectedRole, perm, it) },
                                    modifier = Modifier.testTag("perm_switch_${selectedRole.name.lowercase()}_${perm.key}")
                                )
                            }
                            if (index < keys.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "प्रभावित यूज़र्स को सूचित करें (Notify affected users)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (notifyUsers) "सेव होने पर यूज़र्स को नोटिफिकेशन बेल में सूचना दिखेगी"
                                else "साइलेंट सेव — कोई यूज़र नोटिफिकेशन नहीं भेजा जाएगा",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = notifyUsers,
                            onCheckedChange = onToggleNotifyUsers,
                            modifier = Modifier.testTag("role_matrix_notify_users_switch")
                        )
                    }
                    if (notifyUsers) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !broadcastToAll,
                                onClick = { onToggleBroadcastToAll(false) },
                                label = { Text("केवल प्रभावित भूमिका (${selectedRole.hindiLabel})") }
                            )
                            FilterChip(
                                selected = broadcastToAll,
                                onClick = { onToggleBroadcastToAll(true) },
                                label = { Text("सभी यूज़र्स को ब्रॉडकास्ट") }
                            )
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = onSaveMatrix,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_permission_matrix_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("अनुमतियाँ सेव हो रही हैं (Saving...)")
                } else {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("अनुमतियाँ सेव करें और लाइव लागू करें (Save Permissions)")
                }
            }
        }
    }
}

@Composable
private fun UserPermissionOverridesTab(
    settings: SchoolSettings,
    staffProfiles: List<StaffProfile>,
    draftRoleMatrix: Map<String, Map<String, Boolean>>,
    draftUserOverrides: Map<String, Map<String, Boolean>>,
    onSetUserOverride: (uid: String, permKey: String, value: Boolean?) -> Unit,
    notifyAffectedUser: Boolean,
    onToggleNotifyAffectedUser: (Boolean) -> Unit,
    isBusy: Boolean,
    onSaveOverrides: (targetLabel: String, targetUid: String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedUser by remember { mutableStateOf<StaffProfile?>(null) }
    var selectedGroupFilter by remember { mutableStateOf("ALL") }
    val groupedPerms = remember { DynamicPermissionKey.entries.groupBy { it.group } }
    val groupNames = remember(groupedPerms) { groupedPerms.keys.toList() }

    val users = remember(staffProfiles, query, settings.ownerId) {
        val q = query.trim().lowercase()
        staffProfiles
            .filter {
                val uid = it.userId.ifBlank { it.id }
                uid.isNotBlank() && uid != settings.ownerId && !DynamicRbacEngine.isVerifiedOwnerEmail(it.email)
            }
            .filter {
                q.isBlank() || it.displayName.lowercase().contains(q) ||
                    it.email.lowercase().contains(q) ||
                    it.employeeId.lowercase().contains(q)
            }
            .sortedBy { it.displayName.lowercase() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("व्यक्तिगत यूज़र खोजें (नाम / ईमेल / Emp ID)") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(users.take(25), key = { it.userId.ifBlank { it.id } }) { profile ->
                    val uid = profile.userId.ifBlank { profile.id }
                    val overrideCount = draftUserOverrides[uid]?.size ?: 0
                    FilterChip(
                        selected = selectedUser?.id == profile.id,
                        onClick = { selectedUser = profile },
                        label = {
                            val badge = if (overrideCount > 0) " • $overrideCount" else ""
                            Text("${profile.displayName.ifBlank { profile.email }}$badge")
                        }
                    )
                }
            }
        }

        val target = selectedUser
        if (target == null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Text(
                        "किसी भी यूज़र को चुनें और उसकी बेस भूमिका (Base Role) के ऊपर व्यक्तिगत अनुमति ओवरराइड (Inherit / Allow / Deny) सेट करें — Counseling & PTM सहित सभी ${DynamicPermissionKey.entries.size} अनुमतियाँ उपलब्ध हैं।",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            val uid = target.userId.ifBlank { target.id }
            val userRole = settings.roleForUser(uid, target.email)
            val baseMatrix = draftRoleMatrix[userRole.name].orEmpty()
            val userOverridesMap = draftUserOverrides[uid].orEmpty()
            val visibleGroups = if (selectedGroupFilter == "ALL") {
                groupedPerms
            } else {
                groupedPerms.filterKeys { it == selectedGroupFilter }
            }

            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            target.displayName.ifBlank { target.email },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "भूमिका: ${userRole.hindiLabel} • ${target.email} • सक्रिय ओवरराइड: ${userOverridesMap.size}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "uo_cat_ALL") {
                        FilterChip(
                            selected = selectedGroupFilter == "ALL",
                            onClick = { selectedGroupFilter = "ALL" },
                            modifier = Modifier.testTag("user_override_group_all"),
                            label = { Text("सभी (${DynamicPermissionKey.entries.size})") }
                        )
                    }
                    items(groupNames, key = { "uo_cat_$it" }) { group ->
                        val groupKeys = groupedPerms[group].orEmpty()
                        val customCount = groupKeys.count { userOverridesMap.containsKey(it.key) }
                        FilterChip(
                            selected = selectedGroupFilter == group,
                            onClick = { selectedGroupFilter = group },
                            modifier = Modifier.testTag("user_override_group_${group.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"),
                            label = {
                                val suffix = if (customCount > 0) " • $customCount" else ""
                                Text("$group$suffix")
                            }
                        )
                    }
                }
            }

            visibleGroups.forEach { (groupName, perms) ->
                item(key = "uo_header_$groupName") {
                    Text(
                        groupName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (groupName == "Counseling & PTM") MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(perms, key = { it.key }) { perm ->
                    val baseVal = baseMatrix[perm.key] ?: DynamicRbacEngine.defaultPermissionsForRole(userRole)[perm] ?: false
                    val overrideVal: Boolean? = userOverridesMap[perm.key]
                    val effective = overrideVal ?: baseVal
                    val isConfidentialPerm = perm == DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES

                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text("${perm.labelHi} (${perm.labelEn})", fontWeight = FontWeight.Medium)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            "Base Role: ${if (baseVal) "Allow" else "Deny"} → Effective: ${if (effective) "ALLOWED" else "DENIED"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (effective) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                        )
                                        if (isConfidentialPerm) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.errorContainer
                                            ) {
                                                Text(
                                                    "Confidential",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = overrideVal == null,
                                    onClick = { onSetUserOverride(uid, perm.key, null) },
                                    label = { Text("Inherit") }
                                )
                                FilterChip(
                                    selected = overrideVal == true,
                                    onClick = { onSetUserOverride(uid, perm.key, true) },
                                    label = { Text("Allow") }
                                )
                                FilterChip(
                                    selected = overrideVal == false,
                                    onClick = { onSetUserOverride(uid, perm.key, false) },
                                    label = { Text("Deny") }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "प्रभावित यूज़र को सूचित करें (Notify user)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (notifyAffectedUser) "${target.displayName.ifBlank { target.email }} को तुरंत नोटिफिकेशन मिलेगा"
                                else "साइलेंट अपडेट — यूज़र को कोई नोटिफिकेशन नहीं मिलेगा",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = notifyAffectedUser,
                            onCheckedChange = onToggleNotifyAffectedUser,
                            modifier = Modifier.testTag("user_override_notify_switch")
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = { onSaveOverrides(target.displayName.ifBlank { target.email }, uid) },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_user_overrides_btn")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("व्यक्तिगत ओवरराइड सेव करें (Apply Live)")
                }
            }
        }
    }
}

@Composable
private fun GovernanceAuditTrailTab(auditLogs: List<AuditLog>) {
    var filterKey by remember { mutableStateOf("ALL") }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    val filteredLogs = remember(auditLogs, filterKey) {
        auditLogs.filter { log ->
            when (filterKey) {
                "PRINCIPAL" -> log.actionEnum == AuditLogAction.PRINCIPAL_APPOINTED ||
                    log.actionEnum == AuditLogAction.PRINCIPAL_REVOKED ||
                    log.actionEnum == AuditLogAction.VICE_PRINCIPAL_APPOINTED ||
                    log.actionEnum == AuditLogAction.VICE_PRINCIPAL_REVOKED ||
                    log.actionEnum == AuditLogAction.ROLE_CHANGED
                "PERMS" -> log.actionEnum == AuditLogAction.PERMISSIONS_UPDATED ||
                    log.actionEnum == AuditLogAction.REPORT_EXPORT_DENIED
                "ATTENDANCE" -> log.actionEnum == AuditLogAction.ATTENDANCE_APPROVED ||
                    log.actionEnum == AuditLogAction.ATTENDANCE_RETURNED ||
                    log.actionEnum == AuditLogAction.ATTENDANCE_REJECTED
                "SECURITY" -> log.actionEnum == AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT ||
                    log.actionEnum == AuditLogAction.REPORT_EXPORT_DENIED ||
                    log.actionEnum == AuditLogAction.SECURITY_EXPORT_BULK ||
                    log.actionEnum == AuditLogAction.MARKSHEET_UNLOCKED ||
                    log.actionEnum == AuditLogAction.APPCHECK_VERIFICATION_FAILED ||
                    log.actionEnum == AuditLogAction.AI_PRIVACY_REDACTED
                else -> true
            }
        }
    }
    val securityAlertCount = remember(auditLogs) {
        auditLogs.count {
            it.actionEnum == AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT ||
                it.actionEnum == AuditLogAction.REPORT_EXPORT_DENIED ||
                it.actionEnum == AuditLogAction.APPCHECK_VERIFICATION_FAILED ||
                it.actionEnum == AuditLogAction.MARKSHEET_UNLOCKED
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (securityAlertCount > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_security_alert_summary_card")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = "Security Alerts",
                            tint = MaterialTheme.colorScheme.error
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "सुरक्षा एवं एंटी-फ्रॉड अलर्ट: $securityAlertCount सक्रिय घटनाएँ",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "अनाधिकृत प्रयास, रिपोर्ट अवरोध, App Check त्रुटियाँ या मार्कशीट अनलॉक रिकॉर्ड।",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf(
                    "ALL" to "सभी (${auditLogs.size})",
                    "PRINCIPAL" to "प्राचार्य/भूमिका",
                    "PERMS" to "अनुमति बदलाव",
                    "ATTENDANCE" to "उपस्थिति अनुमोदन",
                    "SECURITY" to "सुरक्षा अवरोध ($securityAlertCount)"
                )
                items(options, key = { it.first }) { (key, label) ->
                    FilterChip(
                        selected = filterKey == key,
                        onClick = { filterKey = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null)
                        Text("चयनित श्रेणी में कोई ऑडिट लॉग उपलब्ध नहीं है।")
                    }
                }
            }
        } else {
            items(filteredLogs.take(100), key = { it.id.ifBlank { "${it.action}_${it.timestampMillis}_${it.targetUid}" } }) { log ->
                val tsMillis = log.createdAt?.toDate()?.time ?: log.timestampMillis
                val isSecurityAlert = log.actionEnum == AuditLogAction.UNAUTHORIZED_ACCESS_ATTEMPT ||
                    log.actionEnum == AuditLogAction.REPORT_EXPORT_DENIED ||
                    log.actionEnum == AuditLogAction.SECURITY_EXPORT_BULK ||
                    log.actionEnum == AuditLogAction.MARKSHEET_UNLOCKED ||
                    log.actionEnum == AuditLogAction.APPCHECK_VERIFICATION_FAILED ||
                    log.actionEnum == AuditLogAction.AI_PRIVACY_REDACTED
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSecurityAlert) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                log.actionEnum.hindiLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSecurityAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (tsMillis > 0L) {
                                Text(
                                    fmt.format(Date(tsMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            "कर्ता: ${log.actorName.ifBlank { log.actorUid }} (${log.actorRole}) → लक्ष्य: ${log.targetName.ifBlank { log.targetUid }}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        if (log.details.isNotBlank()) {
                            Text(
                                log.details,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
