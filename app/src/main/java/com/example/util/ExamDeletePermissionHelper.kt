package com.example.util

import com.example.data.model.AppModuleKey
import com.example.data.model.EffectivePermissions
import com.example.data.model.ExamTermType
import com.example.data.model.ModuleActionKey
import com.example.data.model.SchoolSettings
import com.example.data.model.SchoolWing
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.UserPermissionOverrideDoc
import java.util.Locale

/**
 * Target summary passed into the unified Safe Exam Delete / Soft-Archive confirmation dialog.
 */
data class SafeExamDeleteTarget(
    val id: String,
    val moduleKey: AppModuleKey,
    val collectionName: String,
    val title: String,
    val subtitle: String,
    val marksCount: Int = 0,
    val questionOrLoCount: Int = 0,
    val countLoadedFromServer: Boolean = false,
    val isCurrentlyArchived: Boolean = false
)

enum class ExamDeleteMode {
    SOFT_ARCHIVE,
    PERMANENT_DELETE
}

/**
 * Centralized case-insensitive role & `user_permissions` resolver for Safe Exam Deletion,
 * Soft-Archiving, Restore, and Super Admin Hard-Delete gating across all 5 examination hubs.
 */
object ExamDeletePermissionHelper {

    private val EXECUTIVE_ADMIN_ROLE_KEYS = setOf("super_admin", "admin", "principal")

    fun normalizeRoleKey(rawRole: String?): String =
        rawRole?.trim()?.lowercase(Locale.ROOT)
            ?.replace('-', '_')
            ?.replace(' ', '_')
            .orEmpty()

    fun isExecutiveAdminRole(
        effectiveRole: StaffRole,
        rawRole: String? = null,
        permissions: EffectivePermissions? = null
    ): Boolean {
        if (permissions?.isSuperAdminOwner == true) return true
        val normalizedRaw = normalizeRoleKey(rawRole)
        if (normalizedRaw in EXECUTIVE_ADMIN_ROLE_KEYS) return true
        return normalizeRoleKey(effectiveRole.name) in EXECUTIVE_ADMIN_ROLE_KEYS
    }

    fun isSuperAdminActor(
        effectiveRole: StaffRole,
        rawRole: String? = null,
        actorEmail: String? = null,
        permissions: EffectivePermissions? = null
    ): Boolean {
        if (permissions?.isSuperAdminOwner == true) return true
        if (DynamicRbacEngine.isVerifiedSuperAdmin(effectiveRole, actorEmail)) return true
        return normalizeRoleKey(rawRole) == "super_admin"
    }

    fun canDeleteOrArchiveExam(
        module: AppModuleKey,
        effectiveRole: StaffRole,
        rawRole: String? = null,
        actorEmail: String? = null,
        permissions: EffectivePermissions,
        settings: SchoolSettings,
        ownOverride: UserPermissionOverrideDoc?,
        staffProfile: StaffProfile? = null,
        userUid: String = ""
    ): Boolean {
        if (isSuperAdminActor(effectiveRole, rawRole, actorEmail, permissions)) return true
        if (isExecutiveAdminRole(effectiveRole, rawRole, permissions)) return true

        val resolved = ModulePermissionResolver.resolveAction(
            module = module,
            action = ModuleActionKey.DELETE,
            role = effectiveRole,
            settings = settings,
            overrideDoc = ownOverride,
            staffProfile = staffProfile,
            userUid = userUid,
            userEmail = actorEmail.orEmpty()
        )
        return resolved
    }

    fun canRestoreArchivedExam(
        module: AppModuleKey,
        effectiveRole: StaffRole,
        rawRole: String? = null,
        actorEmail: String? = null,
        permissions: EffectivePermissions,
        settings: SchoolSettings,
        ownOverride: UserPermissionOverrideDoc?,
        staffProfile: StaffProfile? = null,
        userUid: String = ""
    ): Boolean = canDeleteOrArchiveExam(
        module = module,
        effectiveRole = effectiveRole,
        rawRole = rawRole,
        actorEmail = actorEmail,
        permissions = permissions,
        settings = settings,
        ownOverride = ownOverride,
        staffProfile = staffProfile,
        userUid = userUid
    )

    fun resolveTermScheduleModule(
        termType: ExamTermType,
        wing: SchoolWing,
        className: String
    ): AppModuleKey {
        val cleanClass = className.trim().toIntOrNull()
        val isSenior = wing == SchoolWing.HIGH_SCHOOL || wing == SchoolWing.HIGHER_SECONDARY ||
            (cleanClass != null && cleanClass in 9..12)
        return when {
            termType == ExamTermType.PRE_BOARD -> AppModuleKey.PRE_BOARD
            isSenior -> AppModuleKey.MP_BOARD_9_12
            else -> AppModuleKey.TERM_EXAMS
        }
    }
}
