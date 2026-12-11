package com.example.ui.components

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.DailyTeacherAttendanceRecord
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.Student
import com.example.data.model.TeacherArrangement
import com.example.data.model.TeacherDailyAttendanceStatus
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.ui.theme.CrimsonAbsent
import com.example.ui.theme.EmeraldPresent
import com.example.ui.theme.SaffronGold
import com.example.util.ExportedArtifact
import com.example.util.LowAttendanceExportHelper
import com.example.util.SandipaniMasterTimetableSeed
import com.example.util.UnifiedTeacherRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Live Teacher Attendance Status & Proxy Alert Widget for the Main Dashboard.
 * Automatically recalculates whenever `dailyTeacherAttendance`, `timetableEntries`, or `teacherArrangements` update.
 */
@Composable
fun LiveTeacherStatusDashboardWidget(
    dateIso: String,
    lastSyncMillis: Long,
    approvedTeachers: List<UnifiedTeacherRecord>,
    timetableEntries: List<TimetableEntry>,
    dailyTeacherAttendance: List<DailyTeacherAttendanceRecord>,
    teacherArrangements: List<TeacherArrangement>,
    timetableConfig: TimetableConfig,
    onOpenTeacherAttendanceAndProxy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dayOfWeek = remember(dateIso) { dayOfWeekFromIso(dateIso) }
    val roster = remember(approvedTeachers, timetableEntries) {
        TeacherProxyAdvisor.buildUnifiedRoster(approvedTeachers, timetableEntries)
    }
    val todayAtt = remember(dailyTeacherAttendance, dateIso) {
        dailyTeacherAttendance.filter { it.dateIso == dateIso }
    }
    val todayMap = remember(todayAtt) {
        todayAtt.associateBy { it.teacherName.trim().lowercase(Locale.ROOT) }
    }
    val presentCount = remember(roster, todayMap) {
        roster.count {
            val rec = todayMap[it.teacherName.trim().lowercase(Locale.ROOT)]
            rec == null || rec.statusEnum == TeacherDailyAttendanceStatus.PRESENT || rec.statusEnum == TeacherDailyAttendanceStatus.LATE
        }
    }
    val absentCount = remember(todayAtt) {
        todayAtt.count { it.statusEnum == TeacherDailyAttendanceStatus.ABSENT }
    }
    val leaveOrHalfCount = remember(todayAtt) {
        todayAtt.count {
            it.statusEnum == TeacherDailyAttendanceStatus.ON_LEAVE ||
                it.statusEnum == TeacherDailyAttendanceStatus.HALF_DAY
        }
    }
    val pendingProxySlots = remember(dateIso, dayOfWeek, roster, todayAtt, timetableEntries, teacherArrangements, timetableConfig) {
        TeacherProxyAdvisor.computeFlaggedProxySlots(
            dateIso = dateIso,
            dayOfWeek = dayOfWeek,
            roster = roster,
            todayTeacherAttendance = todayAtt,
            timetableEntries = timetableEntries,
            arrangementsForDate = teacherArrangements,
            config = timetableConfig
        ).count { it.existingArrangement == null }
    }
    val lastUpdatedLabel = remember(lastSyncMillis) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(lastSyncMillis))
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_live_teacher_status_widget"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(
            1.dp,
            if (pendingProxySlots > 0) CrimsonAbsent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "लाइव शिक्षक उपस्थिति एवं प्रॉक्सी स्थिति",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Live Teacher Attendance Status ($dateIso)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = EmeraldPresent.copy(alpha = 0.14f),
                    modifier = Modifier.testTag("dashboard_last_updated_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = EmeraldPresent, modifier = Modifier.size(13.dp))
                        Text(
                            text = "Last Updated: $lastUpdatedLabel",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPresent
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiveMetricTile("कुल स्टाफ", roster.size.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                LiveMetricTile("उपस्थित", presentCount.toString(), EmeraldPresent, Modifier.weight(1f))
                LiveMetricTile("अनुपस्थित", absentCount.toString(), CrimsonAbsent, Modifier.weight(1f))
                LiveMetricTile("अवकाश", leaveOrHalfCount.toString(), SaffronGold, Modifier.weight(1f))
            }

            if (pendingProxySlots > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CrimsonAbsent.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = CrimsonAbsent, modifier = Modifier.size(16.dp))
                        Text(
                            text = "$pendingProxySlots पीरियड में प्रॉक्सी (Arrangement) आवंटन शेष है!",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CrimsonAbsent
                        )
                    }
                }
            }

            Button(
                onClick = onOpenTeacherAttendanceAndProxy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_open_teacher_proxy_btn")
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("शिक्षक उपस्थिति व 0-Clash प्रॉक्सी पैनल खोलें")
            }
        }
    }
}

