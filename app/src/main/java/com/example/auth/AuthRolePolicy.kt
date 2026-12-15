package com.example.auth

import com.example.data.model.StaffRole

/**
 * Portal selection chosen on the Firebase Login Screen before authenticating with Google.
 * Server-side Firestore `staff_profiles/{uid}` and `school_settings.roleByUid` always remain
 * the source of truth: lower-privilege roles can NEVER escalate by choosing a higher portal.
 */
enum class LoginPortalChoice(
    val hindiTitle: String,
    val englishTitle: String,
    val subtitle: String,
    val testTag: String
) {
    ADMIN_PRINCIPAL(
        hindiTitle = "प्रिंसिपल / एडमिन",
        englishTitle = "Admin / Principal",
        subtitle = "पूर्ण अधिकार • रोल परमिशन नियंत्रण • डैशबोर्ड • GPS व AI",
        testTag = "login_role_admin_principal"
    ),
    TEACHER(
        hindiTitle = "शिक्षक",
        englishTitle = "Teacher",
        subtitle = "उपस्थिति • WhatsApp संदेश • विद्यार्थी • GPS लोकेशन",
        testTag = "login_role_teacher"
    ),
    STUDENT_PARENT(
        hindiTitle = "विद्यार्थी / अभिभावक",
        englishTitle = "Student / Parent",
        subtitle = "उपस्थिति स्थिति • लाइव GPS चेक-इन • AI स्कूल गाइड",
        testTag = "login_role_student_parent"
    ),
    TRANSPORT_CREW(
        hindiTitle = "बस प्रभारी / चालक / कंडक्टर",
        englishTitle = "Bus In-Charge / Driver / Conductor",
        subtitle = "केवल आवंटित बस रूट छात्र व आगमन/प्रस्थान उपस्थिति",
        testTag = "login_role_transport_crew"
    )
}

/**
 * Outcome of verifying a signed-in user's authoritative Firestore [StaffRole] against the
 * [LoginPortalChoice] selected on the Login Screen.
 */
data class RoleAccessDecision(
    val authoritativeRole: StaffRole,
    val effectiveRole: StaffRole,
    val effectiveAsAdminPrincipal: Boolean,
    val startInTeacherPreview: Boolean,
    val previewRoleOverride: StaffRole?,
    val accessDeniedReason: String?
)

/**
 * Ephemeral in-memory credentials entered on the Login Screen (Unique User ID like TCH-1001 or Email + Password).
 * Verified against salted PBKDF2-SHA256 hashes stored in Firestore `registered_users` once Firebase Auth session is active,
 * and never logged or written to local disk.
 */
data class PendingPortalCredentials(
    val identifier: String,
    val password: String
)

object AuthRolePolicy {

