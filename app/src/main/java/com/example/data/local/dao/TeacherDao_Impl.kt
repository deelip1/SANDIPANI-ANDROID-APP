package com.example.`data`.local.dao

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.example.`data`.local.SchoolLocalTypeConverters
import com.example.`data`.local.entities.TeacherEntity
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
public class TeacherDao_Impl(
  __db: RoomDatabase,
) : TeacherDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfTeacherEntity: EntityInsertAdapter<TeacherEntity>

  private val __schoolLocalTypeConverters: SchoolLocalTypeConverters = SchoolLocalTypeConverters()

  private val __updateAdapterOfTeacherEntity: EntityDeleteOrUpdateAdapter<TeacherEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfTeacherEntity = object : EntityInsertAdapter<TeacherEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `teachers` (`id`,`owner_id`,`employee_code`,`full_name`,`father_or_spouse_name`,`gender`,`date_of_birth`,`blood_group`,`social_category`,`staff_category`,`role`,`designation`,`department`,`qualification`,`experience_years`,`employment_type`,`joining_date`,`status`,`is_class_teacher`,`assigned_class`,`assigned_section`,`assigned_subjects`,`bus_route_no`,`mobile_number`,`alternate_mobile`,`email`,`address`,`teacher_portal_code`,`aadhaar_last4`,`samagra_id`,`remarks`,`updated_by_uid`,`updated_by_name`,`sync_pending`,`last_synced_at_millis`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: TeacherEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.ownerId)
        statement.bindText(3, entity.employeeCode)
        statement.bindText(4, entity.fullName)
        statement.bindText(5, entity.fatherOrSpouseName)
        statement.bindText(6, entity.gender)
        statement.bindText(7, entity.dateOfBirth)
        statement.bindText(8, entity.bloodGroup)
        statement.bindText(9, entity.socialCategory)
        statement.bindText(10, entity.staffCategory)
        statement.bindText(11, entity.role)
        statement.bindText(12, entity.designation)
        statement.bindText(13, entity.department)
        statement.bindText(14, entity.qualification)
        statement.bindLong(15, entity.experienceYears.toLong())
        statement.bindText(16, entity.employmentType)
        statement.bindText(17, entity.joiningDate)
        statement.bindText(18, entity.status)
        val _tmp: Int = if (entity.isClassTeacher) 1 else 0
        statement.bindLong(19, _tmp.toLong())
        statement.bindText(20, entity.assignedClass)
        statement.bindText(21, entity.assignedSection)
        val _tmp_1: String = __schoolLocalTypeConverters.fromStringList(entity.assignedSubjects)
        statement.bindText(22, _tmp_1)
        statement.bindText(23, entity.busRouteNo)
        statement.bindText(24, entity.mobileNumber)
        statement.bindText(25, entity.alternateMobile)
        statement.bindText(26, entity.email)
        statement.bindText(27, entity.address)
        statement.bindText(28, entity.teacherPortalCode)
        statement.bindText(29, entity.aadhaarLast4)
        statement.bindText(30, entity.samagraId)
        statement.bindText(31, entity.remarks)
        statement.bindText(32, entity.updatedByUid)
        statement.bindText(33, entity.updatedByName)
        val _tmp_2: Int = if (entity.syncPending) 1 else 0
        statement.bindLong(34, _tmp_2.toLong())
        statement.bindLong(35, entity.lastSyncedAtMillis)
      }
    }
    this.__updateAdapterOfTeacherEntity = object : EntityDeleteOrUpdateAdapter<TeacherEntity>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `teachers` SET `id` = ?,`owner_id` = ?,`employee_code` = ?,`full_name` = ?,`father_or_spouse_name` = ?,`gender` = ?,`date_of_birth` = ?,`blood_group` = ?,`social_category` = ?,`staff_category` = ?,`role` = ?,`designation` = ?,`department` = ?,`qualification` = ?,`experience_years` = ?,`employment_type` = ?,`joining_date` = ?,`status` = ?,`is_class_teacher` = ?,`assigned_class` = ?,`assigned_section` = ?,`assigned_subjects` = ?,`bus_route_no` = ?,`mobile_number` = ?,`alternate_mobile` = ?,`email` = ?,`address` = ?,`teacher_portal_code` = ?,`aadhaar_last4` = ?,`samagra_id` = ?,`remarks` = ?,`updated_by_uid` = ?,`updated_by_name` = ?,`sync_pending` = ?,`last_synced_at_millis` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: TeacherEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.ownerId)
        statement.bindText(3, entity.employeeCode)
        statement.bindText(4, entity.fullName)
        statement.bindText(5, entity.fatherOrSpouseName)
        statement.bindText(6, entity.gender)
        statement.bindText(7, entity.dateOfBirth)
        statement.bindText(8, entity.bloodGroup)
        statement.bindText(9, entity.socialCategory)
        statement.bindText(10, entity.staffCategory)
        statement.bindText(11, entity.role)
        statement.bindText(12, entity.designation)
        statement.bindText(13, entity.department)
        statement.bindText(14, entity.qualification)
        statement.bindLong(15, entity.experienceYears.toLong())
        statement.bindText(16, entity.employmentType)
        statement.bindText(17, entity.joiningDate)
        statement.bindText(18, entity.status)
        val _tmp: Int = if (entity.isClassTeacher) 1 else 0
        statement.bindLong(19, _tmp.toLong())
        statement.bindText(20, entity.assignedClass)
        statement.bindText(21, entity.assignedSection)
        val _tmp_1: String = __schoolLocalTypeConverters.fromStringList(entity.assignedSubjects)
        statement.bindText(22, _tmp_1)
        statement.bindText(23, entity.busRouteNo)
        statement.bindText(24, entity.mobileNumber)
        statement.bindText(25, entity.alternateMobile)
        statement.bindText(26, entity.email)
        statement.bindText(27, entity.address)
        statement.bindText(28, entity.teacherPortalCode)
        statement.bindText(29, entity.aadhaarLast4)
        statement.bindText(30, entity.samagraId)
        statement.bindText(31, entity.remarks)
        statement.bindText(32, entity.updatedByUid)
        statement.bindText(33, entity.updatedByName)
        val _tmp_2: Int = if (entity.syncPending) 1 else 0
        statement.bindLong(34, _tmp_2.toLong())
        statement.bindLong(35, entity.lastSyncedAtMillis)
        statement.bindText(36, entity.id)
      }
    }
  }

  public override suspend fun upsertTeacher(teacher: TeacherEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfTeacherEntity.insert(_connection, teacher)
  }

  public override suspend fun upsertTeachers(teachers: List<TeacherEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfTeacherEntity.insert(_connection, teachers)
  }

  public override suspend fun updateTeacher(teacher: TeacherEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __updateAdapterOfTeacherEntity.handle(_connection, teacher)
  }

  public override fun observeAllTeachers(): Flow<List<TeacherEntity>> {
    val _sql: String = "SELECT * FROM teachers ORDER BY full_name ASC"
    return createFlow(__db, false, arrayOf("teachers")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfEmployeeCode: Int = getColumnIndexOrThrow(_stmt, "employee_code")
        val _columnIndexOfFullName: Int = getColumnIndexOrThrow(_stmt, "full_name")
        val _columnIndexOfFatherOrSpouseName: Int = getColumnIndexOrThrow(_stmt,
            "father_or_spouse_name")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfSocialCategory: Int = getColumnIndexOrThrow(_stmt, "social_category")
        val _columnIndexOfStaffCategory: Int = getColumnIndexOrThrow(_stmt, "staff_category")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfDepartment: Int = getColumnIndexOrThrow(_stmt, "department")
        val _columnIndexOfQualification: Int = getColumnIndexOrThrow(_stmt, "qualification")
        val _columnIndexOfExperienceYears: Int = getColumnIndexOrThrow(_stmt, "experience_years")
        val _columnIndexOfEmploymentType: Int = getColumnIndexOrThrow(_stmt, "employment_type")
        val _columnIndexOfJoiningDate: Int = getColumnIndexOrThrow(_stmt, "joining_date")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfIsClassTeacher: Int = getColumnIndexOrThrow(_stmt, "is_class_teacher")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfTeacherPortalCode: Int = getColumnIndexOrThrow(_stmt,
            "teacher_portal_code")
        val _columnIndexOfAadhaarLast4: Int = getColumnIndexOrThrow(_stmt, "aadhaar_last4")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfRemarks: Int = getColumnIndexOrThrow(_stmt, "remarks")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<TeacherEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TeacherEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpEmployeeCode: String
          _tmpEmployeeCode = _stmt.getText(_columnIndexOfEmployeeCode)
          val _tmpFullName: String
          _tmpFullName = _stmt.getText(_columnIndexOfFullName)
          val _tmpFatherOrSpouseName: String
          _tmpFatherOrSpouseName = _stmt.getText(_columnIndexOfFatherOrSpouseName)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpSocialCategory: String
          _tmpSocialCategory = _stmt.getText(_columnIndexOfSocialCategory)
          val _tmpStaffCategory: String
          _tmpStaffCategory = _stmt.getText(_columnIndexOfStaffCategory)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpDepartment: String
          _tmpDepartment = _stmt.getText(_columnIndexOfDepartment)
          val _tmpQualification: String
          _tmpQualification = _stmt.getText(_columnIndexOfQualification)
          val _tmpExperienceYears: Int
          _tmpExperienceYears = _stmt.getLong(_columnIndexOfExperienceYears).toInt()
          val _tmpEmploymentType: String
          _tmpEmploymentType = _stmt.getText(_columnIndexOfEmploymentType)
          val _tmpJoiningDate: String
          _tmpJoiningDate = _stmt.getText(_columnIndexOfJoiningDate)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpIsClassTeacher: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsClassTeacher).toInt()
          _tmpIsClassTeacher = _tmp != 0
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedSubjects: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpTeacherPortalCode: String
          _tmpTeacherPortalCode = _stmt.getText(_columnIndexOfTeacherPortalCode)
          val _tmpAadhaarLast4: String
          _tmpAadhaarLast4 = _stmt.getText(_columnIndexOfAadhaarLast4)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpRemarks: String
          _tmpRemarks = _stmt.getText(_columnIndexOfRemarks)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              TeacherEntity(_tmpId,_tmpOwnerId,_tmpEmployeeCode,_tmpFullName,_tmpFatherOrSpouseName,_tmpGender,_tmpDateOfBirth,_tmpBloodGroup,_tmpSocialCategory,_tmpStaffCategory,_tmpRole,_tmpDesignation,_tmpDepartment,_tmpQualification,_tmpExperienceYears,_tmpEmploymentType,_tmpJoiningDate,_tmpStatus,_tmpIsClassTeacher,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedSubjects,_tmpBusRouteNo,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpAddress,_tmpTeacherPortalCode,_tmpAadhaarLast4,_tmpSamagraId,_tmpRemarks,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeActiveTeachers(): Flow<List<TeacherEntity>> {
    val _sql: String = "SELECT * FROM teachers WHERE status = 'ACTIVE' ORDER BY full_name ASC"
    return createFlow(__db, false, arrayOf("teachers")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfEmployeeCode: Int = getColumnIndexOrThrow(_stmt, "employee_code")
        val _columnIndexOfFullName: Int = getColumnIndexOrThrow(_stmt, "full_name")
        val _columnIndexOfFatherOrSpouseName: Int = getColumnIndexOrThrow(_stmt,
            "father_or_spouse_name")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfSocialCategory: Int = getColumnIndexOrThrow(_stmt, "social_category")
        val _columnIndexOfStaffCategory: Int = getColumnIndexOrThrow(_stmt, "staff_category")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfDepartment: Int = getColumnIndexOrThrow(_stmt, "department")
        val _columnIndexOfQualification: Int = getColumnIndexOrThrow(_stmt, "qualification")
        val _columnIndexOfExperienceYears: Int = getColumnIndexOrThrow(_stmt, "experience_years")
        val _columnIndexOfEmploymentType: Int = getColumnIndexOrThrow(_stmt, "employment_type")
        val _columnIndexOfJoiningDate: Int = getColumnIndexOrThrow(_stmt, "joining_date")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfIsClassTeacher: Int = getColumnIndexOrThrow(_stmt, "is_class_teacher")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfTeacherPortalCode: Int = getColumnIndexOrThrow(_stmt,
            "teacher_portal_code")
        val _columnIndexOfAadhaarLast4: Int = getColumnIndexOrThrow(_stmt, "aadhaar_last4")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfRemarks: Int = getColumnIndexOrThrow(_stmt, "remarks")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<TeacherEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TeacherEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpEmployeeCode: String
          _tmpEmployeeCode = _stmt.getText(_columnIndexOfEmployeeCode)
          val _tmpFullName: String
          _tmpFullName = _stmt.getText(_columnIndexOfFullName)
          val _tmpFatherOrSpouseName: String
          _tmpFatherOrSpouseName = _stmt.getText(_columnIndexOfFatherOrSpouseName)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpSocialCategory: String
          _tmpSocialCategory = _stmt.getText(_columnIndexOfSocialCategory)
          val _tmpStaffCategory: String
          _tmpStaffCategory = _stmt.getText(_columnIndexOfStaffCategory)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpDepartment: String
          _tmpDepartment = _stmt.getText(_columnIndexOfDepartment)
          val _tmpQualification: String
          _tmpQualification = _stmt.getText(_columnIndexOfQualification)
          val _tmpExperienceYears: Int
          _tmpExperienceYears = _stmt.getLong(_columnIndexOfExperienceYears).toInt()
          val _tmpEmploymentType: String
          _tmpEmploymentType = _stmt.getText(_columnIndexOfEmploymentType)
          val _tmpJoiningDate: String
          _tmpJoiningDate = _stmt.getText(_columnIndexOfJoiningDate)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpIsClassTeacher: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsClassTeacher).toInt()
          _tmpIsClassTeacher = _tmp != 0
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedSubjects: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpTeacherPortalCode: String
          _tmpTeacherPortalCode = _stmt.getText(_columnIndexOfTeacherPortalCode)
          val _tmpAadhaarLast4: String
          _tmpAadhaarLast4 = _stmt.getText(_columnIndexOfAadhaarLast4)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpRemarks: String
          _tmpRemarks = _stmt.getText(_columnIndexOfRemarks)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              TeacherEntity(_tmpId,_tmpOwnerId,_tmpEmployeeCode,_tmpFullName,_tmpFatherOrSpouseName,_tmpGender,_tmpDateOfBirth,_tmpBloodGroup,_tmpSocialCategory,_tmpStaffCategory,_tmpRole,_tmpDesignation,_tmpDepartment,_tmpQualification,_tmpExperienceYears,_tmpEmploymentType,_tmpJoiningDate,_tmpStatus,_tmpIsClassTeacher,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedSubjects,_tmpBusRouteNo,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpAddress,_tmpTeacherPortalCode,_tmpAadhaarLast4,_tmpSamagraId,_tmpRemarks,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeTeachersByClass(className: String, section: String):
      Flow<List<TeacherEntity>> {
    val _sql: String =
        "SELECT * FROM teachers WHERE assigned_class = ? AND (? = '' OR assigned_section = ?) ORDER BY full_name ASC"
    return createFlow(__db, false, arrayOf("teachers")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, className)
        _argIndex = 2
        _stmt.bindText(_argIndex, section)
        _argIndex = 3
        _stmt.bindText(_argIndex, section)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfEmployeeCode: Int = getColumnIndexOrThrow(_stmt, "employee_code")
        val _columnIndexOfFullName: Int = getColumnIndexOrThrow(_stmt, "full_name")
        val _columnIndexOfFatherOrSpouseName: Int = getColumnIndexOrThrow(_stmt,
            "father_or_spouse_name")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfSocialCategory: Int = getColumnIndexOrThrow(_stmt, "social_category")
        val _columnIndexOfStaffCategory: Int = getColumnIndexOrThrow(_stmt, "staff_category")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfDepartment: Int = getColumnIndexOrThrow(_stmt, "department")
        val _columnIndexOfQualification: Int = getColumnIndexOrThrow(_stmt, "qualification")
        val _columnIndexOfExperienceYears: Int = getColumnIndexOrThrow(_stmt, "experience_years")
        val _columnIndexOfEmploymentType: Int = getColumnIndexOrThrow(_stmt, "employment_type")
        val _columnIndexOfJoiningDate: Int = getColumnIndexOrThrow(_stmt, "joining_date")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfIsClassTeacher: Int = getColumnIndexOrThrow(_stmt, "is_class_teacher")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfTeacherPortalCode: Int = getColumnIndexOrThrow(_stmt,
            "teacher_portal_code")
        val _columnIndexOfAadhaarLast4: Int = getColumnIndexOrThrow(_stmt, "aadhaar_last4")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfRemarks: Int = getColumnIndexOrThrow(_stmt, "remarks")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<TeacherEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TeacherEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpEmployeeCode: String
          _tmpEmployeeCode = _stmt.getText(_columnIndexOfEmployeeCode)
          val _tmpFullName: String
          _tmpFullName = _stmt.getText(_columnIndexOfFullName)
          val _tmpFatherOrSpouseName: String
          _tmpFatherOrSpouseName = _stmt.getText(_columnIndexOfFatherOrSpouseName)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpSocialCategory: String
          _tmpSocialCategory = _stmt.getText(_columnIndexOfSocialCategory)
          val _tmpStaffCategory: String
          _tmpStaffCategory = _stmt.getText(_columnIndexOfStaffCategory)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpDepartment: String
          _tmpDepartment = _stmt.getText(_columnIndexOfDepartment)
          val _tmpQualification: String
          _tmpQualification = _stmt.getText(_columnIndexOfQualification)
          val _tmpExperienceYears: Int
          _tmpExperienceYears = _stmt.getLong(_columnIndexOfExperienceYears).toInt()
          val _tmpEmploymentType: String
          _tmpEmploymentType = _stmt.getText(_columnIndexOfEmploymentType)
          val _tmpJoiningDate: String
          _tmpJoiningDate = _stmt.getText(_columnIndexOfJoiningDate)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpIsClassTeacher: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsClassTeacher).toInt()
          _tmpIsClassTeacher = _tmp != 0
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedSubjects: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpTeacherPortalCode: String
          _tmpTeacherPortalCode = _stmt.getText(_columnIndexOfTeacherPortalCode)
          val _tmpAadhaarLast4: String
          _tmpAadhaarLast4 = _stmt.getText(_columnIndexOfAadhaarLast4)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpRemarks: String
          _tmpRemarks = _stmt.getText(_columnIndexOfRemarks)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              TeacherEntity(_tmpId,_tmpOwnerId,_tmpEmployeeCode,_tmpFullName,_tmpFatherOrSpouseName,_tmpGender,_tmpDateOfBirth,_tmpBloodGroup,_tmpSocialCategory,_tmpStaffCategory,_tmpRole,_tmpDesignation,_tmpDepartment,_tmpQualification,_tmpExperienceYears,_tmpEmploymentType,_tmpJoiningDate,_tmpStatus,_tmpIsClassTeacher,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedSubjects,_tmpBusRouteNo,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpAddress,_tmpTeacherPortalCode,_tmpAadhaarLast4,_tmpSamagraId,_tmpRemarks,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun searchTeachers(query: String): Flow<List<TeacherEntity>> {
    val _sql: String =
        "SELECT * FROM teachers WHERE full_name LIKE '%' || ? || '%' OR employee_code LIKE '%' || ? || '%' OR mobile_number LIKE '%' || ? || '%' ORDER BY full_name ASC"
    return createFlow(__db, false, arrayOf("teachers")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, query)
        _argIndex = 2
        _stmt.bindText(_argIndex, query)
        _argIndex = 3
        _stmt.bindText(_argIndex, query)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfEmployeeCode: Int = getColumnIndexOrThrow(_stmt, "employee_code")
        val _columnIndexOfFullName: Int = getColumnIndexOrThrow(_stmt, "full_name")
        val _columnIndexOfFatherOrSpouseName: Int = getColumnIndexOrThrow(_stmt,
            "father_or_spouse_name")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfSocialCategory: Int = getColumnIndexOrThrow(_stmt, "social_category")
        val _columnIndexOfStaffCategory: Int = getColumnIndexOrThrow(_stmt, "staff_category")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfDepartment: Int = getColumnIndexOrThrow(_stmt, "department")
        val _columnIndexOfQualification: Int = getColumnIndexOrThrow(_stmt, "qualification")
        val _columnIndexOfExperienceYears: Int = getColumnIndexOrThrow(_stmt, "experience_years")
        val _columnIndexOfEmploymentType: Int = getColumnIndexOrThrow(_stmt, "employment_type")
        val _columnIndexOfJoiningDate: Int = getColumnIndexOrThrow(_stmt, "joining_date")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfIsClassTeacher: Int = getColumnIndexOrThrow(_stmt, "is_class_teacher")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfTeacherPortalCode: Int = getColumnIndexOrThrow(_stmt,
            "teacher_portal_code")
        val _columnIndexOfAadhaarLast4: Int = getColumnIndexOrThrow(_stmt, "aadhaar_last4")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfRemarks: Int = getColumnIndexOrThrow(_stmt, "remarks")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<TeacherEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TeacherEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpEmployeeCode: String
          _tmpEmployeeCode = _stmt.getText(_columnIndexOfEmployeeCode)
          val _tmpFullName: String
          _tmpFullName = _stmt.getText(_columnIndexOfFullName)
          val _tmpFatherOrSpouseName: String
          _tmpFatherOrSpouseName = _stmt.getText(_columnIndexOfFatherOrSpouseName)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpSocialCategory: String
          _tmpSocialCategory = _stmt.getText(_columnIndexOfSocialCategory)
          val _tmpStaffCategory: String
          _tmpStaffCategory = _stmt.getText(_columnIndexOfStaffCategory)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpDepartment: String
          _tmpDepartment = _stmt.getText(_columnIndexOfDepartment)
          val _tmpQualification: String
          _tmpQualification = _stmt.getText(_columnIndexOfQualification)
          val _tmpExperienceYears: Int
          _tmpExperienceYears = _stmt.getLong(_columnIndexOfExperienceYears).toInt()
          val _tmpEmploymentType: String
          _tmpEmploymentType = _stmt.getText(_columnIndexOfEmploymentType)
          val _tmpJoiningDate: String
          _tmpJoiningDate = _stmt.getText(_columnIndexOfJoiningDate)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpIsClassTeacher: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsClassTeacher).toInt()
          _tmpIsClassTeacher = _tmp != 0
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedSubjects: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpTeacherPortalCode: String
          _tmpTeacherPortalCode = _stmt.getText(_columnIndexOfTeacherPortalCode)
          val _tmpAadhaarLast4: String
          _tmpAadhaarLast4 = _stmt.getText(_columnIndexOfAadhaarLast4)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpRemarks: String
          _tmpRemarks = _stmt.getText(_columnIndexOfRemarks)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              TeacherEntity(_tmpId,_tmpOwnerId,_tmpEmployeeCode,_tmpFullName,_tmpFatherOrSpouseName,_tmpGender,_tmpDateOfBirth,_tmpBloodGroup,_tmpSocialCategory,_tmpStaffCategory,_tmpRole,_tmpDesignation,_tmpDepartment,_tmpQualification,_tmpExperienceYears,_tmpEmploymentType,_tmpJoiningDate,_tmpStatus,_tmpIsClassTeacher,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedSubjects,_tmpBusRouteNo,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpAddress,_tmpTeacherPortalCode,_tmpAadhaarLast4,_tmpSamagraId,_tmpRemarks,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observePendingSyncTeachers(): Flow<List<TeacherEntity>> {
    val _sql: String =
        "SELECT * FROM teachers WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC"
    return createFlow(__db, false, arrayOf("teachers")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfEmployeeCode: Int = getColumnIndexOrThrow(_stmt, "employee_code")
        val _columnIndexOfFullName: Int = getColumnIndexOrThrow(_stmt, "full_name")
        val _columnIndexOfFatherOrSpouseName: Int = getColumnIndexOrThrow(_stmt,
            "father_or_spouse_name")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfSocialCategory: Int = getColumnIndexOrThrow(_stmt, "social_category")
        val _columnIndexOfStaffCategory: Int = getColumnIndexOrThrow(_stmt, "staff_category")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfDepartment: Int = getColumnIndexOrThrow(_stmt, "department")
        val _columnIndexOfQualification: Int = getColumnIndexOrThrow(_stmt, "qualification")
        val _columnIndexOfExperienceYears: Int = getColumnIndexOrThrow(_stmt, "experience_years")
        val _columnIndexOfEmploymentType: Int = getColumnIndexOrThrow(_stmt, "employment_type")
        val _columnIndexOfJoiningDate: Int = getColumnIndexOrThrow(_stmt, "joining_date")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfIsClassTeacher: Int = getColumnIndexOrThrow(_stmt, "is_class_teacher")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfTeacherPortalCode: Int = getColumnIndexOrThrow(_stmt,
            "teacher_portal_code")
        val _columnIndexOfAadhaarLast4: Int = getColumnIndexOrThrow(_stmt, "aadhaar_last4")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfRemarks: Int = getColumnIndexOrThrow(_stmt, "remarks")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<TeacherEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TeacherEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpEmployeeCode: String
          _tmpEmployeeCode = _stmt.getText(_columnIndexOfEmployeeCode)
          val _tmpFullName: String
          _tmpFullName = _stmt.getText(_columnIndexOfFullName)
          val _tmpFatherOrSpouseName: String
          _tmpFatherOrSpouseName = _stmt.getText(_columnIndexOfFatherOrSpouseName)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpSocialCategory: String
          _tmpSocialCategory = _stmt.getText(_columnIndexOfSocialCategory)
          val _tmpStaffCategory: String
          _tmpStaffCategory = _stmt.getText(_columnIndexOfStaffCategory)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpDepartment: String
          _tmpDepartment = _stmt.getText(_columnIndexOfDepartment)
          val _tmpQualification: String
          _tmpQualification = _stmt.getText(_columnIndexOfQualification)
          val _tmpExperienceYears: Int
          _tmpExperienceYears = _stmt.getLong(_columnIndexOfExperienceYears).toInt()
          val _tmpEmploymentType: String
          _tmpEmploymentType = _stmt.getText(_columnIndexOfEmploymentType)
          val _tmpJoiningDate: String
          _tmpJoiningDate = _stmt.getText(_columnIndexOfJoiningDate)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpIsClassTeacher: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsClassTeacher).toInt()
          _tmpIsClassTeacher = _tmp != 0
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedSubjects: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpTeacherPortalCode: String
          _tmpTeacherPortalCode = _stmt.getText(_columnIndexOfTeacherPortalCode)
          val _tmpAadhaarLast4: String
          _tmpAadhaarLast4 = _stmt.getText(_columnIndexOfAadhaarLast4)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpRemarks: String
          _tmpRemarks = _stmt.getText(_columnIndexOfRemarks)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              TeacherEntity(_tmpId,_tmpOwnerId,_tmpEmployeeCode,_tmpFullName,_tmpFatherOrSpouseName,_tmpGender,_tmpDateOfBirth,_tmpBloodGroup,_tmpSocialCategory,_tmpStaffCategory,_tmpRole,_tmpDesignation,_tmpDepartment,_tmpQualification,_tmpExperienceYears,_tmpEmploymentType,_tmpJoiningDate,_tmpStatus,_tmpIsClassTeacher,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedSubjects,_tmpBusRouteNo,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpAddress,_tmpTeacherPortalCode,_tmpAadhaarLast4,_tmpSamagraId,_tmpRemarks,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observePendingSyncTeacherCount(): Flow<Int> {
    val _sql: String = "SELECT COUNT(*) FROM teachers WHERE sync_pending = 1"
    return createFlow(__db, false, arrayOf("teachers")) { _connection ->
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

  public override suspend fun getPendingSyncTeachersOnce(): List<TeacherEntity> {
    val _sql: String =
        "SELECT * FROM teachers WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfEmployeeCode: Int = getColumnIndexOrThrow(_stmt, "employee_code")
        val _columnIndexOfFullName: Int = getColumnIndexOrThrow(_stmt, "full_name")
        val _columnIndexOfFatherOrSpouseName: Int = getColumnIndexOrThrow(_stmt,
            "father_or_spouse_name")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfSocialCategory: Int = getColumnIndexOrThrow(_stmt, "social_category")
        val _columnIndexOfStaffCategory: Int = getColumnIndexOrThrow(_stmt, "staff_category")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfDepartment: Int = getColumnIndexOrThrow(_stmt, "department")
        val _columnIndexOfQualification: Int = getColumnIndexOrThrow(_stmt, "qualification")
        val _columnIndexOfExperienceYears: Int = getColumnIndexOrThrow(_stmt, "experience_years")
        val _columnIndexOfEmploymentType: Int = getColumnIndexOrThrow(_stmt, "employment_type")
        val _columnIndexOfJoiningDate: Int = getColumnIndexOrThrow(_stmt, "joining_date")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfIsClassTeacher: Int = getColumnIndexOrThrow(_stmt, "is_class_teacher")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfTeacherPortalCode: Int = getColumnIndexOrThrow(_stmt,
            "teacher_portal_code")
        val _columnIndexOfAadhaarLast4: Int = getColumnIndexOrThrow(_stmt, "aadhaar_last4")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfRemarks: Int = getColumnIndexOrThrow(_stmt, "remarks")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<TeacherEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: TeacherEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpEmployeeCode: String
          _tmpEmployeeCode = _stmt.getText(_columnIndexOfEmployeeCode)
          val _tmpFullName: String
          _tmpFullName = _stmt.getText(_columnIndexOfFullName)
          val _tmpFatherOrSpouseName: String
          _tmpFatherOrSpouseName = _stmt.getText(_columnIndexOfFatherOrSpouseName)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpSocialCategory: String
          _tmpSocialCategory = _stmt.getText(_columnIndexOfSocialCategory)
          val _tmpStaffCategory: String
          _tmpStaffCategory = _stmt.getText(_columnIndexOfStaffCategory)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpDepartment: String
          _tmpDepartment = _stmt.getText(_columnIndexOfDepartment)
          val _tmpQualification: String
          _tmpQualification = _stmt.getText(_columnIndexOfQualification)
          val _tmpExperienceYears: Int
          _tmpExperienceYears = _stmt.getLong(_columnIndexOfExperienceYears).toInt()
          val _tmpEmploymentType: String
          _tmpEmploymentType = _stmt.getText(_columnIndexOfEmploymentType)
          val _tmpJoiningDate: String
          _tmpJoiningDate = _stmt.getText(_columnIndexOfJoiningDate)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpIsClassTeacher: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsClassTeacher).toInt()
          _tmpIsClassTeacher = _tmp != 0
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedSubjects: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpTeacherPortalCode: String
          _tmpTeacherPortalCode = _stmt.getText(_columnIndexOfTeacherPortalCode)
          val _tmpAadhaarLast4: String
          _tmpAadhaarLast4 = _stmt.getText(_columnIndexOfAadhaarLast4)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpRemarks: String
          _tmpRemarks = _stmt.getText(_columnIndexOfRemarks)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              TeacherEntity(_tmpId,_tmpOwnerId,_tmpEmployeeCode,_tmpFullName,_tmpFatherOrSpouseName,_tmpGender,_tmpDateOfBirth,_tmpBloodGroup,_tmpSocialCategory,_tmpStaffCategory,_tmpRole,_tmpDesignation,_tmpDepartment,_tmpQualification,_tmpExperienceYears,_tmpEmploymentType,_tmpJoiningDate,_tmpStatus,_tmpIsClassTeacher,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedSubjects,_tmpBusRouteNo,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpAddress,_tmpTeacherPortalCode,_tmpAadhaarLast4,_tmpSamagraId,_tmpRemarks,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getPendingSyncTeacherIds(): List<String> {
    val _sql: String = "SELECT id FROM teachers WHERE sync_pending = 1"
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

  public override suspend fun getTeacherById(teacherId: String): TeacherEntity? {
    val _sql: String = "SELECT * FROM teachers WHERE id = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, teacherId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfEmployeeCode: Int = getColumnIndexOrThrow(_stmt, "employee_code")
        val _columnIndexOfFullName: Int = getColumnIndexOrThrow(_stmt, "full_name")
        val _columnIndexOfFatherOrSpouseName: Int = getColumnIndexOrThrow(_stmt,
            "father_or_spouse_name")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfSocialCategory: Int = getColumnIndexOrThrow(_stmt, "social_category")
        val _columnIndexOfStaffCategory: Int = getColumnIndexOrThrow(_stmt, "staff_category")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfDepartment: Int = getColumnIndexOrThrow(_stmt, "department")
        val _columnIndexOfQualification: Int = getColumnIndexOrThrow(_stmt, "qualification")
        val _columnIndexOfExperienceYears: Int = getColumnIndexOrThrow(_stmt, "experience_years")
        val _columnIndexOfEmploymentType: Int = getColumnIndexOrThrow(_stmt, "employment_type")
        val _columnIndexOfJoiningDate: Int = getColumnIndexOrThrow(_stmt, "joining_date")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfIsClassTeacher: Int = getColumnIndexOrThrow(_stmt, "is_class_teacher")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfTeacherPortalCode: Int = getColumnIndexOrThrow(_stmt,
            "teacher_portal_code")
        val _columnIndexOfAadhaarLast4: Int = getColumnIndexOrThrow(_stmt, "aadhaar_last4")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfRemarks: Int = getColumnIndexOrThrow(_stmt, "remarks")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: TeacherEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpEmployeeCode: String
          _tmpEmployeeCode = _stmt.getText(_columnIndexOfEmployeeCode)
          val _tmpFullName: String
          _tmpFullName = _stmt.getText(_columnIndexOfFullName)
          val _tmpFatherOrSpouseName: String
          _tmpFatherOrSpouseName = _stmt.getText(_columnIndexOfFatherOrSpouseName)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpSocialCategory: String
          _tmpSocialCategory = _stmt.getText(_columnIndexOfSocialCategory)
          val _tmpStaffCategory: String
          _tmpStaffCategory = _stmt.getText(_columnIndexOfStaffCategory)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpDepartment: String
          _tmpDepartment = _stmt.getText(_columnIndexOfDepartment)
          val _tmpQualification: String
          _tmpQualification = _stmt.getText(_columnIndexOfQualification)
          val _tmpExperienceYears: Int
          _tmpExperienceYears = _stmt.getLong(_columnIndexOfExperienceYears).toInt()
          val _tmpEmploymentType: String
          _tmpEmploymentType = _stmt.getText(_columnIndexOfEmploymentType)
          val _tmpJoiningDate: String
          _tmpJoiningDate = _stmt.getText(_columnIndexOfJoiningDate)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpIsClassTeacher: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsClassTeacher).toInt()
          _tmpIsClassTeacher = _tmp != 0
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedSubjects: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpTeacherPortalCode: String
          _tmpTeacherPortalCode = _stmt.getText(_columnIndexOfTeacherPortalCode)
          val _tmpAadhaarLast4: String
          _tmpAadhaarLast4 = _stmt.getText(_columnIndexOfAadhaarLast4)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpRemarks: String
          _tmpRemarks = _stmt.getText(_columnIndexOfRemarks)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              TeacherEntity(_tmpId,_tmpOwnerId,_tmpEmployeeCode,_tmpFullName,_tmpFatherOrSpouseName,_tmpGender,_tmpDateOfBirth,_tmpBloodGroup,_tmpSocialCategory,_tmpStaffCategory,_tmpRole,_tmpDesignation,_tmpDepartment,_tmpQualification,_tmpExperienceYears,_tmpEmploymentType,_tmpJoiningDate,_tmpStatus,_tmpIsClassTeacher,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedSubjects,_tmpBusRouteNo,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpAddress,_tmpTeacherPortalCode,_tmpAadhaarLast4,_tmpSamagraId,_tmpRemarks,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getTeacherByEmployeeCode(employeeCode: String): TeacherEntity? {
    val _sql: String = "SELECT * FROM teachers WHERE employee_code = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, employeeCode)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfEmployeeCode: Int = getColumnIndexOrThrow(_stmt, "employee_code")
        val _columnIndexOfFullName: Int = getColumnIndexOrThrow(_stmt, "full_name")
        val _columnIndexOfFatherOrSpouseName: Int = getColumnIndexOrThrow(_stmt,
            "father_or_spouse_name")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfSocialCategory: Int = getColumnIndexOrThrow(_stmt, "social_category")
        val _columnIndexOfStaffCategory: Int = getColumnIndexOrThrow(_stmt, "staff_category")
        val _columnIndexOfRole: Int = getColumnIndexOrThrow(_stmt, "role")
        val _columnIndexOfDesignation: Int = getColumnIndexOrThrow(_stmt, "designation")
        val _columnIndexOfDepartment: Int = getColumnIndexOrThrow(_stmt, "department")
        val _columnIndexOfQualification: Int = getColumnIndexOrThrow(_stmt, "qualification")
        val _columnIndexOfExperienceYears: Int = getColumnIndexOrThrow(_stmt, "experience_years")
        val _columnIndexOfEmploymentType: Int = getColumnIndexOrThrow(_stmt, "employment_type")
        val _columnIndexOfJoiningDate: Int = getColumnIndexOrThrow(_stmt, "joining_date")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfIsClassTeacher: Int = getColumnIndexOrThrow(_stmt, "is_class_teacher")
        val _columnIndexOfAssignedClass: Int = getColumnIndexOrThrow(_stmt, "assigned_class")
        val _columnIndexOfAssignedSection: Int = getColumnIndexOrThrow(_stmt, "assigned_section")
        val _columnIndexOfAssignedSubjects: Int = getColumnIndexOrThrow(_stmt, "assigned_subjects")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfTeacherPortalCode: Int = getColumnIndexOrThrow(_stmt,
            "teacher_portal_code")
        val _columnIndexOfAadhaarLast4: Int = getColumnIndexOrThrow(_stmt, "aadhaar_last4")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfRemarks: Int = getColumnIndexOrThrow(_stmt, "remarks")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: TeacherEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpEmployeeCode: String
          _tmpEmployeeCode = _stmt.getText(_columnIndexOfEmployeeCode)
          val _tmpFullName: String
          _tmpFullName = _stmt.getText(_columnIndexOfFullName)
          val _tmpFatherOrSpouseName: String
          _tmpFatherOrSpouseName = _stmt.getText(_columnIndexOfFatherOrSpouseName)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpSocialCategory: String
          _tmpSocialCategory = _stmt.getText(_columnIndexOfSocialCategory)
          val _tmpStaffCategory: String
          _tmpStaffCategory = _stmt.getText(_columnIndexOfStaffCategory)
          val _tmpRole: String
          _tmpRole = _stmt.getText(_columnIndexOfRole)
          val _tmpDesignation: String
          _tmpDesignation = _stmt.getText(_columnIndexOfDesignation)
          val _tmpDepartment: String
          _tmpDepartment = _stmt.getText(_columnIndexOfDepartment)
          val _tmpQualification: String
          _tmpQualification = _stmt.getText(_columnIndexOfQualification)
          val _tmpExperienceYears: Int
          _tmpExperienceYears = _stmt.getLong(_columnIndexOfExperienceYears).toInt()
          val _tmpEmploymentType: String
          _tmpEmploymentType = _stmt.getText(_columnIndexOfEmploymentType)
          val _tmpJoiningDate: String
          _tmpJoiningDate = _stmt.getText(_columnIndexOfJoiningDate)
          val _tmpStatus: String
          _tmpStatus = _stmt.getText(_columnIndexOfStatus)
          val _tmpIsClassTeacher: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsClassTeacher).toInt()
          _tmpIsClassTeacher = _tmp != 0
          val _tmpAssignedClass: String
          _tmpAssignedClass = _stmt.getText(_columnIndexOfAssignedClass)
          val _tmpAssignedSection: String
          _tmpAssignedSection = _stmt.getText(_columnIndexOfAssignedSection)
          val _tmpAssignedSubjects: List<String>
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfAssignedSubjects)
          _tmpAssignedSubjects = __schoolLocalTypeConverters.toStringList(_tmp_1)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpTeacherPortalCode: String
          _tmpTeacherPortalCode = _stmt.getText(_columnIndexOfTeacherPortalCode)
          val _tmpAadhaarLast4: String
          _tmpAadhaarLast4 = _stmt.getText(_columnIndexOfAadhaarLast4)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpRemarks: String
          _tmpRemarks = _stmt.getText(_columnIndexOfRemarks)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp_2 != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              TeacherEntity(_tmpId,_tmpOwnerId,_tmpEmployeeCode,_tmpFullName,_tmpFatherOrSpouseName,_tmpGender,_tmpDateOfBirth,_tmpBloodGroup,_tmpSocialCategory,_tmpStaffCategory,_tmpRole,_tmpDesignation,_tmpDepartment,_tmpQualification,_tmpExperienceYears,_tmpEmploymentType,_tmpJoiningDate,_tmpStatus,_tmpIsClassTeacher,_tmpAssignedClass,_tmpAssignedSection,_tmpAssignedSubjects,_tmpBusRouteNo,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpAddress,_tmpTeacherPortalCode,_tmpAadhaarLast4,_tmpSamagraId,_tmpRemarks,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun countTeachers(): Int {
    val _sql: String = "SELECT COUNT(*) FROM teachers"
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

  public override suspend fun markTeacherSynced(teacherId: String, syncedAtMillis: Long) {
    val _sql: String =
        "UPDATE teachers SET sync_pending = 0, last_synced_at_millis = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, syncedAtMillis)
        _argIndex = 2
        _stmt.bindText(_argIndex, teacherId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteTeacherById(teacherId: String) {
    val _sql: String = "DELETE FROM teachers WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, teacherId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearSyncedTeachers() {
    val _sql: String = "DELETE FROM teachers WHERE sync_pending = 0"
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
