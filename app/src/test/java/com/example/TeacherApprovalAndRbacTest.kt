package com.example

import com.example.auth.AuthRolePolicy
import com.example.auth.LoginPortalChoice
import com.example.data.model.AccountStatus
import com.example.data.model.AppNotification
import com.example.data.model.ApprovalCredentialsDispatch
import com.example.data.model.ClassTeacherAssignment
import com.example.data.model.DEFAULT_SCHOOL_ID
import com.example.data.model.EffectivePermissions
import com.example.data.model.RegistrationMessages
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.Student
import com.example.data.model.TeacherApprovalAssignment
import com.example.data.model.TeacherApprovalSummary
import com.example.data.model.TeacherClassIdMapper
import com.example.data.model.TeacherRegistration
import com.example.data.model.WorkspaceAccessState
import com.example.util.ClassAccessAndTimetableHelper
import com.example.util.CommunicationAndLocationHelper
import com.example.util.PasswordSecurityHelper
import com.example.util.TeacherIdentitySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeacherApprovalAndRbacTest {

    // -------------------------------------------------------------------------
    // TEST 1: Default registration role = TEACHER, status = PENDING_APPROVAL,
    // and exact bilingual submitted confirmation messages.
    // -------------------------------------------------------------------------
    @Test
    fun newTeacherRegistration_defaultsToTeacherAndPendingApproval() {
        val reg = TeacherRegistration(
            authUid = "teacher_uid_1",
            ownerId = "principal_uid_central",
            fullName = "रमेश शर्मा",
            email = "ramesh.teacher@example.com",
            mobileNumber = "9826012345",
            designation = "सहायक शिक्षक",
            requestedSubject = "गणित",
            requestedClass = "8",
            requestedSection = "A"
        )

        assertEquals(DEFAULT_SCHOOL_ID, reg.schoolId)
        assertEquals(StaffRole.TEACHER, reg.staffRole)
        assertEquals("TEACHER", reg.role)
        assertEquals(AccountStatus.PENDING_APPROVAL, reg.statusEnum)
        assertEquals("PENDING_APPROVAL", reg.accountStatus)
        assertFalse(reg.canMarkAttendance)
        assertFalse(reg.canAccessStudents)

        assertTrue(RegistrationMessages.HINDI_SUBMITTED.contains("Hamara school application mein aapka registration safaltapurvak ho gaya hai"))
        assertTrue(RegistrationMessages.HINDI_SUBMITTED.contains("Principal/Admin ki approval ke liye bheja gaya hai"))
        assertTrue(RegistrationMessages.ENGLISH_SUBMITTED.contains("Your registration has been submitted successfully"))
        assertTrue(RegistrationMessages.ENGLISH_SUBMITTED.contains("awaiting approval from the Principal or Administrator"))
    }

    // -------------------------------------------------------------------------
    // TEST 2: Pending, Rejected, and Inactive registrations are blocked from
    // Approved access state & counted accurately in TeacherApprovalSummary.
    // -------------------------------------------------------------------------
    @Test
    fun approvalSummary_countsAllAccountStatusesAccurately() {
        val registrations = listOf(
            TeacherRegistration(authUid = "u1", accountStatus = AccountStatus.PENDING_APPROVAL.name),
            TeacherRegistration(authUid = "u2", accountStatus = AccountStatus.PENDING_APPROVAL.name),
            TeacherRegistration(authUid = "u3", accountStatus = AccountStatus.APPROVED.name),
            TeacherRegistration(authUid = "u4", accountStatus = AccountStatus.REJECTED.name, rejectionReason = "Wrong school"),
            TeacherRegistration(authUid = "u5", accountStatus = AccountStatus.INACTIVE.name)
        )

        val summary = TeacherApprovalSummary.from(registrations)
        assertEquals(5, summary.totalTeachers)
        assertEquals(2, summary.pendingApproval)
        assertEquals(1, summary.approvedActive)
        assertEquals(1, summary.rejected)
        assertEquals(1, summary.inactive)

        val pendingGate: WorkspaceAccessState = WorkspaceAccessState.PendingApproval(
            registration = registrations[0],
            schoolName = "सरदार वल्लभभाई पटेल सांदीपनि विद्यालय, शाजापुर"
        )
        val rejectedGate: WorkspaceAccessState = WorkspaceAccessState.Rejected(
            registration = registrations[3],
            schoolName = "सरदार वल्लभभाई पटेल सांदीपनि विद्यालय, शाजापुर"
        )
        assertFalse(pendingGate is WorkspaceAccessState.Approved)
        assertFalse(rejectedGate is WorkspaceAccessState.Approved)
    }

    // -------------------------------------------------------------------------
    // TEST 3 & 4: Approved teacher accesses ONLY their assigned classes from
    // the SAME shared central school database student list.
    // -------------------------------------------------------------------------
    @Test
    fun approvedTeacher_withAssignedClasses_seesOnlyAssignedCentralStudents() {
        val centralOwnerId = "principal_central_owner"
        val centralStudents = listOf(
            Student(id = "s1", ownerId = centralOwnerId, name = "आरव वर्मा", className = "8", section = "A"),
            Student(id = "s2", ownerId = centralOwnerId, name = "प्रिया पटेल", className = "8", section = "B"),
            Student(id = "s3", ownerId = centralOwnerId, name = "कबीर मालवीय", className = "10", section = "A"),
            Student(id = "s4", ownerId = centralOwnerId, name = "अनन्या जोशी", className = "6", section = "A")
        )

        val teacherIdentity = TeacherIdentitySnapshot(
            uniqueUserId = "TCH-1010",
            authUid = "teacher_uid_approved",
            email = "sunita.teacher@example.com",
            approvedAssignedClasses = listOf("8", "10"),
            approvedAssignedSections = listOf("A")
        )

        val scope = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = StaffRole.TEACHER,
            identity = teacherIdentity,
            dateIso = "2026-11-26",
            assignments = emptyList(),
            delegations = emptyList()
        )

        assertTrue(scope.isRestrictedToAssignedClasses)
        assertTrue(scope.canAccessClass("8", "A"))
        assertTrue(scope.canAccessClass("10", "A"))
        assertFalse(scope.canAccessClass("8", "B"))
        assertFalse(scope.canAccessClass("6", "A"))

        val visibleToTeacher = scope.filterAccessibleStudents(centralStudents)
        assertEquals(listOf("s1", "s3"), visibleToTeacher.map { it.id })
    }

    // -------------------------------------------------------------------------
    // TEST 5: RBAC permissions matrix across all 7 school roles
    // -------------------------------------------------------------------------
    @Test
    fun rbacPermissions_enforcesLeastPrivilegeAcrossAllSevenRoles() {
        val settings = SchoolSettings(
            ownerId = "principal_central_owner",
            teacherCanMarkAttendance = true,
            teacherCanAddStudent = false,
            teacherCanDeleteStudent = false
        )

        // All 4 admin/principal roles get management privileges
        listOf(
            StaffRole.SUPER_ADMIN,
            StaffRole.ADMIN,
            StaffRole.PRINCIPAL,
            StaffRole.VICE_PRINCIPAL
        ).forEach { adminRole ->
            assertTrue("${adminRole.name} must be admin/principal", adminRole.isAdminOrPrincipal)
            val perms = EffectivePermissions.from(settings, adminRole)
            assertTrue(perms.actingAsPrincipal)
            assertTrue(perms.canManagePermissions)
            assertTrue(perms.canMarkAttendance)
            assertTrue(perms.canExportReports)
        }

        // Approved Teacher with attendance disabled by Principal during approval
        val restrictedTeacherProfile = StaffProfile(
            userId = "t_restricted",
            role = StaffRole.TEACHER.name,
            accountStatus = AccountStatus.APPROVED.name,
            canMarkAttendance = false,
            canAccessStudents = true
        )
        val teacherPerms = EffectivePermissions.from(settings, StaffRole.TEACHER, restrictedTeacherProfile)
        assertFalse(teacherPerms.actingAsPrincipal)
        assertFalse(teacherPerms.canManagePermissions)
        assertFalse(teacherPerms.canMarkAttendance)
        assertFalse(teacherPerms.canDeleteStudent)

        // Approved Teacher with attendance enabled by Principal
        val enabledTeacherProfile = StaffProfile(
            userId = "t_enabled",
            role = StaffRole.TEACHER.name,
            accountStatus = AccountStatus.APPROVED.name,
            canMarkAttendance = true,
            canAccessStudents = true
        )
        val enabledTeacherPerms = EffectivePermissions.from(settings, StaffRole.TEACHER, enabledTeacherProfile)
        assertFalse(enabledTeacherPerms.actingAsPrincipal)
        assertTrue(enabledTeacherPerms.canMarkAttendance)

        // Report Viewer is strictly read-only
        val reportViewerPerms = EffectivePermissions.from(settings, StaffRole.REPORT_VIEWER)
        assertFalse(reportViewerPerms.actingAsPrincipal)
        assertFalse(reportViewerPerms.canMarkAttendance)
        assertFalse(reportViewerPerms.canAddStudent)
        assertFalse(reportViewerPerms.canDeleteStudent)
        assertFalse(reportViewerPerms.canEditAnyStudentField)
        assertTrue(reportViewerPerms.canViewAttendance)
        assertTrue(reportViewerPerms.canExportReports)

        // Computer Operator can edit student records & export reports, but NEVER manage permissions
        val operatorPerms = EffectivePermissions.from(settings, StaffRole.COMPUTER_OPERATOR)
        assertFalse(operatorPerms.actingAsPrincipal)
        assertFalse(operatorPerms.canManagePermissions)
        assertTrue(operatorPerms.canAddStudent)
        assertTrue(operatorPerms.canExportReports)
    }

    // -------------------------------------------------------------------------
    // TEST 6: Multiple approved teachers access the same central student list
    // independently without cross-class leakage.
    // -------------------------------------------------------------------------
    @Test
    fun multipleApprovedTeachers_shareCentralDatabaseWithoutCrossClassLeakage() {
        val centralStudents = listOf(
            Student(id = "st_5a", ownerId = "central", name = "रोहन", className = "5", section = "A"),
            Student(id = "st_9b", ownerId = "central", name = "नेहा", className = "9", section = "B"),
            Student(id = "st_12a", ownerId = "central", name = "आर्यन", className = "12", section = "A")
        )

        val teacherOneScope = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = StaffRole.TEACHER,
            identity = TeacherIdentitySnapshot(
                authUid = "t1",
                approvedAssignedClasses = listOf("5"),
                approvedAssignedSections = listOf("A")
            ),
            dateIso = "2026-11-26",
            assignments = emptyList(),
            delegations = emptyList()
        )
        val teacherTwoScope = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = StaffRole.TEACHER,
            identity = TeacherIdentitySnapshot(
                authUid = "t2",
                approvedAssignedClasses = listOf("9"),
                approvedAssignedSections = listOf("B")
            ),
            dateIso = "2026-11-26",
            assignments = emptyList(),
            delegations = emptyList()
        )
        val principalScope = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = StaffRole.PRINCIPAL,
            identity = TeacherIdentitySnapshot(authUid = "principal"),
            dateIso = "2026-11-26",
            assignments = emptyList(),
            delegations = emptyList()
        )

        assertEquals(listOf("st_5a"), teacherOneScope.filterAccessibleStudents(centralStudents).map { it.id })
        assertEquals(listOf("st_9b"), teacherTwoScope.filterAccessibleStudents(centralStudents).map { it.id })
        assertEquals(3, principalScope.filterAccessibleStudents(centralStudents).size)
    }

    // -------------------------------------------------------------------------
    // TEST 7: AuthRolePolicy prevents privilege escalation & tracks read state
    // on persistent notifications.
    // -------------------------------------------------------------------------
    @Test
    fun authRolePolicy_preventsEscalation_andNotificationTracksReadByUser() {
        listOf(
            StaffRole.TEACHER,
            StaffRole.COMPUTER_OPERATOR,
            StaffRole.REPORT_VIEWER,
            StaffRole.STUDENT,
            StaffRole.PARENT
        ).forEach { nonAdminRole ->
            val decision = AuthRolePolicy.evaluateLoginAccess(
                authoritativeRole = nonAdminRole,
                requestedPortal = LoginPortalChoice.ADMIN_PRINCIPAL
            )
            assertFalse("${nonAdminRole.name} must never escalate", decision.effectiveAsAdminPrincipal)
            assertEquals(nonAdminRole, decision.effectiveRole)
            assertNotNull(decision.accessDeniedReason)
        }

        // Report Viewer & Computer Operator can enter Staff/Teacher portal cleanly without escalating
        val viewerDecision = AuthRolePolicy.evaluateLoginAccess(
            authoritativeRole = StaffRole.REPORT_VIEWER,
            requestedPortal = LoginPortalChoice.TEACHER
        )
        assertNull(viewerDecision.accessDeniedReason)
        assertFalse(viewerDecision.effectiveAsAdminPrincipal)
        assertEquals(StaffRole.REPORT_VIEWER, viewerDecision.effectiveRole)

        // Notification unread tracking
        val notif = AppNotification(
            id = "n1",
            ownerId = "principal_central",
            title = "New Teacher Registration Pending Approval",
            readByUids = listOf("admin_2")
        )
        assertFalse(notif.isReadBy("principal_central"))
        assertTrue(notif.isReadBy("admin_2"))
    }

    // -------------------------------------------------------------------------
    // TEST 8: TeacherClassIdMapper & TeacherApprovalAssignment map class_id /
    // section_id lists canonically and round-trip cleanly.
    // -------------------------------------------------------------------------
    @Test
    fun teacherClassIdMapper_mapsClassIdsAndSectionIdsCanonically() {
        assertEquals("CLASS_8", TeacherClassIdMapper.toClassId("8"))
        assertEquals("CLASS_10", TeacherClassIdMapper.toClassId("CLASS_10"))
        assertEquals("CLASS_NURSERY", TeacherClassIdMapper.toClassId("Nursery"))
        assertEquals("SEC_A", TeacherClassIdMapper.toSectionId("a"))
        assertEquals("SEC_B", TeacherClassIdMapper.toSectionId("SEC_B"))

        val classIds = TeacherClassIdMapper.toClassIds(listOf("8", "9", "8", " "))
        val sectionIds = TeacherClassIdMapper.toSectionIds(listOf("A", "B", "a"))
        assertEquals(listOf("CLASS_8", "CLASS_9"), classIds)
        assertEquals(listOf("SEC_A", "SEC_B"), sectionIds)
        assertEquals(listOf("8", "9"), TeacherClassIdMapper.fromClassIds(classIds))
        assertEquals(listOf("A", "B"), TeacherClassIdMapper.fromSectionIds(sectionIds))

        // Assignment constructed purely with classIds/sectionIds resolves human labels seamlessly
        val assignmentFromIds = TeacherApprovalAssignment(
            classIds = listOf("CLASS_7", "CLASS_8"),
            sectionIds = listOf("SEC_A", "SEC_C")
        )
        assertEquals(listOf("7", "8"), assignmentFromIds.resolvedClasses)
        assertEquals(listOf("A", "C"), assignmentFromIds.resolvedSections)
        assertEquals(listOf("CLASS_7", "CLASS_8"), assignmentFromIds.resolvedClassIds)
        assertEquals(listOf("SEC_A", "SEC_C"), assignmentFromIds.resolvedSectionIds)

        // Hydrating TeacherIdentitySnapshot from class_ids/section_ids with unambiguous single-section or explicit CT assignment
        // restricts student access strictly without Cartesian cross-class leakage
        val centralStudents = listOf(
            Student(id = "st7a", ownerId = "central", name = "कबीर", className = "7", section = "A"),
            Student(id = "st8c", ownerId = "central", name = "मीरा", className = "8", section = "C"),
            Student(id = "st8b", ownerId = "central", name = "रोहन", className = "8", section = "B"),
            Student(id = "st11a", ownerId = "central", name = "अर्जुन", className = "11", section = "A")
        )
        val explicitAssignments = listOf(
            ClassTeacherAssignment(
                id = "ct_7a",
                className = "7",
                section = "A",
                teacherAuthUid = "teacher_mapped_ids",
                active = true
            ),
            ClassTeacherAssignment(
                id = "ct_8c",
                className = "8",
                section = "C",
                teacherAuthUid = "teacher_mapped_ids",
                active = true
            )
        )
        val scope = ClassAccessAndTimetableHelper.resolveTeacherClassAccess(
            effectiveRole = StaffRole.TEACHER,
            identity = TeacherIdentitySnapshot(
                authUid = "teacher_mapped_ids",
                approvedAssignedClasses = TeacherClassIdMapper.fromClassIds(assignmentFromIds.resolvedClassIds),
                approvedAssignedSections = TeacherClassIdMapper.fromSectionIds(assignmentFromIds.resolvedSectionIds)
            ),
            dateIso = "2026-11-26",
            assignments = explicitAssignments,
            delegations = emptyList()
        )
        assertEquals(listOf("st7a", "st8c"), scope.filterAccessibleStudents(centralStudents).map { it.id })
    }

    // -------------------------------------------------------------------------
    // TEST 9: Approval credentials email includes User ID, temporary password,
    // class_ids/section_ids, sanitizes header newlines, and verifies PBKDF2 hash.
    // -------------------------------------------------------------------------
    @Test
    fun approvalCredentialsEmail_containsUserIdPasswordAndSanitizesHeaders() {
        val tempPw = PasswordSecurityHelper.generateSecurePassword(10)
        assertTrue(PasswordSecurityHelper.validatePasswordStrength(tempPw).isValid)
        val hashed = PasswordSecurityHelper.hashPassword(tempPw)
        assertTrue(PasswordSecurityHelper.verifyPassword(tempPw, hashed.saltHex, hashed.hashHex))
        assertFalse(PasswordSecurityHelper.verifyPassword("WrongPass99!", hashed.saltHex, hashed.hashHex))

        val dispatch = ApprovalCredentialsDispatch(
            recipientName = "सुनीता वर्मा",
            recipientEmail = "sunita.verma@example.com",
            recipientMobile = "9826099999",
            userId = "TCH-48291A",
            temporaryPassword = tempPw,
            roleLabel = StaffRole.TEACHER.englishLabel,
            assignedClasses = listOf("8", "9"),
            assignedSections = listOf("A"),
            classIds = listOf("CLASS_8", "CLASS_9"),
            sectionIds = listOf("SEC_A"),
            schoolNameEn = "Sandipani Vidyalaya\r\nInjected-Header: evil",
            isNewlyIssuedCredentials = true
        )

        val subject = CommunicationAndLocationHelper.buildApprovalCredentialsEmailSubject(dispatch)
        assertFalse("Email subject must never contain CR/LF", subject.contains("\r") || subject.contains("\n"))
        assertTrue(subject.contains("User ID & Password"))

        val body = CommunicationAndLocationHelper.buildApprovalCredentialsEmailBody(dispatch)
        assertTrue(body.contains("TCH-48291A"))
        assertTrue(body.contains(tempPw))
        assertTrue(body.contains("CLASS_8, CLASS_9"))
        assertTrue(body.contains("SEC_A"))
        assertTrue(body.contains("Change Password"))
    }
}
