package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entities.LocalAuthState
import com.example.data.local.entities.UserEntity
import kotlinx.coroutines.flow.Flow

/**
 * Room Data Access Object for the `users` table managing cached school staff profiles
 * and local authentication states.
 */
@Dao
interface UserDao {

    @Query("SELECT * FROM users ORDER BY display_name ASC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE is_active_session = 1 ORDER BY last_login_at_millis DESC LIMIT 1")
    fun observeActiveSessionUser(): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    fun observeUserById(userId: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE auth_uid = :authUid LIMIT 1")
    fun observeUserByAuthUid(authUid: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE role = :role ORDER BY display_name ASC")
    fun observeUsersByRole(role: String): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE account_status = :accountStatus ORDER BY display_name ASC")
    fun observeUsersByAccountStatus(accountStatus: String): Flow<List<UserEntity>>

    @Query(
        "SELECT * FROM users WHERE display_name LIKE '%' || :query || '%' " +
            "OR staff_unique_id LIKE '%' || :query || '%' " +
            "OR email LIKE '%' || :query || '%' " +
            "OR mobile_number LIKE '%' || :query || '%' " +
            "ORDER BY display_name ASC"
    )
    fun searchUsers(query: String): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC")
    fun observePendingSyncUsers(): Flow<List<UserEntity>>

    @Query("SELECT COUNT(*) FROM users WHERE sync_pending = 1")
    fun observePendingSyncUserCount(): Flow<Int>

    @Query("SELECT * FROM users WHERE is_active_session = 1 ORDER BY last_login_at_millis DESC LIMIT 1")
    suspend fun getActiveSessionUserOnce(): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE auth_uid = :authUid LIMIT 1")
    suspend fun getUserByAuthUid(authUid: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE UPPER(staff_unique_id) = UPPER(:staffUniqueId) LIMIT 1")
    suspend fun getUserByStaffUniqueId(staffUniqueId: String): UserEntity?

    @Query("SELECT id FROM users WHERE sync_pending = 1")
    suspend fun getPendingSyncUserIds(): List<String>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun countUsers(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsers(users: List<UserEntity>)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("UPDATE users SET is_active_session = 0, auth_state = 'SIGNED_OUT' WHERE is_active_session = 1")
    suspend fun clearActiveSessions()

    @Query(
        "UPDATE users SET is_active_session = 1, auth_state = :authState, " +
            "account_status = :accountStatus, last_login_at_millis = :loginAtMillis WHERE id = :userId"
    )
    suspend fun markUserAuthenticated(
        userId: String,
        authState: String = LocalAuthState.AUTHENTICATED.name,
        accountStatus: String,
        loginAtMillis: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE users SET auth_state = :authState, account_status = :accountStatus, " +
            "is_account_active = :isAccountActive WHERE id = :userId"
    )
    suspend fun updateUserAuthAndAccountStatus(
        userId: String,
        authState: String,
        accountStatus: String,
        isAccountActive: Boolean
    )

    @Query("UPDATE users SET sync_pending = 0, last_synced_at_millis = :syncedAtMillis WHERE id = :userId")
    suspend fun markUserSynced(userId: String, syncedAtMillis: Long = System.currentTimeMillis())

    @Query("DELETE FROM users WHERE id = :userId")
    suspend fun deleteUserById(userId: String)

    @Query("DELETE FROM users WHERE sync_pending = 0 AND is_active_session = 0")
    suspend fun clearInactiveSyncedUsers()

    /**
     * Atomically clears any previous active session and persists the newly authenticated
     * user profile as the single active session in Room.
     */
    @Transaction
    suspend fun setActiveAuthenticatedUser(
        user: UserEntity,
        loginAtMillis: Long = System.currentTimeMillis()
    ) {
        clearActiveSessions()
        upsertUser(
            user.copy(
                isActiveSession = true,
                lastLoginAtMillis = loginAtMillis,
                lastSyncedAtMillis = loginAtMillis
            )
        )
    }
}
