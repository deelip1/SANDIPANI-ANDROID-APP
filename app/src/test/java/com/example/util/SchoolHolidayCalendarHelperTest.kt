package com.example.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.migration.HostingerSyncLocalCache
import com.example.data.migration.HostingerSyncManager
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SchoolHolidayCalendarHelperTest {

    @Test
    fun sundayAndHolidayBlocked_workingDayAllowed() {
        // 2026-08-16 is a Sunday; 2026-08-15 is a Saturday (configured Independence Day holiday); 2026-08-17 is Monday
        val holidays = setOf("2026-08-15")

        assertTrue(SchoolHolidayCalendarHelper.isSunday("2026-08-16"))
        assertFalse(SchoolHolidayCalendarHelper.isSunday("2026-08-17"))

        assertTrue(SchoolHolidayCalendarHelper.isHoliday("2026-08-15", holidays))
        assertTrue(SchoolHolidayCalendarHelper.isNonWorkingDay("2026-08-15", holidays))
        assertTrue(SchoolHolidayCalendarHelper.isNonWorkingDay("2026-08-16", holidays))
        assertFalse(SchoolHolidayCalendarHelper.isNonWorkingDay("2026-08-17", holidays))

        assertNotNull(SchoolHolidayCalendarHelper.validateAttendanceDateAllowed("2026-08-15", holidays))
        assertNotNull(SchoolHolidayCalendarHelper.validateAttendanceDateAllowed("2026-08-16", holidays))
        assertNull(SchoolHolidayCalendarHelper.validateAttendanceDateAllowed("2026-08-17", holidays))
    }

    @Test
    fun expandDateRange_validatesOrderingAndMaxLimit() {
        val valid = SchoolHolidayCalendarHelper.expandDateRange("2026-11-08", "2026-11-12")
        assertTrue(valid.isSuccess)
        assertEquals(
            listOf("2026-11-08", "2026-11-09", "2026-11-10", "2026-11-11", "2026-11-12"),
            valid.getOrNull()
        )

        val reversed = SchoolHolidayCalendarHelper.expandDateRange("2026-11-15", "2026-11-10")
        assertTrue(reversed.isFailure)

        val tooLong = SchoolHolidayCalendarHelper.expandDateRange("2026-01-01", "2026-06-15")
        assertTrue(tooLong.isFailure)
    }

    @Test
    fun computeMonthSummary_doesNotDoubleCountSundayAsHoliday() {
        // August 2026 has 31 days and 5 Sundays: Aug 2, 9, 16, 23, 30
        val holidays = setOf("2026-08-15", "2026-08-16", "2026-08-26") // Aug 16 is Sunday
        val summary = SchoolHolidayCalendarHelper.computeMonthSummary(2026, 8, holidays)

        assertEquals(31, summary.totalDays)
        assertEquals(5, summary.sundayCount)
        assertEquals(2, summary.holidayCount) // only Aug 15 & Aug 26 (Aug 16 already Sunday)
        assertEquals(24, summary.workingDays) // 31 - 5 - 2
    }

    @Test
    fun mpbseComputeStudentAttendance_excludesSundaysHolidaysAndDuplicates() {
        val studentId = "stu_101"
        val holidays = setOf("2026-08-15")
        val records = listOf(
            // Working day Monday 2026-08-17 (older duplicate — ABSENT)
            AttendanceRecord(
                id = "old_dup",
                dateIso = "2026-08-17",
                className = "10",
                section = "A",
                entries = mapOf(studentId to AttendanceStatus.ABSENT.name),
                updatedAt = Timestamp(1000L, 0)
            ),
            // Working day Monday 2026-08-17 (newer duplicate — PRESENT, should win)
            AttendanceRecord(
                id = "new_dup",
                dateIso = "2026-08-17",
                className = "10",
                section = "A",
                entries = mapOf(studentId to AttendanceStatus.PRESENT.name),
                updatedAt = Timestamp(2000L, 0)
            ),
            // Working day Tuesday 2026-08-18 (ABSENT)
            AttendanceRecord(
                id = "tue",
                dateIso = "2026-08-18",
                className = "10",
                section = "A",
                entries = mapOf(studentId to AttendanceStatus.ABSENT.name),
                updatedAt = Timestamp(2000L, 0)
            ),
            // Holiday Saturday 2026-08-15 (must be excluded)
            AttendanceRecord(
                id = "holiday_rec",
                dateIso = "2026-08-15",
                className = "10",
                section = "A",
                entries = mapOf(studentId to AttendanceStatus.ABSENT.name),
                updatedAt = Timestamp(2000L, 0)
            ),
            // Sunday 2026-08-16 (must be excluded)
            AttendanceRecord(
                id = "sunday_rec",
                dateIso = "2026-08-16",
                className = "10",
                section = "A",
                entries = mapOf(studentId to AttendanceStatus.PRESENT.name),
                updatedAt = Timestamp(2000L, 0)
            )
        )

        val summary = MpbseResultCalculationEngine.computeStudentAttendance(
            studentId = studentId,
            className = "10",
            section = "A",
            attendanceRecords = records,
            holidayDatesIso = holidays
        )

        assertEquals(2, summary.totalWorkingDays)
        assertEquals(1, summary.presentDays)
        assertEquals(50.0, summary.percentage, 0.01)
    }

    @Test
    fun holidaySyncObjectsAndLocalCache_persistAddAndRemovalTombstone() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val initial = setOf("2026-08-15", "2026-10-02")

        // Round-trip sync JSON helper
        val jsonArr = JSONArray().apply {
            SchoolHolidayCalendarHelper.buildHolidaySyncObjects(initial, "2026-08-01T10:00:00Z").forEach { put(it) }
        }
        assertEquals(initial, SchoolHolidayCalendarHelper.extractHolidayDatesFromJsonArray(jsonArr))

        // Enqueue initial holidays into dirty queue + cache
        HostingerSyncLocalCache.enqueueDirtySchoolHolidays(context, initial, "2026-08-01T10:00:00Z")
        assertEquals(initial, HostingerSyncLocalCache.readActiveSchoolHolidayDates(context))
        assertTrue(HostingerSyncLocalCache.getPendingPushCount(context) >= 2)

        // Remove 2026-08-15 — cache should drop it, dirty queue should emit is_non_working = false tombstone
        HostingerSyncLocalCache.enqueueDirtySchoolHolidays(context, setOf("2026-10-02"), "2026-08-01T11:00:00Z")
        assertEquals(setOf("2026-10-02"), HostingerSyncLocalCache.readActiveSchoolHolidayDates(context))
        val dirtyMap = HostingerSyncLocalCache.readDirtySchoolHolidays(context)
            .associateBy { it.optString("holiday_date") }
        assertFalse(dirtyMap["2026-08-15"]!!.optBoolean("is_non_working", true))
        assertTrue(dirtyMap["2026-10-02"]!!.optBoolean("is_non_working", false))

        // Parse pull response with either `school_holidays` objects or `holiday_dates` string array
        val pullObj = HostingerSyncManager.parsePullResponseJson(
            """{"ok":true,"server_time":"2026-08-02T00:00:00Z","data":{"holiday_dates":["2026-11-09","2026-11-10"]}}"""
        )
        assertNotNull(pullObj)
        assertEquals(2, pullObj!!.schoolHolidays.size)
        assertEquals("2026-11-09", pullObj.schoolHolidays[0].optString("holiday_date"))
    }
}
