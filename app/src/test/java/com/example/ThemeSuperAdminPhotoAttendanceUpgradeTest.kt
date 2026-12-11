package com.example

import com.example.data.model.AttendanceLockStatus
import com.example.data.model.AttendanceRecord
import com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.util.AppThemeOption
import com.example.util.AttendanceApprovalEngine
import com.example.util.AttendanceApprovalStatus
import com.example.util.DynamicPermissionKey
import com.example.util.DynamicRbacEngine
import com.example.util.PortraitBackgroundRemovalHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeSuperAdminPhotoAttendanceUpgradeTest {

    // =========================================================================
    // PART 1: 5-Theme Multi-Theme Resolution & Fallback
    // =========================================================================

    @Test
    fun allFiveEyeFriendlyThemesExistAndResolveCleanly() {
        assertEquals(5, AppThemeOption.entries.size)
        assertFalse(AppThemeOption.CLASSIC_LIGHT.isDark)
        assertFalse(AppThemeOption.EYE_COMFORT_SEPIA.isDark)
        assertTrue(AppThemeOption.MIDNIGHT_DARK.isDark)
        assertFalse(AppThemeOption.EMERALD_ACADEMIC.isDark)
        assertFalse(AppThemeOption.OCEANIC_TEAL.isDark)

        assertEquals(AppThemeOption.EYE_COMFORT_SEPIA, AppThemeOption.fromName("sepia"))
        assertEquals(AppThemeOption.MIDNIGHT_DARK, AppThemeOption.fromName("dark"))
        assertEquals(AppThemeOption.EMERALD_ACADEMIC, AppThemeOption.fromName("emerald"))
        assertEquals(AppThemeOption.OCEANIC_TEAL, AppThemeOption.fromName("oceanic"))
        assertEquals(AppThemeOption.CLASSIC_LIGHT, AppThemeOption.fromName("unknown_xyz"))
    }

    @Test
    fun themeResolutionPrioritizesUserPreferenceThenSchoolDefaultThenClassicLight() {
        // User has explicit preference -> wins over school default
        assertEquals(
            AppThemeOption.MIDNIGHT_DARK,
            AppThemeOption.resolveEffective(
                userPreferredTheme = AppThemeOption.MIDNIGHT_DARK.name,
                schoolDefaultTheme = AppThemeOption.EYE_COMFORT_SEPIA.name
            )
        )
        // User has no custom preference -> falls back to Super Admin school default
        assertEquals(
            AppThemeOption.EMERALD_ACADEMIC,
            AppThemeOption.resolveEffective(
                userPreferredTheme = "",
                schoolDefaultTheme = AppThemeOption.EMERALD_ACADEMIC.name
            )
        )
        // Neither set -> falls back to Sandipani Classic Light
        assertEquals(
            AppThemeOption.CLASSIC_LIGHT,
            AppThemeOption.resolveEffective(
                userPreferredTheme = null,
                schoolDefaultTheme = null
            )
        )
    }

    // =========================================================================
    // PART 2: Role-Level Matrix (incl. Wing In-charge Defaults) & User Overrides
    // =========================================================================

    @Test
    fun wingInchargeDefaultsAndIndividualUserOverridesWorkCorrectly() {
        val baseSettings = SchoolSettings(
            ownerId = "owner_1",
            defaultSchoolTheme = AppThemeOption.CLASSIC_LIGHT.name,
            superAdminNotificationsEnabled = true
        )

        // Pre-configured Wing In-charge defaults: Timetable edit + Reports view ON, Approve/Print/PDF/Excel OFF
        assertTrue(
            DynamicRbacEngine.hasPermission(
                userUid = "wing_uid_1",
                userEmail = "wing@school.edu.in",
                role = StaffRole.WING_INCHARGE,
                settings = baseSettings,
                key = DynamicPermissionKey.TIMETABLE_EDIT
            )
        )
        assertTrue(
            DynamicRbacEngine.hasPermission(
                userUid = "wing_uid_1",
                userEmail = "wing@school.edu.in",
                role = StaffRole.WING_INCHARGE,
                settings = baseSettings,
                key = DynamicPermissionKey.REPORTS_VIEW
            )
        )
        assertFalse(
            DynamicRbacEngine.hasPermission(
                userUid = "wing_uid_1",
                userEmail = "wing@school.edu.in",
                role = StaffRole.WING_INCHARGE,
                settings = baseSettings,
                key = DynamicPermissionKey.ATTENDANCE_APPROVE
            )
        )
        assertFalse(
            DynamicRbacEngine.hasPermission(
                userUid = "wing_uid_1",
                userEmail = "wing@school.edu.in",
                role = StaffRole.WING_INCHARGE,
                settings = baseSettings,
                key = DynamicPermissionKey.REPORTS_EXPORT_PDF
            )
        )

        // Individual user override grants PDF export to wing_uid_1 while revoking TIMETABLE_EDIT
        val overriddenSettings = baseSettings.copy(
            userPermissionOverrides = mapOf(
                "wing_uid_1" to mapOf(
                    DynamicPermissionKey.REPORTS_EXPORT_PDF.key to true,
                    DynamicPermissionKey.TIMETABLE_EDIT.key to false
                )
            )
        )
        assertTrue(
            DynamicRbacEngine.hasPermission(
                userUid = "wing_uid_1",
                userEmail = "wing@school.edu.in",
                role = StaffRole.WING_INCHARGE,
                settings = overriddenSettings,
                key = DynamicPermissionKey.REPORTS_EXPORT_PDF
            )
        )
        assertFalse(
            DynamicRbacEngine.hasPermission(
                userUid = "wing_uid_1",
                userEmail = "wing@school.edu.in",
                role = StaffRole.WING_INCHARGE,
                settings = overriddenSettings,
                key = DynamicPermissionKey.TIMETABLE_EDIT
            )
        )
        // Other Wing In-charge users remain unaffected by wing_uid_1's individual override
        assertTrue(
            DynamicRbacEngine.hasPermission(
                userUid = "wing_uid_2",
                userEmail = "wing2@school.edu.in",
                role = StaffRole.WING_INCHARGE,
                settings = overriddenSettings,
                key = DynamicPermissionKey.TIMETABLE_EDIT
            )
        )
    }

    // =========================================================================
    // PART 4: On-Device Portrait Background Removal Alpha Mask
    // =========================================================================

    @Test
    fun portraitBackgroundRemovalClearsUniformBackgroundAndPreservesCenterPortrait() {
        val w = 32
        val h = 32
        val bgColor = (0xFF shl 24) or (235 shl 16) or (240 shl 8) or 245 // light wall background
        val fgColor = (0xFF shl 24) or (110 shl 16) or (60 shl 8) or 45   // warm foreground portrait
        val pixels = IntArray(w * h) { bgColor }

        // Draw a centered subject silhouette (head + shoulders)
        for (y in 8 until 30) {
            for (x in 10 until 22) {
                pixels[y * w + x] = fgColor
            }
        }

        val alphaMask = PortraitBackgroundRemovalHelper.computeForegroundAlphaMask(
            pixels = pixels,
            width = w,
            height = h,
            sensitivity = 0.55f
        )

        // Corner background pixels must become transparent (alpha near 0)
        assertTrue("Top-left corner should be removed", alphaMask[0] < 32)
        assertTrue("Top-right corner should be removed", alphaMask[w - 1] < 32)
        // Center portrait pixel must stay opaque (alpha near 255)
        val centerAlpha = alphaMask[(h / 2) * w + (w / 2)]
        assertTrue("Center portrait pixel should be preserved (was $centerAlpha)", centerAlpha > 200)
    }

    // =========================================================================
    // PART 5: Remove Pending Attendance Approvals Made by Super Admin / Owner
    // =========================================================================

    @Test
    fun superAdminAttendanceAlwaysAutoApprovesAndNeverAppearsPending() {
        assertTrue(
            AttendanceApprovalEngine.shouldAutoApprove(
                role = StaffRole.TEACHER, // even if role was passed conservatively
                rawRole = "TEACHER",
                canApproveAttendance = false,
                actorUid = "owner_uid_123",
                ownerId = "owner_uid_123",
                actorEmail = ""
            )
        )
        assertTrue(
            AttendanceApprovalEngine.shouldAutoApprove(
                role = StaffRole.TEACHER,
                rawRole = "TEACHER",
                canApproveAttendance = false,
                actorUid = "other_uid",
                ownerId = "owner_uid_123",
                actorEmail = BOOTSTRAP_PRINCIPAL_EMAIL
            )
        )

        // Legacy stuck record submitted by Super Admin / Owner
        val stuckSuperAdminRecord = AttendanceRecord(
            id = "rec_super_admin_1",
            ownerId = "owner_uid_123",
            dateIso = "2026-10-12",
            className = "10",
            section = "A",
            entries = mapOf("stu_1" to "PRESENT"),
            markedByUid = "owner_uid_123",
            markedByName = "Deelip Jaiswal",
            markedByRole = "SUPER_ADMIN",
            approvalStatus = AttendanceApprovalStatus.PENDING_APPROVAL.name,
            autoApproved = false,
            lockStatus = AttendanceLockStatus.SUBMITTED.name
        )

        // Normal teacher pending record MUST still remain Pending Approval
        val normalTeacherPendingRecord = AttendanceRecord(
            id = "rec_teacher_1",
            ownerId = "owner_uid_123",
            dateIso = "2026-10-12",
            className = "8",
            section = "B",
            entries = mapOf("stu_2" to "PRESENT"),
            markedByUid = "teacher_uid_99",
            markedByName = "Sunita Sharma",
            markedByRole = "TEACHER",
            approvalStatus = AttendanceApprovalStatus.PENDING_APPROVAL.name,
            autoApproved = false,
            lockStatus = AttendanceLockStatus.SUBMITTED.name
        )

        // Super Admin record immediately resolves as APPROVED & is excluded from Pending count
        assertEquals(
            AttendanceApprovalStatus.APPROVED,
            AttendanceApprovalEngine.resolveApprovalStatus(stuckSuperAdminRecord)
        )
        assertFalse(AttendanceApprovalEngine.isPendingServerApproval(stuckSuperAdminRecord))

        // Yet raw Firestore repair detector STILL catches it so background batch permanently repairs Firestore
        assertTrue(AttendanceApprovalEngine.needsFirestoreAutoApprovalRepair(stuckSuperAdminRecord))

        // Normal teacher record stays Pending Approval and is NOT auto-repaired
        assertEquals(
            AttendanceApprovalStatus.PENDING_APPROVAL,
            AttendanceApprovalEngine.resolveApprovalStatus(normalTeacherPendingRecord)
        )
        assertTrue(AttendanceApprovalEngine.isPendingServerApproval(normalTeacherPendingRecord))
        assertFalse(AttendanceApprovalEngine.needsFirestoreAutoApprovalRepair(normalTeacherPendingRecord))

        // Pending badge count across both records must be exactly 1 (only the teacher record)
        assertEquals(
            1,
            AttendanceApprovalEngine.countPendingApprovals(
                listOf(stuckSuperAdminRecord, normalTeacherPendingRecord)
            )
        )
    }
}
