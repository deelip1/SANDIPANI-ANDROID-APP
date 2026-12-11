package com.example.`data`.local

import androidx.room.InvalidationTracker
import androidx.room.RoomOpenDelegate
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.util.TableInfo
import androidx.room.util.TableInfo.Companion.read
import androidx.room.util.dropFtsSyncTriggers
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.example.`data`.local.dao.StudentDao
import com.example.`data`.local.dao.StudentDao_Impl
import com.example.`data`.local.dao.SubjectDao
import com.example.`data`.local.dao.SubjectDao_Impl
import com.example.`data`.local.dao.TeacherDao
import com.example.`data`.local.dao.TeacherDao_Impl
import com.example.`data`.local.dao.UserDao
import com.example.`data`.local.dao.UserDao_Impl
import javax.`annotation`.processing.Generated
import kotlin.Lazy
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableList
import kotlin.collections.MutableMap
import kotlin.collections.MutableSet
import kotlin.collections.Set
import kotlin.collections.mutableListOf
import kotlin.collections.mutableMapOf
import kotlin.collections.mutableSetOf
import kotlin.reflect.KClass

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class AppDatabase_Impl : AppDatabase() {
  private val _studentDao: Lazy<StudentDao> = lazy {
    StudentDao_Impl(this)
  }

  private val _teacherDao: Lazy<TeacherDao> = lazy {
    TeacherDao_Impl(this)
  }

  private val _subjectDao: Lazy<SubjectDao> = lazy {
    SubjectDao_Impl(this)
  }

  private val _userDao: Lazy<UserDao> = lazy {
    UserDao_Impl(this)
  }

  protected override fun createOpenDelegate(): RoomOpenDelegate {
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(2,
        "d8a891f23da2ed9772129ee7581ef52f", "361a0678eeb23ff3daa38646159ded79") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `students` (`id` TEXT NOT NULL, `owner_id` TEXT NOT NULL, `academic_session` TEXT NOT NULL, `scholar_no` TEXT NOT NULL, `roll_no` TEXT NOT NULL, `name` TEXT NOT NULL, `father_name` TEXT NOT NULL, `mother_name` TEXT NOT NULL, `date_of_birth` TEXT NOT NULL, `gender` TEXT NOT NULL, `category` TEXT NOT NULL, `blood_group` TEXT NOT NULL, `class_name` TEXT NOT NULL, `section` TEXT NOT NULL, `student_status` TEXT NOT NULL, `bus_route_no` TEXT NOT NULL, `transport_mode` TEXT NOT NULL, `previous_school` TEXT NOT NULL, `mobile_number` TEXT NOT NULL, `alternate_mobile` TEXT NOT NULL, `email` TEXT NOT NULL, `village_name` TEXT NOT NULL, `address` TEXT NOT NULL, `aadhaar_number` TEXT NOT NULL, `pen_number` TEXT NOT NULL, `samagra_id` TEXT NOT NULL, `apaar_id` TEXT NOT NULL, `udise_status` TEXT NOT NULL, `edu_portal_status` TEXT NOT NULL, `updated_by_uid` TEXT NOT NULL, `updated_by_name` TEXT NOT NULL, `sync_pending` INTEGER NOT NULL, `last_synced_at_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_students_class_name_section` ON `students` (`class_name`, `section`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_students_roll_no` ON `students` (`roll_no`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_students_scholar_no` ON `students` (`scholar_no`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_students_student_status` ON `students` (`student_status`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_students_sync_pending` ON `students` (`sync_pending`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `teachers` (`id` TEXT NOT NULL, `owner_id` TEXT NOT NULL, `employee_code` TEXT NOT NULL, `full_name` TEXT NOT NULL, `father_or_spouse_name` TEXT NOT NULL, `gender` TEXT NOT NULL, `date_of_birth` TEXT NOT NULL, `blood_group` TEXT NOT NULL, `social_category` TEXT NOT NULL, `staff_category` TEXT NOT NULL, `role` TEXT NOT NULL, `designation` TEXT NOT NULL, `department` TEXT NOT NULL, `qualification` TEXT NOT NULL, `experience_years` INTEGER NOT NULL, `employment_type` TEXT NOT NULL, `joining_date` TEXT NOT NULL, `status` TEXT NOT NULL, `is_class_teacher` INTEGER NOT NULL, `assigned_class` TEXT NOT NULL, `assigned_section` TEXT NOT NULL, `assigned_subjects` TEXT NOT NULL, `bus_route_no` TEXT NOT NULL, `mobile_number` TEXT NOT NULL, `alternate_mobile` TEXT NOT NULL, `email` TEXT NOT NULL, `address` TEXT NOT NULL, `teacher_portal_code` TEXT NOT NULL, `aadhaar_last4` TEXT NOT NULL, `samagra_id` TEXT NOT NULL, `remarks` TEXT NOT NULL, `updated_by_uid` TEXT NOT NULL, `updated_by_name` TEXT NOT NULL, `sync_pending` INTEGER NOT NULL, `last_synced_at_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_teachers_employee_code` ON `teachers` (`employee_code`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_teachers_assigned_class_assigned_section` ON `teachers` (`assigned_class`, `assigned_section`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_teachers_role` ON `teachers` (`role`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_teachers_status` ON `teachers` (`status`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_teachers_sync_pending` ON `teachers` (`sync_pending`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `subjects` (`id` TEXT NOT NULL, `owner_id` TEXT NOT NULL, `academic_session` TEXT NOT NULL, `class_name` TEXT NOT NULL, `subject_name` TEXT NOT NULL, `hindi_name` TEXT NOT NULL, `is_active` INTEGER NOT NULL, `default_max_marks` REAL NOT NULL, `default_passing_marks` REAL NOT NULL, `competency_enabled` INTEGER NOT NULL, `assigned_teacher_id` TEXT NOT NULL, `assigned_teacher_name` TEXT NOT NULL, `sync_pending` INTEGER NOT NULL, `last_synced_at_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_subjects_academic_session_class_name_subject_name` ON `subjects` (`academic_session`, `class_name`, `subject_name`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_subjects_class_name_is_active` ON `subjects` (`class_name`, `is_active`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_subjects_assigned_teacher_id` ON `subjects` (`assigned_teacher_id`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_subjects_sync_pending` ON `subjects` (`sync_pending`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `users` (`id` TEXT NOT NULL, `auth_uid` TEXT NOT NULL, `owner_id` TEXT NOT NULL, `staff_unique_id` TEXT NOT NULL, `employee_id` TEXT NOT NULL, `display_name` TEXT NOT NULL, `email` TEXT NOT NULL, `mobile_number` TEXT NOT NULL, `date_of_birth` TEXT NOT NULL, `photo_base64` TEXT NOT NULL, `role` TEXT NOT NULL, `designation` TEXT NOT NULL, `assigned_class` TEXT NOT NULL, `assigned_section` TEXT NOT NULL, `assigned_classes` TEXT NOT NULL, `assigned_sections` TEXT NOT NULL, `class_ids` TEXT NOT NULL, `section_ids` TEXT NOT NULL, `assigned_subjects` TEXT NOT NULL, `class_teacher_class` TEXT NOT NULL, `class_teacher_section` TEXT NOT NULL, `assigned_bus_routes` TEXT NOT NULL, `responsibilities` TEXT NOT NULL, `can_mark_attendance` INTEGER NOT NULL, `can_access_students` INTEGER NOT NULL, `account_status` TEXT NOT NULL, `auth_state` TEXT NOT NULL, `auth_provider` TEXT NOT NULL, `is_active_session` INTEGER NOT NULL, `is_account_active` INTEGER NOT NULL, `last_login_at_millis` INTEGER NOT NULL, `sync_pending` INTEGER NOT NULL, `last_synced_at_millis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_users_auth_uid` ON `users` (`auth_uid`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_users_staff_unique_id` ON `users` (`staff_unique_id`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_users_email` ON `users` (`email`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_users_role` ON `users` (`role`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_users_account_status` ON `users` (`account_status`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_users_is_active_session` ON `users` (`is_active_session`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_users_sync_pending` ON `users` (`sync_pending`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'd8a891f23da2ed9772129ee7581ef52f')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `students`")
        connection.execSQL("DROP TABLE IF EXISTS `teachers`")
        connection.execSQL("DROP TABLE IF EXISTS `subjects`")
        connection.execSQL("DROP TABLE IF EXISTS `users`")
      }

      public override fun onCreate(connection: SQLiteConnection) {
      }

      public override fun onOpen(connection: SQLiteConnection) {
        internalInitInvalidationTracker(connection)
      }

      public override fun onPreMigrate(connection: SQLiteConnection) {
        dropFtsSyncTriggers(connection)
      }

      public override fun onPostMigrate(connection: SQLiteConnection) {
      }

      public override fun onValidateSchema(connection: SQLiteConnection):
          RoomOpenDelegate.ValidationResult {
        val _columnsStudents: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsStudents.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("owner_id", TableInfo.Column("owner_id", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("academic_session", TableInfo.Column("academic_session", "TEXT", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("scholar_no", TableInfo.Column("scholar_no", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("roll_no", TableInfo.Column("roll_no", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("name", TableInfo.Column("name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("father_name", TableInfo.Column("father_name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("mother_name", TableInfo.Column("mother_name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("date_of_birth", TableInfo.Column("date_of_birth", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("gender", TableInfo.Column("gender", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("category", TableInfo.Column("category", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("blood_group", TableInfo.Column("blood_group", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("class_name", TableInfo.Column("class_name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("section", TableInfo.Column("section", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("student_status", TableInfo.Column("student_status", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("bus_route_no", TableInfo.Column("bus_route_no", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("transport_mode", TableInfo.Column("transport_mode", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("previous_school", TableInfo.Column("previous_school", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("mobile_number", TableInfo.Column("mobile_number", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("alternate_mobile", TableInfo.Column("alternate_mobile", "TEXT", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("email", TableInfo.Column("email", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("village_name", TableInfo.Column("village_name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("address", TableInfo.Column("address", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("aadhaar_number", TableInfo.Column("aadhaar_number", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("pen_number", TableInfo.Column("pen_number", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("samagra_id", TableInfo.Column("samagra_id", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("apaar_id", TableInfo.Column("apaar_id", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("udise_status", TableInfo.Column("udise_status", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("edu_portal_status", TableInfo.Column("edu_portal_status", "TEXT",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("updated_by_uid", TableInfo.Column("updated_by_uid", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("updated_by_name", TableInfo.Column("updated_by_name", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("sync_pending", TableInfo.Column("sync_pending", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStudents.put("last_synced_at_millis", TableInfo.Column("last_synced_at_millis",
            "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysStudents: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesStudents: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesStudents.add(TableInfo.Index("index_students_class_name_section", false,
            listOf("class_name", "section"), listOf("ASC", "ASC")))
        _indicesStudents.add(TableInfo.Index("index_students_roll_no", false, listOf("roll_no"),
            listOf("ASC")))
        _indicesStudents.add(TableInfo.Index("index_students_scholar_no", false,
            listOf("scholar_no"), listOf("ASC")))
        _indicesStudents.add(TableInfo.Index("index_students_student_status", false,
            listOf("student_status"), listOf("ASC")))
        _indicesStudents.add(TableInfo.Index("index_students_sync_pending", false,
            listOf("sync_pending"), listOf("ASC")))
        val _infoStudents: TableInfo = TableInfo("students", _columnsStudents, _foreignKeysStudents,
            _indicesStudents)
        val _existingStudents: TableInfo = read(connection, "students")
        if (!_infoStudents.equals(_existingStudents)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |students(com.example.data.local.entities.StudentEntity).
              | Expected:
              |""".trimMargin() + _infoStudents + """
              |
              | Found:
              |""".trimMargin() + _existingStudents)
        }
        val _columnsTeachers: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsTeachers.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("owner_id", TableInfo.Column("owner_id", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("employee_code", TableInfo.Column("employee_code", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("full_name", TableInfo.Column("full_name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("father_or_spouse_name", TableInfo.Column("father_or_spouse_name",
            "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("gender", TableInfo.Column("gender", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("date_of_birth", TableInfo.Column("date_of_birth", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("blood_group", TableInfo.Column("blood_group", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("social_category", TableInfo.Column("social_category", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("staff_category", TableInfo.Column("staff_category", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("role", TableInfo.Column("role", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("designation", TableInfo.Column("designation", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("department", TableInfo.Column("department", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("qualification", TableInfo.Column("qualification", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("experience_years", TableInfo.Column("experience_years", "INTEGER",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("employment_type", TableInfo.Column("employment_type", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("joining_date", TableInfo.Column("joining_date", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("status", TableInfo.Column("status", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("is_class_teacher", TableInfo.Column("is_class_teacher", "INTEGER",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("assigned_class", TableInfo.Column("assigned_class", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("assigned_section", TableInfo.Column("assigned_section", "TEXT", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("assigned_subjects", TableInfo.Column("assigned_subjects", "TEXT",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("bus_route_no", TableInfo.Column("bus_route_no", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("mobile_number", TableInfo.Column("mobile_number", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("alternate_mobile", TableInfo.Column("alternate_mobile", "TEXT", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("email", TableInfo.Column("email", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("address", TableInfo.Column("address", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("teacher_portal_code", TableInfo.Column("teacher_portal_code", "TEXT",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("aadhaar_last4", TableInfo.Column("aadhaar_last4", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("samagra_id", TableInfo.Column("samagra_id", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("remarks", TableInfo.Column("remarks", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("updated_by_uid", TableInfo.Column("updated_by_uid", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("updated_by_name", TableInfo.Column("updated_by_name", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("sync_pending", TableInfo.Column("sync_pending", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsTeachers.put("last_synced_at_millis", TableInfo.Column("last_synced_at_millis",
            "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysTeachers: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesTeachers: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesTeachers.add(TableInfo.Index("index_teachers_employee_code", false,
            listOf("employee_code"), listOf("ASC")))
        _indicesTeachers.add(TableInfo.Index("index_teachers_assigned_class_assigned_section",
            false, listOf("assigned_class", "assigned_section"), listOf("ASC", "ASC")))
        _indicesTeachers.add(TableInfo.Index("index_teachers_role", false, listOf("role"),
            listOf("ASC")))
        _indicesTeachers.add(TableInfo.Index("index_teachers_status", false, listOf("status"),
            listOf("ASC")))
        _indicesTeachers.add(TableInfo.Index("index_teachers_sync_pending", false,
            listOf("sync_pending"), listOf("ASC")))
        val _infoTeachers: TableInfo = TableInfo("teachers", _columnsTeachers, _foreignKeysTeachers,
            _indicesTeachers)
        val _existingTeachers: TableInfo = read(connection, "teachers")
        if (!_infoTeachers.equals(_existingTeachers)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |teachers(com.example.data.local.entities.TeacherEntity).
              | Expected:
              |""".trimMargin() + _infoTeachers + """
              |
              | Found:
              |""".trimMargin() + _existingTeachers)
        }
        val _columnsSubjects: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsSubjects.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("owner_id", TableInfo.Column("owner_id", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("academic_session", TableInfo.Column("academic_session", "TEXT", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("class_name", TableInfo.Column("class_name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("subject_name", TableInfo.Column("subject_name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("hindi_name", TableInfo.Column("hindi_name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("is_active", TableInfo.Column("is_active", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("default_max_marks", TableInfo.Column("default_max_marks", "REAL",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("default_passing_marks", TableInfo.Column("default_passing_marks",
            "REAL", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("competency_enabled", TableInfo.Column("competency_enabled", "INTEGER",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("assigned_teacher_id", TableInfo.Column("assigned_teacher_id", "TEXT",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("assigned_teacher_name", TableInfo.Column("assigned_teacher_name",
            "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("sync_pending", TableInfo.Column("sync_pending", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsSubjects.put("last_synced_at_millis", TableInfo.Column("last_synced_at_millis",
            "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysSubjects: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesSubjects: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesSubjects.add(TableInfo.Index("index_subjects_academic_session_class_name_subject_name",
            true, listOf("academic_session", "class_name", "subject_name"), listOf("ASC", "ASC",
            "ASC")))
        _indicesSubjects.add(TableInfo.Index("index_subjects_class_name_is_active", false,
            listOf("class_name", "is_active"), listOf("ASC", "ASC")))
        _indicesSubjects.add(TableInfo.Index("index_subjects_assigned_teacher_id", false,
            listOf("assigned_teacher_id"), listOf("ASC")))
        _indicesSubjects.add(TableInfo.Index("index_subjects_sync_pending", false,
            listOf("sync_pending"), listOf("ASC")))
        val _infoSubjects: TableInfo = TableInfo("subjects", _columnsSubjects, _foreignKeysSubjects,
            _indicesSubjects)
        val _existingSubjects: TableInfo = read(connection, "subjects")
        if (!_infoSubjects.equals(_existingSubjects)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |subjects(com.example.data.local.entities.SubjectEntity).
              | Expected:
              |""".trimMargin() + _infoSubjects + """
              |
              | Found:
              |""".trimMargin() + _existingSubjects)
        }
        val _columnsUsers: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsUsers.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("auth_uid", TableInfo.Column("auth_uid", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("owner_id", TableInfo.Column("owner_id", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("staff_unique_id", TableInfo.Column("staff_unique_id", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("employee_id", TableInfo.Column("employee_id", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("display_name", TableInfo.Column("display_name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("email", TableInfo.Column("email", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("mobile_number", TableInfo.Column("mobile_number", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("date_of_birth", TableInfo.Column("date_of_birth", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("photo_base64", TableInfo.Column("photo_base64", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("role", TableInfo.Column("role", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("designation", TableInfo.Column("designation", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("assigned_class", TableInfo.Column("assigned_class", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("assigned_section", TableInfo.Column("assigned_section", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("assigned_classes", TableInfo.Column("assigned_classes", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("assigned_sections", TableInfo.Column("assigned_sections", "TEXT", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("class_ids", TableInfo.Column("class_ids", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("section_ids", TableInfo.Column("section_ids", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("assigned_subjects", TableInfo.Column("assigned_subjects", "TEXT", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("class_teacher_class", TableInfo.Column("class_teacher_class", "TEXT",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("class_teacher_section", TableInfo.Column("class_teacher_section", "TEXT",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("assigned_bus_routes", TableInfo.Column("assigned_bus_routes", "TEXT",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("responsibilities", TableInfo.Column("responsibilities", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("can_mark_attendance", TableInfo.Column("can_mark_attendance", "INTEGER",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("can_access_students", TableInfo.Column("can_access_students", "INTEGER",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("account_status", TableInfo.Column("account_status", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("auth_state", TableInfo.Column("auth_state", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("auth_provider", TableInfo.Column("auth_provider", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("is_active_session", TableInfo.Column("is_active_session", "INTEGER",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("is_account_active", TableInfo.Column("is_account_active", "INTEGER",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("last_login_at_millis", TableInfo.Column("last_login_at_millis",
            "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("sync_pending", TableInfo.Column("sync_pending", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsUsers.put("last_synced_at_millis", TableInfo.Column("last_synced_at_millis",
            "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysUsers: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesUsers: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesUsers.add(TableInfo.Index("index_users_auth_uid", false, listOf("auth_uid"),
            listOf("ASC")))
        _indicesUsers.add(TableInfo.Index("index_users_staff_unique_id", false,
            listOf("staff_unique_id"), listOf("ASC")))
        _indicesUsers.add(TableInfo.Index("index_users_email", false, listOf("email"),
            listOf("ASC")))
        _indicesUsers.add(TableInfo.Index("index_users_role", false, listOf("role"), listOf("ASC")))
        _indicesUsers.add(TableInfo.Index("index_users_account_status", false,
            listOf("account_status"), listOf("ASC")))
        _indicesUsers.add(TableInfo.Index("index_users_is_active_session", false,
            listOf("is_active_session"), listOf("ASC")))
        _indicesUsers.add(TableInfo.Index("index_users_sync_pending", false, listOf("sync_pending"),
            listOf("ASC")))
        val _infoUsers: TableInfo = TableInfo("users", _columnsUsers, _foreignKeysUsers,
            _indicesUsers)
        val _existingUsers: TableInfo = read(connection, "users")
        if (!_infoUsers.equals(_existingUsers)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |users(com.example.data.local.entities.UserEntity).
              | Expected:
              |""".trimMargin() + _infoUsers + """
              |
              | Found:
              |""".trimMargin() + _existingUsers)
        }
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "students", "teachers",
        "subjects", "users")
  }

  public override fun clearAllTables() {
    super.performClear(false, "students", "teachers", "subjects", "users")
  }

  protected override fun getRequiredTypeConverterClasses(): Map<KClass<*>, List<KClass<*>>> {
    val _typeConvertersMap: MutableMap<KClass<*>, List<KClass<*>>> = mutableMapOf()
    _typeConvertersMap.put(StudentDao::class, StudentDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(TeacherDao::class, TeacherDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(SubjectDao::class, SubjectDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(UserDao::class, UserDao_Impl.getRequiredConverters())
    return _typeConvertersMap
  }

  public override fun getRequiredAutoMigrationSpecClasses(): Set<KClass<out AutoMigrationSpec>> {
    val _autoMigrationSpecsSet: MutableSet<KClass<out AutoMigrationSpec>> = mutableSetOf()
    return _autoMigrationSpecsSet
  }

  public override
      fun createAutoMigrations(autoMigrationSpecs: Map<KClass<out AutoMigrationSpec>, AutoMigrationSpec>):
      List<Migration> {
    val _autoMigrations: MutableList<Migration> = mutableListOf()
    return _autoMigrations
  }

  public override fun studentDao(): StudentDao = _studentDao.value

  public override fun teacherDao(): TeacherDao = _teacherDao.value

  public override fun subjectDao(): SubjectDao = _subjectDao.value

  public override fun userDao(): UserDao = _userDao.value
}
