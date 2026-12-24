package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.BusRoute
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_ADDRESS_HI
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.ui.components.BusReportPdfPreviewDialog
import com.example.util.BusPdfExportMode
import com.example.util.BusPdfExportRequest
import com.example.util.BusReportEngine
import com.example.util.BusReportFilterScope
import com.example.util.BusReportFilterState
import com.example.util.BusReportPdfExporter
import com.example.util.BusReportSortOption
import com.example.util.BusReportStudentRow
import com.example.util.BusReportViewTab
import com.example.util.BusRouteGroupSummary
import com.example.util.CommunicationAndLocationHelper
import com.example.util.ExportManager
import com.example.util.ExportedArtifact
import com.example.util.TeacherClassAccessScope
import com.example.util.WhatsAppShareOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BusReportsScreen(
    schoolName: String,
    schoolAddress: String = SCHOOL_ADDRESS_HI,
    dateIso: String,
    currentUserId: String,
    currentUserName: String,
    effectiveRole: StaffRole,
    staffProfile: StaffProfile?,
    permissions: EffectivePermissions,
    allStudents: List<Student>,
    scopedStudents: List<Student>,
    accessibleRoutes: List<BusRoute>,
    teacherAccessScope: TeacherClassAccessScope? = null,
    resolvedAcademicDataScope: AcademicDataScopeOverride = AcademicDataScopeOverride.ASSIGNED_ONLY,
    initialTab: Int = 0,
    showTopBar: Boolean = true,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit = {}
) {
    BackHandler(enabled = showTopBar, onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val access = remember(
        effectiveRole,
        permissions,
        currentUserId,
        staffProfile,
        allStudents,
        scopedStudents,
        accessibleRoutes,
        teacherAccessScope,
        resolvedAcademicDataScope
    ) {
        BusReportEngine.resolveAccessScope(
            role = effectiveRole,
            permissions = permissions,
            currentUserId = currentUserId,
            staffProfile = staffProfile,
            allStudents = allStudents,
            scopedStudents = scopedStudents,
            accessibleRoutes = accessibleRoutes,
            teacherAccessScope = teacherAccessScope,
            resolvedAcademicDataScope = resolvedAcademicDataScope
        )
    }

    var activeTab by remember(initialTab) {
        mutableStateOf(
            if (initialTab == 1) BusReportViewTab.CLASS_WISE else BusReportViewTab.ROUTE_WISE
        )
    }
    var filterState by remember { mutableStateOf(BusReportFilterState()) }
    var showFiltersPanel by remember { mutableStateOf(false) }
    var showExportPanel by remember { mutableStateOf(true) }
    var selectedPdfMode by remember { mutableStateOf(BusPdfExportMode.ACTIVE_FILTERED_VIEW) }
    var preferCompactTableOnWide by remember { mutableStateOf(true) }

    var showFullMobileNumbers by remember(access.canUnmaskPhone, access.defaultShowFullPhone) {
        mutableStateOf(access.canUnmaskPhone && access.defaultShowFullPhone)
    }

    val expandedStopListRouteKeys = remember { mutableStateMapOf<String, Boolean>() }

    var isGeneratingPdf by remember { mutableStateOf(false) }
    var previewArtifact by remember { mutableStateOf<ExportedArtifact?>(null) }

    val snapshot = remember(access, filterState) {
        BusReportEngine.buildReport(access = access, filters = filterState)
    }

    fun launchPdfAction(action: BusPdfAction) {
        if (!access.canAccess || isGeneratingPdf) return
        val effRouteTarget = when {
            filterState.selectedRouteNo != "ALL" -> filterState.selectedRouteNo
            else -> snapshot.routeGroups.firstOrNull { !it.isUnassignedBucket }?.routeNo
                ?: snapshot.routeGroups.firstOrNull()?.routeNo
        }
        val effClassTarget = when {
            filterState.selectedClass != "ALL" -> filterState.selectedClass
            else -> snapshot.classGroups.firstOrNull()?.className
        }
        val effSectionTarget = filterState.selectedSection.takeIf { it != "ALL" }
        val request = BusPdfExportRequest(
            schoolName = schoolName.ifBlank { SCHOOL_FULL_NAME_HI },
            schoolAddress = schoolAddress.ifBlank { SCHOOL_ADDRESS_HI },
            generatedByName = currentUserName.ifBlank { effectiveRole.hindiLabel },
            generatedByRole = effectiveRole.hindiLabel,
            dateIso = dateIso,
            mode = selectedPdfMode,
            activeTab = activeTab,
            snapshot = snapshot,
            showFullMobileNumbers = showFullMobileNumbers && access.canUnmaskPhone,
            targetRouteNo = effRouteTarget,
            targetClassName = effClassTarget,
            targetSection = effSectionTarget
        )

        isGeneratingPdf = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                BusReportPdfExporter.generatePdf(context, request)
            }
            isGeneratingPdf = false
            result.onSuccess { artifact ->
                when (action) {
                    BusPdfAction.PREVIEW -> previewArtifact = artifact
                    BusPdfAction.DOWNLOAD -> {
                        val saveRes = withContext(Dispatchers.IO) {
                            BusReportPdfExporter.savePdfToDeviceDownloads(context, artifact)
                        }
                        saveRes.onSuccess { savedPath ->
                            onShowMessage("PDF सफलतापूर्वक सेव हुआ: $savedPath")
                        }.onFailure { err ->
                            onShowMessage("PDF सेव करने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                        }
                    }
                    BusPdfAction.SHARE -> {
                        runCatching {
                            ExportManager.shareExportedFile(
                                context = context,
                                artifact = artifact,
                                shareText = "${schoolName.ifBlank { SCHOOL_FULL_NAME_HI }} — बस परिवहन रिपोर्ट (${dateIso})"
                            )
                        }.onSuccess {
                            onShowMessage("PDF शेयर करने के लिए तैयार: ${artifact.displayName}")
                        }.onFailure { err ->
                            onShowMessage("PDF शेयर करने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                        }
                    }
                    BusPdfAction.PRINT -> {
                        BusReportPdfExporter.printPdfArtifact(
                            context = context,
                            artifact = artifact,
                            jobName = "Sandipani_Bus_Report_${dateIso}"
                        ).onFailure { err ->
                            onShowMessage("प्रिंट प्रारंभ नहीं हो सका: ${err.localizedMessage ?: "अज्ञात"}")
                        }
                    }
                }
            }.onFailure { err ->
                onShowMessage("PDF बनाने में त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
            }
        }
    }

    previewArtifact?.let { artifact ->
        BusReportPdfPreviewDialog(
            artifact = artifact,
            title = "बस रिपोर्ट A4 PDF प्रीव्यू (${selectedPdfMode.labelEn})",
            onDownloadPdf = { art ->
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        BusReportPdfExporter.savePdfToDeviceDownloads(context, art)
                    }
                    res.onSuccess { path ->
                        onShowMessage("PDF सेव हुआ: $path")
                    }.onFailure { err ->
                        onShowMessage("PDF सेव त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                    }
                }
            },
            onSharePdf = { art ->
                runCatching {
                    ExportManager.shareExportedFile(
                        context = context,
                        artifact = art,
                        shareText = "${schoolName.ifBlank { SCHOOL_FULL_NAME_HI }} — बस परिवहन रिपोर्ट (${dateIso})"
                    )
                }.onFailure { err ->
                    onShowMessage("PDF शेयर त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                }
            },
            onPrintPdf = { art ->
                BusReportPdfExporter.printPdfArtifact(
                    context = context,
                    artifact = art,
                    jobName = "Sandipani_Bus_Report_${dateIso}"
                ).onFailure { err ->
                    onShowMessage("प्रिंट त्रुटि: ${err.localizedMessage ?: "अज्ञात"}")
                }
            },
            onDismiss = { previewArtifact = null }
        )
    }

    val screenBody: @Composable (Modifier) -> Unit = { bodyMod ->
        if (!access.canAccess) {
            Box(
                modifier = bodyMod.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .padding(20.dp)
                        .testTag("bus_report_access_denied_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "पहुँच प्रतिबंधित",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "बस रिपोर्ट पहुँच प्रतिबंधित (Access Denied)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = access.deniedReasonHi,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center
                        )
                        if (showTopBar) {
                            Button(
                                onClick = onBack,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("bus_report_denied_back_btn")
                            ) {
                                Text("वापस जाएँ (Go Back)")
                            }
                        }
                    }
                }
            }
        } else {
            BoxWithConstraints(
                modifier = bodyMod.fillMaxSize()
            ) {
                val isWideScreen = maxWidth >= 600.dp
                val showTableRows = isWideScreen && preferCompactTableOnWide
                val horizontalPad = if (isWideScreen) 20.dp else 12.dp

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("bus_reports_list"),
                    contentPadding = PaddingValues(
                        start = horizontalPad,
                        end = horizontalPad,
                        top = 12.dp,
                        bottom = 84.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Scope & Privacy Notice Banner
                    item(key = "scope_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = "ऑन-डिवाइस प्राइवेसी शील्ड",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "डेटा दायरा: ${access.scopeDescriptionHi}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "100% ऑन-डिवाइस PDF व रिपोर्ट • विद्यार्थियों के मोबाइल नंबर किसी सर्वर पर नहीं जाते",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // 2. Two Core Report View Tabs (Route-wise / Class-wise)
                    item(key = "view_tabs") {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            BusReportViewTab.entries.forEachIndexed { index, tab ->
                                SegmentedButton(
                                    selected = activeTab == tab,
                                    onClick = { activeTab = tab },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = BusReportViewTab.entries.size
                                    ),
                                    icon = {
                                        SegmentedButtonDefaults.Icon(active = activeTab == tab) {
                                            Icon(
                                                imageVector = if (tab == BusReportViewTab.ROUTE_WISE) {
                                                    Icons.Default.DirectionsBus
                                                } else {
                                                    Icons.Default.School
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag(tab.tag)
                                ) {
                                    Text(
                                        text = tab.titleHi,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (activeTab == tab) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 3. Summary KPI Row
                    item(key = "kpis") {
                        val k = snapshot.kpis
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isWideScreen) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BusReportKpiCard(
                                        label = "सक्रिय रूट\nActive Routes",
                                        value = k.totalActiveRoutes.toString(),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    BusReportKpiCard(
                                        label = "बस विद्यार्थी\nTotal Bus Students",
                                        value = k.totalBusStudents.toString(),
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    BusReportKpiCard(
                                        label = "फ़िल्टर परिणाम\nFiltered Results",
                                        value = k.filteredResultCount.toString(),
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    BusReportKpiCard(
                                        label = "अनावंटित\nUnassigned",
                                        value = k.unassignedCount.toString(),
                                        containerColor = if (k.unassignedCount > 0) {
                                            MaterialTheme.colorScheme.errorContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        contentColor = if (k.unassignedCount > 0) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        onClick = if (k.unassignedCount > 0) {
                                            {
                                                filterState = filterState.copy(
                                                    scope = if (filterState.scope == BusReportFilterScope.UNASSIGNED_ONLY) {
                                                        BusReportFilterScope.ALL
                                                    } else {
                                                        BusReportFilterScope.UNASSIGNED_ONLY
                                                    },
                                                    selectedRouteNo = "ALL"
                                                )
                                            }
                                        } else null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("bus_report_kpi_unassigned")
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BusReportKpiCard(
                                        label = "सक्रिय रूट (Routes)",
                                        value = k.totalActiveRoutes.toString(),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    BusReportKpiCard(
                                        label = "बस विद्यार्थी (Total)",
                                        value = k.totalBusStudents.toString(),
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BusReportKpiCard(
                                        label = "फ़िल्टर परिणाम",
                                        value = k.filteredResultCount.toString(),
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    BusReportKpiCard(
                                        label = "रूट अनावंटित (टैप करें)",
                                        value = k.unassignedCount.toString(),
                                        containerColor = if (k.unassignedCount > 0) {
                                            MaterialTheme.colorScheme.errorContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        contentColor = if (k.unassignedCount > 0) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        onClick = if (k.unassignedCount > 0) {
                                            {
                                                filterState = filterState.copy(
                                                    scope = if (filterState.scope == BusReportFilterScope.UNASSIGNED_ONLY) {
                                                        BusReportFilterScope.ALL
                                                    } else {
                                                        BusReportFilterScope.UNASSIGNED_ONLY
                                                    },
                                                    selectedRouteNo = "ALL"
                                                )
                                            }
                                        } else null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("bus_report_kpi_unassigned")
                                    )
                                }
                            }
                        }
                    }

                    // 4. Search & Multi-Filters Card
                    item(key = "search_and_filters") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = filterState.searchQuery,
                                    onValueChange = { filterState = filterState.copy(searchQuery = it) },
                                    label = { Text("खोजें: छात्र, पिता, कक्षा, मोबाइल, बस नं., स्टॉप, प्रवेश नं.") },
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (filterState.searchQuery.isNotBlank()) {
                                            IconButton(
                                                onClick = { filterState = filterState.copy(searchQuery = "") },
                                                modifier = Modifier.testTag("bus_report_clear_search_btn")
                                            ) {
                                                Icon(Icons.Default.Clear, contentDescription = "खोज साफ करें")
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bus_report_search_input")
                                )

                                // Scope Chips + Filter Toggle + Table/Card view toggle on wide screens
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    items(BusReportFilterScope.entries) { scopeOpt ->
                                        val enabled = scopeOpt != BusReportFilterScope.UNASSIGNED_ONLY ||
                                            snapshot.kpis.unassignedCount > 0 ||
                                            filterState.scope == BusReportFilterScope.UNASSIGNED_ONLY
                                        if (enabled) {
                                            FilterChip(
                                                selected = filterState.scope == scopeOpt,
                                                onClick = {
                                                    filterState = when (scopeOpt) {
                                                        BusReportFilterScope.ALL -> filterState.copy(scope = scopeOpt)
                                                        BusReportFilterScope.SINGLE_ROUTE -> {
                                                            val autoRoute = filterState.selectedRouteNo.takeIf { it != "ALL" }
                                                                ?: snapshot.availableRouteOptions.firstOrNull()?.routeNo
                                                                ?: "ALL"
                                                            filterState.copy(
                                                                scope = scopeOpt,
                                                                selectedRouteNo = autoRoute
                                                            )
                                                        }
                                                        BusReportFilterScope.SINGLE_CLASS -> {
                                                            val autoClass = filterState.selectedClass.takeIf { it != "ALL" }
                                                                ?: snapshot.availableClassOptions.firstOrNull()
                                                                ?: "ALL"
                                                            filterState.copy(
                                                                scope = scopeOpt,
                                                                selectedClass = autoClass
                                                            )
                                                        }
                                                        BusReportFilterScope.UNASSIGNED_ONLY -> filterState.copy(
                                                            scope = scopeOpt,
                                                            selectedRouteNo = "ALL"
                                                        )
                                                    }
                                                },
                                                label = { Text(scopeOpt.labelHi) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("bus_report_scope_${scopeOpt.name.lowercase()}")
                                            )
                                        }
                                    }

                                    item {
                                        FilterChip(
                                            selected = showFiltersPanel,
                                            onClick = { showFiltersPanel = !showFiltersPanel },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.FilterList,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = {
                                                Text(if (showFiltersPanel) "फ़िल्टर छुपाएं" else "फ़िल्टर व सॉर्ट")
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("bus_report_toggle_filters_btn")
                                        )
                                    }

                                    val hasActiveFilter = filterState != BusReportFilterState()
                                    if (hasActiveFilter) {
                                        item {
                                            OutlinedButton(
                                                onClick = { filterState = BusReportFilterState() },
                                                contentPadding = PaddingValues(horizontal = 12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("bus_report_reset_filters_btn")
                                            ) {
                                                Icon(
                                                    Icons.Default.Refresh,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("रीसेट")
                                            }
                                        }
                                    }

                                    if (isWideScreen) {
                                        item {
                                            FilterChip(
                                                selected = preferCompactTableOnWide,
                                                onClick = { preferCompactTableOnWide = !preferCompactTableOnWide },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = if (preferCompactTableOnWide) {
                                                            Icons.Default.TableRows
                                                        } else {
                                                            Icons.Default.ViewAgenda
                                                        },
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                label = {
                                                    Text(if (preferCompactTableOnWide) "टेबल व्यू" else "कार्ड व्यू")
                                                },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("bus_report_layout_toggle_btn")
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = showFiltersPanel) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        HorizontalDivider()
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            BusFilterDropdownChip(
                                                label = "बस / रूट",
                                                selectedLabel = when (filterState.selectedRouteNo) {
                                                    "ALL" -> "सभी रूट"
                                                    BusReportEngine.UNASSIGNED_ROUTE_KEY -> "अनावंटित (Unassigned)"
                                                    else -> snapshot.availableRouteOptions.firstOrNull {
                                                        it.routeNo.equals(filterState.selectedRouteNo, ignoreCase = true)
                                                    }?.let { "${it.busNumber} • ${it.routeNo}" } ?: filterState.selectedRouteNo
                                                },
                                                options = buildList {
                                                    add("ALL" to "सभी रूट (All Routes)")
                                                    snapshot.availableRouteOptions.forEach { r ->
                                                        add(r.routeNo to "${r.busNumber.ifBlank { r.routeNo }} • ${r.routeName} (${r.routeNo})")
                                                    }
                                                    if (snapshot.kpis.unassignedCount > 0) {
                                                        add(BusReportEngine.UNASSIGNED_ROUTE_KEY to "अनावंटित विद्यार्थी (Unassigned)")
                                                    }
                                                },
                                                onSelect = { chosen ->
                                                    filterState = filterState.copy(
                                                        selectedRouteNo = chosen,
                                                        selectedStop = "ALL",
                                                        scope = if (chosen == BusReportEngine.UNASSIGNED_ROUTE_KEY) {
                                                            BusReportFilterScope.UNASSIGNED_ONLY
                                                        } else if (filterState.scope == BusReportFilterScope.UNASSIGNED_ONLY && chosen != "ALL") {
                                                            BusReportFilterScope.SINGLE_ROUTE
                                                        } else {
                                                            filterState.scope
                                                        }
                                                    )
                                                },
                                                testTag = "bus_report_filter_route"
                                            )

                                            BusFilterDropdownChip(
                                                label = "कक्षा",
                                                selectedLabel = if (filterState.selectedClass == "ALL") {
                                                    "सभी कक्षाएँ"
                                                } else {
                                                    "कक्षा ${filterState.selectedClass}"
                                                },
                                                options = listOf("ALL" to "सभी कक्षाएँ") +
                                                    snapshot.availableClassOptions.map { it to "कक्षा $it" },
                                                onSelect = { cls ->
                                                    filterState = filterState.copy(
                                                        selectedClass = cls,
                                                        selectedSection = "ALL"
                                                    )
                                                },
                                                testTag = "bus_report_filter_class"
                                            )

                                            if (snapshot.availableSectionOptions.isNotEmpty()) {
                                                BusFilterDropdownChip(
                                                    label = "सेक्शन",
                                                    selectedLabel = if (filterState.selectedSection == "ALL") {
                                                        "सभी सेक्शन"
                                                    } else {
                                                        "सेक्शन ${filterState.selectedSection}"
                                                    },
                                                    options = listOf("ALL" to "सभी सेक्शन") +
                                                        snapshot.availableSectionOptions.map { it to "सेक्शन $it" },
                                                    onSelect = { sec ->
                                                        filterState = filterState.copy(selectedSection = sec)
                                                    },
                                                    testTag = "bus_report_filter_section"
                                                )
                                            }

                                            if (snapshot.availableStopOptions.isNotEmpty()) {
                                                BusFilterDropdownChip(
                                                    label = "स्टॉप",
                                                    selectedLabel = if (filterState.selectedStop == "ALL") {
                                                        "सभी स्टॉप"
                                                    } else {
                                                        filterState.selectedStop
                                                    },
                                                    options = listOf("ALL" to "सभी स्टॉप (All Stops)") +
                                                        snapshot.availableStopOptions.map { it to it },
                                                    onSelect = { stop ->
                                                        filterState = filterState.copy(selectedStop = stop)
                                                    },
                                                    testTag = "bus_report_filter_stop"
                                                )
                                            }

                                            BusFilterDropdownChip(
                                                label = "क्रम (Sort)",
                                                selectedLabel = filterState.sortOption.labelHi,
                                                options = BusReportSortOption.entries.map { it.name to "${it.labelHi} (${it.labelEn})" },
                                                onSelect = { optName ->
                                                    val parsed = BusReportSortOption.entries.firstOrNull { it.name == optName }
                                                        ?: BusReportSortOption.CLASS_ORDER
                                                    filterState = filterState.copy(sortOption = parsed)
                                                },
                                                testTag = "bus_report_sort_dropdown"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. Privacy Mode, A4 PDF Export, Print & Summary Copy Panel
                    item(key = "export_and_privacy_panel") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showExportPanel = !showExportPanel }
                                        .heightIn(min = 48.dp)
                                        .testTag("bus_report_export_panel_toggle"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PictureAsPdf,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column {
                                            Text(
                                                text = "A4 PDF प्रीव्यू, डाउनलोड, प्रिंट व प्राइवेसी नियंत्रण",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (showFullMobileNumbers && access.canUnmaskPhone) {
                                                    "मोबाइल मोड: पूरे नंबर (Full Mobiles Enabled)"
                                                } else {
                                                    "प्राइवेसी मोड: मोबाइल नंबर मास्क (XXXXXX1234)"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = if (showExportPanel) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = if (showExportPanel) "छुपाएं" else "खोलें"
                                    )
                                }

                                AnimatedVisibility(visible = showExportPanel) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        // Privacy Switch
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        imageVector = if (showFullMobileNumbers && access.canUnmaskPhone) {
                                                            Icons.Default.Visibility
                                                        } else {
                                                            Icons.Default.VisibilityOff
                                                        },
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                    Column {
                                                        Text(
                                                            text = "पूरे मोबाइल नंबर दिखाएं (Show Full Mobile Numbers)",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        Text(
                                                            text = if (access.canUnmaskPhone) {
                                                                "ऑफ रखने पर स्क्रीन, PDF व कॉपी सारांश में XXXXXX1234 मास्क रहेगा"
                                                            } else {
                                                                "आपकी भूमिका के लिए मोबाइल नंबर गोपनीय (Masked) रखे गए हैं"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Switch(
                                                    checked = showFullMobileNumbers && access.canUnmaskPhone,
                                                    onCheckedChange = { checked ->
                                                        if (access.canUnmaskPhone) {
                                                            showFullMobileNumbers = checked
                                                        }
                                                    },
                                                    enabled = access.canUnmaskPhone,
                                                    modifier = Modifier.testTag("bus_report_privacy_switch")
                                                )
                                            }
                                        }

                                        // PDF Export Mode Chips
                                        Text(
                                            text = "PDF एक्सपोर्ट विकल्प चुनें (PDF Scope):",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(BusPdfExportMode.entries) { mode ->
                                                FilterChip(
                                                    selected = selectedPdfMode == mode,
                                                    onClick = { selectedPdfMode = mode },
                                                    label = { Text(mode.labelHi) },
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("bus_pdf_mode_${mode.name.lowercase()}")
                                                )
                                            }
                                        }

                                        if (isGeneratingPdf) {
                                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                        }

                                        // Action Buttons
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Button(
                                                onClick = { launchPdfAction(BusPdfAction.PREVIEW) },
                                                enabled = !isGeneratingPdf && snapshot.filteredRows.isNotEmpty(),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("bus_report_preview_pdf_btn")
                                            ) {
                                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("प्रीव्यू PDF")
                                            }

                                            FilledTonalButton(
                                                onClick = { launchPdfAction(BusPdfAction.DOWNLOAD) },
                                                enabled = !isGeneratingPdf && snapshot.filteredRows.isNotEmpty(),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("bus_report_download_pdf_btn")
                                            ) {
                                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("डाउनलोड PDF")
                                            }

                                            OutlinedButton(
                                                onClick = { launchPdfAction(BusPdfAction.SHARE) },
                                                enabled = !isGeneratingPdf && snapshot.filteredRows.isNotEmpty(),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("bus_report_share_pdf_btn")
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("शेयर PDF")
                                            }

                                            OutlinedButton(
                                                onClick = { launchPdfAction(BusPdfAction.PRINT) },
                                                enabled = !isGeneratingPdf && snapshot.filteredRows.isNotEmpty(),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("bus_report_print_pdf_btn")
                                            ) {
                                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("प्रिंट")
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    val summaryText = BusReportEngine.buildWhatsAppTextSummary(
                                                        schoolName = schoolName,
                                                        activeTab = activeTab,
                                                        snapshot = snapshot,
                                                        filters = filterState,
                                                        includePhoneNumbers = showFullMobileNumbers && access.canUnmaskPhone
                                                    )
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("Bus Report Summary", summaryText))
                                                    onShowMessage("बस रिपोर्ट सारांश क्लिपबोर्ड पर कॉपी हो गया।")
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("bus_report_copy_summary_btn")
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("सारांश कॉपी")
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    val summaryText = BusReportEngine.buildWhatsAppTextSummary(
                                                        schoolName = schoolName,
                                                        activeTab = activeTab,
                                                        snapshot = snapshot,
                                                        filters = filterState,
                                                        includePhoneNumbers = showFullMobileNumbers && access.canUnmaskPhone
                                                    )
                                                    when (val outcome = CommunicationAndLocationHelper.shareToWhatsAppWithOutcome(
                                                        context = context,
                                                        rawPhone = null,
                                                        message = summaryText
                                                    )) {
                                                        is WhatsAppShareOutcome.OpenedWhatsApp ->
                                                            onShowMessage("WhatsApp खुल रहा है...")
                                                        is WhatsAppShareOutcome.OpenedBrowserClickToChat,
                                                        is WhatsAppShareOutcome.OpenedSystemShareSheet ->
                                                            onShowMessage("रिपोर्ट सारांश शेयर के लिए तैयार है।")
                                                        is WhatsAppShareOutcome.EmptyMessage -> onShowMessage(outcome.message)
                                                        is WhatsAppShareOutcome.InvalidPhoneNumber -> onShowMessage(outcome.message)
                                                        is WhatsAppShareOutcome.Failed -> onShowMessage(outcome.message)
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("bus_report_whatsapp_summary_btn")
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("सारांश शेयर")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Empty State OR Grouped Route-wise / Class-wise Lists
                    val hasAnyDataToShow = if (activeTab == BusReportViewTab.ROUTE_WISE) {
                        snapshot.routeGroups.isNotEmpty()
                    } else {
                        snapshot.classGroups.isNotEmpty()
                    }

                    if (!hasAnyDataToShow) {
                        item(key = "empty_state") {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bus_report_empty_state")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DirectionsBus,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = "कोई बस विद्यार्थी रिकॉर्ड नहीं मिला",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "कृपया खोज शब्द बदलें या फ़िल्टर रीसेट करके सभी रूट/कक्षाएँ देखें।",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = { filterState = BusReportFilterState() },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("bus_report_empty_reset_btn")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("फ़िल्टर रीसेट करें (Reset Filters)")
                                    }
                                }
                            }
                        }
                    } else if (activeTab == BusReportViewTab.ROUTE_WISE) {
                        snapshot.routeGroups.forEach { group ->
                            val isStopsExpanded = expandedStopListRouteKeys[group.routeKey] == true
                            item(key = "route_header_${group.routeKey}") {
                                BusRouteGroupHeaderCard(
                                    group = group,
                                    isStopsExpanded = isStopsExpanded,
                                    canCallStaff = access.canUnmaskPhone,
                                    onToggleStops = {
                                        expandedStopListRouteKeys[group.routeKey] = !isStopsExpanded
                                    },
                                    onCallNumber = { phone ->
                                        CommunicationAndLocationHelper.openPhoneDialer(context, phone)
                                            .onFailure { onShowMessage(it.localizedMessage ?: "कॉल खुल नहीं सका।") }
                                    }
                                )
                            }
                            if (group.students.isEmpty()) {
                                item(key = "route_empty_${group.routeKey}") {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "इस रूट पर वर्तमान फ़िल्टर में कोई विद्यार्थी आवंटित नहीं है।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }
                            } else {
                                if (showTableRows) {
                                    item(key = "route_tbl_hdr_${group.routeKey}") {
                                        BusReportTableHeaderRow(showFullMobile = showFullMobileNumbers && access.canUnmaskPhone)
                                    }
                                }
                                items(
                                    items = group.students,
                                    key = { "route_${group.routeKey}_${it.studentId}_${it.serialNo}" }
                                ) { row ->
                                    if (showTableRows) {
                                        BusReportTableStudentRow(
                                            row = row,
                                            showFullMobile = showFullMobileNumbers && access.canUnmaskPhone,
                                            canUnmaskPhone = access.canUnmaskPhone,
                                            onCall = { phone ->
                                                CommunicationAndLocationHelper.openPhoneDialer(context, phone)
                                                    .onFailure { onShowMessage(it.localizedMessage ?: "डायलर नहीं खुल सका।") }
                                            },
                                            onWhatsApp = { stuRow ->
                                                openStudentWhatsApp(context, schoolName, stuRow, onShowMessage)
                                            }
                                        )
                                    } else {
                                        BusReportStudentMobileCard(
                                            row = row,
                                            showFullMobile = showFullMobileNumbers && access.canUnmaskPhone,
                                            canUnmaskPhone = access.canUnmaskPhone,
                                            onCall = { phone ->
                                                CommunicationAndLocationHelper.openPhoneDialer(context, phone)
                                                    .onFailure { onShowMessage(it.localizedMessage ?: "डायलर नहीं खुल सका।") }
                                            },
                                            onWhatsApp = { stuRow ->
                                                openStudentWhatsApp(context, schoolName, stuRow, onShowMessage)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        snapshot.classGroups.forEach { clsGroup ->
                            item(key = "class_header_${clsGroup.classKey}") {
                                BusClassGroupHeaderCard(
                                    classSectionLabel = clsGroup.classSectionLabel,
                                    totalStudents = clsGroup.totalStudents,
                                    distinctRoutesCount = clsGroup.students
                                        .map { it.routeNo.ifBlank { it.busNumber } }
                                        .filter { it.isNotBlank() && !it.equals("Unassigned", ignoreCase = true) }
                                        .distinct()
                                        .size
                                )
                            }
                            if (showTableRows) {
                                item(key = "class_tbl_hdr_${clsGroup.classKey}") {
                                    BusReportTableHeaderRow(showFullMobile = showFullMobileNumbers && access.canUnmaskPhone)
                                }
                            }
                            items(
                                items = clsGroup.students,
                                key = { "class_${clsGroup.classKey}_${it.studentId}_${it.serialNo}" }
                            ) { row ->
                                if (showTableRows) {
                                    BusReportTableStudentRow(
                                        row = row,
                                        showFullMobile = showFullMobileNumbers && access.canUnmaskPhone,
                                        canUnmaskPhone = access.canUnmaskPhone,
                                        onCall = { phone ->
                                            CommunicationAndLocationHelper.openPhoneDialer(context, phone)
                                                .onFailure { onShowMessage(it.localizedMessage ?: "डायलर नहीं खुल सका।") }
                                        },
                                        onWhatsApp = { stuRow ->
                                            openStudentWhatsApp(context, schoolName, stuRow, onShowMessage)
                                        }
                                    )
                                } else {
                                    BusReportStudentMobileCard(
                                        row = row,
                                        showFullMobile = showFullMobileNumbers && access.canUnmaskPhone,
                                        canUnmaskPhone = access.canUnmaskPhone,
                                        onCall = { phone ->
                                            CommunicationAndLocationHelper.openPhoneDialer(context, phone)
                                                .onFailure { onShowMessage(it.localizedMessage ?: "डायलर नहीं खुल सका।") }
                                        },
                                        onWhatsApp = { stuRow ->
                                            openStudentWhatsApp(context, schoolName, stuRow, onShowMessage)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTopBar) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "स्कूल बस रिपोर्ट (Bus Reports)",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${schoolName.ifBlank { SCHOOL_FULL_NAME_HI }} • $dateIso",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("bus_reports_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "वापस जाएँ"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        ) { padding ->
            screenBody(Modifier.padding(padding))
        }
    } else {
        screenBody(Modifier)
    }
}

private enum class BusPdfAction { PREVIEW, DOWNLOAD, SHARE, PRINT }

private fun openStudentWhatsApp(
    context: Context,
    schoolName: String,
    row: BusReportStudentRow,
    onShowMessage: (String) -> Unit
) {
    val mobile = row.validTenDigitMobile ?: run {
        onShowMessage("मान्य 10-अंकीय मोबाइल नंबर उपलब्ध नहीं है।")
        return
    }
    val msg = "नमस्ते ${row.fatherName.takeIf { it != "N/A" } ?: "अभिभावक जी"}, " +
        "${schoolName.ifBlank { SCHOOL_FULL_NAME_HI }} परिवहन अपडेट: विद्यार्थी ${row.studentName} (${row.classSectionLabel}) • " +
        "${row.busAndRouteLabel} • स्टॉप: ${row.pickupStop}."
    when (val res = CommunicationAndLocationHelper.shareToWhatsAppWithOutcome(context, mobile, msg)) {
        is WhatsAppShareOutcome.OpenedWhatsApp,
        is WhatsAppShareOutcome.OpenedBrowserClickToChat,
        is WhatsAppShareOutcome.OpenedSystemShareSheet -> Unit
        is WhatsAppShareOutcome.EmptyMessage -> onShowMessage(res.message)
        is WhatsAppShareOutcome.InvalidPhoneNumber -> onShowMessage(res.message)
        is WhatsAppShareOutcome.Failed -> onShowMessage(res.message)
    }
}

@Composable
private fun BusReportKpiCard(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val clickableMod = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = clickableMod.heightIn(min = 64.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.88f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BusFilterDropdownChip(
    label: String,
    selectedLabel: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTag)
        ) {
            Text(
                text = "$label: $selectedLabel",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (key, display) ->
                DropdownMenuItem(
                    text = { Text(display) },
                    onClick = {
                        expanded = false
                        onSelect(key)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BusRouteGroupHeaderCard(
    group: BusRouteGroupSummary,
    isStopsExpanded: Boolean,
    canCallStaff: Boolean,
    onToggleStops: () -> Unit,
    onCallNumber: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (group.isUnassignedBucket) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            }
        ),
        border = BorderStroke(
            1.dp,
            if (group.isUnassignedBucket) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bus_route_group_header_${group.routeKey}")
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.DirectionsBus,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = group.headerTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "प्रभारी: ${group.inchargeSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = group.capacitySummaryLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (!group.isUnassignedBucket) {
                if (group.seatCapacity > 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { (group.occupancyPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                        Text(
                            text = "सीट उपयोग: ${group.occupiedCount} / ${group.seatCapacity} (${group.occupancyPercent}%) • सूची में प्रदर्शित: ${group.students.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (group.driverName != "N/A") {
                        StaffPhoneChip(
                            roleLabel = "चालक",
                            name = group.driverName,
                            phone = group.driverMobile,
                            canCall = canCallStaff,
                            onCall = onCallNumber
                        )
                    }
                    if (group.conductorName != "N/A") {
                        StaffPhoneChip(
                            roleLabel = "कंडक्टर",
                            name = group.conductorName,
                            phone = group.conductorMobile,
                            canCall = canCallStaff,
                            onCall = onCallNumber
                        )
                    }
                    if (group.stopCount > 0) {
                        FilterChip(
                            selected = isStopsExpanded,
                            onClick = onToggleStops,
                            label = {
                                Text(
                                    text = if (isStopsExpanded) "स्टॉप छुपाएं (${group.stopCount})" else "स्टॉप (${group.stopCount}) देखें"
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = isStopsExpanded && group.stops.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "रूट के प्रमुख स्टॉप क्रमवार:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            group.stops.forEach { stop ->
                                val timeSuffix = stop.pickupTime.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
                                Text(
                                    text = "${stop.sequence}. ${stop.stopName}$timeSuffix",
                                    style = MaterialTheme.typography.bodySmall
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
private fun StaffPhoneChip(
    roleLabel: String,
    name: String,
    phone: String,
    canCall: Boolean,
    onCall: (String) -> Unit
) {
    val validPhone = phone.filter { it.isDigit() }.length >= 10
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = if (validPhone && canCall) 2.dp else 10.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Text(
                text = "$roleLabel: $name" + if (validPhone && canCall) " ($phone)" else "",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium
            )
            if (validPhone && canCall) {
                IconButton(onClick = { onCall(phone) }) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "$roleLabel को कॉल करें",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BusClassGroupHeaderCard(
    classSectionLabel: String,
    totalStudents: Int,
    distinctRoutesCount: Int
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bus_class_group_header_$classSectionLabel")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "कक्षा $classSectionLabel",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "रूट संख्या: $distinctRoutesCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondary
            ) {
                Text(
                    text = "$totalStudents बस विद्यार्थी",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun BusReportStudentMobileCard(
    row: BusReportStudentRow,
    showFullMobile: Boolean,
    canUnmaskPhone: Boolean,
    onCall: (String) -> Unit,
    onWhatsApp: (BusReportStudentRow) -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bus_report_student_card_${row.studentId}")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "#${row.serialNo}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.studentName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "पिता: ${row.fatherName} • कक्षा ${row.classSectionLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "प्रवेश: ${row.scholarNo}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                        text = "बस/रूट: ${row.busAndRouteLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (row.isUnassigned) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "स्टॉप (Pickup): ${row.pickupStop}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "मोबाइल: ${row.displayMobile(showFullMobile)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (canUnmaskPhone && row.validTenDigitMobile != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onCall(row.validTenDigitMobile) },
                            modifier = Modifier.testTag("bus_report_call_btn_${row.studentId}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Call,
                                contentDescription = "${row.studentName} के अभिभावक को कॉल करें",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { onWhatsApp(row) },
                            modifier = Modifier.testTag("bus_report_wa_btn_${row.studentId}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = "${row.studentName} के लिए WhatsApp खोलें",
                                tint = Color(0xFF16A34A),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BusReportTableHeaderRow(showFullMobile: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("क्र.", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.weight(0.5f))
        Text("विद्यार्थी / पिता", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.weight(2.2f))
        Text("कक्षा", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.weight(0.9f))
        Text("बस / रूट", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.weight(1.6f))
        Text("स्टॉप", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.weight(1.5f))
        Text(if (showFullMobile) "मोबाइल" else "मोबाइल (Masked)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.weight(1.3f))
        Text("प्रवेश", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.weight(0.9f))
        Text("क्रिया", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.width(96.dp), textAlign = TextAlign.Center)
    }
}

@Composable
private fun BusReportTableStudentRow(
    row: BusReportStudentRow,
    showFullMobile: Boolean,
    canUnmaskPhone: Boolean,
    onCall: (String) -> Unit,
    onWhatsApp: (BusReportStudentRow) -> Unit
) {
    val bgColor = if (row.serialNo % 2 == 0) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("bus_report_table_row_${row.studentId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(row.serialNo.toString(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.5f))
        Column(modifier = Modifier.weight(2.2f)) {
            Text(row.studentName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(row.fatherName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(row.classSectionLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = row.busAndRouteLabel,
            style = MaterialTheme.typography.bodySmall,
            color = if (row.isUnassigned) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.6f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(row.pickupStop, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.5f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(row.displayMobile(showFullMobile), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1.3f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(row.scholarNo, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(
            modifier = Modifier.width(96.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (canUnmaskPhone && row.validTenDigitMobile != null) {
                IconButton(
                    onClick = { onCall(row.validTenDigitMobile) },
                    modifier = Modifier.testTag("bus_report_tbl_call_${row.studentId}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "${row.studentName} को कॉल करें",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { onWhatsApp(row) },
                    modifier = Modifier.testTag("bus_report_tbl_wa_${row.studentId}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "${row.studentName} को WhatsApp करें",
                        tint = Color(0xFF16A34A),
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Text("—", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
