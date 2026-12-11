package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceRecord
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.WingModuleAction
import com.example.data.model.WingModuleKey
import com.example.data.model.WingReportScope
import com.example.util.ClassSectionKey
import com.example.util.ResolvedWingAccess

/**
 * Dynamic, zero-leakage Dashboard for authenticated Wing In-charge users.
 * Strictly displays ONLY:
 * - Authorized wings & explicitly assigned class-sections
 * - Authorized modules & permitted action buttons (zero unauthorized controls)
 * - Scoped operational summaries (no unauthorized student data or counts)
 * - Cross-wing consolidated summary reports (aggregate numbers only; NEVER individual student profiles or edits!)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WingInchargeDashboardScreen(
    displayName: String,
    selectedDateIso: String,
    wingAccess: ResolvedWingAccess,
    allStudents: List<Student>,
    allAttendanceRecords: List<AttendanceRecord>,
    onOpenModule: (WingModuleKey) -> Unit,
    onExportAttendancePdf: () -> Unit,
    onOpenMonthlyPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedClassFilter by remember(wingAccess.authorizedClassSections) {
        mutableStateOf<ClassSectionKey?>(null)
    }

    // Strictly scoped operational data — zero leakage outside authorized class-sections
    val authorizedStudents = remember(allStudents, wingAccess) {
        wingAccess.filterOperationalStudents(allStudents)
    }
    val authorizedAttendance = remember(allAttendanceRecords, wingAccess) {
        wingAccess.filterOperationalAttendance(allAttendanceRecords)
    }

    val filteredStudents = remember(authorizedStudents, selectedClassFilter) {
        val f = selectedClassFilter ?: return@remember authorizedStudents
        authorizedStudents.filter { ClassSectionKey(it.className, it.section) == f }
    }
    val filteredTodayAttendance = remember(authorizedAttendance, selectedDateIso, selectedClassFilter) {
        authorizedAttendance.filter { rec ->
            rec.dateIso == selectedDateIso &&
                (selectedClassFilter == null || ClassSectionKey(rec.className, rec.section) == selectedClassFilter)
        }
    }

    val presentToday = remember(filteredTodayAttendance) {
        filteredTodayAttendance.sumOf { rec -> rec.entries.values.count { it == "P" || it == "PRESENT" } }
    }
    val absentToday = remember(filteredTodayAttendance) {
        filteredTodayAttendance.sumOf { rec -> rec.entries.values.count { it == "A" || it == "ABSENT" } }
    }
    val leaveToday = remember(filteredTodayAttendance) {
        filteredTodayAttendance.sumOf { rec -> rec.entries.values.count { it == "L" || it == "APPROVED_LEAVE" } }
    }

    // Cross-wing consolidated attendance records (aggregate summaries ONLY — no student profile leakage!)
    val crossWingRecords = remember(allAttendanceRecords, wingAccess, selectedDateIso) {
        wingAccess.filterAttendanceForConsolidatedReport(allAttendanceRecords)
            .filter { it.dateIso == selectedDateIso }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("wing_incharge_dashboard_root"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Access Mode & Role Identification Banner
        item {
            val containerColor = when {
                !wingAccess.isActiveNow -> MaterialTheme.colorScheme.errorContainer
                wingAccess.isViewerOnly -> MaterialTheme.colorScheme.tertiaryContainer
                else -> MaterialTheme.colorScheme.primaryContainer
            }
            val contentColor = when {
                !wingAccess.isActiveNow -> MaterialTheme.colorScheme.onErrorContainer
                wingAccess.isViewerOnly -> MaterialTheme.colorScheme.onTertiaryContainer
                else -> MaterialTheme.colorScheme.onPrimaryContainer
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = containerColor),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wing_access_banner")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "नमस्ते, $displayName",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = contentColor
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (!wingAccess.isActiveNow) Icons.Default.Lock else Icons.Default.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (!wingAccess.isActiveNow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (wingAccess.isActiveNow) wingAccess.primaryBannerLabel else wingAccess.effectiveStatus.englishLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!wingAccess.isActiveNow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (wingAccess.isActiveNow) wingAccess.detailedAccessLabel else wingAccess.inactiveReason,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor
                    )

                    if (wingAccess.isActiveNow && wingAccess.isViewerOnly) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "केवल दर्शक (Read-Only): आप केवल अधिकृत डेटा व रिपोर्ट देख सकते हैं। संपादन, उपस्थिति अंकन, या स्वीकृति विकल्प बंद हैं।",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.9f)
                        )
                    } else if (wingAccess.isActiveNow && wingAccess.isReportOnly) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "केवल रिपोर्ट पहुँच (Report-Only): केवल अधिकृत रिपोर्ट देखना और PDF डाउनलोड उपलब्ध है। छात्र प्रोफ़ाइल या उपस्थिति संपादन बंद है।",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.9f)
                        )
                    }

                    if (wingAccess.startDateIso.isNotBlank() || wingAccess.expiryDateIso.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "पहुँच अवधि: ${wingAccess.startDateIso.ifBlank { "सक्रिय" }} → ${wingAccess.expiryDateIso.ifBlank { "अनिश्चित" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Locked / Inactive State (Suspended, Revoked, Expired, or Not Started) — Zero Data Rendered
        if (!wingAccess.isActiveNow) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wing_inactive_lock_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = "Access Restricted",
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "विंग प्रभारी पहुँच वर्तमान में निष्क्रिय है",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            wingAccess.inactiveReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            return@LazyColumn
        }

        // 2. Authorized Wings & Explicit Class-Section Scope Chips
        item {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        "अधिकृत विंग व कक्षाएँ (Authorized Scope)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        wingAccess.assignedWings.forEach { w ->
                            AssistChip(
                                onClick = {},
                                label = { Text(w.englishLabel, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    if (wingAccess.authorizedClassSections.isNotEmpty() && !wingAccess.isReportOnly) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "कक्षा-सेक्शन फ़िल्टर (केवल अधिकृत कक्षाएँ):",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedClassFilter == null,
                                onClick = { selectedClassFilter = null },
                                label = { Text("सभी अधिकृत (${wingAccess.authorizedClassSections.size})") },
                                modifier = Modifier.testTag("wing_filter_all_classes")
                            )
                            wingAccess.authorizedClassSections.forEach { key ->
                                FilterChip(
                                    selected = selectedClassFilter == key,
                                    onClick = {
                                        selectedClassFilter = if (selectedClassFilter == key) null else key
                                    },
                                    label = { Text("कक्षा ${key.normalizedClass}-${key.normalizedSection}") },
                                    modifier = Modifier.testTag("wing_filter_class_${key.normalizedClass}_${key.normalizedSection}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Scoped Operational Summary (Only if user has operational Student or Attendance view access)
        val canSeeOperationalCounts = !wingAccess.isReportOnly && (
            wingAccess.canPerform(WingModuleKey.STUDENT_INFORMATION, WingModuleAction.VIEW) ||
                wingAccess.canPerform(WingModuleKey.ATTENDANCE_DASHBOARD, WingModuleAction.VIEW)
            )
        if (canSeeOperationalCounts) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WingMetricCard(
                        title = "अधिकृत विद्यार्थी",
                        value = filteredStudents.size.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    WingMetricCard(
                        title = "उपस्थित ($selectedDateIso)",
                        value = presentToday.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    WingMetricCard(
                        title = "अनुपस्थित / अवकाश",
                        value = "$absentToday / $leaveToday",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Dynamic Authorized Modules Grid
        item {
            Text(
                "अधिकृत मॉड्यूल (${wingAccess.authorizedModules.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (wingAccess.authorizedModules.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "अभी कोई मॉड्यूल अनुमति सक्षम नहीं है। कृपया प्राचार्य/एडमिन से मॉड्यूल अनुमतियाँ चालू करवाएँ।",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    wingAccess.authorizedModules.forEach { module ->
                        val permSet = wingAccess.effectiveModulePermissions[module]
                        val allowedActions = permSet?.activeActionLabels().orEmpty()
                        Card(
                            onClick = { onOpenModule(module) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wing_module_card_${module.name}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = iconForWingModule(module),
                                    contentDescription = module.englishLabel,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${module.hindiLabel} (${module.englishLabel})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "अनुमतियाँ: ${allowedActions.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Authorized Report & PDF Export Bar (ONLY if Download Reports or Generate PDF is enabled)
        if (wingAccess.canDownloadOrExportAnyReport) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "अधिकृत रिपोर्ट एवं PDF डाउनलोड",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onExportAttendancePdf,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wing_export_daily_pdf_btn")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("दैनिक PDF")
                            }
                            OutlinedButton(
                                onClick = onOpenMonthlyPdf,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wing_export_monthly_pdf_btn")
                            ) {
                                Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("मासिक रिपोर्ट")
                            }
                        }
                    }
                }
            }
        }

        // 6. Cross-Wing Consolidated Reports (Aggregate Summary ONLY — ZERO Student Profile Exposure!)
        val showCrossWingPanel = WingReportScope.CROSS_WING_CONSOLIDATED in wingAccess.allowedReportScopes ||
            WingReportScope.SCHOOL_WIDE_SUMMARY in wingAccess.allowedReportScopes
        if (showCrossWingPanel && wingAccess.canAccessModule(WingModuleKey.ATTENDANCE_REPORTS)) {
            val targetWings = if (WingReportScope.SCHOOL_WIDE_SUMMARY in wingAccess.allowedReportScopes) {
                SchoolWing.entries
            } else {
                wingAccess.crossWingReportWings
            }
            if (targetWings.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wing_cross_wing_consolidated_panel")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                "क्रॉस-विंग समेकित उपस्थिति सारांश ($selectedDateIso)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "केवल समेकित विंग आँकड़े (कोई व्यक्तिगत छात्र प्रोफ़ाइल या संपादन उपलब्ध नहीं)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            targetWings.forEach { wing ->
                                val recs = crossWingRecords.filter { SchoolWing.wingForClass(it.className) == wing }
                                val totalMarked = recs.sumOf { it.entries.size }
                                val present = recs.sumOf { r -> r.entries.values.count { it == "P" || it == "PRESENT" } }
                                val pct = if (totalMarked > 0) (present * 100 / totalMarked) else 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(wing.englishLabel, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "कक्षा शीट्स: ${recs.size} | कुल अंकित: $totalMarked",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "उपस्थित: $present ($pct%)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WingMetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun iconForWingModule(module: WingModuleKey): ImageVector = when (module) {
    WingModuleKey.STUDENT_INFORMATION -> Icons.Default.Groups
    WingModuleKey.ATTENDANCE_DASHBOARD -> Icons.Default.FactCheck
    WingModuleKey.ATTENDANCE_REPORTS -> Icons.Default.Assessment
    WingModuleKey.EXAMINATION_REPORTS -> Icons.Default.School
    WingModuleKey.PUBLISHED_RESULTS -> Icons.Default.PictureAsPdf
    WingModuleKey.TIMETABLE -> Icons.Default.CalendarMonth
    WingModuleKey.DAKSHATA -> Icons.AutoMirrored.Filled.Assignment
    WingModuleKey.PRATIBHA_PARV -> Icons.Default.School
    WingModuleKey.FLN -> Icons.Default.MenuBook
    WingModuleKey.HOMEWORK -> Icons.Default.MenuBook
    WingModuleKey.TRANSPORT_REPORTS -> Icons.Default.DirectionsBus
    WingModuleKey.LEAVE_REPORTS -> Icons.Default.EventNote
}
