package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.util.IstDateTimeHelper
import com.example.util.SchoolHolidayCalendarHelper
import java.util.Calendar
import java.util.Locale

private val MONTH_NAMES_HI = listOf(
    "जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून",
    "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर"
)

private val WEEKDAY_HEADERS_HI = listOf("रवि", "सोम", "मंगल", "बुध", "गुरु", "शुक्र", "शनि")

/**
 * Interactive monthly School Holiday / Non-Working Day Calendar dialog shared across
 * Attendance, Low Attendance Policy, Principal Control, and Exam modules.
 *
 * Updates `school_settings.holidayDatesIso` (Firestore) and enqueues `school_holidays`
 * for Hostinger Web/MySQL 2-way sync so both App and Web compute identical working days
 * and block attendance marking on holidays and Sundays.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchoolHolidayCalendarDialog(
    initialHolidayDatesIso: Set<String>,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onSaveHolidays: (Set<String>) -> Unit
) {
    val todayCal = remember {
        Calendar.getInstance(IstDateTimeHelper.istTimeZone)
    }
    val todayIso = remember { IstDateTimeHelper.todayIsoIst() }

    var displayYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH) + 1) } // 1..12
    var draftHolidays by remember(initialHolidayDatesIso) {
        mutableStateOf(SchoolHolidayCalendarHelper.normalizeHolidaySet(initialHolidayDatesIso))
    }

    var showRangeAdder by remember { mutableStateOf(false) }
    var rangeStartText by remember { mutableStateOf(todayIso) }
    var rangeEndText by remember { mutableStateOf(todayIso) }
    var rangeError by remember { mutableStateOf<String?>(null) }

    val summary = remember(displayYear, displayMonth, draftHolidays) {
        SchoolHolidayCalendarHelper.computeMonthSummary(displayYear, displayMonth, draftHolidays)
    }

    val monthPrefix = remember(displayYear, displayMonth) {
        String.format(Locale.US, "%04d-%02d-", displayYear, displayMonth)
    }
    val holidaysInMonth = remember(draftHolidays, monthPrefix) {
        draftHolidays.filter { it.startsWith(monthPrefix) }.sorted()
    }

    val firstDayOffset = remember(displayYear, displayMonth) {
        Calendar.getInstance(IstDateTimeHelper.istTimeZone).apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }.get(Calendar.DAY_OF_WEEK) - 1 // Sunday = 0 .. Saturday = 6
    }

    val daysInMonth = summary.totalDays

    val shiftMonth: (Int) -> Unit = { delta ->
        val next = Calendar.getInstance(IstDateTimeHelper.istTimeZone).apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        displayYear = next.get(Calendar.YEAR)
        displayMonth = next.get(Calendar.MONTH) + 1
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = "अवकाश कैलेंडर",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "विद्यालय अवकाश कैलेंडर",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (canEdit) "App + Web साझा गैर-कार्यदिवस (Non-Working Day)" else "केवल देखने हेतु (Read-Only)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Month navigation bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { shiftMonth(-1) },
                        modifier = Modifier.testTag("holiday_calendar_prev_month_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "पिछला माह"
                        )
                    }
                    TextButton(
                        onClick = {
                            displayYear = todayCal.get(Calendar.YEAR)
                            displayMonth = todayCal.get(Calendar.MONTH) + 1
                        },
                        modifier = Modifier.testTag("holiday_calendar_today_btn")
                    ) {
                        Text(
                            text = "${MONTH_NAMES_HI[displayMonth - 1]} $displayYear",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = { shiftMonth(1) },
                        modifier = Modifier.testTag("holiday_calendar_next_month_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "अगला माह"
                        )
                    }
                }

                // Live Working Day Summary Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SummaryPill(
                        label = "कार्यदिवस",
                        value = summary.workingDays.toString(),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryPill(
                        label = "रविवार",
                        value = summary.sundayCount.toString(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryPill(
                        label = "अवकाश",
                        value = summary.holidayCount.toString(),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    WEEKDAY_HEADERS_HI.forEachIndexed { idx, label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = if (idx == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Calendar grid (6 rows max, 7 columns)
                val totalCells = firstDayOffset + daysInMonth
                val rowCount = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (c in 0..6) {
                                val cellIdx = r * 7 + c
                                val dayNum = cellIdx - firstDayOffset + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                                } else {
                                    val iso = String.format(Locale.US, "%04d-%02d-%02d", displayYear, displayMonth, dayNum)
                                    val isSun = c == 0
                                    val isHol = iso in draftHolidays
                                    val isToday = iso == todayIso

                                    val bgColor = when {
                                        isHol -> MaterialTheme.colorScheme.errorContainer
                                        isSun -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                    val txtColor = when {
                                        isHol -> MaterialTheme.colorScheme.onErrorContainer
                                        isSun -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                    val borderColor = when {
                                        isToday -> MaterialTheme.colorScheme.primary
                                        isHol -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    }

                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bgColor)
                                            .border(
                                                width = if (isToday) 2.dp else 1.dp,
                                                color = borderColor,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable(enabled = canEdit && !isSun) {
                                                draftHolidays = if (isHol) {
                                                    draftHolidays - iso
                                                } else {
                                                    (draftHolidays + iso)
                                                        .sorted()
                                                        .take(SchoolHolidayCalendarHelper.MAX_SCHOOL_HOLIDAYS_STORED)
                                                        .toCollection(linkedSetOf())
                                                }
                                            }
                                            .testTag("holiday_calendar_day_$iso")
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = dayNum.toString(),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isHol || isToday) FontWeight.Bold else FontWeight.Medium,
                                                color = txtColor
                                            )
                                            if (isHol || isSun) {
                                                Text(
                                                    text = if (isHol) "छुट्टी" else "रवि",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = txtColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Legend
                Text(
                    text = if (canEdit) {
                        "किसी भी तिथि पर टैप करके अवकाश / गैर-कार्यदिवस चिह्नित या हटाएं। रविवार स्वतः बंद रहता है। अवकाश के दिन किसी भी उपस्थिति की प्रविष्टि नहीं होगी।"
                    } else {
                        "लाल तिथियाँ घोषित अवकाश / गैर-कार्यदिवस हैं। इन दिनों और रविवार को उपस्थिति दर्ज नहीं की जा सकती।"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Vacation range adder (Summer / Winter / Diwali breaks)
                if (canEdit) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "मल्टी-डे अवकाश रेंज जोड़ें",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(
                            onClick = {
                                showRangeAdder = !showRangeAdder
                                rangeError = null
                            },
                            modifier = Modifier.testTag("holiday_calendar_toggle_range_btn")
                        ) {
                            Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (showRangeAdder) "छुपाएं" else "रेंज चुनें")
                        }
                    }

                    if (showRangeAdder) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = rangeStartText,
                                    onValueChange = { rangeStartText = it.trim() },
                                    label = { Text("प्रारंभ (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("holiday_range_start_input")
                                )
                                OutlinedTextField(
                                    value = rangeEndText,
                                    onValueChange = { rangeEndText = it.trim() },
                                    label = { Text("अंत (YYYY-MM-DD)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("holiday_range_end_input")
                                )
                            }
                            rangeError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Button(
                                onClick = {
                                    SchoolHolidayCalendarHelper.expandDateRange(rangeStartText, rangeEndText)
                                        .onSuccess { dates ->
                                            draftHolidays = (draftHolidays + dates)
                                                .sorted()
                                                .take(SchoolHolidayCalendarHelper.MAX_SCHOOL_HOLIDAYS_STORED)
                                                .toCollection(linkedSetOf())
                                            rangeError = null
                                            showRangeAdder = false
                                        }
                                        .onFailure { rangeError = it.message }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("holiday_range_apply_btn")
                            ) {
                                Text("अवकाश रेंज लागू करें")
                            }
                        }
                    }
                }

                // Current month marked holidays chips
                if (holidaysInMonth.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "${MONTH_NAMES_HI[displayMonth - 1]} के घोषित अवकाश (${holidaysInMonth.size}):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        holidaysInMonth.forEach { iso ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 8.dp, end = if (canEdit) 2.dp else 8.dp, top = 2.dp, bottom = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.EventBusy,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = iso,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    if (canEdit) {
                                        IconButton(
                                            onClick = { draftHolidays = draftHolidays - iso },
                                            modifier = Modifier.testTag("holiday_chip_remove_$iso")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "$iso हटाएं",
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (canEdit) {
                Button(
                    onClick = { onSaveHolidays(draftHolidays) },
                    modifier = Modifier.testTag("holiday_calendar_save_btn")
                ) {
                    Text("सहेजें (App + Web)")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("holiday_calendar_close_btn")
            ) {
                Text(if (canEdit) "रद्द करें" else "बंद करें")
            }
        }
    )
}

@Composable
private fun SummaryPill(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor
            )
        }
    }
}

/**
 * High-contrast Material 3 banner shown on all attendance marking surfaces when the selected
 * date is a Sunday or a configured school holiday / non-working day.
 */
@Composable
fun NonWorkingDayAttendanceBanner(
    reasonHi: String,
    onOpenHolidayCalendar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("non_working_day_attendance_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.EventBusy,
                    contentDescription = "अवकाश दिवस",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "उपस्थिति दर्ज करना बंद है (Non-Working Day)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = reasonHi,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            if (onOpenHolidayCalendar != null) {
                OutlinedButton(
                    onClick = onOpenHolidayCalendar,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("banner_open_holiday_calendar_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "अवकाश कैलेंडर देखें / बदलें",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

