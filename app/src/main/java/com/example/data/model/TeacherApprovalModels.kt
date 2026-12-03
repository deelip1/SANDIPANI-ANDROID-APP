package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

/**
 * Central School Directory pointer (`school_directory/primary_school`).
 * Ensures EVERY approved teacher, Principal, Admin, Vice Principal, and staff member connects
 * to the SAME central production school database instead of creating separate empty workspaces.
 */
@Keep
@IgnoreExtraProperties
data class SchoolDirectory(
    @DocumentId val id: String = "primary_school",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    val ownerId: String = "",
    val schoolName: String = SCHOOL_FULL_NAME_HI,
    val schoolNameEn: String = SCHOOL_FULL_NAME_EN,
    val academicSession: String = "2026-27",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Teacher Self-Registration & Approval record stored in `teacher_registrations/{authUid}`.
 * Enforced server-side via Firestore Rules to ALWAYS start with:
 *   role = "TEACHER", accountStatus = "PENDING_APPROVAL".
 */
@Keep
@IgnoreExtraProperties
data class TeacherRegistration(
    @DocumentId val id: String = "",
    val authUid: String = "",
    val ownerId: String = "",
    val schoolId: String = DEFAULT_SCHOOL_ID,
    val fullName: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val designation: String = "Teacher",
    val employeeId: String = "",
    val requestedSubject: String = "",
    val requestedClass: String = "",
    val requestedSection: String = "",
    val requestedClasses: List<String> = emptyList(),
    val requestedSections: List<String> = emptyList(),
    val requestedSubjects: List<String> = emptyList(),
    val requestedAcademicSession: String = "2026-27",
    val requestedIsClassTeacher: Boolean = false,
    val requestedClassTeacherClass: String = "",
    val requestedClassTeacherSection: String = "",
    val requestedRole: String = StaffRole.TEACHER.name,
    val role: String = StaffRole.TEACHER.name,
    val accountStatus: String = AccountStatus.PENDING_APPROVAL.name,
    val assignedClasses: List<String> = emptyList(),
    val assignedSections: List<String> = emptyList(),
    @get:PropertyName("class_ids") @PropertyName("class_ids") val classIds: List<String> = emptyList(),
    @get:PropertyName("section_ids") @PropertyName("section_ids") val sectionIds: List<String> = emptyList(),
    val assignedSubjects: List<String> = emptyList(),
    val isClassTeacher: Boolean = false,
    val classTeacherClass: String = "",
    val classTeacherSection: String = "",
    val responsibilities: String = "",
    val canMarkAttendance: Boolean = false,
    val canAccessStudents: Boolean = false,
    val rejectionReason: String = "",
    val approvedByUid: String = "",
    val approvedByName: String = "",
    val approvedAtMillis: Long = 0L,
    val registeredAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val staffRole: StaffRole
        get() = StaffRole.safeValueOf(role)

    val resolvedRequestedRole: StaffRole
        get() = StaffRole.safeValueOf(requestedRole.ifBlank { role })

    val statusEnum: AccountStatus
        get() = AccountStatus.safeValueOf(accountStatus)

    val resolvedUid: String
        get() = authUid.ifBlank { id }

    val resolvedClassIds: List<String>
        get() = classIds.ifEmpty { TeacherClassIdMapper.toClassIds(assignedClasses) }

    val resolvedSectionIds: List<String>
        get() = sectionIds.ifEmpty { TeacherClassIdMapper.toSectionIds(assignedSections) }
}

enum class AppNotificationType(val hindiLabel: String, val englishLabel: String) {
    NEW_TEACHER_REGISTRATION("नया शिक्षक पंजीयन", "New Teacher Registration"),
    TEACHER_APPROVED("खाता स्वीकृत", "Account Approved"),
    TEACHER_REJECTED("पंजीयन अस्वीकृत", "Registration Rejected"),
    ACCOUNT_STATUS_CHANGED("खाता स्थिति अपडेट", "Account Status Updated"),
    ROLE_CHANGED("भूमिका परिवर्तन", "Role Updated"),
    BUS_ATTENDANCE_ARRIVAL("बस आगमन उपस्थिति दर्ज", "Bus Arrival Attendance Submitted"),
    BUS_ATTENDANCE_DEPARTURE("बस प्रस्थान उपस्थिति दर्ज", "Bus Departure Attendance Submitted"),
    ATTENDANCE_LOCKED("उपस्थिति लॉक हुई", "Attendance Locked"),
    ATTENDANCE_ADMIN_EDITED("एडमिन द्वारा उपस्थिति संशोधन", "Attendance Modified by Admin"),
    TEACHER_PERMISSIONS_UPDATED("शिक्षक अनुमतियाँ अपडेट", "Teacher Permissions Updated");

    companion object {
        fun safeValueOf(raw: String?): AppNotificationType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: NEW_TEACHER_REGISTRATION
    }
}

/**
 * Persistent database-backed notification stored in `app_notifications/{notificationId}`.
 * Survives app restarts and powers the Notification Bell badge, Principal/Admin alerts,
 * and Teacher approval/rejection notifications.
 */
@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val targetAudience: String = "ADMIN_PRINCIPAL", // "ADMIN_PRINCIPAL" | "USER"
    val targetUid: String = "",
    val type: String = AppNotificationType.NEW_TEACHER_REGISTRATION.name,
    val title: String = "",
    val message: String = "",
    val applicantUid: String = "",
    val applicantName: String = "",
    val applicantEmail: String = "",
    val applicantMobile: String = "",
    val applicantDesignation: String = "",
    val applicantSubject: String = "",
    val registrationStatus: String = AccountStatus.PENDING_APPROVAL.name,
    val actorUid: String = "",
    val actorName: String = "",
    val readByUids: List<String> = emptyList(),
    @get:PropertyName("isRead") @PropertyName("isRead") val readFlag: Boolean = false,
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: AppNotificationType
        get() = AppNotificationType.safeValueOf(type)

    val relatedRegistrationUid: String
        get() = applicantUid

    val requestedSubject: String
        get() = applicantSubject

    val approvalStatus: String
        get() = registrationStatus

    fun isReadBy(uid: String): Boolean = uid.isNotBlank() && (uid in readByUids || readFlag)
}

