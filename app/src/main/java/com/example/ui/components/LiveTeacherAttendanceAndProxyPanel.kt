package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyTeacherAttendanceRecord
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherArrangement
import com.example.data.model.TeacherDailyAttendanceStatus
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.SaffronGold
import com.example.util.SandipaniMasterTimetableSeed
import com.example.util.TimetableAutoGenerator
import com.example.util.UnifiedTeacherRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RosterTeacherItem(
    val canonicalKey: String,
    val teacherUserId: String,
    val teacherAuthUid: String,
    val teacherName: String,
    val teacherEmail: String
)

data class FlaggedProxySlot(
    val entry: TimetableEntry,
    val absentRecord: DailyTeacherAttendanceRecord,
    val existingArrangement: TeacherArrangement?,
    val freeCandidates: List<Pair<RosterTeacherItem, Int>> // (Teacher, todayWorkload)
)

/**
 * Pure deterministic engine linking Live Teacher Attendance (`staff_daily_attendance`)
 * to the Fixed 6-Day Master Timetable for automatic absent-period flagging and 0-clash Proxy suggestions.
 */
object TeacherProxyAdvisor {

    fun buildUnifiedRoster(
        approvedTeachers: List<UnifiedTeacherRecord>,
        timetableEntries: List<TimetableEntry>
    ): List<RosterTeacherItem> {
        val byKey = linkedMapOf<String, RosterTeacherItem>()
        approvedTeachers.forEach { t ->
            val nameKey = t.fullName.trim().lowercase(Locale.ROOT)
            if (nameKey.isBlank()) return@forEach
            val key = t.canonicalKey.ifBlank { t.displayTeacherId.ifBlank { nameKey } }
            byKey[nameKey] = RosterTeacherItem(
                canonicalKey = key,
                teacherUserId = t.displayTeacherId.ifBlank { key },
                teacherAuthUid = t.authUid,
                teacherName = t.fullName.trim(),
                teacherEmail = t.normalizedEmail
            )
        }
        timetableEntries
            .filterNot { it.teacherUserId.equals(SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_CODE, ignoreCase = true) }
            .forEach { e ->
                val cleanName = e.teacherName.trim()
                val nameKey = cleanName.lowercase(Locale.ROOT)
                if (nameKey.isBlank() || nameKey in byKey) return@forEach
                val key = e.teacherUserId.trim().ifBlank { "TCH-${nameKey.hashCode()}" }
                byKey[nameKey] = RosterTeacherItem(
                    canonicalKey = key,
                    teacherUserId = key,
                    teacherAuthUid = e.teacherAuthUid.trim(),
                    teacherName = cleanName,
                    teacherEmail = ""
                )
            }
        return byKey.values.sortedBy { it.teacherName.lowercase(Locale.ROOT) }
    }

    fun matchesTeacher(
        entry: TimetableEntry,
        teacherKey: String,
        teacherUserId: String,
        teacherAuthUid: String,
        teacherName: String
    ): Boolean {
        if (teacherAuthUid.isNotBlank() && entry.teacherAuthUid.isNotBlank() &&
            entry.teacherAuthUid.equals(teacherAuthUid, ignoreCase = true)
        ) return true
        if (teacherUserId.isNotBlank() && entry.teacherUserId.isNotBlank() &&
            entry.teacherUserId.equals(teacherUserId, ignoreCase = true)
        ) return true
        if (teacherKey.isNotBlank() && entry.teacherUserId.equals(teacherKey, ignoreCase = true)) return true
        return teacherName.isNotBlank() && entry.teacherName.trim().equals(teacherName.trim(), ignoreCase = true)
    }

