package com.example

import com.example.data.model.MinorityCommunity
import com.example.data.model.Student
import com.example.data.model.StudentGender
import com.example.util.DirectoryQuickFilter
import com.example.util.MinorityIdentificationEngine
import com.example.util.MinorityMatchConfidence
import com.example.util.MinorityReportFilter
import com.example.util.MinorityReportHelper
import com.example.util.MinorityWingGroup
import com.example.util.StudentDirectoryFilterHelper
import com.example.util.StudentImportField
import com.example.util.StudentImportHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MinorityModuleTest {

    private fun sampleStudent(
        id: String,
        name: String,
        father: String = "",
        mother: String = "",
        className: String = "10",
        section: String = "A",
        gender: StudentGender = StudentGender.MALE,
        category: String = "OBC",
        isMinority: Boolean = false,
        minorityCommunity: String = ""
    ) = Student(
        id = id,
        name = name,
        fatherName = father,
        motherName = mother,
        className = className,
        section = section,
        gender = gender.name,
        category = category,
        isMinority = isMinority,
        minorityCommunity = minorityCommunity
    )

    @Test
    fun autoIdentifyEngine_matchesEnglishAndHindiMuslimNames_andAvoidsFalsePositives() {
        val students = listOf(
            sampleStudent("1", "Mohammad Faizan Khan", "Abdul Rashid Khan", "Shabana Bano"),
            sampleStudent("2", "फातिमा मंसूरी", "मो. इरफान मंसूरी", "तबस्सुम खातून", gender = StudentGender.FEMALE),
            sampleStudent("3", "Zoya Siddiqui", "Salman Siddiqui", "Ayesha Begum", gender = StudentGender.FEMALE),
            sampleStudent("4", "Already Tagged", "Irfan Shaikh", "Sana Bi", isMinority = true, minorityCommunity = MinorityCommunity.MUSLIM.name),
            // Ambiguous / Non-Muslim names that MUST NOT trigger false positives
            sampleStudent("5", "Aarav Sharma", "Rajesh Sharma", "Sunita Sharma"),
            sampleStudent("6", "Kiran Shah", "Suresh Shah", "Neha Shah"),
            sampleStudent("7", "Aman Verma", "Karan Verma", "Suman Verma"),
            sampleStudent("8", "Aryan Patel", "Raj Patel", "Kavita Patel")
        )

        val scan = MinorityIdentificationEngine.scanStudents(students)
        assertEquals(8, scan.totalScanned)
        assertEquals(4, scan.totalMatches)
        assertEquals(1, scan.alreadyTaggedCount)
        assertEquals(3, scan.pendingHighConfidenceCount)
        assertEquals(0, scan.pendingMediumConfidenceCount)

        val matchedIds = scan.candidates.map { it.student.id }.toSet()
        assertTrue(matchedIds.containsAll(listOf("1", "2", "3", "4")))
        assertFalse(matchedIds.contains("5"))
        assertFalse(matchedIds.contains("6"))
        assertFalse(matchedIds.contains("7"))
        assertFalse(matchedIds.contains("8"))

        val hindiMatch = scan.candidates.first { it.student.id == "2" }
        assertEquals(MinorityMatchConfidence.HIGH, hindiMatch.confidence)
        assertFalse(hindiMatch.alreadyTaggedMuslim)
        assertTrue(hindiMatch.matchReasons.isNotEmpty())
    }

    @Test
    fun studentDirectoryFilterHelper_filtersMinorityPillsAccurately() {
        val students = listOf(
            sampleStudent("1", "Ayaan Khan", category = "OBC", isMinority = true, minorityCommunity = MinorityCommunity.MUSLIM.name),
            sampleStudent("2", "Rishabh Jain", category = "GEN", isMinority = true, minorityCommunity = MinorityCommunity.JAIN.name),
            sampleStudent("3", "Harpreet Kaur", category = "GEN", isMinority = true, minorityCommunity = MinorityCommunity.SIKH.name, gender = StudentGender.FEMALE),
            sampleStudent("4", "Rohan Verma", category = "OBC", isMinority = false, minorityCommunity = "")
        )

        assertEquals(3, StudentDirectoryFilterHelper.filterAndSort(students, quickFilter = DirectoryQuickFilter.MINORITY_ONLY).size)
        assertEquals(listOf("1"), StudentDirectoryFilterHelper.filterAndSort(students, quickFilter = DirectoryQuickFilter.MUSLIM).map { it.id })
        assertEquals(setOf("2", "3"), StudentDirectoryFilterHelper.filterAndSort(students, quickFilter = DirectoryQuickFilter.OTHER_MINORITY).map { it.id }.toSet())
        assertEquals(listOf("4"), StudentDirectoryFilterHelper.filterAndSort(students, quickFilter = DirectoryQuickFilter.NON_MINORITY).map { it.id })
        assertTrue(StudentDirectoryFilterHelper.matchesQuery(students[0], "muslim"))
        assertTrue(StudentDirectoryFilterHelper.matchesQuery(students[1], "अल्पसंख्यक"))
    }

    @Test
    fun studentImportHelper_mapsAndParsesMinorityColumnsSeparatelyFromSocialCategory() {
        val headers = listOf("Student Name", "Class", "Section", "Category", "Is Minority", "Minority Community")
        val mapping = StudentImportHelper.autoMapHeaders(headers)

        assertEquals(StudentImportField.NAME, mapping[0])
        assertEquals(StudentImportField.CATEGORY, mapping[3])
        assertEquals(StudentImportField.IS_MINORITY, mapping[4])
        assertEquals(StudentImportField.MINORITY_COMMUNITY, mapping[5])

        val rows = listOf(
            listOf("Rehan Qureshi", "10", "A", "OBC", "Yes", "Muslim"),
            listOf("Mahavir Jain", "10", "A", "GEN", "हाँ", "जैन"),
            listOf("Priya Sharma", "10", "A", "GEN", "No", "Not Applicable")
        )
        val parsed = StudentImportHelper.buildStudentsWithMapping("test.csv", rows, mapping)
        assertEquals(3, parsed.validStudents.size)

        val s0 = parsed.validStudents[0]
        assertEquals("OBC", s0.category) // Social category preserved separately
        assertTrue(s0.isMinority)
        assertEquals(MinorityCommunity.MUSLIM.name, s0.minorityCommunity)

        val s1 = parsed.validStudents[1]
        assertEquals("GEN", s1.category)
        assertTrue(s1.isMinority)
        assertEquals(MinorityCommunity.JAIN.name, s1.minorityCommunity)

        val s2 = parsed.validStudents[2]
        assertEquals("GEN", s2.category)
        assertFalse(s2.isMinority)
        assertEquals("", s2.minorityCommunity)
    }

    @Test
    fun minorityReportHelper_computesLiveKpisWingSubtotalsAndRegister() {
        val students = listOf(
            sampleStudent("1", "Ayaan Khan", className = "5", section = "A", gender = StudentGender.MALE, category = "OBC", isMinority = true, minorityCommunity = MinorityCommunity.MUSLIM.name),
            sampleStudent("2", "Sana Khan", className = "5", section = "A", gender = StudentGender.FEMALE, category = "OBC", isMinority = true, minorityCommunity = MinorityCommunity.MUSLIM.name),
            sampleStudent("3", "Rohan Sharma", className = "5", section = "A", gender = StudentGender.MALE, category = "GEN", isMinority = false),
            sampleStudent("4", "Siddharth Jain", className = "10", section = "B", gender = StudentGender.MALE, category = "GEN", isMinority = true, minorityCommunity = MinorityCommunity.JAIN.name),
            sampleStudent("5", "Zoya Ansari", className = "10", section = "B", gender = StudentGender.FEMALE, category = "OBC", isMinority = true, minorityCommunity = MinorityCommunity.MUSLIM.name)
        )

        val report = MinorityReportHelper.buildReport(students)
        assertEquals(5, report.kpis.totalEnrolled)
        assertEquals(4, report.kpis.totalMinority)
        assertEquals(2, report.kpis.totalMinorityBoys)
        assertEquals(2, report.kpis.totalMinorityGirls)
        assertEquals(80.0, report.kpis.minorityPercent, 0.01)
        assertEquals(3, report.kpis.muslimTotal)
        assertEquals(1, report.kpis.muslimBoys)
        assertEquals(2, report.kpis.muslimGirls)
        assertEquals(1, report.kpis.otherMinorityTotal)
        assertEquals(1, report.kpis.communityCounts[MinorityCommunity.JAIN])

        assertEquals(2, report.wingSections.size)
        assertEquals(MinorityWingGroup.PRIMARY, report.wingSections[0].wing)
        assertEquals(MinorityWingGroup.HIGH_SCHOOL, report.wingSections[1].wing)
        assertEquals(4, report.registerEntries.size)

        // Verify filtered register (Muslim Girls only)
        val girlsReport = MinorityReportHelper.buildReport(
            allStudents = students,
            filter = MinorityReportFilter(
                gender = StudentGender.FEMALE,
                community = MinorityCommunity.MUSLIM
            )
        )
        assertEquals(2, girlsReport.registerEntries.size)
        assertEquals(setOf("2", "5"), girlsReport.registerEntries.map { it.student.id }.toSet())
    }
}
