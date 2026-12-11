package com.example

import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BusBoardingStatus
import com.example.data.model.BusCrossRouteRequest
import com.example.data.model.BusRoute
import com.example.data.model.BusTripType
import com.example.data.model.CrossRouteRequestStatus
import com.example.data.model.DakshataExamConfig
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.MarkEntryStatus
import com.example.data.model.MarksSheetStatus
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentBusAttendanceRecord
import com.example.data.model.StudentDailyAttendanceRecord
import com.example.data.model.StudentLeaveApplication
import com.example.util.AbsenceNotificationAction
import com.example.util.AbsenceNotificationEngine
import com.example.util.BusCrossRouteAndDuplicateEngine
import com.example.util.ExamResultApprovalEngine
import com.example.util.IstDateTimeHelper
import com.example.util.LeaveAttendanceIntegrationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyAndWorkflowEnginesTest {

    // --- 1. Asia/Kolkata Date & Working-Day Helpers ---

    @Test
    fun istDateTimeHelper_validatesDatesAndExcludesSundaysAndHolidays() {
        // 2026-12-06 is a Sunday; 2026-12-07 is a Monday
        assertTrue(IstDateTimeHelper.isValidIsoDate("2026-12-07"))
        assertFalse(IstDateTimeHelper.isValidIsoDate("2026-02-30"))
        assertFalse(IstDateTimeHelper.isValidIsoDate("07-12-2026"))

        assertTrue(IstDateTimeHelper.isSundayIst("2026-12-06"))
        assertFalse(IstDateTimeHelper.isSundayIst("2026-12-07"))

        assertFalse(IstDateTimeHelper.isSchoolWorkingDay("2026-12-06"))
        assertTrue(IstDateTimeHelper.isSchoolWorkingDay("2026-12-07"))
        assertFalse(IstDateTimeHelper.isSchoolWorkingDay("2026-12-07", setOf("2026-12-07")))
        assertEquals("07-12-2026", IstDateTimeHelper.formatDateDdMmYyyyIst("2026-12-07"))
    }

    // --- 2. Student Leave Application & Automatic Leave Attendance Integration ---

    @Test
    fun leaveEngine_computesWorkingDaysExcludingSundaysAndConfiguredHolidays() {
        // 2026-12-05 (Sat), 2026-12-06 (Sun), 2026-12-07 (Mon - holiday), 2026-12-08 (Tue), 2026-12-09 (Wed)
        val breakdown = LeaveAttendanceIntegrationEngine.computeWorkingDays(
            startDateIso = "2026-12-05",
            endDateIso = "2026-12-09",
            holidayDatesIso = listOf("2026-12-07")
        )
        assertTrue(breakdown.isValid)
        assertEquals(5, breakdown.totalCalendarDays)
        assertEquals(3, breakdown.totalWorkingDays)
        assertEquals(listOf("2026-12-05", "2026-12-08", "2026-12-09"), breakdown.workingDaysList)
        assertEquals(listOf("2026-12-06"), breakdown.excludedSundays)
        assertEquals(listOf("2026-12-07"), breakdown.excludedHolidays)
    }

    @Test
    fun leaveEngine_rejectsInvalidOrHolidayOnlyRanges() {
        val reversed = LeaveAttendanceIntegrationEngine.computeWorkingDays("2026-12-10", "2026-12-08")
        assertFalse(reversed.isValid)

        val sundayOnly = LeaveAttendanceIntegrationEngine.computeWorkingDays("2026-12-06", "2026-12-06")
        assertFalse(sundayOnly.isValid)
        assertEquals(0, sundayOnly.totalWorkingDays)
    }

    @Test
    fun leaveEngine_neverSilentlyOverwritesExistingAttendanceAndDeduplicatesOwnLeave() {
        val leave = StudentLeaveApplication(
            id = "leave_101",
            ownerId = "school_1",
            studentId = "stu_a",
            studentName = "Aarav Sharma",
            className = "6",
            section = "A",
            startDateIso = "2026-12-07",
            endDateIso = "2026-12-10",
            workingDaysList = listOf("2026-12-07", "2026-12-08", "2026-12-09", "2026-12-10")
        )

        val existingClassByDate = mapOf(
            "2026-12-07" to AttendanceRecord(
                dateIso = "2026-12-07",
                className = "6",
                section = "A",
                markedByName = "Ramesh Sir",
                entries = mapOf("stu_a" to AttendanceStatus.PRESENT.name)
            ),
            "2026-12-08" to AttendanceRecord(
                dateIso = "2026-12-08",
                className = "6",
                section = "A",
                markedByName = "Ramesh Sir",
                entries = mapOf("stu_a" to AttendanceStatus.ABSENT.name)
            ),
            "2026-12-09" to AttendanceRecord(
                dateIso = "2026-12-09",
                className = "6",
                section = "A",
                markedByName = "Ramesh Sir",
                entries = mapOf("stu_a" to AttendanceStatus.APPROVED_LEAVE.name)
            )
        )
        val existingDailyByDate = mapOf(
            "2026-12-09" to StudentDailyAttendanceRecord(
                studentId = "stu_a",
                dateIso = "2026-12-09",
                status = AttendanceStatus.APPROVED_LEAVE.name,
                leaveApplicationId = "leave_101"
            )
        )

        val plan = LeaveAttendanceIntegrationEngine.evaluateLeaveApprovalPlan(
            leave = leave,
            existingClassRecordsByDate = existingClassByDate,
            existingStudentDailyByDate = existingDailyByDate
        )

        // 2026-12-10 is clean -> marked; 2026-12-09 already linked -> deduplicated; 07 & 08 -> flagged as conflicts
        assertEquals(listOf("2026-12-10"), plan.datesToMarkApprovedLeave)
        assertEquals(listOf("2026-12-09"), plan.alreadyLinkedDates)
        assertTrue(plan.hasConflicts)
        assertEquals(listOf("2026-12-07", "2026-12-08"), plan.conflictDates)
    }

    @Test
    fun leaveEngine_cancellationRevertsOnlyApprovedLeaveEntries() {
        val entriesWithLeave = mapOf("stu_a" to AttendanceStatus.APPROVED_LEAVE.name, "stu_b" to AttendanceStatus.PRESENT.name)
        val reverted = LeaveAttendanceIntegrationEngine.revertApprovedLeaveFromEntries(entriesWithLeave, "stu_a")
        assertFalse(reverted.containsKey("stu_a"))
        assertEquals(AttendanceStatus.PRESENT.name, reverted["stu_b"])

        // Must NOT revert PRESENT or ABSENT entries
        val entriesWithPresent = mapOf("stu_a" to AttendanceStatus.PRESENT.name)
        assertEquals(entriesWithPresent, LeaveAttendanceIntegrationEngine.revertApprovedLeaveFromEntries(entriesWithPresent, "stu_a"))
    }

    // --- 3. Automatic Absence Notifications ---

    @Test
    fun absenceNotificationEngine_formatsExactOfficialMessageAndDeduplicatesId() {
        val msg = AbsenceNotificationEngine.buildOfficialAbsenceMessage(
            studentName = "Aarav Sharma",
            className = "6",
            section = "A",
            dateIso = "2026-12-07"
        )
        assertEquals(
            "Dear Parent, your child Aarav Sharma of Class 6-A has been marked ABSENT on 07-12-2026. If your child is on leave, please submit a leave application through the school application.",
            msg
        )

        val docId1 = AbsenceNotificationEngine.absenceAlertDocId("school_1", "stu_a", "2026-12-07")
        val docId2 = AbsenceNotificationEngine.absenceAlertDocId("school_1", "stu_a", "2026-12-07")
        assertEquals("abs_school_1_stu_a_2026-12-07", docId1)
        assertEquals(docId1, docId2)
        assertEquals("abscorr_school_1_stu_a_2026-12-07", AbsenceNotificationEngine.absenceCorrectionDocId("school_1", "stu_a", "2026-12-07"))
    }

    @Test
    fun absenceNotificationEngine_skipsApprovedLeaveAndHolidaysAndSupersedesOnCorrection() {
        // Working day ABSENT -> emit alert
        assertEquals(
            AbsenceNotificationAction.CREATE_OR_KEEP_ABSENCE_ALERT,
            AbsenceNotificationEngine.evaluateTransition(null, AttendanceStatus.ABSENT, "2026-12-07")
        )
        // Sunday ABSENT -> no action
        assertEquals(
            AbsenceNotificationAction.NO_ACTION,
            AbsenceNotificationEngine.evaluateTransition(null, AttendanceStatus.ABSENT, "2026-12-06")
        )
        // Holiday ABSENT -> no action
        assertEquals(
            AbsenceNotificationAction.NO_ACTION,
            AbsenceNotificationEngine.evaluateTransition(null, AttendanceStatus.ABSENT, "2026-12-07", setOf("2026-12-07"))
        )
        // APPROVED_LEAVE -> never emit absence alert
        assertEquals(
            AbsenceNotificationAction.NO_ACTION,
            AbsenceNotificationEngine.evaluateTransition(null, AttendanceStatus.APPROVED_LEAVE, "2026-12-07")
        )
        // Correction ABSENT -> PRESENT or ABSENT -> APPROVED_LEAVE -> supersede + correction notice
        assertEquals(
            AbsenceNotificationAction.EMIT_CORRECTION_AND_SUPERSEDE,
            AbsenceNotificationEngine.evaluateTransition(AttendanceStatus.ABSENT, AttendanceStatus.PRESENT, "2026-12-07")
        )
        assertEquals(
            AbsenceNotificationAction.EMIT_CORRECTION_AND_SUPERSEDE,
            AbsenceNotificationEngine.evaluateTransition(AttendanceStatus.ABSENT, AttendanceStatus.APPROVED_LEAVE, "2026-12-07")
        )
    }

    // --- 4. Bus Route-Based Attendance, Cross-Route Single-Trip Approval & Duplicate Prevention ---

    @Test
    fun busCrossRouteEngine_validatesReasonAndEnforcesSingleTripAuthorization() {
        val student = Student(id = "stu_1", name = "Priya Patel", className = "5", section = "A", busRouteNo = "R-01")
        val route2 = BusRoute(id = "route_2", routeNo = "R-02", routeName = "East Loop", busNumber = "MP-04-B-202")
        val route1 = BusRoute(id = "route_1", routeNo = "R-01", routeName = "North Loop", busNumber = "MP-04-B-101")

        // Same route rejected for cross-route request
        assertNotNull(BusCrossRouteAndDuplicateEngine.validateCrossRouteRequestInput(student, route1, "2026-12-07", "Missed bus"))
        // Missing/short reason rejected
        assertNotNull(BusCrossRouteAndDuplicateEngine.validateCrossRouteRequestInput(student, route2, "2026-12-07", "late"))
        // Valid cross-route request passes validation
        assertNull(BusCrossRouteAndDuplicateEngine.validateCrossRouteRequestInput(student, route2, "2026-12-07", "Assigned bus R-01 already departed"))

        // Pending request does NOT authorize attendance on route 2
        val pendingReq = BusCrossRouteRequest(
            id = "req_1",
            studentId = "stu_1",
            requestedBusRouteId = "route_2",
            requestedBusRouteNo = "R-02",
            tripType = BusTripType.MORNING_PICKUP.name,
            dateIso = "2026-12-07",
            status = CrossRouteRequestStatus.PENDING.name
        )
        assertFalse(
            BusCrossRouteAndDuplicateEngine.isStudentAuthorizedForRouteOrCrossRoute(
                student, route2, BusTripType.MORNING_PICKUP, "2026-12-07", listOf(pendingReq)
            )
        )

        // Approved request authorizes ONLY that exact trip & date, and expires once USED or date passes
        val approvedReq = pendingReq.copy(status = CrossRouteRequestStatus.APPROVED.name)
        assertTrue(
            BusCrossRouteAndDuplicateEngine.isStudentAuthorizedForRouteOrCrossRoute(
                student, route2, BusTripType.MORNING_PICKUP, "2026-12-07", listOf(approvedReq)
            )
        )
        // Afternoon drop NOT authorized by morning approval (single trip only)
        assertFalse(
            BusCrossRouteAndDuplicateEngine.isStudentAuthorizedForRouteOrCrossRoute(
                student, route2, BusTripType.AFTERNOON_DROP, "2026-12-07", listOf(approvedReq)
            )
        )
        // Once USED, cannot be reused
        val usedReq = approvedReq.copy(status = CrossRouteRequestStatus.USED.name, usedAtMillis = 1765000000000L)
        assertFalse(
            BusCrossRouteAndDuplicateEngine.isStudentAuthorizedForRouteOrCrossRoute(
                student, route2, BusTripType.MORNING_PICKUP, "2026-12-07", listOf(usedReq)
            )
        )
        // Date passed -> effectively EXPIRED
        assertEquals(CrossRouteRequestStatus.EXPIRED, approvedReq.effectiveStatusForDate("2026-12-08"))
    }

    @Test
    fun busDuplicateEngine_blocksNonAdminOverwriteAndSurfacesFullProvenance() {
        val existing = StudentBusAttendanceRecord(
            id = "school_1_stu_1_2026-12-07_ARRIVAL",
            ownerId = "school_1",
            studentId = "stu_1",
            dateIso = "2026-12-07",
            busRouteId = "route_1",
            busRouteNo = "R-01",
            busNumber = "MP-04-B-101",
            status = BusBoardingStatus.BOARDED.name,
            markedByUid = "driver_1",
            markedByName = "Mohan Driver",
            markedByRole = StaffRole.DRIVER.name,
            markedTimeLabel = "07:45 AM",
            reason = "Regular boarding"
        )

        val driverCheck = BusCrossRouteAndDuplicateEngine.checkExistingBusAttendanceConflict(
            existingRecord = existing,
            targetRouteId = "route_2",
            targetRouteNo = "R-02",
            actorRole = StaffRole.DRIVER
        )
        assertTrue(driverCheck.hasConflict)
        assertFalse(driverCheck.allowOverwrite)
        assertTrue(driverCheck.provenanceSummary.contains("Mohan Driver"))
        assertTrue(driverCheck.provenanceSummary.contains("MP-04-B-101"))
        assertTrue(driverCheck.provenanceSummary.contains("R-01"))
        assertTrue(driverCheck.provenanceSummary.contains("07-12-2026"))
        assertTrue(driverCheck.provenanceSummary.contains("07:45 AM"))
        assertTrue(driverCheck.provenanceSummary.contains("Regular boarding"))

        val principalCheck = BusCrossRouteAndDuplicateEngine.checkExistingBusAttendanceConflict(
            existingRecord = existing,
            targetRouteId = "route_2",
            targetRouteNo = "R-02",
            actorRole = StaffRole.PRINCIPAL
        )
        assertTrue(principalCheck.hasConflict)
        assertTrue(principalCheck.allowOverwrite)
    }

    // --- 5. Examination Result Approval & Publication Workflow ---

    @Test
    fun examApprovalEngine_enforcesTeacherBoundsPrincipalApprovalAndPublishedOnlyVisibility() {
        // Teacher assigned to 6_A Maths can enter marks for 6_A Maths ONLY
        assertTrue(
            ExamResultApprovalEngine.canTeacherEnterMarks(
                role = StaffRole.TEACHER,
                assignedClassSections = setOf("6_A"),
                assignedSubjects = setOf("Mathematics"),
                className = "6",
                section = "A",
                subjectName = "Mathematics"
            )
        )
        assertFalse(
            ExamResultApprovalEngine.canTeacherEnterMarks(
                role = StaffRole.TEACHER,
                assignedClassSections = setOf("6_A"),
                assignedSubjects = setOf("Mathematics"),
                className = "7",
                section = "A",
                subjectName = "Mathematics"
            )
        )
        assertFalse(
            ExamResultApprovalEngine.canTeacherEnterMarks(
                role = StaffRole.PARENT,
                assignedClassSections = emptySet(),
                assignedSubjects = emptySet(),
                className = "6",
                section = "A",
                subjectName = "Mathematics"
            )
        )

        // Teachers can ONLY DRAFT or SUBMITTED; NEVER APPROVED/REJECTED/RETURNED/PUBLISHED
        assertTrue(ExamResultApprovalEngine.canRoleTransitionSheet(StaffRole.TEACHER, MarksSheetStatus.DRAFT))
        assertTrue(ExamResultApprovalEngine.canRoleTransitionSheet(StaffRole.TEACHER, MarksSheetStatus.SUBMITTED))
        assertFalse(ExamResultApprovalEngine.canRoleTransitionSheet(StaffRole.TEACHER, MarksSheetStatus.APPROVED))
        assertFalse(ExamResultApprovalEngine.canRoleTransitionSheet(StaffRole.TEACHER, MarksSheetStatus.REJECTED))
        assertFalse(ExamResultApprovalEngine.canRoleTransitionSheet(StaffRole.TEACHER, MarksSheetStatus.RETURNED))
        assertFalse(ExamResultApprovalEngine.canRoleTransitionSheet(StaffRole.TEACHER, MarksSheetStatus.PUBLISHED))
        assertTrue(ExamResultApprovalEngine.canRoleTransitionSheet(StaffRole.PRINCIPAL, MarksSheetStatus.PUBLISHED))

        // Students & Parents see ONLY PUBLISHED results
        assertFalse(ExamResultApprovalEngine.isResultVisibleToStudentOrParent(MarksSheetStatus.DRAFT))
        assertFalse(ExamResultApprovalEngine.isResultVisibleToStudentOrParent(MarksSheetStatus.SUBMITTED))
        assertFalse(ExamResultApprovalEngine.isResultVisibleToStudentOrParent(MarksSheetStatus.APPROVED))
        assertFalse(ExamResultApprovalEngine.isResultVisibleToStudentOrParent(MarksSheetStatus.REJECTED))
        assertTrue(ExamResultApprovalEngine.isResultVisibleToStudentOrParent(MarksSheetStatus.PUBLISHED))

        // Published projections preserve version number & correction history
        val sheet = DakshataMarksSheet(
            id = "sheet_1",
            ownerId = "school_1",
            academicSession = "2026-27",
            examId = "exam_hy_2026",
            examName = "Half Yearly 2026",
            className = "6",
            section = "A",
            subjectName = "Mathematics",
            maxMarks = 100.0,
            passingMarks = 33.0,
            entries = mapOf(
                "stu_1" to mapOf(
                    "status" to MarkEntryStatus.PRESENT.name,
                    "marks" to 84.0,
                    "remark" to "Very Good"
                )
            )
        )
        val published = ExamResultApprovalEngine.buildPublishedResultsForSheet(
            ownerId = "school_1",
            sheet = sheet,
            studentsById = mapOf("stu_1" to Student(id = "stu_1", name = "Aarav Sharma", scholarNo = "SCH-101")),
            examConfig = DakshataExamConfig(),
            publisherUid = "principal_1",
            publisherName = "Principal Ji",
            publishedAtMillis = 1765000000000L,
            nextVersionNumber = 2,
            correctionNote = "Re-totaling correction approved"
        )
        assertEquals(1, published.size)
        val result = published.first()
        assertTrue(result.published)
        assertEquals(2, result.versionNumber)
        assertEquals(84.0, result.percentage, 0.01)
        assertEquals(1, result.correctionHistory.size)
        assertEquals("Re-totaling correction approved", result.correctionHistory.first()["reason"])
    }
}
