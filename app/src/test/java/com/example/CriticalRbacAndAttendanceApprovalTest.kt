package com.example

import com.example.data.model.AttendanceLockStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.util.AttendanceApprovalDecision
import com.example.util.AttendanceApprovalEngine
import com.example.util.AttendanceApprovalStatus
import com.example.util.AttendanceSyncStatus
import com.example.util.DynamicPermissionKey
import com.example.util.DynamicRbacEngine
import com.example.util.OWNER_DISPLAY_NAME
import com.example.util.OWNER_ROLE_DISPLAY
import com.example.util.PrincipalAppointmentRecord
import com.example.util.PrincipalAppointmentStatus
import com.example.util.REPORT_EXPORT_DENIED_MESSAGE
import com.example.util.ReportOutputAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Comprehensive verification suite covering Part 6 acceptance criteria:
 * 1. Attendance Approval Workflow (Pending -> Approve / Return / Reject, No Self-Approval,
 *    Mandatory Reasons, Offline Unsynced Exclusion, Deterministic Deduplicated Notification ID, Conflict Detection)
 * 2. Owner Super Admin Verification & Principal Role Security (Deelip Jaiswal verified strictly by email,
 *    Admin/Principal blocked from appointing/modifying Principal or touching Owner)
 * 3. Dynamic Live Report Permission Switching (Principal blocked by default -> Super Admin enables -> allowed ->
 *    Super Admin disables -> blocked again; plus multi-role toggles & Individual User-Level Overrides)
 */
class CriticalRbacAndAttendanceApprovalTest {

    private val ownerUid = "owner_deelip_uid"
    private val principalUid = "principal_meena_uid"
    private val adminUid = "admin_rajesh_uid"
    private val teacherUid = "teacher_sunita_uid"
    private val vpUid = "vp_harish_uid"

    private fun baseSettings(
        roleMatrix: Map<String, Map<String, Boolean>> = emptyMap(),
        userOverrides: Map<String, Map<String, Boolean>> = emptyMap(),
        appointments: List<Map<String, Any>> = emptyList()
    ): SchoolSettings = SchoolSettings(
        ownerId = ownerUid,
        authorizedUids = listOf(ownerUid, principalUid, adminUid, teacherUid, vpUid),
        roleByUid = mapOf(
            ownerUid to StaffRole.SUPER_ADMIN.name,
            principalUid to StaffRole.PRINCIPAL.name,
            adminUid to StaffRole.ADMIN.name,
            teacherUid to StaffRole.TEACHER.name,
            vpUid to StaffRole.VICE_PRINCIPAL.name
        ),
        roleByEmail = mapOf(
            BOOTSTRAP_PRINCIPAL_EMAIL to StaffRole.SUPER_ADMIN.name,
            "principal@school.edu" to StaffRole.PRINCIPAL.name,
            "admin@school.edu" to StaffRole.ADMIN.name,
            "teacher@school.edu" to StaffRole.TEACHER.name
        ),
        rolePermissionsMatrix = roleMatrix,
        userPermissionOverrides = userOverrides,
        principalAppointments = appointments
    )

    // =========================================================================
    // 1. ATTENDANCE APPROVAL WORKFLOW, NO SELF-APPROVAL, OFFLINE & DEDUP TESTS
    // =========================================================================

