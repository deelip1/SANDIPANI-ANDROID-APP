package com.example

import com.example.data.model.AccountStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.DAKSHATA_DEFAULT_SECTIONS
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.RegisteredUser
import com.example.data.model.SCHOOL_SECTIONS
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.data.model.StaffRole
import com.example.data.model.StaffServiceStatus
import com.example.data.model.Student
import com.example.data.model.TeacherSubjectMapping
import com.example.util.SectionEAnomalyType
import com.example.util.StudentBackupSnapshotStore
import com.example.util.StudentImportHelper
import com.example.util.StudentReconciliationEngine
import com.example.util.StudentSectionEAnalyzer
import com.example.util.TeacherActivationStatus
import com.example.util.TeacherDirectoryMerger
import com.example.util.TeacherRecordSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StudentReconciliationAndTeacherMappingTest {

    @Test
    fun studentImportHelper_parsesSectionEAcrossFormats() {
        assertTrue("E" in SCHOOL_SECTIONS)
        assertEquals("E", StudentImportHelper.normalizeSection("E"))
        assertEquals("E", StudentImportHelper.normalizeSection("Section E"))
        assertEquals("E", StudentImportHelper.normalizeSection("Sec-E"))
        assertEquals("E", StudentImportHelper.normalizeSection("Class 6-E"))

        val (cls6, sec6) = StudentImportHelper.inferClassAndSectionFromLabel("Class 6-E")
        assertEquals("6", cls6)
        assertEquals("E", sec6)

        val (cls7, sec7) = StudentImportHelper.inferClassAndSectionFromLabel("Class 7 Section E")
        assertEquals("7", cls7)
        assertEquals("E", sec7)
    }

    @Test
    fun reconciliationEngine_fixesSectionE_preservesIdsAndNonBlankFields_andFlagsAmbiguous() {
        val existing = listOf(
            // Class 6 Section E student previously misassigned to Section A!
            Student(
                id = "doc_stu_6e_1",
                rollNo = "101",
                name = "Aarav Verma",
                className = "6",
                section = "A", // WRONG previously
                gender = "MALE",
                scholarNo = "SCH-601",
                fatherName = "Rajesh Verma",
                mobileNumber = "9876543210",
                aadhaarNumber = "123456789012"
            ),
            // Class 7 Section E student previously misassigned to Section B!
            Student(
                id = "doc_stu_7e_1",
                rollNo = "201",
                name = "Priya Sharma",
                className = "7",
                section = "B", // WRONG previously
                gender = "FEMALE",
                samagraId = "998877665",
                fatherName = "Suresh Sharma",
                mobileNumber = "9988776655"
            ),
            // Ambiguous same-name students with no unique IDs in import
            Student(
                id = "doc_ambig_1",
                rollNo = "1",
                name = "Rohit Patel",
                className = "5",
                section = "A",
                gender = "MALE",
                fatherName = "Mahesh Patel"
            ),
            Student(
                id = "doc_ambig_2",
                rollNo = "2",
                name = "Rohit Patel",
                className = "5",
                section = "B",
                gender = "MALE",
                fatherName = "Dinesh Patel"
            )
        )

        val importedSourceOfTruth = listOf(
            // Corrects Class 6-A -> Class 6-E, leaves mobile & Aadhaar blank in file -> MUST preserve existing valid mobile & Aadhaar!
            Student(
                rollNo = "101",
                name = "Aarav Verma",
                className = "6",
                section = "E",
                gender = "MALE",
                scholarNo = "SCH-601",
                fatherName = "Rajesh Verma",
                mobileNumber = "",
                aadhaarNumber = ""
            ),
            // Duplicate of Aarav in source file -> MUST detect & skip duplicate!
            Student(
                rollNo = "101",
                name = "Aarav Verma",
                className = "6",
                section = "E",
                gender = "MALE",
                scholarNo = "SCH-601",
                fatherName = "Rajesh Verma"
            ),
            // Corrects Class 7-B -> Class 7-E
            Student(
                rollNo = "201",
                name = "Priya Sharma",
                className = "7",
                section = "E",
                gender = "FEMALE",
                samagraId = "998877665",
                fatherName = "Suresh Sharma"
            ),
            // Brand new Class 7-E student
            Student(
                rollNo = "202",
                name = "Kavya Joshi",
                className = "7",
                section = "E",
                gender = "FEMALE",
                scholarNo = "SCH-702",
                fatherName = "Anil Joshi"
            ),
            // Ambiguous record (name matches two students with no unique ID / father name) -> MUST flag for manual review
            Student(
                rollNo = "",
                name = "Rohit Patel",
                className = "5",
                section = "C",
                gender = "MALE",
                fatherName = ""
            )
        )

        val plan = StudentReconciliationEngine.reconcile(
            existingStudents = existing,
            importedStudents = importedSourceOfTruth,
            existingClassSectionsMap = mapOf(
                "6" to listOf("A", "B", "C", "D"),
                "7" to listOf("A", "B", "C", "D")
            ),
            sourceFileName = "master_students_1_to_8.xlsx"
        )

        // 1. Existing student IDs preserved and moved to Section E
        assertEquals(2, plan.updatesToApply.size)
        val aaravUpdate = plan.updatesToApply.first { it.first.id == "doc_stu_6e_1" }.second
        assertEquals("doc_stu_6e_1", aaravUpdate.id)
        assertEquals("6", aaravUpdate.className)
        assertEquals("E", aaravUpdate.section)
        // Non-blank fields preserved when blank in import!
        assertEquals("9876543210", aaravUpdate.mobileNumber)
        assertEquals("123456789012", aaravUpdate.aadhaarNumber)

        val priyaUpdate = plan.updatesToApply.first { it.first.id == "doc_stu_7e_1" }.second
        assertEquals("doc_stu_7e_1", priyaUpdate.id)
        assertEquals("7", priyaUpdate.className)
        assertEquals("E", priyaUpdate.section)

        // 2. One genuinely new student added, duplicate skipped, ambiguous flagged
        assertEquals(1, plan.newStudentsToAdd.size)
        assertEquals("Kavya Joshi", plan.newStudentsToAdd.first().name)
        assertEquals(1, plan.report.duplicateRecordsDetectedCount)
        assertEquals(1, plan.report.manualReviewRequiredCount)

        // 3. Auto-created class-specific sections 6-E and 7-E separately
        assertTrue("Class 6 - Section E" in plan.report.autoCreatedClassSections)
        assertTrue("Class 7 - Section E" in plan.report.autoCreatedClassSections)
        assertTrue("E" in plan.discoveredClassSections["6"].orEmpty())
        assertTrue("E" in plan.discoveredClassSections["7"].orEmpty())

        // 4. Explicit Section E confirmation
        assertTrue(plan.report.sectionEVerification.allSectionEVerified)
        assertEquals(3, plan.report.sectionEVerification.totalAssignedToSectionE)
        assertEquals(2, plan.report.sectionEVerification.totalCorrectedToSectionE)
        val breakdownByClass = plan.report.sectionEVerification.perClassBreakdown.associateBy { it.className }
        assertEquals(1, breakdownByClass["6"]?.assignedToSectionECount)
        assertEquals(2, breakdownByClass["7"]?.assignedToSectionECount)
    }

    @Test
    fun backupSnapshotStore_savesAndRestoresStudentSnapshot() {
        val context = RuntimeEnvironment.getApplication()
        val students = listOf(
            Student(id = "stu_1", rollNo = "1", name = "Test Boy", className = "6", section = "A"),
            Student(id = "stu_2", rollNo = "2", name = "Test Girl", className = "7", section = "E")
        )
        val snapMeta = StudentBackupSnapshotStore.createSnapshot(context, students, "test_backup").getOrThrow()
        assertEquals(2, snapMeta.studentCount)

        val restored = StudentBackupSnapshotStore.readSnapshotStudents(context, snapMeta.fileName).getOrThrow()
        assertEquals(2, restored.size)
        assertEquals("stu_2", restored[1].id)
        assertEquals("E", restored[1].section)
    }

    @Test
    fun teacherDirectoryMerger_deduplicatesByNormalizedEmail_showsApprovedImportedBeforeActivation_andTracksDisabled() {
        val staffRecords = listOf(
            StaffRecord(
                id = "staff_1",
                ownerId = "owner_1",
                employeeCode = "EMP-01",
                fullName = "Anita Deshmukh",
                role = StaffRole.TEACHER.name,
                designation = "Middle Teacher",
                status = StaffServiceStatus.ACTIVE.name,
                email = "  Anita.Deshmukh@School.EDU ",
                mobileNumber = "9876500001"
            ),
            StaffRecord(
                id = "staff_2",
                ownerId = "owner_1",
                employeeCode = "EMP-02",
                fullName = "Former Teacher",
                role = StaffRole.TEACHER.name,
                designation = "Teacher",
                status = StaffServiceStatus.RESIGNED.name,
                email = "former@school.edu"
            )
        )
        val registeredUsers = listOf(
            RegisteredUser(
                userId = "EMP-01",
                ownerId = "owner_1",
                fullName = "Anita Deshmukh",
                email = "anita.deshmukh@school.edu",
                role = StaffRole.TEACHER.name,
                linkedAuthUid = "", // Not yet activated via Google Sign-In
                active = true
            )
        )
        val classTeachers = listOf(
            ClassTeacherAssignment(
                id = "ct_6e",
                ownerId = "owner_1",
                className = "6",
                section = "E",
                teacherUserId = "EMP-01",
                teacherEmail = "ANITA.DESHMUKH@SCHOOL.EDU",
                teacherName = "Anita Deshmukh",
                active = true
            )
        )
        val subjectMappings = listOf(
            TeacherSubjectMapping(
                id = "sub_7e_math",
                ownerId = "owner_1",
                teacherUserId = "EMP-01",
                teacherEmail = "anita.deshmukh@school.edu",
                teacherName = "Anita Deshmukh",
                subjectName = "Mathematics",
                className = "7",
                section = "E",
                active = true
            )
        )

        val merged = TeacherDirectoryMerger.merge(
            staffRecords = staffRecords,
            registeredUsers = registeredUsers,
            staffProfiles = emptyList<StaffProfile>(),
            registrations = emptyList(),
            classTeacherAssignments = classTeachers,
            teacherSubjectMappings = subjectMappings
        )

        // Exactly 2 unique records (no duplicate created for EMP-01 despite email casing/spaces!)
        assertEquals(2, merged.size)

        val anita = merged.first { it.normalizedEmail == "anita.deshmukh@school.edu" }
        assertEquals(TeacherRecordSource.IMPORTED_STAFF_FILE, anita.source)
        assertEquals(AccountStatus.APPROVED, anita.approvalStatus)
        assertTrue(anita.isApprovedAndActive)
        // Login activation tracked separately from approval!
        assertEquals(TeacherActivationStatus.NOT_YET_ACTIVATED, anita.activationStatus)
        assertTrue("Class 6-E" in anita.classTeacherSections)
        assertTrue("7-E" in anita.assignedClasses)
        assertTrue("Mathematics" in anita.assignedSubjects)

        val former = merged.first { it.normalizedEmail == "former@school.edu" }
        assertFalse(former.isActive)
        assertFalse(former.isApprovedAndActive)

        val summary = TeacherDirectoryMerger.buildUnifiedSummary(merged)
        assertEquals(2, summary.totalTeachers)
        assertEquals(1, summary.approvedActive)
        assertEquals(1, summary.inactive)
    }

    @Test
    fun schoolSettings_effectiveSectionsForClass_maintainsClassSpecificSections() {
        val settings = SchoolSettings(
            customSections = listOf("A", "B", "C", "D"),
            classSectionsMap = mapOf(
                "6" to listOf("A", "B", "C", "D", "E"),
                "7" to listOf("A", "B", "E")
            )
        )
        assertEquals(listOf("A", "B", "C", "D", "E"), settings.effectiveSectionsForClass("6"))
        assertEquals(listOf("A", "B", "E"), settings.effectiveSectionsForClass("7"))
        assertEquals(listOf("A", "B", "C", "D", "E"), settings.effectiveSectionsForClass("5"))
    }

    @Test
    fun sectionEAnalyzer_detectsAnomalies_preservesIdsAttendanceAndMarks_andBuildsClass1To8Report() {
        assertTrue("E" in DAKSHATA_DEFAULT_SECTIONS)

        val students = listOf(
            // Class 6: Unnormalized Section E string ("Section E")
            Student(
                id = "stu_6_unnorm",
                rollNo = "1",
                name = "Nikhil Joshi",
                className = "6",
                section = "Section E",
                gender = "MALE",
                scholarNo = "SC-601",
                mobileNumber = "9876540001"
            ),
            // Class 7: Duplicate roll collision inside Section A (Section E student misassigned to A)
            Student(
                id = "stu_7a_orig",
                rollNo = "5",
                name = "Riya Sen",
                className = "7",
                section = "A",
                gender = "FEMALE",
                scholarNo = "SC-701"
            ),
            Student(
                id = "stu_7e_misassigned",
                rollNo = "5",
                name = "Meera Verma",
                className = "7",
                section = "A",
                gender = "FEMALE",
                scholarNo = "SC-702",
                mobileNumber = "9876540002"
            ),
            // Class 8: Already correctly in Section E
            Student(
                id = "stu_8e_ok",
                rollNo = "10",
                name = "Karan Patel",
                className = "8",
                section = "E",
                gender = "MALE"
            )
        )

        val attendanceRecords = listOf(
            AttendanceRecord(
                id = "att_day_1",
                dateIso = "2026-08-01",
                className = "6",
                section = "Section E",
                entries = mapOf("stu_6_unnorm" to "PRESENT")
            ),
            AttendanceRecord(
                id = "att_day_2",
                dateIso = "2026-08-02",
                className = "7",
                section = "A",
                entries = mapOf("stu_7a_orig" to "PRESENT", "stu_7e_misassigned" to "PRESENT")
            ),
            AttendanceRecord(
                id = "att_day_3",
                dateIso = "2026-08-03",
                className = "7",
                section = "A",
                entries = mapOf("stu_7e_misassigned" to "ABSENT")
            )
        )

        val marksSheets = listOf(
            DakshataMarksSheet(
                id = "marks_7_math",
                examId = "exam_q1",
                className = "7",
                section = "A",
                entries = mapOf(
                    "stu_7e_misassigned" to mapOf("marks" to 44.0, "status" to "PRESENT")
                )
            )
        )

        val competencyRecords = listOf(
            DakshataCompetencyRecord(
                id = "comp_1",
                studentId = "stu_6_unnorm",
                className = "6",
                section = "Section E"
            )
        )

        val audit = StudentSectionEAnalyzer.analyze(
            students = students,
            attendanceRecords = attendanceRecords,
            dakshataMarksSheets = marksSheets,
            dakshataCompetencyRecords = competencyRecords
        )

        assertEquals(4, audit.totalStudentsIn1To8)
        assertEquals(2, audit.suspectedStudents.size)
        val unnormCandidate = audit.suspectedStudents.first { it.student.id == "stu_6_unnorm" }
        assertEquals(SectionEAnomalyType.UNNORMALIZED_SECTION_E, unnormCandidate.anomalyType)
        assertTrue(unnormCandidate.autoSelectByDefault)
        assertEquals(1, unnormCandidate.linkedData.attendanceDaysCount)
        assertEquals(1, unnormCandidate.linkedData.competencyRecordsCount)

        val rollCollisionCandidate = audit.suspectedStudents.first { it.student.id == "stu_7e_misassigned" }
        assertEquals(SectionEAnomalyType.DUPLICATE_ROLL_COLLISION, rollCollisionCandidate.anomalyType)
        assertEquals(2, rollCollisionCandidate.linkedData.attendanceDaysCount)
        assertEquals(1, rollCollisionCandidate.linkedData.examMarksEntriesCount)

        // Apply direct in-place correction moving both into Section E
        val plan = StudentSectionEAnalyzer.buildDirectCorrectionPlan(
            allStudents = students,
            targetSectionByStudentId = mapOf(
                "stu_6_unnorm" to "E",
                "stu_7e_misassigned" to "E"
            ),
            existingClassSectionsMap = mapOf(
                "6" to listOf("A", "B", "C", "D"),
                "7" to listOf("A", "B", "C", "D"),
                "8" to listOf("A", "B", "C", "D", "E")
            ),
            attendanceRecords = attendanceRecords,
            dakshataMarksSheets = marksSheets,
            dakshataCompetencyRecords = competencyRecords
        )

        // Verify exact ID preservation & non-section fields untouched
        assertEquals(2, plan.updatesToApply.size)
        val fixed6 = plan.updatesToApply.first { it.first.id == "stu_6_unnorm" }.second
        assertEquals("stu_6_unnorm", fixed6.id)
        assertEquals("E", fixed6.section)
        assertEquals("9876540001", fixed6.mobileNumber)

        val fixed7 = plan.updatesToApply.first { it.first.id == "stu_7e_misassigned" }.second
        assertEquals("stu_7e_misassigned", fixed7.id)
        assertEquals("7", fixed7.className)
        assertEquals("E", fixed7.section)
        assertEquals("9876540002", fixed7.mobileNumber)

        // Verify class-specific auto-created Section E entries
        assertTrue("Class 6 - Section E" in plan.report.autoCreatedClassSections)
        assertTrue("Class 7 - Section E" in plan.report.autoCreatedClassSections)

        // Verify exact preserved data-integrity counts
        assertEquals(2, plan.report.preservedStudentIdsCount)
        assertEquals(3, plan.report.preservedAttendanceLinksCount)
        assertEquals(1, plan.report.preservedExamMarksLinksCount)
        assertEquals(1, plan.report.preservedCompetencyLinksCount)

        // Verify Section E confirmation & formatted Class 1-8 report text
        assertTrue(plan.report.sectionEVerification.allSectionEVerified)
        assertEquals(3, plan.report.sectionEVerification.totalAssignedToSectionE)
        assertEquals(2, plan.report.sectionEVerification.totalCorrectedToSectionE)

        val reportText = StudentSectionEAnalyzer.formatVerificationReportText(plan.report, "Sandipani School")
        assertTrue(reportText.contains("STUDENT SECTION E VERIFICATION REPORT (CLASSES 1-8)"))
        assertTrue(reportText.contains("Linked Attendance Entries Preserved: 3"))
        assertTrue(reportText.contains("Linked Exam Marks Entries Preserved: 1"))
        assertTrue(reportText.contains("Class 7 - Section E: 1"))
    }
}
