package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entities.SubjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectDao {

    @Query("SELECT * FROM subjects ORDER BY class_name ASC, subject_name ASC")
    fun observeAllSubjects(): Flow<List<SubjectEntity>>

    @Query(
        "SELECT * FROM subjects WHERE class_name = :className AND is_active = 1 " +
            "ORDER BY subject_name ASC"
    )
    fun observeActiveSubjectsForClass(className: String): Flow<List<SubjectEntity>>

    @Query(
        "SELECT * FROM subjects WHERE academic_session = :academicSession AND class_name = :className " +
            "ORDER BY subject_name ASC"
    )
    fun observeSubjectsForSessionAndClass(academicSession: String, className: String): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects WHERE assigned_teacher_id = :teacherId ORDER BY class_name ASC, subject_name ASC")
    fun observeSubjectsByTeacher(teacherId: String): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC")
    fun observePendingSyncSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT COUNT(*) FROM subjects WHERE sync_pending = 1")
    fun observePendingSyncSubjectCount(): Flow<Int>

    @Query("SELECT * FROM subjects WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC")
    suspend fun getPendingSyncSubjectsOnce(): List<SubjectEntity>

    @Query("SELECT * FROM subjects ORDER BY class_name ASC, subject_name ASC")
    suspend fun getAllSubjectsOnce(): List<SubjectEntity>

    @Query("SELECT id FROM subjects WHERE sync_pending = 1")
    suspend fun getPendingSyncSubjectIds(): List<String>

    @Query("SELECT * FROM subjects WHERE id = :subjectId LIMIT 1")
    suspend fun getSubjectById(subjectId: String): SubjectEntity?

    @Query("SELECT COUNT(*) FROM subjects")
    suspend fun countSubjects(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubject(subject: SubjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubjects(subjects: List<SubjectEntity>)

    @Update
    suspend fun updateSubject(subject: SubjectEntity)

    @Query("UPDATE subjects SET is_active = :isActive, sync_pending = :syncPending WHERE id = :subjectId")
    suspend fun setSubjectActive(subjectId: String, isActive: Boolean, syncPending: Boolean = true)

    @Query(
        "UPDATE subjects SET assigned_teacher_id = :teacherId, assigned_teacher_name = :teacherName, " +
            "sync_pending = :syncPending WHERE id = :subjectId"
    )
    suspend fun assignTeacherToSubject(
        subjectId: String,
        teacherId: String,
        teacherName: String,
        syncPending: Boolean = true
    )

    @Query("UPDATE subjects SET sync_pending = 0, last_synced_at_millis = :syncedAtMillis WHERE id = :subjectId")
    suspend fun markSubjectSynced(subjectId: String, syncedAtMillis: Long = System.currentTimeMillis())

    @Query("UPDATE subjects SET sync_pending = 0, last_synced_at_millis = :syncedAtMillis WHERE sync_pending = 1")
    suspend fun markAllSubjectsSynced(syncedAtMillis: Long = System.currentTimeMillis())

    @Query("DELETE FROM subjects WHERE id = :subjectId")
    suspend fun deleteSubjectById(subjectId: String)

    @Query("DELETE FROM subjects WHERE sync_pending = 0")
    suspend fun clearSyncedSubjects()
}