enum class AuditLogAction(val hindiLabel: String, val englishLabel: String) {
    TEACHER_REGISTERED("शिक्षक पंजीयन", "Teacher Registered"),
    TEACHER_APPROVED("शिक्षक स्वीकृत", "Teacher Approved"),
    TEACHER_REJECTED("शिक्षक अस्वीकृत", "Teacher Rejected"),
    TEACHER_DEACTIVATED("खाता निष्क्रिय", "Teacher Deactivated"),
    TEACHER_REACTIVATED("खाता पुनः सक्रिय", "Teacher Reactivated"),
    TEACHER_DELETED("पंजीयन हटाया गया", "Registration Deleted"),
    ROLE_CHANGED("भूमिका बदली गई", "Role Changed"),
    PERMISSIONS_UPDATED("अनुमतियाँ अपडेट", "Permissions Updated"),
    PASSWORD_CHANGED("पासवर्ड बदला गया", "Password Changed"),
    ATTENDANCE_LOCKED("उपस्थिति लॉक की गई", "Attendance Locked"),
    ATTENDANCE_ADMIN_EDITED("एडमिन उपस्थिति संशोधन", "Admin Attendance Modified"),
    CLASS_TEACHER_CONFIRMED_BUS("कक्षा शिक्षक बस पुष्टि", "Class Teacher Confirmed Bus Attendance"),
    TEACHER_PERMISSION_GRANTED("विशेष कक्षा अनुमति प्रदान", "Class-Specific Permission Updated"),
    STUDENT_RECONCILIATION("विद्यार्थी डेटा सुधार व मिलान", "Student Data Reconciliation"),
    CLASS_TEACHER_CHANGED("कक्षा शिक्षक परिवर्तन", "Class Teacher Changed"),
    TEACHER_ACCOUNT_ACTIVATED("इम्पोर्टेड शिक्षक खाता सक्रिय", "Imported Teacher Account Activated");

    companion object {
        fun safeValueOf(raw: String?): AuditLogAction =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: TEACHER_REGISTERED
    }
}

/**
 * Immutable audit trail record stored in `audit_logs/{logId}` (append-only via Firestore Rules).
 */
