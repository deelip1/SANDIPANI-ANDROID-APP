package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.dao.UserDao
import com.example.data.local.entities.LocalAuthState
import com.example.data.local.entities.UserEntity
import com.example.data.local.entities.toStaffProfile
import com.example.data.local.entities.toUserEntity
import com.example.data.model.AccountStatus
import com.example.data.model.RegisteredUser
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRole
import com.example.data.model.TeacherRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Repository abstracting Room [UserDao] access for school staff profiles and local
 * authentication session state. Keeps DAOs isolated from UI/ViewModel layers.
 */
class UserLocalRepository(
    private val userDao: UserDao
) {
    constructor(database: AppDatabase) : this(database.userDao())

    constructor(context: Context) : this(AppDatabase.getInstance(context))

    val activeSessionUser: Flow<UserEntity?> = userDao.observeActiveSessionUser()

    val allUsers: Flow<List<UserEntity>> = userDao.observeAllUsers()

    val allStaffProfiles: Flow<List<StaffProfile>> =
        userDao.observeAllUsers().map { list -> list.map { it.toStaffProfile() } }

    val pendingSyncUserCount: Flow<Int> = userDao.observePendingSyncUserCount()

    fun observeUserByAuthUid(authUid: String): Flow<UserEntity?> =
        userDao.observeUserByAuthUid(authUid)

    fun observeUsersByRole(role: StaffRole): Flow<List<UserEntity>> =
        userDao.observeUsersByRole(role.name)

    fun observeUsersByAccountStatus(status: AccountStatus): Flow<List<UserEntity>> =
        userDao.observeUsersByAccountStatus(status.name)

    fun searchUsers(query: String): Flow<List<UserEntity>> =
        userDao.searchUsers(query.trim())

    suspend fun getActiveSessionUserOnce(): UserEntity? = withContext(Dispatchers.IO) {
        userDao.getActiveSessionUserOnce()
    }

    suspend fun getCachedApprovedRegistration(authUid: String): TeacherRegistration? = withContext(Dispatchers.IO) {
        val cleanUid = authUid.trim()
        if (cleanUid.isBlank()) return@withContext null
        val matched = userDao.getUserByAuthUid(cleanUid)
            ?: userDao.getActiveSessionUserOnce()?.takeIf { it.authUid.equals(cleanUid, ignoreCase = false) }
            ?: return@withContext null
        if (matched.accountStatusEnum != AccountStatus.APPROVED || !matched.isAccountActive) return@withContext null
        if (matched.ownerId.isBlank()) return@withContext null
        TeacherRegistration(
            id = matched.id,
            authUid = matched.authUid,
            ownerId = matched.ownerId,
            fullName = matched.displayName,
            email = matched.email,
            mobileNumber = matched.mobileNumber,
            designation = matched.designation,
            employeeId = matched.employeeId.ifBlank { matched.staffUniqueId },
            role = matched.role,
            assignedClasses = matched.assignedClasses,
            assignedSections = matched.assignedSections,
            assignedSubjects = matched.assignedSubjects,
            classTeacherClass = matched.classTeacherClass,
            classTeacherSection = matched.classTeacherSection,
            canMarkAttendance = matched.canMarkAttendance,
            canAccessStudents = matched.canAccessStudents,
            accountStatus = matched.accountStatus
        )
    }

    suspend fun findUserByIdentifier(identifier: String): UserEntity? = withContext(Dispatchers.IO) {
        val clean = identifier.trim()
        if (clean.isBlank()) return@withContext null
        if (clean.contains("@")) {
            userDao.getUserByEmail(clean)
        } else {
            userDao.getUserByStaffUniqueId(clean)
                ?: userDao.getUserById(clean)
                ?: userDao.getUserByAuthUid(clean)
        }
    }

    /**
     * Atomically records the active signed-in staff profile and authentication state in Room.
     */
    suspend fun recordAuthenticatedStaffSession(
        profile: StaffProfile,
        authState: LocalAuthState = LocalAuthState.fromAccountStatus(profile.resolvedAccountStatus, isSignedIn = true),
        authProvider: String = "GOOGLE"
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entity = profile.toUserEntity(
            authState = authState,
            authProvider = authProvider,
            isActiveSession = true,
            lastLoginAtMillis = now,
            syncPending = false,
            syncedAtMillis = now
        )
        userDao.setActiveAuthenticatedUser(entity, loginAtMillis = now)
    }

    /**
     * Atomically records an active registered-user credential session in Room.
     */
    suspend fun recordAuthenticatedRegisteredSession(
        registeredUser: RegisteredUser,
        authUid: String = registeredUser.linkedAuthUid
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val status = if (registeredUser.active) LocalAuthState.AUTHENTICATED else LocalAuthState.INACTIVE
        val entity = registeredUser.toUserEntity(
            authState = status,
            authProvider = if (authUid.isNotBlank()) "GOOGLE_AND_CREDENTIALS" else "CREDENTIALS",
            isActiveSession = true,
            lastLoginAtMillis = now,
            syncPending = false,
            syncedAtMillis = now
        ).copy(authUid = authUid.ifBlank { registeredUser.linkedAuthUid })
        userDao.setActiveAuthenticatedUser(entity, loginAtMillis = now)
    }

    /**
     * Clears any active local session flag and sets the user's local auth state to [LocalAuthState.SIGNED_OUT].
     */
    suspend fun recordSignOut() = withContext(Dispatchers.IO) {
        userDao.clearActiveSessions()
    }

    suspend fun updateAuthAndAccountStatus(
        userId: String,
        authState: LocalAuthState,
        accountStatus: AccountStatus,
        isAccountActive: Boolean = accountStatus == AccountStatus.APPROVED
    ) = withContext(Dispatchers.IO) {
        userDao.updateUserAuthAndAccountStatus(
            userId = userId,
            authState = authState.name,
            accountStatus = accountStatus.name,
            isAccountActive = isAccountActive
        )
    }

    suspend fun upsertStaffProfileLocally(
        profile: StaffProfile,
        syncPending: Boolean = true
    ) = withContext(Dispatchers.IO) {
        val existing = userDao.getUserById(profile.id.ifBlank { profile.userId })
        val entity = profile.toUserEntity(
            authState = existing?.authStateEnum ?: LocalAuthState.SIGNED_OUT,
            authProvider = existing?.authProvider ?: "GOOGLE",
            isActiveSession = existing?.isActiveSession ?: false,
            lastLoginAtMillis = existing?.lastLoginAtMillis ?: 0L,
            syncPending = syncPending,
            syncedAtMillis = System.currentTimeMillis()
        )
        userDao.upsertUser(entity)
    }

    /**
     * Mirrors cloud `/staff_profiles` records into Room while preserving any active local
     * session state and pending local edits.
     */
    suspend fun syncStaffProfilesFromCloud(profiles: List<StaffProfile>) = withContext(Dispatchers.IO) {
        if (profiles.isEmpty()) return@withContext
        val pendingIds = userDao.getPendingSyncUserIds().toSet()
        val activeSession = userDao.getActiveSessionUserOnce()
        val now = System.currentTimeMillis()
        val entities = profiles
            .filter { p ->
                val cid = p.id.ifBlank { p.userId.ifBlank { p.resolvedUniqueId } }
                cid !in pendingIds
            }
            .map { profile ->
                val cid = profile.id.ifBlank { profile.userId.ifBlank { profile.resolvedUniqueId } }
                val isCurrentActive = activeSession != null &&
                    (activeSession.id == cid || (profile.userId.isNotBlank() && activeSession.authUid == profile.userId))
                profile.toUserEntity(
                    authState = if (isCurrentActive) {
                        LocalAuthState.fromAccountStatus(profile.resolvedAccountStatus, isSignedIn = true)
                    } else {
                        LocalAuthState.SIGNED_OUT
                    },
                    authProvider = if (isCurrentActive) activeSession?.authProvider ?: "GOOGLE" else "GOOGLE",
                    isActiveSession = isCurrentActive,
                    lastLoginAtMillis = if (isCurrentActive) activeSession?.lastLoginAtMillis ?: now else 0L,
                    syncPending = false,
                    syncedAtMillis = now
                )
            }
        if (entities.isNotEmpty()) {
            userDao.upsertUsers(entities)
        }
    }

    /**
     * Mirrors cloud `/registered_users` account metadata into Room (excluding password hashes/salts)
     * while preserving active session flags and pending local edits.
     */
    suspend fun syncRegisteredUsersFromCloud(users: List<RegisteredUser>) = withContext(Dispatchers.IO) {
        if (users.isEmpty()) return@withContext
        val pendingIds = userDao.getPendingSyncUserIds().toSet()
        val activeSession = userDao.getActiveSessionUserOnce()
        val now = System.currentTimeMillis()
        val entities = users
            .filter { u ->
                val cid = u.id.ifBlank { u.userId.ifBlank { u.linkedAuthUid } }
                cid !in pendingIds
            }
            .map { reg ->
                val cid = reg.id.ifBlank { reg.userId.ifBlank { reg.linkedAuthUid } }
                val isCurrentActive = activeSession != null &&
                    (activeSession.id == cid || activeSession.staffUniqueId.equals(reg.userId, ignoreCase = true))
                reg.toUserEntity(
                    authState = if (isCurrentActive) {
                        if (reg.active) LocalAuthState.AUTHENTICATED else LocalAuthState.INACTIVE
                    } else {
                        LocalAuthState.SIGNED_OUT
                    },
                    isActiveSession = isCurrentActive,
                    lastLoginAtMillis = if (isCurrentActive) activeSession?.lastLoginAtMillis ?: now else 0L,
                    syncPending = false,
                    syncedAtMillis = now
                )
            }
        if (entities.isNotEmpty()) {
            userDao.upsertUsers(entities)
        }
    }

    suspend fun deleteUserLocally(userId: String) = withContext(Dispatchers.IO) {
        userDao.deleteUserById(userId)
    }
}
