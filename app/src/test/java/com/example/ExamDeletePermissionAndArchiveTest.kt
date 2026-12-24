package com.example

import com.example.data.model.AppModuleKey
import com.example.data.model.DakshataExam
import com.example.data.model.EffectivePermissions
import com.example.data.model.ExamTermType
import com.example.data.model.ModuleActionKey
import com.example.data.model.PratibhaParvExam
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.StaffRole
import com.example.data.model.TermExamSchedule
import com.example.data.model.TriStateOverride
import com.example.data.model.UserPermissionOverrideDoc
import com.example.data.repository.ExamArchiveAuditHelper
import com.example.util.ExamDeletePermissionHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamDeletePermissionAndArchiveTest {

    private fun baseSettings(): SchoolSettings = SchoolSettings(ownerId = "owner_1")

    private fun plainPermissions(role: StaffRole, isSuperAdminOwner: Boolean = false): EffectivePermissions =
        EffectivePermissions.from(
            settings = baseSettings(),
            role = role,
            userEmail = if (isSuperAdminOwner) "jaiswaldilip8@gmail.com" else "staff@school.in"
        )

    @Test
    fun roleCasingNormalization_grantsExecutiveAndSuperAdminDeleteAndRestore() {
        for (raw in listOf("super_admin", "SUPER_ADMIN", "admin", "Admin", "principal", "Principal")) {
            assertTrue(
                "Expected $raw to be executive admin",
                ExamDeletePermissionHelper.isExecutiveAdminRole(
                    effectiveRole = StaffRole.TEACHER,
                    rawRole = raw,
                    permissions = plainPermissions(StaffRole.TEACHER)
                )
            )
            assertTrue(
                "Expected $raw to delete/archive Pratibha Parv",
                ExamDeletePermissionHelper.canDeleteOrArchiveExam(
                    module = AppModuleKey.PRATIBHA_PARV,
                    effectiveRole = StaffRole.TEACHER,
                    rawRole = raw,
                    permissions = plainPermissions(StaffRole.TEACHER),
                    settings = baseSettings(),
                    ownOverride = null
                )
            )
            assertTrue(
                "Expected $raw to restore Pratibha Parv",
                ExamDeletePermissionHelper.canRestoreArchivedExam(
                    module = AppModuleKey.PRATIBHA_PARV,
                    effectiveRole = StaffRole.TEACHER,
                    rawRole = raw,
                    permissions = plainPermissions(StaffRole.TEACHER),
                    settings = baseSettings(),
                    ownOverride = null
                )
            )
        }
    }

    @Test
    fun permanentDeleteActorCheck_allowsOnlySuperAdmin() {
        assertTrue(
            ExamDeletePermissionHelper.isSuperAdminActor(
                effectiveRole = StaffRole.SUPER_ADMIN,
                rawRole = "super_admin",
                actorEmail = "jaiswaldilip8@gmail.com",
                permissions = plainPermissions(StaffRole.SUPER_ADMIN, isSuperAdminOwner = true)
            )
        )
        assertFalse(
            ExamDeletePermissionHelper.isSuperAdminActor(
                effectiveRole = StaffRole.PRINCIPAL,
                rawRole = "principal",
                actorEmail = "principal@school.in",
                permissions = plainPermissions(StaffRole.PRINCIPAL)
            )
        )
        assertFalse(
            ExamDeletePermissionHelper.isSuperAdminActor(
                effectiveRole = StaffRole.ADMIN,
                rawRole = "admin",
                actorEmail = "admin@school.in",
                permissions = plainPermissions(StaffRole.ADMIN)
            )
        )
        assertFalse(
            ExamDeletePermissionHelper.isSuperAdminActor(
                effectiveRole = StaffRole.TEACHER,
                rawRole = "TEACHER",
                actorEmail = "teacher@school.in",
                permissions = plainPermissions(StaffRole.TEACHER)
            )
        )
    }

    @Test
    fun userPermissionsDeleteOverride_honorsAllowAndDenyForTeachers() {
        val teacherPerms = plainPermissions(StaffRole.TEACHER)
        val settings = baseSettings()

        assertFalse(
            ExamDeletePermissionHelper.canDeleteOrArchiveExam(
                module = AppModuleKey.PRATIBHA_PARV,
                effectiveRole = StaffRole.TEACHER,
                rawRole = "TEACHER",
                permissions = teacherPerms,
                settings = settings,
                ownOverride = null
            )
        )

        val allowOverride = UserPermissionOverrideDoc(
            ownerId = "owner_1",
            userId = "t1",
            modules = mapOf(
                AppModuleKey.PRATIBHA_PARV.key to mapOf(ModuleActionKey.DELETE.key to TriStateOverride.ALLOW.name),
                AppModuleKey.MP_BOARD_9_12.key to mapOf(ModuleActionKey.DELETE.key to TriStateOverride.ALLOW.name)
            )
        )
        assertTrue(
            ExamDeletePermissionHelper.canDeleteOrArchiveExam(
                module = AppModuleKey.PRATIBHA_PARV,
                effectiveRole = StaffRole.TEACHER,
                rawRole = "TEACHER",
                permissions = teacherPerms,
                settings = settings,
                ownOverride = allowOverride
            )
        )
        assertTrue(
            ExamDeletePermissionHelper.canDeleteOrArchiveExam(
                module = AppModuleKey.MP_BOARD_9_12,
                effectiveRole = StaffRole.TEACHER,
                rawRole = "TEACHER",
                permissions = teacherPerms,
                settings = settings,
                ownOverride = allowOverride
            )
        )
        assertFalse(
            ExamDeletePermissionHelper.canDeleteOrArchiveExam(
                module = AppModuleKey.DAKSHATA,
                effectiveRole = StaffRole.TEACHER,
                rawRole = "TEACHER",
                permissions = teacherPerms,
                settings = settings,
                ownOverride = allowOverride
            )
        )
    }

    @Test
    fun termScheduleModuleResolution_routesPreBoardAndMpBoard9To12Correctly() {
        assertEquals(
            AppModuleKey.PRE_BOARD,
            ExamDeletePermissionHelper.resolveTermScheduleModule(ExamTermType.PRE_BOARD, SchoolWing.HIGH_SCHOOL, "10")
        )
        assertEquals(
            AppModuleKey.MP_BOARD_9_12,
            ExamDeletePermissionHelper.resolveTermScheduleModule(ExamTermType.QUARTERLY, SchoolWing.HIGH_SCHOOL, "9")
        )
        assertEquals(
            AppModuleKey.TERM_EXAMS,
            ExamDeletePermissionHelper.resolveTermScheduleModule(ExamTermType.HALF_YEARLY, SchoolWing.MIDDLE, "7")
        )
    }

    @Test
    fun archivePayloads_containExactArchiveAndRestoreFields() {
        val archivePayload = ExamArchiveAuditHelper.buildSoftArchivePayload(
            actorUid = "uid_admin",
            actorName = "Principal Sharma",
            reason = "Duplicate 7-D sheet"
        )
        assertEquals(true, archivePayload["isDeleted"])
        assertEquals("uid_admin", archivePayload["deletedByUid"])
        assertEquals("Principal Sharma", archivePayload["deletedByName"])
        assertEquals("Duplicate 7-D sheet", archivePayload["deleteReason"])
        assertEquals("uid_admin", archivePayload["updatedByUid"])

        val restorePayload = ExamArchiveAuditHelper.buildRestorePayload(actorUid = "uid_admin")
        assertEquals(false, restorePayload["isDeleted"])
        assertEquals("uid_admin", restorePayload["restoredByUid"])
        assertEquals("uid_admin", restorePayload["updatedByUid"])

        val activeList = listOf(
            PratibhaParvExam(id = "e1", isDeleted = false),
            PratibhaParvExam(id = "e2", isDeleted = true)
        ).filter { !it.isDeleted }
        assertEquals(listOf("e1"), activeList.map { it.id })

        val activeTerm = listOf(
            TermExamSchedule(id = "t1", isDeleted = false),
            TermExamSchedule(id = "t2", isDeleted = true)
        ).filter { !it.isDeleted }
        assertEquals(listOf("t1"), activeTerm.map { it.id })

        val activeDak = listOf(
            DakshataExam(id = "d1", isDeleted = false),
            DakshataExam(id = "d2", isDeleted = true)
        ).filter { !it.isDeleted }
        assertEquals(listOf("d1"), activeDak.map { it.id })
    }
}