    fun computeFlaggedProxySlots(
        dateIso: String,
        dayOfWeek: SchoolDayOfWeek,
        roster: List<RosterTeacherItem>,
        todayTeacherAttendance: List<DailyTeacherAttendanceRecord>,
        timetableEntries: List<TimetableEntry>,
        arrangementsForDate: List<TeacherArrangement>,
        config: TimetableConfig
    ): List<FlaggedProxySlot> {
        val absentRecords = todayTeacherAttendance.filter { it.statusEnum.requiresProxy }
        if (absentRecords.isEmpty()) return emptyList()

        val dayEntries = timetableEntries.filter {
            it.dayEnum == dayOfWeek &&
                !(config.fixedSchoolWidePeriod > 0 && it.periodNumber == config.fixedSchoolWidePeriod &&
                    (it.teacherUserId == SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_CODE ||
                        it.subjectName.trim().equals(config.fixedSchoolWideLabel.trim(), ignoreCase = true)))
        }.ifEmpty {
            // Fallback to Monday if Fixed 6-Day mode has entries stored under master day
            if (config.fixedSixDayMode) {
                timetableEntries.filter {
                    it.dayEnum == SchoolDayOfWeek.MONDAY &&
                        !(config.fixedSchoolWidePeriod > 0 && it.periodNumber == config.fixedSchoolWidePeriod &&
                            it.teacherUserId == SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_CODE)
                }
            } else emptyList()
        }

        val absentNameSet = absentRecords.map { it.teacherName.trim().lowercase(Locale.ROOT) }.toSet()
        val absentIdSet = absentRecords.map { it.teacherUserId.trim().lowercase(Locale.ROOT) }.filter { it.isNotBlank() }.toSet()
        val activeArrangements = arrangementsForDate.filter { it.dateIso == dateIso }

        val flagged = mutableListOf<FlaggedProxySlot>()
        for (abs in absentRecords) {
            val teacherSlots = dayEntries
                .filter { matchesTeacher(it, abs.teacherKey, abs.teacherUserId, abs.teacherAuthUid, abs.teacherName) }
                .sortedBy { it.periodNumber }

            for (slot in teacherSlots) {
                val existingArr = activeArrangements.firstOrNull {
                    it.periodNumber == slot.periodNumber &&
                        it.className.trim().equals(slot.className.trim(), ignoreCase = true) &&
                        it.section.trim().ifBlank { "A" }.equals(slot.section.trim().ifBlank { "A" }, ignoreCase = true)
                }

                // Compute strictly Present & Free teachers in this exact period (0 clashes!)
                val freeCandidates = roster.mapNotNull { candidate ->
                    val cName = candidate.teacherName.trim().lowercase(Locale.ROOT)
                    val cId = candidate.teacherUserId.trim().lowercase(Locale.ROOT)
                    if (cName in absentNameSet || (cId.isNotBlank() && cId in absentIdSet)) return@mapNotNull null

                    val busyTeaching = dayEntries.any { e ->
                        e.periodNumber == slot.periodNumber &&
                            matchesTeacher(e, candidate.canonicalKey, candidate.teacherUserId, candidate.teacherAuthUid, candidate.teacherName)
                    }
                    if (busyTeaching) return@mapNotNull null

                    val busyProxy = activeArrangements.any { arr ->
                        arr.periodNumber == slot.periodNumber &&
                            (arr.substituteTeacherName.trim().equals(candidate.teacherName, ignoreCase = true) ||
                                (candidate.teacherUserId.isNotBlank() && arr.substituteTeacherUserId.equals(candidate.teacherUserId, ignoreCase = true)))
                    }
                    if (busyProxy) return@mapNotNull null

                    val dailyTeachingLoad = dayEntries.count { e ->
                        matchesTeacher(e, candidate.canonicalKey, candidate.teacherUserId, candidate.teacherAuthUid, candidate.teacherName)
                    }
                    val dailyProxyLoad = activeArrangements.count { arr ->
                        arr.substituteTeacherName.trim().equals(candidate.teacherName, ignoreCase = true)
                    }
                    candidate to (dailyTeachingLoad + dailyProxyLoad)
                }.sortedWith(compareBy<Pair<RosterTeacherItem, Int>> { it.second }.thenBy { it.first.teacherName })

                flagged += FlaggedProxySlot(
                    entry = slot,
                    absentRecord = abs,
                    existingArrangement = existingArr,
                    freeCandidates = freeCandidates
                )
            }
        }
        return flagged.sortedWith(compareBy<FlaggedProxySlot> { it.entry.periodNumber }.thenBy { it.entry.className }.thenBy { it.entry.section })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveTeacherAttendanceAndProxyPanel(
    dateIso: String,
    dayOfWeek: SchoolDayOfWeek,
    lastSyncMillis: Long,
    config: TimetableConfig,
    approvedTeachers: List<UnifiedTeacherRecord>,
    timetableEntries: List<TimetableEntry>,
    dailyTeacherAttendance: List<DailyTeacherAttendanceRecord>,
    teacherArrangements: List<TeacherArrangement>,
    isPrincipalOrAdmin: Boolean,
    isBusy: Boolean,
    onMarkTeacherStatus: (RosterTeacherItem, TeacherDailyAttendanceStatus) -> Unit,
    onMarkAllPresent: (List<RosterTeacherItem>) -> Unit,
    onAssignProxy: (FlaggedProxySlot, RosterTeacherItem) -> Unit,
    onDeleteProxy: (TeacherArrangement) -> Unit,
    onPrintArrangementSlip: (List<DailyTeacherAttendanceRecord>, List<TeacherArrangement>) -> Unit,
    modifier: Modifier = Modifier
) {
    val roster = remember(approvedTeachers, timetableEntries) {
        TeacherProxyAdvisor.buildUnifiedRoster(approvedTeachers, timetableEntries)
    }
    val todayAttendance = remember(dailyTeacherAttendance, dateIso) {
        dailyTeacherAttendance.filter { it.dateIso == dateIso }
    }
    val todayAttendanceMap = remember(todayAttendance) {
        todayAttendance.associateBy { it.teacherName.trim().lowercase(Locale.ROOT) }
    }
    val todayArrangements = remember(teacherArrangements, dateIso) {
        teacherArrangements.filter { it.dateIso == dateIso }
    }
    val flaggedSlots = remember(dateIso, dayOfWeek, roster, todayAttendance, timetableEntries, todayArrangements, config) {
        TeacherProxyAdvisor.computeFlaggedProxySlots(
            dateIso = dateIso,
            dayOfWeek = dayOfWeek,
            roster = roster,
            todayTeacherAttendance = todayAttendance,
            timetableEntries = timetableEntries,
            arrangementsForDate = todayArrangements,
            config = config
        )
    }

    val presentCount = remember(roster, todayAttendanceMap) {
        roster.count {
            val rec = todayAttendanceMap[it.teacherName.trim().lowercase(Locale.ROOT)]
            rec == null || rec.statusEnum == TeacherDailyAttendanceStatus.PRESENT || rec.statusEnum == TeacherDailyAttendanceStatus.LATE
        }
    }
    val absentOrLeaveRecords = remember(todayAttendance) {
        todayAttendance.filter { it.statusEnum.requiresProxy }
    }
    val pendingProxyCount = remember(flaggedSlots) {
        flaggedSlots.count { it.existingArrangement == null }
    }
    val lastUpdatedText = remember(lastSyncMillis) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(lastSyncMillis))
    }

