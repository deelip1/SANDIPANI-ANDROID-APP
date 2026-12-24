package com.example.util

import android.content.Context
import com.example.data.model.AcademicDataScopeOverride
import com.example.data.model.EffectivePermissions
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.data.model.StaffRole
import com.example.data.model.Student

/**
 * Central helper for Teacher-Scoped Student WhatsApp Contact:
 * - Resolves mobile number across `mobileNumber`, `alternateMobile`, and `extraPhoneCandidates`
 *   using `CommunicationAndLocationHelper.formatIndianWhatsAppNumber` (`91XXXXXXXXXX`).
 * - Enforces RBAC permission (`AppModuleKey.STUDENT_WHATSAPP` / `canSendWhatsApp`) and
 *   strict teacher class/section scoping (assigned or taught classes only for non-admin teachers).
 * - Builds a generic school greeting ONLY (ZERO student marks, Aadhaar, or Samagra PII).
 */
object StudentWhatsAppHelper {

    private val MULTI_PHONE_SPLIT_REGEX = Regex("[,;/|\\n]+")

    fun resolveNormalizedStudentWhatsAppPhone(student: Student): String? {
        val rawPool = buildList {
            if (student.mobileNumber.isNotBlank()) add(student.mobileNumber)
            if (student.alternateMobile.isNotBlank()) add(student.alternateMobile)
            student.extraPhoneCandidates.forEach { candidate ->
                if (candidate.isNotBlank()) add(candidate)
            }
        }
        for (raw in rawPool) {
            CommunicationAndLocationHelper.formatIndianWhatsAppNumber(raw)?.let { return it }
            val parts = raw.split(MULTI_PHONE_SPLIT_REGEX)
            for (part in parts) {
                val trimmed = part.trim()
                if (trimmed.isNotBlank()) {
                    CommunicationAndLocationHelper.formatIndianWhatsAppNumber(trimmed)?.let { return it }
                }
            }
        }
        return null
    }

    fun hasValidStudentWhatsAppPhone(student: Student): Boolean =
        resolveNormalizedStudentWhatsAppPhone(student) != null

    fun canTeacherContactStudentViaWhatsApp(
        student: Student,
        permissions: EffectivePermissions,
        teacherClassAccessScope: TeacherClassAccessScope? = null,
        examAccess: ResolvedExamAccess? = null,
        resolvedAcademicDataScope: AcademicDataScopeOverride? = null
    ): Boolean {
        if (permissions.activeRole.isStudentOrParent || permissions.activeRole.isTransportCrew) {
            return false
        }
        if (!permissions.isSuperAdminOwner && !permissions.canSendWhatsApp) {
            return false
        }
        val isManagementRole = permissions.isSuperAdminOwner ||
            permissions.actingAsPrincipal ||
            permissions.activeRole in setOf(
                StaffRole.SUPER_ADMIN,
                StaffRole.ADMIN,
                StaffRole.PRINCIPAL,
                StaffRole.VICE_PRINCIPAL
            )
        if (isManagementRole || resolvedAcademicDataScope == AcademicDataScopeOverride.ALL_CLASSES_SUBJECTS) {
            return true
        }
        if (examAccess != null) {
            if (examAccess.hasSchoolWideAccess) return true
            if (examAccess.canViewEntry(student.className, student.section)) return true
        }
        if (teacherClassAccessScope != null) {
            if (!teacherClassAccessScope.isRestrictedToAssignedClasses) {
                return permissions.activeRole == StaffRole.COUNSELOR
            }
            if (teacherClassAccessScope.canAccessClass(student.className, student.section)) {
                return true
            }
        }
        return permissions.activeRole == StaffRole.COUNSELOR &&
            (teacherClassAccessScope == null || !teacherClassAccessScope.isRestrictedToAssignedClasses)
    }

    /**
     * Light generic greeting with ZERO student marks, Aadhaar, or Samagra PII.
     */
    fun buildSafeWhatsAppGreeting(schoolNameHi: String): String {
        val cleanSchool = schoolNameHi.trim().ifBlank { SCHOOL_FULL_NAME_HI }
        return "नमस्ते, $cleanSchool की ओर से विद्यार्थी संबंधी संवाद हेतु संपर्क किया जा रहा है।"
    }

    fun launchStudentWhatsApp(
        context: Context,
        student: Student,
        schoolNameHi: String,
        onMissingPhone: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val normalized = resolveNormalizedStudentWhatsAppPhone(student)
        if (normalized == null) {
            val label = student.name.trim().ifBlank { "विद्यार्थी" }
            onMissingPhone("$label: नंबर दर्ज नहीं (मान्य 10-अंकीय मोबाइल नंबर उपलब्ध नहीं)")
            return
        }
        val outcome = CommunicationAndLocationHelper.shareToWhatsAppWithOutcome(
            context = context,
            rawPhone = normalized,
            message = buildSafeWhatsAppGreeting(schoolNameHi),
            preferDirectApp = true
        )
        when (outcome) {
            is WhatsAppShareOutcome.InvalidPhoneNumber -> {
                val label = student.name.trim().ifBlank { "विद्यार्थी" }
                onMissingPhone("$label: नंबर दर्ज नहीं")
            }
            is WhatsAppShareOutcome.Failed -> onError(outcome.message)
            is WhatsAppShareOutcome.EmptyMessage -> onError(outcome.message)
            is WhatsAppShareOutcome.OpenedWhatsApp,
            is WhatsAppShareOutcome.OpenedBrowserClickToChat,
            is WhatsAppShareOutcome.OpenedSystemShareSheet -> Unit
        }
    }
}
