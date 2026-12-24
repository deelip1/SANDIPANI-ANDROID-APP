package com.example.util

import com.example.data.model.BOOTSTRAP_PRINCIPAL_EMAIL
import com.example.data.model.EffectivePermissions
import com.example.data.model.SchoolSettings
import com.example.data.model.StaffRole

const val OWNER_DISPLAY_NAME = "Deelip Jaiswal"
const val OWNER_ROLE_DISPLAY = "Deelip Jaiswal – Owner / Super Admin"
const val REPORT_EXPORT_DENIED_MESSAGE =
    "Report printing and downloading are currently restricted for your account. Contact the Super Admin for access."

/**
 * Granular database-backed permission keys controlled dynamically by the Owner / Super Admin.
 * Stored in `school_settings/{ownerId}` under `rolePermissionsMatrix` (role-level) and
 * `userPermissionOverrides` (individual user-level overrides).
 */
enum class DynamicPermissionKey(
    val key: String,
    val labelEn: String,
    val labelHi: String,
    val group: String
) {
    ATTENDANCE_SUBMIT("attendance.submit", "Attendance Submit", "उपस्थिति दर्ज करें", "Attendance"),
    ATTENDANCE_APPROVE("attendance.approve", "Attendance Approve", "उपस्थिति अनुमोदन", "Attendance"),
    REPORTS_VIEW("reports.view", "View Reports", "रिपोर्ट देखें", "Reports"),
    REPORTS_CLASS_TEACHER_VIEW("reports.class_teacher_view", "View Class Teacher Reports", "कक्षा शिक्षक रिपोर्ट देखें", "Reports"),
    REPORTS_PRINT("reports.print", "Print Reports", "रिपोर्ट प्रिंट करें", "Reports"),
    REPORTS_EXPORT_PDF("reports.export_pdf", "Export PDF", "PDF डाउनलोड", "Reports"),
    REPORTS_EXPORT_EXCEL("reports.export_excel", "Export Excel/CSV", "Excel/CSV डाउनलोड", "Reports"),
    TIMETABLE_EDIT("timetable.edit", "Timetable Edit", "समय-सारिणी संपादन", "Academics"),
    STUDENTS_MANAGE("students.manage", "Student Management", "विद्यार्थी प्रबंधन", "Operations"),
    TRANSPORT_MANAGE("transport.manage", "Transport Management", "परिवहन प्रबंधन", "Operations"),
    EXAMS_MANAGE("exams.manage", "Exams & Results", "परीक्षा व परिणाम", "Academics"),
    USERS_MANAGE("users.manage", "User Management", "स्टाफ/यूज़र प्रबंधन", "Administration"),
    RUBRIC_CREATE_EDIT("rubric.create_edit", "Create/Edit Rubrics & LOs", "रुब्रिक व LO निर्माण/संपादन", "Rubrics & LOs"),
    RUBRIC_EVALUATE("rubric.evaluate", "Evaluate Students (Rubric)", "विद्यार्थी रुब्रिक मूल्यांकन", "Rubrics & LOs"),
    RUBRIC_APPROVE("rubric.approve", "Approve Rubric Assessments", "रुब्रिक अनुमोदन / समीक्षा", "Rubrics & LOs"),
    RUBRIC_VIEW_REPORTS("rubric.view_reports", "View LO & Rubric Reports", "LO व प्रगति रिपोर्ट देखें", "Rubrics & LOs"),
    RUBRIC_PRINT_EXPORT("rubric.print_export", "Print/PDF/Excel Rubric Reports", "रुब्रिक प्रिंट / PDF / Excel", "Rubrics & LOs"),
    // Class 9-12 MPBSE Examination, CCLE & UMANG Dynamic Permissions
    EXAM_MANAGE_STREAMS_SUBJECTS(
        "exam.manage_streams_subjects",
        "Manage 9–12 Streams & Subjects",
        "कक्षा 9–12 संकाय व विषय प्रबंधन",
        "MPBSE Exams (9–12)"
    ),
    EXAM_MARKS_ENTRY_9_12(
        "exam.marks_entry_9_12",
        "Class 9–12 Marks Entry",
        "कक्षा 9–12 अंक प्रविष्टि",
        "MPBSE Exams (9–12)"
    ),
    EXAM_CCLE_UMANG_MANAGE(
        "exam.ccle_umang_manage",
        "CCLE & UMANG Management",
        "CCLE व उमंग गतिविधि प्रबंधन",
        "MPBSE Exams (9–12)"
    ),
    EXAM_APPROVE_RESULTS(
        "exam.approve_results",
        "Approve Exam Results",
        "परीक्षा परिणाम अनुमोदन",
        "MPBSE Exams (9–12)"
    ),
    EXAM_PRINT_MARKSHEET_9_12(
        "exam.print_marksheet_9_12",
        "Print/PDF 9–12 Marksheets",
        "कक्षा 9–12 अंकसूची प्रिंट/PDF",
        "MPBSE Exams (9–12)"
    ),
    EXAM_MANAGE_TIMETABLE(
        "exam.manage_timetable",
        "Manage Exam Time Table",
        "परीक्षा समय-सारिणी प्रबंधन",
        "MPBSE Exams (9–12)"
    ),
    EXAM_GENERATE_ADMIT_CARD(
        "exam.generate_admit_card",
        "Generate Roll No. & Admit Cards",
        "रोल नं. व प्रवेश पत्र निर्माण",
        "MPBSE Exams (9–12)"
    ),
    EXAM_PRINT_ADMIT_CARD(
        "exam.print_admit_card",
        "Print/PDF Admit Cards & Time Table",
        "प्रवेश पत्र व समय-सारिणी प्रिंट/PDF",
        "MPBSE Exams (9–12)"
    ),
    STUDENT_VIEW_OWN_ADMIT_CARD(
        "student.view_own_admit_card",
        "View Own Admit Card",
        "स्वयं का प्रवेश पत्र देखें",
        "MPBSE Exams (9–12)"
    ),
    // Psychological Assessment, Career Counseling & PTM Dynamic Permissions
    COUNSELING_CONDUCT_TEST(
        "counseling.conduct_test",
        "Conduct Psychometric Tests",
        "मनोवैज्ञानिक परीक्षण संचालन",
        "Counseling & PTM"
    ),
    COUNSELING_VIEW_REPORTS(
        "counseling.view_reports",
        "View Counseling & Psychometric Reports",
        "काउंसलिंग व मनोवैज्ञानिक रिपोर्ट देखें",
        "Counseling & PTM"
    ),
    COUNSELING_MANAGE_PRIVATE_NOTES(
        "counseling.manage_private_notes",
        "Manage Confidential Counseling Case Notes",
        "गोपनीय काउंसलिंग केस नोट्स प्रबंधन",
        "Counseling & PTM"
    ),
    COUNSELING_PTM_TRACKER(
        "counseling.ptm_tracker",
        "Manage PTM Counseling Tracker",
        "PTM काउंसलिंग ट्रैकर व अभिभावक फीडबैक",
        "Counseling & PTM"
    ),
    COUNSELING_PRINT_SHARE_PDF(
        "counseling.print_share_pdf",
        "Export/Share Counseling PDF & WhatsApp",
        "काउंसलिंग PDF व WhatsApp साझाकरण",
        "Counseling & PTM"
    ),
    STUDENT_TAKE_PSYCHOMETRIC_TEST(
        "student.take_psychometric_test",
        "Student Self-Attempt Psychometric Test",
        "विद्यार्थी स्वयं मनोवैज्ञानिक परीक्षण",
        "Counseling & PTM"
    ),
    STUDENT_WHATSAPP_CONTACT(
        "student.whatsapp_contact",
        "Student WhatsApp Contact (Assigned Classes)",
        "विद्यार्थी WhatsApp संपर्क (आवंटित कक्षा)",
        "Communication"
    );

    companion object {
        fun fromKey(raw: String?): DynamicPermissionKey? =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) || it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class ReportOutputAction(val permissionKey: DynamicPermissionKey, val labelEn: String) {
    VIEW(DynamicPermissionKey.REPORTS_VIEW, "Report View"),
    PRINT(DynamicPermissionKey.REPORTS_PRINT, "Report Print"),
    EXPORT_PDF(DynamicPermissionKey.REPORTS_EXPORT_PDF, "PDF Download"),
    EXPORT_EXCEL(DynamicPermissionKey.REPORTS_EXPORT_EXCEL, "Excel / CSV Download")
}

enum class PrincipalAppointmentStatus(val labelHi: String, val labelEn: String) {
    ACTIVE("सक्रिय (Active)", "Active"),
    INACTIVE("निष्क्रिय (Inactive)", "Inactive"),
    REVOKED("रद्द / समाप्त (Revoked)", "Revoked");

    companion object {
        fun safeValueOf(raw: String?): PrincipalAppointmentStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: INACTIVE
    }
}

data class PrincipalAppointmentRecord(
    val id: String = "",
    val userUid: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val employeeId: String = "",
    val designation: String = "",
    val effectiveFromDate: String = "",
    val effectiveToDate: String = "",
    val status: String = PrincipalAppointmentStatus.ACTIVE.name,
    val appointedByUid: String = "",
    val appointedByName: String = OWNER_DISPLAY_NAME,
    val appointedAtMillis: Long = 0L,
    val revokedAtMillis: Long = 0L,
    val remarks: String = ""
) {
    val statusEnum: PrincipalAppointmentStatus
        get() = PrincipalAppointmentStatus.safeValueOf(status)

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "userUid" to userUid,
        "userName" to userName.take(120),
        "userEmail" to userEmail.trim().lowercase().take(150),
        "employeeId" to employeeId.take(40),
        "designation" to designation.take(80),
        "effectiveFromDate" to effectiveFromDate.take(20),
        "effectiveToDate" to effectiveToDate.take(20),
        "status" to statusEnum.name,
        "appointedByUid" to appointedByUid.take(128),
        "appointedByName" to appointedByName.take(120),
        "appointedAtMillis" to appointedAtMillis,
        "revokedAtMillis" to revokedAtMillis,
        "remarks" to remarks.take(300)
    )

    companion object {
        fun fromMap(map: Map<String, Any>): PrincipalAppointmentRecord = PrincipalAppointmentRecord(
            id = (map["id"] as? String).orEmpty(),
            userUid = (map["userUid"] as? String).orEmpty(),
            userName = (map["userName"] as? String).orEmpty(),
            userEmail = (map["userEmail"] as? String).orEmpty(),
            employeeId = (map["employeeId"] as? String).orEmpty(),
            designation = (map["designation"] as? String).orEmpty(),
            effectiveFromDate = (map["effectiveFromDate"] as? String).orEmpty(),
            effectiveToDate = (map["effectiveToDate"] as? String).orEmpty(),
            status = (map["status"] as? String) ?: PrincipalAppointmentStatus.INACTIVE.name,
            appointedByUid = (map["appointedByUid"] as? String).orEmpty(),
            appointedByName = (map["appointedByName"] as? String).orEmpty(),
            appointedAtMillis = (map["appointedAtMillis"] as? Number)?.toLong() ?: 0L,
            revokedAtMillis = (map["revokedAtMillis"] as? Number)?.toLong() ?: 0L,
            remarks = (map["remarks"] as? String).orEmpty()
        )
    }
}

