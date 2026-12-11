package com.example

import com.example.data.model.AppNotification
import com.example.data.model.ExamShift
import com.example.data.model.ExamTermType
import com.example.data.model.PratibhaParvQuestionItem
import com.example.data.model.PratibhaParvSheet
import com.example.data.model.PratibhaParvStudentEntry
import com.example.data.model.SchoolWing
import com.example.data.model.Student
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TermExamSchedule
import com.example.util.PRATIBHA_CLASS_6_8_SUBJECTS
import com.example.util.PratibhaParvSchoolGradeSummaryEngine
import com.example.util.TermExaminationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TermExamAndFixesVerificationTest {

    @Test
    fun mpBoardGradesAndPassFail_calculatedAccurately() {
        val aPlus = TermExaminationEngine.calculateGradeAndStatus(92.0, 100.0, 33.0, false)
        assertEquals("A+", aPlus.grade)
        assertTrue(aPlus.passed)

        val a = TermExaminationEngine.calculateGradeAndStatus(80.0, 100.0, 33.0, false)
        assertEquals("A", a.grade)
        assertTrue(a.passed)

        val bPlus = TermExaminationEngine.calculateGradeAndStatus(70.0, 100.0, 33.0, false)
        assertEquals("B+", bPlus.grade)
        assertTrue(bPlus.passed)

        val d = TermExaminationEngine.calculateGradeAndStatus(35.0, 100.0, 33.0, false)
        assertEquals("D", d.grade)
        assertTrue(d.passed)

        val fail = TermExaminationEngine.calculateGradeAndStatus(28.0, 100.0, 33.0, false)
        assertEquals("E", fail.grade)
        assertFalse(fail.passed)

        val absent = TermExaminationEngine.calculateGradeAndStatus(0.0, 100.0, 33.0, true)
        assertEquals("AB", absent.grade)
        assertFalse(absent.passed)
        assertEquals(0.0, absent.percentage, 0.001)
    }

    @Test
    fun termExamScheduleClashDetection_blocksClassAndCrossWingInvigilatorClash() {
        val existingMiddle = TermExamSchedule(
            id = "sched_1",
            ownerId = "owner_1",
            termType = ExamTermType.HALF_YEARLY.name,
            wing = SchoolWing.MIDDLE.name,
            className = "7",
            section = "A",
            subjectName = "गणित",
            examDateIso = "2026-10-15",
            shift = ExamShift.MORNING.name,
            invigilatorUid = "teacher_101",
            invigilatorName = "रमेश शर्मा"
        )

        // Same class-section, same date & shift -> clash
        val sameClassCandidate = existingMiddle.copy(id = "", subjectName = "विज्ञान", invigilatorUid = "teacher_202")
        assertNotNull(TermExaminationEngine.detectScheduleClash(sameClassCandidate, listOf(existingMiddle)))

        // Cross-wing invigilator clash (High School 10A same date & shift, same teacher_101) -> clash
        val crossWingInvigilator = TermExamSchedule(
            id = "",
            ownerId = "owner_1",
            termType = ExamTermType.HALF_YEARLY.name,
            wing = SchoolWing.HIGH_SCHOOL.name,
            className = "10",
            section = "A",
            subjectName = "अंग्रेजी",
            examDateIso = "2026-10-15",
            shift = ExamShift.MORNING.name,
            invigilatorUid = "teacher_101",
            invigilatorName = "रमेश शर्मा"
        )
        assertNotNull(TermExaminationEngine.detectScheduleClash(crossWingInvigilator, listOf(existingMiddle)))

        // Different shift (AFTERNOON) -> no clash
        val afternoonOk = crossWingInvigilator.copy(shift = ExamShift.AFTERNOON.name)
        assertNull(TermExaminationEngine.detectScheduleClash(afternoonOk, listOf(existingMiddle)))
    }

    @Test
    fun studentReportCardsAndCsvExport_rankAndFormatCorrectlyAcrossWings() {
        val s1 = Student(id = "stu_1", name = "आरव वर्मा", className = "11", section = "A", rollNo = "1")
        val s2 = Student(id = "stu_2", name = "अन्या शर्मा", className = "11", section = "A", rollNo = "2")
        val sched = TermExamSchedule(
            id = "sched_11a_phy",
            ownerId = "owner_1",
            termType = ExamTermType.QUARTERLY.name,
            wing = SchoolWing.HIGHER_SECONDARY.name,
            className = "11",
            section = "A",
            subjectName = "भौतिकी",
            examDateIso = "2026-09-20",
            maxMarks = 100.0,
            passingMarks = 33.0
        )
        val m1 = TermExamMarkRecord(
            id = "m1",
            scheduleId = sched.id,
            termType = ExamTermType.QUARTERLY.name,
            wing = SchoolWing.HIGHER_SECONDARY.name,
            className = "11",
            section = "A",
            subjectName = "भौतिकी",
            studentId = "stu_1",
            studentName = "आरव वर्मा",
            rollNo = "1",
            obtainedMarks = 88.0,
            maxMarks = 100.0,
            passingMarks = 33.0,
            percentage = 88.0,
            grade = "A+",
            passed = true
        )
        val m2 = TermExamMarkRecord(
            id = "m2",
            scheduleId = sched.id,
            termType = ExamTermType.QUARTERLY.name,
            wing = SchoolWing.HIGHER_SECONDARY.name,
            className = "11",
            section = "A",
            subjectName = "भौतिकी",
            studentId = "stu_2",
            studentName = "अन्या शर्मा",
            rollNo = "2",
            obtainedMarks = 76.0,
            maxMarks = 100.0,
            passingMarks = 33.0,
            percentage = 76.0,
            grade = "A",
            passed = true
        )

        val cards = TermExaminationEngine.buildStudentTermReportCards(
            termType = ExamTermType.QUARTERLY,
            wing = SchoolWing.HIGHER_SECONDARY,
            className = "11",
            section = "A",
            schedules = listOf(sched),
            marks = listOf(m1, m2),
            students = listOf(s1, s2)
        )
        assertEquals(2, cards.size)
        assertEquals("stu_1", cards[0].studentId)
        assertEquals(1, cards[0].rank)
        assertEquals("A+", cards[0].overallGrade)
        assertEquals("stu_2", cards[1].studentId)
        assertEquals(2, cards[1].rank)
        assertEquals("A", cards[1].overallGrade)

        val csv = TermExaminationEngine.buildScheduleMarksCsv(sched, listOf(m1, m2), listOf(s1, s2))
        assertTrue(csv.contains("आरव वर्मा"))
        assertTrue(csv.contains("A+"))
        assertTrue(csv.contains("PASS"))
    }

    @Test
    fun appNotification_readAndDismissHelpers_preventStuckNotifications() {
        val notif = AppNotification(
            id = "n1",
            readByUids = listOf("uid_teacher"),
            dismissedByUids = listOf("uid_teacher")
        )
        assertTrue(notif.isReadBy("uid_teacher"))
        assertFalse(notif.isReadBy("uid_principal"))
        assertTrue(notif.isDismissedBy("uid_teacher"))
        assertFalse(notif.isDismissedBy("uid_principal"))
    }

    @Test
    fun pratibhaParvGradeSummaryEngine_exactOfficial240And360BandsAndSubjectMatching() {
        // Class 4-5 official 240-mark cumulative scale
        assertEquals("A+", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("4", 205.0, 240.0))
        assertEquals("A", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("4", 204.0, 240.0))
        assertEquals("A", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("5", 183.0, 240.0))
        assertEquals("B+", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("5", 159.0, 240.0))
        assertEquals("B", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("4", 135.0, 240.0))
        assertEquals("C+", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("4", 123.0, 240.0))
        assertEquals("C", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("4", 111.0, 240.0))
        assertEquals("D", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("4", 80.0, 240.0))
        assertEquals("E", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("4", 79.0, 240.0))

        // Class 6-8 official 360-mark cumulative scale
        assertEquals("A+", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("6", 307.0, 360.0))
        assertEquals("A", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("6", 306.0, 360.0))
        assertEquals("B+", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("7", 238.0, 360.0))
        assertEquals("B", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("7", 202.0, 360.0))
        assertEquals("C+", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("8", 184.0, 360.0))
        assertEquals("C", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("8", 166.0, 360.0))
        assertEquals("D", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("8", 119.0, 360.0))
        assertEquals("E", PratibhaParvSchoolGradeSummaryEngine.assignCumulativeGrade("8", 118.0, 360.0))

        // Subject matching must not confuse "सामाजिक विज्ञान" with "विज्ञान"
        val scienceSpec = PRATIBHA_CLASS_6_8_SUBJECTS.first { it.canonicalHi == "विज्ञान" }
        val socialSpec = PRATIBHA_CLASS_6_8_SUBJECTS.first { it.canonicalHi == "सामाजिक विज्ञान" }
        assertTrue(PratibhaParvSchoolGradeSummaryEngine.matchesOfficialSubject("विज्ञान", scienceSpec))
        assertFalse(PratibhaParvSchoolGradeSummaryEngine.matchesOfficialSubject("सामाजिक विज्ञान", scienceSpec))
        assertTrue(PratibhaParvSchoolGradeSummaryEngine.matchesOfficialSubject("सामाजिक विज्ञान", socialSpec))

        // End-to-end aggregation for Class 4 (4 subjects × 60 = 240)
        val stuA = Student(id = "c4_1", name = "कबीर", className = "4", section = "A", rollNo = "1")
        val stuB = Student(id = "c4_2", name = "मीरा", className = "4", section = "A", rollNo = "2")
        val singleQ = listOf(PratibhaParvQuestionItem(questionNumber = 1, maxMarks = 60.0))
        val sheets = listOf("हिंदी", "अंग्रेज़ी", "गणित", "पर्यावरण अध्ययन").mapIndexed { idx, subj ->
            PratibhaParvSheet(
                id = "sheet_4_$idx",
                className = "4",
                section = "A",
                subjectName = subj,
                totalMaxMarks = 60.0,
                questionsSnapshot = singleQ,
                studentEntries = mapOf(
                    // stuA gets 55 × 4 = 220/240 -> A+
                    "c4_1" to PratibhaParvStudentEntry(
                        studentId = "c4_1",
                        studentName = "कबीर",
                        rollNo = "1",
                        absent = false,
                        questionMarks = mapOf("1" to "55")
                    ),
                    // stuB is absent in all subjects
                    "c4_2" to PratibhaParvStudentEntry(
                        studentId = "c4_2",
                        studentName = "मीरा",
                        rollNo = "2",
                        absent = true
                    )
                )
            )
        }

        val report = PratibhaParvSchoolGradeSummaryEngine.buildReport(listOf(stuA, stuB), sheets)
        // 4 subjects for Class 4 + 4 for Class 5 + 6 for Class 6 + 6 for Class 7 + 6 for Class 8 = 26 rows
        assertEquals(26, report.classSubjectRows.size)
        val class4Hindi = report.classSubjectRows.first { it.className == "4" && it.subjectHi == "हिंदी" }
        assertEquals(2, class4Hindi.enrolledCount)
        assertEquals(1, class4Hindi.counts.countFor("A+"))
        assertEquals(1, class4Hindi.counts.absentCount)
        assertEquals(2, class4Hindi.rowTotalSum)

        val class4Cum = report.cumulativeRows.first { it.className == "4" }
        assertEquals(2, class4Cum.enrolledCount)
        assertEquals(1, class4Cum.counts.countFor("A+"))
        assertEquals(1, class4Cum.counts.absentCount)
        assertEquals(2, report.cumulativeTotalRow.enrolledCount)
        assertEquals(1, report.cumulativeTotalRow.counts.countFor("A+"))
        assertEquals(1, report.cumulativeTotalRow.counts.absentCount)
    }

    @Test
    fun roleMatrixNormalizationAndWingInchargeDefaults_hydrateWithoutOverwritingCustomOverrides() {
        // Case-insensitive & label normalization
        assertEquals(
            com.example.data.model.StaffRole.WING_INCHARGE,
            com.example.util.DynamicRbacEngine.normalizeRoleKey("  wing in-charge ")
        )
        assertEquals(
            com.example.data.model.StaffRole.SUPER_ADMIN,
            com.example.util.DynamicRbacEngine.normalizeRoleKey("super admin")
        )
        assertEquals(
            com.example.data.model.StaffRole.VICE_PRINCIPAL,
            com.example.util.DynamicRbacEngine.normalizeRoleKey("vice_principal")
        )

        // Hydrate missing Wing In-charge defaults while preserving an existing Principal override
        val existing = mapOf(
            "PRINCIPAL" to mapOf("reports.print" to true)
        )
        val hydrated = com.example.util.DynamicRbacEngine.hydrateMissingRoleDefaults(existing)
        // Existing custom Principal override preserved
        assertEquals(true, hydrated["PRINCIPAL"]?.get("reports.print"))
        // Wing In-charge sensible defaults enabled & disabled accurately
        val wingPerms = hydrated["WING_INCHARGE"].orEmpty()
        assertEquals(true, wingPerms[com.example.util.DynamicPermissionKey.TIMETABLE_EDIT.key])
        assertEquals(true, wingPerms[com.example.util.DynamicPermissionKey.REPORTS_VIEW.key])
        assertEquals(true, wingPerms[com.example.util.DynamicPermissionKey.RUBRIC_VIEW_REPORTS.key])
        assertEquals(false, wingPerms[com.example.util.DynamicPermissionKey.ATTENDANCE_APPROVE.key])
        assertEquals(false, wingPerms[com.example.util.DynamicPermissionKey.REPORTS_PRINT.key])
        assertEquals(false, wingPerms[com.example.util.DynamicPermissionKey.REPORTS_EXPORT_PDF.key])
        assertEquals(false, wingPerms[com.example.util.DynamicPermissionKey.REPORTS_EXPORT_EXCEL.key])
        assertEquals(false, wingPerms[com.example.util.DynamicPermissionKey.USERS_MANAGE.key])
    }

    @Test
    fun adminAttendanceAutoApprovalAndStuckRecordDetection_workCaseInsensitively() {
        assertTrue(com.example.util.AttendanceApprovalEngine.shouldAutoApprove(com.example.data.model.StaffRole.ADMIN))
        assertTrue(com.example.util.AttendanceApprovalEngine.shouldAutoApprove(com.example.data.model.StaffRole.SUPER_ADMIN))
        assertTrue(com.example.util.AttendanceApprovalEngine.shouldAutoApprove(com.example.data.model.StaffRole.PRINCIPAL))
        assertTrue(com.example.util.AttendanceApprovalEngine.shouldAutoApprove(com.example.data.model.StaffRole.TEACHER, "  super admin "))
        assertTrue(com.example.util.AttendanceApprovalEngine.shouldAutoApprove(com.example.data.model.StaffRole.TEACHER, canApproveAttendance = true))
        assertFalse(com.example.util.AttendanceApprovalEngine.shouldAutoApprove(com.example.data.model.StaffRole.TEACHER, canApproveAttendance = false))
        assertFalse(com.example.util.AttendanceApprovalEngine.shouldAutoApprove(com.example.data.model.StaffRole.WING_INCHARGE, canApproveAttendance = false))

        val stuckAdminRec = com.example.data.model.AttendanceRecord(
            id = "att_1",
            markedByRole = "ADMIN",
            approvalStatus = "PENDING_APPROVAL",
            autoApproved = false
        )
        assertTrue(com.example.util.AttendanceApprovalEngine.isStuckAdminPendingRecord(stuckAdminRec))

        val autoApprovedRec = stuckAdminRec.copy(approvalStatus = "APPROVED", autoApproved = true)
        assertFalse(com.example.util.AttendanceApprovalEngine.isStuckAdminPendingRecord(autoApprovedRec))
        assertEquals(
            com.example.util.AttendanceApprovalStatus.APPROVED,
            com.example.util.AttendanceApprovalEngine.resolveApprovalStatus(autoApprovedRec)
        )
    }

    @Test
    fun documentRbacRegistry_includesAll14RolesWithVicePrincipalAndSyncsSettings() {
        assertEquals(14, com.example.util.DocumentRbacEngine.ALL_ROLES.size)
        val keys = com.example.util.DocumentRbacEngine.ALL_ROLES.map { it.key }.toSet()
        assertTrue("SUPER_ADMIN" in keys)
        assertTrue("PRINCIPAL" in keys)
        assertTrue("VICE_PRINCIPAL" in keys)
        assertTrue("ADMIN" in keys)
        assertTrue("WING_INCHARGE" in keys)
        assertTrue("CLASS_TEACHER" in keys)
        assertTrue("SUBJECT_TEACHER" in keys)
        assertTrue("OFFICE_STAFF" in keys)
        assertTrue("LIBRARIAN" in keys)
        assertTrue("LAB_ASSISTANT" in keys)
        assertTrue("PARENT" in keys)
        assertTrue("STUDENT" in keys)
        assertTrue("DRIVER" in keys)
        assertTrue("CONDUCTOR" in keys)

        val settings = com.example.data.model.SchoolSettings(ownerId = "owner_1")
        val matrix = com.example.util.DocumentRbacEngine.hydrateMatrix(settings)
        // Super Admin is always locked full access
        assertEquals(true, matrix["SUPER_ADMIN"]?.get("view"))
        assertEquals(true, matrix["SUPER_ADMIN"]?.get("delete"))
        // Vice Principal defaults allow view/upload/edit/download, delete=false
        assertEquals(true, matrix["VICE_PRINCIPAL"]?.get("view"))
        assertEquals(true, matrix["VICE_PRINCIPAL"]?.get("upload"))
        assertEquals(false, matrix["VICE_PRINCIPAL"]?.get("delete"))
    }

    @Test
    fun duplicateStaffEngine_detectsShefaliJoshiAcrossIdsAndUnifiesDirectoryDisplay() {
        assertEquals(
            com.example.util.StaffDuplicateMergeEngine.normalizeFullNameKey("Smt. Shefali  Joshi"),
            com.example.util.StaffDuplicateMergeEngine.normalizeFullNameKey("शेफाली जोशी")
        )

        val u1 = com.example.util.UnifiedTeacherRecord(
            canonicalKey = "CODE:TR101",
            fullName = "Shefali Joshi",
            normalizedEmail = "shefali1@school.edu",
            mobileNumber = "9826011111",
            staffId = "TR101",
            authUid = "uid_1",
            role = com.example.data.model.StaffRole.TEACHER,
            designation = "Uchch Madhyamik Shikshak",
            department = "Hindi",
            source = com.example.util.TeacherRecordSource.IMPORTED_STAFF_FILE,
            approvalStatus = com.example.data.model.AccountStatus.APPROVED,
            activationStatus = com.example.util.TeacherActivationStatus.ACTIVATED,
            isActive = true,
            classTeacherSections = emptyList(),
            assignedClasses = listOf("9-A"),
            assignedSubjects = listOf("Hindi")
        )
        val u2 = u1.copy(
            canonicalKey = "CODE:TR999",
            fullName = "शेफाली जोशी",
            normalizedEmail = "shefali.dup@school.edu",
            staffId = "TR999",
            authUid = "uid_2"
        )
        val mappingForU1 = com.example.data.model.TeacherSubjectMapping(
            id = "m1",
            teacherUserId = "TR101",
            teacherAuthUid = "uid_1",
            teacherEmail = "shefali1@school.edu",
            className = "9",
            section = "A",
            subjectName = "Hindi",
            active = true
        )

        val clusters = com.example.util.StaffDuplicateMergeEngine.detectDuplicateClusters(
            unifiedRecords = listOf(u1, u2),
            mappings = listOf(mappingForU1)
        )
        assertEquals(1, clusters.size)
        assertEquals(2, clusters.first().candidates.size)
        // Candidate with linked mapping (TR101) should be recommended primary
        val recommended = clusters.first().candidates.first { it.candidateKey == clusters.first().recommendedPrimaryKey }
        assertEquals("TR101", recommended.employeeCode)

        // Unified Staff display exposes teachers even if not yet in raw staffRecords
        val displayed = com.example.util.StaffDuplicateMergeEngine.buildUnifiedStaffRecordsForDisplay(
            staffRecords = emptyList(),
            unifiedDirectory = listOf(u1)
        )
        assertEquals(1, displayed.size)
        assertEquals("Shefali Joshi", displayed.first().fullName)
        assertEquals("TR101", displayed.first().employeeCode)
    }

    @Test
    fun liveRolePreviewAndChangeAnyUserRole_coverAll14CreatedRolesWithPrivilegeSafety() {
        // Super Admin can preview all 14 non-SuperAdmin roles created in the app
        val superAdminPreview = com.example.ui.components.previewableRolesFor(com.example.data.model.StaffRole.SUPER_ADMIN)
        assertEquals(14, superAdminPreview.size)
        assertFalse(com.example.data.model.StaffRole.SUPER_ADMIN in superAdminPreview)
        assertTrue(com.example.data.model.StaffRole.PRINCIPAL in superAdminPreview)
        assertTrue(com.example.data.model.StaffRole.VICE_PRINCIPAL in superAdminPreview)
        assertTrue(com.example.data.model.StaffRole.WING_INCHARGE in superAdminPreview)
        assertTrue(com.example.data.model.StaffRole.COMPUTER_OPERATOR in superAdminPreview)
        assertTrue(com.example.data.model.StaffRole.REPORT_VIEWER in superAdminPreview)
        assertTrue(com.example.data.model.StaffRole.BUS_INCHARGE in superAdminPreview)
        assertTrue(com.example.data.model.StaffRole.STUDENT in superAdminPreview)

        // Principal can preview lower roles only (never SUPER_ADMIN or PRINCIPAL)
        val principalPreview = com.example.ui.components.previewableRolesFor(com.example.data.model.StaffRole.PRINCIPAL)
        assertFalse(com.example.data.model.StaffRole.SUPER_ADMIN in principalPreview)
        assertFalse(com.example.data.model.StaffRole.PRINCIPAL in principalPreview)
        assertTrue(com.example.data.model.StaffRole.VICE_PRINCIPAL in principalPreview)
        assertTrue(com.example.data.model.StaffRole.WING_INCHARGE in principalPreview)
        assertTrue(com.example.data.model.StaffRole.TEACHER in principalPreview)

        // All 14 created roles are assignable by verified Owner/Super Admin
        assertEquals(14, com.example.ui.components.ALL_CREATED_ASSIGNABLE_ROLES.size)
        val ownerAssignable = com.example.ui.components.assignableRolesForActor(isVerifiedSuperAdminOwner = true)
        assertEquals(14, ownerAssignable.size)
        assertTrue(com.example.data.model.StaffRole.PRINCIPAL in ownerAssignable)
        assertTrue(com.example.data.model.StaffRole.VICE_PRINCIPAL in ownerAssignable)
        assertTrue(com.example.data.model.StaffRole.WING_INCHARGE in ownerAssignable)
        assertTrue(com.example.data.model.StaffRole.REPORT_VIEWER in ownerAssignable)

        // Non-owner Principal cannot assign PRINCIPAL or SUPER_ADMIN
        val nonOwnerAssignable = com.example.ui.components.assignableRolesForActor(isVerifiedSuperAdminOwner = false)
        assertEquals(13, nonOwnerAssignable.size)
        assertFalse(com.example.data.model.StaffRole.PRINCIPAL in nonOwnerAssignable)
        assertFalse(com.example.data.model.StaffRole.SUPER_ADMIN in nonOwnerAssignable)
    }

    @Test
    fun pratibhaParvSummaryEngine_partialQuestionEntryMatchesConsistentAcrossFormat1AndFormat2() {
        val student = Student(id = "c6_1", name = "रोहित", className = "6", section = "A", rollNo = "1")
        val questions = listOf(
            PratibhaParvQuestionItem(questionNumber = 1, maxMarks = 30.0),
            PratibhaParvQuestionItem(questionNumber = 2, maxMarks = 30.0)
        )
        // Student has entered Q1=28, Q2 left blank (partial entry > 0)
        val sheet = PratibhaParvSheet(
            id = "sheet_6_math",
            className = "6",
            section = "A",
            subjectName = "गणित",
            totalMaxMarks = 60.0,
            questionsSnapshot = questions,
            studentEntries = mapOf(
                "c6_1" to PratibhaParvStudentEntry(
                    studentId = "c6_1",
                    studentName = "रोहित",
                    rollNo = "1",
                    absent = false,
                    questionMarks = mapOf("1" to "28")
                )
            )
        )
        val report = PratibhaParvSchoolGradeSummaryEngine.buildReport(listOf(student), listOf(sheet))
        val mathRow = report.classSubjectRows.first { it.className == "6" && it.subjectHi == "गणित" }
        assertEquals(1, mathRow.enrolledCount)
        // 28/60 = 46.67% -> C grade (46%-50%), must NOT be dropped as blank
        assertEquals(1, mathRow.counts.countFor("C"))
        assertEquals(1, mathRow.rowTotalSum)

        val cumRow6 = report.cumulativeRows.first { it.className == "6" }
        assertEquals(1, cumRow6.enrolledCount)
        assertEquals(1, cumRow6.counts.gradedTotal)
    }
}

