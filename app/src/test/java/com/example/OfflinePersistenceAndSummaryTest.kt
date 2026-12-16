package com.example

import com.example.data.firestore.FirestoreCacheConfigurator
import com.example.data.model.AttendanceStatus
import com.example.data.model.Student
import com.example.util.AttendanceFilterMode
import com.example.util.AttendanceMarkingHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflinePersistenceAndSummaryTest {

    @Test
    fun `formatOfflineSafeError suppresses offline read errors cleanly`() {
        val offlineReadEx = Exception("Failed to get document because the client is offline.")
        val result = FirestoreCacheConfigurator.formatOfflineSafeError(
            error = offlineReadEx,
            fallback = "लोड करने में त्रुटि",
            isWriteOperation = false
        )
        assertNull(result)
    }

    @Test
    fun `formatOfflineSafeError maps offline write errors to offline sync toast`() {
        val offlineWriteEx = Exception("Failed to get document because the client is offline.")
        val result = FirestoreCacheConfigurator.formatOfflineSafeError(
            error = offlineWriteEx,
            fallback = "सेव करने में त्रुटि",
            isWriteOperation = true
        )
        assertEquals(FirestoreCacheConfigurator.OFFLINE_SAVED_TOAST, result)
    }

    @Test
    fun `isOfflineThrowable detects TimeoutCancellationException and offline messages`() {
        val timeoutEx = runCatching {
            runBlocking {
                withTimeout(1L) {
                    kotlinx.coroutines.delay(50L)
                }
            }
        }.exceptionOrNull()

        assertTrue(timeoutEx !is CancellationException || FirestoreCacheConfigurator.isOfflineThrowable(timeoutEx))
        assertTrue(FirestoreCacheConfigurator.isOfflineThrowable(timeoutEx))
        assertTrue(
            FirestoreCacheConfigurator.isOfflineThrowable(
                IllegalStateException("Client is offline", RuntimeException("unavailable"))
            )
        )
        assertFalse(
            FirestoreCacheConfigurator.isOfflineThrowable(
                IllegalArgumentException("Invalid student name")
            )
        )
    }

    @Test
    fun `AttendanceMarkingHelper LEAVE filter includes APPROVED_LEAVE so counts reconcile`() {
        val students = listOf(
            Student(id = "s1", name = "Aarav", className = "7", section = "E", rollNo = "1"),
            Student(id = "s2", name = "Amima", className = "7", section = "E", rollNo = "2"),
            Student(id = "s3", name = "Ayush", className = "7", section = "E", rollNo = "3"),
            Student(id = "s4", name = "Netik", className = "7", section = "E", rollNo = "4")
        )
        val statusMap = mapOf(
            "s1" to AttendanceStatus.PRESENT,
            "s2" to AttendanceStatus.ABSENT,
            "s3" to AttendanceStatus.LEAVE,
            "s4" to AttendanceStatus.APPROVED_LEAVE
        )

        val presentList = AttendanceMarkingHelper.filterStudents(students, statusMap, "", AttendanceFilterMode.PRESENT)
        val absentList = AttendanceMarkingHelper.filterStudents(students, statusMap, "", AttendanceFilterMode.ABSENT)
        val leaveList = AttendanceMarkingHelper.filterStudents(students, statusMap, "", AttendanceFilterMode.LEAVE)

        assertEquals(listOf("s1"), presentList.map { it.id })
        assertEquals(listOf("s2"), absentList.map { it.id })
        assertEquals(listOf("s3", "s4"), leaveList.map { it.id })
        assertEquals(students.size, presentList.size + absentList.size + leaveList.size)
    }
}
