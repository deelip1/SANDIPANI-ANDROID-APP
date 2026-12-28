package com.example.util

import com.example.data.model.AttendanceRecord
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class MonthWorkingDaySummary(
    val year: Int,
    val month1Based: Int,
    val totalDays: Int,
    val workingDays: Int,
    val sundayCount: Int,
    val holidayCount: Int
)

/**
 * Single source of truth for school Holiday / Non-Working Day checks across:
 * - Daily / Single-Student / QR / Lockable Attendance marking (hard block on Sundays & Holidays)
 * - MPBSE Exam Report Cards & Admit Card attendance working-day calculations
 * - Low Attendance Analytics & Student Leave Applications
 * - Visual Holiday Calendar (Android App + Firestore `school_settings.holidayDatesIso` + Hostinger Web Sync)
 */
object SchoolHolidayCalendarHelper {

    const val MAX_HOLIDAY_RANGE_DAYS = 120
    const val MAX_SCHOOL_HOLIDAYS_STORED = 366

    private val ISO_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun normalizeHolidaySet(rawDates: Collection<String>): Set<String> =
        rawDates.asSequence()
            .map { it.trim() }
            .filter { ISO_REGEX.matches(it) && IstDateTimeHelper.isValidIsoDate(it) }
            .toCollection(linkedSetOf())

    fun isSunday(dateIso: String): Boolean = IstDateTimeHelper.isSundayIst(dateIso.trim())

    fun isHoliday(dateIso: String, holidayDatesIso: Set<String>): Boolean {
        val clean = dateIso.trim()
        if (!ISO_REGEX.matches(clean)) return false
        return clean in normalizeHolidaySet(holidayDatesIso)
    }

    fun isNonWorkingDay(dateIso: String, holidayDatesIso: Set<String>): Boolean =
        isSunday(dateIso) || isHoliday(dateIso, holidayDatesIso)

    fun isWorkingDay(dateIso: String, holidayDatesIso: Set<String>): Boolean =
        IstDateTimeHelper.isSchoolWorkingDay(dateIso.trim(), normalizeHolidaySet(holidayDatesIso))

    /**
     * Returns a concise Hindi reason if [dateIso] is a Sunday or configured Holiday/Non-Working Day,
     * or `null` if it is a regular school working day.
     */
    fun nonWorkingReasonHi(dateIso: String, holidayDatesIso: Set<String>): String? {
        val clean = dateIso.trim()
        if (!ISO_REGEX.matches(clean)) return null
        val isHol = clean in normalizeHolidaySet(holidayDatesIso)
        val isSun = isSunday(clean)
        return when {
            isSun && isHol -> "रविवार एवं घोषित विद्यालय अवकाश ($clean)"
            isSun -> "रविवार — साप्ताहिक अवकाश (Non-Working Day)"
            isHol -> "विद्यालय अवकाश / गैर-कार्यदिवस ($clean)"
            else -> null
        }
    }

    /**
     * Returns a blocking Hindi error message if attendance marking is NOT permitted on [dateIso],
     * or `null` if attendance marking is allowed.
     */
    fun validateAttendanceDateAllowed(dateIso: String, holidayDatesIso: Set<String>): String? {
        val reason = nonWorkingReasonHi(dateIso, holidayDatesIso) ?: return null
        return "अवकाश दिवस पर उपस्थिति दर्ज नहीं की जा सकती: $reason"
    }

