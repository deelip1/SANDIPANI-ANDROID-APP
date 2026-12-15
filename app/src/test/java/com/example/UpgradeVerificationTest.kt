package com.example

import com.example.data.model.AccountStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL
import com.example.data.model.BusRoute
import com.example.data.model.MinorityCommunity
import com.example.data.model.PtmCounselingRecord
import com.example.data.model.PtmStreamConsentStatus
import com.example.data.model.SchoolDayOfWeek
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.StudentCategory
import com.example.data.model.StudentGender
import com.example.data.model.StudentPsychometricResult
import com.example.data.model.TeacherSubjectMapping
import com.example.data.model.TermExamMarkRecord
import com.example.data.model.TimetableConfig
import com.example.data.model.TimetableEntry
import com.example.data.model.TransportMode
import com.example.ui.components.StudentBusRoutePickerHelper
import com.example.util.ClassTeacherReportHelper
import com.example.util.DynamicPermissionKey
import com.example.util.DynamicRbacEngine
import com.example.util.PrincipalAppointmentStatus
import com.example.util.StudentImportHelper
import com.example.util.TeacherActivationStatus
import com.example.util.TeacherAllocationEngine
import com.example.util.TeacherAllocationStatus
import com.example.util.TeacherRecordSource
import com.example.util.UnifiedTeacherRecord
import com.example.util.VicePrincipalAppointmentRecord
import com.example.util.VicePrincipalWingScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpgradeVerificationTest {

    private fun testTeacher(
        canonicalKey: String,
        fullName: String,
        staffId: String,
        authUid: String,
        email: String,
        designation: String = "Teacher",
        mobileNumber: String = "9999999999"
    ) = UnifiedTeacherRecord(
        canonicalKey = canonicalKey,
        fullName = fullName,
        normalizedEmail = email.lowercase(),
        mobileNumber = mobileNumber,
        staffId = staffId,
        authUid = authUid,
        role = StaffRole.TEACHER,
        designation = designation,
        department = "Academics",
        source = TeacherRecordSource.ADMIN_CREATED,
        approvalStatus = AccountStatus.APPROVED,
        activationStatus = TeacherActivationStatus.ACTIVATED,
        isActive = true,
        classTeacherSections = emptyList(),
        assignedClasses = emptyList(),
        assignedSubjects = emptyList()
    )

    @Test
    fun teacherTeachingSingleSubjectAcrossThreeSectionsCountsOneSubjectAndNoFalseConflict() {
        val teacher = testTeacher(
            canonicalKey = "TR_DEELIP",
            fullName = "DEELIP JAISWAL",
            staffId = "TR-001",
            authUid = "uid_deelip",
            email = "deelip@example.com",
            designation = "Senior Teacher",
            mobileNumber = "9999999999"
        )
        val mappings = listOf(
            TeacherSubjectMapping(
                id = "m1",
                className = "7",
                section = "A",
                subjectName = "अंग्रेज़ी (English)",
                teacherName = "DEELIP JAISWAL",
                teacherUserId = "TR-001",
                teacherAuthUid = "uid_deelip",
                periodsPerWeek = 6,
                active = true
            ),
            TeacherSubjectMapping(
                id = "m2",
                className = "7",
                section = "B",
                subjectName = "English",
                teacherName = "DEELIP JAISWAL",
                teacherUserId = "TR-001",
                teacherAuthUid = "uid_deelip",
                periodsPerWeek = 6,
                active = true
            ),
            TeacherSubjectMapping(
                id = "m3",
                className = "7",
                section = "E",
                subjectName = "अंग्रेज़ी (English)",
                teacherName = "DEELIP JAISWAL",
                teacherUserId = "TR-001",
                teacherAuthUid = "uid_deelip",
                periodsPerWeek = 6,
                active = true
            )
        )
        // Even with bilingual subject name + stale syncStatus = REVIEW_REQUIRED, 0 real clashes -> No Clash / OK
        val entries = listOf(
            TimetableEntry(
                id = "e1",
                className = "7",
                section = "A",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 1,
                subjectName = "English",
                teacherName = "DEELIP JAISWAL",
                teacherUserId = "TR-001",
                teacherAuthUid = "uid_deelip",
                syncStatus = "REVIEW_REQUIRED"
            ),
            TimetableEntry(
                id = "e2",
                className = "7",
                section = "B",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 2,
                subjectName = "अंग्रेज़ी (English)",
                teacherName = "DEELIP JAISWAL",
                teacherUserId = "TR-001",
                teacherAuthUid = "uid_deelip",
                syncStatus = "SYNCED"
            ),
            TimetableEntry(
                id = "e3",
                className = "7",
                section = "E",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 3,
                subjectName = "English",
                teacherName = "DEELIP JAISWAL",
                teacherUserId = "TR-001",
                teacherAuthUid = "uid_deelip",
                syncStatus = "SYNCED"
            )
        )

        val metrics = TeacherAllocationEngine.computeDashboardMetrics(
            teachers = listOf(teacher),
            mappings = mappings,
            classTeacherAssignments = emptyList(),
            timetableEntries = entries,
            config = TimetableConfig(maxTeacherPeriodsPerWeek = 30)
        )

        val summary = metrics.teacherSummaries.single()
        assertEquals(1, summary.distinctSubjects.size)
        assertFalse(summary.isMultiSubject)
        assertEquals(3, summary.distinctClassSections.size)
        assertEquals(18, summary.allocatedPeriodsPerWeek)
        assertEquals(0, summary.conflictCount)
        assertEquals(TeacherAllocationStatus.COMPLETE, summary.status)
        assertEquals("No Clash / OK", summary.status.englishLabel)
        assertEquals(0, metrics.multiSubjectTeachers)
        assertEquals(0, metrics.timetableConflictsCount)
    }

    @Test
    fun teacherWithRealDoubleBookingOrMultiSubjectIsDetectedAccurately() {
        val teacher = testTeacher(
            canonicalKey = "TR_MULTI",
            fullName = "RAMESH VERMA",
            staffId = "TR-002",
            authUid = "uid_ramesh",
            email = "ramesh@example.com",
            designation = "Teacher",
            mobileNumber = "8888888888"
        )
        val mappings = listOf(
            TeacherSubjectMapping(
                id = "m1",
                className = "8",
                section = "A",
                subjectName = "गणित (Mathematics)",
                teacherName = "RAMESH VERMA",
                teacherUserId = "TR-002",
                teacherAuthUid = "uid_ramesh",
                periodsPerWeek = 6,
                active = true
            ),
            TeacherSubjectMapping(
                id = "m2",
                className = "8",
                section = "A",
                subjectName = "विज्ञान (Science)",
                teacherName = "RAMESH VERMA",
                teacherUserId = "TR-002",
                teacherAuthUid = "uid_ramesh",
                periodsPerWeek = 6,
                active = true
            )
        )
        // Real double-booking: MONDAY Period 2 in BOTH 8-A and 8-B
        val entries = listOf(
            TimetableEntry(
                id = "e1",
                className = "8",
                section = "A",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 2,
                subjectName = "गणित (Mathematics)",
                teacherName = "RAMESH VERMA",
                teacherUserId = "TR-002",
                teacherAuthUid = "uid_ramesh"
            ),
            TimetableEntry(
                id = "e2",
                className = "8",
                section = "B",
                dayOfWeek = SchoolDayOfWeek.MONDAY.name,
                periodNumber = 2,
                subjectName = "विज्ञान (Science)",
                teacherName = "RAMESH VERMA",
                teacherUserId = "TR-002",
                teacherAuthUid = "uid_ramesh"
            )
        )

        val metrics = TeacherAllocationEngine.computeDashboardMetrics(
            teachers = listOf(teacher),
            mappings = mappings,
            classTeacherAssignments = emptyList(),
            timetableEntries = entries,
            config = TimetableConfig(maxTeacherPeriodsPerWeek = 30)
        )

        val summary = metrics.teacherSummaries.single()
        assertEquals(2, summary.distinctSubjects.size)
        assertTrue(summary.isMultiSubject)
        assertEquals(1, metrics.multiSubjectTeachers)
        assertTrue(summary.conflictCount >= 1)
        assertEquals(TeacherAllocationStatus.CONFLICT, summary.status)
        assertTrue(metrics.timetableConflictsCount >= 1)
    }

    @Test
    fun vicePrincipalAssignmentStrictlyRestrictedToSuperAdminOwner() {
        val adminAttempt = DynamicRbacEngine.validateRoleMutation(
            actorRole = StaffRole.ADMIN,
            actorEmail = "admin@school.com",
            actorUid = "uid_admin",
            ownerId = "uid_owner",
            targetUid = "uid_teacher",
            targetEmail = "teacher@school.com",
            targetExistingRole = StaffRole.TEACHER,
            proposedRole = StaffRole.VICE_PRINCIPAL
        )
        assertFalse(adminAttempt.allowed)

        val principalAttempt = DynamicRbacEngine.validateRoleMutation(
            actorRole = StaffRole.PRINCIPAL,
            actorEmail = "principal@school.com",
            actorUid = "uid_principal",
            ownerId = "uid_owner",
            targetUid = "uid_teacher",
            targetEmail = "teacher@school.com",
            targetExistingRole = StaffRole.TEACHER,
            proposedRole = StaffRole.VICE_PRINCIPAL
        )
        assertFalse(principalAttempt.allowed)

        val ownerAttempt = DynamicRbacEngine.validateRoleMutation(
            actorRole = StaffRole.SUPER_ADMIN,
            actorEmail = BOOTSTRAP_PRINCIPAL_EMAIL,
            actorUid = "uid_owner",
            ownerId = "uid_owner",
            targetUid = "uid_teacher",
            targetEmail = "teacher@school.com",
            targetExistingRole = StaffRole.TEACHER,
            proposedRole = StaffRole.VICE_PRINCIPAL
        )
        assertTrue(ownerAttempt.allowed)

        val record = VicePrincipalAppointmentRecord(
            id = "VP_101",
            userUid = "uid_teacher",
            userName = "Sunita Sharma",
            userEmail = "sunita@school.com",
            employeeId = "EMP-204",
            designation = "Senior Lecturer",
            wingScope = VicePrincipalWingScope.HIGH_SCHOOL.name,
            effectiveFromDate = "2026-07-01",
            status = PrincipalAppointmentStatus.ACTIVE.name
        )
        val roundTrip = VicePrincipalAppointmentRecord.fromMap(record.toMap())
        assertEquals("VP_101", roundTrip.id)
        assertEquals(VicePrincipalWingScope.HIGH_SCHOOL, roundTrip.wingScopeEnum)
        assertEquals(PrincipalAppointmentStatus.ACTIVE, roundTrip.statusEnum)
    }

    @Test
    fun busRoutePickerStopsAndSampleTemplateWorkEndToEnd() {
        val route = BusRoute(
            id = "r1",
            routeNo = "Route-01",
            routeName = "Shajapur City Express",
            busNumber = "MP-42-P-1024",
            startingPoint = "Bus Stand",
            routeWaypoints = listOf("Bus Stand", "Nai Sadak", "AB Road"),
            stops = "AB Road, Kali Sindh Bridge, Sandipani Campus",
            destination = "Sandipani Campus",
            driverName = "Ramesh Driver"
        )
        val stops = StudentBusRoutePickerHelper.extractStopsForRoute(route)
        assertEquals(listOf("Bus Stand", "Nai Sadak", "AB Road", "Kali Sindh Bridge", "Sandipani Campus"), stops)
        assertTrue(StudentBusRoutePickerHelper.formatRoutePrimaryLabel(route).contains("MP-42-P-1024"))

        val sampleCsv = StudentImportHelper.generateSampleTemplateCsv()
        assertTrue(sampleCsv.contains("Is Minority"))
        assertTrue(sampleCsv.contains("Minority Community"))
        assertTrue(sampleCsv.contains("Bus Route No"))
        assertTrue(sampleCsv.contains("Bus Stop Name"))

        val raw = StudentImportHelper.readSpreadsheetFromStream(
            fileName = "sample.csv",
            isExcel = false,
            inputStream = sampleCsv.byteInputStream()
        ).getOrThrow()
        val parsed = StudentImportHelper.buildStudentsWithMapping(
            fileName = raw.fileName,
            dataRows = raw.dataRows,
            columnMapping = raw.autoMapping
        )
        assertEquals(2, parsed.validStudents.size)
        assertEquals("Route-01", parsed.validStudents[0].busRouteNo)
        assertEquals("बस स्टैंड शाजापुर", parsed.validStudents[0].busStopName)
        assertFalse(parsed.validStudents[0].isMinority)
        assertTrue(parsed.validStudents[1].isMinority)
    }

    @Test
    fun classTeacherRbacDefaultsAndSuperAdminOwnerRecognitionWorkCorrectly() {
        val ctDefaults = DynamicRbacEngine.defaultPermissionsForRole(StaffRole.CLASS_TEACHER)
        // Expected ON defaults
        assertEquals(true, ctDefaults[DynamicPermissionKey.ATTENDANCE_SUBMIT])
        assertEquals(true, ctDefaults[DynamicPermissionKey.REPORTS_VIEW])
        assertEquals(true, ctDefaults[DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW])
        assertEquals(true, ctDefaults[DynamicPermissionKey.EXAMS_MANAGE])
        assertEquals(true, ctDefaults[DynamicPermissionKey.RUBRIC_CREATE_EDIT])
        assertEquals(true, ctDefaults[DynamicPermissionKey.RUBRIC_EVALUATE])
        assertEquals(true, ctDefaults[DynamicPermissionKey.RUBRIC_VIEW_REPORTS])
        assertEquals(true, ctDefaults[DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12])
        assertEquals(true, ctDefaults[DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE])
        assertEquals(true, ctDefaults[DynamicPermissionKey.COUNSELING_CONDUCT_TEST])
        assertEquals(true, ctDefaults[DynamicPermissionKey.COUNSELING_VIEW_REPORTS])
        assertEquals(true, ctDefaults[DynamicPermissionKey.COUNSELING_PTM_TRACKER])
        assertEquals(true, ctDefaults[DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF])

        // Expected OFF defaults
        assertEquals(false, ctDefaults[DynamicPermissionKey.ATTENDANCE_APPROVE])
        assertEquals(false, ctDefaults[DynamicPermissionKey.REPORTS_PRINT])
        assertEquals(false, ctDefaults[DynamicPermissionKey.REPORTS_EXPORT_PDF])
        assertEquals(false, ctDefaults[DynamicPermissionKey.REPORTS_EXPORT_EXCEL])
        assertEquals(false, ctDefaults[DynamicPermissionKey.TIMETABLE_EDIT])
        assertEquals(false, ctDefaults[DynamicPermissionKey.STUDENTS_MANAGE])
        assertEquals(false, ctDefaults[DynamicPermissionKey.TRANSPORT_MANAGE])
        assertEquals(false, ctDefaults[DynamicPermissionKey.USERS_MANAGE])
        assertEquals(false, ctDefaults[DynamicPermissionKey.RUBRIC_APPROVE])
        assertEquals(false, ctDefaults[DynamicPermissionKey.RUBRIC_PRINT_EXPORT])
        assertEquals(false, ctDefaults[DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS])
        assertEquals(false, ctDefaults[DynamicPermissionKey.EXAM_APPROVE_RESULTS])
        assertEquals(false, ctDefaults[DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12])
        assertEquals(false, ctDefaults[DynamicPermissionKey.EXAM_MANAGE_TIMETABLE])
        assertEquals(false, ctDefaults[DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD])
        assertEquals(false, ctDefaults[DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD])
        assertEquals(false, ctDefaults[DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD])
        assertEquals(false, ctDefaults[DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES])
        assertEquals(false, ctDefaults[DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST])

        // Case-insensitive Super Admin / Owner recognition
        assertTrue(DynamicRbacEngine.isSuperAdminOrOwner(StaffRole.TEACHER, "JaiswalDilip8@gmail.com"))
        assertTrue(DynamicRbacEngine.isSuperAdminOrOwner(StaffRole.PRINCIPAL, "", isSuperAdminOwnerFlag = true))
        assertFalse(DynamicRbacEngine.isSuperAdminOrOwner(StaffRole.TEACHER, "teacher@school.edu"))
    }

    @Test
    fun classTeacherReportHelperBuildsAllFourTabSummariesAndDefaultersAccurately() {
        val students = listOf(
            Student(
                id = "s1",
                name = "Aarav Sharma",
                rollNo = "1",
                scholarNo = "1001",
                className = "8",
                section = "A",
                gender = StudentGender.MALE.name,
                category = StudentCategory.GEN.name,
                isMinority = false,
                transportMode = TransportMode.SCHOOL_BUS.name,
                busRouteNo = "Route-01",
                busStopName = "AB Road"
            ),
            Student(
                id = "s2",
                name = "Zoya Khan",
                rollNo = "2",
                scholarNo = "1002",
                className = "8",
                section = "A",
                gender = StudentGender.FEMALE.name,
                category = StudentCategory.OBC.name,
                isMinority = true,
                minorityCommunity = MinorityCommunity.MUSLIM.name,
                transportMode = TransportMode.WALKING.name
            ),
            Student(
                id = "s_other",
                name = "Other Class",
                rollNo = "1",
                className = "7",
                section = "B"
            )
        )

        val attendance = listOf(
            AttendanceRecord(
                id = "a1", dateIso = "2026-12-01", className = "8", section = "A",
                entries = mapOf("s1" to AttendanceStatus.PRESENT.name, "s2" to AttendanceStatus.ABSENT.name)
            ),
            AttendanceRecord(
                id = "a2", dateIso = "2026-12-02", className = "8", section = "A",
                entries = mapOf("s1" to AttendanceStatus.PRESENT.name, "s2" to AttendanceStatus.ABSENT.name)
            ),
            AttendanceRecord(
                id = "a3", dateIso = "2026-12-03", className = "8", section = "A",
                entries = mapOf("s1" to AttendanceStatus.PRESENT.name, "s2" to AttendanceStatus.PRESENT.name)
            ),
            AttendanceRecord(
                id = "a4", dateIso = "2026-12-04", className = "8", section = "A",
                entries = mapOf("s1" to AttendanceStatus.PRESENT.name, "s2" to AttendanceStatus.ABSENT.name)
            )
        )

        val marks = listOf(
            TermExamMarkRecord(
                id = "m1", studentId = "s1", className = "8", section = "A",
                obtainedMarks = 90.0, maxMarks = 100.0
            ),
            TermExamMarkRecord(
                id = "m2", studentId = "s2", className = "8", section = "A",
                obtainedMarks = 68.0, maxMarks = 100.0
            )
        )

        val psy = listOf(
            StudentPsychometricResult(
                id = "p1", studentId = "s1", attemptStatus = "COMPLETED",
                attemptDateIso = "2026-12-05", top3RiasecCode = "IRA",
                recommendedStreams = listOf("Science (PCM)"), dominantVark = "Visual"
            )
        )
        val ptms = listOf(
            PtmCounselingRecord(
                id = "ptm1", studentId = "s1", ptmDateIso = "2026-12-06",
                streamConsentStatus = PtmStreamConsentStatus.AGREED.name, followUpCompleted = true
            )
        )

        val summary = ClassTeacherReportHelper.buildReport(
            className = "8",
            section = "A",
            classTeacherName = "Suman Verma",
            students = students,
            attendanceRecords = attendance,
            termExamMarks = marks,
            pratibhaParvSheets = emptyList(),
            psychometricResults = psy,
            ptmRecords = ptms
        )

        assertEquals(2, summary.totalStudents)
        assertEquals(1, summary.defaulterCount)
        assertEquals(100.0, summary.attendanceRows.first { it.studentId == "s1" }.attendancePercent, 0.01)
        assertEquals(25.0, summary.attendanceRows.first { it.studentId == "s2" }.attendancePercent, 0.01)
        assertTrue(summary.attendanceRows.first { it.studentId == "s2" }.isDefaulter)

        assertEquals("A+", summary.academicRows.first { it.studentId == "s1" }.mpBoardGrade)
        assertEquals("B+", summary.academicRows.first { it.studentId == "s2" }.mpBoardGrade)
        assertEquals(1, summary.psychometricCompletedCount)
        assertEquals(1, summary.ptmCompletedCount)
        assertEquals(1, summary.minorityCount)
        assertEquals(1, summary.busStudentsCount)
    }
}

