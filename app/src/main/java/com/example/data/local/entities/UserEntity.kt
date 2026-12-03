package com.example.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.AccountStatus
import com.example.data.model.RegisteredUser
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole

/**
 * Local authentication lifecycle state stored in the Room `users` table for offline-first
 * session continuity, approval gating, and role-based workspace restoration.
 */
enum class LocalAuthState {
    SIGNED_OUT,
    AUTHENTICATED,
    PENDING_APPROVAL,
    REJECTED,
    INACTIVE,
    LOCKED;

    companion object {
        fun safeValueOf(raw: String?): LocalAuthState {
            val normalized = raw?.trim()?.uppercase() ?: return SIGNED_OUT
            return entries.firstOrNull { it.name == normalized } ?: SIGNED_OUT
        }

        fun fromAccountStatus(status: AccountStatus, isSignedIn: Boolean): LocalAuthState {
            if (!isSignedIn) return SIGNED_OUT
            return when (status) {
                AccountStatus.APPROVED -> AUTHENTICATED
                AccountStatus.PENDING_APPROVAL -> PENDING_APPROVAL
                AccountStatus.REJECTED -> REJECTED
                AccountStatus.INACTIVE -> INACTIVE
            }
        }
    }
}

/**
 * Room SQLite local entity (`users` table) managing school staff profiles and authentication states.
 * Mirrors Firestore `/staff_profiles` and `/registered_users` metadata (excluding password secrets)
 * along with local active-session authentication status.
 */
@Entity(
    tableName = "users",
    indices = [
        Index(value = ["auth_uid"]),
        Index(value = ["staff_unique_id"]),
        Index(value = ["email"]),
        Index(value = ["role"]),
        Index(value = ["account_status"]),
        Index(value = ["is_active_session"]),
        Index(value = ["sync_pending"])
    ]
)
data class UserEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "auth_uid")
    val authUid: String = "",
    @ColumnInfo(name = "owner_id")
    val ownerId: String = "",
    @ColumnInfo(name = "staff_unique_id")
    val staffUniqueId: String = "",
    @ColumnInfo(name = "employee_id")
    val employeeId: String = "",
    @ColumnInfo(name = "display_name")
    val displayName: String = "",
    @ColumnInfo(name = "email")
    val email: String = "",
    @ColumnInfo(name = "mobile_number")
    val mobileNumber: String = "",
    @ColumnInfo(name = "date_of_birth")
    val dateOfBirth: String = "",
    @ColumnInfo(name = "photo_base64")
    val photoBase64: String = "",
    @ColumnInfo(name = "role")
    val role: String = StaffRole.TEACHER.name,
    @ColumnInfo(name = "designation")
    val designation: String = "",
    @ColumnInfo(name = "assigned_class")
    val assignedClass: String = "",
    @ColumnInfo(name = "assigned_section")
    val assignedSection: String = "",
    @ColumnInfo(name = "assigned_classes")
    val assignedClasses: List<String> = emptyList(),
    @ColumnInfo(name = "assigned_sections")
    val assignedSections: List<String> = emptyList(),
    @ColumnInfo(name = "class_ids")
    val classIds: List<String> = emptyList(),
    @ColumnInfo(name = "section_ids")
    val sectionIds: List<String> = emptyList(),
    @ColumnInfo(name = "assigned_subjects")
    val assignedSubjects: List<String> = emptyList(),
    @ColumnInfo(name = "class_teacher_class")
    val classTeacherClass: String = "",
    @ColumnInfo(name = "class_teacher_section")
    val classTeacherSection: String = "",
    @ColumnInfo(name = "assigned_bus_routes")
    val assignedBusRoutes: List<String> = emptyList(),
    @ColumnInfo(name = "responsibilities")
    val responsibilities: String = "",
    @ColumnInfo(name = "can_mark_attendance")
    val canMarkAttendance: Boolean = true,
    @ColumnInfo(name = "can_access_students")
    val canAccessStudents: Boolean = true,
    @ColumnInfo(name = "account_status")
    val accountStatus: String = AccountStatus.APPROVED.name,
    @ColumnInfo(name = "auth_state")
    val authState: String = LocalAuthState.SIGNED_OUT.name,
    @ColumnInfo(name = "auth_provider")
    val authProvider: String = "GOOGLE",
    @ColumnInfo(name = "is_active_session")
    val isActiveSession: Boolean = false,
    @ColumnInfo(name = "is_account_active")
    val isAccountActive: Boolean = true,
    @ColumnInfo(name = "last_login_at_millis")
    val lastLoginAtMillis: Long = 0L,
    @ColumnInfo(name = "sync_pending")
    val syncPending: Boolean = false,
    @ColumnInfo(name = "last_synced_at_millis")
    val lastSyncedAtMillis: Long = System.currentTimeMillis()
) {
    val staffRoleEnum: StaffRole
        get() = StaffRole.safeValueOf(role)

    val accountStatusEnum: AccountStatus
        get() = AccountStatus.safeValueOf(accountStatus)

    val authStateEnum: LocalAuthState
        get() = LocalAuthState.safeValueOf(authState)
}

