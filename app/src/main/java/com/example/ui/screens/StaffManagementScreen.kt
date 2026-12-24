package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffCategory
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.repository.BulkStaffRecordImportResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.components.TeacherEmailDispatchDialog
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.BundledTeacherStaffProvisioner
import com.example.util.ExportedArtifact
import com.example.util.StaffRecordColumnField
import com.example.util.StaffRecordImportHelper
import com.example.util.StaffRecordRawSheet
import com.example.util.TeacherEmailDispatchTracker
import kotlinx.coroutines.launch
import java.util.Locale

private enum class StaffHubTab(val hindiLabel: String, val testTag: String) {
    DIRECTORY("स्टाफ डायरेक्टरी", "staff_hub_tab_directory"),
    BULK_IMPORT("बल्क इम्पोर्ट (Excel/CSV)", "staff_hub_tab_import")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StaffManagementScreen(
    staffRecords: List<StaffRecord>,
    canManageStaff: Boolean,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onAddStaffClick: () -> Unit,
    onEditStaffClick: (StaffRecord) -> Unit,
    onDeleteStaff: (StaffRecord) -> Unit,
    onBulkImportStaff: (List<StaffRecord>, (BulkStaffRecordImportResult?) -> Unit) -> Unit,
    onSaveCsvArtifact: (ExportedArtifact) -> Unit,
    onShareCsvArtifact: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    registeredUserIds: Set<String> = emptySet(),
    schoolNameHi: String = SCHOOL_FULL_NAME_HI,
    isProvisioningBundledTeachers: Boolean = false,
    onSyncBundledTeachers: (() -> Unit)? = null,
    duplicateStaffCount: Int = 0,
    onCleanupDuplicates: (() -> Unit)? = null,
    onOpenStaffIdCards: ((String?) -> Unit)? = null,
    unifiedTeachers: List<com.example.util.UnifiedTeacherRecord> = emptyList(),
    duplicateClusters: List<com.example.util.DuplicateStaffCluster> = emptyList(),
    onMergeDuplicateCluster: ((
        primary: com.example.util.DuplicateStaffCandidate,
        duplicates: List<com.example.util.DuplicateStaffCandidate>,
        onDone: (com.example.util.DuplicateStaffMergeReport?) -> Unit
    ) -> Unit)? = null,
    isVerifiedSuperAdminOwner: Boolean = false,
    onChangeStaffRole: ((StaffRecord, StaffRole) -> Unit)? = null,
    onUpdateStaffPhoto: ((StaffRecord, String, String, (Boolean) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<StaffCategory?>(null) }
    var pendingDeleteRecord by remember { mutableStateOf<StaffRecord?>(null) }
    var roleChangeTarget by remember { mutableStateOf<StaffRecord?>(null) }
    var photoEditTarget by remember { mutableStateOf<StaffRecord?>(null) }
    var showEmailDispatchDialog by remember { mutableStateOf(false) }
    var showDuplicateMergeDialog by remember { mutableStateOf(false) }

    val displayStaffRecords = remember(staffRecords, unifiedTeachers) {
        com.example.util.StaffDuplicateMergeEngine.buildUnifiedStaffRecordsForDisplay(
            staffRecords = staffRecords,
            unifiedDirectory = unifiedTeachers
        )
    }

    val bundledTeacherItems = remember(context) {
        BundledTeacherStaffProvisioner.loadBundledTeacherItems(context)
    }
    val sentEmailUserIds by remember(context) {
        TeacherEmailDispatchTracker.observeSentUserIds(context)
    }.collectAsStateWithLifecycle(initialValue = emptySet())

    // Bulk import states
    var rawSheet by remember { mutableStateOf<StaffRecordRawSheet?>(null) }
    var columnMapping by remember { mutableStateOf<Map<Int, StaffRecordColumnField>>(emptyMap()) }
    var showPasteInput by remember { mutableStateOf(false) }
    var pastedText by remember { mutableStateOf("") }
    var showMappingPanel by remember { mutableStateOf(false) }
    var selectedRowIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var lastImportOutcome by remember { mutableStateOf<BulkStaffRecordImportResult?>(null) }

    val previewResult by remember(rawSheet, columnMapping, staffRecords) {
        derivedStateOf {
            rawSheet?.let { sheet ->
                StaffRecordImportHelper.buildPreview(
                    rawSheet = sheet,
                    mapping = columnMapping,
                    existingRecords = staffRecords
                )
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            StaffRecordImportHelper.readSpreadsheetFromUri(context, uri)
                .onSuccess { parsed ->
                    rawSheet = parsed
                    columnMapping = parsed.autoMapping
                    val prev = StaffRecordImportHelper.buildPreview(parsed, parsed.autoMapping, staffRecords)
                    selectedRowIndices = prev.rows.filterNot { it.isDuplicate }.map { it.rowIndex }.toSet()
                    lastImportOutcome = null
                    showPasteInput = false
                    onShowMessage("${parsed.fileName} से ${parsed.dataRows.size} पंक्तियाँ पढ़ी गईं।")
                }
                .onFailure { err ->
                    onShowMessage("फ़ाइल पढ़ने में त्रुटि: ${err.localizedMessage ?: "अमान्य प्रारूप"}")
                }
        }
    }

    val filteredStaff by remember(displayStaffRecords, searchQuery, categoryFilter) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            displayStaffRecords.filter { rec ->
                val matchesCat = categoryFilter == null || rec.staffCategoryEnum == categoryFilter
                val matchesQuery = q.isBlank() ||
                    rec.fullName.lowercase().contains(q) ||
                    rec.employeeCode.lowercase().contains(q) ||
                    rec.designation.lowercase().contains(q) ||
                    rec.mobileNumber.contains(q) ||
                    rec.email.lowercase().contains(q) ||
                    rec.assignedClass.lowercase().contains(q) ||
                    rec.assignedSubjects.any { it.lowercase().contains(q) }
                matchesCat && matchesQuery
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "स्टाफ एवं शिक्षक प्रबंधन",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Unified Staff & Teacher Directory (${displayStaffRecords.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("staff_hub_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "वापस जाएँ"
                        )
                    }
                },
                actions = {
                    if (staffRecords.isNotEmpty() && onOpenStaffIdCards != null) {
                        IconButton(
                            onClick = { onOpenStaffIdCards(null) },
                            modifier = Modifier.testTag("staff_hub_open_id_cards_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = "शिक्षक व स्टाफ ID कार्ड बनाएँ"
                            )
                        }
                    }
                    if (staffRecords.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                StaffRecordImportHelper.exportStaffDirectoryCsv(context, staffRecords)
                                    .onSuccess { onShareCsvArtifact(it) }
                                    .onFailure { onShowMessage("CSV एक्सपोर्ट विफल।") }
                            },
                            modifier = Modifier.testTag("staff_hub_export_csv_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "स्टाफ डायरेक्टरी CSV शेयर करें"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            if (canManageStaff && selectedTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = onAddStaffClick,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("नया स्टाफ") },
                    modifier = Modifier.testTag("staff_hub_add_fab")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                StaffHubTab.entries.forEachIndexed { idx, tab ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = tab.hindiLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag(tab.testTag)
                    )
                }
            }

            if (selectedTab == 0) {
                StaffDirectoryTabContent(
                    allRecords = displayStaffRecords,
                    filteredRecords = filteredStaff,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    categoryFilter = categoryFilter,
                    onSelectCategory = { categoryFilter = it },
                    canManageStaff = canManageStaff,
                    onAddStaffClick = onAddStaffClick,
                    onOpenBulkImportTab = { selectedTab = 1 },
                    onExportDirectoryCsv = {
                        StaffRecordImportHelper.exportStaffDirectoryCsv(context, displayStaffRecords)
                            .onSuccess { onSaveCsvArtifact(it) }
                            .onFailure { onShowMessage("CSV एक्सपोर्ट विफल।") }
                    },
                    onEditStaffClick = onEditStaffClick,
                    onChangeRoleClick = if (onChangeStaffRole != null) {
                        { roleChangeTarget = it }
                    } else null,
                    onChangePhotoClick = if (canManageStaff && onUpdateStaffPhoto != null) {
                        { photoEditTarget = it }
                    } else null,
                    onRequestDelete = { pendingDeleteRecord = it },
                    bundledTeachersCount = bundledTeacherItems.size,
                    sentEmailsCount = bundledTeacherItems.count {
                        it.employeeCode.uppercase(Locale.ROOT) in sentEmailUserIds
                    },
                    duplicateStaffCount = duplicateStaffCount,
                    duplicateClusterCount = duplicateClusters.size,
                    isBusy = isBusy,
                    onCleanupDuplicates = onCleanupDuplicates,
                    onOpenDuplicateMergeTool = if (onMergeDuplicateCluster != null) {
                        { showDuplicateMergeDialog = true }
                    } else null,
                    onOpenEmailDispatchCenter = { showEmailDispatchDialog = true },
                    onSendSingleStaffEmail = { staff ->
                        val matchedItem = bundledTeacherItems.firstOrNull {
                            it.employeeCode.equals(staff.employeeCode, ignoreCase = true)
                        }
                        val result = if (matchedItem != null) {
                            BundledTeacherStaffProvisioner.openTeacherRegistrationEmail(
                                context = context,
                                item = matchedItem,
                                useSuggestedEmailFix = true,
                                schoolNameHi = schoolNameHi
                            )
                        } else {
                            val generatedPw = BundledTeacherStaffProvisioner.generateInitialPasswordForEmployee(
                                staff.employeeCode
                            )
                            BundledTeacherStaffProvisioner.openRegistrationEmailForSlip(
                                context = context,
                                fullName = staff.fullName,
                                email = BundledTeacherStaffProvisioner.detectEmailDomainTypo(staff.email) ?: staff.email,
                                userId = staff.employeeCode,
                                plainPassword = generatedPw,
                                roleLabel = staff.staffRoleEnum.hindiLabel,
                                isPasswordReset = false,
                                schoolNameHi = schoolNameHi
                            )
                        }
                        result.onSuccess {
                            scope.launch {
                                TeacherEmailDispatchTracker.markEmailSent(context, staff.employeeCode)
                            }
                            onShowMessage("${staff.fullName} को पंजीकरण ईमेल भेजने के लिए ईमेल ऐप खोला गया।")
                        }.onFailure { err ->
                            onShowMessage(err.localizedMessage ?: "ईमेल ऐप खुलने में त्रुटि हुई।")
                        }
                    }
                )
            } else {
                StaffBulkImportTabContent(
                    canManageStaff = canManageStaff,
                    isBusy = isBusy,
                    rawSheet = rawSheet,
                    columnMapping = columnMapping,
                    preview = previewResult,
                    selectedRowIndices = selectedRowIndices,
                    showPasteInput = showPasteInput,
                    pastedText = pastedText,
                    showMappingPanel = showMappingPanel,
                    lastImportOutcome = lastImportOutcome,
                    onPickSpreadsheet = {
                        filePickerLauncher.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "text/csv",
                                "text/comma-separated-values",
                                "application/csv",
                                "text/plain"
                            )
                        )
                    },
                    onTogglePasteInput = { showPasteInput = !showPasteInput },
                    onPastedTextChange = { pastedText = it },
                    onParsePastedText = {
                        StaffRecordImportHelper.parsePastedText(pastedText)
                            .onSuccess { parsed ->
                                rawSheet = parsed
                                columnMapping = parsed.autoMapping
                                val prev = StaffRecordImportHelper.buildPreview(parsed, parsed.autoMapping, staffRecords)
                                selectedRowIndices = prev.rows.filterNot { it.isDuplicate }.map { it.rowIndex }.toSet()
                                lastImportOutcome = null
                                showPasteInput = false
                                onShowMessage("पेस्ट डेटा से ${parsed.dataRows.size} पंक्तियाँ पढ़ी गईं।")
                            }
                            .onFailure { err ->
                                onShowMessage(err.localizedMessage ?: "पेस्ट डेटा पार्स करने में त्रुटि।")
                            }
                    },
                    onDownloadTemplateCsv = {
                        StaffRecordImportHelper.exportStaffTemplateCsv(context)
                            .onSuccess { onSaveCsvArtifact(it) }
                            .onFailure { onShowMessage("टेम्पलेट CSV बनाने में त्रुटि।") }
                    },
                    onShareTemplateCsv = {
                        StaffRecordImportHelper.exportStaffTemplateCsv(context)
                            .onSuccess { onShareCsvArtifact(it) }
                            .onFailure { onShowMessage("टेम्पलेट CSV शेयर करने में त्रुटि।") }
                    },
                    onToggleMappingPanel = { showMappingPanel = !showMappingPanel },
                    onUpdateColumnMapping = { colIdx, field ->
                        val updated = columnMapping.toMutableMap()
                        if (field == null) {
                            updated.remove(colIdx)
                        } else {
                            updated.entries.removeAll { it.value == field }
                            updated[colIdx] = field
                        }
                        columnMapping = updated
                        rawSheet?.let { sheet ->
                            val prev = StaffRecordImportHelper.buildPreview(sheet, updated, staffRecords)
                            selectedRowIndices = prev.rows.filterNot { it.isDuplicate }.map { it.rowIndex }.toSet()
                        }
                    },
                    onToggleRowSelection = { rowIdx ->
                        selectedRowIndices = if (rowIdx in selectedRowIndices) {
                            selectedRowIndices - rowIdx
                        } else {
                            selectedRowIndices + rowIdx
                        }
                    },
                    onSelectAllNonDuplicate = {
                        selectedRowIndices = previewResult?.rows
                            ?.filterNot { it.isDuplicate }
                            ?.map { it.rowIndex }
                            ?.toSet()
                            .orEmpty()
                    },
                    onClearSelection = { selectedRowIndices = emptySet() },
                    onConfirmBulkImport = {
                        val toImport = previewResult?.rows
                            ?.filter { it.rowIndex in selectedRowIndices && !it.isDuplicate }
                            ?.map { it.record }
                            .orEmpty()
                        if (toImport.isEmpty()) {
                            onShowMessage("कृपया कम से कम 1 वैध (गैर-डुप्लिकेट) स्टाफ पंक्ति चुनें।")
                        } else {
                            onBulkImportStaff(toImport) { outcome ->
                                if (outcome != null) {
                                    lastImportOutcome = outcome
                                    rawSheet = null
                                    selectedRowIndices = emptySet()
                                    pastedText = ""
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    pendingDeleteRecord?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRecord = null },
            title = { Text("स्टाफ रिकॉर्ड हटाएँ?") },
            text = {
                Text("क्या आप वाकई ${target.fullName} (${target.employeeCode}) का रिकॉर्ड स्टाफ डायरेक्टरी से स्थायी रूप से हटाना चाहते हैं?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteRecord = null
                        onDeleteStaff(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAbsent),
                    modifier = Modifier.testTag("staff_confirm_delete_button")
                ) {
                    Text("हटाएँ (Delete)")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRecord = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    if (showEmailDispatchDialog && bundledTeacherItems.isNotEmpty()) {
        TeacherEmailDispatchDialog(
            items = bundledTeacherItems,
            registeredUserIds = registeredUserIds,
            schoolNameHi = schoolNameHi,
            isProvisioning = isProvisioningBundledTeachers,
            onSyncMissingAccounts = { onSyncBundledTeachers?.invoke() },
            onExportCredentialsCsv = { artifact -> onShareCsvArtifact(artifact) },
            onShowMessage = onShowMessage,
            onDismiss = { showEmailDispatchDialog = false }
        )
    }

    if (showDuplicateMergeDialog && onMergeDuplicateCluster != null) {
        com.example.ui.components.DuplicateStaffMergeDialog(
            clusters = duplicateClusters,
            isBusy = isBusy,
            onMergeCluster = onMergeDuplicateCluster,
            onDismiss = { showDuplicateMergeDialog = false }
        )
    }

    roleChangeTarget?.let { targetStaff ->
        if (onChangeStaffRole != null) {
            com.example.ui.components.ChangeUserRoleDialog(
                userName = targetStaff.fullName,
                userIdentifier = targetStaff.email.ifBlank { targetStaff.employeeCode },
                currentRole = targetStaff.staffRoleEnum,
                isVerifiedSuperAdminOwner = isVerifiedSuperAdminOwner,
                isBusy = isBusy,
                onConfirmRoleChange = { newRole ->
                    roleChangeTarget = null
                    onChangeStaffRole(targetStaff, newRole)
                },
                onDismiss = { roleChangeTarget = null }
            )
        }
    }

    photoEditTarget?.let { targetStaff ->
        if (onUpdateStaffPhoto != null) {
            com.example.ui.components.ProfilePhotoEditorDialog(
                personName = targetStaff.fullName,
                personSubtitle = "${targetStaff.designation.ifBlank { targetStaff.staffRoleEnum.hindiLabel }} • ${targetStaff.employeeCode}",
                existingPhotoBase64 = targetStaff.displayPhotoBase64,
                isSaving = isBusy,
                onSavePhoto = { photoBase64, thumbBase64 ->
                    onUpdateStaffPhoto(targetStaff, photoBase64, thumbBase64) { ok ->
                        if (ok) photoEditTarget = null
                    }
                },
                onRemovePhoto = if (targetStaff.displayPhotoBase64.isNotBlank()) {
                    {
                        onUpdateStaffPhoto(targetStaff, "", "") { ok ->
                            if (ok) photoEditTarget = null
                        }
                    }
                } else null,
                onDismiss = { photoEditTarget = null }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffDirectoryTabContent(
    allRecords: List<StaffRecord>,
    filteredRecords: List<StaffRecord>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    categoryFilter: StaffCategory?,
    onSelectCategory: (StaffCategory?) -> Unit,
    canManageStaff: Boolean,
    onAddStaffClick: () -> Unit,
    onOpenBulkImportTab: () -> Unit,
    onExportDirectoryCsv: () -> Unit,
    onEditStaffClick: (StaffRecord) -> Unit,
    onChangeRoleClick: ((StaffRecord) -> Unit)? = null,
    onChangePhotoClick: ((StaffRecord) -> Unit)? = null,
    onRequestDelete: (StaffRecord) -> Unit,
    bundledTeachersCount: Int = 0,
    sentEmailsCount: Int = 0,
    duplicateStaffCount: Int = 0,
    duplicateClusterCount: Int = 0,
    isBusy: Boolean = false,
    onCleanupDuplicates: (() -> Unit)? = null,
    onOpenDuplicateMergeTool: (() -> Unit)? = null,
    onOpenEmailDispatchCenter: () -> Unit = {},
    onSendSingleStaffEmail: (StaffRecord) -> Unit = {}
) {
    val teachingCount = allRecords.count { it.staffCategoryEnum == StaffCategory.TEACHING }
    val adminCount = allRecords.count { it.staffCategoryEnum == StaffCategory.ADMINISTRATION }
    val transportSupportCount = allRecords.count {
        it.staffCategoryEnum == StaffCategory.TRANSPORT || it.staffCategoryEnum == StaffCategory.SUPPORT_STAFF
    }
    val activeCount = allRecords.count { it.statusEnum == StaffServiceStatus.ACTIVE }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("staff_directory_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // KPI Summary Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StaffKpiCard("कुल स्टाफ", allRecords.size.toString(), MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
                StaffKpiCard("शिक्षण", teachingCount.toString(), EmeraldPresentContainer, Modifier.weight(1f))
                StaffKpiCard("प्रशासन", adminCount.toString(), SaffronContainer, Modifier.weight(1f))
                StaffKpiCard("अन्य/बस", transportSupportCount.toString(), MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
            }
        }

        // Duplicate Cleanup Banner (shown only if Firestore still contains extra duplicate copies)
        if (canManageStaff && duplicateStaffCount > 0 && onCleanupDuplicates != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_duplicate_cleanup_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "क्लाउड डेटाबेस में $duplicateStaffCount डुप्लिकेट शिक्षक एंट्री मिलीं",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "स्क्रीन पर केवल ${allRecords.size} यूनिक शिक्षक दिखाए जा रहे हैं। अतिरिक्त डुप्लिकेट कॉपी क्लाउड से स्थायी रूप से हटाने के लिए नीचे टैप करें।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(
                            onClick = onCleanupDuplicates,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonAbsent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("staff_cleanup_duplicates_btn")
                        ) {
                            Text(
                                if (isBusy) "डुप्लिकेट साफ हो रहे हैं..." else "$duplicateStaffCount डुप्लिकेट एंट्री हटाएँ (Keep Unique Only)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Unified Safe Duplicate Staff/Teacher Scan & Merge Tool (Super Admin / Principal)
        if (canManageStaff && onOpenDuplicateMergeTool != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (duplicateClusterCount > 0) {
                            SaffronContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_duplicate_merge_tool_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (duplicateClusterCount > 0) {
                                    "डुप्लिकेट प्रोफ़ाइल मर्ज आवश्यक ($duplicateClusterCount समूह मिले)"
                                } else {
                                    "डुप्लिकेट स्टाफ/शिक्षक स्कैन व मर्ज टूल"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "समान नाम / फ़ोन / ईमेल वाली दो अलग आईडी (जैसे Shefali Joshi) को बिना डेटा हानि एक Primary ID में मिलाएँ।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenDuplicateMergeTool,
                            enabled = !isBusy,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_duplicate_merge_dialog_btn")
                        ) {
                            Text(if (duplicateClusterCount > 0) "मर्ज ($duplicateClusterCount)" else "स्कैन करें")
                        }
                    }
                }
            }
        }

        // Uploaded 97 Teachers Login & Registration Email Dispatch Center Banner
        if (canManageStaff && bundledTeachersCount > 0) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = EmeraldPresentContainer.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_email_dispatch_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = EmeraldPresent)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "शिक्षक लॉगिन व पंजीकरण ईमेल केंद्र ($bundledTeachersCount शिक्षक)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = OnEmeraldPresentContainer
                                )
                                Text(
                                    text = "ईमेल स्थिति: $sentEmailsCount / $bundledTeachersCount शिक्षकों को User ID व पासवर्ड ईमेल भेजे गए",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnEmeraldPresentContainer
                                )
                            }
                        }
                        Button(
                            onClick = onOpenEmailDispatchCenter,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPresent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("open_teacher_email_dispatch_center_btn")
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("शिक्षकों को User ID व पासवर्ड ईमेल भेजें", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canManageStaff) {
                    FilledTonalButton(
                        onClick = onOpenBulkImportTab,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("staff_dir_open_import_btn")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Excel/CSV इम्पोर्ट", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = onExportDirectoryCsv,
                    enabled = allRecords.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("staff_dir_export_csv_btn")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("CSV डाउनलोड ($activeCount सक्रिय)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("नाम, कोड, विषय, कक्षा या मोबाइल से खोजें...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "खोज साफ़ करें")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("staff_dir_search_input")
            )
        }

        // Category Filter Chips
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = categoryFilter == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("सभी (${allRecords.size})") }
                )
                StaffCategory.entries.forEach { cat ->
                    val count = allRecords.count { it.staffCategoryEnum == cat }
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { onSelectCategory(if (categoryFilter == cat) null else cat) },
                        label = { Text("${cat.englishLabel} ($count)") }
                    )
                }
            }
        }

        if (filteredRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Groups,
                    title = if (allRecords.isEmpty()) "अभी कोई स्टाफ / शिक्षक रिकॉर्ड नहीं है" else "खोज से मेल खाता कोई रिकॉर्ड नहीं मिला",
                    description = if (allRecords.isEmpty()) {
                        "नीचे '+ नया स्टाफ' बटन दबाकर व्यक्तिगत फॉर्म भरें या 'बल्क इम्पोर्ट' टैब से Excel/CSV सूची एक साथ जोड़ें।"
                    } else {
                        "कृपया खोज शब्द या श्रेणी फ़िल्टर बदलकर पुनः देखें।"
                    },
                    action = if (allRecords.isEmpty() && canManageStaff) {
                        {
                            Button(onClick = onAddStaffClick) {
                                Text("नया स्टाफ जोड़ें")
                            }
                        }
                    } else null
                )
            }
        } else {
            items(filteredRecords, key = { it.id.ifBlank { it.employeeCode } }) { staff ->
                StaffProfileCard(
                    record = staff,
                    canManageStaff = canManageStaff,
                    onSendEmail = { onSendSingleStaffEmail(staff) },
                    onChangeRole = onChangeRoleClick?.let { cb -> { cb(staff) } },
                    onChangePhoto = onChangePhotoClick?.let { cb -> { cb(staff) } },
                    onEdit = { onEditStaffClick(staff) },
                    onDelete = { onRequestDelete(staff) }
                )
            }
        }
    }
}

@Composable
private fun StaffKpiCard(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffProfileCard(
    record: StaffRecord,
    canManageStaff: Boolean,
    onSendEmail: () -> Unit,
    onChangeRole: (() -> Unit)? = null,
    onChangePhoto: (() -> Unit)? = null,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (record.statusEnum) {
        StaffServiceStatus.ACTIVE -> EmeraldPresent
        StaffServiceStatus.ON_LEAVE -> SaffronGold
        else -> CrimsonAbsent
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("staff_card_${record.employeeCode}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.example.ui.components.UserProfileAvatar(
                    name = record.fullName,
                    photoBase64 = record.displayPhotoBase64,
                    size = 48.dp,
                    onClick = onChangePhoto,
                    showEditBadge = canManageStaff && onChangePhoto != null,
                    contentDescription = "${record.fullName} फ़ोटो बदलें",
                    modifier = Modifier.testTag("staff_avatar_${record.employeeCode}")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${record.designation} • ${record.staffRoleEnum.hindiLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = record.statusEnum.englishLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AssistChip(
                    onClick = {},
                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text(record.employeeCode) }
                )
                AssistChip(
                    onClick = {},
                    label = { Text(record.staffCategoryEnum.englishLabel) }
                )
                if (record.assignedClassDisplay.isNotBlank()) {
                    AssistChip(
                        onClick = {},
                        leadingIcon = { Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = {
                            Text(
                                if (record.isClassTeacher) "${record.assignedClassDisplay} (CT)" else record.assignedClassDisplay
                            )
                        }
                    )
                }
                if (record.busRouteNo.isNotBlank()) {
                    AssistChip(
                        onClick = {},
                        leadingIcon = { Icon(Icons.Default.DirectionsBus, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("बस ${record.busRouteNo}") }
                    )
                }
            }

            if (record.assignedSubjects.isNotEmpty()) {
                Text(
                    text = "विषय: ${record.assignedSubjects.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (record.qualification.isNotBlank() || record.experienceYears > 0 || record.department.isNotBlank()) {
                val meta = buildList {
                    if (record.qualification.isNotBlank()) add(record.qualification)
                    if (record.experienceYears > 0) add("${record.experienceYears} वर्ष अनुभव")
                    if (record.department.isNotBlank()) add(record.department)
                }.joinToString(" • ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (record.mobileNumber.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(record.mobileNumber, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (record.email.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                record.email,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (canManageStaff) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (onChangePhoto != null) {
                            IconButton(
                                onClick = onChangePhoto,
                                modifier = Modifier.testTag("staff_photo_${record.employeeCode}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = "स्टाफ फ़ोटो बदलें (Update Photo)",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        val isProtectedOwner = com.example.util.DynamicRbacEngine.isVerifiedOwnerEmail(record.email)
                        if (onChangeRole != null && !isProtectedOwner) {
                            IconButton(
                                onClick = onChangeRole,
                                modifier = Modifier.testTag("staff_change_role_${record.employeeCode}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "भूमिका बदलें (Change Role)",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        if (record.email.isNotBlank()) {
                            IconButton(
                                onClick = onSendEmail,
                                modifier = Modifier.testTag("staff_email_${record.employeeCode}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = "पंजीकरण ईमेल भेजें",
                                    tint = EmeraldPresent
                                )
                            }
                        }
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("staff_edit_${record.employeeCode}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "संपादित करें",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("staff_delete_${record.employeeCode}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "हटाएँ",
                                tint = CrimsonAbsent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffBulkImportTabContent(
    canManageStaff: Boolean,
    isBusy: Boolean,
    rawSheet: StaffRecordRawSheet?,
    columnMapping: Map<Int, StaffRecordColumnField>,
    preview: com.example.util.StaffRecordImportPreview?,
    selectedRowIndices: Set<Int>,
    showPasteInput: Boolean,
    pastedText: String,
    showMappingPanel: Boolean,
    lastImportOutcome: BulkStaffRecordImportResult?,
    onPickSpreadsheet: () -> Unit,
    onTogglePasteInput: () -> Unit,
    onPastedTextChange: (String) -> Unit,
    onParsePastedText: () -> Unit,
    onDownloadTemplateCsv: () -> Unit,
    onShareTemplateCsv: () -> Unit,
    onToggleMappingPanel: () -> Unit,
    onUpdateColumnMapping: (Int, StaffRecordColumnField?) -> Unit,
    onToggleRowSelection: (Int) -> Unit,
    onSelectAllNonDuplicate: () -> Unit,
    onClearSelection: () -> Unit,
    onConfirmBulkImport: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("staff_bulk_import_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!canManageStaff) {
            item {
                PermissionLockedBanner(
                    "बल्क स्टाफ इम्पोर्ट केवल प्राचार्य / एडमिन के लिए उपलब्ध है।"
                )
            }
            return@LazyColumn
        }

        if (lastImportOutcome != null) {
            item {
                Surface(
                    color = EmeraldPresentContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPresent)
                        Column {
                            Text(
                                text = "${lastImportOutcome.importedCount} स्टाफ रिकॉर्ड सफलतापूर्वक इम्पोर्ट हुए!",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (lastImportOutcome.skippedDuplicatesCount > 0) {
                                Text(
                                    text = "${lastImportOutcome.skippedDuplicatesCount} डुप्लिकेट पंक्तियाँ स्वचालित रूप से छोड़ी गईं।",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }

        // Source Selection Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Excel (.xlsx) / CSV से स्टाफ बल्क इम्पोर्ट",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "शिक्षक, कार्यालयीन स्टाफ, ड्राइवर, कंडक्टर और सहायक स्टाफ की पूरी सूची एक साथ `/staff_records` डेटाबेस में जोड़ें। डुप्लिकेट कोड/मोबाइल/ईमेल अपने आप रोके जाएँगे।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPickSpreadsheet,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("staff_import_upload_file_btn")
                        ) {
                            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Excel / CSV चुनें")
                        }
                        FilledTonalButton(
                            onClick = onTogglePasteInput,
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("staff_import_paste_toggle_btn")
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("टेक्स्ट पेस्ट करें")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDownloadTemplateCsv,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("staff_import_download_template_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("टेम्पलेट CSV सेव")
                        }
                        OutlinedButton(
                            onClick = onShareTemplateCsv,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("staff_import_share_template_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("टेम्पलेट शेयर")
                        }
                    }

                    if (showPasteInput) {
                        OutlinedTextField(
                            value = pastedText,
                            onValueChange = onPastedTextChange,
                            label = { Text("Excel या CSV तालिका यहाँ पेस्ट करें (पहली पंक्ति हेडर हो)") },
                            placeholder = { Text("Employee Code,Full Name,Role,Designation,Mobile Number\nTCH-1005,अनिता शर्मा,TEACHER,प्राथमिक शिक्षक,9826011122") },
                            minLines = 5,
                            maxLines = 9,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("staff_import_paste_box")
                        )
                        Button(
                            onClick = onParsePastedText,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("staff_import_parse_paste_btn")
                        ) {
                            Text("पेस्ट किया गया डेटा जाँचें (Parse)")
                        }
                    }
                }
            }
        }

        // Column Mapping & Preview
        if (rawSheet != null && preview != null) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "फ़ाइल: ${rawSheet.fileName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${preview.rows.size} पंक्तियाँ • ${preview.rows.count { !it.isDuplicate }} नई • ${preview.rows.count { it.isDuplicate }} डुप्लिकेट",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = onToggleMappingPanel) {
                                Text(if (showMappingPanel) "मैपिंग छिपाएँ" else "कॉलम मैपिंग")
                                Icon(
                                    imageVector = if (showMappingPanel) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null
                                )
                            }
                        }

                        if (showMappingPanel) {
                            HorizontalDivider()
                            rawSheet.headers.forEachIndexed { colIdx, header ->
                                StaffColumnMappingRow(
                                    headerName = header,
                                    mappedField = columnMapping[colIdx],
                                    onSelectField = { field -> onUpdateColumnMapping(colIdx, field) }
                                )
                            }
                        }

                        preview.warnings.forEach { warn ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = SaffronGold, modifier = Modifier.size(18.dp))
                                Text(warn, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = onSelectAllNonDuplicate, modifier = Modifier.weight(1f)) {
                                Text("सभी वैध चुनें")
                            }
                            OutlinedButton(onClick = onClearSelection, modifier = Modifier.weight(1f)) {
                                Text("चयन हटाएँ")
                            }
                        }

                        val validSelectedCount = preview.rows.count { it.rowIndex in selectedRowIndices && !it.isDuplicate }
                        Button(
                            onClick = onConfirmBulkImport,
                            enabled = validSelectedCount > 0 && !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("staff_import_confirm_btn")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("इम्पोर्ट हो रहा है...")
                            } else {
                                Icon(Icons.Default.CloudUpload, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("चयनित $validSelectedCount स्टाफ रिकॉर्ड इम्पोर्ट करें", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            items(preview.rows, key = { it.rowIndex }) { row ->
                val isChecked = row.rowIndex in selectedRowIndices && !row.isDuplicate
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (row.isDuplicate) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { if (!row.isDuplicate) onToggleRowSelection(row.rowIndex) },
                            enabled = !row.isDuplicate
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${row.record.fullName} (${row.record.employeeCode})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${row.record.designation} • ${row.record.staffCategoryEnum.englishLabel}" +
                                    if (row.record.assignedClassDisplay.isNotBlank()) " • ${row.record.assignedClassDisplay}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (row.record.assignedSubjects.isNotEmpty()) {
                                Text(
                                    text = "विषय: ${row.record.assignedSubjects.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (row.isDuplicate) {
                                Text(
                                    text = "छोड़ा गया: ${row.duplicateReason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonAbsent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffColumnMappingRow(
    headerName: String,
    mappedField: StaffRecordColumnField?,
    onSelectField: (StaffRecordColumnField?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = headerName,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Box {
            OutlinedButton(onClick = { expanded = true }) {
                Text(
                    text = mappedField?.hindiLabel ?: "अनदेखा करें (Ignore)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text("अनदेखा करें (Ignore)") },
                    onClick = {
                        expanded = false
                        onSelectField(null)
                    }
                )
                StaffRecordColumnField.entries.forEach { field ->
                    DropdownMenuItem(
                        text = { Text(field.displayLabel) },
                        onClick = {
                            expanded = false
                            onSelectField(field)
                        }
                    )
                }
            }
        }
    }
}
