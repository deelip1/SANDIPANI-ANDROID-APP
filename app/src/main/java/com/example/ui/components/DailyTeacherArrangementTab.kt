package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.NotificationExpiryPreset
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherArrangement
import com.example.data.model.TimetableEntry
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.CrimsonAbsentContainer
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.EmeraldPresentContainer
import com.example.ui.theme.OnEmeraldPresentContainer
import com.example.ui.theme.OnSaffronContainer
import com.example.ui.theme.SaffronContainer
import com.example.ui.theme.SaffronGold
import com.example.util.AbsentTeacherPeriodItem
import com.example.util.FreeTeacherCandidate
import com.example.util.TimetableArrangementEngine
import com.example.util.UnifiedTeacherRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private fun shiftIsoDate(dateIso: String, deltaDays: Int): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val parsed = runCatching { fmt.parse(dateIso.trim()) }.getOrNull()
    val cal = Calendar.getInstance()
    if (parsed != null) cal.time = parsed
    cal.add(Calendar.DAY_OF_MONTH, deltaDays)
    return fmt.format(cal.time)
}

/**
 * Daily Teacher Arrangement Console (दैनिक शिक्षक अरेंजमेंट व्यवस्था):
 * - Admin selects date & marks any absent teacher(s) for that day.
 * - Lists every period the absent teacher is scheduled to teach on that weekday.
 * - For each period, displays STRICTLY FREE TEACHERS ONLY (never busy in regular timetable,
 *   never already assigned another arrangement at that period on that date, never marked absent).
 * - Dispatches real-time notification with Admin-chosen expiry (Today / 24h / 3d / 7d / Infinite).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyTeacherArrangementTab(
    initialDateIso: String,
    approvedTeachers: List<UnifiedTeacherRecord>,
    timetableEntries: List<TimetableEntry>,
    arrangements: List<TeacherArrangement>,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    onSaveDailyArrangement: (
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        periodNumber: Int,
        startTime: String,
        endTime: String,
        className: String,
        section: String,
        subjectName: String,
        absentTeacher: UnifiedTeacherRecord,
        substituteTeacher: UnifiedTeacherRecord,
        reason: String,
        absentTeachersForDate: List<UnifiedTeacherRecord>,
        notificationExpiry: NotificationExpiryPreset,
        onDone: (Boolean, String) -> Unit
    ) -> Unit,
    onDeleteDailyArrangement: (TeacherArrangement) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDateIso by remember(initialDateIso) { mutableStateOf(initialDateIso) }
    val resolvedDay = remember(selectedDateIso) {
        TimetableArrangementEngine.dayOfWeekFromIsoDate(selectedDateIso)
    }

    var teacherSearch by remember { mutableStateOf("") }
    var absentTeacherKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeAbsentTeacherKey by remember { mutableStateOf<String?>(null) }

    // Picker dialog state for assigning a free teacher to a specific absent period
    var assigningPeriodContext by remember {
        mutableStateOf<Pair<UnifiedTeacherRecord, AbsentTeacherPeriodItem>?>(null)
    }
    var arrangementReason by remember { mutableStateOf("अवकाश / अनुपस्थिति") }
    var arrangementExpiry by remember { mutableStateOf(NotificationExpiryPreset.TODAY) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }

    val dateArrangements = remember(arrangements, selectedDateIso) {
        arrangements.filter {
            it.active && it.dateIso.equals(selectedDateIso.trim(), ignoreCase = true)
        }.sortedWith(compareBy<TeacherArrangement> { it.periodNumber }.thenBy { it.className })
    }

    val filteredTeachers = remember(approvedTeachers, teacherSearch) {
        val q = teacherSearch.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) approvedTeachers
        else approvedTeachers.filter { t ->
            t.fullName.lowercase(Locale.ROOT).contains(q) ||
                t.displayTeacherId.lowercase(Locale.ROOT).contains(q) ||
                t.normalizedEmail.contains(q)
        }
    }

    val absentTeachersList = remember(approvedTeachers, absentTeacherKeys) {
        approvedTeachers.filter { it.canonicalKey in absentTeacherKeys }
    }

    val focusedAbsentTeacher = remember(absentTeachersList, activeAbsentTeacherKey) {
        absentTeachersList.firstOrNull { it.canonicalKey == activeAbsentTeacherKey }
            ?: absentTeachersList.firstOrNull()
    }

    val absentPeriods = remember(focusedAbsentTeacher, selectedDateIso, resolvedDay, timetableEntries, dateArrangements) {
        val absent = focusedAbsentTeacher ?: return@remember emptyList()
        TimetableArrangementEngine.getAbsentTeacherPeriodsForDay(
            dateIso = selectedDateIso,
            dayOfWeek = resolvedDay,
            absentTeacher = absent,
            timetableEntries = timetableEntries,
            arrangementsForDate = dateArrangements
        )
    }

    // Free Teacher Picker Dialog (Strictly FREE teachers ONLY!)
    assigningPeriodContext?.let { (absentTeacher, periodItem) ->
        val slot = periodItem.regularEntry
        val freeCandidates = remember(
            selectedDateIso,
            resolvedDay,
            slot.periodNumber,
            approvedTeachers,
            timetableEntries,
            dateArrangements,
            absentTeachersList,
            periodItem.activeArrangement?.id
        ) {
            TimetableArrangementEngine.findFreeTeachersForSlot(
                dateIso = selectedDateIso,
                dayOfWeek = resolvedDay,
                periodNumber = slot.periodNumber,
                allApprovedTeachers = approvedTeachers,
                timetableEntries = timetableEntries,
                arrangementsForDate = dateArrangements,
                absentTeachersForDate = absentTeachersList,
                ignoreArrangementId = periodItem.activeArrangement?.id.orEmpty()
            )
        }
        var pickerSearch by remember { mutableStateOf("") }
        var pickedSubKey by remember(freeCandidates) {
            mutableStateOf(freeCandidates.firstOrNull()?.teacher?.canonicalKey.orEmpty())
        }
        val filteredFree = remember(freeCandidates, pickerSearch) {
            val q = pickerSearch.trim().lowercase(Locale.ROOT)
            if (q.isBlank()) freeCandidates
            else freeCandidates.filter {
                it.teacher.fullName.lowercase(Locale.ROOT).contains(q) ||
                    it.teacher.displayTeacherId.lowercase(Locale.ROOT).contains(q)
            }
        }
        val pickedCandidate = freeCandidates.firstOrNull { it.teacher.canonicalKey == pickedSubKey }

        AlertDialog(
            onDismissRequest = { assigningPeriodContext = null },
            title = {
                Column {
                    Text(
                        text = "खाली शिक्षक चुनें (Free Teachers Only)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "P${slot.periodNumber} (${slot.startTime}–${slot.endTime}) • कक्षा ${slot.classSectionKey} • ${slot.subjectName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "अनुपस्थित: ${absentTeacher.fullName} • ${freeCandidates.size} शिक्षक इस पीरियड में खाली (Free) हैं",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPresent,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = pickerSearch,
                        onValueChange = { pickerSearch = it },
                        placeholder = { Text("खाली शिक्षक खोजें...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (filteredFree.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonAbsentContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "इस पीरियड (P${slot.periodNumber}) में कोई भी खाली शिक्षक उपलब्ध नहीं है।",
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonAbsent,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filteredFree, key = { it.teacher.canonicalKey }) { cand: FreeTeacherCandidate ->
                                val selected = cand.teacher.canonicalKey == pickedSubKey
                                Surface(
                                    onClick = { pickedSubKey = cand.teacher.canonicalKey },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) EmeraldPresentContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) EmeraldPresent else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("free_teacher_option_${cand.teacher.displayTeacherId}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cand.teacher.fullName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${cand.teacher.displayTeacherId} • आज ${cand.totalPeriodsToday} पीरियड (${cand.freePeriodsToday} खाली)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = EmeraldPresent.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "FREE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldPresent,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = arrangementReason,
                        onValueChange = { arrangementReason = it },
                        label = { Text("कारण (Reason)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    NotificationExpirySelectorCard(
                        selectedPreset = arrangementExpiry,
                        onSelectPreset = { arrangementExpiry = it },
                        title = "अरेंजमेंट सूचना अवधि (Notification Expiry)"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sub = pickedCandidate?.teacher ?: return@Button
                        onSaveDailyArrangement(
                            selectedDateIso,
                            resolvedDay,
                            slot.periodNumber,
                            slot.startTime,
                            slot.endTime,
                            slot.className,
                            slot.section,
                            slot.subjectName,
                            absentTeacher,
                            sub,
                            arrangementReason.trim(),
                            absentTeachersList,
                            arrangementExpiry
                        ) { ok, msg ->
                            feedbackBanner = msg
                            if (ok) assigningPeriodContext = null
                        }
                    },
                    enabled = !isBusy && pickedCandidate != null,
                    modifier = Modifier.testTag("confirm_save_arrangement_button")
                ) {
                    Text("अरेंजमेंट सेव करें")
                }
            },
            dismissButton = {
                TextButton(onClick = { assigningPeriodContext = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("daily_teacher_arrangement_tab"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!feedbackBanner.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldPresentContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = feedbackBanner.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = OnEmeraldPresentContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // 1. Date & Day Picker Bar
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { selectedDateIso = shiftIsoDate(selectedDateIso, -1) },
                        modifier = Modifier.testTag("arrangement_prev_date")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "पिछला दिन")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "$selectedDateIso • ${resolvedDay.hindiLabel}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${dateArrangements.size} सक्रिय अरेंजमेंट • केवल खाली शिक्षक अनुमत",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(
                        onClick = { selectedDateIso = shiftIsoDate(selectedDateIso, 1) },
                        modifier = Modifier.testTag("arrangement_next_date")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "अगला दिन")
                    }
                }
            }
        }

        // 2. Mark Absent Teacher(s) for the Day (Admin/Principal)
        if (isPrincipalOrAdmin) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.EventBusy, contentDescription = null, tint = CrimsonAbsent)
                            Column {
                                Text(
                                    text = "1. अनुपस्थित शिक्षक चुनें (Select Absent Teachers)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "चयनित अनुपस्थित शिक्षक स्वतः खाली शिक्षकों की सूची से बाहर रखे जाएंगे",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = teacherSearch,
                            onValueChange = { teacherSearch = it },
                            placeholder = { Text("अनुपस्थित शिक्षक का नाम या ID खोजें...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("absent_teacher_search_input")
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filteredTeachers.take(30), key = { it.canonicalKey }) { teacher ->
                                val isAbsent = teacher.canonicalKey in absentTeacherKeys
                                FilterChip(
                                    selected = isAbsent,
                                    onClick = {
                                        if (isAbsent) {
                                            absentTeacherKeys = absentTeacherKeys - teacher.canonicalKey
                                            if (activeAbsentTeacherKey == teacher.canonicalKey) {
                                                activeAbsentTeacherKey = absentTeacherKeys.firstOrNull()
                                            }
                                        } else {
                                            absentTeacherKeys = absentTeacherKeys + teacher.canonicalKey
                                            activeAbsentTeacherKey = teacher.canonicalKey
                                        }
                                    },
                                    label = { Text("${teacher.fullName} (${teacher.displayTeacherId})") },
                                    modifier = Modifier.testTag("toggle_absent_teacher_${teacher.displayTeacherId}")
                                )
                            }
                        }

                        if (absentTeachersList.size > 1) {
                            HorizontalDivider()
                            Text(
                                text = "अरेंजमेंट हेतु अनुपस्थित शिक्षक चुनें:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                absentTeachersList.forEach { t ->
                                    FilterChip(
                                        selected = focusedAbsentTeacher?.canonicalKey == t.canonicalKey,
                                        onClick = { activeAbsentTeacherKey = t.canonicalKey },
                                        label = { Text(t.fullName) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Periods of the Focused Absent Teacher on Resolved Day
            if (focusedAbsentTeacher != null) {
                item {
                    Text(
                        text = "2. ${focusedAbsentTeacher.fullName} के ${resolvedDay.hindiLabel} के पीरियड (${absentPeriods.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (absentPeriods.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.CheckCircle,
                            title = "${resolvedDay.hindiLabel} को कोई नियमित पीरियड नहीं",
                            description = "${focusedAbsentTeacher.fullName} का ${resolvedDay.hindiLabel} को समय सारिणी में कोई पीरियड निर्धारित नहीं है।"
                        )
                    }
                } else {
                    items(absentPeriods, key = { it.regularEntry.id }) { item ->
                        val slot = item.regularEntry
                        val arr = item.activeArrangement
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (item.isArranged) EmeraldPresentContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (item.isArranged) EmeraldPresent else SaffronGold.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "P${slot.periodNumber} (${slot.startTime}–${slot.endTime}) • कक्षा ${slot.classSectionKey}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "विषय: ${slot.subjectName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (item.isArranged) EmeraldPresentContainer else SaffronContainer
                                    ) {
                                        Text(
                                            text = if (item.isArranged) "अरेंजमेंट पूर्ण" else "लंबित (Pending)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (item.isArranged) OnEmeraldPresentContainer else OnSaffronContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                if (arr != null) {
                                    Text(
                                        text = "वैकल्पिक शिक्षक: ${arr.substituteTeacherName} (${arr.substituteTeacherUserId})",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EmeraldPresent
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { assigningPeriodContext = focusedAbsentTeacher to item },
                                        enabled = !isBusy,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("assign_free_teacher_p${slot.periodNumber}")
                                    ) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (arr != null) "शिक्षक बदलें" else "खाली शिक्षक चुनें",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (arr != null) {
                                        OutlinedButton(
                                            onClick = { onDeleteDailyArrangement(arr) },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "हटाएं", tint = CrimsonAbsent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Active Arrangements for Selected Date (Visible to All Staff)
        item {
            Text(
                text = "सक्रिय दैनिक अरेंजमेंट सूची • $selectedDateIso (${dateArrangements.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (dateArrangements.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.SwapHoriz,
                    title = "दिनांक $selectedDateIso को कोई अरेंजमेंट नहीं",
                    description = if (isPrincipalOrAdmin) {
                        "ऊपर अनुपस्थित शिक्षक चुनकर किसी भी खाली (Free) शिक्षक को पीरियड अरेंजमेंट सौंपें।"
                    } else {
                        "आज के लिए कोई अरेंजमेंट पीरियड जारी नहीं किया गया है।"
                    }
                )
            }
        } else {
            items(dateArrangements, key = { it.id }) { arr ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("active_arrangement_card_${arr.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = SaffronContainer
                                ) {
                                    Text(
                                        text = "P${arr.periodNumber} • कक्षा ${arr.classSectionKey}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSaffronContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = arr.subjectName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "अरेंजमेंट शिक्षक: ${arr.substituteTeacherName} (${arr.substituteTeacherUserId})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldPresent
                            )
                            Text(
                                text = "${arr.absentTeacherName} के स्थान पर" +
                                    if (arr.reason.isNotBlank()) " • ${arr.reason}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isPrincipalOrAdmin) {
                            IconButton(
                                onClick = { onDeleteDailyArrangement(arr) },
                                enabled = !isBusy
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "अरेंजमेंट हटाएं", tint = CrimsonAbsent)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
