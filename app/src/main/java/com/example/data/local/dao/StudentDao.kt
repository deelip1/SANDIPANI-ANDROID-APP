package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.StudentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StudentDao {

    @Query("SELECT * FROM students ORDER BY class_name ASC, section ASC, roll_no ASC, name ASC")
    fun observeAllStudents(): Flow<List<StudentEntity>>

    @Query(
        "SELECT * FROM students WHERE class_name = :className AND (:section = '' OR section = :section) " +
            "ORDER BY roll_no ASC, name ASC"
    )
    fun observeStudentsByClass(className: String, section: String = ""): Flow<List<StudentEntity>>

    @Query(
        "SELECT * FROM students WHERE class_name IN (:classNames) " +
            "ORDER BY class_name ASC, section ASC, roll_no ASC, name ASC"
    )
    fun observeStudentsByClasses(classNames: List<String>): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE id = :studentId LIMIT 1")
    fun observeStudentById(studentId: String): Flow<StudentEntity?>

    @Query(
        "SELECT * FROM students WHERE name LIKE '%' || :query || '%' " +
            "OR roll_no LIKE '%' || :query || '%' " +
            "OR class_name LIKE '%' || :query || '%' " +
            "OR scholar_no LIKE '%' || :query || '%' " +
            "OR mobile_number LIKE '%' || :query || '%' " +
            "OR alternate_mobile LIKE '%' || :query || '%' " +
            "OR email LIKE '%' || :query || '%' " +
            "OR father_name LIKE '%' || :query || '%' " +
            "OR village_name LIKE '%' || :query || '%' " +
            "OR address LIKE '%' || :query || '%' " +
            "ORDER BY class_name ASC, section ASC, roll_no ASC, name ASC"
    )
    fun searchStudents(query: String): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC")
    fun observePendingSyncStudents(): Flow<List<StudentEntity>>

    @Query("SELECT COUNT(*) FROM students WHERE sync_pending = 1")
    fun observePendingSyncStudentCount(): Flow<Int>

    @Query("SELECT * FROM students WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC")
    suspend fun getPendingSyncStudentsOnce(): List<StudentEntity>

    @Query("SELECT id FROM students WHERE sync_pending = 1")
    suspend fun getPendingSyncStudentIds(): List<String>

    @Query("SELECT * FROM students WHERE id = :studentId LIMIT 1")
    suspend fun getStudentById(studentId: String): StudentEntity?

    @Query("SELECT COUNT(*) FROM students")
    suspend fun countStudents(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudent(student: StudentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudents(students: List<StudentEntity>)

    @Update
    suspend fun updateStudent(student: StudentEntity)

    @Query("UPDATE students SET sync_pending = 0, last_synced_at_millis = :syncedAtMillis WHERE id = :studentId")
    suspend fun markStudentSynced(studentId: String, syncedAtMillis: Long = System.currentTimeMillis())

    @Query("DELETE FROM students WHERE id = :studentId")
    suspend fun deleteStudentById(studentId: String)

    @Query("DELETE FROM students WHERE sync_pending = 0")
    suspend fun clearSyncedStudents()
}