    var searchQuery by remember { mutableStateOf("") }
    val filteredRoster = remember(roster, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) roster else roster.filter {
            it.teacherName.lowercase(Locale.ROOT).contains(q) ||
                it.teacherUserId.lowercase(Locale.ROOT).contains(q)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Sync Header & KPI Summary
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "लाइव शिक्षक उपस्थिति एवं प्रॉक्सी अरेंजमेंट",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "दिनांक: $dateIso (${dayOfWeek.hindiLabel}) • 0-Clash ऑटो प्रॉक्सी इंजन",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = EmeraldPresent.copy(alpha = 0.14f),
                        modifier = Modifier.testTag("teacher_attendance_last_updated_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Live $lastUpdatedText",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPresent
                            )
                        }
                    }
                }

                // KPI Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProxyKpiPill("कुल शिक्षक", roster.size.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    ProxyKpiPill("उपस्थित", presentCount.toString(), EmeraldPresent, Modifier.weight(1f))
                    ProxyKpiPill("अनुपस्थित", absentOrLeaveRecords.size.toString(), CrimsonAbsent, Modifier.weight(1f))
                    ProxyKpiPill(
                        "शेष प्रॉक्सी",
                        pendingProxyCount.toString(),
                        if (pendingProxyCount > 0) SaffronGold else EmeraldPresent,
                        Modifier.weight(1f)
                    )
                }

                // Action Row: Mark All Present + Print Daily Arrangement Slip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isPrincipalOrAdmin) {
                        Button(
                            onClick = { onMarkAllPresent(roster) },
                            enabled = !isBusy && roster.isNotEmpty(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mark_all_teachers_present_button")
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("सभी उपस्थित (All Present)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = { onPrintArrangementSlip(absentOrLeaveRecords, todayArrangements) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("print_daily_arrangement_slip_button")
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("अरेंजमेंट स्लिप (PDF)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 2. Auto-Flagged Absent Teacher Periods & 1-Click Proxy Assignment
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flagged_proxy_periods_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (pendingProxyCount > 0) CrimsonAbsent.copy(alpha = 0.06f) else EmeraldPresent.copy(alpha = 0.06f)
            ),
            border = BorderStroke(
                1.dp,
                if (pendingProxyCount > 0) CrimsonAbsent.copy(alpha = 0.35f) else EmeraldPresent.copy(alpha = 0.35f)
            )
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (pendingProxyCount > 0) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (pendingProxyCount > 0) CrimsonAbsent else EmeraldPresent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (flaggedSlots.isEmpty()) {
                            "आज कोई भी पीरियड प्रॉक्सी हेतु लंबित नहीं है"
                        } else {
                            "प्रॉक्सी आवश्यक पीरियड (${flaggedSlots.size} चिह्नित • $pendingProxyCount शेष)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (flaggedSlots.isEmpty()) {
                    Text(
                        text = "नीचे किसी भी शिक्षक को 'Absent / On Leave / Half-Day' चिह्नित करते ही उनके आज के सभी पीरियड यहाँ स्वतः दिखेंगे और 0-Clash फ्री शिक्षक सुझाए जाएंगे।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    flaggedSlots.forEach { slot ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (slot.existingArrangement != null) EmeraldPresent.copy(alpha = 0.45f)
                                else CrimsonAbsent.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "P${slot.entry.periodNumber} (${slot.entry.startTime}-${slot.entry.endTime}) • कक्षा ${slot.entry.className}${slot.entry.section} • ${slot.entry.subjectName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "अनुपस्थित: ${slot.absentRecord.teacherName} (${slot.absentRecord.statusEnum.hindiLabel})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CrimsonAbsent
                                        )
                                    }
                                    if (slot.existingArrangement != null && isPrincipalOrAdmin) {
                                        IconButton(onClick = { onDeleteProxy(slot.existingArrangement) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "प्रॉक्सी हटाएँ", tint = CrimsonAbsent)
                                        }
                                    }
                                }

                                if (slot.existingArrangement != null) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = EmeraldPresent.copy(alpha = 0.14f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = "प्रॉक्सी नियुक्त: ${slot.existingArrangement.substituteTeacherName}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldPresent
                                            )
                                        }
                                    }
                                } else if (isPrincipalOrAdmin) {
                                    Text(
                                        text = "उपस्थित व फ्री शिक्षक चुनें (सबसे कम कार्यभार पहले, 0 टकराव):",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (slot.freeCandidates.isEmpty()) {
                                        Text(
                                            text = "इस पीरियड में कोई फ्री शिक्षक उपलब्ध नहीं है।",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CrimsonAbsent
                                        )
                                    } else {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            slot.freeCandidates.take(6).forEach { (cand, load) ->
                                                FilterChip(
                                                    selected = false,
                                                    onClick = { onAssignProxy(slot, cand) },
                                                    label = {
                                                        Text(
                                                            text = "${cand.teacherName} ($load P)",
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(15.dp))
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
            }
        }

        // 3. Daily Teacher Attendance Marking List
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "दैनिक शिक्षक उपस्थिति पंजिका (${roster.size} शिक्षक)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("शिक्षक का नाम या ID खोजें...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider()

                filteredRoster.forEach { teacher ->
                    val currentRecord = todayAttendanceMap[teacher.teacherName.trim().lowercase(Locale.ROOT)]
                    val currentStatus = currentRecord?.statusEnum ?: TeacherDailyAttendanceStatus.PRESENT

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = teacher.teacherName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = teacher.teacherUserId,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = statusColor(currentStatus).copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${currentStatus.englishLabel} • ${currentStatus.hindiLabel}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor(currentStatus)
                                )
                            }
                        }
                        if (isPrincipalOrAdmin) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TeacherDailyAttendanceStatus.entries.forEach { st ->
                                    val selected = currentStatus == st
                                    val tint = statusColor(st)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onMarkTeacherStatus(teacher, st) },
                                        enabled = !isBusy,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = tint.copy(alpha = 0.18f),
                                            selectedLabelColor = tint
                                        ),
                                        label = { Text(st.englishLabel) }
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

private fun statusColor(status: TeacherDailyAttendanceStatus): Color = when (status) {
    TeacherDailyAttendanceStatus.PRESENT -> EmeraldPresent
    TeacherDailyAttendanceStatus.ABSENT -> CrimsonAbsent
    TeacherDailyAttendanceStatus.ON_LEAVE -> Color(0xFFD97706)
    TeacherDailyAttendanceStatus.LATE -> Color(0xFF0284C7)
    TeacherDailyAttendanceStatus.HALF_DAY -> Color(0xFF9333EA)
}

@Composable
private fun ProxyKpiPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent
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
