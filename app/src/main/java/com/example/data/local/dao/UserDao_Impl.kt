package com.example.`data`.local.dao

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performInTransactionSuspending
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.example.`data`.local.SchoolLocalTypeConverters
import com.example.`data`.local.entities.UserEntity
import javax.`annotation`.processing.Generated
import kotlin.Boolean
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
public class UserDao_Impl(
  __db: RoomDatabase,
) : UserDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfUserEntity: EntityInsertAdapter<UserEntity>

  private val __schoolLocalTypeConverters: SchoolLocalTypeConverters = SchoolLocalTypeConverters()

  private val __updateAdapterOfUserEntity: EntityDeleteOrUpdateAdapter<UserEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfUserEntity = object : EntityInsertAdapter<UserEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `users` (`id`,`auth_uid`,`owner_id`,`staff_unique_id`,`employee_id`,`display_name`,`email`,`mobile_number`,`date_of_birth`,`photo_base64`,`role`,`designation`,`assigned_class`,`assigned_section`,`assigned_classes`,`assigned_sections`,`class_ids`,`section_ids`,`assigned_subjects`,`class_teacher_class`,`class_teacher_section`,`assigned_bus_routes`,`responsibilities`,`can_mark_attendance`,`can_access_students`,`account_status`,`auth_state`,`auth_provider`,`is_active_session`,`is_account_active`,`last_login_at_millis`,`sync_pending`,`last_synced_at_millis`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: UserEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.authUid)
        statement.bindText(3, entity.ownerId)
        statement.bindText(4, entity.staffUniqueId)
        statement.bindText(5, entity.employeeId)
        statement.bindText(6, entity.displayName)
        statement.bindText(7, entity.email)
        statement.bindText(8, entity.mobileNumber)
        statement.bindText(9, entity.dateOfBirth)
        statement.bindText(10, entity.photoBase64)
        statement.bindText(11, entity.role)
        statement.bindText(12, entity.designation)
        statement.bindText(13, entity.assignedClass)
        statement.bindText(14, entity.assignedSection)
        val _tmp: String = __schoolLocalTypeConverters.fromStringList(entity.assignedClasses)
        statement.bindText(15, _tmp)
        val _tmp_1: String = __schoolLocalTypeConverters.fromStringList(entity.assignedSections)
        statement.bindText(16, _tmp_1)
        val _tmp_2: String = __schoolLocalTypeConverters.fromStringList(entity.classIds)
        statement.bindText(17, _tmp_2)
        val _tmp_3: String = __schoolLocalTypeConverters.fromStringList(entity.sectionIds)
        statement.bindText(18, _tmp_3)
        val _tmp_4: String = __schoolLocalTypeConverters.fromStringList(entity.assignedSubjects)
        statement.bindText(19, _tmp_4)
        statement.bindText(20, entity.classTeacherClass)
        statement.bindText(21, entity.classTeacherSection)
        val _tmp_5: String = __schoolLocalTypeConverters.fromStringList(entity.assignedBusRoutes)
        statement.bindText(22, _tmp_5)
        statement.bindText(23, entity.responsibilities)
        val _tmp_6: Int = if (entity.canMarkAttendance) 1 else 0
        statement.bindLong(24, _tmp_6.toLong())
        val _tmp_7: Int = if (entity.canAccessStudents) 1 else 0
        statement.bindLong(25, _tmp_7.toLong())
        statement.bindText(26, entity.accountStatus)
        statement.bindText(27, entity.authState)
        statement.bindText(28, entity.authProvider)
        val _tmp_8: Int = if (entity.isActiveSession) 1 else 0
        statement.bindLong(29, _tmp_8.toLong())
        val _tmp_9: Int = if (entity.isAccountActive) 1 else 0
        statement.bindLong(30, _tmp_9.toLong())
        statement.bindLong(31, entity.lastLoginAtMillis)
        val _tmp_10: Int = if (entity.syncPending) 1 else 0
        statement.bindLong(32, _tmp_10.toLong())
        statement.bindLong(33, entity.lastSyncedAtMillis)
      }
    }
    this.__updateAdapterOfUserEntity = object : EntityDeleteOrUpdateAdapter<UserEntity>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `users` SET `id` = ?,`auth_uid` = ?,`owner_id` = ?,`staff_unique_id` = ?,`employee_id` = ?,`display_name` = ?,`email` = ?,`mobile_number` = ?,`date_of_birth` = ?,`photo_base64` = ?,`role` = ?,`designation` = ?,`assigned_class` = ?,`assigned_section` = ?,`assigned_classes` = ?,`assigned_sections` = ?,`class_ids` = ?,`section_ids` = ?,`assigned_subjects` = ?,`class_teacher_class` = ?,`class_teacher_section` = ?,`assigned_bus_routes` = ?,`responsibilities` = ?,`can_mark_attendance` = ?,`can_access_students` = ?,`account_status` = ?,`auth_state` = ?,`auth_provider` = ?,`is_active_session` = ?,`is_account_active` = ?,`last_login_at_millis` = ?,`sync_pending` = ?,`last_synced_at_millis` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: UserEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.authUid)
        statement.bindText(3, entity.ownerId)
        statement.bindText(4, entity.staffUniqueId)
        statement.bindText(5, entity.employeeId)
        statement.bindText(6, entity.displayName)
        statement.bindText(7, entity.email)
        statement.bindText(8, entity.mobileNumber)
        statement.bindText(9, entity.dateOfBirth)
        statement.bindText(10, entity.photoBase64)
        statement.bindText(11, entity.role)
        statement.bindText(12, entity.designation)
        statement.bindText(13, entity.assignedClass)
        statement.bindText(14, entity.assignedSection)
        val _tmp: String = __schoolLocalTypeConverters.fromStringList(entity.assignedClasses)
        statement.bindText(15, _tmp)
        val _tmp_1: String = __schoolLocalTypeConverters.fromStringList(entity.assignedSections)
        statement.bindText(16, _tmp_1)
        val _tmp_2: String = __schoolLocalTypeConverters.fromStringList(entity.classIds)
        statement.bindText(17, _tmp_2)
        val _tmp_3: String = __schoolLocalTypeConverters.fromStringList(entity.sectionIds)
        statement.bindText(18, _tmp_3)
        val _tmp_4: String = __schoolLocalTypeConverters.fromStringList(entity.assignedSubjects)
        statement.bindText(19, _tmp_4)
        statement.bindText(20, entity.classTeacherClass)
        statement.bindText(21, entity.classTeacherSection)
        val _tmp_5: String = __schoolLocalTypeConverters.fromStringList(entity.assignedBusRoutes)
        statement.bindText(22, _tmp_5)
        statement.bindText(23, entity.responsibilities)
        val _tmp_6: Int = if (entity.canMarkAttendance) 1 else 0
        statement.bindLong(24, _tmp_6.toLong())
        val _tmp_7: Int = if (entity.canAccessStudents) 1 else 0
        statement.bindLong(25, _tmp_7.toLong())
        statement.bindText(26, entity.accountStatus)
        statement.bindText(27, entity.authState)
        statement.bindText(28, entity.authProvider)
        val _tmp_8: Int = if (entity.isActiveSession) 1 else 0
        statement.bindLong(29, _tmp_8.toLong())
        val _tmp_9: Int = if (entity.isAccountActive) 1 else 0
        statement.bindLong(30, _tmp_9.toLong())
        statement.bindLong(31, entity.lastLoginAtMillis)
        val _tmp_10: Int = if (entity.syncPending) 1 else 0
        statement.bindLong(32, _tmp_10.toLong())
        statement.bindLong(33, entity.lastSyncedAtMillis)
        statement.bindText(34, entity.id)
      }
    }
  }

  public override suspend fun upsertUser(user: UserEntity): Unit = performSuspending(__db, false,
      true) { _connection ->
    __insertAdapterOfUserEntity.insert(_connection, user)
  }

  public override suspend fun upsertUsers(users: List<UserEntity>): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfUserEntity.insert(_connection, users)
  }

  public override suspend fun updateUser(user: UserEntity): Unit = performSuspending(__db, false,
      true) { _connection ->
    __updateAdapterOfUserEntity.handle(_connection, user)
  }

  public override suspend fun setActiveAuthenticatedUser(user: UserEntity, loginAtMillis: Long):
      Unit = performInTransactionSuspending(__db) {
    super@UserDao_Impl.setActiveAuthenticatedUser(user, loginAtMillis)
  }

  public override fun observeAllUsers(): Flow<List<UserEntity>> {
    val _sql: String = "SELECT * FROM users ORDER BY display_name ASC"
    return createFlow(__db, false, arrayOf("users")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<UserEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: UserEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeActiveSessionUser(): Flow<UserEntity?> {
    val _sql: String =
        "SELECT * FROM users WHERE is_active_session = 1 ORDER BY last_login_at_millis DESC LIMIT 1"
    return createFlow(__db, false, arrayOf("users")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: UserEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeUserById(userId: String): Flow<UserEntity?> {
    val _sql: String = "SELECT * FROM users WHERE id = ? LIMIT 1"
    return createFlow(__db, false, arrayOf("users")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, userId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: UserEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeUserByAuthUid(authUid: String): Flow<UserEntity?> {
    val _sql: String = "SELECT * FROM users WHERE auth_uid = ? LIMIT 1"
    return createFlow(__db, false, arrayOf("users")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, authUid)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: UserEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeUsersByRole(role: String): Flow<List<UserEntity>> {
    val _sql: String = "SELECT * FROM users WHERE role = ? ORDER BY display_name ASC"
    return createFlow(__db, false, arrayOf("users")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, role)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<UserEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: UserEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeUsersByAccountStatus(accountStatus: String): Flow<List<UserEntity>> {
    val _sql: String = "SELECT * FROM users WHERE account_status = ? ORDER BY display_name ASC"
    return createFlow(__db, false, arrayOf("users")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, accountStatus)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<UserEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: UserEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun searchUsers(query: String): Flow<List<UserEntity>> {
    val _sql: String =
        "SELECT * FROM users WHERE display_name LIKE '%' || ? || '%' OR staff_unique_id LIKE '%' || ? || '%' OR email LIKE '%' || ? || '%' OR mobile_number LIKE '%' || ? || '%' ORDER BY display_name ASC"
    return createFlow(__db, false, arrayOf("users")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, query)
        _argIndex = 2
        _stmt.bindText(_argIndex, query)
        _argIndex = 3
        _stmt.bindText(_argIndex, query)
        _argIndex = 4
        _stmt.bindText(_argIndex, query)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<UserEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: UserEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observePendingSyncUsers(): Flow<List<UserEntity>> {
    val _sql: String =
        "SELECT * FROM users WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC"
    return createFlow(__db, false, arrayOf("users")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<UserEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: UserEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observePendingSyncUserCount(): Flow<Int> {
    val _sql: String = "SELECT COUNT(*) FROM users WHERE sync_pending = 1"
    return createFlow(__db, false, arrayOf("users")) { _connection ->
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

  public override suspend fun getActiveSessionUserOnce(): UserEntity? {
    val _sql: String =
        "SELECT * FROM users WHERE is_active_session = 1 ORDER BY last_login_at_millis DESC LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: UserEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getUserById(userId: String): UserEntity? {
    val _sql: String = "SELECT * FROM users WHERE id = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, userId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: UserEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getUserByAuthUid(authUid: String): UserEntity? {
    val _sql: String = "SELECT * FROM users WHERE auth_uid = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, authUid)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: UserEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getUserByEmail(email: String): UserEntity? {
    val _sql: String = "SELECT * FROM users WHERE LOWER(email) = LOWER(?) LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, email)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: UserEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getUserByStaffUniqueId(staffUniqueId: String): UserEntity? {
    val _sql: String = "SELECT * FROM users WHERE UPPER(staff_unique_id) = UPPER(?) LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, staffUniqueId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfAuthUid: Int = getColumnIndexOrThrow(_stmt, "auth_uid")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfStaffUniqueId: Int = getColumnIndexOrThrow(_stmt, "staff_unique_id")
        val _columnIndexOfEmployeeId: Int = getColumnIndexOrThrow(_stmt, "employee_id")
        val _columnIndexOfDisplayName: Int = getColumnIndexOrThrow(_stmt, "display_name")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfPhotoBase64: Int = getColumnIndexOrThrow(_stmt, "photo_base64")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedClasses: Int = getColumnIndexOrThrow(_stmt, "assigned_classes")
        val _columnIndexOfAssignedSections: Int = getColumnIndexOrThrow(_stmt, "assigned_sections")
        val _columnIndexOfClassIds: Int = getColumnIndexOrThrow(_stmt, "class_ids")
        val _columnIndexOfSectionIds: Int = getColumnIndexOrThrow(_stmt, "section_ids")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfClassTeacherClass: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_class")
        val _columnIndexOfClassTeacherSection: Int = getColumnIndexOrThrow(_stmt,
            "class_teacher_section")
        val _columnIndexOfAssignedBusRoutes: Int = getColumnIndexOrThrow(_stmt,
            "assigned_bus_routes")
        val _columnIndexOfResponsibilities: Int = getColumnIndexOrThrow(_stmt, "responsibilities")
        val _columnIndexOfCanMarkAttendance: Int = getColumnIndexOrThrow(_stmt,
            "can_mark_attendance")
        val _columnIndexOfCanAccessStudents: Int = getColumnIndexOrThrow(_stmt,
            "can_access_students")
        val _columnIndexOfAccountStatus: Int = getColumnIndexOrThrow(_stmt, "account_status")
        val _columnIndexOfAuthState: Int = getColumnIndexOrThrow(_stmt, "auth_state")
        val _columnIndexOfAuthProvider: Int = getColumnIndexOrThrow(_stmt, "auth_provider")
        val _columnIndexOfIsActiveSession: Int = getColumnIndexOrThrow(_stmt, "is_active_session")
        val _columnIndexOfIsAccountActive: Int = getColumnIndexOrThrow(_stmt, "is_account_active")
        val _columnIndexOfLastLoginAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_login_at_millis")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: UserEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpAuthUid: String
          _tmpAuthUid = _stmt.getText(_columnIndexOfAuthUid)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpStaffUniqueId: String
          _tmpStaffUniqueId = _stmt.getText(_columnIndexOfStaffUniqueId)
          val _tmpEmployeeId: String
          _tmpEmployeeId = _stmt.getText(_columnIndexOfEmployeeId)
          val _tmpDisplayName: String
          _tmpDisplayName = _stmt.getText(_columnIndexOfDisplayName)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpPhotoBase64: String
          _tmpPhotoBase64 = _stmt.getText(_columnIndexOfPhotoBase64)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedClasses: List<String>
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfAssignedClasses)
          _tmpAssignedClasses = __schoolLocalTypeConverters.toStringList(_tmp)
          val _tmpAssignedSections: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSections)
          _tmpAssignedSections = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpClassIds: List<String>
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfClassIds)
          _tmpClassIds = __schoolLocalTypeConverters.toStringList(_tmp_2)
          val _tmpSectionIds: List<String>
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfSectionIds)
          _tmpSectionIds = __schoolLocalTypeConverters.toStringList(_tmp_3)
          val _tmpAssignedSubjects: List<String>
          val _tmp_4: String
          _tmp_4 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_4)
          val _tmpClassTeacherClass: String
          _tmpClassTeacherClass = _stmt.getText(_columnIndexOfClassTeacherClass)
          val _tmpClassTeacherSection: String
          _tmpClassTeacherSection = _stmt.getText(_columnIndexOfClassTeacherSection)
          val _tmpAssignedBusRoutes: List<String>
          val _tmp_5: String
          _tmp_5 = _stmt.getText(_columnIndexOfAssignedBusRoutes)
          _tmpAssignedBusRoutes = __schoolLocalTypeConverters.toStringList(_tmp_5)
          val _tmpResponsibilities: String
          _tmpResponsibilities = _stmt.getText(_columnIndexOfResponsibilities)
          val _tmpCanMarkAttendance: Boolean
          val _tmp_6: Int
          _tmp_6 = _stmt.getLong(_columnIndexOfCanMarkAttendance).toInt()
          _tmpCanMarkAttendance = _tmp_6 != 0
          val _tmpCanAccessStudents: Boolean
          val _tmp_7: Int
          _tmp_7 = _stmt.getLong(_columnIndexOfCanAccessStudents).toInt()
          _tmpCanAccessStudents = _tmp_7 != 0
          val _tmpAccountStatus: String
          _tmpAccountStatus = _stmt.getText(_columnIndexOfAccountStatus)
          val _tmpAuthState: String
          _tmpAuthState = _stmt.getText(_columnIndexOfAuthState)
          val _tmpAuthProvider: String
          _tmpAuthProvider = _stmt.getText(_columnIndexOfAuthProvider)
          val _tmpIsActiveSession: Boolean
          val _tmp_8: Int
          _tmp_8 = _stmt.getLong(_columnIndexOfIsActiveSession).toInt()
          _tmpIsActiveSession = _tmp_8 != 0
          val _tmpIsAccountActive: Boolean
          val _tmp_9: Int
          _tmp_9 = _stmt.getLong(_columnIndexOfIsAccountActive).toInt()
          _tmpIsAccountActive = _tmp_9 != 0
          val _tmpLastLoginAtMillis: Long
          _tmpLastLoginAtMillis = _stmt.getLong(_columnIndexOfLastLoginAtMillis)
          val _tmpSyncPending: Boolean
          val _tmp_10: Int
          _tmp_10 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_10 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              UserEntity(_tmpId,_tmpAuthUid,_tmpOwnerId,_tmpStaffUniqueId,_tmpEmployeeId,_tmpDisplayName,_tmpEmail,_tmpMobileNumber,_tmpDateOfBirth,_tmpPhotoBase64,_tmpRole,_tmpDesignation,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedClasses,_tmpAssignedSections,_tmpClassIds,_tmpSectionIds,_tmpAssignedSubjects,_tmpClassTeacherClass,_tmpClassTeacherSection,_tmpAssignedBusRoutes,_tmpResponsibilities,_tmpCanMarkAttendance,_tmpCanAccessStudents,_tmpAccountStatus,_tmpAuthState,_tmpAuthProvider,_tmpIsActiveSession,_tmpIsAccountActive,_tmpLastLoginAtMillis,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getPendingSyncUserIds(): List<String> {
    val _sql: String = "SELECT id FROM users WHERE sync_pending = 1"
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

  public override suspend fun countUsers(): Int {
    val _sql: String = "SELECT COUNT(*) FROM users"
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

  public override suspend fun clearActiveSessions() {
    val _sql: String =
        "UPDATE users SET is_active_session = 0, auth_state = 'SIGNED_OUT' WHERE is_active_session = 1"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun markUserAuthenticated(
    userId: String,
    authState: String,
    accountStatus: String,
    loginAtMillis: Long,
  ) {
    val _sql: String =
        "UPDATE users SET is_active_session = 1, auth_state = ?, account_status = ?, last_login_at_millis = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, authState)
        _argIndex = 2
        _stmt.bindText(_argIndex, accountStatus)
        _argIndex = 3
        _stmt.bindLong(_argIndex, loginAtMillis)
        _argIndex = 4
        _stmt.bindText(_argIndex, userId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateUserAuthAndAccountStatus(
    userId: String,
    authState: String,
    accountStatus: String,
    isAccountActive: Boolean,
  ) {
    val _sql: String =
        "UPDATE users SET auth_state = ?, account_status = ?, is_account_active = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, authState)
        _argIndex = 2
        _stmt.bindText(_argIndex, accountStatus)
        _argIndex = 3
        val _tmp: Int = if (isAccountActive) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 4
        _stmt.bindText(_argIndex, userId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun markUserSynced(userId: String, syncedAtMillis: Long) {
    val _sql: String = "UPDATE users SET sync_pending = 0, last_synced_at_millis = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, syncedAtMillis)
        _argIndex = 2
        _stmt.bindText(_argIndex, userId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteUserById(userId: String) {
    val _sql: String = "DELETE FROM users WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, userId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearInactiveSyncedUsers() {
    val _sql: String = "DELETE FROM users WHERE sync_pending = 0 AND is_active_session = 0"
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
