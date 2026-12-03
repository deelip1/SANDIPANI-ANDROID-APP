package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.TeacherEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TeacherDao {

    @Query("SELECT * FROM teachers ORDER BY full_name ASC")
    fun observeAllTeachers(): Flow<List<TeacherEntity>>

    @Query("SELECT * FROM teachers WHERE status = 'ACTIVE' ORDER BY full_name ASC")
    fun observeActiveTeachers(): Flow<List<TeacherEntity>>

    @Query(
        "SELECT * FROM teachers WHERE assigned_class = :className " +
            "AND (:section = '' OR assigned_section = :section) ORDER BY full_name ASC"
    )
    fun observeTeachersByClass(className: String, section: String = ""): Flow<List<TeacherEntity>>

    @Query(
        "SELECT * FROM teachers WHERE full_name LIKE '%' || :query || '%' " +
            "OR employee_code LIKE '%' || :query || '%' " +
            "OR mobile_number LIKE '%' || :query || '%' " +
            "ORDER BY full_name ASC"
    )
    fun searchTeachers(query: String): Flow<List<TeacherEntity>>

    @Query("SELECT * FROM teachers WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC")
    fun observePendingSyncTeachers(): Flow<List<TeacherEntity>>

    @Query("SELECT COUNT(*) FROM teachers WHERE sync_pending = 1")
    fun observePendingSyncTeacherCount(): Flow<Int>

    @Query("SELECT * FROM teachers WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC")
    suspend fun getPendingSyncTeachersOnce(): List<TeacherEntity>

    @Query("SELECT id FROM teachers WHERE sync_pending = 1")
    suspend fun getPendingSyncTeacherIds(): List<String>

    @Query("SELECT * FROM teachers WHERE id = :teacherId LIMIT 1")
    suspend fun getTeacherById(teacherId: String): TeacherEntity?

    @Query("SELECT * FROM teachers WHERE employee_code = :employeeCode LIMIT 1")
    suspend fun getTeacherByEmployeeCode(employeeCode: String): TeacherEntity?

    @Query("SELECT COUNT(*) FROM teachers")
    suspend fun countTeachers(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeacher(teacher: TeacherEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeachers(teachers: List<TeacherEntity>)

    @Update
    suspend fun updateTeacher(teacher: TeacherEntity)

    @Query("UPDATE teachers SET sync_pending = 0, last_synced_at_millis = :syncedAtMillis WHERE id = :teacherId")
    suspend fun markTeacherSynced(teacherId: String, syncedAtMillis: Long = System.currentTimeMillis())

    @Query("DELETE FROM teachers WHERE id = :teacherId")
    suspend fun deleteTeacherById(teacherId: String)

    @Query("DELETE FROM teachers WHERE sync_pending = 0")
    suspend fun clearSyncedTeachers()
}
