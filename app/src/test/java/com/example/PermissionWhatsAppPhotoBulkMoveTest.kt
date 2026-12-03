package com.example

import com.example.auth.UserAuthRoleProfile
import com.example.data.model.AccountStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.ClassPermissionFlags
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.DakshataCompetencyRecord
import com.example.data.model.DakshataMarksSheet
import com.example.data.model.DakshataRemedialPlan
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherPermissionGrant
import com.example.data.model.TeacherSubjectMapping
import com.example.util.AttendancePermissionTier
import com.example.util.CentralizedPermissionService
import com.example.util.ClassSectionKey
import com.example.util.CommunicationAndLocationHelper
import com.example.util.MediaStorageHelper
import com.example.util.StudentSectionEAnalyzer
import com.example.util.TeacherIdentitySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionWhatsAppPhotoBulkMoveTest {

    // -------------------------------------------------------------------------
    // 1. CENTRALIZED PERMISSION MATRIX & CLASS-SECTION ISOLATION
    // -------------------------------------------------------------------------

    @Test
    fun `class teacher assigned to 6-E sees ONLY 6-E students and can mark 6-E attendance`() {
        val teacherIdentity = TeacherIdentitySnapshot(
            authUid = "uid_t1",
            uniqueUserId = "TCH-101",
            email = "meena@school.edu"
        )
        val ctAssignments = listOf(
            ClassTeacherAssignment(
                id = "ct_6_E",
                className = "6",
                section = "E",
                teacherUserId = "TCH-101",
                teacherAuthUid = "", // simulates imported teacher before UID link
                teacherEmail = "MEENA@SCHOOL.EDU",
                teacherName = "Meena Verma",
                active = true
            )
        )
        val settings = SchoolSettings(teacherCanMarkAttendance = false) // even if global default off, active CT assignment is honored

        val decision = CentralizedPermissionService.resolveAccess(
            authUid = "uid_t1",
            effectiveRole = StaffRole.TEACHER,
            identity = teacherIdentity,
            settings = settings,
            dateIso = "2026-12-02",
            classTeacherAssignments = ctAssignments
        )

        assertTrue(decision.isApprovedAndActive)
        assertFalse(decision.isUnrestrictedSchoolWide)
        assertFalse(decision.isUnassignedTeacher)
        assertEquals(AttendancePermissionTier.CLASS_TEACHER, decision.permissionTier)
        assertEquals(listOf(ClassSectionKey("6", "E")), decision.allAccessibleClassSections)

        val allStudents = listOf(
            Student(id = "s1", name = "Aarav", className = "6", section = "E"),
            Student(id = "s2", name = "Riya", className = "6", section = "A"),
            Student(id = "s3", name = "Kabir", className = "7", section = "E"),
            Student(id = "s4", name = "Diya", className = "8", section = "C")
        )
        val visible = decision.filterStudents(allStudents)
        assertEquals(listOf("s1"), visible.map { it.id })

        val cap6E = CentralizedPermissionService.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = teacherIdentity,
            settings = settings,
            className = "6",
            section = "E",
            dateIso = "2026-12-02",
            classTeacherAssignments = ctAssignments,
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = null
        )
        assertTrue(cap6E.isClassTeacherForThisClass)
        assertTrue(cap6E.canMarkAttendance)
        assertTrue(cap6E.canEditAttendanceBeforeLock)

        val cap6A = CentralizedPermissionService.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = teacherIdentity,
            settings = settings,
            className = "6",
            section = "A",
            dateIso = "2026-12-02",
            classTeacherAssignments = ctAssignments,
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = null
        )
        assertFalse(cap6A.canViewStudents)
        assertFalse(cap6A.canMarkAttendance)
    }

    @Test
    fun `subject teacher with multiple exact class-sections avoids Cartesian leakage and honors immediate Admin grant and revocation`() {
        val identity = TeacherIdentitySnapshot(
            authUid = "uid_sub",
            uniqueUserId = "TCH-202",
            email = "ravi@school.edu"
        )
        val mappings = listOf(
            TeacherSubjectMapping(
                id = "m1",
                className = "7",
                section = "A",
                subjectName = "Mathematics",
                teacherUserId = "TCH-202",
                teacherAuthUid = "uid_sub",
                teacherEmail = "ravi@school.edu",
                active = true
            ),
            TeacherSubjectMapping(
                id = "m2",
                className = "8",
                section = "C",
                subjectName = "Science",
                teacherUserId = "TCH-202",
                teacherAuthUid = "uid_sub",
                teacherEmail = "ravi@school.edu",
                active = true
            )
        )
        val decision = CentralizedPermissionService.resolveAccess(
            authUid = "uid_sub",
            effectiveRole = StaffRole.TEACHER,
            identity = identity,
            settings = SchoolSettings(),
            dateIso = "2026-12-02",
            subjectMappings = mappings
        )
        // Must see ONLY 7-A and 8-C (NEVER 7-C or 8-A!)
        assertEquals(
            setOf(ClassSectionKey("7", "A"), ClassSectionKey("8", "C")),
            decision.allAccessibleClassSections.toSet()
        )
        assertFalse(decision.canViewClassSection("7", "C"))
        assertFalse(decision.canViewClassSection("8", "A"))

        // Default Subject Teacher without explicit grant: view-only for 7-A
        val capDefault = CentralizedPermissionService.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = identity,
            settings = SchoolSettings(),
            className = "7",
            section = "A",
            dateIso = "2026-12-02",
            classTeacherAssignments = emptyList(),
            delegations = emptyList(),
            subjectMappings = mappings,
            permissionGrant = null
        )
        assertTrue(capDefault.canViewAttendance)
        assertFalse(capDefault.canMarkAttendance)

        // Admin explicitly grants Mark Attendance for 7-A -> immediately allowed
        val grantAllowed = TeacherPermissionGrant(
            teacherUid = "uid_sub",
            classSpecificGrants = mapOf(
                "7_A" to ClassPermissionFlags(
                    canViewStudents = true,
                    canViewAttendance = true,
                    canMarkAttendance = true,
                    canEditAttendanceBeforeLock = true
                )
            )
        )
        val capGranted = CentralizedPermissionService.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = identity,
            settings = SchoolSettings(),
            className = "7",
            section = "A",
            dateIso = "2026-12-02",
            classTeacherAssignments = emptyList(),
            delegations = emptyList(),
            subjectMappings = mappings,
            permissionGrant = grantAllowed
        )
        assertTrue(capGranted.canMarkAttendance)
        assertTrue(capGranted.canEditAttendanceBeforeLock)

        // Admin immediately revokes Mark Attendance for 7-A -> immediately denied
        val grantRevoked = grantAllowed.copy(
            classSpecificGrants = mapOf(
                "7_A" to ClassPermissionFlags(
                    canViewStudents = true,
                    canViewAttendance = true,
                    canMarkAttendance = false,
                    canEditAttendanceBeforeLock = false
                )
            )
        )
        val capRevoked = CentralizedPermissionService.resolveClassCapabilities(
            role = StaffRole.TEACHER,
            identity = identity,
            settings = SchoolSettings(),
            className = "7",
            section = "A",
            dateIso = "2026-12-02",
            classTeacherAssignments = emptyList(),
            delegations = emptyList(),
            subjectMappings = mappings,
            permissionGrant = grantRevoked
        )
        assertFalse(capRevoked.canMarkAttendance)
        assertFalse(capRevoked.canEditAttendanceBeforeLock)
    }

    @Test
    fun `unassigned teacher receives empty scope and clear warning message while read-only user cannot mark`() {
        val unassignedDecision = CentralizedPermissionService.resolveAccess(
            authUid = "uid_new",
            effectiveRole = StaffRole.TEACHER,
            identity = TeacherIdentitySnapshot(authUid = "uid_new", email = "new@school.edu"),
            settings = SchoolSettings(),
            dateIso = "2026-12-02"
        )
        assertTrue(unassignedDecision.isUnassignedTeacher)
        assertTrue(unassignedDecision.allAccessibleClassSections.isEmpty())
        assertEquals(CentralizedPermissionService.UNASSIGNED_CLASS_MESSAGE, unassignedDecision.unassignedWarningMessage)

        val readOnlyCap = CentralizedPermissionService.resolveClassCapabilities(
            role = StaffRole.REPORT_VIEWER,
            identity = TeacherIdentitySnapshot(authUid = "uid_ro", email = "ro@school.edu"),
            settings = SchoolSettings(),
            className = "6",
            section = "E",
            dateIso = "2026-12-02",
            classTeacherAssignments = emptyList(),
            delegations = emptyList(),
            subjectMappings = emptyList(),
            permissionGrant = TeacherPermissionGrant(
                teacherUid = "uid_ro",
                classSpecificGrants = mapOf("6_E" to ClassPermissionFlags(canViewAttendance = true, canMarkAttendance = true))
            ),
            userAuthRole = UserAuthRoleProfile(
                uid = "uid_ro",
                role = StaffRole.REPORT_VIEWER.name,
                accountStatus = AccountStatus.APPROVED.name,
                assignedClassSections = listOf("6-E")
            )
        )
        assertTrue(readOnlyCap.canViewAttendance)
        assertFalse("Read-only user must NEVER mark attendance", readOnlyCap.canMarkAttendance)
        assertFalse("Read-only user must NEVER edit attendance", readOnlyCap.canEditAttendanceBeforeLock)
    }

    // -------------------------------------------------------------------------
    // 2. WHATSAPP PHONE NORMALIZATION & UNICODE CLICK-TO-CHAT ENCODING
    // -------------------------------------------------------------------------

    @Test
    fun `whatsapp phone normalization handles Indian formats and rejects invalid numbers`() {
        assertEquals("919876543210", CommunicationAndLocationHelper.formatIndianWhatsAppNumber("9876543210"))
        assertEquals("919876543210", CommunicationAndLocationHelper.formatIndianWhatsAppNumber("09876543210"))
        assertEquals("919876543210", CommunicationAndLocationHelper.formatIndianWhatsAppNumber("+91 98765-43210"))
        assertEquals("919876543210", CommunicationAndLocationHelper.formatIndianWhatsAppNumber("(91) 98765 43210"))
        assertNull(CommunicationAndLocationHelper.formatIndianWhatsAppNumber(""))
        assertNull(CommunicationAndLocationHelper.formatIndianWhatsAppNumber("0000000000"))
        assertNull(CommunicationAndLocationHelper.formatIndianWhatsAppNumber("12345"))
        assertNull(CommunicationAndLocationHelper.formatIndianWhatsAppNumber("1234567890")) // Indian mobile must start 5-9
    }

    @Test
    fun `whatsapp click-to-chat url encodes Hindi and English with RFC-3986 percent-20 and no plus sign`() {
        val hindiEnglishMsg = "नमस्ते अभिभावक! Class 6-E की आज की उपस्थिति दर्ज हो गई है।"
        val url = CommunicationAndLocationHelper.buildWhatsAppUrl("+91 (98765) 43210", hindiEnglishMsg)
        assertNotNull(url)
        assertTrue(url!!.startsWith("https://wa.me/919876543210?text="))
        assertFalse("wa.me phone must not contain '+'", url.substringBefore("?").contains("+"))
        assertTrue("Spaces must be encoded as %20", url.contains("%20"))
        assertFalse("Spaces must not be encoded as '+'", url.substringAfter("?text=").contains("+"))

        val universal = CommunicationAndLocationHelper.buildWhatsAppUniversalClickToChatUrl(hindiEnglishMsg)
        assertNotNull(universal)
        assertTrue(universal!!.startsWith("https://wa.me/?text="))
    }

    // -------------------------------------------------------------------------
    // 3. AUTOMATIC PROFILE PHOTO OPTIMIZATION (<= 800px + <= 200px THUMBNAIL)
    // -------------------------------------------------------------------------

    @Test
    fun `profile photo optimizer downscales preserving aspect ratio, creates thumbnail, never upscales, and preserves non-image documents`() {
        val (profW, profH) = MediaStorageHelper.computeScaledDimensions(
            srcWidth = 2000,
            srcHeight = 1000,
            maxDimension = MediaStorageHelper.DEFAULT_PROFILE_MAX_PX
        )
        assertEquals(800, profW)
        assertEquals(400, profH) // exact 2:1 aspect ratio preserved

        val (thumbW, thumbH) = MediaStorageHelper.computeScaledDimensions(
            srcWidth = profW,
            srcHeight = profH,
            maxDimension = MediaStorageHelper.DEFAULT_THUMB_MAX_PX
        )
        assertEquals(200, thumbW)
        assertEquals(100, thumbH)

        // Portrait image preserves aspect ratio
        val (portW, portH) = MediaStorageHelper.computeScaledDimensions(
            srcWidth = 1200,
            srcHeight = 2400,
            maxDimension = MediaStorageHelper.DEFAULT_PROFILE_MAX_PX
        )
        assertEquals(400, portW)
        assertEquals(800, portH)

        // Must NEVER upscale small photos
        val (smallW, smallH) = MediaStorageHelper.computeScaledDimensions(
            srcWidth = 300,
            srcHeight = 200,
            maxDimension = MediaStorageHelper.DEFAULT_PROFILE_MAX_PX
        )
        assertEquals(300, smallW)
        assertEquals(200, smallH)

        // Non-image documents (PDF, Excel, CSV, DOCX) are supported and preserved untouched
        assertTrue(MediaStorageHelper.isSupportedNonImageDocument("marksheet.pdf", "application/pdf"))
        assertTrue(MediaStorageHelper.isSupportedNonImageDocument("students.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        assertTrue(MediaStorageHelper.isSupportedNonImageDocument("roster.csv", "text/csv"))
        assertTrue(MediaStorageHelper.isSupportedNonImageDocument("notice.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
        assertFalse(MediaStorageHelper.isSupportedNonImageDocument("photo.jpg", "image/jpeg"))
        assertFalse(MediaStorageHelper.isSupportedNonImageDocument("script.exe", "application/octet-stream"))
    }

    // -------------------------------------------------------------------------
    // 4. BULK STUDENT CLASS-SECTION MOVE (ID & RECORD INTEGRITY PRESERVED)
    // -------------------------------------------------------------------------

    @Test
    fun `bulk student move preserves existing student IDs, attendance, exam marks, and competency links`() {
        val students = listOf(
            Student(id = "stu_01", name = "Aarav", rollNo = "1", scholarNo = "SC01", className = "6", section = "A"),
            Student(id = "stu_02", name = "Priya", rollNo = "2", scholarNo = "SC02", className = "6", section = "A"),
            Student(id = "stu_03", name = "Rohan", rollNo = "3", scholarNo = "SC03", className = "6", section = "B")
        )
        val attendance = listOf(
            AttendanceRecord(
                id = "att_1",
                dateIso = "2026-12-01",
                className = "6",
                section = "A",
                entries = mapOf("stu_01" to AttendanceStatus.PRESENT.name, "stu_02" to AttendanceStatus.ABSENT.name)
            )
        )
        val marksSheets = listOf(
            DakshataMarksSheet(
                id = "mk_1",
                className = "6",
                section = "A",
                entries = mapOf("stu_01" to mapOf("studentId" to "stu_01", "marksObtained" to 18.0))
            )
        )
        val competencies = listOf(
            DakshataCompetencyRecord(id = "comp_1", studentId = "stu_02", className = "6", section = "A")
        )
        val remedials = listOf(
            DakshataRemedialPlan(id = "rem_1", studentId = "stu_01", className = "6", section = "A")
        )

        val plan = StudentSectionEAnalyzer.buildBulkClassSectionMovePlan(
            allStudents = students,
            selectedStudentIds = setOf("stu_01", "stu_02"),
            targetClassName = "6",
            targetSection = "E",
            existingClassSectionsMap = mapOf("6" to listOf("A", "B")),
            attendanceRecords = attendance,
            dakshataMarksSheets = marksSheets,
            dakshataCompetencyRecords = competencies,
            dakshataRemedialPlans = remedials
        )

        assertEquals(2, plan.updatesToApply.size)
        assertTrue(plan.newStudentsToAdd.isEmpty())
        assertEquals(listOf("stu_01", "stu_02"), plan.updatesToApply.map { it.second.id })
        assertTrue(plan.updatesToApply.all { it.second.className == "6" && it.second.section == "E" })
        assertEquals("SC01", plan.updatesToApply[0].second.scholarNo)
        assertEquals(2, plan.report.preservedStudentIdsCount)
        assertEquals(2, plan.report.preservedAttendanceLinksCount)
        assertEquals(1, plan.report.preservedExamMarksLinksCount)
        assertEquals(2, plan.report.preservedCompetencyLinksCount)
        assertTrue(plan.newlyCreatedClassSections.any { it.contains("Class 6 - Section E") })
    }
}
