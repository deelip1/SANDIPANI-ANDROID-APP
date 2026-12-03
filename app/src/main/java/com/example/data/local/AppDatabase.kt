package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.StudentDao
import com.example.data.local.dao.SubjectDao
import com.example.data.local.dao.TeacherDao
import com.example.data.local.dao.UserDao
import com.example.data.local.entities.StudentEntity
import com.example.data.local.entities.SubjectEntity
import com.example.data.local.entities.TeacherEntity
import com.example.data.local.entities.UserEntity

/**
 * Primary Room SQLite database ([AppDatabase]) establishing the local offline-first storage
 * schema for Students, Teachers, Class-wise Subjects, and Staff User Profiles / Auth States
 * with background Firestore auto-sync.
 */
@Database(
    entities = [
        StudentEntity::class,
        TeacherEntity::class,
        SubjectEntity::class,
        UserEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(SchoolLocalTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun studentDao(): StudentDao
    abstract fun teacherDao(): TeacherDao
    abstract fun subjectDao(): SubjectDao
    abstract fun userDao(): UserDao

    companion object {
        private const val DATABASE_NAME = "sandipani_school_offline.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `users` (
                        `id` TEXT NOT NULL,
                        `auth_uid` TEXT NOT NULL,
                        `owner_id` TEXT NOT NULL,
                        `staff_unique_id` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `display_name` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `mobile_number` TEXT NOT NULL,
                        `date_of_birth` TEXT NOT NULL,
                        `photo_base64` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `designation` TEXT NOT NULL,
                        `assigned_class` TEXT NOT NULL,
                        `assigned_section` TEXT NOT NULL,
                        `assigned_classes` TEXT NOT NULL,
                        `assigned_sections` TEXT NOT NULL,
                        `class_ids` TEXT NOT NULL,
                        `section_ids` TEXT NOT NULL,
                        `assigned_subjects` TEXT NOT NULL,
                        `class_teacher_class` TEXT NOT NULL,
                        `class_teacher_section` TEXT NOT NULL,
                        `assigned_bus_routes` TEXT NOT NULL,
                        `responsibilities` TEXT NOT NULL,
                        `can_mark_attendance` INTEGER NOT NULL,
                        `can_access_students` INTEGER NOT NULL,
                        `account_status` TEXT NOT NULL,
                        `auth_state` TEXT NOT NULL,
                        `auth_provider` TEXT NOT NULL,
                        `is_active_session` INTEGER NOT NULL,
                        `is_account_active` INTEGER NOT NULL,
                        `last_login_at_millis` INTEGER NOT NULL,
                        `sync_pending` INTEGER NOT NULL,
                        `last_synced_at_millis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_auth_uid` ON `users` (`auth_uid`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_staff_unique_id` ON `users` (`staff_unique_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_email` ON `users` (`email`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_role` ON `users` (`role`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_account_status` ON `users` (`account_status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_is_active_session` ON `users` (`is_active_session`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_sync_pending` ON `users` (`sync_pending`)")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
