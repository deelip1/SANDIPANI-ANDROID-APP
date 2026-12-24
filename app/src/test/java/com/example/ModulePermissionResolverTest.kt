package com.example

import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.AppModuleKey
import com.example.data.model.EffectivePermissions
import com.example.data.model.ModuleActionKey
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole
import com.example.data.model.TriStateOverride
import com.example.data.model.UserPermissionOverrideDoc
import com.example.util.ModulePermissionResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModulePermissionResolverTest {

    private val defaultSettings = SchoolSettings(ownerId = "owner_1")

    @Test
    fun roleDefaults_arePreserved_whenNoOverrideExists() {
        // Teacher can edit Pratibha Parv by default, cannot delete exams or manage user_permissions
        assertTrue(
            ModulePermissionResolver.resolveAction(
                module = AppModuleKey.PRATIBHA_PARV,
                action = ModuleActionKey.EDIT,
                role = StaffRole.TEACHER,
                settings = defaultSettings,
                overrideDoc = null,
                userUid = "t1",
                userEmail = "teacher1@school.in"
            )
        )
        assertFalse(
            ModulePermissionResolver.resolveAction(
                module = AppModuleKey.PRATIBHA_PARV,
                action = ModuleActionKey.DELETE,
                role = StaffRole.TEACHER,
                settings = defaultSettings,
                overrideDoc = null,
                userUid = "t1",
                userEmail = "teacher1@school.in"
            )
        )
        assertFalse(
            ModulePermissionResolver.resolveAction(
                module = AppModuleKey.USER_PERMISSIONS,
                action = ModuleActionKey.MANAGE,
                role = StaffRole.TEACHER,
                settings = defaultSettings,
                overrideDoc = null,
                userUid = "t1",
                userEmail = "teacher1@school.in"
            )
        )
        assertEquals(
            AcademicDataScopeOverride.ASSIGNED_ONLY,
            ModulePermissionResolver.resolveAcademicDataScope(
                role = StaffRole.TEACHER,
                overrideDoc = null,
                userEmail = "teacher1@school.in"
            )
        )
    }

    @Test
    fun activeOverride_appliesAllowDenyAndAllClassesScope() {
        val now = 1_700_000_000_000L
        val overrideDoc = UserPermissionOverrideDoc(
            ownerId = "owner_1",
            userId = "t1",
            userEmail = "teacher1@school.in",
            userRole = StaffRole.TEACHER.name,
            modules = mapOf(
                AppModuleKey.MP_BOARD_9_12.key to mapOf(
                    ModuleActionKey.EXPORT.key to TriStateOverride.ALLOW.wireValue
                ),
                AppModuleKey.PRATIBHA_PARV.key to mapOf(
                    ModuleActionKey.EDIT.key to TriStateOverride.DENY.wireValue
                )
            ),
            dataScope = AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS.wireValue,
            expiresAtMillis = now + 86_400_000L
        )

        assertTrue(
            ModulePermissionResolver.resolveAction(
                module = AppModuleKey.MP_BOARD_9_12,
                action = ModuleActionKey.EXPORT,
                role = StaffRole.TEACHER,
                settings = defaultSettings,
                overrideDoc = overrideDoc,
                userUid = "t1",
                userEmail = "teacher1@school.in",
                nowMillis = now
            )
        )
        assertFalse(
            ModulePermissionResolver.resolveAction(
                module = AppModuleKey.PRATIBHA_PARV,
                action = ModuleActionKey.EDIT,
                role = StaffRole.TEACHER,
                settings = defaultSettings,
                overrideDoc = overrideDoc,
                userUid = "t1",
                userEmail = "teacher1@school.in",
                nowMillis = now
            )
        )
        assertEquals(
            AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS,
            ModulePermissionResolver.resolveAcademicDataScope(
                role = StaffRole.TEACHER,
                overrideDoc = overrideDoc,
                userEmail = "teacher1@school.in",
                nowMillis = now
            )
        )

        val baseEff = EffectivePermissions.from(defaultSettings, StaffRole.TEACHER, null, "t1", "teacher1@school.in")
        val mergedEff = ModulePermissionResolver.applyUserOverridesToEffectivePermissions(
            base = baseEff,
            role = StaffRole.TEACHER,
            settings = defaultSettings,
            overrideDoc = overrideDoc,
            userUid = "t1",
            userEmail = "teacher1@school.in",
            nowMillis = now
        )
        assertTrue(mergedEff.canPrintMarksheet9To12)
    }

    @Test
    fun expiredOverride_fallsBackToRoleDefault() {
        val now = 1_700_000_000_000L
        val expiredOverride = UserPermissionOverrideDoc(
            ownerId = "owner_1",
            userId = "t1",
            userRole = StaffRole.TEACHER.name,
            modules = mapOf(
                AppModuleKey.REPORTS_EXPORT.key to mapOf(
                    ModuleActionKey.EXPORT.key to TriStateOverride.ALLOW.wireValue
                )
            ),
            dataScope = AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS.wireValue,
            expiresAtMillis = now - 1000L
        )

        assertFalse(
            ModulePermissionResolver.resolveAction(
                module = AppModuleKey.REPORTS_EXPORT,
                action = ModuleActionKey.EXPORT,
                role = StaffRole.TEACHER,
                settings = defaultSettings,
                overrideDoc = expiredOverride,
                userUid = "t1",
                nowMillis = now
            )
        )
        assertEquals(
            AcademicDataScopeOverride.ASSIGNED_ONLY,
            ModulePermissionResolver.resolveAcademicDataScope(
                role = StaffRole.TEACHER,
                overrideDoc = expiredOverride,
                nowMillis = now
            )
        )
    }

    @Test
    fun superAdmin_cannotBeRestrictedOrEditedByAnyone() {
        val restrictiveOverride = UserPermissionOverrideDoc(
            ownerId = "owner_1",
            userId = "super_uid",
            userEmail = "jaiswaldilip8@gmail.com",
            userRole = StaffRole.SUPER_ADMIN.name,
            modules = mapOf(
                AppModuleKey.PRATIBHA_PARV.key to mapOf(
                    ModuleActionKey.VIEW.key to TriStateOverride.DENY.wireValue,
                    ModuleActionKey.EDIT.key to TriStateOverride.DENY.wireValue
                ),
                AppModuleKey.USER_PERMISSIONS.key to mapOf(
                    ModuleActionKey.MANAGE.key to TriStateOverride.DENY.wireValue
                )
            ),
            dataScope = AcademicDataScopeOverride.ASSIGNED_ONLY.wireValue
        )

        assertTrue(
            ModulePermissionResolver.resolveAction(
                module = AppModuleKey.PRATIBHA_PARV,
                action = ModuleActionKey.EDIT,
                role = StaffRole.SUPER_ADMIN,
                settings = defaultSettings,
                overrideDoc = restrictiveOverride,
                userUid = "super_uid",
                userEmail = "jaiswaldilip8@gmail.com"
            )
        )
        assertEquals(
            AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS,
            ModulePermissionResolver.resolveAcademicDataScope(
                role = StaffRole.SUPER_ADMIN,
                overrideDoc = restrictiveOverride,
                userEmail = "jaiswaldilip8@gmail.com"
            )
        )

        val principalEff = EffectivePermissions.from(defaultSettings, StaffRole.PRINCIPAL, null, "prin_1", "principal@school.in")
        assertFalse(
            ModulePermissionResolver.canEditTargetUserPermissions(
                actorRole = StaffRole.PRINCIPAL,
                actorEmail = "principal@school.in",
                actorPermissions = principalEff,
                targetRole = StaffRole.SUPER_ADMIN,
                targetEmail = "jaiswaldilip8@gmail.com"
            )
        )
        assertTrue(
            ModulePermissionResolver.canEditTargetUserPermissions(
                actorRole = StaffRole.PRINCIPAL,
                actorEmail = "principal@school.in",
                actorPermissions = principalEff,
                targetRole = StaffRole.TEACHER,
                targetEmail = "teacher1@school.in"
            )
        )
    }
}