fun StaffProfile.toUserEntity(
    authState: LocalAuthState = LocalAuthState.SIGNED_OUT,
    authProvider: String = "GOOGLE",
    isActiveSession: Boolean = false,
    lastLoginAtMillis: Long = 0L,
    syncPending: Boolean = false,
    syncedAtMillis: Long = System.currentTimeMillis()
): UserEntity {
    val canonicalId = id.ifBlank { userId.ifBlank { resolvedUniqueId } }
    val resolvedStatus = resolvedAccountStatus
    return UserEntity(
        id = canonicalId,
        authUid = userId.ifBlank { id },
        ownerId = ownerId,
        staffUniqueId = resolvedUniqueId,
        employeeId = employeeId,
        displayName = displayName,
        email = email.trim().lowercase(),
        mobileNumber = mobileNumber,
        dateOfBirth = dateOfBirth,
        photoBase64 = photoBase64,
        role = role,
        designation = designation,
        assignedClass = assignedClass,
        assignedSection = assignedSection,
        assignedClasses = assignedClasses,
        assignedSections = assignedSections,
        classIds = classIds,
        sectionIds = sectionIds,
        assignedSubjects = assignedSubjects,
        classTeacherClass = classTeacherClass,
        classTeacherSection = classTeacherSection,
        assignedBusRoutes = assignedBusRoutes,
        responsibilities = responsibilities,
        canMarkAttendance = canMarkAttendance,
        canAccessStudents = canAccessStudents,
        accountStatus = resolvedStatus.name,
        authState = authState.name,
        authProvider = authProvider,
        isActiveSession = isActiveSession,
        isAccountActive = resolvedStatus != AccountStatus.INACTIVE && resolvedStatus != AccountStatus.REJECTED,
        lastLoginAtMillis = lastLoginAtMillis,
        syncPending = syncPending,
        lastSyncedAtMillis = syncedAtMillis
    )
}

fun RegisteredUser.toUserEntity(
    authState: LocalAuthState = LocalAuthState.SIGNED_OUT,
    authProvider: String = if (linkedAuthUid.isNotBlank()) "GOOGLE_AND_CREDENTIALS" else "CREDENTIALS",
    isActiveSession: Boolean = false,
    lastLoginAtMillis: Long = 0L,
    syncPending: Boolean = false,
    syncedAtMillis: Long = System.currentTimeMillis()
): UserEntity {
    val canonicalId = id.ifBlank { userId.ifBlank { linkedAuthUid } }
    val resolvedAccountStatus = if (active) AccountStatus.APPROVED else AccountStatus.INACTIVE
    return UserEntity(
        id = canonicalId,
        authUid = linkedAuthUid,
        ownerId = ownerId,
        staffUniqueId = userId.trim().uppercase(),
        employeeId = userId.trim().uppercase(),
        displayName = fullName,
        email = email.trim().lowercase(),
        mobileNumber = mobileNumber,
        role = role,
        designation = designation,
        assignedClass = assignedClass,
        assignedSection = assignedSection,
        assignedBusRoutes = listOfNotNull(busRouteNo.trim().takeIf { it.isNotBlank() }),
        accountStatus = resolvedAccountStatus.name,
        authState = authState.name,
        authProvider = authProvider,
        isActiveSession = isActiveSession,
        isAccountActive = active,
        lastLoginAtMillis = lastLoginAtMillis,
        syncPending = syncPending,
        lastSyncedAtMillis = syncedAtMillis
    )
}

fun UserEntity.toStaffProfile(): StaffProfile = StaffProfile(
    id = id,
    userId = authUid.ifBlank { id },
    ownerId = ownerId,
    staffUniqueId = staffUniqueId,
    displayName = displayName,
    email = email,
    role = role,
    designation = designation,
    assignedClass = assignedClass,
    assignedSection = assignedSection,
    dateOfBirth = dateOfBirth,
    mobileNumber = mobileNumber,
    photoBase64 = photoBase64,
    accountStatus = accountStatus,
    employeeId = employeeId,
    assignedClasses = assignedClasses,
    assignedSections = assignedSections,
    classIds = classIds,
    sectionIds = sectionIds,
    assignedSubjects = assignedSubjects,
    classTeacherClass = classTeacherClass,
    classTeacherSection = classTeacherSection,
    assignedBusRoutes = assignedBusRoutes,
    responsibilities = responsibilities,
    canMarkAttendance = canMarkAttendance,
    canAccessStudents = canAccessStudents
)

fun UserEntity.toRegisteredUserSummary(): RegisteredUser = RegisteredUser(
    id = id,
    userId = staffUniqueId.ifBlank { id },
    ownerId = ownerId,
    fullName = displayName,
    email = email,
    mobileNumber = mobileNumber,
    role = role,
    designation = designation,
    assignedClass = assignedClass,
    assignedSection = assignedSection,
    busRouteNo = assignedBusRoutes.firstOrNull().orEmpty(),
    linkedAuthUid = authUid,
    active = isAccountActive
)
