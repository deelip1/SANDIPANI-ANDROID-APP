package com.example.`data`.local.dao

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.example.`data`.local.entities.SubjectEntity
import javax.`annotation`.processing.Generated
import kotlin.Boolean
import kotlin.Double
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class SubjectDao_Impl(
  __db: RoomDatabase,
) : SubjectDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfSubjectEntity: EntityInsertAdapter<SubjectEntity>

  private val __updateAdapterOfSubjectEntity: EntityDeleteOrUpdateAdapter<SubjectEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfSubjectEntity = object : EntityInsertAdapter<SubjectEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `subjects` (`id`,`owner_id`,`academic_session`,`class_name`,`subject_name`,`hindi_name`,`is_active`,`default_max_marks`,`default_passing_marks`,`competency_enabled`,`assigned_teacher_id`,`assigned_teacher_name`,`sync_pending`,`last_synced_at_millis`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: SubjectEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.ownerId)
        statement.bindText(3, entity.academicSession)
        statement.bindText(4, entity.className)
        statement.bindText(5, entity.subjectName)
        statement.bindText(6, entity.hindiName)
        val _tmp: Int = if (entity.isActive) 1 else 0
        statement.bindLong(7, _tmp.toLong())
        statement.bindDouble(8, entity.defaultMaxMarks)
        statement.bindDouble(9, entity.defaultPassingMarks)
        val _tmp_1: Int = if (entity.competencyEnabled) 1 else 0
        statement.bindLong(10, _tmp_1.toLong())
        statement.bindText(11, entity.assignedTeacherId)
        statement.bindText(12, entity.assignedTeacherName)
        val _tmp_2: Int = if (entity.syncPending) 1 else 0
        statement.bindLong(13, _tmp_2.toLong())
        statement.bindLong(14, entity.lastSyncedAtMillis)
      }
    }
    this.__updateAdapterOfSubjectEntity = object : EntityDeleteOrUpdateAdapter<SubjectEntity>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `subjects` SET `id` = ?,`owner_id` = ?,`academic_session` = ?,`class_name` = ?,`subject_name` = ?,`hindi_name` = ?,`is_active` = ?,`default_max_marks` = ?,`default_passing_marks` = ?,`competency_enabled` = ?,`assigned_teacher_id` = ?,`assigned_teacher_name` = ?,`sync_pending` = ?,`last_synced_at_millis` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: SubjectEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.ownerId)
        statement.bindText(3, entity.academicSession)
        statement.bindText(4, entity.className)
        statement.bindText(5, entity.subjectName)
        statement.bindText(6, entity.hindiName)
        val _tmp: Int = if (entity.isActive) 1 else 0
        statement.bindLong(7, _tmp.toLong())
        statement.bindDouble(8, entity.defaultMaxMarks)
        statement.bindDouble(9, entity.defaultPassingMarks)
        val _tmp_1: Int = if (entity.competencyEnabled) 1 else 0
        statement.bindLong(10, _tmp_1.toLong())
        statement.bindText(11, entity.assignedTeacherId)
        statement.bindText(12, entity.assignedTeacherName)
        val _tmp_2: Int = if (entity.syncPending) 1 else 0
        statement.bindLong(13, _tmp_2.toLong())
        statement.bindLong(14, entity.lastSyncedAtMillis)
        statement.bindText(15, entity.id)
      }
    }
  }

  public override suspend fun upsertSubject(subject: SubjectEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfSubjectEntity.insert(_connection, subject)
  }

  public override suspend fun upsertSubjects(subjects: List<SubjectEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfSubjectEntity.insert(_connection, subjects)
  }

  public override suspend fun updateSubject(subject: SubjectEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __updateAdapterOfSubjectEntity.handle(_connection, subject)
  }

  public override fun observeAllSubjects(): Flow<List<SubjectEntity>> {
    val _sql: String = "SELECT * FROM subjects ORDER BY class_name ASC, subject_name ASC"
    return createFlow(__db, false, arrayOf("subjects")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSubjectName: Int = getColumnIndexOrThrow(_stmt, "subject_name")
        val _columnIndexOfHindiName: Int = getColumnIndexOrThrow(_stmt, "hindi_name")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "is_active")
        val _columnIndexOfDefaultMaxMarks: Int = getColumnIndexOrThrow(_stmt, "default_max_marks")
        val _columnIndexOfDefaultPassingMarks: Int = getColumnIndexOrThrow(_stmt,
            "default_passing_marks")
        val _columnIndexOfCompetencyEnabled: Int = getColumnIndexOrThrow(_stmt,
            "competency_enabled")
        val _columnIndexOfAssignedTeacherId: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_id")
        val _columnIndexOfAssignedTeacherName: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<SubjectEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SubjectEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSubjectName: String
          _tmpSubjectName = _stmt.getText(_columnIndexOfSubjectName)
          val _tmpHindiName: String
          _tmpHindiName = _stmt.getText(_columnIndexOfHindiName)
          val _tmpIsActive: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp != 0
          val _tmpDefaultMaxMarks: Double
          _tmpDefaultMaxMarks = _stmt.getDouble(_columnIndexOfDefaultMaxMarks)
          val _tmpDefaultPassingMarks: Double
          _tmpDefaultPassingMarks = _stmt.getDouble(_columnIndexOfDefaultPassingMarks)
          val _tmpCompetencyEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfCompetencyEnabled).toInt()
          _tmpCompetencyEnabled = _tmp_1 != 0
          val _tmpAssignedTeacherId: String
          _tmpAssignedTeacherId = _stmt.getText(_columnIndexOfAssignedTeacherId)
          val _tmpAssignedTeacherName: String
          _tmpAssignedTeacherName = _stmt.getText(_columnIndexOfAssignedTeacherName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              SubjectEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpClassName,_tmpSubjectName,_tmpHindiName,_tmpIsActive,_tmpDefaultMaxMarks,_tmpDefaultPassingMarks,_tmpCompetencyEnabled,_tmpAssignedTeacherId,_tmpAssignedTeacherName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeActiveSubjectsForClass(className: String): Flow<List<SubjectEntity>> {
    val _sql: String =
        "SELECT * FROM subjects WHERE class_name = ? AND is_active = 1 ORDER BY subject_name ASC"
    return createFlow(__db, false, arrayOf("subjects")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, className)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSubjectName: Int = getColumnIndexOrThrow(_stmt, "subject_name")
        val _columnIndexOfHindiName: Int = getColumnIndexOrThrow(_stmt, "hindi_name")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "is_active")
        val _columnIndexOfDefaultMaxMarks: Int = getColumnIndexOrThrow(_stmt, "default_max_marks")
        val _columnIndexOfDefaultPassingMarks: Int = getColumnIndexOrThrow(_stmt,
            "default_passing_marks")
        val _columnIndexOfCompetencyEnabled: Int = getColumnIndexOrThrow(_stmt,
            "competency_enabled")
        val _columnIndexOfAssignedTeacherId: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_id")
        val _columnIndexOfAssignedTeacherName: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<SubjectEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SubjectEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSubjectName: String
          _tmpSubjectName = _stmt.getText(_columnIndexOfSubjectName)
          val _tmpHindiName: String
          _tmpHindiName = _stmt.getText(_columnIndexOfHindiName)
          val _tmpIsActive: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp != 0
          val _tmpDefaultMaxMarks: Double
          _tmpDefaultMaxMarks = _stmt.getDouble(_columnIndexOfDefaultMaxMarks)
          val _tmpDefaultPassingMarks: Double
          _tmpDefaultPassingMarks = _stmt.getDouble(_columnIndexOfDefaultPassingMarks)
          val _tmpCompetencyEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfCompetencyEnabled).toInt()
          _tmpCompetencyEnabled = _tmp_1 != 0
          val _tmpAssignedTeacherId: String
          _tmpAssignedTeacherId = _stmt.getText(_columnIndexOfAssignedTeacherId)
          val _tmpAssignedTeacherName: String
          _tmpAssignedTeacherName = _stmt.getText(_columnIndexOfAssignedTeacherName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              SubjectEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpClassName,_tmpSubjectName,_tmpHindiName,_tmpIsActive,_tmpDefaultMaxMarks,_tmpDefaultPassingMarks,_tmpCompetencyEnabled,_tmpAssignedTeacherId,_tmpAssignedTeacherName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeSubjectsForSessionAndClass(academicSession: String, className: String):
      Flow<List<SubjectEntity>> {
    val _sql: String =
        "SELECT * FROM subjects WHERE academic_session = ? AND class_name = ? ORDER BY subject_name ASC"
    return createFlow(__db, false, arrayOf("subjects")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, academicSession)
        _argIndex = 2
        _stmt.bindText(_argIndex, className)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSubjectName: Int = getColumnIndexOrThrow(_stmt, "subject_name")
        val _columnIndexOfHindiName: Int = getColumnIndexOrThrow(_stmt, "hindi_name")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "is_active")
        val _columnIndexOfDefaultMaxMarks: Int = getColumnIndexOrThrow(_stmt, "default_max_marks")
        val _columnIndexOfDefaultPassingMarks: Int = getColumnIndexOrThrow(_stmt,
            "default_passing_marks")
        val _columnIndexOfCompetencyEnabled: Int = getColumnIndexOrThrow(_stmt,
            "competency_enabled")
        val _columnIndexOfAssignedTeacherId: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_id")
        val _columnIndexOfAssignedTeacherName: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<SubjectEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SubjectEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSubjectName: String
          _tmpSubjectName = _stmt.getText(_columnIndexOfSubjectName)
          val _tmpHindiName: String
          _tmpHindiName = _stmt.getText(_columnIndexOfHindiName)
          val _tmpIsActive: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp != 0
          val _tmpDefaultMaxMarks: Double
          _tmpDefaultMaxMarks = _stmt.getDouble(_columnIndexOfDefaultMaxMarks)
          val _tmpDefaultPassingMarks: Double
          _tmpDefaultPassingMarks = _stmt.getDouble(_columnIndexOfDefaultPassingMarks)
          val _tmpCompetencyEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfCompetencyEnabled).toInt()
          _tmpCompetencyEnabled = _tmp_1 != 0
          val _tmpAssignedTeacherId: String
          _tmpAssignedTeacherId = _stmt.getText(_columnIndexOfAssignedTeacherId)
          val _tmpAssignedTeacherName: String
          _tmpAssignedTeacherName = _stmt.getText(_columnIndexOfAssignedTeacherName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              SubjectEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpClassName,_tmpSubjectName,_tmpHindiName,_tmpIsActive,_tmpDefaultMaxMarks,_tmpDefaultPassingMarks,_tmpCompetencyEnabled,_tmpAssignedTeacherId,_tmpAssignedTeacherName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeSubjectsByTeacher(teacherId: String): Flow<List<SubjectEntity>> {
    val _sql: String =
        "SELECT * FROM subjects WHERE assigned_teacher_id = ? ORDER BY class_name ASC, subject_name ASC"
    return createFlow(__db, false, arrayOf("subjects")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, teacherId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSubjectName: Int = getColumnIndexOrThrow(_stmt, "subject_name")
        val _columnIndexOfHindiName: Int = getColumnIndexOrThrow(_stmt, "hindi_name")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "is_active")
        val _columnIndexOfDefaultMaxMarks: Int = getColumnIndexOrThrow(_stmt, "default_max_marks")
        val _columnIndexOfDefaultPassingMarks: Int = getColumnIndexOrThrow(_stmt,
            "default_passing_marks")
        val _columnIndexOfCompetencyEnabled: Int = getColumnIndexOrThrow(_stmt,
            "competency_enabled")
        val _columnIndexOfAssignedTeacherId: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_id")
        val _columnIndexOfAssignedTeacherName: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<SubjectEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SubjectEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSubjectName: String
          _tmpSubjectName = _stmt.getText(_columnIndexOfSubjectName)
          val _tmpHindiName: String
          _tmpHindiName = _stmt.getText(_columnIndexOfHindiName)
          val _tmpIsActive: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp != 0
          val _tmpDefaultMaxMarks: Double
          _tmpDefaultMaxMarks = _stmt.getDouble(_columnIndexOfDefaultMaxMarks)
          val _tmpDefaultPassingMarks: Double
          _tmpDefaultPassingMarks = _stmt.getDouble(_columnIndexOfDefaultPassingMarks)
          val _tmpCompetencyEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfCompetencyEnabled).toInt()
          _tmpCompetencyEnabled = _tmp_1 != 0
          val _tmpAssignedTeacherId: String
          _tmpAssignedTeacherId = _stmt.getText(_columnIndexOfAssignedTeacherId)
          val _tmpAssignedTeacherName: String
          _tmpAssignedTeacherName = _stmt.getText(_columnIndexOfAssignedTeacherName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              SubjectEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpClassName,_tmpSubjectName,_tmpHindiName,_tmpIsActive,_tmpDefaultMaxMarks,_tmpDefaultPassingMarks,_tmpCompetencyEnabled,_tmpAssignedTeacherId,_tmpAssignedTeacherName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observePendingSyncSubjects(): Flow<List<SubjectEntity>> {
    val _sql: String =
        "SELECT * FROM subjects WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC"
    return createFlow(__db, false, arrayOf("subjects")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSubjectName: Int = getColumnIndexOrThrow(_stmt, "subject_name")
        val _columnIndexOfHindiName: Int = getColumnIndexOrThrow(_stmt, "hindi_name")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "is_active")
        val _columnIndexOfDefaultMaxMarks: Int = getColumnIndexOrThrow(_stmt, "default_max_marks")
        val _columnIndexOfDefaultPassingMarks: Int = getColumnIndexOrThrow(_stmt,
            "default_passing_marks")
        val _columnIndexOfCompetencyEnabled: Int = getColumnIndexOrThrow(_stmt,
            "competency_enabled")
        val _columnIndexOfAssignedTeacherId: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_id")
        val _columnIndexOfAssignedTeacherName: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<SubjectEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SubjectEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSubjectName: String
          _tmpSubjectName = _stmt.getText(_columnIndexOfSubjectName)
          val _tmpHindiName: String
          _tmpHindiName = _stmt.getText(_columnIndexOfHindiName)
          val _tmpIsActive: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp != 0
          val _tmpDefaultMaxMarks: Double
          _tmpDefaultMaxMarks = _stmt.getDouble(_columnIndexOfDefaultMaxMarks)
          val _tmpDefaultPassingMarks: Double
          _tmpDefaultPassingMarks = _stmt.getDouble(_columnIndexOfDefaultPassingMarks)
          val _tmpCompetencyEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfCompetencyEnabled).toInt()
          _tmpCompetencyEnabled = _tmp_1 != 0
          val _tmpAssignedTeacherId: String
          _tmpAssignedTeacherId = _stmt.getText(_columnIndexOfAssignedTeacherId)
          val _tmpAssignedTeacherName: String
          _tmpAssignedTeacherName = _stmt.getText(_columnIndexOfAssignedTeacherName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              SubjectEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpClassName,_tmpSubjectName,_tmpHindiName,_tmpIsActive,_tmpDefaultMaxMarks,_tmpDefaultPassingMarks,_tmpCompetencyEnabled,_tmpAssignedTeacherId,_tmpAssignedTeacherName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observePendingSyncSubjectCount(): Flow<Int> {
    val _sql: String = "SELECT COUNT(*) FROM subjects WHERE sync_pending = 1"
    return createFlow(__db, false, arrayOf("subjects")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getPendingSyncSubjectsOnce(): List<SubjectEntity> {
    val _sql: String =
        "SELECT * FROM subjects WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSubjectName: Int = getColumnIndexOrThrow(_stmt, "subject_name")
        val _columnIndexOfHindiName: Int = getColumnIndexOrThrow(_stmt, "hindi_name")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "is_active")
        val _columnIndexOfDefaultMaxMarks: Int = getColumnIndexOrThrow(_stmt, "default_max_marks")
        val _columnIndexOfDefaultPassingMarks: Int = getColumnIndexOrThrow(_stmt,
            "default_passing_marks")
        val _columnIndexOfCompetencyEnabled: Int = getColumnIndexOrThrow(_stmt,
            "competency_enabled")
        val _columnIndexOfAssignedTeacherId: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_id")
        val _columnIndexOfAssignedTeacherName: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<SubjectEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SubjectEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSubjectName: String
          _tmpSubjectName = _stmt.getText(_columnIndexOfSubjectName)
          val _tmpHindiName: String
          _tmpHindiName = _stmt.getText(_columnIndexOfHindiName)
          val _tmpIsActive: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp != 0
          val _tmpDefaultMaxMarks: Double
          _tmpDefaultMaxMarks = _stmt.getDouble(_columnIndexOfDefaultMaxMarks)
          val _tmpDefaultPassingMarks: Double
          _tmpDefaultPassingMarks = _stmt.getDouble(_columnIndexOfDefaultPassingMarks)
          val _tmpCompetencyEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfCompetencyEnabled).toInt()
          _tmpCompetencyEnabled = _tmp_1 != 0
          val _tmpAssignedTeacherId: String
          _tmpAssignedTeacherId = _stmt.getText(_columnIndexOfAssignedTeacherId)
          val _tmpAssignedTeacherName: String
          _tmpAssignedTeacherName = _stmt.getText(_columnIndexOfAssignedTeacherName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              SubjectEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpClassName,_tmpSubjectName,_tmpHindiName,_tmpIsActive,_tmpDefaultMaxMarks,_tmpDefaultPassingMarks,_tmpCompetencyEnabled,_tmpAssignedTeacherId,_tmpAssignedTeacherName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllSubjectsOnce(): List<SubjectEntity> {
    val _sql: String = "SELECT * FROM subjects ORDER BY class_name ASC, subject_name ASC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSubjectName: Int = getColumnIndexOrThrow(_stmt, "subject_name")
        val _columnIndexOfHindiName: Int = getColumnIndexOrThrow(_stmt, "hindi_name")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "is_active")
        val _columnIndexOfDefaultMaxMarks: Int = getColumnIndexOrThrow(_stmt, "default_max_marks")
        val _columnIndexOfDefaultPassingMarks: Int = getColumnIndexOrThrow(_stmt,
            "default_passing_marks")
        val _columnIndexOfCompetencyEnabled: Int = getColumnIndexOrThrow(_stmt,
            "competency_enabled")
        val _columnIndexOfAssignedTeacherId: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_id")
        val _columnIndexOfAssignedTeacherName: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<SubjectEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: SubjectEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSubjectName: String
          _tmpSubjectName = _stmt.getText(_columnIndexOfSubjectName)
          val _tmpHindiName: String
          _tmpHindiName = _stmt.getText(_columnIndexOfHindiName)
          val _tmpIsActive: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp != 0
          val _tmpDefaultMaxMarks: Double
          _tmpDefaultMaxMarks = _stmt.getDouble(_columnIndexOfDefaultMaxMarks)
          val _tmpDefaultPassingMarks: Double
          _tmpDefaultPassingMarks = _stmt.getDouble(_columnIndexOfDefaultPassingMarks)
          val _tmpCompetencyEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfCompetencyEnabled).toInt()
          _tmpCompetencyEnabled = _tmp_1 != 0
          val _tmpAssignedTeacherId: String
          _tmpAssignedTeacherId = _stmt.getText(_columnIndexOfAssignedTeacherId)
          val _tmpAssignedTeacherName: String
          _tmpAssignedTeacherName = _stmt.getText(_columnIndexOfAssignedTeacherName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              SubjectEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpClassName,_tmpSubjectName,_tmpHindiName,_tmpIsActive,_tmpDefaultMaxMarks,_tmpDefaultPassingMarks,_tmpCompetencyEnabled,_tmpAssignedTeacherId,_tmpAssignedTeacherName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getPendingSyncSubjectIds(): List<String> {
    val _sql: String = "SELECT id FROM subjects WHERE sync_pending = 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: MutableList<String> = mutableListOf()
        while (_stmt.step()) {
          val _item: String
          _item = _stmt.getText(0)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getSubjectById(subjectId: String): SubjectEntity? {
    val _sql: String = "SELECT * FROM subjects WHERE id = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, subjectId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSubjectName: Int = getColumnIndexOrThrow(_stmt, "subject_name")
        val _columnIndexOfHindiName: Int = getColumnIndexOrThrow(_stmt, "hindi_name")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "is_active")
        val _columnIndexOfDefaultMaxMarks: Int = getColumnIndexOrThrow(_stmt, "default_max_marks")
        val _columnIndexOfDefaultPassingMarks: Int = getColumnIndexOrThrow(_stmt,
            "default_passing_marks")
        val _columnIndexOfCompetencyEnabled: Int = getColumnIndexOrThrow(_stmt,
            "competency_enabled")
        val _columnIndexOfAssignedTeacherId: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_id")
        val _columnIndexOfAssignedTeacherName: Int = getColumnIndexOrThrow(_stmt,
            "assigned_teacher_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: SubjectEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSubjectName: String
          _tmpSubjectName = _stmt.getText(_columnIndexOfSubjectName)
          val _tmpHindiName: String
          _tmpHindiName = _stmt.getText(_columnIndexOfHindiName)
          val _tmpIsActive: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp != 0
          val _tmpDefaultMaxMarks: Double
          _tmpDefaultMaxMarks = _stmt.getDouble(_columnIndexOfDefaultMaxMarks)
          val _tmpDefaultPassingMarks: Double
          _tmpDefaultPassingMarks = _stmt.getDouble(_columnIndexOfDefaultPassingMarks)
          val _tmpCompetencyEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfCompetencyEnabled).toInt()
          _tmpCompetencyEnabled = _tmp_1 != 0
          val _tmpAssignedTeacherId: String
          _tmpAssignedTeacherId = _stmt.getText(_columnIndexOfAssignedTeacherId)
          val _tmpAssignedTeacherName: String
          _tmpAssignedTeacherName = _stmt.getText(_columnIndexOfAssignedTeacherName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              SubjectEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpClassName,_tmpSubjectName,_tmpHindiName,_tmpIsActive,_tmpDefaultMaxMarks,_tmpDefaultPassingMarks,_tmpCompetencyEnabled,_tmpAssignedTeacherId,_tmpAssignedTeacherName,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun countSubjects(): Int {
    val _sql: String = "SELECT COUNT(*) FROM subjects"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun setSubjectActive(
    subjectId: String,
    isActive: Boolean,
    syncPending: Boolean,
  ) {
    val _sql: String = "UPDATE subjects SET is_active = ?, sync_pending = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (isActive) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        val _tmp_1: Int = if (syncPending) 1 else 0
        _stmt.bindLong(_argIndex, _tmp_1.toLong())
        _argIndex = 3
        _stmt.bindText(_argIndex, subjectId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun assignTeacherToSubject(
    subjectId: String,
    teacherId: String,
    teacherName: String,
    syncPending: Boolean,
  ) {
    val _sql: String =
        "UPDATE subjects SET assigned_teacher_id = ?, assigned_teacher_name = ?, sync_pending = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, teacherId)
        _argIndex = 2
        _stmt.bindText(_argIndex, teacherName)
        _argIndex = 3
        val _tmp: Int = if (syncPending) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 4
        _stmt.bindText(_argIndex, subjectId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun markSubjectSynced(subjectId: String, syncedAtMillis: Long) {
    val _sql: String =
        "UPDATE subjects SET sync_pending = 0, last_synced_at_millis = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, syncedAtMillis)
        _argIndex = 2
        _stmt.bindText(_argIndex, subjectId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun markAllSubjectsSynced(syncedAtMillis: Long) {
    val _sql: String =
        "UPDATE subjects SET sync_pending = 0, last_synced_at_millis = ? WHERE sync_pending = 1"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, syncedAtMillis)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteSubjectById(subjectId: String) {
    val _sql: String = "DELETE FROM subjects WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, subjectId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearSyncedSubjects() {
    val _sql: String = "DELETE FROM subjects WHERE sync_pending = 0"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