enum class VicePrincipalWingScope(val labelHi: String, val labelEn: String) {
    ALL_SCHOOL("संपूर्ण विद्यालय (Overall School)", "Overall School"),
    PRE_PRIMARY("प्री-प्राइमरी विंग (Nursery–KG2)", "Pre-Primary Wing"),
    PRIMARY("प्राइमरी विंग (कक्षा 1–5)", "Primary Wing"),
    MIDDLE("मिडिल विंग (कक्षा 6–8)", "Middle Wing"),
    HIGH_SCHOOL("हाई स्कूल विंग (कक्षा 9–10)", "High School Wing"),
    HIGHER_SECONDARY("हायर सेकेंडरी विंग (कक्षा 11–12)", "Higher Secondary Wing");

    companion object {
        fun safeValueOf(raw: String?): VicePrincipalWingScope =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ALL_SCHOOL
    }
}

data class VicePrincipalAppointmentRecord(
    val id: String = "",
    val userUid: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val employeeId: String = "",
    val designation: String = "",
    val wingScope: String = VicePrincipalWingScope.ALL_SCHOOL.name,
    val effectiveFromDate: String = "",
    val effectiveToDate: String = "",
    val status: String = PrincipalAppointmentStatus.ACTIVE.name,
    val appointedByUid: String = "",
    val appointedByName: String = OWNER_DISPLAY_NAME,
    val appointedAtMillis: Long = 0L,
    val revokedAtMillis: Long = 0L,
    val remarks: String = ""
) {
    val statusEnum: PrincipalAppointmentStatus
        get() = PrincipalAppointmentStatus.safeValueOf(status)

    val wingScopeEnum: VicePrincipalWingScope
        get() = VicePrincipalWingScope.safeValueOf(wingScope)

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "userUid" to userUid,
        "userName" to userName.take(120),
        "userEmail" to userEmail.trim().lowercase().take(150),
        "employeeId" to employeeId.take(40),
        "designation" to designation.take(80),
        "wingScope" to wingScopeEnum.name,
        "effectiveFromDate" to effectiveFromDate.take(20),
        "effectiveToDate" to effectiveToDate.take(20),
        "status" to statusEnum.name,
        "appointedByUid" to appointedByUid.take(128),
        "appointedByName" to appointedByName.take(120),
        "appointedAtMillis" to appointedAtMillis,
        "revokedAtMillis" to revokedAtMillis,
        "remarks" to remarks.take(300)
    )

    companion object {
        fun fromMap(map: Map<String, Any>): VicePrincipalAppointmentRecord = VicePrincipalAppointmentRecord(
            id = (map["id"] as? String).orEmpty(),
            userUid = (map["userUid"] as? String).orEmpty(),
            userName = (map["userName"] as? String).orEmpty(),
            userEmail = (map["userEmail"] as? String).orEmpty(),
            employeeId = (map["employeeId"] as? String).orEmpty(),
            designation = (map["designation"] as? String).orEmpty(),
            wingScope = (map["wingScope"] as? String) ?: VicePrincipalWingScope.ALL_SCHOOL.name,
            effectiveFromDate = (map["effectiveFromDate"] as? String).orEmpty(),
            effectiveToDate = (map["effectiveToDate"] as? String).orEmpty(),
            status = (map["status"] as? String) ?: PrincipalAppointmentStatus.INACTIVE.name,
            appointedByUid = (map["appointedByUid"] as? String).orEmpty(),
            appointedByName = (map["appointedByName"] as? String).orEmpty(),
            appointedAtMillis = (map["appointedAtMillis"] as? Number)?.toLong() ?: 0L,
            revokedAtMillis = (map["revokedAtMillis"] as? Number)?.toLong() ?: 0L,
            remarks = (map["remarks"] as? String).orEmpty()
        )
    }
}