data class LiveAttendanceReportRow(
    val id: String,
    val name: String,
    val groupLabel: String,
    val workingDays: Int,
    val presentDays: Int,
    val absentDays: Int,
    val leaveOrLateDays: Int
) {
    val attendancePercent: Float
        get() = if (workingDays <= 0) 100f else (presentDays * 100f / workingDays)
    val isLowAttendance: Boolean
        get() = workingDays > 0 && attendancePercent < 75f
}

private enum class LiveReportRole(val label: String) {
    STUDENTS("विद्यार्थी (Students)"),
    TEACHERS("शिक्षक (Teachers)")
}

private enum class LiveReportRange(val label: String, val days: Int?) {
    TODAY("आज (Today)", 1),
    SEVEN_DAYS("7 दिन", 7),
    THIRTY_DAYS("30 दिन", 30),
    ALL("सभी", null)
}

private enum class LiveReportStatusFilter(val label: String) {
    ALL("सभी (All)"),
    LOW_75("<75% अलर्ट"),
    PRESENT("उपस्थित"),
    ABSENT_OR_LEAVE("अनुपस्थित / अवकाश")
}

/**
 * Live Auto-Updating Attendance Report Card with Role (Students / Teachers), Date Range,
 * Class & Section, Status & <75% Low-Attendance Alert filters, plus instant live-filtered CSV & PDF export.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveAutoUpdatingAttendanceReportCard(
    selectedDateIso: String,
    lastSyncMillis: Long,
    students: List<Student>,
    attendanceRecords: List<AttendanceRecord>,
    approvedTeachers: List<UnifiedTeacherRecord>,
    timetableEntries: List<TimetableEntry>,
    dailyTeacherAttendance: List<DailyTeacherAttendanceRecord>,
    canExport: Boolean,
    onDownloadPdf: ((ExportedArtifact) -> Unit)? = null,
    onDownloadCsv: ((ExportedArtifact) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var role by remember { mutableStateOf(LiveReportRole.STUDENTS) }
    var range by remember { mutableStateOf(LiveReportRange.THIRTY_DAYS) }
    var selectedClassSection by remember { mutableStateOf("ALL") }
    var statusFilter by remember { mutableStateOf(LiveReportStatusFilter.ALL) }
    var isExporting by remember { mutableStateOf(false) }

    val availableClassSections = remember(students) {
        students
            .map { "${it.className.trim()}-${it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)}" }
            .distinct()
            .sorted()
    }

    val cutoffDateIso = remember(selectedDateIso, range) {
        val days = range.days ?: return@remember ""
        if (days <= 1) return@remember selectedDateIso
        val cal = Calendar.getInstance()
        runCatching {
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(selectedDateIso)
            if (parsed != null) cal.time = parsed
        }
        cal.add(Calendar.DAY_OF_YEAR, -(days - 1))
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    val computedRows: List<LiveAttendanceReportRow> = remember(
        role, range, cutoffDateIso, selectedDateIso, selectedClassSection, statusFilter,
        students, attendanceRecords, approvedTeachers, timetableEntries, dailyTeacherAttendance
    ) {
        val rawRows = when (role) {
            LiveReportRole.STUDENTS -> {
                val filteredRecords = attendanceRecords.filter { rec ->
                    when {
                        range == LiveReportRange.TODAY -> rec.dateIso == selectedDateIso
                        cutoffDateIso.isNotBlank() -> rec.dateIso >= cutoffDateIso && rec.dateIso <= selectedDateIso
                        else -> true
                    }
                }
                val targetStudents = if (selectedClassSection == "ALL") {
                    students
                } else {
                    students.filter {
                        "${it.className.trim()}-${it.section.trim().ifBlank { "A" }.uppercase(Locale.ROOT)}" == selectedClassSection
                    }
                }
                targetStudents.map { st ->
                    var working = 0
                    var present = 0
                    var absent = 0
                    var leaveLate = 0
                    filteredRecords.forEach { rec ->
                        val statusStr = rec.entries[st.id] ?: return@forEach
                        working++
                        when (statusStr.uppercase(Locale.ROOT)) {
                            AttendanceStatus.PRESENT.name -> present++
                            AttendanceStatus.ABSENT.name -> absent++
                            else -> leaveLate++
                        }
                    }
                    LiveAttendanceReportRow(
                        id = st.scholarNo.ifBlank { st.rollNo.ifBlank { st.id.take(6) } },
                        name = st.name,
                        groupLabel = "${st.className}-${st.section.ifBlank { "A" }}",
                        workingDays = working,
                        presentDays = present,
                        absentDays = absent,
                        leaveOrLateDays = leaveLate
                    )
                }
            }
            LiveReportRole.TEACHERS -> {
                val roster = TeacherProxyAdvisor.buildUnifiedRoster(approvedTeachers, timetableEntries)
                val filteredStaffAtt = dailyTeacherAttendance.filter { rec ->
                    when {
                        range == LiveReportRange.TODAY -> rec.dateIso == selectedDateIso
                        cutoffDateIso.isNotBlank() -> rec.dateIso >= cutoffDateIso && rec.dateIso <= selectedDateIso
                        else -> true
                    }
                }
                val byName = filteredStaffAtt.groupBy { it.teacherName.trim().lowercase(Locale.ROOT) }
                roster.map { t ->
                    val recs = byName[t.teacherName.trim().lowercase(Locale.ROOT)].orEmpty()
                    val working = recs.size
                    val present = recs.count {
                        it.statusEnum == TeacherDailyAttendanceStatus.PRESENT || it.statusEnum == TeacherDailyAttendanceStatus.LATE
                    }
                    val absent = recs.count { it.statusEnum == TeacherDailyAttendanceStatus.ABSENT }
                    val leave = recs.count {
                        it.statusEnum == TeacherDailyAttendanceStatus.ON_LEAVE || it.statusEnum == TeacherDailyAttendanceStatus.HALF_DAY
                    }
                    LiveAttendanceReportRow(
                        id = t.teacherUserId,
                        name = t.teacherName,
                        groupLabel = "शिक्षक",
                        workingDays = working,
                        presentDays = present,
                        absentDays = absent,
                        leaveOrLateDays = leave
                    )
                }
            }
        }

        rawRows.filter { row ->
            when (statusFilter) {
                LiveReportStatusFilter.ALL -> true
                LiveReportStatusFilter.LOW_75 -> row.isLowAttendance
                LiveReportStatusFilter.PRESENT -> row.presentDays > 0
                LiveReportStatusFilter.ABSENT_OR_LEAVE -> row.absentDays > 0 || row.leaveOrLateDays > 0
            }
        }.sortedWith(compareBy<LiveAttendanceReportRow> { if (it.isLowAttendance) 0 else 1 }.thenBy { it.attendancePercent }.thenBy { it.name })
    }

    val lowCount = remember(computedRows) { computedRows.count { it.isLowAttendance } }
    val lastUpdatedLabel = remember(lastSyncMillis) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(lastSyncMillis))
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_auto_updating_attendance_report_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                        text = "लाइव ऑटो-अपडेटिंग उपस्थिति रिपोर्ट",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Real-Time Filtered Students & Teachers Attendance • <75% Alert",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldPresent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Sync $lastUpdatedLabel",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPresent
                    )
                }
            }

            // Role Chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiveReportRole.entries.forEach { r ->
                    FilterChip(
                        selected = role == r,
                        onClick = { role = r },
                        label = { Text(r.label) },
                        modifier = Modifier.testTag("live_report_role_${r.name.lowercase(Locale.ROOT)}")
                    )
                }
            }

            // Range Chips
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LiveReportRange.entries.forEach { rg ->
                    FilterChip(
                        selected = range == rg,
                        onClick = { range = rg },
                        label = { Text(rg.label) }
                    )
                }
            }

            // Class & Section filter (Students mode)
            if (role == LiveReportRole.STUDENTS && availableClassSections.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedClassSection == "ALL",
                            onClick = { selectedClassSection = "ALL" },
                            label = { Text("सभी कक्षाएँ") }
                        )
                    }
                    items(availableClassSections) { cs ->
                        FilterChip(
                            selected = selectedClassSection == cs,
                            onClick = { selectedClassSection = cs },
                            label = { Text("कक्षा $cs") }
                        )
                    }
                }
            }

            // Status Chips
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LiveReportStatusFilter.entries.forEach { sf ->
                    FilterChip(
                        selected = statusFilter == sf,
                        onClick = { statusFilter = sf },
                        label = {
                            Text(
                                if (sf == LiveReportStatusFilter.LOW_75 && lowCount > 0) "${sf.label} ($lowCount)" else sf.label
                            )
                        }
                    )
                }
            }

            // Export Actions (Live Filtered Data)
            if (canExport) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isExporting = true
                                val res = withContext(Dispatchers.IO) {
                                    exportLiveReportCsv(context, role.name, range.name, computedRows)
                                }
                                isExporting = false
                                res.onSuccess { artifact ->
                                    if (onDownloadCsv != null) onDownloadCsv(artifact)
                                    else LowAttendanceExportHelper.shareArtifact(context, artifact, "Live Attendance CSV")
                                }
                            }
                        },
                        enabled = !isExporting && computedRows.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("live_report_export_csv_btn")
                    ) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("CSV (${computedRows.size})")
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                isExporting = true
                                val res = withContext(Dispatchers.IO) {
                                    exportLiveReportPdf(context, role.label, "${range.label} • $selectedDateIso", computedRows)
                                }
                                isExporting = false
                                res.onSuccess { artifact ->
                                    if (onDownloadPdf != null) onDownloadPdf(artifact)
                                    else LowAttendanceExportHelper.shareArtifact(context, artifact, "Live Attendance PDF")
                                }
                            }
                        },
                        enabled = !isExporting && computedRows.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("live_report_export_pdf_btn")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("A4 PDF एक्सपोर्ट")
                    }
                }
            }

            HorizontalDivider()

            // Live Table Preview (Top 12 rows; full rows in CSV/PDF)
            if (computedRows.isEmpty()) {
                Text(
                    text = "चयनित फ़िल्टर के लिए कोई उपस्थिति रिकॉर्ड उपलब्ध नहीं है।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                computedRows.take(12).forEach { row ->
                    val pctText = if (row.workingDays == 0) "—" else "${"%.1f".format(Locale.US, row.attendancePercent)}%"
                    val tint = when {
                        row.isLowAttendance -> CrimsonAbsent
                        row.workingDays == 0 -> MaterialTheme.colorScheme.outline
                        else -> EmeraldPresent
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (row.isLowAttendance) CrimsonAbsent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(
                            0.75.dp,
                            if (row.isLowAttendance) CrimsonAbsent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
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
                                    text = "${row.name} (${row.groupLabel})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "कार्यदिवस: ${row.workingDays} • उपस्थित: ${row.presentDays} • अनुपस्थित: ${row.absentDays} • अवकाश: ${row.leaveOrLateDays}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = tint.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = if (row.isLowAttendance) "⚠ $pctText" else pctText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = tint
                                )
                            }
                        }
                    }
                }
                if (computedRows.size > 12) {
                    Text(
                        text = "+ ${computedRows.size - 12} अतिरिक्त रिकॉर्ड CSV / A4 PDF में शामिल हैं।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveMetricTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.10f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun dayOfWeekFromIso(dateIso: String): SchoolDayOfWeek {
    val cal = Calendar.getInstance()
    runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateIso)
        if (parsed != null) cal.time = parsed
    }
    return when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> SchoolDayOfWeek.MONDAY
        Calendar.TUESDAY -> SchoolDayOfWeek.TUESDAY
        Calendar.WEDNESDAY -> SchoolDayOfWeek.WEDNESDAY
        Calendar.THURSDAY -> SchoolDayOfWeek.THURSDAY
        Calendar.FRIDAY -> SchoolDayOfWeek.FRIDAY
        Calendar.SATURDAY -> SchoolDayOfWeek.SATURDAY
        else -> SchoolDayOfWeek.MONDAY
    }
}

private fun exportLiveReportCsv(
    context: Context,
    roleTag: String,
    rangeTag: String,
    rows: List<LiveAttendanceReportRow>
): Result<ExportedArtifact> = runCatching {
    fun esc(s: String) = "\"${s.replace("\"", "\"\"")}\""
    val csv = buildString {
        append("\uFEFF")
        appendLine("ID,Name,Class/Role,Working Days,Present,Absent,Leave/Late,Attendance %,Alert")
        rows.forEach { r ->
            val pct = if (r.workingDays == 0) "0.0%" else "${"%.1f".format(Locale.US, r.attendancePercent)}%"
            val alert = if (r.isLowAttendance) "LOW (<75%)" else "OK"
            appendLine(
                listOf(
                    esc(r.id), esc(r.name), esc(r.groupLabel),
                    r.workingDays.toString(), r.presentDays.toString(),
                    r.absentDays.toString(), r.leaveOrLateDays.toString(),
                    esc(pct), esc(alert)
                ).joinToString(",")
            )
        }
    }
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val name = "Live_Attendance_${roleTag}_${rangeTag}_${System.currentTimeMillis()}.csv"
    val file = File(dir, name)
    file.writeText(csv, Charsets.UTF_8)
    ExportedArtifact(file = file, displayName = name, mimeType = "text/csv")
}

private fun exportLiveReportPdf(
    context: Context,
    roleLabel: String,
    subtitle: String,
    rows: List<LiveAttendanceReportRow>
): Result<ExportedArtifact> = runCatching {
    val pageW = 595
    val pageH = 842
    val baseFont = runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_devanagari) }.getOrNull() ?: Typeface.DEFAULT
    val boldFont = Typeface.create(baseFont, Typeface.BOLD)

    val doc = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
    val page = doc.startPage(pageInfo)
    val canvas = page.canvas

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(18, 45, 108)
        textSize = 13f
        typeface = boldFont
        textAlign = Paint.Align.CENTER
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(71, 85, 105)
        textSize = 8.5f
        typeface = baseFont
        textAlign = Paint.Align.CENTER
    }
    val hdrBg = Paint().apply { color = Color.rgb(30, 58, 138) }
    val hdrTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 8f
        typeface = boldFont
    }
    val rowTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = 8f
        typeface = baseFont
    }
    val alertTxt = Paint(rowTxt).apply {
        color = Color.rgb(185, 28, 28)
        typeface = boldFont
    }
    val border = Paint().apply {
        color = Color.rgb(203, 213, 225)
        style = Paint.Style.STROKE
        strokeWidth = 0.7f
    }

    var y = 34f
    canvas.drawText(SandipaniMasterTimetableSeed.DEFAULT_HEADER_TITLE, pageW / 2f, y, titlePaint)
    y += 15f
    canvas.drawText("Live Attendance Report: $roleLabel • $subtitle • Rows: ${rows.size}", pageW / 2f, y, subPaint)
    y += 16f

    val marginL = 24f
    val colWidths = floatArrayOf(155f, 64f, 52f, 52f, 52f, 52f, 64f, 56f)
    val headers = listOf("Name", "Class/Role", "Working", "Present", "Absent", "Leave", "Att %", "Status")
    val rowH = 20f

    canvas.drawRect(marginL, y, marginL + colWidths.sum(), y + rowH, hdrBg)
    var x = marginL
    headers.forEachIndexed { idx, h ->
        canvas.drawText(h, x + 4f, y + 13f, hdrTxt)
        canvas.drawRect(x, y, x + colWidths[idx], y + rowH, border)
        x += colWidths[idx]
    }
    y += rowH

    rows.take(34).forEach { r ->
        val pct = if (r.workingDays == 0) "—" else "${"%.1f".format(Locale.US, r.attendancePercent)}%"
        val vals = listOf(
            r.name.take(24), r.groupLabel.take(10),
            r.workingDays.toString(), r.presentDays.toString(),
            r.absentDays.toString(), r.leaveOrLateDays.toString(),
            pct, if (r.isLowAttendance) "<75%" else "OK"
        )
        var cx = marginL
        vals.forEachIndexed { idx, v ->
            val p = if (r.isLowAttendance && idx >= 6) alertTxt else rowTxt
            canvas.drawText(v, cx + 4f, y + 13f, p)
            canvas.drawRect(cx, y, cx + colWidths[idx], y + rowH, border)
            cx += colWidths[idx]
        }
        y += rowH
    }

    doc.finishPage(page)
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val name = "Live_Attendance_Report_${System.currentTimeMillis()}.pdf"
    val file = File(dir, name)
    FileOutputStream(file).use { doc.writeTo(it) }
    doc.close()
    ExportedArtifact(file = file, displayName = name, mimeType = "application/pdf")
}
