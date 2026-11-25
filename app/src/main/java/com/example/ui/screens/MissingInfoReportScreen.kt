package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.model.EffectivePermissions
import com.example.data.model.MissingFieldFilter
import com.example.data.model.MissingInfoScanReport
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.data.repository.FirestoreStudentRepository
import com.example.data.repository.StudentMissingInfoScanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MissingInfoScanHeroCard
import com.example.ui.components.MissingReportExportBar
import com.example.ui.components.PrimaryCriticalMissingGrid
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudentMissingInfoCard
import com.example.ui.theme.SandipaniSchoolTheme

private enum class MissingScopeMode(val label: String) {
    CRITICAL_ONLY("सभी ज़रूरी अपूर्ण"),
    ANY_MISSING("कोई भी अपूर्ण"),
    SPECIFIC_FIELD("फ़ील्ड अनुसार")
}

/**
 * Dedicated Missing Information Report screen that scans students stored in Firestore
 * and lists students missing critical information such as Aadhaar number, Mobile number,
 * Samagra ID, APAAR ID, PEN number, Email, UDISE/Portal status, or documents.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MissingInfoReportScreen(
    report: MissingInfoScanReport,
    isScanning: Boolean,
    permissions: EffectivePermissions,
    onScanFirestore: () -> Unit,
    onExportStudents: (format: ExportFormat, title: String, slug: String, list: List<Student>, saveToDevice: Boolean) -> Unit,
    onEditStudent: (Student) -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    var scopeMode by remember { mutableStateOf(MissingScopeMode.CRITICAL_ONLY) }
    var selectedFilter by remember { mutableStateOf<MissingFieldFilter?>(null) }
    var selectedClass by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val availableClasses = remember(report.items) {
        report.items
            .map { it.student.className }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it }))
    }

    val filteredItems by remember(report.items, scopeMode, selectedFilter, selectedClass, searchQuery) {
        derivedStateOf {
            report.items.filter { item ->
                val matchesMode = when (scopeMode) {
                    MissingScopeMode.CRITICAL_ONLY -> item.missingCriticalFields.isNotEmpty()
                    MissingScopeMode.ANY_MISSING -> item.missingFields.isNotEmpty()
                    MissingScopeMode.SPECIFIC_FIELD -> {
                        val f = selectedFilter
                        f == null || f in item.missingFields
                    }
                }
                val matchesSearch = FirestoreStudentRepository.matchesSearchCriteria(
                    student = item.student,
                    query = searchQuery,
                    className = selectedClass
                )
                matchesMode && matchesSearch
            }
        }
    }

    val activeTitle = when (scopeMode) {
        MissingScopeMode.CRITICAL_ONLY -> "ज़रूरी जानकारी अपूर्ण (आधार / मोबाइल / समग्र / ID)"
        MissingScopeMode.ANY_MISSING -> "सभी अपूर्ण प्रोफ़ाइल (All Incomplete Records)"
        MissingScopeMode.SPECIFIC_FIELD -> {
            val f = selectedFilter
            if (f != null) "${f.hindiTitle} (${f.englishSubtitle})" else "चयनित श्रेणी अपूर्ण"
        }
    }
    val activeSlug = when (scopeMode) {
        MissingScopeMode.CRITICAL_ONLY -> "Critical_Missing_Info"
        MissingScopeMode.ANY_MISSING -> "All_Incomplete_Students"
        MissingScopeMode.SPECIFIC_FIELD -> selectedFilter?.name ?: "Missing_Info"
    }

    val content: @Composable (Modifier) -> Unit = { innerMod ->
        LazyColumn(
            modifier = innerMod.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Firestore Scan Hero Summary Card
            item {
                MissingInfoScanHeroCard(
                    report = report,
                    isScanning = isScanning,
                    onScanFirestore = onScanFirestore
                )
            }

            // 2. Priority Critical Spotlight (Aadhaar, Mobile, Samagra ID)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "मुख्य ज़रूरी जानकारी (Aadhaar • Mobile • Samagra)",
                        subtitle = "किसी भी कार्ड पर टैप करके तुरंत उस श्रेणी के विद्यार्थी देखें"
                    )
                    PrimaryCriticalMissingGrid(
                        fieldCounts = report.fieldCounts,
                        selectedFilter = if (scopeMode == MissingScopeMode.SPECIFIC_FIELD) selectedFilter else null,
                        onSelectFilter = { filter ->
                            if (scopeMode == MissingScopeMode.SPECIFIC_FIELD && selectedFilter == filter) {
                                scopeMode = MissingScopeMode.CRITICAL_ONLY
                                selectedFilter = null
                            } else {
                                scopeMode = MissingScopeMode.SPECIFIC_FIELD
                                selectedFilter = filter
                            }
                        }
                    )
                }
            }

            // 3. Scope Mode + All Missing Field Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = scopeMode == MissingScopeMode.CRITICAL_ONLY,
                                onClick = {
                                    scopeMode = MissingScopeMode.CRITICAL_ONLY
                                    selectedFilter = null
                                },
                                label = { Text("${MissingScopeMode.CRITICAL_ONLY.label} (${report.studentsWithCriticalMissing})") },
                                modifier = Modifier.testTag("missing_mode_all_critical")
                            )
                        }
                        item {
                            FilterChip(
                                selected = scopeMode == MissingScopeMode.ANY_MISSING,
                                onClick = {
                                    scopeMode = MissingScopeMode.ANY_MISSING
                                    selectedFilter = null
                                },
                                label = { Text("${MissingScopeMode.ANY_MISSING.label} (${report.studentsWithAnyMissing})") },
                                modifier = Modifier.testTag("missing_mode_any")
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        MissingFieldFilter.entries.forEach { filter ->
                            val count = report.fieldCounts[filter] ?: 0
                            FilterChip(
                                selected = scopeMode == MissingScopeMode.SPECIFIC_FIELD && selectedFilter == filter,
                                onClick = {
                                    scopeMode = MissingScopeMode.SPECIFIC_FIELD
                                    selectedFilter = filter
                                },
                                label = { Text("${filter.hindiTitle} ($count)") },
                                modifier = Modifier.testTag("missing_filter_${filter.name}")
                            )
                        }
                    }
                }
            }

            // 4. Class Filter + Quick Student Search
            if (report.items.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("नाम, रोल नंबर, पिता या कक्षा से खोजें...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "खोजें") },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("missing_search_input")
                        )

                        if (availableClasses.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedClass == "ALL",
                                        onClick = { selectedClass = "ALL" },
                                        label = { Text("सभी कक्षाएं") },
                                        modifier = Modifier.testTag("missing_class_ALL")
                                    )
                                }
                                items(availableClasses) { cls ->
                                    FilterChip(
                                        selected = selectedClass == cls,
                                        onClick = { selectedClass = cls },
                                        label = { Text("कक्षा $cls") },
                                        modifier = Modifier.testTag("missing_class_$cls")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Filtered Report Banner + Export Actions
            item {
                val studentsList = remember(filteredItems) { filteredItems.map { it.student } }
                MissingReportExportBar(
                    title = activeTitle,
                    subtitle = "कुल प्रभावित विद्यार्थी: ${filteredItems.size} / ${report.totalScanned}",
                    affectedCount = filteredItems.size,
                    canExport = permissions.canExportReports,
                    onExportExcel = {
                        onExportStudents(ExportFormat.EXCEL, activeTitle, activeSlug, studentsList, false)
                    },
                    onExportPdf = {
                        onExportStudents(ExportFormat.PDF, activeTitle, activeSlug, studentsList, false)
                    },
                    onExportCsv = {
                        onExportStudents(ExportFormat.CSV, activeTitle, activeSlug, studentsList, false)
                    }
                )
            }

            // 6. Affected Students List
            if (report.totalScanned == 0) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Search,
                        title = "Firestore में अभी कोई विद्यार्थी नहीं है",
                        description = "विद्यार्थी जोड़ने के बाद ऊपर 'स्कैन करें' दबाकर अधूरी जानकारी की रिपोर्ट देखें।"
                    )
                }
            } else if (filteredItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CheckCircle,
                        title = "सभी रिकॉर्ड पूर्ण हैं!",
                        description = "चयनित श्रेणी ($activeTitle) में किसी भी विद्यार्थी की जानकारी अधूरी नहीं है।"
                    )
                }
            } else {
                items(filteredItems, key = { it.student.id.ifBlank { it.student.name + it.student.rollNo } }) { item ->
                    StudentMissingInfoCard(
                        item = item,
                        canEdit = permissions.canEditAnyStudentField,
                        onEditClick = { onEditStudent(item.student) }
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (onBack != null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("अपूर्ण जानकारी रिपोर्ट") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                        }
                    }
                )
            },
            modifier = modifier
        ) { innerPadding ->
            content(Modifier.padding(innerPadding))
        }
    } else {
        content(modifier)
    }
}

@Preview(showBackground = true)
@Composable
private fun MissingInfoReportScreenPreview() {
    val sampleStudents = listOf(
        Student(
            id = "s1",
            rollNo = "1",
            name = "आरव शर्मा",
            fatherName = "राजेश शर्मा",
            className = "8",
            section = "A",
            aadhaarNumber = "",
            mobileNumber = "",
            samagraId = "123456789"
        ),
        Student(
            id = "s2",
            rollNo = "2",
            name = "प्रिया वर्मा",
            fatherName = "सुरेश वर्मा",
            className = "8",
            section = "A",
            aadhaarNumber = "123456789012",
            mobileNumber = "9876543210",
            samagraId = ""
        )
    )
    SandipaniSchoolTheme {
        MissingInfoReportScreen(
            report = StudentMissingInfoScanner.analyze(sampleStudents),
            isScanning = false,
            permissions = EffectivePermissions.from(SchoolSettings(), actingAsPrincipal = true),
            onScanFirestore = {},
            onExportStudents = { _, _, _, _, _ -> },
            onEditStudent = {}
        )
    }
}
