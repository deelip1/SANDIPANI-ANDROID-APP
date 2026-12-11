package com.example

import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.SchoolWing
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.util.SandipaniMasterTimetableSeed
import com.example.util.TimetableAutoGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WingWiseTimetableCrossWingTest {

    private fun defaultConfig(): TimetableConfig = TimetableConfig(
        fixedSixDayMode = true,
        workingDays = SchoolDayOfWeek.entries.map { it.name },
        periodsPerDay = 7,
        fixedSchoolWidePeriod = 7,
        fixedSchoolWideLabel = SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_SUBJECT,
        maxTeacherPeriodsPerDay = 6,
        maxTeacherPeriodsPerWeek = 36
    )

    @Test
    fun allFiveSchoolWings_mapClassesAccurately() {
        assertEquals(5, SchoolWing.entries.size)
        assertEquals(SchoolWing.PRE_PRIMARY, SchoolWing.wingForClass("Nursery"))
        assertEquals(SchoolWing.PRE_PRIMARY, SchoolWing.wingForClass("KG-2"))
        assertEquals(SchoolWing.PRIMARY, SchoolWing.wingForClass("1"))
        assertEquals(SchoolWing.PRIMARY, SchoolWing.wingForClass("5"))
        assertEquals(SchoolWing.MIDDLE, SchoolWing.wingForClass("6"))
        assertEquals(SchoolWing.MIDDLE, SchoolWing.wingForClass("8"))
        assertEquals(SchoolWing.HIGH_SCHOOL, SchoolWing.wingForClass("9"))
        assertEquals(SchoolWing.HIGH_SCHOOL, SchoolWing.wingForClass("10"))
        assertEquals(SchoolWing.HIGHER_SECONDARY, SchoolWing.wingForClass("11"))
        assertEquals(SchoolWing.HIGHER_SECONDARY, SchoolWing.wingForClass("12"))
    }

    @Test
    fun crossWingCellValidation_detectsClashAcrossWingsWithMixedIdentitiesAndAnyWorkingDay() {
        val cfg = defaultConfig()
        // Teacher Ramesh Verma is scheduled in High School (9A) on Wednesday P2 using authUid + employeeId
        val existing = listOf(
            TimetableEntry(
                id = "e1",
                className = "9",
                section = "A",
                dayOfWeek = SchoolDayOfWeek.WEDNESDAY.name,
                periodNumber = 2,
                subjectName = "Maths",
                teacherUserId = "TR042",
                teacherAuthUid = "uid_ramesh_42",
                teacherName = "Ramesh Verma"
            )
        )

        // Attempt to assign the SAME teacher in Middle Wing (6A) at P2 using only teacherUserId (authUid blank)
        val clashById = TimetableAutoGenerator.validateGlobalCrossWingCellAssignment(
            allEntries = existing,
            config = cfg,
            targetClassName = "6",
            targetSection = "A",
            periodNumber = 2,
            teacherAuthUid = "",
            teacherUserId = "TR042",
            teacherName = "Ramesh Verma"
        )
        assertNotNull("Expected cross-wing clash between Middle 6A and High School 9A", clashById)
        assertTrue(clashById!!.contains("Cross-Wing"))
        assertTrue(clashById.contains("9A"))

        // Assigning the same teacher in Middle Wing (6A) at P3 (different period) must be 0-clash
        val freeSlot = TimetableAutoGenerator.validateGlobalCrossWingCellAssignment(
            allEntries = existing,
            config = cfg,
            targetClassName = "6",
            targetSection = "A",
            periodNumber = 3,
            teacherAuthUid = "",
            teacherUserId = "TR042",
            teacherName = "Ramesh Verma"
        )
        assertNull("P3 should be free across all 5 wings", freeSlot)
    }

    @Test
    fun fixedMasterGridValidation_tracksCrossWingClashesPerWing_andIgnoresSchoolWideLockedDakshata() {
        val cfg = defaultConfig()
        val entries = listOf(
            // Legitimate cross-wing teaching (P1 in Primary 3A, P2 in Higher Secondary 12A)
            TimetableEntry(
                id = "p1_3a", className = "3", section = "A",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name, periodNumber = 1,
                subjectName = "English", teacherUserId = "TR010", teacherAuthUid = "uid_10", teacherName = "Sunita Sharma"
            ),
            TimetableEntry(
                id = "p2_12a", className = "12", section = "A",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name, periodNumber = 2,
                subjectName = "English", teacherUserId = "TR010", teacherAuthUid = "", teacherName = "Sunita Sharma"
            ),
            // School-wide P7 दक्षता across multiple wings must NEVER be treated as a clash
            TimetableEntry(
                id = "p7_3a", className = "3", section = "A",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name, periodNumber = 7,
                subjectName = SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_SUBJECT,
                teacherUserId = SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_CODE,
                teacherName = SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_TEACHER
            ),
            TimetableEntry(
                id = "p7_12a", className = "12", section = "A",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name, periodNumber = 7,
                subjectName = SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_SUBJECT,
                teacherUserId = SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_CODE,
                teacherName = SandipaniMasterTimetableSeed.SCHOOL_WIDE_DAKSHATA_TEACHER
            )
        )

        val cleanSummary = TimetableAutoGenerator.validateFixedMasterGridClashes(entries, cfg)
        assertTrue("Expected 0 clashes before adding double-booking", cleanSummary.isZeroClash)
        assertEquals(0, cleanSummary.crossWingClashCount)
        assertEquals(1, TimetableAutoGenerator.countCrossWingTeachers(entries, cfg))
        assertEquals(
            setOf(SchoolWing.PRIMARY, SchoolWing.HIGHER_SECONDARY),
            TimetableAutoGenerator.wingsTaughtByTeacher(entries, cfg, "uid_10", "TR010", "Sunita Sharma")
        )

        // Now introduce a cross-wing clash between Pre-Primary (LKG-A) and Primary (3A) at P1
        val clashedEntries = entries + TimetableEntry(
            id = "p1_lkg", className = "LKG", section = "A",
            dayOfWeek = SchoolDayOfWeek.MONDAY.name, periodNumber = 1,
            subjectName = "Rhymes", teacherUserId = "TR010", teacherAuthUid = "", teacherName = "Sunita Sharma"
        )
        val clashSummary = TimetableAutoGenerator.validateFixedMasterGridClashes(clashedEntries, cfg)
        assertEquals(1, clashSummary.teacherClashCount)
        assertEquals(1, clashSummary.crossWingClashCount)
        assertEquals(1, clashSummary.wingClashCounts[SchoolWing.PRE_PRIMARY])
        assertEquals(1, clashSummary.wingClashCounts[SchoolWing.PRIMARY])
        assertNull(clashSummary.wingClashCounts[SchoolWing.HIGHER_SECONDARY])
    }

    @Test
    fun wingScopedFixedSixDayGeneration_locksOtherWingsAndGuaranteesZeroCrossWingClashes() {
        val cfg = defaultConfig()
        // Teacher T1 is already busy in High School (10A) at P1 & P2 and in Primary (4A) at P3 across Mon–Sat
        val lockedOtherWingEntries = SchoolDayOfWeek.entries.flatMap { day ->
            listOf(
                TimetableEntry(
                    id = "hs1_${day.name}", className = "10", section = "A",
                    dayOfWeek = day.name, periodNumber = 1, subjectName = "Science",
                    teacherUserId = "TR101", teacherAuthUid = "uid_t1", teacherName = "Anita Joshi"
                ),
                TimetableEntry(
                    id = "hs2_${day.name}", className = "10", section = "B",
                    dayOfWeek = day.name, periodNumber = 2, subjectName = "Science",
                    teacherUserId = "TR101", teacherAuthUid = "uid_t1", teacherName = "Anita Joshi"
                ),
                TimetableEntry(
                    id = "pr3_${day.name}", className = "4", section = "A",
                    dayOfWeek = day.name, periodNumber = 3, subjectName = "EVS",
                    teacherUserId = "TR101", teacherAuthUid = "", teacherName = "Anita Joshi"
                )
            )
        }

        // Now auto-generate ONLY Middle Wing (6A, 7A) where Anita Joshi (with blank authUid!) teaches Science
        val middleMappings = listOf(
            TeacherSubjectMapping(
                id = "m1", className = "6", section = "A", subjectName = "Science",
                teacherUserId = "TR101", teacherAuthUid = "", teacherName = "Anita Joshi", active = true
            ),
            TeacherSubjectMapping(
                id = "m2", className = "7", section = "A", subjectName = "Science",
                teacherUserId = "TR101", teacherAuthUid = "", teacherName = "Anita Joshi", active = true
            ),
            TeacherSubjectMapping(
                id = "m3", className = "6", section = "A", subjectName = "Hindi",
                teacherUserId = "TR102", teacherAuthUid = "uid_t2", teacherName = "Rajesh Tiwari", active = true
            )
        )

        val result = TimetableAutoGenerator.generateFixedSixDayMasterTimetable(
            mappings = middleMappings,
            config = cfg,
            existingEntries = lockedOtherWingEntries,
            targetWing = SchoolWing.MIDDLE
        )

        assertTrue("Generated Middle Wing timetable must have 0 clashes across all 5 wings", result.isConflictFree)
        val anitaMiddlePeriods = result.generatedSlots
            .filter { it.teacherUserId == "TR101" }
            .map { it.periodNumber }
            .toSet()
        assertEquals("Anita Joshi should be scheduled in 2 distinct Middle Wing periods", 2, anitaMiddlePeriods.size)
        assertTrue("P1, P2, P3 locked in other wings must NEVER be reused", (anitaMiddlePeriods intersect setOf(1, 2, 3)).isEmpty())
        assertTrue("Scheduled periods must be in P4..P6", anitaMiddlePeriods.all { it in 4..6 })
    }
}