data class RoleAssignmentGuardResult(
    val allowed: Boolean,
    val denialReason: String? = null
)

object DynamicRbacEngine {

    /**
     * All configurable roles surfaced in the Super Admin Dynamic Role Permission Matrix.
     */
    val MATRIX_ROLES: List<StaffRole> = listOf(
        StaffRole.ADMIN,
        StaffRole.PRINCIPAL,
        StaffRole.VICE_PRINCIPAL,
        StaffRole.WING_INCHARGE,
        StaffRole.COUNSELOR,
        StaffRole.CLASS_TEACHER,
        StaffRole.TEACHER,
        StaffRole.COMPUTER_OPERATOR,
        StaffRole.REPORT_VIEWER,
        StaffRole.STAFF,
        StaffRole.BUS_INCHARGE,
        StaffRole.DRIVER,
        StaffRole.CONDUCTOR,
        StaffRole.PARENT,
        StaffRole.STUDENT
    )

    /**
     * Matches verified Owner identity strictly by verified email (never by display name alone).
     */
    fun isVerifiedOwnerEmail(email: String?): Boolean =
        email?.trim()?.equals(BOOTSTRAP_PRINCIPAL_EMAIL, ignoreCase = true) == true

    fun isVerifiedSuperAdmin(role: StaffRole, email: String? = null): Boolean =
        role == StaffRole.SUPER_ADMIN || isVerifiedOwnerEmail(email)

    fun isSuperAdminOrOwner(
        role: StaffRole,
        email: String? = null,
        isSuperAdminOwnerFlag: Boolean = false
    ): Boolean = isSuperAdminOwnerFlag || isVerifiedSuperAdmin(role, email)

