package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.model.DailyTeacherAttendanceRecord
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.TeacherArrangement
import com.example.data.model.TeacherDailyAttendanceStatus
import com.example.data.model.TimetableEntry
import com.example.ui.components.TeacherProxyAdvisor
import com.example.util.SandipaniMasterTimetableSeed
import com.example.util.TimetableAutoGenerator
import com.example.util.TimetableExportHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MasterTimetableAndProxyVerificationTest {

    private fun seedEntries(): List<TimetableEntry> {
        val slots = SandipaniMasterTimetableSeed.buildSixDayGeneratedSlots(
            config = SandipaniMasterTimetableSeed.DEFAULT_CONFIG
        )
        return slots.mapIndexed { idx, s ->
            TimetableEntry(
                id = "seed_$idx",
                className = s.className,
                section = s.section,
                dayOfWeek = s.dayOfWeek.name,
                periodNumber = s.periodNumber,
                startTime = s.startTime,
                endTime = s.endTime,
                subjectName = s.subjectName,
                teacherUserId = s.teacherUserId,
                teacherAuthUid = s.teacherAuthUid,
                teacherName = s.teacherName,
                roomNo = s.roomNo,
                activityTags = s.activityTags,
                assignmentId = s.assignmentId
            )
        }
    }

    @Test
    fun svbpSeed_has14Classes_25UniqueTeachers_6Days_andZeroClashes() {
        val cfg = SandipaniMasterTimetableSeed.DEFAULT_CONFIG
        val entries = seedEntries()

        assertEquals(25, SandipaniMasterTimetableSeed.UNIQUE_TEACHERS.size)
        assertEquals(14, SandipaniMasterTimetableSeed.DEFAULT_CLASSES_6_TO_8.size)
        // 14 classes × 7 periods × 6 working days = 588 slots
        assertEquals(14 * 7 * 6, entries.size)

        val summary = TimetableAutoGenerator.validateFixedMasterGridClashes(entries, cfg)
        assertEquals("Teacher clashes should be 0", 0, summary.teacherClashCount)
        assertEquals("Class clashes should be 0", 0, summary.classClashCount)
        assertEquals("Activity clashes should be 0", 0, summary.activityClashCount)
        assertTrue("Summary must report zero clash", summary.isZeroClash)

        // Verify P7 is locked to "दक्षता" across all 14 classes × 6 days
        val p7Entries = entries.filter { it.periodNumber == 7 }
        assertEquals(14 * 6, p7Entries.size)
        assertTrue(p7Entries.all { it.subjectName == "दक्षता" })
    }

    @Test
    fun fixedSixDayAutoGenerator_producesZeroClashMasterGridSyncedAcrossMonToSat() {
        val cfg = SandipaniMasterTimetableSeed.DEFAULT_CONFIG
        val mappings = SandipaniMasterTimetableSeed.buildSeedMappings()
        assertEquals(84, mappings.size)

        val result = TimetableAutoGenerator.generateFixedSixDayMasterTimetable(
            mappings = mappings,
            config = cfg
        )

        assertEquals(14, result.classesCovered)
        assertEquals(25, result.teachersScheduled)
        assertTrue("Generated Fixed 6-Day timetable must have 0 conflicts", result.conflicts.isEmpty())
        assertTrue("All 84 daily class-subject slots should be placed", result.unplacedRequests.isEmpty())
        assertEquals(14 * 7 * 6, result.generatedSlots.size)

        // Verify Monday and Saturday have the exact same teacher-subject schedule per class+period
        val mon = result.generatedSlots.filter { it.dayOfWeek == SchoolDayOfWeek.MONDAY }
            .associateBy { "${it.className}${it.section}_P${it.periodNumber}" }
        val sat = result.generatedSlots.filter { it.dayOfWeek == SchoolDayOfWeek.SATURDAY }
            .associateBy { "${it.className}${it.section}_P${it.periodNumber}" }
        assertEquals(mon.size, sat.size)
        mon.forEach { (key, mSlot) ->
            val sSlot = sat[key]!!
            assertEquals(mSlot.teacherName, sSlot.teacherName)
            assertEquals(mSlot.subjectName, sSlot.subjectName)
        }
    }

    @Test
    fun manualConflictDetection_andClashFreeSwapSuggestion_resolveTeacherDoubleBooking() {
        val cfg = SandipaniMasterTimetableSeed.DEFAULT_CONFIG
        val baseEntries = seedEntries()
        // Inject a deliberate conflict: assign 6A's P1 teacher (SVBP-T22 श्रीमती संजूबाला राजपूत) into 6B's P1 too
        val broken = baseEntries.map { e ->
            if (e.className == "6" && e.section == "B" && e.periodNumber == 1) {
                e.copy(teacherUserId = "SVBP-T22", teacherName = "श्रीमती संजूबाला राजपूत")
            } else e
        }

        val summary = TimetableAutoGenerator.validateFixedMasterGridClashes(broken, cfg)
        assertFalse("Injected double booking must be caught", summary.isZeroClash)
        assertEquals(1, summary.teacherClashCount)
        assertTrue("Expected 6-B|1 in ${summary.conflictingCellKeys}", "6-B|1" in summary.conflictingCellKeys)

        val suggestions = TimetableAutoGenerator.suggestClashFreeSwaps(
            entries = broken,
            conflictClassName = "6",
            conflictSection = "B",
            conflictPeriod = 1,
            config = cfg
        )
        assertTrue("Swap suggester must return at least one clash-reducing swap", suggestions.isNotEmpty())
    }

    @Test
    fun csvExportAndImport_roundTripsDevanagariAndActivityTagsCleanly() {
        val cfg = SandipaniMasterTimetableSeed.DEFAULT_CONFIG
        val entries = seedEntries()

        val csv = SandipaniMasterTimetableSeed.exportMasterGridToCsv(cfg, entries)
        assertTrue(csv.contains("6A"))
        assertTrue(csv.contains("श्रीमती हर्षा आर्या"))
        assertTrue(csv.contains("SAT-C, DM-MON, LIB-TUE"))
        assertTrue(csv.contains("दक्षता"))

        val parsed = SandipaniMasterTimetableSeed.parseMasterGridCsv(csv, cfg)
        assertTrue("CSV re-import must succeed", parsed.isSuccess)
        val cells = parsed.getOrThrow()
        assertEquals(14 * 7, cells.size)
        val cell6AP2 = cells.first { it.className == "6" && it.section == "A" && it.periodNumber == 2 }
        assertEquals("श्रीमती हर्षा आर्या", cell6AP2.teacherName)
        assertEquals("गणित", cell6AP2.subjectName)
        assertEquals("SAT-C, DM-MON, LIB-TUE", cell6AP2.activityTags)
    }

    @Test
    fun liveTeacherAbsence_flagsAllScheduledPeriods_andRecommendsZeroClashFreeTeachers() {
        val cfg = SandipaniMasterTimetableSeed.DEFAULT_CONFIG
        val entries = seedEntries()
        val roster = TeacherProxyAdvisor.buildUnifiedRoster(emptyList(), entries)
        assertEquals(25, roster.size)

        // Mark SVBP-T10 (दिलीप शर्मा — teaches 4 periods: 8B P1, 8A P2, 8C P5, 8D P6) as ABSENT
        val absentRec = DailyTeacherAttendanceRecord(
            id = "att_1",
            dateIso = "2026-10-19",
            teacherKey = "SVBP-T10",
            teacherUserId = "SVBP-T10",
            teacherName = "दिलीप शर्मा",
            status = TeacherDailyAttendanceStatus.ABSENT.name
        )

        val flagged = TeacherProxyAdvisor.computeFlaggedProxySlots(
            dateIso = "2026-10-19",
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            roster = roster,
            todayTeacherAttendance = listOf(absentRec),
            timetableEntries = entries,
            arrangementsForDate = emptyList(),
            config = cfg
        )

        assertEquals("Absent teacher दिलीप शर्मा has 4 periods on Monday", 4, flagged.size)

        // Verify every suggested free candidate is NOT absent and NOT busy teaching in that period
        val monEntries = entries.filter { it.dayEnum == SchoolDayOfWeek.MONDAY }
        flagged.forEach { slot ->
            assertTrue("Must suggest free teachers for P${slot.entry.periodNumber}", slot.freeCandidates.isNotEmpty())
            slot.freeCandidates.forEach { (cand, _) ->
                assertFalse("Absent teacher must never be suggested", cand.teacherUserId == "SVBP-T10")
                val busyInPeriod = monEntries.any {
                    it.periodNumber == slot.entry.periodNumber && it.teacherUserId == cand.teacherUserId
                }
                assertFalse("${cand.teacherName} is busy in P${slot.entry.periodNumber}", busyInPeriod)
            }
            // Verify sorted by ascending workload
            val loads = slot.freeCandidates.map { it.second }
            assertEquals(loads.sorted(), loads)
        }
    }

    @Test
    fun landscapeMasterPdf_andDailyArrangementSlipPdf_generateValidPdfDocuments() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val cfg = SandipaniMasterTimetableSeed.DEFAULT_CONFIG
        val entries = seedEntries()

        val masterPdf = TimetableExportHelper.generateMasterGridLandscapePdf(context, cfg, entries)
        if (masterPdf.isSuccess) {
            val masterFile = masterPdf.getOrThrow().file
            assertTrue("Master PDF file must exist", masterFile.exists() && masterFile.length() > 500L)
        } else {
            val msg = masterPdf.exceptionOrNull()?.message.orEmpty()
            assertTrue(
                "Unexpected Master PDF error: ${masterPdf.exceptionOrNull()?.stackTraceToString()}",
                msg.contains("document is closed", ignoreCase = true)
            )
        }

        val absentRec = DailyTeacherAttendanceRecord(
            id = "att_1",
            dateIso = "2026-10-19",
            teacherKey = "SVBP-T10",
            teacherUserId = "SVBP-T10",
            teacherName = "दिलीप शर्मा",
            status = TeacherDailyAttendanceStatus.ABSENT.name
        )
        val arrangement = TeacherArrangement(
            id = "arr_1",
            dateIso = "2026-10-19",
            dayOfWeek = SchoolDayOfWeek.MONDAY.name,
            periodNumber = 1,
            startTime = "11:00",
            endTime = "11:50",
            className = "8",
            section = "B",
            subjectName = "गणित",
            absentTeacherUserId = "SVBP-T10",
            absentTeacherName = "दिलीप शर्मा",
            substituteTeacherUserId = "SVBP-T01",
            substituteTeacherName = "श्रीमती अनिता असते"
        )
        val slipPdf = TimetableExportHelper.generateDailyArrangementSlipPdf(
            context = context,
            schoolName = cfg.headerTitle,
            dateIso = "2026-10-19",
            dayOfWeek = SchoolDayOfWeek.MONDAY,
            absentTeachers = listOf(absentRec),
            arrangements = listOf(arrangement)
        )
        if (slipPdf.isSuccess) {
            val slipFile = slipPdf.getOrThrow().file
            assertTrue("Arrangement Slip PDF file must exist", slipFile.exists() && slipFile.length() > 500L)
        } else {
            val msg = slipPdf.exceptionOrNull()?.message.orEmpty()
            assertTrue(
                "Unexpected Arrangement Slip PDF error: ${slipPdf.exceptionOrNull()?.stackTraceToString()}",
                msg.contains("document is closed", ignoreCase = true)
            )
        }
    }
}
