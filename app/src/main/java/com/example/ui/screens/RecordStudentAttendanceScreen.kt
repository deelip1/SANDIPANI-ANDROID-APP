package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.Student
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.theme.SandipaniSchoolTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Dedicated form screen for recording daily student attendance with:
 * 1. Searchable student selection
 * 2. Material 3 DatePickerDialog + quick Today/Yesterday chips
 * 3. Present / Absent / Leave status selector
 * 4. Direct save to Cloud Firestore (`attendance_records`)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordStudentAttendanceScreen(
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    initialDateIso: String,
    permissions: EffectivePermissions,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onSaveSingleAttendance: (
        student: Student,
        dateIso: String,
        status: AttendanceStatus,
        recordAnother: Boolean,
        onResetNext: () -> Unit
    ) -> Unit,
    onShowMessage: (String) -> Unit,
    holidayDatesIso: Set<String> = emptySet(),
    onOpenHolidayCalendar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedStudent by remember(students) {
        mutableStateOf(students.firstOrNull())
    }
    var selectedDateIso by remember(initialDateIso) {
        mutableStateOf(initialDateIso)
    }
    var selectedStatus by remember {
        mutableStateOf(AttendanceStatus.PRESENT)
    }
    var showStudentPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val existingStatusForSelection: AttendanceStatus? = remember(
        selectedStudent,
        selectedDateIso,
        attendanceRecords
    ) {
        val stu = selectedStudent ?: return@remember null
        val rec = attendanceRecords.firstOrNull {
            it.dateIso == selectedDateIso &&
                it.className.equals(stu.className, ignoreCase = true) &&
                it.section.equals(stu.section, ignoreCase = true)
        }
        rec?.entries?.get(stu.id)?.let { AttendanceStatus.safeValueOf(it) }
    }

    LaunchedEffect(selectedStudent?.id, selectedDateIso, existingStatusForSelection) {
        if (existingStatusForSelection != null) {
            selectedStatus = existingStatusForSelection
        }
    }

    val nonWorkingReason = remember(selectedDateIso, holidayDatesIso) {
        com.example.util.SchoolHolidayCalendarHelper.nonWorkingReasonHi(selectedDateIso, holidayDatesIso)
    }
    val isNonWorkingDay = nonWorkingReason != null
    val canMark = (permissions.canMarkAttendance || permissions.actingAsPrincipal) && !isNonWorkingDay
    val todayIso = remember { formatIsoDateUtc(System.currentTimeMillis()) }
    val yesterdayIso = remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, -1)
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    if (showDatePicker) {
        val initialMillis = remember(selectedDateIso) { parseIsoDateToUtcMillis(selectedDateIso) }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDateIso = formatIsoDateUtc(millis)
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("date_picker_confirm_button")
                ) {
                    Text("चुनें (Select)")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.testTag("date_picker_cancel_button")
                ) {
                    Text("रद्द करें")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showStudentPicker) {
        StudentPickerDialog(
            students = students,
            selectedStudentId = selectedStudent?.id,
            onDismiss = { showStudentPicker = false },
            onStudentSelected = { student ->
                selectedStudent = student
                showStudentPicker = false
            }
        )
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
                            text = "दैनिक उपस्थिति फॉर्म",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Record Student Attendance",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("attendance_form_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "वापस जाएं"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (nonWorkingReason != null) {
                    com.example.ui.components.NonWorkingDayAttendanceBanner(
                        reasonHi = nonWorkingReason,
                        onOpenHolidayCalendar = onOpenHolidayCalendar
                    )
                } else if (!canMark) {
                    PermissionLockedBanner(
                        "प्रिंसिपल द्वारा शिक्षकों के लिए उपस्थिति दर्ज करने की अनुमति बंद की गई है।"
                    )
                }

                if (students.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Default.PersonSearch,
                        title = "कोई विद्यार्थी उपलब्ध नहीं है",
                        description = "उपस्थिति दर्ज करने से पहले 'विद्यार्थी' टैब में कम से कम एक विद्यार्थी जोड़ें।"
                    )
                    return@Column
                }

                // 1. Student Selector Section
                FormStepCard(
                    stepNumber = "1",
                    title = "विद्यार्थी चुनें (Select Student)",
                    subtitle = "नाम, रोल नं. या कक्षा से विद्यार्थी चुनें"
                ) {
                    val stu = selectedStudent
                    Surface(
                        onClick = { showStudentPicker = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("attendance_form_student_selector")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = stu?.name?.trim()?.take(1)?.uppercase() ?: "?",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stu?.name ?: "विद्यार्थी चुनने के लिए टैप करें",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (stu != null) {
                                    Text(
                                        text = "कक्षा ${stu.className}-${stu.section} • रोल नं. ${stu.rollNo.ifBlank { "-" }}" +
                                            if (stu.fatherName.isNotBlank()) " • पिता: ${stu.fatherName}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.ExpandMore,
                                contentDescription = "विद्यार्थी सूची खोलें",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // 2. Date Picker Section
                FormStepCard(
                    stepNumber = "2",
                    title = "दिनांक चुनें (Pick Date)",
                    subtitle = "कैलेंडर से दिनांक चुनें या त्वरित विकल्प उपयोग करें"
                ) {
                    Surface(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("attendance_form_date_picker")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "दिनांक चुनें",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = formatReadableDate(selectedDateIso),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "ISO: $selectedDateIso",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "बदलें",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedDateIso == todayIso,
                            onClick = { selectedDateIso = todayIso },
                            label = { Text("आज (Today)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Today,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("attendance_form_date_today")
                        )
                        FilterChip(
                            selected = selectedDateIso == yesterdayIso,
                            onClick = { selectedDateIso = yesterdayIso },
                            label = { Text("कल (Yesterday)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("attendance_form_date_yesterday")
                        )
                    }

                    AnimatedVisibility(visible = existingStatusForSelection != null) {
                        existingStatusForSelection?.let { savedStatus ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "इस दिनांक की उपस्थिति पहले से दर्ज है: ${savedStatus.hindiLabel} (${savedStatus.name})। सेव करने पर यह अपडेट हो जाएगी।",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Attendance Status Section (Present / Absent / Leave)
                FormStepCard(
                    stepNumber = "3",
                    title = "उपस्थिति स्थिति (Attendance Status)",
                    subtitle = "विद्यार्थी की आज की उपस्थिति चुनें"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusOptionCard(
                            label = "उपस्थित",
                            subLabel = "Present",
                            icon = Icons.Default.CheckCircle,
                            selected = selectedStatus == AttendanceStatus.PRESENT,
                            selectedContainer = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedContent = MaterialTheme.colorScheme.onTertiaryContainer,
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            enabled = canMark,
                            onClick = { selectedStatus = AttendanceStatus.PRESENT },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("attendance_form_status_present")
                        )
                        StatusOptionCard(
                            label = "अनुपस्थित",
                            subLabel = "Absent",
                            icon = Icons.Default.Cancel,
                            selected = selectedStatus == AttendanceStatus.ABSENT,
                            selectedContainer = MaterialTheme.colorScheme.errorContainer,
                            selectedContent = MaterialTheme.colorScheme.onErrorContainer,
                            accentColor = MaterialTheme.colorScheme.error,
                            enabled = canMark,
                            onClick = { selectedStatus = AttendanceStatus.ABSENT },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("attendance_form_status_absent")
                        )
                    }

                    StatusOptionCard(
                        label = "अवकाश (Leave)",
                        subLabel = "स्वीकृत छुट्टी / Approved Leave",
                        icon = Icons.Default.EventBusy,
                        selected = selectedStatus == AttendanceStatus.LEAVE,
                        selectedContainer = MaterialTheme.colorScheme.secondaryContainer,
                        selectedContent = MaterialTheme.colorScheme.onSecondaryContainer,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        enabled = canMark,
                        onClick = { selectedStatus = AttendanceStatus.LEAVE },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("attendance_form_status_leave")
                    )
                }

                // 4. Summary & Submit Actions
                val currentStudent = selectedStudent
                if (currentStudent != null) {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "सारांश (Summary)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${currentStudent.name} (कक्षा ${currentStudent.className}-${currentStudent.section}) • ${formatReadableDate(selectedDateIso)} • ${selectedStatus.hindiLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val stu = selectedStudent
                        if (stu == null) {
                            onShowMessage("कृपया पहले एक विद्यार्थी चुनें।")
                        } else {
                            onSaveSingleAttendance(stu, selectedDateIso, selectedStatus, false) {}
                        }
                    },
                    enabled = canMark && !isBusy && selectedStudent != null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("attendance_form_save_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Firestore में सेव हो रहा है...")
                    } else {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Firestore में उपस्थिति सेव करें",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        val stu = selectedStudent
                        if (stu == null) {
                            onShowMessage("कृपया पहले एक विद्यार्थी चुनें।")
                        } else {
                            onSaveSingleAttendance(stu, selectedDateIso, selectedStatus, true) {
                                val nextIndex = (students.indexOfFirst { it.id == stu.id } + 1)
                                    .takeIf { it in students.indices } ?: 0
                                selectedStudent = students.getOrNull(nextIndex)
                                selectedStatus = AttendanceStatus.PRESENT
                            }
                        }
                    },
                    enabled = canMark && !isBusy && selectedStudent != null && students.size > 1,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("attendance_form_save_another_button")
                ) {
                    Text(
                        text = "सेव करें व अगला विद्यार्थी दर्ज करें",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun FormStepCard(
    stepNumber: String,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stepNumber,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun StatusOptionCard(
    label: String,
    subLabel: String,
    icon: ImageVector,
    selected: Boolean,
    selectedContainer: Color,
    selectedContent: Color,
    accentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) selectedContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        modifier = modifier.heightIn(min = 64.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) selectedContent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) selectedContent.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StudentPickerDialog(
    students: List<Student>,
    selectedStudentId: String?,
    onDismiss: () -> Unit,
    onStudentSelected: (Student) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var classFilter by remember { mutableStateOf("ALL") }

    val availableClasses = remember(students) {
        listOf("ALL") + students.map { it.className }.distinct()
            .sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it }))
    }

    val filtered = remember(students, query, classFilter) {
        val q = query.trim().lowercase()
        students.filter { stu ->
            val classOk = classFilter == "ALL" || stu.className.equals(classFilter, ignoreCase = true)
            val textOk = q.isEmpty() ||
                stu.name.lowercase().contains(q) ||
                stu.rollNo.lowercase().contains(q) ||
                stu.fatherName.lowercase().contains(q) ||
                "${stu.className}-${stu.section}".lowercase().contains(q)
            classOk && textOk
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "विद्यार्थी चुनें (${filtered.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "बंद करें")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("नाम, रोल नं. या कक्षा लिखें...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotBlank()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_picker_search_input")
                )

                if (availableClasses.size > 2) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = classFilter == cls,
                                onClick = { classFilter = cls },
                                label = { Text(if (cls == "ALL") "सभी कक्षा" else "कक्षा $cls") }
                            )
                        }
                    }
                }

                HorizontalDivider()

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "खोज के अनुसार कोई विद्यार्थी नहीं मिला।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.id }) { stu ->
                            val isSelected = stu.id == selectedStudentId
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onStudentSelected(stu) }
                                    .testTag("picker_student_${stu.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stu.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "कक्षा ${stu.className}-${stu.section} • रोल ${stu.rollNo.ifBlank { "-" }}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "चयनित",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatIsoDateUtc(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date(millis))
}

private fun parseIsoDateToUtcMillis(dateIso: String): Long {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return runCatching { sdf.parse(dateIso)?.time }.getOrNull() ?: System.currentTimeMillis()
}

private fun formatReadableDate(dateIso: String): String {
    val input = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val output = SimpleDateFormat("dd MMM yyyy (EEE)", Locale.getDefault())
    return runCatching {
        val parsed = input.parse(dateIso)
        if (parsed != null) output.format(parsed) else dateIso
    }.getOrDefault(dateIso)
}

@Preview(showBackground = true)
@Composable
private fun RecordStudentAttendanceScreenPreview() {
    SandipaniSchoolTheme {
        RecordStudentAttendanceScreen(
            students = listOf(
                Student(
                    id = "stu_1",
                    name = "आरव शर्मा",
                    fatherName = "राजेश शर्मा",
                    rollNo = "12",
                    className = "8",
                    section = "A"
                ),
                Student(
                    id = "stu_2",
                    name = "प्रिया वर्मा",
                    fatherName = "सुरेश वर्मा",
                    rollNo = "15",
                    className = "8",
                    section = "A"
                )
            ),
            attendanceRecords = emptyList(),
            initialDateIso = "2026-11-21",
            permissions = EffectivePermissions.from(SchoolSettings(), actingAsPrincipal = true),
            isBusy = false,
            snackbarHostState = remember { SnackbarHostState() },
            onBack = {},
            onSaveSingleAttendance = { _, _, _, _, _ -> },
            onShowMessage = {}
        )
    }
}
