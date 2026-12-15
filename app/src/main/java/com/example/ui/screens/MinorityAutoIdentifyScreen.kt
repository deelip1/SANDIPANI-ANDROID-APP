package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EffectivePermissions
import com.example.data.model.MinorityCommunity
import com.example.data.model.Student
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.EmeraldPresent
import com.example.util.MinorityIdentificationEngine
import com.example.util.MinorityMatchCandidate
import com.example.util.MinorityMatchConfidence
import com.example.util.StudentDirectoryFilterHelper

private enum class AutoIdentifyTab(val labelHi: String, val labelEn: String) {
    PENDING("अपडेट शेष", "Pending"),
    ALL_MATCHES("सभी मिलान", "All Matches"),
    ALREADY_TAGGED("पहले से टैग", "Already Tagged"),
    MANUAL_ADD("मैन्युअल खोज", "Manual Add")
}

/**
 * Admin / Principal / Super Admin utility that scans the existing student database
 * using bilingual (English + Devanagari) smart matching to identify Muslim students,
 * lets staff verify/review every match before saving, supports manually adding any missed
 * students, and performs an atomic Firestore batch update preserving all Social Category
 * and academic records.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MinorityAutoIdentifyScreen(
    students: List<Student>,
    permissions: EffectivePermissions,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenMinorityReport: () -> Unit,
    onBulkApplyMinorityUpdates: (
        updates: List<Triple<String, Boolean, String>>,
        onProgress: (processed: Int, total: Int) -> Unit,
        onDone: (success: Boolean, updatedCount: Int) -> Unit
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    val canModify = permissions.actingAsPrincipal || permissions.canEditAnyStudentField
    val scanSummary = remember(students) { MinorityIdentificationEngine.scanStudents(students) }

    var activeTab by rememberSaveable { mutableStateOf(AutoIdentifyTab.PENDING) }
    var filterQuery by rememberSaveable { mutableStateOf("") }
    var manualSearchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCommunityForBulk by rememberSaveable { mutableStateOf(MinorityCommunity.MUSLIM) }

    // Checked student IDs for bulk update (high-confidence untagged matches pre-selected)
    val selectedIds = remember { mutableStateMapOf<String, Boolean>() }
    // Manually added student IDs from the Manual Search tab
    val manuallyAddedIds = remember { mutableStateMapOf<String, Boolean>() }

    // Initialize default selection for high-confidence pending matches when scan changes
    LaunchedEffect(scanSummary.candidates) {
        scanSummary.candidates.forEach { candidate ->
            if (!candidate.alreadyTaggedMuslim &&
                candidate.confidence == MinorityMatchConfidence.HIGH &&
                !selectedIds.containsKey(candidate.student.id)
            ) {
                selectedIds[candidate.student.id] = true
            }
        }
    }

    var showConfirmDialog by remember { mutableStateOf(false) }
    var showAutoFillAllDialog by remember { mutableStateOf(false) }
    var isUpdatingBatch by remember { mutableStateOf(false) }
    var progressProcessed by remember { mutableIntStateOf(0) }
    var progressTotal by remember { mutableIntStateOf(0) }
    var lastSuccessCount by remember { mutableIntStateOf(0) }
    var showSuccessBanner by remember { mutableStateOf(false) }

    val studentById = remember(students) { students.associateBy { it.id } }
    val matchedIdSet = remember(scanSummary.candidates) { scanSummary.candidates.map { it.student.id }.toSet() }

    val visibleCandidates = remember(scanSummary.candidates, activeTab, filterQuery, manuallyAddedIds.size) {
        val baseList = when (activeTab) {
            AutoIdentifyTab.PENDING -> {
                val pendingMatched = scanSummary.candidates.filter { !it.alreadyTaggedMuslim }
                val manualExtras = manuallyAddedIds.keys
                    .filter { it !in matchedIdSet }
                    .mapNotNull { studentById[it] }
                    .filter { !(it.isMinorityEffective && it.effectiveMinorityCommunity == selectedCommunityForBulk) }
                    .map { stu ->
                        MinorityMatchCandidate(
                            student = stu,
                            confidence = MinorityMatchConfidence.HIGH,
                            matchReasons = listOf("मैन्युअल रूप से जोड़ा गया (Manually Added)"),
                            alreadyTaggedMuslim = false,
                            recommendedCommunity = selectedCommunityForBulk
                        )
                    }
                pendingMatched + manualExtras
            }
            AutoIdentifyTab.ALL_MATCHES -> scanSummary.candidates
            AutoIdentifyTab.ALREADY_TAGGED -> scanSummary.candidates.filter { it.alreadyTaggedMuslim }
            AutoIdentifyTab.MANUAL_ADD -> emptyList()
        }
        val q = filterQuery.trim()
        if (q.isBlank()) baseList else baseList.filter { StudentDirectoryFilterHelper.matchesQuery(it.student, q) }
    }

    val manualSearchResults = remember(students, manualSearchQuery, matchedIdSet) {
        val q = manualSearchQuery.trim()
        if (q.length < 2) emptyList()
        else students
            .filter { StudentDirectoryFilterHelper.matchesQuery(it, q) }
            .take(40)
    }

    val activeSelectedCount = remember(selectedIds.toMap(), students) {
        selectedIds.entries.count { (id, checked) -> checked && studentById.containsKey(id) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "अल्पसंख्यक पहचान व अपडेट",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Auto-Identify & Tag Muslim Students",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("minority_auto_identify_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenMinorityReport,
                        modifier = Modifier.testTag("minority_auto_identify_open_report_icon")
                    ) {
                        Icon(Icons.Default.Assessment, contentDescription = "अल्पसंख्यक रिपोर्ट खोलें")
                    }
                }
            )
        },
        bottomBar = {
            if (canModify) {
                Surface(
                    tonalElevation = 8.dp,
                    shadowElevation = 10.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isUpdatingBatch && progressTotal > 0) {
                            LinearProgressIndicator(
                                progress = { (progressProcessed.toFloat() / progressTotal.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "अल्पसंख्यक डेटा अपडेट हो रहा है: $progressProcessed / $progressTotal विद्यार्थी...",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "चयनित: $activeSelectedCount विद्यार्थी",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "टैग: Yes — ${selectedCommunityForBulk.bilingualLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = { showConfirmDialog = true },
                                enabled = activeSelectedCount > 0 && !isBusy && !isUpdatingBatch,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("minority_bulk_update_apply_button")
                            ) {
                                Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("अपडेट करें ($activeSelectedCount)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("minority_auto_identify_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Banner
            item(key = "hero_banner") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "स्मार्ट मुस्लिम छात्र पहचान (Review Before Save)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "मौजूदा डेटाबेस के नाम, पिता व माता के नाम (हिन्दी + English) से सुरक्षित पहचान। सामाजिक वर्ग (GEN/OBC/SC/ST), उपस्थिति व अंक पूर्णतः सुरक्षित रहेंगे।",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ScanMetricBox("स्कैन किए", "${scanSummary.totalScanned}", Modifier.weight(1f))
                                ScanMetricBox("उच्च मिलान", "${scanSummary.pendingHighConfidenceCount}", Modifier.weight(1f))
                                ScanMetricBox("समीक्षा योग्य", "${scanSummary.pendingMediumConfidenceCount}", Modifier.weight(1f))
                                ScanMetricBox("पहले से टैग", "${scanSummary.alreadyTaggedCount}", Modifier.weight(1f))
                            }
                            if (canModify && students.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showAutoFillAllDialog = true },
                                    enabled = !isBusy && !isUpdatingBatch,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("minority_autofill_all_button")
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "1-क्लिक ऑटो-फिल (मुस्लिम = हाँ, अन्य = नहीं)",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showSuccessBanner && lastSuccessCount > 0) {
                item(key = "success_banner") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = EmeraldPresent.copy(alpha = 0.14f)),
                        border = BorderStroke(1.dp, EmeraldPresent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(24.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$lastSuccessCount विद्यार्थियों का अल्पसंख्यक रिकॉर्ड सफलतापूर्वक अपडेट हुआ!",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "अब आप आधिकारिक अल्पसंख्यक रिपोर्ट (PDF/Excel) देख सकते हैं।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = onOpenMinorityReport,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("रिपोर्ट देखें", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (!canModify) {
                item(key = "readonly_notice") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "केवल Principal / Admin / Super Admin बल्क अल्पसंख्यक अपडेट कर सकते हैं। आप मिलान सूची देख सकते हैं।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Target Community Selector (defaults to Muslim, allows switching if manually tagging Jain/Sikh/etc.)
            item(key = "target_community_row") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "बल्क अपडेट के लिए समुदाय (Target Minority Community):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MinorityCommunity.SELECTABLE_COMMUNITIES, key = { it.name }) { community ->
                            FilterChip(
                                selected = selectedCommunityForBulk == community,
                                onClick = { selectedCommunityForBulk = community },
                                label = { Text(community.bilingualLabel) },
                                modifier = Modifier.testTag("bulk_target_community_${community.name}")
                            )
                        }
                    }
                }
            }

            // Filter Tabs
            item(key = "filter_tabs") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AutoIdentifyTab.entries, key = { it.name }) { tab ->
                        val countText = when (tab) {
                            AutoIdentifyTab.PENDING -> " (${scanSummary.pendingHighConfidenceCount + scanSummary.pendingMediumConfidenceCount + manuallyAddedIds.size})"
                            AutoIdentifyTab.ALL_MATCHES -> " (${scanSummary.totalMatches})"
                            AutoIdentifyTab.ALREADY_TAGGED -> " (${scanSummary.alreadyTaggedCount})"
                            AutoIdentifyTab.MANUAL_ADD -> ""
                        }
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text("${tab.labelHi}$countText") },
                            modifier = Modifier.testTag("auto_identify_tab_${tab.name}")
                        )
                    }
                }
            }

            if (activeTab == AutoIdentifyTab.MANUAL_ADD) {
                // Manual Search & Add missed students
                item(key = "manual_search_box") {
                    OutlinedTextField(
                        value = manualSearchQuery,
                        onValueChange = { manualSearchQuery = it },
                        label = { Text("छूटे हुए विद्यार्थी को खोजें (नाम, पिता, रोल नं. या समग्र आईडी)") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (manualSearchQuery.isNotBlank()) {
                                IconButton(onClick = { manualSearchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_minority_search_input")
                    )
                }

                if (manualSearchQuery.trim().length < 2) {
                    item(key = "manual_search_hint") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "किसी भी विद्यार्थी को खोजने के लिए कम से कम 2 अक्षर लिखें और '+' बटन से बल्क अपडेट सूची में जोड़ें।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else if (manualSearchResults.isEmpty()) {
                    item(key = "manual_no_results") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "\"$manualSearchQuery\" के लिए कोई विद्यार्थी नहीं मिला।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(manualSearchResults, key = { "manual_${it.id}" }) { stu ->
                        val isAdded = selectedIds[stu.id] == true
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isAdded) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stu.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "कक्षा ${stu.className}-${stu.section} • रोल ${stu.rollNo.ifBlank { "—" }} • पिता: ${stu.fatherName.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "वर्तमान: ${stu.minorityFullDisplay} • सामाजिक वर्ग: ${stu.category}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                FilledTonalButton(
                                    onClick = {
                                        if (isAdded) {
                                            selectedIds.remove(stu.id)
                                            manuallyAddedIds.remove(stu.id)
                                        } else {
                                            selectedIds[stu.id] = true
                                            manuallyAddedIds[stu.id] = true
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("manual_add_student_${stu.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isAdded) Icons.Default.CheckCircle else Icons.Default.PersonAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isAdded) "चयनित" else "जोड़ें", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            } else {
                // Search within matched list + Select All / Clear All controls
                item(key = "match_search_and_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = filterQuery,
                            onValueChange = { filterQuery = it },
                            placeholder = { Text("मिलान सूची में खोजें (नाम, कक्षा, समग्र आईडी)...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (filterQuery.isNotBlank()) {
                                    IconButton(onClick = { filterQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (canModify && visibleCandidates.isNotEmpty() && activeTab != AutoIdentifyTab.ALREADY_TAGGED) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        visibleCandidates.filter { !it.alreadyTaggedMuslim }.forEach {
                                            selectedIds[it.student.id] = true
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("select_all_pending_matches_button")
                                ) {
                                    Text("सभी चुनें", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = {
                                        visibleCandidates.forEach { selectedIds.remove(it.student.id) }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("deselect_all_pending_matches_button")
                                ) {
                                    Text("चयन हटाएं", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                if (visibleCandidates.isEmpty()) {
                    item(key = "empty_matches") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = EmeraldPresent,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (activeTab == AutoIdentifyTab.PENDING) {
                                        "सभी पहचाने गए मुस्लिम विद्यार्थी पहले से अपडेट हैं!"
                                    } else {
                                        "इस श्रेणी में कोई विद्यार्थी नहीं मिला।"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "यदि कोई विद्यार्थी छूटा है तो 'मैन्युअल खोज (Manual Add)' टैब का उपयोग करें।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(visibleCandidates, key = { it.student.id }) { candidate ->
                        val isChecked = selectedIds[candidate.student.id] == true
                        CandidateReviewCard(
                            candidate = candidate,
                            isChecked = isChecked,
                            canToggle = canModify && !candidate.alreadyTaggedMuslim,
                            onToggle = { checked ->
                                if (checked) selectedIds[candidate.student.id] = true
                                else selectedIds.remove(candidate.student.id)
                            }
                        )
                    }
                }
            }

            item(key = "bottom_pad") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showConfirmDialog) {
        val targetList = selectedIds.entries
            .filter { it.value && studentById.containsKey(it.key) }
            .map { Triple(it.key, true, selectedCommunityForBulk.name) }

        AlertDialog(
            onDismissRequest = { if (!isUpdatingBatch) showConfirmDialog = false },
            icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    text = "${targetList.size} विद्यार्थियों का अल्पसंख्यक वर्ग अपडेट करें?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "चयनित ${targetList.size} विद्यार्थियों को इस प्रकार टैग किया जाएगा:\n• अल्पसंख्यक (Minority): हाँ (Yes)\n• समुदाय (Community): ${selectedCommunityForBulk.bilingualLabel}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "नोट: किसी भी विद्यार्थी का सामाजिक वर्ग (GEN/OBC/SC/ST), कक्षा, उपस्थिति या परीक्षा अंक नहीं बदले जाएंगे। यह अपडेट ऑडिट लॉग में दर्ज होगा।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        isUpdatingBatch = true
                        progressProcessed = 0
                        progressTotal = targetList.size
                        onBulkApplyMinorityUpdates(
                            targetList,
                            { done, total ->
                                progressProcessed = done
                                progressTotal = total
                            },
                            { ok, updatedCount ->
                                isUpdatingBatch = false
                                if (ok) {
                                    targetList.forEach { (id, _, _) ->
                                        selectedIds.remove(id)
                                        manuallyAddedIds.remove(id)
                                    }
                                    lastSuccessCount = updatedCount
                                    showSuccessBanner = true
                                }
                            }
                        )
                    },
                    modifier = Modifier.testTag("confirm_minority_bulk_update_button")
                ) {
                    Text("हाँ, अपडेट करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    if (showAutoFillAllDialog) {
        val highConfidenceIds = remember(scanSummary.candidates) {
            scanSummary.candidates
                .filter { it.confidence == MinorityMatchConfidence.HIGH }
                .map { it.student.id }
                .toSet()
        }
        val autoFillUpdates = remember(students, highConfidenceIds) {
            students.mapNotNull { stu ->
                when {
                    stu.id in highConfidenceIds -> {
                        if (stu.isMinority && stu.effectiveMinorityCommunity == MinorityCommunity.MUSLIM) null
                        else Triple(stu.id, true, MinorityCommunity.MUSLIM.canonicalValue)
                    }
                    // Preserve students already manually tagged as another minority community (Jain, Sikh, etc.)
                    stu.isMinority && stu.effectiveMinorityCommunity != MinorityCommunity.NOT_APPLICABLE -> null
                    // Explicitly normalize remaining students to isMinority = false, minorityCommunity = ""
                    stu.isMinority || stu.minorityCommunity.isNotBlank() -> Triple(stu.id, false, "")
                    else -> null
                }
            }
        }
        val toMarkYesCount = autoFillUpdates.count { it.second }
        val toMarkNoCount = autoFillUpdates.count { !it.second }

        AlertDialog(
            onDismissRequest = { if (!isUpdatingBatch) showAutoFillAllDialog = false },
            icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    text = "सभी विद्यार्थियों में अल्पसंख्यक ऑटो-फिल चलाएं?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (autoFillUpdates.isEmpty()) {
                            "सभी ${students.size} विद्यार्थी पहले से सही रूप से टैग हैं (कोई नया परिवर्तन शेष नहीं)।"
                        } else {
                            "• मुस्लिम छात्र चिह्नित (Yes — Muslim): $toMarkYesCount\n" +
                                "• गैर-अल्पसंख्यक सामान्यीकरण (No): $toMarkNoCount\n" +
                                "• कुल अपडेट होने वाले रिकॉर्ड: ${autoFillUpdates.size}\n\n" +
                                "अन्य अल्पसंख्यक समुदायों (Jain/Sikh/Christian आदि), सामाजिक वर्ग (GEN/OBC/SC/ST), उपस्थिति और अंक सुरक्षित रहेंगे।"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAutoFillAllDialog = false
                        if (autoFillUpdates.isEmpty()) return@Button
                        isUpdatingBatch = true
                        progressProcessed = 0
                        progressTotal = autoFillUpdates.size
                        onBulkApplyMinorityUpdates(
                            autoFillUpdates,
                            { done, total ->
                                progressProcessed = done
                                progressTotal = total
                            },
                            { ok, updatedCount ->
                                isUpdatingBatch = false
                                if (ok) {
                                    autoFillUpdates.forEach { (id, _, _) -> selectedIds.remove(id) }
                                    lastSuccessCount = updatedCount
                                    showSuccessBanner = true
                                }
                            }
                        )
                    },
                    enabled = autoFillUpdates.isNotEmpty(),
                    modifier = Modifier.testTag("confirm_minority_autofill_all_button")
                ) {
                    Text("हाँ, ऑटो-फिल लागू करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoFillAllDialog = false }) {
                    Text("बंद करें")
                }
            }
        )
    }
}

@Composable
private fun ScanMetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CandidateReviewCard(
    candidate: MinorityMatchCandidate,
    isChecked: Boolean,
    canToggle: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val stu = candidate.student
    val badgeColor = when {
        candidate.alreadyTaggedMuslim -> EmeraldPresent
        candidate.confidence == MinorityMatchConfidence.HIGH -> MaterialTheme.colorScheme.primary
        else -> AmberLeave
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isChecked) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(
            width = if (isChecked) 1.5.dp else 1.dp,
            color = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("candidate_card_${stu.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (canToggle) {
                Checkbox(
                    checked = isChecked,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("candidate_checkbox_${stu.id}")
                )
            } else {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "टैग किया गया",
                    tint = EmeraldPresent,
                    modifier = Modifier
                        .padding(top = 10.dp, start = 8.dp, end = 4.dp)
                        .size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stu.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (candidate.alreadyTaggedMuslim) "टैग हो चुका" else candidate.confidence.labelHi,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = "कक्षा ${stu.className}-${stu.section} • रोल ${stu.rollNo.ifBlank { "—" }} • समग्र: ${stu.samagraId.ifBlank { "—" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "पिता: ${stu.fatherName.ifBlank { "—" }} • माता: ${stu.motherName.ifBlank { "—" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "सामाजिक वर्ग: ${stu.category.ifBlank { "—" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• वर्तमान अल्पसंख्यक: ${stu.minorityFullDisplay}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (candidate.matchReasons.isNotEmpty()) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        candidate.matchReasons.forEach { reason ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = reason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
