package com.example.data.migration

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HostingerAttendanceSyncTest {

    @Before
    fun setUp() {
        val ctx = RuntimeEnvironment.getApplication()
        val cacheDir = java.io.File(ctx.filesDir, "hostinger_sync_cache")
        if (cacheDir.exists()) cacheDir.deleteRecursively()
    }

    @Test
    fun `buildAttendanceSessionJson and buildAttendanceRecordJsons emit required MySQL fields`() {
        val updatedAt = "2026-12-25T08:30:00Z"
        val session = HostingerSyncMergeEngine.buildAttendanceSessionJson(
            sessionId = "owner_2026-12-25_10_A",
            dateIso = "2026-12-25",
            className = "10",
            section = "A",
            totalStudents = 2,
            presentCount = 1,
            absentCount = 1,
            leaveCount = 0,
            markedByUid = "uid_teacher_1",
            markedByName = "Anita Sharma",
            markedByRole = "TEACHER",
            lockStatus = "DRAFT",
            approvalStatus = "PENDING_APPROVAL",
            updatedAtIso = updatedAt
        )
        assertEquals("owner_2026-12-25_10_A", session.getString("session_id"))
        assertEquals("2026-12-25", session.getString("attendance_date"))
        assertEquals("10", session.getString("class_name"))
        assertEquals("A", session.getString("section_name"))
        assertEquals(2, session.getInt("total_students"))
        assertEquals(1, session.getInt("present_count"))
        assertEquals(1, session.getInt("absent_count"))
        assertEquals(updatedAt, session.getString("updated_at"))

        val records = HostingerSyncMergeEngine.buildAttendanceRecordJsons(
            sessionId = "owner_2026-12-25_10_A",
            dateIso = "2026-12-25",
            className = "10",
            section = "A",
            entries = mapOf("stu_1" to "present", "stu_2" to "ABSENT"),
            updatedAtIso = updatedAt
        )
        assertEquals(2, records.size)
        val byStudent = records.associateBy { it.getString("student_id") }
        assertEquals("PRESENT", byStudent["stu_1"]?.getString("status"))
        assertEquals("ABSENT", byStudent["stu_2"]?.getString("status"))
        assertEquals("owner_2026-12-25_10_A_stu_1", byStudent["stu_1"]?.getString("id"))
        assertEquals(updatedAt, byStudent["stu_1"]?.getString("updated_at"))
    }

    @Test
    fun `mergeAttendanceSessions and mergeAttendanceRecords use LWW with composite fallback keys`() {
        val localSession = JSONObject().apply {
            put("date", "2026-12-25")
            put("class_name", "9")
            put("section_name", "B")
            put("present_count", 28)
            put("updated_at", "2026-12-25T10:00:00Z")
        }
        val remoteOlderSession = JSONObject().apply {
            put("date", "2026-12-25")
            put("class_name", "9")
            put("section_name", "b")
            put("present_count", 25)
            put("updated_at", "2026-12-25T09:00:00Z")
        }
        val mergedSessions = HostingerSyncMergeEngine.mergeAttendanceSessions(
            local = listOf(localSession),
            remote = listOf(remoteOlderSession)
        )
        assertEquals(1, mergedSessions.size)
        assertEquals(28, mergedSessions.first().getInt("present_count"))

        val localRec = JSONObject().apply {
            put("session_id", "s1")
            put("student_id", "st1")
            put("status", "ABSENT")
            put("updated_at", "2026-12-25T09:00:00Z")
        }
        val remoteNewerRec = JSONObject().apply {
            put("session_id", "s1")
            put("student_id", "st1")
            put("status", "PRESENT")
            put("updated_at", "2026-12-25T10:30:00Z")
        }
        val mergedRecs = HostingerSyncMergeEngine.mergeAttendanceRecords(
            local = listOf(localRec),
            remote = listOf(remoteNewerRec)
        )
        assertEquals(1, mergedRecs.size)
        assertEquals("PRESENT", mergedRecs.first().getString("status"))
    }

    @Test
    fun `enqueueDirtyAttendance updates pending count preserves single-student edits and clears only pushed keys`() {
        val ctx = RuntimeEnvironment.getApplication()
        assertEquals(0, HostingerSyncLocalCache.getPendingPushCount(ctx))

        val sessionId = "owner_2026-12-25_8_A"
        val sessionV1 = HostingerSyncMergeEngine.buildAttendanceSessionJson(
            sessionId = sessionId,
            dateIso = "2026-12-25",
            className = "8",
            section = "A",
            totalStudents = 2,
            presentCount = 1,
            absentCount = 1,
            leaveCount = 0,
            markedByUid = "u1",
            markedByName = "Teacher A",
            markedByRole = "TEACHER",
            lockStatus = "DRAFT",
            approvalStatus = "PENDING_APPROVAL",
            updatedAtIso = "2026-12-25T08:00:00Z"
        )
        val recordsV1 = HostingerSyncMergeEngine.buildAttendanceRecordJsons(
            sessionId = sessionId,
            dateIso = "2026-12-25",
            className = "8",
            section = "A",
            entries = mapOf("stu_1" to "PRESENT", "stu_2" to "ABSENT"),
            updatedAtIso = "2026-12-25T08:00:00Z"
        )
        HostingerSyncLocalCache.enqueueDirtyAttendance(ctx, sessionV1, recordsV1)

        // 1 dirty session + 2 dirty student records = 3
        assertEquals(3, HostingerSyncLocalCache.getPendingPushCount(ctx))

        // Single-student update flips stu_2 to PRESENT while keeping stu_1 intact
        val sessionV2 = HostingerSyncMergeEngine.buildAttendanceSessionJson(
            sessionId = sessionId,
            dateIso = "2026-12-25",
            className = "8",
            section = "A",
            totalStudents = 1,
            presentCount = 1,
            absentCount = 0,
            leaveCount = 0,
            markedByUid = "u1",
            markedByName = "Teacher A",
            markedByRole = "TEACHER",
            lockStatus = "DRAFT",
            approvalStatus = "PENDING_APPROVAL",
            updatedAtIso = "2026-12-25T08:15:00Z"
        )
        val recordsV2 = HostingerSyncMergeEngine.buildAttendanceRecordJsons(
            sessionId = sessionId,
            dateIso = "2026-12-25",
            className = "8",
            section = "A",
            entries = mapOf("stu_2" to "PRESENT"),
            updatedAtIso = "2026-12-25T08:15:00Z"
        )
        HostingerSyncLocalCache.enqueueDirtyAttendance(ctx, sessionV2, recordsV2, recomputeCountsFromRecords = true)

        assertEquals(3, HostingerSyncLocalCache.getPendingPushCount(ctx))
        val dirtySession = HostingerSyncLocalCache.readDirtyAttendanceSessions(ctx).single()
        assertEquals(2, dirtySession.getInt("total_students"))
        assertEquals(2, dirtySession.getInt("present_count"))
        assertEquals(0, dirtySession.getInt("absent_count"))

        // Remove only stu_1 and session; stu_2 should remain queued
        HostingerSyncLocalCache.removePushedDirtyItems(
            context = ctx,
            pushedBusRouteKeys = emptySet(),
            pushedTimetableKeys = emptySet(),
            pushedAttendanceSessionKeys = setOf(sessionId),
            pushedAttendanceRecordKeys = setOf("${sessionId}_stu_1")
        )
        assertEquals(1, HostingerSyncLocalCache.getPendingPushCount(ctx))
        val remaining = HostingerSyncLocalCache.readDirtyAttendanceRecords(ctx)
        assertTrue(remaining.single().getString("student_id") == "stu_2")
    }

    @Test
    fun `removePushedDirtyItems preserves concurrent edits newer than pushed timestamp snapshot`() {
        val ctx = RuntimeEnvironment.getApplication()
        val sessionId = "owner_2026-12-25_7_A"
        val pushedTs = HostingerSyncMergeEngine.parseTimestampMillis("2026-12-25T09:00:00Z")

        // Enqueue an edit that occurred while push was in flight (09:05:00Z > 09:00:00Z)
        val newerSession = HostingerSyncMergeEngine.buildAttendanceSessionJson(
            sessionId = sessionId,
            dateIso = "2026-12-25",
            className = "7",
            section = "A",
            totalStudents = 1,
            presentCount = 0,
            absentCount = 1,
            leaveCount = 0,
            markedByUid = "u1",
            markedByName = "Teacher B",
            markedByRole = "TEACHER",
            lockStatus = "DRAFT",
            approvalStatus = "PENDING_APPROVAL",
            updatedAtIso = "2026-12-25T09:05:00Z"
        )
        val newerRecord = HostingerSyncMergeEngine.buildAttendanceRecordJsons(
            sessionId = sessionId,
            dateIso = "2026-12-25",
            className = "7",
            section = "A",
            entries = mapOf("stu_9" to "ABSENT"),
            updatedAtIso = "2026-12-25T09:05:00Z"
        )
        HostingerSyncLocalCache.enqueueDirtyAttendance(ctx, newerSession, newerRecord)

        HostingerSyncLocalCache.removePushedDirtyItems(
            context = ctx,
            pushedBusRouteKeys = emptySet(),
            pushedTimetableKeys = emptySet(),
            pushedAttendanceSessionKeys = setOf(sessionId),
            pushedAttendanceRecordKeys = setOf("${sessionId}_stu_9"),
            pushedAttendanceSessionTimestamps = mapOf(sessionId to pushedTs),
            pushedAttendanceRecordTimestamps = mapOf("${sessionId}_stu_9" to pushedTs)
        )

        // Both newer items MUST remain queued for the next push!
        assertEquals(2, HostingerSyncLocalCache.getPendingPushCount(ctx))
        assertEquals(1, HostingerSyncLocalCache.readDirtyAttendanceSessions(ctx).size)
        assertEquals(1, HostingerSyncLocalCache.readDirtyAttendanceRecords(ctx).size)
    }
}