    /**
     * Resolves the authenticated user's effective role and optional preview downgrade based on
     * their authoritative Firestore [StaffRole] and requested [LoginPortalChoice].
     *
     * Security invariants:
     * - A [StaffRole.TEACHER] NEVER gains Admin/Principal access.
     * - A [StaffRole.BUS_INCHARGE], [StaffRole.DRIVER], or [StaffRole.CONDUCTOR] NEVER gains
     *   Teacher or Admin/Principal access.
     * - A [StaffRole.STUDENT] or [StaffRole.PARENT] NEVER gains Teacher or Admin/Principal access.
     * - Higher roles selecting a lower portal enter safely in scoped preview mode to verify permissions live.
     */
    fun evaluateLoginAccess(
        authoritativeRole: StaffRole,
        requestedPortal: LoginPortalChoice
    ): RoleAccessDecision {
        val isPrivileged = authoritativeRole.isAdminOrPrincipal
        return when (requestedPortal) {
            LoginPortalChoice.ADMIN_PRINCIPAL -> {
                if (isPrivileged) {
                    RoleAccessDecision(
                        authoritativeRole = authoritativeRole,
                        effectiveRole = authoritativeRole,
                        effectiveAsAdminPrincipal = true,
                        startInTeacherPreview = false,
                        previewRoleOverride = null,
                        accessDeniedReason = null
                    )
                } else {
                    RoleAccessDecision(
                        authoritativeRole = authoritativeRole,
                        effectiveRole = authoritativeRole,
                        effectiveAsAdminPrincipal = false,
                        startInTeacherPreview = false,
                        previewRoleOverride = null,
                        accessDeniedReason = "प्रवेश प्रतिबंधित: आपका खाता Firestore में '${authoritativeRole.hindiLabel}' भूमिका में पंजीकृत है। Admin/Principal सुविधाएँ केवल अधिकृत प्राचार्य/एडमिन के लिए हैं।"
                    )
                }
            }

            LoginPortalChoice.TEACHER -> {
                when {
                    isPrivileged -> RoleAccessDecision(
                        authoritativeRole = authoritativeRole,
                        effectiveRole = StaffRole.TEACHER,
                        effectiveAsAdminPrincipal = false,
                        startInTeacherPreview = true,
                        previewRoleOverride = StaffRole.TEACHER,
                        accessDeniedReason = null
                    )
                    authoritativeRole == StaffRole.CLASS_TEACHER ||
                        authoritativeRole == StaffRole.TEACHER ||
                        authoritativeRole == StaffRole.WING_INCHARGE ||
                        authoritativeRole == StaffRole.COMPUTER_OPERATOR ||
                        authoritativeRole == StaffRole.REPORT_VIEWER ||
                        authoritativeRole == StaffRole.STAFF -> RoleAccessDecision(
                        authoritativeRole = authoritativeRole,
                        effectiveRole = authoritativeRole,
                        effectiveAsAdminPrincipal = false,
                        startInTeacherPreview = false,
                        previewRoleOverride = null,
                        accessDeniedReason = null
                    )
                    else -> RoleAccessDecision(
                        authoritativeRole = authoritativeRole,
                        effectiveRole = authoritativeRole,
                        effectiveAsAdminPrincipal = false,
                        startInTeacherPreview = false,
                        previewRoleOverride = null,
                        accessDeniedReason = "प्रवेश प्रतिबंधित: आपका खाता '${authoritativeRole.hindiLabel}' भूमिका में है। शिक्षक पोर्टल केवल अधिकृत शिक्षकों व स्टाफ के लिए है।"
                    )
                }
            }

            LoginPortalChoice.STUDENT_PARENT -> {
                if (authoritativeRole.isStudentOrParent) {
                    RoleAccessDecision(
                        authoritativeRole = authoritativeRole,
                        effectiveRole = authoritativeRole,
                        effectiveAsAdminPrincipal = false,
                        startInTeacherPreview = false,
                        previewRoleOverride = null,
                        accessDeniedReason = null
                    )
                } else if (authoritativeRole.isTransportCrew) {
                    RoleAccessDecision(
                        authoritativeRole = authoritativeRole,
                        effectiveRole = authoritativeRole,
                        effectiveAsAdminPrincipal = false,
                        startInTeacherPreview = false,
                        previewRoleOverride = null,
                        accessDeniedReason = "प्रवेश प्रतिबंधित: आपका खाता '${authoritativeRole.hindiLabel}' के लिए सीमित है।"
                    )
                } else {
                    RoleAccessDecision(
                        authoritativeRole = authoritativeRole,
                        effectiveRole = StaffRole.PARENT,
                        effectiveAsAdminPrincipal = false,
                        startInTeacherPreview = false,
                        previewRoleOverride = StaffRole.PARENT,
                        accessDeniedReason = null
                    )
                }
            }

            LoginPortalChoice.TRANSPORT_CREW -> {
                when {
                    authoritativeRole.isTransportCrew -> RoleAccessDecision(
                        authoritativeRole = authoritativeRole,
                        effectiveRole = authoritativeRole,
                        effectiveAsAdminPrincipal = false,
                        startInTeacherPreview = false,
                        previewRoleOverride = null,
                        accessDeniedReason = null
                    )
                    isPrivileged -> RoleAccessDecision(
                        authoritativeRole = authoritativeRole,
                        effectiveRole = StaffRole.CONDUCTOR,
                        effectiveAsAdminPrincipal = false,
                        startInTeacherPreview = false,
                        previewRoleOverride = StaffRole.CONDUCTOR,
                        accessDeniedReason = null
                    )
                    else -> RoleAccessDecision(
                        authoritativeRole = authoritativeRole,
                        effectiveRole = authoritativeRole,
                        effectiveAsAdminPrincipal = false,
                        startInTeacherPreview = false,
                        previewRoleOverride = null,
                        accessDeniedReason = "प्रवेश प्रतिबंधित: बस प्रभारी / चालक / कंडक्टर पोर्टल केवल अधिकृत ट्रांसपोर्ट स्टाफ या प्रिंसिपल प्रीव्यू के लिए है।"
                    )
                }
            }
        }
    }
}
