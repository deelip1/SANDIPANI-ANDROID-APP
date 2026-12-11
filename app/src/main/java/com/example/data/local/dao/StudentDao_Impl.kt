package com.example.`data`.local.dao

import androidx.room.EntityDeleteOrUpdateAdapter
import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.appendPlaceholders
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.example.`data`.local.entities.StudentEntity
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
import kotlin.text.StringBuilder
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class StudentDao_Impl(
  __db: RoomDatabase,
) : StudentDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfStudentEntity: EntityInsertAdapter<StudentEntity>

  private val __updateAdapterOfStudentEntity: EntityDeleteOrUpdateAdapter<StudentEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfStudentEntity = object : EntityInsertAdapter<StudentEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `students` (`id`,`owner_id`,`academic_session`,`scholar_no`,`roll_no`,`name`,`father_name`,`mother_name`,`date_of_birth`,`gender`,`category`,`blood_group`,`class_name`,`section`,`student_status`,`bus_route_no`,`transport_mode`,`previous_school`,`mobile_number`,`alternate_mobile`,`email`,`village_name`,`address`,`aadhaar_number`,`pen_number`,`samagra_id`,`apaar_id`,`udise_status`,`edu_portal_status`,`updated_by_uid`,`updated_by_name`,`sync_pending`,`last_synced_at_millis`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: StudentEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.ownerId)
        statement.bindText(3, entity.academicSession)
        statement.bindText(4, entity.scholarNo)
        statement.bindText(5, entity.rollNo)
        statement.bindText(6, entity.name)
        statement.bindText(7, entity.fatherName)
        statement.bindText(8, entity.motherName)
        statement.bindText(9, entity.dateOfBirth)
        statement.bindText(10, entity.gender)
        statement.bindText(11, entity.category)
        statement.bindText(12, entity.bloodGroup)
        statement.bindText(13, entity.className)
        statement.bindText(14, entity.section)
        statement.bindText(15, entity.studentStatus)
        statement.bindText(16, entity.busRouteNo)
        statement.bindText(17, entity.transportMode)
        statement.bindText(18, entity.previousSchool)
        statement.bindText(19, entity.mobileNumber)
        statement.bindText(20, entity.alternateMobile)
        statement.bindText(21, entity.email)
        statement.bindText(22, entity.villageName)
        statement.bindText(23, entity.address)
        statement.bindText(24, entity.aadhaarNumber)
        statement.bindText(25, entity.penNumber)
        statement.bindText(26, entity.samagraId)
        statement.bindText(27, entity.apaarId)
        statement.bindText(28, entity.udiseStatus)
        statement.bindText(29, entity.eduPortalStatus)
        statement.bindText(30, entity.updatedByUid)
        statement.bindText(31, entity.updatedByName)
        val _tmp: Int = if (entity.syncPending) 1 else 0
        statement.bindLong(32, _tmp.toLong())
        statement.bindLong(33, entity.lastSyncedAtMillis)
      }
    }
    this.__updateAdapterOfStudentEntity = object : EntityDeleteOrUpdateAdapter<StudentEntity>() {
      protected override fun createQuery(): String =
          "UPDATE OR ABORT `students` SET `id` = ?,`owner_id` = ?,`academic_session` = ?,`scholar_no` = ?,`roll_no` = ?,`name` = ?,`father_name` = ?,`mother_name` = ?,`date_of_birth` = ?,`gender` = ?,`category` = ?,`blood_group` = ?,`class_name` = ?,`section` = ?,`student_status` = ?,`bus_route_no` = ?,`transport_mode` = ?,`previous_school` = ?,`mobile_number` = ?,`alternate_mobile` = ?,`email` = ?,`village_name` = ?,`address` = ?,`aadhaar_number` = ?,`pen_number` = ?,`samagra_id` = ?,`apaar_id` = ?,`udise_status` = ?,`edu_portal_status` = ?,`updated_by_uid` = ?,`updated_by_name` = ?,`sync_pending` = ?,`last_synced_at_millis` = ? WHERE `id` = ?"

      protected override fun bind(statement: SQLiteStatement, entity: StudentEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.ownerId)
        statement.bindText(3, entity.academicSession)
        statement.bindText(4, entity.scholarNo)
        statement.bindText(5, entity.rollNo)
        statement.bindText(6, entity.name)
        statement.bindText(7, entity.fatherName)
        statement.bindText(8, entity.motherName)
        statement.bindText(9, entity.dateOfBirth)
        statement.bindText(10, entity.gender)
        statement.bindText(11, entity.category)
        statement.bindText(12, entity.bloodGroup)
        statement.bindText(13, entity.className)
        statement.bindText(14, entity.section)
        statement.bindText(15, entity.studentStatus)
        statement.bindText(16, entity.busRouteNo)
        statement.bindText(17, entity.transportMode)
        statement.bindText(18, entity.previousSchool)
        statement.bindText(19, entity.mobileNumber)
        statement.bindText(20, entity.alternateMobile)
        statement.bindText(21, entity.email)
        statement.bindText(22, entity.villageName)
        statement.bindText(23, entity.address)
        statement.bindText(24, entity.aadhaarNumber)
        statement.bindText(25, entity.penNumber)
        statement.bindText(26, entity.samagraId)
        statement.bindText(27, entity.apaarId)
        statement.bindText(28, entity.udiseStatus)
        statement.bindText(29, entity.eduPortalStatus)
        statement.bindText(30, entity.updatedByUid)
        statement.bindText(31, entity.updatedByName)
        val _tmp: Int = if (entity.syncPending) 1 else 0
        statement.bindLong(32, _tmp.toLong())
        statement.bindLong(33, entity.lastSyncedAtMillis)
        statement.bindText(34, entity.id)
      }
    }
  }

  public override suspend fun upsertStudent(student: StudentEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfStudentEntity.insert(_connection, student)
  }

  public override suspend fun upsertStudents(students: List<StudentEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfStudentEntity.insert(_connection, students)
  }

  public override suspend fun updateStudent(student: StudentEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __updateAdapterOfStudentEntity.handle(_connection, student)
  }

  public override fun observeAllStudents(): Flow<List<StudentEntity>> {
    val _sql: String =
        "SELECT * FROM students ORDER BY class_name ASC, section ASC, roll_no ASC, name ASC"
    return createFlow(__db, false, arrayOf("students")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfScholarNo: Int = getColumnIndexOrThrow(_stmt, "scholar_no")
        val _columnIndexOfRollNo: Int = getColumnIndexOrThrow(_stmt, "roll_no")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfFatherName: Int = getColumnIndexOrThrow(_stmt, "father_name")
        val _columnIndexOfMotherName: Int = getColumnIndexOrThrow(_stmt, "mother_name")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSection: Int = getColumnIndexOrThrow(_stmt, "section")
        val _columnIndexOfStudentStatus: Int = getColumnIndexOrThrow(_stmt, "student_status")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfTransportMode: Int = getColumnIndexOrThrow(_stmt, "transport_mode")
        val _columnIndexOfPreviousSchool: Int = getColumnIndexOrThrow(_stmt, "previous_school")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfVillageName: Int = getColumnIndexOrThrow(_stmt, "village_name")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfAadhaarNumber: Int = getColumnIndexOrThrow(_stmt, "aadhaar_number")
        val _columnIndexOfPenNumber: Int = getColumnIndexOrThrow(_stmt, "pen_number")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfApaarId: Int = getColumnIndexOrThrow(_stmt, "apaar_id")
        val _columnIndexOfUdiseStatus: Int = getColumnIndexOrThrow(_stmt, "udise_status")
        val _columnIndexOfEduPortalStatus: Int = getColumnIndexOrThrow(_stmt, "edu_portal_status")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<StudentEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: StudentEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpScholarNo: String
          _tmpScholarNo = _stmt.getText(_columnIndexOfScholarNo)
          val _tmpRollNo: String
          _tmpRollNo = _stmt.getText(_columnIndexOfRollNo)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpFatherName: String
          _tmpFatherName = _stmt.getText(_columnIndexOfFatherName)
          val _tmpMotherName: String
          _tmpMotherName = _stmt.getText(_columnIndexOfMotherName)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSection: String
          _tmpSection = _stmt.getText(_columnIndexOfSection)
          val _tmpStudentStatus: String
          _tmpStudentStatus = _stmt.getText(_columnIndexOfStudentStatus)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpTransportMode: String
          _tmpTransportMode = _stmt.getText(_columnIndexOfTransportMode)
          val _tmpPreviousSchool: String
          _tmpPreviousSchool = _stmt.getText(_columnIndexOfPreviousSchool)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpVillageName: String
          _tmpVillageName = _stmt.getText(_columnIndexOfVillageName)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpAadhaarNumber: String
          _tmpAadhaarNumber = _stmt.getText(_columnIndexOfAadhaarNumber)
          val _tmpPenNumber: String
          _tmpPenNumber = _stmt.getText(_columnIndexOfPenNumber)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpApaarId: String
          _tmpApaarId = _stmt.getText(_columnIndexOfApaarId)
          val _tmpUdiseStatus: String
          _tmpUdiseStatus = _stmt.getText(_columnIndexOfUdiseStatus)
          val _tmpEduPortalStatus: String
          _tmpEduPortalStatus = _stmt.getText(_columnIndexOfEduPortalStatus)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              StudentEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpScholarNo,_tmpRollNo,_tmpName,_tmpFatherName,_tmpMotherName,_tmpDateOfBirth,_tmpGender,_tmpCategory,_tmpBloodGroup,_tmpClassName,_tmpSection,_tmpStudentStatus,_tmpBusRouteNo,_tmpTransportMode,_tmpPreviousSchool,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpVillageName,_tmpAddress,_tmpAadhaarNumber,_tmpPenNumber,_tmpSamagraId,_tmpApaarId,_tmpUdiseStatus,_tmpEduPortalStatus,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeStudentsByClass(className: String, section: String):
      Flow<List<StudentEntity>> {
    val _sql: String =
        "SELECT * FROM students WHERE class_name = ? AND (? = '' OR section = ?) ORDER BY roll_no ASC, name ASC"
    return createFlow(__db, false, arrayOf("students")) { _connection ->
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
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfScholarNo: Int = getColumnIndexOrThrow(_stmt, "scholar_no")
        val _columnIndexOfRollNo: Int = getColumnIndexOrThrow(_stmt, "roll_no")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfFatherName: Int = getColumnIndexOrThrow(_stmt, "father_name")
        val _columnIndexOfMotherName: Int = getColumnIndexOrThrow(_stmt, "mother_name")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSection: Int = getColumnIndexOrThrow(_stmt, "section")
        val _columnIndexOfStudentStatus: Int = getColumnIndexOrThrow(_stmt, "student_status")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfTransportMode: Int = getColumnIndexOrThrow(_stmt, "transport_mode")
        val _columnIndexOfPreviousSchool: Int = getColumnIndexOrThrow(_stmt, "previous_school")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfVillageName: Int = getColumnIndexOrThrow(_stmt, "village_name")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfAadhaarNumber: Int = getColumnIndexOrThrow(_stmt, "aadhaar_number")
        val _columnIndexOfPenNumber: Int = getColumnIndexOrThrow(_stmt, "pen_number")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfApaarId: Int = getColumnIndexOrThrow(_stmt, "apaar_id")
        val _columnIndexOfUdiseStatus: Int = getColumnIndexOrThrow(_stmt, "udise_status")
        val _columnIndexOfEduPortalStatus: Int = getColumnIndexOrThrow(_stmt, "edu_portal_status")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<StudentEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: StudentEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpScholarNo: String
          _tmpScholarNo = _stmt.getText(_columnIndexOfScholarNo)
          val _tmpRollNo: String
          _tmpRollNo = _stmt.getText(_columnIndexOfRollNo)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpFatherName: String
          _tmpFatherName = _stmt.getText(_columnIndexOfFatherName)
          val _tmpMotherName: String
          _tmpMotherName = _stmt.getText(_columnIndexOfMotherName)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSection: String
          _tmpSection = _stmt.getText(_columnIndexOfSection)
          val _tmpStudentStatus: String
          _tmpStudentStatus = _stmt.getText(_columnIndexOfStudentStatus)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpTransportMode: String
          _tmpTransportMode = _stmt.getText(_columnIndexOfTransportMode)
          val _tmpPreviousSchool: String
          _tmpPreviousSchool = _stmt.getText(_columnIndexOfPreviousSchool)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpVillageName: String
          _tmpVillageName = _stmt.getText(_columnIndexOfVillageName)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpAadhaarNumber: String
          _tmpAadhaarNumber = _stmt.getText(_columnIndexOfAadhaarNumber)
          val _tmpPenNumber: String
          _tmpPenNumber = _stmt.getText(_columnIndexOfPenNumber)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpApaarId: String
          _tmpApaarId = _stmt.getText(_columnIndexOfApaarId)
          val _tmpUdiseStatus: String
          _tmpUdiseStatus = _stmt.getText(_columnIndexOfUdiseStatus)
          val _tmpEduPortalStatus: String
          _tmpEduPortalStatus = _stmt.getText(_columnIndexOfEduPortalStatus)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              StudentEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpScholarNo,_tmpRollNo,_tmpName,_tmpFatherName,_tmpMotherName,_tmpDateOfBirth,_tmpGender,_tmpCategory,_tmpBloodGroup,_tmpClassName,_tmpSection,_tmpStudentStatus,_tmpBusRouteNo,_tmpTransportMode,_tmpPreviousSchool,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpVillageName,_tmpAddress,_tmpAadhaarNumber,_tmpPenNumber,_tmpSamagraId,_tmpApaarId,_tmpUdiseStatus,_tmpEduPortalStatus,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeStudentsByClasses(classNames: List<String>):
      Flow<List<StudentEntity>> {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("SELECT * FROM students WHERE class_name IN (")
    val _inputSize: Int = classNames.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(") ORDER BY class_name ASC, section ASC, roll_no ASC, name ASC")
    val _sql: String = _stringBuilder.toString()
    return createFlow(__db, false, arrayOf("students")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        for (_item: String in classNames) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfScholarNo: Int = getColumnIndexOrThrow(_stmt, "scholar_no")
        val _columnIndexOfRollNo: Int = getColumnIndexOrThrow(_stmt, "roll_no")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfFatherName: Int = getColumnIndexOrThrow(_stmt, "father_name")
        val _columnIndexOfMotherName: Int = getColumnIndexOrThrow(_stmt, "mother_name")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSection: Int = getColumnIndexOrThrow(_stmt, "section")
        val _columnIndexOfStudentStatus: Int = getColumnIndexOrThrow(_stmt, "student_status")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfTransportMode: Int = getColumnIndexOrThrow(_stmt, "transport_mode")
        val _columnIndexOfPreviousSchool: Int = getColumnIndexOrThrow(_stmt, "previous_school")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfVillageName: Int = getColumnIndexOrThrow(_stmt, "village_name")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfAadhaarNumber: Int = getColumnIndexOrThrow(_stmt, "aadhaar_number")
        val _columnIndexOfPenNumber: Int = getColumnIndexOrThrow(_stmt, "pen_number")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfApaarId: Int = getColumnIndexOrThrow(_stmt, "apaar_id")
        val _columnIndexOfUdiseStatus: Int = getColumnIndexOrThrow(_stmt, "udise_status")
        val _columnIndexOfEduPortalStatus: Int = getColumnIndexOrThrow(_stmt, "edu_portal_status")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<StudentEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item_1: StudentEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpScholarNo: String
          _tmpScholarNo = _stmt.getText(_columnIndexOfScholarNo)
          val _tmpRollNo: String
          _tmpRollNo = _stmt.getText(_columnIndexOfRollNo)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpFatherName: String
          _tmpFatherName = _stmt.getText(_columnIndexOfFatherName)
          val _tmpMotherName: String
          _tmpMotherName = _stmt.getText(_columnIndexOfMotherName)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSection: String
          _tmpSection = _stmt.getText(_columnIndexOfSection)
          val _tmpStudentStatus: String
          _tmpStudentStatus = _stmt.getText(_columnIndexOfStudentStatus)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpTransportMode: String
          _tmpTransportMode = _stmt.getText(_columnIndexOfTransportMode)
          val _tmpPreviousSchool: String
          _tmpPreviousSchool = _stmt.getText(_columnIndexOfPreviousSchool)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpVillageName: String
          _tmpVillageName = _stmt.getText(_columnIndexOfVillageName)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpAadhaarNumber: String
          _tmpAadhaarNumber = _stmt.getText(_columnIndexOfAadhaarNumber)
          val _tmpPenNumber: String
          _tmpPenNumber = _stmt.getText(_columnIndexOfPenNumber)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpApaarId: String
          _tmpApaarId = _stmt.getText(_columnIndexOfApaarId)
          val _tmpUdiseStatus: String
          _tmpUdiseStatus = _stmt.getText(_columnIndexOfUdiseStatus)
          val _tmpEduPortalStatus: String
          _tmpEduPortalStatus = _stmt.getText(_columnIndexOfEduPortalStatus)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item_1 =
              StudentEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpScholarNo,_tmpRollNo,_tmpName,_tmpFatherName,_tmpMotherName,_tmpDateOfBirth,_tmpGender,_tmpCategory,_tmpBloodGroup,_tmpClassName,_tmpSection,_tmpStudentStatus,_tmpBusRouteNo,_tmpTransportMode,_tmpPreviousSchool,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpVillageName,_tmpAddress,_tmpAadhaarNumber,_tmpPenNumber,_tmpSamagraId,_tmpApaarId,_tmpUdiseStatus,_tmpEduPortalStatus,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item_1)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeStudentById(studentId: String): Flow<StudentEntity?> {
    val _sql: String = "SELECT * FROM students WHERE id = ? LIMIT 1"
    return createFlow(__db, false, arrayOf("students")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, studentId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfScholarNo: Int = getColumnIndexOrThrow(_stmt, "scholar_no")
        val _columnIndexOfRollNo: Int = getColumnIndexOrThrow(_stmt, "roll_no")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfFatherName: Int = getColumnIndexOrThrow(_stmt, "father_name")
        val _columnIndexOfMotherName: Int = getColumnIndexOrThrow(_stmt, "mother_name")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSection: Int = getColumnIndexOrThrow(_stmt, "section")
        val _columnIndexOfStudentStatus: Int = getColumnIndexOrThrow(_stmt, "student_status")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfTransportMode: Int = getColumnIndexOrThrow(_stmt, "transport_mode")
        val _columnIndexOfPreviousSchool: Int = getColumnIndexOrThrow(_stmt, "previous_school")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfVillageName: Int = getColumnIndexOrThrow(_stmt, "village_name")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfAadhaarNumber: Int = getColumnIndexOrThrow(_stmt, "aadhaar_number")
        val _columnIndexOfPenNumber: Int = getColumnIndexOrThrow(_stmt, "pen_number")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfApaarId: Int = getColumnIndexOrThrow(_stmt, "apaar_id")
        val _columnIndexOfUdiseStatus: Int = getColumnIndexOrThrow(_stmt, "udise_status")
        val _columnIndexOfEduPortalStatus: Int = getColumnIndexOrThrow(_stmt, "edu_portal_status")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: StudentEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpScholarNo: String
          _tmpScholarNo = _stmt.getText(_columnIndexOfScholarNo)
          val _tmpRollNo: String
          _tmpRollNo = _stmt.getText(_columnIndexOfRollNo)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpFatherName: String
          _tmpFatherName = _stmt.getText(_columnIndexOfFatherName)
          val _tmpMotherName: String
          _tmpMotherName = _stmt.getText(_columnIndexOfMotherName)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSection: String
          _tmpSection = _stmt.getText(_columnIndexOfSection)
          val _tmpStudentStatus: String
          _tmpStudentStatus = _stmt.getText(_columnIndexOfStudentStatus)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpTransportMode: String
          _tmpTransportMode = _stmt.getText(_columnIndexOfTransportMode)
          val _tmpPreviousSchool: String
          _tmpPreviousSchool = _stmt.getText(_columnIndexOfPreviousSchool)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpVillageName: String
          _tmpVillageName = _stmt.getText(_columnIndexOfVillageName)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpAadhaarNumber: String
          _tmpAadhaarNumber = _stmt.getText(_columnIndexOfAadhaarNumber)
          val _tmpPenNumber: String
          _tmpPenNumber = _stmt.getText(_columnIndexOfPenNumber)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpApaarId: String
          _tmpApaarId = _stmt.getText(_columnIndexOfApaarId)
          val _tmpUdiseStatus: String
          _tmpUdiseStatus = _stmt.getText(_columnIndexOfUdiseStatus)
          val _tmpEduPortalStatus: String
          _tmpEduPortalStatus = _stmt.getText(_columnIndexOfEduPortalStatus)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              StudentEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpScholarNo,_tmpRollNo,_tmpName,_tmpFatherName,_tmpMotherName,_tmpDateOfBirth,_tmpGender,_tmpCategory,_tmpBloodGroup,_tmpClassName,_tmpSection,_tmpStudentStatus,_tmpBusRouteNo,_tmpTransportMode,_tmpPreviousSchool,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpVillageName,_tmpAddress,_tmpAadhaarNumber,_tmpPenNumber,_tmpSamagraId,_tmpApaarId,_tmpUdiseStatus,_tmpEduPortalStatus,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun searchStudents(query: String): Flow<List<StudentEntity>> {
    val _sql: String =
        "SELECT * FROM students WHERE name LIKE '%' || ? || '%' OR roll_no LIKE '%' || ? || '%' OR class_name LIKE '%' || ? || '%' OR scholar_no LIKE '%' || ? || '%' OR mobile_number LIKE '%' || ? || '%' OR alternate_mobile LIKE '%' || ? || '%' OR email LIKE '%' || ? || '%' OR father_name LIKE '%' || ? || '%' OR village_name LIKE '%' || ? || '%' OR address LIKE '%' || ? || '%' ORDER BY class_name ASC, section ASC, roll_no ASC, name ASC"
    return createFlow(__db, false, arrayOf("students")) { _connection ->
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
        _argIndex = 5
        _stmt.bindText(_argIndex, query)
        _argIndex = 6
        _stmt.bindText(_argIndex, query)
        _argIndex = 7
        _stmt.bindText(_argIndex, query)
        _argIndex = 8
        _stmt.bindText(_argIndex, query)
        _argIndex = 9
        _stmt.bindText(_argIndex, query)
        _argIndex = 10
        _stmt.bindText(_argIndex, query)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfScholarNo: Int = getColumnIndexOrThrow(_stmt, "scholar_no")
        val _columnIndexOfRollNo: Int = getColumnIndexOrThrow(_stmt, "roll_no")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfFatherName: Int = getColumnIndexOrThrow(_stmt, "father_name")
        val _columnIndexOfMotherName: Int = getColumnIndexOrThrow(_stmt, "mother_name")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSection: Int = getColumnIndexOrThrow(_stmt, "section")
        val _columnIndexOfStudentStatus: Int = getColumnIndexOrThrow(_stmt, "student_status")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfTransportMode: Int = getColumnIndexOrThrow(_stmt, "transport_mode")
        val _columnIndexOfPreviousSchool: Int = getColumnIndexOrThrow(_stmt, "previous_school")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfVillageName: Int = getColumnIndexOrThrow(_stmt, "village_name")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfAadhaarNumber: Int = getColumnIndexOrThrow(_stmt, "aadhaar_number")
        val _columnIndexOfPenNumber: Int = getColumnIndexOrThrow(_stmt, "pen_number")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfApaarId: Int = getColumnIndexOrThrow(_stmt, "apaar_id")
        val _columnIndexOfUdiseStatus: Int = getColumnIndexOrThrow(_stmt, "udise_status")
        val _columnIndexOfEduPortalStatus: Int = getColumnIndexOrThrow(_stmt, "edu_portal_status")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<StudentEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: StudentEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpScholarNo: String
          _tmpScholarNo = _stmt.getText(_columnIndexOfScholarNo)
          val _tmpRollNo: String
          _tmpRollNo = _stmt.getText(_columnIndexOfRollNo)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpFatherName: String
          _tmpFatherName = _stmt.getText(_columnIndexOfFatherName)
          val _tmpMotherName: String
          _tmpMotherName = _stmt.getText(_columnIndexOfMotherName)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSection: String
          _tmpSection = _stmt.getText(_columnIndexOfSection)
          val _tmpStudentStatus: String
          _tmpStudentStatus = _stmt.getText(_columnIndexOfStudentStatus)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpTransportMode: String
          _tmpTransportMode = _stmt.getText(_columnIndexOfTransportMode)
          val _tmpPreviousSchool: String
          _tmpPreviousSchool = _stmt.getText(_columnIndexOfPreviousSchool)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpVillageName: String
          _tmpVillageName = _stmt.getText(_columnIndexOfVillageName)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpAadhaarNumber: String
          _tmpAadhaarNumber = _stmt.getText(_columnIndexOfAadhaarNumber)
          val _tmpPenNumber: String
          _tmpPenNumber = _stmt.getText(_columnIndexOfPenNumber)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpApaarId: String
          _tmpApaarId = _stmt.getText(_columnIndexOfApaarId)
          val _tmpUdiseStatus: String
          _tmpUdiseStatus = _stmt.getText(_columnIndexOfUdiseStatus)
          val _tmpEduPortalStatus: String
          _tmpEduPortalStatus = _stmt.getText(_columnIndexOfEduPortalStatus)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              StudentEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpScholarNo,_tmpRollNo,_tmpName,_tmpFatherName,_tmpMotherName,_tmpDateOfBirth,_tmpGender,_tmpCategory,_tmpBloodGroup,_tmpClassName,_tmpSection,_tmpStudentStatus,_tmpBusRouteNo,_tmpTransportMode,_tmpPreviousSchool,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpVillageName,_tmpAddress,_tmpAadhaarNumber,_tmpPenNumber,_tmpSamagraId,_tmpApaarId,_tmpUdiseStatus,_tmpEduPortalStatus,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observePendingSyncStudents(): Flow<List<StudentEntity>> {
    val _sql: String =
        "SELECT * FROM students WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC"
    return createFlow(__db, false, arrayOf("students")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfScholarNo: Int = getColumnIndexOrThrow(_stmt, "scholar_no")
        val _columnIndexOfRollNo: Int = getColumnIndexOrThrow(_stmt, "roll_no")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfFatherName: Int = getColumnIndexOrThrow(_stmt, "father_name")
        val _columnIndexOfMotherName: Int = getColumnIndexOrThrow(_stmt, "mother_name")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSection: Int = getColumnIndexOrThrow(_stmt, "section")
        val _columnIndexOfStudentStatus: Int = getColumnIndexOrThrow(_stmt, "student_status")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfTransportMode: Int = getColumnIndexOrThrow(_stmt, "transport_mode")
        val _columnIndexOfPreviousSchool: Int = getColumnIndexOrThrow(_stmt, "previous_school")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfVillageName: Int = getColumnIndexOrThrow(_stmt, "village_name")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfAadhaarNumber: Int = getColumnIndexOrThrow(_stmt, "aadhaar_number")
        val _columnIndexOfPenNumber: Int = getColumnIndexOrThrow(_stmt, "pen_number")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfApaarId: Int = getColumnIndexOrThrow(_stmt, "apaar_id")
        val _columnIndexOfUdiseStatus: Int = getColumnIndexOrThrow(_stmt, "udise_status")
        val _columnIndexOfEduPortalStatus: Int = getColumnIndexOrThrow(_stmt, "edu_portal_status")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<StudentEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: StudentEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpScholarNo: String
          _tmpScholarNo = _stmt.getText(_columnIndexOfScholarNo)
          val _tmpRollNo: String
          _tmpRollNo = _stmt.getText(_columnIndexOfRollNo)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpFatherName: String
          _tmpFatherName = _stmt.getText(_columnIndexOfFatherName)
          val _tmpMotherName: String
          _tmpMotherName = _stmt.getText(_columnIndexOfMotherName)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSection: String
          _tmpSection = _stmt.getText(_columnIndexOfSection)
          val _tmpStudentStatus: String
          _tmpStudentStatus = _stmt.getText(_columnIndexOfStudentStatus)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpTransportMode: String
          _tmpTransportMode = _stmt.getText(_columnIndexOfTransportMode)
          val _tmpPreviousSchool: String
          _tmpPreviousSchool = _stmt.getText(_columnIndexOfPreviousSchool)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpVillageName: String
          _tmpVillageName = _stmt.getText(_columnIndexOfVillageName)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpAadhaarNumber: String
          _tmpAadhaarNumber = _stmt.getText(_columnIndexOfAadhaarNumber)
          val _tmpPenNumber: String
          _tmpPenNumber = _stmt.getText(_columnIndexOfPenNumber)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpApaarId: String
          _tmpApaarId = _stmt.getText(_columnIndexOfApaarId)
          val _tmpUdiseStatus: String
          _tmpUdiseStatus = _stmt.getText(_columnIndexOfUdiseStatus)
          val _tmpEduPortalStatus: String
          _tmpEduPortalStatus = _stmt.getText(_columnIndexOfEduPortalStatus)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              StudentEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpScholarNo,_tmpRollNo,_tmpName,_tmpFatherName,_tmpMotherName,_tmpDateOfBirth,_tmpGender,_tmpCategory,_tmpBloodGroup,_tmpClassName,_tmpSection,_tmpStudentStatus,_tmpBusRouteNo,_tmpTransportMode,_tmpPreviousSchool,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpVillageName,_tmpAddress,_tmpAadhaarNumber,_tmpPenNumber,_tmpSamagraId,_tmpApaarId,_tmpUdiseStatus,_tmpEduPortalStatus,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observePendingSyncStudentCount(): Flow<Int> {
    val _sql: String = "SELECT COUNT(*) FROM students WHERE sync_pending = 1"
    return createFlow(__db, false, arrayOf("students")) { _connection ->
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

  public override suspend fun getPendingSyncStudentsOnce(): List<StudentEntity> {
    val _sql: String =
        "SELECT * FROM students WHERE sync_pending = 1 ORDER BY last_synced_at_millis ASC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfScholarNo: Int = getColumnIndexOrThrow(_stmt, "scholar_no")
        val _columnIndexOfRollNo: Int = getColumnIndexOrThrow(_stmt, "roll_no")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfFatherName: Int = getColumnIndexOrThrow(_stmt, "father_name")
        val _columnIndexOfMotherName: Int = getColumnIndexOrThrow(_stmt, "mother_name")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSection: Int = getColumnIndexOrThrow(_stmt, "section")
        val _columnIndexOfStudentStatus: Int = getColumnIndexOrThrow(_stmt, "student_status")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfTransportMode: Int = getColumnIndexOrThrow(_stmt, "transport_mode")
        val _columnIndexOfPreviousSchool: Int = getColumnIndexOrThrow(_stmt, "previous_school")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfVillageName: Int = getColumnIndexOrThrow(_stmt, "village_name")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfAadhaarNumber: Int = getColumnIndexOrThrow(_stmt, "aadhaar_number")
        val _columnIndexOfPenNumber: Int = getColumnIndexOrThrow(_stmt, "pen_number")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfApaarId: Int = getColumnIndexOrThrow(_stmt, "apaar_id")
        val _columnIndexOfUdiseStatus: Int = getColumnIndexOrThrow(_stmt, "udise_status")
        val _columnIndexOfEduPortalStatus: Int = getColumnIndexOrThrow(_stmt, "edu_portal_status")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: MutableList<StudentEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: StudentEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpScholarNo: String
          _tmpScholarNo = _stmt.getText(_columnIndexOfScholarNo)
          val _tmpRollNo: String
          _tmpRollNo = _stmt.getText(_columnIndexOfRollNo)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpFatherName: String
          _tmpFatherName = _stmt.getText(_columnIndexOfFatherName)
          val _tmpMotherName: String
          _tmpMotherName = _stmt.getText(_columnIndexOfMotherName)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSection: String
          _tmpSection = _stmt.getText(_columnIndexOfSection)
          val _tmpStudentStatus: String
          _tmpStudentStatus = _stmt.getText(_columnIndexOfStudentStatus)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpTransportMode: String
          _tmpTransportMode = _stmt.getText(_columnIndexOfTransportMode)
          val _tmpPreviousSchool: String
          _tmpPreviousSchool = _stmt.getText(_columnIndexOfPreviousSchool)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpVillageName: String
          _tmpVillageName = _stmt.getText(_columnIndexOfVillageName)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpAadhaarNumber: String
          _tmpAadhaarNumber = _stmt.getText(_columnIndexOfAadhaarNumber)
          val _tmpPenNumber: String
          _tmpPenNumber = _stmt.getText(_columnIndexOfPenNumber)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpApaarId: String
          _tmpApaarId = _stmt.getText(_columnIndexOfApaarId)
          val _tmpUdiseStatus: String
          _tmpUdiseStatus = _stmt.getText(_columnIndexOfUdiseStatus)
          val _tmpEduPortalStatus: String
          _tmpEduPortalStatus = _stmt.getText(_columnIndexOfEduPortalStatus)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _item =
              StudentEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpScholarNo,_tmpRollNo,_tmpName,_tmpFatherName,_tmpMotherName,_tmpDateOfBirth,_tmpGender,_tmpCategory,_tmpBloodGroup,_tmpClassName,_tmpSection,_tmpStudentStatus,_tmpBusRouteNo,_tmpTransportMode,_tmpPreviousSchool,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpVillageName,_tmpAddress,_tmpAadhaarNumber,_tmpPenNumber,_tmpSamagraId,_tmpApaarId,_tmpUdiseStatus,_tmpEduPortalStatus,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getPendingSyncStudentIds(): List<String> {
    val _sql: String = "SELECT id FROM students WHERE sync_pending = 1"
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

  public override suspend fun getStudentById(studentId: String): StudentEntity? {
    val _sql: String = "SELECT * FROM students WHERE id = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, studentId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfOwnerId: Int = getColumnIndexOrThrow(_stmt, "owner_id")
        val _columnIndexOfAcademicSession: Int = getColumnIndexOrThrow(_stmt, "academic_session")
        val _columnIndexOfScholarNo: Int = getColumnIndexOrThrow(_stmt, "scholar_no")
        val _columnIndexOfRollNo: Int = getColumnIndexOrThrow(_stmt, "roll_no")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfFatherName: Int = getColumnIndexOrThrow(_stmt, "father_name")
        val _columnIndexOfMotherName: Int = getColumnIndexOrThrow(_stmt, "mother_name")
        val _columnIndexOfDateOfBirth: Int = getColumnIndexOrThrow(_stmt, "date_of_birth")
        val _columnIndexOfGender: Int = getColumnIndexOrThrow(_stmt, "gender")
        val _columnIndexOfCategory: Int = getColumnIndexOrThrow(_stmt, "category")
        val _columnIndexOfBloodGroup: Int = getColumnIndexOrThrow(_stmt, "blood_group")
        val _columnIndexOfClassName: Int = getColumnIndexOrThrow(_stmt, "class_name")
        val _columnIndexOfSection: Int = getColumnIndexOrThrow(_stmt, "section")
        val _columnIndexOfStudentStatus: Int = getColumnIndexOrThrow(_stmt, "student_status")
        val _columnIndexOfBusRouteNo: Int = getColumnIndexOrThrow(_stmt, "bus_route_no")
        val _columnIndexOfTransportMode: Int = getColumnIndexOrThrow(_stmt, "transport_mode")
        val _columnIndexOfPreviousSchool: Int = getColumnIndexOrThrow(_stmt, "previous_school")
        val _columnIndexOfMobileNumber: Int = getColumnIndexOrThrow(_stmt, "mobile_number")
        val _columnIndexOfAlternateMobile: Int = getColumnIndexOrThrow(_stmt, "alternate_mobile")
        val _columnIndexOfEmail: Int = getColumnIndexOrThrow(_stmt, "email")
        val _columnIndexOfVillageName: Int = getColumnIndexOrThrow(_stmt, "village_name")
        val _columnIndexOfAddress: Int = getColumnIndexOrThrow(_stmt, "address")
        val _columnIndexOfAadhaarNumber: Int = getColumnIndexOrThrow(_stmt, "aadhaar_number")
        val _columnIndexOfPenNumber: Int = getColumnIndexOrThrow(_stmt, "pen_number")
        val _columnIndexOfSamagraId: Int = getColumnIndexOrThrow(_stmt, "samagra_id")
        val _columnIndexOfApaarId: Int = getColumnIndexOrThrow(_stmt, "apaar_id")
        val _columnIndexOfUdiseStatus: Int = getColumnIndexOrThrow(_stmt, "udise_status")
        val _columnIndexOfEduPortalStatus: Int = getColumnIndexOrThrow(_stmt, "edu_portal_status")
        val _columnIndexOfUpdatedByUid: Int = getColumnIndexOrThrow(_stmt, "updated_by_uid")
        val _columnIndexOfUpdatedByName: Int = getColumnIndexOrThrow(_stmt, "updated_by_name")
        val _columnIndexOfSyncPending: Int = getColumnIndexOrThrow(_stmt, "sync_pending")
        val _columnIndexOfLastSyncedAtMillis: Int = getColumnIndexOrThrow(_stmt,
            "last_synced_at_millis")
        val _result: StudentEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpOwnerId: String
          _tmpOwnerId = _stmt.getText(_columnIndexOfOwnerId)
          val _tmpAcademicSession: String
          _tmpAcademicSession = _stmt.getText(_columnIndexOfAcademicSession)
          val _tmpScholarNo: String
          _tmpScholarNo = _stmt.getText(_columnIndexOfScholarNo)
          val _tmpRollNo: String
          _tmpRollNo = _stmt.getText(_columnIndexOfRollNo)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpFatherName: String
          _tmpFatherName = _stmt.getText(_columnIndexOfFatherName)
          val _tmpMotherName: String
          _tmpMotherName = _stmt.getText(_columnIndexOfMotherName)
          val _tmpDateOfBirth: String
          _tmpDateOfBirth = _stmt.getText(_columnIndexOfDateOfBirth)
          val _tmpGender: String
          _tmpGender = _stmt.getText(_columnIndexOfGender)
          val _tmpCategory: String
          _tmpCategory = _stmt.getText(_columnIndexOfCategory)
          val _tmpBloodGroup: String
          _tmpBloodGroup = _stmt.getText(_columnIndexOfBloodGroup)
          val _tmpClassName: String
          _tmpClassName = _stmt.getText(_columnIndexOfClassName)
          val _tmpSection: String
          _tmpSection = _stmt.getText(_columnIndexOfSection)
          val _tmpStudentStatus: String
          _tmpStudentStatus = _stmt.getText(_columnIndexOfStudentStatus)
          val _tmpBusRouteNo: String
          _tmpBusRouteNo = _stmt.getText(_columnIndexOfBusRouteNo)
          val _tmpTransportMode: String
          _tmpTransportMode = _stmt.getText(_columnIndexOfTransportMode)
          val _tmpPreviousSchool: String
          _tmpPreviousSchool = _stmt.getText(_columnIndexOfPreviousSchool)
          val _tmpMobileNumber: String
          _tmpMobileNumber = _stmt.getText(_columnIndexOfMobileNumber)
          val _tmpAlternateMobile: String
          _tmpAlternateMobile = _stmt.getText(_columnIndexOfAlternateMobile)
          val _tmpEmail: String
          _tmpEmail = _stmt.getText(_columnIndexOfEmail)
          val _tmpVillageName: String
          _tmpVillageName = _stmt.getText(_columnIndexOfVillageName)
          val _tmpAddress: String
          _tmpAddress = _stmt.getText(_columnIndexOfAddress)
          val _tmpAadhaarNumber: String
          _tmpAadhaarNumber = _stmt.getText(_columnIndexOfAadhaarNumber)
          val _tmpPenNumber: String
          _tmpPenNumber = _stmt.getText(_columnIndexOfPenNumber)
          val _tmpSamagraId: String
          _tmpSamagraId = _stmt.getText(_columnIndexOfSamagraId)
          val _tmpApaarId: String
          _tmpApaarId = _stmt.getText(_columnIndexOfApaarId)
          val _tmpUdiseStatus: String
          _tmpUdiseStatus = _stmt.getText(_columnIndexOfUdiseStatus)
          val _tmpEduPortalStatus: String
          _tmpEduPortalStatus = _stmt.getText(_columnIndexOfEduPortalStatus)
          val _tmpUpdatedByUid: String
          _tmpUpdatedByUid = _stmt.getText(_columnIndexOfUpdatedByUid)
          val _tmpUpdatedByName: String
          _tmpUpdatedByName = _stmt.getText(_columnIndexOfUpdatedByName)
          val _tmpSyncPending: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfSyncPending).toInt()
          _tmpSyncPending = _tmp != 0
          val _tmpLastSyncedAtMillis: Long
          _tmpLastSyncedAtMillis = _stmt.getLong(_columnIndexOfLastSyncedAtMillis)
          _result =
              StudentEntity(_tmpId,_tmpOwnerId,_tmpAcademicSession,_tmpScholarNo,_tmpRollNo,_tmpName,_tmpFatherName,_tmpMotherName,_tmpDateOfBirth,_tmpGender,_tmpCategory,_tmpBloodGroup,_tmpClassName,_tmpSection,_tmpStudentStatus,_tmpBusRouteNo,_tmpTransportMode,_tmpPreviousSchool,_tmpMobileNumber,_tmpAlternateMobile,_tmpEmail,_tmpVillageName,_tmpAddress,_tmpAadhaarNumber,_tmpPenNumber,_tmpSamagraId,_tmpApaarId,_tmpUdiseStatus,_tmpEduPortalStatus,_tmpUpdatedByUid,_tmpUpdatedByName,_tmpSyncPending,_tmpLastSyncedAtMillis)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun countStudents(): Int {
    val _sql: String = "SELECT COUNT(*) FROM students"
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

  public override suspend fun markStudentSynced(studentId: String, syncedAtMillis: Long) {
    val _sql: String =
        "UPDATE students SET sync_pending = 0, last_synced_at_millis = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, syncedAtMillis)
        _argIndex = 2
        _stmt.bindText(_argIndex, studentId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteStudentById(studentId: String) {
    val _sql: String = "DELETE FROM students WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, studentId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearSyncedStudents() {
    val _sql: String = "DELETE FROM students WHERE sync_pending = 0"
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