    /**
     * Normalizes any raw role string (case-insensitive, trimmed, display name, hyphen/space/underscore,
     * or Hindi label) to a canonical [StaffRole] so UI toggles and Firestore keys never drift apart.
     */
    fun normalizeRoleKey(raw: String?): StaffRole? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isBlank()) return null
        val compact = cleaned.lowercase()
            .replace('-', '_')
            .replace(' ', '_')
            .replace(Regex("[()]+"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        StaffRole.entries.firstOrNull { it.name.equals(compact, ignoreCase = true) }?.let { return it }
        if (compact.contains("wing_incharge") || compact.contains("wing_in_charge") || compact.contains("विंग_प्रभारी") || compact.contains("wing_prabhari")) {
            return StaffRole.WING_INCHARGE
        }
        return when (compact) {
            "super_admin", "superadmin", "owner", "owner_super_admin", "सुपर_एडमिन" -> StaffRole.SUPER_ADMIN
            "admin", "administrator", "school_admin", "एडमिन" -> StaffRole.ADMIN
            "principal", "headmaster", "प्राचार्य", "प्रधानाध्यापक" -> StaffRole.PRINCIPAL
            "vice_principal", "viceprincipal", "vp", "उप_प्राचार्य" -> StaffRole.VICE_PRINCIPAL
            "wing_incharge", "wing_in_charge", "wingincharge", "wing_prabhari", "विंग_प्रभारी" -> StaffRole.WING_INCHARGE
            "counselor", "school_counselor", "mentor", "counselor_mentor", "परामर्शदाता", "मेंटर", "परामर्शदाता_मेंटर" -> StaffRole.COUNSELOR
            "class_teacher", "classteacher", "कक्षा_शिक्षक", "वर्ग_शिक्षक" -> StaffRole.CLASS_TEACHER
            "teacher", "subject_teacher", "शिक्षक", "विषय_शिक्षक" -> StaffRole.TEACHER
            "computer_operator", "office_staff", "clerk", "office_staff_clerk", "कंप्यूटर_ऑपरेटर", "लिपिक" -> StaffRole.COMPUTER_OPERATOR
            "report_viewer", "viewer", "रिपोर्ट_दर्शक" -> StaffRole.REPORT_VIEWER
            "staff", "librarian", "lab_assistant", "non_teaching", "अन्य_स्टाफ" -> StaffRole.STAFF
            "bus_incharge", "transport_incharge", "बस_प्रभारी" -> StaffRole.BUS_INCHARGE
            "bus_staff", "बस_स्टाफ" -> StaffRole.BUS_STAFF
            "driver", "bus_driver", "चालक", "बस_चालक" -> StaffRole.DRIVER
            "conductor", "bus_conductor", "परिचालक", "बस_परिचालक" -> StaffRole.CONDUCTOR
            "parent", "guardian", "अभिभावक" -> StaffRole.PARENT
            "student", "विद्यार्थी" -> StaffRole.STUDENT
            else -> StaffRole.entries.firstOrNull {
                it.englishLabel.equals(cleaned, ignoreCase = true) ||
                    it.hindiLabel.equals(cleaned, ignoreCase = true)
            }
        }
    }

    /**
     * Auto-hydrates default permissions for Wing In-charge and every role missing from
     * [existingMatrix] WITHOUT overwriting any existing custom permission toggles already
     * saved by the Super Admin.
     */
    fun hydrateMissingRoleDefaults(
        existingMatrix: Map<String, Map<String, Boolean>>
    ): Map<String, Map<String, Boolean>> {
        // Normalize existing map keys case-insensitively first
        val normalizedExisting = linkedMapOf<String, MutableMap<String, Boolean>>()
        existingMatrix.forEach { (rawRole, perms) ->
            val canonical = normalizeRoleKey(rawRole)?.name ?: rawRole.trim().uppercase()
            if (canonical.isNotBlank() && canonical != StaffRole.SUPER_ADMIN.name) {
                val bucket = normalizedExisting.getOrPut(canonical) { linkedMapOf() }
                perms.forEach { (rawPermKey, enabled) ->
                    DynamicPermissionKey.fromKey(rawPermKey)?.let { perm ->
                        bucket[perm.key] = enabled
                    }
                }
            }
        }
        return MATRIX_ROLES.associate { role ->
            val defaults = defaultPermissionsForRole(role)
            val saved = normalizedExisting[role.name].orEmpty()
            role.name to DynamicPermissionKey.entries.associate { perm ->
                perm.key to (saved[perm.key] ?: defaults[perm] ?: false)
            }
        }
    }

    /**
     * Initial default permissions per role (Part 1E, Part 2 & Part 4A).
     * Every permission for every non-SuperAdmin role can be toggled ON/OFF live by the Super Admin.
     */
    fun defaultPermissionsForRole(role: StaffRole): Map<DynamicPermissionKey, Boolean> = when (role) {
        StaffRole.SUPER_ADMIN -> DynamicPermissionKey.entries.associateWith { true }

        StaffRole.ADMIN -> mapOf(
            DynamicPermissionKey.ATTENDANCE_SUBMIT to true,
            DynamicPermissionKey.ATTENDANCE_APPROVE to true,
            DynamicPermissionKey.REPORTS_VIEW to true,
            DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW to true,
            DynamicPermissionKey.REPORTS_PRINT to true,
            DynamicPermissionKey.REPORTS_EXPORT_PDF to true,
            DynamicPermissionKey.REPORTS_EXPORT_EXCEL to true,
            DynamicPermissionKey.TIMETABLE_EDIT to true,
            DynamicPermissionKey.STUDENTS_MANAGE to true,
            DynamicPermissionKey.TRANSPORT_MANAGE to true,
            DynamicPermissionKey.EXAMS_MANAGE to true,
            DynamicPermissionKey.USERS_MANAGE to true,
            DynamicPermissionKey.RUBRIC_CREATE_EDIT to true,
            DynamicPermissionKey.RUBRIC_EVALUATE to true,
            DynamicPermissionKey.RUBRIC_APPROVE to true,
            DynamicPermissionKey.RUBRIC_VIEW_REPORTS to true,
            DynamicPermissionKey.RUBRIC_PRINT_EXPORT to true,
            DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS to true,
            DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12 to true,
            DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE to true,
            DynamicPermissionKey.EXAM_APPROVE_RESULTS to true,
            DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12 to true,
            DynamicPermissionKey.EXAM_MANAGE_TIMETABLE to true,
            DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD to true,
            DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD to true,
            DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD to true,
            DynamicPermissionKey.COUNSELING_CONDUCT_TEST to true,
            DynamicPermissionKey.COUNSELING_VIEW_REPORTS to true,
            DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES to true,
            DynamicPermissionKey.COUNSELING_PTM_TRACKER to true,
            DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF to true,
            DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST to true,
            DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT to true
        )

        // Principal: Print / PDF / Excel are OFF by default (Super Admin can enable or disable anytime!)
        StaffRole.PRINCIPAL -> mapOf(
            DynamicPermissionKey.ATTENDANCE_SUBMIT to true,
            DynamicPermissionKey.ATTENDANCE_APPROVE to true,
            DynamicPermissionKey.REPORTS_VIEW to true,
            DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW to true,
            DynamicPermissionKey.REPORTS_PRINT to false,
            DynamicPermissionKey.REPORTS_EXPORT_PDF to false,
            DynamicPermissionKey.REPORTS_EXPORT_EXCEL to false,
            DynamicPermissionKey.TIMETABLE_EDIT to true,
            DynamicPermissionKey.STUDENTS_MANAGE to true,
            DynamicPermissionKey.TRANSPORT_MANAGE to true,
            DynamicPermissionKey.EXAMS_MANAGE to true,
            DynamicPermissionKey.USERS_MANAGE to true,
            DynamicPermissionKey.RUBRIC_CREATE_EDIT to true,
            DynamicPermissionKey.RUBRIC_EVALUATE to true,
            DynamicPermissionKey.RUBRIC_APPROVE to true,
            DynamicPermissionKey.RUBRIC_VIEW_REPORTS to true,
            DynamicPermissionKey.RUBRIC_PRINT_EXPORT to false,
            DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS to true,
            DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12 to true,
            DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE to true,
            DynamicPermissionKey.EXAM_APPROVE_RESULTS to true,
            DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12 to false,
            DynamicPermissionKey.EXAM_MANAGE_TIMETABLE to true,
            DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD to true,
            DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD to false,
            DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD to true,
            DynamicPermissionKey.COUNSELING_CONDUCT_TEST to true,
            DynamicPermissionKey.COUNSELING_VIEW_REPORTS to true,
            DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES to true,
            DynamicPermissionKey.COUNSELING_PTM_TRACKER to true,
            DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF to true,
            DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST to true,
            DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT to true
        )

        StaffRole.VICE_PRINCIPAL -> mapOf(
            DynamicPermissionKey.ATTENDANCE_SUBMIT to true,
            DynamicPermissionKey.ATTENDANCE_APPROVE to false,
            DynamicPermissionKey.REPORTS_VIEW to true,
            DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW to true,
            DynamicPermissionKey.REPORTS_PRINT to false,
            DynamicPermissionKey.REPORTS_EXPORT_PDF to false,
            DynamicPermissionKey.REPORTS_EXPORT_EXCEL to false,
            DynamicPermissionKey.TIMETABLE_EDIT to true,
            DynamicPermissionKey.STUDENTS_MANAGE to true,
            DynamicPermissionKey.TRANSPORT_MANAGE to false,
            DynamicPermissionKey.EXAMS_MANAGE to true,
            DynamicPermissionKey.USERS_MANAGE to false,
            DynamicPermissionKey.RUBRIC_CREATE_EDIT to true,
            DynamicPermissionKey.RUBRIC_EVALUATE to true,
            DynamicPermissionKey.RUBRIC_APPROVE to false,
            DynamicPermissionKey.RUBRIC_VIEW_REPORTS to true,
            DynamicPermissionKey.RUBRIC_PRINT_EXPORT to false,
            DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS to true,
            DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12 to true,
            DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE to true,
            DynamicPermissionKey.EXAM_APPROVE_RESULTS to false,
            DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12 to false,
            DynamicPermissionKey.EXAM_MANAGE_TIMETABLE to true,
            DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD to true,
            DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD to false,
            DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD to false,
            DynamicPermissionKey.COUNSELING_CONDUCT_TEST to true,
            DynamicPermissionKey.COUNSELING_VIEW_REPORTS to true,
            DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES to false,
            DynamicPermissionKey.COUNSELING_PTM_TRACKER to true,
            DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF to true,
            DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST to false,
            DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT to true
        )

        StaffRole.WING_INCHARGE -> mapOf(
            DynamicPermissionKey.ATTENDANCE_SUBMIT to true,
            DynamicPermissionKey.ATTENDANCE_APPROVE to false,
            DynamicPermissionKey.REPORTS_VIEW to true,
            DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW to true,
            DynamicPermissionKey.REPORTS_PRINT to false,
            DynamicPermissionKey.REPORTS_EXPORT_PDF to false,
            DynamicPermissionKey.REPORTS_EXPORT_EXCEL to false,
            DynamicPermissionKey.TIMETABLE_EDIT to true,
            DynamicPermissionKey.STUDENTS_MANAGE to false,
            DynamicPermissionKey.TRANSPORT_MANAGE to false,
            DynamicPermissionKey.EXAMS_MANAGE to false,
            DynamicPermissionKey.USERS_MANAGE to false,
            DynamicPermissionKey.RUBRIC_CREATE_EDIT to true,
            DynamicPermissionKey.RUBRIC_EVALUATE to true,
            DynamicPermissionKey.RUBRIC_APPROVE to false,
            DynamicPermissionKey.RUBRIC_VIEW_REPORTS to true,
            DynamicPermissionKey.RUBRIC_PRINT_EXPORT to false,
            DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS to false,
            DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12 to true,
            DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE to true,
            DynamicPermissionKey.EXAM_APPROVE_RESULTS to false,
            DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12 to false,
            DynamicPermissionKey.EXAM_MANAGE_TIMETABLE to true,
            DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD to true,
            DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD to false,
            DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD to false,
            DynamicPermissionKey.COUNSELING_CONDUCT_TEST to true,
            DynamicPermissionKey.COUNSELING_VIEW_REPORTS to true,
            DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES to false,
            DynamicPermissionKey.COUNSELING_PTM_TRACKER to true,
            DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF to true,
            DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST to false,
            DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT to false
        )

        StaffRole.COUNSELOR -> mapOf(
            DynamicPermissionKey.ATTENDANCE_SUBMIT to false,
            DynamicPermissionKey.ATTENDANCE_APPROVE to false,
            DynamicPermissionKey.REPORTS_VIEW to true,
            DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW to false,
            DynamicPermissionKey.REPORTS_PRINT to true,
            DynamicPermissionKey.REPORTS_EXPORT_PDF to true,
            DynamicPermissionKey.REPORTS_EXPORT_EXCEL to false,
            DynamicPermissionKey.TIMETABLE_EDIT to false,
            DynamicPermissionKey.STUDENTS_MANAGE to false,
            DynamicPermissionKey.TRANSPORT_MANAGE to false,
            DynamicPermissionKey.EXAMS_MANAGE to false,
            DynamicPermissionKey.USERS_MANAGE to false,
            DynamicPermissionKey.RUBRIC_CREATE_EDIT to false,
            DynamicPermissionKey.RUBRIC_EVALUATE to false,
            DynamicPermissionKey.RUBRIC_APPROVE to false,
            DynamicPermissionKey.RUBRIC_VIEW_REPORTS to true,
            DynamicPermissionKey.RUBRIC_PRINT_EXPORT to false,
            DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS to false,
            DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12 to false,
            DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE to true,
            DynamicPermissionKey.EXAM_APPROVE_RESULTS to false,
            DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12 to false,
            DynamicPermissionKey.EXAM_MANAGE_TIMETABLE to false,
            DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD to false,
            DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD to false,
            DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD to false,
            DynamicPermissionKey.COUNSELING_CONDUCT_TEST to true,
            DynamicPermissionKey.COUNSELING_VIEW_REPORTS to true,
            DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES to true,
            DynamicPermissionKey.COUNSELING_PTM_TRACKER to true,
            DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF to true,
            DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST to false,
            DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT to true
        )

        StaffRole.CLASS_TEACHER -> mapOf(
            DynamicPermissionKey.ATTENDANCE_SUBMIT to true,
            DynamicPermissionKey.ATTENDANCE_APPROVE to false,
            DynamicPermissionKey.REPORTS_VIEW to true,
            DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW to true,
            DynamicPermissionKey.REPORTS_PRINT to false,
            DynamicPermissionKey.REPORTS_EXPORT_PDF to false,
            DynamicPermissionKey.REPORTS_EXPORT_EXCEL to false,
            DynamicPermissionKey.TIMETABLE_EDIT to false,
            DynamicPermissionKey.STUDENTS_MANAGE to false,
            DynamicPermissionKey.TRANSPORT_MANAGE to false,
            DynamicPermissionKey.EXAMS_MANAGE to true,
            DynamicPermissionKey.USERS_MANAGE to false,
            DynamicPermissionKey.RUBRIC_CREATE_EDIT to true,
            DynamicPermissionKey.RUBRIC_EVALUATE to true,
            DynamicPermissionKey.RUBRIC_APPROVE to false,
            DynamicPermissionKey.RUBRIC_VIEW_REPORTS to true,
            DynamicPermissionKey.RUBRIC_PRINT_EXPORT to false,
            DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS to false,
            DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12 to true,
            DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE to true,
            DynamicPermissionKey.EXAM_APPROVE_RESULTS to false,
            DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12 to false,
            DynamicPermissionKey.EXAM_MANAGE_TIMETABLE to false,
            DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD to false,
            DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD to false,
            DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD to false,
            DynamicPermissionKey.COUNSELING_CONDUCT_TEST to true,
            DynamicPermissionKey.COUNSELING_VIEW_REPORTS to true,
            DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES to false,
            DynamicPermissionKey.COUNSELING_PTM_TRACKER to true,
            DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF to true,
            DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST to false,
            DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT to true
        )

        StaffRole.TEACHER -> mapOf(
            DynamicPermissionKey.ATTENDANCE_SUBMIT to true,
            DynamicPermissionKey.ATTENDANCE_APPROVE to false,
            DynamicPermissionKey.REPORTS_VIEW to true,
            DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW to false,
            DynamicPermissionKey.REPORTS_PRINT to false,
            DynamicPermissionKey.REPORTS_EXPORT_PDF to false,
            DynamicPermissionKey.REPORTS_EXPORT_EXCEL to false,
            DynamicPermissionKey.TIMETABLE_EDIT to false,
            DynamicPermissionKey.STUDENTS_MANAGE to false,
            DynamicPermissionKey.TRANSPORT_MANAGE to false,
            DynamicPermissionKey.EXAMS_MANAGE to true,
            DynamicPermissionKey.USERS_MANAGE to false,
            DynamicPermissionKey.RUBRIC_CREATE_EDIT to true,
            DynamicPermissionKey.RUBRIC_EVALUATE to true,
            DynamicPermissionKey.RUBRIC_APPROVE to false,
            DynamicPermissionKey.RUBRIC_VIEW_REPORTS to true,
            DynamicPermissionKey.RUBRIC_PRINT_EXPORT to false,
            DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS to false,
            DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12 to true,
            DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE to true,
            DynamicPermissionKey.EXAM_APPROVE_RESULTS to false,
            DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12 to false,
            DynamicPermissionKey.EXAM_MANAGE_TIMETABLE to false,
            DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD to false,
            DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD to false,
            DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD to false,
            DynamicPermissionKey.COUNSELING_CONDUCT_TEST to true,
            DynamicPermissionKey.COUNSELING_VIEW_REPORTS to true,
            DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES to false,
            DynamicPermissionKey.COUNSELING_PTM_TRACKER to true,
            DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF to true,
            DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST to false,
            DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT to true
        )

        StaffRole.COMPUTER_OPERATOR -> mapOf(
            DynamicPermissionKey.ATTENDANCE_SUBMIT to true,
            DynamicPermissionKey.ATTENDANCE_APPROVE to false,
            DynamicPermissionKey.REPORTS_VIEW to true,
            DynamicPermissionKey.REPORTS_PRINT to false,
            DynamicPermissionKey.REPORTS_EXPORT_PDF to false,
            DynamicPermissionKey.REPORTS_EXPORT_EXCEL to false,
            DynamicPermissionKey.TIMETABLE_EDIT to false,
            DynamicPermissionKey.STUDENTS_MANAGE to true,
            DynamicPermissionKey.TRANSPORT_MANAGE to false,
            DynamicPermissionKey.EXAMS_MANAGE to false,
            DynamicPermissionKey.USERS_MANAGE to false,
            DynamicPermissionKey.RUBRIC_CREATE_EDIT to false,
            DynamicPermissionKey.RUBRIC_EVALUATE to false,
            DynamicPermissionKey.RUBRIC_APPROVE to false,
            DynamicPermissionKey.RUBRIC_VIEW_REPORTS to true,
            DynamicPermissionKey.RUBRIC_PRINT_EXPORT to false,
            DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS to false,
            DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12 to true,
            DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE to false,
            DynamicPermissionKey.EXAM_APPROVE_RESULTS to false,
            DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12 to false,
            DynamicPermissionKey.EXAM_MANAGE_TIMETABLE to true,
            DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD to true,
            DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD to false,
            DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD to false,
            DynamicPermissionKey.COUNSELING_CONDUCT_TEST to false,
            DynamicPermissionKey.COUNSELING_VIEW_REPORTS to false,
            DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES to false,
            DynamicPermissionKey.COUNSELING_PTM_TRACKER to false,
            DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF to false,
            DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST to false,
            DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT to false
        )

        StaffRole.REPORT_VIEWER -> mapOf(
            DynamicPermissionKey.ATTENDANCE_SUBMIT to false,
            DynamicPermissionKey.ATTENDANCE_APPROVE to false,
            DynamicPermissionKey.REPORTS_VIEW to true,
            DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW to true,
            DynamicPermissionKey.REPORTS_PRINT to false,
            DynamicPermissionKey.REPORTS_EXPORT_PDF to false,
            DynamicPermissionKey.REPORTS_EXPORT_EXCEL to false,
            DynamicPermissionKey.TIMETABLE_EDIT to false,
            DynamicPermissionKey.STUDENTS_MANAGE to false,
            DynamicPermissionKey.TRANSPORT_MANAGE to false,
            DynamicPermissionKey.EXAMS_MANAGE to false,
            DynamicPermissionKey.USERS_MANAGE to false,
            DynamicPermissionKey.RUBRIC_CREATE_EDIT to false,
            DynamicPermissionKey.RUBRIC_EVALUATE to false,
            DynamicPermissionKey.RUBRIC_APPROVE to false,
            DynamicPermissionKey.RUBRIC_VIEW_REPORTS to true,
            DynamicPermissionKey.RUBRIC_PRINT_EXPORT to false,
            DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS to false,
            DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12 to false,
            DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE to false,
            DynamicPermissionKey.EXAM_APPROVE_RESULTS to false,
            DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12 to false,
            DynamicPermissionKey.EXAM_MANAGE_TIMETABLE to false,
            DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD to false,
            DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD to false,
            DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD to false,
            DynamicPermissionKey.COUNSELING_CONDUCT_TEST to false,
            DynamicPermissionKey.COUNSELING_VIEW_REPORTS to true,
            DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES to false,
            DynamicPermissionKey.COUNSELING_PTM_TRACKER to false,
            DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF to false,
            DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST to false,
            DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT to false
        )

        StaffRole.STAFF,
        StaffRole.BUS_STAFF,
        StaffRole.BUS_INCHARGE,
        StaffRole.DRIVER,
        StaffRole.CONDUCTOR -> mapOf(
            DynamicPermissionKey.ATTENDANCE_SUBMIT to false,
            DynamicPermissionKey.ATTENDANCE_APPROVE to false,
            DynamicPermissionKey.REPORTS_VIEW to true,
            DynamicPermissionKey.REPORTS_PRINT to false,
            DynamicPermissionKey.REPORTS_EXPORT_PDF to false,
            DynamicPermissionKey.REPORTS_EXPORT_EXCEL to false,
            DynamicPermissionKey.TIMETABLE_EDIT to false,
            DynamicPermissionKey.STUDENTS_MANAGE to false,
            DynamicPermissionKey.TRANSPORT_MANAGE to false,
            DynamicPermissionKey.EXAMS_MANAGE to false,
            DynamicPermissionKey.USERS_MANAGE to false,
            DynamicPermissionKey.RUBRIC_CREATE_EDIT to false,
            DynamicPermissionKey.RUBRIC_EVALUATE to false,
            DynamicPermissionKey.RUBRIC_APPROVE to false,
            DynamicPermissionKey.RUBRIC_VIEW_REPORTS to false,
            DynamicPermissionKey.RUBRIC_PRINT_EXPORT to false,
            DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS to false,
            DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12 to false,
            DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE to false,
            DynamicPermissionKey.EXAM_APPROVE_RESULTS to false,
            DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12 to false,
            DynamicPermissionKey.EXAM_MANAGE_TIMETABLE to false,
            DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD to false,
            DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD to false,
            DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD to false,
            DynamicPermissionKey.COUNSELING_CONDUCT_TEST to false,
            DynamicPermissionKey.COUNSELING_VIEW_REPORTS to false,
            DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES to false,
            DynamicPermissionKey.COUNSELING_PTM_TRACKER to false,
            DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF to false,
            DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST to false,
            DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT to false
        )

        StaffRole.PARENT,
        StaffRole.STUDENT -> mapOf(
            DynamicPermissionKey.ATTENDANCE_SUBMIT to false,
            DynamicPermissionKey.ATTENDANCE_APPROVE to false,
            DynamicPermissionKey.REPORTS_VIEW to true,
            DynamicPermissionKey.REPORTS_PRINT to false,
            DynamicPermissionKey.REPORTS_EXPORT_PDF to false,
            DynamicPermissionKey.REPORTS_EXPORT_EXCEL to false,
            DynamicPermissionKey.TIMETABLE_EDIT to false,
            DynamicPermissionKey.STUDENTS_MANAGE to false,
            DynamicPermissionKey.TRANSPORT_MANAGE to false,
            DynamicPermissionKey.EXAMS_MANAGE to false,
            DynamicPermissionKey.USERS_MANAGE to false,
            DynamicPermissionKey.RUBRIC_CREATE_EDIT to false,
            DynamicPermissionKey.RUBRIC_EVALUATE to false,
            DynamicPermissionKey.RUBRIC_APPROVE to false,
            DynamicPermissionKey.RUBRIC_VIEW_REPORTS to false,
            DynamicPermissionKey.RUBRIC_PRINT_EXPORT to false,
            DynamicPermissionKey.EXAM_MANAGE_STREAMS_SUBJECTS to false,
            DynamicPermissionKey.EXAM_MARKS_ENTRY_9_12 to false,
            DynamicPermissionKey.EXAM_CCLE_UMANG_MANAGE to false,
            DynamicPermissionKey.EXAM_APPROVE_RESULTS to false,
            DynamicPermissionKey.EXAM_PRINT_MARKSHEET_9_12 to false,
            DynamicPermissionKey.EXAM_MANAGE_TIMETABLE to false,
            DynamicPermissionKey.EXAM_GENERATE_ADMIT_CARD to false,
            DynamicPermissionKey.EXAM_PRINT_ADMIT_CARD to false,
            DynamicPermissionKey.STUDENT_VIEW_OWN_ADMIT_CARD to true,
            DynamicPermissionKey.COUNSELING_CONDUCT_TEST to false,
            DynamicPermissionKey.COUNSELING_VIEW_REPORTS to true,
            DynamicPermissionKey.COUNSELING_MANAGE_PRIVATE_NOTES to false,
            DynamicPermissionKey.COUNSELING_PTM_TRACKER to false,
            DynamicPermissionKey.COUNSELING_PRINT_SHARE_PDF to false,
            DynamicPermissionKey.STUDENT_TAKE_PSYCHOMETRIC_TEST to true,
            DynamicPermissionKey.STUDENT_WHATSAPP_CONTACT to false
        )
    }

    /**
     * Resolves live effective permissions using:
     *   Base Role Default -> merged with Role-Level Matrix -> merged with Individual User Overrides.
     * Owner / Super Admin ALWAYS retains unrestricted full permissions.
     */
    fun resolveEffectivePermissions(
        settings: SchoolSettings,
        role: StaffRole,
        userUid: String = "",
        userEmail: String = "",
        isClassTeacher: Boolean = false
    ): Map<DynamicPermissionKey, Boolean> {
        if (isVerifiedSuperAdmin(role, userEmail)) {
            return DynamicPermissionKey.entries.associateWith { true }
        }

        val resolved = defaultPermissionsForRole(role).toMutableMap()

        // Apply Role-Level dynamic matrix from database (case-insensitive normalized role key match)
        val roleOverrides = settings.rolePermissionsMatrix[role.name]
            ?: settings.rolePermissionsMatrix.entries
                .firstOrNull { (rawKey, _) -> normalizeRoleKey(rawKey) == role }
                ?.value
            ?: emptyMap()
        roleOverrides.forEach { (rawKey, enabled) ->
            DynamicPermissionKey.fromKey(rawKey)?.let { key ->
                resolved[key] = enabled
            }
        }

        // If a Teacher also holds an active Class Teacher assignment, respect CLASS_TEACHER report access
        if (role == StaffRole.TEACHER && isClassTeacher) {
            val ctMatrix = settings.rolePermissionsMatrix[StaffRole.CLASS_TEACHER.name].orEmpty()
            val ctReportToggle = ctMatrix[DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW.key]
            if (ctReportToggle != null) {
                resolved[DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW] = ctReportToggle
            } else if (DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW.key !in roleOverrides) {
                resolved[DynamicPermissionKey.REPORTS_CLASS_TEACHER_VIEW] = true
            }
        }

        // Apply Individual User-Level overrides (by UID, with email fallback if pre-configured)
        val cleanUid = userUid.trim()
        val cleanEmail = userEmail.trim().lowercase()
        val emailOverrideMap = if (cleanEmail.isNotBlank()) {
            settings.userPermissionOverrides[cleanEmail].orEmpty()
        } else emptyMap()
        val uidOverrideMap = if (cleanUid.isNotBlank()) {
            settings.userPermissionOverrides[cleanUid].orEmpty()
        } else emptyMap()

        emailOverrideMap.forEach { (rawKey, enabled) ->
            DynamicPermissionKey.fromKey(rawKey)?.let { key ->
                resolved[key] = enabled
            }
        }
        uidOverrideMap.forEach { (rawKey, enabled) ->
            DynamicPermissionKey.fromKey(rawKey)?.let { key ->
                resolved[key] = enabled
            }
        }

        // If a Principal's formal appointment is explicitly marked INACTIVE/REVOKED,
        // suspend approval privilege unless Super Admin explicitly overrode it for this user.
        if (role == StaffRole.PRINCIPAL && cleanUid.isNotBlank()) {
            val appointments = settings.parsedPrincipalAppointments
            val userAppointments = appointments.filter {
                it.userUid.equals(cleanUid, ignoreCase = true) ||
                    (cleanEmail.isNotBlank() && it.userEmail.equals(cleanEmail, ignoreCase = true))
            }
            if (userAppointments.isNotEmpty() && userAppointments.none { it.statusEnum == PrincipalAppointmentStatus.ACTIVE }) {
                val explicitUserOverride = uidOverrideMap[DynamicPermissionKey.ATTENDANCE_APPROVE.key]
                if (explicitUserOverride != true) {
                    resolved[DynamicPermissionKey.ATTENDANCE_APPROVE] = false
                }
            }
        }

        return resolved
    }

    fun hasPermission(
        settings: SchoolSettings,
        role: StaffRole,
        userUid: String,
        userEmail: String,
        key: DynamicPermissionKey
    ): Boolean = resolveEffectivePermissions(settings, role, userUid, userEmail)[key] == true

    /**
     * Enforces Part 2 & Part 3 Role Security:
     * - ONLY verified Owner / Super Admin can appoint, modify, or revoke PRINCIPAL or SUPER_ADMIN roles.
     * - NO Admin, Principal, Vice Principal, or other user can modify, demote, deactivate, or delete the Owner account.
     * - Prevents self-escalation and unauthorized Principal creation.
     */
    fun validateRoleMutation(
        actorRole: StaffRole,
        actorEmail: String?,
        actorUid: String,
        ownerId: String,
        targetUid: String,
        targetEmail: String?,
        targetExistingRole: StaffRole?,
        proposedRole: StaffRole
    ): RoleAssignmentGuardResult {
        val actorIsSuperAdmin = isVerifiedSuperAdmin(actorRole, actorEmail)

        // 1. Protect Owner / Super Admin account unconditionally
        val targetIsOwner = isVerifiedOwnerEmail(targetEmail) ||
            (ownerId.isNotBlank() && targetUid.trim() == ownerId.trim() && isVerifiedOwnerEmail(targetEmail)) ||
            targetExistingRole == StaffRole.SUPER_ADMIN

        if (targetIsOwner) {
            if (!actorIsSuperAdmin) {
                return RoleAssignmentGuardResult(
                    allowed = false,
                    denialReason = "सुरक्षा प्रतिबंध: Owner / Super Admin (Deelip Jaiswal) के खाते को कोई भी Admin, Principal या अन्य उपयोगकर्ता संशोधित, डिमोट या हटा नहीं सकता।"
                )
            }
            if (proposedRole != StaffRole.SUPER_ADMIN) {
                return RoleAssignmentGuardResult(
                    allowed = false,
                    denialReason = "सुरक्षा प्रतिबंध: Owner / Super Admin भूमिका को सीधे बदला या हटाया नहीं जा सकता।"
                )
            }
        }

        // 2. Principal, Vice Principal & Super Admin role assignment is EXCLUSIVE to Owner / Super Admin
        val touchesExecutiveRole =
            proposedRole == StaffRole.PRINCIPAL ||
                proposedRole == StaffRole.VICE_PRINCIPAL ||
                proposedRole == StaffRole.SUPER_ADMIN ||
                targetExistingRole == StaffRole.PRINCIPAL ||
                targetExistingRole == StaffRole.VICE_PRINCIPAL ||
                targetExistingRole == StaffRole.SUPER_ADMIN

        if (touchesExecutiveRole && !actorIsSuperAdmin) {
            return RoleAssignmentGuardResult(
                allowed = false,
                denialReason = "केवल Owner / Super Admin (Deelip Jaiswal) ही Principal या Vice Principal भूमिका नियुक्त, परिवर्तित या निरस्त कर सकते हैं।"
            )
        }

        // 3. Only Admin/Principal/SuperAdmin can assign ordinary school roles
        if (!actorIsSuperAdmin && !actorRole.isAdminOrPrincipal) {
            return RoleAssignmentGuardResult(
                allowed = false,
                denialReason = "रोल परिवर्तन करने का अधिकार केवल अधिकृत एडमिन / सुपर एडमिन को है।"
            )
        }

        // 4. Prevent non-SuperAdmin self-role escalation
        if (!actorIsSuperAdmin && actorUid.isNotBlank() && actorUid.trim() == targetUid.trim() &&
            targetExistingRole != null && proposedRole != targetExistingRole
        ) {
            return RoleAssignmentGuardResult(
                allowed = false,
                denialReason = "आप अपनी स्वयं की भूमिका नहीं बदल सकते।"
            )
        }

        return RoleAssignmentGuardResult(allowed = true)
    }

    /**
     * Dynamic backend & UI guard for ALL Report View / Print / PDF / Excel actions (Part 4B).
     * Never hardcodes a role block — evaluates the live dynamic [EffectivePermissions].
     */
    fun authorizeReportOutput(
        permissions: EffectivePermissions,
        action: ReportOutputAction
    ): Result<Unit> {
        val allowed = when (action) {
            ReportOutputAction.VIEW -> permissions.canViewReports
            ReportOutputAction.PRINT -> permissions.canPrintReports
            ReportOutputAction.EXPORT_PDF -> permissions.canExportPdfReports
            ReportOutputAction.EXPORT_EXCEL -> permissions.canExportExcelReports
        }
        return if (allowed) {
            Result.success(Unit)
        } else {
            Result.failure(SecurityException(REPORT_EXPORT_DENIED_MESSAGE))
        }
    }

    /**
     * Dynamic guard for Rubric / LO Report View, Print, PDF, and Excel/CSV Export.
     * Enforces both granular `rubric.view_reports` / `rubric.print_export` and global report permissions
     * with ZERO hardcoded role blocks.
     */
    fun authorizeRubricReportOutput(
        permissions: EffectivePermissions,
        action: ReportOutputAction
    ): Result<Unit> {
        val allowed = when (action) {
            ReportOutputAction.VIEW -> permissions.canViewRubricReports || permissions.canViewReports
            ReportOutputAction.PRINT -> permissions.canPrintExportRubricReports && permissions.canPrintReports
            ReportOutputAction.EXPORT_PDF -> permissions.canPrintExportRubricReports && permissions.canExportPdfReports
            ReportOutputAction.EXPORT_EXCEL -> permissions.canPrintExportRubricReports && permissions.canExportExcelReports
        }
        return if (allowed) {
            Result.success(Unit)
        } else {
            Result.failure(SecurityException(REPORT_EXPORT_DENIED_MESSAGE))
        }
    }

    /**
     * Dynamic guard for Official MP Board Pattern Class 9–12 Marksheet Print / PDF Export.
     * Enforces granular `exam.print_marksheet_9_12` together with report print/PDF privileges.
     */
    fun authorizeMpbseMarksheetOutput(
        permissions: EffectivePermissions,
        action: ReportOutputAction
    ): Result<Unit> {
        val allowed = when (action) {
            ReportOutputAction.VIEW -> permissions.canViewReports || permissions.canManageExams || permissions.canEnterMarks9To12
            ReportOutputAction.PRINT -> permissions.isSuperAdminOwner || (permissions.canPrintMarksheet9To12 && permissions.canPrintReports)
            ReportOutputAction.EXPORT_PDF -> permissions.isSuperAdminOwner || (permissions.canPrintMarksheet9To12 && permissions.canExportPdfReports)
            ReportOutputAction.EXPORT_EXCEL -> permissions.isSuperAdminOwner || (permissions.canPrintMarksheet9To12 && permissions.canExportExcelReports)
        }
        return if (allowed) {
            Result.success(Unit)
        } else {
            Result.failure(SecurityException(REPORT_EXPORT_DENIED_MESSAGE))
        }
    }

    /**
     * Dynamic guard for Official Exam Time Table & Student Admit Card Print / PDF / Excel Export.
     */
    fun authorizeAdmitCardOutput(
        permissions: EffectivePermissions,
        action: ReportOutputAction
    ): Result<Unit> {
        val allowed = when (action) {
            ReportOutputAction.VIEW -> permissions.isSuperAdminOwner || permissions.canManageExamTimetable ||
                permissions.canGenerateAdmitCard || permissions.canViewOwnAdmitCard || permissions.canViewReports
            ReportOutputAction.PRINT -> permissions.isSuperAdminOwner || (permissions.canPrintAdmitCard && permissions.canPrintReports)
            ReportOutputAction.EXPORT_PDF -> permissions.isSuperAdminOwner || (permissions.canPrintAdmitCard && permissions.canExportPdfReports)
            ReportOutputAction.EXPORT_EXCEL -> permissions.isSuperAdminOwner || (permissions.canPrintAdmitCard && permissions.canExportExcelReports)
        }
        return if (allowed) {
            Result.success(Unit)
        } else {
            Result.failure(SecurityException(REPORT_EXPORT_DENIED_MESSAGE))
        }
    }

    /**
     * Dynamic guard for Psychological & Career Counseling PDF Export / WhatsApp Sharing.
     */
    fun authorizeCounselingPdfOutput(
        permissions: EffectivePermissions
    ): Result<Unit> {
        val allowed = permissions.isSuperAdminOwner || permissions.canPrintShareCounselingPdf
        return if (allowed) {
            Result.success(Unit)
        } else {
            Result.failure(SecurityException(REPORT_EXPORT_DENIED_MESSAGE))
        }
    }
}
