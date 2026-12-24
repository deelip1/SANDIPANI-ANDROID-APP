package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AttendanceRecord
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.Student
import com.example.data.model.TransportMode
import com.example.ui.components.StudentAvatar
import com.example.ui.components.StudentWhatsAppIconButton
import com.example.ui.theme.AmberLeave
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.util.DirectoryQuickFilter
import com.example.util.DirectorySortOrder
import com.example.util.StudentDirectoryFilterHelper
import com.example.util.StudentWhatsAppHelper
import com.example.util.TeacherClassAccessScope
import java.util.Locale

/**
 * Dedicated, adaptive Student Directory Screen with instant bilingual multi-field search,
 * Grade (Class) and Section filter bars, quick filters, sorting, and rich Student Profile Details
 * (ModalBottomSheet on phones; side-by-side canonical List-Detail layout on tablets >= 840.dp).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDirectoryScreen(
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    permissions: EffectivePermissions,
    canEditStudent: (Student) -> Boolean,
    onBack: () -> Unit,
    onOpenFullStudentProfile: (Student) -> Unit,
    onOpenEditStudentForm: (Student) -> Unit,
    onOpenStudentIdCard: (Student) -> Unit,
    onOpenClassTimetable: (className: String, section: String) -> Unit,
    onShowMessage: (String) -> Unit,
    initialGrade: String = StudentDirectoryFilterHelper.ALL_FILTER,
    initialSection: String = StudentDirectoryFilterHelper.ALL_FILTER,
    onOpenMinorityAutoIdentify: (() -> Unit)? = null,
    onOpenMinorityReport: (() -> Unit)? = null,
    schoolNameHi: String = SCHOOL_FULL_NAME_HI,
    teacherAccessScope: TeacherClassAccessScope = TeacherClassAccessScope.UNRESTRICTED,
    resolvedAcademicDataScope: AcademicDataScopeOverride? = null
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedGrade by rememberSaveable { mutableStateOf(initialGrade.ifBlank { StudentDirectoryFilterHelper.ALL_FILTER }) }
    var selectedSection by rememberSaveable { mutableStateOf(initialSection.ifBlank { StudentDirectoryFilterHelper.ALL_FILTER }) }
    var quickFilter by rememberSaveable { mutableStateOf(DirectoryQuickFilter.ALL) }
    var sortOrder by rememberSaveable { mutableStateOf(DirectorySortOrder.GRADE_ROLL) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var selectedStudentId by rememberSaveable { mutableStateOf<String?>(null) }
    var mobileSheetStudentId by remember { mutableStateOf<String?>(null) }

    val attendancePctById = remember(students, attendanceRecords) {
        StudentDirectoryFilterHelper.buildAttendancePercentMap(students, attendanceRecords)
    }
    val gradeOptions = remember(students) {
        StudentDirectoryFilterHelper.extractGradeOptions(students)
    }
    val sectionOptions = remember(students, selectedGrade) {
        StudentDirectoryFilterHelper.extractSectionOptions(students, selectedGrade)
    }

    // Keep selectedSection valid if grade changes
    LaunchedEffect(selectedGrade, sectionOptions) {
        if (selectedSection != StudentDirectoryFilterHelper.ALL_FILTER &&
            sectionOptions.none { it.section.equals(selectedSection, ignoreCase = true) }
        ) {
            selectedSection = StudentDirectoryFilterHelper.ALL_FILTER
        }
    }

    val filteredStudents = remember(
        students,
        searchQuery,
        selectedGrade,
        selectedSection,
        quickFilter,
        sortOrder,
        attendancePctById
    ) {
        StudentDirectoryFilterHelper.filterAndSort(
            students = students,
            query = searchQuery,
            selectedGrade = selectedGrade,
            selectedSection = selectedSection,
            quickFilter = quickFilter,
            sortOrder = sortOrder,
            attendancePercentById = attendancePctById
        )
    }

    val summary = remember(students, filteredStudents, attendancePctById) {
        StudentDirectoryFilterHelper.computeSummary(students, filteredStudents, attendancePctById)
    }

    val hasActiveFilters = searchQuery.isNotBlank() ||
        selectedGrade != StudentDirectoryFilterHelper.ALL_FILTER ||
        selectedSection != StudentDirectoryFilterHelper.ALL_FILTER ||
        quickFilter != DirectoryQuickFilter.ALL

    val activeDesktopStudent = remember(filteredStudents, selectedStudentId) {
        filteredStudents.firstOrNull { it.id == selectedStudentId } ?: filteredStudents.firstOrNull()
    }
    val activeMobileSheetStudent = remember(students, mobileSheetStudentId) {
        mobileSheetStudentId?.let { id -> students.firstOrNull { it.id == id } }
    }

    val clearAllFilters: () -> Unit = {
        searchQuery = ""
        selectedGrade = StudentDirectoryFilterHelper.ALL_FILTER
        selectedSection = StudentDirectoryFilterHelper.ALL_FILTER
        quickFilter = DirectoryQuickFilter.ALL
    }

    val canWhatsAppStudent: (Student) -> Boolean = remember(
        permissions,
        teacherAccessScope,
        resolvedAcademicDataScope
    ) {
        { stu ->
            StudentWhatsAppHelper.canTeacherContactStudentViaWhatsApp(
                student = stu,
                permissions = permissions,
                teacherClassAccessScope = teacherAccessScope,
                resolvedAcademicDataScope = resolvedAcademicDataScope
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "विद्यार्थी डायरेक्टरी (Student Directory)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${summary.filteredStudents} / ${summary.totalStudents} विद्यार्थी • ${summary.totalGrades} कक्षाएं",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("student_directory_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "वापस जाएं")
                    }
                },
                actions = {
                    Box {
                        IconButton(
                            onClick = { sortMenuExpanded = true },
                            modifier = Modifier.testTag("student_directory_sort_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "क्रम बदलें (Sort)")
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            DirectorySortOrder.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${option.labelHi} (${option.labelEn})",
                                            fontWeight = if (option == sortOrder) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (option == sortOrder) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    } else null,
                                    onClick = {
                                        sortOrder = option
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWideScreen = maxWidth >= 840.dp

            val directoryListPane: @Composable (Modifier) -> Unit = { paneModifier ->
                LazyColumn(
                    modifier = paneModifier.testTag("student_directory_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Hero Summary Strip
                    item(key = "directory_hero_summary") {
                        DirectorySummaryHeroCard(
                            summary = summary,
                            selectedGrade = selectedGrade,
                            selectedSection = selectedSection
                        )
                    }

                    // Minority Quick Tools (Authorized Staff)
                    if (onOpenMinorityAutoIdentify != null || onOpenMinorityReport != null) {
                        item(key = "directory_minority_tools") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (onOpenMinorityAutoIdentify != null) {
                                    FilledTonalButton(
                                        onClick = onOpenMinorityAutoIdentify,
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("directory_open_minority_auto_identify_button")
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "मुस्लिम छात्र पहचान",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (onOpenMinorityReport != null) {
                                    FilledTonalButton(
                                        onClick = onOpenMinorityReport,
                                        shape = RoundedCornerShape(14.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("directory_open_minority_report_button")
                                    ) {
                                        Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "अल्पसंख्यक रिपोर्ट",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Search Bar
                    item(key = "directory_search_bar") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "नाम, रोल नं., कक्षा-सेक्शन (10-A), अभिभावक, मोबाइल या गाँव खोजें...",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = "खोजें")
                            },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.testTag("student_directory_clear_search_button")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "खोज साफ़ करें")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_directory_search_input")
                        )
                    }

                    // Grade (Class) Filter Chips
                    item(key = "directory_grade_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "कक्षा चुनें (Filter by Grade)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AnimatedVisibility(visible = hasActiveFilters) {
                                    TextButton(
                                        onClick = clearAllFilters,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.testTag("student_directory_reset_filters_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FilterAltOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("फ़िल्टर साफ़ करें", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.testTag("student_directory_grade_filter_row")
                            ) {
                                item {
                                    val isAll = selectedGrade == StudentDirectoryFilterHelper.ALL_FILTER
                                    FilterChip(
                                        selected = isAll,
                                        onClick = {
                                            selectedGrade = StudentDirectoryFilterHelper.ALL_FILTER
                                            selectedSection = StudentDirectoryFilterHelper.ALL_FILTER
                                        },
                                        label = { Text("सभी (${students.size})") },
                                        modifier = Modifier.testTag("grade_chip_ALL")
                                    )
                                }
                                items(gradeOptions, key = { it.grade }) { option ->
                                    val isSelected = selectedGrade.equals(option.grade, ignoreCase = true)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedGrade = if (isSelected) {
                                                StudentDirectoryFilterHelper.ALL_FILTER
                                            } else {
                                                option.grade
                                            }
                                            selectedSection = StudentDirectoryFilterHelper.ALL_FILTER
                                        },
                                        label = {
                                            Text("${StudentDirectoryFilterHelper.formatGradeLabel(option.grade)} (${option.count})")
                                        },
                                        modifier = Modifier.testTag("grade_chip_${option.grade}")
                                    )
                                }
                            }
                        }
                    }

                    // Section Filter Chips (dynamic based on selected Grade)
                    if (sectionOptions.isNotEmpty()) {
                        item(key = "directory_section_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "सेक्शन (Section)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.testTag("student_directory_section_filter_row")
                                ) {
                                    item {
                                        FilterChip(
                                            selected = selectedSection == StudentDirectoryFilterHelper.ALL_FILTER,
                                            onClick = { selectedSection = StudentDirectoryFilterHelper.ALL_FILTER },
                                            label = { Text("सभी सेक्शन") },
                                            modifier = Modifier.testTag("section_chip_ALL")
                                        )
                                    }
                                    items(sectionOptions, key = { it.section }) { secOpt ->
                                        val isSelected = selectedSection.equals(secOpt.section, ignoreCase = true)
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedSection = if (isSelected) {
                                                    StudentDirectoryFilterHelper.ALL_FILTER
                                                } else {
                                                    secOpt.section
                                                }
                                            },
                                            label = { Text("सेक्शन ${secOpt.section} (${secOpt.count})") },
                                            modifier = Modifier.testTag("section_chip_${secOpt.section}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Quick Filters Row
                    item(key = "directory_quick_filters") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.testTag("student_directory_quick_filter_row")
                        ) {
                            items(DirectoryQuickFilter.entries, key = { it.name }) { filterOpt ->
                                FilterChip(
                                    selected = quickFilter == filterOpt,
                                    onClick = { quickFilter = filterOpt },
                                    label = { Text(filterOpt.labelHi) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    modifier = Modifier.testTag("quick_filter_${filterOpt.name}")
                                )
                            }
                        }
                    }

                    // Result Count & Sort Strip
                    item(key = "directory_results_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "दिखाए गए विद्यार्थी: ${filteredStudents.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "क्रम: ${sortOrder.labelHi}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (filteredStudents.isEmpty()) {
                        item(key = "directory_empty_state") {
                            DirectoryEmptyStateCard(
                                hasActiveFilters = hasActiveFilters,
                                onClearFilters = clearAllFilters
                            )
                        }
                    } else {
                        items(filteredStudents, key = { it.id.ifBlank { "${it.name}_${it.rollNo}_${it.className}_${it.section}" } }) { student ->
                            val isSelectedOnDesktop = isWideScreen && activeDesktopStudent?.id == student.id
                            StudentDirectoryCard(
                                student = student,
                                attendancePercent = attendancePctById[student.id],
                                isSelected = isSelectedOnDesktop,
                                canContactWhatsApp = canWhatsAppStudent(student),
                                schoolNameHi = schoolNameHi,
                                onShowMessage = onShowMessage,
                                onClick = {
                                    if (isWideScreen) {
                                        selectedStudentId = student.id
                                    } else {
                                        mobileSheetStudentId = student.id
                                    }
                                },
                                onQuickCall = {
                                    val phone = student.mobileNumber.trim()
                                        .ifBlank { student.alternateMobile.trim() }
                                        .ifBlank { student.extraPhoneCandidates.firstOrNull { it.isNotBlank() }.orEmpty() }
                                    if (phone.filter { it.isDigit() }.length < 10) {
                                        onShowMessage("मान्य मोबाइल नंबर उपलब्ध नहीं है।")
                                    } else {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                        }.onFailure {
                                            onShowMessage("डायलर खोलने में त्रुटि।")
                                        }
                                    }
                                }
                            )
                        }
                    }

                    item(key = "directory_bottom_spacer") {
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }

            if (isWideScreen) {
                Row(modifier = Modifier.fillMaxSize()) {
                    directoryListPane(
                        Modifier
                            .weight(0.47f)
                            .fillMaxHeight()
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(
                        modifier = Modifier
                            .weight(0.53f)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        val detailStudent = activeDesktopStudent
                        if (detailStudent != null) {
                            StudentDirectoryProfileContent(
                                student = detailStudent,
                                attendanceRecords = attendanceRecords,
                                canEditStudent = canEditStudent(detailStudent),
                                canSendWhatsApp = canWhatsAppStudent(detailStudent),
                                schoolNameHi = schoolNameHi,
                                onOpenFullProfile = { onOpenFullStudentProfile(detailStudent) },
                                onOpenEditForm = { onOpenEditStudentForm(detailStudent) },
                                onOpenIdCard = { onOpenStudentIdCard(detailStudent) },
                                onOpenTimetable = { onOpenClassTimetable(detailStudent.className, detailStudent.section) },
                                onShowMessage = onShowMessage
                            )
                        } else {
                            EmptyStudentProfilePanePlaceholder(modifier = Modifier.align(Alignment.Center))
                        }
                    }
                }
            } else {
                directoryListPane(Modifier.fillMaxSize())
            }
        }
    }

    // Compact Phone Profile Detail Sheet
    if (activeMobileSheetStudent != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { mobileSheetStudentId = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.testTag("student_directory_profile_sheet")
        ) {
            StudentDirectoryProfileContent(
                student = activeMobileSheetStudent,
                attendanceRecords = attendanceRecords,
                canEditStudent = canEditStudent(activeMobileSheetStudent),
                canSendWhatsApp = canWhatsAppStudent(activeMobileSheetStudent),
                schoolNameHi = schoolNameHi,
                onOpenFullProfile = {
                    val target = activeMobileSheetStudent
                    mobileSheetStudentId = null
                    onOpenFullStudentProfile(target)
                },
                onOpenEditForm = {
                    val target = activeMobileSheetStudent
                    mobileSheetStudentId = null
                    onOpenEditStudentForm(target)
                },
                onOpenIdCard = {
                    val target = activeMobileSheetStudent
                    mobileSheetStudentId = null
                    onOpenStudentIdCard(target)
                },
                onOpenTimetable = {
                    val cls = activeMobileSheetStudent.className
                    val sec = activeMobileSheetStudent.section
                    mobileSheetStudentId = null
                    onOpenClassTimetable(cls, sec)
                },
                onShowMessage = onShowMessage
            )
        }
    }
}

@Composable
private fun DirectorySummaryHeroCard(
    summary: com.example.util.StudentDirectorySummary,
    selectedGrade: String,
    selectedSection: String
) {
    val activeScopeText = buildString {
        if (selectedGrade == StudentDirectoryFilterHelper.ALL_FILTER) {
            append("सभी कक्षाएं (All Grades)")
        } else {
            append(StudentDirectoryFilterHelper.formatGradeLabel(selectedGrade))
            if (selectedSection != StudentDirectoryFilterHelper.ALL_FILTER) {
                append(" • सेक्शन $selectedSection")
            }
        }
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_directory_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeScopeText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "तुरंत खोजें, कक्षा/सेक्शन फ़िल्टर करें व विद्यार्थी प्रोफ़ाइल देखें",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DirectoryMetricTile("विद्यार्थी", "${summary.filteredStudents}", Modifier.weight(1f))
                    DirectoryMetricTile("अल्पसंख्यक", "${summary.minorityCount}", Modifier.weight(1f))
                    DirectoryMetricTile("बस छात्र", "${summary.busRiderCount}", Modifier.weight(1f))
                    DirectoryMetricTile(
                        "औसत उप.",
                        summary.averageAttendancePercent?.let { String.format(Locale.ROOT, "%.0f%%", it) } ?: "—",
                        Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DirectoryMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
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

@Composable
private fun StudentDirectoryCard(
    student: Student,
    attendancePercent: Double?,
    isSelected: Boolean,
    canContactWhatsApp: Boolean,
    schoolNameHi: String,
    onShowMessage: (String) -> Unit,
    onClick: () -> Unit,
    onQuickCall: () -> Unit
) {
    val hasPhone = StudentWhatsAppHelper.hasValidStudentWhatsAppPhone(student)
    val attendanceAccent = when {
        attendancePercent == null -> MaterialTheme.colorScheme.outline
        attendancePercent >= 75.0 -> EmeraldPresent
        attendancePercent >= 60.0 -> AmberLeave
        else -> CrimsonAbsent
    }
    val hasBus = student.transportModeEnum == TransportMode.SCHOOL_BUS || student.busRouteNo.isNotBlank()

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_directory_card_${student.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudentAvatar(
                name = student.name,
                photoBase64 = student.photoBase64,
                thumbnailBase64 = student.photoThumbnailBase64,
                size = 50.dp
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = student.name.ifBlank { "Unnamed Student" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (attendancePercent != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = attendanceAccent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = String.format(Locale.ROOT, "%.0f%%", attendancePercent),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = attendanceAccent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Grade, Section, Roll No., Bus Route line
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${StudentDirectoryFilterHelper.formatGradeLabel(student.className)}-${student.section.ifBlank { "A" }}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (student.rollNo.isNotBlank()) {
                        Text(
                            text = "रोल #${student.rollNo}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    if (student.isMinorityEffective) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "Minority: ${student.effectiveMinorityCommunity.englishLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (hasBus) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DirectionsBus,
                                contentDescription = "स्कूल बस",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = student.busRouteNo.ifBlank { "बस" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Parent & Mobile/Village subtitle
                val subtitleParts = buildList {
                    if (student.fatherName.isNotBlank()) add("पिता: ${student.fatherName}")
                    if (student.mobileNumber.isNotBlank()) add(student.mobileNumber)
                    else if (student.villageName.isNotBlank()) add(student.villageName)
                }
                if (subtitleParts.isNotEmpty()) {
                    Text(
                        text = subtitleParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                StudentWhatsAppIconButton(
                    student = student,
                    visible = canContactWhatsApp,
                    schoolNameHi = schoolNameHi,
                    onShowMessage = onShowMessage,
                    compact = true
                )
                if (hasPhone) {
                    IconButton(
                        onClick = onQuickCall,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("directory_quick_call_${student.id}")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Call,
                                    contentDescription = "${student.name} के अभिभावक को कॉल करें",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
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
private fun DirectoryEmptyStateCard(
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_directory_empty_state")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (hasActiveFilters) Icons.Default.PersonSearch else Icons.Default.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = if (hasActiveFilters) {
                    "कोई मिलान विद्यार्थी नहीं मिला (No Matching Students)"
                } else {
                    "विद्यार्थी सूची उपलब्ध नहीं है (No Students Yet)"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasActiveFilters) {
                    "कृपया खोज शब्द, कक्षा या सेक्शन फ़िल्टर बदलकर पुनः प्रयास करें।"
                } else {
                    "विद्यार्थी जोड़ने या इम्पोर्ट करने के बाद वे यहाँ स्वतः दिखाई देंगे।"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (hasActiveFilters) {
                FilledTonalButton(
                    onClick = onClearFilters,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("directory_empty_clear_filters_button")
                ) {
                    Icon(Icons.Default.FilterAltOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("सभी फ़िल्टर हटाएँ (Clear Filters)", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