    @Test
    fun attendanceApproval_endToEndValidationAndNoSelfApproval() {
        val syncedPendingRecord = AttendanceRecord(
            id = "${ownerUid}_2026-10-20_6_A",
            ownerId = ownerUid,
            dateIso = "2026-10-20",
            className = "6",
            section = "A",
            totalStudents = 30,
            presentCount = 28,
            absentCount = 2,
            entries = mapOf("stu_1" to "PRESENT", "stu_2" to "ABSENT"),
            markedByUid = teacherUid,
            markedByName = "Sunita Sharma",
            markedByRole = StaffRole.TEACHER.name,
            lockStatus = AttendanceLockStatus.SUBMITTED.name,
            approvalStatus = AttendanceApprovalStatus.PENDING_APPROVAL.name,
            syncStatus = AttendanceSyncStatus.SYNCED.name
        )

        // Pending count includes synced pending record, excludes local offline unsynced record
        val localOfflineRecord = syncedPendingRecord.copy(
            id = "offline_1",
            syncStatus = AttendanceSyncStatus.LOCAL_OFFLINE.name
        )
        assertTrue(AttendanceApprovalEngine.isPendingServerApproval(syncedPendingRecord))
        assertFalse(AttendanceApprovalEngine.isPendingServerApproval(localOfflineRecord))
        assertEquals(1, AttendanceApprovalEngine.countPendingApprovals(listOf(syncedPendingRecord, localOfflineRecord)))

        // Deterministic notification ID guarantees zero duplicate notifications on retry
        val notif1 = AttendanceApprovalEngine.buildDeterministicApprovalNotificationId(syncedPendingRecord.id)
        val notif2 = AttendanceApprovalEngine.buildDeterministicApprovalNotificationId(syncedPendingRecord.id)
        assertEquals(notif1, notif2)
        assertTrue(notif1.startsWith("att_appr_"))

        // Strict Safety Rule: Teacher CANNOT self-approve even if attendance.approve were somehow enabled
        val selfApprove = AttendanceApprovalEngine.validateDecision(
            record = syncedPendingRecord,
            actorUid = teacherUid,
            canApproveAttendance = true,
            decision = AttendanceApprovalDecision.APPROVE,
            remark = "Self"
        )
        assertFalse(selfApprove.valid)
        assertTrue(selfApprove.errorMessage.orEmpty().contains("स्वयं"))

        // User without live attendance.approve permission is denied
        val noPerm = AttendanceApprovalEngine.validateDecision(
            record = syncedPendingRecord,
            actorUid = vpUid,
            canApproveAttendance = false,
            decision = AttendanceApprovalDecision.APPROVE,
            remark = ""
        )
        assertFalse(noPerm.valid)

        // Offline unsynced record cannot be approved
        val offlineApprove = AttendanceApprovalEngine.validateDecision(
            record = localOfflineRecord,
            actorUid = principalUid,
            canApproveAttendance = true,
            decision = AttendanceApprovalDecision.APPROVE,
            remark = ""
        )
        assertFalse(offlineApprove.valid)

        // Return for Correction & Reject require mandatory reason (>= 3 chars)
        val returnNoReason = AttendanceApprovalEngine.validateDecision(
            record = syncedPendingRecord,
            actorUid = principalUid,
            canApproveAttendance = true,
            decision = AttendanceApprovalDecision.RETURN_FOR_CORRECTION,
            remark = "no"
        )
        assertFalse(returnNoReason.valid)

        val returnWithReason = AttendanceApprovalEngine.validateDecision(
            record = syncedPendingRecord,
            actorUid = principalUid,
            canApproveAttendance = true,
            decision = AttendanceApprovalDecision.RETURN_FOR_CORRECTION,
            remark = "Roll 12 marked absent by mistake"
        )
        assertTrue(returnWithReason.valid)

        val rejectNoReason = AttendanceApprovalEngine.validateDecision(
            record = syncedPendingRecord,
            actorUid = adminUid,
            canApproveAttendance = true,
            decision = AttendanceApprovalDecision.REJECT,
            remark = ""
        )
        assertFalse(rejectNoReason.valid)

        val rejectWithReason = AttendanceApprovalEngine.validateDecision(
            record = syncedPendingRecord,
            actorUid = adminUid,
            canApproveAttendance = true,
            decision = AttendanceApprovalDecision.REJECT,
            remark = "Duplicate class submission"
        )
        assertTrue(rejectWithReason.valid)

        // Authorized Principal / Admin / Super Admin succeeds approving teacher's record
        val validApprove = AttendanceApprovalEngine.validateDecision(
            record = syncedPendingRecord,
            actorUid = principalUid,
            canApproveAttendance = true,
            decision = AttendanceApprovalDecision.APPROVE,
            remark = ""
        )
        assertTrue(validApprove.valid)

        // Sync Conflict Detection
        assertTrue(
            AttendanceApprovalEngine.detectSyncConflict(
                existingServerMarkedByUid = teacherUid,
                existingApprovalStatus = AttendanceApprovalStatus.PENDING_APPROVAL.name,
                existingEntries = mapOf("stu_1" to "PRESENT"),
                incomingMarkedByUid = "other_teacher_uid",
                incomingEntries = mapOf("stu_1" to "ABSENT")
            )
        )
        assertFalse(
            AttendanceApprovalEngine.detectSyncConflict(
                existingServerMarkedByUid = teacherUid,
                existingApprovalStatus = AttendanceApprovalStatus.PENDING_APPROVAL.name,
                existingEntries = mapOf("stu_1" to "PRESENT"),
                incomingMarkedByUid = teacherUid,
                incomingEntries = mapOf("stu_1" to "PRESENT")
            )
        )
    }