@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val action: String = AuditLogAction.TEACHER_REGISTERED.name,
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = StaffRole.TEACHER.name,
    val targetUid: String = "",
    val targetName: String = "",
    val targetEmail: String = "",
    val details: String = "",
    val timestampMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val actionEnum: AuditLogAction
        get() = AuditLogAction.safeValueOf(action)
}

/**
 * Summary counts for Principal & Admin Dashboard ("Teacher Registration Summary").
 */
data class TeacherApprovalSummary(
    val totalTeachers: Int = 0,
    val pendingApproval: Int = 0,
    val approvedActive: Int = 0,
    val rejected: Int = 0,
    val inactive: Int = 0
) {
    companion object {
        fun from(registrations: List<TeacherRegistration>): TeacherApprovalSummary {
            var pending = 0
            var approved = 0
            var rejected = 0
            var inactive = 0
            for (reg in registrations) {
                when (reg.statusEnum) {
                    AccountStatus.PENDING_APPROVAL -> pending++
                    AccountStatus.APPROVED -> approved++
                    AccountStatus.REJECTED -> rejected++
                    AccountStatus.INACTIVE -> inactive++
                }
            }
            return TeacherApprovalSummary(
                totalTeachers = registrations.size,
                pendingApproval = pending,
                approvedActive = approved,
                rejected = rejected,
                inactive = inactive
            )
        }
    }
}

/**
 * Authoritative access gate resolved from Firestore before rendering ANY dashboard or school data.
 */
sealed interface WorkspaceAccessState {
    data object Loading : WorkspaceAccessState

    /** Signed-in user is not yet approved or registered in the central school database. */
    data class NeedsSelfRegistration(
        val centralSchoolOwnerId: String,
        val schoolName: String,
        val schoolNameEn: String,
        val academicSession: String
    ) : WorkspaceAccessState

    /**
     * Signed-in teacher's normalized email matches an existing approved staff record imported
     * from the official Teacher Import Staff File, but their Auth UID has not yet been activated/linked.
     * Prevents misrouting imported teachers to a fresh registration form or creating duplicate records.
     */
    data class NeedsImportedTeacherActivation(
        val centralOwnerId: String,
        val schoolName: String,
        val schoolNameEn: String,
        val fullName: String,
        val email: String,
        val employeeCode: String,
        val designation: String,
        val mobileNumber: String,
        val role: StaffRole,
        val assignedClass: String = "",
        val assignedSection: String = "",
        val assignedSubjects: List<String> = emptyList(),
        val staffRecordId: String = "",
        val registeredUserId: String = ""
    ) : WorkspaceAccessState

    /** Newly self-registered teacher awaiting Principal/Admin approval. Zero access to school data. */
    data class PendingApproval(
        val registration: TeacherRegistration,
        val schoolName: String
    ) : WorkspaceAccessState

    /** Registration was rejected by Principal/Admin. Zero access to school data. */
    data class Rejected(
        val registration: TeacherRegistration,
        val schoolName: String
    ) : WorkspaceAccessState

    /** Approved teacher account was temporarily deactivated by Principal/Admin. */
    data class Inactive(
        val registration: TeacherRegistration?,
        val schoolName: String
    ) : WorkspaceAccessState

    /** Verified & approved user connecting to the SAME central school database (`centralOwnerId`). */
    data class Approved(
        val centralOwnerId: String,
        val role: StaffRole,
        val profile: StaffProfile
    ) : WorkspaceAccessState
}

/**
 * Payload passed by Principal/Admin when approving or editing a teacher registration.
 */
