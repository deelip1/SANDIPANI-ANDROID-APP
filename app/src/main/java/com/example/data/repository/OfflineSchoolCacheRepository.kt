package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.dao.StudentDao
import com.example.data.local.dao.SubjectDao
import com.example.data.local.dao.TeacherDao
import com.example.data.local.dao.UserDao
import com.example.data.local.entities.LocalAuthState
import com.example.data.local.entities.StudentEntity
import com.example.data.local.entities.SubjectEntity
import com.example.data.local.entities.TeacherEntity
import com.example.data.local.entities.UserEntity
import com.example.data.local.entities.toDomainModel
import com.example.data.local.entities.toLocalEntity
import com.example.data.local.entities.toLocalSubjectEntities
import com.example.data.model.DakshataExamConfig
import com.example.data.model.RegisteredUser
import com.example.data.model.StaffProfile
import com.example.data.model.StaffRecord
import com.example.data.model.Student
import com.example.data.model.TeacherRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Repository encapsulating Room SQLite local storage for Students, Teachers, Subjects, and Users
 * (staff profiles & local authentication states).
 * Supports offline-first writes (`syncPending = true`), preserves pending local edits during
 * cloud-to-Room mirroring, and provides reactive pending counts for auto-sync.
 */
class OfflineSchoolCacheRepository(
    private val studentDao: StudentDao,
    private val teacherDao: TeacherDao,
    private val subjectDao: SubjectDao,
    private val userDao: UserDao? = null,
    private val database: AppDatabase? = null,
    private val appContext: Context? = null
) {
    private val userLocalRepository: UserLocalRepository? = userDao?.let { UserLocalRepository(it) }

    constructor(database: AppDatabase) : this(
        studentDao = database.studentDao(),
        teacherDao = database.teacherDao(),
        subjectDao = database.subjectDao(),
        userDao = database.userDao(),
        database = database
    )

    constructor(context: Context) : this(
        studentDao = AppDatabase.getInstance(context).studentDao(),
        teacherDao = AppDatabase.getInstance(context).teacherDao(),
        subjectDao = AppDatabase.getInstance(context).subjectDao(),
        userDao = AppDatabase.getInstance(context).userDao(),
        database = AppDatabase.getInstance(context),
        appContext = context.applicationContext
    )

    // --- Combined Pending Sync Counters ---

    fun observeTotalPendingSyncCount(): Flow<Int> = combine(
        studentDao.observePendingSyncStudentCount(),
        teacherDao.observePendingSyncTeacherCount(),
        subjectDao.observePendingSyncSubjectCount()
    ) { pendingStudents, pendingTeachers, pendingSubjects ->
        pendingStudents + pendingTeachers + if (pendingSubjects > 0) 1 else 0
    }

    // --- Students ---

    val allStudents: Flow<List<Student>> =
        studentDao.observeAllStudents().map { list -> list.map { it.toDomainModel() } }

    val pendingSyncStudents: Flow<List<StudentEntity>> =
        studentDao.observePendingSyncStudents()

    fun observeStudentsByClass(className: String, section: String = ""): Flow<List<Student>> =
        studentDao.observeStudentsByClass(className, section)
            .map { list -> list.map { it.toDomainModel() } }

    fun observeStudentsByClasses(classNames: List<String>): Flow<List<Student>> =
        if (classNames.isEmpty()) flowOf(emptyList())
        else studentDao.observeStudentsByClasses(classNames)
            .map { list -> list.map { it.toDomainModel() } }

    fun observeStudentById(studentId: String): Flow<Student?> =
        studentDao.observeStudentById(studentId).map { it?.toDomainModel() }

    fun searchStudents(query: String): Flow<List<Student>> =
        studentDao.searchStudents(query.trim())
            .map { list -> list.map { it.toDomainModel() } }

    suspend fun getPendingSyncStudentsOnce(): List<StudentEntity> = withContext(Dispatchers.IO) {
        studentDao.getPendingSyncStudentsOnce()
    }

    suspend fun upsertStudentLocally(
        student: Student,
        academicSession: String = "2026-27",
        syncPending: Boolean = true
    ) = withContext(Dispatchers.IO) {
        studentDao.upsertStudent(
            student.toLocalEntity(
                academicSession = academicSession,
                syncPending = syncPending,
                syncedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun markStudentSynced(studentId: String) = withContext(Dispatchers.IO) {
        studentDao.markStudentSynced(studentId, System.currentTimeMillis())
    }

    suspend fun replaceOfflineStudentWithSynced(
        tempLocalId: String,
        syncedStudent: Student,
        academicSession: String = "2026-27"
    ) = withContext(Dispatchers.IO) {
        if (tempLocalId != syncedStudent.id) {
            studentDao.deleteStudentById(tempLocalId)
        }
        studentDao.upsertStudent(
            syncedStudent.toLocalEntity(
                academicSession = academicSession,
                syncPending = false,
                syncedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun syncStudentsFromCloud(
        students: List<Student>,
        academicSession: String = "2026-27"
    ) = withContext(Dispatchers.IO) {
        if (students.isEmpty()) return@withContext
        val pendingIds = studentDao.getPendingSyncStudentIds().toSet()
        val now = System.currentTimeMillis()
        val entities = students
            .filter { it.id !in pendingIds }
            .map {
                it.toLocalEntity(
                    academicSession = academicSession,
                    syncPending = false,
                    syncedAtMillis = now
                )
            }
        if (entities.isNotEmpty()) {
            studentDao.upsertStudents(entities)
        }
    }

    suspend fun deleteStudentLocally(studentId: String) = withContext(Dispatchers.IO) {
        studentDao.deleteStudentById(studentId)
    }

    // --- Teachers ---

    val allTeachers: Flow<List<StaffRecord>> =
        teacherDao.observeAllTeachers().map { list -> list.map { it.toDomainModel() } }

    val activeTeachers: Flow<List<StaffRecord>> =
        teacherDao.observeActiveTeachers().map { list -> list.map { it.toDomainModel() } }

    val pendingSyncTeachers: Flow<List<TeacherEntity>> =
        teacherDao.observePendingSyncTeachers()

    fun observeTeachersByClass(className: String, section: String = ""): Flow<List<StaffRecord>> =
        teacherDao.observeTeachersByClass(className, section)
            .map { list -> list.map { it.toDomainModel() } }

    fun searchTeachers(query: String): Flow<List<StaffRecord>> =
        teacherDao.searchTeachers(query.trim())
            .map { list -> list.map { it.toDomainModel() } }

    suspend fun getPendingSyncTeachersOnce(): List<TeacherEntity> = withContext(Dispatchers.IO) {
        teacherDao.getPendingSyncTeachersOnce()
    }

    suspend fun upsertTeacherLocally(
        staffRecord: StaffRecord,
        syncPending: Boolean = true
    ) = withContext(Dispatchers.IO) {
        teacherDao.upsertTeacher(
            staffRecord.toLocalEntity(
                syncPending = syncPending,
                syncedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun markTeacherSynced(teacherId: String) = withContext(Dispatchers.IO) {
        teacherDao.markTeacherSynced(teacherId, System.currentTimeMillis())
    }

    suspend fun replaceOfflineTeacherWithSynced(
        tempLocalId: String,
        syncedRecord: StaffRecord
    ) = withContext(Dispatchers.IO) {
        if (tempLocalId != syncedRecord.id) {
            teacherDao.deleteTeacherById(tempLocalId)
        }
        teacherDao.upsertTeacher(
            syncedRecord.toLocalEntity(
                syncPending = false,
                syncedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun syncTeachersFromCloud(records: List<StaffRecord>) = withContext(Dispatchers.IO) {
        if (records.isEmpty()) return@withContext
        val deduplicated = StaffRecordDeduplicator.deduplicate(records)
        val pendingIds = teacherDao.getPendingSyncTeacherIds().toSet()
        val now = System.currentTimeMillis()
        val entities = deduplicated
            .filter { it.id !in pendingIds }
            .map {
                it.toLocalEntity(syncPending = false, syncedAtMillis = now)
            }
        // Clear stale synced teacher rows (such as old random-ID duplicates) while preserving sync_pending=1 rows
        teacherDao.clearSyncedTeachers()
        if (entities.isNotEmpty()) {
            teacherDao.upsertTeachers(entities)
        }
    }

    suspend fun deleteTeacherLocally(teacherId: String) = withContext(Dispatchers.IO) {
        teacherDao.deleteTeacherById(teacherId)
    }

    // --- Subjects ---

    val allSubjects: Flow<List<SubjectEntity>> = subjectDao.observeAllSubjects()

    val pendingSyncSubjects: Flow<List<SubjectEntity>> = subjectDao.observePendingSyncSubjects()

    fun observeActiveSubjectsForClass(className: String): Flow<List<SubjectEntity>> =
        subjectDao.observeActiveSubjectsForClass(className)

    fun observeSubjectsByTeacher(teacherId: String): Flow<List<SubjectEntity>> =
        subjectDao.observeSubjectsByTeacher(teacherId)

    suspend fun getPendingSyncSubjectsOnce(): List<SubjectEntity> = withContext(Dispatchers.IO) {
        subjectDao.getPendingSyncSubjectsOnce()
    }

    suspend fun getAllSubjectsOnce(): List<SubjectEntity> = withContext(Dispatchers.IO) {
        subjectDao.getAllSubjectsOnce()
    }

    suspend fun upsertSubjectLocally(subject: SubjectEntity) = withContext(Dispatchers.IO) {
        subjectDao.upsertSubject(subject)
    }

    suspend fun saveExamConfigSubjectsPendingLocally(config: DakshataExamConfig) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entities = config.toLocalSubjectEntities(syncedAtMillis = now).map {
            it.copy(syncPending = true)
        }
        if (entities.isNotEmpty()) {
            subjectDao.upsertSubjects(entities)
        }
    }

    suspend fun markAllSubjectsSynced() = withContext(Dispatchers.IO) {
        subjectDao.markAllSubjectsSynced(System.currentTimeMillis())
    }

    suspend fun syncSubjectsFromExamConfig(config: DakshataExamConfig) = withContext(Dispatchers.IO) {
        val pendingIds = subjectDao.getPendingSyncSubjectIds().toSet()
        val entities = config.toLocalSubjectEntities(syncedAtMillis = System.currentTimeMillis())
            .filter { it.id !in pendingIds }
        if (entities.isNotEmpty()) {
            subjectDao.upsertSubjects(entities)
        }
    }

    suspend fun assignTeacherToSubjectLocally(
        subjectId: String,
        teacherId: String,
        teacherName: String
    ) = withContext(Dispatchers.IO) {
        subjectDao.assignTeacherToSubject(
            subjectId = subjectId,
            teacherId = teacherId,
            teacherName = teacherName,
            syncPending = true
        )
    }

    // --- Users (Staff Profiles & Authentication State) ---

    val activeSessionUser: Flow<UserEntity?> =
        userLocalRepository?.activeSessionUser ?: flowOf(null)

    val allUsers: Flow<List<UserEntity>> =
        userLocalRepository?.allUsers ?: flowOf(emptyList())

    suspend fun recordAuthenticatedStaffSession(
        profile: StaffProfile,
        authState: LocalAuthState = LocalAuthState.fromAccountStatus(profile.resolvedAccountStatus, isSignedIn = true),
        authProvider: String = "GOOGLE"
    ) {
        userLocalRepository?.recordAuthenticatedStaffSession(profile, authState, authProvider)
    }

    suspend fun recordAuthenticatedRegisteredSession(
        registeredUser: RegisteredUser,
        authUid: String = registeredUser.linkedAuthUid
    ) {
        userLocalRepository?.recordAuthenticatedRegisteredSession(registeredUser, authUid)
    }

    suspend fun recordSignOut() {
        userLocalRepository?.recordSignOut()
    }

    suspend fun syncStaffProfilesFromCloud(profiles: List<StaffProfile>) {
        userLocalRepository?.syncStaffProfilesFromCloud(profiles)
    }

    suspend fun syncRegisteredUsersFromCloud(users: List<RegisteredUser>) {
        userLocalRepository?.syncRegisteredUsersFromCloud(users)
    }

    suspend fun getCachedApprovedRegistration(authUid: String): TeacherRegistration? {
        return userLocalRepository?.getCachedApprovedRegistration(authUid)
    }

    /**
     * Clears local Room SQLite cached tables and temporary export/camera scan files on shared devices.
     * Cloud records in Firestore remain completely untouched.
     */
    suspend fun clearAllLocalCaches(context: Context? = appContext) = withContext(Dispatchers.IO) {
        runCatching { database?.clearAllTables() }
        val targetCtx = context ?: appContext
        if (targetCtx != null) {
            listOf("exports", "camera_scans").forEach { dirName ->
                runCatching {
                    val dir = java.io.File(targetCtx.cacheDir, dirName)
                    if (dir.exists()) {
                        dir.listFiles()?.forEach { child -> child.deleteRecursively() }
                    }
                }
            }
        }
    }
}