    // =========================================================================
    // 2. OWNER SUPER ADMIN IDENTITY & PRINCIPAL ROLE SECURITY TESTS
    // =========================================================================

    @Test
    fun ownerSuperAdmin_verifiedByEmailAndProtectedFromAllNonOwners() {
        assertEquals("Deelip Jaiswal", OWNER_DISPLAY_NAME)
        assertEquals("Deelip Jaiswal – Owner / Super Admin", OWNER_ROLE_DISPLAY)

        // Strict email verification (display name alone NEVER grants Owner)
        assertTrue(DynamicRbacEngine.isVerifiedOwnerEmail(BOOTSTRAP_PRINCIPAL_EMAIL))
        assertTrue(DynamicRbacEngine.isVerifiedOwnerEmail("JAISWALDILIP8@GMAIL.COM"))
        assertFalse(DynamicRbacEngine.isVerifiedOwnerEmail("impostor.deelip@gmail.com"))
        assertFalse(DynamicRbacEngine.isVerifiedOwnerEmail(""))

        // Ordinary Admin CANNOT appoint a Principal
        val adminAppointsPrincipal = DynamicRbacEngine.validateRoleMutation(
            actorRole = StaffRole.ADMIN,
            actorEmail = "admin@school.edu",
            actorUid = adminUid,
            ownerId = ownerUid,
            targetUid = teacherUid,
            targetEmail = "teacher@school.edu",
            targetExistingRole = StaffRole.TEACHER,
            proposedRole = StaffRole.PRINCIPAL
        )
        assertFalse(adminAppointsPrincipal.allowed)

        // Principal CANNOT appoint another Principal or revoke a Principal
        val principalAppointsPrincipal = DynamicRbacEngine.validateRoleMutation(
            actorRole = StaffRole.PRINCIPAL,
            actorEmail = "principal@school.edu",
            actorUid = principalUid,
            ownerId = ownerUid,
            targetUid = teacherUid,
            targetEmail = "teacher@school.edu",
            targetExistingRole = StaffRole.TEACHER,
            proposedRole = StaffRole.PRINCIPAL
        )
        assertFalse(principalAppointsPrincipal.allowed)

        // Admin CANNOT demote or touch Owner Super Admin account
        val adminTouchesOwner = DynamicRbacEngine.validateRoleMutation(
            actorRole = StaffRole.ADMIN,
            actorEmail = "admin@school.edu",
            actorUid = adminUid,
            ownerId = ownerUid,
            targetUid = ownerUid,
            targetEmail = BOOTSTRAP_PRINCIPAL_EMAIL,
            targetExistingRole = StaffRole.SUPER_ADMIN,
            proposedRole = StaffRole.TEACHER
        )
        assertFalse(adminTouchesOwner.allowed)

        // Principal CANNOT modify Owner Super Admin account
        val principalTouchesOwner = DynamicRbacEngine.validateRoleMutation(
            actorRole = StaffRole.PRINCIPAL,
            actorEmail = "principal@school.edu",
            actorUid = principalUid,
            ownerId = ownerUid,
            targetUid = ownerUid,
            targetEmail = BOOTSTRAP_PRINCIPAL_EMAIL,
            targetExistingRole = StaffRole.SUPER_ADMIN,
            proposedRole = StaffRole.ADMIN
        )
        assertFalse(principalTouchesOwner.allowed)

        // Verified Owner Super Admin CAN appoint and revoke a Principal
        val ownerAppointsPrincipal = DynamicRbacEngine.validateRoleMutation(
            actorRole = StaffRole.SUPER_ADMIN,
            actorEmail = BOOTSTRAP_PRINCIPAL_EMAIL,
            actorUid = ownerUid,
            ownerId = ownerUid,
            targetUid = teacherUid,
            targetEmail = "teacher@school.edu",
            targetExistingRole = StaffRole.TEACHER,
            proposedRole = StaffRole.PRINCIPAL
        )
        assertTrue(ownerAppointsPrincipal.allowed)

        val ownerRevokesPrincipal = DynamicRbacEngine.validateRoleMutation(
            actorRole = StaffRole.SUPER_ADMIN,
            actorEmail = BOOTSTRAP_PRINCIPAL_EMAIL,
            actorUid = ownerUid,
            ownerId = ownerUid,
            targetUid = principalUid,
            targetEmail = "principal@school.edu",
            targetExistingRole = StaffRole.PRINCIPAL,
            proposedRole = StaffRole.TEACHER
        )
        assertTrue(ownerRevokesPrincipal.allowed)
    }

