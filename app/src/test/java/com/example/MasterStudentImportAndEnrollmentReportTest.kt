package com.example

import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.UdiseStatus
import com.example.util.StudentEnrollmentExportHelper
import com.example.util.StudentEnrollmentReportHelper
import com.example.util.StudentImportHelper
import com.example.util.StudentReconciliationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MasterStudentImportAndEnrollmentReportTest {

    private fun resolveMasterCsvFile(): File {
        val candidates = listOf(
            File("src/main/assets/sandipani_master_students_2026.csv"),
            File("app/src/main/assets/sandipani_master_students_2026.csv")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Bundled master CSV not found in ${candidates.map { it.absolutePath }}")
    }

    @Test
    fun parseBundledMasterCsv_parsesAll2399StudentsWithLkgUkgSectionFAndMaskedIdsIntact() {
        val csvFile = resolveMasterCsvFile()
        val raw = csvFile.inputStream().use { stream ->
            StudentImportHelper.readSpreadsheetFromStream(csvFile.name, isExcel = false, inputStream = stream).getOrThrow()
        }
        val parsed = StudentImportHelper.buildStudentsWithMapping(csvFile.name, raw.dataRows, raw.autoMapping)

        assertEquals(2399, parsed.validStudents.size)
        assertEquals(0, parsed.skippedRowsCount)

        val boys = parsed.validStudents.count { it.gender == StudentGender.MALE.name }
        val girls = parsed.validStudents.count { it.gender == StudentGender.FEMALE.name }
        assertEquals(1168, boys)
        assertEquals(1231, girls)

        assertEquals(103, parsed.validStudents.count { it.className == "LKG" })
        assertEquals(93, parsed.validStudents.count { it.className == "UKG" })
        assertEquals(71, parsed.validStudents.count { it.section == "F" })
        assertEquals(42, parsed.validStudents.count { it.className == "9" && it.section == "F" })
        assertEquals(29, parsed.validStudents.count { it.className == "11" && it.section == "F" })

        // Masked mobile / Aadhaar / APAAR are preserved cleanly (not truncated to 4 digits)
        val firstWithMobile = parsed.validStudents.first { it.mobileNumber.isNotBlank() }
        assertTrue("Expected masked mobile length 10, got ${firstWithMobile.mobileNumber}", firstWithMobile.mobileNumber.length == 10)
        assertTrue(firstWithMobile.mobileNumber.contains('*'))

        val firstWithAadhaar = parsed.validStudents.first { it.aadhaarNumber.isNotBlank() }
        assertEquals(12, firstWithAadhaar.aadhaarNumber.length)
        assertTrue(firstWithAadhaar.aadhaarNumber.contains('*'))

        // Placeholder '0000' scholar numbers must be cleaned to blank
        assertTrue(parsed.validStudents.none { it.scholarNo == "0000" || it.scholarNo == "00" })
    }

    @Test
    fun reconcileBundledMasterCsv_againstEmptyDb_addsAll2399StudentsWithoutFalseDuplicates() {
        val csvFile = resolveMasterCsvFile()
        val raw = csvFile.inputStream().use { stream ->
            StudentImportHelper.readSpreadsheetFromStream(csvFile.name, isExcel = false, inputStream = stream).getOrThrow()
        }
        val parsed = StudentImportHelper.buildStudentsWithMapping(csvFile.name, raw.dataRows, raw.autoMapping)

        val plan = StudentReconciliationEngine.reconcile(
            existingStudents = emptyList(),
            importedStudents = parsed.validStudents,
            sourceFileName = csvFile.name,
            authoritativeMaster = true
        )

        assertEquals(2399, plan.newStudentsToAdd.size)
        assertEquals(0, plan.updatesToApply.size)
        assertEquals(0, plan.report.duplicateRecordsDetectedCount)
        assertEquals(0, plan.report.manualReviewRequiredCount)
        assertEquals(2399, plan.report.totalDatabaseStudentsAfter)
        assertTrue("LKG" in plan.discoveredClassSections.keys)
        assertTrue("UKG" in plan.discoveredClassSections.keys)
        assertTrue("F" in plan.discoveredClassSections["9"].orEmpty())
        assertTrue("F" in plan.discoveredClassSections["11"].orEmpty())
    }

    @Test
    fun reconcileAuthoritativeMaster_updatesGenderSectionCategory_andProtectsRealUnmaskedNumbers() {
        val existing = listOf(
            Student(
                id = "stu_existing_1",
                scholarNo = "1234",
                name = "ANANYA SHARMA",
                fatherName = "RAJESH SHARMA",
                motherName = "",
                className = "9",
                section = "A", // Wrong old section — should update to F
                gender = StudentGender.MALE.name, // Wrong old gender — should update to FEMALE
                category = StudentCategory.OBC.name, // Wrong old category — should update to GEN
                mobileNumber = "9876543210", // Real unmasked mobile — MUST NOT be overwritten by 98******10!
                aadhaarNumber = "123456789012", // Real unmasked Aadhaar — MUST NOT be overwritten by ********9012!
                udiseStatus = UdiseStatus.PROFILE_INCOMPLETE.name
            ),
            Student(
                id = "stu_other_wing",
                scholarNo = "1234", // Cross-wing reused scholar number for a completely different student!
                name = "VIKRAM PATEL",
                fatherName = "SURESH PATEL",
                className = "LKG",
                section = "A",
                gender = StudentGender.MALE.name
            )
        )

        val imported = listOf(
            Student(
                scholarNo = "1234",
                rollNo = "12",
                name = "ANANYA SHARMA",
                fatherName = "RAJESH SHARMA",
                motherName = "SUNITA SHARMA",
                dateOfBirth = "15/06/2011",
                className = "9",
                section = "F",
                gender = StudentGender.FEMALE.name,
                category = StudentCategory.GEN.name,
                bloodGroup = "B+",
                mobileNumber = "98******10",
                aadhaarNumber = "********9012",
                apaarId = "********5511",
                udiseStatus = UdiseStatus.COMPLETED.name
            ),
            Student(
                scholarNo = "0000", // Placeholder scholar no — must be added as brand-new student cleanly
                name = "NEW STUDENT",
                fatherName = "MOHAN VERMA",
                className = "UKG",
                section = "E",
                gender = StudentGender.FEMALE.name,
                category = StudentCategory.SC.name,
                mobileNumber = "79******24"
            )
        )

        val plan = StudentReconciliationEngine.reconcile(
            existingStudents = existing,
            importedStudents = imported,
            sourceFileName = "sandipani_master_students_2026.csv",
            authoritativeMaster = true
        )

        assertEquals(1, plan.updatesToApply.size)
        assertEquals(1, plan.newStudentsToAdd.size)
        assertEquals(0, plan.report.manualReviewRequiredCount)

        val (matchedOld, merged) = plan.updatesToApply.first()
        assertEquals("stu_existing_1", matchedOld.id)
        assertEquals("stu_existing_1", merged.id)
        assertEquals("F", merged.section)
        assertEquals(StudentGender.FEMALE.name, merged.gender)
        assertEquals(StudentCategory.GEN.name, merged.category)
        assertEquals("SUNITA SHARMA", merged.motherName)
        assertEquals("B+", merged.bloodGroup)
        assertEquals(UdiseStatus.COMPLETED.name, merged.udiseStatus)
        // Real unmasked values preserved!
        assertEquals("9876543210", merged.mobileNumber)
        assertEquals("123456789012", merged.aadhaarNumber)
        // Blank APAAR filled from incoming masked value
        assertEquals("********5511", merged.apaarId)
    }

    @Test
    fun enrollmentReportHelper_computesExactClassSectionGenderCountsForAll2399Students() {
        val csvFile = resolveMasterCsvFile()
        val raw = csvFile.inputStream().use { stream ->
            StudentImportHelper.readSpreadsheetFromStream(csvFile.name, isExcel = false, inputStream = stream).getOrThrow()
        }
        val students = StudentImportHelper.buildStudentsWithMapping(csvFile.name, raw.dataRows, raw.autoMapping).validStudents

        val summary = StudentEnrollmentReportHelper.buildSummary(students)

        assertEquals(2399, summary.grandTotal)
        assertEquals(1168, summary.grandBoys)
        assertEquals(1231, summary.grandGirls)
        assertEquals(0, summary.grandOther)
        assertEquals(14, summary.totalClasses)
        assertEquals("LKG", summary.classGroups[0].className)
        assertEquals("UKG", summary.classGroups[1].className)
        assertEquals("12", summary.classGroups.last().className)

        // Verify Class 9 Section F and Class 11 Section F
        val class9 = summary.classGroups.first { it.className == "9" }
        assertEquals(278, class9.totalStudents)
        assertEquals(42, class9.sections.first { it.section == "F" }.totalCount)

        val class11 = summary.classGroups.first { it.className == "11" }
        assertEquals(223, class11.totalStudents)
        assertEquals(29, class11.sections.first { it.section == "F" }.totalCount)

        // Verify filtered summary for Class 9 Section F
        val filtered9F = StudentEnrollmentReportHelper.buildSummary(students, filterClass = "9", filterSection = "F")
        assertEquals(42, filtered9F.grandTotal)
        assertEquals(1, filtered9F.totalClasses)
        assertEquals(1, filtered9F.totalSections)

        // Verify tabular export rows include header, sections, subtotals, and grand total
        val tabularRows = StudentEnrollmentExportHelper.buildTabularRows(summary)
        assertTrue(tabularRows.size == 1 + summary.totalSections + summary.totalClasses + 1)
        assertEquals("2399", tabularRows.last()[5])
        assertEquals("1168", tabularRows.last()[2])
        assertEquals("1231", tabularRows.last()[3])
        assertFalse(tabularRows.any { it.size != 11 })
    }
}
