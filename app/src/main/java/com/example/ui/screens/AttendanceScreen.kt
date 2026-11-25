package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_CLASSES
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.Student
import com.example.data.model.TransportAttendanceRecord
import com.example.data.repository.BusAttendanceCrossCheckHelper
import com.example.ui.components.AttendanceClassSummaryCard
import com.example.ui.components.BusCrossCheckBannerCard
import com.example.ui.components.DateSelectorBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PermissionLockedBanner
import com.example.ui.components.StudentAttendanceRow
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.ui.viewmodel.SchoolViewModel

private enum class AttendanceStatusFilter(val label: String) {
    ALL("सभी"),
    PRESENT("उपस्थित"),
    ABSENT("अनुपस्थित"),
    LEAVE("अवकाश")
}

/**
 * Daily attendance marking screen for teachers and the principal.
 * Lists students for the selected date, class, and section with one-tap Present/Absent toggling,
 * explicit P/A/L controls, live attendance summary, quick search/status filters, and a sticky
 * Submit button that saves the register to Cloud Firestore.
 */
@Composable
fun AttendanceScreen(
    dateIso: String,
    initialClass: String?,
    initialSection: String?,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    permissions: EffectivePermissions,
    isBusy: Boolean,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onTodayClick: () -> Unit,
    onSaveAttendance: (className: String, section: String, entries: Map<String, AttendanceStatus>) -> Unit,
    onExportPdf: () -> Unit,
    onOpenSingleAttendanceForm: () -> Unit = {},
    classWhatsAppGroups: Map<String, String> = emptyMap(),
    onOpenClassWhatsAppGroup: (className: String, section: String, summaryMessage: String) -> Unit = { _, _, _ -> },
    transportRecords: List<TransportAttendanceRecord> = emptyList(),
    modifier: Modifier = Modifier
) {
    val availableClasses = remember(students) {
        val fromStudents = students.map { it.className }.distinct()
            .sortedWith(compareBy({ it.toIntOrNull() ?: 99 }, { it }))
        if (fromStudents.isNotEmpty()) fromStudents else SCHOOL_CLASSES
    }

    var selectedClass by remember(initialClass, availableClasses) {
        mutableStateOf(
            initialClass?.takeIf { it.isNotBlank() }
                ?: availableClasses.firstOrNull()
                ?: "1"
        )
    }
    var selectedSection by remember(initialSection) {
        mutableStateOf(initialSection?.takeIf { it.isNotBlank() } ?: "A")
    }
    var quickSearch by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(AttendanceStatusFilter.ALL) }

    LaunchedEffect(initialClass, initialSection) {
        if (!initialClass.isNullOrBlank()) selectedClass = initialClass
        if (!initialSection.isNullOrBlank()) selectedSection = initialSection
    }

    val classStudents = remember(students, selectedClass, selectedSection) {
        students.filter {
            it.className.equals(selectedClass, ignoreCase = true) &&
                it.section.equals(selectedSection, ignoreCase = true)
        }
    }

    val existingRecord = remember(attendanceRecords, dateIso, selectedClass, selectedSection) {
        attendanceRecords.firstOrNull {
            it.dateIso == dateIso &&
                it.className.equals(selectedClass, ignoreCase = true) &&
                it.section.equals(selectedSection, ignoreCase = true)
        }
    }

    val statusMap = remember { mutableStateMapOf<String, AttendanceStatus>() }

    // Pre-compute raw bus badges for this date & class (independent of current teacher switches)
    val initialBusBadges = remember(dateIso, classStudents, transportRecords) {
        BusAttendanceCrossCheckHelper.buildClassCrossCheck(
            dateIso = dateIso,
            classStudents = classStudents,
            transportRecords = transportRecords,
            currentClassStatuses = emptyMap()
        ).studentBadges
    }

    LaunchedEffect(dateIso, selectedClass, selectedSection, classStudents, existingRecord, initialBusBadges) {
        statusMap.clear()
        classStudents.forEach { student ->
            val saved = existingRecord?.entries?.get(student.id)
            statusMap[student.id] = when {
                saved != null -> AttendanceStatus.safeValueOf(saved)
                initialBusBadges[student.id] != null -> initialBusBadges[student.id]!!.suggestedClassStatus
                else -> AttendanceStatus.PRESENT
            }
        }
    }

    // Live cross-check summary reacting immediately when teacher toggles any student switch
    val busCrossCheck by remember(dateIso, classStudents, transportRecords) {
        derivedStateOf {
            BusAttendanceCrossCheckHelper.buildClassCrossCheck(
                dateIso = dateIso,
                classStudents = classStudents,
                transportRecords = transportRecords,
                currentClassStatuses = statusMap.toMap()
            )
        }
    }

    val presentCount by remember { derivedStateOf { statusMap.values.count { it == AttendanceStatus.PRESENT } } }
    val absentCount by remember { derivedStateOf { statusMap.values.count { it == AttendanceStatus.ABSENT } } }
    val leaveCount by remember { derivedStateOf { statusMap.values.count { it == AttendanceStatus.LEAVE } } }
    val totalCount = classStudents.size

    val hasUnsavedChanges by remember(existingRecord, classStudents) {
        derivedStateOf {
            if (classStudents.isEmpty()) false
            else if (existingRecord == null) true
            else classStudents.any { stu ->
                val saved = existingRecord.entries[stu.id]?.let { AttendanceStatus.safeValueOf(it) }
                val current = statusMap[stu.id] ?: AttendanceStatus.PRESENT
                saved != current
            }
        }
    }

    val visibleStudents by remember(classStudents, quickSearch, statusFilter) {
        derivedStateOf {
            val q = quickSearch.trim().lowercase()
            classStudents.filter { student ->
                val st = statusMap[student.id] ?: AttendanceStatus.PRESENT
                val statusOk = when (statusFilter) {
                    AttendanceStatusFilter.ALL -> true
                    AttendanceStatusFilter.PRESENT -> st == AttendanceStatus.PRESENT
                    AttendanceStatusFilter.ABSENT -> st == AttendanceStatus.ABSENT
                    AttendanceStatusFilter.LEAVE -> st == AttendanceStatus.LEAVE
                }
                val textOk = q.isEmpty() ||
                    student.name.lowercase().contains(q) ||
                    student.rollNo.lowercase().contains(q) ||
                    student.fatherName.lowercase().contains(q)
                statusOk && textOk
            }
        }
    }

    val canMark = permissions.canMarkAttendance || permissions.actingAsPrincipal

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DateSelectorBar(
                    dateIso = dateIso,
                    isToday = dateIso == SchoolViewModel.todayIso(),
                    onPrevDay = onPrevDay,
                    onNextDay = onNextDay,
                    onTodayClick = onTodayClick
                )
            }

            if (canMark || permissions.canSendWhatsApp || classWhatsAppGroups["$selectedClass-$selectedSection"]?.isNotBlank() == true) {
                item {
                    val classKey = "$selectedClass-$selectedSection"
                    val hasGroupLink = !classWhatsAppGroups[classKey].isNullOrBlank()
                    val attendanceSummaryText = remember(dateIso, selectedClass, selectedSection, totalCount, presentCount, absentCount, leaveCount) {
                        "📋 दैनिक उपस्थिति रिपोर्ट ($dateIso)\n" +
                            "कक्षा $selectedClass-$selectedSection\n" +
                            "कुल विद्यार्थी: $totalCount\n" +
                            "✅ उपस्थित: $presentCount | ❌ अनुपस्थित: $absentCount | 🟡 अवकाश: $leaveCount\n" +
                            "— सरदार वल्लभभाई पटेल सांदीपनि विद्यालय शाजापुर"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canMark) {
                            OutlinedButton(
                                onClick = onOpenSingleAttendanceForm,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_single_attendance_form_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EditCalendar,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "एकल फॉर्म",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                onOpenClassWhatsAppGroup(selectedClass, selectedSection, attendanceSummaryText)
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("attendance_whatsapp_group_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (hasGroupLink) "WhatsApp ग्रुप शेयर" else "ग्रुप लिंक जोड़ें",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            if (!canMark) {
                item {
                    PermissionLockedBanner("प्रिंसिपल द्वारा शिक्षकों के लिए उपस्थिति दर्ज करने का विकल्प बंद किया गया है।")
                }
            }

            // Class Picker Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "कक्षा चुनें (Class)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableClasses) { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = {
                                    selectedClass = cls
                                    quickSearch = ""
                                    statusFilter = AttendanceStatusFilter.ALL
                                },
                                label = { Text("कक्षा $cls") },
                                modifier = Modifier.testTag("attendance_class_$cls")
                            )
                        }
                    }
                }
            }

            // Section Picker Row
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SCHOOL_SECTIONS) { sec ->
                        FilterChip(
                            selected = selectedSection == sec,
                            onClick = {
                                selectedSection = sec
                                quickSearch = ""
                                statusFilter = AttendanceStatusFilter.ALL
                            },
                            label = { Text("सेक्शन $sec") },
                            modifier = Modifier.testTag("attendance_section_$sec")
                        )
                    }
                }
            }

            // Live Attendance Summary & Mark-All Controls
            item {
                AttendanceClassSummaryCard(
                    className = selectedClass,
                    section = selectedSection,
                    existingRecord = existingRecord,
                    actingAsPrincipal = permissions.actingAsPrincipal,
                    canExportReports = permissions.canExportReports,
                    canMark = canMark,
                    totalCount = totalCount,
                    presentCount = presentCount,
                    absentCount = absentCount,
                    leaveCount = leaveCount,
                    onMarkAllPresent = {
                        classStudents.forEach { statusMap[it.id] = AttendanceStatus.PRESENT }
                    },
                    onMarkAllAbsent = {
                        classStudents.forEach { statusMap[it.id] = AttendanceStatus.ABSENT }
                    },
                    onExportPdf = onExportPdf
                )
            }

            if (busCrossCheck.hasBusAttendance) {
                item {
                    BusCrossCheckBannerCard(
                        summary = busCrossCheck,
                        canMark = canMark,
                        onSyncWithBus = {
                            busCrossCheck.studentBadges.forEach { (studentId, badge) ->
                                statusMap[studentId] = badge.suggestedClassStatus
                            }
                        }
                    )
                }
            }

            // Quick Search & Status Filter (when class has students)
            if (classStudents.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = quickSearch,
                            onValueChange = { quickSearch = it },
                            placeholder = { Text("रोल नं. या नाम से विद्यार्थी खोजें (टैप कर P/A बदलें)...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "खोजें") },
                            trailingIcon = {
                                if (quickSearch.isNotBlank()) {
                                    IconButton(onClick = { quickSearch = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "साफ़ करें")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("attendance_student_search")
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AttendanceStatusFilter.entries) { filter ->
                                val count = when (filter) {
                                    AttendanceStatusFilter.ALL -> totalCount
                                    AttendanceStatusFilter.PRESENT -> presentCount
                                    AttendanceStatusFilter.ABSENT -> absentCount
                                    AttendanceStatusFilter.LEAVE -> leaveCount
                                }
                                FilterChip(
                                    selected = statusFilter == filter,
                                    onClick = { statusFilter = filter },
                                    label = { Text("${filter.label} ($count)") },
                                    modifier = Modifier.testTag("att_filter_${filter.name}")
                                )
                            }
                        }
                    }
                }
            }

            if (classStudents.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Groups,
                        title = "कक्षा $selectedClass-$selectedSection में कोई विद्यार्थी नहीं",
                        description = "इस कक्षा और सेक्शन के विद्यार्थी जोड़ने के लिए 'विद्यार्थी' टैब में जाएं।"
                    )
                }
            } else if (visibleStudents.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Search,
                        title = "इस फ़िल्टर में कोई विद्यार्थी नहीं मिला",
                        description = "सभी विद्यार्थियों को देखने के लिए खोज या स्थिति फ़िल्टर बदलें।"
                    )
                }
            } else {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "विद्यार्थी उपस्थिति सूची (${visibleStudents.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Switch ON = Present (उपस्थित) • OFF = Absent (अनुपस्थित)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "L  |  P / A",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(visibleStudents, key = { it.id }) { student ->
                    val currentStatus = statusMap[student.id] ?: AttendanceStatus.PRESENT
                    StudentAttendanceRow(
                        student = student,
                        status = currentStatus,
                        enabled = canMark,
                        onStatusSelected = { statusMap[student.id] = it },
                        busBadge = busCrossCheck.studentBadges[student.id]
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }

        // Sticky Submit Attendance Footer
        if (classStudents.isNotEmpty() && canMark) {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "कुल $totalCount • P: $presentCount • A: $absentCount • L: $leaveCount",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (hasUnsavedChanges) {
                            Surface(
                                color = SaffronContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "सबमिट बाकी",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SaffronGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onSaveAttendance(selectedClass, selectedSection, statusMap.toMap())
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_attendance_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Firestore में सेव हो रहा है...")
                        } else {
                            Icon(Icons.Default.CloudUpload, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (existingRecord != null)
                                    "उपस्थिति अपडेट करें (Update Attendance)"
                                else
                                    "उपस्थिति सबमिट करें (Submit Attendance)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