    // =========================================================================
    // 3. DYNAMIC LIVE REPORT PERMISSION SWITCHING & USER OVERRIDES
    // =========================================================================

    @Test
    fun dynamicPermissions_principalPrintPdfExcelToggleAndUserOverridesWorkLive() {
        // Step A: Default State — Principal can VIEW reports, but Print/PDF/Excel are OFF by default
        val defaultSettings = baseSettings()
        val principalDefaultPerms = EffectivePermissions.from(
            settings = defaultSettings,
            role = StaffRole.PRINCIPAL,
            userUid = principalUid,
            userEmail = "principal@school.edu"
        )
        assertTrue(principalDefaultPerms.canViewReports)
        assertFalse(principalDefaultPerms.canPrintReports)
        assertFalse(principalDefaultPerms.canExportPdfReports)
        assertFalse(principalDefaultPerms.canExportExcelReports)
        assertTrue(principalDefaultPerms.canApproveAttendance)

        // Backend guard returns exact required message when blocked
        val pdfBlockedRes = DynamicRbacEngine.authorizeReportOutput(principalDefaultPerms, ReportOutputAction.EXPORT_PDF)
        assertTrue(pdfBlockedRes.isFailure)
        assertEquals(REPORT_EXPORT_DENIED_MESSAGE, pdfBlockedRes.exceptionOrNull()?.message)

        val printBlockedRes = DynamicRbacEngine.authorizeReportOutput(principalDefaultPerms, ReportOutputAction.PRINT)
        assertTrue(printBlockedRes.isFailure)

        // Step B: Super Admin enables Print & PDF for Principal dynamically in Role Matrix -> IMMEDIATELY ALLOWED!
        val enabledSettings = baseSettings(
            roleMatrix = mapOf(
                StaffRole.PRINCIPAL.name to mapOf(
                    DynamicPermissionKey.REPORTS_PRINT.key to true,
                    DynamicPermissionKey.REPORTS_EXPORT_PDF.key to true,
                    DynamicPermissionKey.REPORTS_EXPORT_EXCEL.key to false
                )
            )
        )
        val principalEnabledPerms = EffectivePermissions.from(
            settings = enabledSettings,
            role = StaffRole.PRINCIPAL,
            userUid = principalUid,
            userEmail = "principal@school.edu"
        )
        assertTrue(DynamicRbacEngine.authorizeReportOutput(principalEnabledPerms, ReportOutputAction.PRINT).isSuccess)
        assertTrue(DynamicRbacEngine.authorizeReportOutput(principalEnabledPerms, ReportOutputAction.EXPORT_PDF).isSuccess)
        assertTrue(DynamicRbacEngine.authorizeReportOutput(principalEnabledPerms, ReportOutputAction.EXPORT_EXCEL).isFailure)

        // Step C: Super Admin disables Print & PDF for Principal again -> IMMEDIATELY RESTRICTED!
        val disabledAgainSettings = baseSettings(
            roleMatrix = mapOf(
                StaffRole.PRINCIPAL.name to mapOf(
                    DynamicPermissionKey.REPORTS_PRINT.key to false,
                    DynamicPermissionKey.REPORTS_EXPORT_PDF.key to false,
                    DynamicPermissionKey.REPORTS_EXPORT_EXCEL.key to false
                )
            )
        )
        val principalDisabledAgain = EffectivePermissions.from(
            settings = disabledAgainSettings,
            role = StaffRole.PRINCIPAL,
            userUid = principalUid,
            userEmail = "principal@school.edu"
        )
        assertTrue(DynamicRbacEngine.authorizeReportOutput(principalDisabledAgain, ReportOutputAction.PRINT).isFailure)
        assertTrue(DynamicRbacEngine.authorizeReportOutput(principalDisabledAgain, ReportOutputAction.EXPORT_PDF).isFailure)

        // Step D: Dynamic toggle on another role (VICE_PRINCIPAL granted attendance.approve + Excel export)
        val vpEnabledSettings = baseSettings(
            roleMatrix = mapOf(
                StaffRole.VICE_PRINCIPAL.name to mapOf(
                    DynamicPermissionKey.ATTENDANCE_APPROVE.key to true,
                    DynamicPermissionKey.REPORTS_EXPORT_EXCEL.key to true
                )
            )
        )
        val vpPerms = EffectivePermissions.from(vpEnabledSettings, StaffRole.VICE_PRINCIPAL, userUid = vpUid, userEmail = "vp@school.edu")
        assertTrue(vpPerms.canApproveAttendance)
        assertTrue(vpPerms.canExportExcelReports)
        assertFalse(vpPerms.canExportPdfReports)

        // Step E: Individual User-Level Override overrides Base Role Matrix (e.g., Teacher gets Excel export; Admin restricted from Print)
        val userOverrideSettings = baseSettings(
            userOverrides = mapOf(
                teacherUid to mapOf(DynamicPermissionKey.REPORTS_EXPORT_EXCEL.key to true),
                adminUid to mapOf(DynamicPermissionKey.REPORTS_PRINT.key to false)
            )
        )
        val teacherWithOverride = EffectivePermissions.from(userOverrideSettings, StaffRole.TEACHER, userUid = teacherUid, userEmail = "teacher@school.edu")
        assertTrue(teacherWithOverride.canExportExcelReports)
        assertFalse(teacherWithOverride.canPrintReports)

        val adminWithOverride = EffectivePermissions.from(userOverrideSettings, StaffRole.ADMIN, userUid = adminUid, userEmail = "admin@school.edu")
        assertFalse(adminWithOverride.canPrintReports)
        assertTrue(adminWithOverride.canExportPdfReports)

        // Step F: Owner / Super Admin ALWAYS retains full unrestricted permissions
        val ownerPerms = EffectivePermissions.from(userOverrideSettings, StaffRole.SUPER_ADMIN, userUid = ownerUid, userEmail = BOOTSTRAP_PRINCIPAL_EMAIL)
        assertTrue(ownerPerms.isSuperAdminOwner)
        assertTrue(ownerPerms.canManagePrincipalRole)
        assertTrue(ownerPerms.canManageDynamicPermissions)
        assertTrue(ownerPerms.canApproveAttendance)
        assertTrue(ownerPerms.canViewReports)
        assertTrue(ownerPerms.canPrintReports)
        assertTrue(ownerPerms.canExportPdfReports)
        assertTrue(ownerPerms.canExportExcelReports)

        // Step G: Revoked Principal appointment suspends approval privilege automatically
        val revokedAppt = PrincipalAppointmentRecord(
            id = "appt_1",
            userUid = principalUid,
            userName = "Dr. Meena Verma",
            userEmail = "principal@school.edu",
            status = PrincipalAppointmentStatus.REVOKED.name
        ).toMap()
        val revokedSettings = baseSettings(appointments = listOf(revokedAppt))
        val revokedPrincipalPerms = EffectivePermissions.from(revokedSettings, StaffRole.PRINCIPAL, userUid = principalUid, userEmail = "principal@school.edu")
        assertFalse(revokedPrincipalPerms.canApproveAttendance)
    }
}