data class TeacherApprovalAssignment(
    val role: StaffRole = StaffRole.TEACHER,
    val assignedClasses: List<String> = emptyList(),
    val assignedSections: List<String> = emptyList(),
    val classIds: List<String> = TeacherClassIdMapper.toClassIds(assignedClasses),
    val sectionIds: List<String> = TeacherClassIdMapper.toSectionIds(assignedSections),
    val assignedSubjects: List<String> = emptyList(),
    val isClassTeacher: Boolean = false,
    val classTeacherClass: String = "",
    val classTeacherSection: String = "",
    val responsibilities: String = "",
    val canMarkAttendance: Boolean = true,
    val canAccessStudents: Boolean = true,
    val resetAndEmailCredentials: Boolean = false
) {
    val resolvedClasses: List<String>
        get() = assignedClasses.ifEmpty { TeacherClassIdMapper.fromClassIds(classIds) }

    val resolvedSections: List<String>
        get() = assignedSections.ifEmpty { TeacherClassIdMapper.fromSectionIds(sectionIds) }

    val resolvedClassIds: List<String>
        get() = classIds.ifEmpty { TeacherClassIdMapper.toClassIds(assignedClasses) }

    val resolvedSectionIds: List<String>
        get() = sectionIds.ifEmpty { TeacherClassIdMapper.toSectionIds(assignedSections) }
}

/**
 * Ephemeral, in-memory-only payload holding the freshly generated User ID and temporary password
 * right after Principal/Admin approval so the app can immediately dispatch the approval email.
 * The temporary password is NEVER written in plaintext to Firestore, notifications, or audit logs.
 */
data class ApprovalCredentialsDispatch(
    val recipientName: String,
    val recipientEmail: String,
    val recipientMobile: String = "",
    val userId: String,
    val temporaryPassword: String = "",
    val roleLabel: String = StaffRole.TEACHER.englishLabel,
    val assignedClasses: List<String> = emptyList(),
    val assignedSections: List<String> = emptyList(),
    val classIds: List<String> = emptyList(),
    val sectionIds: List<String> = emptyList(),
    val schoolName: String = SCHOOL_FULL_NAME_HI,
    val schoolNameEn: String = SCHOOL_FULL_NAME_EN,
    val isNewlyIssuedCredentials: Boolean = false
)

/**
 * Canonical converter between human-readable class/section labels (e.g. "8", "A", "Nursery")
 * and structured Firestore `class_id` / `section_id` identifiers (e.g. "CLASS_8", "SEC_A", "CLASS_NURSERY").
 */
object TeacherClassIdMapper {
    fun toClassId(rawClass: String): String {
        val cleaned = rawClass.trim()
        if (cleaned.isBlank()) return ""
        val upper = cleaned.uppercase().replace(Regex("[^A-Z0-9]+"), "_").trim('_')
        return if (upper.startsWith("CLASS_")) upper else "CLASS_$upper"
    }

    fun toSectionId(rawSection: String): String {
        val cleaned = rawSection.trim()
        if (cleaned.isBlank()) return ""
        val upper = cleaned.uppercase().replace(Regex("[^A-Z0-9]+"), "_").trim('_')
        return if (upper.startsWith("SEC_")) upper else "SEC_$upper"
    }

    fun fromClassId(classId: String): String =
        classId.trim().removePrefix("CLASS_").removePrefix("class_").replace('_', ' ').trim()

    fun fromSectionId(sectionId: String): String =
        sectionId.trim().removePrefix("SEC_").removePrefix("sec_").replace('_', ' ').trim()

    fun toClassIds(classes: List<String>): List<String> =
        classes.map { toClassId(it) }.filter { it.isNotBlank() }.distinct()

    fun toSectionIds(sections: List<String>): List<String> =
        sections.map { toSectionId(it) }.filter { it.isNotBlank() }.distinct()

    fun fromClassIds(classIds: List<String>): List<String> =
        classIds.map { fromClassId(it) }.filter { it.isNotBlank() }.distinct()

    fun fromSectionIds(sectionIds: List<String>): List<String> =
        sectionIds.map { fromSectionId(it) }.filter { it.isNotBlank() }.distinct()
}

/**
 * Exact bilingual messages required after teacher self-registration submission.
 */
object RegistrationMessages {
    const val HINDI_SUBMITTED =
        "Hamara school application mein aapka registration safaltapurvak ho gaya hai. " +
            "Aapka account Principal/Admin ki approval ke liye bheja gaya hai. " +
            "Approval milne ke baad aap login karke school ke modules ka upyog kar sakenge."

    const val ENGLISH_SUBMITTED =
        "Your registration has been submitted successfully. " +
            "Your account is awaiting approval from the Principal or Administrator. " +
            "You will be notified once your account is approved."
}
