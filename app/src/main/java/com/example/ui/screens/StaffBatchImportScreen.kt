package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.example.data.model.RegisteredUser
import com.example.data.model.StaffRole
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.BulkStaffImportOutcome
import com.example.util.BundledTeacherStaffProvisioner
import com.example.util.ExportedArtifact
import com.example.util.ImportedStaffCandidate
import com.example.util.StaffImportField
import com.example.util.StaffImportHelper
import com.example.util.StaffRawSpreadsheetData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class StaffRoleFilterChip(val label: String) {
    ALL("सभी स्टाफ"),
    TEACHERS("शिक्षक (Teachers)"),
    TRANSPORT("बस स्टाफ"),
    ADMIN("प्राचार्य / एडमिन")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffBatchImportScreen(
    isActualPrincipal: Boolean,
    existingUsers: List<RegisteredUser>,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onConfirmBulkImport: (List<ImportedStaffCandidate>, (BulkStaffImportOutcome?) -> Unit) -> Unit,
    onShareArtifact: (ExportedArtifact) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var rawData by remember { mutableStateOf<StaffRawSpreadsheetData?>(null) }
    var columnMapping by remember { mutableStateOf<Map<Int, StaffImportField>>(emptyMap()) }
    var defaultRole by remember { mutableStateOf(StaffRole.TEACHER) }
    var defaultPassword by remember { mutableStateOf("Sandipani@2026") }
    var roleFilter by remember { mutableStateOf(StaffRoleFilterChip.ALL) }
    var hideDuplicates by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var excludedRows by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var isParsing by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteInputText by remember { mutableStateOf("") }
    var lastOutcome by remember { mutableStateOf<BulkStaffImportOutcome?>(null) }

    val parseResult by remember(rawData, columnMapping, existingUsers, defaultRole, defaultPassword) {
        derivedStateOf {
            rawData?.let { data ->
                StaffImportHelper.buildStaffCandidates(
                    raw = data,
                    columnMapping = columnMapping,
                    existingUsers = existingUsers,
                    defaultRole = defaultRole,
                    defaultPassword = defaultPassword
                )
            }
        }
    }

    val allCandidates = parseResult?.candidates.orEmpty()
    val filteredCandidates by remember(allCandidates, roleFilter, hideDuplicates, searchQuery) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            allCandidates.filter { cand ->
                val matchesRole = when (roleFilter) {
                    StaffRoleFilterChip.ALL -> true
                    StaffRoleFilterChip.TEACHERS -> cand.role == StaffRole.TEACHER
                    StaffRoleFilterChip.TRANSPORT -> cand.role in listOf(StaffRole.BUS_STAFF, StaffRole.DRIVER, StaffRole.CONDUCTOR, StaffRole.BUS_INCHARGE)
                    StaffRoleFilterChip.ADMIN -> cand.role in listOf(StaffRole.PRINCIPAL, StaffRole.ADMIN)
                }
                val matchesDup = !hideDuplicates || !cand.isDuplicate
                val matchesSearch = q.isBlank() ||
                    cand.fullName.lowercase().contains(q) ||
                    cand.userId.lowercase().contains(q) ||
                    cand.email.lowercase().contains(q) ||
                    cand.designation.lowercase().contains(q) ||
                    cand.assignedClass.lowercase().contains(q)
                matchesRole && matchesDup && matchesSearch
            }
        }
    }

    val readyToImport by remember(filteredCandidates, excludedRows) {
        derivedStateOf {
            filteredCandidates.filter { !it.isDuplicate && it.rowIndex !in excludedRows }
        }
    }

    val openFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isParsing = true
                val result = withContext(Dispatchers.IO) {
                    StaffImportHelper.readStaffSpreadsheetFromUri(context, uri)
                }
                isParsing = false
                result.onSuccess { loaded ->
                    rawData = loaded
                    columnMapping = loaded.autoMapping
                    excludedRows = emptySet()
                    onShowMessage("${loaded.dataRows.size} शिक्षक/स्टाफ पंक्तियाँ लोड हुईं। कृपया प्रीव्यू जाँचें।")
                }.onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "फ़ाइल पढ़ने में त्रुटि हुई।")
                }
            }
        }
    }

    val saveTemplateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(StaffImportHelper.buildStaffTemplateCsv().toByteArray(Charsets.UTF_8))
                        } ?: error("फ़ाइल सहेजने में असमर्थ")
                    }
                }
                res.onSuccess { onShowMessage("शिक्षक एवं स्टाफ इम्पोर्ट टेम्पलेट CSV सहेजा गया।") }
                    .onFailure { onShowMessage(it.localizedMessage ?: "टेम्पलेट सहेजने में त्रुटि।") }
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
                        Text("शिक्षक एवं स्टाफ बल्क इम्पोर्ट", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Teacher & Staff Excel / CSV Import System", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("staff_import_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएँ")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!isActualPrincipal) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            ) {
                PermissionLockedBanner(
                    "केवल प्राचार्य / एडमिन हेतु: शिक्षक एवं स्टाफ डेटा बल्क इम्पोर्ट करने का अधिकार केवल प्राचार्य या स्कूल एडमिन के पास है।"
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Upload / Paste / Template Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.GroupAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Excel (.xlsx) या CSV से शिक्षक/स्टाफ जोड़ें", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "स्वतः यूनिक ID, PBKDF2 सुरक्षित पासवर्ड हैश, डुप्लिकेट रोकथाम एवं ईमेल ऑटो-अधिकृति।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    openFileLauncher.launch(
                                        arrayOf(
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "text/csv",
                                            "text/comma-separated-values",
                                            "application/csv",
                                            "*/*"
                                        )
                                    )
                                },
                                enabled = !isParsing && !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("staff_import_pick_file_btn")
                            ) {
                                if (isParsing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Excel / CSV चुनें", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showPasteDialog = true },
                                enabled = !isParsing && !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("staff_import_paste_btn")
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("डेटा पेस्ट करें", maxLines = 1)
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                scope.launch {
                                    isParsing = true
                                    val result = withContext(Dispatchers.IO) {
                                        BundledTeacherStaffProvisioner.loadBundledStaffRawSheet(context)
                                    }
                                    isParsing = false
                                    result.onSuccess { loaded ->
                                        rawData = loaded
                                        columnMapping = loaded.autoMapping
                                        excludedRows = emptySet()
                                        onShowMessage("अपलोडेड सांदीपनि CSV से ${loaded.dataRows.size} शिक्षक लोड हुए।")
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "CSV लोड करने में त्रुटि हुई।")
                                    }
                                }
                            },
                            enabled = !isParsing && !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("staff_import_load_bundled_csv_btn")
                        ) {
                            Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("अपलोडेड सांदीपनि स्टाफ CSV लोड करें (97 शिक्षक)")
                        }

                        OutlinedButton(
                            onClick = { saveTemplateLauncher.launch("Sandipani_Teacher_Staff_Import_Template.csv") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("staff_import_template_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("सैंपल Excel/CSV टेम्पलेट डाउनलोड करें")
                        }
                    }
                }
            }

            // Default Fallbacks & Column Mapping (once file loaded)
            rawData?.let { loaded ->
                item {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "फ़ाइल: ${loaded.fileName} (${loaded.dataRows.size} पंक्तियाँ)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text("डिफ़ॉल्ट भूमिका (यदि कॉलम खाली हो)", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val quickRoles = listOf(
                                    StaffRole.TEACHER,
                                    StaffRole.BUS_STAFF,
                                    StaffRole.BUS_INCHARGE,
                                    StaffRole.DRIVER,
                                    StaffRole.CONDUCTOR,
                                    StaffRole.ADMIN
                                )
                                items(quickRoles) { r ->
                                    FilterChip(
                                        selected = defaultRole == r,
                                        onClick = { defaultRole = r },
                                        label = { Text(r.hindiLabel) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = defaultPassword,
                                onValueChange = { defaultPassword = it },
                                label = { Text("डिफ़ॉल्ट प्रारंभिक पासवर्ड (यदि फ़ाइल में खाली हो)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            HorizontalDivider()
                            Text("कॉलम मैपिंग (Auto-Mapped • बदलें यदि आवश्यक हो)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            loaded.headers.forEachIndexed { colIdx, header ->
                                var expanded by remember { mutableStateOf(false) }
                                val mapped = columnMapping[colIdx]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(header, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.width(8.dp))
                                    OutlinedButton(onClick = { expanded = true }) {
                                        Text(mapped?.englishLabel ?: "Ignore / छोड़ें", maxLines = 1)
                                    }
                                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                        DropdownMenuItem(
                                            text = { Text("छोड़ें (Ignore Column)") },
                                            onClick = {
                                                columnMapping = columnMapping.toMutableMap().apply { remove(colIdx) }
                                                expanded = false
                                            }
                                        )
                                        StaffImportField.entries.forEach { field ->
                                            DropdownMenuItem(
                                                text = { Text(field.displayLabel) },
                                                onClick = {
                                                    columnMapping = columnMapping.toMutableMap().apply {
                                                        entries.removeAll { it.value == field }
                                                        put(colIdx, field)
                                                    }
                                                    expanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Filter & Summary Bar
                item {
                    val dupCount = allCandidates.count { it.isDuplicate }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = EmeraldPresentContainer.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "तैयार: ${readyToImport.size}  •  डुप्लिकेट: $dupCount  •  कुल: ${allCandidates.size}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = OnEmeraldPresentContainer
                                )
                            }
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                label = { Text("नाम, ID, ईमेल, पद या कक्षा से खोजें") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(StaffRoleFilterChip.entries) { chip ->
                                    FilterChip(
                                        selected = roleFilter == chip,
                                        onClick = { roleFilter = chip },
                                        leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text(chip.label) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("डुप्लिकेट रिकॉर्ड छिपाएँ (Auto-Skip Duplicates)", style = MaterialTheme.typography.bodySmall)
                                Switch(checked = hideDuplicates, onCheckedChange = { hideDuplicates = it })
                            }
                            Button(
                                onClick = {
                                    onConfirmBulkImport(readyToImport) { outcome ->
                                        if (outcome != null) {
                                            lastOutcome = outcome
                                        }
                                    }
                                },
                                enabled = readyToImport.isNotEmpty() && !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("staff_import_confirm_btn")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                } else {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text("${readyToImport.size} शिक्षक/स्टाफ डेटाबेस में इम्पोर्ट करें", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Warnings banner if any
                val warnings = parseResult?.warnings.orEmpty()
                if (warnings.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SaffronContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = SaffronGold, modifier = Modifier.size(18.dp))
                                    Text("चेतावनियाँ (${warnings.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                }
                                warnings.take(5).forEach { w ->
                                    Text("• $w", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                // Candidate Preview List
                items(filteredCandidates, key = { "${it.rowIndex}_${it.userId}" }) { cand ->
                    val checked = !cand.isDuplicate && cand.rowIndex !in excludedRows
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (cand.isDuplicate) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                enabled = !cand.isDuplicate,
                                onCheckedChange = { isChecked ->
                                    excludedRows = if (isChecked) excludedRows - cand.rowIndex else excludedRows + cand.rowIndex
                                }
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(cand.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (cand.isDuplicate) CrimsonAbsent.copy(alpha = 0.14f) else EmeraldPresent.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = if (cand.isDuplicate) "डुप्लिकेट" else cand.userId,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (cand.isDuplicate) CrimsonAbsent else EmeraldPresent
                                        )
                                    }
                                }
                                Text(
                                    "${cand.role.hindiLabel} • ${cand.designation}" +
                                        if (cand.assignedClass.isNotBlank()) " • कक्षा ${cand.assignedClass}-${cand.assignedSection.ifBlank { "A" }}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (cand.email.isNotBlank() || cand.mobileNumber.isNotBlank()) {
                                    Text(
                                        listOfNotNull(
                                            cand.email.takeIf { it.isNotBlank() },
                                            cand.mobileNumber.takeIf { it.isNotBlank() },
                                            cand.busRouteNo.takeIf { it.isNotBlank() }?.let { "Bus: $it" }
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (cand.isDuplicate) {
                                    Text(cand.duplicateReason, style = MaterialTheme.typography.labelSmall, color = CrimsonAbsent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("Excel / Google Sheets से स्टाफ डेटा पेस्ट करें") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "पहली पंक्ति में हेडर रखें (जैसे: Full Name, Role, Email, Mobile, Class, Section)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pasteInputText,
                        onValueChange = { pasteInputText = it },
                        placeholder = { Text("Full Name,Role,Email,Mobile,Assigned Class,Assigned Section\nRamesh Sharma,Teacher,ramesh@gmail.com,9826011122,5,A") },
                        minLines = 6,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    StaffImportHelper.parsePastedStaffText(pasteInputText)
                        .onSuccess { parsed ->
                            rawData = parsed
                            columnMapping = parsed.autoMapping
                            excludedRows = emptySet()
                            showPasteDialog = false
                            onShowMessage("${parsed.dataRows.size} स्टाफ पंक्तियाँ पेस्ट से लोड हुईं।")
                        }
                        .onFailure { err ->
                            onShowMessage(err.localizedMessage ?: "पेस्ट डेटा अमान्य है।")
                        }
                }) {
                    Text("लोड करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text("रद्द करें") }
            }
        )
    }

    lastOutcome?.let { outcome ->
        AlertDialog(
            onDismissRequest = { lastOutcome = null },
            title = { Text("शिक्षक एवं स्टाफ इम्पोर्ट पूर्ण") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("सफलतापूर्वक इम्पोर्ट: ${outcome.importedCandidates.size}", fontWeight = FontWeight.Bold, color = EmeraldPresent)
                    if (outcome.skippedDuplicatesCount > 0) {
                        Text("डुप्लिकेट छोड़े गए: ${outcome.skippedDuplicatesCount}")
                    }
                    if (outcome.failedRows.isNotEmpty()) {
                        Text("त्रुटियाँ: ${outcome.failedRows.size}", color = CrimsonAbsent)
                        outcome.failedRows.take(3).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "आप नए पंजीकृत शिक्षकों को उनके User ID एवं प्रारंभिक पासवर्ड के साथ पंजीकरण ईमेल भेज सकते हैं या क्रेडेंशियल CSV शेयर कर सकते हैं।",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (outcome.importedCandidates.any { it.email.isNotBlank() }) {
                        FilledTonalButton(
                            onClick = {
                                val firstWithEmail = outcome.importedCandidates.firstOrNull { it.email.isNotBlank() }
                                if (firstWithEmail != null) {
                                    BundledTeacherStaffProvisioner.openRegistrationEmailForSlip(
                                        context = context,
                                        fullName = firstWithEmail.fullName,
                                        email = firstWithEmail.email,
                                        userId = firstWithEmail.userId,
                                        plainPassword = firstWithEmail.initialPassword,
                                        roleLabel = firstWithEmail.role.hindiLabel,
                                        isPasswordReset = false
                                    ).onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "ईमेल खोलने में त्रुटि हुई।")
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("staff_import_send_first_email_btn")
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("शिक्षक को पंजीकरण ईमेल भेजें")
                        }
                    }
                }
            },
            confirmButton = {
                if (outcome.importedCandidates.isNotEmpty()) {
                    Button(onClick = {
                        StaffImportHelper.exportImportedCredentialsCsv(context, outcome.importedCandidates)
                            .onSuccess { artifact ->
                                lastOutcome = null
                                onShareArtifact(artifact)
                            }
                            .onFailure { onShowMessage(it.localizedMessage ?: "CSV एक्सपोर्ट त्रुटि") }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("क्रेडेंशियल CSV शेयर करें")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { lastOutcome = null }) { Text("बंद करें") }
            }
        )
    }
}
