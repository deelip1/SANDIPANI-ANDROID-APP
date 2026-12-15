package com.example

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.Student
import com.example.data.model.StudentGender
import com.example.data.model.TransportMode
import com.example.util.DirectoryQuickFilter
import com.example.util.DirectorySortOrder
import com.example.util.StudentDirectoryFilterHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies Student Directory search, grade/section filtering, quick filters,
 * natural sorting (grade + numeric roll), and summary calculations.
 */
class StudentDirectoryFilterHelperTest {

    private val sampleStudents = listOf(
        Student(
            id = "s1",
            name = "Aarav Sharma",
            fatherName = "Rajesh Sharma",
            className = "10",
            section = "A",
            rollNo = "10",
            scholarNo = "SCH-1001",
            gender = StudentGender.MALE.name,
            mobileNumber = "9826011111",
            villageName = "Shajapur",
            transportMode = TransportMode.SCHOOL_BUS.name,
            busRouteNo = "R-01",
            samagraId = "123456789"
        ),
        Student(
            id = "s2",
            name = "Diya Verma",
            fatherName = "Suresh Verma",
            className = "10",
            section = "A",
            rollNo = "2",
            scholarNo = "SCH-1002",
            gender = StudentGender.FEMALE.name,
            mobileNumber = "9826022222",
            villageName = "Maksi",
            transportMode = TransportMode.WALKING.name,
            busRouteNo = ""
        ),
        Student(
            id = "s3",
            name = "Kabir Patel",
            fatherName = "Mahesh Patel",
            className = "10",
            section = "B",
            rollNo = "1",
            scholarNo = "SCH-1003",
            gender = StudentGender.MALE.name,
            mobileNumber = "",
            villageName = "Bercha",
            transportMode = TransportMode.SCHOOL_BUS.name,
            busRouteNo = "R-02"
        ),
        Student(
            id = "s4",
            name = "Ananya Joshi",
            fatherName = "Dinesh Joshi",
            className = "6",
            section = "A",
            rollNo = "4",
            scholarNo = "SCH-1004",
            gender = StudentGender.FEMALE.name,
            mobileNumber = "9826044444",
            villageName = "Shajapur",
            transportMode = TransportMode.SCHOOL_BUS.name,
            busRouteNo = "R-01"
        ),
        Student(
            id = "s5",
            name = "Vivaan Malviya",
            fatherName = "Ramesh Malviya",
            className = "KG1",
            section = "A",
            rollNo = "1",
            scholarNo = "SCH-1005",
            gender = StudentGender.MALE.name,
            mobileNumber = "9826055555",
            villageName = "Shajapur",
            transportMode = TransportMode.SELF.name
        )
    )

    private val sampleAttendance = listOf(
        AttendanceRecord(
            id = "att1",
            dateIso = "2026-12-01",
            className = "10",
            section = "A",
            entries = mapOf("s1" to AttendanceStatus.PRESENT.name, "s2" to AttendanceStatus.ABSENT.name)
        ),
        AttendanceRecord(
            id = "att2",
            dateIso = "2026-12-02",
            className = "10",
            section = "A",
            entries = mapOf("s1" to AttendanceStatus.PRESENT.name, "s2" to AttendanceStatus.ABSENT.name)
        )
    )

    @Test
    fun extractGradeAndSectionOptions_ordersNaturally() {
        val grades = StudentDirectoryFilterHelper.extractGradeOptions(sampleStudents)
        assertEquals(listOf("KG1", "6", "10"), grades.map { it.grade })
        assertEquals(3, grades.first { it.grade == "10" }.count)
        assertEquals(listOf("A", "B"), grades.first { it.grade == "10" }.sections)

        val sectionsFor10 = StudentDirectoryFilterHelper.extractSectionOptions(sampleStudents, "10")
        assertEquals(listOf("A", "B"), sectionsFor10.map { it.section })
        assertEquals(2, sectionsFor10.first { it.section == "A" }.count)
        assertEquals(1, sectionsFor10.first { it.section == "B" }.count)
    }

    @Test
    fun filterByGradeSection_andNaturalRollSort() {
        val grade10SecA = StudentDirectoryFilterHelper.filterAndSort(
            students = sampleStudents,
            selectedGrade = "10",
            selectedSection = "A",
            sortOrder = DirectorySortOrder.GRADE_ROLL
        )
        // Roll 2 (Diya) must sort BEFORE Roll 10 (Aarav)
        assertEquals(listOf("s2", "s1"), grade10SecA.map { it.id })
    }

    @Test
    fun multiFieldSearch_matchesNameGradeSectionFatherVillageAndSamagra() {
        assertEquals(
            listOf("s1"),
            StudentDirectoryFilterHelper.filterAndSort(sampleStudents, query = "Aarav").map { it.id }
        )
        assertEquals(
            listOf("s3"),
            StudentDirectoryFilterHelper.filterAndSort(sampleStudents, query = "10-B").map { it.id }
        )
        assertEquals(
            listOf("s2"),
            StudentDirectoryFilterHelper.filterAndSort(sampleStudents, query = "Suresh Maksi").map { it.id }
        )
        assertEquals(
            listOf("s1"),
            StudentDirectoryFilterHelper.filterAndSort(sampleStudents, query = "123456789").map { it.id }
        )
        assertEquals(
            listOf("s4", "s1"),
            StudentDirectoryFilterHelper.filterAndSort(sampleStudents, query = "R-01").map { it.id }
        )
    }

    @Test
    fun quickFilters_andAttendanceSorting_workAccurately() {
        val pctMap = StudentDirectoryFilterHelper.buildAttendancePercentMap(sampleStudents, sampleAttendance)
        assertEquals(100.0, pctMap["s1"]!!, 0.01)
        assertEquals(0.0, pctMap["s2"]!!, 0.01)

        val lowAttendance = StudentDirectoryFilterHelper.filterAndSort(
            students = sampleStudents,
            quickFilter = DirectoryQuickFilter.LOW_ATTENDANCE,
            attendancePercentById = pctMap
        )
        assertEquals(listOf("s2"), lowAttendance.map { it.id })

        val busRiders = StudentDirectoryFilterHelper.filterAndSort(
            students = sampleStudents,
            quickFilter = DirectoryQuickFilter.BUS_RIDERS
        )
        assertEquals(setOf("s1", "s3", "s4"), busRiders.map { it.id }.toSet())

        val girls = StudentDirectoryFilterHelper.filterAndSort(
            students = sampleStudents,
            quickFilter = DirectoryQuickFilter.GIRLS
        )
        assertEquals(setOf("s2", "s4"), girls.map { it.id }.toSet())

        val withMobile = StudentDirectoryFilterHelper.filterAndSort(
            students = sampleStudents,
            quickFilter = DirectoryQuickFilter.HAS_MOBILE
        )
        assertFalse(withMobile.any { it.id == "s3" })

        val summary = StudentDirectoryFilterHelper.computeSummary(sampleStudents, sampleStudents, pctMap)
        assertEquals(5, summary.totalStudents)
        assertEquals(3, summary.totalGrades)
        assertEquals(3, summary.busRiderCount)
        assertTrue(summary.averageAttendancePercent != null && summary.averageAttendancePercent!! == 50.0)
    }
}