    /**
     * Expands an inclusive date range `[startDateIso, endDateIso]` (e.g., Summer Vacation / Diwali / Winter Break)
     * into sorted ISO date strings (`YYYY-MM-DD`). Rejects invalid or overly long ranges.
     */
    fun expandDateRange(startDateIso: String, endDateIso: String): Result<List<String>> {
        val startClean = startDateIso.trim()
        val endClean = endDateIso.trim()
        val startCal = IstDateTimeHelper.parseCalendarIst(startClean)
            ?: return Result.failure(IllegalArgumentException("प्रारंभ तिथि अमान्य है (YYYY-MM-DD आवश्यक)।"))
        val endCal = IstDateTimeHelper.parseCalendarIst(endClean)
            ?: return Result.failure(IllegalArgumentException("अंतिम तिथि अमान्य है (YYYY-MM-DD आवश्यक)।"))
        if (endCal.before(startCal)) {
            return Result.failure(IllegalArgumentException("अंतिम तिथि प्रारंभ तिथि से पहले नहीं हो सकती।"))
        }

        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = IstDateTimeHelper.istTimeZone
        }
        val out = mutableListOf<String>()
        val cursor = startCal.clone() as Calendar
        while (!cursor.after(endCal)) {
            if (out.size >= MAX_HOLIDAY_RANGE_DAYS) {
                return Result.failure(IllegalArgumentException("एक बार में अधिकतम $MAX_HOLIDAY_RANGE_DAYS दिन की रेंज जोड़ी जा सकती है।"))
            }
            out.add(fmt.format(cursor.time))
            cursor.add(Calendar.DAY_OF_MONTH, 1)
        }
        return Result.success(out)
    }

    /**
     * Computes total days, Sundays, configured non-working holidays (excluding Sundays from double-counting),
     * and net school working days for the specified calendar month.
     */
    fun computeMonthSummary(
        year: Int,
        month1Based: Int,
        holidayDatesIso: Set<String>
    ): MonthWorkingDaySummary {
        val safeMonth = month1Based.coerceIn(1, 12)
        val cal = Calendar.getInstance(IstDateTimeHelper.istTimeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, safeMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val totalDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val normalizedHolidays = normalizeHolidaySet(holidayDatesIso)
        var sundays = 0
        var holidays = 0
        for (day in 1..totalDays) {
            cal.set(Calendar.DAY_OF_MONTH, day)
            val iso = String.format(Locale.US, "%04d-%02d-%02d", year, safeMonth, day)
            when {
                cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY -> sundays++
                iso in normalizedHolidays -> holidays++
            }
        }
        val working = (totalDays - sundays - holidays).coerceAtLeast(0)
        return MonthWorkingDaySummary(
            year = year,
            month1Based = safeMonth,
            totalDays = totalDays,
            workingDays = working,
            sundayCount = sundays,
            holidayCount = holidays
        )
    }

    /**
     * Deduplicates [records] by `(dateIso, className, section)` (keeping latest `updatedAt`)
     * and excludes all Sundays and configured [holidayDatesIso] non-working days so working-day
     * denominators across Exam Report Cards, Admit Cards, and Analytics remain exact.
     */
    fun filterWorkingDayAttendanceRecords(
        records: List<AttendanceRecord>,
        holidayDatesIso: Set<String>
    ): List<AttendanceRecord> {
        val normalizedHolidays = normalizeHolidaySet(holidayDatesIso)
        val byKey = LinkedHashMap<String, AttendanceRecord>()
        for (rec in records) {
            val d = rec.dateIso.trim()
            if (!ISO_REGEX.matches(d)) continue
            if (d in normalizedHolidays) continue
            if (isSunday(d)) continue
            if (rec.entries.isEmpty()) continue
            val key = "${d}_${rec.className.trim().uppercase(Locale.ROOT)}_${rec.section.trim().uppercase(Locale.ROOT)}"
            val existing = byKey[key]
            if (existing == null || (rec.updatedAt?.seconds ?: 0L) >= (existing.updatedAt?.seconds ?: 0L)) {
                byKey[key] = rec
            }
        }
        return byKey.values.toList()
    }

    /**
     * Builds the `school_holidays` JSON sync payload compatible with the Hostinger Laravel 12 web backend.
     */
    fun buildHolidaySyncObjects(
        holidayDatesIso: Collection<String>,
        updatedAtIso: String,
        label: String = "विद्यालय अवकाश / गैर-कार्यदिवस"
    ): List<JSONObject> = normalizeHolidaySet(holidayDatesIso)
        .sorted()
        .take(MAX_SCHOOL_HOLIDAYS_STORED)
        .map { dateIso ->
            JSONObject().apply {
                put("id", dateIso)
                put("holiday_date", dateIso)
                put("date", dateIso)
                put("title", label)
                put("is_non_working", true)
                put("updated_at", updatedAtIso.trim())
            }
        }

    fun extractHolidayDatesFromJsonArray(array: JSONArray?): Set<String> {
        if (array == null) return emptySet()
        val out = linkedSetOf<String>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
            val candidate = when {
                obj != null -> obj.optString("holiday_date")
                    .ifBlank { obj.optString("date") }
                    .ifBlank { obj.optString("id") }
                else -> array.optString(i)
            }.trim()
            if (ISO_REGEX.matches(candidate) && IstDateTimeHelper.isValidIsoDate(candidate)) {
                out.add(candidate)
            }
        }
        return out
    }
}
