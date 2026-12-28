package com.example.data.migration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HostingerSyncManagerTest {

    @Test
    fun `default hostinger sync base url is valid public https`() {
        assertEquals(
            "https://api.digieduportal.in",
            HostingerUrlValidator.validateAndNormalize(DEFAULT_HOSTINGER_SYNC_BASE_URL).getOrThrow()
        )
    }

    @Test
    fun `timestamp parser handles ISO-8601 UTC and SQL timestamps consistently`() {
        val iso = HostingerSyncMergeEngine.parseTimestampMillis("2026-12-24T10:15:30Z")
        val sql = HostingerSyncMergeEngine.parseTimestampMillis("2026-12-24 10:15:30")
        val newer = HostingerSyncMergeEngine.parseTimestampMillis("2026-12-24 10:16:00")
        assertTrue(iso > 0L)
        assertEquals(iso, sql)
        assertTrue(newer > sql)
    }

    @Test
    fun `mergeBusRoutes uses last-write-wins on normalized route_code`() {
        val local = listOf(
            SyncBusRouteRecord("R-01", "Local Newer", "MP42P1001", "Ram", "9000000001", "Shyam", "9000000002", "active", "2026-12-24T12:00:00Z"),
            SyncBusRouteRecord("r-02", "Local Older", "MP42P1002", "A", "9000000003", "B", "9000000004", "active", "2026-12-24T09:00:00Z")
        )
        val remote = listOf(
            SyncBusRouteRecord("r-01", "Remote Older", "MP42P1001", "Ram", "9000000001", "Shyam", "9000000002", "active", "2026-12-24T10:00:00Z"),
            SyncBusRouteRecord("R-02", "Remote Newer", "MP42P1002", "C", "9000000005", "D", "9000000006", "active", "2026-12-24T11:30:00Z"),
            SyncBusRouteRecord("R-03", "Remote Added", "MP42P1003", "E", "9000000007", "F", "9000000008", "active", "2026-12-24T11:45:00Z")
        )
        val merged = HostingerSyncMergeEngine.mergeBusRoutes(local, remote)
        assertEquals(3, merged.size)
        val byKey = merged.associateBy { it.uniqueKey }
        assertEquals("Local Newer", byKey["R-01"]?.routeName)
        assertEquals("Remote Newer", byKey["R-02"]?.routeName)
        assertEquals("Remote Added", byKey["R-03"]?.routeName)
    }

    @Test
    fun `mergeTimetableSlots uses last-write-wins on composite slot key`() {
        val local = listOf(
            SyncTimetableSlotRecord("2026-27", "10", "A", "MONDAY", 1, "Maths", "T1", "101", "2026-12-24 12:00:00"),
            SyncTimetableSlotRecord("2026-27", "10", "A", "MONDAY", 2, "Hindi", "T2", "101", "2026-12-24 08:00:00")
        )
        val remote = listOf(
            SyncTimetableSlotRecord("2026-27", "10", "a", "monday", 1, "Science", "T3", "102", "2026-12-24 10:00:00"),
            SyncTimetableSlotRecord("2026-27", "10", "A", "MONDAY", 2, "English", "T4", "103", "2026-12-24 11:00:00")
        )
        val merged = HostingerSyncMergeEngine.mergeTimetableSlots(local, remote)
        assertEquals(2, merged.size)
        val p1 = merged.first { it.periodNo == 1 }
        val p2 = merged.first { it.periodNo == 2 }
        assertEquals("Maths", p1.subjectName)
        assertEquals("English", p2.subjectName)
    }

    @Test
    fun `error mapper returns required Hindi banners for 401 403 500 and offline`() {
        assertEquals(
            "सत्र समाप्त हो गया है — कृपया MySQL टोकन/लॉगिन पुनः जांचें।",
            HostingerSyncManager.mapHttpOrNetworkErrorMessage(401, isNetworkOrTimeout = false)
        )
        assertEquals(
            "ऑफ़लाइन मोड — कैश डेटा दिखाया जा रहा है, इंटरनेट आने पर पुनः सिंक करें।",
            HostingerSyncManager.mapHttpOrNetworkErrorMessage(0, isNetworkOrTimeout = true)
        )
        assertTrue(HostingerSyncManager.mapHttpOrNetworkErrorMessage(403, false).contains("403"))
        assertTrue(HostingerSyncManager.mapHttpOrNetworkErrorMessage(500, false).contains("500"))
    }

    @Test
    fun `push response check requires HTTP 200 or 201 and ok true`() {
        assertTrue(HostingerSyncMergeEngine.isPushResponseSuccessful(200, true))
        assertTrue(HostingerSyncMergeEngine.isPushResponseSuccessful(201, true))
        assertEquals(false, HostingerSyncMergeEngine.isPushResponseSuccessful(200, false))
        assertEquals(false, HostingerSyncMergeEngine.isPushResponseSuccessful(201, false))
        assertEquals(false, HostingerSyncMergeEngine.isPushResponseSuccessful(202, true))
        assertEquals(false, HostingerSyncMergeEngine.isPushResponseSuccessful(401, true))
        assertEquals(false, HostingerSyncMergeEngine.isPushResponseSuccessful(500, true))
    }

    @Test
    fun `sync success message reports exact pushed and pulled counts`() {
        assertEquals(
            "MySQL सिंक सफल: 4 pushed, 12 pulled",
            HostingerSyncMergeEngine.formatSyncSuccessMessage(pushedTotal = 4, pulledTotal = 12)
        )
    }

    @Test
    fun `normalizeSyncBaseUrl strips trailing api segments to prevent double api paths`() {
        assertEquals("https://api.digieduportal.in", HostingerSyncManager.normalizeSyncBaseUrl("https://api.digieduportal.in"))
        assertEquals("https://api.digieduportal.in", HostingerSyncManager.normalizeSyncBaseUrl("https://api.digieduportal.in/"))
        assertEquals("https://api.digieduportal.in", HostingerSyncManager.normalizeSyncBaseUrl("https://api.digieduportal.in/api"))
        assertEquals("https://api.digieduportal.in", HostingerSyncManager.normalizeSyncBaseUrl("https://api.digieduportal.in/api/"))
        assertEquals("https://api.digieduportal.in", HostingerSyncManager.normalizeSyncBaseUrl("https://api.digieduportal.in/API/api/"))
    }

    @Test
    fun `error mapper returns Hindi messages for 404 and 422`() {
        assertTrue(HostingerSyncManager.mapHttpOrNetworkErrorMessage(404, false).contains("404"))
        assertTrue(HostingerSyncManager.mapHttpOrNetworkErrorMessage(422, false).contains("422"))
    }
}
